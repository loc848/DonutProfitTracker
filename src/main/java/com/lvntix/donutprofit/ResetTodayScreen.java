package com.lvntix.donutprofit;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;

/** Opening or closing this dialog never mutates the ledger. Only Reset submits the transition. */
public final class ResetTodayScreen extends Screen {
    private final Tracker tracker;
    private final Screen parent;
    private final Tracker.ResetPreview expected;
    private CompletableFuture<String> pending;
    private UiButton reset, cancel;
    private String error = "";

    public ResetTodayScreen(Tracker tracker, Screen parent) {
        super(Text.literal("Reset Daily Tracking?"));
        this.tracker = tracker; this.parent = parent; expected = tracker.resetPreview;
        if (expected == null) error = "Cannot reset while balance is unavailable.";
    }
    @Override protected void init() {
        int x = width / 2 - 140;
        cancel = addDrawableChild(UiButton.make(Text.literal("Cancel"), b -> close()).dimensions(x, height - 27, 135, 20).build());
        reset = addDrawableChild(UiButton.make(Text.literal("Reset"), b -> {
            if (pending != null) return;
            reset.active = cancel.active = false;
            pending = tracker.resetToday(expected, Instant.now());
        }).dimensions(x + 145, height - 27, 135, 20).build());
        reset.active = pending == null && expected != null;
    }
    @Override public void tick() {
        if (pending != null && pending.isDone()) {
            error = pending.join(); pending = null;
            if (error.isEmpty()) { client.setScreen(parent); return; }
            cancel.active = true; reset.active = false;
        }
    }
    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 25, HudRenderer.TITLE);
        int y = 60;
        for (var line : textRenderer.wrapLines(Text.literal("This will end your current tracking period and start a new one from your current balance."), Math.min(320, width - 30))) {
            context.drawCenteredTextWithShadow(textRenderer, line, width / 2, y, HudRenderer.VALUE); y += 13;
        }
        var current = tracker.resetPreview;
        boolean same = expected != null && current != null && expected.account().equals(current.account())
            && expected.periodId().equals(current.periodId()) && expected.generation() == current.generation();
        String balance = same ? Money.format(current.balance(), tracker.config.compactNumbers, false) : "Not detected";
        context.drawCenteredTextWithShadow(textRenderer, "Current balance: " + balance, width / 2, y + 12, HudRenderer.VALUE);
        context.drawCenteredTextWithShadow(textRenderer, "Your history will not be deleted.", width / 2, y + 35, HudRenderer.LABEL);
        if (!error.isEmpty()) context.drawCenteredTextWithShadow(textRenderer, error, width / 2, height - 45, HudRenderer.NEGATIVE);
    }
    @Override public void close() { if (pending == null) client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
}
