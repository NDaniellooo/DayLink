package com.daylauncher.daylink.core.config;

import com.google.gson.Gson;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Contrato con DayLauncher: config/daylink-launcher.json.
 * Sin este archivo válido (api_base + instance_id), el módulo Online no se activa.
 */
public final class LauncherContract {
    private static final Gson GSON = new Gson();
    public static final String FILE_NAME = "daylink-launcher.json";

    public String api_base = "";
    public String instance_id = "";
    public String relay_host = "";
    public int relay_port = 0;

    public boolean isValid() {
        return api_base != null && !api_base.trim().isEmpty()
                && instance_id != null && !instance_id.trim().isEmpty();
    }

    public static LauncherContract load(Path configDir) {
        if (configDir == null) return null;
        Path path = configDir.resolve(FILE_NAME);
        try {
            if (!Files.isRegularFile(path)) return null;
            String raw = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
            LauncherContract parsed = GSON.fromJson(raw, LauncherContract.class);
            if (parsed != null && parsed.isValid()) {
                return parsed;
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
