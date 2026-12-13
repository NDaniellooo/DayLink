package com.daylauncher.daylink.g4;

import com.daylauncher.daylink.core.api.Canvas;
import com.daylauncher.daylink.core.api.IconId;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Implementación Full HD acelerada por GPU (mallas de quads con anti-aliasing nativo).
 * Mantiene bordes e iconos suaves en 1080p/4K sin bajar FPS (1 draw call por figura).
 */
public final class GuiGraphicsCanvas implements Canvas {
    private static final int CORNER_SEGS = 10;

    private final GuiGraphics g;
    private final Minecraft mc;
    private final Font font;
    private final float aa;
    private float alpha = 1.0f;

    public GuiGraphicsCanvas(GuiGraphics guiGraphics) {
        this.g = guiGraphics;
        this.mc = Minecraft.getInstance();
        this.font = mc.font;
        double s = mc.getWindow() != null ? mc.getWindow().getGuiScale() : 1.0;
        this.aa = 1.0f / (float) Math.max(1.0, s);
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

    private int transparent(int argb) {
        return argb & 0x00FFFFFF;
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

    private int bilerpColor(int tl, int tr, int br, int bl, float u, float v) {
        int top = lerpColor(tl, tr, u);
        int bot = lerpColor(bl, br, u);
        return lerpColor(top, bot, v);
    }

    private void vtx(VertexConsumer vc, Matrix4f mat, float x, float y, int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int gr = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        vc.vertex(mat, x, y, 0.0f).color(r, gr, b, a).endVertex();
    }

    private void quad(VertexConsumer vc, Matrix4f mat,
                      float x0, float y0, int c0,
                      float x1, float y1, int c1,
                      float x2, float y2, int c2,
                      float x3, float y3, int c3) {
        vtx(vc, mat, x0, y0, c0);
        vtx(vc, mat, x1, y1, c1);
        vtx(vc, mat, x2, y2, c2);
        vtx(vc, mat, x3, y3, c3);
    }

    @Override
    public void fillRect(float x, float y, float w, float h, int topArgb, int bottomArgb) {
        if (w <= 0f || h <= 0f) return;
        int cTop = mulAlpha(topArgb, 1.0f);
        int cBot = mulAlpha(bottomArgb, 1.0f);
        if (((cTop >>> 24) & 0xFF) == 0 && ((cBot >>> 24) & 0xFF) == 0) return;

        Matrix4f mat = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        quad(vc, mat,
                x, y, cTop,
                x, y + h, cBot,
                x + w, y + h, cBot,
                x + w, y, cTop);
        g.flush();
    }

    @Override
    public void fillRoundRect(float x, float y, float w, float h, float radius, int topArgb, int bottomArgb) {
        if (w <= 0f || h <= 0f) return;
        int cTop = mulAlpha(topArgb, 1.0f);
        int cBot = mulAlpha(bottomArgb, 1.0f);
        if (((cTop >>> 24) & 0xFF) == 0 && ((cBot >>> 24) & 0xFF) == 0) return;

        float r = Math.min(Math.max(0f, radius), Math.min(w, h) * 0.5f);
        if (r <= aa * 0.5f) {
            fillRect(x, y, w, h, topArgb, bottomArgb);
            return;
        }

        Matrix4f mat = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());

        // 1) Tapa superior (CORNER_SEGS tiras trapezoidales con degradado exacto)
        for (int i = 0; i < CORNER_SEGS; i++) {
            double a0 = (i / (double) CORNER_SEGS) * (Math.PI * 0.5);
            double a1 = ((i + 1) / (double) CORNER_SEGS) * (Math.PI * 0.5);
            float y0 = y + r - r * (float) Math.cos(a0);
            float y1 = y + r - r * (float) Math.cos(a1);
            float dx0 = r * (float) Math.sin(a0);
            float dx1 = r * (float) Math.sin(a1);
            int c0 = lerpColor(cTop, cBot, (y0 - y) / h);
            int c1 = lerpColor(cTop, cBot, (y1 - y) / h);
            quad(vc, mat,
                    x + r - dx0, y0, c0,
                    x + r - dx1, y1, c1,
                    x + w - r + dx1, y1, c1,
                    x + w - r + dx0, y0, c0);
        }

        // 2) Cuerpo central
        if (h > r * 2.0f) {
            int cm1 = lerpColor(cTop, cBot, r / h);
            int cm2 = lerpColor(cTop, cBot, (h - r) / h);
            quad(vc, mat,
                    x, y + r, cm1,
                    x, y + h - r, cm2,
                    x + w, y + h - r, cm2,
                    x + w, y + r, cm1);
        }

        // 3) Tapa inferior
        for (int i = 0; i < CORNER_SEGS; i++) {
            double a0 = (i / (double) CORNER_SEGS) * (Math.PI * 0.5);
            double a1 = ((i + 1) / (double) CORNER_SEGS) * (Math.PI * 0.5);
            float y0 = y + h - r + r * (float) Math.sin(a0);
            float y1 = y + h - r + r * (float) Math.sin(a1);
            float dx0 = r * (float) Math.cos(a0);
            float dx1 = r * (float) Math.cos(a1);
            int c0 = lerpColor(cTop, cBot, (y0 - y) / h);
            int c1 = lerpColor(cTop, cBot, (y1 - y) / h);
            quad(vc, mat,
                    x + r - dx0, y0, c0,
                    x + r - dx1, y1, c1,
                    x + w - r + dx1, y1, c1,
                    x + w - r + dx0, y0, c0);
        }

        // 4) Borde exterior anti-aliasing de 1 píxel físico alrededor de las 4 esquinas
        float[] cxArr = { x + w - r, x + w - r, x + r, x + r };
        float[] cyArr = { y + r, y + h - r, y + h - r, y + r };
        double[] startAng = { -Math.PI * 0.5, 0.0, Math.PI * 0.5, Math.PI };
        for (int corner = 0; corner < 4; corner++) {
            float ccx = cxArr[corner];
            float ccy = cyArr[corner];
            for (int i = 0; i < CORNER_SEGS; i++) {
                double a0 = startAng[corner] + (i / (double) CORNER_SEGS) * (Math.PI * 0.5);
                double a1 = startAng[corner] + ((i + 1) / (double) CORNER_SEGS) * (Math.PI * 0.5);
                float nx0 = (float) Math.cos(a0), ny0 = (float) Math.sin(a0);
                float nx1 = (float) Math.cos(a1), ny1 = (float) Math.sin(a1);
                float px0 = ccx + nx0 * r, py0 = ccy + ny0 * r;
                float px1 = ccx + nx1 * r, py1 = ccy + ny1 * r;
                int c0 = lerpColor(cTop, cBot, (py0 - y) / h);
                int c1 = lerpColor(cTop, cBot, (py1 - y) / h);
                quad(vc, mat,
                        px0, py0, c0,
                        px1, py1, c1,
                        px1 + nx1 * aa, py1 + ny1 * aa, transparent(c1),
                        px0 + nx0 * aa, py0 + ny0 * aa, transparent(c0));
            }
        }

        g.flush();
    }

    @Override
    public void strokeRoundRectGradient(
            float x, float y, float w, float h, float radius, float thickness,
            int topLeftArgb, int topRightArgb, int bottomRightArgb, int bottomLeftArgb
    ) {
        if (w <= 0f || h <= 0f || thickness <= 0f) return;
        int cTL = mulAlpha(topLeftArgb, 1.0f);
        int cTR = mulAlpha(topRightArgb, 1.0f);
        int cBR = mulAlpha(bottomRightArgb, 1.0f);
        int cBL = mulAlpha(bottomLeftArgb, 1.0f);

        float r = Math.min(Math.max(thickness * 0.5f, radius), Math.min(w, h) * 0.5f);
        float halfTh = Math.max(aa * 0.5f, thickness * 0.5f);
        float rMid = Math.max(aa, r - halfTh);

        int perCorner = CORNER_SEGS + 1;
        int total = perCorner * 4;
        float[] px = new float[total];
        float[] py = new float[total];
        float[] nx = new float[total];
        float[] ny = new float[total];
        int[] col = new int[total];

        float[] cxArr = { x + w - r, x + w - r, x + r, x + r };
        float[] cyArr = { y + r, y + h - r, y + h - r, y + r };
        double[] startAng = { -Math.PI * 0.5, 0.0, Math.PI * 0.5, Math.PI };

        int idx = 0;
        for (int c = 0; c < 4; c++) {
            for (int i = 0; i <= CORNER_SEGS; i++) {
                double ang = startAng[c] + (i / (double) CORNER_SEGS) * (Math.PI * 0.5);
                float cnx = (float) Math.cos(ang);
                float cny = (float) Math.sin(ang);
                float cpx = cxArr[c] + cnx * rMid;
                float cpy = cyArr[c] + cny * rMid;
                px[idx] = cpx;
                py[idx] = cpy;
                nx[idx] = cnx;
                ny[idx] = cny;
                col[idx] = bilerpColor(cTL, cTR, cBR, cBL, (cpx - x) / w, (cpy - y) / h);
                idx++;
            }
        }

        Matrix4f mat = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        float innerCore = Math.max(0f, halfTh - aa * 0.35f);
        float outerCore = halfTh - aa * 0.35f;
        float innerAa = halfTh + aa * 0.85f;
        float outerAa = halfTh + aa * 0.85f;

        for (int i = 0; i < total; i++) {
            int j = (i + 1) % total;
            float ax = px[i], ay = py[i], anx = nx[i], any = ny[i];
            float bx = px[j], by = py[j], bnx = nx[j], bny = ny[j];
            int ca = col[i];
            int cb = col[j];
            int tca = transparent(ca);
            int tcb = transparent(cb);

            // Núcleo sólido
            quad(vc, mat,
                    ax - anx * innerCore, ay - any * innerCore, ca,
                    bx - bnx * innerCore, by - bny * innerCore, cb,
                    bx + bnx * outerCore, by + bny * outerCore, cb,
                    ax + anx * outerCore, ay + any * outerCore, ca);
            // Borde interior AA
            quad(vc, mat,
                    ax - anx * innerAa, ay - any * innerAa, tca,
                    bx - bnx * innerAa, by - bny * innerAa, tcb,
                    bx - bnx * innerCore, by - bny * innerCore, cb,
                    ax - anx * innerCore, ay - any * innerCore, ca);
            // Borde exterior AA
            quad(vc, mat,
                    ax + anx * outerCore, ay + any * outerCore, ca,
                    bx + bnx * outerCore, by + bny * outerCore, cb,
                    bx + bnx * outerAa, by + bny * outerAa, tcb,
                    ax + anx * outerAa, ay + any * outerAa, tca);
        }

        g.flush();
    }

    @Override
    public void drawCircle(float cx, float cy, float radius, int argb) {
        if (radius <= 0f) return;
        int col = mulAlpha(argb, 1.0f);
        if (((col >>> 24) & 0xFF) == 0) return;

        int segs = 20;
        Matrix4f mat = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        int tcol = transparent(col);
        float rInner = Math.max(0.2f, radius - aa * 0.35f);
        float rOuter = radius + aa * 0.75f;

        for (int i = 0; i < segs; i++) {
            double a0 = (i / (double) segs) * (Math.PI * 2.0);
            double a1 = ((i + 1) / (double) segs) * (Math.PI * 2.0);
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            // Sector interior (triángulo degenerado a quad)
            quad(vc, mat,
                    cx, cy, col,
                    cx, cy, col,
                    cx + c1 * rInner, cy + s1 * rInner, col,
                    cx + c0 * rInner, cy + s0 * rInner, col);
            // Borde exterior AA
            quad(vc, mat,
                    cx + c0 * rInner, cy + s0 * rInner, col,
                    cx + c1 * rInner, cy + s1 * rInner, col,
                    cx + c1 * rOuter, cy + s1 * rOuter, tcol,
                    cx + c0 * rOuter, cy + s0 * rOuter, tcol);
        }

        g.flush();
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
        int col = mulAlpha(argb, 1.0f);
        if (((col >>> 24) & 0xFF) == 0) return;

        float stroke = Math.max(aa * 1.35f, size * 0.11f);
        Matrix4f mat = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());

        switch (icon) {
            case PEOPLE:
                drawGpuRing(vc, mat, x + size * 0.42f, y + size * 0.30f, size * 0.20f, stroke, col);
                drawGpuArc(vc, mat, x + size * 0.42f, y + size * 0.88f, size * 0.34f, stroke, 200f, 340f, col);
                drawGpuRing(vc, mat, x + size * 0.74f, y + size * 0.36f, size * 0.13f, stroke * 0.85f, col);
                drawGpuArc(vc, mat, x + size * 0.76f, y + size * 0.84f, size * 0.22f, stroke * 0.85f, 225f, 330f, col);
                break;
            case SEARCH:
                drawGpuRing(vc, mat, x + size * 0.44f, y + size * 0.44f, size * 0.29f, stroke, col);
                drawGpuLine(vc, mat, x + size * 0.66f, y + size * 0.66f, x + size * 0.90f, y + size * 0.90f, stroke, col);
                break;
            case PERSON_PLUS:
                drawGpuRing(vc, mat, x + size * 0.36f, y + size * 0.32f, size * 0.19f, stroke, col);
                drawGpuArc(vc, mat, x + size * 0.36f, y + size * 0.88f, size * 0.32f, stroke, 200f, 340f, col);
                drawGpuLine(vc, mat, x + size * 0.76f, y + size * 0.30f, x + size * 0.76f, y + size * 0.64f, stroke, col);
                drawGpuLine(vc, mat, x + size * 0.59f, y + size * 0.47f, x + size * 0.93f, y + size * 0.47f, stroke, col);
                break;
            case GEAR:
                drawGpuRing(vc, mat, x + size * 0.50f, y + size * 0.50f, size * 0.26f, stroke, col);
                drawGpuRing(vc, mat, x + size * 0.50f, y + size * 0.50f, size * 0.10f, stroke * 0.8f, col);
                for (int k = 0; k < 8; k++) {
                    double ang = k * Math.PI * 0.25;
                    float x1 = x + size * 0.50f + (float) Math.cos(ang) * size * 0.30f;
                    float y1 = y + size * 0.50f + (float) Math.sin(ang) * size * 0.30f;
                    float x2 = x + size * 0.50f + (float) Math.cos(ang) * size * 0.44f;
                    float y2 = y + size * 0.50f + (float) Math.sin(ang) * size * 0.44f;
                    drawGpuLine(vc, mat, x1, y1, x2, y2, stroke * 1.15f, col);
                }
                break;
            case REFRESH:
                drawGpuArc(vc, mat, x + size * 0.50f, y + size * 0.50f, size * 0.34f, stroke, 40f, 315f, col);
                drawGpuLine(vc, mat, x + size * 0.72f, y + size * 0.22f, x + size * 0.86f, y + size * 0.36f, stroke, col);
                drawGpuLine(vc, mat, x + size * 0.86f, y + size * 0.36f, x + size * 0.66f, y + size * 0.38f, stroke, col);
                break;
            case MIC:
            case MIC_OFF:
                drawGpuLine(vc, mat, x + size * 0.50f, y + size * 0.20f, x + size * 0.50f, y + size * 0.56f, size * 0.26f, col);
                drawGpuArc(vc, mat, x + size * 0.50f, y + size * 0.54f, size * 0.26f, stroke, 15f, 165f, col);
                drawGpuLine(vc, mat, x + size * 0.50f, y + size * 0.80f, x + size * 0.50f, y + size * 0.92f, stroke, col);
                drawGpuLine(vc, mat, x + size * 0.34f, y + size * 0.92f, x + size * 0.66f, y + size * 0.92f, stroke, col);
                if (icon == IconId.MIC_OFF) {
                    drawGpuLine(vc, mat, x + size * 0.16f, y + size * 0.16f, x + size * 0.86f, y + size * 0.86f, stroke * 1.15f, col);
                }
                break;
            case SPEAKER:
            case SPEAKER_OFF:
                quad(vc, mat,
                        x + size * 0.16f, y + size * 0.36f, col,
                        x + size * 0.16f, y + size * 0.64f, col,
                        x + size * 0.38f, y + size * 0.64f, col,
                        x + size * 0.38f, y + size * 0.36f, col);
                quad(vc, mat,
                        x + size * 0.36f, y + size * 0.38f, col,
                        x + size * 0.36f, y + size * 0.62f, col,
                        x + size * 0.58f, y + size * 0.78f, col,
                        x + size * 0.58f, y + size * 0.22f, col);
                if (icon == IconId.SPEAKER) {
                    drawGpuArc(vc, mat, x + size * 0.54f, y + size * 0.50f, size * 0.22f, stroke, -45f, 45f, col);
                    drawGpuArc(vc, mat, x + size * 0.54f, y + size * 0.50f, size * 0.36f, stroke, -50f, 50f, col);
                } else {
                    drawGpuLine(vc, mat, x + size * 0.68f, y + size * 0.36f, x + size * 0.90f, y + size * 0.64f, stroke, col);
                    drawGpuLine(vc, mat, x + size * 0.90f, y + size * 0.36f, x + size * 0.68f, y + size * 0.64f, stroke, col);
                }
                break;
            case SPARKLE:
                drawGpuLine(vc, mat, x + size * 0.50f, y + size * 0.12f, x + size * 0.50f, y + size * 0.88f, stroke, col);
                drawGpuLine(vc, mat, x + size * 0.12f, y + size * 0.50f, x + size * 0.88f, y + size * 0.50f, stroke, col);
                drawGpuLine(vc, mat, x + size * 0.26f, y + size * 0.26f, x + size * 0.74f, y + size * 0.74f, stroke * 0.75f, col);
                drawGpuLine(vc, mat, x + size * 0.74f, y + size * 0.26f, x + size * 0.26f, y + size * 0.74f, stroke * 0.75f, col);
                break;
            case WAVEFORM:
                drawGpuLine(vc, mat, x + size * 0.18f, y + size * 0.38f, x + size * 0.18f, y + size * 0.62f, stroke, col);
                drawGpuLine(vc, mat, x + size * 0.38f, y + size * 0.20f, x + size * 0.38f, y + size * 0.80f, stroke, col);
                drawGpuLine(vc, mat, x + size * 0.60f, y + size * 0.30f, x + size * 0.60f, y + size * 0.70f, stroke, col);
                drawGpuLine(vc, mat, x + size * 0.82f, y + size * 0.40f, x + size * 0.82f, y + size * 0.60f, stroke, col);
                break;
            case GLOBE:
                drawGpuRing(vc, mat, x + size * 0.50f, y + size * 0.50f, size * 0.38f, stroke, col);
                drawGpuLine(vc, mat, x + size * 0.14f, y + size * 0.50f, x + size * 0.86f, y + size * 0.50f, stroke * 0.85f, col);
                drawGpuLine(vc, mat, x + size * 0.50f, y + size * 0.14f, x + size * 0.50f, y + size * 0.86f, stroke * 0.85f, col);
                break;
            case AUDIO_DEVICE:
                drawGpuArc(vc, mat, x + size * 0.50f, y + size * 0.56f, size * 0.34f, stroke, 180f, 360f, col);
                drawGpuLine(vc, mat, x + size * 0.18f, y + size * 0.54f, x + size * 0.18f, y + size * 0.82f, stroke * 1.6f, col);
                drawGpuLine(vc, mat, x + size * 0.82f, y + size * 0.54f, x + size * 0.82f, y + size * 0.82f, stroke * 1.6f, col);
                break;
            case PLAY:
                quad(vc, mat,
                        x + size * 0.28f, y + size * 0.20f, col,
                        x + size * 0.28f, y + size * 0.80f, col,
                        x + size * 0.82f, y + size * 0.50f, col,
                        x + size * 0.82f, y + size * 0.50f, col);
                break;
            case STOP:
                quad(vc, mat,
                        x + size * 0.22f, y + size * 0.22f, col,
                        x + size * 0.22f, y + size * 0.78f, col,
                        x + size * 0.78f, y + size * 0.78f, col,
                        x + size * 0.78f, y + size * 0.22f, col);
                break;
        }

        g.flush();
    }

    private void drawGpuRing(VertexConsumer vc, Matrix4f mat, float cx, float cy, float r, float thickness, int col) {
        drawGpuArc(vc, mat, cx, cy, r, thickness, 0f, 360f, col);
    }

    private void drawGpuArc(VertexConsumer vc, Matrix4f mat, float cx, float cy, float r, float thickness,
                            float startDeg, float endDeg, int col) {
        float span = endDeg - startDeg;
        if (Math.abs(span) < 1f || r <= 0f) return;
        int segs = Math.max(8, Math.round(Math.abs(span) / 18f));
        float halfTh = Math.max(aa * 0.5f, thickness * 0.5f);
        float core = Math.max(aa * 0.2f, halfTh - aa * 0.35f);
        float outer = halfTh + aa * 0.75f;
        int tcol = transparent(col);

        for (int i = 0; i < segs; i++) {
            double a0 = Math.toRadians(startDeg + span * (i / (double) segs));
            double a1 = Math.toRadians(startDeg + span * ((i + 1) / (double) segs));
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            float rInAa = Math.max(0f, r - outer);
            float rIn = Math.max(0f, r - core);
            float rOut = r + core;
            float rOutAa = r + outer;

            quad(vc, mat,
                    cx + c0 * rIn, cy + s0 * rIn, col,
                    cx + c1 * rIn, cy + s1 * rIn, col,
                    cx + c1 * rOut, cy + s1 * rOut, col,
                    cx + c0 * rOut, cy + s0 * rOut, col);
            quad(vc, mat,
                    cx + c0 * rInAa, cy + s0 * rInAa, tcol,
                    cx + c1 * rInAa, cy + s1 * rInAa, tcol,
                    cx + c1 * rIn, cy + s1 * rIn, col,
                    cx + c0 * rIn, cy + s0 * rIn, col);
            quad(vc, mat,
                    cx + c0 * rOut, cy + s0 * rOut, col,
                    cx + c1 * rOut, cy + s1 * rOut, col,
                    cx + c1 * rOutAa, cy + s1 * rOutAa, tcol,
                    cx + c0 * rOutAa, cy + s0 * rOutAa, tcol);
        }
    }

    private void drawGpuLine(VertexConsumer vc, Matrix4f mat, float x1, float y1, float x2, float y2,
                             float thickness, int col) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.001f) return;
        float nx = -dy / len;
        float ny = dx / len;
        float halfTh = Math.max(aa * 0.5f, thickness * 0.5f);
        float core = Math.max(aa * 0.2f, halfTh - aa * 0.35f);
        float outer = halfTh + aa * 0.75f;
        int tcol = transparent(col);

        quad(vc, mat,
                x1 - nx * core, y1 - ny * core, col,
                x2 - nx * core, y2 - ny * core, col,
                x2 + nx * core, y2 + ny * core, col,
                x1 + nx * core, y1 + ny * core, col);
        quad(vc, mat,
                x1 - nx * outer, y1 - ny * outer, tcol,
                x2 - nx * outer, y2 - ny * outer, tcol,
                x2 - nx * core, y2 - ny * core, col,
                x1 - nx * core, y1 - ny * core, col);
        quad(vc, mat,
                x1 + nx * core, y1 + ny * core, col,
                x2 + nx * core, y2 + ny * core, col,
                x2 + nx * outer, y2 + ny * outer, tcol,
                x1 + nx * outer, y1 + ny * outer, tcol);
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
