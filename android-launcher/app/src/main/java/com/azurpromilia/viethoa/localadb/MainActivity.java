package com.azurpromilia.viethoa.localadb;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.*;
import android.os.*;
import android.provider.MediaStore;
import android.provider.Settings;
import android.service.quicksettings.TileService;
import android.view.*;
import android.webkit.*;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.*;
import java.io.*;
import java.util.*;

/** Trusted local HTTPS asset origin, dark/light system chrome sync, and explicit-action native bridge. */
public final class MainActivity extends Activity implements LauncherService.Listener {
 static final String EXTRA_GUARD_RESTORE = "guard_restore";
 private static final String HOST = "azur.local.invalid", HOME = "https://azur.local.invalid/index.html";
 private static final int LIGHT_BG = Color.rgb(252, 253, 254);
 private static final int LIGHT_CANVAS = Color.rgb(241, 246, 252);
 private static final int DARK_BG = Color.rgb(22, 32, 54);
 private static final int DARK_CANVAS = Color.rgb(17, 24, 41);
 private static final int DARK_NAV = Color.rgb(22, 32, 54);

 private FrameLayout container;
 private WebView web;
 private boolean loaded, autoSynced, resumed;
 private boolean pendingGuardRestoreIntent;
 private boolean pendingLaunchShortcutPrompt;
 private boolean wasStopped;
 private boolean leavingForExternalHelper;
 private String afterPermission;
 private boolean updateDialogShowing;
 private AlertDialog reconnectDialog;
 private long lastResumeDetectAt;

 private final Set<String> allowed = new HashSet<>(Arrays.asList(
   "state", "sync", "saveSettings", "setTheme", "setAutoDisableWirelessAdb", "resetChannel", "probeNetwork",
   "pair", "connect", "autoConnect", "disconnect", "disableWirelessAdb",
   "startPairingNotification", "cancelPairing", "detect", "install", "verify", "restore", "recover",
   "checkUpdate", "installUpdate", "checkOfficialUpdate", "guardRestore",
   "pinGuardShortcut", "checkGuardShortcut", "confirmShortcutQuirk", "snoozeShortcutPrompt",
   "openAppInfoSettings", "openGuardAlert",
   "openWirelessSettings", "openWifiSettings",
   "openAppNotifications", "openBatterySettings", "openUnknownSources", "launchGame", "openPlayStore",
   "copyDiagnostics", "copyError", "copyAiPrompt", "openSourceCode", "explain", "openLastError", "copyAccount", "openIssues",
   "openDeviceInfo", "openDevSettings", "importPackage", "clearLocalPackage",
   "refreshDonations", "saveQrImage", "openMomoApp"
 ));

 private boolean isDarkTheme() {
  return "dark".equals(LauncherService.resolveTheme(this, Store.theme(this)));
 }

 private GameUi.Builder dialogBuilder() {
  return new GameUi.Builder(this, isDarkTheme()
    ? android.R.style.Theme_Material_Dialog_Alert
    : android.R.style.Theme_Material_Light_Dialog_Alert);
 }

 private void applySystemChromeTheme() {
  boolean dark = isDarkTheme();
  int barBg = dark ? DARK_BG : LIGHT_BG;
  int nav = dark ? DARK_NAV : LIGHT_BG;
  int canvas = dark ? DARK_CANVAS : LIGHT_CANVAS;
  Window win = getWindow();
  if (win != null) {
   win.setStatusBarColor(barBg);
   win.setNavigationBarColor(nav);
  }
  if (container != null) container.setBackgroundColor(canvas);
  if (web != null) web.setBackgroundColor(canvas);
  if (win != null && win.peekDecorView() != null) {
   try {
    WindowInsetsController barAppearance = win.getInsetsController();
    if (barAppearance != null) {
     int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
     barAppearance.setSystemBarsAppearance(dark ? 0 : mask, mask);
    }
   } catch (Throwable ignored) {}
  }
 }

 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==7103&&result==RESULT_OK&&data!=null&&data.getData()!=null){
   Uri uri=data.getData();try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
   LauncherService.dispatch(this,"importPackage",Store.obj("uri",uri.toString()));
  }
 }
 @Override public void onCreate(Bundle saved) {
  super.onCreate(saved);
  getWindow().setDecorFitsSystemWindows(false);
  container = new FrameLayout(this);
  setContentView(container);
  applySystemChromeTheme();

  container.setOnApplyWindowInsetsListener((v, insets) -> {
   android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
   android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
   v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
   return WindowInsets.CONSUMED;
  });
  container.requestApplyInsets();

  try {
   web = new WebView(this);
  } catch (Throwable webViewError) {
   showMissingWebViewFallback(webViewError);
   return;
  }
  applySystemChromeTheme();
  web.setLayerType(View.LAYER_TYPE_HARDWARE, null);
  web.setOverScrollMode(View.OVER_SCROLL_NEVER);
  web.setVerticalScrollBarEnabled(false);
  web.setHorizontalScrollBarEnabled(false);
  container.addView(web, new FrameLayout.LayoutParams(-1, -1));

  WebView.setWebContentsDebuggingEnabled(false);
  WebSettings settings = web.getSettings();
  settings.setJavaScriptEnabled(true);
  settings.setDomStorageEnabled(false);
  settings.setAllowFileAccess(false);
  settings.setAllowContentAccess(false);
  settings.setAllowFileAccessFromFileURLs(false);
  settings.setAllowUniversalAccessFromFileURLs(false);
  settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  settings.setSupportMultipleWindows(false);
  settings.setJavaScriptCanOpenWindowsAutomatically(false);
  settings.setMediaPlaybackRequiresUserGesture(true);
  settings.setTextZoom(100);

  web.addJavascriptInterface(new NativeBridge(), "AzurNative");
  web.setWebViewClient(new WebViewClient() {
   @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return !trusted(r.getUrl()); }
   @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest request) {
    try {
     Uri uri = request.getUrl();
     if (!trusted(uri)) return denied();
     String path = uri.getPath();
     if (path == null || path.equals("/")) path = "/index.html";
     if (path.contains("..") || path.contains("\\") || !path.matches("/[A-Za-z0-9_./\\[\\]-]+")) return denied();
     String file = path.substring(1);
     String mime = file.endsWith(".html") ? "text/html"
       : file.endsWith(".css") ? "text/css"
       : file.endsWith(".js") ? "text/javascript"
       : file.endsWith(".webp") ? "image/webp"
       : file.endsWith(".png") ? "image/png"
       : file.endsWith(".svg") ? "image/svg+xml"
       : file.endsWith(".ttf") ? "font/ttf"
       : file.endsWith(".json") ? "application/json" : "text/plain";
     WebResourceResponse out = new WebResourceResponse(mime, mime.startsWith("image/") || mime.startsWith("font/") ? null : "UTF-8", getAssets().open("ui/" + file));
     out.setResponseHeaders(Collections.singletonMap("X-Content-Type-Options", "nosniff"));
     return out;
    } catch (Exception e) {
     return denied();
    }
   }
   @Override public void onReceivedSslError(WebView v, android.webkit.SslErrorHandler handler, android.net.http.SslError error) { handler.cancel(); }
   @Override public void onPageFinished(WebView v, String url) {
    if (url.equals(HOME)) {
     loaded = true;
     emitState();
     maybeAutoSync();
     consumeGuardRestoreIntent();
     maybeEmitLaunchShortcutPrompt();
    }
   }
  });
  web.setWebChromeClient(new WebChromeClient());
  web.setDownloadListener((url, userAgent, disposition, mime, length) -> showMessage("Tải bị chặn", "Chỉ tải gói qua chức năng có xác minh của launcher.", true));
  LauncherService.listen(this);
  try { UpdateNotice.schedule(this); } catch (RuntimeException ignored) {}
  try { OfficialUpdateNotice.schedule(this); } catch (RuntimeException ignored) {}
  try { ShortcutGuardHelper.upgradeExistingShortcutIfPinned(this); } catch (RuntimeException ignored) {}
  if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_GUARD_RESTORE, false)) {
   pendingGuardRestoreIntent = true;
  } else {
   pendingLaunchShortcutPrompt = true;
  }
  web.loadUrl(HOME);
 }

 @Override protected void onNewIntent(Intent intent) {
  super.onNewIntent(intent);
  setIntent(intent);
  if (intent != null && intent.getBooleanExtra(EXTRA_GUARD_RESTORE, false)) {
   pendingGuardRestoreIntent = true;
   pendingLaunchShortcutPrompt = false;
   if (loaded && resumed) consumeGuardRestoreIntent();
  } else if (intent != null && Intent.ACTION_MAIN.equals(intent.getAction())) {
   pendingLaunchShortcutPrompt = true;
   if (loaded && resumed) maybeEmitLaunchShortcutPrompt();
  }
 }

 private void showMissingWebViewFallback(Throwable err) {
  boolean dark = isDarkTheme();
  LinearLayout box = new LinearLayout(this);
  box.setOrientation(LinearLayout.VERTICAL);
  int pad = Math.round(24 * getResources().getDisplayMetrics().density);
  box.setPadding(pad, pad * 2, pad, pad);
  TextView title = new TextView(this);
  title.setText("Thiếu thành phần Android System WebView");
  title.setTextSize(20);
  title.setTextColor(dark ? Color.rgb(234, 242, 250) : Color.rgb(48, 78, 101));
  TextView body = new TextView(this);
  body.setText("\nThiết bị này đang tắt hoặc bị lỗi Android System WebView nên chưa hiển thị được giao diện launcher.\n\nCách khắc phục:\n1. Mở Google Play Store → tìm \"Android System WebView\" → Bật hoặc Cập nhật.\n2. Khởi động lại launcher.\n\nChi tiết: " + Store.cleanError(err));
  body.setTextSize(15);
  body.setTextColor(dark ? Color.rgb(155, 178, 199) : Color.rgb(87, 115, 136));
  box.addView(title);
  box.addView(body);
  container.addView(box, new FrameLayout.LayoutParams(-1, -1));
 }

 @Override public void onConfigurationChanged(Configuration newConfig) {
  super.onConfigurationChanged(newConfig);
  applySystemChromeTheme();
  if (loaded) emitState();
 }

 private static boolean trusted(Uri uri) {
  return "https".equals(uri.getScheme()) && HOST.equals(uri.getHost()) && (uri.getPort() == -1 || uri.getPort() == 443);
 }
 private static WebResourceResponse denied() {
  return new WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
 }

 private final class NativeBridge {
  @JavascriptInterface public void haptic() {
   runOnUiThread(() -> {
    if (container != null) {
     try { container.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); } catch (Throwable ignored) {}
    }
   });
  }
  @JavascriptInterface public void request(String action, String payload) {
   if (action == null || !allowed.contains(action) || payload == null || payload.length() > 65536) {
    runOnUiThread(() -> showMessage("Yêu cầu bị chặn", "Thao tác không thuộc giao diện tin cậy.", true));
    return;
   }
   try {
    JSONObject args = new JSONObject(payload);
    runOnUiThread(() -> handle(action, args));
   } catch (JSONException e) {
    runOnUiThread(() -> showMessage("Dữ liệu chưa hợp lệ", "Không đọc được yêu cầu từ giao diện.", true));
   }
  }
 }

 private void handle(String action, JSONObject args) {
  try {
   switch (action) {
    case "importPackage": {
     if(LauncherService.snapshot(this).optBoolean("busy"))throw new StellaException("E-BUSY","Hãy chờ tác vụ đang chạy hoàn tất.",null);
     Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
     startActivityForResult(picker,7103);break;
    }
    case "state": emitState(); break;
    case "setTheme": {
     String theme = Store.normalizeTheme(args.optString("theme", "system"));
     Store.saveTheme(this, theme);
     applySystemChromeTheme();
     emitState();
     break;
    }
    case "setAutoDisableWirelessAdb": {
     boolean enabled = args.optBoolean("enabled", true);
     Store.saveAutoDisableWirelessAdb(this, enabled);
     emitState();
     break;
    }
    case "probeNetwork": {
     LauncherService.probeNetwork(this, args.optString("id", ""));
     break;
    }
    case "openDeviceInfo": openDeviceInfo(); break;
    case "openDevSettings": openDevSettings(); break;
    case "openWirelessSettings": openWireless(); break;
    case "openWifiSettings": openWifi(); break;
    case "openAppNotifications": openAppNotifications(); break;
    case "openBatterySettings": openBatterySettings(); break;
    case "openUnknownSources": openUnknownSources(); break;
    case "openAppInfoSettings": openAppInfoSettings(); break;
    case "pinGuardShortcut": pinGuardShortcut(); break;
    case "checkGuardShortcut": checkGuardShortcut(); break;
    case "confirmShortcutQuirk": {
     ShortcutGuardHelper.markManualQuirkAck(this, true);
     checkGuardShortcut();
     break;
    }
    case "snoozeShortcutPrompt": {
     ShortcutGuardHelper.snoozePrompt24h(this);
     emitState();
     break;
    }
    case "openGuardAlert": {
     Intent guard = new Intent(this, GameUpdateGuardActivity.class)
       .putExtra(GameUpdateGuardActivity.EXTRA_SOURCE, "Cảnh báo cập nhật Yostar");
     startActivity(guard);
     break;
    }
    case "guardRestore": {
     startGuardRestoreFlow();
     break;
    }
    case "autoConnect":
     if (!LauncherService.isDevOptions(this)) {
      showDevModeGuideDialog();
      break;
     }
     LauncherService.dispatch(this, action, args);
     break;
    case "startPairingNotification":
     if (!LauncherService.isDevOptions(this)) {
      showDevModeGuideDialog();
      break;
     }
     if (!ErrorReport.isWifiConnected(this)) {
      JSONObject rep = ErrorReport.record(this, ErrorReport.explain(this, "E-ADB-NO-WIFI", action, LauncherService.snapshot(this)));
      event(Store.obj("type", "message", "data", ErrorReport.attach(Store.obj("title", rep.optString("errorTitle"), "message", rep.optString("message"), "error", true), rep)));
      break;
     }
     if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
      afterPermission = action;
      requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 71);
     } else {
      LauncherService.dispatch(this, action, args);
      openWireless();
     }
     break;
    case "openIssues": {
     JSONObject cfg = Store.config(this);
     Store.validateConfig(cfg);
     external("https://github.com/" + cfg.getString("repo") + "/issues");
     break;
    }
    case "openSourceCode": {
     showBundledSource(args.optString("path", ""));
     break;
    }
    case "copyAiPrompt": {
     String text = args.optString("text", "").trim();
     if (text.isEmpty() || text.length() > 8192) {
      showMessage("Chưa sao chép được", "Nội dung prompt kiểm tra chưa hợp lệ.", true);
      break;
     }
     StringBuilder review=new StringBuilder(text);java.util.LinkedHashSet<String> files=new java.util.LinkedHashSet<>();
     java.util.regex.Matcher names=java.util.regex.Pattern.compile("[A-Za-z0-9]+\\.java").matcher(text);while(names.find())files.add(names.group());
     review.append("\n\nMã nguồn thực tế đi kèm APK (kho corpus có thể chưa chứa các tệp này):\n");
     for(String name:files){try(java.io.InputStream in=getAssets().open("source/"+name)){String code=new String(Store.readAll(in,180000),java.nio.charset.StandardCharsets.UTF_8);if(review.length()+code.length()>240000)break;review.append("\n--- ").append(name).append(" ---\n").append(code);}catch(Exception ignored){}}
     clipboard("Prompt kiểm tra launcher Azur Promilia", review.toString());
     event(Store.obj("type", "copied", "data", Store.obj("ok", true, "kind", "ai_prompt")));
     break;
    }
    case "refreshDonations": {
     LauncherService.refreshDonations(this, args.optBoolean("force", true));
     break;
    }
    case "saveQrImage": {
     saveSupportQrToGallery();
     break;
    }
    case "openMomoApp": {
     openMomoApp();
     break;
    }
    case "copyAccount": {
     copySupportInfo(args);
     break;
    }
    case "copyDiagnostics": {
     JSONObject s = LauncherService.snapshot(this);
     String text = ErrorReport.buildDiagnosticsText(this, s);
     clipboard("Chẩn đoán Azur Promilia", text);
     event(Store.obj("type", "copied", "data", Store.obj("ok", true, "kind", "diagnostics")));
     break;
    }
    case "openLastError": {
     JSONObject report = ErrorReport.findReport(this, args.optString("id", ""));
     if (report == null) {
      showMessage("Chưa có lỗi nào", "Chưa có mã lỗi nào được ghi nhận gần đây.", false);
      break;
     }
     JSONObject data = Store.obj("title", report.optString("errorTitle", "Chi tiết lỗi gần nhất"), "message", report.optString("message"), "error", !"info".equals(report.optString("level")));
     event(Store.obj("type", "message", "data", ErrorReport.attach(data, report)));
     break;
    }
    case "explain": {
     String id = args.optString("id");
     JSONObject report = id.isEmpty() ? null : ErrorReport.findReport(this, id);
     if (report == null || !report.optString("code").equals(args.optString("code", report.optString("code")))) {
      report = ErrorReport.explain(this, args.optString("code", "E-UNKNOWN"), "explain", LauncherService.snapshot(this));
     }
     ErrorReport.record(this, report);
     JSONObject data = Store.obj("title", "Vì sao chưa cài được?", "message", report.optString("message"), "error", !"info".equals(report.optString("level")) && !"warning".equals(report.optString("level")));
     event(Store.obj("type", "message", "data", ErrorReport.attach(data, report)));
     break;
    }
    case "copyError": {
     String id = args.optString("id");
     String text = ErrorReport.find(this, id);
     if (text == null) {
      showMessage("Chưa có mã lỗi", "Chưa có lỗi nào được ghi nhận để sao chép.", false);
      break;
     }
     JSONObject rep = ErrorReport.findReport(this, id);
     clipboard("Báo lỗi Azur Promilia", text);
     event(Store.obj("type", "copied", "data", Store.obj("ok", true, "kind", "error", "code", rep == null ? "" : rep.optString("code"), "reportId", rep == null ? "" : rep.optString("reportId"))));
     break;
    }
    case "launchGame": {
     if (LauncherService.snapshot(this).optBoolean("busy")) throw new IOException("Hãy chờ thao tác đang chạy hoàn tất trước khi mở game.");
     Intent launch = getPackageManager().getLaunchIntentForPackage(Store.GAME);
     if (launch == null) throw new IOException("Chưa tìm thấy ứng dụng Azur Promilia Android.");
     leavingForExternalHelper = true;
     startActivity(new Intent(this, LaunchGuardActivity.class));
     break;
    }
    case "openPlayStore": {
     leavingForExternalHelper = true;
     try {
      startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + Store.GAME)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
     } catch (Exception ignored) {
      external("https://play.google.com/store/apps/details?id=" + Store.GAME);
     }
     break;
    }
    case "install":
    case "restore":
    case "recover": {
     JSONObject state = LauncherService.snapshot(this);
     if (state.optBoolean("busy")) throw new IOException("Đang có thao tác. Hãy chờ hoàn tất.");
     JSONObject g = state.optJSONObject("game");
     JSONObject p = state.optJSONObject("payload");
     if (p == null) p = state.optJSONObject("patch");
     String root = g != null ? g.optString("root", "") : "";
     String gVer = g != null ? g.optString("gameVersion", "") : "";
     String rVer = g != null ? g.optString("resourceVersion", "") : "";
     String pVer = p != null ? p.optString("version", "").replaceFirst("-android-baseline$", "") : "";
     int fCount = p != null ? p.optInt("fileCount", 0) : 0;
     StringBuilder badge = new StringBuilder("Azur Promilia JP");
     if (!gVer.isEmpty()) badge.append(" · v").append(gVer);
     if (!rVer.isEmpty()) badge.append(" · RES ").append(rVer);
     if (action.equals("install") && !pVer.isEmpty()) {
      badge.append("\nBản dịch ").append(pVer);
      if (fCount > 0) badge.append(" · ").append(fCount).append(" tệp Việt hoá");
     }

     GameUi.Builder dlg = dialogBuilder().setInfoBadge(badge.toString());
     if (action.equals("install")) {
      dlg.setEyebrow("CÀI ĐẶT VIỆT HOÁ")
        .setTitle("Cài Việt hoá Android")
        .addBullet("Chỉ áp dụng đúng gói Android khớp phiên bản và SHA-256.")
        .addBullet("Tự động sao lưu tệp gốc — có thể gỡ sạch về bản gốc 1 chạm.")
        .addBullet("Tự dừng an toàn nếu phát hiện tệp sai hoặc gói không hợp lệ.")
        .setNoteBanner("Hãy đóng hẳn Azur Promilia trước khi tiếp tục và chờ thanh tiến trình xong 100%.")
        .setPositiveButton("Bắt đầu cài", (d, w) -> LauncherService.dispatch(this, action, args));
     } else if (action.equals("restore")) {
      dlg.setEyebrow("KHÔI PHỤC DỮ LIỆU GỐC")
        .setTitle("Khôi phục bản gốc Yostar")
        .setCaution(true)
        .addBullet("Trả toàn bộ tệp đã Việt hoá về đúng SHA-256 gốc của Yostar.")
        .addBullet("Tự kiểm tra toàn vẹn trước khi ghi — không ghi đè tệp lạ.")
        .addBullet("Dùng bước này trước khi cập nhật bản game lớn để tránh lỗi.")
        .setNoteBanner("Hãy đóng hẳn Azur Promilia và không tắt ứng dụng trong lúc khôi phục.")
        .setPositiveButton("Khôi phục gốc", (d, w) -> LauncherService.dispatch(this, action, args));
     } else {
      dlg.setEyebrow("PHỤC HỒI AN TOÀN")
        .setTitle("Phục hồi phiên gián đoạn")
        .setCaution(true)
        .addBullet("Đọc nhật ký giao dịch gần nhất trên chính thiết bị này.")
        .addBullet("Đưa dữ liệu game về trạng thái nhất quán và đối chiếu lại SHA-256.")
        .setNoteBanner("Đóng game trước khi chạy phục hồi và chờ hoàn tất.")
        .setPositiveButton("Phục hồi ngay", (d, w) -> LauncherService.dispatch(this, action, args));
     }
     if (!root.isEmpty()) dlg.setFootnote("Thư mục game: " + root);
     dlg.setNegativeButton("Để sau", null).show();
     break;
    }
    case "installUpdate": installUpdate(); break;
    default: LauncherService.dispatch(this, action, args);
   }
  } catch (Exception e) {
   showMessage("Chưa thực hiện được", Store.cleanError(e), true, action, e);
  }
 }

 private void installUpdate() throws Exception {
  JSONObject state = LauncherService.snapshot(this);
  if (state.optBoolean("busy")) throw new IOException("Hãy chờ thao tác đang chạy.");
  File apk = new File(getCacheDir(), "updates/update.apk"), metadata = Store.internal(this, "pending_update.json");
  PackageInfo current = getPackageManager().getPackageInfo(Store.APP, 0);
  boolean needsDownload = !apk.isFile() || !metadata.isFile();
  if (!needsDownload) {
   try {
    JSONObject meta = Store.read(metadata);
    if (meta.optLong("version_code", 0) <= current.getLongVersionCode() || !Store.hash(apk).equalsIgnoreCase(meta.optString("sha256"))) {
     needsDownload = true;
    }
   } catch (Exception e) {
    needsDownload = true;
   }
  }
  if (needsDownload) {
   try { apk.delete(); } catch (Exception ignored) {}
   try { metadata.delete(); } catch (Exception ignored) {}
   LauncherService.dispatch(this, "prepareUpdate", new JSONObject());
   return;
  }
  try {
   ChannelClient.verifyApk(this, apk, Store.read(metadata));
  } catch (Exception e) {
   try { apk.delete(); } catch (Exception ignored) {}
   try { metadata.delete(); } catch (Exception ignored) {}
   throw e;
  }
  if (!getPackageManager().canRequestPackageInstalls()) {
   JSONObject rep = ErrorReport.record(this, ErrorReport.explain(this, "E-APK-INSTALL-PERMISSION", "installUpdate", state));
   event(Store.obj("type", "message", "data", ErrorReport.attach(Store.obj("title", rep.optString("errorTitle"), "message", rep.optString("message"), "error", false), rep)));
   return;
  }
  dialogBuilder()
    .setEyebrow("CẬP NHẬT LAUNCHER")
    .setTitle("Mở trình cài đặt Android")
    .addBullet("APK đã xác minh đúng ứng dụng Local ADB và cùng chữ ký số.")
    .addBullet("Dữ liệu và lối tắt hiện tại sẽ được giữ nguyên sau khi cập nhật.")
    .setNoteBanner("Android sẽ hiển thị hộp thoại hệ thống để bạn tự xác nhận cài đặt.")
    .setNegativeButton("Để sau", null)
    .setPositiveButton("Mở trình cài đặt", (d, w) -> {
     Uri uri = Uri.parse("content://" + Store.APP + ".updates/update.apk");
     Intent install = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
     leavingForExternalHelper = true;
     startActivity(install);
    })
    .show();
 }

 private void showBundledSource(String path) {
  String name=path.substring(path.lastIndexOf('/')+1);
  if(!name.matches("[A-Za-z0-9]+\\.java")){showMessage("Mã nguồn launcher", "Mã Java của APK được đính kèm cục bộ. Chọn một chức năng cụ thể để xem nguồn.", false);return;}
  try(java.io.InputStream in=getAssets().open("source/"+name)){
   android.widget.TextView text = new android.widget.TextView(this);
   text.setText(new String(Store.readAll(in, 1048576), java.nio.charset.StandardCharsets.UTF_8));
   text.setTextSize(10.8f);
   text.setTypeface(android.graphics.Typeface.MONOSPACE);
   text.setTextColor(isDarkTheme() ? android.graphics.Color.rgb(218, 232, 248) : android.graphics.Color.rgb(26, 42, 68));
   text.setTextIsSelectable(true);
   int pad = GameUi.dp(this, 12);
   text.setPadding(pad, pad, pad, pad);
   android.graphics.drawable.GradientDrawable codeBg = new android.graphics.drawable.GradientDrawable();
   codeBg.setColor(isDarkTheme() ? android.graphics.Color.rgb(14, 22, 38) : android.graphics.Color.rgb(240, 245, 252));
   codeBg.setCornerRadius(GameUi.dp(this, 10));
   codeBg.setStroke(GameUi.dp(this, 1), isDarkTheme() ? android.graphics.Color.rgb(44, 66, 102) : android.graphics.Color.rgb(206, 220, 238));
   text.setBackground(codeBg);
   dialogBuilder()
     .setEyebrow("MÃ NGUỒN ĐÍNH KÈM APK")
     .setTitle(name)
     .setView(text)
     .setPositiveButton("Đóng", null)
     .show();
  }catch(Exception e){showMessage("Chưa đọc được mã nguồn",Store.cleanError(e),true);}
 }

 private void openWireless() {
  String settingsPackage = "com.android.settings";
  Intent direct = new Intent("android.settings.WIRELESS_DEBUGGING_SETTINGS").setPackage(settingsPackage);
  if (tryOpenSettings(direct)) return;

  // Some Xiaomi/HyperOS ROMs crash in Settings when handling the Wireless debugging tile shortcut.
  String oem = ErrorReport.oemFamily();
  if (!"xiaomi".equals(oem)) {
   Intent tile = new Intent(TileService.ACTION_QS_TILE_PREFERENCES)
     .setPackage(settingsPackage)
     .putExtra(Intent.EXTRA_COMPONENT_NAME, new ComponentName(settingsPackage,
       "com.android.settings.development.qstile.DevelopmentTiles$WirelessDebugging"));
   if (tryOpenSettings(tile)) return;
  }

  String highlightKey = ":settings:fragment_args_key";
  String wirelessPreference = "toggle_adb_wireless";
  Bundle fragmentArgs = new Bundle();
  fragmentArgs.putString(highlightKey, wirelessPreference);
  Intent developerOptions = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
    .putExtra(highlightKey, wirelessPreference)
    .putExtra(":settings:show_fragment_args", fragmentArgs);
  if (tryOpenSettings(developerOptions)) return;

  String guide = "Vào Cài đặt → Tuỳ chọn nhà phát triển → Gỡ lỗi không dây.";
  dialogBuilder()
    .setEyebrow("KẾT NỐI LOCAL ADB")
    .setTitle("Mở Gỡ lỗi không dây")
    .setMessage(guide)
    .setNoteBanner("Bật công tắc Gỡ lỗi không dây rồi quay lại launcher để tự kết nối.")
    .setPositiveButton("Mở Cài đặt", (dialog, which) -> {
     if (!tryOpenSettings(new Intent(Settings.ACTION_SETTINGS))) {
      showMessage("Mở Gỡ lỗi không dây", guide, false);
     }
    })
    .setNegativeButton("Đóng", null)
    .show();
 }

 private void openWifi() {
  if (tryOpenSettings(new Intent(Settings.ACTION_WIFI_SETTINGS))) return;
  if (tryOpenSettings(new Intent(Settings.ACTION_WIRELESS_SETTINGS))) return;
  if (tryOpenSettings(new Intent(Settings.ACTION_SETTINGS))) return;
  showMessage("Mở cài đặt Wi-Fi", "Vào Cài đặt Android → Wi-Fi và kết nối vào mạng Wi-Fi.", false);
 }

 private void openAppNotifications() {
  Intent notif = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
  if (tryOpenSettings(notif)) return;
  Intent details = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
  if (tryOpenSettings(details)) return;
  tryOpenSettings(new Intent(Settings.ACTION_SETTINGS));
 }

 private void openBatterySettings() {
  Intent opt = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
  if (tryOpenSettings(opt)) return;
  Intent details = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
  if (tryOpenSettings(details)) return;
  tryOpenSettings(new Intent(Settings.ACTION_SETTINGS));
 }

 private void openUnknownSources() {
  Intent unk = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()));
  if (tryOpenSettings(unk)) return;
  Intent details = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
  tryOpenSettings(details);
 }

 private void openAppInfoSettings() {
  Intent details = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
  if (tryOpenSettings(details)) return;
  tryOpenSettings(new Intent(Settings.ACTION_SETTINGS));
 }

 private void pinGuardShortcut() {
  boolean supported = ShortcutGuardHelper.isPinSupported(this);
  boolean requested = false;
  if (supported) {
   leavingForExternalHelper = true;
   requested = ShortcutGuardHelper.requestPin(this);
  }
  JSONObject st = ShortcutGuardHelper.statusJson(this);
  event(Store.obj("type", "pinRequested", "data", Store.obj("supported", supported, "requested", requested, "shortcut", st)));
  emitState();
 }

 private void checkGuardShortcut() {
  ShortcutGuardHelper.upgradeExistingShortcutIfPinned(this);
  JSONObject st = ShortcutGuardHelper.statusJson(this);
  event(Store.obj("type", "shortcutCheck", "data", st));
  emitState();
 }

 private void maybeEmitLaunchShortcutPrompt() {
  if (!loaded || !resumed || pendingGuardRestoreIntent) return;
  JSONObject snap = LauncherService.snapshot(this);
  if (snap.optBoolean("busy")) return;
  JSONObject adbObj = snap.optJSONObject("adb");
  JSONObject np = adbObj != null ? adbObj.optJSONObject("notificationPairing") : null;
  if (np != null && np.optBoolean("active")) return;
  JSONObject off = snap.optJSONObject("officialUpdate");
  if (off != null && off.optBoolean("needsRestore")) return;
  pendingLaunchShortcutPrompt = false;
  ShortcutGuardHelper.upgradeExistingShortcutIfPinned(this);
  event(Store.obj("type", "showShortcutPrompt", "data", Store.obj(
    "trigger", "launch",
    "shortcut", ShortcutGuardHelper.statusJson(this)
  )));
 }

 private void startGuardRestoreFlow() {
  JSONObject snap = LauncherService.snapshot(this);
  if (snap.optBoolean("busy")) {
   showMessage("Đang có thao tác", "Hãy chờ thao tác hiện tại hoàn tất rồi thử lại.", false);
   return;
  }
  JSONObject adbObj = snap.optJSONObject("adb");
  boolean connected = adbObj != null && adbObj.optBoolean("connected");
  boolean hasId = adbObj != null && adbObj.optBoolean("hasIdentity");
  if (!connected) {
   if (!LauncherService.isDevOptions(this)) {
    showDevModeGuideDialog();
    return;
   }
   if (!ErrorReport.isWifiConnected(this)) {
    JSONObject rep = ErrorReport.record(this, ErrorReport.explain(this, "E-ADB-NO-WIFI", "guardRestore", snap));
    event(Store.obj("type", "message", "data", ErrorReport.attach(Store.obj("title", rep.optString("errorTitle"), "message", rep.optString("message"), "error", true), rep)));
    return;
   }
   if (!hasId) {
    navigateWeb("adb");
    showMessage("Cần ghép đôi Local ADB 1 lần", "Để đóng Azur Promilia và khôi phục dữ liệu gốc an toàn, hãy ghép đôi Local ADB trên máy (chỉ làm 1 lần duy nhất).", false);
    return;
   }
  }
  navigateWeb("overview");
  LauncherService.dispatch(this, "guardRestore", new JSONObject());
 }

 private void consumeGuardRestoreIntent() {
  if (!pendingGuardRestoreIntent || !loaded || !resumed) return;
  pendingGuardRestoreIntent = false;
  startGuardRestoreFlow();
 }

 private boolean tryOpenSettings(Intent intent) {
  try {
   leavingForExternalHelper = true;
   startActivity(intent);
   return true;
  } catch (ActivityNotFoundException | SecurityException ignored) {
   leavingForExternalHelper = false;
   return false;
  }
 }

 private void showWirelessReconnectPrompt() {
  if (!resumed || isFinishing()) return;
  if (reconnectDialog != null && reconnectDialog.isShowing()) return;
  reconnectDialog = dialogBuilder()
    .setEyebrow("KẾT NỐI NHANH LOCAL ADB")
    .setTitle("Bật Gỡ lỗi không dây")
    .addBullet("Máy đã ghép đôi sẵn — KHÔNG cần nhập lại mã 6 số.")
    .addBullet("Mở Gỡ lỗi không dây rồi gạt Bật (hoặc tắt rồi bật lại).")
    .setNoteBanner("Launcher đang tự dò cổng ngầm và sẽ kết nối ngay khi bạn bật.")
    .setPositiveButton("Mở Gỡ lỗi không dây", (d, w) -> openWireless())
    .setNegativeButton("Đợi tại đây", null)
    .create();
  reconnectDialog.show();
 }

 private void navigateWeb(String page) {
  if (web != null && loaded) {
   web.evaluateJavascript("window.Stella&&window.Stella.navigate(" + JSONObject.quote(page) + ")", null);
  }
 }

 private void external(String url) throws Exception {
  Uri uri = Uri.parse(url);
  if (!"https".equals(uri.getScheme()) || uri.getHost() == null) throw new IOException("Liên kết không hợp lệ.");
  leavingForExternalHelper = true;
  startActivity(new Intent(Intent.ACTION_VIEW, uri));
 }
 private void clipboard(String label, String text) {
  ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
  if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(label, text));
 }
 private void maybeAutoSync() {
  if (!loaded || !resumed || autoSynced) return;
  try {
   JSONObject snapshot = LauncherService.snapshot(this);
   if (!snapshot.optBoolean("busy")) {
    LauncherService.dispatch(this, "sync", new JSONObject());
    autoSynced = true;
   }
  } catch (RuntimeException error) {
   showMessage("Chưa đồng bộ tự động", "Hãy mở ứng dụng và bấm Đồng bộ GitHub để thử lại.", true, "sync", error);
  }
 }
 private void emitState() { event(Store.obj("type", "state", "data", LauncherService.snapshot(this))); }
 private void showMessage(String title, String message, boolean error) { showMessage(title, message, error, null, null); }
 private void showMessage(String title, String message, boolean error, String action, Throwable cause) {
  JSONObject data = Store.obj("title", title, "message", message, "error", error);
  if (error) ErrorReport.attach(data, ErrorReport.record(this, ErrorReport.build(this, action, title, message, cause, null, LauncherService.snapshot(this))));
  event(Store.obj("type", "message", "data", data));
 }

 @Override public void event(JSONObject e) {
  runOnUiThread(() -> {
   String type = e.optString("type");
   if ("openWirelessForReconnect".equals(type)) {
    showWirelessReconnectPrompt();
    return;
   }
   if ("updatePrepared".equals(type)) {
    if (resumed && !isFinishing()) {
     try { installUpdate(); } catch (Exception ex) { showMessage("Chưa thực hiện được", Store.cleanError(ex), true, "installUpdate", ex); }
    }
    return;
   }
   if (web != null && loaded) {
    web.evaluateJavascript("window.Stella&&window.Stella.onEvent(JSON.parse(" + JSONObject.quote(e.toString()) + "))", null);
   }
   if ("state".equals(type)) {
    JSONObject s = e.optJSONObject("data");
    if (s != null) {
     JSONObject adbObj = s.optJSONObject("adb");
     if (adbObj != null && adbObj.optBoolean("connected") && reconnectDialog != null && reconnectDialog.isShowing()) {
      try { reconnectDialog.dismiss(); } catch (Exception ignored) {}
      reconnectDialog = null;
     }
     JSONObject g = s.optJSONObject("github"), r = s.optJSONObject("receipt");
     if (g != null && "online".equals(g.optString("releaseStatus")) && "none".equals(g.optString("launcherStatus"))) {
      LauncherUpdateNotice.clearIfCurrent(this, g.optString("repo") + "/" + g.optString("branch"));
     }
     if (g != null && "online".equals(g.optString("releaseStatus")) && g.optJSONObject("launcherUpdate") != null) {
      LauncherUpdateNotice.observe(this, g.optString("repo") + "/" + g.optString("branch"), g.optJSONObject("launcherUpdate"), g.optString("releaseNotes"), false);
     }
     if (g != null && "online".equals(g.optString("releaseStatus")) && "none".equals(g.optString("manifestStatus"))) {
      UpdateNotice.clearIfCurrent(this, g.optString("repo") + "/" + g.optString("branch"));
     }
     if (g != null && "online".equals(g.optString("releaseStatus")) && "available".equals(g.optString("manifestStatus"))) {
      UpdateNotice.observe(this, g.optString("repo") + "/" + g.optString("branch"), g.optString("translationVersion"), g.optString("releaseNotes"), r != null && r.optBoolean("present") ? r.optString("version") : UpdateNotice.installed(this), false);
     }
    }
    showUpdateNotice();
   }
  });
 }

 private void showUpdateNotice() {
  if (!resumed || !loaded || updateDialogShowing) return;
  String[] notice = UpdateNotice.pending(this);
  if (notice == null) {
   showLauncherUpdateNotice();
   return;
  }
  updateDialogShowing = true;
  ReleaseNoticeDialog.builder(this, false, notice[0], notice[1], isDarkTheme())
    .setPositiveButton("Xem & Cập nhật", (d, w) -> {
     UpdateNotice.dismiss(this, notice[0]);
     navigateWeb("overview");
    })
    .setNegativeButton("Đóng", (d, w) -> UpdateNotice.dismiss(this, notice[0]))
    .setNeutralButton("Tắt trong 24 giờ", (d, w) -> UpdateNotice.snooze(this))
    .setOnCancelListener(d -> UpdateNotice.dismiss(this, notice[0]))
    .setOnDismissListener(d -> {
     updateDialogShowing = false;
     showLauncherUpdateNotice();
    })
    .show();
 }

 private void showLauncherUpdateNotice() {
  if (!resumed || !loaded || updateDialogShowing) return;
  String[] notice = LauncherUpdateNotice.pending(this);
  if (notice == null) return;
  long code = Long.parseLong(notice[2]);
  updateDialogShowing = true;
  ReleaseNoticeDialog.builder(this, true, notice[0], notice[1], isDarkTheme())
    .setPositiveButton("Cập nhật ngay", (d, w) -> {
     LauncherUpdateNotice.dismiss(this, code);
     navigateWeb("settings");
     try { installUpdate(); } catch (Exception e) { showMessage("Chưa thực hiện được", Store.cleanError(e), true, "installUpdate", e); }
    })
    .setNegativeButton("Đóng", (d, w) -> LauncherUpdateNotice.dismiss(this, code))
    .setNeutralButton("Tắt trong 24 giờ", (d, w) -> LauncherUpdateNotice.snooze(this))
    .setOnCancelListener(d -> LauncherUpdateNotice.dismiss(this, code))
    .setOnDismissListener(d -> updateDialogShowing = false)
    .show();
 }

 private void offerUpdateNotifications() {
  if (Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return;
  android.content.SharedPreferences p = getSharedPreferences("translation_notice", MODE_PRIVATE);
  if (p.getBoolean("permission_offered", false)) return;
  p.edit().putBoolean("permission_offered", true).apply();
  dialogBuilder()
    .setEyebrow("THÔNG BÁO CẬP NHẬT")
    .setTitle("Nhận tin bản Việt hoá mới")
    .addBullet("Báo ngay khi có bản dịch mới hoặc cảnh báo game sắp cập nhật.")
    .addBullet("Hoạt động gọn nhẹ, không gửi quảng cáo hay thông báo rác.")
    .setNegativeButton("Để sau", null)
    .setPositiveButton("Cho phép", (d, w) -> requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 72))
    .show();
 }

 @Override protected void onResume() {
  super.onResume();
  resumed = true;
  boolean returnedFromBg = wasStopped;
  boolean fromHelper = leavingForExternalHelper;
  wasStopped = false;
  leavingForExternalHelper = false;
  applySystemChromeTheme();
  LauncherService.listen(this);
  if (loaded) {
   emitState();
   maybeAutoSync();
   maybeAutoRedetectGame();
   showUpdateNotice();
   consumeGuardRestoreIntent();
   if (fromHelper) {
    event(Store.obj("type", "resumedFromHelper", "data", ShortcutGuardHelper.statusJson(this)));
   } else if (pendingLaunchShortcutPrompt || returnedFromBg) {
    pendingLaunchShortcutPrompt = true;
    maybeEmitLaunchShortcutPrompt();
   }
  }
  new Handler(Looper.getMainLooper()).postDelayed(() -> {
   if (resumed && !updateDialogShowing) offerUpdateNotifications();
  }, 1200);
 }

 @Override protected void onStop() {
  wasStopped = true;
  super.onStop();
 }

 private void maybeAutoRedetectGame() {
  long now = SystemClock.elapsedRealtime();
  if (now - lastResumeDetectAt < 3500L) return;
  try {
   JSONObject s = LauncherService.snapshot(this);
   if (s.optBoolean("busy")) return;
   JSONObject adb = s.optJSONObject("adb");
   if (adb == null || !adb.optBoolean("connected")) return;
   JSONObject pl = s.optJSONObject("payload");
   String rc = pl == null ? "" : pl.optString("reasonCode", "");
   if ("E-PKG-MISMATCH".equals(rc) || "E-GAME-NO-DATA".equals(rc) || "E-GAME-INCOMPLETE".equals(rc) || "E-GAME-VERSION".equals(rc)) {
    lastResumeDetectAt = now;
    LauncherService.dispatch(this, "detect", new JSONObject());
   }
  } catch (Exception ignored) {}
 }

 @Override protected void onPause() {
  resumed = false;
  super.onPause();
 }

 @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] grants) {
  super.onRequestPermissionsResult(request, permissions, grants);
  if (request == 71) {
   String action = afterPermission;
   afterPermission = null;
   if (grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED && action != null) {
    LauncherService.dispatch(this, action, new JSONObject());
    if ("startPairingNotification".equals(action)) openWireless();
   } else {
    JSONObject rep = ErrorReport.record(this, ErrorReport.explain(this, "E-NOTIF-PERMISSION", "startPairingNotification", LauncherService.snapshot(this)));
    event(Store.obj("type", "message", "data", ErrorReport.attach(Store.obj("title", rep.optString("errorTitle"), "message", rep.optString("message"), "error", false), rep)));
   }
  }
 }

 @Override public void onBackPressed() {
  if (web == null || !loaded) {
   super.onBackPressed();
   return;
  }
  web.evaluateJavascript("window.Stella?window.Stella.goBack():false", result -> {
   if (!"true".equals(result)) finish();
  });
 }

 @Override protected void onDestroy() {
  if (reconnectDialog != null && reconnectDialog.isShowing()) {
   try { reconnectDialog.dismiss(); } catch (Exception ignored) {}
  }
  LauncherService.unlisten(this);
  if (web != null) {
   web.removeJavascriptInterface("AzurNative");
   web.destroy();
   web = null;
  }
  super.onDestroy();
 }

 private void openDeviceInfo() {
  String[] actions = new String[]{Settings.ACTION_DEVICE_INFO_SETTINGS, "android.settings.DEVICE_INFO_SETTINGS", Settings.ACTION_SETTINGS};
  for (String action : actions) {
   if (tryOpenSettings(new Intent(action))) return;
  }
  showMessage("Mở Cài đặt", "Hãy mở Cài đặt hệ thống → Thông tin điện thoại để chạm 7 lần bật Chế độ nhà phát triển.", false);
 }

 private void openDevSettings() {
  String[] actions = new String[]{Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, "android.settings.APPLICATION_DEVELOPMENT_SETTINGS", Settings.ACTION_SETTINGS};
  for (String action : actions) {
   if (tryOpenSettings(new Intent(action))) return;
  }
  showMessage("Mở Tuỳ chọn nhà phát triển", "Hãy mở Cài đặt → Tuỳ chọn nhà phát triển.", false);
 }

 private void showDevModeGuideDialog() {
  String oem = ErrorReport.oemFamily();
  String oemHint;
  if ("xiaomi".equals(oem)) {
   oemHint = "1. Bấm \"Mở Thông tin điện thoại\".\n2. Chạm liên tiếp 7 lần vào \"Phiên bản OS / HyperOS / MIUI\".\n3. Trong Tuỳ chọn nhà phát triển, nhớ bật thêm \"Gỡ lỗi USB (Cài đặt bảo mật)\".";
  } else if ("samsung".equals(oem)) {
   oemHint = "1. Bấm \"Mở Thông tin điện thoại\" → chọn \"Thông tin phần mềm\".\n2. Chạm liên tiếp 7 lần vào \"Số hiệu bản tạo\".\n3. Nếu mục Gỡ lỗi không dây bị mờ (One UI 6+), vào Cài đặt → Bảo mật & quyền riêng tư → tạm tắt \"Trình tự động chặn\" (Auto Blocker).";
  } else if ("oppo".equals(oem)) {
   oemHint = "1. Bấm \"Mở Thông tin điện thoại\" → chọn \"Phiên bản\" (Version).\n2. Chạm liên tiếp 7 lần vào \"Số bản dựng\" (Build number).\n3. Trong Tuỳ chọn nhà phát triển, cuộn xuống cuối và BẬT \"Tắt giám sát quyền\".";
  } else if ("vivo".equals(oem)) {
   oemHint = "1. Bấm \"Mở Thông tin điện thoại\" → chọn \"Thông tin phần mềm\".\n2. Chạm liên tiếp 7 lần vào \"Số bản dựng\".\n3. Quay lại Hệ thống → Tuỳ chọn nhà phát triển → bật Gỡ lỗi không dây.";
  } else if ("nubia".equals(oem)) {
   oemHint = "1. Bấm \"Mở Thông tin điện thoại\" → chạm liên tiếp 7 lần vào \"Số bản dựng\" (Build number).\n2. Vào Cài đặt → Hệ thống & cập nhật → Tuỳ chọn nhà phát triển → bật \"Gỡ lỗi không dây\".\n3. Giữ Wi-Fi bật ổn định và chọn Pin \"Không hạn chế\" cho launcher nếu bị ngắt khi ẩn app.";
  } else {
   oemHint = "1. Bấm \"Mở Thông tin điện thoại\" bên dưới.\n2. Tìm dòng \"Số bản dựng\" (Build Number) hoặc \"Phiên bản phần mềm\".\n3. Chạm liên tiếp 7 lần cho đến khi máy báo \"Bạn đã là nhà phát triển!\".";
  }
  GameUi.Builder devDlg = dialogBuilder()
    .setEyebrow("HƯỚNG DẪN BẬT 1 LẦN")
    .setTitle("Chưa bật Tuỳ chọn nhà phát triển")
    .setMessage("Kích hoạt Chế độ nhà phát triển để dùng Gỡ lỗi không dây (chỉ cần làm 1 lần duy nhất):");
  for (String step : oemHint.split("\n")) devDlg.addBullet(step);
  devDlg
    .setNoteBanner("Bật xong hãy quay lại ứng dụng này để kết nối ngay.")
    .setPositiveButton("Mở Thông tin điện thoại", (d, w) -> openDeviceInfo())
    .setNeutralButton("Mở Cài đặt", (d, w) -> tryOpenSettings(new Intent(Settings.ACTION_SETTINGS)))
    .setNegativeButton("Đóng", null)
    .show();
 }

 private void saveSupportQrToGallery() {
  new Thread(() -> {
   Uri inserted = null;
   try {
    String fileName = "AzurPromilia_MoMo_VietQR.png";
    ContentValues values = new ContentValues();
    values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
    values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
    values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AzurPromiliaVietHoa");
    values.put(MediaStore.Images.Media.IS_PENDING, 1);

    ContentResolver resolver = getContentResolver();
    inserted = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
    if (inserted == null) throw new IOException("Không tạo được ảnh trong Thư viện.");
    try (InputStream in = getAssets().open("ui/support/momo_qr.png");
         OutputStream out = resolver.openOutputStream(inserted)) {
     if (out == null) throw new IOException("Không mở được luồng ghi Thư viện.");
     Store.copy(in, out);
    }
    ContentValues ready = new ContentValues();
    ready.put(MediaStore.Images.Media.IS_PENDING, 0);
    resolver.update(inserted, ready, null, null);
    runOnUiThread(() -> event(Store.obj("type", "savedQr", "data", Store.obj("ok", true, "fileName", fileName))));
   } catch (Exception e) {
    if (inserted != null) {
     try { getContentResolver().delete(inserted, null, null); } catch (Exception ignored) {}
    }
    String msg = Store.cleanError(e);
    runOnUiThread(() -> showMessage("Chưa lưu được ảnh QR", "Không lưu được mã QR vào Thư viện (" + msg + "). Bạn có thể chụp màn hình mã QR để quét trong app MoMo hoặc Ngân hàng.", true));
   }
  }, "SaveQrThread").start();
 }

 private void openMomoApp() {
  try {
   Intent momo = getPackageManager().getLaunchIntentForPackage("com.mservice.momotransfer");
   if (momo != null) {
    leavingForExternalHelper = true;
    momo.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    startActivity(momo);
    return;
   }
  } catch (Exception ignored) {}
  showMessage("Chưa thấy ứng dụng MoMo", "Máy chưa cài MoMo. Bạn hãy bấm \"Lưu mã QR\" rồi mở bất kỳ ứng dụng Ngân hàng nào → Quét mã VietQR → Chọn ảnh từ Thư viện nhé!", false);
 }

 private void copySupportInfo(JSONObject args) {
  try {
   JSONObject support = Store.asset(this, "support/payment_methods.json");
   JSONArray methods = support.optJSONArray("methods");
   if (methods == null || methods.length() == 0) {
    showMessage("Chưa có thông tin ủng hộ", "Bản Việt hoá luôn miễn phí 100%.", false);
    return;
   }
   JSONObject m = methods.getJSONObject(0);
   String kind = args != null ? args.optString("kind", "qr") : "qr";
   String textToCopy = "name".equals(kind)
     ? m.optString("accountName", "NGUYEN DUC DAT")
     : m.optString("qrPayload", m.optString("accountName", "NGUYEN DUC DAT"));
   clipboard("Mã VietQR MoMo — NGUYEN DUC DAT", textToCopy);
   event(Store.obj("type", "copied", "data", Store.obj("ok", true, "kind", "support_qr")));
  } catch (Exception e) {
   showMessage("Chưa sao chép được", Store.cleanError(e), true);
  }
 }
}
