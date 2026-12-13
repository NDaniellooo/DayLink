package com.daylauncher.daylink.g4;

import com.daylauncher.daylink.core.api.Canvas;
import com.daylauncher.daylink.core.api.IconId;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Implementación rápida de Canvas para Minecraft 1.21.6 - 1.21.8
 * usando GuiGraphics oficial (Matrix3x2fStack y RenderPipelines.GUI_TEXTURED).
 */
public final class GuiGraphicsCanvas implements Canvas {
    private final GuiGraphics g;
    private final Minecraft mc;
    private final Font font;
    private float alpha = 1.0f;

    public GuiGraphicsCanvas(GuiGraphics guiGraphics) {
        this.g = guiGraphics;
        this.mc = Minecraft.getInstance();
        this.font = mc.font;
    }

    @Override
    public void setAlpha(float alpha) {
        this.alpha = Math.max(0f, Math.min(1f, alpha));
    }

    @Override
    public float getAlpha() {
        return alpha;
    }

    private int mulAlpha(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int na = Math.max(0, Math.min(255, Math.round(a * alpha * factor)));
        return (na << 24) | (argb & 0x00FFFFFF);
    }

    private int lerpColor(int c1, int c2, float t) {
        float ct = Math.max(0f, Math.min(1f, t));
        int a1 = (c1 >>> 24) & 0xFF, r1 = (c1 >>> 16) & 0xFF, g1 = (c1 >>> 8) & 0xFF, b1 = c1 & 0xFF;
        int a2 = (c2 >>> 24) & 0xFF, r2 = (c2 >>> 16) & 0xFF, g2 = (c2 >>> 8) & 0xFF, b2 = c2 & 0xFF;
        int a = Math.round(a1 + (a2 - a1) * ct);
        int r = Math.round(r1 + (r2 - r1) * ct);
        int gr = Math.round(g1 + (g2 - g1) * ct);
        int b = Math.round(b1 + (b2 - b1) * ct);
        return (a << 24) | (r << 16) | (gr << 8) | b;
    }

    @Override
    public void fillRect(float x, float y, float w, float h, int topArgb, int bottomArgb) {
        if (w <= 0f || h <= 0f) return;
        int x1 = Math.round(x);
        int y1 = Math.round(y);
        int x2 = Math.max(x1 + 1, Math.round(x + w));
        int y2 = Math.max(y1 + 1, Math.round(y + h));
        int cTop = mulAlpha(topArgb, 1.0f);
        int cBot = mulAlpha(bottomArgb, 1.0f);
        if (cTop == cBot) {
            g.fill(x1, y1, x2, y2, cTop);
        } else {
            g.fillGradient(x1, y1, x2, y2, cTop, cBot);
        }
    }

    @Override
    public void fillRoundRect(float x, float y, float w, float h, float radius, int topArgb, int bottomArgb) {
        if (w <= 0f || h <= 0f) return;
        int x1 = Math.round(x);
        int y1 = Math.round(y);
        int x2 = Math.max(x1 + 1, Math.round(x + w));
        int y2 = Math.max(y1 + 1, Math.round(y + h));
        int iw = x2 - x1;
        int ih = y2 - y1;
        int r = Math.min(Math.max(0, Math.round(radius)), Math.min(iw, ih) / 2);

        int cTop = mulAlpha(topArgb, 1.0f);
        int cBot = mulAlpha(bottomArgb, 1.0f);

        if (r <= 1) {
            g.fillGradient(x1, y1, x2, y2, cTop, cBot);
            return;
        }

        // Cuerpo central
        if (y2 - r > y1 + r) {
            int mc1 = lerpColor(cTop, cBot, r / (float) ih);
            int mc2 = lerpColor(cTop, cBot, (ih - r) / (float) ih);
            g.fillGradient(x1, y1 + r, x2, y2 - r, mc1, mc2);
        }

        // Esquinas redondeadas por bandas horizontales (pocas llamadas, 100% fluido)
        for (int dy = 0; dy < r; dy++) {
            float cy = (r - dy) - 0.5f;
            int inset = Math.max(0, r - (int) Math.round(Math.sqrt(Math.max(0f, r * r - cy * cy))));
            int sx1 = x1 + inset;
            int sx2 = x2 - inset;
            if (sx2 <= sx1) continue;
            int colT = lerpColor(cTop, cBot, dy / (float) ih);
            int colB = lerpColor(cTop, cBot, (ih - 1 - dy) / (float) ih);
            g.fill(sx1, y1 + dy, sx2, y1 + dy + 1, colT);
            g.fill(sx1, y2 - 1 - dy, sx2, y2 - dy, colB);
        }
    }

    @Override
    public void strokeRoundRectGradient(
            float x, float y, float w, float h, float radius, float thickness,
            int topLeftArgb, int topRightArgb, int bottomRightArgb, int bottomLeftArgb
    ) {
        if (w <= 0f || h <= 0f || thickness <= 0f) return;
        int x1 = Math.round(x);
        int y1 = Math.round(y);
        int x2 = Math.max(x1 + 1, Math.round(x + w));
        int y2 = Math.max(y1 + 1, Math.round(y + h));
        int iw = x2 - x1;
        int ih = y2 - y1;
        int r = Math.min(Math.max(1, Math.round(radius)), Math.min(iw, ih) / 2);
        int t = Math.max(1, Math.round(thickness));

        int cTL = mulAlpha(topLeftArgb, 1.0f);
        int cTR = mulAlpha(topRightArgb, 1.0f);
        int cBR = mulAlpha(bottomRightArgb, 1.0f);
        int cBL = mulAlpha(bottomLeftArgb, 1.0f);

        int topMid = lerpColor(cTL, cTR, 0.5f);
        int botMid = lerpColor(cBL, cBR, 0.5f);

        if (x2 - r > x1 + r) {
            g.fill(x1 + r, y1, x2 - r, y1 + t, topMid);
            g.fill(x1 + r, y2 - t, x2 - r, y2, botMid);
        }
        if (y2 - r > y1 + r) {
            g.fillGradient(x1, y1 + r, x1 + t, y2 - r, cTL, cBL);
            g.fillGradient(x2 - t, y1 + r, x2, y2 - r, cTR, cBR);
        }

        for (int dy = 0; dy < r; dy++) {
            float cy = (r - dy) - 0.5f;
            int inset = Math.max(0, r - (int) Math.round(Math.sqrt(Math.max(0f, r * r - cy * cy))));
            g.fill(x1 + inset, y1 + dy, x1 + inset + t, y1 + dy + 1, cTL);
            g.fill(x2 - inset - t, y1 + dy, x2 - inset, y1 + dy + 1, cTR);
            g.fill(x1 + inset, y2 - 1 - dy, x1 + inset + t, y2 - dy, cBL);
            g.fill(x2 - inset - t, y2 - 1 - dy, x2 - inset, y2 - dy, cBR);
        }
    }

    @Override
    public void drawCircle(float cx, float cy, float radius, int argb) {
        if (radius <= 0f) return;
        fillRoundRect(cx - radius, cy - radius, radius * 2f, radius * 2f, radius, argb, argb);
    }

    @Override
    public void drawText(String text, float x, float y, float scale, int argb, boolean bold) {
        if (text == null || text.isEmpty()) return;
        int col = mulAlpha(argb, 1.0f);
        if (((col >>> 24) & 0xFF) < 4) return;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        if (bold) {
            g.drawString(font, Component.literal(text).withStyle(ChatFormatting.BOLD), 0, 0, col, false);
        } else {
            g.drawString(font, text, 0, 0, col, false);
        }
        g.pose().popMatrix();
    }

    @Override
    public float measureText(String text, float scale, boolean bold) {
        if (text == null || text.isEmpty()) return 0f;
        int w = bold
                ? font.width(Component.literal(text).withStyle(ChatFormatting.BOLD))
                : font.width(text);
        return w * scale;
    }

    @Override
    public void drawIcon(IconId icon, float x, float y, float size, int argb) {
        if (icon == null || size <= 0f) return;
        int col = mulAlpha(argb, 1.0f);
        if (((col >>> 24) & 0xFF) < 4) return;
        String sym;
        switch (icon) {
            case PEOPLE: sym = "☺"; break;
            case SEARCH: sym = "⌕"; break;
            case PERSON_PLUS: sym = "+"; break;
            case GEAR: sym = "⚙"; break;
            case REFRESH: sym = "↻"; break;
            case MIC: sym = "●"; break;
            case MIC_OFF: sym = "✕"; break;
            case SPEAKER: sym = "♪"; break;
            case SPEAKER_OFF: sym = "✕"; break;
            case SPARKLE: sym = "✦"; break;
            case WAVEFORM: sym = "≡"; break;
            case GLOBE: sym = "◎"; break;
            case AUDIO_DEVICE: sym = "♫"; break;
            case PLAY: sym = "▶"; break;
            case STOP: sym = "■"; break;
            default: sym = "•"; break;
        }
        float sc = Math.max(0.55f, size / 9.5f);
        float tw = measureText(sym, sc, false);
        drawText(sym, x + (size - tw) * 0.5f, y + (size - 8f * sc) * 0.5f, sc, argb, false);
    }

    @Override
    public void drawSkinFace(String username, float x, float y, float size, float faceAlpha) {
        ResourceLocation skin = null;
        if (mc.getConnection() != null && username != null && !username.isEmpty()) {
            for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
                if (info.getProfile() != null && username.equalsIgnoreCase(info.getProfile().getName())) {
                    skin = info.getSkin().texture();
                    break;
                }
            }
        }
        if (skin == null) {
            UUID offlineId = UUID.nameUUIDFromBytes(("OfflinePlayer:" + (username == null ? "" : username)).getBytes(StandardCharsets.UTF_8));
            skin = DefaultPlayerSkin.get(offlineId).texture();
        }
        int ix = Math.round(x);
        int iy = Math.round(y);
        int is = Math.max(4, Math.round(size));
        g.blit(RenderPipelines.GUI_TEXTURED, skin, ix, iy, 8.0f, 8.0f, is, is, 8, 8, 64, 64);
        g.blit(RenderPipelines.GUI_TEXTURED, skin, ix, iy, 40.0f, 8.0f, is, is, 8, 8, 64, 64);
    }

    @Override
    public void pushClip(int x, int y, int w, int h) {
        g.enableScissor(x, y, x + Math.max(0, w), y + Math.max(0, h));
    }

    @Override
    public void popClip() {
        g.disableScissor();
    }
}
