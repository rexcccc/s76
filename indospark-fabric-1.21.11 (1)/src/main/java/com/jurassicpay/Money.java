package com.jurassicpay;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Exact BigDecimal money parsing and formatting for K/M/B/T suffixes.
 */
public final class Money {
    private Money() {}

    public static BigDecimal unitMultiplier(String suffix) {
        if (suffix == null || suffix.isEmpty()) return BigDecimal.ONE;
        return switch (suffix.toUpperCase(Locale.ROOT)) {
            case "K" -> BigDecimal.valueOf(1_000L);
            case "M" -> BigDecimal.valueOf(1_000_000L);
            case "B" -> BigDecimal.valueOf(1_000_000_000L);
            case "T" -> BigDecimal.valueOf(1_000_000_000_000L);
            default -> BigDecimal.ONE;
        };
    }

    public static BigDecimal parse(String number, String suffix) {
        try {
            String clean = number.replace(",", "").trim();
            return new BigDecimal(clean).multiply(unitMultiplier(suffix));
        } catch (Exception e) {
            return null;
        }
    }

    public static BigDecimal parseCompact(String raw) {
        if (raw == null) return null;
        String s = raw.trim().replace("$", "").replace(",", "");
        if (s.isEmpty()) return null;
        char last = s.charAt(s.length() - 1);
        String num = s;
        String suf = "";
        if (Character.isLetter(last)) {
            num = s.substring(0, s.length() - 1).trim();
            suf = String.valueOf(last);
        }
        return parse(num, suf);
    }

    public static String format(BigDecimal amount) {
        if (amount == null) return "$0";
        boolean neg = amount.signum() < 0;
        BigDecimal abs = amount.abs();
        String suf = "";
        BigDecimal div = BigDecimal.ONE;
        if (abs.compareTo(BigDecimal.valueOf(1_000_000_000_000L)) >= 0) {
            div = BigDecimal.valueOf(1_000_000_000_000L);
            suf = "T";
        } else if (abs.compareTo(BigDecimal.valueOf(1_000_000_000L)) >= 0) {
            div = BigDecimal.valueOf(1_000_000_000L);
            suf = "B";
        } else if (abs.compareTo(BigDecimal.valueOf(1_000_000L)) >= 0) {
            div = BigDecimal.valueOf(1_000_000L);
            suf = "M";
        } else if (abs.compareTo(BigDecimal.valueOf(1_000L)) >= 0) {
            div = BigDecimal.valueOf(1_000L);
            suf = "K";
        }
        BigDecimal scaled = abs.divide(div, 2, RoundingMode.HALF_UP).stripTrailingZeros();
        String out = scaled.toPlainString();
        return (neg ? "-$" : "$") + out + suf;
    }

    public static String formatSigned(BigDecimal amount) {
        if (amount == null || amount.signum() == 0) return "$0";
        if (amount.signum() > 0) return "+" + format(amount);
        return format(amount);
    }
}
