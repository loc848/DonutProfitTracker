package com.lvntix.donutprofit;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class DonutProfitClient implements ClientModInitializer {
    private static Tracker tracker;
    static ConfigScreen createConfigScreen(net.minecraft.client.gui.screen.Screen parent) {
        return new ConfigScreen(tracker, parent);
    }
    private Object lastConnection, lastWorld, lastObjective;
    private long generation, nextRead;
    @Override public void onInitializeClient() {
        tracker = new Tracker(FabricLoader.getInstance().getConfigDir().resolve("donut-profit-tracker"));
        var category = KeyBinding.Category.create(Identifier.of("donut_profit_tracker", "main"));
        var hud = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.donut_profit_tracker.hud", GLFW.GLFW_KEY_F8, category));
        var stats = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.donut_profit_tracker.stats", GLFW.GLFW_KEY_F9, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            var server = client.getCurrentServerEntry();
            boolean connected = client.player != null && client.getNetworkHandler() != null;
            boolean onDonut = connected && !client.isInSingleplayer() && server != null && Tracker.isDonut(server.address);
            if (lastConnection != client.getNetworkHandler() || lastWorld != client.world) {
                lastConnection = client.getNetworkHandler(); lastWorld = client.world;
                generation++; nextRead = 0; lastObjective = null;
            }
            long now = System.nanoTime();
            if (tracker.initialized && now >= nextRead) {
                nextRead = now + 1_000_000_000L;
                var reading = onDonut ? ScoreboardReader.read(client.world.getScoreboard(), client.player.getName().getString()) : new ScoreboardReader.Reading(null, null);
                if (lastObjective != reading.objective()) { generation++; lastObjective = reading.objective(); }
                tracker.sample(connected ? client.player.getUuid() : client.getSession().getUuidOrNull(), reading.balance(), onDonut, generation, java.time.Instant.now());
            }
            while (hud.wasPressed()) if (tracker.initialized) {
                Config next = tracker.config.copy();
                next.hudEnabled = !next.hudEnabled; tracker.saveConfig(next);
            }
            while (stats.wasPressed()) if (tracker.initialized) client.setScreen(new StatisticsScreen(tracker, client.currentScreen));
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.of("donut_profit_tracker", "hud"), (context, ticks) -> renderHud(context, tracker));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> tracker.close());
    }
    private static final HudRenderer HUD_RENDERER = new HudRenderer();
    static void renderHud(DrawContext context, Tracker tracker) {
        if (MinecraftClient.getInstance().currentScreen instanceof HudPositionScreen) return;
        HUD_RENDERER.render(context, tracker);
    }
}
