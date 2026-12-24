package com.jurassicpay;

import net.minecraft.client.gui.GuiGraphics;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Manages the 20 categorized Giveaway Arcade games, !join <ign> entrants,
 * giveaway settings, winner selection, and async Minecraft skin avatar fetching (minotar.net).
 */
public final class GiveawayManager {
    private static final Random RNG = new Random();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build();
    private static final ExecutorService SKIN_POOL = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "indospark-skin-fetcher");
        t.setDaemon(true);
        return t;
    });
    private static GiveawayManager instance;

    public enum Category {
        ALL("All", 0xFF38BDF8),
        RACES("Races", 0xFF4ADE80),
        SURVIVAL("Survival", 0xFFF87171),
        LUCK("Luck", 0xFFFBBF24),
        BATTLES("Battles", 0xFFC084FC);

        public final String label;
        public final int color;
        Category(String label, int color) {
            this.label = label;
            this.color = color;
        }
    }

    public enum GameMode {
        // RACES & ACTION (5)
        DINO_RACE("Dino Race", "Raptors & players sprint lane", Category.RACES),
        BRIDGE_DASH("Bridge Dash", "Race across collapsing blocks", Category.RACES),
        LAVA_PARKOUR("Lava Parkour", "First skin to summit wins", Category.RACES),
        ELYTRA_GLIDER("Elytra Glider", "Weave rings across the canyon", Category.RACES),
        BOAT_ICE_DRIFT("Boat Ice Drift", "High-speed blue ice circuit", Category.RACES),

        // SURVIVAL (5)
        METEOR_DROP("Meteor Drop", "Dodge impacts till 1 left", Category.SURVIVAL),
        TNT_RUN("TNT Run", "Floors vanish beneath feet", Category.SURVIVAL),
        SPLEEF_ARENA("Spleef Arena", "Snow drops out under skins", Category.SURVIVAL),
        FALLING_ANVILS("Falling Anvils", "Watch shadows & stay alive", Category.SURVIVAL),
        RISING_LAVA("Rising Lava", "Climb higher every 3 seconds", Category.SURVIVAL),

        // CHANCE & LUCK (5)
        SPIN_THE_WHEEL("Spin the Wheel", "Classic wheel w/ skin icons", Category.LUCK),
        AMBER_PLINKO("Amber Plinko", "Drop amber orb into slots", Category.LUCK),
        MYSTERY_CHESTS("Mystery Chests", "Pick 1 chest to survive", Category.LUCK),
        DICE_DUEL("Dice Duel", "High roll moves to finals", Category.LUCK),
        ROULETTE_RING("Roulette Ring", "Spotlights eliminate random", Category.LUCK),

        // BATTLES & DUELS (5)
        COIN_FLIP("Coin Flip 1v1", "Bracket duels head-to-head", Category.BATTLES),
        SUMO_KNOCKBACK("Sumo Knockback", "Bump rival off the island", Category.BATTLES),
        BOW_ARENA("Bow Arena", "Quick-shot knockouts", Category.BATTLES),
        RPS_TOURNEY("RPS Tourney", "Rock-paper-scissors KO", Category.BATTLES),
        KING_OF_HILL("King of Hill", "Hold center zone to win", Category.BATTLES);

        public final String title;
        public final String desc;
        public final Category category;

        GameMode(String title, String desc, Category category) {
            this.title = title;
            this.desc = desc;
            this.category = category;
        }

        public static List<GameMode> byCategory(Category cat) {
            if (cat == Category.ALL) return List.of(values());
            List<GameMode> out = new ArrayList<>();
            for (GameMode gm : values()) {
                if (gm.category == cat) out.add(gm);
            }
            return out;
        }
    }

    public GameMode selectedGame = GameMode.DINO_RACE;
    public boolean joinByIgn = true;
    public String joinWord = "!join";
    public String prize = "$250M Amber Prize";
    public int winnersCount = 1;
    public int timerMinutes = 10;
    public int gameLengthSec = 10;
    public int maxPlayers = 0; // 0 = no limit
    public int testRunPlayers = 12;
    public String hudTitle = "Jurassic Giveaways";

    // Character customization options
    public String charStyle = "Head Only"; // Head Only, Full Skin, Chibi Mini
    public int charSize = 2;               // 2, 3, 4
    public String nameTagMode = "Above Skin"; // Above Skin, Crown 1st, Hidden
    public String accessory = "None";      // None, Crown, Raptor Cap, Dino Mask

    public boolean acceptingEntries = false;
    public long timerEndMs = 0L;
    public String lastWinner = "";

    public final List<String> entrants = new CopyOnWriteArrayList<>();
    private final Map<String, int[][]> skinCache = new ConcurrentHashMap<>();
    private final Map<String, Boolean> skinRequested = new ConcurrentHashMap<>();
    private final Map<String, Long> joinTimes = new ConcurrentHashMap<>();

    private GiveawayManager() {
        // Seed a few sample entrants so the Arcade preview always looks alive before chat connects
        addEntrant("VelociFan99");
        addEntrant("AmberMC");
        addEntrant("DinoKid_MC");
        addEntrant("StegoPlays");
    }

    public static synchronized GiveawayManager get() {
        if (instance == null) {
            instance = new GiveawayManager();
        }
        return instance;
    }

    public void startGame() {
        acceptingEntries = true;
        lastWinner = "";
        timerEndMs = timerMinutes > 0 ? (System.currentTimeMillis() + timerMinutes * 60_000L) : 0L;
        Notices.push("Giveaway OPEN: type " + joinWord + (joinByIgn ? " <ign>" : ""), Theme.JUNGLE_GREEN);
    }

    public void stopGame() {
        acceptingEntries = false;
        timerEndMs = 0L;
    }

    public boolean isTimerExpired() {
        if (acceptingEntries && timerEndMs > 0L && System.currentTimeMillis() >= timerEndMs) {
            acceptingEntries = false;
            return true;
        }
        return false;
    }

    public String getRemainingTimerText() {
        if (!acceptingEntries || timerEndMs <= 0L) return timerMinutes + "m";
        long sec = Math.max(0L, (timerEndMs - System.currentTimeMillis()) / 1000L);
        return String.format("%d:%02d", sec / 60, sec % 60);
    }

    public void onChatMessage(String twitchUser, String message) {
        if (!acceptingEntries || message == null) return;
        String trimmed = message.trim();
        String kw = joinWord == null || joinWord.isBlank() ? "!join" : joinWord.trim();
        if (!trimmed.toLowerCase().startsWith(kw.toLowerCase())) return;

        String ign;
        if (joinByIgn) {
            String rest = trimmed.substring(kw.length()).trim();
            if (rest.isEmpty()) return;
            String[] parts = rest.split("\\s+");
            ign = parts[0].replaceAll("[^A-Za-z0-9_]", "");
            if (ign.length() < 3 || ign.length() > 16) return;
        } else {
            ign = twitchUser.replaceAll("[^A-Za-z0-9_]", "");
            if (ign.isEmpty()) return;
        }
        addEntrant(ign);
    }

    public boolean addEntrant(String ign) {
        if (ign == null || ign.isBlank()) return false;
        String clean = ign.trim();
        for (String e : entrants) {
            if (e.equalsIgnoreCase(clean)) return false;
        }
        int cap = maxPlayers > 0 ? maxPlayers : 64;
        if (entrants.size() >= cap) return false;
        entrants.add(clean);
        joinTimes.put(clean.toLowerCase(), System.currentTimeMillis());
        requestSkin(clean);
        return true;
    }

    public float getJoinEffectAlpha(String ign) {
        if (ign == null) return 0f;
        Long ts = joinTimes.get(ign.toLowerCase());
        if (ts == null) return 0f;
        long age = System.currentTimeMillis() - ts;
        if (age < 0L || age > 3500L) return 0f;
        float fade = 1f - (age / 3500f);
        float pulse = 0.65f + 0.35f * (float) Math.abs(Math.sin(age * 0.012));
        return fade * pulse;
    }

    public void clearEntrants() {
        entrants.clear();
        joinTimes.clear();
        lastWinner = "";
    }

    public String pickRandomWinner() {
        if (entrants.isEmpty()) return "";
        List<String> copy = new ArrayList<>(entrants);
        Collections.shuffle(copy, RNG);
        lastWinner = copy.get(0);
        return lastWinner;
    }

    /**
     * Fetches the 8x8 Minecraft helm/face from minotar.net asynchronously.
     */
    public void requestSkin(String ign) {
        String key = ign.toLowerCase();
        if (skinRequested.putIfAbsent(key, Boolean.TRUE) != null) return;
        SKIN_POOL.submit(() -> {
            try {
                String url = "https://minotar.net/helm/" + ign + "/8.png";
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(4))
                        .header("User-Agent", "IndosPark-MC-Mod/1.0")
                        .GET()
                        .build();
                HttpResponse<InputStream> res = HTTP.send(req, HttpResponse.BodyHandlers.ofInputStream());
                if (res.statusCode() == 200) {
                    try (InputStream is = res.body()) {
                        BufferedImage img = ImageIO.read(is);
                        if (img != null && img.getWidth() >= 8 && img.getHeight() >= 8) {
                            int[][] grid = new int[8][8];
                            for (int y = 0; y < 8; y++) {
                                for (int x = 0; x < 8; x++) {
                                    int argb = img.getRGB(x, y);
                                    grid[y][x] = (argb & 0xFF000000) == 0 ? 0xFF1E293B : (argb | 0xFF000000);
                                }
                            }
                            skinCache.put(key, grid);
                        }
                    }
                }
            } catch (Exception ignored) {
                // Keep clean deterministic fallback avatar if offline or unknown IGN
            }
        });
    }

    /**
     * Draws an 8x8 Minecraft skin face at (x, y) scaled by `pxSize`,
     * using real minotar.net pixels once loaded or a crisp deterministic fallback face.
     */
    public void drawSkinHead(GuiGraphics g, String ign, int x, int y, int pxSize) {
        if (ign == null || ign.isEmpty()) ign = "Steve";
        String key = ign.toLowerCase();
        requestSkin(ign);
        int[][] grid = skinCache.get(key);
        if (grid != null) {
            for (int row = 0; row < 8; row++) {
                for (int col = 0; col < 8; col++) {
                    g.fill(x + col * pxSize, y + row * pxSize, x + (col + 1) * pxSize, y + (row + 1) * pxSize, grid[row][col]);
                }
            }
            return;
        }
        // Deterministic Steve-style fallback face until skin finishes loading
        int h = ign.hashCode() & 0x7FFFFFFF;
        int[] skinTones = {0xFFE0B28A, 0xFFECB996, 0xFFB88462, 0xFFF0CCAA, 0xFFC69672};
        int[] hairCols = {0xFF38BDF8, 0xFFFB923C, 0xFF4ADE80, 0xFFFBBF24, 0xFFC084FC, 0xFF2DD4BF, 0xFF5C3A21};
        int skin = skinTones[h % skinTones.length];
        int hair = hairCols[(h / 7) % hairCols.length];
        int eye = hairCols[(h / 13) % hairCols.length];

        g.fill(x, y, x + 8 * pxSize, y + 8 * pxSize, skin);
        g.fill(x, y, x + 8 * pxSize, y + 2 * pxSize, hair);
        g.fill(x + 1 * pxSize, y + 4 * pxSize, x + 3 * pxSize, y + 5 * pxSize, 0xFFFFFFFF);
        g.fill(x + 5 * pxSize, y + 4 * pxSize, x + 7 * pxSize, y + 5 * pxSize, 0xFFFFFFFF);
        g.fill(x + 2 * pxSize, y + 4 * pxSize, x + 3 * pxSize, y + 5 * pxSize, eye);
        g.fill(x + 5 * pxSize, y + 4 * pxSize, x + 6 * pxSize, y + 5 * pxSize, eye);
        g.fill(x + 3 * pxSize, y + 6 * pxSize, x + 5 * pxSize, y + 7 * pxSize, 0xFF8C553A);
    }

    public float getTimerProgress() {
        if (!acceptingEntries || timerEndMs <= 0L || timerMinutes <= 0) return 1.0f;
        long total = timerMinutes * 60_000L;
        long left = Math.max(0L, timerEndMs - System.currentTimeMillis());
        return Math.max(0f, Math.min(1f, left / (float) total));
    }

    public void seedTestPlayers(int count) {
        String[] pool = {
            "VelociFan99", "AmberMC", "DinoKid_MC", "StegoPlays", "RexHunter",
            "BlueRaptor", "TrikeBoss", "MosaKing", "PteroFly", "AmberWolf",
            "SpinoX", "CleverGirl", "RaptorDash", "AnkyloTank", "GigaClaw",
            "EchoMC", "DeltaOps", "CharlieRun", "IslaNublar", "FossilPro"
        };
        int added = 0;
        while (entrants.size() < count && added < 30) {
            String base = pool[(entrants.size() + added) % pool.length];
            String name = added < pool.length ? base : (base + (10 + added));
            if (addEntrant(name)) added++;
            else added++;
        }
    }

    public void drawCharacter(GuiGraphics g, net.minecraft.client.gui.Font font, String ign, int cx, int bottomY, boolean isLeader) {
        int px = Math.max(2, Math.min(4, charSize));
        int headW = 8 * px;
        int headX = cx - headW / 2;
        int bodyH = "Full Skin".equalsIgnoreCase(charStyle) ? (px * 5) : ("Chibi Mini".equalsIgnoreCase(charStyle) ? (px * 3) : 0);
        int headY = bottomY - headW - bodyH;

        // Optional body / legs for Full Skin or Chibi Mini
        if (bodyH > 0) {
            int h = (ign == null ? 0 : ign.hashCode()) & 0x7FFFFFFF;
            int[] shirtCols = {0xFF0284C7, 0xFF16A34A, 0xFFD97706, 0xFF9333EA, 0xFFDC2626, 0xFF0D9488};
            int shirt = shirtCols[h % shirtCols.length];
            g.fill(cx - headW / 3, headY + headW, cx + headW / 3, headY + headW + (bodyH * 2) / 3, shirt);
            g.fill(cx - headW / 3, headY + headW + (bodyH * 2) / 3, cx - 1, bottomY, 0xFF1E293B);
            g.fill(cx + 1, headY + headW + (bodyH * 2) / 3, cx + headW / 3, bottomY, 0xFF1E293B);
        }

        drawSkinHead(g, ign, headX, headY, px);

        // Hat / Accessory overlay
        if ("Crown".equalsIgnoreCase(accessory) || (isLeader && "Crown 1st".equalsIgnoreCase(nameTagMode))) {
            g.fill(headX + 1, headY - 4, headX + headW - 1, headY, Theme.AMBER_GOLD);
            g.fill(headX + 1, headY - 6, headX + 3, headY - 4, Theme.AMBER_GOLD);
            g.fill(cx - 1, headY - 7, cx + 1, headY - 4, Theme.AMBER_GOLD);
            g.fill(headX + headW - 3, headY - 6, headX + headW - 1, headY - 4, Theme.AMBER_GOLD);
        } else if ("Raptor Cap".equalsIgnoreCase(accessory)) {
            g.fill(headX - 1, headY - 3, headX + headW + 1, headY + 1, 0xFF0EA5E9);
            g.fill(headX + headW - 1, headY - 1, headX + headW + 4, headY + 1, 0xFF38BDF8);
        } else if ("Dino Mask".equalsIgnoreCase(accessory)) {
            g.fill(headX - 1, headY - 2, headX + headW + 1, headY + 2, 0xFF16A34A);
            g.fill(headX + 2, headY - 4, headX + 4, headY - 2, 0xFF4ADE80);
            g.fill(headX + headW - 4, headY - 4, headX + headW - 2, headY - 2, 0xFF4ADE80);
        }

        // Name tag
        if (!"Hidden".equalsIgnoreCase(nameTagMode)) {
            String safe = ign == null ? "" : (ign.length() > 9 ? ign.substring(0, 9) : ign);
            String lbl = (isLeader ? "★ " : "") + safe;
            int col = isLeader ? Theme.AMBER_GOLD : Theme.CREAM_TEXT;
            int tagY = headY - ("Crown".equalsIgnoreCase(accessory) || (isLeader && "Crown 1st".equalsIgnoreCase(nameTagMode)) ? 16 : 10);
            g.drawString(font, lbl, cx - font.width(lbl) / 2, tagY, col, false);
        }
    }
}
