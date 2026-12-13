package com.daylauncher.daylink.g2.forge;

import com.daylauncher.daylink.core.DayLinkCore;
import com.daylauncher.daylink.core.api.AcousticsMode;
import com.daylauncher.daylink.core.api.GameState;
import com.daylauncher.daylink.core.api.Platform;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;

/**
 * Plantilla adaptador Forge G2 (1.13.2 – 1.16.5, Java 8).
 * TODO-VERIFICAR: enlazar KeyBinding/GuiScreenEvent según subversión (1.13–1.15 usan AbstractGui; 1.16.5 usa MatrixStack).
 */
public final class DayLinkG2ForgeClient {
    public static void bootstrapClient() {
        Platform platform = new Platform() {
            @Override public Path getConfigDir() { return Paths.get("config"); }
            @Override public String getMinecraftVersion() { return "1.16.5"; }
            @Override public String getLoaderName() { return "forge"; }
            @Override public String getOpenVoiceKeyLabel() { return "V"; }
            @Override public boolean isPushToTalkKeyDown() { return false; }
            @Override public void openVoiceScreen() {}
            @Override public void closeCurrentScreen() {}
            @Override public void copyToClipboard(String text) {}
            @Override public void showChatMessage(String text) {}
            @Override public int ensureLocalLanPublished() { return -1; }
            @Override public void logInfo(String message) { System.out.println(message); }
            @Override public void logWarn(String message) { System.err.println(message); }
        };
        DayLinkCore.init(platform);
    }

    public static GameState emptyTick() {
        return new GameState(false, "", "", "minecraft:overworld", 0, 64, 0, 0f, 0f, "", AcousticsMode.OUTDOOR, Collections.<String, GameState.RemotePlayer>emptyMap());
    }
}
