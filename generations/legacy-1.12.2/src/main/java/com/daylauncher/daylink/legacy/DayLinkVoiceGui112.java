package com.daylauncher.daylink.legacy;

import com.daylauncher.daylink.core.DayLinkCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;

import java.io.IOException;

/** Interfaz 1 (Tecla V) en Minecraft 1.12.2: no pausa el juego ni dibuja fondo. */
public final class DayLinkVoiceGui112 extends GuiScreen {
    private final GuiScreen parent;
    private final KeyBinding openVoiceKey;

    public DayLinkVoiceGui112(GuiScreen parent, KeyBinding openVoiceKey) {
        this.parent = parent;
        this.openVoiceKey = openVoiceKey;
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    @Override
    public void initGui() {
        DayLinkCore c = DayLinkCore.get();
        if (c != null && c.isHealthy()) c.getVoiceUi().onOpen(this.width, this.height);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        DayLinkCore c = DayLinkCore.get();
        if (c != null && c.isHealthy()) c.getVoiceUi().render(new Gui112Canvas(), mouseX, mouseY);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        DayLinkCore c = DayLinkCore.get();
        if (c != null && c.isHealthy() && c.getVoiceUi().mouseClicked(mouseX, mouseY, mouseButton)) return;
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        DayLinkCore c = DayLinkCore.get();
        if (c != null && c.isHealthy()) c.getVoiceUi().mouseDragged(mouseX, mouseY);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        DayLinkCore c = DayLinkCore.get();
        if (c != null && c.isHealthy()) c.getVoiceUi().mouseReleased();
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (openVoiceKey != null && keyCode == openVoiceKey.getKeyCode()) {
            Minecraft.getMinecraft().displayGuiScreen(parent);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void onGuiClosed() {
        DayLinkCore c = DayLinkCore.get();
        if (c != null && c.isHealthy()) c.getVoiceUi().onClose();
    }
}
