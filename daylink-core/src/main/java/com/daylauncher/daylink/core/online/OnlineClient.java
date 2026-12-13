package com.daylauncher.daylink.core.online;

import com.daylauncher.daylink.core.api.Platform;
import com.daylauncher.daylink.core.config.DayLinkConfig;
import com.daylauncher.daylink.core.config.LauncherContract;
import com.daylauncher.daylink.core.net.CryptoSession;
import com.daylauncher.daylink.core.net.P2pTunnel;
import com.daylauncher.daylink.core.net.SignalingClient;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cliente Online + P2P Wi-Fi a Wi-Fi de daylink-core (Java 8 puro).
 * - Exige config/daylink-launcher.json válido para activarse.
 * - Mientras onlineEnabled == false: cero hilos, cero sockets, cero STUN y cero tráfico.
 * - Al invitar a un amigo: publica puerto LAN local + inicia P2pTunnel (STUN + AES-GCM)
 *   y publica la oferta cifrada por SignalingClient y el puente de DayLauncher.
 */
public final class OnlineClient {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final long CACHE_TTL_MS = 3000L;

    private final DayLinkConfig config;
    private final Platform platform;
    private final Path homeDir;
    private final Set<String> invitedUsers = Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());

    private LauncherContract contract;
    private List<Friend> cachedFriends = Collections.emptyList();
    private int cachedRequestsCount = 0;
    private long lastRefreshMs = 0L;

    private P2pTunnel activeTunnel;
    private String activeRoomToken = "";
    private volatile P2pTunnel.VoiceReceiver voiceReceiver;

    public OnlineClient(DayLinkConfig config, Platform platform) {
        this.config = config;
        this.platform = platform;
        this.homeDir = Paths.get(System.getProperty("user.home"));
        this.contract = LauncherContract.load(platform.getConfigDir());
    }

    public void setVoiceReceiver(P2pTunnel.VoiceReceiver receiver) {
        this.voiceReceiver = receiver;
        if (activeTunnel != null) {
            activeTunnel.setVoiceReceiver(receiver);
        }
    }

    public boolean hasLauncherContract() {
        if (contract == null) {
            contract = LauncherContract.load(platform.getConfigDir());
        }
        return contract != null && contract.isValid();
    }

    public boolean isOnlineActive() {
        return config.onlineEnabled && hasLauncherContract();
    }

    public boolean tryActivateOnline() {
        if (!hasLauncherContract()) {
            platform.showChatMessage("§d[DayLink] §cAbre el juego desde DayLauncher para activar el modo online.");
            return false;
        }
        config.onlineEnabled = true;
        config.save(platform.getConfigDir());
        refreshNow();
        return true;
    }

    public void deactivateOnline() {
        config.onlineEnabled = false;
        config.save(platform.getConfigDir());
        stop();
    }

    public List<Friend> getFriends() {
        if (!isOnlineActive()) return Collections.emptyList();
        if (System.currentTimeMillis() - lastRefreshMs >= CACHE_TTL_MS) {
            refreshNow();
        }
        return cachedFriends;
    }

    public int getPendingRequestsCount() {
        if (!isOnlineActive()) return 0;
        if (System.currentTimeMillis() - lastRefreshMs >= CACHE_TTL_MS) {
            refreshNow();
        }
        return cachedRequestsCount;
    }

    public boolean isInvited(String username) {
        if (username == null) return false;
        return invitedUsers.contains(username.toLowerCase(Locale.ROOT));
    }

    public void sendP2pVoiceFrame(String senderUuid, byte[] muLawFrame) {
        P2pTunnel t = activeTunnel;
        if (t != null && t.isRunning()) {
            t.sendVoiceFrame(senderUuid, muLawFrame);
        }
    }

    public void refreshNow() {
        if (!isOnlineActive()) {
            cachedFriends = Collections.emptyList();
            cachedRequestsCount = 0;
            return;
        }
        lastRefreshMs = System.currentTimeMillis();
        Path friendsPath = homeDir.resolve(".daylauncher_daylink_friends.json");
        try {
            if (Files.isRegularFile(friendsPath)) {
                String raw = new String(Files.readAllBytes(friendsPath), StandardCharsets.UTF_8);
                Type t = new TypeToken<List<Friend>>() {}.getType();
                List<Friend> parsed = GSON.fromJson(raw, t);
                if (parsed != null) {
                    Collections.sort(parsed, new Comparator<Friend>() {
                        @Override
                        public int compare(Friend a, Friend b) {
                            return Boolean.compare(b.isOnline(), a.isOnline());
                        }
                    });
                    cachedFriends = Collections.unmodifiableList(new ArrayList<Friend>(parsed));
                }
            }
        } catch (Exception ignored) {
        }

        Path reqPath = homeDir.resolve(".daylauncher_daylink_requests.json");
        try {
            if (Files.isRegularFile(reqPath)) {
                String raw = new String(Files.readAllBytes(reqPath), StandardCharsets.UTF_8);
                JsonElement el = JsonParser.parseString(raw);
                if (el.isJsonArray()) {
                    cachedRequestsCount = el.getAsJsonArray().size();
                } else if (el.isJsonObject() && el.getAsJsonObject().has("count")) {
                    cachedRequestsCount = Math.max(0, el.getAsJsonObject().get("count").getAsInt());
                }
            }
        } catch (Exception ignored) {
        }
    }

    public void inviteFriend(final Friend friend) {
        if (!isOnlineActive() || friend == null || friend.username == null) return;
        invitedUsers.add(friend.username.toLowerCase(Locale.ROOT));

        final int lanPort = platform.ensureLocalLanPublished();
        if (lanPort <= 0) {
            platform.showChatMessage("§d[DayLink] §eEntra a un mundo individual para invitar Wi-Fi a Wi-Fi.");
            return;
        }

        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (activeTunnel == null || !activeTunnel.isRunning()) {
                        activeRoomToken = CryptoSession.generateRoomToken();
                        activeTunnel = new P2pTunnel(activeRoomToken);
                        activeTunnel.setVoiceReceiver(voiceReceiver);
                        activeTunnel.startAsHost(lanPort, null);
                    }
                    InetSocketAddress pub = activeTunnel.getPublicEndpoint();
                    String pubStr = pub != null ? (pub.getAddress().getHostAddress() + ":" + pub.getPort()) : "";

                    SignalingClient sig = new SignalingClient(contract.api_base);
                    sig.publishRoomOffer(contract.instance_id, contract.instance_id, pub, activeRoomToken);

                    Map<String, Object> invite = new LinkedHashMap<String, Object>();
                    invite.put("type", "daylink_p2p_invite");
                    invite.put("instance_id", contract.instance_id);
                    invite.put("api_base", contract.api_base);
                    invite.put("target_id", friend.id);
                    invite.put("target_username", friend.username);
                    invite.put("local_lan_port", lanPort);
                    invite.put("p2p_endpoint", pubStr);
                    invite.put("room_token", activeRoomToken);
                    invite.put("created_at", System.currentTimeMillis() / 1000L);
                    Files.write(homeDir.resolve(".daylauncher_daylink_outbox.json"),
                            GSON.toJson(invite).getBytes(StandardCharsets.UTF_8));
                    platform.showChatMessage("§d[DayLink] §aInvitación P2P Wi-Fi enviada a §f" + friend.username);
                } catch (Exception e) {
                    platform.logWarn("[DayLink] Error iniciando P2P Wi-Fi: " + e.getMessage());
                }
            }
        }, "DayLink-P2P-Invite");
        t.setDaemon(true);
        t.start();
    }

    public void stop() {
        if (activeTunnel != null) {
            activeTunnel.stop();
            activeTunnel = null;
        }
        activeRoomToken = "";
        cachedFriends = Collections.emptyList();
        cachedRequestsCount = 0;
        invitedUsers.clear();
    }
}
