package com.daylauncher.daylink.legacy;

import com.daylauncher.daylink.core.DayLinkCore;
import com.daylauncher.daylink.core.api.AcousticsMode;
import com.daylauncher.daylink.core.api.GameState;
import com.daylauncher.daylink.core.api.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;

/** Adaptador Forge 1.12.2 (solo cliente, sin tecla M, eventos nativos de Forge). */
@Mod(modid = "daylink", name = "DayLink", version = "7.0.0", clientSideOnly = true)
public final class DayLinkForge112Client {
    private static final KeyBinding OPEN_VOICE_KEY = new KeyBinding("key.daylink.open_voice", Keyboard.KEY_V, "key.categories.daylink");

    @Mod.EventHandler
    public void onInit(FMLInitializationEvent event) {
        try {
            ClientRegistry.registerKeyBinding(OPEN_VOICE_KEY);
            Platform platform = new Platform() {
                @Override public Path getConfigDir() { return Paths.get("config"); }
                @Override public String getMinecraftVersion() { return "1.12.2"; }
                @Override public String getLoaderName() { return "forge"; }
                @Override public String getOpenVoiceKeyLabel() { return Keyboard.getKeyName(OPEN_VOICE_KEY.getKeyCode()); }
                @Override public boolean isPushToTalkKeyDown() { return Keyboard.isKeyDown(Keyboard.KEY_C); }
                @Override public void openVoiceScreen() { Minecraft mc = Minecraft.getMinecraft(); mc.displayGuiScreen(new DayLinkVoiceGui112(mc.currentScreen, OPEN_VOICE_KEY)); }
                @Override public void closeCurrentScreen() { Minecraft.getMinecraft().displayGuiScreen(null); }
                @Override public void copyToClipboard(String text) { GuiScreen.setClipboardString(text == null ? "" : text); }
                @Override public void showChatMessage(String text) { Minecraft mc = Minecraft.getMinecraft(); if (mc.player != null) mc.player.sendMessage(new TextComponentString(text)); }
                @Override public int ensureLocalLanPublished() { return -1; /* TODO-VERIFICAR: publicar IntegratedServer.shareToLAN en 1.12.2 */ }
                @Override public void logInfo(String message) { System.out.println(message); }
                @Override public void logWarn(String message) { System.err.println(message); }
            };
            DayLinkCore.init(platform);
            MinecraftForge.EVENT_BUS.register(this);
        } catch (Throwable t) {
            System.err.println("[DayLink 1.12.2] Desactivado de forma segura: " + t.getMessage());
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        DayLinkCore core = DayLinkCore.get();
        if (core == null || !core.isHealthy()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player != null && mc.world != null) {
            core.onClientTick(new GameState(
                    true, mc.player.getName(), mc.player.getUniqueID().toString(),
                    String.valueOf(mc.player.dimension),
                    mc.player.posX, mc.player.posY + mc.player.getEyeHeight(), mc.player.posZ,
                    mc.player.rotationYaw, mc.player.rotationPitch, "",
                    AcousticsMode.OUTDOOR, Collections.<String, GameState.RemotePlayer>emptyMap()
            ));
        }
        while (OPEN_VOICE_KEY.isPressed()) {
            if (mc.currentScreen == null && mc.player != null) {
                mc.displayGuiScreen(new DayLinkVoiceGui112(null, OPEN_VOICE_KEY));
            }
        }
    }

    @SubscribeEvent
    public void onPauseInit(GuiScreenEvent.InitGuiEvent.Post e) {
        if (!(e.getGui() instanceof GuiIngameMenu)) return;
        DayLinkCore c = DayLinkCore.get();
        if (c != null && c.isHealthy()) c.getPauseUi().onOpen(e.getGui().width, e.getGui().height);
    }

    @SubscribeEvent
    public void onPauseDraw(GuiScreenEvent.DrawScreenEvent.Post e) {
        if (!(e.getGui() instanceof GuiIngameMenu)) return;
        DayLinkCore c = DayLinkCore.get();
        if (c != null && c.isHealthy()) c.getPauseUi().render(new Gui112Canvas(), e.getMouseX(), e.getMouseY());
    }

    @SubscribeEvent
    public void onPauseMouse(GuiScreenEvent.MouseInputEvent.Pre e) {
        if (!(e.getGui() instanceof GuiIngameMenu)) return;
        DayLinkCore c = DayLinkCore.get();
        if (c == null || !c.isHealthy()) return;
        Minecraft mc = Minecraft.getMinecraft();
        int mx = Mouse.getEventX() * e.getGui().width / Math.max(1, mc.displayWidth);
        int my = e.getGui().height - Mouse.getEventY() * e.getGui().height / Math.max(1, mc.displayHeight) - 1;
        if (Mouse.getEventButtonState() && Mouse.getEventButton() == 0) {
            if (c.getPauseUi().mouseClicked(mx, my, 0)) e.setCanceled(true);
        } else {
            int wheel = Mouse.getEventDWheel();
            if (wheel != 0 && c.getPauseUi().mouseScrolled(mx, my, wheel > 0 ? 1.0 : -1.0)) e.setCanceled(true);
        }
    }
}
