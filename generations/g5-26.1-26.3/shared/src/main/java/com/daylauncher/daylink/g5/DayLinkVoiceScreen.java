package com.daylauncher.daylink.g5;

import com.daylauncher.daylink.core.DayLinkCore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Pantalla fina de Interfaz 1 (Tecla V) para MC 26.x: no pausa el juego ni dibuja fondo. */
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
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        DayLinkCore core = DayLinkCore.get();
        if (core != null && core.isHealthy()) {
            core.getVoiceUi().render(new GuiGraphicsCanvas(g), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        DayLinkCore core = DayLinkCore.get();
        return core != null && core.isHealthy() && core.getVoiceUi().mouseClicked(event.x(), event.y(), event.button());
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        DayLinkCore core = DayLinkCore.get();
        return core != null && core.isHealthy() && core.getVoiceUi().mouseDragged(event.x(), event.y());
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        DayLinkCore core = DayLinkCore.get();
        if (core != null && core.isHealthy()) {
            core.getVoiceUi().mouseReleased();
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (openVoiceKey != null && openVoiceKey.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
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
