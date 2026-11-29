package com.azurpromilia.viethoa.localadb;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONObject;

/**
 * Shared native Android UI builder styled with authentic Azur Promilia game assets:
 * - Navy gradient header (#264278 -> #1B3260) + mirrored game_pop_halftone + 5dp Coral bar
 * - game_tyrant_head + game_warning_icon + game_star_gold hero composition
 * - game_line_divider luminous game divider
 * - game_btn_coral & game_btn_ice faceted CTA buttons (HARD-BLOCK: zero bypass button)
 */
final class GameAlertViewBuilder {
 private static final int NAVY_TL = Color.rgb(176, 44, 48);
 private static final int NAVY_BR = Color.rgb(112, 26, 36);
 private static final int CORAL = Color.rgb(222, 60, 33);
 private static final int CORAL_DARK = Color.rgb(158, 34, 34);
 private static final int PORCELAIN = Color.rgb(255, 251, 240);
 private static final int ICE_BG = Color.rgb(244, 236, 214);
 private static final int HAIRLINE = Color.rgb(206, 186, 150);
 private static final int NAVY_INK = Color.rgb(41, 24, 33);
 private static final int SLATE_BODY = Color.rgb(61, 43, 49);
 private static final int SLATE_MUTED = Color.rgb(110, 91, 85);
 private static final int WARN_BG = Color.rgb(253, 236, 235);
 private static final int WARN_BORDER = Color.rgb(229, 140, 132);

 private GameAlertViewBuilder() {}

 static int dp(Context c, float v) {
  return Math.round(v * c.getResources().getDisplayMetrics().density);
 }

 static View buildMandatoryUpdateAlert(
   Context c,
   JSONObject state,
   String sourceLabel,
   String exitLabel,
   Runnable onRestore,
   Runnable onExit
 ) {
  String localGame = state != null ? state.optString("localGameVersion", "") : "";
  String localRes = state != null ? state.optString("localResourceVersion", "") : "";
  String latestGame = state != null ? state.optString("latestGameVersion", "") : "";
  String latestRes = state != null ? state.optString("latestResourceVersion", "") : "";

  // Full-screen translucent navy scrim blocking all taps underneath
  FrameLayout root = new FrameLayout(c);
  root.setBackgroundColor(Color.argb(214, 10, 20, 38));
  root.setClickable(true);
  root.setFocusable(true);
  int padOuter = dp(c, 16);
  root.setPadding(padOuter, dp(c, 32), padOuter, dp(c, 32));

  // Center Warm Parchment Pixel Card
  LinearLayout card = new LinearLayout(c);
  card.setOrientation(LinearLayout.VERTICAL);
  card.setClipToOutline(true);
  card.setBackground(new GameUi.Slice(c,R.drawable.game_panel_light,8));
  card.setElevation(dp(c, 14));

  int maxCardW = Math.min(c.getResources().getDisplayMetrics().widthPixels - padOuter * 2, dp(c, 420));
  int maxCardH = Math.round(c.getResources().getDisplayMetrics().heightPixels * 0.88f);
  FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(maxCardW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
  root.addView(card, cardLp);

  // 1. Crimson Pixel Header + starry pixel accent + gold bottom trim
  int headerH = dp(c, 68);
  FrameLayout header = new FrameLayout(c);
  header.setBackground(new GameUi.Slice(c,R.drawable.game_header,8));

  ImageView halftone = new ImageView(c);
  halftone.setImageResource(R.drawable.game_pop_halftone);
  halftone.setScaleType(ImageView.ScaleType.CENTER_CROP);
  halftone.setScaleX(-1f);
  halftone.setAlpha(0.22f);
  header.addView(halftone, new FrameLayout.LayoutParams(dp(c, 150), headerH, Gravity.END | Gravity.CENTER_VERTICAL));

  LinearLayout headRow = new LinearLayout(c);
  headRow.setOrientation(LinearLayout.HORIZONTAL);
  headRow.setGravity(Gravity.CENTER_VERTICAL);
  headRow.setPadding(dp(c, 14), dp(c, 8), dp(c, 12), dp(c, 10));

  ImageView headIcon = new ImageView(c);
  headIcon.setImageResource(R.drawable.game_warning_sm);
  LinearLayout.LayoutParams hiLp = new LinearLayout.LayoutParams(dp(c, 24), dp(c, 24));
  hiLp.rightMargin = dp(c, 9);
  headRow.addView(headIcon, hiLp);

  LinearLayout titleCol = new LinearLayout(c);
  titleCol.setOrientation(LinearLayout.VERTICAL);
  TextView titleTv = new TextView(c);
  titleTv.setText("CẢNH BÁO CẬP NHẬT AZUR PROMILIA");
  titleTv.setTextColor(Color.rgb(255, 253, 247));
  titleTv.setTextSize(12.5f);
  titleTv.setMaxLines(2);
  titleTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
  titleTv.setTypeface(Typeface.DEFAULT_BOLD);
  titleCol.addView(titleTv);

  TextView badgeTv = new TextView(c);
  badgeTv.setText("BẮT BUỘC KHÔI PHỤC DỮ LIỆU GỐC");
  badgeTv.setTextColor(Color.rgb(41, 24, 33));
  badgeTv.setTextSize(9.5f);
  badgeTv.setTypeface(Typeface.DEFAULT_BOLD);
  badgeTv.setPadding(dp(c, 7), dp(c, 2), dp(c, 7), dp(c, 2));
  GradientDrawable pill = new GradientDrawable();
  pill.setColor(Color.rgb(255, 232, 160));
  pill.setStroke(dp(c, 1), Color.rgb(41, 24, 33));
  pill.setCornerRadius(0);
  badgeTv.setBackground(pill);
  LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
  badgeLp.topMargin = dp(c, 4);
  titleCol.addView(badgeTv, badgeLp);

  headRow.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
  header.addView(headRow, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, headerH, Gravity.CENTER_VERTICAL));
  card.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, headerH));

  // Scrollable body with bounded maxHeight (never collapses to 0dp inside WRAP_CONTENT LinearLayout!)
  final int maxScrollH = Math.max(dp(c, 200), maxCardH - dp(c, 198));
  ScrollView scroll = new ScrollView(c) {
   @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
    int bounded = View.MeasureSpec.makeMeasureSpec(maxScrollH, View.MeasureSpec.AT_MOST);
    super.onMeasure(widthMeasureSpec, bounded);
   }
  };
  scroll.setFillViewport(false);
  scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
  LinearLayout body = new LinearLayout(c);
  body.setOrientation(LinearLayout.VERTICAL);
  scroll.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

  // 2. Hero Band with Tyrant popup chibi + Warning icon + Star
  LinearLayout hero = new LinearLayout(c);
  hero.setOrientation(LinearLayout.HORIZONTAL);
  hero.setGravity(Gravity.CENTER_VERTICAL);
  GradientDrawable heroGrad = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{WARN_BG, Color.WHITE, ICE_BG});
  hero.setBackground(heroGrad);
  hero.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));

  FrameLayout emblem = new FrameLayout(c);
  ImageView tyrant = new ImageView(c);
  tyrant.setImageResource(R.drawable.game_tyrant_head);
  tyrant.setScaleType(ImageView.ScaleType.FIT_CENTER);
  emblem.addView(tyrant, new FrameLayout.LayoutParams(dp(c, 64), dp(c, 64), Gravity.START | Gravity.TOP));

  ImageView warnBadge = new ImageView(c);
  warnBadge.setImageResource(R.drawable.game_warning_icon);
  warnBadge.setScaleType(ImageView.ScaleType.FIT_CENTER);
  emblem.addView(warnBadge, new FrameLayout.LayoutParams(dp(c, 30), dp(c, 28), Gravity.END | Gravity.BOTTOM));

  ImageView star = new ImageView(c);
  star.setImageResource(R.drawable.game_star_gold);
  emblem.addView(star, new FrameLayout.LayoutParams(dp(c, 14), dp(c, 14), Gravity.START | Gravity.TOP));

  LinearLayout.LayoutParams embLp = new LinearLayout.LayoutParams(dp(c, 74), dp(c, 74));
  embLp.rightMargin = dp(c, 11);
  hero.addView(emblem, embLp);

  LinearLayout heroText = new LinearLayout(c);
  heroText.setOrientation(LinearLayout.VERTICAL);
  TextView headline = new TextView(c);
  headline.setText("DỪNG LẠI — KHÔNG cập nhật khi còn Việt hoá!");
  headline.setTextColor(CORAL_DARK);
  headline.setTextSize(14f);
  headline.setTypeface(Typeface.DEFAULT_BOLD);
  heroText.addView(headline);

  TextView desc = new TextView(c);
  desc.setText(state!=null&&state.optBoolean("localVersionChanged") ? "Game trên máy vừa thay đổi phiên bản. Hãy bấm nút đỏ bên dưới để đưa về bản gốc trước khi vào game nhé." : "Game vừa có bản cập nhật mới! Hãy bấm nút đỏ bên dưới để đưa game về bản gốc trước, cập nhật xong rồi cài lại Việt hoá nhé.");
  desc.setTextColor(SLATE_BODY);
  desc.setTextSize(12.5f);
  desc.setLineSpacing(dp(c, 1.5f), 1f);
  LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
  descLp.topMargin = dp(c, 4);
  heroText.addView(desc, descLp);

  hero.addView(heroText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
  body.addView(hero, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

  // 3. Authentic luminous game divider (Common_Line_03.png)
  ImageView divider = new ImageView(c);
  divider.setImageResource(R.drawable.game_line_divider);
  divider.setScaleType(ImageView.ScaleType.FIT_XY);
  divider.setPadding(dp(c, 12), 0, dp(c, 12), 0);
  divider.setBackgroundColor(Color.WHITE);
  body.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 6)));

  // 4. Version comparison box
  LinearLayout infoWrap = new LinearLayout(c);
  infoWrap.setOrientation(LinearLayout.VERTICAL);
  infoWrap.setBackgroundColor(Color.WHITE);
  infoWrap.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 10));

  LinearLayout kvBox = new LinearLayout(c);
  kvBox.setOrientation(LinearLayout.VERTICAL);
  GradientDrawable kvBg = new GradientDrawable();
  kvBg.setColor(ICE_BG);
  kvBg.setCornerRadius(dp(c, 8));
  kvBg.setStroke(dp(c, 1), HAIRLINE);
  kvBox.setBackground(kvBg);
  kvBox.setPadding(dp(c, 11), dp(c, 8), dp(c, 11), dp(c, 8));

  addKvRow(c, kvBox, "Nguồn bảo vệ", sourceLabel, NAVY_INK, false);
  addKvRow(c, kvBox, "Bản đang cài", formatVer(localGame, localRes), SLATE_BODY, false);
  addKvRow(c, kvBox, "Bản mới ghi nhận", formatVer(state!=null&&state.optBoolean("localVersionChanged")?state.optString("installedGameVersion"):latestGame, state!=null&&state.optBoolean("localVersionChanged")?state.optString("observedResourceVersion"):latestRes), CORAL, true);
  infoWrap.addView(kvBox, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

  // Safety strip
  LinearLayout strip = new LinearLayout(c);
  strip.setOrientation(LinearLayout.HORIZONTAL);
  strip.setGravity(Gravity.TOP);
  GradientDrawable stripBg = new GradientDrawable();
  stripBg.setColor(WARN_BG);
  stripBg.setCornerRadius(dp(c, 8));
  stripBg.setStroke(dp(c, 1), WARN_BORDER);
  strip.setBackground(stripBg);
  strip.setPadding(dp(c, 9), dp(c, 7), dp(c, 9), dp(c, 7));

  ImageView stripIcon = new ImageView(c);
  stripIcon.setImageResource(R.drawable.game_warning_sm);
  LinearLayout.LayoutParams siLp = new LinearLayout.LayoutParams(dp(c, 16), dp(c, 14));
  siLp.rightMargin = dp(c, 7);
  siLp.topMargin = dp(c, 2);
  strip.addView(stripIcon, siLp);

  TextView stripTv = new TextView(c);
  stripTv.setText("1. Bấm nút đỏ khôi phục gốc → 2. Cập nhật game xong → 3. Mở launcher cài lại Việt hoá.");
  stripTv.setTextColor(CORAL_DARK);
  stripTv.setTextSize(12f);
  stripTv.setLineSpacing(dp(c, 1.5f), 1f);
  strip.addView(stripTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

  LinearLayout.LayoutParams stripLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
  stripLp.topMargin = dp(c, 8);
  infoWrap.addView(strip, stripLp);

  body.addView(infoWrap, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

  card.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

  // 5. Footer with crisp 16-bit pixel 9-slice CTAs (Red Coral primary + Warm Parchment secondary)
  LinearLayout footer = new LinearLayout(c);
  footer.setOrientation(LinearLayout.VERTICAL);
  footer.setBackgroundColor(ICE_BG);
  footer.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 12));

  View restoreBtn = makeGameSpriteButton(
    c,
    R.drawable.game_btn_coral,
    R.drawable.game_icon_restore,
    0,
    "Khôi phục dữ liệu gốc ngay",
    Color.rgb(255, 253, 247),
    onRestore
  );
  footer.addView(restoreBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 46)));

  View exitBtn = makeGameSpriteButton(
    c,
    R.drawable.game_btn_ice,
    R.drawable.game_icon_stop,
    0,
    exitLabel != null && !exitLabel.isEmpty() ? exitLabel : "Thoát về màn hình chính",
    NAVY_INK,
    onExit
  );
  LinearLayout.LayoutParams exitLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 42));
  exitLp.topMargin = dp(c, 8);
  footer.addView(exitBtn, exitLp);

  TextView lockNote = new TextView(c);
  lockNote.setText("Đã tạm chặn vào game để bảo vệ dữ liệu gốc.");
  lockNote.setTextColor(SLATE_MUTED);
  lockNote.setTextSize(11f);
  lockNote.setMaxLines(2);
  lockNote.setGravity(Gravity.CENTER_HORIZONTAL);
  LinearLayout.LayoutParams lnLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
  lnLp.topMargin = dp(c, 6);
  footer.addView(lockNote, lnLp);

  card.addView(footer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
  return root;
 }

 private static View makeGameSpriteButton(
   Context c,
   int bgRes,
   int iconRes,
   int iconTint,
   String label,
   int textColor,
   Runnable onClick
 ) {
  FrameLayout btn = new FrameLayout(c);
  btn.setClickable(true);
  btn.setFocusable(true);

  btn.setBackground(new GameUi.Slice(c,bgRes,30,16));

  LinearLayout row = new LinearLayout(c);
  row.setOrientation(LinearLayout.HORIZONTAL);
  row.setGravity(Gravity.CENTER);
  row.setPadding(dp(c, 14), 0, dp(c, 14), dp(c, 3));

  ImageView icon = new ImageView(c);
  icon.setImageResource(iconRes);
  if (iconTint != 0) icon.setColorFilter(iconTint, PorterDuff.Mode.SRC_IN);
  LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(dp(c, 18), dp(c, 18));
  icLp.rightMargin = dp(c, 8);
  row.addView(icon, icLp);

  TextView tv = new TextView(c);
  tv.setText(label);
  tv.setTextColor(textColor);
  tv.setTextSize(14.5f);
  tv.setTypeface(Typeface.DEFAULT_BOLD);
  row.addView(tv);

  btn.addView(row, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
  btn.setOnClickListener(v -> {
   if (onClick != null) onClick.run();
  });
  return btn;
 }

 private static void addKvRow(Context c, LinearLayout parent, String label, String value, int valueColor, boolean boldVal) {
  LinearLayout row = new LinearLayout(c);
  row.setOrientation(LinearLayout.HORIZONTAL);
  row.setPadding(0, dp(c, 3), 0, dp(c, 3));

  TextView k = new TextView(c);
  k.setText(label);
  k.setTextColor(SLATE_MUTED);
  k.setTextSize(12.5f);
  row.addView(k, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

  TextView v = new TextView(c);
  v.setText(value);
  v.setTextColor(valueColor);
  v.setTextSize(12.5f);
  v.setGravity(Gravity.END);
  if (boldVal) v.setTypeface(Typeface.DEFAULT_BOLD);
  row.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f));

  parent.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
 }

 private static String formatVer(String gameVer, String resVer) {
  boolean hasG = gameVer != null && !gameVer.isEmpty() && !"unknown".equalsIgnoreCase(gameVer);
  boolean hasR = resVer != null && !resVer.isEmpty() && !"unknown".equalsIgnoreCase(resVer);
  if (hasG && hasR) return "v" + gameVer + " · RES " + resVer;
  if (hasR) return "RES " + resVer;
  if (hasG) return "v" + gameVer;
  return "Chưa rõ";
 }
}
