package com.daylauncher.daylink.core.ui;

/** Paletas exactas de las 2 interfaces (Turquesa para Voz 3D, Morado para Amigos en Pausa). */
public final class UiTheme {
    // Interfaz 1 — Voz 3D (Turquesa)
    public static final int TURQUOISE = 0x5FD0D6;
    public static final int TURQUOISE_BRIGHT = 0x67E4EE;
    public static final int VOICE_PANEL_TOP = 0x162228;
    public static final int VOICE_PANEL_BOT = 0x101A20;

    // Interfaz 2 — Amigos Pausa (Morado/Lila)
    public static final int PURPLE = 0xA78BFA;
    public static final int PURPLE_DEEP = 0x7C5CE6;
    public static final int ONLINE_GREEN = 0x4ADE80;
    public static final int OFFLINE_GRAY = 0x9CA3AF;
    public static final int FRIENDS_PANEL_TOP = 0x131624;
    public static final int FRIENDS_PANEL_BOT = 0x0E101A;

    private UiTheme() {}

    public static int argb(int rgb, float alpha01) {
        int a = Math.max(0, Math.min(255, Math.round(alpha01 * 255f)));
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    public static float easeOutCubic(float t) {
        float c = Math.max(0f, Math.min(1f, t));
        float inv = 1f - c;
        return 1f - inv * inv * inv;
    }

    public static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    public static boolean hit(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
