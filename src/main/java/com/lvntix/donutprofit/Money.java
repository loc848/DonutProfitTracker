package com.lvntix.donutprofit;

import java.math.*;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.*;
import java.util.regex.*;

public final class Money {
    private static final Pattern AMOUNT = Pattern.compile("^\\$\\s*((?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\\.[0-9]+)?)\\s*([KMBT]?)$", Pattern.CASE_INSENSITIVE);
    public static String clean(String text) {
        if (text == null) return "";
        return java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFKC)
            .replaceAll("(?i)§[0-9a-fk-orx]", "").replaceAll("[\\p{Cf}]", "").strip();
    }
    public static Optional<BigDecimal> parse(String text) {
        Matcher match = AMOUNT.matcher(clean(text));
        if (!match.matches()) return Optional.empty();
        try {
            int power = switch (match.group(2).toUpperCase(Locale.ROOT)) { case "K" -> 3; case "M" -> 6; case "B" -> 9; case "T" -> 12; default -> 0; };
            return Optional.of(new BigDecimal(match.group(1).replace(",", "")).scaleByPowerOfTen(power).stripTrailingZeros());
        } catch (NumberFormatException ignored) { return Optional.empty(); }
    }
    public static String format(BigDecimal value, boolean compact, boolean signed) {
        String sign = value.signum() < 0 ? "-" : signed ? "+" : "";
        BigDecimal abs = value.abs();
        if (compact && abs.compareTo(BigDecimal.valueOf(1000)) >= 0) {
            String[] suffix = {"", "K", "M", "B", "T"}; int unit = 0;
            while (abs.compareTo(BigDecimal.valueOf(1000)) >= 0 && unit < 4) { abs = abs.movePointLeft(3); unit++; }
            abs = abs.setScale(4, RoundingMode.HALF_UP);
            if (abs.compareTo(BigDecimal.valueOf(1000)) >= 0 && unit < 4) { abs = abs.movePointLeft(3); unit++; }
            return sign + "$" + abs.stripTrailingZeros().toPlainString() + suffix[unit];
        }
        DecimalFormat full = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.US));
        full.setMaximumFractionDigits(Math.max(0, abs.scale()));
        return sign + "$" + full.format(abs);
    }
}
