package com.lvntix.donutprofit;

import com.google.gson.Gson;
import com.mojang.serialization.JsonOps;
import net.minecraft.scoreboard.*;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import net.minecraft.text.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.*;

/** Temporary bounded diagnostics: eight dumps at 15-second intervals per scoreboard connection.
 * INFO transport makes the DEBUG-tagged capture visible in a normal Minecraft latest.log.
 * Disabled unconditionally in the final public release.
 */
final class SidebarDebug {
    private static final Logger LOG = LoggerFactory.getLogger("DonutScoreboard");
    private static final Gson JSON = new Gson();
    private static final boolean ENABLED = false;
    private static Scoreboard previous;
    private static long nextDump;
    private static int dumps;
    static boolean begin(Scoreboard board) {
        if (!ENABLED) return false;
        if (board != previous) { previous = board; dumps = 0; nextDump = 0; }
        long now = System.nanoTime();
        if (dumps >= 8 || now < nextDump) return false;
        dumps++; nextDump = now + 15_000_000_000L;
        log("BEGIN dump=" + dumps + "/8");
        return true;
    }
    static void log(String value) { LOG.info("[SIDEBAR DEBUG] {}", value); }
    static String quote(String value) { return JSON.toJson(value); }
    static void component(String label, Text value) {
        if (value == null) { log(label + "=null"); return; }
        log(label + ".raw=" + quote(value.toString()));
        try { log(label + ".json=" + TextCodecs.CODEC.encodeStart(JsonOps.INSTANCE, value).result().map(Object::toString).orElse("<codec unavailable>")); }
        catch (RuntimeException ignored) { log(label + ".json=<codec unavailable; see raw>"); }
        log(label + ".plain=" + quote(value.getString()) + " cleaned=" + quote(Money.clean(value.getString())));
        log(label + ".codepoints=" + value.getString().codePoints().mapToObj(c -> String.format(Locale.ROOT, "U+%04X", c)).toList());
    }
    static void selection(Scoreboard board, String player, Team team, ScoreboardObjective objective) {
        log("player=" + quote(player) + " team=" + (team == null ? "null" : quote(team.getName()) + " color=" + team.getColor()));
        for (ScoreboardDisplaySlot slot : ScoreboardDisplaySlot.values()) {
            if (slot == ScoreboardDisplaySlot.LIST || slot == ScoreboardDisplaySlot.BELOW_NAME) continue;
            var candidate = board.getObjectiveForSlot(slot);
            if (candidate != null) log("sidebarSlot=" + slot + " objective=" + quote(candidate.getName()));
        }
        log("selected=" + (objective == null ? "NONE: no active sidebar" : quote(objective.getName())));
        if (objective != null) {
            component("objective.title", objective.getDisplayName());
            log("objective.numberFormat=" + quote(String.valueOf(objective.getNumberFormatOr(StyledNumberFormat.RED))));
        }
    }
    static void entry(ScoreboardEntry entry, Team team, Text decorated, Text right, boolean visible) {
        log("ENTRY owner=" + quote(entry.owner()) + " orderingScore=" + entry.value() + " hidden=" + entry.hidden() + " rendered=" + visible);
        log("entry.raw=" + quote(entry.toString()) + " formatOverride=" + quote(String.valueOf(entry.numberFormatOverride())));
        component("entry.display", entry.display()); component("entry.name", entry.name());
        log("entry.team=" + (team == null ? "null" : quote(team.getName())));
        if (team != null) { component("team.prefix", team.getPrefix()); component("team.suffix", team.getSuffix()); }
        component("rendered.left", decorated); component("rendered.right", right);
    }
    static void result(List<ScoreboardBalanceParser.Row> rows, List<String> oldLines, ScoreboardBalanceParser.Analysis analysis) {
        for (int i = 0; i < rows.size(); i++) {
            var r = rows.get(i);
            log("ROW " + i + " left.normalized=" + quote(ScoreboardBalanceParser.readable(r.left())) + " right.normalized=" + quote(ScoreboardBalanceParser.readable(r.right())));
            log("ROW " + i + " v1.1.0.joined=" + quote(oldLines.get(i)) + " strictMoney=" + Money.parse(oldLines.get(i)).map(v -> v.toPlainString()).orElse("REJECTED"));
        }
        log("containsLiteralDollar60.8M=" + rows.stream().anyMatch(r -> Money.clean(r.left()).contains("$ 60.8M") || Money.clean(r.right()).contains("$ 60.8M")));
        for (String detail : analysis.details()) log(detail);
        log("RESULT " + analysis.reason());
        log("END (capture stops automatically after eight dumps)");
    }
    static void failure(RuntimeException exception) { log("READER FAILED " + exception.getClass().getName() + ": " + quote(exception.getMessage())); }
}
