package com.daylauncher.daylink.core.api;

import java.nio.file.Path;

/** Puente mínimo que implementa cada adaptador de versión/loader para hablar con el juego. */
public interface Platform {
    Path getConfigDir();

    String getMinecraftVersion();

    String getLoaderName();

    String getOpenVoiceKeyLabel();

    boolean isPushToTalkKeyDown();

    void openVoiceScreen();

    void closeCurrentScreen();

    void copyToClipboard(String text);

    void showChatMessage(String text);

    /** Publica el mundo local en un puerto LAN para P2P Wi-Fi a Wi-Fi (devuelve puerto > 0 o -1). */
    int ensureLocalLanPublished();

    void logInfo(String message);

    void logWarn(String message);
}
