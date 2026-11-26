package com.r70.launcher;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared colours, sizes and view factories. No XML layouts: everything is built in code. */
final class Ui {
    static final int BG = 0xFF141A22;
    static final int MINT = 0xFF5DCAA5;
    static final int MINT_LIGHT = 0xFF9FE1CB;
    static final int CREAM = 0xFFF1EFE8;
    static final int TEXT = 0xFFE9EFE9;
    static final int TEXT_2 = 0xFFB4C4BD;
    static final int TEXT_3 = 0xFF6F8A80;
    static final int SELECT = 0x475DCAA5;   // focus pill, ~28% mint
    static final int DIVIDER = 0x1FFFFFFF;

    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics()));
    }

    /** The selection pill itself (used as ListView selector). */
    static GradientDrawable pill(Context c) {
        GradientDrawable on = new GradientDrawable();
        on.setColor(SELECT);
        on.setCornerRadius(dp(c, 14));
        return on;
    }

    /** Rounded pill shown on the focused / pressed row. */
    static Drawable rowBackground(Context c) {
        GradientDrawable on = pill(c);
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, on);
        s.addState(new int[]{android.R.attr.state_pressed}, on);
        s.addState(new int[]{android.R.attr.state_selected}, on);
        s.addState(new int[]{}, new ColorDrawable(Color.TRANSPARENT));
        return s;
    }

    /** Row: optional icon + title + optional subtitle. Tag ids are used by adapters. */
    static LinearLayout row(Context c, boolean withIcon, boolean withSubtitle) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(c, 46));
        r.setPadding(dp(c, 10), dp(c, 4), dp(c, 10), dp(c, 4));
        r.setBackground(rowBackground(c));
        r.setFocusable(true);
        r.setClickable(true);

        if (withIcon) {
            ImageView icon = new ImageView(c);
            icon.setId(R_ICON);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 30), dp(c, 30));
            lp.rightMargin = dp(c, 14);
            r.addView(icon, lp);
        }
        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(c);
        t.setId(R_TITLE);
        t.setTextColor(TEXT);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(t);
        if (withSubtitle) {
            TextView s = new TextView(c);
            s.setId(R_SUB);
            s.setTextColor(TEXT_2);
            s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            s.setSingleLine(true);
            s.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(s);
        }
        r.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return r;
    }

    static final int R_ICON = 0x7f0a0001;
    static final int R_TITLE = 0x7f0a0002;
    static final int R_SUB = 0x7f0a0003;

    static TextView header(Context c, String text) {
        TextView h = new TextView(c);
        h.setText(text);
        h.setTextColor(MINT_LIGHT);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        h.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        h.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 8));
        return h;
    }

    /** Bottom soft-key hint bar, like on classic keypad phones: left / centre / right. */
    static LinearLayout softKeys(Context c, String left, String center, String right) {
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(dp(c, 14), dp(c, 6), dp(c, 14), dp(c, 8));
        String[] labels = {left, center, right};
        int[] gravity = {Gravity.START, Gravity.CENTER_HORIZONTAL, Gravity.END};
        for (int i = 0; i < 3; i++) {
            TextView t = new TextView(c);
            t.setText(labels[i] == null ? "" : labels[i]);
            t.setTextColor(TEXT_2);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            t.setGravity(gravity[i]);
            bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return bar;
    }

    static void noAnim(Activity a) {
        a.overridePendingTransition(0, 0);
    }
}
