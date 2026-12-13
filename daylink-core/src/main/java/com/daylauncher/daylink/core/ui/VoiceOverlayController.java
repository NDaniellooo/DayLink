package com.daylauncher.daylink.core.ui;

import com.daylauncher.daylink.core.api.AcousticsMode;
import com.daylauncher.daylink.core.api.Canvas;
import com.daylauncher.daylink.core.api.IconId;
import com.daylauncher.daylink.core.api.Platform;
import com.daylauncher.daylink.core.audio.VoiceEngine;
import com.daylauncher.daylink.core.config.DayLinkConfig;

/**
 * Layout, hit-testing, sliders y animación de aparición (200 ms) de la INTERFAZ 1 (Tecla V),
 * escritos 100% contra Canvas en Java 8 puro. Sin fondo ni oscurecimiento.
 */
public final class VoiceOverlayController {
    private static final long ANIM_MS = 200L;

    private final DayLinkConfig config;
    private final VoiceEngine voice;
    private final Platform platform;

    private long openedAtMs = 0L;
    private String statusText = "Listo";
    private int draggingSlider = -1; // 0=Volumen, 1=Ganancia, 2=NoiseGate, 3=Alcance

    // Geometría calculada por tamaño de pantalla (guiScaledWidth / guiScaledHeight)
    private int screenW, screenH;
    private float bannerX, bannerY, bannerW, bannerH;
    private float leftX, leftY, leftW, leftH;
    private float rightX, rightY, rightW, rightH;
    private float capY, capH;

    private final float[][] leftBtnRects = new float[4][4];   // Voz3D, Mic, Audio, Modo
    private final float[][] sliderRects = new float[4][4];    // Vol, Gain, Gate, Range
    private final float[][] modeBtnRects = new float[4][4];   // Auto, Cueva, Cerrado, Aire libre
    private final float[] testBtnRect = new float[4];

    public VoiceOverlayController(DayLinkConfig config, VoiceEngine voice, Platform platform) {
        this.config = config;
        this.voice = voice;
        this.platform = platform;
    }

    public void onOpen(int width, int height) {
        this.openedAtMs = System.currentTimeMillis();
        this.draggingSlider = -1;
        this.statusText = config.voiceEnabled ? "Listo" : "Voz 3D desactivada";
        layout(width, height);
    }

    public void onClose() {
        this.draggingSlider = -1;
        this.voice.setSelfTestEnabled(false);
    }

    public void layout(int width, int height) {
        this.screenW = Math.max(320, width);
        this.screenH = Math.max(200, height);

        float marginX = Math.max(7f, screenW * 0.018f);
        bannerW = UiTheme.clamp(screenW * 0.30f, 154f, 290f);
        bannerH = UiTheme.clamp(screenH * 0.105f, 30f, 44f);
        bannerX = (screenW - bannerW) * 0.5f;
        bannerY = Math.max(6f, screenH * 0.030f);

        float maxSideW = (screenW * 0.42f) - marginX;
        leftW = Math.min(maxSideW, UiTheme.clamp(screenW * 0.242f, 114f, 224f));
        leftH = UiTheme.clamp(screenH * 0.615f, 174f, screenH - 44f);
        leftX = marginX;
        leftY = (screenH - leftH) * 0.5f;

        rightW = leftW;
        rightH = UiTheme.clamp(screenH * 0.435f, 126f, screenH - 60f);
        rightX = screenW - rightW - marginX;
        rightY = (screenH - rightH) * 0.5f;

        capH = UiTheme.clamp(screenH * 0.056f, 16f, 22f);
        capY = screenH - 22f - capH - Math.max(5f, screenH * 0.014f);

        // Panel izquierdo
        float pad = Math.max(7f, leftW * 0.068f);
        float innerW = leftW - pad * 2f;
        float hdrH = Math.max(15f, leftH * 0.105f);
        float availH = leftH - hdrH - pad;

        float btnH = UiTheme.clamp(availH * 0.118f, 16f, 24f);
        float slH = UiTheme.clamp(availH * 0.145f, 19f, 28f);
        float gapS = Math.max(3f, (availH - (btnH * 4f + slH * 3f)) / 7.5f);
        float gapG = gapS * 1.6f;

        float y = leftY + hdrH;
        setRect(leftBtnRects[0], leftX + pad, y, innerW, btnH); y += btnH + gapS;
        setRect(leftBtnRects[1], leftX + pad, y, innerW, btnH); y += btnH + gapS;
        setRect(leftBtnRects[2], leftX + pad, y, innerW, btnH); y += btnH + gapG;

        setRect(sliderRects[0], leftX + pad, y, innerW, slH); y += slH + gapS;
        setRect(sliderRects[1], leftX + pad, y, innerW, slH); y += slH + gapS;
        setRect(sliderRects[2], leftX + pad, y, innerW, slH); y += slH + gapG;

        setRect(leftBtnRects[3], leftX + pad, y, innerW, btnH);

        // Panel derecho
        float rHdrH = Math.max(15f, rightH * 0.145f);
        float ry = rightY + rHdrH;
        setRect(sliderRects[3], rightX + pad, ry, innerW, slH);

        float acLabelH = Math.max(15f, rightH * 0.145f);
        float gridTop = ry + slH + acLabelH;
        float gGapX = Math.max(4f, innerW * 0.045f);
        float gGapY = Math.max(4f, rightH * 0.036f);
        float gW = (innerW - gGapX) * 0.5f;
        float gH = UiTheme.clamp((rightY + rightH - pad - gridTop - btnH - gGapY * 2.5f) * 0.5f, 15f, 22f);

        for (int i = 0; i < 4; i++) {
            int col = i % 2;
            int row = i / 2;
            setRect(modeBtnRects[i], rightX + pad + col * (gW + gGapX), gridTop + row * (gH + gGapY), gW, gH);
        }
        setRect(testBtnRect, rightX + pad, rightY + rightH - pad - btnH, innerW, btnH);
    }

    public void render(Canvas c, double mouseX, double mouseY) {
        float ease = UiTheme.easeOutCubic((System.currentTimeMillis() - openedAtMs) / (float) ANIM_MS);
        float inv = 1f - ease;
        boolean voiceOn = config.voiceEnabled;

        // a) Banner superior
        float by = bannerY - 10f * inv;
        drawGlassBox(c, bannerX, by, bannerW, bannerH, 10f, ease);
        float titleScale = UiTheme.clamp(bannerH / 40f, 0.72f, 0.96f);
        float subScale = titleScale * 0.80f;
        String title = "Chat de Voz 3D · DayLink";
        String sub = "Entorno: " + voice.getEffectiveEnvironment().label;
        float icoS = UiTheme.clamp(bannerH * 0.28f, 8f, 12f);
        float tw = c.measureText(title, titleScale, true);
        float startX = bannerX + Math.max(8f, (bannerW - (icoS + 5f + tw)) * 0.5f);
        c.drawIcon(IconId.SPARKLE, startX, by + bannerH * 0.22f - 0.5f, icoS, UiTheme.argb(UiTheme.TURQUOISE_BRIGHT, ease));
        c.drawText(title, startX + icoS + 5f, by + bannerH * 0.22f, titleScale, UiTheme.argb(0xFFFFFF, ease), true);
        float sw = c.measureText(sub, subScale, false);
        c.drawText(sub, bannerX + (bannerW - sw) * 0.5f, by + bannerH * 0.58f, subScale, UiTheme.argb(0xB4C2C9, 0.90f * ease), false);

        // b) Panel izquierdo "AUDIO & ENTRADA"
        float lxOff = -14f * inv;
        drawGlassBox(c, leftX + lxOff, leftY, leftW, leftH, 11f, ease);
        float pad = Math.max(7f, leftW * 0.068f);
        float hdrScale = UiTheme.clamp(leftW / 215f, 0.66f, 0.80f);
        float hdrIco = Math.max(7f, 9.5f * hdrScale);
        int hdrCol = UiTheme.argb(0x8FA4B0, 0.90f * ease);
        c.drawIcon(IconId.AUDIO_DEVICE, leftX + lxOff + pad, leftY + Math.max(6f, leftH * 0.036f) - 0.5f, hdrIco, hdrCol);
        c.drawText("AUDIO & ENTRADA", leftX + lxOff + pad + hdrIco + 4f, leftY + Math.max(6f, leftH * 0.036f), hdrScale, hdrCol, false);

        drawVoiceBtn(c, leftBtnRects[0], lxOff, voiceOn ? "Voz 3D: ON" : "Voz 3D: OFF",
                voiceOn ? IconId.SPEAKER : IconId.SPEAKER_OFF, true, voiceOn, true, mouseX, mouseY, ease);
        drawVoiceBtn(c, leftBtnRects[1], lxOff, (voiceOn && !config.micMuted) ? "Mic: ON" : "Mic: OFF",
                (voiceOn && !config.micMuted) ? IconId.MIC : IconId.MIC_OFF, true, false, voiceOn, mouseX, mouseY, ease);
        drawVoiceBtn(c, leftBtnRects[2], lxOff, (voiceOn && !config.deafened) ? "Audio: ON" : "Audio: OFF",
                (voiceOn && !config.deafened) ? IconId.SPEAKER : IconId.SPEAKER_OFF, true, false, voiceOn, mouseX, mouseY, ease);

        drawSlider(c, sliderRects[0], lxOff, "Volumen", Math.round(config.masterVolume * 100f) + "%", config.masterVolume, voiceOn, ease);
        drawSlider(c, sliderRects[1], lxOff, "Ganancia Mic", Math.round(config.micGain * 100f) + "%", config.micGain, voiceOn, ease);
        drawSlider(c, sliderRects[2], lxOff, "Noise Gate", Math.round(config.noiseGateDb) + " dB", config.noiseGateDb / 100f, voiceOn, ease);

        drawVoiceBtn(c, leftBtnRects[3], lxOff, config.pushToTalk ? "Modo: Pulsar (C)" : "Modo: Voz automática",
                IconId.WAVEFORM, true, false, voiceOn, mouseX, mouseY, ease);

        // c) Panel derecho "ENTORNO & ACÚSTICA"
        float rxOff = 14f * inv;
        drawGlassBox(c, rightX + rxOff, rightY, rightW, rightH, 11f, ease);
        c.drawIcon(IconId.GLOBE, rightX + rxOff + pad, rightY + Math.max(6f, rightH * 0.052f) - 0.5f, hdrIco, hdrCol);
        c.drawText("ENTORNO & ACÚSTICA", rightX + rxOff + pad + hdrIco + 4f, rightY + Math.max(6f, rightH * 0.052f), hdrScale, hdrCol, false);

        drawSlider(c, sliderRects[3], rxOff, "Alcance 3D", Math.round(config.maxHearDistance) + " blq",
                (config.maxHearDistance - 16f) / 48f, voiceOn, ease);

        float acY = sliderRects[3][1] + sliderRects[3][3] + Math.max(5f, rightH * 0.042f);
        c.drawText("ACÚSTICA 3D", rightX + rxOff + pad, acY, hdrScale * 0.94f,
                UiTheme.argb(0x95AAB5, (voiceOn ? 0.88f : 0.40f) * ease), false);

        AcousticsMode[] allModes = AcousticsMode.values();
        AcousticsMode activeMode = config.getAcousticsModeEnum();
        for (int i = 0; i < 4; i++) {
            drawVoiceBtn(c, modeBtnRects[i], rxOff, allModes[i].label, null, false,
                    allModes[i] == activeMode, voiceOn, mouseX, mouseY, ease);
        }

        boolean testing = voiceOn && voice.isSelfTestEnabled();
        drawVoiceBtn(c, testBtnRect, rxOff, testing ? "Detener prueba 3D" : "▶ Probar voz en 3D",
                null, false, testing, voiceOn, mouseX, mouseY, ease);

        // d) Cápsula inferior "Listo" justo encima de la hotbar
        float capScale = UiTheme.clamp(capH / 22f, 0.72f, 0.88f);
        float capTW = c.measureText(statusText, capScale, false);
        float capW = Math.max(UiTheme.clamp(screenW * 0.105f, 52f, 92f), capTW + 24f);
        float capX = (screenW - capW) * 0.5f;
        float cy = capY + 8f * inv;
        drawGlassBox(c, capX, cy, capW, capH, 6.5f, ease);
        c.drawText(statusText, capX + (capW - capTW) * 0.5f, cy + (capH - 8f * capScale) * 0.5f,
                capScale, UiTheme.argb(0xEAF4F7, 0.94f * ease), false);
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return false;
        // Botón Voz 3D (siempre activo)
        if (hitRect(mx, my, leftBtnRects[0])) {
            config.voiceEnabled = !config.voiceEnabled;
            config.save(platform.getConfigDir());
            voice.syncWithConfig();
            statusText = config.voiceEnabled ? "Listo" : "Voz 3D desactivada";
            return true;
        }
        if (!config.voiceEnabled) return false;

        if (hitRect(mx, my, leftBtnRects[1])) {
            config.micMuted = !config.micMuted;
            config.save(platform.getConfigDir());
            statusText = config.micMuted ? "Micrófono silenciado" : "Listo";
            return true;
        }
        if (hitRect(mx, my, leftBtnRects[2])) {
            config.deafened = !config.deafened;
            config.save(platform.getConfigDir());
            statusText = config.deafened ? "Audio silenciado" : "Listo";
            return true;
        }
        if (hitRect(mx, my, leftBtnRects[3])) {
            config.pushToTalk = !config.pushToTalk;
            config.save(platform.getConfigDir());
            statusText = config.pushToTalk ? "Modo: Pulsar para hablar" : "Listo";
            return true;
        }
        for (int i = 0; i < 4; i++) {
            if (hitRect(mx, my, sliderRects[i])) {
                draggingSlider = i;
                updateSliderFromMouse(i, mx);
                return true;
            }
        }
        AcousticsMode[] allModes = AcousticsMode.values();
        for (int i = 0; i < 4; i++) {
            if (hitRect(mx, my, modeBtnRects[i])) {
                config.setAcousticsModeEnum(allModes[i]);
                config.save(platform.getConfigDir());
                statusText = "Acústica: " + allModes[i].label;
                return true;
            }
        }
        if (hitRect(mx, my, testBtnRect)) {
            boolean next = !voice.isSelfTestEnabled();
            voice.setSelfTestEnabled(next);
            statusText = next ? "Probando voz en 3D..." : "Listo";
            return true;
        }
        return false;
    }

    public boolean mouseDragged(double mx, double my) {
        if (draggingSlider >= 0 && config.voiceEnabled) {
            updateSliderFromMouse(draggingSlider, mx);
            return true;
        }
        return false;
    }

    public void mouseReleased() {
        if (draggingSlider >= 0) {
            draggingSlider = -1;
            config.save(platform.getConfigDir());
        }
    }

    private void updateSliderFromMouse(int idx, double mx) {
        float[] r = sliderRects[idx];
        float norm = UiTheme.clamp((float) ((mx - r[0]) / Math.max(1f, r[2])), 0f, 1f);
        if (idx == 0) config.masterVolume = norm;
        else if (idx == 1) config.micGain = norm;
        else if (idx == 2) config.noiseGateDb = Math.round(norm * 100f);
        else if (idx == 3) config.maxHearDistance = Math.round(16f + norm * 48f);
    }

    public float[] getLeftPanelBounds() { return new float[] { leftX, leftY, leftW, leftH }; }
    public float[] getRightPanelBounds() { return new float[] { rightX, rightY, rightW, rightH }; }
    public String getStatusText() { return statusText; }

    private void drawGlassBox(Canvas c, float x, float y, float w, float h, float r, float a) {
        c.fillRoundRect(x, y, w, h, r, UiTheme.argb(UiTheme.VOICE_PANEL_TOP, 0.74f * a), UiTheme.argb(UiTheme.VOICE_PANEL_BOT, 0.77f * a));
        int rimT = UiTheme.argb(0xE2EEF2, 0.23f * a);
        int rimB = UiTheme.argb(0xB8CDD4, 0.13f * a);
        c.strokeRoundRectGradient(x, y, w, h, r, 1f, rimT, rimT, rimB, rimB);
    }

    private void drawVoiceBtn(Canvas c, float[] r, float xOff, String label, IconId ico,
                              boolean alignLeft, boolean selected, boolean enabled, double mx, double my, float a) {
        float x = r[0] + xOff, y = r[1], w = r[2], h = r[3];
        float rad = Math.min(7.5f, h * 0.36f);
        boolean hov = enabled && UiTheme.hit(mx, my, r[0], r[1], r[2], r[3]);
        float eff = enabled ? a : a * 0.42f;

        if (selected && enabled) {
            c.fillRoundRect(x, y, w, h, rad,
                    UiTheme.argb(hov ? 0x316973 : 0x28565E, 0.82f * eff),
                    UiTheme.argb(hov ? 0x24535C : 0x1D434B, 0.86f * eff));
            int rt = UiTheme.argb(UiTheme.TURQUOISE_BRIGHT, 0.70f * eff);
            int rb = UiTheme.argb(UiTheme.TURQUOISE, 0.46f * eff);
            c.strokeRoundRectGradient(x, y, w, h, rad, 1f, rt, rt, rb, rb);
        } else {
            c.fillRoundRect(x, y, w, h, rad,
                    UiTheme.argb(hov ? 0x263840 : 0x1D2B31, 0.65f * eff),
                    UiTheme.argb(hov ? 0x1E2D34 : 0x162127, 0.70f * eff));
            int rt = UiTheme.argb(0xDCEAEF, (hov ? 0.36f : 0.22f) * eff);
            int rb = UiTheme.argb(0x9AB2BC, (hov ? 0.22f : 0.13f) * eff);
            c.strokeRoundRectGradient(x, y, w, h, rad, 1f, rt, rt, rb, rb);
        }

        float tScale = UiTheme.clamp(h / 24.5f, 0.68f, 0.88f);
        float iSize = Math.min(10.5f, h * 0.50f);
        int tCol = UiTheme.argb(selected && enabled ? 0xF0FDFF : 0xDCE6EB, 0.96f * eff);
        int iCol = UiTheme.argb(selected && enabled ? UiTheme.TURQUOISE_BRIGHT : 0xB8CDD4, 0.94f * eff);
        float ty = y + (h - 8f * tScale) * 0.5f;

        if (alignLeft) {
            float pad = Math.max(6f, h * 0.35f);
            if (ico != null) {
                c.drawIcon(ico, x + pad, y + (h - iSize) * 0.5f, iSize, iCol);
                c.drawText(label, x + pad + iSize + 5f, ty, tScale, tCol, false);
            } else {
                c.drawText(label, x + pad, ty, tScale, tCol, false);
            }
        } else {
            float tw = c.measureText(label, tScale, false);
            c.drawText(label, x + (w - tw) * 0.5f, ty, tScale, tCol, false);
        }
    }

    private void drawSlider(Canvas c, float[] r, float xOff, String label, String valStr, float norm, boolean enabled, float a) {
        float x = r[0] + xOff, y = r[1], w = r[2], h = r[3];
        float eff = enabled ? a : a * 0.40f;
        float tScale = UiTheme.clamp(h / 25f, 0.68f, 0.88f);
        c.drawText(label, x, y, tScale, UiTheme.argb(0xDCE6EB, 0.92f * eff), false);
        float vw = c.measureText(valStr, tScale, false);
        c.drawText(valStr, x + w - vw, y, tScale, UiTheme.argb(0xFFFFFF, 0.97f * eff), false);

        float th = UiTheme.clamp(h * 0.13f, 2.4f, 3.2f);
        float ty = y + h - Math.max(6.5f, th * 2.2f);
        c.fillRoundRect(x, ty, w, th, th * 0.5f, UiTheme.argb(0x3B4C54, 0.72f * eff), UiTheme.argb(0x2A383F, 0.76f * eff));

        float fillW = w * UiTheme.clamp(norm, 0f, 1f);
        if (fillW > 1.5f) {
            int fCol = UiTheme.argb(enabled ? UiTheme.TURQUOISE : 0x6C868E, 0.94f * eff);
            c.fillRoundRect(x, ty, fillW, th, th * 0.5f, fCol, fCol);
        }
        float kr = 3.7f;
        float kx = x + UiTheme.clamp(fillW, kr, Math.max(kr, w - kr));
        c.drawCircle(kx, ty + th * 0.5f, kr, UiTheme.argb(enabled ? UiTheme.TURQUOISE_BRIGHT : 0x7C9096, eff));
    }

    private static void setRect(float[] out, float x, float y, float w, float h) {
        out[0] = x; out[1] = y; out[2] = w; out[3] = h;
    }

    private static boolean hitRect(double mx, double my, float[] r) {
        return UiTheme.hit(mx, my, r[0], r[1], r[2], r[3]);
    }
}
