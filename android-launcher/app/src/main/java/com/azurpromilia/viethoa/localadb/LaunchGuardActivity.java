package com.azurpromilia.viethoa.localadb;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Checks pending transactions, installed versions, available ADB integrity and update metadata before launch. */
public final class LaunchGuardActivity extends Activity {
 private final ExecutorService executor = Executors.newSingleThreadExecutor();
 private volatile boolean finished;

 @SuppressWarnings("deprecation")
 @Override protected void onCreate(Bundle savedInstanceState) {
  super.onCreate(savedInstanceState);

  // Support adding "Azur VH" via Home Screen Widgets/Shortcuts picker on custom launchers
  if (getIntent() != null && Intent.ACTION_CREATE_SHORTCUT.equals(getIntent().getAction())) {
   Intent target = new Intent(this, LaunchGuardActivity.class)
     .setAction(Intent.ACTION_VIEW)
     .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
   Intent result = new Intent();
   result.putExtra(Intent.EXTRA_SHORTCUT_INTENT, target);
   result.putExtra(Intent.EXTRA_SHORTCUT_NAME, "Azur VH");
   result.putExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE, Intent.ShortcutIconResource.fromContext(this, R.drawable.ic_shortcut_play_vh));
   setResult(RESULT_OK, result);
   ShortcutGuardHelper.onPinCallbackReceived(this);
   LauncherService.notifyShortcutStateChanged(this, true);
   finish();
   return;
  }

  Intent gameIntent = getPackageManager().getLaunchIntentForPackage(Store.GAME);
  if (gameIntent == null) {
   Toast.makeText(this, "Chưa tìm thấy ứng dụng Azur Promilia Android trên máy.", Toast.LENGTH_LONG).show();
   finish();
   return;
  }

  if(LauncherService.snapshot(this).optBoolean("busy")){showLocalBlock("Launcher đang thực hiện tác vụ","Hãy chờ cài đặt hoặc khôi phục hoàn tất trước khi mở game.");return;}
  JSONObject local = OfficialAndroidClient.readCachedGuardState(this);
  if(local.optBoolean("pending")||local.optBoolean("stateUnreadable")){
   showLocalBlock("Có phiên cài đặt chưa hoàn tất", "Hãy kết nối Local ADB và phục hồi phiên gián đoạn trong launcher trước khi mở game.");return;
  }
  if(!local.optBoolean("vhModified")){launchGameAndFinish(gameIntent);return;}
  if(local.optBoolean("localVersionChanged")){showUpdateGuard();return;}
  setContentView(buildCheckingView());
  executor.execute(() -> {
   JSONObject state;
   try {
    if(LauncherService.snapshot(this).optBoolean("busy"))throw new StellaException("E-BUSY","Launcher đang thực hiện tác vụ. Hãy chờ hoàn tất.",null);
    AdbClient adb=RuntimeState.adb(this);
    synchronized(RuntimeState.OPERATIONS){if(adb.verified)new GamePatcher(this,adb,null).checkForLaunch();}
    if(finished||isFinishing())return;
    try{state=OfficialAndroidClient.checkAndSave(this,5000);}catch(Exception offline){state=OfficialAndroidClient.readCachedGuardState(this);}
   }catch(Exception integrity){
    ErrorReport.record(this,ErrorReport.build(this,"launchGame","Chưa thể mở game",Store.cleanError(integrity),integrity,null,LauncherService.snapshot(this)));
    runOnUiThread(()->showLocalBlock("Chưa thể mở game",Store.cleanError(integrity)));return;
   }
   final JSONObject result=state;
   runOnUiThread(() -> {
    if(finished||isFinishing())return;
    if(LauncherService.snapshot(this).optBoolean("busy")){showLocalBlock("Launcher đang thực hiện tác vụ","Hãy chờ thao tác hoàn tất trước khi mở game.");return;}
    String decision=LaunchPolicy.decide(result,System.currentTimeMillis());
    if(decision.equals("blocked")){showUpdateGuard();}
    else if(decision.equals("unverified")&&result.optBoolean("checked")){
     new GameUi.Builder(this)
      .setEyebrow("KIỂM TRA BẢO VỆ CẬP NHẬT")
      .setTitle("Chưa xác minh được cập nhật game")
      .setCaution(true)
      .addBullet("Nguồn kiểm tra bản cập nhật tạm chưa sẵn sàng hoặc đã quá 24 giờ.")
      .addBullet("Nếu vào game thấy yêu cầu tải bản mới, hãy thoát ra và khôi phục gốc trước.")
      .setNoteBanner("Bạn nên về launcher để kiểm tra, hoặc tiếp tục mở theo trạng thái hiện có.")
      .setPositiveButton("Về launcher",(d,w)->openLauncher())
      .setNeutralButton("Tiếp tục mở game",(d,w)->launchGameAndFinish(gameIntent))
      .setNegativeButton("Đóng",(d,w)->finish()).setOnCancelListener(d->finish()).show();
    }else launchGameAndFinish(gameIntent);
   });
  });
 }
 private void showUpdateGuard(){
  startActivity(new Intent(this,GameUpdateGuardActivity.class).putExtra(GameUpdateGuardActivity.EXTRA_SOURCE,"Lối tắt Azur VH"));finished=true;finish();
 }
 private void openLauncher(){startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));finished=true;finish();}
 private void showLocalBlock(String title,String message){
  if(finished||isFinishing())return;
  new GameUi.Builder(this)
   .setEyebrow("BẢO VỆ AN TOÀN")
   .setTitle(title)
   .setCaution(true)
   .setMessage(message)
   .setPositiveButton("Về launcher",(d,w)->openLauncher())
   .setNegativeButton("Đóng",(d,w)->finish())
   .setOnCancelListener(d->finish())
   .show();
 }

 private FrameLayout buildCheckingView() {
  FrameLayout root = new FrameLayout(this);
  root.setBackgroundColor(Color.argb(150, 12, 22, 42));

  LinearLayout pill = new LinearLayout(this);
  pill.setOrientation(LinearLayout.HORIZONTAL);
  pill.setGravity(Gravity.CENTER_VERTICAL);
  int padH = GameAlertViewBuilder.dp(this, 18);
  int padV = GameAlertViewBuilder.dp(this, 14);
  pill.setPadding(padH, padV, padH, padV);

  GradientDrawable bg = new GradientDrawable(
    GradientDrawable.Orientation.TL_BR,
    new int[]{Color.rgb(25, 65, 59), Color.rgb(18, 42, 40)}
  );
  bg.setCornerRadius(GameAlertViewBuilder.dp(this, 12));
  bg.setStroke(GameAlertViewBuilder.dp(this, 1), Color.rgb(18, 184, 196));
  pill.setBackground(bg);
  pill.setElevation(GameAlertViewBuilder.dp(this, 8));

  ImageView star = new ImageView(this);
  star.setImageResource(R.drawable.game_star_gold);
  LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
    GameAlertViewBuilder.dp(this, 22), GameAlertViewBuilder.dp(this, 22));
  sLp.rightMargin = GameAlertViewBuilder.dp(this, 10);
  pill.addView(star, sLp);

  TextView tv = new TextView(this);
  tv.setText("Đang kiểm tra Azur…");
  tv.setTextColor(Color.WHITE);
  tv.setTextSize(14f);
  tv.setTypeface(Typeface.DEFAULT_BOLD);
  pill.addView(tv);

  ProgressBar pb = new ProgressBar(this);
  pb.setIndeterminate(true);
  LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
    GameAlertViewBuilder.dp(this, 20), GameAlertViewBuilder.dp(this, 20));
  pbLp.leftMargin = GameAlertViewBuilder.dp(this, 12);
  pill.addView(pb, pbLp);

  root.addView(pill, new FrameLayout.LayoutParams(
    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
  return root;
 }

 private void launchGameAndFinish(Intent gameIntent) {
  finished = true;
  try {
   gameIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
   startActivity(gameIntent);
  } catch (Exception e) {
   Toast.makeText(this, "Không mở được Azur Promilia: " + Store.cleanError(e), Toast.LENGTH_LONG).show();
  }
  finish();
 }

 @Override protected void onDestroy() {
  finished = true;
  executor.shutdown();
  super.onDestroy();
 }
}
