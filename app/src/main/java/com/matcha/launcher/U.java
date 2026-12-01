package com.matcha.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;

import java.text.Normalizer;
import java.util.Locale;

final class U {
    static final Locale LOCALE = Locale.FRENCH;
    static final int DARK = 0xFF1E2A0B;
    static final int OLIVE = 0xFF5E6B25;
    static final int CREAM = 0xFFFFF6E0;

    private U() {}

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    static String normalize(String s) {
        String n = Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    static String cap(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.substring(0, 1).toUpperCase(LOCALE) + s.substring(1);
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("matcha_prefs", Context.MODE_PRIVATE);
    }
}
