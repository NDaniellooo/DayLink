package com.daylauncher.daylink.core.ui;

import com.daylauncher.daylink.core.api.Canvas;
import com.daylauncher.daylink.core.api.IconId;
import com.daylauncher.daylink.core.api.Platform;
import com.daylauncher.daylink.core.config.DayLinkConfig;
import com.daylauncher.daylink.core.online.Friend;
import com.daylauncher.daylink.core.online.OnlineClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Layout, hit-testing, scroll suave, soporte de teclado y animaciones fluidas (60-120Hz)
 * de la INTERFAZ 2 (Menú de Pausa ESC):
 * - Panel "Amigos DayLink" arriba-izquierda (acento morado #A78BFA, nunca tapa botones vanilla).
 * - Cápsula abajo-derecha "Mic: ON/OFF | Voz 3D (V)" con borde morado luminoso.
 * - Estado Online OFF: conserva marco, icono y título + "Modo online desactivado" + botón "Activar".
 */
public final class PauseFriendsController {
    private static final long ANIM_MS = 260L;
    private static final long ROW_STAGGER_MS = 45L;

    private final DayLinkConfig config;
    private final OnlineClient online;
    private final Platform platform;

    private long openedAtMs = 0L;
    private long lastFrameNs = 0L;
    private long lastTypeMs = 0L;
    private boolean showLeftPanel = true;
    private String searchQuery = "";
    private boolean searchFocused = false;
    private float scrollOffset = 0f;
    private float scrollTarget = 0f;

    // Estados animados (0..1) independientes de los FPS
    private float searchFocusAnim = 0f;
    private float searchInvHover = 0f;
    private float reqHover = 0f;
    private float actHover = 0f;
    private float gearHover = 0f;
    private float refHover = 0f;
    private float refPulse = 0f;
    private float capLeftHover = 0f;
    private float capRightHover = 0f;
    private final Map<String, Float> rowHoverMap = new HashMap<String, Float>();
    private final Map<String, Float> btnHoverMap = new HashMap<String, Float>();

    private float panelX, panelY, panelW, panelH, pad, radius;
    private float searchX, searchY, searchW, searchH;
    private float searchInvX, searchInvY, searchInvW, searchInvH;
    private float listTopY, listBotY, rowH;
    private float footerY, footerH;
    private float gearX, gearY, gearS, refX, refY, refS;
    private float reqX, reqY, reqW, reqH;
    private float actX, actY, actW, actH;

    private float capX, capY, capW, capH;

    public PauseFriendsController(DayLinkConfig config, OnlineClient online, Platform platform) {
        this.config = config;
        this.online = online;
        this.platform = platform;
    }

    public void onOpen(int width, int height) {
        this.openedAtMs = System.currentTimeMillis();
        this.lastFrameNs = System.nanoTime();
        this.lastTypeMs = this.openedAtMs;
        this.searchFocused = false;
        this.scrollOffset = 0f;
        this.scrollTarget = 0f;
        this.searchFocusAnim = 0f;
        this.searchInvHover = 0f;
        this.reqHover = 0f;
        this.actHover = 0f;
        this.gearHover = 0f;
        this.refHover = 0f;
        this.refPulse = 0f;
        this.capLeftHover = 0f;
        this.capRightHover = 0f;
        this.rowHoverMap.clear();
        this.btnHoverMap.clear();
        layout(width, height);
    }

    public void layout(int width, int height) {
        float w = Math.max(320, width);
        float h = Math.max(200, height);
        float marginX = Math.max(6f, w * 0.015f);
        float marginY = Math.max(6f, h * 0.024f);

        // Los botones centrales del menú de pausa ocupan [w/2 - 102 .. w/2 + 102].
        float availLeft = (w * 0.5f) - 102f - marginX - 8f;
        this.showLeftPanel = availLeft >= 78f;

        panelW = Math.min(Math.max(82f, availLeft), UiTheme.clamp(w * 0.242f, 112f, 224f));
        panelH = UiTheme.clamp(h * 0.695f, 152f, h - marginY * 2f);
        panelX = marginX;
        panelY = marginY;

        pad = UiTheme.clamp(panelW * 0.075f, 7f, 13f);
        radius = UiTheme.clamp(panelW * 0.115f, 12f, 18f);

        float hdrH = UiTheme.clamp(panelH * 0.145f, 28f, 40f);
        searchX = panelX + pad;
        searchY = panelY + pad + hdrH;
        searchW = panelW - pad * 2f;
        searchH = UiTheme.clamp(panelH * 0.088f, 18f, 25f);

        searchInvW = UiTheme.clamp(searchW * 0.38f, 42f, 60f);
        searchInvH = searchH - 4f;
        searchInvX = searchX + searchW - searchInvW - 2f;
        searchInvY = searchY + 2f;

        footerH = UiTheme.clamp(panelH * 0.115f, 22f, 30f);
        footerY = panelY + panelH - pad - footerH;

        listTopY = searchY + searchH + UiTheme.clamp(panelH * 0.040f, 7f, 12f);
        listBotY = footerY - UiTheme.clamp(panelH * 0.030f, 5f, 10f);
        rowH = UiTheme.clamp((listBotY - listTopY) / 4.05f, 24f, 38f);

        float ico = UiTheme.clamp(footerH * 0.44f, 9f, 13f);
        gearS = ico; gearX = panelX + pad + 2f; gearY = footerY + (footerH - ico) * 0.5f;
        refS = ico; refX = gearX + ico + UiTheme.clamp(panelW * 0.055f, 7f, 12f); refY = gearY;

        float maxReqW = Math.max(48f, (panelX + panelW - pad) - (refX + refS + 7f));
        reqW = Math.min(maxReqW, UiTheme.clamp(panelW * 0.58f, 68f, 114f));
        reqH = UiTheme.clamp(footerH * 0.80f, 16f, 22f);
        reqX = panelX + panelW - pad - reqW;
        reqY = footerY + (footerH - reqH) * 0.5f;

        actW = UiTheme.clamp(panelW * 0.44f, 58f, 88f);
        actH = UiTheme.clamp(panelH * 0.085f, 18f, 24f);
        actX = panelX + (panelW - actW) * 0.5f;
        actY = panelY + panelH * 0.53f;

        capW = Math.min(UiTheme.clamp(w * 0.252f, 122f, 206f), w - marginX * 2f);
        capH = UiTheme.clamp(h * 0.072f, 20f, 30f);
        capX = w - capW - marginX;
        capY = h - capH - marginY;
    }

    public boolean isShowingLeftPanel() { return showLeftPanel; }
    public boolean isSearchFocused() { return searchFocused && online.isOnlineActive(); }
    public float[] getLeftPanelBounds() { return new float[] { panelX, panelY, panelW, panelH }; }
    public float[] getCapsuleBounds() { return new float[] { capX, capY, capW, capH }; }

    private float computeDt() {
        long now = System.nanoTime();
        if (lastFrameNs == 0L) {
            lastFrameNs = now;
            return 0.016f;
        }
        float dt = (now - lastFrameNs) / 1_000_000_000f;
        lastFrameNs = now;
        return UiTheme.clamp(dt, 0.001f, 0.05f);
    }

    private static float damp(float current, float target, float speed, float dt) {
        float factor = 1.0f - (float) Math.exp(-speed * dt);
        float next = current + (target - current) * factor;
        return Math.abs(target - next) < 0.002f ? target : next;
    }

    private static int mixRgb(int c1, int c2, float t) {
        float ct = UiTheme.clamp(t, 0f, 1f);
        int r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        int r = Math.round(r1 + (r2 - r1) * ct);
        int g = Math.round(g1 + (g2 - g1) * ct);
        int b = Math.round(b1 + (b2 - b1) * ct);
        return (r << 16) | (g << 8) | b;
    }

    public void render(Canvas c, double mouseX, double mouseY) {
        float dt = computeDt();
        long elapsedMs = System.currentTimeMillis() - openedAtMs;
        float ease = UiTheme.easeOutCubic(UiTheme.clamp(elapsedMs / (float) ANIM_MS, 0f, 1f));
        float inv = 1f - ease;

        // Scroll suave con inercia
        scrollOffset = damp(scrollOffset, scrollTarget, 14f, dt);

        // Estados suaves de foco y hover
        searchFocusAnim = damp(searchFocusAnim, searchFocused ? 1f : 0f, 16f, dt);
        searchInvHover = damp(searchInvHover, UiTheme.hit(mouseX, mouseY, searchInvX, searchInvY, searchInvW, searchInvH) ? 1f : 0f, 16f, dt);
        reqHover = damp(reqHover, UiTheme.hit(mouseX, mouseY, reqX, reqY, reqW, reqH) ? 1f : 0f, 16f, dt);
        actHover = damp(actHover, UiTheme.hit(mouseX, mouseY, actX, actY, actW, actH) ? 1f : 0f, 16f, dt);
        gearHover = damp(gearHover, UiTheme.hit(mouseX, mouseY, gearX - 3f, gearY - 3f, gearS + 6f, gearS + 6f) ? 1f : 0f, 16f, dt);
        refHover = damp(refHover, UiTheme.hit(mouseX, mouseY, refX - 3f, refY - 3f, refS + 6f, refS + 6f) ? 1f : 0f, 16f, dt);
        refPulse = damp(refPulse, 0f, 6f, dt);

        float midX = capX + capW * 0.48f;
        boolean inCap = UiTheme.hit(mouseX, mouseY, capX, capY, capW, capH);
        capLeftHover = damp(capLeftHover, (inCap && mouseX < midX) ? 1f : 0f, 16f, dt);
        capRightHover = damp(capRightHover, (inCap && mouseX >= midX) ? 1f : 0f, 16f, dt);

        if (showLeftPanel) {
            renderFriendsPanel(c, mouseX, mouseY, ease, -18f * inv, elapsedMs, dt);
        }
        renderCapsule(c, mouseX, mouseY, ease, 14f * inv);
    }

    private void renderFriendsPanel(Canvas c, double mx, double my, float ease, float xOff, long elapsedMs, float dt) {
        float x = panelX + xOff;
        // Cristal oscuro translúcido + borde degradado lila-morado
        c.fillRoundRect(x, panelY, panelW, panelH, radius,
                UiTheme.argb(UiTheme.FRIENDS_PANEL_TOP, 0.73f * ease),
                UiTheme.argb(UiTheme.FRIENDS_PANEL_BOT, 0.78f * ease));
        c.strokeRoundRectGradient(x, panelY, panelW, panelH, radius, 1.3f,
                UiTheme.argb(0xC4B5FD, 0.70f * ease),
                UiTheme.argb(0x8B5CF6, 0.50f * ease),
                UiTheme.argb(0x6D4AC7, 0.40f * ease),
                UiTheme.argb(UiTheme.PURPLE, 0.55f * ease));

        // Cabecera
        float hIco = UiTheme.clamp(panelW * 0.145f, 14f, 22f);
        c.drawIcon(IconId.PEOPLE, x + pad, panelY + pad + 1f, hIco, UiTheme.argb(UiTheme.PURPLE, ease));

        float tLeft = x + pad + hIco + UiTheme.clamp(panelW * 0.048f, 5f, 9f);
        float availHdrW = Math.max(24f, (x + panelW - pad) - tLeft - 2f);
        float tScale = UiTheme.clamp(panelW / 172f, 0.70f, 0.96f);
        float fullTitleW = c.measureText("Amigos ", tScale, true) + c.measureText("DayLink", tScale, false);
        if (fullTitleW > availHdrW && fullTitleW > 1f) {
            tScale = Math.max(0.50f, tScale * (availHdrW / fullTitleW));
        }
        c.drawText("Amigos ", tLeft, panelY + pad + 1f, tScale, UiTheme.argb(0xFFFFFF, ease), true);
        float p1W = c.measureText("Amigos ", tScale, true);
        c.drawText("DayLink", tLeft + p1W, panelY + pad + 1f, tScale, UiTheme.argb(UiTheme.PURPLE, ease), false);

        if (!online.isOnlineActive()) {
            float mScale = UiTheme.clamp(panelW / 185f, 0.64f, 0.86f);
            String offMsg = "Modo online desactivado";
            float mw = c.measureText(offMsg, mScale, false);
            float maxOffW = panelW - pad * 2f;
            if (mw > maxOffW && mw > 1f) {
                mScale = Math.max(0.50f, mScale * (maxOffW / mw));
                mw = c.measureText(offMsg, mScale, false);
            }
            c.drawText(offMsg, x + (panelW - mw) * 0.5f, actY - UiTheme.clamp(panelH * 0.075f, 14f, 20f),
                    mScale, UiTheme.argb(0xCBD5E1, 0.90f * ease), false);

            drawActionPill(c, actX + xOff, actY, actW, actH, 6.5f, false, actHover, ease);
            float aw = c.measureText("Activar", mScale, false);
            c.drawText("Activar", actX + xOff + (actW - aw) * 0.5f, actY + (actH - 8f * mScale) * 0.5f,
                    mScale, UiTheme.argb(0xFFFFFF, 0.97f * ease), false);
            return;
        }

        List<Friend> all = online.getFriends();
        int onCount = 0, offCount = 0;
        for (Friend f : all) {
            if (f.isOnline()) onCount++; else offCount++;
        }
        float subScale = tScale * 0.76f;
        float subY = panelY + pad + 12f * tScale + 1.5f;
        String sOn = onCount + " En línea";
        String sSep = " · ";
        String sOff = offCount + " Desconectados";
        float totalSubW = c.measureText(sOn, subScale, false)
                + c.measureText(sSep, subScale, false)
                + c.measureText(sOff, subScale, false);
        if (totalSubW > availHdrW && totalSubW > 1f) {
            subScale = Math.max(0.46f, subScale * (availHdrW / totalSubW));
        }
        float cx = tLeft;
        c.drawText(sOn, cx, subY, subScale, UiTheme.argb(UiTheme.ONLINE_GREEN, 0.96f * ease), false);
        cx += c.measureText(sOn, subScale, false);
        c.drawText(sSep, cx, subY, subScale, UiTheme.argb(UiTheme.OFFLINE_GRAY, 0.86f * ease), false);
        cx += c.measureText(sSep, subScale, false);
        c.drawText(sOff, cx, subY, subScale, UiTheme.argb(UiTheme.OFFLINE_GRAY, 0.86f * ease), false);

        // Barra de búsqueda con animación de foco suave
        float sx = searchX + xOff;
        float sr = Math.min(7.5f, searchH * 0.36f);
        int sBgTop = mixRgb(0x1C2030, 0x24283D, searchFocusAnim);
        int sBgBot = mixRgb(0x141724, 0x1A1E30, searchFocusAnim);
        c.fillRoundRect(sx, searchY, searchW, searchH, sr,
                UiTheme.argb(sBgTop, (0.65f + 0.12f * searchFocusAnim) * ease),
                UiTheme.argb(sBgBot, (0.70f + 0.10f * searchFocusAnim) * ease));
        int sRimRgb = mixRgb(0xFFFFFF, 0xC4B5FD, searchFocusAnim);
        int sRim = UiTheme.argb(sRimRgb, (0.18f + 0.56f * searchFocusAnim) * ease);
        c.strokeRoundRectGradient(sx, searchY, searchW, searchH, sr, 0.9f + 0.25f * searchFocusAnim, sRim, sRim, sRim, sRim);

        float sIco = UiTheme.clamp(searchH * 0.40f, 7f, 9.5f);
        float sScale = UiTheme.clamp(searchH / 28f, 0.58f, 0.76f);

        // Botón interno "Invitar" con hover suave
        if (searchInvHover > 0.01f) {
            c.fillRoundRect(searchInvX + xOff + 1f, searchInvY + 0.5f, searchInvW - 2f, searchInvH - 1f,
                    Math.max(4f, sr - 2f),
                    UiTheme.argb(0xA78BFA, 0.20f * searchInvHover * ease),
                    UiTheme.argb(0x7C3AED, 0.16f * searchInvHover * ease));
        }
        String invLbl = "Invitar";
        float invScale = sScale;
        float invTextW = c.measureText(invLbl, invScale, false);
        float maxInvW = searchInvW - 6f;
        if (sIco + 3f + invTextW > maxInvW && (sIco + 3f + invTextW) > 1f) {
            invScale = Math.max(0.48f, invScale * (maxInvW / (sIco + 3f + invTextW)));
            invTextW = c.measureText(invLbl, invScale, false);
        }
        float invTotalW = sIco + 3f + invTextW;
        float invStartX = searchInvX + xOff + Math.max(3f, (searchInvW - invTotalW) * 0.5f);
        c.fillRect(searchInvX + xOff - 1f, searchY + 4f, 1f, searchH - 8f,
                UiTheme.argb(0xFFFFFF, 0.14f * ease), UiTheme.argb(0xFFFFFF, 0.14f * ease));
        int invCol = UiTheme.argb(mixRgb(0xE2E8F0, 0xFFFFFF, searchInvHover), 0.94f * ease);
        c.drawIcon(IconId.PERSON_PLUS, invStartX, searchInvY + (searchInvH - sIco) * 0.5f, sIco, invCol);
        c.drawText(invLbl, invStartX + sIco + 3f, searchInvY + (searchInvH - 8f * invScale) * 0.5f, invScale, invCol, false);

        // Texto de búsqueda + cursor parpadeante al enfocar
        int lumaCol = UiTheme.argb(mixRgb(UiTheme.OFFLINE_GRAY, 0xC4B5FD, searchFocusAnim), 0.90f * ease);
        c.drawIcon(IconId.SEARCH, sx + 5.5f, searchY + (searchH - sIco) * 0.5f, sIco, lumaCol);
        float queryX = sx + 5.5f + sIco + 4f;
        float maxQueryW = Math.max(12f, (searchInvX + xOff - 5f) - queryX);
        boolean isPlaceholder = searchQuery.isEmpty() && !searchFocused;
        String rawQuery = isPlaceholder ? "Buscar amigo..." : searchQuery;
        String qText = trimToWidth(c, rawQuery, sScale, false, maxQueryW);
        float qTextY = searchY + (searchH - 8f * sScale) * 0.5f;
        c.drawText(qText, queryX, qTextY, sScale,
                UiTheme.argb(isPlaceholder ? UiTheme.OFFLINE_GRAY : 0xF8FAFC, 0.94f * ease), false);

        if (searchFocused) {
            long blinkAge = System.currentTimeMillis() - lastTypeMs;
            boolean caretVisible = (blinkAge < 400L) || (((blinkAge / 530L) & 1L) == 0L);
            if (caretVisible) {
                float caretX = Math.min(queryX + c.measureText(qText, sScale, false) + 1f, searchInvX + xOff - 4f);
                float caretH = Math.max(7f, searchH * 0.50f);
                float caretY = searchY + (searchH - caretH) * 0.5f;
                c.fillRect(caretX, caretY, 1.1f, caretH,
                        UiTheme.argb(0xC4B5FD, 0.95f * ease),
                        UiTheme.argb(0xA78BFA, 0.95f * ease));
            }
        }

        // Divisoria superior
        float divTop = searchY + searchH + UiTheme.clamp(panelH * 0.020f, 3.5f, 6f);
        c.fillRect(x + pad, divTop, panelW - pad * 2f, 1f, UiTheme.argb(0xFFFFFF, 0.14f * ease), UiTheme.argb(0xFFFFFF, 0.14f * ease));

        // Lista con clip, entrada escalonada y hover suave por fila
        List<Friend> visible = filterFriends(all);
        c.pushClip(Math.round(x + pad - 2f), Math.round(listTopY), Math.round(panelW - pad * 2f + 4f), Math.round(listBotY - listTopY));

        float avS = UiTheme.clamp(rowH * 0.64f, 15f, 22f);
        float btnW = UiTheme.clamp(panelW * 0.27f, 36f, 50f);
        float btnH = UiTheme.clamp(rowH * 0.54f, 14f, 19f);
        float nScale = UiTheme.clamp(rowH / 38f, 0.66f, 0.84f);
        float stScaleBase = nScale * 0.80f;

        for (int i = 0; i < visible.size(); i++) {
            float ry = listTopY + i * rowH - scrollOffset;
            if (ry + rowH < listTopY - 2f || ry > listBotY + 2f) continue;
            Friend f = visible.get(i);
            boolean on = f.isOnline();
            String key = (f.username != null ? f.username : "") + "#" + i;

            // Entrada escalonada suave por fila
            long rowDelay = Math.min(i, 6) * ROW_STAGGER_MS;
            float rowEase = UiTheme.easeOutCubic(UiTheme.clamp((elapsedMs - rowDelay) / 220f, 0f, 1f));
            float rowXOff = -10f * (1f - rowEase);
            float effEase = ease * rowEase;

            boolean rowHoveredNow = my >= listTopY && my <= listBotY
                    && UiTheme.hit(mx, my, panelX + pad - 2f, ry + 1f, panelW - pad * 2f + 4f, rowH - 2f);
            float prevRowH = rowHoverMap.containsKey(key) ? rowHoverMap.get(key) : 0f;
            float rowHov = damp(prevRowH, rowHoveredNow ? 1f : 0f, 14f, dt);
            rowHoverMap.put(key, rowHov);

            if (rowHov > 0.01f) {
                c.fillRoundRect(x + pad - 2f + rowXOff, ry + 1.5f, panelW - pad * 2f + 4f, rowH - 3f, 6.5f,
                        UiTheme.argb(0xFFFFFF, 0.06f * rowHov * effEase),
                        UiTheme.argb(0xA78BFA, 0.04f * rowHov * effEase));
            }

            float avX = x + pad + rowXOff;
            float avY = ry + (rowH - avS) * 0.5f;
            c.drawSkinFace(f.username, avX, avY, avS, effEase);
            c.drawCircle(avX + avS - 1.5f, avY + avS - 1.5f, 2.4f,
                    UiTheme.argb(on ? UiTheme.ONLINE_GREEN : 0x6B7280, effEase));

            float bx = x + panelW - pad - btnW + rowXOff;
            float infoX = avX + avS + UiTheme.clamp(panelW * 0.045f, 5f, 8f);
            float maxInfoW = Math.max(16f, (on ? (bx - 4f) : (x + panelW - pad + rowXOff)) - infoX);

            String safeName = trimToWidth(c, f.username, nScale, true, maxInfoW);
            c.drawText(safeName, infoX, ry + rowH * 0.19f, nScale, UiTheme.argb(0xFFFFFF, effEase), true);

            String rawSub = f.getSubtitle();
            float stScale = stScaleBase;
            float subW = c.measureText(rawSub, stScale, false);
            if (subW > maxInfoW && subW > 1f) {
                float shrunk = stScale * (maxInfoW / subW);
                stScale = shrunk >= 0.52f ? shrunk : 0.52f;
            }
            String safeSub = trimToWidth(c, rawSub, stScale, false, maxInfoW);
            c.drawText(safeSub, infoX, ry + rowH * 0.55f, stScale,
                    UiTheme.argb(on ? UiTheme.ONLINE_GREEN : UiTheme.OFFLINE_GRAY, 0.90f * effEase), false);

            if (on) {
                boolean invited = online.isInvited(f.username);
                float by = ry + (rowH - btnH) * 0.5f;
                boolean btnNow = !invited && my >= listTopY && my <= listBotY
                        && UiTheme.hit(mx, my, panelX + panelW - pad - btnW, by, btnW, btnH);
                float prevBtnH = btnHoverMap.containsKey(key) ? btnHoverMap.get(key) : 0f;
                float btnHov = damp(prevBtnH, btnNow ? 1f : 0f, 16f, dt);
                btnHoverMap.put(key, btnHov);

                drawActionPill(c, bx, by, btnW, btnH, 5.5f, invited, btnHov, effEase);
                String bt = invited ? "Invitado" : "Invitar";
                float bs = UiTheme.clamp(btnH / 24f, 0.56f, 0.74f);
                float bw = c.measureText(bt, bs, false);
                if (bw > btnW - 8f && bw > 1f) {
                    bs = Math.max(0.46f, bs * ((btnW - 8f) / bw));
                    bw = c.measureText(bt, bs, false);
                }
                c.drawText(bt, bx + (btnW - bw) * 0.5f, by + (btnH - 8f * bs) * 0.5f, bs,
                        UiTheme.argb(invited ? 0x9CA3AF : 0xF8FAFC, (invited ? 0.80f : 0.97f) * effEase), false);
            }
        }
        c.popClip();

        // Divisoria inferior
        float divBot = footerY - UiTheme.clamp(panelH * 0.016f, 3f, 5f);
        c.fillRect(x + pad, divBot, panelW - pad * 2f, 1f, UiTheme.argb(0xFFFFFF, 0.14f * ease), UiTheme.argb(0xFFFFFF, 0.14f * ease));

        // Pie con hover suave en iconos
        if (gearHover > 0.01f) {
            c.drawCircle(gearX + xOff + gearS * 0.5f, gearY + gearS * 0.5f, gearS * 0.78f,
                    UiTheme.argb(0xA78BFA, 0.18f * gearHover * ease));
        }
        c.drawIcon(IconId.GEAR, gearX + xOff, gearY, gearS,
                UiTheme.argb(mixRgb(0xCBD5E1, 0xFFFFFF, gearHover), (0.88f + 0.10f * gearHover) * ease));

        float refHighlight = Math.max(refHover, refPulse);
        if (refHighlight > 0.01f) {
            c.drawCircle(refX + xOff + refS * 0.5f, refY + refS * 0.5f, refS * 0.78f,
                    UiTheme.argb(0xA78BFA, 0.22f * refHighlight * ease));
        }
        c.drawIcon(IconId.REFRESH, refX + xOff, refY, refS,
                UiTheme.argb(mixRgb(0xCBD5E1, 0xC4B5FD, refHighlight), (0.88f + 0.10f * refHighlight) * ease));

        drawActionPill(c, reqX + xOff, reqY, reqW, reqH, 6f, false, reqHover, ease);
        String reqLbl = "Solicitudes (" + online.getPendingRequestsCount() + ")";
        float rScale = UiTheme.clamp(reqH / 25f, 0.56f, 0.74f);
        float rIco = UiTheme.clamp(reqH * 0.44f, 7f, 9.5f);
        float rGap = 3.5f;
        float rtw = c.measureText(reqLbl, rScale, false);
        float maxReqContentW = reqW - 10f;
        if (rIco + rGap + rtw > maxReqContentW && rtw > 1f) {
            float availTextW = Math.max(12f, maxReqContentW - rIco - rGap);
            rScale = Math.max(0.46f, rScale * (availTextW / rtw));
            rtw = c.measureText(reqLbl, rScale, false);
        }
        float reqTotalW = rIco + rGap + rtw;
        float rsx = reqX + xOff + Math.max(5f, (reqW - reqTotalW) * 0.5f);
        c.drawIcon(IconId.PERSON_PLUS, rsx, reqY + (reqH - rIco) * 0.5f, rIco, UiTheme.argb(0xF1F5F9, 0.96f * ease));
        c.drawText(reqLbl, rsx + rIco + rGap, reqY + (reqH - 8f * rScale) * 0.5f, rScale, UiTheme.argb(0xF1F5F9, 0.96f * ease), false);
    }

    private void renderCapsule(Canvas c, double mx, double my, float ease, float yOff) {
        float y = capY + yOff;
        float r = capH * 0.5f;
        float midX = capX + capW * 0.48f;
        float capGlow = Math.max(capLeftHover, capRightHover);

        c.fillRoundRect(capX, y, capW, capH, r,
                UiTheme.argb(mixRgb(0x151829, 0x1E2238, capGlow), 0.80f * ease),
                UiTheme.argb(mixRgb(0x0D0F1B, 0x141728, capGlow), 0.86f * ease));
        c.strokeRoundRectGradient(capX, y, capW, capH, r, 1.35f + 0.25f * capGlow,
                UiTheme.argb(0xD8B4FE, (0.82f + 0.16f * capGlow) * ease),
                UiTheme.argb(UiTheme.PURPLE, (0.70f + 0.20f * capGlow) * ease),
                UiTheme.argb(0x7C3AED, (0.60f + 0.20f * capGlow) * ease),
                UiTheme.argb(0xC084FC, (0.78f + 0.16f * capGlow) * ease));

        float sepPad = Math.max(4f, capH * 0.24f);
        c.fillRect(midX, y + sepPad, 1f, capH - sepPad * 2f, UiTheme.argb(0xFFFFFF, 0.22f * ease), UiTheme.argb(0xFFFFFF, 0.22f * ease));

        boolean voiceOn = config.voiceEnabled;
        boolean micOn = voiceOn && !config.micMuted;
        float tScale = UiTheme.clamp(capH / 28f, 0.64f, 0.84f);
        float iSize = UiTheme.clamp(capH * 0.42f, 8f, 12f);
        float iy = y + (capH - iSize) * 0.5f;

        String micTxt = micOn ? "Mic: ON" : "Mic: OFF";
        float leftW = midX - capX;
        float mScale = tScale;
        float mw = c.measureText(micTxt, mScale, false);
        if (iSize + 4.5f + mw > leftW - 10f && mw > 1f) {
            mScale = Math.max(0.48f, mScale * ((leftW - 10f - iSize - 4.5f) / mw));
            mw = c.measureText(micTxt, mScale, false);
        }
        float mStart = capX + Math.max(5f, (leftW - (iSize + 4.5f + mw)) * 0.5f);
        int micCol = UiTheme.argb(mixRgb(0xF8FAFC, 0xFFFFFF, capLeftHover), ((voiceOn ? 0.95f : 0.60f) + 0.05f * capLeftHover) * ease);
        c.drawIcon(micOn ? IconId.MIC : IconId.MIC_OFF, mStart, iy, iSize, micCol);
        c.drawText(micTxt, mStart + iSize + 4.5f, y + (capH - 8f * mScale) * 0.5f, mScale, micCol, false);

        String vTxt = "Voz 3D (" + platform.getOpenVoiceKeyLabel() + ")";
        float rightW = (capX + capW) - midX;
        float vScale = tScale;
        float vw = c.measureText(vTxt, vScale, false);
        if (iSize + 4.5f + vw > rightW - 10f && vw > 1f) {
            vScale = Math.max(0.48f, vScale * ((rightW - 10f - iSize - 4.5f) / vw));
            vw = c.measureText(vTxt, vScale, false);
        }
        float vStart = midX + Math.max(5f, (rightW - (iSize + 4.5f + vw)) * 0.5f);
        int vCol = UiTheme.argb(mixRgb(0xF8FAFC, 0xE9D5FF, capRightHover), 0.97f * ease);
        c.drawIcon(IconId.SPEAKER, vStart, iy, iSize, vCol);
        c.drawText(vTxt, vStart + iSize + 4.5f, y + (capH - 8f * vScale) * 0.5f, vScale, vCol, false);
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return false;

        // Cápsula inferior derecha
        if (UiTheme.hit(mx, my, capX, capY, capW, capH)) {
            float midX = capX + capW * 0.48f;
            if (mx < midX) {
                if (config.voiceEnabled) {
                    config.micMuted = !config.micMuted;
                    config.save(platform.getConfigDir());
                }
            } else {
                platform.openVoiceScreen();
            }
            return true;
        }

        if (!showLeftPanel || !UiTheme.hit(mx, my, panelX, panelY, panelW, panelH)) {
            searchFocused = false;
            return false;
        }

        if (!online.isOnlineActive()) {
            if (UiTheme.hit(mx, my, actX, actY, actW, actH)) {
                online.tryActivateOnline();
            }
            return true;
        }

        if (UiTheme.hit(mx, my, searchInvX, searchInvY, searchInvW, searchInvH)) {
            searchFocused = false;
            List<Friend> visible = filterFriends(online.getFriends());
            for (Friend f : visible) {
                if (f.isOnline() && !online.isInvited(f.username)) {
                    online.inviteFriend(f);
                    return true;
                }
            }
            return true;
        }

        if (UiTheme.hit(mx, my, searchX, searchY, searchW, searchH)) {
            searchFocused = true;
            lastTypeMs = System.currentTimeMillis();
            return true;
        }
        searchFocused = false;

        if (my >= listTopY && my <= listBotY) {
            List<Friend> visible = filterFriends(online.getFriends());
            float btnW = UiTheme.clamp(panelW * 0.27f, 36f, 50f);
            float btnH = UiTheme.clamp(rowH * 0.54f, 14f, 19f);
            float bx = panelX + panelW - pad - btnW;
            for (int i = 0; i < visible.size(); i++) {
                float ry = listTopY + i * rowH - scrollOffset;
                if (ry + rowH < listTopY || ry > listBotY) continue;
                Friend f = visible.get(i);
                if (!f.isOnline() || online.isInvited(f.username)) continue;
                float by = ry + (rowH - btnH) * 0.5f;
                if (UiTheme.hit(mx, my, bx, by, btnW, btnH)) {
                    online.inviteFriend(f);
                    return true;
                }
            }
        }

        if (UiTheme.hit(mx, my, gearX - 3f, gearY - 3f, gearS + 6f, gearS + 6f)) {
            platform.openVoiceScreen();
            return true;
        }
        if (UiTheme.hit(mx, my, refX - 3f, refY - 3f, refS + 6f, refS + 6f)) {
            refPulse = 1.0f;
            online.refreshNow();
            return true;
        }
        if (UiTheme.hit(mx, my, reqX, reqY, reqW, reqH)) {
            online.refreshNow();
            int n = online.getPendingRequestsCount();
            platform.showChatMessage(n > 0
                    ? "§d[DayLink] §fTienes §a" + n + " §fsolicitud(es) pendiente(s) en DayLauncher."
                    : "§d[DayLink] §7No tienes solicitudes pendientes.");
            return true;
        }
        return true;
    }

    public boolean mouseScrolled(double mx, double my, double delta) {
        if (!showLeftPanel || !online.isOnlineActive() || !UiTheme.hit(mx, my, panelX, panelY, panelW, panelH)) {
            return false;
        }
        List<Friend> visible = filterFriends(online.getFriends());
        float maxScroll = Math.max(0f, visible.size() * rowH - Math.max(1f, listBotY - listTopY));
        if (maxScroll <= 0f) return false;
        scrollTarget = UiTheme.clamp(scrollTarget - (float) (delta * rowH * 0.75), 0f, maxScroll);
        return true;
    }

    /**
     * Maneja teclas GLFW directamente (útil en Fabric donde ScreenKeyboardEvents no expone charTyped).
     * Devuelve true si la tecla fue consumida por la barra de búsqueda.
     */
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!searchFocused || !online.isOnlineActive()) return false;
        lastTypeMs = System.currentTimeMillis();

        // ESC: salir del foco de búsqueda sin cerrar el menú de pausa
        if (keyCode == 256) {
            searchFocused = false;
            return true;
        }
        // ENTER / KP_ENTER: confirmar búsqueda y quitar foco
        if (keyCode == 257 || keyCode == 335) {
            searchFocused = false;
            return true;
        }
        // BACKSPACE
        if (keyCode == 259) {
            if ((modifiers & 2) != 0) {
                searchQuery = "";
                scrollTarget = 0f;
                scrollOffset = 0f;
                return true;
            }
            return backspacePressed();
        }
        // DELETE
        if (keyCode == 261) {
            searchQuery = "";
            scrollTarget = 0f;
            scrollOffset = 0f;
            return true;
        }

        boolean shift = (modifiers & 1) != 0;
        if (keyCode >= 65 && keyCode <= 90) {
            char ch = (char) (shift ? keyCode : (keyCode + 32));
            return charTyped(ch);
        }
        if (keyCode >= 48 && keyCode <= 57) {
            return charTyped((char) keyCode);
        }
        if (keyCode >= 320 && keyCode <= 329) {
            return charTyped((char) ('0' + (keyCode - 320)));
        }
        if (keyCode == 32) {
            return charTyped(' ');
        }
        if (keyCode == 45) {
            return charTyped(shift ? '_' : '-');
        }
        if (keyCode == 46) {
            return charTyped('.');
        }
        return true;
    }

    public boolean charTyped(char ch) {
        if (!searchFocused || !online.isOnlineActive()) return false;
        if (ch >= 32 && searchQuery.length() < 24) {
            searchQuery += ch;
            scrollTarget = 0f;
            scrollOffset = 0f;
            lastTypeMs = System.currentTimeMillis();
            return true;
        }
        return false;
    }

    public boolean backspacePressed() {
        if (!searchFocused || !online.isOnlineActive()) return false;
        if (!searchQuery.isEmpty()) {
            searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
            scrollTarget = 0f;
            scrollOffset = 0f;
            lastTypeMs = System.currentTimeMillis();
        }
        return true;
    }

    private List<Friend> filterFriends(List<Friend> source) {
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return source;
        List<Friend> out = new ArrayList<Friend>();
        for (Friend f : source) {
            if (f.username != null && f.username.toLowerCase(Locale.ROOT).contains(q)) {
                out.add(f);
            }
        }
        return out;
    }

    private static String trimToWidth(Canvas c, String text, float scale, boolean bold, float maxW) {
        if (text == null || text.isEmpty() || maxW <= 4f) return "";
        if (c.measureText(text, scale, bold) <= maxW) return text;
        String ell = "...";
        float ellW = c.measureText(ell, scale, bold);
        if (ellW >= maxW) return "";
        int end = text.length();
        while (end > 0 && c.measureText(text.substring(0, end), scale, bold) + ellW > maxW) {
            end--;
        }
        return text.substring(0, end) + ell;
    }

    private void drawActionPill(Canvas c, float x, float y, float w, float h, float r, boolean dim, float hov, float a) {
        float eff = dim ? a * 0.55f : a;
        float hVal = dim ? 0f : UiTheme.clamp(hov, 0f, 1f);
        int bgTop = mixRgb(0x282C3C, 0x3D4360, hVal);
        int bgBot = mixRgb(0x1E212E, 0x2E334D, hVal);
        c.fillRoundRect(x, y, w, h, r,
                UiTheme.argb(bgTop, (0.64f + 0.10f * hVal) * eff),
                UiTheme.argb(bgBot, (0.70f + 0.08f * hVal) * eff));
        int rtRgb = mixRgb(0xD8DCE8, 0xC4B5FD, hVal);
        int rbRgb = mixRgb(0x9CA3AF, 0x8B5CF6, hVal);
        int rt = UiTheme.argb(rtRgb, (0.34f + 0.36f * hVal) * eff);
        int rb = UiTheme.argb(rbRgb, (0.22f + 0.28f * hVal) * eff);
        c.strokeRoundRectGradient(x, y, w, h, r, 0.9f + 0.2f * hVal, rt, rt, rb, rb);
    }
}
