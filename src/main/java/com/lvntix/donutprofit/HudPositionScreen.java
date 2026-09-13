package com.lvntix.donutprofit;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import java.util.function.BiConsumer;

/** Edits only the existing logical X/Y coordinates; gameplay input is captured by Screen. */
public final class HudPositionScreen extends Screen {
    private final Tracker tracker;
    private final Screen parent;
    private final Config preview;
    private final BiConsumer<Integer, Integer> saved;
    private final HudRenderer renderer = new HudRenderer();
    private boolean dragging;
    private double offsetX, offsetY;

    public HudPositionScreen(Tracker tracker, Screen parent, Config settings, BiConsumer<Integer, Integer> saved) {
        super(Text.literal("HUD position"));
        this.tracker = tracker; this.parent = parent; this.preview = settings.copy(); this.saved = saved;
    }
    @Override protected void init() {
        dragging = false;
        constrain();
        int buttonWidth = Math.min(100, (width - 24) / 3), start = (width - buttonWidth * 3 - 8) / 2;
        addDrawableChild(UiButton.make(Text.literal("Save"), b -> {
            Config next = tracker.config.copy();
            next.hudX = preview.hudX; next.hudY = preview.hudY;
            tracker.saveConfig(next);
            saved.accept(preview.hudX, preview.hudY);
            close();
        }).dimensions(start, height - 27, buttonWidth, 20).build());
        addDrawableChild(UiButton.make(Text.literal("Cancel"), b -> close())
            .dimensions(start + buttonWidth + 4, height - 27, buttonWidth, 20).build());
        addDrawableChild(UiButton.make(Text.literal("Reset Position"), b -> {
            Config defaults = new Config(); preview.hudX = defaults.hudX; preview.hudY = defaults.hudY; constrain();
        }).dimensions(start + (buttonWidth + 4) * 2, height - 27, buttonWidth, 20).build());
    }
    private void constrain() {
        renderer.updateLayout(textRenderer, tracker.view.hud());
        preview.hudX = Math.clamp(preview.hudX, 0, Math.max(0, (int)(width - renderer.logicalWidth(preview) * preview.hudScale)));
        preview.hudY = Math.clamp(preview.hudY, 0, Math.max(0, (int)(height - 35 - renderer.logicalHeight(preview) * preview.hudScale)));
    }
    @Override public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        if (click.button() == 0 && click.x() >= preview.hudX && click.y() >= preview.hudY
            && click.x() < preview.hudX + renderer.logicalWidth(preview) * preview.hudScale
            && click.y() < preview.hudY + renderer.logicalHeight(preview) * preview.hudScale) {
            dragging = true; offsetX = click.x() - preview.hudX; offsetY = click.y() - preview.hudY;
            return true;
        }
        return false;
    }
    @Override public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging && click.button() == 0) {
            preview.hudX = (int)Math.round(click.x() - offsetX);
            preview.hudY = (int)Math.round(click.y() - offsetY);
            constrain(); return true;
        }
        return super.mouseDragged(click, dx, dy);
    }
    @Override public boolean mouseReleased(Click click) {
        if (click.button() == 0 && dragging) { dragging = false; return true; }
        return super.mouseReleased(click);
    }
    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        constrain();
        renderer.render(context, preview, tracker.view.hud(), true);
        int x = preview.hudX, y = preview.hudY;
        int right = (int)Math.ceil(x + renderer.logicalWidth(preview) * preview.hudScale);
        int bottom = (int)Math.ceil(y + renderer.logicalHeight(preview) * preview.hudScale);
        int outline = 0x8069DDD0;
        context.fill(x - 1, y - 1, right + 1, y, outline);
        context.fill(x - 1, bottom, right + 1, bottom + 1, outline);
        context.fill(x - 1, y, x, bottom, outline);
        context.fill(right, y, right + 1, bottom, outline);
        context.drawCenteredTextWithShadow(textRenderer, "Drag to move", width / 2, height - 40, HudRenderer.LABEL);
        super.render(context, mouseX, mouseY, delta);
    }
    @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Minecraft calls this once before render; leave the world unobscured while positioning.
        if (client.world == null) super.renderBackground(context, mouseX, mouseY, delta);
    }
    @Override public void close() { dragging = false; client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
}
