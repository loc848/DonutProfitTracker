package com.lvntix.donutprofit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class ReconnectAccountingTest {
    @TempDir Path directory;
    private static final UUID ACCOUNT = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final Instant NOON = LocalDate.of(2026, 9, 13).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant();
    private static BigDecimal amount(String value) { return new BigDecimal(value); }
    private static void equal(String expected, BigDecimal actual) { assertEquals(0, amount(expected).compareTo(actual)); }
    private Path ledgerFile() { return directory.resolve("scoreboard-balances-" + ACCOUNT + ".json"); }
    private Ledger stored() { return JsonStore.load(ledgerFile(), Ledger.class, Ledger::new); }
    private static void reconciles(Ledger.Day day) {
        assertEquals(0, day.startingBalance.add(day.revenue).subtract(day.spent).compareTo(day.currentBalance));
        assertEquals(0, day.revenue.subtract(day.spent).compareTo(day.net));
    }
    private void runObservation(String balance, Instant at, long generation) {
        Tracker tracker = new Tracker(directory);
        try { tracker.sample(ACCOUNT, amount(balance), true, generation, at); }
        finally { tracker.close(); }
    }

    @ParameterizedTest
    @CsvSource({"1000000000,97000000,0", "800000000,0,103000000", "903000000,0,0"})
    void sameDayDisconnectCountsPositiveNegativeOrUnchanged(String next, String revenue, String spent) {
        Tracker tracker = new Tracker(directory);
        try {
            tracker.sample(ACCOUNT, amount("903000000"), true, 1, NOON);
            tracker.sample(ACCOUNT, null, false, 2, NOON.plusSeconds(1));
            tracker.sample(ACCOUNT, null, true, 3, NOON.plusSeconds(3599));
            tracker.sample(ACCOUNT, amount(next), true, 3, NOON.plusSeconds(3600));
        } finally { tracker.close(); }
        Ledger ledger = stored();
        equal(revenue, ledger.today.revenue); equal(spent, ledger.today.spent);
        equal(next, ledger.latestBalance); reconciles(ledger.today);
    }
    @Test void missingPersistedBalanceIsBaseline() {
        runObservation("903000000", NOON, 1);
        Ledger ledger = stored();
        equal("903000000", ledger.today.startingBalance);
        equal("0", ledger.today.revenue); equal("0", ledger.today.spent);
        assertEquals("BASELINE", ledger.snapshots.getFirst().kind); reconciles(ledger.today);
    }
    @Test void restartRestoresPersistedPreviousBalance() {
        runObservation("903000000", NOON, 1);
        equal("903000000", stored().today.currentBalance);
        runObservation("1000000000", NOON.plusSeconds(3600), 1);
        equal("97000000", stored().today.revenue); reconciles(stored().today);
    }
    @Test void repeatedReconnectAndRestartCannotDoubleCount() {
        runObservation("903000000", NOON, 1);
        runObservation("1000000000", NOON.plusSeconds(60), 2);
        runObservation("1000000000", NOON.plusSeconds(120), 3);
        runObservation("1000000000", NOON.plusSeconds(180), 1);
        Ledger ledger = stored(); equal("97000000", ledger.today.revenue);
        assertEquals(2, ledger.snapshots.size()); reconciles(ledger.today);
        runObservation("1001000000", NOON.plusSeconds(240), 1);
        equal("98000000", stored().today.revenue);
    }
    @Test void offlineCustomDailyResetCreatesNewBaselineAndPreservesHistory() {
        Config config = new Config(); config.resetHour = 5; config.resetMinute = 30;
        assertTrue(JsonStore.save(directory.resolve("config.json"), config));
        Instant before = LocalDate.of(2026, 9, 13).atTime(5, 29).atZone(ZoneId.systemDefault()).toInstant();
        runObservation("800000000", before, 1);
        runObservation("903000000", before.plusSeconds(1), 1);
        runObservation("1000000000", before.plusSeconds(120), 1);
        Ledger ledger = stored();
        assertEquals(1, ledger.history.size()); equal("103000000", ledger.history.getFirst().revenue);
        equal("1000000000", ledger.today.startingBalance);
        equal("0", ledger.today.revenue); equal("0", ledger.today.spent); reconciles(ledger.today);
        runObservation("1010000000", before.plusSeconds(121), 1);
        equal("10000000", stored().today.revenue);
    }
    @Test void fullReconciliationAcrossRestarts() {
        runObservation("69100000", NOON, 1);
        runObservation("1316400000", NOON.plusSeconds(60), 1);
        runObservation("903000000", NOON.plusSeconds(120), 1);
        Ledger.Day day = stored().today;
        equal("69100000", day.startingBalance); equal("1247300000", day.revenue);
        equal("413400000", day.spent); equal("903000000", day.currentBalance);
        equal("833900000", day.net); reconciles(day);
        runObservation("1000000000", NOON.plusSeconds(3600), 1);
        day = stored().today;
        equal("1344300000", day.revenue); equal("413400000", day.spent);
        equal("930900000", day.net); equal("69100000", day.startingBalance); reconciles(day);
    }
    @Test void olderPersistedSchemaTwoBalanceResumesWithoutNewFields() {
        Ledger ledger = new Ledger();
        ledger.observe(amount("903000000"), NOON, LocalTime.of(7, 0), ZoneId.systemDefault());
        ledger.schemaVersion = 2;
        assertTrue(JsonStore.save(ledgerFile(), ledger));
        ledger = stored(); ledger.breakContinuity();
        ledger.observe(amount("1000000000"), NOON.plusSeconds(3600), LocalTime.of(7, 0), ZoneId.systemDefault());
        equal("97000000", ledger.today.revenue); assertEquals(3, ledger.schemaVersion);
    }
}
