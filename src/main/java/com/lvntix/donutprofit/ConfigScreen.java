package com.lvntix.donutprofit;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import java.util.*;
import java.util.function.*;

public final class ConfigScreen extends Screen {
    private final Tracker tracker;
    private final Screen parent;
    private final Config draft;
    private final List<String> labels = new ArrayList<>();
    private final List<TextFieldWidget> fields = new ArrayList<>();
    private String error = "";
    private int page;
    public ConfigScreen(Tracker tracker, Screen parent) {
        super(Text.literal("Donut Profit settings")); this.tracker = tracker; this.parent = parent;
        draft = tracker.config.copy();
    }
    @Override protected void init() {
        labels.clear(); fields.clear();
        int x = width / 2 - 140;
        if (page == 0) {
            field("Daily reset hour (00-23)", "%02d".formatted(draft.resetHour), 58);
            field("Daily reset minute (00-59)", "%02d".formatted(draft.resetMinute), 97);
            addDrawableChild(UiButton.make(Text.literal("RESET TODAY"), b -> {
                if (readFields()) client.setScreen(new ResetTodayScreen(tracker, this));
            }).dimensions(x, 184, 280, 20).build());
        } else if (page == 1) {
            field("HUD scale (0.5-2)", "" + draft.hudScale, 56);
            field("HUD X", "" + draft.hudX, 91);
            field("HUD Y", "" + draft.hudY, 126);
            field("Background opacity (0-1)", "" + draft.backgroundOpacity, 161);
        } else {
            toggle("HUD enabled", () -> draft.hudEnabled, v -> draft.hudEnabled = v, 65);
            toggle("Compact numbers", () -> draft.compactNumbers, v -> draft.compactNumbers = v, 93);
            toggle("Compact HUD", () -> draft.compactHud, v -> draft.compactHud = v, 121);
            addDrawableChild(UiButton.make(Text.literal("EDIT HUD POSITION"), b -> client.setScreen(
                new HudPositionScreen(tracker, this, draft, (px, py) -> { draft.hudX = px; draft.hudY = py; })
            )).dimensions(x, 149, 280, 20).build());
        }
        for (int i = 0; i < 3; i++) {
            final int p = i;
            addDrawableChild(UiButton.make(Text.literal(List.of("Daily reset", "Layout", "Display").get(i)), b -> { if (readFields()) { page = p; clearAndInit(); } }).dimensions(x + i * 94, 25, 90, 20).build());
        }
        addDrawableChild(UiButton.make(Text.literal("Save"), b -> { if (readFields()) { tracker.saveConfig(draft); close(); } }).dimensions(x, height - 27, 135, 20).build());
        addDrawableChild(UiButton.make(Text.literal("Cancel"), b -> close()).dimensions(x + 145, height - 27, 135, 20).build());
    }
    private void field(String label, String value, int y) {
        TextFieldWidget field = new TextFieldWidget(textRenderer, width / 2 - 140, y + 10, 280, 18, Text.literal(label));
        field.setMaxLength(12); field.setText(value); addDrawableChild(field); fields.add(field); labels.add(label);
    }
    private void toggle(String name, BooleanSupplier get, Consumer<Boolean> set, int y) {
        addDrawableChild(UiButton.make(Text.literal(name + ": " + (get.getAsBoolean() ? "ON" : "OFF")), b -> {
            set.accept(!get.getAsBoolean()); b.setMessage(Text.literal(name + ": " + (get.getAsBoolean() ? "ON" : "OFF")));
        }).dimensions(width / 2 - 140, y, 280, 20).build());
    }
    private boolean readFields() {
        try {
            if (page == 0) {
                int hour = Integer.parseInt(fields.get(0).getText()), minute = Integer.parseInt(fields.get(1).getText());
                java.time.LocalTime.of(hour, minute); draft.resetHour = hour; draft.resetMinute = minute;
            }
            if (page == 1) {
                float scale = Float.parseFloat(fields.get(0).getText());
                int x = Integer.parseInt(fields.get(1).getText()), y = Integer.parseInt(fields.get(2).getText());
                float opacity = Float.parseFloat(fields.get(3).getText());
                if (!Float.isFinite(scale) || scale < .5f || scale > 2 || x < 0 || y < 0 || x > 10000 || y > 10000 || !Float.isFinite(opacity) || opacity < 0 || opacity > 1) throw new IllegalArgumentException();
                draft.hudScale = scale; draft.hudX = x; draft.hudY = y; draft.backgroundOpacity = opacity;
            }
            error = ""; return true;
        } catch (Exception ignored) { error = "Enter numbers within the displayed ranges."; return false; }
    }
    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        // A narrow header accent ties the native controls to the overlay palette.
        context.fill(width / 2 - 12, 3, width / 2 + 12, 4, HudRenderer.TITLE);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 10, 0xFF4FE0BA);
        for (int i = 0; i < fields.size(); i++) context.drawTextWithShadow(textRenderer, labels.get(i), fields.get(i).getX(), fields.get(i).getY() - 10, 0xFFE0E8F0);
        if (page == 0) {
            context.drawCenteredTextWithShadow(textRenderer, "Uses your computer's local timezone.", width / 2, 140, 0xFF9CAFC0);
            context.drawCenteredTextWithShadow(textRenderer, "Changing reset closes the current day.", width / 2, 155, 0xFF9CAFC0);
            context.drawCenteredTextWithShadow(textRenderer, "All previous totals remain in history.", width / 2, 170, 0xFF9CAFC0);
        }
        if (!error.isEmpty()) context.drawCenteredTextWithShadow(textRenderer, error, width / 2, height - 40, 0xFFFF9B9B);
    }
    @Override public void close() { client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
}

