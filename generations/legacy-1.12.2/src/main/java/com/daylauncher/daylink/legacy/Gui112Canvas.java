package com.daylauncher.daylink.legacy;

import com.daylauncher.daylink.core.api.Canvas;
import com.daylauncher.daylink.core.api.IconId;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;

/**
 * Implementación de Canvas para Minecraft 1.12.2 usando únicamente Gui.drawRect y FontRenderer.
 * CERO llamadas directas a GL11/OpenGL ni reflexión.
 */
public final class Gui112Canvas extends Gui implements Canvas {
    private final FontRenderer font;
    private float globalAlpha = 1.0f;
    private int clipX1 = Integer.MIN_VALUE, clipY1 = Integer.MIN_VALUE;
    private int clipX2 = Integer.MAX_VALUE, clipY2 = Integer.MAX_VALUE;

    public Gui112Canvas() {
        this.font = Minecraft.getMinecraft().fontRenderer;
    }

    @Override public void setAlpha(float alpha) { this.globalAlpha = Math.max(0f, Math.min(1f, alpha)); }
    @Override public float getAlpha() { return globalAlpha; }

    @Override
    public void fillRect(float x, float y, float w, float h, int topArgb, int bottomArgb) {
        int x1 = Math.max(clipX1, Math.round(x));
        int y1 = Math.max(clipY1, Math.round(y));
        int x2 = Math.min(clipX2, Math.round(x + w));
        int y2 = Math.min(clipY2, Math.round(y + h));
        if (x2 <= x1 || y2 <= y1) return;
        drawGradientRect(x1, y1, x2, y2, applyAlpha(topArgb), applyAlpha(bottomArgb));
    }

    @Override
    public void fillRoundRect(float x, float y, float w, float h, float radius, int topArgb, int bottomArgb) {
        int x1 = Math.round(x), y1 = Math.round(y);
        int x2 = Math.round(x + w), y2 = Math.round(y + h);
        int iw = x2 - x1, ih = y2 - y1;
        if (iw <= 0 || ih <= 0) return;
        int r = Math.min(Math.round(radius), Math.min(iw, ih) / 2);
        if (r <= 1) { fillRect(x, y, w, h, topArgb, bottomArgb); return; }
        if (y2 - r > y1 + r) fillRect(x1, y1 + r, iw, (y2 - r) - (y1 + r), topArgb, bottomArgb);
        for (int dy = 0; dy < r; dy++) {
            float cy = r - dy - 0.5f;
            int inset = Math.max(0, r - (int) Math.round(Math.sqrt(Math.max(0f, r * r - cy * cy))));
            fillRect(x1 + inset, y1 + dy, iw - inset * 2, 1, topArgb, topArgb);
            fillRect(x1 + inset, y2 - 1 - dy, iw - inset * 2, 1, bottomArgb, bottomArgb);
        }
    }

    @Override
    public void strokeRoundRectGradient(float x, float y, float w, float h, float radius, float thickness, int tl, int tr, int br, int bl) {
        int t = Math.max(1, Math.round(thickness));
        fillRect(x, y, w, t, tl, tr);
        fillRect(x, y + h - t, w, t, bl, br);
        fillRect(x, y, t, h, tl, bl);
        fillRect(x + w - t, y, t, h, tr, br);
    }

    @Override public void drawCircle(float cx, float cy, float radius, int argb) { fillRoundRect(cx - radius, cy - radius, radius * 2f, radius * 2f, radius, argb, argb); }

    @Override
    public void drawText(String text, float x, float y, float scale, int argb, boolean bold) {
        if (text == null || text.isEmpty() || y < clipY1 - 10 || y > clipY2 + 2) return;
        int col = applyAlpha(argb);
        if (((col >>> 24) & 0xFF) <= 3) return;
        font.drawString(bold ? "§l" + text : text, Math.round(x), Math.round(y), col);
    }

    @Override public float measureText(String text, float scale, boolean bold) { return text == null ? 0f : font.getStringWidth(bold ? "§l" + text : text); }

    @Override
    public void drawIcon(IconId icon, float x, float y, float size, int argb) {
        String sym = icon == IconId.SPARKLE ? "✦" : icon == IconId.PLAY ? "▶" : "•";
        drawText(sym, x, y, 1.0f, argb, false);
    }

    @Override
    public void drawSkinFace(String username, float x, float y, float size, float alpha) {
        int hash = username == null ? 0 : username.hashCode();
        int rgb = 0x334155 | (hash & 0x7F7F7F);
        fillRoundRect(x, y, size, size, 3f, 0xFF000000 | rgb, 0xFF000000 | rgb);
    }

    @Override public void pushClip(int x, int y, int w, int h) { clipX1 = x; clipY1 = y; clipX2 = x + w; clipY2 = y + h; }
    @Override public void popClip() { clipX1 = Integer.MIN_VALUE; clipY1 = Integer.MIN_VALUE; clipX2 = Integer.MAX_VALUE; clipY2 = Integer.MAX_VALUE; }

    private int applyAlpha(int argb) { return (Math.round(((argb >>> 24) & 0xFF) * globalAlpha) << 24) | (argb & 0x00FFFFFF); }
}
