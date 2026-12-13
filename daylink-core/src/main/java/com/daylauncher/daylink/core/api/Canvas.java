package com.daylauncher.daylink.core.api;

/**
 * Interfaz abstracta de dibujo de daylink-core.
 * Cada generación de Minecraft la implementa usando SOLO sus APIs oficiales de GUI
 * (sin llamadas directas a OpenGL/Vulkan ni shaders).
 */
public interface Canvas {
    void setAlpha(float alpha);

    float getAlpha();

    void fillRect(float x, float y, float w, float h, int topArgb, int bottomArgb);

    void fillRoundRect(float x, float y, float w, float h, float radius, int topArgb, int bottomArgb);

    void strokeRoundRectGradient(
            float x, float y, float w, float h, float radius, float thickness,
            int topLeftArgb, int topRightArgb, int bottomRightArgb, int bottomLeftArgb
    );

    void drawCircle(float cx, float cy, float radius, int argb);

    void drawText(String text, float x, float y, float scale, int argb, boolean bold);

    float measureText(String text, float scale, boolean bold);

    void drawIcon(IconId icon, float x, float y, float size, int argb);

    void drawSkinFace(String username, float x, float y, float size, float alpha);

    void pushClip(int x, int y, int w, int h);

    void popClip();
}
