package com.example.oareimbursejava.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.oareimbursejava.model.Models;

/**
 * 1:1 对应 styles.css 设计系统（暖纸底 + 学院墨绿 + 细边框 + 小圆角）。
 */
public final class UiKit {

    public static int dp(Context ctx, float dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, ctx.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable roundBg(Context ctx, int fillColor, int strokeColor, float strokeDp, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fillColor);
        d.setCornerRadius(dp(ctx, radiusDp));
        if (strokeDp > 0 && strokeColor != 0) {
            d.setStroke(Math.max(1, dp(ctx, strokeDp)), strokeColor);
        }
        return d;
    }

    public static GradientDrawable dashedBg(Context ctx, int fillColor, int strokeColor, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fillColor);
        d.setCornerRadius(dp(ctx, radiusDp));
        d.setStroke(Math.max(1, dp(ctx, 1.2f)), strokeColor, dp(ctx, 5), dp(ctx, 4));
        return d;
    }

    public static GradientDrawable circleBg(Context ctx, int fillColor, int strokeColor, float strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(fillColor);
        if (strokeDp > 0 && strokeColor != 0) {
            d.setStroke(Math.max(1, dp(ctx, strokeDp)), strokeColor);
        }
        return d;
    }

    public static TextView serifHeading(Context ctx, String text, float sp) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTypeface(Typeface.SERIF, Typeface.BOLD);
        tv.setTextColor(Models.INK);
        tv.setLetterSpacing(0.04f);
        return tv;
    }

    public static TextView text(Context ctx, String text, float sp, int color, boolean bold) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    public static TextView btnPrimary(Context ctx, String label, boolean small) {
        TextView b = new TextView(ctx);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, small ? 12.5f : 14f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setBackground(roundBg(ctx, Models.PRIMARY, Models.PRIMARY, 1f, small ? 7f : 8f));
        int ph = dp(ctx, small ? 12 : 18);
        int pv = dp(ctx, small ? 6 : 9);
        b.setPadding(ph, pv, ph, pv);
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    public static void setBtnPrimaryEnabled(Context ctx, TextView b, boolean enabled, boolean small) {
        b.setEnabled(enabled);
        int col = enabled ? Models.PRIMARY : 0xFFC6C2B4;
        b.setBackground(roundBg(ctx, col, col, 1f, small ? 7f : 8f));
    }

    public static TextView btnGhost(Context ctx, String label, boolean small) {
        return btnGhost(ctx, label, small, Models.INK_2, Models.LINE_2);
    }

    public static TextView btnGhost(Context ctx, String label, boolean small, int textColor, int borderColor) {
        TextView b = new TextView(ctx);
        b.setText(label);
        b.setTextColor(textColor);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, small ? 12.5f : 13.5f);
        b.setTypeface(Typeface.DEFAULT, Typeface.NORMAL);
        b.setGravity(Gravity.CENTER);
        b.setBackground(roundBg(ctx, Models.CARD, borderColor, 1f, small ? 7f : 8f));
        int ph = dp(ctx, small ? 11 : 16);
        int pv = dp(ctx, small ? 6 : 9);
        b.setPadding(ph, pv, ph, pv);
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    public static TextView tag(Context ctx, String label, String colorKey) {
        int[] c = Models.colorPair(colorKey);
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(c[1]);
        tv.setBackground(roundBg(ctx, c[0], 0, 0, 6f));
        tv.setPadding(dp(ctx, 8), dp(ctx, 2), dp(ctx, 8), dp(ctx, 2));
        tv.setSingleLine(true);
        return tv;
    }

    public static TextView avatar(Context ctx, String ch, int bgColor, int sizeDp) {
        TextView tv = new TextView(ctx);
        tv.setText(ch);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeDp <= 28 ? 12f : 14f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(roundBg(ctx, bgColor, 0, 0, sizeDp <= 28 ? 7f : 8f));
        int px = dp(ctx, sizeDp);
        tv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        return tv;
    }

    public static LinearLayout iconBadge(Context ctx, String iconName, String colorKey, int boxDp, int iconDp) {
        int[] c = Models.colorPair(colorKey);
        LinearLayout box = new LinearLayout(ctx);
        box.setGravity(Gravity.CENTER);
        box.setBackground(roundBg(ctx, c[0], c[2], 1f, 9f));
        int px = dp(ctx, boxDp);
        box.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        box.addView(IconFactory.iconView(ctx, iconName, iconDp, c[1]));
        return box;
    }

    public static LinearLayout panel(Context ctx) {
        LinearLayout p = new LinearLayout(ctx);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setBackground(roundBg(ctx, Models.CARD, Models.LINE, 1f, 10f));
        int pad = dp(ctx, 16);
        p.setPadding(pad, pad, pad, pad);
        p.setElevation(dp(ctx, 1));
        return p;
    }

    public static LinearLayout emptyBox(Context ctx, String iconName, String message, String btnText, View.OnClickListener btnAction) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackground(dashedBg(ctx, Models.CARD, Models.LINE_2, 10f));
        box.setPadding(dp(ctx, 20), dp(ctx, 36), dp(ctx, 20), dp(ctx, 36));
        ImageView iv = IconFactory.iconView(ctx, iconName, 34, Models.INK_3);
        iv.setAlpha(0.6f);
        box.addView(iv);
        TextView tv = text(ctx, message, 13f, Models.INK_3, false);
        tv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(ctx, 8);
        box.addView(tv, lp);
        if (btnText != null && btnAction != null) {
            TextView b = btnGhost(ctx, btnText, true);
            b.setOnClickListener(btnAction);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = dp(ctx, 12);
            box.addView(b, blp);
        }
        return box;
    }

    public static LinearLayout blockTitle(Context ctx, String title, String subtitle) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        View bar = new View(ctx);
        bar.setBackground(roundBg(ctx, Models.PRIMARY, 0, 0, 2f));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(ctx, 4), dp(ctx, 16));
        blp.rightMargin = dp(ctx, 8);
        row.addView(bar, blp);
        row.addView(text(ctx, title, 15.5f, Models.INK, true));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = text(ctx, subtitle, 12f, Models.INK_3, false);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.leftMargin = dp(ctx, 8);
            row.addView(sub, slp);
        }
        return row;
    }

    public static View divider(Context ctx) {
        View v = new View(ctx);
        v.setBackgroundColor(Models.LINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(ctx, 1))));
        return v;
    }

    public static LinearLayout filterPill(Context ctx, String label, int count, boolean active, View.OnClickListener click) {
        LinearLayout pill = new LinearLayout(ctx);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(roundBg(ctx, active ? Models.PRIMARY : Models.CARD, active ? Models.PRIMARY : Models.LINE_2, 1f, 17f));
        pill.setPadding(dp(ctx, 13), dp(ctx, 6), dp(ctx, 13), dp(ctx, 6));
        pill.setClickable(true);
        pill.setOnClickListener(click);
        TextView tv = text(ctx, label, 12.5f, active ? Color.WHITE : Models.INK_2, active);
        pill.addView(tv);
        if (count >= 0) {
            TextView em = text(ctx, String.valueOf(count), 11f, active ? Color.WHITE : Models.INK_2, active);
            em.setBackground(roundBg(ctx, active ? 0x38FFFFFF : 0x1422312B, 0, 0, 8f));
            em.setPadding(dp(ctx, 6), dp(ctx, 1), dp(ctx, 6), dp(ctx, 1));
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            elp.leftMargin = dp(ctx, 6);
            pill.addView(em, elp);
        }
        return pill;
    }

    public static LinearLayout pagerBar(Context ctx, String infoText, int cur, int pages, PageClickListener listener) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(ctx, 12), 0, dp(ctx, 4));
        TextView info = text(ctx, infoText, 12f, Models.INK_3, false);
        info.setEllipsize(TextUtils.TruncateAt.END);
        info.setSingleLine(true);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(info, ilp);

        TextView prev = pagerBtn(ctx, "上一页", false, cur > 1);
        if (cur > 1) prev.setOnClickListener(v -> listener.onPage(cur - 1));
        row.addView(prev);

        for (Object p : Models.pageList(cur, pages)) {
            if (p instanceof String) {
                TextView dots = text(ctx, "…", 12f, Models.INK_3, false);
                dots.setPadding(dp(ctx, 4), 0, dp(ctx, 4), 0);
                row.addView(dots);
            } else {
                int num = (Integer) p;
                TextView pb = pagerBtn(ctx, String.valueOf(num), num == cur, true);
                pb.setOnClickListener(v -> listener.onPage(num));
                row.addView(pb);
            }
        }

        TextView next = pagerBtn(ctx, "下一页", false, cur < pages);
        if (cur < pages) next.setOnClickListener(v -> listener.onPage(cur + 1));
        row.addView(next);
        return row;
    }

    private static TextView pagerBtn(Context ctx, String label, boolean on, boolean enabled) {
        TextView b = text(ctx, label, 12f, on ? Color.WHITE : Models.INK_2, on);
        b.setGravity(Gravity.CENTER);
        b.setBackground(roundBg(ctx, on ? Models.PRIMARY : Models.CARD, on ? Models.PRIMARY : Models.LINE_2, 1f, 6f));
        b.setPadding(dp(ctx, 9), dp(ctx, 5), dp(ctx, 9), dp(ctx, 5));
        b.setAlpha(enabled ? 1f : 0.4f);
        b.setEnabled(enabled);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(ctx, 5);
        b.setLayoutParams(lp);
        return b;
    }

    public interface PageClickListener {
        void onPage(int page);
    }
}
