package com.ahmed.iqama;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.TextView;

final class Ui {
    static final int BG = 0xFF10201C, CARD = 0xFF1A312A, TEXT = 0xFFF1EFE6, MUTED = 0xFFA9BDB3, ACCENT = 0xFFE9B949;

    private Ui() {}

    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static TextView text(Context c, String s, int sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static GradientDrawable round(Context c, int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    static Button button(Context c, String s, boolean primary) {
        Button b = new Button(c);
        b.setText(s);
        b.setTextSize(16);
        b.setTextColor(primary ? BG : TEXT);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(round(c, primary ? ACCENT : 0xFF2A473E, 16));
        return b;
    }
}
