package com.daylauncher.daylink.core;

import com.daylauncher.daylink.core.config.DayLinkConfig;
import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class DayLinkConfigTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void defaultsAreAlwaysOff() throws Exception {
        Path dir = tmp.newFolder("cfg1").toPath();
        DayLinkConfig cfg = DayLinkConfig.load(dir);
        Assert.assertEquals(DayLinkConfig.CURRENT_CONFIG_VERSION, cfg.configVersion);
        Assert.assertFalse(cfg.onlineEnabled);
        Assert.assertFalse(cfg.voiceEnabled);
    }

    @Test
    public void migratesLegacyTrueValuesToFalseOnce() throws Exception {
        Path dir = tmp.newFolder("cfg2").toPath();
        String oldJson = "{\"configVersion\":1,\"onlineEnabled\":true,\"voiceEnabled\":true,\"noiseGateDb\":22.0}";
        Files.write(dir.resolve(DayLinkConfig.FILE_NAME), oldJson.getBytes(StandardCharsets.UTF_8));

        DayLinkConfig migrated = DayLinkConfig.load(dir);
        Assert.assertEquals(DayLinkConfig.CURRENT_CONFIG_VERSION, migrated.configVersion);
        Assert.assertFalse(migrated.onlineEnabled);
        Assert.assertFalse(migrated.voiceEnabled);

        // Si el usuario luego activa, se conserva
        migrated.voiceEnabled = true;
        migrated.save(dir);
        DayLinkConfig reloaded = DayLinkConfig.load(dir);
        Assert.assertTrue(reloaded.voiceEnabled);
        Assert.assertFalse(reloaded.onlineEnabled);
    }
}
