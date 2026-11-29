package com.azurpromilia.viethoa.localadb;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** Authentic Azur Promilia RPG dialog chrome for every app-owned native dialog. */
final class GameUi {
 private static final int NAVY_TL = Color.rgb(36, 72, 134);
 private static final int NAVY_BR = Color.rgb(22, 48, 96);
 private static final int WARN_TL = Color.rgb(176, 46, 56);
 private static final int WARN_BR = Color.rgb(118, 28, 42);
 private static final int CYAN_ACCENT = Color.rgb(34, 198, 218);
 private static final int GOLD_ACCENT = Color.rgb(244, 204, 108);

 static boolean dark(Context c) {
  return "dark".equals(LauncherService.resolveTheme(c, Store.theme(c)));
 }

 static final class Builder extends AlertDialog.Builder {
  private final Context ctx;
  private final boolean isDark;
  private CharSequence titleText;
  private CharSequence messageText;
  private String eyebrowText;
  private String badgeText;
  private String noteBannerText;
  private String footnoteText;
  private final List<String> checklist = new ArrayList<>();
  private boolean caution;
  private View customBodyView;
  private boolean rawCustomView;

  private CharSequence posLabel;
  private DialogInterface.OnClickListener posClick;
  private CharSequence negLabel;
  private DialogInterface.OnClickListener negClick;
  private CharSequence neuLabel;
  private DialogInterface.OnClickListener neuClick;
  private DialogInterface.OnCancelListener cancelListener;
  private DialogInterface.OnDismissListener dismissListener;
  private boolean cancelable = true;

  Builder(Context c) {
   this(c, dark(c) ? android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert);
  }

  Builder(Context c, int theme) {
   super(c, theme);
   this.ctx = c;
   this.isDark = dark(c);
  }

  Builder setEyebrow(String value) { this.eyebrowText = value; return this; }
  Builder setInfoBadge(String value) { this.badgeText = value; return this; }
  Builder setNoteBanner(String value) { this.noteBannerText = value; return this; }
  Builder setFootnote(String value) { this.footnoteText = value; return this; }
  Builder setCaution(boolean value) { this.caution = value; return this; }
  Builder addBullet(String item) { if (item != null && !item.trim().isEmpty()) this.checklist.add(item.trim()); return this; }
  Builder setRawCustomView(View view) { this.customBodyView = view; this.rawCustomView = true; return this; }

  @Override public Builder setTitle(CharSequence title) { this.titleText = title; return this; }
  @Override public Builder setTitle(int titleId) { this.titleText = ctx.getString(titleId); return this; }
  @Override public Builder setMessage(CharSequence message) { this.messageText = message; return this; }
  @Override public Builder setMessage(int messageId) { this.messageText = ctx.getString(messageId); return this; }
  @Override public Builder setView(View view) { this.customBodyView = view; this.rawCustomView = false; return this; }
  @Override public Builder setPositiveButton(CharSequence text, DialogInterface.OnClickListener listener) { this.posLabel = text; this.posClick = listener; return this; }
  @Override public Builder setNegativeButton(CharSequence text, DialogInterface.OnClickListener listener) { this.negLabel = text; this.negClick = listener; return this; }
  @Override public Builder setNeutralButton(CharSequence text, DialogInterface.OnClickListener listener) { this.neuLabel = text; this.neuClick = listener; return this; }
  @Override public Builder setCancelable(boolean value) { this.cancelable = value; return this; }
  @Override public Builder setOnCancelListener(DialogInterface.OnCancelListener l) { this.cancelListener = l; return this; }
  @Override public Builder setOnDismissListener(DialogInterface.OnDismissListener l) { this.dismissListener = l; return this; }

  @Override
  public AlertDialog create() {
   AlertDialog.Builder nativeBuilder = new AlertDialog.Builder(ctx,
     isDark ? android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert);
   nativeBuilder.setCancelable(cancelable);
   if (cancelListener != null) nativeBuilder.setOnCancelListener(cancelListener);

   AlertDialog dialog = nativeBuilder.create();
   if (dismissListener != null) dialog.setOnDismissListener(dismissListener);

   View root = buildDialogView(dialog);
   dialog.setView(root, 0, 0, 0, 0);
   dialog.setOnShowListener(ignored -> {
    Window w = dialog.getWindow();
    if (w != null) {
     w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
     int screenW = ctx.getResources().getDisplayMetrics().widthPixels;
     int targetW = Math.min(screenW - dp(ctx, 28), dp(ctx, 412));
     w.setLayout(targetW, WindowManager.LayoutParams.WRAP_CONTENT);
     w.setGravity(Gravity.CENTER);
     w.setDimAmount(0.62f);
    }
   });
   return dialog;
  }

  private View buildDialogView(AlertDialog dialog) {
   final int cardFill = isDark ? Color.rgb(22, 33, 56) : Color.rgb(252, 250, 245);
   final int cardStroke = isDark ? Color.rgb(62, 108, 158) : Color.rgb(190, 209, 232);
   final int ink = isDark ? Color.rgb(236, 244, 252) : Color.rgb(28, 44, 72);
   final int muted = isDark ? Color.rgb(162, 184, 208) : Color.rgb(86, 106, 134);
   final int footerBg = isDark ? Color.rgb(16, 25, 44) : Color.rgb(242, 246, 252);
   final int badgeBg = isDark ? Color.rgb(24, 52, 76) : Color.rgb(232, 245, 252);
   final int badgeStroke = isDark ? Color.rgb(54, 136, 166) : Color.rgb(164, 214, 236);
   final int badgeInk = isDark ? Color.rgb(138, 228, 244) : Color.rgb(18, 108, 148);
   final int noteBg = caution
     ? (isDark ? Color.rgb(60, 30, 38) : Color.rgb(254, 241, 240))
     : (isDark ? Color.rgb(46, 40, 24) : Color.rgb(255, 248, 232));
   final int noteStroke = caution
     ? (isDark ? Color.rgb(168, 72, 82) : Color.rgb(236, 168, 164))
     : (isDark ? Color.rgb(146, 118, 56) : Color.rgb(234, 204, 132));
   final int noteInk = caution
     ? (isDark ? Color.rgb(255, 204, 204) : Color.rgb(148, 36, 44))
     : (isDark ? Color.rgb(252, 228, 164) : Color.rgb(122, 84, 22));
   final int bulletBg = isDark ? Color.rgb(28, 42, 68) : Color.rgb(244, 248, 253);
   final int bulletStroke = isDark ? Color.rgb(46, 68, 104) : Color.rgb(214, 226, 242);

   LinearLayout card = new LinearLayout(ctx);
   card.setOrientation(LinearLayout.VERTICAL);
   card.setClipToOutline(true);
   GradientDrawable cardBg = new GradientDrawable();
   cardBg.setColor(cardFill);
   cardBg.setCornerRadius(dp(ctx, 18));
   cardBg.setStroke(dp(ctx, 2), cardStroke);
   card.setBackground(cardBg);
   card.setElevation(dp(ctx, 14));

   if (rawCustomView && customBodyView != null) {
    card.addView(customBodyView, new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
   } else {
    // 1. Authentic Azur Promilia Header Bar
    FrameLayout header = new FrameLayout(ctx);
    GradientDrawable hGrad = new GradientDrawable(
      GradientDrawable.Orientation.TL_BR,
      caution ? new int[]{WARN_TL, WARN_BR} : new int[]{NAVY_TL, NAVY_BR}
    );
    header.setBackground(hGrad);

    ImageView halftone = new ImageView(ctx);
    halftone.setImageResource(R.drawable.game_pop_halftone);
    halftone.setScaleType(ImageView.ScaleType.CENTER_CROP);
    halftone.setScaleX(-1f);
    halftone.setAlpha(0.16f);
    header.addView(halftone, new FrameLayout.LayoutParams(
      dp(ctx, 150), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END));

    View bottomLine = new View(ctx);
    bottomLine.setBackgroundColor(caution ? GOLD_ACCENT : CYAN_ACCENT);
    header.addView(bottomLine, new FrameLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 2), Gravity.BOTTOM));

    LinearLayout headRow = new LinearLayout(ctx);
    headRow.setOrientation(LinearLayout.HORIZONTAL);
    headRow.setGravity(Gravity.CENTER_VERTICAL);
    headRow.setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 15));

    FrameLayout emblemBox = new FrameLayout(ctx);
    GradientDrawable emblemBg = new GradientDrawable();
    emblemBg.setColor(Color.argb(46, 255, 255, 255));
    emblemBg.setCornerRadius(dp(ctx, 10));
    emblemBg.setStroke(dp(ctx, 1), Color.argb(95, 255, 240, 185));
    emblemBox.setBackground(emblemBg);
    ImageView emblem = new ImageView(ctx);
    emblem.setImageResource(caution ? R.drawable.game_warning_sm : R.drawable.game_star_gold);
    emblem.setScaleType(ImageView.ScaleType.FIT_CENTER);
    int ePad = dp(ctx, 6);
    emblem.setPadding(ePad, ePad, ePad, ePad);
    emblemBox.addView(emblem, new FrameLayout.LayoutParams(dp(ctx, 36), dp(ctx, 36), Gravity.CENTER));
    LinearLayout.LayoutParams ebLp = new LinearLayout.LayoutParams(dp(ctx, 36), dp(ctx, 36));
    ebLp.rightMargin = dp(ctx, 12);
    headRow.addView(emblemBox, ebLp);

    LinearLayout titleCol = new LinearLayout(ctx);
    titleCol.setOrientation(LinearLayout.VERTICAL);

    String eye = (eyebrowText != null && !eyebrowText.trim().isEmpty())
      ? eyebrowText.trim()
      : (caution ? "LƯU Ý QUAN TRỌNG" : "AZUR PROMILIA VIỆT HOÁ");
    TextView eyeTv = new TextView(ctx);
    eyeTv.setText(eye);
    eyeTv.setTextSize(10f);
    eyeTv.setLetterSpacing(0.08f);
    eyeTv.setTypeface(Typeface.DEFAULT_BOLD);
    eyeTv.setTextColor(caution ? Color.rgb(255, 232, 168) : Color.rgb(154, 238, 248));
    titleCol.addView(eyeTv);

    TextView titleTv = new TextView(ctx);
    titleTv.setText(titleText != null ? titleText : "Thông báo");
    titleTv.setTextSize(16.5f);
    titleTv.setTypeface(Typeface.DEFAULT_BOLD);
    titleTv.setTextColor(Color.WHITE);
    titleTv.setMaxLines(2);
    titleTv.setEllipsize(TextUtils.TruncateAt.END);
    LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    tLp.topMargin = dp(ctx, 2);
    titleCol.addView(titleTv, tLp);

    headRow.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    header.addView(headRow, new FrameLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    card.addView(header, new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    // 2. Scrollable Content Area (safely bounded)
    final int maxScrollH = Math.round(ctx.getResources().getDisplayMetrics().heightPixels * 0.56f);
    ScrollView scroll = new ScrollView(ctx) {
     @Override protected void onMeasure(int wSpec, int hSpec) {
      super.onMeasure(wSpec, View.MeasureSpec.makeMeasureSpec(maxScrollH, View.MeasureSpec.AT_MOST));
     }
    };
    scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
    scroll.setFillViewport(false);

    LinearLayout body = new LinearLayout(ctx);
    body.setOrientation(LinearLayout.VERTICAL);
    body.setPadding(dp(ctx, 18), dp(ctx, 16), dp(ctx, 18), dp(ctx, 14));
    scroll.addView(body, new ScrollView.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    int topGap = 0;

    if (badgeText != null && !badgeText.trim().isEmpty()) {
     TextView badge = new TextView(ctx);
     badge.setText(badgeText.trim());
     badge.setTextSize(12.5f);
     badge.setTypeface(Typeface.DEFAULT_BOLD);
     badge.setTextColor(badgeInk);
     badge.setPadding(dp(ctx, 12), dp(ctx, 8), dp(ctx, 12), dp(ctx, 8));
     GradientDrawable bg = new GradientDrawable();
     bg.setColor(badgeBg);
     bg.setCornerRadius(dp(ctx, 10));
     bg.setStroke(dp(ctx, 1), badgeStroke);
     badge.setBackground(bg);
     body.addView(badge, new LinearLayout.LayoutParams(
       ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
     topGap = dp(ctx, 12);
    }

    if (messageText != null && messageText.length() > 0) {
     TextView msgTv = new TextView(ctx);
     msgTv.setText(messageText);
     msgTv.setTextSize(13.8f);
     msgTv.setTextColor(ink);
     msgTv.setLineSpacing(dp(ctx, 4), 1f);
     LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
       ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
     mLp.topMargin = topGap;
     body.addView(msgTv, mLp);
     topGap = dp(ctx, 12);
    }

    if (!checklist.isEmpty()) {
     LinearLayout listCard = new LinearLayout(ctx);
     listCard.setOrientation(LinearLayout.VERTICAL);
     listCard.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
     GradientDrawable lb = new GradientDrawable();
     lb.setColor(bulletBg);
     lb.setCornerRadius(dp(ctx, 12));
     lb.setStroke(dp(ctx, 1), bulletStroke);
     listCard.setBackground(lb);

     for (int i = 0; i < checklist.size(); i++) {
      LinearLayout row = new LinearLayout(ctx);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(Gravity.TOP);

      View dot = new View(ctx);
      GradientDrawable dotBg = new GradientDrawable();
      dotBg.setShape(GradientDrawable.OVAL);
      dotBg.setColor(caution ? Color.rgb(220, 86, 86) : CYAN_ACCENT);
      dot.setBackground(dotBg);
      LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(ctx, 7), dp(ctx, 7));
      dLp.topMargin = dp(ctx, 6);
      dLp.rightMargin = dp(ctx, 9);
      row.addView(dot, dLp);

      TextView itemTv = new TextView(ctx);
      itemTv.setText(checklist.get(i));
      itemTv.setTextSize(13f);
      itemTv.setTextColor(ink);
      itemTv.setLineSpacing(dp(ctx, 3), 1f);
      row.addView(itemTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

      LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
      if (i > 0) rLp.topMargin = dp(ctx, 8);
      listCard.addView(row, rLp);
     }
     LinearLayout.LayoutParams lcLp = new LinearLayout.LayoutParams(
       ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
     lcLp.topMargin = topGap;
     body.addView(listCard, lcLp);
     topGap = dp(ctx, 12);
    }

    if (customBodyView != null) {
     if (customBodyView.getParent() instanceof ViewGroup) {
      ((ViewGroup) customBodyView.getParent()).removeView(customBodyView);
     }
     LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
       ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
     cLp.topMargin = topGap;
     body.addView(customBodyView, cLp);
     topGap = dp(ctx, 12);
    }

    if (noteBannerText != null && !noteBannerText.trim().isEmpty()) {
     TextView noteTv = new TextView(ctx);
     noteTv.setText(noteBannerText.trim());
     noteTv.setTextSize(12.5f);
     noteTv.setTypeface(Typeface.DEFAULT_BOLD);
     noteTv.setTextColor(noteInk);
     noteTv.setLineSpacing(dp(ctx, 3), 1f);
     noteTv.setPadding(dp(ctx, 12), dp(ctx, 9), dp(ctx, 12), dp(ctx, 9));
     GradientDrawable nb = new GradientDrawable();
     nb.setColor(noteBg);
     nb.setCornerRadius(dp(ctx, 10));
     nb.setStroke(dp(ctx, 1), noteStroke);
     noteTv.setBackground(nb);
     LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(
       ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
     nLp.topMargin = topGap;
     body.addView(noteTv, nLp);
     topGap = dp(ctx, 10);
    }

    if (footnoteText != null && !footnoteText.trim().isEmpty()) {
     TextView fnTv = new TextView(ctx);
     fnTv.setText(footnoteText.trim());
     fnTv.setTextSize(10.8f);
     fnTv.setTypeface(Typeface.MONOSPACE);
     fnTv.setTextColor(muted);
     fnTv.setLineSpacing(dp(ctx, 2), 1f);
     LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(
       ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
     fLp.topMargin = topGap;
     body.addView(fnTv, fLp);
    }

    card.addView(scroll, new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
   }

   // 3. Luminous Game Divider + Real-Game-Sprite Action Footer
   boolean hasPos = posLabel != null;
   boolean hasNeg = negLabel != null;
   boolean hasNeu = neuLabel != null;
   if (hasPos || hasNeg || hasNeu) {
    ImageView divider = new ImageView(ctx);
    divider.setImageResource(R.drawable.game_line_divider);
    divider.setScaleType(ImageView.ScaleType.FIT_XY);
    divider.setAlpha(isDark ? 0.55f : 0.85f);
    card.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 6)));

    LinearLayout footer = new LinearLayout(ctx);
    footer.setOrientation(LinearLayout.VERTICAL);
    footer.setBackgroundColor(footerBg);
    footer.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 14));

    int btnCount = (hasPos ? 1 : 0) + (hasNeg ? 1 : 0) + (hasNeu ? 1 : 0);
    if (btnCount == 3) {
     // Primary full-width on top, secondary + neutral side-by-side underneath for zero crowding
     footer.addView(makeGameButton(dialog, posLabel, AlertDialog.BUTTON_POSITIVE, posClick, true, caution),
       new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 46)));
     LinearLayout subRow = new LinearLayout(ctx);
     subRow.setOrientation(LinearLayout.HORIZONTAL);
     LinearLayout.LayoutParams srLp = new LinearLayout.LayoutParams(
       ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
     srLp.topMargin = dp(ctx, 8);
     LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, dp(ctx, 44), 1f);
     leftLp.rightMargin = dp(ctx, 8);
     subRow.addView(makeGameButton(dialog, neuLabel, AlertDialog.BUTTON_NEUTRAL, neuClick, false, false), leftLp);
     subRow.addView(makeGameButton(dialog, negLabel, AlertDialog.BUTTON_NEGATIVE, negClick, false, false),
       new LinearLayout.LayoutParams(0, dp(ctx, 44), 1f));
     footer.addView(subRow, srLp);
    } else if (btnCount == 2) {
     LinearLayout row = new LinearLayout(ctx);
     row.setOrientation(LinearLayout.HORIZONTAL);
     if (hasNeg && hasPos) {
      LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, dp(ctx, 46), 1f);
      leftLp.rightMargin = dp(ctx, 10);
      row.addView(makeGameButton(dialog, negLabel, AlertDialog.BUTTON_NEGATIVE, negClick, false, false), leftLp);
      row.addView(makeGameButton(dialog, posLabel, AlertDialog.BUTTON_POSITIVE, posClick, true, caution),
        new LinearLayout.LayoutParams(0, dp(ctx, 46), 1.18f));
     } else if (hasNeu && hasPos) {
      LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, dp(ctx, 46), 1f);
      leftLp.rightMargin = dp(ctx, 10);
      row.addView(makeGameButton(dialog, neuLabel, AlertDialog.BUTTON_NEUTRAL, neuClick, false, false), leftLp);
      row.addView(makeGameButton(dialog, posLabel, AlertDialog.BUTTON_POSITIVE, posClick, true, caution),
        new LinearLayout.LayoutParams(0, dp(ctx, 46), 1.18f));
     } else {
      LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, dp(ctx, 46), 1f);
      leftLp.rightMargin = dp(ctx, 10);
      row.addView(makeGameButton(dialog, negLabel, AlertDialog.BUTTON_NEGATIVE, negClick, false, false), leftLp);
      row.addView(makeGameButton(dialog, neuLabel, AlertDialog.BUTTON_NEUTRAL, neuClick, false, false),
        new LinearLayout.LayoutParams(0, dp(ctx, 46), 1f));
     }
     footer.addView(row, new LinearLayout.LayoutParams(
       ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    } else {
     CharSequence lbl = hasPos ? posLabel : (hasNeg ? negLabel : neuLabel);
     int which = hasPos ? AlertDialog.BUTTON_POSITIVE : (hasNeg ? AlertDialog.BUTTON_NEGATIVE : AlertDialog.BUTTON_NEUTRAL);
     DialogInterface.OnClickListener l = hasPos ? posClick : (hasNeg ? negClick : neuClick);
     footer.addView(makeGameButton(dialog, lbl, which, l, hasPos, hasPos && caution),
       new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 46)));
    }
    card.addView(footer, new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
   }

   return card;
  }

  private Button makeGameButton(
    AlertDialog dialog,
    CharSequence label,
    int which,
    DialogInterface.OnClickListener listener,
    boolean primary,
    boolean coral
  ) {
   Button b = new Button(ctx);
   b.setText(label);
   b.setAllCaps(false);
   b.setSingleLine(true);
   b.setEllipsize(TextUtils.TruncateAt.END);
   b.setGravity(Gravity.CENTER);
   b.setTextSize(13.5f);
   b.setTypeface(Typeface.DEFAULT_BOLD);
   b.setPadding(dp(ctx, 12), dp(ctx, 4), dp(ctx, 12), dp(ctx, 4));
   b.setStateListAnimator(null);
   int bgRes = primary ? (coral ? R.drawable.game_btn_coral : R.drawable.game_btn_cyan) : R.drawable.game_btn_ice;
   b.setBackground(new Slice(ctx, bgRes, primary ? 48 : 28, primary ? 22 : 16));
   b.setTextColor(primary ? Color.WHITE : Color.rgb(29, 52, 86));
   b.setOnTouchListener((v, ev) -> {
    if (ev.getAction() == MotionEvent.ACTION_DOWN) v.setAlpha(0.84f);
    else if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) v.setAlpha(1f);
    return false;
   });
   b.setOnClickListener(v -> {
    if (listener != null) listener.onClick(dialog, which);
    dialog.dismiss();
   });
   return b;
  }
 }

 static void skin(AlertDialog dialog) {
  Context c = dialog.getContext();
  boolean dark = dark(c);
  Window w = dialog.getWindow();
  if (w != null) {
   w.setBackgroundDrawable(new LayerDrawable(new Drawable[]{
     new ColorDrawable(dark ? Color.rgb(27, 38, 64) : Color.rgb(255, 255, 255)),
     new Slice(c, dark ? R.drawable.game_panel_dark : R.drawable.game_panel_light, 10)
   }));
  }
  for (int which : new int[]{AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL}) {
   Button b = dialog.getButton(which);
   if (b == null) continue;
   boolean primary = which == AlertDialog.BUTTON_POSITIVE;
   b.setBackground(new Slice(c, primary ? R.drawable.game_btn_cyan : R.drawable.game_btn_ice, primary ? 48 : 28, primary ? 22 : 16));
   b.setTextColor(primary ? Color.rgb(255, 255, 255) : Color.rgb(29, 52, 86));
   b.setTextSize(13f);
   b.setTypeface(Typeface.DEFAULT_BOLD);
   b.setAllCaps(false);
   b.setPadding(dp(c, 16), dp(c, 4), dp(c, 16), dp(c, 4));
   b.setMinHeight(dp(c, 44));
  }
 }

 static int dp(Context c, int n) {
  return Math.round(c.getResources().getDisplayMetrics().density * n);
 }

 /** Nine-slice renderer preserving original Azur game button & panel borders cleanly. */
 static final class Slice extends Drawable {
  final Bitmap image;
  final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  final int cutX, cutY, edgeX, edgeY;

  Slice(Context c, int resource, int cut) { this(c, resource, cut, 10); }

  Slice(Context c, int resource, int cut, int edgeDp) {
   BitmapFactory.Options options = new BitmapFactory.Options();
   options.inScaled = false;
   image = BitmapFactory.decodeResource(c.getResources(), resource, options);
   this.cutX = cut;
   this.cutY = Math.min(cut, Math.max(1, (image.getHeight() - 1) / 3));
   this.edgeX = dp(c, edgeDp);
   this.edgeY = dp(c, Math.min(edgeDp, 10));
  }

  @Override
  public void draw(Canvas canvas) {
   Rect b = getBounds();
   int sw = image.getWidth(), sh = image.getHeight();
   int sx = Math.min(cutX, (sw - 1) / 2), sy = Math.min(cutY, (sh - 1) / 2);
   int dx = Math.min(edgeX, b.width() / 2), dy = Math.min(edgeY, b.height() / 2);
   int[] xs = {0, sx, sw - sx, sw}, ys = {0, sy, sh - sy, sh};
   float[] xd = {b.left, b.left + dx, b.right - dx, b.right}, yd = {b.top, b.top + dy, b.bottom - dy, b.bottom};
   for (int y = 0; y < 3; y++) {
    for (int x = 0; x < 3; x++) {
     canvas.drawBitmap(image, new Rect(xs[x], ys[y], xs[x + 1], ys[y + 1]), new RectF(xd[x], yd[y], xd[x + 1], yd[y + 1]), paint);
    }
   }
  }

  @Override public void setAlpha(int value) { paint.setAlpha(value); invalidateSelf(); }
  @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
  @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
 }
}
