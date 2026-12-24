package com.jurassicpay;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses DonutSMP /pay, /sell, and buy chat messages.
 */
public final class PaymentParser {
    private PaymentParser() {}

    private static final Pattern PAID_YOU = Pattern.compile(
            "^([.\\w]{1,32}) paid you (\\$\\s?(\\d[\\d,]*(?:\\.\\d+)?)\\s?([KkMmBbTt]?)(?![A-Za-z]))\\s*$");
    private static final Pattern YOU_PAID = Pattern.compile(
            "^You paid ([.\\w]{1,32}) (\\$\\s?(\\d[\\d,]*(?:\\.\\d+)?)\\s?([KkMmBbTt]?)(?![A-Za-z]))(.*)$");
    private static final Pattern PAY_COMMAND = Pattern.compile(
            "^/?pay\\s+(\\S+)\\s+(\\S+)\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SOLD = Pattern.compile(
            "(?i)\\bsold\\b.*?\\$\\s?(\\d[\\d,]*(?:\\.\\d+)?)\\s?([KMBT]?)(?![A-Za-z])");
    private static final Pattern BOUGHT = Pattern.compile(
            "(?i)^\\W{0,3}you\\s+bought\\s+(.+?)\\s+for\\s+\\$\\s?(\\d[\\d,]*(?:\\.\\d+)?)\\s?([KMBT]?)(?![A-Za-z])");

    public record Payment(boolean incoming, String player, BigDecimal amount, String rawAmount) {}
    public record PayCmd(String player, BigDecimal amount, String rawAmount) {}
    public record MarketEvent(boolean isSell, String item, BigDecimal amount) {}

    public static Payment parsePayment(String rawMessage) {
        if (rawMessage == null) return null;
        String clean = stripCodes(rawMessage).trim();

        Matcher mIn = PAID_YOU.matcher(clean);
        if (mIn.matches()) {
            BigDecimal amt = Money.parse(mIn.group(3), mIn.group(4));
            if (amt != null) return new Payment(true, mIn.group(1), amt, mIn.group(2));
        }

        Matcher mOut = YOU_PAID.matcher(clean);
        if (mOut.matches()) {
            BigDecimal amt = Money.parse(mOut.group(3), mOut.group(4));
            if (amt != null) return new Payment(false, mOut.group(1), amt, mOut.group(2));
        }
        return null;
    }

    public static PayCmd parsePayCommand(String command) {
        if (command == null) return null;
        Matcher m = PAY_COMMAND.matcher(command.trim());
        if (!m.matches()) return null;
        BigDecimal amt = Money.parseCompact(m.group(2));
        if (amt == null || amt.signum() <= 0) return null;
        return new PayCmd(m.group(1), amt, m.group(2));
    }

    public static MarketEvent parseMarket(String rawMessage) {
        if (rawMessage == null) return null;
        String clean = stripCodes(rawMessage).trim();

        Matcher mSell = SOLD.matcher(clean);
        if (mSell.find()) {
            BigDecimal amt = Money.parse(mSell.group(1), mSell.group(2));
            if (amt != null && amt.signum() > 0) return new MarketEvent(true, "Items", amt);
        }

        Matcher mBuy = BOUGHT.matcher(clean);
        if (mBuy.matches()) {
            BigDecimal amt = Money.parse(mBuy.group(2), mBuy.group(3));
            if (amt != null && amt.signum() > 0) return new MarketEvent(false, mBuy.group(1), amt);
        }
        return null;
    }

    public static String stripCodes(String s) {
        return s.replaceAll("§[0-9A-FK-ORa-fk-or]", "");
    }
}
