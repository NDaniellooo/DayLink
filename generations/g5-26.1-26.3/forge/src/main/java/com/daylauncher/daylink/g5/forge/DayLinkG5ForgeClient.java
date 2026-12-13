package com.daylauncher.daylink.g5.forge;

import com.daylauncher.daylink.core.DayLinkCore;
import com.daylauncher.daylink.g5.DayLinkVoiceScreen;
import com.daylauncher.daylink.g5.G5PlatformBridge;
import com.daylauncher.daylink.g5.GuiGraphicsCanvas;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.lwjgl.glfw.GLFW;

/** Adaptador Forge G5 (26.x) usando eventos nativos de Forge (cero mixins). */
@Mod("daylink")
public final class DayLinkG5ForgeClient {
    private static final KeyMapping OPEN_VOICE_KEY = new KeyMapping(
            "key.daylink.open_voice",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            KeyMapping.Category.MISC
    );
    private static G5PlatformBridge bridge;

    public DayLinkG5ForgeClient(FMLJavaModLoadingContext context) {
        try {
            bridge = new G5PlatformBridge("forge", OPEN_VOICE_KEY);
            DayLinkCore.init(bridge);
            context.getModEventBus().addListener(this::onRegisterKeyMappings);
            MinecraftForge.EVENT_BUS.register(this);
        } catch (Throwable t) {
            if (bridge != null) bridge.logWarn("[DayLink] Fallo seguro en Forge G5 init: " + t.getMessage());
        }
    }

    private void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_VOICE_KEY);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent.Post event) {
        DayLinkCore core = DayLinkCore.get();
        if (core == null || !core.isHealthy()) return;

        Minecraft mc = Minecraft.getInstance();
        core.onClientTick(bridge.sampleGameState());
        while (OPEN_VOICE_KEY.consumeClick()) {
            if (mc.screen == null && mc.player != null) {
                mc.setScreen(new DayLinkVoiceScreen(null, OPEN_VOICE_KEY));
            } else if (mc.screen instanceof DayLinkVoiceScreen) {
                mc.screen.onClose();
            }
        }
    }

    @SubscribeEvent
    public void onPauseInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof PauseScreen)) return;
        DayLinkCore core = DayLinkCore.get();
        if (core != null && core.isHealthy()) {
            core.getPauseUi().onOpen(event.getScreen().width, event.getScreen().height);
        }
    }

    @SubscribeEvent
    public void onPauseRender(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof PauseScreen)) return;
        DayLinkCore core = DayLinkCore.get();
        if (core != null && core.isHealthy()) {
            core.getPauseUi().render(new GuiGraphicsCanvas(event.getGuiGraphics()), event.getMouseX(), event.getMouseY());
        }
    }

    @SubscribeEvent
    public void onPauseMouseClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof PauseScreen)) return;
        DayLinkCore core = DayLinkCore.get();
        if (core != null && core.isHealthy() && core.getPauseUi().mouseClicked(event.getMouseX(), event.getMouseY(), event.getButton())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onPauseMouseScroll(ScreenEvent.MouseScrolled.Pre event) {
        if (!(event.getScreen() instanceof PauseScreen)) return;
        DayLinkCore core = DayLinkCore.get();
        if (core != null && core.isHealthy() && core.getPauseUi().mouseScrolled(event.getMouseX(), event.getMouseY(), event.getScrollDeltaY())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onPauseKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (!(event.getScreen() instanceof PauseScreen)) return;
        DayLinkCore core = DayLinkCore.get();
        if (core != null && core.isHealthy() && event.getKeyCode() == GLFW.GLFW_KEY_BACKSPACE && core.getPauseUi().backspacePressed()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onPauseCharTyped(ScreenEvent.CharacterTyped.Pre event) {
        if (!(event.getScreen() instanceof PauseScreen)) return;
        DayLinkCore core = DayLinkCore.get();
        if (core != null && core.isHealthy() && core.getPauseUi().charTyped((char) event.getCodePoint())) {
            event.setCanceled(true);
        }
    }
}
