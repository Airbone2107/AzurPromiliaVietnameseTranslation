/**
 * ============================================================================
 * AZUR PROMILIA VIỆT HOÁ — BẢNG "LỜI CÁM ƠN" TỰ ĐỘNG (GOOGLE APPS SCRIPT)
 * ============================================================================
 * Tự động nhận giao dịch ủng hộ MoMo / VietQR (NGUYEN DUC DAT) từ 2 nguồn miễn phí:
 *   1. Tự quét email biên lai MoMo trong Gmail mỗi 1 phút (syncMoMoEmails)
 *   2. Webhook tức thì (doPost) nhận thông báo MoMo từ MacroDroid trên điện thoại
 * Xuất API JSON công khai (doGet) cho Android Launcher tự tải & cập nhật:
 *   - Chỉ xuất: Tên người gửi (name), Số tiền (amount), Thời gian (time, timeMs)
 *   - Tuyệt đối KHÔNG lưu và KHÔNG hiển thị lời nhắn chuyển khoản (chống spam)
 *   - Tự động che số điện thoại / số tài khoản & chống trùng giao dịch 2 chiều
 *   - Chủ dự án có thể ẩn bất kỳ dòng nào ngay trên Google Sheet (bỏ tick cột H: visible)
 * ============================================================================
 */

const SHEET_NAME = 'Donations';
const GMAIL_LABEL = 'AzurDonateProcessed';
const TZ = 'Asia/Ho_Chi_Minh';
const MAX_PUBLIC_ROWS = 200;
const CACHE_KEY = 'azur_donations_public_json_v1';
const CACHE_TTL_SEC = 15;

/**
 * Chạy hàm này ĐÚNG 1 LẦN đầu tiên trong trình soạn thảo Apps Script:
 * - Tạo bảng Google Sheet "Donations"
 * - Tạo mã bảo mật WEBHOOK_SECRET cho MacroDroid (in ra Execution Log)
 * - Cài đặt Trigger tự động quét email MoMo mỗi 1 phút
 * - Chạy đồng bộ email MoMo lần đầu
 */
function setupAndInstallTrigger() {
  const sheet = ensureSheet_();
  const props = PropertiesService.getScriptProperties();

  let secret = props.getProperty('WEBHOOK_SECRET');
  if (!secret) {
    secret = generateSecret_(32);
    props.setProperty('WEBHOOK_SECRET', secret);
  }

  // Xoá trigger cũ tránh chạy trùng
  ScriptApp.getProjectTriggers().forEach(t => {
    if (t.getHandlerFunction() === 'syncMoMoEmails') {
      ScriptApp.deleteTrigger(t);
    }
  });

  // Cài trigger tự động chạy mỗi 1 phút
  ScriptApp.newTrigger('syncMoMoEmails')
    .timeBased()
    .everyMinutes(1)
    .create();

  const added = syncMoMoEmails();
  Logger.log('====================================================');
  Logger.log('CÀI ĐẶT HOÀN TẤT!');
  Logger.log('Sheet: ' + sheet.getParent().getUrl());
  Logger.log('WEBHOOK_SECRET (dùng cho MacroDroid): ' + secret);
  Logger.log('Trigger syncMoMoEmails: Tự động chạy mỗi 1 phút');
  Logger.log('Số giao dịch vừa quét được lần đầu: ' + added);
  Logger.log('====================================================');
}

/**
 * API JSON công khai cho Launcher Android (GET https://script.google.com/macros/s/.../exec)
 */
function doGet(e) {
  const cache = CacheService.getScriptCache();
  const force = e && e.parameter && e.parameter.fresh === '1';
  if (!force) {
    const hit = cache.get(CACHE_KEY);
    if (hit) {
      return ContentService.createTextOutput(hit)
        .setMimeType(ContentService.MimeType.JSON);
    }
  }

  const payload = buildPublicPayload_();
  const jsonText = JSON.stringify(payload);
  try {
    cache.put(CACHE_KEY, jsonText, CACHE_TTL_SEC);
  } catch (_) {}

  return ContentService.createTextOutput(jsonText)
    .setMimeType(ContentService.MimeType.JSON);
}

/**
 * Webhook tức thì cho MacroDroid / Tasker trên điện thoại chủ ví MoMo (POST)
 * Body JSON hỗ trợ:
 *   1) Thông báo Android thô: { "secret": "...", "title": "{not_title}", "text": "{notification}" }
 *   2) Dữ liệu có sẵn:        { "secret": "...", "name": "NGUYEN VAN A", "amount": 50000, "time": "..." }
 */
function doPost(e) {
  const lock = LockService.getScriptLock();
  lock.waitLock(10000);
  try {
    const props = PropertiesService.getScriptProperties();
    const expectedSecret = (props.getProperty('WEBHOOK_SECRET') || '').trim();
    if (!expectedSecret) {
      return jsonResp_({ ok: false, error: 'Chưa chạy setupAndInstallTrigger()' });
    }

    let body = {};
    if (e && e.postData && e.postData.contents) {
      try {
        body = JSON.parse(e.postData.contents);
      } catch (_) {
        body = { text: String(e.postData.contents || '') };
      }
    }
    const paramSecret = (e && e.parameter && e.parameter.secret) ? String(e.parameter.secret) : '';
    const gotSecret = String(body.secret || paramSecret || '').trim();
    if (!constantTimeEquals_(gotSecret, expectedSecret)) {
      return jsonResp_({ ok: false, error: 'Unauthorized' });
    }

    let parsed = null;
    if (body.amount && Number(String(body.amount).replace(/[^\d]/g, '')) > 0) {
      const timeMs = parseTimeToMs_(body.time || body.timestamp) || Date.now();
      parsed = {
        name: sanitizeName_(body.name || body.sender || ''),
        amount: parseInt(String(body.amount).replace(/[^\d]/g, ''), 10),
        timeMs: timeMs,
        txId: String(body.tx_id || body.txId || '').trim(),
        source: String(body.source || 'macrodroid_momo').trim()
      };
    } else {
      const title = String(body.title || '');
      const text = String(body.text || body.body || '');
      const ts = parseTimeToMs_(body.time || body.timestamp) || Date.now();
      parsed = parseMoMoNotification_(title, text, ts);
    }

    if (!parsed || parsed.amount <= 0) {
      return jsonResp_({ ok: true, ignored: true, reason: 'Không phải thông báo nhận tiền MoMo' });
    }

    const inserted = appendDonationIfNew_(parsed);
    if (inserted) {
      invalidateCache_();
      maybeSyncGitHub_();
    }
    return jsonResp_({
      ok: true,
      inserted: inserted,
      name: parsed.name,
      amount: parsed.amount,
      time: formatIsoVn_(parsed.timeMs)
    });
  } catch (err) {
    return jsonResp_({ ok: false, error: String(err) });
  } finally {
    lock.releaseLock();
  }
}

/**
 * Quét email biên lai nhận tiền MoMo trong Gmail (chạy tự động mỗi 1 phút)
 */
function syncMoMoEmails() {
  const lock = LockService.getScriptLock();
  if (!lock.tryLock(15000)) return 0;

  let added = 0;
  try {
    const label = getOrCreateLabel_(GMAIL_LABEL);
    const query = '(from:no-reply@momo.vn OR from:support@momo.vn OR from:momo.vn) -label:' + GMAIL_LABEL + ' newer_than:30d';
    const threads = GmailApp.search(query, 0, 40);

    for (let i = 0; i < threads.length; i++) {
      const thread = threads[i];
      const messages = thread.getMessages();
      for (let j = 0; j < messages.length; j++) {
        const msg = messages[j];
        const subject = msg.getSubject() || '';
        const plain = msg.getPlainBody() || stripHtml_(msg.getBody() || '');
        const msgTimeMs = msg.getDate() ? msg.getDate().getTime() : Date.now();
        const parsed = parseMoMoEmail_(subject, plain, msgTimeMs, msg.getId());
        if (parsed && parsed.amount > 0) {
          if (appendDonationIfNew_(parsed)) {
            added++;
          }
        }
      }
      thread.addLabel(label);
    }

    if (added > 0) {
      invalidateCache_();
      maybeSyncGitHub_();
    }
  } finally {
    lock.releaseLock();
  }
  return added;
}

/**
 * Parse thông báo đẩy Android của app MoMo (com.mservice.momotransfer)
 * Hỗ trợ nhiều mẫu thông báo MoMo & VietQR thực tế tại Việt Nam.
 */
function parseMoMoNotification_(title, text, fallbackTimeMs) {
  const combined = (title + '\n' + text).replace(/\r/g, '').trim();
  const low = combined.toLowerCase();

  // Loại trừ giao dịch CHI tiền / OTP / quảng cáo
  const rejectSignals = [
    'bạn đã chuyển', 'chuyển tiền thành công tới', 'chuyển tiền đến',
    'thanh toán thành công', 'trừ tiền', 'mã otp', 'mã xác thực',
    'nạp tiền điện thoại', 'rút tiền thành công', 'giảm giá', 'voucher', 'khuyến mãi'
  ];
  for (let i = 0; i < rejectSignals.length; i++) {
    if (low.indexOf(rejectSignals[i]) !== -1 && low.indexOf('nhận được') === -1 && low.indexOf('nhận tiền') === -1) {
      return null;
    }
  }

  // Bắt buộc có tín hiệu NHẬN tiền
  const incomingSignals = [
    'bạn đã nhận được', 'bạn vừa nhận được', 'nhận tiền thành công',
    'vừa chuyển', 'chuyển cho bạn', 'nhận được', 'tiền vào', '+ '
  ];
  const hasPlusAmount = /\+\s*\d{1,3}(?:[.,]\d{3})+\s*(?:đ|₫|vnd)/i.test(combined);
  const isIncoming = hasPlusAmount || incomingSignals.some(sig => low.indexOf(sig) !== -1);
  if (!isIncoming) return null;

  const amount = extractVndAmount_(combined);
  if (amount <= 0) return null;

  let sender = '';
  const namePatterns = [
    /(?:nhận(?:[ \t]+được)?[ \t]+[\d.,]+[ \t]*(?:đ|₫|vnd)[ \t]+từ|từ[ \t]+tài[ \t]+khoản|từ[ \t]+ví|người[ \t]+gửi[ \t]*[:\-]|từ[ \t]*[:\-]?)[ \t]+([^\n.;|]+)/i,
    /^([A-ZÀ-Ỹ][A-Za-zÀ-ỹ \t]{1,48}?)[ \t]+vừa[ \t]+chuyển[ \t]+[\d.,]+/im,
    /\+[ \t]*[\d.,]+[ \t]*(?:đ|₫|vnd)[ \t]+từ[ \t]+([^\n.;|]+)/i
  ];
  for (let i = 0; i < namePatterns.length; i++) {
    const m = combined.match(namePatterns[i]);
    if (m && m[1]) {
      sender = cleanSenderFragment_(m[1]);
      if (sender) break;
    }
  }

  const txMatch = combined.match(/(?:mã\s*giao\s*dịch|mã\s*gd|txid)\s*[:#\-]?\s*([A-Za-z0-9_-]{6,32})/i);
  return {
    name: sanitizeName_(sender),
    amount: amount,
    timeMs: fallbackTimeMs || Date.now(),
    txId: txMatch ? txMatch[1] : '',
    source: 'macrodroid_momo'
  };
}

/**
 * Parse email biên lai nhận tiền từ MoMo (no-reply@momo.vn)
 */
function parseMoMoEmail_(subject, plainBody, msgTimeMs, gmailMsgId) {
  const combined = (subject + '\n' + plainBody).replace(/\r/g, '');
  const low = combined.toLowerCase();

  const isIncoming =
    low.indexOf('nhận tiền') !== -1 ||
    low.indexOf('bạn vừa nhận được') !== -1 ||
    low.indexOf('bạn đã nhận được') !== -1 ||
    low.indexOf('nhận được tiền') !== -1 ||
    low.indexOf('chuyển tiền đến ví của bạn') !== -1 ||
    low.indexOf('người gửi') !== -1;

  const isOutgoing =
    (low.indexOf('bạn đã chuyển') !== -1 || low.indexOf('thanh toán thành công') !== -1 || low.indexOf('người nhận') !== -1) &&
    low.indexOf('bạn vừa nhận được') === -1 &&
    low.indexOf('bạn đã nhận được') === -1 &&
    low.indexOf('nhận tiền thành công') === -1;

  if (!isIncoming || isOutgoing) return null;

  // Ưu tiên lấy số tiền theo nhãn "Số tiền"
  let amount = 0;
  const amtLabeled = combined.match(/(?:số\s*tiền|số\s*tiền\s*nhận|giá\s*trị)\s*[:\-]?\s*\+?\s*([\d.,]+)\s*(?:đ|₫|vnd)?/i);
  if (amtLabeled && amtLabeled[1]) {
    amount = parseVndNumber_(amtLabeled[1]);
  }
  if (amount <= 0) {
    amount = extractVndAmount_(combined);
  }
  if (amount <= 0) return null;

  let sender = '';
  const senderPatterns = [
    /(?:tên\s*người\s*gửi|người\s*gửi|người\s*chuyển|từ\s*tài\s*khoản|từ\s*ví)\s*[:\-]\s*([^\n]+)/i,
    /(?:nhận\s*được\s*[\d.,]+\s*(?:đ|₫|vnd)\s+từ)\s+([^\n.;|]+)/i
  ];
  for (let i = 0; i < senderPatterns.length; i++) {
    const m = combined.match(senderPatterns[i]);
    if (m && m[1]) {
      sender = cleanSenderFragment_(m[1]);
      if (sender) break;
    }
  }

  let timeMs = msgTimeMs || Date.now();
  const timeMatch = combined.match(/(?:thời\s*gian|ngày\s*giao\s*dịch)\s*[:\-]?\s*(\d{1,2}\/\d{1,2}\/\d{4}\s*[-–]?\s*\d{1,2}:\d{2}(?::\d{2})?)/i);
  if (timeMatch && timeMatch[1]) {
    const parsedTime = parseVnDateTime_(timeMatch[1]);
    if (parsedTime > 0) timeMs = parsedTime;
  }

  const txMatch = combined.match(/(?:mã\s*giao\s*dịch|mã\s*gd|mã\s*tham\s*chiếu)\s*[:#\-]?\s*([A-Za-z0-9_-]{6,36})/i);
  return {
    name: sanitizeName_(sender),
    amount: amount,
    timeMs: timeMs,
    txId: txMatch ? ('momo_' + txMatch[1]) : ('gmail_' + gmailMsgId),
    source: 'gmail_momo'
  };
}

/**
 * Xây dựng JSON công khai từ Google Sheet (chỉ dòng có visible = TRUE)
 */
function buildPublicPayload_() {
  const sheet = ensureSheet_();
  const lastRow = sheet.getLastRow();
  const donations = [];
  let totalAmount = 0;
  let totalCount = 0;

  if (lastRow >= 2) {
    const rows = sheet.getRange(2, 1, lastRow - 1, 8).getValues();
    for (let i = 0; i < rows.length; i++) {
      const r = rows[i];
      const visible = r[7] === true || String(r[7]).toUpperCase() === 'TRUE' || r[7] === 1 || r[7] === '';
      if (!visible) continue;

      const amount = parseVndNumber_(r[2]);
      if (amount <= 0) continue;

      const name = sanitizeName_(String(r[1] || ''));
      const timeMs = Number(r[4]) > 1000000000000
        ? Number(r[4])
        : (parseTimeToMs_(r[3]) || Date.now());
      const timeIso = formatIsoVn_(timeMs);
      const id = String(r[0] || ('row_' + (i + 2)));

      totalCount++;
      totalAmount += amount;
      donations.push({
        id: id,
        name: name,
        amount: amount,
        time: timeIso,
        timeMs: timeMs
      });
    }
  }

  donations.sort((a, b) => b.timeMs - a.timeMs);

  return {
    schema: 1,
    updated_at: formatIsoVn_(Date.now()),
    currency: 'VND',
    total_count: totalCount,
    total_amount: totalAmount,
    donations: donations.slice(0, MAX_PUBLIC_ROWS)
  };
}

/**
 * Ghi dòng mới vào Google Sheet kèm chống trùng giao dịch (theo tx_id hoặc cửa sổ 10 phút cùng tên + số tiền)
 */
function appendDonationIfNew_(entry) {
  const sheet = ensureSheet_();
  const lastRow = sheet.getLastRow();
  const normName = entry.name.toLowerCase();
  const txId = String(entry.txId || '').trim();

  if (lastRow >= 2) {
    const startRow = Math.max(2, lastRow - 120);
    const numRows = lastRow - startRow + 1;
    const recent = sheet.getRange(startRow, 1, numRows, 8).getValues();
    for (let i = 0; i < recent.length; i++) {
      const rName = String(recent[i][1] || '').trim().toLowerCase();
      const rAmt = parseVndNumber_(recent[i][2]);
      const rTimeMs = Number(recent[i][4]) || parseTimeToMs_(recent[i][3]);
      const rTxId = String(recent[i][6] || '').trim();

      if (txId && rTxId && txId === rTxId) return false;
      if (rAmt === entry.amount && rName === normName && Math.abs(rTimeMs - entry.timeMs) <= 10 * 60 * 1000) {
        return false;
      }
    }
  }

  const id = txId || ('dn_' + entry.timeMs + '_' + Math.floor(Math.random() * 10000));
  const row = [
    id,
    entry.name,
    entry.amount,
    formatIsoVn_(entry.timeMs),
    entry.timeMs,
    entry.source || 'momo',
    txId,
    true
  ];
  sheet.appendRow(row);
  const newRowIdx = sheet.getLastRow();
  sheet.getRange(newRowIdx, 3).setNumberFormat('#,##0');
  sheet.getRange(newRowIdx, 8).insertCheckboxes().setValue(true);
  return true;
}

/**
 * (Tuỳ chọn) Tự đẩy bản sao JSON lên launcher/donations.json trên GitHub
 * nếu bạn đã khai báo GITHUB_TOKEN trong Project Settings -> Script Properties.
 */
function maybeSyncGitHub_() {
  const props = PropertiesService.getScriptProperties();
  const token = (props.getProperty('GITHUB_TOKEN') || '').trim();
  if (!token) return;

  const repo = (props.getProperty('GITHUB_REPO') || 'Airbone2107/AzurPromiliaVietnameseTranslation').trim();
  const branch = (props.getProperty('GITHUB_BRANCH') || 'main').trim();
  const webAppUrl = (props.getProperty('PUBLIC_ENDPOINT_URL') || '').trim();
  const path = 'launcher/donations.json';
  const apiUrl = 'https://api.github.com/repos/' + repo + '/contents/' + path;
  const headers = {
    Authorization: 'Bearer ' + token,
    Accept: 'application/vnd.github+json',
    'User-Agent': 'AzurPromilia-Donations-Sync'
  };

  try {
    let sha = '';
    const getRes = UrlFetchApp.fetch(apiUrl + '?ref=' + encodeURIComponent(branch), {
      method: 'get',
      headers: headers,
      muteHttpExceptions: true
    });
    if (getRes.getResponseCode() === 200) {
      sha = JSON.parse(getRes.getContentText()).sha || '';
    }

    const payload = buildPublicPayload_();
    if (webAppUrl) payload.endpoint = webAppUrl;
    const content = Utilities.base64Encode(Utilities.newBlob(JSON.stringify(payload, null, 2) + '\n').getBytes());

    const reqBody = {
      message: 'Auto-update donations board (' + payload.total_count + ')',
      content: content,
      branch: branch
    };
    if (sha) reqBody.sha = sha;

    UrlFetchApp.fetch(apiUrl, {
      method: 'put',
      contentType: 'application/json',
      headers: headers,
      payload: JSON.stringify(reqBody),
      muteHttpExceptions: true
    });
  } catch (err) {
    Logger.log('GitHub sync skipped: ' + err);
  }
}

/* =========================== HELPERS =========================== */

function ensureSheet_() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  if (!ss) throw new Error('Hãy mở script từ Google Sheet (Tiện ích mở rộng -> Apps Script).');
  let sheet = ss.getSheetByName(SHEET_NAME);
  if (!sheet) {
    sheet = ss.insertSheet(SHEET_NAME);
  }
  if (sheet.getLastRow() === 0) {
    sheet.appendRow(['id', 'name', 'amount', 'time', 'time_ms', 'source', 'tx_id', 'visible']);
    sheet.setFrozenRows(1);
    sheet.getRange(1, 1, 1, 8).setFontWeight('bold').setBackground('#E0F5F7');
  }
  return sheet;
}

function cleanSenderFragment_(raw) {
  let s = String(raw || '');
  // Cắt bỏ mọi phần lời nhắn / nội dung / số dư sau tên người gửi
  s = s.split(/(?:lời\s*nhắn|nội\s*dung|tin\s*nhắn|số\s*dư|qua\s+vietqr|qua\s+ngân\s*hàng|với\s+nội\s+dung|mã\s*giao\s*dịch|\(|\[|\||\.|\n)/i)[0];
  s = s.replace(/^[\s:\-–—]+|[\s:\-–—]+$/g, '');
  return s;
}

function sanitizeName_(raw) {
  let s = String(raw || '').replace(/[\x00-\x1F\x7F]+/g, ' ').replace(/\s+/g, ' ').trim();
  if (!s) return 'Nhà hảo tâm ẩn danh';
  // Tự che số điện thoại / STK để bảo vệ quyền riêng tư
  s = s.replace(/(?:\+?84|0)[\s.-]?\d{2,3}[\s.-]?\d{3}[\s.-]?\d{3,4}/g, m => {
    const d = m.replace(/\D+/g, '');
    return '***' + d.slice(-3);
  });
  s = s.replace(/\b\d{9,15}\b/g, m => '***' + m.slice(-3));
  s = s.replace(/\s+/g, ' ').trim();
  if (!s) return 'Nhà hảo tâm ẩn danh';
  return s.length > 64 ? s.slice(0, 64).trim() : s;
}

function extractVndAmount_(text) {
  const m = String(text || '').match(/\+?\s*(\d{1,3}(?:[.,]\d{3})+|\d{4,10})\s*(?:đ|₫|vnd|vnđ)/i);
  if (!m) return 0;
  return parseVndNumber_(m[1]);
}

function parseVndNumber_(val) {
  if (typeof val === 'number' && isFinite(val)) return Math.round(val);
  const digits = String(val || '').replace(/[^\d]/g, '');
  if (!digits || digits.length > 10) return 0;
  return parseInt(digits, 10) || 0;
}

function parseTimeToMs_(val) {
  if (!val) return 0;
  if (val instanceof Date) return val.getTime();
  if (typeof val === 'number') return val > 1000000000000 ? val : (val > 1000000000 ? val * 1000 : 0);
  const s = String(val).trim();
  if (/^\d{13}$/.test(s)) return parseInt(s, 10);
  if (/^\d{10}$/.test(s)) return parseInt(s, 10) * 1000;
  const vn = parseVnDateTime_(s);
  if (vn > 0) return vn;
  const parsed = Date.parse(s);
  return isNaN(parsed) ? 0 : parsed;
}

function parseVnDateTime_(s) {
  const m = String(s || '').match(/(\d{1,2})\/(\d{1,2})\/(\d{4})\s*[-–]?\s*(\d{1,2}):(\d{2})(?::(\d{2}))?/);
  if (!m) return 0;
  const iso = m[3] + '-' + pad2_(m[2]) + '-' + pad2_(m[1]) + 'T' + pad2_(m[4]) + ':' + pad2_(m[5]) + ':' + pad2_(m[6] || '00') + '+07:00';
  const t = Date.parse(iso);
  return isNaN(t) ? 0 : t;
}

function formatIsoVn_(ms) {
  return Utilities.formatDate(new Date(ms), TZ, "yyyy-MM-dd'T'HH:mm:ssXXX");
}

function pad2_(n) {
  return ('0' + String(n)).slice(-2);
}

function stripHtml_(html) {
  return String(html || '')
    .replace(/<style[\s\S]*?<\/style>/gi, ' ')
    .replace(/<script[\s\S]*?<\/script>/gi, ' ')
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/<\/(?:p|div|tr|li|h\d)>/gi, '\n')
    .replace(/<[^>]+>/g, ' ')
    .replace(/&nbsp;/gi, ' ')
    .replace(/&amp;/gi, '&')
    .replace(/[ \t]+/g, ' ');
}

function getOrCreateLabel_(name) {
  return GmailApp.getUserLabelByName(name) || GmailApp.createLabel(name);
}

function invalidateCache_() {
  try {
    CacheService.getScriptCache().remove(CACHE_KEY);
  } catch (_) {}
}

function jsonResp_(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}

function generateSecret_(len) {
  const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789';
  let out = '';
  for (let i = 0; i < len; i++) {
    out += chars.charAt(Math.floor(Math.random() * chars.length));
  }
  return out;
}

function constantTimeEquals_(a, b) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

/**
 * Tự kiểm tra parser trên 5 mẫu thông báo & email MoMo thực tế (chạy thử trong Apps Script Editor)
 */
function testParsers() {
  const cases = [
    parseMoMoNotification_('Nhận tiền thành công', 'Bạn đã nhận được 50.000đ từ NGUYEN VAN A. Lời nhắn: Cam on team viet hoa!', Date.now()),
    parseMoMoNotification_('MoMo', 'Bạn vừa nhận được 100.000đ từ TRAN THI B (0912345678) qua VietQR. Số dư hiện tại: 500.000đ', Date.now()),
    parseMoMoNotification_('MoMo', 'LE MINH TUAN vừa chuyển 20.000đ cho bạn. Nội dung: cafe', Date.now()),
    parseMoMoNotification_('Thanh toán thành công', 'Bạn đã chuyển 50.000đ tới NGUYEN VAN X', Date.now()),
    parseMoMoEmail_('Bạn vừa nhận được tiền từ MoMo', 'Chúc mừng bạn đã nhận tiền thành công!\nSố tiền: 200.000 đ\nNgười gửi: PHAM QUOC BAO\nThời gian: 18/12/2026 10:15:00\nMã giao dịch: 7890123456\nLời nhắn: Test spam', Date.now(), 'm1')
  ];
  Logger.log(JSON.stringify(cases, null, 2));
}
