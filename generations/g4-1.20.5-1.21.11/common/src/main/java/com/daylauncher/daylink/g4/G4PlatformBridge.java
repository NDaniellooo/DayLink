package com.daylauncher.daylink.g4;

import com.daylauncher.daylink.core.api.AcousticsMode;
import com.daylauncher.daylink.core.api.GameState;
import com.daylauncher.daylink.core.api.Platform;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.HttpUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

public final class G4PlatformBridge implements Platform {
    private static final Logger LOGGER = LoggerFactory.getLogger("DayLink");
    private static final Vec3[] PROBE_DIRS = {
            new Vec3(1, 0, 0), new Vec3(-1, 0, 0),
            new Vec3(0, 0, 1), new Vec3(0, 0, -1),
            new Vec3(0, 1, 0)
    };

    private final String loaderName;
    private final KeyMapping openVoiceKey;
    private int publishedLanPort = -1;

    public G4PlatformBridge(String loaderName, KeyMapping openVoiceKey) {
        this.loaderName = loaderName;
        this.openVoiceKey = openVoiceKey;
    }

    @Override public Path getConfigDir() { return Paths.get("config"); }
    @Override
    public String getMinecraftVersion() {
        try {
            Object v = net.minecraft.SharedConstants.getCurrentVersion();
            try {
                return String.valueOf(v.getClass().getMethod("name").invoke(v));
            } catch (NoSuchMethodException ignored) {
                return String.valueOf(v.getClass().getMethod("getName").invoke(v));
            }
        } catch (Throwable t) {
            return "1.21";
        }
    }
    @Override public String getLoaderName() { return loaderName; }

    @Override
    public String getOpenVoiceKeyLabel() {
        try {
            String s = openVoiceKey.getTranslatedKeyMessage().getString();
            if (s != null && !s.isBlank() && s.length() <= 3) return s.toUpperCase();
        } catch (Exception ignored) {}
        return "V";
    }

    @Override
    public boolean isPushToTalkKeyDown() {
        Minecraft mc = Minecraft.getInstance();
        return mc.getWindow() != null && GLFW.glfwGetKey(mc.getWindow().getWindow(), GLFW.GLFW_KEY_C) == GLFW.GLFW_PRESS;
    }

    @Override
    public void openVoiceScreen() {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.setScreen(new DayLinkVoiceScreen(mc.screen, openVoiceKey)));
    }

    @Override
    public void closeCurrentScreen() {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.setScreen(null));
    }

    @Override
    public void copyToClipboard(String text) {
        Minecraft.getInstance().keyboardHandler.setClipboard(text == null ? "" : text);
    }

    @Override
    public void showChatMessage(String text) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.literal(text), false);
            }
        });
    }

    @Override
    public int ensureLocalLanPublished() {
        Minecraft mc = Minecraft.getInstance();
        IntegratedServer srv = mc.getSingleplayerServer();
        if (srv == null) return -1;
        if (publishedLanPort > 0) return publishedLanPort;
        int port = HttpUtil.getAvailablePort();
        if (srv.publishServer(GameType.SURVIVAL, false, port)) {
            srv.setUsesAuthentication(false);
            publishedLanPort = port;
            return port;
        }
        return -1;
    }

    @Override public void logInfo(String message) { LOGGER.info(message); }
    @Override public void logWarn(String message) { LOGGER.warn(message); }

    public GameState sampleGameState() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return GameState.EMPTY;
        Vec3 eye = mc.player.getEyePosition();
        AcousticsMode env = detectEnv(mc.level, mc.player, eye);
        Map<String, GameState.RemotePlayer> remotes = new HashMap<>();
        for (Player other : mc.level.players()) {
            if (other == mc.player) continue;
            Vec3 oEye = other.getEyePosition();
            BlockHitResult los = mc.level.clip(new ClipContext(eye, oEye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
            boolean occluded = los.getType() == HitResult.Type.BLOCK && los.getLocation().distanceTo(oEye) > 0.8;
            remotes.put(other.getUUID().toString(), new GameState.RemotePlayer(
                    other.getUUID().toString(), other.getName().getString(), oEye.x, oEye.y, oEye.z, occluded
            ));
        }
        String srvAddr = mc.getCurrentServer() != null ? mc.getCurrentServer().ip : "";
        return new GameState(
                true, mc.player.getName().getString(), mc.player.getUUID().toString(),
                mc.level.dimension().location().toString(),
                eye.x, eye.y, eye.z, mc.player.getYRot(), mc.player.getXRot(),
                srvAddr, env, remotes
        );
    }

    private static AcousticsMode detectEnv(Level level, Player player, Vec3 pos) {
        if (level.canSeeSky(BlockPos.containing(pos))) return AcousticsMode.OUTDOOR;
        int hits = 0, stone = 0;
        for (Vec3 d : PROBE_DIRS) {
            BlockHitResult r = level.clip(new ClipContext(pos, pos.add(d.scale(12.0)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (r.getType() == HitResult.Type.BLOCK) {
                hits++;
                SoundType st = level.getBlockState(r.getBlockPos()).getSoundType();
                if (st == SoundType.STONE || st == SoundType.DEEPSLATE || st == SoundType.TUFF || st == SoundType.NETHERRACK) {
                    stone++;
                }
            }
        }
        if (hits >= 3 && stone >= 2) return AcousticsMode.CAVE;
        if (hits >= 3) return AcousticsMode.INDOOR;
        return AcousticsMode.OUTDOOR;
    }
}
