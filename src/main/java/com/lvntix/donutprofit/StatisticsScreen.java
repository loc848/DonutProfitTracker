package com.lvntix.donutprofit;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import java.util.List;

public final class StatisticsScreen extends Screen {
    private final Tracker tracker;
    private final Screen parent;
    private int tab, page;
    public StatisticsScreen(Tracker tracker, Screen parent) { super(Text.literal("Donut Profit Tracker")); this.tracker = tracker; this.parent = parent; }
    @Override protected void init() {
        int w = Math.min(500, width - 20), x = (width - w) / 2;
        for (int i = 0; i < 2; i++) {
            final int selected = i;
            String label = List.of("Today", "Previous days").get(i);
            addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> { tab = selected; page = 0; }).dimensions(x + i * (w / 2), 30, w / 2 - 3, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Previous"), b -> page = Math.max(0, page - 1)).dimensions(x, height - 55, 90, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Next"), b -> { if ((page + 1) * capacity() < rows().size()) page++; }).dimensions(x + w - 90, height - 55, 90, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Settings"), b -> client.setScreen(new ConfigScreen(tracker, this))).dimensions(x, height - 28, w / 3 - 3, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(x + 2 * (w / 3), height - 28, w / 3 - 3, 20).build());
    }
    private int capacity() {
        int available = Math.max(1, (height - 125) / 13);
        return tab == 1 && available >= 5 ? available / 5 * 5 : available;
    }
    private List<String> rows() { var view = tracker.view; return tab == 0 ? view.stats() : view.daily(); }
    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFF4FE0BA);
        int x = Math.max(10, (width - 500) / 2);
        List<String> rows = rows();
        page = Math.min(page, Math.max(0, (rows.size() - 1) / capacity()));
        int start = page * capacity();
        for (int i = start; i < Math.min(rows.size(), start + capacity()); i++)
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(rows.get(i), width - x * 2), x, 60 + (i - start) * 13, 0xFFE0E8F0);
        if (rows.isEmpty()) context.drawTextWithShadow(textRenderer, "No recorded history yet.", x, 60, 0xFF9CAFC0);
        context.drawCenteredTextWithShadow(textRenderer, "Page " + (page + 1) + "/" + Math.max(1, (rows.size() + capacity() - 1) / capacity()) + " | " + tracker.view.status(), width / 2, height - 68, 0xFF9CAFC0);
    }
    @Override public void close() { client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
}
