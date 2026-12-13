package com.daylauncher.daylink.core.net;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Cliente de señalización HTTPS para intercambiar endpoints STUN y tokens de sala entre dos países.
 * Sin secretos hardcodeados: utiliza exclusivamente api_base de config/daylink-launcher.json.
 */
public final class SignalingClient {
    private static final Gson GSON = new Gson();
    private final String apiBase;

    public SignalingClient(String apiBase) {
        String clean = apiBase == null ? "" : apiBase.trim();
        while (clean.endsWith("/")) clean = clean.substring(0, clean.length() - 1);
        this.apiBase = clean;
    }

    public boolean isConfigured() {
        return apiBase.startsWith("https://") || apiBase.startsWith("http://127.0.0.1") || apiBase.startsWith("http://localhost");
    }

    public boolean publishRoomOffer(String roomCode, String instanceId, InetSocketAddress publicEndpoint, String roomToken) {
        if (!isConfigured() || publicEndpoint == null) return false;
        JsonObject body = new JsonObject();
        body.addProperty("room_code", roomCode);
        body.addProperty("instance_id", instanceId);
        body.addProperty("host_ip", publicEndpoint.getAddress().getHostAddress());
        body.addProperty("host_port", publicEndpoint.getPort());
        body.addProperty("room_token", roomToken);
        return postJson("/v1/signal/offer", body) != null;
    }

    public JsonObject fetchRoomOffer(String roomCode) {
        if (!isConfigured() || roomCode == null || roomCode.trim().isEmpty()) return null;
        JsonObject body = new JsonObject();
        body.addProperty("room_code", roomCode.trim());
        return postJson("/v1/signal/resolve", body);
    }

    private JsonObject postJson(String path, JsonObject payload) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(apiBase + path);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(4500);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("User-Agent", "DayLink-Core/7.0");

            byte[] outBytes = GSON.toJson(payload).getBytes(StandardCharsets.UTF_8);
            OutputStream os = conn.getOutputStream();
            os.write(outBytes);
            os.flush();
            os.close();

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) return null;
            InputStream is = conn.getInputStream();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) != -1) baos.write(buf, 0, n);
            is.close();
            return GSON.fromJson(new String(baos.toByteArray(), StandardCharsets.UTF_8), JsonObject.class);
        } catch (Exception ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
