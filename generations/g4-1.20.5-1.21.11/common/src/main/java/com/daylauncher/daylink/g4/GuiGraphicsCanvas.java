package com.daylauncher.daylink.g4;

import com.daylauncher.daylink.core.api.Canvas;
import com.daylauncher.daylink.core.api.IconId;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Implementación Full HD (resolución nativa 1:1 de píxeles físicos con anti-aliasing)
 * de la interfaz Canvas usando únicamente GuiGraphics oficial.
 */
public final class GuiGraphicsCanvas implements Canvas {
    private final GuiGraphics g;
    private final Minecraft mc;
    private final Font font;
    private final float guiScale;
    private final float invScale;
    private float alpha = 1.0f;

    public GuiGraphicsCanvas(GuiGraphics guiGraphics) {
        this.g = guiGraphics;
        this.mc = Minecraft.getInstance();
        this.font = mc.font;
        double s = mc.getWindow() != null ? mc.getWindow().getGuiScale() : 1.0;
        this.guiScale = (float) Math.max(1.0, s);
        this.invScale = 1.0f / this.guiScale;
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

    private void beginNative() {
        g.pose().pushPose();
        g.pose().scale(invScale, invScale, 1.0f);
    }

    private void endNative() {
        g.pose().popPose();
    }

    @Override
    public void fillRect(float x, float y, float w, float h, int topArgb, int bottomArgb) {
        if (w <= 0f || h <= 0f) return;
        int x1 = Math.round(x * guiScale);
        int y1 = Math.round(y * guiScale);
        int x2 = Math.max(x1 + 1, Math.round((x + w) * guiScale));
        int y2 = Math.max(y1 + 1, Math.round((y + h) * guiScale));
        int cTop = mulAlpha(topArgb, 1.0f);
        int cBot = mulAlpha(bottomArgb, 1.0f);
        beginNative();
        if (cTop == cBot) {
            g.fill(x1, y1, x2, y2, cTop);
        } else {
            g.fillGradient(x1, y1, x2, y2, cTop, cBot);
        }
        endNative();
    }

    @Override
    public void fillRoundRect(float x, float y, float w, float h, float radius, int topArgb, int bottomArgb) {
        if (w <= 0f || h <= 0f) return;
        float px = x * guiScale;
        float py = y * guiScale;
        float pw = w * guiScale;
        float ph = h * guiScale;
        float r = Math.min(Math.max(0f, radius * guiScale), Math.min(pw, ph) * 0.5f);

        int ix1 = Math.round(px);
        int iy1 = Math.round(py);
        int ix2 = Math.max(ix1 + 1, Math.round(px + pw));
        int iy2 = Math.max(iy1 + 1, Math.round(py + ph));
        int ri = Math.round(r);

        int cTop = mulAlpha(topArgb, 1.0f);
        int cBot = mulAlpha(bottomArgb, 1.0f);

        beginNative();
        if (ri <= 1) {
            g.fillGradient(ix1, iy1, ix2, iy2, cTop, cBot);
            endNative();
            return;
        }

        int totalH = Math.max(1, iy2 - iy1);
        // Cuerpo central plano con degradado nativo
        int midY1 = iy1 + ri;
        int midY2 = iy2 - ri;
        if (midY2 > midY1) {
            int mc1 = lerpColor(cTop, cBot, (midY1 - iy1) / (float) totalH);
            int mc2 = lerpColor(cTop, cBot, (midY2 - iy1) / (float) totalH);
            g.fillGradient(ix1, midY1, ix2, midY2, mc1, mc2);
        }

        // Esquinas superiores e inferiores en resolución física Full HD con anti-aliasing de 1px
        for (int row = 0; row < ri; row++) {
            float dy = (ri - row) - 0.5f;
            float dx = (float) Math.sqrt(Math.max(0f, r * r - dy * dy));
            float inset = Math.max(0f, r - dx);
            int fullInset = (int) Math.floor(inset);
            float frac = 1.0f - (inset - fullInset);

            int sx1 = ix1 + fullInset;
            int sx2 = ix2 - fullInset;
            if (sx2 <= sx1) continue;

            // Fila superior
            int ty = iy1 + row;
            int colT = lerpColor(cTop, cBot, row / (float) totalH);
            if (sx2 - sx1 > 2) {
                g.fill(sx1 + 1, ty, sx2 - 1, ty + 1, colT);
                int edgeT = mulAlpha(colT, frac);
                g.fill(sx1, ty, sx1 + 1, ty + 1, edgeT);
                g.fill(sx2 - 1, ty, sx2, ty + 1, edgeT);
            } else {
                g.fill(sx1, ty, sx2, ty + 1, mulAlpha(colT, frac));
            }

            // Fila inferior
            int by = iy2 - 1 - row;
            if (by != ty) {
                int colB = lerpColor(cTop, cBot, (by - iy1) / (float) totalH);
                if (sx2 - sx1 > 2) {
                    g.fill(sx1 + 1, by, sx2 - 1, by + 1, colB);
                    int edgeB = mulAlpha(colB, frac);
                    g.fill(sx1, by, sx1 + 1, by + 1, edgeB);
                    g.fill(sx2 - 1, by, sx2, by + 1, edgeB);
                } else {
                    g.fill(sx1, by, sx2, by + 1, mulAlpha(colB, frac));
                }
            }
        }
        endNative();
    }

    @Override
    public void strokeRoundRectGradient(
            float x, float y, float w, float h, float radius, float thickness,
            int topLeftArgb, int topRightArgb, int bottomRightArgb, int bottomLeftArgb
    ) {
        if (w <= 0f || h <= 0f || thickness <= 0f) return;
        float px = x * guiScale;
        float py = y * guiScale;
        float pw = w * guiScale;
        float ph = h * guiScale;
        float r = Math.min(Math.max(1f, radius * guiScale), Math.min(pw, ph) * 0.5f);
        float th = Math.max(1.0f, thickness * guiScale);
        int thi = Math.max(1, Math.round(th));

        int ix1 = Math.round(px);
        int iy1 = Math.round(py);
        int ix2 = Math.max(ix1 + 1, Math.round(px + pw));
        int iy2 = Math.max(iy1 + 1, Math.round(py + ph));
        int ri = Math.round(r);

        int cTL = mulAlpha(topLeftArgb, 1.0f);
        int cTR = mulAlpha(topRightArgb, 1.0f);
        int cBR = mulAlpha(bottomRightArgb, 1.0f);
        int cBL = mulAlpha(bottomLeftArgb, 1.0f);

        beginNative();

        // Lados rectos (superior, inferior, izquierdo, derecho)
        int hStart = ix1 + ri;
        int hEnd = ix2 - ri;
        if (hEnd > hStart) {
            int topMid = lerpColor(cTL, cTR, 0.5f);
            int botMid = lerpColor(cBL, cBR, 0.5f);
            g.fill(hStart, iy1, hEnd, iy1 + thi, topMid);
            g.fill(hStart, iy2 - thi, hEnd, iy2, botMid);
        }
        int vStart = iy1 + ri;
        int vEnd = iy2 - ri;
        if (vEnd > vStart) {
            g.fillGradient(ix1, vStart, ix1 + thi, vEnd, cTL, cBL);
            g.fillGradient(ix2 - thi, vStart, ix2, vEnd, cTR, cBR);
        }

        // 4 arcos de esquina con anti-aliasing SDF en píxeles físicos Full HD
        float rMid = r - th * 0.5f;
        float halfTh = th * 0.5f;
        for (int dy = 0; dy < ri; dy++) {
            for (int dx = 0; dx < ri; dx++) {
                float cx = ri - dx - 0.5f;
                float cy = ri - dy - 0.5f;
                float dist = (float) Math.sqrt(cx * cx + cy * cy);
                float cov = Math.max(0f, Math.min(1f, halfTh + 0.65f - Math.abs(dist - rMid)));
                if (cov <= 0.02f) continue;

                // Top-Left
                g.fill(ix1 + dx, iy1 + dy, ix1 + dx + 1, iy1 + dy + 1, mulAlpha(cTL, cov));
                // Top-Right
                g.fill(ix2 - 1 - dx, iy1 + dy, ix2 - dx, iy1 + dy + 1, mulAlpha(cTR, cov));
                // Bottom-Right
                g.fill(ix2 - 1 - dx, iy2 - 1 - dy, ix2 - dx, iy2 - dy, mulAlpha(cBR, cov));
                // Bottom-Left
                g.fill(ix1 + dx, iy2 - 1 - dy, ix1 + dx + 1, iy2 - dy, mulAlpha(cBL, cov));
            }
        }
        endNative();
    }

    @Override
    public void drawCircle(float cx, float cy, float radius, int argb) {
        if (radius <= 0f) return;
        float pcx = cx * guiScale;
        float pcy = cy * guiScale;
        float pr = Math.max(1f, radius * guiScale);
        int base = mulAlpha(argb, 1.0f);

        int yStart = (int) Math.floor(pcy - pr - 1f);
        int yEnd = (int) Math.ceil(pcy + pr + 1f);
        int xStart = (int) Math.floor(pcx - pr - 1f);
        int xEnd = (int) Math.ceil(pcx + pr + 1f);

        beginNative();
        for (int y = yStart; y <= yEnd; y++) {
            float dy = (y + 0.5f) - pcy;
            for (int x = xStart; x <= xEnd; x++) {
                float dx = (x + 0.5f) - pcx;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                float cov = Math.max(0f, Math.min(1f, pr + 0.5f - dist));
                if (cov > 0.02f) {
                    g.fill(x, y, x + 1, y + 1, mulAlpha(base, cov));
                }
            }
        }
        endNative();
    }

    @Override
    public void drawText(String text, float x, float y, float scale, int argb, boolean bold) {
        if (text == null || text.isEmpty()) return;
        int col = mulAlpha(argb, 1.0f);
        if (((col >>> 24) & 0xFF) < 4) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0f);
        g.pose().scale(scale, scale, 1.0f);
        if (bold) {
            g.drawString(font, Component.literal(text).withStyle(ChatFormatting.BOLD), 0, 0, col, false);
        } else {
            g.drawString(font, text, 0, 0, col, false);
        }
        g.pose().popPose();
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
        float px = x * guiScale;
        float py = y * guiScale;
        float ps = Math.max(4f, size * guiScale);
        float stroke = Math.max(1.4f, ps * 0.11f);
        int col = mulAlpha(argb, 1.0f);

        beginNative();
        switch (icon) {
            case PEOPLE:
                drawNativeRing(px + ps * 0.42f, py + ps * 0.30f, ps * 0.20f, stroke, col);
                drawNativeArc(px + ps * 0.42f, py + ps * 0.88f, ps * 0.34f, stroke, 200f, 340f, col);
                drawNativeRing(px + ps * 0.74f, py + ps * 0.36f, ps * 0.13f, stroke * 0.85f, col);
                drawNativeArc(px + ps * 0.76f, py + ps * 0.84f, ps * 0.22f, stroke * 0.85f, 225f, 330f, col);
                break;
            case SEARCH:
                drawNativeRing(px + ps * 0.44f, py + ps * 0.44f, ps * 0.29f, stroke, col);
                drawNativeLine(px + ps * 0.66f, py + ps * 0.66f, px + ps * 0.90f, py + ps * 0.90f, stroke, col);
                break;
            case PERSON_PLUS:
                drawNativeRing(px + ps * 0.36f, py + ps * 0.32f, ps * 0.19f, stroke, col);
                drawNativeArc(px + ps * 0.36f, py + ps * 0.88f, ps * 0.32f, stroke, 200f, 340f, col);
                drawNativeLine(px + ps * 0.76f, py + ps * 0.30f, px + ps * 0.76f, py + ps * 0.64f, stroke, col);
                drawNativeLine(px + ps * 0.59f, py + ps * 0.47f, px + ps * 0.93f, py + ps * 0.47f, stroke, col);
                break;
            case GEAR:
                drawNativeRing(px + ps * 0.50f, py + ps * 0.50f, ps * 0.26f, stroke, col);
                drawNativeRing(px + ps * 0.50f, py + ps * 0.50f, ps * 0.10f, stroke * 0.8f, col);
                for (int k = 0; k < 8; k++) {
                    double ang = k * Math.PI * 0.25;
                    float x1 = px + ps * 0.50f + (float) Math.cos(ang) * ps * 0.30f;
                    float y1 = py + ps * 0.50f + (float) Math.sin(ang) * ps * 0.30f;
                    float x2 = px + ps * 0.50f + (float) Math.cos(ang) * ps * 0.44f;
                    float y2 = py + ps * 0.50f + (float) Math.sin(ang) * ps * 0.44f;
                    drawNativeLine(x1, y1, x2, y2, stroke * 1.15f, col);
                }
                break;
            case REFRESH:
                drawNativeArc(px + ps * 0.50f, py + ps * 0.50f, ps * 0.34f, stroke, 40f, 315f, col);
                drawNativeLine(px + ps * 0.72f, py + ps * 0.22f, px + ps * 0.86f, py + ps * 0.36f, stroke, col);
                drawNativeLine(px + ps * 0.86f, py + ps * 0.36f, px + ps * 0.66f, py + ps * 0.38f, stroke, col);
                break;
            case MIC:
            case MIC_OFF:
                drawNativeLine(px + ps * 0.50f, py + ps * 0.20f, px + ps * 0.50f, py + ps * 0.56f, ps * 0.26f, col);
                drawNativeArc(px + ps * 0.50f, py + ps * 0.54f, ps * 0.26f, stroke, 15f, 165f, col);
                drawNativeLine(px + ps * 0.50f, py + ps * 0.80f, px + ps * 0.50f, py + ps * 0.92f, stroke, col);
                drawNativeLine(px + ps * 0.34f, py + ps * 0.92f, px + ps * 0.66f, py + ps * 0.92f, stroke, col);
                if (icon == IconId.MIC_OFF) {
                    drawNativeLine(px + ps * 0.16f, py + ps * 0.16f, px + ps * 0.86f, py + ps * 0.86f, stroke * 1.15f, col);
                }
                break;
            case SPEAKER:
            case SPEAKER_OFF:
                g.fill(Math.round(px + ps * 0.16f), Math.round(py + ps * 0.36f),
                        Math.round(px + ps * 0.38f), Math.round(py + ps * 0.64f), col);
                drawNativeLine(px + ps * 0.36f, py + ps * 0.42f, px + ps * 0.56f, py + ps * 0.24f, stroke * 1.1f, col);
                drawNativeLine(px + ps * 0.36f, py + ps * 0.58f, px + ps * 0.56f, py + ps * 0.76f, stroke * 1.1f, col);
                drawNativeLine(px + ps * 0.56f, py + ps * 0.24f, px + ps * 0.56f, py + ps * 0.76f, stroke * 1.1f, col);
                if (icon == IconId.SPEAKER) {
                    drawNativeArc(px + ps * 0.54f, py + ps * 0.50f, ps * 0.22f, stroke, -45f, 45f, col);
                    drawNativeArc(px + ps * 0.54f, py + ps * 0.50f, ps * 0.36f, stroke, -50f, 50f, col);
                } else {
                    drawNativeLine(px + ps * 0.68f, py + ps * 0.36f, px + ps * 0.90f, py + ps * 0.64f, stroke, col);
                    drawNativeLine(px + ps * 0.90f, py + ps * 0.36f, px + ps * 0.68f, py + ps * 0.64f, stroke, col);
                }
                break;
            case SPARKLE:
                drawNativeLine(px + ps * 0.50f, py + ps * 0.12f, px + ps * 0.50f, py + ps * 0.88f, stroke, col);
                drawNativeLine(px + ps * 0.12f, py + ps * 0.50f, px + ps * 0.88f, py + ps * 0.50f, stroke, col);
                drawNativeLine(px + ps * 0.26f, py + ps * 0.26f, px + ps * 0.74f, py + ps * 0.74f, stroke * 0.75f, col);
                drawNativeLine(px + ps * 0.74f, py + ps * 0.26f, px + ps * 0.26f, py + ps * 0.74f, stroke * 0.75f, col);
                break;
            case WAVEFORM:
                drawNativeLine(px + ps * 0.18f, py + ps * 0.38f, px + ps * 0.18f, py + ps * 0.62f, stroke, col);
                drawNativeLine(px + ps * 0.38f, py + ps * 0.20f, px + ps * 0.38f, py + ps * 0.80f, stroke, col);
                drawNativeLine(px + ps * 0.60f, py + ps * 0.30f, px + ps * 0.60f, py + ps * 0.70f, stroke, col);
                drawNativeLine(px + ps * 0.82f, py + ps * 0.40f, px + ps * 0.82f, py + ps * 0.60f, stroke, col);
                break;
            case GLOBE:
                drawNativeRing(px + ps * 0.50f, py + ps * 0.50f, ps * 0.38f, stroke, col);
                drawNativeLine(px + ps * 0.14f, py + ps * 0.50f, px + ps * 0.86f, py + ps * 0.50f, stroke * 0.85f, col);
                drawNativeLine(px + ps * 0.50f, py + ps * 0.14f, px + ps * 0.50f, py + ps * 0.86f, stroke * 0.85f, col);
                break;
            case AUDIO_DEVICE:
                drawNativeArc(px + ps * 0.50f, py + ps * 0.56f, ps * 0.34f, stroke, 180f, 360f, col);
                drawNativeLine(px + ps * 0.18f, py + ps * 0.54f, px + ps * 0.18f, py + ps * 0.82f, stroke * 1.6f, col);
                drawNativeLine(px + ps * 0.82f, py + ps * 0.54f, px + ps * 0.82f, py + ps * 0.82f, stroke * 1.6f, col);
                break;
            case PLAY:
                drawNativeLine(px + ps * 0.28f, py + ps * 0.20f, px + ps * 0.28f, py + ps * 0.80f, stroke * 1.2f, col);
                drawNativeLine(px + ps * 0.28f, py + ps * 0.20f, px + ps * 0.82f, py + ps * 0.50f, stroke * 1.2f, col);
                drawNativeLine(px + ps * 0.28f, py + ps * 0.80f, px + ps * 0.82f, py + ps * 0.50f, stroke * 1.2f, col);
                break;
            case STOP:
                g.fill(Math.round(px + ps * 0.22f), Math.round(py + ps * 0.22f),
                        Math.round(px + ps * 0.78f), Math.round(py + ps * 0.78f), col);
                break;
        }
        endNative();
    }

    private void drawNativeRing(float cx, float cy, float r, float thickness, int argb) {
        float halfTh = Math.max(0.6f, thickness * 0.5f);
        int x1 = (int) Math.floor(cx - r - halfTh - 1f);
        int x2 = (int) Math.ceil(cx + r + halfTh + 1f);
        int y1 = (int) Math.floor(cy - r - halfTh - 1f);
        int y2 = (int) Math.ceil(cy + r + halfTh + 1f);
        for (int y = y1; y <= y2; y++) {
            float dy = (y + 0.5f) - cy;
            for (int x = x1; x <= x2; x++) {
                float dx = (x + 0.5f) - cx;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float cov = Math.max(0f, Math.min(1f, halfTh + 0.55f - Math.abs(d - r)));
                if (cov > 0.03f) {
                    g.fill(x, y, x + 1, y + 1, mulAlpha(argb, cov));
                }
            }
        }
    }

    private void drawNativeArc(float cx, float cy, float r, float thickness, float startDeg, float endDeg, int argb) {
        float halfTh = Math.max(0.6f, thickness * 0.5f);
        int x1 = (int) Math.floor(cx - r - halfTh - 1f);
        int x2 = (int) Math.ceil(cx + r + halfTh + 1f);
        int y1 = (int) Math.floor(cy - r - halfTh - 1f);
        int y2 = (int) Math.ceil(cy + r + halfTh + 1f);
        for (int y = y1; y <= y2; y++) {
            float dy = (y + 0.5f) - cy;
            for (int x = x1; x <= x2; x++) {
                float dx = (x + 0.5f) - cx;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float cov = Math.max(0f, Math.min(1f, halfTh + 0.55f - Math.abs(d - r)));
                if (cov <= 0.03f) continue;
                float deg = (float) Math.toDegrees(Math.atan2(dy, dx));
                if (deg < 0f && startDeg >= 0f) deg += 360f;
                if (deg >= startDeg && deg <= endDeg) {
                    g.fill(x, y, x + 1, y + 1, mulAlpha(argb, cov));
                }
            }
        }
    }

    private void drawNativeLine(float x1, float y1, float x2, float y2, float thickness, int argb) {
        float halfTh = Math.max(0.6f, thickness * 0.5f);
        int minX = (int) Math.floor(Math.min(x1, x2) - halfTh - 1f);
        int maxX = (int) Math.ceil(Math.max(x1, x2) + halfTh + 1f);
        int minY = (int) Math.floor(Math.min(y1, y2) - halfTh - 1f);
        int maxY = (int) Math.ceil(Math.max(y1, y2) + halfTh + 1f);
        float vx = x2 - x1;
        float vy = y2 - y1;
        float lenSq = Math.max(0.0001f, vx * vx + vy * vy);
        for (int y = minY; y <= maxY; y++) {
            float py = y + 0.5f;
            for (int x = minX; x <= maxX; x++) {
                float px = x + 0.5f;
                float t = Math.max(0f, Math.min(1f, ((px - x1) * vx + (py - y1) * vy) / lenSq));
                float projX = x1 + t * vx;
                float projY = y1 + t * vy;
                float d = (float) Math.sqrt((px - projX) * (px - projX) + (py - projY) * (py - projY));
                float cov = Math.max(0f, Math.min(1f, halfTh + 0.55f - d));
                if (cov > 0.03f) {
                    g.fill(x, y, x + 1, y + 1, mulAlpha(argb, cov));
                }
            }
        }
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
        g.setColor(1.0f, 1.0f, 1.0f, Math.max(0f, Math.min(1f, faceAlpha * alpha)));
        // Cabeza base (8x8 en 8,8) + capa de sombrero (8x8 en 40,8)
        g.blit(skin, ix, iy, is, is, 8.0f, 8.0f, 8, 8, 64, 64);
        g.blit(skin, ix, iy, is, is, 40.0f, 8.0f, 8, 8, 64, 64);
        g.setColor(1.0f, 1.0f, 1.0f, 1.0f);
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
