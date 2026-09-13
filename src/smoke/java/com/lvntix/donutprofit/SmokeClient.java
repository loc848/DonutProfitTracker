package com.lvntix.donutprofit;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.scoreboard.*;
import net.minecraft.scoreboard.number.FixedNumberFormat;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.math.BigDecimal;

/** Isolated development fixture. Not included in release classes or resources. */
public final class SmokeClient implements ClientModInitializer {
    private int ticks;
    private Tracker tracker;
    private Path fixtureDirectory;
    private int editorSavedX, editorSavedY;
    private int historyBeforeReset;
    private LocalTime resetBeforeManual;
    private final HudRenderer visualRenderer = new HudRenderer();
    private boolean originalHudEnabled;
    private com.terraformersmc.modmenu.gui.ModsScreen modsScreen;
    private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    @Override public void onInitializeClient() {
        if (Boolean.getBoolean("donutprofit.editorRestartSmoke")) { verifyEditorRestart(); return; }
        originalHudEnabled = JsonStore.load(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("donut-profit-tracker/config.json"), Config.class, Config::new).hudEnabled;
        validateScoreboards();
        prepareReconnectRestart();
        try {
            Path directory = Files.createTempDirectory(Path.of("."), "scoreboard-smoke-");
            fixtureDirectory = directory;
            Ledger ledger = new Ledger(); Instant now = Instant.now();
            LocalTime reset = LocalTime.of(7, 0); ZoneId zone = ZoneId.systemDefault();
            Instant prior = Ledger.boundary(now, reset, zone).start().minusSeconds(10);
            ledger.observe(new BigDecimal("500000000"), prior, reset, zone);
            ledger.observe(new BigDecimal("600000000"), prior.plusSeconds(1), reset, zone);
            String[] values = {"$500M", "$850M", "$720M", "$714.5M", "$1.3645B"};
            for (int i = 0; i < values.length; i++) {
                Scoreboard board = board("Balance: " + values[i]);
                ledger.observe(ScoreboardReader.read(board, "SmokePlayer").balance(), now.minusSeconds(5 - i), reset, zone);
            }
            expect(ledger.today.revenue, "1000000000"); expect(ledger.today.spent, "135500000"); expect(ledger.today.net, "864500000");
            JsonStore.save(directory.resolve("scoreboard-balances-" + ID + ".json"), ledger);
            tracker = new Tracker(directory);
            tracker.sample(ID, new BigDecimal("1364500000"), true, 1, now);
        } catch (Exception e) { throw new IllegalStateException("Could not create offline fixture", e); }
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.getOverlay() != null || !tracker.initialized) return;
            ticks++;
            if (ticks == 5) net.minecraft.client.option.KeyBinding.onKeyPressed(net.minecraft.client.util.InputUtil.Type.KEYSYM.createFromCode(298));
            if (ticks == 7 && !(client.currentScreen instanceof StatisticsScreen)) throw new IllegalStateException("F9 did not open statistics");
            if (ticks == 8) net.minecraft.client.option.KeyBinding.onKeyPressed(net.minecraft.client.util.InputUtil.Type.KEYSYM.createFromCode(297));
            if (ticks == 23) {
                boolean saved = JsonStore.load(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("donut-profit-tracker/config.json"), Config.class, Config::new).hudEnabled;
                if (saved == originalHudEnabled) throw new IllegalStateException("F8 did not toggle HUD");
                net.minecraft.client.option.KeyBinding.onKeyPressed(net.minecraft.client.util.InputUtil.Type.KEYSYM.createFromCode(297));
            }
            if (ticks == 30) client.setScreen(new Screen(Text.literal("Offline scoreboard HUD smoke")) {
                @Override public void render(DrawContext context, int x, int y, float delta) {
                    super.render(context, x, y, delta); DonutProfitClient.renderHud(context, tracker);
                }
            });
            if (ticks == 50) screenshot(client, "scoreboard-hud.png");
            if (ticks == 60) client.setScreen(new StatisticsScreen(tracker, null));
            if (ticks == 80) screenshot(client, "scoreboard-today.png");
            if (ticks == 90) press(client.currentScreen, "History");
            if (ticks == 110) screenshot(client, "scoreboard-history.png");
            if (ticks == 120) client.setScreen(new ConfigScreen(tracker, null));
            if (ticks == 140) screenshot(client, "scoreboard-reset.png");
            if (ticks == 145) {
                var fields = client.currentScreen.children().stream().filter(e -> e instanceof TextFieldWidget).map(e -> (TextFieldWidget)e).toList();
                fields.get(0).setText("05"); fields.get(1).setText("30");
            }
            if (ticks == 150) press(client.currentScreen, "Layout");
            if (ticks == 170) screenshot(client, "scoreboard-layout.png");
            if (ticks == 180) press(client.currentScreen, "Display");
            if (ticks == 200) screenshot(client, "scoreboard-display.png");
            if (ticks == 205) press(client.currentScreen, "Save");
            if (ticks == 220) {
                if (!tracker.config.resetTime().equals(LocalTime.of(5,30))) throw new IllegalStateException("Reset setting not saved");
                client.setScreen(new StatisticsScreen(tracker, null)); press(client.currentScreen, "History");
            }
            if (ticks == 240) screenshot(client, "scoreboard-history-after-reset-change.png");
            if (ticks == 245) tracker.sample(ID, null, true, 1, Instant.now());
            if (ticks == 250) client.setScreen(new Screen(Text.literal("Missing scoreboard smoke")) {
                @Override public void render(DrawContext context, int x, int y, float delta) {
                    super.render(context, x, y, delta); DonutProfitClient.renderHud(context, tracker);
                }
            });
            if (ticks == 265) screenshot(client, "scoreboard-not-detected.png");
            if (ticks >= 280 && ticks < 640) {
                int stage = (ticks - 280) / 20, frame = (ticks - 280) % 20;
                int[][] sizes = {{1920,1080},{2560,1440},{1280,720}};
                int[] size = sizes[stage / 6]; int mode = stage % 6;
                String[] names = {"positive","negative","not-detected","compact","position-scale","zero"};
                if (frame == 0) {
                    client.getWindow().setWindowedSize(size[0], size[1]);
                    client.setScreen(new Screen(Text.literal("HUD V1.2 visual test")) {
                        final Config visual = new Config();
                        @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
                            super.render(context, mouseX, mouseY, delta);
                            visual.hudX = mode == 4 ? 80 : 12; visual.hudY = mode == 4 ? 60 : 12;
                            visual.hudScale = mode == 4 ? 1.5f : 1f; visual.compactHud = mode == 3;
                            var rows = List.of("DONUT PROFIT", "Balance  " + (mode == 2 ? "Not detected" : "$50.2M"), "Spent  $3.5M", "Revenue  $9.1M", "Net Today  " + (mode == 1 ? "-$5.6M" : mode == 5 ? "+$0" : "+$5.6M"), "Technical error must not render");
                            visualRenderer.render(context, visual, rows);
                        }
                    });
                }
                if (frame == 15) {
                    if (client.getWindow().getFramebufferWidth() != size[0] || client.getWindow().getFramebufferHeight() != size[1]) throw new IllegalStateException("Incorrect test framebuffer resolution");
                    screenshot(client, "hud-v12-" + size[0] + "x" + size[1] + "-" + names[mode] + ".png");
                }
            }
            if (ticks == 640) {
                modsScreen = new com.terraformersmc.modmenu.gui.ModsScreen(null);
                client.setScreen(modsScreen);
                var list = modsScreen.children().stream()
                    .filter(com.terraformersmc.modmenu.gui.widget.ModListWidget.class::isInstance)
                    .map(com.terraformersmc.modmenu.gui.widget.ModListWidget.class::cast).findFirst().orElseThrow();
                var entry = list.children().stream().filter(e -> e.getMod().getId().equals("donut_profit_tracker")).findFirst().orElseThrow();
                list.setSelected(entry);
                list.ensureVisible(entry);
            }
            if (ticks == 645) screenshot(client, "modmenu-configure.png");
            if (ticks == 646) {
                try {
                    var field = modsScreen.getClass().getDeclaredField("configureButton");
                    field.setAccessible(true);
                    var button = (ButtonWidget) field.get(modsScreen);
                    if (button == null || !button.active || !button.visible) throw new IllegalStateException("Mod Menu Configure unavailable");
                    button.onPress(new net.minecraft.client.input.KeyInput(257, 0, 0));
                    if (!(client.currentScreen instanceof ConfigScreen)) throw new IllegalStateException("Configure did not open existing settings");
                } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
            }
            if (ticks == 648) {
                screenshot(client, "modmenu-settings.png");
                press(client.currentScreen, "Cancel");
                if (client.currentScreen != modsScreen) throw new IllegalStateException("Cancel did not return to Mod Menu");
                System.out.println("DONUT_MODMENU_PASS: visible enabled Configure opens existing ConfigScreen; Cancel returns to Mods");
            }
            if (ticks >= 650 && ticks < 750) {
                int stage = (ticks - 650) / 20;
                float requestedScale = new float[]{1f, .9f, .8f, .7f, .6f}[stage];
                if ((ticks - 650) % 20 == 0) {
                    client.setScreen(new Screen(Text.literal("Uniform HUD scale regression")) {
                        final Config visual = new Config();
                        final List<String> rows = List.of("DONUT PROFIT", "Balance  $50.2M", "Spent  $3.5M", "Revenue  $9.1M", "Net Today  +$5.6M");
                        @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
                            context.fill(0, 0, width, height, 0xFF808080);
                            visual.hudX = 20; visual.hudY = 20; visual.hudScale = requestedScale;
                            visualRenderer.render(context, visual, rows);
                        }
                    });
                }
                if ((ticks - 650) % 20 == 15) screenshot(client, "hud-scale-" + Math.round(requestedScale * 100) + ".png");
            }
            if (ticks == 750) {
                Config hidden = tracker.config.copy(); hidden.hudEnabled = false; hidden.hudScale = .7f;
                tracker.saveConfig(hidden);
            }
            if (ticks == 760) {
                client.setScreen(new ConfigScreen(tracker, null));
                press(client.currentScreen, "Display"); press(client.currentScreen, "EDIT HUD POSITION");
                if (!(client.currentScreen instanceof HudPositionScreen)) throw new IllegalStateException("Editor did not open");
            }
            if (ticks == 762) {
                Config preview = editorPreview(client.currentScreen);
                int beforeX = preview.hudX, beforeY = preview.hudY;
                dragEditor(client.currentScreen, beforeX + 5, beforeY + 5, beforeX + 35, beforeY + 25);
                if (preview.hudX != beforeX + 30 || preview.hudY != beforeY + 20 || preview.hudScale != .7f)
                    throw new IllegalStateException("Editor drag or scale incorrect");
                screenshot(client, "editor-drag-hidden-hud.png");
                press(client.currentScreen, "Cancel");
                if (tracker.config.hudX != beforeX || tracker.config.hudY != beforeY) throw new IllegalStateException("Cancel changed saved position");
            }
            if (ticks == 765) {
                press(client.currentScreen, "EDIT HUD POSITION");
                Config preview = editorPreview(client.currentScreen);
                dragEditor(client.currentScreen, preview.hudX + 5, preview.hudY + 5, 10000, 10000);
                if (preview.hudX < 0 || preview.hudY < 0 || preview.hudX + 164 * .7f > client.currentScreen.width + 1
                    || preview.hudY + 83 * .7f > client.currentScreen.height - 34) throw new IllegalStateException("Editor bounds incorrect");
            }
            if (ticks == 767) {
                screenshot(client, "editor-edge.png");
                Config preview = editorPreview(client.currentScreen);
                dragEditor(client.currentScreen, preview.hudX + 5, preview.hudY + 5, -10000, -10000);
                if (preview.hudX != 0 || preview.hudY != 0) throw new IllegalStateException("Negative editor bounds incorrect");
                press(client.currentScreen, "Reset Position");
                Config defaults = new Config();
                if (preview.hudX != defaults.hudX || preview.hudY != defaults.hudY) throw new IllegalStateException("Reset failed");
                dragEditor(client.currentScreen, preview.hudX + 5, preview.hudY + 5, 65, 45);
                editorSavedX = preview.hudX; editorSavedY = preview.hudY;
                press(client.currentScreen, "Save");
            }
            if (ticks == 780) {
                if (tracker.config.hudX != editorSavedX || tracker.config.hudY != editorSavedY || tracker.config.hudEnabled)
                    throw new IllegalStateException("Editor save failed or changed visibility");
                tracker.close(); tracker = new Tracker(fixtureDirectory);
            }
            if (ticks == 795) {
                if (!tracker.initialized || tracker.config.hudX != editorSavedX || tracker.config.hudY != editorSavedY)
                    throw new IllegalStateException("Position did not survive tracker restart");
                System.out.println("DONUT_EDITOR_PASS: opens, hidden HUD preview, drag, bounds, Cancel, Reset, Save and persisted reload");
                try { Files.write(Path.of("editor-restart-fixture.txt"), List.of(fixtureDirectory.toAbsolutePath().toString(), "" + editorSavedX, "" + editorSavedY)); }
                catch (java.io.IOException e) { throw new IllegalStateException(e); }
            }
            if (ticks == 800) {
                tracker.sample(ID, new BigDecimal("903000000"), true, 1, Instant.now());
            }
            if (ticks == 805) {
                historyBeforeReset = fixtureLedger().history.size(); resetBeforeManual = tracker.config.resetTime();
                client.setScreen(new ConfigScreen(tracker, null)); press(client.currentScreen, "RESET TODAY");
                if (!(client.currentScreen instanceof ResetTodayScreen)) throw new IllegalStateException("Reset confirmation did not open");
            }
            if (ticks == 807) {
                if (fixtureLedger().history.size() != historyBeforeReset) throw new IllegalStateException("Opening dialog reset tracking");
                screenshot(client, "reset-confirmation.png");
            }
            if (ticks == 808) press(client.currentScreen, "Cancel");
            if (ticks == 810) {
                if (!(client.currentScreen instanceof ConfigScreen) || fixtureLedger().history.size() != historyBeforeReset)
                    throw new IllegalStateException("Cancel changed period");
                press(client.currentScreen, "RESET TODAY");
            }
            if (ticks == 812) press(client.currentScreen, "Reset");
            if (ticks == 818) {
                Ledger saved = fixtureLedger();
                if (!(client.currentScreen instanceof ConfigScreen) || saved.history.size() != historyBeforeReset + 1)
                    throw new IllegalStateException("Confirmed reset did not archive period");
                expect(saved.today.startingBalance, "903000000"); expect(saved.today.net, "0");
                if (!saved.history.getLast().periodType.equals("Manual Reset") || !saved.today.periodType.equals("Manual Reset")
                    || !tracker.config.resetTime().equals(resetBeforeManual)) throw new IllegalStateException("Manual period metadata/reset schedule incorrect");
                client.setScreen(new StatisticsScreen(tracker, null)); press(client.currentScreen, "History");
            }
            if (ticks == 821) screenshot(client, "manual-period-history.png");
            if (ticks == 825) tracker.sample(ID, null, true, 1, Instant.now());
            if (ticks == 830) {
                client.setScreen(new ConfigScreen(tracker, null)); press(client.currentScreen, "RESET TODAY");
                for (var child : client.currentScreen.children()) if (child instanceof ButtonWidget button
                    && button.getMessage().getString().equals("Reset") && button.active) throw new IllegalStateException("Missing balance reset enabled");
            }
            if (ticks == 832) screenshot(client, "manual-reset-unavailable.png");
            if (ticks == 835) {
                if (fixtureLedger().history.size() != historyBeforeReset + 1) throw new IllegalStateException("Unavailable reset changed history");
                System.out.println("DONUT_MANUAL_PERIOD_UI_PASS: confirmation, Cancel, Reset, exact period history, missing balance blocked");
            }
            if (ticks == 840) {
                tracker.close(); System.out.println("DONUT_SCOREBOARD_SMOKE_PASS: scoreboard decoding, F9, HUD, history, reset settings and missing state");
                System.out.println("DONUT_HUD_V12_PASS: F8 and 18 state/resolution captures at 1080p, 1440p, 720p");
                client.scheduleStop();
            }
        });
    }
    private Ledger fixtureLedger() {
        return JsonStore.load(fixtureDirectory.resolve("scoreboard-balances-" + ID + ".json"), Ledger.class, Ledger::new);
    }
    private static Config editorPreview(Screen screen) {
        try {
            var field = HudPositionScreen.class.getDeclaredField("preview"); field.setAccessible(true);
            return (Config)field.get(screen);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private void verifyEditorRestart() {
        try {
            var lines = Files.readAllLines(Path.of("editor-restart-fixture.txt"));
            tracker = new Tracker(Path.of(lines.get(0)));
            int expectedX = Integer.parseInt(lines.get(1)), expectedY = Integer.parseInt(lines.get(2));
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                if (!tracker.initialized || client.getOverlay() != null) return;
                if (++ticks == 10) {
                    if (tracker.config.hudX != expectedX || tracker.config.hudY != expectedY)
                        throw new IllegalStateException("Editor position lost across Minecraft process restart");
                    System.out.println("DONUT_EDITOR_PROCESS_RESTART_PASS");
                    verifyReconnectRestart();
                    Ledger manual = JsonStore.load(Path.of(lines.get(0)).resolve("scoreboard-balances-" + ID + ".json"), Ledger.class, Ledger::new);
                    String periodId = manual.today.periodId; long started = manual.today.periodStart;
                    if (!"Manual Reset".equals(manual.today.periodType)) throw new IllegalStateException("Manual period lost on restart");
                    manual.observe(ScoreboardReader.read(board("Balance: $1.000B"), "SmokePlayer").balance(),
                        Instant.ofEpochMilli(manual.lastObserved).plusSeconds(1), LocalTime.of(manual.today.resetHour, manual.today.resetMinute), ZoneId.systemDefault());
                    expect(manual.today.revenue, "97000000");
                    if (!manual.today.periodId.equals(periodId) || manual.today.periodStart != started) throw new IllegalStateException("Manual period restarted unexpectedly");
                    System.out.println("DONUT_MANUAL_PERIOD_PROCESS_RESTART_PASS");
                    tracker.close(); client.scheduleStop();
                }
            });
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }
    private void prepareReconnectRestart() {
        Ledger ledger = new Ledger();
        Instant at = LocalDate.now().atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant();
        BigDecimal previous = ScoreboardReader.read(board("Balance: $903M"), "SmokePlayer").balance();
        ledger.observe(previous, at, LocalTime.of(7, 0), ZoneId.systemDefault());
        if (!JsonStore.save(Path.of("reconnect-restart-ledger.json").toAbsolutePath(), ledger)) throw new IllegalStateException("Cannot save restart fixture");
    }
    private void verifyReconnectRestart() {
        Path file = Path.of("reconnect-restart-ledger.json").toAbsolutePath();
        Ledger ledger = JsonStore.load(file, Ledger.class, Ledger::new);
        expect(ledger.today.currentBalance, "903000000");
        Instant at = Instant.ofEpochMilli(ledger.lastObserved).plusSeconds(3600);
        BigDecimal current = ScoreboardReader.read(board("Balance: $1.000B"), "SmokePlayer").balance();
        ledger.observe(current, at, LocalTime.of(7, 0), ZoneId.systemDefault());
        expect(ledger.today.revenue, "97000000"); expect(ledger.today.net, "97000000");
        if (!JsonStore.save(file, ledger)) throw new IllegalStateException("Cannot save reconnect delta");
        ledger = JsonStore.load(file, Ledger.class, Ledger::new);
        ledger.observe(current, at.plusSeconds(1), LocalTime.of(7, 0), ZoneId.systemDefault());
        expect(ledger.today.revenue, "97000000");
        expect(ledger.today.startingBalance.add(ledger.today.revenue).subtract(ledger.today.spent), "1000000000");
        System.out.println("DONUT_RECONNECT_PROCESS_RESTART_PASS: saved scoreboard balance, +97M and duplicate protection");
    }
    private static void dragEditor(Screen screen, double x, double y, double endX, double endY) {
        var input = new net.minecraft.client.input.MouseInput(0, 0);
        if (!screen.mouseClicked(new net.minecraft.client.gui.Click(x, y, input), false)) throw new IllegalStateException("HUD did not accept left click");
        if (!screen.mouseDragged(new net.minecraft.client.gui.Click(endX, endY, input), endX-x, endY-y)) throw new IllegalStateException("HUD did not accept drag");
        screen.mouseReleased(new net.minecraft.client.gui.Click(endX, endY, input));
    }
    private static Scoreboard board(String line) {
        Scoreboard board = new Scoreboard();
        ScoreboardObjective objective = board.addObjective("test", ScoreboardCriterion.DUMMY, Text.literal("DonutSMP"), ScoreboardCriterion.RenderType.INTEGER, false, null);
        board.setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, objective);
        board.getOrCreateScore(ScoreHolder.fromName("row"), objective).setDisplayText(Text.literal(line));
        return board;
    }
    private static void expect(BigDecimal actual, String expected) {
        if (actual == null || actual.compareTo(new BigDecimal(expected)) != 0) throw new IllegalStateException("Scoreboard fixture failed: " + expected);
    }
    private static void validateScoreboards() {
        Scoreboard liveShape = new Scoreboard();
        var liveObjective = liveShape.addObjective("live-shape", ScoreboardCriterion.DUMMY, Text.literal("DonutSMP"), ScoreboardCriterion.RenderType.INTEGER, false, null);
        liveShape.setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, liveObjective);
        String[] prefixes = {"lvntix", "§f$ 44.6M", "★ 1.7K", "🗡 64", "☠ 44", "⌚ 15d 11h"};
        for (int i = 0; i < prefixes.length; i++) {
            String owner = "§" + (char)(0x80 + i);
            Team liveTeam = liveShape.addTeam("live-row-" + i);
            liveTeam.setPrefix(Text.literal(prefixes[i]));
            liveShape.addScoreHolderToTeam(owner, liveTeam);
            liveShape.getOrCreateScore(ScoreHolder.fromName(owner), liveObjective).setScore(15-i);
        }
        expect(ScoreboardReader.read(liveShape, "lvntix").balance(), "44600000");
        System.out.println("DONUT_LIVE_PREFIX_SHAPE_44_6M_PASS");
        Scoreboard split = board("unused");
        var splitObjective = split.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        var splitScore = split.getOrCreateScore(ScoreHolder.fromName("row"), splitObjective);
        splitScore.setDisplayText(Text.empty().append(Text.literal("60").formatted(Formatting.GREEN)).append(Text.literal(".8")));
        Team splitTeam = split.addTeam("component-balance");
        splitTeam.setPrefix(Text.empty().append(Text.literal("\uE001 ")).append(Text.literal("$ ")));
        splitTeam.setSuffix(Text.literal("M")); split.addScoreHolderToTeam("row", splitTeam);
        expect(ScoreboardReader.read(split, "lvntix").balance(), "60800000");
        split.removeTeam(splitTeam); splitScore.setDisplayText(Text.literal("\uE001"));
        splitScore.setNumberFormat(new FixedNumberFormat(Text.empty().append("$ ").append(Text.literal("60.8")).append("M")));
        expect(ScoreboardReader.read(split, "lvntix").balance(), "60800000");
        splitScore.setDisplayText(Text.literal("$ ")); splitScore.setNumberFormat(new FixedNumberFormat(Text.literal("60.8M")));
        expect(ScoreboardReader.read(split, "lvntix").balance(), "60800000");
        System.out.println("DONUT_60_8M_COMPONENT_REGRESSIONS_PASS");
        Scoreboard board = board("371");
        ScoreboardObjective objective = board.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        Team team = board.addTeam("balance-line"); team.setPrefix(Text.literal("Balance: $")); team.setSuffix(Text.literal("M"));
        board.addScoreHolderToTeam("row", team);
        expect(ScoreboardReader.read(board, "SmokePlayer").balance(), "371000000");
        board.removeTeam(team);
        var score = board.getOrCreateScore(ScoreHolder.fromName("row"), objective);
        score.setDisplayText(Text.literal("Balance")); score.setNumberFormat(new FixedNumberFormat(Text.literal("$41.9M")));
        expect(ScoreboardReader.read(board, "SmokePlayer").balance(), "41900000");
        ScoreboardObjective teamObjective = board.addObjective("team", ScoreboardCriterion.DUMMY, Text.literal("Sidebar"), ScoreboardCriterion.RenderType.INTEGER, false, null);
        Team player = board.addTeam("red"); player.setColor(Formatting.RED); board.addScoreHolderToTeam("SmokePlayer", player);
        board.setObjectiveSlot(ScoreboardDisplaySlot.TEAM_RED, teamObjective);
        board.getOrCreateScore(ScoreHolder.fromName("$350K"), teamObjective).setScore(10);
        expect(ScoreboardReader.read(board, "SmokePlayer").balance(), "350000");
        board.getOrCreateScore(ScoreHolder.fromName("#hidden"), teamObjective).setDisplayText(Text.literal("$900M"));
        expect(ScoreboardReader.read(board, "SmokePlayer").balance(), "350000");
        Scoreboard onlyOrder = board("Kills"); onlyOrder.getOrCreateScore(ScoreHolder.fromName("row"), onlyOrder.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR)).setScore(900000);
        if (ScoreboardReader.read(onlyOrder, "SmokePlayer").balance() != null) throw new IllegalStateException("Numeric row order counted as money");
        if (ScoreboardReader.read(new Scoreboard(), "SmokePlayer").balance() != null) throw new IllegalStateException("Absent sidebar counted as money");
        System.out.println("DONUT_SCOREBOARD_OBJECT_TESTS_PASS");
    }
    private void press(Screen screen, String name) {
        for (var child : List.copyOf(screen.children())) if (child instanceof ButtonWidget button && button.getMessage().getString().equals(name)) {
            button.onPress(new net.minecraft.client.input.KeyInput(257, 0, 0)); return;
        }
        throw new IllegalStateException("Missing test button: " + name);
    }
    private void screenshot(net.minecraft.client.MinecraftClient client, String name) {
        ScreenshotRecorder.saveScreenshot(client.runDirectory, name, client.getFramebuffer(), 1, text -> { });
    }
}
