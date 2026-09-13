package com.lvntix.donutprofit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import static org.junit.jupiter.api.Assertions.*;

class ManualPeriodTest {
    @TempDir Path directory;
    private static final ZoneId ZONE = ZoneId.systemDefault();
    private static final LocalTime RESET = LocalTime.of(7, 0);
    private static final Instant START = LocalDate.of(2026, 9, 13).atTime(10, 0).atZone(ZONE).toInstant();
    private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static BigDecimal m(String value) { return new BigDecimal(value); }
    private static void eq(String expected, BigDecimal actual) { assertEquals(0, m(expected).compareTo(actual)); }
    private static void until(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) Thread.sleep(10);
        assertTrue(condition.getAsBoolean());
    }
    private Ledger earned() {
        Ledger ledger = new Ledger();
        ledger.observe(m("69100000"), START, RESET, ZONE);
        ledger.observe(m("1316400000"), START.plusSeconds(1), RESET, ZONE);
        ledger.observe(m("903000000"), START.plusSeconds(2), RESET, ZONE);
        return ledger;
    }
    private Path file() { return directory.resolve("scoreboard-balances-" + ID + ".json"); }
    private Tracker ready() throws Exception {
        assertTrue(JsonStore.save(file(), earned()));
        Tracker tracker = new Tracker(directory);
        tracker.sample(ID, m("903000000"), true, 1, START.plusSeconds(3));
        until(() -> tracker.resetPreview != null);
        return tracker;
    }
    @Test void resetArchivesExactPeriodAndReconciledTotals() {
        Ledger ledger = earned(); Instant resetAt = START.plusSeconds(3600);
        assertTrue(ledger.manualReset(resetAt, RESET, ZONE));
        var old = ledger.history.getFirst();
        assertEquals(Ledger.boundary(START, RESET, ZONE).start().toEpochMilli(), old.periodStart);
        assertEquals(resetAt.toEpochMilli(), old.periodEnd); assertEquals("Manual Reset", old.periodType);
        eq("69100000", old.startingBalance); eq("903000000", old.currentBalance);
        eq("1247300000", old.revenue); eq("413400000", old.spent); eq("833900000", old.net);
        eq("903000000", ledger.today.startingBalance); eq("903000000", ledger.latestBalance);
        eq("0", ledger.today.revenue); eq("0", ledger.today.spent); eq("0", ledger.today.net);
        assertEquals(resetAt.toEpochMilli(), ledger.today.periodStart); assertEquals("Manual Reset", ledger.today.periodType);
        assertNotEquals(old.periodId, ledger.today.periodId);
        ledger.validate();
    }
    @Test void multipleManualResetsPreserveSeparatePeriodsEvenAtSameInstant() {
        Ledger ledger = earned(); Instant at = START.plusSeconds(100);
        ledger.manualReset(at, RESET, ZONE); String first = ledger.today.periodId;
        ledger.manualReset(at, RESET, ZONE); String second = ledger.today.periodId;
        assertEquals(2, ledger.history.size()); assertNotEquals(first, second);
        assertEquals(at.toEpochMilli(), ledger.history.get(1).periodStart);
        assertEquals(at.toEpochMilli(), ledger.history.get(1).periodEnd);
        eq("833900000", ledger.history.getFirst().net);
        assertEquals(ledger.today.periodId, ledger.snapshots.getLast().periodId);
    }
    @Test void scheduledRolloverEndsManualPeriodAtSevenEvenWhenOfflineForDays() {
        Ledger ledger = earned(); ledger.manualReset(START.plusSeconds(3600), RESET, ZONE);
        ledger.observe(m("1000000000"), START.plusSeconds(3601), RESET, ZONE);
        ledger.observe(m("1200000000"), START.plus(Duration.ofDays(3)), RESET, ZONE);
        assertEquals(2, ledger.history.size());
        var manual = ledger.history.get(1);
        assertEquals("Scheduled", manual.periodType);
        assertEquals(LocalDate.of(2026, 9, 14).atTime(7, 0).atZone(ZONE).toInstant().toEpochMilli(), manual.periodEnd);
        eq("97000000", manual.revenue); eq("0", ledger.today.revenue);
        eq("1200000000", ledger.today.startingBalance);
    }
    @Test void restartContinuesManualPeriodAndCountsReconnectExactlyOnce() {
        Ledger ledger = earned(); ledger.manualReset(START.plusSeconds(100), RESET, ZONE);
        String period = ledger.today.periodId;
        assertTrue(JsonStore.save(file(), ledger));
        ledger = JsonStore.load(file(), Ledger.class, Ledger::new);
        ledger.breakContinuity(); ledger.observe(m("1000000000"), START.plusSeconds(3600), RESET, ZONE);
        ledger.breakContinuity(); ledger.observe(m("1000000000"), START.plusSeconds(3601), RESET, ZONE);
        eq("97000000", ledger.today.revenue); eq("0", ledger.today.spent);
        assertEquals(period, ledger.today.periodId); assertEquals("Manual Reset", ledger.today.periodType);
        assertEquals(START.plusSeconds(100).toEpochMilli(), ledger.today.periodStart);
        eq("1000000000", ledger.today.startingBalance.add(ledger.today.revenue).subtract(ledger.today.spent));
    }
    @Test void resetCannotInventBalanceOrCrossAutomaticBoundary() {
        Ledger empty = new Ledger(); assertFalse(empty.manualReset(START, RESET, ZONE));
        Ledger ledger = earned();
        assertFalse(ledger.manualReset(START.plus(Duration.ofDays(1)), RESET, ZONE));
        assertTrue(ledger.history.isEmpty()); eq("833900000", ledger.today.net);
    }
    @Test void upgradeLegacyHistoryKeepsMoneyAndDerivesPeriodTimes() {
        Ledger ledger = earned(); ledger.observe(m("950000000"), START.plus(Duration.ofDays(1)), RESET, ZONE);
        ledger.schemaVersion = 2;
        for (var day : List.of(ledger.history.getFirst(), ledger.today)) { day.periodStart=0; day.periodEnd=0; day.periodId=null; day.periodType=null; }
        assertTrue(JsonStore.save(file(), ledger));
        ledger = JsonStore.load(file(), Ledger.class, Ledger::new);
        assertEquals(3, ledger.schemaVersion); assertEquals(1, ledger.history.size());
        eq("833900000", ledger.history.getFirst().net);
        assertEquals("Scheduled", ledger.today.periodType); assertNotNull(ledger.today.periodId);
        assertEquals(LocalDate.of(2026,9,14).atTime(7,0).atZone(ZONE).toInstant().toEpochMilli(), ledger.history.getFirst().periodEnd);
    }
    @Test void trackerResetSavesOnlyPeriodAndKeepsConfiguredSchedule() throws Exception {
        Config config = new Config(); config.resetHour=5; config.resetMinute=30;
        assertTrue(JsonStore.save(directory.resolve("config.json"), config));
        Tracker tracker = ready();
        try {
            assertEquals("", tracker.resetToday(tracker.resetPreview, START.plusSeconds(4)).get(5, TimeUnit.SECONDS));
            assertEquals(LocalTime.of(5,30), tracker.config.resetTime());
            assertTrue(tracker.view.hud().contains("Revenue  $0")); assertTrue(tracker.view.hud().contains("Balance  $903M"));
            assertTrue(tracker.view.daily().contains("Manual Reset"));
        } finally { tracker.close(); }
        Ledger ledger = JsonStore.load(file(), Ledger.class, Ledger::new);
        assertEquals("Manual Reset", ledger.today.periodType);
    }
    @Test void noConfirmationRequestDoesNotReset() throws Exception {
        Tracker tracker = ready();
        try { assertNotNull(tracker.resetPreview); }
        finally { tracker.close(); }
        Ledger ledger = JsonStore.load(file(), Ledger.class, Ledger::new);
        assertTrue(ledger.history.isEmpty()); eq("833900000", ledger.today.net);
    }
    @Test void missingReadingAfterConfirmationCannotReset() throws Exception {
        Tracker tracker = ready();
        try {
            var expected = tracker.resetPreview;
            tracker.sample(ID, null, true, 1, START.plusSeconds(4));
            assertFalse(tracker.resetToday(expected, START.plusSeconds(5)).get(5, TimeUnit.SECONDS).isEmpty());
        } finally { tracker.close(); }
        assertTrue(JsonStore.load(file(), Ledger.class, Ledger::new).history.isEmpty());
    }
    @Test void staleBalanceCannotReset() throws Exception {
        Tracker tracker = ready();
        try { assertFalse(tracker.resetToday(tracker.resetPreview, START.plusSeconds(30)).get(5, TimeUnit.SECONDS).isEmpty()); }
        finally { tracker.close(); }
    }
    @Test void duplicateConfirmationCannotResetNewPeriod() throws Exception {
        Tracker tracker = ready();
        try {
            var expected = tracker.resetPreview;
            assertEquals("", tracker.resetToday(expected, START.plusSeconds(4)).get(5, TimeUnit.SECONDS));
            assertFalse(tracker.resetToday(expected, START.plusSeconds(4)).get(5, TimeUnit.SECONDS).isEmpty());
        } finally { tracker.close(); }
        assertEquals(1, JsonStore.load(file(), Ledger.class, Ledger::new).history.size());
    }
    @Test void newerScoreboardReadingIsResetBaseline() throws Exception {
        Tracker tracker = ready();
        try {
            var expected = tracker.resetPreview;
            tracker.sample(ID, m("1000000000"), true, 1, START.plusSeconds(4));
            assertEquals("", tracker.resetToday(expected, START.plusSeconds(5)).get(5, TimeUnit.SECONDS));
        } finally { tracker.close(); }
        Ledger ledger = JsonStore.load(file(), Ledger.class, Ledger::new);
        eq("1000000000", ledger.today.startingBalance); eq("1344300000", ledger.history.getFirst().revenue);
    }
    @Test void failedSaveLeavesActivePeriodAndHistoryIntact() throws Exception {
        Tracker tracker = ready();
        try {
            Files.createDirectory(file().resolveSibling(file().getFileName()+".tmp"));
            assertFalse(tracker.resetToday(tracker.resetPreview, START.plusSeconds(4)).get(5, TimeUnit.SECONDS).isEmpty());
            assertTrue(tracker.view.hud().contains("Revenue  $1.2473B"));
        } finally { tracker.close(); }
        Ledger ledger = JsonStore.load(file(), Ledger.class, Ledger::new);
        assertTrue(ledger.history.isEmpty()); eq("833900000", ledger.today.net);
    }
    @Test void switchingAccountsInvalidatesConfirmation() throws Exception {
        Tracker tracker = ready();
        try {
            var expected = tracker.resetPreview;
            tracker.sample(UUID.randomUUID(), m("500"), true, 2, START.plusSeconds(4));
            assertFalse(tracker.resetToday(expected, START.plusSeconds(5)).get(5, TimeUnit.SECONDS).isEmpty());
        } finally { tracker.close(); }
        assertTrue(JsonStore.load(file(), Ledger.class, Ledger::new).history.isEmpty());
    }
}
