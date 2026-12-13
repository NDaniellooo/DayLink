package com.daylauncher.daylink.g3pre;

import com.daylauncher.daylink.core.api.Canvas;
import com.daylauncher.daylink.core.api.IconId;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;

/**
 * Implementación de Canvas para 1.17.1 – 1.19.4 usando exclusivamente GuiComponent + PoseStack.
 * Cero OpenGL directo ni reflexión.
 */
public final class PoseStackCanvas extends GuiComponent implements Canvas {
    private final PoseStack pose;
    private final Font font;
    private float globalAlpha = 1.0f;
    private int clipX1 = Integer.MIN_VALUE, clipY1 = Integer.MIN_VALUE;
    private int clipX2 = Integer.MAX_VALUE, clipY2 = Integer.MAX_VALUE;

    public PoseStackCanvas(PoseStack pose) {
        this.pose = pose;
        this.font = Minecraft.getInstance().font;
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
        fillGradient(pose, x1, y1, x2, y2, applyAlpha(topArgb), applyAlpha(bottomArgb));
    }

    @Override
    public void fillRoundRect(float x, float y, float w, float h, float radius, int topArgb, int bottomArgb) {
        int x1 = Math.round(x), y1 = Math.round(y);
        int x2 = Math.round(x + w), y2 = Math.round(y + h);
        int iw = x2 - x1, ih = y2 - y1;
        if (iw <= 0 || ih <= 0) return;
        int r = Math.min(Math.round(radius), Math.min(iw, ih) / 2);
        int tc = applyAlpha(topArgb), bc = applyAlpha(bottomArgb);
        if (r <= 1) { fillRect(x, y, w, h, topArgb, bottomArgb); return; }
        if (y2 - r > y1 + r) {
            fillRect(x1, y1 + r, iw, (y2 - r) - (y1 + r), lerp(tc, bc, r / (float) ih), lerp(tc, bc, (ih - r) / (float) ih));
        }
        for (int dy = 0; dy < r; dy++) {
            float cy = r - dy - 0.5f;
            int inset = Math.max(0, r - (int) Math.round(Math.sqrt(Math.max(0f, r * r - cy * cy))));
            fillRect(x1 + inset, y1 + dy, iw - inset * 2, 1, lerp(tc, bc, dy / (float) ih), lerp(tc, bc, dy / (float) ih));
            fillRect(x1 + inset, y2 - 1 - dy, iw - inset * 2, 1, lerp(tc, bc, (ih - 1 - dy) / (float) ih), lerp(tc, bc, (ih - 1 - dy) / (float) ih));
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
        if (text == null || text.isEmpty()) return;
        if (y < clipY1 - 10 || y > clipY2 + 2) return;
        int col = applyAlpha(argb);
        if (((col >>> 24) & 0xFF) <= 3) return;
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(scale, scale, 1f);
        font.draw(pose, bold ? "§l" + text : text, 0, 0, col);
        pose.popPose();
    }

    @Override public float measureText(String text, float scale, boolean bold) { return text == null ? 0f : font.width(bold ? "§l" + text : text) * scale; }

    @Override
    public void drawIcon(IconId icon, float x, float y, float size, int argb) {
        String sym = icon == IconId.SPARKLE ? "✦" : icon == IconId.PLAY ? "▶" : icon == IconId.GEAR ? "⚙" : icon == IconId.REFRESH ? "↻" : "•";
        drawText(sym, x, y, Math.max(0.65f, size / 9f), argb, false);
    }

    @Override
    public void drawSkinFace(String username, float x, float y, float size, float alpha) {
        // Fallback seguro sin llamadas directas a OpenGL; en 1.17–1.19 dibuja avatar estilizado
        int hash = username == null ? 0 : username.hashCode();
        int rgb = 0x334155 | ((hash & 0x7F7F7F));
        fillRoundRect(x, y, size, size, 3f, 0xFF000000 | rgb, 0xFF000000 | rgb);
    }

    @Override public void pushClip(int x, int y, int w, int h) { clipX1 = x; clipY1 = y; clipX2 = x + w; clipY2 = y + h; }
    @Override public void popClip() { clipX1 = Integer.MIN_VALUE; clipY1 = Integer.MIN_VALUE; clipX2 = Integer.MAX_VALUE; clipY2 = Integer.MAX_VALUE; }

    private int applyAlpha(int argb) { return (Math.round(((argb >>> 24) & 0xFF) * globalAlpha) << 24) | (argb & 0x00FFFFFF); }
    private static int lerp(int c1, int c2, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int a = Math.round(((c1 >>> 24) & 0xFF) + (((c2 >>> 24) & 0xFF) - ((c1 >>> 24) & 0xFF)) * t);
        int r = Math.round(((c1 >>> 16) & 0xFF) + (((c2 >>> 16) & 0xFF) - ((c1 >>> 16) & 0xFF)) * t);
        int g = Math.round(((c1 >>> 8) & 0xFF) + (((c2 >>> 8) & 0xFF) - ((c1 >>> 8) & 0xFF)) * t);
        int b = Math.round((c1 & 0xFF) + ((c2 & 0xFF) - (c1 & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
