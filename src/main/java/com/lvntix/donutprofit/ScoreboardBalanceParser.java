package com.lvntix.donutprofit;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;

/** Parses the two rendered sidebar columns without confusing component boundaries with text. */
public final class ScoreboardBalanceParser {
    private static final Pattern LABEL = Pattern.compile("(?i)\\b(?:balance|money|bal)\\b");
    public record Row(String left, String right) { }
    public record Analysis(Optional<BigDecimal> balance, String reason, List<String> details) { }
    static String readable(String line) {
        // Donut uses section-sign + C1 control characters as invisible score-holder IDs.
        // Remove the complete pair before removing other controls, so no dangling section sign remains.
        String withoutIdentifiers = line == null ? "" : line.replaceAll("§[\\p{Cc}]", "").replaceAll("[\\p{Cc}]", "");
        String result = Money.clean(withoutIdentifiers);
        String small = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘʀꜱᴛᴜᴠᴡʏᴢ";
        String ascii = "abcdefghijklmnoprstuvwyz";
        for (int i = 0; i < small.length(); i++) result = result.replace(small.charAt(i), ascii.charAt(i));
        // Resource-pack sidebar icons and decorative borders are not part of the amount.
        // Do not strip letters, numbers, decimal/grouping punctuation or +/- signs.
        return result.replaceAll("^[\\p{Co}\\p{So}\\p{Z}\\s|»›•·]+|[\\p{Co}\\p{So}\\p{Z}\\s|«‹•·]+$", "").strip();
    }
    public static Optional<BigDecimal> find(List<String> lines) { return analyze(lines).balance(); }
    /** Team decorations are authoritative when they contain a complete balance.
     * The synthetic score-holder identifier is never appended to this primary candidate. */
    public static Row extractRow(String prefix, String suffix, String rendered, String right) {
        String teamText = Objects.requireNonNullElse(prefix, "") + Objects.requireNonNullElse(suffix, "");
        if (find(List.of(teamText)).isPresent()) return new Row(teamText, "");
        return new Row(rendered, right);
    }
    public static Analysis analyzeRows(List<Row> rows) {
        List<String> lines = new ArrayList<>();
        for (Row row : rows) {
            String left = readable(row.left()), right = readable(row.right());
            // Minecraft renders these columns separately. Only join an actual label to its value.
            if (LABEL.matcher(left).find() && !left.contains("$") && right.contains("$")) lines.add(left + " " + right);
            else if (left.endsWith("$") && !right.contains("$") && Money.parse("$" + right).isPresent()) lines.add(left + right);
            else {
                lines.add(left);
                if (right.contains("$")) lines.add(right);
            }
        }
        return analyze(lines);
    }
    public static Analysis analyze(List<String> lines) {
        List<BigDecimal> labelled = new ArrayList<>(), standalone = new ArrayList<>();
        List<String> details = new ArrayList<>();
        boolean sawLabel = false, invalidLabel = false;
        for (int i = 0; i < lines.size(); i++) {
            String line = readable(lines.get(i)); var label = LABEL.matcher(line);
            if (label.find()) {
                sawLabel = true;
                String tail = line.substring(label.end()).replaceFirst("^[\\s:»>|=]+", "").strip();
                if (tail.isEmpty() && i + 1 < lines.size()) tail = readable(lines.get(i + 1));
                                final String amountText = tail;
                Optional<BigDecimal> value = Money.parse(amountText).or(() -> Money.parse("$" + amountText));
                details.add("line " + i + ": labelled amount " + (value.isPresent() ? "accepted=" + value.get().toPlainString() : "rejected: not a complete dollar amount"));
                if (value.isEmpty()) invalidLabel = true;
                else labelled.add(value.get());
            } else {
                Optional<BigDecimal> value = Money.parse(line);
                details.add("line " + i + ": " + (value.isPresent() ? "accepted=" + value.get().toPlainString() : line.contains("$") ? "rejected: extra characters or malformed dollar amount" : "ignored: no dollar balance"));
                value.ifPresent(standalone::add);
            }
        }
        List<BigDecimal> candidates = sawLabel ? labelled : standalone;
        if (invalidLabel) return new Analysis(Optional.empty(), "Explicit balance label has an unreadable amount", List.copyOf(details));
        if (candidates.isEmpty()) return new Analysis(Optional.empty(), "No complete dollar amount found", List.copyOf(details));
        BigDecimal first = candidates.getFirst();
        if (!candidates.stream().allMatch(v -> v.compareTo(first) == 0))
            return new Analysis(Optional.empty(), "Conflicting monetary values in sidebar", List.copyOf(details));
        return new Analysis(Optional.of(first), "Detected " + first.toPlainString(), List.copyOf(details));
    }
}
