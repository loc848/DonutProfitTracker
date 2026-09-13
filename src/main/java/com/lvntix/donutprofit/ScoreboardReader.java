package com.lvntix.donutprofit;

import net.minecraft.scoreboard.*;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import net.minecraft.text.Text;
import java.math.BigDecimal;
import java.util.*;

/** Uses the same objective, name decoration and score formatting as 1.21.11 InGameHud. */
public final class ScoreboardReader {
    public record Reading(BigDecimal balance, ScoreboardObjective objective) { }
    public static Reading read(Scoreboard board, String playerName) {
        boolean debug = SidebarDebug.begin(board);
        try {
            ScoreboardObjective objective = null;
            Team playerTeam = board.getScoreHolderTeam(playerName);
            if (playerTeam != null) {
                ScoreboardDisplaySlot slot = ScoreboardDisplaySlot.fromFormatting(playerTeam.getColor());
                if (slot != null) objective = board.getObjectiveForSlot(slot);
            }
            if (objective == null) objective = board.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
            if (debug) SidebarDebug.selection(board, playerName, playerTeam, objective);
            if (objective == null) return new Reading(null, null);
            var all = new ArrayList<>(board.getScoreboardEntries(objective));
            all.sort(Comparator.comparingInt(ScoreboardEntry::value).reversed().thenComparing(ScoreboardEntry::owner, String.CASE_INSENSITIVE_ORDER));
            List<ScoreboardBalanceParser.Row> rows = new ArrayList<>();
            List<String> oldLines = new ArrayList<>();
            int visibleCount = 0;
            for (var entry : all) {
                Team team = board.getScoreHolderTeam(entry.owner());
                Text decorated = Team.decorateName(team, entry.name());
                Text formatted = entry.formatted(objective.getNumberFormatOr(StyledNumberFormat.RED));
                boolean visible = !entry.hidden() && visibleCount++ < 15;
                if (debug) SidebarDebug.entry(entry, team, decorated, formatted, visible);
                if (!visible) continue;
                String prefix = team == null ? "" : team.getPrefix().getString();
                String suffix = team == null ? "" : team.getSuffix().getString();
                rows.add(ScoreboardBalanceParser.extractRow(prefix, suffix, decorated.getString(), formatted.getString()));
                if (debug && team != null) SidebarDebug.component("team.primary", team.getPrefix().copy().append(team.getSuffix()));
                oldLines.add(formatted.getString().contains("$") ? decorated.getString() + " " + formatted.getString() : decorated.getString());
            }
            var result = ScoreboardBalanceParser.analyzeRows(rows);
            if (debug) SidebarDebug.result(rows, oldLines, result);
            return new Reading(result.balance().orElse(null), objective);
        } catch (RuntimeException exception) {
            if (debug) SidebarDebug.failure(exception);
            return new Reading(null, null);
        }
    }
}
