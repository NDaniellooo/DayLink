// TODO-VERIFICAR: comprobar firmas exactas de GuiGraphics.drawString / blit / enableScissor en MC 26.1–26.3
package com.daylauncher.daylink.g5;

import com.daylauncher.daylink.core.api.Canvas;
import com.daylauncher.daylink.core.api.IconId;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementación de Canvas usando EXCLUSIVAMENTE GuiGraphics de Minecraft 1.20.1.
 * CERO llamadas a OpenGL/Vulkan, CERO primitivas directas de GPU y CERO reflexión.
 */
public final class GuiGraphicsCanvas implements Canvas {
    private static final Map<String, ResourceLocation> SKIN_CACHE = new ConcurrentHashMap<>();
    private static final Map<IconId, Boolean> PNG_ICON_CACHE = new EnumMap<>(IconId.class);

    private final GuiGraphics g;
    private final Font font;
    private float globalAlpha = 1.0f;

    public GuiGraphicsCanvas(GuiGraphics g) {
        this.g = g;
        this.font = Minecraft.getInstance().font;
    }

    @Override
    public void setAlpha(float alpha) {
        this.globalAlpha = Math.max(0f, Math.min(1f, alpha));
    }

    @Override
    public float getAlpha() {
        return globalAlpha;
    }

    @Override
    public void fillRect(float x, float y, float w, float h, int topArgb, int bottomArgb) {
        int x1 = Math.round(x), y1 = Math.round(y);
        int x2 = Math.round(x + w), y2 = Math.round(y + h);
        if (x2 <= x1 || y2 <= y1) return;
        g.fillGradient(x1, y1, x2, y2, applyAlpha(topArgb), applyAlpha(bottomArgb));
    }

    @Override
    public void fillRoundRect(float x, float y, float w, float h, float radius, int topArgb, int bottomArgb) {
        int x1 = Math.round(x), y1 = Math.round(y);
        int x2 = Math.round(x + w), y2 = Math.round(y + h);
        int iw = x2 - x1, ih = y2 - y1;
        if (iw <= 0 || ih <= 0) return;

        int r = Math.min(Math.round(radius), Math.min(iw, ih) / 2);
        int tc = applyAlpha(topArgb);
        int bc = applyAlpha(bottomArgb);
        if (r <= 1) {
            g.fillGradient(x1, y1, x2, y2, tc, bc);
            return;
        }

        // Franja central sin recorte (1 sola llamada)
        if (y2 - r > y1 + r) {
            int midTop = lerpColor(tc, bc, r / (float) ih);
            int midBot = lerpColor(tc, bc, (ih - r) / (float) ih);
            g.fillGradient(x1, y1 + r, x2, y2 - r, midTop, midBot);
        }

        // Esquinas redondeadas suaves por scanlines usando únicamente GuiGraphics.fill
        for (int dy = 0; dy < r; dy++) {
            float cy = r - dy - 0.5f;
            int inset = Math.max(0, r - (int) Math.round(Math.sqrt(Math.max(0f, r * r - cy * cy))));
            int topRowCol = lerpColor(tc, bc, dy / (float) ih);
            int botRowCol = lerpColor(tc, bc, (ih - 1 - dy) / (float) ih);
            g.fill(x1 + inset, y1 + dy, x2 - inset, y1 + dy + 1, topRowCol);
            g.fill(x1 + inset, y2 - 1 - dy, x2 - inset, y2 - dy, botRowCol);
        }
    }

    @Override
    public void strokeRoundRectGradient(
            float x, float y, float w, float h, float radius, float thickness,
            int tl, int tr, int br, int bl
    ) {
        int x1 = Math.round(x), y1 = Math.round(y);
        int x2 = Math.round(x + w), y2 = Math.round(y + h);
        int iw = x2 - x1, ih = y2 - y1;
        if (iw <= 2 || ih <= 2) return;

        int t = Math.max(1, Math.round(thickness));
        int r = Math.min(Math.round(radius), Math.min(iw, ih) / 2);
        int cTL = applyAlpha(tl), cTR = applyAlpha(tr), cBR = applyAlpha(br), cBL = applyAlpha(bl);

        // Bordes superior e inferior rectos
        g.fill(x1 + r, y1, x2 - r, y1 + t, lerpColor(cTL, cTR, 0.5f));
        g.fill(x1 + r, y2 - t, x2 - r, y2, lerpColor(cBL, cBR, 0.5f));

        // Bordes izquierdo y derecho con degradado vertical
        g.fillGradient(x1, y1 + r, x1 + t, y2 - r, cTL, cBL);
        g.fillGradient(x2 - t, y1 + r, x2, y2 - r, cTR, cBR);

        // Arcos de las 4 esquinas
        for (int dy = 0; dy < r; dy++) {
            float cy = r - dy - 0.5f;
            int inset = Math.max(0, r - (int) Math.round(Math.sqrt(Math.max(0f, r * r - cy * cy))));
            int nextInset = (dy + 1 < r)
                    ? Math.max(0, r - (int) Math.round(Math.sqrt(Math.max(0f, r * r - (r - dy - 1.5f) * (r - dy - 1.5f)))))
                    : 0;
            int span = Math.max(t, Math.abs(inset - nextInset) + 1);
            int topL = lerpColor(cTL, cBL, dy / (float) ih);
            int topR = lerpColor(cTR, cBR, dy / (float) ih);
            int botL = lerpColor(cTL, cBL, (ih - 1 - dy) / (float) ih);
            int botR = lerpColor(cTR, cBR, (ih - 1 - dy) / (float) ih);

            g.fill(x1 + inset, y1 + dy, x1 + inset + span, y1 + dy + 1, topL);
            g.fill(x2 - inset - span, y1 + dy, x2 - inset, y1 + dy + 1, topR);
            g.fill(x1 + inset, y2 - 1 - dy, x1 + inset + span, y2 - dy, botL);
            g.fill(x2 - inset - span, y2 - 1 - dy, x2 - inset, y2 - dy, botR);
        }
    }

    @Override
    public void drawCircle(float cx, float cy, float radius, int argb) {
        fillRoundRect(cx - radius, cy - radius, radius * 2f, radius * 2f, radius, argb, argb);
    }

    @Override
    public void drawText(String text, float x, float y, float scale, int argb, boolean bold) {
        if (text == null || text.isEmpty()) return;
        int col = applyAlpha(argb);
        if (((col >>> 24) & 0xFF) <= 3) return;
        String draw = bold ? "§l" + text : text;
        g.pose().pushPose();
        g.pose().translate(x, y, 0f);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, draw, 0, 0, col, false);
        g.pose().popPose();
    }

    @Override
    public float measureText(String text, float scale, boolean bold) {
        if (text == null || text.isEmpty()) return 0f;
        return font.width(bold ? "§l" + text : text) * scale;
    }

    @Override
    public void drawIcon(IconId icon, float x, float y, float size, int argb) {
        int col = applyAlpha(argb);
        if (((col >>> 24) & 0xFF) <= 3 || size <= 1f) return;

        // Soporte automático a PNGs en assets/daylink/textures/gui/icons/<icon>.png si existen
        ResourceLocation tex = ResourceLocation.fromNamespaceAndPath("daylink", "textures/gui/icons/" + icon.name().toLowerCase(Locale.ROOT) + ".png");
        Boolean hasPng = PNG_ICON_CACHE.get(icon);
        if (hasPng == null) {
            hasPng = Minecraft.getInstance().getResourceManager().getResource(tex).isPresent();
            PNG_ICON_CACHE.put(icon, hasPng);
        }
        if (Boolean.TRUE.equals(hasPng)) {
            int ix = Math.round(x), iy = Math.round(y), is = Math.max(4, Math.round(size));
            // TODO-VERIFICAR: en 1.21.2+ GuiGraphics.blit requiere RenderType::guiTextured; usar blit sobrecarga según versión
            g.blit(tex, ix, iy, is, is, 0f, 0f, 32, 32, 32, 32);
            return;
        }

        // Fallback nítido con primitivas GuiGraphics / símbolos exactos
        String glyph = switch (icon) {
            case SPARKLE -> "✦";
            case PLAY -> "▶";
            case STOP -> "■";
            case GEAR -> "⚙";
            case REFRESH -> "↻";
            case SEARCH -> "⌕";
            default -> null;
        };
        if (glyph != null) {
            float sc = Math.max(0.65f, size / 9f);
            drawText(glyph, x, y, sc, col, false);
            return;
        }

        // Mini-iconos geométricos limpios con GuiGraphics.fill (Mic, Altavoz, Onda, Personas, Globo)
        int ix = Math.round(x), iy = Math.round(y), s = Math.max(6, Math.round(size));
        int cx = ix + s / 2, cy = iy + s / 2;
        switch (icon) {
            case MIC, MIC_OFF -> {
                fillRoundRect(cx - s * 0.16f, iy + s * 0.10f, s * 0.32f, s * 0.48f, s * 0.16f, col, col);
                g.fill(cx - 1, cy + 2, cx + 1, iy + s - 1, col);
                g.fill(cx - s / 4, iy + s - 1, cx + s / 4 + 1, iy + s, col);
            }
            case SPEAKER, SPEAKER_OFF -> {
                g.fill(ix + 1, cy - s / 5, ix + s / 3, cy + s / 5, col);
                g.fill(ix + s / 3, cy - s / 3, ix + (s * 3) / 5, cy + s / 3, col);
                if (icon == IconId.SPEAKER) {
                    g.fill(ix + (s * 3) / 4, cy - s / 4, ix + (s * 3) / 4 + 1, cy + s / 4, col);
                }
            }
            case PEOPLE, PERSON_PLUS -> {
                drawCircle(ix + s * 0.42f, iy + s * 0.32f, s * 0.18f, col);
                fillRoundRect(ix + s * 0.14f, iy + s * 0.56f, s * 0.56f, s * 0.34f, s * 0.14f, col, col);
                if (icon == IconId.PERSON_PLUS) {
                    g.fill(ix + s - 3, cy - 1, ix + s, cy, col);
                    g.fill(ix + s - 2, cy - 2, ix + s - 1, cy + 1, col);
                }
            }
            case WAVEFORM -> {
                int[] hs = { 3, 6, 9, 6, 3 };
                for (int i = 0; i < 5; i++) {
                    int bh = Math.max(2, (s * hs[i]) / 10);
                    int bx = ix + 1 + i * Math.max(1, (s - 2) / 5);
                    g.fill(bx, cy - bh / 2, bx + 1, cy + bh / 2 + 1, col);
                }
            }
            case GLOBE, AUDIO_DEVICE -> {
                strokeRoundRectGradient(ix + 1, iy + 1, s - 2, s - 2, (s - 2) * 0.5f, 1f, col, col, col, col);
                g.fill(ix + 2, cy, ix + s - 2, cy + 1, col);
                g.fill(cx, iy + 2, cx + 1, iy + s - 2, col);
            }
            default -> drawCircle(cx, cy, s * 0.35f, col);
        }
    }

    @Override
    public void drawSkinFace(String username, float x, float y, float size, float alpha) {
        String key = (username == null || username.isBlank()) ? "Steve" : username;
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation skin = null;
        if (mc.getConnection() != null) {
            PlayerInfo info = mc.getConnection().getPlayerInfo(key);
            if (info != null) {
                skin = info.getSkin().texture();
                SKIN_CACHE.put(key.toLowerCase(Locale.ROOT), skin);
            }
        }
        if (skin == null) {
            skin = SKIN_CACHE.computeIfAbsent(key.toLowerCase(Locale.ROOT), k -> {
                UUID offlineId = UUID.nameUUIDFromBytes(("OfflinePlayer:" + key).getBytes(StandardCharsets.UTF_8));
                return DefaultPlayerSkin.get(offlineId).texture();
            });
        }
        int ix = Math.round(x), iy = Math.round(y), is = Math.max(8, Math.round(size));
        g.blit(skin, ix, iy, is, is, 8.0F, 8.0F, 8, 8, 64, 64);
        g.blit(skin, ix, iy, is, is, 40.0F, 8.0F, 8, 8, 64, 64);
    }

    @Override
    public void pushClip(int x, int y, int w, int h) {
        g.enableScissor(x, y, x + Math.max(0, w), y + Math.max(0, h));
    }

    @Override
    public void popClip() {
        g.disableScissor();
    }

    private int applyAlpha(int argb) {
        int a = Math.round(((argb >>> 24) & 0xFF) * globalAlpha);
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    private static int lerpColor(int c1, int c2, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int a = Math.round(((c1 >>> 24) & 0xFF) + (((c2 >>> 24) & 0xFF) - ((c1 >>> 24) & 0xFF)) * t);
        int r = Math.round(((c1 >>> 16) & 0xFF) + (((c2 >>> 16) & 0xFF) - ((c1 >>> 16) & 0xFF)) * t);
        int g = Math.round(((c1 >>> 8) & 0xFF) + (((c2 >>> 8) & 0xFF) - ((c1 >>> 8) & 0xFF)) * t);
        int b = Math.round((c1 & 0xFF) + ((c2 & 0xFF) - (c1 & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
