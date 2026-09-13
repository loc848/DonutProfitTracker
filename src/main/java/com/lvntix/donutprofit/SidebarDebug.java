package com.lvntix.donutprofit;

import java.util.List;
import net.minecraft.scoreboard.*;
import net.minecraft.text.Text;

/** Inert compatibility hooks: public builds contain no sidebar diagnostic output. */
final class SidebarDebug {
    static boolean begin(Scoreboard board) { return false; }
    static void selection(Scoreboard board, String player, Team team, ScoreboardObjective objective) { }
    static void entry(ScoreboardEntry entry, Team team, Text decorated, Text right, boolean visible) { }
    static void component(String label, Text value) { }
    static void result(List<ScoreboardBalanceParser.Row> rows, List<String> oldLines, ScoreboardBalanceParser.Analysis analysis) { }
    static void failure(RuntimeException exception) { }
}
