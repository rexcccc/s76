package com.jurassicpay;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

public class JurassicPayConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("jurassicpay.json");
    private static JurassicPayConfig INSTANCE;

    // General / Settings
    public boolean chatColors = true;
    public boolean trackSells = true;
    public boolean trackBuys = true;
    public boolean soundEffects = true;
    public boolean saveDataOnExit = true;
    public int hudScalePercent = 100; // 50% to 150%, step 10%
    public int popupOpacityPercent = 90; // 30% to 100%, step 10%
    public String theme = "VELO"; // VELO, STAR, OGRE, GRIM

    // Safety / High-Voltage /pay
    public boolean confirmPayEnabled = true;
    public boolean maxSingleCapEnabled = true;
    public boolean duplicatePayGuard = true;
    public boolean confirmCooldown = true;
    public String confirmPayThreshold = "1B";
    public String hardCapLimit = "25B";

    // Animations & Overlays
    public boolean showBottomCreatureStrip = true;
    public boolean payAnimationEnabled = true;
    public double animationIntensity = 0.65; // 0.0 = 10M (weak), 1.0 = 1B+ (max)
    public String swimSpeed = "Normal"; // Slow, Normal, Fast, Turbo
    public String popupStyle = "Slide Down"; // Slide Down, Roar Zoom, Amber Flash, Minimal
    public String bigAnimPreset = "500M"; // 300M, 400M, 500M, 600M, 750M, 1B+

    // Alerts
    public boolean popupEnabled = true;
    public boolean toastNotices = true;
    public boolean streakAlerts = true;
    public String bigPopupThreshold = "500M";
    public String alertSoundStyle = "Amber Chime"; // Amber Chime, T-Rex Roar, Electric Fence, Muted

    // HUD layout & modes
    public double taxPercent = 5.0;
    public boolean showProfitHud = true;
    public boolean compactProfitHud = false;
    public int profitHudX = 12;
    public int profitHudY = 12;

    public boolean showStreakHud = true;
    public int streakHudX = 12;
    public int streakHudY = 108;

    public boolean showTaxHud = true;
    public int taxHudX = 12;
    public int taxHudY = 148;

    public boolean showGiveawayHud = true;
    public int giveawayHudX = 12;
    public int giveawayHudY = 190;

    public static JurassicPayConfig get() {
        if (INSTANCE == null) {
            INSTANCE = load();
        }
        return INSTANCE;
    }

    public Theme.SquadTheme getSquadTheme() {
        return Theme.SquadTheme.fromName(theme);
    }

    public float getHudScale() {
        return Math.max(50, Math.min(150, hudScalePercent)) / 100.0f;
    }

    public float getPopupOpacity() {
        return Math.max(30, Math.min(100, popupOpacityPercent)) / 100.0f;
    }

    public BigDecimal getBigPopupThresholdValue() {
        BigDecimal v = Money.parseCompact(bigPopupThreshold);
        return v != null ? v : BigDecimal.valueOf(500_000_000L);
    }

    public BigDecimal getConfirmPayThresholdValue() {
        BigDecimal v = Money.parseCompact(confirmPayThreshold);
        return v != null ? v : BigDecimal.valueOf(1_000_000_000L);
    }

    public void resetDefaults() {
        chatColors = true;
        trackSells = true;
        trackBuys = true;
        soundEffects = true;
        saveDataOnExit = true;
        hudScalePercent = 100;
        popupOpacityPercent = 90;
        theme = "VELO";
        confirmPayEnabled = true;
        maxSingleCapEnabled = true;
        duplicatePayGuard = true;
        confirmCooldown = true;
        confirmPayThreshold = "1B";
        hardCapLimit = "25B";
        showBottomCreatureStrip = true;
        payAnimationEnabled = true;
        animationIntensity = 0.65;
        swimSpeed = "Normal";
        popupStyle = "Slide Down";
        bigAnimPreset = "500M";
        popupEnabled = true;
        toastNotices = true;
        streakAlerts = true;
        bigPopupThreshold = "500M";
        alertSoundStyle = "Amber Chime";
        showProfitHud = true;
        compactProfitHud = false;
        save();
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(this));
        } catch (IOException ignored) {}
    }

    private static JurassicPayConfig load() {
        try {
            if (Files.exists(FILE)) {
                JurassicPayConfig cfg = GSON.fromJson(Files.readString(FILE), JurassicPayConfig.class);
                if (cfg != null) {
                    if (cfg.theme == null || cfg.theme.isBlank()) cfg.theme = "VELO";
                    if (cfg.hudScalePercent < 50 || cfg.hudScalePercent > 150) cfg.hudScalePercent = 100;
                    if (cfg.popupOpacityPercent < 30 || cfg.popupOpacityPercent > 100) cfg.popupOpacityPercent = 90;
                    return cfg;
                }
            }
        } catch (Exception ignored) {}
        JurassicPayConfig def = new JurassicPayConfig();
        def.save();
        return def;
    }
}
