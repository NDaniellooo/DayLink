package com.daylauncher.daylink.core.ui;

import com.daylauncher.daylink.core.api.Canvas;
import com.daylauncher.daylink.core.api.IconId;
import com.daylauncher.daylink.core.api.Platform;
import com.daylauncher.daylink.core.config.DayLinkConfig;
import com.daylauncher.daylink.core.online.Friend;
import com.daylauncher.daylink.core.online.OnlineClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Layout, hit-testing, scroll y animación de aparición (200 ms) de la INTERFAZ 2 (Menú de Pausa ESC):
 * - Panel "Amigos DayLink" arriba-izquierda (acento morado #A78BFA, nunca tapa botones vanilla).
 * - Cápsula abajo-derecha "Mic: ON/OFF | Voz 3D (V)" con borde morado luminoso.
 * - Estado Online OFF: conserva marco, icono y título + "Modo online desactivado" + botón "Activar".
 */
public final class PauseFriendsController {
    private static final long ANIM_MS = 200L;

    private final DayLinkConfig config;
    private final OnlineClient online;
    private final Platform platform;

    private long openedAtMs = 0L;
    private boolean showLeftPanel = true;
    private String searchQuery = "";
    private boolean searchFocused = false;
    private float scrollOffset = 0f;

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
        this.searchFocused = false;
        this.scrollOffset = 0f;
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
    public float[] getLeftPanelBounds() { return new float[] { panelX, panelY, panelW, panelH }; }
    public float[] getCapsuleBounds() { return new float[] { capX, capY, capW, capH }; }

    public void render(Canvas c, double mouseX, double mouseY) {
        float ease = UiTheme.easeOutCubic((System.currentTimeMillis() - openedAtMs) / (float) ANIM_MS);
        float inv = 1f - ease;

        if (showLeftPanel) {
            renderFriendsPanel(c, mouseX, mouseY, ease, -14f * inv);
        }
        renderCapsule(c, mouseX, mouseY, ease, 10f * inv);
    }

    private void renderFriendsPanel(Canvas c, double mx, double my, float ease, float xOff) {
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

            boolean hov = UiTheme.hit(mx, my, actX, actY, actW, actH);
            drawActionPill(c, actX + xOff, actY, actW, actH, 6.5f, false, hov, ease);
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

        // Barra de búsqueda
        float sx = searchX + xOff;
        float sr = Math.min(7.5f, searchH * 0.36f);
        c.fillRoundRect(sx, searchY, searchW, searchH, sr, UiTheme.argb(0x1C2030, 0.65f * ease), UiTheme.argb(0x141724, 0.70f * ease));
        int sRim = searchFocused ? UiTheme.argb(0xC4B5FD, 0.66f * ease) : UiTheme.argb(0xFFFFFF, 0.18f * ease);
        c.strokeRoundRectGradient(sx, searchY, searchW, searchH, sr, 0.9f, sRim, sRim, sRim, sRim);

        float sIco = UiTheme.clamp(searchH * 0.40f, 7f, 9.5f);
        float sScale = UiTheme.clamp(searchH / 28f, 0.58f, 0.76f);

        // Botón interno "Invitar" ajustado a su ancho real para que nunca choque con el texto de búsqueda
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
        // Separador sutil entre búsqueda e Invitar
        c.fillRect(searchInvX + xOff - 1f, searchY + 4f, 1f, searchH - 8f,
                UiTheme.argb(0xFFFFFF, 0.14f * ease), UiTheme.argb(0xFFFFFF, 0.14f * ease));
        c.drawIcon(IconId.PERSON_PLUS, invStartX, searchInvY + (searchInvH - sIco) * 0.5f, sIco, UiTheme.argb(0xE2E8F0, 0.92f * ease));
        c.drawText(invLbl, invStartX + sIco + 3f, searchInvY + (searchInvH - 8f * invScale) * 0.5f,
                invScale, UiTheme.argb(0xE2E8F0, 0.92f * ease), false);

        // Texto de búsqueda recortado estrictamente antes del separador
        c.drawIcon(IconId.SEARCH, sx + 5.5f, searchY + (searchH - sIco) * 0.5f, sIco, UiTheme.argb(UiTheme.OFFLINE_GRAY, 0.86f * ease));
        float queryX = sx + 5.5f + sIco + 4f;
        float maxQueryW = Math.max(12f, (searchInvX + xOff - 4f) - queryX);
        boolean isPlaceholder = searchQuery.isEmpty() && !searchFocused;
        String rawQuery = isPlaceholder ? "Buscar amigo..." : searchQuery;
        String qText = trimToWidth(c, rawQuery, sScale, false, maxQueryW);
        c.drawText(qText, queryX, searchY + (searchH - 8f * sScale) * 0.5f, sScale,
                UiTheme.argb(isPlaceholder ? UiTheme.OFFLINE_GRAY : 0xF8FAFC, 0.92f * ease), false);

        // Divisoria superior
        float divTop = searchY + searchH + UiTheme.clamp(panelH * 0.020f, 3.5f, 6f);
        c.fillRect(x + pad, divTop, panelW - pad * 2f, 1f, UiTheme.argb(0xFFFFFF, 0.14f * ease), UiTheme.argb(0xFFFFFF, 0.14f * ease));

        // Lista con clip + scroll discreto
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

            float avX = x + pad;
            float avY = ry + (rowH - avS) * 0.5f;
            c.drawSkinFace(f.username, avX, avY, avS, ease);
            c.drawCircle(avX + avS - 1.5f, avY + avS - 1.5f, 2.4f,
                    UiTheme.argb(on ? UiTheme.ONLINE_GREEN : 0x6B7280, ease));

            float bx = x + panelW - pad - btnW;
            float infoX = avX + avS + UiTheme.clamp(panelW * 0.045f, 5f, 8f);
            float maxInfoW = Math.max(16f, (on ? (bx - 4f) : (x + panelW - pad)) - infoX);

            String safeName = trimToWidth(c, f.username, nScale, true, maxInfoW);
            c.drawText(safeName, infoX, ry + rowH * 0.19f, nScale, UiTheme.argb(0xFFFFFF, ease), true);

            String rawSub = f.getSubtitle();
            float stScale = stScaleBase;
            float subW = c.measureText(rawSub, stScale, false);
            if (subW > maxInfoW && subW > 1f) {
                float shrunk = stScale * (maxInfoW / subW);
                if (shrunk >= 0.52f) {
                    stScale = shrunk;
                } else {
                    stScale = 0.52f;
                }
            }
            String safeSub = trimToWidth(c, rawSub, stScale, false, maxInfoW);
            c.drawText(safeSub, infoX, ry + rowH * 0.55f, stScale,
                    UiTheme.argb(on ? UiTheme.ONLINE_GREEN : UiTheme.OFFLINE_GRAY, 0.90f * ease), false);

            if (on) {
                boolean invited = online.isInvited(f.username);
                float by = ry + (rowH - btnH) * 0.5f;
                boolean hov = !invited && my >= listTopY && my <= listBotY
                        && UiTheme.hit(mx, my, panelX + panelW - pad - btnW, by, btnW, btnH);
                drawActionPill(c, bx, by, btnW, btnH, 5.5f, invited, hov, ease);
                String bt = invited ? "Invitado" : "Invitar";
                float bs = UiTheme.clamp(btnH / 24f, 0.56f, 0.74f);
                float bw = c.measureText(bt, bs, false);
                if (bw > btnW - 8f && bw > 1f) {
                    bs = Math.max(0.46f, bs * ((btnW - 8f) / bw));
                    bw = c.measureText(bt, bs, false);
                }
                c.drawText(bt, bx + (btnW - bw) * 0.5f, by + (btnH - 8f * bs) * 0.5f, bs,
                        UiTheme.argb(invited ? 0x9CA3AF : 0xF8FAFC, (invited ? 0.80f : 0.97f) * ease), false);
            }
        }
        c.popClip();

        // Divisoria inferior
        float divBot = footerY - UiTheme.clamp(panelH * 0.016f, 3f, 5f);
        c.fillRect(x + pad, divBot, panelW - pad * 2f, 1f, UiTheme.argb(0xFFFFFF, 0.14f * ease), UiTheme.argb(0xFFFFFF, 0.14f * ease));

        // Pie
        c.drawIcon(IconId.GEAR, gearX + xOff, gearY, gearS, UiTheme.argb(0xCBD5E1, 0.88f * ease));
        c.drawIcon(IconId.REFRESH, refX + xOff, refY, refS, UiTheme.argb(0xCBD5E1, 0.88f * ease));

        boolean hovReq = UiTheme.hit(mx, my, reqX, reqY, reqW, reqH);
        drawActionPill(c, reqX + xOff, reqY, reqW, reqH, 6f, false, hovReq, ease);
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

        c.fillRoundRect(capX, y, capW, capH, r, UiTheme.argb(0x151829, 0.78f * ease), UiTheme.argb(0x0D0F1B, 0.84f * ease));
        c.strokeRoundRectGradient(capX, y, capW, capH, r, 1.35f,
                UiTheme.argb(0xD8B4FE, 0.85f * ease),
                UiTheme.argb(UiTheme.PURPLE, 0.70f * ease),
                UiTheme.argb(0x7C3AED, 0.60f * ease),
                UiTheme.argb(0xC084FC, 0.78f * ease));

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
        int micCol = UiTheme.argb(0xF8FAFC, (voiceOn ? 0.97f : 0.58f) * ease);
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
        int vCol = UiTheme.argb(0xF8FAFC, 0.97f * ease);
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
        scrollOffset = UiTheme.clamp(scrollOffset - (float) (delta * rowH * 0.65), 0f, maxScroll);
        return true;
    }

    public boolean charTyped(char ch) {
        if (!searchFocused || !online.isOnlineActive()) return false;
        if (ch >= 32 && searchQuery.length() < 24) {
            searchQuery += ch;
            scrollOffset = 0f;
            return true;
        }
        return false;
    }

    public boolean backspacePressed() {
        if (!searchFocused || !online.isOnlineActive()) return false;
        if (!searchQuery.isEmpty()) {
            searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
            scrollOffset = 0f;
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

    private void drawActionPill(Canvas c, float x, float y, float w, float h, float r, boolean dim, boolean hov, float a) {
        float eff = dim ? a * 0.55f : a;
        c.fillRoundRect(x, y, w, h, r,
                UiTheme.argb(!dim && hov ? 0x3A3F56 : 0x282C3C, 0.64f * eff),
                UiTheme.argb(!dim && hov ? 0x2B2F44 : 0x1E212E, 0.70f * eff));
        int rt = UiTheme.argb(!dim && hov ? 0xC4B5FD : 0xD8DCE8, (!dim && hov ? 0.65f : 0.34f) * eff);
        int rb = UiTheme.argb(!dim && hov ? 0x8B5CF6 : 0x9CA3AF, (!dim && hov ? 0.45f : 0.22f) * eff);
        c.strokeRoundRectGradient(x, y, w, h, r, 0.9f, rt, rt, rb, rb);
    }
}
