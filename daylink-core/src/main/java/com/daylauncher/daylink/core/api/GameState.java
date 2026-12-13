package com.daylauncher.daylink.core.api;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** Snapshot inmutable del estado del jugador y del mundo enviado cada tick por el adaptador. */
public final class GameState {
    public static final class RemotePlayer {
        public final String uuid;
        public final String username;
        public final double x;
        public final double y;
        public final double z;
        public final boolean occluded;

        public RemotePlayer(String uuid, String username, double x, double y, double z, boolean occluded) {
            this.uuid = uuid == null ? "" : uuid;
            this.username = username == null ? "" : username;
            this.x = x;
            this.y = y;
            this.z = z;
            this.occluded = occluded;
        }
    }

    public static final GameState EMPTY = new GameState(
            false, "", "", "minecraft:overworld",
            0.0, 64.0, 0.0, 0.0f, 0.0f, "",
            AcousticsMode.OUTDOOR, Collections.<String, RemotePlayer>emptyMap()
    );

    public final boolean inWorld;
    public final String playerName;
    public final String playerUuid;
    public final String dimension;
    public final double x;
    public final double y;
    public final double z;
    public final float yaw;
    public final float pitch;
    public final String serverAddress;
    public final AcousticsMode detectedEnvironment;
    public final Map<String, RemotePlayer> remotePlayers;

    public GameState(
            boolean inWorld,
            String playerName,
            String playerUuid,
            String dimension,
            double x, double y, double z,
            float yaw, float pitch,
            String serverAddress,
            AcousticsMode detectedEnvironment,
            Map<String, RemotePlayer> remotePlayers
    ) {
        this.inWorld = inWorld;
        this.playerName = playerName == null ? "" : playerName;
        this.playerUuid = playerUuid == null ? "" : playerUuid;
        this.dimension = dimension == null ? "minecraft:overworld" : dimension;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.serverAddress = serverAddress == null ? "" : serverAddress;
        this.detectedEnvironment = detectedEnvironment == null ? AcousticsMode.OUTDOOR : detectedEnvironment;
        this.remotePlayers = remotePlayers == null
                ? Collections.<String, RemotePlayer>emptyMap()
                : Collections.unmodifiableMap(new HashMap<String, RemotePlayer>(remotePlayers));
    }
}
