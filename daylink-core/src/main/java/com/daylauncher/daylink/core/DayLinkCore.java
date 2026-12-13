package com.daylauncher.daylink.core;

import com.daylauncher.daylink.core.api.GameState;
import com.daylauncher.daylink.core.api.Platform;
import com.daylauncher.daylink.core.audio.VoiceEngine;
import com.daylauncher.daylink.core.config.DayLinkConfig;
import com.daylauncher.daylink.core.online.OnlineClient;
import com.daylauncher.daylink.core.ui.PauseFriendsController;
import com.daylauncher.daylink.core.ui.VoiceOverlayController;

/**
 * Fachada principal fail-safe de daylink-core (Java 8 puro).
 * Si cualquier inicialización falla, DayLink se desactiva limpiamente sin crashear Minecraft.
 */
public final class DayLinkCore {
    private static volatile DayLinkCore instance;

    private final Platform platform;
    private final DayLinkConfig config;
    private final VoiceEngine voiceEngine;
    private final OnlineClient onlineClient;
    private final VoiceOverlayController voiceUi;
    private final PauseFriendsController pauseUi;
    private volatile boolean disabledDueToError = false;
    private volatile GameState latestState = GameState.EMPTY;

    private DayLinkCore(Platform platform) {
        this.platform = platform;
        this.config = DayLinkConfig.load(platform.getConfigDir());
        this.voiceEngine = new VoiceEngine(config, platform);
        this.onlineClient = new OnlineClient(config, platform);
        this.voiceEngine.setPacketSink(new VoiceEngine.VoicePacketSink() {
            @Override
            public void onEncodedFrame(byte[] muLawFrame) {
                GameState st = latestState;
                onlineClient.sendP2pVoiceFrame(st != null ? st.playerUuid : "", muLawFrame);
            }
        });
        this.onlineClient.setVoiceReceiver(new com.daylauncher.daylink.core.net.P2pTunnel.VoiceReceiver() {
            @Override
            public void onRemoteVoice(String senderUuid, byte[] muLawFrame) {
                voiceEngine.onIncomingVoice(senderUuid, muLawFrame);
            }
        });
        this.voiceUi = new VoiceOverlayController(config, voiceEngine, platform);
        this.pauseUi = new PauseFriendsController(config, onlineClient, platform);

        // Respeta defaults en OFF: solo arranca hilos si el usuario ya lo había activado
        if (config.voiceEnabled) {
            voiceEngine.startIfNeeded();
        }
        platform.logInfo("[DayLink v7] Core inicializado (MC " + platform.getMinecraftVersion()
                + " / " + platform.getLoaderName() + ", online=" + config.onlineEnabled
                + ", voz3D=" + config.voiceEnabled + ")");
    }

    public static synchronized DayLinkCore init(Platform platform) {
        if (instance != null) return instance;
        try {
            instance = new DayLinkCore(platform);
        } catch (Throwable t) {
            platform.logWarn("[DayLink] Error al iniciar core; DayLink queda desactivado: " + t.getMessage());
        }
        return instance;
    }

    public static DayLinkCore get() {
        return instance;
    }

    public boolean isHealthy() { return !disabledDueToError; }
    public DayLinkConfig getConfig() { return config; }
    public VoiceEngine getVoiceEngine() { return voiceEngine; }
    public OnlineClient getOnlineClient() { return onlineClient; }
    public VoiceOverlayController getVoiceUi() { return voiceUi; }
    public PauseFriendsController getPauseUi() { return pauseUi; }

    public void onClientTick(GameState state) {
        if (disabledDueToError) return;
        try {
            this.latestState = state;
            voiceEngine.updateGameState(state);
        } catch (Throwable t) {
            failSafe("tick", t);
        }
    }

    public void shutdown() {
        try {
            voiceEngine.stop();
            onlineClient.stop();
        } catch (Throwable ignored) {
        }
    }

    public void failSafe(String where, Throwable t) {
        disabledDueToError = true;
        platform.logWarn("[DayLink] Desactivado de forma segura por error en " + where + ": " + t.getMessage());
        shutdown();
    }
}
