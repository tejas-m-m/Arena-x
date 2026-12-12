package com.arenax.android.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.arenax.android.model.ArenaModels.Team;
import com.google.android.material.button.MaterialButton;

/** Reusable ARENA X native Android UI helpers and 4-World theme palette. */
public final class ArenaUi {
    private ArenaUi() {}

    public static class Palette {
        public final int canvas, surface, elevated, border, textPrimary, textSecondary, textMuted;
        public final int accent, accentSoft, accentText, success, warning, danger, info;
        public Palette(int canvas, int surface, int elevated, int border, int textPrimary, int textSecondary, int textMuted,
                       int accent, int accentSoft, int accentText, int success, int warning, int danger, int info) {
            this.canvas = canvas; this.surface = surface; this.elevated = elevated; this.border = border;
            this.textPrimary = textPrimary; this.textSecondary = textSecondary; this.textMuted = textMuted;
            this.accent = accent; this.accentSoft = accentSoft; this.accentText = accentText;
            this.success = success; this.warning = warning; this.danger = danger; this.info = info;
        }
    }

    public static Palette palette(String themeId) {
        if ("marble".equals(themeId) || "light".equals(themeId)) {
            return new Palette(
                0xFFF2EFE8, 0xFFFFFEFA, 0xFFF6F2EA, 0xFFD2CBBF,
                0xFF141618, 0xFF484C52, 0xFF70747C,
                0xFF0E6B47, 0x1E0E6B47, 0xFFFFFFFF,
                0xFF0E6B47, 0xFFB45309, 0xFFC83E2B, 0xFF1D4ED8
            );
        }
        if ("carbon".equals(themeId)) {
            return new Palette(
                0xFF06090D, 0xFF0B1017, 0xFF111822, 0xFF233245,
                0xFFEFF5F8, 0xFF8FA3B5, 0xFF586B7D,
                0xFFD4FF00, 0x22D4FF00, 0xFF06090D,
                0xFF00E599, 0xFFFFB020, 0xFFFF3B5C, 0xFF00D2FF
            );
        }
        if ("championship".equals(themeId)) {
            return new Palette(
                0xFF050711, 0xFF0B0F1D, 0xFF12182D, 0xFF2E3859,
                0xFFFAF7F0, 0xFFB4B8C8, 0xFF707790,
                0xFFE5B84B, 0x24E5B84B, 0xFF050711,
                0xFF34D399, 0xFFFBBF24, 0xFFFB7185, 0xFF60A5FA
            );
        }
        return new Palette(
            0xFF040507, 0xFF0D0F14, 0xFF151921, 0xFF282E3A,
            0xFFF7F8FA, 0xFF9EA7B8, 0xFF677082,
            0xFFFF5514, 0x26FF5514, 0xFFFFFFFF,
            0xFF22C55E, 0xFFF59E0B, 0xFFF43F5E, 0xFF38BDF8
        );
    }

    public static int dp(Context c, int dp) {
        return Math.round(dp * c.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable roundBg(int fillColor, int strokeColor, int radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(radiusPx);
        if (strokeColor != 0) d.setStroke(2, strokeColor);
        return d;
    }

    public static LinearLayout card(Context c, Palette p) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(c, 15);
        box.setPadding(pad, pad, pad, pad);
        box.setBackground(roundBg(p.surface, p.border, dp(c, 14)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 12);
        box.setLayoutParams(lp);
        return box;
    }

    public static LinearLayout elevatedBox(Context c, Palette p) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(c, 12);
        box.setPadding(pad, pad, pad, pad);
        box.setBackground(roundBg(p.elevated, p.border, dp(c, 10)));
        return box;
    }

    public static TextView label(Context c, String text, float sp, int color, boolean bold) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        return tv;
    }

    public static TextView statusBadge(Context c, String status, Palette p) {
        String s = status == null ? "Upcoming" : status;
        int fg = p.textSecondary;
        int bg = 0x22888888;
        String prefix = "";
        switch (s) {
            case "Live" -> { fg = p.danger; bg = 0x26F43F5E; prefix = "● "; }
            case "Active", "Verified", "Available" -> { fg = p.success; bg = 0x2422C55E; prefix = "✓ "; }
            case "Registration Open", "In Use" -> { fg = p.accent; bg = p.accentSoft; prefix = "◷ "; }
            case "Pending", "Maintenance" -> { fg = p.warning; bg = 0x24F59E0B; prefix = "▲ "; }
            case "Scheduled", "Upcoming" -> { fg = p.info; bg = 0x2438BDF8; }
        }
        TextView tv = label(c, prefix + s, 11, fg, true);
        tv.setPadding(dp(c, 9), dp(c, 3), dp(c, 9), dp(c, 3));
        tv.setBackground(roundBg(bg, 0, dp(c, 99)));
        return tv;
    }

    public static TextView teamBadge(Context c, Team tm, int sizeDp) {
        int col = 0xFF475569;
        String code = "TBD";
        if (tm != null) {
            code = tm.shortCode != null ? tm.shortCode : "TBD";
            try { col = Color.parseColor(tm.color); } catch (Exception ignored) {}
        }
        TextView tv = new TextView(c);
        tv.setText(code);
        tv.setTextColor(Color.WHITE);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextSize(Math.max(10, sizeDp / 3f));
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(roundBg(col, 0, dp(c, Math.max(6, sizeDp / 4))));
        int px = dp(c, sizeDp);
        tv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        return tv;
    }

    public static MaterialButton primaryButton(Context c, String text, Palette p) {
        MaterialButton b = new MaterialButton(c);
        b.setText(text);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(p.accent));
        b.setTextColor(p.accentText);
        b.setCornerRadius(dp(c, 8));
        return b;
    }

    public static MaterialButton secondaryButton(Context c, String text, Palette p) {
        MaterialButton b = new MaterialButton(c);
        b.setText(text);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(p.elevated));
        b.setTextColor(p.textPrimary);
        b.setStrokeColor(android.content.res.ColorStateList.valueOf(p.border));
        b.setStrokeWidth(dp(c, 1));
        b.setCornerRadius(dp(c, 8));
        return b;
    }

    public static ProgressBar progressBar(Context c, int pct, Palette p) {
        ProgressBar pb = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgress(Math.max(0, Math.min(100, pct)));
        pb.setProgressTintList(android.content.res.ColorStateList.valueOf(p.accent));
        pb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(p.border));
        return pb;
    }

    public static View header(Context c, String kicker, String title, String subtitle, Palette p) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, 0, 0, dp(c, 10));
        box.addView(label(c, kicker.toUpperCase(), 11, p.accent, true));
        box.addView(label(c, title, 22, p.textPrimary, true));
        if (subtitle != null && !subtitle.isEmpty()) {
            box.addView(label(c, subtitle, 12.5f, p.textSecondary, false));
        }
        return box;
    }

    public static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_SHORT).show();
    }
}
