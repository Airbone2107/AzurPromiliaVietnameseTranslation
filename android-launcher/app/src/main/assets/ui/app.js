'use strict';
(() => {
  const $ = id => document.getElementById(id);
  const content = window.AZUR_CONTENT || {sections: [], faq: [], paymentMethods: []};
  const ICON = name => 'game_icons/' + name + '.webp';

  const initial = {
    busy:false,mutating:false,devOptionsEnabled:true,phase:'',message:'',progress:{percent:0,indeterminate:false,label:''},
    device:{manufacturer:'',brand:'',model:'',release:'',sdk:0,oemFamily:'generic'},
    lastError:{},
    adb:{connected:false,paired:false,hasIdentity:false,host:'127.0.0.1',pairingPort:0,connectionPort:0,wirelessDebuggingState:-1,autoDisableWirelessAdb:true,status:'Chưa nối',notificationPairing:{active:false,stage:'',message:''}},
    game:{installed:false,package:'com.Yostar.AzurpromiliaJP',root:'',gameVersion:'',resourceVersion:'',versionsKnown:false,noData:false,incompleteData:false,wrongEdition:''},
    github:{repo:'Airbone2107/AzurPromiliaVietnameseTranslation',branch:'main',announcementStatus:'Chưa đọc',releaseVersion:'',manifestStatus:'Chưa đọc',translationVersion:'',manifestSha256:'',message:'Chưa đồng bộ.'},
    notifications:[],payload:{available:false,compatible:false,updateAvailable:false,mismatchKind:'',supportedGameVersion:'',supportedResourceVersion:'',reason:'Đồng bộ GitHub để xem gói Android.'},
    config:{repo:'Airbone2107/AzurPromiliaVietnameseTranslation',branch:'main',host:'127.0.0.1',connectionPort:0,theme:'system',autoDisableWirelessAdb:true},
    update:{available:false,downloaded:false,message:'Chưa kiểm tra bản mới.'},recovery:{pending:false,message:''},receipt:{present:false,manifestSha256:''},
    officialUpdate:{checked:false,updateAvailable:false,vhModified:false,needsRestore:false,localGameVersion:'',localResourceVersion:'',latestGameVersion:'',latestResourceVersion:'',checkedAt:0},
    guard:{shortcutPinned:false,shortcutPinnedByOs:false,shortcutCallbackReceived:false,shortcutPinAttempts:0,canPinShortcut:true,notificationsEnabled:true,wirelessDebuggingState:-1,pendingRestore:false,promptSnoozed:false,oemFamily:'generic'},
    support:{methods:[]},
    donations:{status:'idle',configured:false,endpointActive:false,checkedAt:0,updatedAt:'',totalCount:0,totalAmount:0,donations:[],topDonors:[],message:'Đang chờ tải danh sách Lời cám ơn…'},
    app:{versionName:'1.1.1.15.1',versionCode:14,variant:'localadb',theme:'system',resolvedTheme:'light'}
  };

  let state = initial, currentPage = 'overview', currentThanksTab = 'recent', donationsLoading = false;
  let previousBusyPhase = '', lastOutcome = '';
  let firstConfig = true;
  let copyResetTimer = 0, safetyCopyTimer = 0, toastTimer = 0, currentReportId = '', activeProbeInModal = false;
  let currentSafetyTopic = 'shortcut', lastChibiIdx = -1;
  let swOpen = false, swStep = 1, swMandatory = false, swCheckFailedOnce = false, swWaitingPinReturn = false;
  let swScanTimer = 0, swPendingCheckFromRetry = false, swLaunchIdx = 0;

  const KIBO_MODELS = {
    '111':'hero_199003',
    '103':'hero_112002',
    '109':'hero_199001',
    '104':'hero_199008',
    '110':'hero_108003',
    '108':'hero_101007',
    '114':'hero_101003',
    '123':'hero_109002',
    '107':'hero_107001',
    '112':'hero_108001'
  };
  const CHIBI_CAST = [
    {id:'111',name:'Bạn đồng hành Azur',quote:'Nhớ giữ màn hình mã 6 số mở nguyên khi kéo thanh thông báo xuống nhập nhé!'},
    {id:'103',name:'Bạn đồng hành Azur',quote:'Bản Việt hoá cần khớp đúng phiên bản game trên máy thì vào game mới không bị lỗi.'},
    {id:'109',name:'Bạn đồng hành Azur',quote:'Nếu đang cài dở mà bị mất kết nối, chỉ cần nối lại ADB rồi bấm Khôi phục là xong.'},
    {id:'104',name:'Bạn đồng hành Azur',quote:'Cài xong app sẽ tự kiểm tra lại toàn bộ file game để chắc chắn không bị thiếu chữ.'},
    {id:'110',name:'Bạn đồng hành Azur',quote:'Bạn có thể tải sẵn file .azurvh về máy rồi vào Cài đặt để nạp thủ công bất cứ lúc nào.'},
    {id:'108',name:'Bạn đồng hành Azur',quote:'Khi game có bản cập nhật lớn, nhớ bấm Về bản gốc trước khi tải bản mới nha!'}
  ];

  const SAFETY_TOPICS = {
    shortcut: {
      title: 'Vì sao nên mở bằng nút Azur VH?',
      sourcePath: 'android/app/src/main/java/com/azurpromilia/viethoa/localadb/LaunchGuardActivity.java',
      why: [
        'Mỗi lần bạn bấm nút này, app sẽ kiểm tra xem game có vừa cập nhật bản mới hay không trước khi vào game.',
        'Nếu game vừa có bản mới, app sẽ nhắc bạn đưa game về bản gốc trước để tránh lỗi kiểm tra file.',
        'Khi vào chơi game hằng ngày, bạn không cần bật Local ADB.'
      ],
      pledges: [
        'Chỉ kiểm tra thông tin phiên bản của Azur Promilia, hoàn toàn không đụng tới ứng dụng khác.',
        'Không đọc tin nhắn, mật khẩu hay can thiệp vào dữ liệu cá nhân trên điện thoại.',
        'Mã nguồn được đính kèm rõ ràng — bạn có thể tự sao chép nhờ AI kiểm tra bất cứ lúc nào.'
      ],
      promptFiles: [
        'android/app/src/main/java/com/azurpromilia/viethoa/localadb/LaunchGuardActivity.java',
        'android/app/src/main/java/com/azurpromilia/viethoa/localadb/ShortcutGuardHelper.java',
        'android/app/src/main/java/com/azurpromilia/viethoa/localadb/OfficialAndroidClient.java'
      ],
      promptFocus: 'tính năng Lối tắt Azur VH (LaunchGuardActivity) và cách kiểm tra bản cập nhật trước khi mở game'
    },
    notif: {
      title: 'Thông báo cập nhật nền dùng để làm gì?',
      sourcePath: 'android/app/src/main/java/com/azurpromilia/viethoa/localadb/OfficialUpdateCheckJob.java',
      why: [
        'Tự động báo cho bạn biết ngay khi game có bản cập nhật mới cần đưa về bản gốc.',
        'Báo khi nhóm dịch ra mắt bản Việt hoá mới hoặc bản Launcher mới.',
        'Chỉ dùng quyền Thông báo bình thường như Zalo/Messenger — rất nhẹ và không tốn pin.'
      ],
      pledges: [
        'Không gửi quảng cáo hay spam — chỉ báo khi có bản cập nhật quan trọng.',
        'Không quét dữ liệu hay theo dõi các ứng dụng khác trên điện thoại của bạn.',
        'Không cần bật Local ADB để nhận thông báo cập nhật.'
      ],
      promptFiles: [
        'android/app/src/main/java/com/azurpromilia/viethoa/localadb/OfficialUpdateCheckJob.java',
        'android/app/src/main/java/com/azurpromilia/viethoa/localadb/OfficialUpdateNotice.java',
        'android/app/src/main/java/com/azurpromilia/viethoa/localadb/UpdateCheckJob.java'
      ],
      promptFocus: 'tính năng Thông báo cập nhật nền (JobScheduler + Notification) của Azur Promilia Việt Hoá'
    },
    adb: {
      title: 'Vì sao cài Việt hoá cần Local ADB?',
      sourcePath: 'android/app/src/main/java/com/azurpromilia/viethoa/localadb/GamePatcher.java',
      why: [
        'Từ Android 11 trở lên, điện thoại khoá thư mục dữ liệu game (Android/data) nên app bình thường không thể tự chép file dịch vào được.',
        'Local ADB chỉ cần bật tạm khoảng 1–2 phút đúng lúc cài hoặc gỡ Việt hoá; làm xong app sẽ TỰ ĐỘNG tắt ngay.',
        'Khi chơi game hàng ngày, bạn hoàn toàn không cần bật Local ADB.'
      ],
      pledges: [
        'Chỉ ghi đúng vào thư mục của Azur Promilia (com.Yostar.AzurpromiliaJP), không chạm tới dữ liệu cá nhân khác.',
        'Khoá kết nối chỉ lưu trên chính máy bạn, không gửi đi đâu cả.',
        'Cài xong tự tắt Gỡ lỗi không dây để bạn dùng app ngân hàng và VNeID bình thường.'
      ],
      promptFiles: [
        'android/app/src/main/java/com/azurpromilia/viethoa/localadb/GamePatcher.java',
        'android/app/src/main/java/com/azurpromilia/viethoa/localadb/AdbBrokerService.java',
        'android/app/src/main/AndroidManifest.xml'
      ],
      promptFocus: 'tính năng Local ADB (Gỡ lỗi không dây nội bộ) và quy trình ghi/khôi phục tệp game'
    }
  };

  const QUICK_FIX_MAP = {
    open_device_info:     {label:'Thông tin điện thoại', icon:'gear', action:'openDeviceInfo', close:false},
    open_dev_settings:    {label:'Nhà phát triển', icon:'sparkle', action:'openDevSettings', close:false},
    open_wireless:        {label:'Gỡ lỗi không dây', icon:'wifi', action:'openWirelessSettings', close:false},
    open_wifi:            {label:'Cài đặt Wi-Fi', icon:'wifi', action:'openWifiSettings', close:false},
    open_app_notif:       {label:'Quyền thông báo', icon:'bell', action:'openAppNotifications', close:false},
    open_app_battery:     {label:'Bỏ hạn chế pin', icon:'shield', action:'openBatterySettings', close:false},
    open_unknown_sources: {label:'Cấp quyền cài APK', icon:'download', action:'openUnknownSources', close:false},
    auto_connect:         {label:'Kết nối nhanh ADB', icon:'wifi', action:'autoConnect', close:true},
    start_pair:           {label:'Ghép đôi thông báo', icon:'push', action:'startPairingNotification', close:true},
    probe_network:        {label:'Đo mạng & DNS', icon:'globe', action:'probeNetwork', close:false},
    sync_github:          {label:'Đồng bộ GitHub', icon:'refresh', action:'sync', close:true},
    detect_game:          {label:'Quét tìm game', icon:'search', action:'detect', close:true},
    launch_game:          {label:'Mở Azur Promilia', icon:'play', action:'launchGame', close:true},
    open_play_store:      {label:'Mở Google Play', icon:'download', action:'openPlayStore', close:false},
    recover:              {label:'Phục hồi ngay', icon:'restore', action:'recover', close:true},
    install_patch:        {label:'Cài Việt hoá', icon:'download', action:'install', close:true},
    reset_channel:        {label:'Kênh mặc định', icon:'refresh', action:'resetChannel', close:true}
  };

  const OEM_TIPS = {
    xiaomi: {
      title: 'Lưu ý Xiaomi / Redmi / POCO (HyperOS)',
      body: '• Bật thêm "Gỡ lỗi USB (Cài đặt bảo mật)" trong Tuỳ chọn nhà phát triển.\n• Bật Thông báo nổi và đặt Pin "Không hạn chế".'
    },
    oppo: {
      title: 'Lưu ý OPPO / Realme / OnePlus',
      body: '• Cuộn xuống cuối Tuỳ chọn nhà phát triển và BẬT "Tắt giám sát quyền" (Disable permission monitoring).'
    },
    samsung: {
      title: 'Lưu ý Samsung Galaxy (One UI)',
      body: '• Số hiệu bản tạo nằm trong Thông tin phần mềm.\n• One UI 6+: nếu nút Gỡ lỗi không dây bị mờ, tạm tắt "Trình tự động chặn" (Auto Blocker) trong Bảo mật & quyền riêng tư.\n• Có thể Chia đôi màn hình để nhập mã 6 số nhanh.'
    },
    nubia: {
      title: 'Lưu ý nubia / RedMagic (RedMagic OS)',
      body: '• Số bản dựng nằm trong Thông tin điện thoại; bật Gỡ lỗi không dây trong Hệ thống → Tuỳ chọn nhà phát triển.\n• Đặt Pin của launcher thành "Không hạn chế" để tránh bị ngắt Local ADB khi chuyển app.'
    },
    vivo: {
      title: 'Lưu ý Vivo / iQOO',
      body: '• Đặt Pin của launcher thành "Không hạn chế" để giữ kết nối Local ADB ổn định.'
    },
    huawei: {
      title: 'Lưu ý Huawei / Honor',
      body: '• Chuyển quản lý pin sang thủ công để không bị ngắt Local ADB giữa chừng.'
    },
    transsion: {
      title: 'Lưu ý Tecno / Infinix / Itel',
      body: '• Tắt hạn chế pin nền cho launcher trong cài đặt pin.'
    }
  };

  function haptic() {
    try { if (window.AzurNative && typeof window.AzurNative.haptic === 'function') window.AzurNative.haptic(); }
    catch (_) {}
  }
  function text(id, value) { const e = $(id); if (e) e.textContent = value == null ? '' : String(value); }
  function empty(node) { while (node && node.firstChild) node.removeChild(node.firstChild); }

  let marqueeRaf = 0;
  function refreshMarquees() {
    if (marqueeRaf) cancelAnimationFrame(marqueeRaf);
    marqueeRaf = requestAnimationFrame(() => {
      marqueeRaf = 0;
      const nodes = document.querySelectorAll(
        '#hero-status-text, .row-title, .safety-banner-btn > span, .notice-row > span, #message-title, .safety-tag, .guard-head-text strong'
      );
      nodes.forEach(el => {
        if (!el || el.clientWidth <= 0) return;
        let inner = el.querySelector(':scope > .mq-inner');
        const currentText = inner ? inner.textContent : el.textContent;
        if (!inner) {
          el.classList.add('mq-host');
          inner = document.createElement('span');
          inner.className = 'mq-inner';
          inner.textContent = currentText;
          el.textContent = '';
          el.appendChild(inner);
        }
        el.classList.remove('mq-active');
        const overflow = Math.ceil(inner.scrollWidth - el.clientWidth);
        if (overflow > 3) {
          const dist = -(overflow + 8);
          const dur = Math.max(5.5, Math.min(18, (overflow / 26) * 2 + 3.4));
          el.style.setProperty('--mq-shift', dist + 'px');
          el.style.setProperty('--mq-dur', dur.toFixed(2) + 's');
          el.classList.add('mq-active');
        } else {
          el.style.removeProperty('--mq-shift');
          el.style.removeProperty('--mq-dur');
        }
      });
    });
  }
  window.addEventListener('resize', refreshMarquees);

  function showToast(msg) {
    const el = $('toast'); if (!el || !msg) return;
    el.textContent = String(msg);
    el.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => { el.hidden = true; }, 2800);
  }

  function setBadge(el, label, variant) {
    if (!el) return;
    el.className = 'chip-badge ' + (variant || 'neutral');
    el.textContent = label;
    el.prepend(document.createElement('i'));
  }

  function applyTheme(pref, resolved) {
    const mode = (resolved === 'dark' || resolved === 'light') ? resolved
      : (pref === 'dark' ? 'dark' : pref === 'light' ? 'light'
      : (window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'));
    document.documentElement.dataset.theme = mode;
    const icon = $('theme-toggle-icon');
    if (icon) icon.src = ICON(mode === 'dark' ? 'sun' : 'moon');
    document.querySelectorAll('[data-theme-choice]').forEach(btn => {
      btn.classList.toggle('active', btn.dataset.themeChoice === (pref || 'system'));
    });
    text('theme-status-note', pref === 'dark' ? 'Chế độ tối (Azur Tối).' : pref === 'light' ? 'Chế độ sáng (Azur Sáng).' : ('Theo hệ thống Android (' + (mode === 'dark' ? 'Tối' : 'Sáng') + ').'));
  }

  function setCopyLabel(label, copied=false) {
    const btn = $('message-copy'); if (!btn) return;
    const s = btn.querySelector('span'); if (s) s.textContent = label;
    btn.classList.toggle('copied', !!copied);
  }

  function renderDiagGrid(rows) {
    const wrap = $('message-diag-wrap'), grid = $('message-diag-grid');
    if (!wrap || !grid) return;
    empty(grid);
    if (!Array.isArray(rows) || !rows.length) { wrap.hidden = true; return; }
    rows.forEach((row, idx) => {
      const cell = document.createElement('div');
      cell.className = 'diag-cell' + (row.tone === 'mono' || (idx === rows.length - 1 && rows.length % 2 === 1) ? ' span-2' : '');
      const lbl = document.createElement('span'); lbl.className = 'diag-label'; lbl.textContent = row.label || '';
      const val = document.createElement('span'); val.className = 'diag-value tone-' + (row.tone || 'neutral'); val.textContent = row.value || '';
      cell.append(lbl, val);
      grid.appendChild(cell);
    });
    wrap.hidden = false;
  }

  function renderProbePanel(panelId, verdictId, linesId, probe) {
    const panel = $(panelId); if (!panel) return;
    if (!probe || !probe.verdict) { panel.hidden = true; return; }
    const v = String(probe.verdict);
    const tone = v === 'ok' ? 'ok' : (v === 'dns_blocked' || v === 'dns_broken' ? 'warn' : 'danger');
    panel.className = 'probe-panel tone-' + tone;
    text(verdictId, probe.verdictText || ('Đo mạng: ' + v));
    text(linesId, Array.isArray(probe.lines) ? probe.lines.join('\n') : '');
    panel.hidden = false;
  }

  function renderQuickActions(actions) {
    const wrap = $('message-quickfix-wrap'), grid = $('message-quickfix-grid');
    if (!wrap || !grid) return;
    empty(grid);
    const list = Array.isArray(actions) ? actions.filter(a => QUICK_FIX_MAP[a]) : [];
    if (!list.length) { wrap.hidden = true; return; }
    list.forEach((id, idx) => {
      const spec = QUICK_FIX_MAP[id];
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'qf-btn' + (list.length === 1 || (idx === list.length - 1 && list.length % 2 === 1) ? ' span-2' : '');
      btn.dataset.qfId = id;
      const img = document.createElement('img'); img.src = ICON(spec.icon); img.alt = ''; img.width = 16; img.height = 16; img.decoding = 'async';
      const span = document.createElement('span'); span.textContent = spec.label;
      btn.append(img, span);
      btn.addEventListener('click', () => {
        haptic();
        if (id === 'probe_network') { startModalProbe(btn); return; }
        if (spec.close) $('message-overlay').hidden = true;
        request(spec.action);
      });
      grid.appendChild(btn);
    });
    wrap.hidden = false;
  }

  function startModalProbe(btn) {
    activeProbeInModal = true;
    const panel = $('message-probe-panel');
    if (panel) { panel.className = 'probe-panel'; text('message-probe-verdict', 'Đang đo DNS & GitHub…'); text('message-probe-lines', ''); panel.hidden = false; }
    if (btn) { btn.disabled = true; const s = btn.querySelector('span'); if (s) s.textContent = 'Đang đo…'; }
    request('probeNetwork', {id: currentReportId});
  }

  function message(title, body, error=false, meta={}) {
    meta = meta || {};
    const explain = meta.explain ? String(meta.explain) : '';
    const steps = Array.isArray(meta.steps) ? meta.steps : [];
    const card = $('message-dialog-card');
    if (card) card.dataset.level = meta.level || (error ? 'error' : 'info');

    currentReportId = meta && meta.reportId ? String(meta.reportId) : '';
    const hasReport = !!currentReportId;
    if ($('message-badges')) $('message-badges').hidden = !hasReport;
    text('message-code-pill', meta.code || 'E-UNKNOWN');
    text('message-report-id', hasReport ? '#' + currentReportId : '');

    text('message-title', meta.errorTitle || title || (error ? 'Chưa hoàn tất' : 'Thông tin'));
    text('message-body', explain || body || '');

    const stepsWrap = $('message-steps-wrap'), list = $('message-steps');
    empty(list);
    steps.forEach(step => { const li = document.createElement('li'); li.textContent = String(step); list.appendChild(li); });
    if (stepsWrap) stepsWrap.hidden = !steps.length;

    renderDiagGrid(meta.contextRows);
    renderProbePanel('message-probe-panel', 'message-probe-verdict', 'message-probe-lines', meta.probe);
    renderQuickActions(meta.quickActions);

    const technical = explain && body && String(body).trim() !== explain.trim() ? String(body) : '';
    const preview = meta.reportPreview ? String(meta.reportPreview) : '';
    text('message-tech-body', technical);
    $('message-tech-body').hidden = !technical;
    $('message-raw-label').hidden = !technical;
    text('message-report-preview', preview);
    $('message-report-preview').hidden = !preview;
    $('message-preview-label').hidden = !preview;
    $('message-tech').hidden = !technical && !preview;
    $('message-tech').open = false;

    $('message-copy').hidden = !hasReport;
    clearTimeout(copyResetTimer);
    setCopyLabel('Sao chép báo lỗi', false);
    $('message-overlay').hidden = false;
    const scroll = $('message-scroll'); if (scroll) scroll.scrollTop = 0;
    refreshMarquees();
  }

  function request(action, payload={}) {
    const bridge = window.AzurNative;
    if (!bridge || typeof bridge.request !== 'function') {
      if (action !== 'state') message('Mở trên Android', 'Chức năng này cần ứng dụng APK trên điện thoại.');
      return;
    }
    try { bridge.request(action, JSON.stringify(payload)); }
    catch (_) { message('Chưa gửi được thao tác', 'Hãy thử lại.', true); }
  }

  function showPage(page) {
    if (!$('page-' + page)) return;
    if (page !== currentPage) haptic();
    currentPage = page;
    document.querySelectorAll('.page').forEach(e => e.classList.toggle('active', e.id === 'page-' + page));
    document.querySelectorAll('.bottom-nav button').forEach(e => e.classList.toggle('active', e.dataset.page === page));
    window.scrollTo({top: 0, behavior: 'instant'});
    if (page === 'support') {
      renderSupport();
      request('refreshDonations', {force: false});
    }
    refreshMarquees();
  }

  function statusLabel(v) {
    return ({online:'trực tuyến',empty:'không có mục mới',cached:'bản lưu',bundled:'đi kèm app',error:'lỗi tải',local:'gói local',offline:'ngoại tuyến',available:'sẵn sàng',unavailable:'chưa có',missing:'chưa có',none:'chưa có'})[v] || String(v || 'chưa đọc');
  }

  function fillInput(id, value, force=false) {
    const e = $(id); if (!e || document.activeElement === e) return;
    if (force || !e.dataset.edited) e.value = value == null || value === 0 ? '' : String(value);
  }

  function renderOemTip(device) {
    const card = $('oem-adb-tip'); if (!card) return;
    const tip = OEM_TIPS[(device && device.oemFamily) || 'generic'];
    if (!tip) { card.hidden = true; return; }
    text('oem-tip-title', tip.title);
    text('oem-tip-body', tip.body);
    card.hidden = false;
  }

  function primaryAction() {
    if (state.devOptionsEnabled === false) return {page:'adb',caption:'Bật Tuỳ chọn nhà phát triển',icon:'repair',note:'Cần bật 1 lần để dùng Gỡ lỗi không dây.'};
    if (!state.adb.connected) {
      if (state.adb.hasIdentity) return {action:'autoConnect',caption:'Kết nối nhanh Local ADB',icon:'wifi',note:'Bật Wi-Fi + Gỡ lỗi không dây rồi chạm.'};
      return {page:'adb',caption:'Kết nối Local ADB',icon:'shield',note:'Ghép đôi 1 lần trực tiếp trên điện thoại.'};
    }
    if (!state.game.installed || !state.game.root || !state.game.versionsKnown || state.game.incompleteData) {
      if (state.game.wrongEdition) return {action:'detect',caption:'Tìm lại bản JP',icon:'search',note:'Đang thấy bản ' + state.game.wrongEdition + '.'};
      if (state.game.noData) return {action:'launchGame',caption:'Mở game tải dữ liệu',icon:'play',note:'Mở Azur Promilia 1 lần rồi quay lại.'};
      if (state.game.incompleteData) return {action:'launchGame',caption:'Mở game tải đủ dữ liệu',icon:'play',note:'Game mới tải bảng kê, chưa tải xong tài nguyên. Mở game vào màn hình chính rồi thoát hẳn game.'};
      return {action:'detect',caption:'Tìm và kiểm tra game',icon:'search',note:'Quét tìm Azur Promilia trên điện thoại.'};
    }
    if (!state.payload.available) return {action:'sync',caption:'Đồng bộ gói Android',icon:'refresh',note:'Tải danh sách gói Việt hoá từ GitHub.'};
    if (!state.payload.compatible) {
      if (state.payload.mismatchKind === 'game_older') {
        const tgt = state.payload.supportedGameVersion ? ('v' + state.payload.supportedGameVersion) : 'bản mới';
        const cur = state.game.gameVersion ? ('v' + state.game.gameVersion) : 'bản cũ';
        return {
          action:'launchGame',
          caption:'Mở game cập nhật (' + cur + ' → ' + tgt + ')',
          icon:'play',
          note:'Mở Azur Promilia cập nhật lên ' + tgt + ', thoát hẳn game rồi quay lại cài.'
        };
      }
      if (state.payload.mismatchKind === 'game_newer') {
        const tgt = state.payload.supportedGameVersion ? ('v' + state.payload.supportedGameVersion) : '?';
        const cur = state.game.gameVersion ? ('v' + state.game.gameVersion) : '?';
        return {
          action:'sync',
          caption:'Kiểm tra bản dịch mới',
          icon:'refresh',
          note:'Game (' + cur + ') mới hơn gói dịch (' + tgt + ') — chờ nhóm dịch cập nhật.'
        };
      }
      return {action:'sync',caption:'Kiểm tra gói mới',icon:'refresh',note:state.payload.reason || 'Gói chưa khớp phiên bản game trên máy.'};
    }
    if (!state.receipt.present) return {action:'install',caption:'Cài Việt hoá ngay',icon:'download',note:'Thoát hẳn game rồi bấm cài đặt.'};
    if (state.payload.updateAvailable || state.receipt.stale) return {action:'install',caption:'Cập nhật Việt hoá',icon:'download',note:'Đã có bản dịch mới. Thoát game rồi bấm.'};
    return {action:'install',caption:'Cài lại Việt hoá',icon:'check',note:'Bản dịch đã mới nhất — có thể Mở game ngay!'};
  }

  function renderState(data) {
    const nested = ['progress','adb','game','github','config','payload','update','recovery','receipt','officialUpdate','guard','support','donations','app','device','lastError'];
    const merged = {...initial, ...data};
    nested.forEach(key => { merged[key] = {...initial[key], ...(data[key] || {})}; });
    merged.adb.notificationPairing = {...initial.adb.notificationPairing, ...((data.adb || {}).notificationPairing || {})};
    merged.notifications = Array.isArray(data.notifications) ? data.notifications : [];
    if (state.busy) previousBusyPhase = state.phase;
    if (!merged.busy && state.busy) {
      const routine = ['sync','checkUpdate','prepareUpdate'];
      lastOutcome = routine.includes(previousBusyPhase) ? '' : (merged.message || '');
    }
    if (merged.busy) lastOutcome = '';
    state = merged;

    applyTheme(state.app.theme || state.config.theme || 'system', state.app.resolvedTheme);
    renderOemTip(state.device);

    const devInfo = state.device || {};
    if (devInfo.model) {
      text('settings-device-info', (devInfo.manufacturer || '') + ' ' + devInfo.model + ' · Android ' + (devInfo.release || '?'));
    }

    const devEnabled = data.devOptionsEnabled !== undefined ? !!data.devOptionsEnabled : (state.devOptionsEnabled !== undefined ? !!state.devOptionsEnabled : true);
    state.devOptionsEnabled = devEnabled;
    if ($('dev-mode-warning')) $('dev-mode-warning').hidden = devEnabled;
    document.querySelectorAll('.needs-idle').forEach(e => { e.disabled = !!state.busy; });

    const adb = state.adb, game = state.game, p = state.payload, gh = state.github, off = state.officialUpdate || {}, grd = state.guard || {}, rc = state.receipt || {};

    // Hero status pill
    const showUpdateGuard = !state.mutating && !!off.needsRestore && (!!off.updateAvailable || !!off.localVersionChanged);
    const heroPill = $('hero-status-pill');
    if (heroPill) {
      let hCls = 'hero-pill', hTxt = 'Chưa kết nối ADB';
      if (state.mutating) {
        hCls += ' warn';
        hTxt = state.phase === 'install' ? 'Đang cài Việt hoá…' : (state.phase === 'restore' || state.phase === 'guardRestore') ? 'Đang khôi phục gốc…' : 'Đang xử lý…';
      }
      else if (showUpdateGuard) { hCls += ' danger'; hTxt = 'Cần khôi phục gốc!'; }
      else if (rc.present && !rc.stale && !p.updateAvailable) { hCls += ' ok'; hTxt = 'Việt hoá ' + (rc.version || '') + ' · Sẵn sàng'; }
      else if (rc.present && (rc.stale || p.updateAvailable)) { hCls += ' warn'; hTxt = 'Có bản dịch mới'; }
      else if (adb.connected && game.versionsKnown) { hCls += ' ok'; hTxt = 'Game v' + (game.gameVersion || '') + ' · Sẵn sàng'; }
      else if (adb.connected) { hCls += ' ok'; hTxt = 'Local ADB đã nối'; }
      else if (adb.hasIdentity) { hTxt = 'Đã ghép đôi ADB'; }
      heroPill.className = hCls;
      text('hero-status-text', hTxt);
    }

    const verChip = $('payload-ver-chip');
    if (verChip) {
      if (rc.present && !rc.stale && !p.updateAvailable) { verChip.className = 'ver-chip ok'; verChip.textContent = 'Đã cài ' + (rc.version || ''); }
      else if (p.available && (p.version || gh.translationVersion)) {
        const cleanVer = String(p.version || gh.translationVersion).replace(/-android-baseline$/i, '');
        verChip.className = 'ver-chip' + (rc.present ? ' warn' : '');
        verChip.textContent = 'Bản dịch ' + cleanVer;
      }
      else { verChip.className = 'ver-chip'; verChip.textContent = 'Android'; }
    }

    const adbEl = $('adb-status');
    if (adbEl) {
      text('adb-status', adb.connected ? 'Đã nối' : (adb.hasIdentity ? 'Đã ghép' : 'Chưa nối'));
      adbEl.prepend(document.createElement('i'));
      adbEl.classList.toggle('connected', !!adb.connected);
      adbEl.classList.toggle('warning', !adb.connected && !adb.hasIdentity);
    }
    setBadge($('adb-page-status'), adb.connected ? 'Đã nối' : (adb.hasIdentity ? 'Đã ghép' : 'Chưa nối'), adb.connected ? 'ok' : (adb.hasIdentity ? 'neutral' : 'warning'));

    const quickCard = $('quick-reconnect-card');
    if (quickCard) {
      quickCard.hidden = !adb.hasIdentity;
      if (adb.hasIdentity) {
        setBadge($('paired-identity-badge'), adb.connected ? 'Đã nối' : 'Đã ghép', 'ok');
        text('quick-reconnect-caption', adb.connected ? 'Kiểm tra kết nối' : 'Kết nối nhanh (1 chạm)');
      }
    }
    const pairBtn = $('pair-notification-btn');
    if (pairBtn) {
      pairBtn.classList.toggle('primary', !adb.hasIdentity);
      pairBtn.classList.toggle('secondary', !!adb.hasIdentity);
    }
    text('pairing-card-heading', adb.hasIdentity ? 'Ghép đôi lại' : 'Ghép đôi nhanh');
    text('adb-summary', adb.connected ? ('Đã nối ' + (adb.host || '') + ':' + (adb.connectionPort || '')) : 'Bật Wi-Fi + Gỡ lỗi không dây, nhập mã trên thông báo.');
    text('connection-details', adb.connected ? ('Cổng: ' + (adb.host || '') + ':' + (adb.connectionPort || '')) : (adb.status || 'Chưa kết nối.'));
    text('pairing-note', adb.notificationPairing.message || 'Giữ cửa sổ mã 6 số mở khi nhập trên thanh thông báo.');
    text('cancel-pairing', adb.notificationPairing.stage === 'discovering_connect' ? 'Huỷ tìm cổng' : 'Huỷ ghép đôi');
    $('cancel-pairing').hidden = !adb.notificationPairing.active;
    $('cancel-pairing').disabled = !!state.mutating;

    text('game-name', game.installed && game.versionsKnown && !game.incompleteData ? 'Game ✓' : 'Tìm game');
    text('game-summary', game.incompleteData ? 'Thiếu data' : (game.versionsKnown ? ('v' + game.gameVersion) : (game.wrongEdition ? 'Sai bản' : (game.noData ? 'Chưa có data' : 'Chưa thấy'))));
    text('game-root', game.root || 'Chưa tìm thấy');

    // Sync 3-step beginner stepper on Home
    const step1Done = !!adb.connected;
    const step2Done = !!(game.installed && game.versionsKnown && !game.incompleteData);
    const step3Done = !!(rc.present && !rc.stale && !p.updateAvailable);
    const qs1 = $('qstep-adb'), qs2 = $('qstep-game'), qs3 = $('qstep-done');
    if (qs1) { qs1.classList.toggle('done', step1Done); qs1.classList.toggle('current', !step1Done); }
    if (qs2) { qs2.classList.toggle('done', step2Done); qs2.classList.toggle('current', step1Done && !step2Done); }
    if (qs3) { qs3.classList.toggle('done', step3Done); qs3.classList.toggle('current', step1Done && step2Done && !step3Done); }
    text('qstep-done-sub', step3Done ? 'Đã cài ✓' : (rc.present ? 'Cần cập nhật' : 'Chờ cài'));

    const main = primaryAction();
    text('install-caption', main.caption);
    $('main-action-icon').src = ICON(main.icon);
    text('payload-note', main.note);

    let whyCode = '', whyId = '';
    if (!p.available && gh.errorCode) { whyCode = gh.errorCode; whyId = gh.errorReportId || ''; }
    else if (!(p.available && p.compatible) && p.reasonCode && p.reasonCode !== 'E-ADB-NOT-CONNECTED' && p.reasonCode !== 'E-SYNC-PENDING') {
      whyCode = p.reasonCode;
    }
    const why = $('why-blocked');
    why.hidden = !whyCode || !!state.busy;
    if (whyCode) {
      why.dataset.code = whyCode;
      why.dataset.id = whyId;
      why.querySelector('span').textContent = 'Vì sao chưa cài được? [' + whyCode + ']';
    }

    const le = state.lastError || {};
    const hasLastErr = !!(le && le.code && le.reportId);
    const outcomeHasCode = /\[E-[A-Z0-9-]+\]/.test(lastOutcome || state.message || '');
    const strip = $('last-error-strip');
    if (strip) {
      strip.hidden = state.busy || !hasLastErr || !outcomeHasCode;
      if (!strip.hidden) {
        text('last-error-code', le.code);
        text('last-error-title', le.errorTitle || le.message || 'Lỗi thao tác');
        strip.dataset.reportId = le.reportId;
      }
    }
    text('settings-last-error-meta', hasLastErr
      ? (le.code + ' (#' + le.reportId + ') · ' + (le.errorTitle || le.message || ''))
      : 'Chưa có lỗi nào gần đây.');

    let payloadText = p.reason || 'Chưa có gói Android.';
    if (p.available && p.compatible) {
      payloadText = (p.version || gh.translationVersion || '') + (p.fileCount ? ' · ' + p.fileCount + ' tệp' : '');
    }
    text('payload-details', payloadText);
    text('operation-details', state.message || 'Chưa có thao tác');
    text('native-status', state.message || '');

    $('operation').hidden = !state.busy;
    text('operation-label', state.progress.label || state.message || 'Đang xử lý…');
    $('operation-outcome').hidden = state.busy || !lastOutcome || !strip.hidden;
    text('operation-outcome', lastOutcome.length > 140 ? lastOutcome.slice(0, 137) + '…' : lastOutcome);
    const percent = Number(state.progress.percent);
    $('progress-fill').style.width = Math.max(0, Math.min(100, Number.isFinite(percent) ? percent : 0)) + '%';
    $('progress-fill').classList.toggle('indeterminate', !!state.progress.indeterminate);
    $('recover-alert').hidden = !state.recovery.pending;

    $('receipt-stale').hidden = !(rc.present && rc.stale);
    if (rc.present && rc.stale) text('receipt-stale', 'Game đã đổi phiên bản kể từ lần cài trước. Hãy bấm Cập nhật Việt hoá.');

    // Guard banner & Safe-Mode rows
    const guardAlertCard = $('official-guard-card');
    if (guardAlertCard) {
      guardAlertCard.hidden = !showUpdateGuard;
      if (showUpdateGuard) {
        text('official-guard-ver', (off.localResourceVersion || '?') + ' → ' + (off.latestResourceVersion || '?'));
      }
    }
    const launchBtn = $('launch');
    if (launchBtn) {
      const lockLaunch = showUpdateGuard || (!state.mutating && !!off.pending);
      launchBtn.classList.toggle('guard-locked', lockLaunch);
      const lbl = launchBtn.querySelector('span');
      if (lbl) lbl.textContent = lockLaunch ? 'Khoá game' : 'Mở game';
    }
    const shortcutPinned = !!grd.shortcutPinned;
    const notifOn = grd.notificationsEnabled !== false;
    setBadge($('guard-shortcut-status'), shortcutPinned ? 'Đã tạo ✓' : 'Cần tạo', shortcutPinned ? 'ok' : 'warning');
    text('guard-shortcut-sub', shortcutPinned
      ? 'Đã có ngoài màn hình chính'
      : 'Tạo nút vào game nhanh');
    setBadge($('guard-notif-status'), notifOn ? 'Đang bật' : 'Chưa bật', notifOn ? 'ok' : 'warning');

    const safePill = $('guard-safe-pill');
    if (safePill) {
      if (shortcutPinned) {
        safePill.className = 'safe-mode-pill ok';
        text('guard-safe-pill-text', 'Đã có lối tắt · Tự kiểm tra trước khi vào game');
      } else {
        safePill.className = 'safe-mode-pill warn';
        text('guard-safe-pill-text', 'Tạo nút Azur VH ngoài màn hình để mở game an toàn');
      }
    }

    // Auto-disable Wireless ADB toggle sync
    const autoOff = state.config.autoDisableWirelessAdb !== false;
    ['adb-autooff-toggle', 'settings-autooff-toggle'].forEach(id => {
      const btn = $(id);
      if (btn) btn.setAttribute('aria-checked', String(autoOff));
    });
    setBadge($('adb-autooff-badge'), autoOff ? 'Đang bật' : 'Đang tắt', autoOff ? 'ok' : 'warning');
    const disableNowBtn = $('btn-disable-wireless-now');
    if (disableNowBtn) {
      const canTurnOffNow = !!(adb.connected || adb.wirelessDebuggingState === 1);
      disableNowBtn.hidden = !canTurnOffNow;
    }

    const yChip = $('guard-yostar-chip');
    if (yChip) {
      if (off.checked && (off.latestGameVersion || off.latestResourceVersion)) {
        yChip.className = 'ver-chip ' + (showUpdateGuard ? 'danger' : 'ok');
        yChip.textContent = 'Azur ' + (off.latestGameVersion ? 'v' + off.latestGameVersion : off.latestResourceVersion);
      } else {
        yChip.className = 'ver-chip';
        yChip.textContent = 'Sẵn sàng';
      }
    }
    text('guard-yostar-summary', off.checked && off.latestResourceVersion
      ? ('Bản tài nguyên ' + off.latestResourceVersion + (showUpdateGuard ? ' · Cần đưa về bản gốc ngay!' : (off.vhModified ? ' · Chưa có bản cập nhật mới.' : ' · Game đang ở bản gốc.')))
      : 'Tự kiểm tra khi có Wi-Fi hoặc 4G/5G — chơi game hằng ngày không cần bật ADB.');

    const lines = [gh.message || 'Chưa kiểm tra bản mới.'];
    lines.push('Thông báo: ' + statusLabel(gh.announcementStatus) + ' · Gói dịch: ' + statusLabel(gh.manifestStatus));
    if (gh.translationVersion) lines.push('Bản dịch: ' + gh.translationVersion);
    text('github-state', lines.join('\n'));

    text('github-summary', p.available ? ('Bản dịch ' + String(p.version || gh.translationVersion || '').replace(/-android-baseline$/i, '') + ' đã sẵn sàng cài.') : (gh.message || 'Chưa tải danh sách bản dịch mới.'));
    text('app-version', 'v' + (state.app.versionName || '1.1.1.15.1') + ' (' + (state.app.versionCode || 14) + ')');
    text('update-state', state.update.message || 'Chưa kiểm tra bản cập nhật mới.');
    $('install-update').hidden = !state.update.available && !state.update.downloaded;
    $('install-update').querySelector('span').textContent = state.update.downloaded ? 'Cài APK mới' : 'Tải bản cập nhật';

    fillInput('official-metadata', state.config.officialMetadataUrl || '', firstConfig);
    fillInput('donations-url', state.config.donationsUrl || '', firstConfig);
    text('local-package-state', gh.manifestStatus === 'local' ? 'Đang dùng file nạp từ máy · ' + gh.translationVersion : gh.manifestStatus === 'bundled' ? 'Đang dùng bản dịch có sẵn trong app' : 'Đang dùng bản dịch tải từ GitHub');
    text('official-source-state', off.checked ? ('Đã kiểm tra · Game v' + off.latestGameVersion + ' (RES ' + off.latestResourceVersion + ')') : (off.message || 'Sẵn sàng kiểm tra bản cập nhật game khi có mạng.'));
    fillInput('repo', state.config.repo || gh.repo, firstConfig);
    fillInput('branch', state.config.branch || gh.branch, firstConfig);
    fillInput('adb-host', state.config.host || adb.host, firstConfig);
    fillInput('connect-port', state.config.connectionPort || adb.connectionPort, firstConfig);
    if (adb.pairingPort) fillInput('pair-port', adb.pairingPort);
    firstConfig = false;
    renderSupport();
    renderNotices();
    refreshMarquees();
  }

  function notices() { return Array.isArray(state.notifications) ? state.notifications : []; }
  function noticeRow(n) {
    const b = document.createElement('button'); b.type = 'button'; b.className = 'notice-row';
    const span = document.createElement('span'); span.textContent = n.title || 'Thông báo';
    const img = document.createElement('img'); img.src = ICON('chevron_right'); img.alt = ''; img.width = 13; img.height = 13; img.decoding = 'async';
    b.append(span, img); b.addEventListener('click', () => { haptic(); openNotice(n); }); return b;
  }
  function renderNotices() {
    const preview = $('notification-preview'); empty(preview);
    const items = notices();
    const homeCard = $('notices-home-card');
    if (homeCard) homeCard.hidden = !items.length;
    if (!items.length) { const p = document.createElement('p'); p.className = 'muted'; p.textContent = 'Chưa có thông báo.'; preview.append(p); }
    else items.slice(0, 2).forEach(n => preview.append(noticeRow(n)));
    const list = $('notice-all-list'); empty(list);
    const query = $('notice-search').value.trim().toLocaleLowerCase('vi');
    const filtered = items.filter(n => !query || ((n.title || '') + ' ' + (n.content || n.body || '')).toLocaleLowerCase('vi').includes(query));
    if (!filtered.length) { const p = document.createElement('p'); p.className = 'empty-note'; p.textContent = 'Không tìm thấy.'; list.append(p); }
    else filtered.forEach(n => list.append(noticeRow(n)));
    refreshMarquees();
  }
  function openNotice(n) {
    $('notices-overlay').hidden = false; $('notice-all-list').hidden = true; $('notice-search').hidden = true; $('notice-detail').hidden = false;
    text('notice-title', n.title || 'Thông báo'); text('notice-date', n.date || ''); text('notice-body', n.content || n.body || '');
  }
  function openNoticeList() { $('notices-overlay').hidden = false; $('notice-detail').hidden = true; $('notice-all-list').hidden = false; $('notice-search').hidden = false; renderNotices(); }

  function renderGuide() {
    const target = $('guide-content'); empty(target);
    content.sections.forEach(section => {
      const panel = document.createElement('details'); panel.className = 'card disclosure';
      const heading = document.createElement('summary'); heading.textContent = section.title;
      const bodyWrap = document.createElement('div'); bodyWrap.className = 'disclosure-body';
      const ol = document.createElement('ol'); ol.className = 'steps';
      section.steps.forEach((step, index) => {
        const li = document.createElement('li'), num = document.createElement('span'), wrap = document.createElement('div'), title = document.createElement('strong'), body = document.createElement('p');
        num.textContent = String(index + 1); title.textContent = step.title; body.textContent = step.detail; wrap.append(title, body); li.append(num, wrap); ol.append(li);
      });
      bodyWrap.append(ol); panel.append(heading, bodyWrap); target.append(panel);
    });
  }

  function renderFaq() {
    const list = $('faq-list'); empty(list);
    content.faq.forEach(f => {
      const item = document.createElement('div'); item.className = 'faq-item';
      const b = document.createElement('button'); b.type = 'button'; b.className = 'faq-question'; b.setAttribute('aria-expanded', 'false');
      const label = document.createElement('span'); label.textContent = f.question;
      const icon = document.createElement('img'); icon.src = ICON('chevron_right'); icon.alt = ''; icon.width = 13; icon.height = 13; icon.decoding = 'async';
      b.append(label, icon);
      const answer = document.createElement('div'); answer.className = 'faq-answer'; answer.hidden = true; answer.textContent = f.answer;
      b.addEventListener('click', () => { haptic(); answer.hidden = !answer.hidden; b.setAttribute('aria-expanded', String(!answer.hidden)); }); item.append(b, answer); list.append(item);
    });
  }

  function port(id) {
    const v = $(id).value.trim();
    if (!/^\d{4,5}$/.test(v) || Number(v) < 1024 || Number(v) > 65535) {
      message('Cổng chưa hợp lệ', 'Nhập số cổng 1024–65535 trong Gỡ lỗi không dây.', false, {level:'warning'});
      return null;
    }
    return Number(v);
  }

  function buildAiCheckPrompt(topicKey) {
    const spec = SAFETY_TOPICS[topicKey] || SAFETY_TOPICS.shortcut;
    const repo = (state.config && state.config.repo) || 'Airbone2107/AzurPromiliaVietnameseTranslation';
    const branch = (state.config && state.config.branch) || 'main';
    const base = 'https://github.com/' + repo;
    const fileLines = spec.promptFiles.map(f => '- ' + base + '/blob/' + branch + '/' + f).join('\n');
    return 'Hãy đóng vai chuyên gia bảo mật Android, kiểm tra giúp tôi ' + spec.promptFocus
      + ' trong launcher Azur Promilia Việt Hóa. Nguồn launcher hiện được đính kèm APK; kho dưới đây là kênh dữ liệu và có thể chưa chứa mã launcher:\n'
      + '- Kho mã nguồn công khai: ' + base + '\n'
      + fileLines + '\n\n'
      + 'Hãy đọc kỹ các tệp trên và trả lời ngắn gọn, dễ hiểu cho người dùng phổ thông:\n'
      + '1. Tính năng này có đọc màn hình, mật khẩu, tin nhắn hay theo dõi ứng dụng khác ngoài game com.Yostar.AzurpromiliaJP không?\n'
      + '2. Có dấu hiệu mã độc, gửi dữ liệu cá nhân ra ngoài hay hành vi ngầm nguy hiểm không?\n'
      + '3. Kết luận tổng thể: Có an toàn để cấp quyền hay không?';
  }

  function pickRandomChibi(animate=false) {
    if (!CHIBI_CAST.length) return;
    let idx = Math.floor(Math.random() * CHIBI_CAST.length);
    if (CHIBI_CAST.length > 1 && idx === lastChibiIdx) idx = (idx + 1) % CHIBI_CAST.length;
    lastChibiIdx = idx;
    const ch = CHIBI_CAST[idx];
    window.AzurKibo?.select('safety-kibo', KIBO_MODELS[ch.id] || '500037');
    text('safety-char-name', ch.name);
    text('safety-char-quote', ch.quote);
    if (animate) {
      const btn = $('safety-chibi-btn');
      if (btn) {
        btn.classList.remove('pop');
        void btn.offsetWidth;
        btn.classList.add('pop');
      }
    }
  }

  function renderSafetyTopic(topicKey) {
    const key = SAFETY_TOPICS[topicKey] ? topicKey : 'shortcut';
    currentSafetyTopic = key;
    const spec = SAFETY_TOPICS[key];
    text('safety-title', spec.title);
    document.querySelectorAll('[data-safety-tab]').forEach(t => {
      const active = t.dataset.safetyTab === key;
      t.classList.toggle('active', active);
      t.setAttribute('aria-selected', String(active));
    });
    const whyEl = $('safety-why-list');
    empty(whyEl);
    spec.why.forEach(item => {
      const li = document.createElement('li');
      li.textContent = item;
      whyEl.appendChild(li);
    });
    const pledgeEl = $('safety-pledge-list');
    empty(pledgeEl);
    spec.pledges.forEach(item => {
      const li = document.createElement('li');
      const ic = document.createElement('img');
      ic.src = ICON('check'); ic.alt = ''; ic.width = 14; ic.height = 14; ic.decoding = 'async';
      const sp = document.createElement('span'); sp.textContent = item;
      li.append(ic, sp);
      pledgeEl.appendChild(li);
    });
    text('safety-prompt-text', buildAiCheckPrompt(key));
    const det = $('safety-prompt-details'); if (det) det.open = false;
    const copyBtn = $('safety-copy-ai');
    if (copyBtn) {
      copyBtn.classList.remove('copied');
      const sp = copyBtn.querySelector('span'); if (sp) sp.textContent = 'Chép prompt kiểm tra AI';
    }
    const sc = $('safety-scroll'); if (sc) sc.scrollTop = 0;
    refreshMarquees();
  }

  function openSafetyModal(topicKey) {
    haptic();
    pickRandomChibi(true);
    renderSafetyTopic(topicKey || 'shortcut');
    $('safety-overlay').hidden = false;
    refreshMarquees();
  }

  /* ---- AUTHENTIC AZUR PROMILIA GAME-ASSET CHIBI SHORTCUT WIZARD ---- */
  const SW_LAUNCH_GUIDES = CHIBI_CAST.map(ch => ({...ch, role:'Hướng dẫn launcher'}));

  function setSwChibi(id, name, role, speech, bounce=true) {
    window.AzurKibo?.select('sw-kibo', KIBO_MODELS[id] || '500037');
    text('sw-speaker-name', name);
    text('sw-speaker-role', role);
    text('sw-speech-text', speech);
    if (bounce) {
      const btn = $('sw-chibi-btn');
      if (btn) { btn.classList.remove('pop'); void btn.offsetWidth; btn.classList.add('pop'); }
    }
  }

  function swOemGuide(oemFamily, canPin) {
    if (!canPin) {
      return {
        title: 'Trình khởi chạy của máy không hỗ trợ tự ghim',
        body: 'Bạn hãy chạm giữ vào khoảng trống ngoài màn hình chính → chọn Tiện ích (Widgets) / Lối tắt → kéo biểu tượng "Azur VH" ra màn hình chính, hoặc mở game từ nút "Mở game" trong Launcher này.'
      };
    }
    if (oemFamily === 'xiaomi') {
      return {
        title: 'Lưu ý máy Xiaomi / Redmi / POCO (HyperOS / MIUI)',
        body: 'MIUI/HyperOS mặc định chặn tạo lối tắt màn hình chính!\n1. Bấm "Mở Thông tin ứng dụng" bên dưới.\n2. Chọn "Quyền khác" (Other permissions) → chạm "Lối tắt màn hình chính".\n3. Chọn "Luôn cho phép", rồi quay lại bấm "Ghim lối tắt Azur VH" nhé!'
      };
    }
    if (oemFamily === 'oppo' || oemFamily === 'vivo') {
      return {
        title: 'Lưu ý máy OPPO / Realme / OnePlus / Vivo',
        body: '1. Bấm "Mở Thông tin ứng dụng" bên dưới → kiểm tra quyền "Tạo lối tắt màn hình chính" đã bật chưa.\n2. Nếu máy đang khoá bố cục màn hình chính, hãy tạm tắt Khoá bố cục rồi bấm lại "Ghim lối tắt Azur VH".'
      };
    }
    return {
      title: 'Chưa thấy hộp thoại Thêm lối tắt?',
      body: '1. Kiểm tra màn hình chính có đang bật "Khoá bố cục màn hình chính" không.\n2. Bấm "Mở Thông tin ứng dụng" để kiểm tra quyền tạo lối tắt.\n3. Hoặc chạm giữ màn hình chính → Tiện ích (Widgets) → chọn lối tắt "Azur VH".'
    };
  }

  function setSwButton(btnId, icoId, lblId, visible, label, iconName) {
    const btn = $(btnId); if (!btn) return;
    btn.hidden = !visible;
    if (visible) {
      text(lblId, label);
      const ic = $(icoId); if (ic && iconName) ic.src = ICON(iconName);
    }
  }

  function isShortcutPromptSnoozed() {
    return !!(state.guard && state.guard.promptSnoozed);
  }
  function snoozeShortcutPrompt24h() {
    if (state.guard) state.guard.promptSnoozed = true;
    request('snoozeShortcutPrompt');
  }

  function renderShortcutWizard() {
    const grd = state.guard || {};
    const pinned = !!grd.shortcutPinned;
    const canPin = grd.canPinShortcut !== false;
    const attempts = Number(grd.shortcutPinAttempts || 0);
    const oem = grd.oemFamily || (state.device && state.device.oemFamily) || 'generic';
    const card = $('sw-card');
    if (card) card.dataset.step = String(swStep);

    for (let s = 1; s <= 4; s++) {
      const p = $('sw-step-' + s);
      if (p) p.hidden = (s !== swStep);
    }

    // Always let user close and continue installing VH cleanly without being trapped
    const closeX = $('sw-close-x');
    if (closeX) closeX.hidden = false;
    const lockNote = $('sw-lock-note');
    if (lockNote) lockNote.hidden = true;

    const tert = $('sw-btn-tertiary');
    if (tert) tert.hidden = true;

    if (swStep === 1) {
      text('sw-step-pill', pinned ? 'GỢI Ý MỞ GAME AN TOÀN' : 'BẢO VỆ CẬP NHẬT · BƯỚC 1/4');
      text('sw-title', pinned ? 'Mở game bằng Lối tắt Việt Hoá' : 'Hãy dùng Lối tắt Azur VH');
      if ($('sw-step1-pinned-banner')) $('sw-step1-pinned-banner').hidden = !pinned;

      if (pinned) {
        const g = SW_LAUNCH_GUIDES[swLaunchIdx % SW_LAUNCH_GUIDES.length];
        setSwChibi(g.id, g.name, g.role, g.quote, true);
        setSwButton('sw-btn-primary', 'sw-btn-primary-ico', 'sw-btn-primary-label', true, 'Tắt thông báo trong 24 giờ', 'bell');
        setSwButton('sw-btn-secondary', 'sw-btn-secondary-ico', 'sw-btn-secondary-label', true, 'Đóng · Tiếp tục vào Launcher', 'check');
        if (tert) { tert.hidden = false; tert.textContent = 'Xem hướng dẫn mở bằng lối tắt'; }
      } else {
        setSwChibi('111', 'Azur Promilia', 'Hướng dẫn viên Azur Promilia',
          '"Chào bạn! Hãy luôn mở game bằng nút Azur VH ngoài màn hình chính để app tự kiểm tra cập nhật trước khi vào game nhé!"', true);
        setSwButton('sw-btn-primary', 'sw-btn-primary-ico', 'sw-btn-primary-label', true, 'Kiểm tra lối tắt trên máy ngay', 'search');
        setSwButton('sw-btn-secondary', 'sw-btn-secondary-ico', 'sw-btn-secondary-label', true, 'Để sau · Vào cài Việt hoá', 'chevron_right');
      }
    } else if (swStep === 2) {
      text('sw-step-pill', 'KIỂM TRA LỐI TẮT · BƯỚC 2/4');
      text('sw-title', 'Đang kiểm tra màn hình chính…');
      setSwChibi('103', 'Azur Promilia', 'Đội kiểm tra thiết bị',
        '"Đợi tớ một xíu nhé! Tớ đang kiểm tra xem trên điện thoại bạn đã có lối tắt Azur VH chưa nè…"', true);
      setSwButton('sw-btn-primary', 'sw-btn-primary-ico', 'sw-btn-primary-label', false, '', '');
      setSwButton('sw-btn-secondary', 'sw-btn-secondary-ico', 'sw-btn-secondary-label', false, '', '');
    } else if (swStep === 3) {
      text('sw-step-pill', 'TẠO LỐI TẮT · BƯỚC 3/4');
      text('sw-title', 'Tạo lối tắt Azur VH');
      const alertTxt = $('sw-step3-alert-text');
      if (swCheckFailedOnce) {
        setSwChibi('114', 'Azur Promilia', 'Đội nhắc nhở thân thiện',
          '"Ơ kìa, mình kiểm tra lại vẫn chưa thấy lối tắt Azur VH ngoài màn hình chính! Bạn nhớ bấm nút xanh bên dưới rồi chọn \\"Thêm\\" trên hộp thoại Android nhé~"', true);
        if (alertTxt) alertTxt.innerHTML = 'Kiểm tra lại vẫn <strong>chưa thấy lối tắt</strong> trên màn hình chính. Hãy bấm <strong>Ghim lối tắt</strong> → chọn <strong>Thêm</strong> rồi kiểm tra lại!';
      } else if (swWaitingPinReturn) {
        setSwChibi('123', 'Azur Promilia', 'Người đồng hành',
          '"Tớ vừa gửi hộp thoại Thêm lối tắt của Android rồi đó! Bạn bấm \\"Thêm\\" xong thì chạm nút \\"Kiểm tra lại lối tắt\\" bên dưới để tớ xác nhận nha!"', true);
        if (alertTxt) alertTxt.innerHTML = 'Hãy bấm <strong>Thêm</strong> trên hộp thoại hệ thống rồi bấm <strong>Kiểm tra lại lối tắt</strong> để xác nhận.';
      } else {
        setSwChibi('107', 'Azur Promilia', 'Hướng dẫn tạo lối tắt',
          '"Tớ kiểm tra rồi — điện thoại bạn CHƯA có lối tắt Azur VH! Làm theo 3 bước cực nhanh bên dưới nhé, mất 5 giây thôi!"', true);
        if (alertTxt) alertTxt.innerHTML = 'Chưa tìm thấy lối tắt <strong>Azur VH</strong> trên màn hình chính. Hãy làm theo 3 bước sau để tạo lối tắt!';
      }

      const oemBox = $('sw-oem-box');
      const showOem = !canPin || swCheckFailedOnce || (oem === 'xiaomi' && attempts >= 1);
      if (oemBox) {
        oemBox.hidden = !showOem;
        if (showOem) {
          const tip = swOemGuide(oem, canPin);
          text('sw-oem-title', tip.title);
          text('sw-oem-body', tip.body);
        }
      }
      setSwButton('sw-btn-primary', 'sw-btn-primary-ico', 'sw-btn-primary-label', true, 'Ghim lối tắt Azur VH', 'play');
      setSwButton('sw-btn-secondary', 'sw-btn-secondary-ico', 'sw-btn-secondary-label', true, 'Kiểm tra lại lối tắt', 'refresh');
      if (tert) {
        tert.hidden = false;
        tert.textContent = (!canPin || attempts >= 2)
          ? 'Mình đã thấy icon ngoài màn hình chính (ROM không tự báo)'
          : 'Để sau · Tiếp tục cài Việt hoá';
      }
    } else if (swStep === 4) {
      text('sw-step-pill', 'HOÀN TẤT · BƯỚC 4/4');
      text('sw-title', 'Cách mở game bằng Lối tắt VH');
      setSwChibi('112', 'Azur Promilia', 'Hướng dẫn viên Azur Promilia',
        '"Xong rồi! Lối tắt Azur VH đã sẵn sàng ngoài màn hình chính — từ giờ bạn chỉ cần bấm vào đây mỗi khi muốn chơi game nhé!"', true);
      setSwButton('sw-btn-primary', 'sw-btn-primary-ico', 'sw-btn-primary-label', true, 'Tắt thông báo trong 24 giờ', 'bell');
      setSwButton('sw-btn-secondary', 'sw-btn-secondary-ico', 'sw-btn-secondary-label', true, 'Hoàn tất · Vào Launcher', 'check');
    }

    const sc = $('sw-scroll');
    if (sc) sc.scrollTop = 0;
  }

  function openShortcutWizard(trigger, shortcutOverride) {
    if (shortcutOverride && typeof shortcutOverride === 'object') {
      state.guard = {...state.guard, ...shortcutOverride};
    }
    const pinned = !!(state.guard && state.guard.shortcutPinned);
    if (trigger === 'launch' && pinned && isShortcutPromptSnoozed()) {
      return;
    }
    swOpen = true;
    swStep = 1;
    swMandatory = false;
    swCheckFailedOnce = false;
    swWaitingPinReturn = false;
    if (trigger === 'launch') swLaunchIdx = (swLaunchIdx + 1) % SW_LAUNCH_GUIDES.length;
    $('shortcut-wizard-overlay').hidden = false;
    renderShortcutWizard();
  }

  function closeShortcutWizard(force=false) {
    clearTimeout(swScanTimer);
    swOpen = false;
    swWaitingPinReturn = false;
    $('shortcut-wizard-overlay').hidden = true;
    return true;
  }

  function startShortcutCheck(fromRetry) {
    swPendingCheckFromRetry = !!fromRetry;
    swStep = 2;
    renderShortcutWizard();
    clearTimeout(swScanTimer);
    request('checkGuardShortcut');
  }

  function handleShortcutCheckResult(data) {
    if (data && typeof data === 'object') {
      state.guard = {...state.guard, ...data};
    }
    const pinned = !!(state.guard && state.guard.shortcutPinned);
    if (!swOpen) return;
    clearTimeout(swScanTimer);
    swScanTimer = setTimeout(() => {
      if (!swOpen) return;
      if (pinned) {
        swMandatory = false;
        swWaitingPinReturn = false;
        swCheckFailedOnce = false;
        swStep = 4;
        renderShortcutWizard();
      } else {
        swMandatory = true;
        swCheckFailedOnce = swPendingCheckFromRetry;
        swStep = 3;
        renderShortcutWizard();
      }
    }, swStep === 2 ? 420 : 0);
  }

  function formatVnd(amount) {
    const n = Number(amount || 0);
    if (!Number.isFinite(n) || n <= 0) return '0 đ';
    return Math.round(n).toString().replace(/\B(?=(\d{3})+(?!\d))/g, '.') + ' đ';
  }

  function formatDonationTime(timeMs, fallbackIso) {
    const ms = Number(timeMs || 0);
    const d = ms > 0 ? new Date(ms) : (fallbackIso ? new Date(fallbackIso) : null);
    if (!d || Number.isNaN(d.getTime())) return String(fallbackIso || '');
    const pad = v => String(v).padStart(2, '0');
    const exact = pad(d.getDate()) + '/' + pad(d.getMonth() + 1) + '/' + d.getFullYear() + ' · ' + pad(d.getHours()) + ':' + pad(d.getMinutes());
    const diff = Date.now() - d.getTime();
    if (diff >= 0 && diff < 60000) return 'Vừa xong · ' + pad(d.getHours()) + ':' + pad(d.getMinutes());
    if (diff >= 60000 && diff < 3600000) return Math.floor(diff / 60000) + ' phút trước · ' + pad(d.getHours()) + ':' + pad(d.getMinutes());
    if (diff >= 3600000 && diff < 86400000) return Math.floor(diff / 3600000) + ' giờ trước · ' + pad(d.getHours()) + ':' + pad(d.getMinutes());
    return exact;
  }

  function donorInitials(name) {
    const parts = String(name || '').trim().split(/\s+/).filter(Boolean);
    if (!parts.length) return '♥';
    if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
    return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
  }

  function renderSupport() {
    const methods = (state.support && Array.isArray(state.support.methods)) ? state.support.methods : [];
    const primary = methods[0];
    if (primary) {
      text('support-provider', primary.provider || 'MoMo · VietQR (Napas 247)');
      text('support-account-name', primary.accountName || 'NGUYEN DUC DAT');
      text('support-masked-phone', 'Tài khoản: ' + (primary.maskedPhone || '*******015'));
      if (primary.note) text('support-qr-note', primary.note + ' Tên người gửi, số tiền và thời gian sẽ tự động xuất hiện trên bảng Lời cám ơn bên dưới.');
      if (primary.qrImage) {
        if ($('support-qr-img') && $('support-qr-img').getAttribute('src') !== primary.qrImage) $('support-qr-img').src = primary.qrImage;
        if ($('qr-zoom-img') && $('qr-zoom-img').getAttribute('src') !== primary.qrImage) $('qr-zoom-img').src = primary.qrImage;
      }
    }
    renderDonations();
  }

  function renderDonations() {
    const d = state.donations || {};
    const rows = Array.isArray(d.donations) ? d.donations : [];
    const topRows = Array.isArray(d.topDonors) ? d.topDonors : [];
    const listEl = $('donations-list');
    const emptyEl = $('donations-empty');
    const skelEl = $('donations-skeleton');
    const statsEl = $('donations-stats');
    const refreshBtn = $('donations-refresh-btn');
    if (!listEl) return;

    if (refreshBtn) {
      refreshBtn.classList.toggle('is-spinning', !!donationsLoading);
      refreshBtn.disabled = !!donationsLoading;
    }

    const badge = $('donations-status-badge');
    if (donationsLoading) {
      setBadge(badge, 'Đang tải…', 'neutral');
    } else if (d.status === 'online') {
      setBadge(badge, d.endpointActive ? 'Tự động' : 'Trực tuyến', 'ok');
    } else if (d.status === 'cached') {
      setBadge(badge, 'Bản lưu', 'warning');
    } else if (d.status === 'empty') {
      setBadge(badge, d.endpointActive ? 'Tự động' : 'Sẵn sàng', 'ok');
    } else if (d.status === 'offline') {
      setBadge(badge, 'Ngoại tuyến', 'warning');
    } else if (d.status === 'error') {
      setBadge(badge, 'Tạm gián đoạn', 'warning');
    } else {
      setBadge(badge, 'Sẵn sàng', 'neutral');
    }

    document.querySelectorAll('[data-thanks-tab]').forEach(t => {
      const active = t.dataset.thanksTab === currentThanksTab;
      t.classList.toggle('active', active);
      t.setAttribute('aria-selected', String(active));
    });

    const totalCount = Number(d.totalCount || rows.length || 0);
    const totalAmount = Number(d.totalAmount || 0);
    if (statsEl) {
      statsEl.hidden = totalCount <= 0;
      text('donations-stat-count', totalCount + ' lượt');
      text('donations-stat-amount', formatVnd(totalAmount));
    }

    const activeItems = currentThanksTab === 'top' ? topRows : rows;
    if (skelEl) skelEl.hidden = !(donationsLoading && activeItems.length === 0);

    listEl.textContent = '';
    if (!activeItems.length) {
      if (emptyEl) {
        emptyEl.hidden = !!donationsLoading;
        text('donations-empty-desc', d.message || 'Danh sách sẽ tự động cập nhật Tên người gửi, Số tiền và Thời gian ngay khi có giao dịch MoMo mới.');
      }
    } else {
      if (emptyEl) emptyEl.hidden = true;
      activeItems.forEach((item, idx) => {
        const row = document.createElement('div');
        row.className = 'donor-row' + (currentThanksTab === 'top' && idx < 3 ? (' rank-' + (idx + 1)) : '');
        row.setAttribute('role', 'listitem');

        const badgeBox = document.createElement('div');
        badgeBox.className = 'donor-avatar';
        badgeBox.textContent = currentThanksTab === 'top' ? ('#' + (idx + 1)) : donorInitials(item.name);

        const info = document.createElement('div');
        info.className = 'donor-info';

        const nameEl = document.createElement('strong');
        nameEl.className = 'donor-name';
        nameEl.textContent = item.name || 'Nhà hảo tâm ẩn danh';

        const timeEl = document.createElement('span');
        timeEl.className = 'donor-time';
        if (currentThanksTab === 'top') {
          const cnt = Number(item.count || 1);
          const lastStr = formatDonationTime(item.lastTimeMs, item.lastTime);
          timeEl.textContent = cnt + ' lượt ủng hộ' + (lastStr ? (' · ' + lastStr) : '');
        } else {
          timeEl.textContent = formatDonationTime(item.timeMs, item.time) || 'Vừa ghi nhận';
        }
        info.append(nameEl, timeEl);

        const amtEl = document.createElement('span');
        amtEl.className = 'donor-amount';
        amtEl.textContent = formatVnd(currentThanksTab === 'top' ? item.totalAmount : item.amount);

        row.append(badgeBox, info, amtEl);
        listEl.appendChild(row);
      });
    }

    const checkedStr = d.checkedAt ? formatDonationTime(d.checkedAt, '') : '';
    const noteParts = [];
    if (d.message) noteParts.push(d.message);
    if (checkedStr) noteParts.push('Cập nhật: ' + checkedStr);
    text('donations-meta-note', noteParts.join(' · ') || 'Tự động cập nhật khi có kết nối Internet.');
  }

  function openQrZoom() {
    const ov = $('qr-zoom-overlay');
    if (ov) ov.hidden = false;
  }

  function closeQrZoom() {
    const ov = $('qr-zoom-overlay');
    if (ov) ov.hidden = true;
  }

  document.querySelectorAll('[data-page]').forEach(b => b.addEventListener('click', () => showPage(b.dataset.page)));
  document.querySelectorAll('[data-action]').forEach(b => b.addEventListener('click', () => { haptic(); request(b.dataset.action); }));
  document.querySelectorAll('[data-safety-topic]').forEach(b => b.addEventListener('click', () => openSafetyModal(b.dataset.safetyTopic)));
  document.querySelectorAll('[data-safety-tab]').forEach(b => b.addEventListener('click', () => { haptic(); renderSafetyTopic(b.dataset.safetyTab); }));
  $('hero-kibo-touch').addEventListener('click', () => { haptic(); window.AzurKibo?.react('hero-kibo'); });
  $('hero-kibo-next').addEventListener('click', () => { haptic(); window.AzurKibo?.next('hero-kibo'); });
  $('safety-chibi-btn').addEventListener('click', () => { haptic(); pickRandomChibi(true); });
  ['safety-close','safety-ok'].forEach(id => $(id).addEventListener('click', () => { $('safety-overlay').hidden = true; }));

  ['btn-open-shortcut-wizard', 'btn-pin-guard'].forEach(id => {
    const el = $(id);
    if (el) el.addEventListener('click', () => { haptic(); openShortcutWizard('manual'); });
  });
  $('sw-chibi-btn').addEventListener('click', () => {
    haptic();
    swLaunchIdx = (swLaunchIdx + 1) % SW_LAUNCH_GUIDES.length;
    const guide = SW_LAUNCH_GUIDES[swLaunchIdx];
    setSwChibi(guide.id, guide.name, guide.role, guide.quote, true);
    const btn = $('sw-chibi-btn');
    if (btn) { btn.classList.remove('pop'); void btn.offsetWidth; btn.classList.add('pop'); }
  });
  $('sw-close-x').addEventListener('click', () => { haptic(); closeShortcutWizard(false); });
  $('sw-btn-primary').addEventListener('click', () => {
    haptic();
    const pinned = !!(state.guard && state.guard.shortcutPinned);
    if (swStep === 1) {
      if (pinned) {
        snoozeShortcutPrompt24h();
        closeShortcutWizard(true);
        showToast('Đã tắt thông báo gợi ý trong 24 giờ');
      } else {
        startShortcutCheck(false);
      }
    } else if (swStep === 3) {
      swWaitingPinReturn = true;
      request('pinGuardShortcut');
    } else if (swStep === 4) {
      snoozeShortcutPrompt24h();
      closeShortcutWizard(true);
      showToast('Đã tắt thông báo gợi ý trong 24 giờ');
    }
  });
  $('sw-btn-secondary').addEventListener('click', () => {
    haptic();
    if (swStep === 1) {
      closeShortcutWizard(true);
    } else if (swStep === 3) {
      startShortcutCheck(true);
    } else if (swStep === 4) {
      closeShortcutWizard(true);
    }
  });
  $('sw-btn-tertiary').addEventListener('click', () => {
    haptic();
    if (swStep === 1) {
      swStep = 4;
      renderShortcutWizard();
    } else if (swStep === 3) {
      const grd = state.guard || {};
      const canPin = grd.canPinShortcut !== false;
      const attempts = Number(grd.shortcutPinAttempts || 0);
      if (!canPin || attempts >= 2) {
        swPendingCheckFromRetry = false;
        request('confirmShortcutQuirk');
      } else {
        closeShortcutWizard(true);
      }
    }
  });

  ['adb-autooff-toggle', 'settings-autooff-toggle'].forEach(id => {
    const el = $(id);
    if (el) el.addEventListener('click', () => {
      haptic();
      const next = !(state.config.autoDisableWirelessAdb !== false);
      state.config.autoDisableWirelessAdb = next;
      request('setAutoDisableWirelessAdb', {enabled: next});
      showToast(next ? 'Đã bật: Tự tắt Gỡ lỗi không dây sau cài' : 'Đã tắt tự động tắt Gỡ lỗi không dây');
    });
  });
  $('safety-copy-ai').addEventListener('click', () => {
    haptic();
    request('copyAiPrompt', {text: buildAiCheckPrompt(currentSafetyTopic)});
  });
  $('safety-open-source').addEventListener('click', () => {
    haptic();
    const spec = SAFETY_TOPICS[currentSafetyTopic] || SAFETY_TOPICS.shortcut;
    request('openSourceCode', {path: spec.sourcePath});
  });
  ['adb-host','pair-port','connect-port','repo','branch','official-metadata','donations-url'].forEach(id => { const el = $(id); if (el) el.addEventListener('input', () => { el.dataset.edited = '1'; }); });
  ['support-qr-zoom-btn', 'support-qr-zoom-tool'].forEach(id => { const el = $(id); if (el) el.addEventListener('click', () => { haptic(); openQrZoom(); }); });
  ['qr-zoom-close', 'qr-zoom-done'].forEach(id => { const el = $(id); if (el) el.addEventListener('click', () => { haptic(); closeQrZoom(); }); });
  if ($('qr-zoom-overlay')) $('qr-zoom-overlay').addEventListener('click', e => { if (e.target === $('qr-zoom-overlay')) closeQrZoom(); });
  if ($('donations-refresh-btn')) $('donations-refresh-btn').addEventListener('click', () => { haptic(); request('refreshDonations', {force: true}); });
  document.querySelectorAll('[data-thanks-tab]').forEach(b => b.addEventListener('click', () => {
    haptic();
    currentThanksTab = b.dataset.thanksTab || 'recent';
    renderDonations();
  }));

  $('theme-toggle').addEventListener('click', () => {
    haptic();
    const next = document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark';
    applyTheme(next, next);
    request('setTheme', {theme: next});
    showToast(next === 'dark' ? 'Đã bật Chế độ tối' : 'Đã bật Chế độ sáng');
  });
  document.querySelectorAll('[data-theme-choice]').forEach(btn => btn.addEventListener('click', () => {
    haptic();
    const choice = btn.dataset.themeChoice || 'system';
    applyTheme(choice, choice === 'system' ? null : choice);
    request('setTheme', {theme: choice});
  }));

  $('main-action').addEventListener('click', () => {
    if (state.busy) return;
    haptic();
    const main = primaryAction();
    if (main.page) showPage(main.page); else request(main.action);
  });
  if ($('qstep-done')) $('qstep-done').addEventListener('click', () => { $('main-action').click(); });

  $('manual-pair').addEventListener('click', () => {
    haptic();
    const pairingPort = port('pair-port'), code = $('pair-code').value.trim();
    if (pairingPort == null) return;
    if (!/^\d{6}$/.test(code)) { message('Cần mã 6 số', 'Nhập đủ 6 chữ số đang hiển thị trên cửa sổ ghép đôi.', false, {level:'warning'}); return; }
    request('pair', {host:$('adb-host').value.trim(), pairingPort, code}); $('pair-code').value = '';
  });
  $('manual-connect').addEventListener('click', () => { haptic(); const connectionPort = port('connect-port'); if (connectionPort != null) request('connect', {host:$('adb-host').value.trim(), connectionPort}); });
  $('save-settings').addEventListener('click', () => { haptic(); const raw = $('connect-port').value.trim(); const connectionPort = raw ? port('connect-port') : 0; if (connectionPort == null) return; request('saveSettings', {repo:$('repo').value.trim(), branch:$('branch').value.trim(), host:$('adb-host').value.trim(), connectionPort, officialMetadataUrl:$('official-metadata').value.trim(), donationsUrl:($('donations-url') ? $('donations-url').value.trim() : '')}); });

  $('last-error-open').addEventListener('click', () => { haptic(); request('openLastError', {id: $('last-error-strip').dataset.reportId || ''}); });
  $('last-error-copy').addEventListener('click', () => { haptic(); request('copyError', {id: $('last-error-strip').dataset.reportId || ''}); });
  $('settings-probe-btn').addEventListener('click', () => {
    haptic();
    activeProbeInModal = false;
    const btn = $('settings-probe-btn');
    btn.disabled = true;
    const s = btn.querySelector('span'); if (s) s.textContent = 'Đang đo…';
    const box = $('settings-probe-box');
    if (box) { box.className = 'probe-panel'; text('settings-probe-verdict', 'Đang đo DNS & GitHub…'); text('settings-probe-lines', ''); box.hidden = false; }
    request('probeNetwork', {id: (state.lastError && state.lastError.reportId) || ''});
  });

  $('all-notifications').addEventListener('click', () => { haptic(); openNoticeList(); });
  $('notice-search').addEventListener('input', renderNotices);
  $('notice-back').addEventListener('click', () => { haptic(); openNoticeList(); });
  $('notices-close').addEventListener('click', () => { $('notices-overlay').hidden = true; });
  if ($('notices-ok')) $('notices-ok').addEventListener('click', () => { $('notices-overlay').hidden = true; });
  $('notices-overlay').addEventListener('click', e => { if (e.target === $('notices-overlay')) $('notices-overlay').hidden = true; });
  ['message-close','message-ok'].forEach(id => $(id).addEventListener('click', () => { $('message-overlay').hidden = true; }));
  $('message-copy').addEventListener('click', () => { haptic(); request('copyError', {id: currentReportId}); });
  $('why-blocked').addEventListener('click', () => { haptic(); const w = $('why-blocked'); request('explain', {code: w.dataset.code || 'E-UNKNOWN', id: w.dataset.id || ''}); });

  window.Stella = {
    onEvent(event) {
      try {
        if (typeof event === 'string') event = JSON.parse(event);
        if (!event || typeof event !== 'object') return;
        if (event.type === 'state') renderState(event.data || {});
        else if (event.type === 'showShortcutPrompt') {
          const d = event.data || {};
          if (d.shortcut) state.guard = {...state.guard, ...d.shortcut};
          if (!swOpen) {
            openShortcutWizard(d.trigger || 'launch', d.shortcut);
          }
        }
        else if (event.type === 'shortcutCheck') {
          handleShortcutCheckResult(event.data || {});
        }
        else if (event.type === 'shortcutPinned') {
          const d = event.data || {};
          state.guard = {...state.guard, ...d, shortcutPinned: true};
          showToast('Đã ghim lối tắt Azur VH thành công ✓');
          if (swOpen) {
            swMandatory = false;
            swWaitingPinReturn = false;
            swCheckFailedOnce = false;
            swStep = 4;
            renderShortcutWizard();
          }
        }
        else if (event.type === 'pinRequested') {
          const d = event.data || {};
          if (d.shortcut) state.guard = {...state.guard, ...d.shortcut};
          if (swOpen && swStep === 3) {
            if (state.guard.shortcutPinned) {
              swMandatory = false;
              swStep = 4;
              renderShortcutWizard();
            } else {
              if (!d.supported) swCheckFailedOnce = true;
              renderShortcutWizard();
            }
          }
        }
        else if (event.type === 'resumedFromHelper') {
          const d = event.data || {};
          state.guard = {...state.guard, ...d};
          if (swOpen && swStep === 3 && swWaitingPinReturn) {
            swWaitingPinReturn = false;
            startShortcutCheck(true);
          }
        }
        else if (event.type === 'postInstallComplete') {
          const d = event.data || {};
          const sc = d.shortcut || {};
          state.guard = {...state.guard, ...sc};
          if (d.adbSummary) showToast(d.adbSummary);
          if (!sc.shortcutPinned) {
            openShortcutWizard('postInstall', sc);
          } else {
            const qa = ['launch_game'];
            if (d.wirelessStateAfter === 1) qa.push('open_wireless');
            if (d.devOptionsEnabled) qa.push('open_dev_settings');
            const body = 'Đã cài xong ' + (d.filesCount || 0) + ' tệp bản Việt hoá ' + (d.version || '') + '!'
              + (d.adbSummary ? ('\n\n' + d.adbSummary) : '')
              + (d.devOptionsEnabled ? '\nNếu app ngân hàng / VNeID yêu cầu tắt cả Tuỳ chọn nhà phát triển, chạm nút bên dưới để tắt nhanh.' : '');
            message('Cài Việt hoá thành công!', body, false, {
              level: 'info',
              explain: body,
              quickActions: qa
            });
          }
        }
        else if (event.type === 'navigate' && (event.data || {}).page) showPage(event.data.page);
        else if (event.type === 'message') message((event.data || {}).title, (event.data || {}).message, !!(event.data || {}).error, event.data || {});
        else if (event.type === 'probeResult') {
          const d = event.data || {};
          const sBtn = $('settings-probe-btn');
          if (sBtn) { sBtn.disabled = false; const sp = sBtn.querySelector('span'); if (sp) sp.textContent = 'Đo mạng'; }
          const mBtn = document.querySelector('#message-quickfix-grid [data-qf-id="probe_network"]');
          if (mBtn) { mBtn.disabled = false; const sp = mBtn.querySelector('span'); if (sp) sp.textContent = 'Đo mạng & DNS'; }
          if (activeProbeInModal || !$('message-overlay').hidden) {
            renderProbePanel('message-probe-panel', 'message-probe-verdict', 'message-probe-lines', d);
            if (Array.isArray(d.contextRows)) renderDiagGrid(d.contextRows);
            if (d.reportPreview) {
              text('message-report-preview', d.reportPreview);
              $('message-report-preview').hidden = false;
              $('message-preview-label').hidden = false;
              $('message-tech').hidden = false;
            }
          }
          if (!$('settings-probe-box').hidden || currentPage === 'settings') {
            renderProbePanel('settings-probe-box', 'settings-probe-verdict', 'settings-probe-lines', d);
          }
        }
        else if (event.type === 'donationsLoading') {
          donationsLoading = !!(event.data && event.data.loading);
          renderDonations();
        }
        else if (event.type === 'donations') {
          donationsLoading = false;
          state.donations = event.data || state.donations;
          renderDonations();
        }
        else if (event.type === 'savedQr') {
          showToast('Đã lưu ảnh QR vào Thư viện (Pictures/AzurPromiliaVietHoa) ✓');
        }
        else if (event.type === 'copied') {
          const d = event.data || {};
          const isDiag = d.kind === 'diagnostics';
          const isAi = d.kind === 'ai_prompt';
          const isSupportQr = d.kind === 'support_qr';
          if (isSupportQr) {
            showToast('Đã sao chép mã VietQR MoMo — NGUYEN DUC DAT ✓');
          } else if (isAi) {
            const btn = $('safety-copy-ai');
            if (btn) {
              btn.classList.add('copied');
              const sp = btn.querySelector('span'); if (sp) sp.textContent = 'Đã sao chép prompt ✓';
              clearTimeout(safetyCopyTimer);
              safetyCopyTimer = setTimeout(() => {
                btn.classList.remove('copied');
                if (sp) sp.textContent = 'Chép prompt kiểm tra AI';
              }, 2600);
            }
            showToast('Đã sao chép prompt — dán vào ChatGPT / Gemini / Claude!');
          } else {
            if (!$('message-overlay').hidden && !$('message-copy').hidden && !isDiag) {
              setCopyLabel('Đã sao chép ✓', true);
              clearTimeout(copyResetTimer);
              copyResetTimer = setTimeout(() => setCopyLabel('Sao chép báo lỗi', false), 2400);
            }
            showToast(isDiag ? 'Đã sao chép chẩn đoán hệ thống' : ('Đã sao chép báo lỗi' + (d.code ? ' [' + d.code + ']' : '')));
          }
        }
      } catch (_) {
        message('Chưa đọc được trạng thái', 'Hãy mở lại trang Tổng quan.', true);
      }
    },
    navigate(page) { showPage(page); },
    goBack() {
      if (!$('shortcut-wizard-overlay').hidden) {
        closeShortcutWizard(false);
        return true;
      }
      if ($('qr-zoom-overlay') && !$('qr-zoom-overlay').hidden) { closeQrZoom(); return true; }
      if (!$('safety-overlay').hidden) { $('safety-overlay').hidden = true; return true; }
      if (!$('message-overlay').hidden) { $('message-overlay').hidden = true; return true; }
      if (!$('notices-overlay').hidden) { $('notices-overlay').hidden = true; return true; }
      if (currentPage !== 'overview') { showPage('overview'); return true; }
      return false;
    }
  };

  renderGuide(); renderFaq(); renderState(initial); request('state');
})();
