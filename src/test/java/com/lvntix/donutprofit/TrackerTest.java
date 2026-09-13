package com.lvntix.donutprofit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import java.nio.file.*;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class TrackerTest {
    @TempDir Path temp;
    private static final ZoneId UTC = ZoneId.of("UTC");
    private static final LocalTime RESET = LocalTime.of(7, 0);
    private static final Instant START = Instant.parse("2026-09-13T10:00:00Z");
    private BigDecimal money(String value) { return Money.parse(value).orElseThrow(); }
    private void equal(String value, BigDecimal actual) { assertEquals(0, new BigDecimal(value).compareTo(actual)); }
    private void observe(Ledger ledger, String value, int seconds) { ledger.observe(money(value), START.plusSeconds(seconds), RESET, UTC); }

    @ParameterizedTest
    @CsvSource(delimiter='|', value={"$371M|371000000", "$41.9M|41900000", "$378M|378000000", "$1.2B|1200000000",
        "$350K|350000", "$350,000,000|350000000", "$ 371M|371000000", "$ 41.9M|41900000",
        "$1.25B|1250000000", "$1.2T|1200000000000", "$0|0", "$0.01|0.01", "$1.3645B|1364500000",
        "$1.25k|1250", "$1,234.56|1234.56", "§a$371§fM|371000000"})
    void moneyParsing(String input, String expected) { equal(expected, money(input)); }

    @ParameterizedTest
    @ValueSource(strings={"", "$", "$1,23", "$35,00,000", "$1.2.3M", "$-10", "-$10", "$NaN", "$Infinity",
        "$1e6", "$2MM", "$2Q", "$350M extra", "$5 $10", "Kills 350", "$1 M B", "$1,0000"})
    void malformedMoney(String input) { assertTrue(Money.parse(input).isEmpty()); }

    @Test void spacesAndFormatting() { equal("41900000", money("§x§F§F§0§0§0§0$\u00a041.9M\u200b")); }
    @Test void balanceLabelAndUnrelatedCurrency() {
        equal("371000000", ScoreboardBalanceParser.find(List.of("DONUTSMP", "Balance: $371M", "Auction: $20M", "Kills: 5")).orElseThrow());
    }
    @Test void smallCapitalBalanceLabel() {
        equal("41900000", ScoreboardBalanceParser.find(List.of("ʙᴀʟᴀɴᴄᴇ: $41.9M")).orElseThrow());
    }
    @Test void separateLabelAndValueLines() { equal("350000", ScoreboardBalanceParser.find(List.of("Balance", "$350K")).orElseThrow()); }
    @Test void uniqueUnlabelledMoney() { equal("378000000", ScoreboardBalanceParser.find(List.of("DonutSMP", "$378M", "Kills 20")).orElseThrow()); }
    @Test void ambiguousSidebarRejected() { assertTrue(ScoreboardBalanceParser.find(List.of("$1M", "$2M")).isEmpty()); }
    @Test void missingOrBrokenBalanceNotZero() {
        assertTrue(ScoreboardBalanceParser.find(List.of("Kills: 100", "Ping: 20")).isEmpty());
        assertTrue(ScoreboardBalanceParser.find(List.of("Balance: unavailable", "$20M")).isEmpty());
        assertTrue(ScoreboardBalanceParser.find(List.of("Balance: -$5")).isEmpty());
    }
    @Test void conflictingBalanceLabelsRejected() { assertTrue(ScoreboardBalanceParser.find(List.of("Balance: $1M", "Money: $2M")).isEmpty()); }

    @Test void requestedTransitions() {
        Ledger l = new Ledger(); observe(l, "$500M", 0); observe(l, "$600M", 1); observe(l, "$450M", 2); observe(l, "$700M", 3);
        equal("350000000", l.today.revenue); equal("150000000", l.today.spent); equal("200000000", l.today.net);
    }
    @Test void negativeDay() {
        Ledger l = new Ledger(); observe(l, "$500M", 0); observe(l, "$300M", 1);
        equal("0", l.today.revenue); equal("200000000", l.today.spent); equal("-200000000", l.today.net);
    }
    @Test void requestedFullDayIntegration() {
        Ledger l = new Ledger();
        observe(l, "$500M", 0); observe(l, "$850M", 1); observe(l, "$720M", 2);
        observe(l, "$714.5M", 3); observe(l, "$1.3645B", 4);
        equal("135500000", l.today.spent); equal("1000000000", l.today.revenue); equal("864500000", l.today.net);
        assertEquals(0, l.today.net.compareTo(l.today.revenue.subtract(l.today.spent)));
    }
    @Test void repeatedEarnSpendEarn() {
        Ledger l = new Ledger(); observe(l, "$300M", 0); observe(l, "$650M", 1); observe(l, "$500M", 2); observe(l, "$700M", 3);
        equal("550000000", l.today.revenue); equal("150000000", l.today.spent); equal("400000000", l.today.net);
    }
    @Test void baselineIsNotRevenue() { Ledger l = new Ledger(); observe(l, "$500M", 0); equal("0", l.today.revenue); equal("0", l.today.net); }
    @Test void duplicateBalanceCoalescesWithoutCounting() {
        Ledger l = new Ledger(); observe(l, "$371M", 0); observe(l, "$371000000", 1); observe(l, "$371M", 2);
        equal("0", l.today.net); assertEquals(1, l.snapshots.size()); assertEquals(3, l.snapshots.getFirst().observations);
        assertEquals(START.plusSeconds(2).toEpochMilli(), l.snapshots.getFirst().lastObserved);
    }
    @Test void reconnectKeepsTotalsAndCountsGap() {
        Ledger l = new Ledger(); observe(l, "$500M", 0); observe(l, "$600M", 1); l.breakContinuity();
        observe(l, "$700M", 2); equal("200000000", l.today.revenue);
        observe(l, "$750M", 3); equal("250000000", l.today.revenue);
        equal("500000000", l.today.startingBalance);
    }
    @Test void missingReadingCountsOnlyTheNextValidDelta() {
        Ledger l = new Ledger(); observe(l, "$500M", 0); observe(l, "$600M", 1);
        l.breakContinuity(); equal("0", l.today.spent);
        observe(l, "$100M", 3); equal("500000000", l.today.spent); equal("100000000", l.today.revenue);
    }
    @Test void longGapCountsSameDayDelta() { Ledger l = new Ledger(); observe(l, "$500M", 0); observe(l, "$900M", 60); equal("400000000", l.today.net); }
    @Test void largeChangesHaveNoAmountCap() {
        Ledger l = new Ledger(); observe(l, "$400M", 0); observe(l, "$900M", 1); observe(l, "$100M", 2);
        equal("500000000", l.today.revenue); equal("800000000", l.today.spent);
        observe(l, "$999999999999999999999999999T", 3);
        assertTrue(l.today.revenue.compareTo(BigDecimal.valueOf(Long.MAX_VALUE)) > 0);
    }
    @Test void fractionalCurrencyExact() { Ledger l = new Ledger(); observe(l, "$0.1", 0); observe(l, "$0.3", 1); equal("0.2", l.today.revenue); }
    @Test void resetAtSeven() {
        Ledger l = new Ledger(); Instant before = Instant.parse("2026-09-13T06:59:58Z");
        l.observe(money("$500M"), before, RESET, UTC); l.observe(money("$600M"), before.plusSeconds(1), RESET, UTC);
        l.observe(money("$900M"), before.plusSeconds(2), RESET, UTC);
        assertEquals("2026-09-13", l.today.date); equal("900000000", l.today.startingBalance);
        equal("0", l.today.net); assertEquals(1, l.history.size()); equal("100000000", l.history.getFirst().net);
    }
    @Test void resetAtFiveThirty() {
        LocalTime reset = LocalTime.of(5, 30);
        assertEquals(LocalDate.parse("2026-09-12"), Ledger.boundary(Instant.parse("2026-09-13T05:29:59Z"), reset, UTC).date());
        assertEquals(LocalDate.parse("2026-09-13"), Ledger.boundary(Instant.parse("2026-09-13T05:30:00Z"), reset, UTC).date());
    }
    @Test void midnightDoesNotReset() {
        Ledger l = new Ledger(); Instant before = Instant.parse("2026-09-13T23:59:59Z");
        l.observe(money("$500M"), before, RESET, UTC); l.observe(money("$600M"), before.plusSeconds(1), RESET, UTC);
        assertTrue(l.history.isEmpty()); equal("100000000", l.today.net);
    }
    @Test void localTimezoneBoundary() {
        ZoneId zone = ZoneId.of("Asia/Kolkata");
        assertEquals(LocalDate.parse("2026-09-12"), Ledger.boundary(Instant.parse("2026-09-13T01:29:59Z"), RESET, zone).date());
        assertEquals(LocalDate.parse("2026-09-13"), Ledger.boundary(Instant.parse("2026-09-13T01:30:00Z"), RESET, zone).date());
    }
    @Test void daylightSavingGapUsesResolvedLocalBoundary() {
        ZoneId zone = ZoneId.of("America/New_York"); LocalTime reset = LocalTime.of(2, 30);
        assertEquals(LocalDate.parse("2026-03-07"), Ledger.boundary(Instant.parse("2026-03-08T07:15:00Z"), reset, zone).date());
        assertEquals(LocalDate.parse("2026-03-08"), Ledger.boundary(Instant.parse("2026-03-08T07:30:00Z"), reset, zone).date());
    }
    @Test void daylightSavingOverlapResetsOnlyOnce() {
        ZoneId zone = ZoneId.of("America/New_York"); LocalTime reset = LocalTime.of(1, 30);
        String first = Ledger.boundary(Instant.parse("2026-11-01T05:30:00Z"), reset, zone).id();
        assertEquals(first, Ledger.boundary(Instant.parse("2026-11-01T06:15:00Z"), reset, zone).id());
        assertEquals(first, Ledger.boundary(Instant.parse("2026-11-01T06:30:00Z"), reset, zone).id());
    }
    @Test void resetTimeChangePreservesHistory() {
        Ledger l = new Ledger(); observe(l, "$500M", 0); observe(l, "$600M", 1);
        l.advance(START.plusSeconds(2), LocalTime.of(5, 30), UTC);
        assertNull(l.today); assertEquals(1, l.history.size()); equal("100000000", l.history.getFirst().net);
        l.observe(money("$700M"), START.plusSeconds(3), LocalTime.of(5, 30), UTC);
        equal("0", l.today.net); assertEquals(1, l.history.size());
    }
    @Test void timezoneChangePreservesTotalsAsCompletedPeriod() {
        Ledger l = new Ledger(); observe(l, "$500M", 0); observe(l, "$600M", 1);
        l.advance(START.plusSeconds(2), RESET, ZoneId.of("Asia/Kolkata")); equal("100000000", l.history.getFirst().net);
    }
    @Test void resetWithoutValidReadingArchivesDay() {
        Ledger l = new Ledger(); observe(l, "$500M", 0); observe(l, "$600M", 1);
        l.advance(START.plusSeconds(86400), RESET, UTC); assertNull(l.today); assertEquals(1, l.history.size());
    }
    @Test void absentDaysNotInvented() {
        Ledger l = new Ledger(); observe(l, "$500M", 0);
        l.observe(money("$800M"), START.plusSeconds(86400 * 5), RESET, UTC); assertEquals(1, l.history.size()); equal("0", l.today.net);
    }
    @Test void restartPreservesTotalsAndCountsOfflineDelta() {
        Ledger l = new Ledger(); observe(l, "$500M", 0); observe(l, "$800M", 1); observe(l, "$700M", 2);
        Path file = temp.resolve("data.json"); assertTrue(JsonStore.save(file, l));
        Ledger read = JsonStore.load(file, Ledger.class, Ledger::new);
        observe(read, "$100M", 3); equal("300000000", read.today.revenue); equal("700000000", read.today.spent);
        observe(read, "$200M", 4); equal("400000000", read.today.revenue);
    }
    @Test void historySurvivesRoundTrip() {
        Ledger l = new Ledger(); observe(l, "$500M", 0); observe(l, "$300M", 1);
        l.observe(money("$900M"), START.plusSeconds(86400), RESET, UTC);
        Path file = temp.resolve("data.json"); assertTrue(JsonStore.save(file, l));
        Ledger read = JsonStore.load(file, Ledger.class, Ledger::new); equal("-200000000", read.history.getFirst().net);
    }
    @Test void backwardClockDoesNotInventMovement() {
        Ledger l = new Ledger(); observe(l, "$500M", 1); observe(l, "$100M", 0); equal("500000000", l.latestBalance);
        observe(l, "$900M", 2); equal("400000000", l.today.net);
    }
    @Test void negativeValueRejected() { assertThrows(IllegalArgumentException.class, () -> new Ledger().observe(new BigDecimal("-1"), START, RESET, UTC)); }

    @ParameterizedTest
    @CsvSource(delimiter='|', value={"1000|$1K", "10000|$10K", "100000|$100K", "1000000|$1M",
        "41900000|$41.9M", "371000000|$371M", "1250000000|$1.25B", "371500000|$371.5M",
        "1364500000|$1.3645B", "0.25|$0.25"})
    void compactFormatting(String value, String expected) { assertEquals(expected, Money.format(new BigDecimal(value), true, false)); }
    @Test void signedAndFullFormatting() {
        assertEquals("-$300M", Money.format(new BigDecimal("-300000000"), true, true));
        assertEquals("+$0", Money.format(BigDecimal.ZERO, true, true));
        assertEquals("$350,000,000.25", Money.format(new BigDecimal("350000000.25"), false, false));
    }
    @Test void missingConfigDefaults() { Config c = JsonStore.load(temp.resolve("missing"), Config.class, Config::new); assertEquals(RESET, c.resetTime()); }
    @Test void corruptConfigPreservesOriginal() throws Exception {
        Path file = temp.resolve("config.json"); Files.writeString(file, "{broken");
        assertEquals(RESET, JsonStore.load(file, Config.class, Config::new).resetTime());
        try (var files = Files.list(temp)) { assertEquals(2, files.count()); }
    }
    @Test void oldSettingsKeepHudAndIgnoreCredential() throws Exception {
        Path file = temp.resolve("config.json"); Files.writeString(file, "{\"apiKey\":\"obsolete-test-fixture\",\"hudX\":42}");
        Config c = JsonStore.load(file, Config.class, Config::new); assertEquals(42, c.hudX); assertEquals(RESET, c.resetTime());
        JsonStore.save(file, c); assertFalse(Files.readString(file).contains("apiKey"));
    }
    @Test void invalidResetDefaultsSafely() throws Exception {
        Path file = temp.resolve("config.json"); Files.writeString(file, "{\"resetHour\":99,\"resetMinute\":99}");
        assertEquals(RESET, JsonStore.load(file, Config.class, Config::new).resetTime());
    }
    @Test void corruptLedgerFallsBack() throws Exception {
        Path file = temp.resolve("data.json"); Files.writeString(file, "{\"history\":null}");
        assertNull(JsonStore.load(file, Ledger.class, Ledger::new).today);
    }
    @Test void invalidNetRejected() {
        Ledger l = new Ledger(); observe(l, "$500M", 0); l.today.net = BigDecimal.ONE;
        assertThrows(IllegalArgumentException.class, l::validate);
    }
    @Test void donorDomainOnly() {
        assertTrue(Tracker.isDonut("donutsmp.net")); assertTrue(Tracker.isDonut("PLAY.DONUTSMP.NET:25565"));
        assertFalse(Tracker.isDonut("donutsmp.net.evil.test")); assertFalse(Tracker.isDonut("fakedonutsmp.net"));
        assertFalse(Tracker.isDonut(null)); assertFalse(Tracker.isDonut("localhost"));
    }
}
