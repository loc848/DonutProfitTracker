package com.lvntix.donutprofit;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import java.util.List;

/** Display-only adapter. Consumes existing formatted values; never calculates or stores money. */
public final class HudRenderer {
    public static final int TITLE = 0xFF69DDD0, VALUE = 0xFFF3F4F1, LABEL = 0xFFABB2B1;
    public static final int SPENT = 0xFFE59A82, REVENUE = 0xFF9BDB9C, NEGATIVE = 0xFFEB9292;
    private List<String> cachedRows;
    private String[] values = {"Not detected", "$0", "$0", "+$0"};
    private int detailedWidth = 164, compactWidth = 110;
    public static String displayedValue(List<String> rows, int index) {
        if (rows.size() <= index) return index == 1 ? "Not detected" : "$0";
        String row = rows.get(index); int separator = row.indexOf("  ");
        return separator < 0 ? row : row.substring(separator + 2);
    }
    public static int netColor(String text) {
        // The existing formatter returns +$0; preserve its sign but give zero neutral emphasis.
        if (text.equals("$0") || text.equals("+$0") || text.equals("-$0")) return VALUE;
        if (text.startsWith("-")) return NEGATIVE;
        return TITLE;
    }
    public void render(DrawContext context, Tracker tracker) { render(context, tracker.config, tracker.view.hud()); }
    public void render(DrawContext context, Config config, List<String> rows) {
        render(context, config, rows, false);
    }
    void render(DrawContext context, Config config, List<String> rows, boolean editing) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!editing && (!config.hudEnabled || client.options.hudHidden)) return;
        TextRenderer font = client.textRenderer;
        updateLayout(font, rows);
        int width = logicalWidth(config), height = logicalHeight(config);
        // Keep the layout in logical units; scale every primitive by the exact requested factor.
        float scale = config.hudScale;
        // The top-left anchor is independent of panel size and scale.
        float x = Math.clamp(config.hudX, 0, Math.max(0, context.getScaledWindowWidth() - 1));
        float y = Math.clamp(config.hudY, 0, Math.max(0, context.getScaledWindowHeight() - 1));
        var matrix = context.getMatrices();
        matrix.pushMatrix(); matrix.translate(x, y); matrix.scale(scale, scale);
        background(context, width, height, config.backgroundOpacity);
        context.fill(9, 0, 31, 1, 0xB069DDD0);
        text(context, font, "DONUT PROFIT", 9, 8, TITLE);
        if (config.compactHud) {
            text(context, font, values[0], 9, 23, values[0].equals("Not detected") ? LABEL : VALUE);
            text(context, font, values[3] + " today", 9, 36, netColor(values[3]));
        } else {
            row(context, font, "Balance", values[0], 25, width, values[0].equals("Not detected") ? LABEL : VALUE, 0);
            row(context, font, "Spent", values[1], 38, width, SPENT, -1);
            row(context, font, "Revenue", values[2], 51, width, REVENUE, 1);
            context.fill(9, 64, width - 9, 65, 0x20FFFFFF);
            row(context, font, "Net Today", values[3], 70, width, netColor(values[3]), 0);
        }
        matrix.popMatrix();
    }
    int logicalWidth(Config config) { return config.compactHud ? compactWidth : detailedWidth; }
    int logicalHeight(Config config) { return config.compactHud ? 49 : 83; }
    void updateLayout(TextRenderer font, List<String> rows) {
        if (cachedRows != rows) {
            cachedRows = rows;
            for (int i = 0; i < 4; i++) values[i] = displayedValue(rows, i + 1);
            detailedWidth = 164;
            for (String value : values) detailedWidth = Math.max(detailedWidth, 78 + font.getWidth(value));
            compactWidth = Math.max(110, Math.max(font.getWidth(values[0]), font.getWidth(values[3] + " today")) + 20);
        }
    }
    private static void background(DrawContext context, int width, int height, float opacity) {
        context.fill(0, 0, width, height, ((int)(opacity * 255) << 24) | 0x111515);
    }
    private static void row(DrawContext context, TextRenderer font, String label, String value, int y, int width, int color, int direction) {
        if (direction != 0) {
            // Tiny three-pixel arrows drawn in pixels, independent of Unicode/font coverage.
            int tip = direction > 0 ? y + 2 : y + 6;
            context.fill(8, y + 2, 9, y + 7, color);
            context.fill(7, tip + direction, 10, tip + direction + 1, color);
        }
        text(context, font, label, 14, y, label.equals("Net Today") ? VALUE : LABEL);
        text(context, font, value, width - 9 - font.getWidth(value), y, color);
    }
    private static void text(DrawContext context, TextRenderer font, String text, int x, int y, int color) {
        context.drawText(font, text, x, y, color, true);
    }
}
