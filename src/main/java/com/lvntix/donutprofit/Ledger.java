package com.lvntix.donutprofit;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** Exact observed balance movements. Continuity is deliberately never persisted. */
public final class Ledger {
    public int schemaVersion = 2;
    public String currentDayId;
    public BigDecimal latestBalance;
    public long lastObserved;
    public Day today;
    public List<Day> history = new ArrayList<>();
    public List<Snapshot> snapshots = new ArrayList<>();
    private transient BigDecimal previous;
    private transient long previousAt;
    public static final class Day {
        public String id, date, zoneId, closedReason;
        public int resetHour, resetMinute;
        public long firstObserved, lastObserved, closedAt;
        public BigDecimal startingBalance, currentBalance, revenue = BigDecimal.ZERO, spent = BigDecimal.ZERO, net = BigDecimal.ZERO;
    }
    public static final class Snapshot {
        public long firstObserved, lastObserved, observations = 1;
        public BigDecimal balance, difference;
        public String kind, dayId;
    }
    public record Boundary(String id, LocalDate date, Instant start) { }
    public static Boundary boundary(Instant at, LocalTime reset, ZoneId zone) {
        LocalDate date = at.atZone(zone).toLocalDate();
        Instant start = date.atTime(reset).atZone(zone).toInstant();
        if (at.isBefore(start)) { date = date.minusDays(1); start = date.atTime(reset).atZone(zone).toInstant(); }
        return new Boundary(date + "@" + reset + "[" + zone.getId() + "]", date, start);
    }
    public void breakContinuity() { previous = null; }
    public boolean advance(Instant at, LocalTime reset, ZoneId zone) {
        if (at.toEpochMilli() < lastObserved) { breakContinuity(); return false; }
        Boundary b = boundary(at, reset, zone);
        if (b.id.equals(currentDayId)) return false;
        if (today != null) {
            today.closedAt = at.toEpochMilli();
            today.closedReason = today.resetHour != reset.getHour() || today.resetMinute != reset.getMinute() || !today.zoneId.equals(zone.getId())
                ? "Reset time/timezone changed" : "Daily reset";
            history.add(today); today = null;
        }
        currentDayId = b.id; breakContinuity(); return true;
    }
    /** New baseline/transition returns true; duplicate readings extend a timestamped range. */
    public boolean observe(BigDecimal balance, Instant at, LocalTime reset, ZoneId zone) {
        if (balance == null || balance.signum() < 0) throw new IllegalArgumentException("Invalid balance");
        long now = at.toEpochMilli();
        if (now < lastObserved) { breakContinuity(); return false; }
        advance(at, reset, zone);
        if (today == null) {
            today = new Day(); today.id = currentDayId; today.date = boundary(at, reset, zone).date.toString();
            today.zoneId = zone.getId(); today.resetHour = reset.getHour(); today.resetMinute = reset.getMinute();
            today.startingBalance = balance; today.firstObserved = now;
        }
        // Long observation gaps cannot safely correlate readings. Never limits the amount.
        if (previous != null && now - previousAt > 5000) breakContinuity();
        boolean baseline = previous == null;
        BigDecimal difference = baseline ? BigDecimal.ZERO : balance.subtract(previous);
        if (difference.signum() > 0) today.revenue = today.revenue.add(difference);
        if (difference.signum() < 0) today.spent = today.spent.subtract(difference);
        today.net = today.revenue.subtract(today.spent);
        today.currentBalance = latestBalance = balance;
        today.lastObserved = lastObserved = now;
        boolean changed = baseline || difference.signum() != 0 || snapshots.isEmpty();
        if (changed) {
            Snapshot s = new Snapshot(); s.firstObserved = s.lastObserved = now; s.balance = balance;
            s.difference = difference; s.kind = baseline ? "BASELINE" : difference.signum() > 0 ? "INCREASE" : "DECREASE";
            s.dayId = currentDayId; snapshots.add(s);
            if (snapshots.size() > 10000) snapshots.removeFirst();
        } else { Snapshot s = snapshots.getLast(); s.lastObserved = now; s.observations++; }
        previous = balance; previousAt = now;
        return changed;
    }
    public void validate() {
        if (schemaVersion != 2 || history == null || snapshots == null) throw new IllegalArgumentException();
        if (latestBalance != null && latestBalance.signum() < 0) throw new IllegalArgumentException();
        List<Day> days = new ArrayList<>(history); if (today != null) days.add(today);
        for (Day d : days) {
            if (d == null || d.id == null || d.date == null || d.zoneId == null || d.startingBalance == null || d.currentBalance == null ||
                d.revenue == null || d.spent == null || d.net == null || d.startingBalance.signum() < 0 || d.currentBalance.signum() < 0 ||
                d.revenue.signum() < 0 || d.spent.signum() < 0 || d.net.compareTo(d.revenue.subtract(d.spent)) != 0 || d.firstObserved > d.lastObserved)
                throw new IllegalArgumentException();
            LocalDate.parse(d.date); ZoneId.of(d.zoneId); LocalTime.of(d.resetHour, d.resetMinute);
        }
        if (today != null && !today.id.equals(currentDayId)) throw new IllegalArgumentException();
        for (Snapshot s : snapshots) if (s == null || s.balance == null || s.balance.signum() < 0 || s.difference == null || s.kind == null || s.dayId == null || s.firstObserved > s.lastObserved || s.observations < 1) throw new IllegalArgumentException();
        breakContinuity();
    }
}
