package com.lvntix.donutprofit;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Minecraft button behavior and narration with restrained overlay styling. */
public final class UiButton extends ButtonWidget {
    private UiButton(int x, int y, int width, int height, net.minecraft.text.Text text, PressAction action) {
        super(x, y, width, height, text, action, DEFAULT_NARRATION_SUPPLIER);
    }
    @Override public void drawIcon(DrawContext context, int mouseX, int mouseY, float delta) {
        boolean focus = isHovered() || isFocused();
        int x = getX(), y = getY();
        context.fill(x, y, x + getWidth(), y + getHeight(), focus ? 0xF02B3C39 : 0xDB1A2221);
        context.fill(x, y + getHeight() - 1, x + getWidth(), y + getHeight(), focus ? HudRenderer.TITLE : 0x60495653);
        var font = MinecraftClient.getInstance().textRenderer;
        context.drawText(font, getMessage(), x + (getWidth() - font.getWidth(getMessage())) / 2, y + (getHeight() - 8) / 2,
            active ? focus ? HudRenderer.TITLE : HudRenderer.VALUE : HudRenderer.LABEL, true);
    }
    public static Maker make(net.minecraft.text.Text text, PressAction action) { return new Maker(text, action); }
    public static final class Maker {
        private final net.minecraft.text.Text text; private final PressAction action;
        private int x, y, width, height;
        private Maker(net.minecraft.text.Text text, PressAction action) { this.text = text; this.action = action; }
        public Maker dimensions(int x, int y, int width, int height) { this.x=x; this.y=y; this.width=width; this.height=height; return this; }
        public UiButton build() { return new UiButton(x, y, width, height, text, action); }
    }
}

