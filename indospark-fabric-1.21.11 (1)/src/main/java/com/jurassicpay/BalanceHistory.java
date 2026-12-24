package com.jurassicpay;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Records daily balance points, daily net totals, event counts, and recent logs
 * for the Main tab chart, Profit HUD sparkline, and History calendar tab.
 */
public class BalanceHistory {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("jurassicpay-history.json");
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");
    private static BalanceHistory INSTANCE;

    public String date = LocalDate.now().toString();
    public List<Point> points = new ArrayList<>();
    public List<LogEntry> logs = new ArrayList<>();
    public Map<String, String> dailyNet = new LinkedHashMap<>();
    public Map<String, Integer> dailyEvents = new LinkedHashMap<>();
    public Map<String, List<Point>> dailyPoints = new LinkedHashMap<>();
    public String bestDay = "0";
    public String worstDay = "0";
    public String cumulativeNet = "0";
    public int daysTracked = 1;

    public record Point(int minuteOfDay, double value) {}
    public record LogEntry(String time, String text, boolean incoming) {}

    public static BalanceHistory get() {
        if (INSTANCE == null) {
            INSTANCE = load();
            INSTANCE.ensureMaps();
            INSTANCE.checkRollover();
        }
        return INSTANCE;
    }

    private void ensureMaps() {
        if (points == null) points = new ArrayList<>();
        if (logs == null) logs = new ArrayList<>();
        if (dailyNet == null) dailyNet = new LinkedHashMap<>();
        if (dailyEvents == null) dailyEvents = new LinkedHashMap<>();
        if (dailyPoints == null) dailyPoints = new LinkedHashMap<>();
    }

    public void checkRollover() {
        ensureMaps();
        String today = LocalDate.now().toString();
        if (!today.equals(date)) {
            BigDecimal prevNet = ProfitTracker.get().getNetProfit();
            dailyNet.put(date, prevNet.toPlainString());
            dailyPoints.put(date, new ArrayList<>(points));
            if (prevNet.compareTo(bd(bestDay)) > 0) bestDay = prevNet.toPlainString();
            if (prevNet.compareTo(bd(worstDay)) < 0) worstDay = prevNet.toPlainString();
            cumulativeNet = bd(cumulativeNet).add(prevNet).toPlainString();
            daysTracked++;
            date = today;
            points.clear();
            ProfitTracker.get().resetDay();
            save();
        }
    }

    /**
     * Always appends a new point so rapid same-minute payments still draw a connected chart line.
     */
    public void recordPoint(BigDecimal netProfit) {
        checkRollover();
        LocalTime now = LocalTime.now();
        int mod = now.getHour() * 60 + now.getMinute();
        double val = netProfit.doubleValue();
        // Always anchor day start at $0 so chart immediately renders a connected line
        if (points.isEmpty() && Math.abs(val) > 0.0001) {
            points.add(new Point(Math.max(0, mod - 1), 0.0));
        }
        points.add(new Point(mod, val));
        if (points.size() > 300) {
            points.remove(0);
        }
        dailyNet.put(date, netProfit.toPlainString());
        dailyPoints.put(date, new ArrayList<>(points));
        if (netProfit.compareTo(bd(bestDay)) > 0) bestDay = netProfit.toPlainString();
        if (netProfit.compareTo(bd(worstDay)) < 0) worstDay = netProfit.toPlainString();
        save();
    }

    public void addLog(String text, boolean incoming) {
        checkRollover();
        logs.add(0, new LogEntry(LocalTime.now().format(HM), text, incoming));
        if (logs.size() > 40) logs.remove(logs.size() - 1);
        dailyEvents.put(date, dailyEvents.getOrDefault(date, 0) + 1);
        save();
    }

    public BigDecimal getDayNet(LocalDate d) {
        ensureMaps();
        String key = d.toString();
        if (key.equals(date)) {
            return ProfitTracker.get().getNetProfit();
        }
        String raw = dailyNet.get(key);
        return raw != null ? bd(raw) : null;
    }

    public int getDayEvents(LocalDate d) {
        ensureMaps();
        return dailyEvents.getOrDefault(d.toString(), 0);
    }

    public List<Point> getDayPoints(LocalDate d) {
        ensureMaps();
        String key = d.toString();
        if (key.equals(date)) {
            return points;
        }
        List<Point> list = dailyPoints.get(key);
        return list != null ? list : Collections.emptyList();
    }

    public BigDecimal getMonthNet(YearMonth ym) {
        ensureMaps();
        BigDecimal sum = BigDecimal.ZERO;
        int len = ym.lengthOfMonth();
        for (int day = 1; day <= len; day++) {
            BigDecimal v = getDayNet(ym.atDay(day));
            if (v != null) sum = sum.add(v);
        }
        return sum;
    }

    public BigDecimal getBestDay() { return bd(bestDay); }
    public BigDecimal getWorstDay() { return bd(worstDay); }
    public BigDecimal getAverageDay() {
        BigDecimal total = bd(cumulativeNet).add(ProfitTracker.get().getNetProfit());
        return total.divide(BigDecimal.valueOf(Math.max(1, daysTracked)), java.math.RoundingMode.HALF_UP);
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

    private static BalanceHistory load() {
        try {
            if (Files.exists(FILE)) {
                BalanceHistory bh = GSON.fromJson(Files.readString(FILE), BalanceHistory.class);
                if (bh != null) return bh;
            }
        } catch (Exception ignored) {}
        return new BalanceHistory();
    }
}
