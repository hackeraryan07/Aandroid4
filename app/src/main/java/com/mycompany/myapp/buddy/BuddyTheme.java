package com.mycompany.myapp.buddy;

import android.graphics.Color;

/**
 * Aesthetic color palettes for Desk Buddy.
 */
public enum BuddyTheme {
    SKY_CYAN(
            "Sky Cyan",
            Color.parseColor("#050811"),
            Color.parseColor("#38BDF8"),
            Color.parseColor("#BAE6FD"),
            Color.parseColor("#FB7185"),
            Color.parseColor("#0F172A"),
            Color.parseColor("#1E293B"),
            Color.parseColor("#164E63")
    ),
    MOCHI_PEACH(
            "Mochi",
            Color.parseColor("#120B10"),
            Color.parseColor("#FDA4AF"),
            Color.parseColor("#FED7AA"),
            Color.parseColor("#F43F5E"),
            Color.parseColor("#1F131B"),
            Color.parseColor("#3B2332"),
            Color.parseColor("#6D2842")
    ),
    MATCHA_MINT(
            "Matcha",
            Color.parseColor("#06100D"),
            Color.parseColor("#34D399"),
            Color.parseColor("#A7F3D0"),
            Color.parseColor("#FB7185"),
            Color.parseColor("#0D1F19"),
            Color.parseColor("#1A3A2F"),
            Color.parseColor("#115E59")
    ),
    LAVENDER_DREAM(
            "Lavender",
            Color.parseColor("#0A0814"),
            Color.parseColor("#C084FC"),
            Color.parseColor("#E9D5FF"),
            Color.parseColor("#F472B6"),
            Color.parseColor("#151126"),
            Color.parseColor("#2B224A"),
            Color.parseColor("#581C87")
    );

    public final String label;
    public final int bgColor;
    public final int primaryColor;
    public final int brightColor;
    public final int blushColor;
    public final int hudBg;
    public final int hudBorder;
    public final int hudActiveBg;

    BuddyTheme(String label, int bgColor, int primaryColor, int brightColor,
               int blushColor, int hudBg, int hudBorder, int hudActiveBg) {
        this.label = label;
        this.bgColor = bgColor;
        this.primaryColor = primaryColor;
        this.brightColor = brightColor;
        this.blushColor = blushColor;
        this.hudBg = hudBg;
        this.hudBorder = hudBorder;
        this.hudActiveBg = hudActiveBg;
    }

    public BuddyTheme next() {
        BuddyTheme[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
