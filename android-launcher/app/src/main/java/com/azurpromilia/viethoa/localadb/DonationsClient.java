package com.azurpromilia.viethoa.localadb;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import org.json.*;
import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.Pattern;

/**
 * HTTPS-only donation feed client for the "Lời cám ơn" board.
 * Reads launcher/donations.json from the configured GitHub channel (or a custom HTTPS override),
 * optionally follows its declared Google Apps Script Web App "endpoint" for real-time MoMo updates,
 * strictly strips transfer notes to prevent spam, masks phone numbers, and caches atomically offline.
 */
final class DonationsClient {
 static final String CACHE_FILE = "donations_cache.json";
 static final long AUTO_REFRESH_TTL_MS = 60_000L;
 private static final int MAX_ITEMS = 200;
 private static final int MAX_TOP = 20;
 private static final Pattern PHONE_PATTERN = Pattern.compile("(?<!\\d)(?:\\+?84|0)[\\s.-]?\\d{2,3}[\\s.-]?\\d{3}[\\s.-]?\\d{3,4}(?!\\d)");
 private static final Pattern DIGITS_9_PLUS = Pattern.compile("(?<!\\d)\\d{9,15}(?!\\d)");

 private DonationsClient() {}

 static JSONObject emptyState(String status, String message) {
  return Store.obj(
    "status", status,
    "configured", false,
    "endpointActive", false,
    "checkedAt", 0L,
    "updatedAt", "",
    "totalCount", 0,
    "totalAmount", 0L,
    "donations", new JSONArray(),
    "topDonors", new JSONArray(),
    "message", message == null ? "" : message
  );
 }

 static JSONObject readCached(Context c) {
  try {
   File f = Store.internal(c, CACHE_FILE);
   if (Store.atomicExists(f)) {
    JSONObject cached = Store.read(f);
    if (cached.optJSONArray("donations") != null) {
     return cached;
    }
   }
  } catch (Exception ignored) {}
  return emptyState("idle", "Đang chờ tải danh sách Lời cám ơn…");
 }

 static boolean isStale(Context c) {
  JSONObject cached = readCached(c);
  long checkedAt = cached.optLong("checkedAt", 0L);
  if (checkedAt <= 0L) return true;
  String st = cached.optString("status", "");
  if ("error".equals(st) || "offline".equals(st) || "idle".equals(st)) return true;
  return (System.currentTimeMillis() - checkedAt) >= AUTO_REFRESH_TTL_MS;
 }

 static JSONObject fetchAndCache(Context c) {
  JSONObject cached = readCached(c);
  try {
   JSONObject cfg = Store.config(c);
   Store.validateConfig(cfg);
   String customUrl = cfg.optString("donations_url", "").trim();
   String repo = cfg.getString("repo");
   String branch = cfg.optString("branch", "main");

   JSONObject rawFeed;
   boolean endpointActive = false;
   boolean configured = false;
   String sourceLabel;

   if (!customUrl.isEmpty()) {
    validateHttpsEndpoint(customUrl);
    rawFeed = ChannelClient.json(appendCacheBuster(customUrl));
    endpointActive = true;
    configured = true;
    sourceLabel = "live-custom";
   } else {
    String ghUrl = "https://raw.githubusercontent.com/" + repo + "/" + URLEncoder.encode(branch, "UTF-8") + "/launcher/donations.json";
    JSONObject ghDoc = ChannelClient.json(appendCacheBuster(ghUrl));
    String endpoint = ghDoc.optString("endpoint", "").trim();
    if (!endpoint.isEmpty()) {
     configured = true;
     try {
      validateHttpsEndpoint(endpoint);
      rawFeed = ChannelClient.json(appendCacheBuster(endpoint));
      endpointActive = true;
      sourceLabel = "live-endpoint";
     } catch (Exception endpointErr) {
      DiagnosticLog.log(c, "donations", "Apps Script endpoint tạm lỗi, dùng bản dự phòng GitHub: " + Store.cleanError(endpointErr));
      rawFeed = ghDoc;
      endpointActive = false;
      sourceLabel = "github-fallback";
     }
    } else {
     rawFeed = ghDoc;
     configured = ghDoc.optBoolean("configured", false)
       || (ghDoc.optJSONArray("donations") != null && ghDoc.optJSONArray("donations").length() > 0);
     sourceLabel = "github";
    }
   }

   JSONObject normalized = normalizeFeed(rawFeed, configured, endpointActive, sourceLabel);
   try {
    Store.write(Store.internal(c, CACHE_FILE), normalized);
   } catch (Exception ignored) {}
   return normalized;
  } catch (Exception err) {
   String clean = ErrorReport.redact(Store.cleanError(err));
   DiagnosticLog.log(c, "donations", "Chưa tải được bảng Lời cám ơn: " + clean);
   boolean offline = !isNetworkOnline(c);
   boolean hasCachedRows = cached.optJSONArray("donations") != null && cached.optJSONArray("donations").length() > 0;
   try {
    JSONObject fallback = new JSONObject(cached.toString());
    fallback.put("status", hasCachedRows ? "cached" : (offline ? "offline" : "error"));
    fallback.put("message", hasCachedRows
      ? (offline ? "Đang ngoại tuyến · Hiển thị bản lưu gần nhất." : "Không làm mới được lúc này · Hiển thị bản lưu gần nhất.")
      : (offline ? "Cần kết nối Internet để tải bảng Lời cám ơn." : "Chưa tải được bảng Lời cám ơn (" + clean + ")."));
    return fallback;
   } catch (Exception ignored) {
    return emptyState(offline ? "offline" : "error", offline ? "Cần kết nối Internet để tải bảng Lời cám ơn." : "Chưa tải được bảng Lời cám ơn.");
   }
  }
 }

 private static boolean isNetworkOnline(Context c) {
  try {
   ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
   if (cm == null) return true;
   Network active = cm.getActiveNetwork();
   if (active == null) return false;
   NetworkCapabilities caps = cm.getNetworkCapabilities(active);
   return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
  } catch (Exception ignored) {
   return true;
  }
 }

 private static void validateHttpsEndpoint(String address) throws Exception {
  if (address.length() > 2048) throw new IOException("URL bảng Lời cám ơn quá dài.");
  URL u = new URL(address);
  if (!"https".equals(u.getProtocol()) || u.getUserInfo() != null || u.getRef() != null) {
   throw new IOException("URL bảng Lời cám ơn phải là HTTPS hợp lệ.");
  }
 }

 private static String appendCacheBuster(String url) {
  String sep = url.contains("?") ? "&" : "?";
  return url + sep + "t=" + System.currentTimeMillis();
 }

 private static final class Entry {
  final String id;
  final String name;
  final long amount;
  final long timeMs;
  final String timeIso;

  Entry(String id, String name, long amount, long timeMs, String timeIso) {
   this.id = id;
   this.name = name;
   this.amount = amount;
   this.timeMs = timeMs;
   this.timeIso = timeIso;
  }
 }

 private static final class DonorAgg {
  String displayName;
  long totalAmount;
  int count;
  long lastTimeMs;
  String lastTimeIso;
 }

 private static JSONObject normalizeFeed(JSONObject raw, boolean configured, boolean endpointActive, String source) throws Exception {
  JSONArray list = raw.optJSONArray("donations");
  if (list == null) list = raw.optJSONArray("items");
  if (list == null) list = new JSONArray();

  List<Entry> parsed = new ArrayList<>();
  Set<String> seenKeys = new HashSet<>();

  for (int i = 0; i < list.length(); i++) {
   JSONObject row = list.optJSONObject(i);
   if (row == null) continue;
   if (row.has("visible") && !row.optBoolean("visible", true)) continue;
   if (row.has("hidden") && row.optBoolean("hidden", false)) continue;

   long amount = parseAmount(row);
   if (amount <= 0L || amount > 10_000_000_000L) continue;

   String rawName = row.optString("name", "").trim();
   if (rawName.isEmpty()) rawName = row.optString("sender", "").trim();
   if (rawName.isEmpty()) rawName = row.optString("donor", "").trim();
   String name = sanitizeDonorName(rawName);

   long timeMs = parseTimeMs(row);
   String timeIso = timeMs > 0L ? formatIsoVn(timeMs) : row.optString("time", "").trim();

   String id = row.optString("id", "").trim();
   String dedupKey = !id.isEmpty()
     ? ("id:" + id)
     : ("k:" + name.toLowerCase(Locale.ROOT) + "|" + amount + "|" + (timeMs / 60_000L));
   if (!seenKeys.add(dedupKey)) continue;
   if (id.isEmpty()) id = Store.digest(dedupKey).substring(0, 12);

   parsed.add(new Entry(id, name, amount, timeMs, timeIso));
  }

  Collections.sort(parsed, (a, b) -> {
   int cmp = Long.compare(b.timeMs, a.timeMs);
   if (cmp != 0) return cmp;
   return b.id.compareTo(a.id);
  });

  long totalAmount = 0L;
  int totalCount = parsed.size();
  Map<String, DonorAgg> aggMap = new LinkedHashMap<>();
  for (Entry e : parsed) {
   totalAmount += e.amount;
   String key = e.name.toLowerCase(Locale.ROOT);
   DonorAgg agg = aggMap.get(key);
   if (agg == null) {
    agg = new DonorAgg();
    agg.displayName = e.name;
    agg.lastTimeMs = e.timeMs;
    agg.lastTimeIso = e.timeIso;
    aggMap.put(key, agg);
   }
   agg.totalAmount += e.amount;
   agg.count += 1;
   if (e.timeMs > agg.lastTimeMs) {
    agg.lastTimeMs = e.timeMs;
    agg.lastTimeIso = e.timeIso;
   }
  }

  // Respect server-reported totals if larger (e.g. when server returns latest 200 rows)
  int reportedCount = raw.optInt("total_count", raw.optInt("totalCount", 0));
  long reportedAmount = raw.optLong("total_amount", raw.optLong("totalAmount", 0L));
  if (reportedCount > totalCount) totalCount = reportedCount;
  if (reportedAmount > totalAmount) totalAmount = reportedAmount;

  JSONArray outDonations = new JSONArray();
  int limit = Math.min(MAX_ITEMS, parsed.size());
  for (int i = 0; i < limit; i++) {
   Entry e = parsed.get(i);
   // Explicitly ONLY name, amount, time — NEVER transfer note/message!
   outDonations.put(Store.obj(
     "id", e.id,
     "name", e.name,
     "amount", e.amount,
     "time", e.timeIso,
     "timeMs", e.timeMs
   ));
  }

  List<DonorAgg> topList = new ArrayList<>(aggMap.values());
  Collections.sort(topList, (a, b) -> {
   int cmp = Long.compare(b.totalAmount, a.totalAmount);
   if (cmp != 0) return cmp;
   return Long.compare(b.lastTimeMs, a.lastTimeMs);
  });
  JSONArray outTop = new JSONArray();
  int topLimit = Math.min(MAX_TOP, topList.size());
  for (int i = 0; i < topLimit; i++) {
   DonorAgg d = topList.get(i);
   outTop.put(Store.obj(
     "name", d.displayName,
     "totalAmount", d.totalAmount,
     "count", d.count,
     "lastTime", d.lastTimeIso,
     "lastTimeMs", d.lastTimeMs
   ));
  }

  long now = System.currentTimeMillis();
  String updatedAt = raw.optString("updated_at", raw.optString("updatedAt", "")).trim();
  if (updatedAt.isEmpty()) updatedAt = formatIsoVn(now);

  String status = outDonations.length() > 0 ? "online" : "empty";
  String message = outDonations.length() > 0
    ? (endpointActive ? "Tự động cập nhật trực tiếp từ MoMo." : "Đã đồng bộ bảng Lời cám ơn.")
    : (endpointActive
        ? "Đã kết nối nguồn tự động · Chưa có lượt ủng hộ nào được ghi nhận."
        : (configured
            ? "Chưa có lượt ủng hộ nào được ghi nhận."
            : "Bảng Lời cám ơn đã sẵn sàng · Đang chờ lượt ủng hộ đầu tiên."));

  return Store.obj(
    "status", status,
    "configured", configured,
    "endpointActive", endpointActive,
    "source", source,
    "checkedAt", now,
    "updatedAt", updatedAt,
    "totalCount", totalCount,
    "totalAmount", totalAmount,
    "donations", outDonations,
    "topDonors", outTop,
    "message", message
  );
 }

 static String sanitizeDonorName(String raw) {
  if (raw == null) return "Nhà hảo tâm ẩn danh";
  String s = raw.replaceAll("[\\p{Cntrl}]+", " ").replaceAll("\\s+", " ").trim();
  if (s.isEmpty()) return "Nhà hảo tâm ẩn danh";
  // Mask any raw phone numbers / account numbers to protect donor privacy (API 30+ compatible)
  s = maskPattern(PHONE_PATTERN, s);
  s = maskPattern(DIGITS_9_PLUS, s);
  s = s.replaceAll("\\s+", " ").trim();
  if (s.isEmpty()) return "Nhà hảo tâm ẩn danh";
  if (s.length() > 64) s = s.substring(0, 64).trim();
  return s;
 }

 private static String maskPattern(Pattern p, String input) {
  java.util.regex.Matcher m = p.matcher(input);
  StringBuffer sb = new StringBuffer();
  while (m.find()) {
   String digits = m.group().replaceAll("\\D+", "");
   String repl = digits.length() >= 3 ? ("***" + digits.substring(digits.length() - 3)) : "***";
   m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(repl));
  }
  m.appendTail(sb);
  return sb.toString();
 }

 private static long parseAmount(JSONObject row) {
  Object val = row.opt("amount");
  if (val == null) val = row.opt("value");
  if (val instanceof Number) return ((Number) val).longValue();
  if (val instanceof String) {
   String digits = ((String) val).replaceAll("[^0-9]", "");
   if (!digits.isEmpty() && digits.length() <= 11) {
    try { return Long.parseLong(digits); } catch (NumberFormatException ignored) {}
   }
  }
  return 0L;
 }

 private static long parseTimeMs(JSONObject row) {
  long ms = row.optLong("timeMs", row.optLong("time_ms", row.optLong("timestampMs", 0L)));
  if (ms > 1_000_000_000_000L) return ms;
  long tsNum = row.optLong("timestamp", 0L);
  if (tsNum > 1_000_000_000_000L) return tsNum;
  if (tsNum > 1_000_000_000L) return tsNum * 1000L;

  String text = row.optString("time", "").trim();
  if (text.isEmpty()) text = row.optString("timestamp", "").trim();
  if (text.isEmpty()) text = row.optString("date", "").trim();
  if (text.isEmpty()) text = row.optString("created_at", "").trim();
  if (text.isEmpty()) return 0L;

  // Normalize fractional seconds & timezone colon for SimpleDateFormat compatibility
  String[] patterns = {
    "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
    "yyyy-MM-dd'T'HH:mm:ssXXX",
    "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
    "yyyy-MM-dd'T'HH:mm:ss'Z'",
    "yyyy-MM-dd HH:mm:ss",
    "yyyy-MM-dd HH:mm",
    "dd/MM/yyyy HH:mm:ss",
    "dd/MM/yyyy HH:mm",
    "dd/MM/yyyy - HH:mm",
    "dd-MM-yyyy HH:mm:ss",
    "dd-MM-yyyy HH:mm",
    "yyyy-MM-dd"
  };
  TimeZone vnTz = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
  for (String p : patterns) {
   try {
    SimpleDateFormat sdf = new SimpleDateFormat(p, Locale.US);
    sdf.setLenient(false);
    sdf.setTimeZone(p.endsWith("'Z'") ? TimeZone.getTimeZone("UTC") : vnTz);
    Date d = sdf.parse(text);
    if (d != null) return d.getTime();
   } catch (Exception ignored) {}
  }
  return 0L;
 }

 private static String formatIsoVn(long ms) {
  SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US);
  sdf.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
  return sdf.format(new Date(ms));
 }
}
