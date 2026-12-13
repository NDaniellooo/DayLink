package com.daylauncher.daylink.g3pre;

import com.daylauncher.daylink.core.DayLinkCore;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;

// TODO-VERIFICAR: en 1.19+ usar Component.literal(...) en lugar de new TextComponent(...) (usar condicional Stonecutter)
public final class DayLinkVoiceScreenPre extends Screen {
    private final Screen parent;
    private final KeyMapping openVoiceKey;

    public DayLinkVoiceScreenPre(Screen parent, KeyMapping openVoiceKey) {
        super(new TextComponent("Chat de Voz 3D · DayLink"));
        this.parent = parent;
        this.openVoiceKey = openVoiceKey;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        DayLinkCore core = DayLinkCore.get();
        if (core != null && core.isHealthy()) core.getVoiceUi().onOpen(this.width, this.height);
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        DayLinkCore core = DayLinkCore.get();
        if (core != null && core.isHealthy()) core.getVoiceUi().render(new PoseStackCanvas(pose), mouseX, mouseY);
    }

    @Override public boolean mouseClicked(double mx, double my, int btn) { DayLinkCore c = DayLinkCore.get(); return c != null && c.isHealthy() && c.getVoiceUi().mouseClicked(mx, my, btn); }
    @Override public boolean mouseDragged(double mx, double my, int btn, double dx, double dy) { DayLinkCore c = DayLinkCore.get(); return c != null && c.isHealthy() && c.getVoiceUi().mouseDragged(mx, my); }
    @Override public boolean mouseReleased(double mx, double my, int btn) { DayLinkCore c = DayLinkCore.get(); if (c != null && c.isHealthy()) c.getVoiceUi().mouseReleased(); return super.mouseReleased(mx, my, btn); }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (openVoiceKey != null && openVoiceKey.matches(keyCode, scanCode)) { onClose(); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        DayLinkCore c = DayLinkCore.get();
        if (c != null && c.isHealthy()) c.getVoiceUi().onClose();
        Minecraft.getInstance().setScreen(parent);
    }
}
