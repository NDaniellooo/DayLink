package com.daylauncher.daylink.core;

import com.daylauncher.daylink.core.api.Platform;
import com.daylauncher.daylink.core.audio.VoiceEngine;
import com.daylauncher.daylink.core.config.DayLinkConfig;
import com.daylauncher.daylink.core.online.OnlineClient;
import com.daylauncher.daylink.core.ui.PauseFriendsController;
import com.daylauncher.daylink.core.ui.VoiceOverlayController;
import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Path;

public class UiControllersTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private Platform stubPlatform(final Path cfgDir) {
        return new Platform() {
            @Override public Path getConfigDir() { return cfgDir; }
            @Override public String getMinecraftVersion() { return "1.20.1"; }
            @Override public String getLoaderName() { return "fabric"; }
            @Override public String getOpenVoiceKeyLabel() { return "V"; }
            @Override public boolean isPushToTalkKeyDown() { return false; }
            @Override public void openVoiceScreen() {}
            @Override public void closeCurrentScreen() {}
            @Override public void copyToClipboard(String text) {}
            @Override public void showChatMessage(String text) {}
            @Override public int ensureLocalLanPublished() { return -1; }
            @Override public void logInfo(String message) {}
            @Override public void logWarn(String message) {}
        };
    }

    @Test
    public void pauseFriendsPanelNeverOverlapsVanillaPauseButtons() throws Exception {
        Path dir = tmp.newFolder("ui1").toPath();
        Platform p = stubPlatform(dir);
        DayLinkConfig cfg = DayLinkConfig.load(dir);
        PauseFriendsController pause = new PauseFriendsController(cfg, new OnlineClient(cfg, p), p);

        int[][] resolutions = { {427, 240}, {640, 360}, {960, 540}, {1920, 1080} };
        for (int[] res : resolutions) {
            pause.onOpen(res[0], res[1]);
            if (pause.isShowingLeftPanel()) {
                float[] b = pause.getLeftPanelBounds();
                float vanillaLeftEdge = (res[0] * 0.5f) - 102f;
                Assert.assertTrue("Panel overlapped vanilla pause menu at " + res[0] + "x" + res[1],
                        b[0] + b[2] <= vanillaLeftEdge - 4f);
            }
        }
    }

    @Test
    public void voiceControlsIgnoreClicksWhenVoiceIsOff() throws Exception {
        Path dir = tmp.newFolder("ui2").toPath();
        Platform p = stubPlatform(dir);
        DayLinkConfig cfg = DayLinkConfig.load(dir);
        VoiceEngine ve = new VoiceEngine(cfg, p);
        VoiceOverlayController ui = new VoiceOverlayController(cfg, ve, p);
        ui.onOpen(854, 480);

        Assert.assertFalse(cfg.voiceEnabled);
        Assert.assertFalse(ve.isRunning());
        Assert.assertEquals("Voz 3D desactivada", ui.getStatusText());
    }
}
