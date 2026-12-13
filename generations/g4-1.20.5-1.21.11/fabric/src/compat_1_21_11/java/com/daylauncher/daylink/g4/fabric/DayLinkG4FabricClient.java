package com.daylauncher.daylink.g4.fabric;

import com.daylauncher.daylink.core.DayLinkCore;
import com.daylauncher.daylink.g4.DayLinkVoiceScreen;
import com.daylauncher.daylink.g4.G4PlatformBridge;
import com.daylauncher.daylink.g4.GuiGraphicsCanvas;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.PauseScreen;
import org.lwjgl.glfw.GLFW;

/** Adaptador Fabric 1.21.11 usando exclusivamente eventos nativos de Fabric API (cero mixins). */
public final class DayLinkG4FabricClient implements ClientModInitializer {
    private static KeyMapping openVoiceKey;
    private static G4PlatformBridge bridge;

    @Override
    public void onInitializeClient() {
        try {
            openVoiceKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                    "key.daylink.open_voice",
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_V,
                    KeyMapping.Category.MISC
            ));
            bridge = new G4PlatformBridge("fabric", openVoiceKey);
            DayLinkCore.init(bridge);

            ClientTickEvents.END_CLIENT_TICK.register(mc -> {
                DayLinkCore core = DayLinkCore.get();
                if (core == null || !core.isHealthy()) return;
                core.onClientTick(bridge.sampleGameState());
                while (openVoiceKey.consumeClick()) {
                    if (mc.screen == null && mc.player != null) {
                        mc.setScreen(new DayLinkVoiceScreen(null, openVoiceKey));
                    } else if (mc.screen instanceof DayLinkVoiceScreen) {
                        mc.screen.onClose();
                    }
                }
            });

            ScreenEvents.AFTER_INIT.register((mc, screen, scaledWidth, scaledHeight) -> {
                if (!(screen instanceof PauseScreen)) return;
                DayLinkCore core = DayLinkCore.get();
                if (core == null || !core.isHealthy()) return;

                core.getPauseUi().onOpen(scaledWidth, scaledHeight);

                ScreenEvents.afterRender(screen).register((s, g, mx, my, tickDelta) ->
                        core.getPauseUi().render(new GuiGraphicsCanvas(g), mx, my));

                ScreenMouseEvents.allowMouseClick(screen).register((s, click) ->
                        !core.getPauseUi().mouseClicked(click.x(), click.y(), click.button()));

                ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, horiz, vert) ->
                        !core.getPauseUi().mouseScrolled(mx, my, vert));

                ScreenKeyboardEvents.allowKeyPress(screen).register((s, input) ->
                        !core.getPauseUi().keyPressed(input.key(), input.scancode(), input.modifiers()));
            });

            ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
                DayLinkCore core = DayLinkCore.get();
                if (core != null) core.shutdown();
            });
        } catch (Throwable t) {
            if (bridge != null) bridge.logWarn("[DayLink] Fallo seguro en Fabric init: " + t.getMessage());
        }
    }
}
