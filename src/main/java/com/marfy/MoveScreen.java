package com.marfy;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag the widget to move it, scroll on it to resize, R / middle-click resets the size. ESC saves and goes back. */
public class MoveScreen extends Screen {
    private static final int KEY_R = 82;
    private final Screen parent;
    private boolean dragging;
    private int offX, offY;

    public MoveScreen(Screen parent) {
        super(Component.literal("Move Marfy Widget"));
        this.parent = parent;
    }

    private int[] box() {
        int[] s = RankHud.size(this.font, RankHud.lines());
        return new int[]{MarfyConfig.hudX, MarfyConfig.hudY,
            MarfyConfig.hudX + Math.round(s[0] * MarfyConfig.hudScale), MarfyConfig.hudY + Math.round(s[1] * MarfyConfig.hudScale)};
    }

    private boolean over(double mx, double my) {
        int[] b = box();
        return mx >= b[0] && mx <= b[2] && my >= b[1] && my <= b[3];
    }

    private void clamp() {
        int[] b = box();
        int w = b[2] - b[0], h = b[3] - b[1];
        MarfyConfig.hudX = Math.max(0, Math.min(this.width - w, MarfyConfig.hudX));
        MarfyConfig.hudY = Math.max(0, Math.min(this.height - h, MarfyConfig.hudY));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (!over(event.x(), event.y())) return super.mouseClicked(event, doubled);
        if (event.button() == 2) { MarfyConfig.hudScale = 1.0F; clamp(); return true; }
        if (event.button() != 0) return false;
        dragging = true;
        offX = (int) event.x() - MarfyConfig.hudX;
        offY = (int) event.y() - MarfyConfig.hudY;
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return super.mouseDragged(event, dx, dy);
        MarfyConfig.hudX = (int) event.x() - offX;
        MarfyConfig.hudY = (int) event.y() - offY;
        clamp();
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (sy == 0 || !over(mx, my)) return super.mouseScrolled(mx, my, sx, sy);
        float step = this.minecraft.hasShiftDown() ? 0.01F : 0.1F;
        MarfyConfig.hudScale = Math.round(Math.max(0.3F, Math.min(4F, MarfyConfig.hudScale + (sy > 0 ? step : -step))) * 100) / 100F;
        clamp();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == KEY_R) { MarfyConfig.hudScale = 1.0F; clamp(); return true; }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor c, int mx, int my, float d) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor c, int mx, int my, float d) {
        int[] b = box();
        boolean hover = dragging || over(mx, my);
        int border = hover ? 0xFFFFFFFF : 0x80AAAAAA;
        c.fill(b[0] - 2, b[1] - 2, b[2] + 2, b[1] - 1, border);
        c.fill(b[0] - 2, b[3] + 1, b[2] + 2, b[3] + 2, border);
        c.fill(b[0] - 2, b[1] - 2, b[0] - 1, b[3] + 2, border);
        c.fill(b[2] + 1, b[1] - 2, b[2] + 2, b[3] + 2, border);
        c.pose().pushMatrix();
        c.pose().translate(MarfyConfig.hudX, MarfyConfig.hudY);
        c.pose().scale(MarfyConfig.hudScale, MarfyConfig.hudScale);
        RankHud.draw(c, this.font, RankHud.lines());
        c.pose().popMatrix();

        String help = "§dDrag §7to move · §dScroll §7to resize (Shift = fine) · §dR §7reset size · §dESC §7save  §8(" + Math.round(MarfyConfig.hudScale * 100) + "%)";
        Component h = Component.literal(help);
        c.text(this.font, h, (this.width - this.font.width(h)) / 2, this.height - 16, 0xFFFFFFFF, true);
        super.extractRenderState(c, mx, my, d);
    }

    @Override
    public void onClose() {
        MarfyConfig.save();
        com.marfy.compat.Compat.setScreen(this.minecraft, parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
