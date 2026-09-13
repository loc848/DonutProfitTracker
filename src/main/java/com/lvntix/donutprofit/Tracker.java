package com.lvntix.donutprofit;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

/** Scoreboard inputs are copied on the client thread; JSON and aggregation run on one worker. */
public final class Tracker {
    private final Path directory;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "Donut scoreboard storage"); thread.setDaemon(true); return thread;
    });
    public volatile Config config = new Config();
    public volatile View view = new View(List.of("DONUT PROFIT", "Balance  Not detected", "Spent  $0", "Revenue  $0", "Net Today  +$0"), List.of(), List.of(), "Loading");
    public volatile boolean initialized;
    private Ledger ledger = new Ledger();
    private UUID account;
    private Path ledgerPath;
    private long generation = Long.MIN_VALUE, lastFlush;
    private boolean dirty, detected;
    private String status = "Paused", diskStatus = "";
    public record View(List<String> hud, List<String> stats, List<String> daily, String status) { }

    public Tracker(Path directory) {
        this.directory = directory;
        worker.execute(() -> {
            config = JsonStore.load(directory.resolve("config.json"), Config.class, Config::new);
            // Rewriting supported settings also removes the obsolete credential property.
            diskStatus = JsonStore.save(directory.resolve("config.json"), config) ? "" : "Settings save failed";
            initialized = true;
            refresh();
        });
    }
    public static boolean isDonut(String address) {
        if (address == null) return false;
        String host = address.toLowerCase(Locale.ROOT).trim().split(":", 2)[0];
        while (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        return host.equals("donutsmp.net") || host.endsWith(".donutsmp.net");
    }
    public void sample(UUID uuid, BigDecimal balance, boolean onDonut, long connectionGeneration, Instant at) {
        if (worker.isShutdown()) return;
        worker.execute(() -> {
            try {
                if (uuid != null && !uuid.equals(account)) {
                    flush(); account = uuid;
                    ledgerPath = directory.resolve("scoreboard-balances-" + uuid + ".json");
                    ledger = JsonStore.load(ledgerPath, Ledger.class, Ledger::new);
                    dirty = false; generation = Long.MIN_VALUE;
                }
                if (generation != connectionGeneration) { ledger.breakContinuity(); generation = connectionGeneration; }
                boolean rolled = ledger.advance(at, config.resetTime(), ZoneId.systemDefault());
                dirty |= rolled;
                detected = onDonut && uuid != null && balance != null && balance.signum() >= 0 && at.toEpochMilli() >= ledger.lastObserved;
                boolean changed = false;
                if (detected) {
                    changed = ledger.observe(balance, at, config.resetTime(), ZoneId.systemDefault());
                    dirty = true; status = "Scoreboard";
                } else {
                    ledger.breakContinuity(); status = onDonut ? "Not detected" : "Paused";
                }
                if (changed || rolled || System.currentTimeMillis() - lastFlush >= 10000) flush();
                refresh();
            } catch (RuntimeException ignored) {
                detected = false; ledger.breakContinuity(); status = "Not detected"; refresh();
            }
        });
    }
    public void saveConfig(Config input) {
        Config next = input.copy(); next.normalize();
        worker.execute(() -> {
            boolean resetChanged = !config.resetTime().equals(next.resetTime());
            config = next;
            diskStatus = JsonStore.save(directory.resolve("config.json"), config) ? "" : "Settings save failed";
            if (resetChanged) {
                dirty |= ledger.advance(Instant.now(), config.resetTime(), ZoneId.systemDefault());
                ledger.breakContinuity(); flush();
            }
            refresh();
        });
    }
    private void flush() {
        if (!dirty || ledgerPath == null) return;
        if (JsonStore.save(ledgerPath, ledger)) { dirty = false; diskStatus = ""; }
        else diskStatus = "Data save failed";
        lastFlush = System.currentTimeMillis();
    }
    /** Shutdown only: give queued local writes a bounded chance to complete. */
    public void close() {
        if (worker.isShutdown()) return;
        worker.execute(this::flush); worker.shutdown();
        try { worker.awaitTermination(2, TimeUnit.SECONDS); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
    }
    private String money(BigDecimal value) { return Money.format(value, config.compactNumbers, false); }
    private String net(BigDecimal value) { return Money.format(value, config.compactNumbers, true); }
    private void refresh() {
        Ledger.Day day = ledger.today;
        String balance = detected && ledger.latestBalance != null ? money(ledger.latestBalance) : "Not detected";
        BigDecimal spent = day == null ? BigDecimal.ZERO : day.spent;
        BigDecimal revenue = day == null ? BigDecimal.ZERO : day.revenue;
        BigDecimal net = revenue.subtract(spent);
        var hud = new ArrayList<>(List.of("DONUT PROFIT", "Balance  " + balance, "Spent  " + money(spent), "Revenue  " + money(revenue), "Net Today  " + net(net)));
        if (!diskStatus.isEmpty()) hud.add(diskStatus);
        var stats = new ArrayList<String>();
        stats.add("TODAY" + (day == null ? "" : "  " + day.date));
        stats.add("Balance: " + balance);
        stats.add("Spent: " + money(spent));
        stats.add("Revenue: " + money(revenue));
        stats.add("Net Today: " + net(net));
        stats.add(day == null ? "Waiting for the first balance of this tracking day." : "Starting balance: " + money(day.startingBalance));
        stats.add("Daily reset: " + config.resetTime() + " (system local time)");
        stats.add("Observed balance changes; not guaranteed profit.");
        var daily = new ArrayList<String>();
        for (int i = ledger.history.size() - 1; i >= 0; i--) {
            Ledger.Day d = ledger.history.get(i);
            daily.add(d.date + "  (reset " + LocalTime.of(d.resetHour, d.resetMinute) + ")");
            daily.add("Spent: " + money(d.spent));
            daily.add("Revenue: " + money(d.revenue));
            daily.add("Net: " + net(d.net));
            daily.add(d.closedReason);
        }
        view = new View(List.copyOf(hud), List.copyOf(stats), List.copyOf(daily), diskStatus.isEmpty() ? status : diskStatus);
    }
}
