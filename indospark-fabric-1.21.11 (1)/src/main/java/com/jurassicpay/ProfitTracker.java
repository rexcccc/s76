package com.jurassicpay;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

public class ProfitTracker {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("jurassicpay-state.json");
    private static ProfitTracker INSTANCE;

    public boolean tracking = true;
    public String received = "0";
    public String sent = "0";
    public String sellTotal = "0";
    public String buyTotal = "0";
    public String taxTotal = "0";
    public String balance = "";
    public int streak = 0;
    public int bestStreak = 0;

    public static ProfitTracker get() {
        if (INSTANCE == null) INSTANCE = load();
        return INSTANCE;
    }

    public void addReceived(BigDecimal amount) {
        if (!tracking) return;
        received = bd(received).add(amount).toPlainString();
        if (!balance.isEmpty()) balance = bd(balance).add(amount).toPlainString();
        double pct = JurassicPayConfig.get().taxPercent;
        if (pct > 0) {
            BigDecimal tax = amount.multiply(BigDecimal.valueOf(pct / 100.0));
            taxTotal = bd(taxTotal).add(tax).toPlainString();
        }
        save();
        BalanceHistory.get().recordPoint(getNetProfit());
    }

    public void addSent(BigDecimal amount) {
        if (!tracking) return;
        sent = bd(sent).add(amount).toPlainString();
        if (!balance.isEmpty()) balance = bd(balance).subtract(amount).toPlainString();
        save();
        BalanceHistory.get().recordPoint(getNetProfit());
    }

    public void addSell(BigDecimal amount) {
        if (!tracking) return;
        sellTotal = bd(sellTotal).add(amount).toPlainString();
        if (!balance.isEmpty()) balance = bd(balance).add(amount).toPlainString();
        save();
        BalanceHistory.get().recordPoint(getNetProfit());
    }

    public void addBuy(BigDecimal amount) {
        if (!tracking) return;
        buyTotal = bd(buyTotal).add(amount).toPlainString();
        if (!balance.isEmpty()) balance = bd(balance).subtract(amount).toPlainString();
        save();
        BalanceHistory.get().recordPoint(getNetProfit());
    }

    public void winStreak() {
        streak++;
        if (streak > bestStreak) bestStreak = streak;
        save();
    }

    public void resetStreak() {
        streak = 0;
        save();
    }

    public void toggleTracking() {
        tracking = !tracking;
        save();
    }

    public void resetDay() {
        received = "0";
        sent = "0";
        sellTotal = "0";
        buyTotal = "0";
        taxTotal = "0";
        save();
    }

    public boolean hasBalance() {
        return balance != null && !balance.isBlank();
    }

    public BigDecimal getBalance() {
        return bd(balance);
    }

    public void setBalance(BigDecimal amount) {
        if (amount == null) return;
        balance = amount.toPlainString();
        save();
    }

    public BigDecimal getReceived() { return bd(received); }
    public BigDecimal getSent() { return bd(sent); }
    public BigDecimal getSellTotal() { return bd(sellTotal); }
    public BigDecimal getBuyTotal() { return bd(buyTotal); }
    public BigDecimal getTaxTotal() { return bd(taxTotal); }

    public BigDecimal getNetProfit() {
        return getReceived().add(getSellTotal()).subtract(getSent()).subtract(getBuyTotal());
    }

    private static BigDecimal bd(String s) {
        try { return new BigDecimal(s); } catch (Exception e) { return BigDecimal.ZERO; }
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(this));
        } catch (IOException ignored) {}
    }

    private static ProfitTracker load() {
        try {
            if (Files.exists(FILE)) {
                ProfitTracker pt = GSON.fromJson(Files.readString(FILE), ProfitTracker.class);
                if (pt != null) return pt;
            }
        } catch (Exception ignored) {}
        return new ProfitTracker();
    }
}
