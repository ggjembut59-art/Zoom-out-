package com.demo.zoomwin;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.widget.TextView;

public class Ui {
    public static final int BG = 0xFF0B0D12;
    public static final int CARD = 0xFF141821;
    public static final int LINE = 0x22FFFFFF;
    public static final int TX = 0xFFEEF1F6;
    public static final int MU = 0xFF8A93A3;
    public static final int A1 = 0xFFFFB020;
    public static final int A2 = 0xFFFF7A1A;
    public static final int DARK = 0xFF1A1206;
    public static final int OK = 0xFF34D399;
    public static final int BAD = 0xFFFF6B6B;

    public static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable box(Context c, int fill, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radius));
        if (stroke != 0) {
            g.setStroke(dp(c, 1), stroke);
        }
        return g;
    }

    public static GradientDrawable grad(Context c, int radius) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{A1, A2});
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    public static GradientDrawable oval(Context c, int fill, int stroke, boolean gradient) {
        GradientDrawable g = gradient
                ? new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{A1, A2})
                : new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        if (!gradient) {
            g.setColor(fill);
        }
        if (stroke != 0) {
            g.setStroke(dp(c, 1), stroke);
        }
        return g;
    }

    public static TextView text(Context c, String s, int sz, int col, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sz);
        t.setTextColor(col);
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }
}
