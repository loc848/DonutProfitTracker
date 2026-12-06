package com.lvntix.donutprofit;

import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.scoreboard.*;
import net.minecraft.text.Text;

final class SidebarDebug {
    private static long next;
    private static boolean active;

    static boolean begin(Scoreboard board) {
        long now = System.currentTimeMillis();
        active = now >= next;
        if (active) next = now + 20000;
        return active;
    }
    static void selection(Scoreboard board, String player, Team team, ScoreboardObjective objective) { }
    static void entry(ScoreboardEntry entry, Team team, Text decorated, Text right, boolean visible) {
        if (!active || !visible) return;
        String prefix = team == null ? "" : team.getPrefix().getString();
        String suffix = team == null ? "" : team.getSuffix().getString();
        say("L=" + dump(decorated.getString()) + " R=" + dump(right.getString())
            + " P=" + dump(prefix) + " S=" + dump(suffix));
    }
    static void component(String label, Text value) { }
    static void result(List<ScoreboardBalanceParser.Row> rows, List<String> oldLines, ScoreboardBalanceParser.Analysis analysis) {
        if (active) say("RESULT: " + analysis.reason());
    }
    static void failure(RuntimeException exception) { }

    private static String dump(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c >= 32 && c < 127) b.append(c);
            else b.append(String.format("\\u%04x", (int) c));
        }
        return b.toString();
    }
    private static void say(String msg) {
        var player = MinecraftClient.getInstance().player;
        if (player != null) player.sendMessage(Text.literal(msg), false);
    }
}
