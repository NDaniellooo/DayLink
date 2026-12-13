package com.daylauncher.daylink.core.config;

import com.daylauncher.daylink.core.api.AcousticsMode;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Configuración de DayLink v7.
 * Regla estricta: onlineEnabled = false y voiceEnabled = false por defecto.
 * Migra una sola vez cualquier config anterior (configVersion < CURRENT_CONFIG_VERSION) a false.
 */
public final class DayLinkConfig {
    public static final int CURRENT_CONFIG_VERSION = 3;
    public static final String FILE_NAME = "daylink.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public int configVersion = CURRENT_CONFIG_VERSION;
    public boolean onlineEnabled = false;
    public boolean voiceEnabled = false;
    public boolean allowOfflinePlayers = true;

    public boolean micMuted = false;
    public boolean deafened = false;
    public boolean pushToTalk = false;
    public float masterVolume = 1.0f;       // 0.0 .. 1.0 (0% .. 100%)
    public float micGain = 1.0f;            // 0.0 .. 1.0 (0% .. 100%)
    public float noiseGateDb = 22.0f;       // 0 .. 100 dB
    public float maxHearDistance = 48.0f;   // 16 .. 64 blq
    public String acousticsMode = AcousticsMode.AUTO.code;

    public AcousticsMode getAcousticsModeEnum() {
        return AcousticsMode.fromCode(acousticsMode);
    }

    public void setAcousticsModeEnum(AcousticsMode mode) {
        this.acousticsMode = (mode == null ? AcousticsMode.AUTO : mode).code;
    }

    /** Convierte Noise Gate (0..100 dB en UI) a umbral lineal RMS (0.000..0.100). */
    public float getNoiseGateRmsThreshold() {
        return clamp(noiseGateDb / 1000.0f, 0.0f, 0.100f);
    }

    public void sanitize() {
        masterVolume = clamp(masterVolume, 0.0f, 1.0f);
        micGain = clamp(micGain, 0.0f, 1.0f);
        noiseGateDb = clamp(noiseGateDb, 0.0f, 100.0f);
        maxHearDistance = clamp(maxHearDistance, 16.0f, 64.0f);
        acousticsMode = AcousticsMode.fromCode(acousticsMode).code;
    }

    public static DayLinkConfig load(Path configDir) {
        Path file = configDir.resolve(FILE_NAME);
        try {
            if (Files.isRegularFile(file)) {
                String raw = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                DayLinkConfig loaded = GSON.fromJson(raw, DayLinkConfig.class);
                if (loaded != null) {
                    boolean migrated = false;
                    if (loaded.configVersion < CURRENT_CONFIG_VERSION) {
                        loaded.onlineEnabled = false;
                        loaded.voiceEnabled = false;
                        loaded.configVersion = CURRENT_CONFIG_VERSION;
                        migrated = true;
                    }
                    loaded.sanitize();
                    if (migrated) {
                        loaded.save(configDir);
                    }
                    return loaded;
                }
            }
        } catch (Exception ignored) {
        }
        DayLinkConfig fresh = new DayLinkConfig();
        fresh.configVersion = CURRENT_CONFIG_VERSION;
        fresh.onlineEnabled = false;
        fresh.voiceEnabled = false;
        fresh.save(configDir);
        return fresh;
    }

    public void save(Path configDir) {
        if (configDir == null) return;
        try {
            Files.createDirectories(configDir);
            Files.write(configDir.resolve(FILE_NAME), GSON.toJson(this).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
