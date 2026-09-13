package com.lvntix.donutprofit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class ScoreboardFlowTest {
    @TempDir Path temp;
    private void until(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + 5_000_000_000L;
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) Thread.sleep(10);
        assertTrue(condition.getAsBoolean());
    }
    @Test void unrelatedServerInputNeverBecomesMoney() throws Exception {
        Tracker t = new Tracker(temp); try {
            t.sample(UUID.randomUUID(), new BigDecimal("900000000"), false, 1, Instant.now());
            until(() -> t.view.status().equals("Paused"));
            assertTrue(t.view.hud().contains("Balance  Not detected")); assertTrue(t.view.hud().contains("Revenue  $0"));
        } finally { t.close(); }
    }
    @Test void scoreboardToDiskFlowAndMissingObservation() throws Exception {
        UUID id = UUID.randomUUID(); Tracker t = new Tracker(temp); Instant at = Instant.now();
        try {
            t.sample(id, Money.parse("$500M").orElseThrow(), true, 1, at);
            t.sample(id, Money.parse("$600M").orElseThrow(), true, 1, at.plusMillis(100));
            until(() -> t.view.hud().contains("Revenue  $100M"));
            t.sample(id, null, true, 1, at.plusMillis(200));
            until(() -> t.view.hud().contains("Balance  Not detected"));
            t.sample(id, Money.parse("$100M").orElseThrow(), true, 1, at.plusMillis(300));
            until(() -> t.view.hud().contains("Balance  $100M"));
            assertTrue(t.view.hud().contains("Spent  $500M"));
        } finally { t.close(); }
        Ledger stored = JsonStore.load(temp.resolve("scoreboard-balances-" + id + ".json"), Ledger.class, Ledger::new);
        assertEquals(0, stored.today.revenue.compareTo(new BigDecimal("100000000")));
    }
    @Test void networkGenerationCountsDeltaWithoutResettingTotals() throws Exception {
        Tracker t = new Tracker(temp); UUID id = UUID.randomUUID(); Instant at = Instant.now();
        try {
            t.sample(id, new BigDecimal("500"), true, 1, at); t.sample(id, new BigDecimal("600"), true, 1, at.plusMillis(100));
            t.sample(id, new BigDecimal("900"), true, 2, at.plusMillis(200));
            until(() -> t.view.hud().contains("Balance  $900"));
            assertTrue(t.view.hud().contains("Revenue  $400"));
        } finally { t.close(); }
    }
    @Test void accountSwitchSeparatesFiles() throws Exception {
        Tracker t = new Tracker(temp); UUID one = UUID.randomUUID(), two = UUID.randomUUID(); Instant at = Instant.now();
        try {
            t.sample(one, new BigDecimal("500"), true, 1, at); t.sample(one, new BigDecimal("600"), true, 1, at.plusMillis(100));
            t.sample(two, new BigDecimal("900"), true, 2, at.plusMillis(200));
            until(() -> t.view.hud().contains("Balance  $900")); assertTrue(t.view.hud().contains("Revenue  $0"));
        } finally { t.close(); }
        assertTrue(Files.exists(temp.resolve("scoreboard-balances-" + one + ".json")));
        assertTrue(Files.exists(temp.resolve("scoreboard-balances-" + two + ".json")));
    }
}
