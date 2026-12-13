package com.daylauncher.daylink.g3;

import com.daylauncher.daylink.core.DayLinkCore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Pantalla fina de Interfaz 1 (Tecla V): no pausa el juego ni dibuja fondo. */
public final class DayLinkVoiceScreen extends Screen {
    private final Screen parent;
    private final KeyMapping openVoiceKey;

    public DayLinkVoiceScreen(Screen parent, KeyMapping openVoiceKey) {
        super(Component.literal("Chat de Voz 3D · DayLink"));
        this.parent = parent;
        this.openVoiceKey = openVoiceKey;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        DayLinkCore core = DayLinkCore.get();
        if (core != null && core.isHealthy()) {
            core.getVoiceUi().onOpen(this.width, this.height);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // SIN renderBackground(): detrás se ve el mundo con mira, hotbar y mano.
        DayLinkCore core = DayLinkCore.get();
        if (core != null && core.isHealthy()) {
            core.getVoiceUi().render(new GuiGraphicsCanvas(g), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        DayLinkCore core = DayLinkCore.get();
        return core != null && core.isHealthy() && core.getVoiceUi().mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        DayLinkCore core = DayLinkCore.get();
        return core != null && core.isHealthy() && core.getVoiceUi().mouseDragged(mouseX, mouseY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        DayLinkCore core = DayLinkCore.get();
        if (core != null && core.isHealthy()) {
            core.getVoiceUi().mouseReleased();
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (openVoiceKey != null && openVoiceKey.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        DayLinkCore core = DayLinkCore.get();
        if (core != null && core.isHealthy()) {
            core.getVoiceUi().onClose();
        }
        Minecraft.getInstance().setScreen(parent);
    }
}
