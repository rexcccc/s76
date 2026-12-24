package com.jurassicpay;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * 20 truly distinct, immersive animated minigames — every single GameMode has its own
 * unique environment, props, and animation mechanic!
 * Tracks every !join <ign> entrant's real Minecraft skin head (minotar.net) with floating nametags.
 */
public class GiveawayGameScreen extends Screen {
    private static final Random RNG = new Random();

    private record HitRect(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private record Particle(float x, float y, float vx, float vy, int color, int size) {}

    private static final int[] DINO_BODY = {
            0xFF15803D, 0xFF0284C7, 0xFFD97706, 0xFF7C3AED, 0xFFB91C1C, 0xFF0F766E, 0xFF4D7C0F, 0xFFBE123C
    };
    private static final int[] DINO_BELLY = {
            0xFF86EFAC, 0xFF7DD3FC, 0xFFFDE68A, 0xFFD8B4FE, 0xFFFCA5A5, 0xFF5EEAD4, 0xFFBEF264, 0xFFFDA4AF
    };
    private static final int[] SHIRT_COLS = {
            0xFF0284C7, 0xFF16A34A, 0xFFD97706, 0xFF9333EA, 0xFFDC2626, 0xFF0D9488, 0xFFEA580C, 0xFF2563EB
    };
    private static final int[] WHEEL_COLS = {
            0xFF991B1B, 0xFFB45309, 0xFF15803D, 0xFF0369A1, 0xFF6D28D9, 0xFFBE123C, 0xFF0F766E, 0xFFA16207
    };

    private final Screen parent;
    private final GiveawayManager.GameMode mode;
    private final List<String> players = new ArrayList<>();
    private final List<HitRect> hitboxes = new ArrayList<>();
    private final List<Double> speeds = new ArrayList<>();
    private final List<Double> elimTimes = new ArrayList<>();
    private final List<Double> wavePhase = new ArrayList<>();
    private final List<Particle> confetti = new ArrayList<>();

    private long startMs;
    private long lastFrameMs;
    private static final String[] VICTORY_DINOS = {"T-Rex", "Brachiosaurus", "Mosasaurus", "Pterodactyl", "Raptor"};
    private String winner = "";
    private int winnerIdx = 0;
    private int victoryDinoIdx = 0;
    private boolean spawnedConfetti = false;
    private int lastElimCount = 0;
    private float shakePower = 0f;

    public GiveawayGameScreen(Screen parent, GiveawayManager.GameMode mode) {
        super(Component.literal(mode.title));
        this.parent = parent;
        this.mode = mode;
        resetRound();
    }

    private void resetRound() {
        players.clear();
        speeds.clear();
        elimTimes.clear();
        wavePhase.clear();
        confetti.clear();
        spawnedConfetti = false;
        lastElimCount = 0;
        shakePower = 0f;

        GiveawayManager gm = GiveawayManager.get();
        if (gm.entrants.isEmpty()) {
            players.add("VelociFan99");
            players.add("AmberMC");
            players.add("DinoKid_MC");
            players.add("StegoPlays");
            players.add("RexHunter");
            players.add("BlueRaptor");
        } else {
            players.addAll(gm.entrants);
        }
        winnerIdx = RNG.nextInt(players.size());
        victoryDinoIdx = RNG.nextInt(VICTORY_DINOS.length);
        winner = players.get(winnerIdx);
        gm.lastWinner = winner;

        for (int i = 0; i < players.size(); i++) {
            speeds.add(i == winnerIdx ? 1.0 : (0.64 + RNG.nextDouble() * 0.29));
            elimTimes.add(i == winnerIdx ? 99.0 : (0.18 + RNG.nextDouble() * 0.68));
            wavePhase.add(RNG.nextDouble() * Math.PI * 2.0);
        }
        startMs = System.currentTimeMillis();
        lastFrameMs = startMs;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        for (int i = hitboxes.size() - 1; i >= 0; i--) {
            HitRect hr = hitboxes.get(i);
            if (hr.contains(mx, my)) {
                hr.action().run();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        hitboxes.clear();
        Theme.SquadTheme th = Theme.active();
        GiveawayManager gm = GiveawayManager.get();

        long now = System.currentTimeMillis();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastFrameMs) / 1000f));
        lastFrameMs = now;
        long age = now - startMs;
        long durMs = Math.max(5500L, gm.gameLengthSec * 1000L);
        float t = Math.max(0f, Math.min(1f, age / (float) durMs));
        boolean finished = (t >= 1f);

        shakePower = Math.max(0f, shakePower - dt * 12f);
        int sx = shakePower > 0.1f ? (int) (Math.sin(now * 0.12) * shakePower) : 0;
        int sy = shakePower > 0.1f ? (int) (Math.cos(now * 0.15) * shakePower * 0.7f) : 0;

        g.fill(0, 0, width, height, 0xCC000000);
        int ww = Math.max(450, Math.min(646, Math.round(width * 0.91f)));
        int wh = Math.max(270, Math.min(392, Math.round(height * 0.89f)));
        int wx = (width - ww) / 2 + sx;
        int wy = (height - wh) / 2 + sy;

        g.fill(wx + 5, wy + 5, wx + ww + 5, wy + wh + 5, 0xAA000000);
        g.fill(wx, wy, wx + ww, wy + wh, th.bg);
        drawBorder(g, wx, wy, ww, wh, mode.category.color);
        g.fill(wx + 1, wy + 1, wx + ww - 1, wy + 2, Theme.AMBER_GOLD);

        // Header
        g.fill(wx + 1, wy + 2, wx + ww - 1, wy + 25, th.panel);
        g.fill(wx + 1, wy + 25, wx + ww - 1, wy + 26, mode.category.color);
        drawPill(g, wx + 8, wy + 5, 48, 16, "← Back", th.sparkBg, th.accent, th.accent, () -> minecraft.setScreen(parent));
        g.drawString(font, mode.title.toUpperCase() + "  •  " + players.size() + " PLAYERS", wx + 64, wy + 9, mode.category.color, false);
        String prize = gm.prize == null || gm.prize.isBlank() ? "" : ("Prize: " + gm.prize);
        g.drawString(font, prize, wx + ww - font.width(prize) - 10, wy + 9, Theme.AMBER_GOLD, false);

        // Arena
        int ax = wx + 10;
        int ay = wy + 31;
        int aw = ww - 20;
        int ah = wh - 66;
        drawSkyBackdrop(g, ax, ay, aw, ah, age);
        drawBorder(g, ax, ay, aw, ah, Theme.mix(th.border, mode.category.color, 0.55f));

        // Progress bar
        int barY = ay + ah + 3;
        g.fill(ax, barY, ax + aw, barY + 3, th.panel);
        g.fill(ax, barY, ax + (int) (aw * t), barY + 3, finished ? Theme.AMBER_GOLD : mode.category.color);

        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < players.size(); i++) order.add(i);

        // === DISPATCH EACH OF THE 20 UNIQUE GAMES ===
        switch (mode) {
            case DINO_RACE -> renderDinoRace(g, ax, ay, aw, ah, t, age, gm, order);
            case BRIDGE_DASH -> renderBridgeDash(g, ax, ay, aw, ah, t, age, gm, order);
            case LAVA_PARKOUR -> renderLavaParkour(g, ax, ay, aw, ah, t, age, gm, order);
            case ELYTRA_GLIDER -> renderElytraGlider(g, ax, ay, aw, ah, t, age, gm, order);
            case BOAT_ICE_DRIFT -> renderBoatIceDrift(g, ax, ay, aw, ah, t, age, gm, order);
            case METEOR_DROP -> renderHazardSurvival(g, ax, ay, aw, ah, t, age, gm, order, "METEOR");
            case TNT_RUN -> renderTileDropSurvival(g, ax, ay, aw, ah, t, age, gm, order, false);
            case SPLEEF_ARENA -> renderTileDropSurvival(g, ax, ay, aw, ah, t, age, gm, order, true);
            case FALLING_ANVILS -> renderHazardSurvival(g, ax, ay, aw, ah, t, age, gm, order, "ANVIL");
            case RISING_LAVA -> renderRisingLava(g, ax, ay, aw, ah, t, age, gm, order);
            case SPIN_THE_WHEEL -> renderSpinWheel(g, ax, ay, aw, ah, t, age, gm, order);
            case AMBER_PLINKO -> renderAmberPlinko(g, ax, ay, aw, ah, t, age, gm, order);
            case MYSTERY_CHESTS -> renderMysteryChests(g, ax, ay, aw, ah, t, age, gm, order);
            case DICE_DUEL -> renderDiceDuel(g, ax, ay, aw, ah, t, age, gm, order);
            case ROULETTE_RING -> renderRouletteRing(g, ax, ay, aw, ah, t, age, gm, order);
            case COIN_FLIP -> renderCoinFlip(g, ax, ay, aw, ah, t, age, gm, order);
            case SUMO_KNOCKBACK -> renderFloatingIslandBattle(g, ax, ay, aw, ah, t, age, gm, order, false);
            case BOW_ARENA -> renderBowArena(g, ax, ay, aw, ah, t, age, gm, order);
            case RPS_TOURNEY -> renderRpsTourney(g, ax, ay, aw, ah, t, age, gm, order);
            case KING_OF_HILL -> renderFloatingIslandBattle(g, ax, ay, aw, ah, t, age, gm, order, true);
        }

        // Track elimination shake
        int elims = 0;
        for (int i = 0; i < players.size(); i++) if (t >= elimTimes.get(i)) elims++;
        if (elims > lastElimCount && (mode.category == GiveawayManager.Category.SURVIVAL || mode.category == GiveawayManager.Category.BATTLES)) {
            lastElimCount = elims;
            shakePower = 2.8f;
        }

        drawLeaderboardCard(g, ax + aw - 102, ay + ah - 50, 96, 44, order);

        // Victory confetti
        if (finished && !spawnedConfetti) {
            spawnedConfetti = true;
            shakePower = 3.5f;
            int[] cols = {Theme.AMBER_GOLD, Theme.JUNGLE_GREEN, 0xFF38BDF8, 0xFFF472B6, 0xFFC084FC, 0xFFFFFFFF};
            for (int i = 0; i < 85; i++) {
                confetti.add(new Particle(
                        wx + ww / 2f + (RNG.nextFloat() - 0.5f) * (ww * 0.8f),
                        wy + 16f + RNG.nextFloat() * 42f,
                        (RNG.nextFloat() - 0.5f) * 95f,
                        45f + RNG.nextFloat() * 88f,
                        cols[RNG.nextInt(cols.length)],
                        2 + RNG.nextInt(3)
                ));
            }
        }
        for (int i = confetti.size() - 1; i >= 0; i--) {
            Particle p = confetti.get(i);
            float nx = p.x + p.vx * dt;
            float ny = p.y + p.vy * dt;
            if (ny > wy + wh - 10) { ny = wy + 18f; nx = wx + RNG.nextFloat() * ww; }
            confetti.set(i, new Particle(nx, ny, p.vx, p.vy, p.color, p.size));
            g.fill((int) nx, (int) ny, (int) nx + p.size, (int) ny + p.size, p.color);
        }

        if (finished) {
            drawWinnerWithDino(g, gm, wx + ww / 2, wy + wh / 2, age, prize);
        }

        int fy = wy + wh - 25;
        drawPill(g, wx + ww / 2 - 96, fy, 88, 18, "Reroll", Theme.mix(th.panel, Theme.AMBER_GOLD, 0.25f), Theme.AMBER_GOLD, Theme.AMBER_GOLD, this::resetRound);
        drawPill(g, wx + ww / 2 + 8, fy, 88, 18, "Done", th.panel, Theme.CREAM_TEXT, th.accent, () -> minecraft.setScreen(parent));

        super.render(g, mouseX, mouseY, partialTick);
    }

    // ==================== SKY BACKDROPS ====================
    private void drawSkyBackdrop(GuiGraphics g, int ax, int ay, int aw, int ah, long age) {
        int top, bot;
        switch (mode) {
            case LAVA_PARKOUR, RISING_LAVA, METEOR_DROP -> { top = 0xFF280C12; bot = 0xFF9A3412; }
            case BOAT_ICE_DRIFT, SPLEEF_ARENA -> { top = 0xFF0C4A6E; bot = 0xFF7DD3FC; }
            case ELYTRA_GLIDER -> { top = 0xFF7C2D12; bot = 0xFFFDBA74; }
            case BRIDGE_DASH -> { top = 0xFF0F172A; bot = 0xFF334155; }
            case DICE_DUEL -> { top = 0xFF064E3B; bot = 0xFF047857; }
            case FALLING_ANVILS -> { top = 0xFF1E293B; bot = 0xFF475569; }
            case BOW_ARENA -> { top = 0xFF3B2414; bot = 0xFF92400E; }
            case SPIN_THE_WHEEL, ROULETTE_RING, AMBER_PLINKO, MYSTERY_CHESTS -> { top = 0xFF1E1B4B; bot = 0xFF3730A3; }
            default -> { top = 0xFF2563EB; bot = 0xFF60A5FA; }
        }
        int bands = 8;
        for (int b = 0; b < bands; b++) {
            g.fill(ax, ay + (b * ah) / bands, ax + aw, ay + ((b + 1) * ah) / bands, Theme.mix(top, bot, b / (float) (bands - 1)));
        }
        if (mode != GiveawayManager.GameMode.DICE_DUEL && mode != GiveawayManager.GameMode.RISING_LAVA) {
            int cloudCol = (mode == GiveawayManager.GameMode.METEOR_DROP || mode == GiveawayManager.GameMode.LAVA_PARKOUR) ? 0x33FCA5A5 : 0x55FFFFFF;
            for (int c = 0; c < 4; c++) {
                int cw = 36 + (c % 2) * 20;
                int cx = ax + (((int) (age * 0.015) + c * 150) % (aw + cw)) - cw;
                int cy = ay + 10 + (c % 3) * 14;
                int x0 = Math.max(ax + 1, cx), x1 = Math.min(ax + aw - 1, cx + cw);
                if (x1 > x0) {
                    g.fill(x0, cy, x1, cy + 7, cloudCol);
                    g.fill(x0 + 4, cy - 4, Math.max(x0 + 4, x1 - 6), cy, cloudCol);
                }
            }
        }
    }

    private double[] computeRaceProg(float t) {
        double[] prog = new double[players.size()];
        for (int i = 0; i < players.size(); i++) {
            double surge = Math.sin(t * 9.0 + wavePhase.get(i)) * 0.055 * (1.0 - t);
            prog[i] = Math.max(0.0, Math.min(1.0, t * speeds.get(i) * 1.05 + surge));
        }
        return prog;
    }

    // ==================== 1. DINO RACE (RIDING DINOSAURS!) ====================
    private void renderDinoRace(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order) {
        int skyH = 48, trackY = ay + skyH, trackH = ah - skyH;
        // Volcano + palm trees horizon
        int vx = ax + aw / 2 - 42;
        g.fill(vx, trackY - 38, vx + 84, trackY, 0xFF3F2E21);
        g.fill(vx + 18, trackY - 48, vx + 66, trackY - 38, 0xFF573D2B);
        g.fill(vx + 28, trackY - 50, vx + 56, trackY - 46, 0xFFF97316);
        for (int px = ax + 24; px < ax + aw - 30; px += 92) drawTinyTree(g, px, trackY - 2, 0xFF16A34A);

        int count = Math.min(7, players.size());
        int laneH = Math.max(26, trackH / Math.max(1, count));
        int finishX = ax + aw - 38;
        double[] prog = computeRaceProg(t);
        order.sort(Comparator.comparingDouble((Integer idx) -> prog[idx]).reversed());

        for (int fx = ax + 1; fx < finishX; fx += 14) {
            g.fill(fx, trackY - 2, Math.min(finishX, fx + 7), trackY + 2, ((fx / 14) % 2 == 0) ? 0xFFEF4444 : 0xFFFFFFFF);
        }
        for (int i = 0; i < count; i++) {
            String ign = players.get(i);
            int ly = trackY + 2 + i * laneH;
            g.fill(ax + 1, ly, finishX, Math.min(ay + ah - 1, ly + laneH - 1), (i % 2 == 0) ? 0xFF3B6E22 : 0xFF4A7F2C);
            int px = ax + 26 + (int) Math.round(prog[i] * (finishX - ax - 58));
            int leg = (int) Math.round(Math.sin(age * 0.022 + i) * 3.0);
            int gy = ly + Math.min(laneH - 2, 23);
            int db = DINO_BODY[i % DINO_BODY.length], dbe = DINO_BELLY[i % DINO_BELLY.length];
            int dy = gy - 12 - Math.abs(leg) / 2;
            g.fill(px - 10, dy + 3 + (leg > 0 ? 1 : 0), px - 2, dy + 6 + (leg > 0 ? 1 : 0), db);
            g.fill(px - 14, dy + 4, px - 9, dy + 6, dbe);
            g.fill(px - 2, dy + 1, px + 14, dy + 9, db);
            g.fill(px, dy + 6, px + 12, dy + 9, dbe);
            g.fill(px + 1 + leg, dy + 9, px + 4 + leg, gy, db);
            g.fill(px + 9 - leg, dy + 9, px + 12 - leg, gy, db);
            g.fill(px + 12, dy - 4, px + 18, dy + 5, db);
            g.fill(px + 16, dy - 6, px + 24, dy + 1, db);
            g.fill(px + 19, dy - 4, px + 21, dy - 2, Theme.AMBER_GOLD);
            g.fill(px + 18, dy + 1, px + 23, dy + 2, 0xFFFFFFFF);
            g.fill(px + 2, dy - 6, px + 10, dy + 2, SHIRT_COLS[i % SHIRT_COLS.length]);
            gm.drawSkinHead(g, ign, px + 2, dy - 16, 1);
            drawNameTag(g, ign, px + 6, dy - 25, order.get(0) == i, false);
        }
        drawFinishArch(g, finishX, trackY, ay + ah - 1, age);
    }

    // ==================== 2. BRIDGE DASH (CRUMBLING PLANKS!) ====================
    private void renderBridgeDash(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order) {
        int count = Math.min(7, players.size());
        int laneH = Math.max(26, (ah - 24) / Math.max(1, count));
        int finishX = ax + aw - 38;
        double[] prog = computeRaceProg(t);
        order.sort(Comparator.comparingDouble((Integer idx) -> prog[idx]).reversed());

        for (int i = 0; i < count; i++) {
            String ign = players.get(i);
            int ly = ay + 16 + i * laneH;
            int px = ax + 24 + (int) Math.round(prog[i] * (finishX - ax - 54));
            int gy = ly + Math.min(laneH - 2, 22);
            // Draw only bridge planks ahead of racer — behind collapses into the void!
            for (int bx = Math.max(ax + 4, px - 14); bx < finishX; bx += 16) {
                g.fill(bx, gy, Math.min(finishX, bx + 13), gy + 5, 0xFF92400E);
                g.fill(bx, gy, Math.min(finishX, bx + 13), gy + 2, 0xFFD97706);
            }
            // Falling plank behind
            if (px > ax + 36) g.fill(px - 26, gy + 8 + ((int) (age / 20) % 10), px - 15, gy + 12 + ((int) (age / 20) % 10), 0x8878350F);
            int swing = (int) Math.round(Math.sin(age * 0.025 + i) * 3.0);
            drawFullBodyCharacter(g, gm, ign, px + 6, gy, swing, order.get(0) == i, false, i);
        }
        drawFinishArch(g, finishX, ay + 10, ay + ah - 1, age);
    }

    // ==================== 3. LAVA PARKOUR (ASCENDING JUMPING STONES!) ====================
    private void renderLavaParkour(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order) {
        // Bubbling lava pit along bottom
        g.fill(ax + 1, ay + ah - 28, ax + aw - 1, ay + ah - 1, 0xFFEA580C);
        for (int lx = ax + 4; lx < ax + aw - 8; lx += 18) {
            int bub = (int) Math.round(Math.sin(age * 0.015 + lx) * 2);
            g.fill(lx, ay + ah - 28 + bub, lx + 10, ay + ah - 24 + bub, 0xFFFDE047);
        }
        // Stepping stone pillars leading up to golden finish summit
        int steps = 7;
        for (int s = 0; s < steps; s++) {
            int sx = ax + 24 + s * ((aw - 120) / steps);
            int sy = ay + ah - 40 - s * ((ah - 82) / steps);
            g.fill(sx, sy, sx + 34, ay + ah - 28, 0xFF334155);
            g.fill(sx, sy, sx + 34, sy + 4, s == steps - 1 ? Theme.AMBER_GOLD : 0xFF64748B);
        }
        double[] prog = computeRaceProg(t);
        order.sort(Comparator.comparingDouble((Integer idx) -> prog[idx]).reversed());
        int count = Math.min(8, players.size());
        for (int i = 0; i < count; i++) {
            double p = prog[i];
            int px = ax + 36 + (int) Math.round(p * (aw - 135));
            int jumpArc = (int) Math.round(Math.abs(Math.sin(p * Math.PI * 6.0)) * 18.0);
            int py = ay + ah - 40 - (int) Math.round(p * (ah - 88)) - jumpArc;
            drawFullBodyCharacter(g, gm, players.get(i), px, py, 2, order.get(0) == i, false, i);
        }
    }

    // ==================== 4. ELYTRA GLIDER (CANYON RINGS!) ====================
    private void renderElytraGlider(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order) {
        // Golden glowing canyon hoop rings scrolling left
        for (int r = 0; r < 5; r++) {
            int rx = ax + aw - 40 - (((int) (age * 0.09) + r * 120) % (aw - 40));
            int ry = ay + 48 + (r % 3) * 48;
            drawBorder(g, rx, ry - 22, 10, 44, Theme.AMBER_GOLD);
            drawBorder(g, rx + 2, ry - 20, 6, 40, 0xFFFFFCE8);
        }
        double[] prog = computeRaceProg(t);
        order.sort(Comparator.comparingDouble((Integer idx) -> prog[idx]).reversed());
        int count = Math.min(7, players.size());
        for (int i = 0; i < count; i++) {
            int px = ax + 24 + (int) Math.round(prog[i] * (aw - 140));
            int py = ay + 36 + i * Math.max(24, (ah - 64) / Math.max(1, count)) + (int) Math.round(Math.sin(age * 0.008 + i) * 7.0);
            // Spread Elytra wings + wind trail
            g.fill(px - 22, py + 2, px - 6, py + 4, 0x77FFFFFF);
            g.fill(px - 10, py - 5, px + 4, py + 7, 0xFF475569);
            g.fill(px - 8, py - 3, px + 2, py + 5, 0xFFCBD5E1);
            gm.drawSkinHead(g, players.get(i), px + 2, py - 4, 1);
            drawNameTag(g, players.get(i), px + 6, py - 14, order.get(0) == i, false);
        }
    }

    // ==================== 5. BOAT ICE DRIFT (BLUE ICE CIRCUIT!) ====================
    private void renderBoatIceDrift(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order) {
        int count = Math.min(7, players.size());
        int trackY = ay + 34, laneH = Math.max(26, (ah - 44) / Math.max(1, count));
        int finishX = ax + aw - 38;
        double[] prog = computeRaceProg(t);
        order.sort(Comparator.comparingDouble((Integer idx) -> prog[idx]).reversed());
        for (int i = 0; i < count; i++) {
            int ly = trackY + i * laneH;
            g.fill(ax + 1, ly, finishX, Math.min(ay + ah - 1, ly + laneH - 1), (i % 2 == 0) ? 0xFF0EA5E9 : 0xFF38BDF8);
            int drift = (int) Math.round(Math.sin(age * 0.012 + i) * 3.0);
            int px = ax + 24 + (int) Math.round(prog[i] * (finishX - ax - 54));
            int gy = ly + Math.min(laneH - 2, 22) + drift;
            // Ice spray particles behind boat
            g.fill(Math.max(ax + 10, px - 12), gy - 4, px - 6, gy, 0xAAFFFFFF);
            g.fill(px - 4, gy - 6, px + 18, gy, 0xFF78350F);
            g.fill(px - 2, gy - 4, px + 16, gy - 1, 0xFFD97706);
            gm.drawSkinHead(g, players.get(i), px + 2, gy - 14, 1);
            drawNameTag(g, players.get(i), px + 7, gy - 23, order.get(0) == i, false);
        }
        drawFinishArch(g, finishX, trackY, ay + ah - 1, age);
    }

    // ==================== 6 & 9. METEOR DROP / FALLING ANVILS ====================
    private void renderHazardSurvival(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order, String kind) {
        int cx = ax + aw / 2, cy = ay + ah / 2 + 16;
        int rx = Math.min(aw / 2 - 14, 220), ry = Math.min(ah / 2 - 22, 68);
        drawEllipse(g, cx, cy + 12, rx, ry, kind.equals("ANVIL") ? 0xFF1E293B : 0xFF451A03);
        drawEllipse(g, cx, cy + 4, rx, ry, kind.equals("ANVIL") ? 0xFF475569 : 0xFF78350F);

        for (int m = 0; m < 7; m++) {
            int tx = ax + 30 + ((m * 91) % Math.max(40, aw - 80));
            int ty = cy - 28 + ((m * 37) % 64);
            float p = ((age * 0.0011f + m * 0.27f) % 1f);
            // Ground warning crosshair / shadow
            g.fill(tx - (int) (p * 9), ty - 3, tx + (int) (p * 9), ty + 3, kind.equals("ANVIL") ? 0x66000000 : 0x66EF4444);
            int hy = ay + (int) (p * (ty - ay));
            if (kind.equals("ANVIL")) {
                g.fill(tx - 6, hy - 8, tx + 6, hy - 4, 0xFF94A3B8);
                g.fill(tx - 3, hy - 4, tx + 3, hy, 0xFF1E293B);
                g.fill(tx - 7, hy, tx + 7, hy + 3, 0xFF334155);
            } else {
                int mx = tx - (int) ((1f - p) * 26);
                g.fill(mx - 6, hy - 10, mx + 2, hy - 2, 0x88F97316);
                g.fill(mx - 3, hy - 3, mx + 4, hy + 4, Theme.INGEN_RED);
                g.fill(mx - 1, hy - 1, mx + 3, hy + 3, Theme.AMBER_GOLD);
            }
        }
        renderSurvivalPlayers(g, ax, ay, aw, ah, t, age, gm, order, cx, cy, rx, ry);
    }

    // ==================== 7 & 8. TNT RUN / SPLEEF ARENA ====================
    private void renderTileDropSurvival(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order, boolean snow) {
        int cols = 10, rows = 5;
        int tw = Math.max(24, (aw - 120) / cols), th = 22;
        int gx = ax + 24, gy = ay + 64;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                float dropThreshold = ((r * 7 + c * 13) % 19) / 22f;
                if (t > dropThreshold + 0.12f) continue; // Tile vanished!
                boolean warn = t > dropThreshold;
                int x = gx + c * tw, y = gy + r * th;
                int col = warn ? (snow ? 0xFF7DD3FC : Theme.INGEN_RED) : (((r + c) % 2 == 0) ? (snow ? 0xFFE2E8F0 : 0xFFDC2626) : (snow ? 0xFFCBD5E1 : 0xFF991B1B));
                g.fill(x + 1, y + 1, x + tw - 1, y + th - 1, col);
                if (!snow && !warn) g.fill(x + 1, y + th / 2 - 2, x + tw - 1, y + th / 2 + 2, 0xCCFFFFFF);
            }
        }
        renderSurvivalPlayers(g, ax, ay, aw, ah, t, age, gm, order, gx + (cols * tw) / 2, gy + (rows * th) / 2, (cols * tw) / 2 - 12, (rows * th) / 2 - 8);
    }

    // ==================== 10. RISING LAVA ====================
    private void renderRisingLava(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order) {
        int lavaH = (int) (ah * (0.14f + t * 0.62f));
        g.fill(ax + 1, ay + ah - lavaH, ax + aw - 1, ay + ah - 1, 0xFFEA580C);
        for (int lx = ax + 4; lx < ax + aw - 8; lx += 16) {
            int bub = (int) Math.round(Math.sin(age * 0.015 + lx) * 3);
            g.fill(lx, ay + ah - lavaH + bub, lx + 9, ay + ah - lavaH + bub + 4, 0xFFFDE047);
        }
        order.sort((a, b) -> a == winnerIdx ? -1 : (b == winnerIdx ? 1 : Double.compare(elimTimes.get(b), elimTimes.get(a))));
        int count = Math.min(10, players.size());
        for (int i = 0; i < count; i++) {
            int px = ax + 36 + i * ((aw - 150) / Math.max(1, count));
            boolean alive = t < elimTimes.get(i);
            int targetY = alive ? (ay + 48 + (i % 3) * 24) : (ay + ah - lavaH + 14);
            g.fill(px - 14, targetY, px + 14, targetY + 5, 0xFF475569);
            drawFullBodyCharacter(g, gm, players.get(i), px, targetY, alive ? (int) Math.round(Math.sin(age * 0.02 + i) * 2) : 0, i == winnerIdx && t > 0.5f, !alive, i);
        }
    }

    private void renderSurvivalPlayers(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order, int cx, int cy, int rx, int ry) {
        int aliveNow = 0;
        for (int i = 0; i < players.size(); i++) if (t < elimTimes.get(i)) aliveNow++;
        order.sort((a, b) -> a == winnerIdx ? -1 : (b == winnerIdx ? 1 : Double.compare(elimTimes.get(b), elimTimes.get(a))));
        int count = Math.min(16, players.size());
        for (int i = 0; i < count; i++) {
            boolean alive = t < elimTimes.get(i);
            double ang = (i / (double) Math.max(1, count)) * Math.PI * 2.0 + age * 0.0014;
            int px = cx + (int) Math.round(Math.cos(ang) * (rx * 0.65));
            int py = cy + (int) Math.round(Math.sin(ang) * (ry * 0.65));
            drawFullBodyCharacter(g, gm, players.get(i), px, py, alive ? (int) Math.round(Math.sin(age * 0.02 + i) * 2) : 0, i == winnerIdx && t > 0.5f, !alive, i);
        }
        String badge = "ALIVE: " + aliveNow + " / " + players.size();
        int bw = font.width(badge) + 10;
        g.fill(ax + aw - bw - 6, ay + 6, ax + aw - 6, ay + 19, 0xCC0F172A);
        drawBorder(g, ax + aw - bw - 6, ay + 6, bw, 13, Theme.JUNGLE_GREEN);
        g.drawString(font, badge, ax + aw - bw - 1, ay + 9, Theme.JUNGLE_GREEN, false);
    }

    // ==================== 11. SPIN THE WHEEL ====================
    private void renderSpinWheel(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order) {
        int count = Math.min(12, players.size());
        int cx = ax + aw / 2 - 20, cy = ay + ah / 2 + 4, rOuter = Math.min(aw, ah) / 2 - 20;
        double ease = 1.0 - Math.pow(1.0 - t, 3.0);
        double rot = ease * (Math.PI * 10.0) - (winnerIdx / (double) Math.max(1, count)) * Math.PI * 2.0 * ease - Math.PI / 2.0 * ease;
        for (int a = 0; a < 120; a++) {
            double ang = (a / 120.0) * Math.PI * 2.0 + rot;
            int col = WHEEL_COLS[((int) Math.floor((a / 120.0) * count)) % WHEEL_COLS.length];
            for (int r = rOuter - 22; r <= rOuter; r += 4) {
                g.fill(cx + (int) Math.round(Math.cos(ang) * r) - 2, cy + (int) Math.round(Math.sin(ang) * r) - 2,
                        cx + (int) Math.round(Math.cos(ang) * r) + 2, cy + (int) Math.round(Math.sin(ang) * r) + 2, col);
            }
        }
        for (int i = 0; i < count; i++) {
            double ang = (i / (double) Math.max(1, count)) * Math.PI * 2.0 + rot;
            int px = cx + (int) Math.round(Math.cos(ang) * (rOuter - 8));
            int py = cy + (int) Math.round(Math.sin(ang) * (rOuter - 8));
            gm.drawSkinHead(g, players.get(i), px - 8, py - 8, 2);
            drawNameTag(g, players.get(i), px, py - 18, i == winnerIdx && t > 0.85f, false);
        }
        g.fill(cx - 18, cy - 10, cx + 18, cy + 10, 0xFF0F172A);
        drawBorder(g, cx - 18, cy - 10, 36, 20, Theme.AMBER_GOLD);
        g.drawString(font, "SPIN", cx - 11, cy - 4, Theme.AMBER_GOLD, false);
        g.fill(cx - 5, cy - rOuter - 14, cx + 5, cy - rOuter - 2, Theme.AMBER_GOLD);
    }

    // ==================== 12. AMBER PLINKO ====================
    private void renderAmberPlinko(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order) {
        int count = Math.min(10, players.size());
        for (int r = 0; r < 5; r++) {
            int pegs = r + 4;
            int startX = ax + (aw - 100 - pegs * 30) / 2 + 15;
            int py = ay + 24 + r * ((ah - 82) / 5);
            for (int p = 0; p < pegs; p++) g.fill(startX + p * 30 - 2, py - 2, startX + p * 30 + 2, py + 2, 0xFFFFFFFF);
        }
        int slotW = Math.max(30, (aw - 120) / Math.max(1, count));
        int winX = ax + 12 + winnerIdx * slotW + slotW / 2;
        for (int i = 0; i < count; i++) {
            int sx = ax + 12 + i * slotW, sy = ay + ah - 34;
            boolean isWin = (i == winnerIdx && t >= 0.96f);
            g.fill(sx + 1, sy, sx + slotW - 1, sy + 28, isWin ? 0x66FBBF24 : 0xCC1E293B);
            drawBorder(g, sx + 1, sy, slotW - 2, 28, isWin ? Theme.AMBER_GOLD : 0xFF475569);
            gm.drawSkinHead(g, players.get(i), sx + slotW / 2 - 8, sy + 8, 2);
            drawNameTag(g, players.get(i), sx + slotW / 2, sy - 9, isWin, false);
        }
        float bx = ax + (aw - 108) / 2f + (winX - (ax + (aw - 108) / 2f)) * (t * t) + (float) Math.sin(t * Math.PI * 7.0) * 28f * (1f - t);
        float by = ay + 10f + t * (ah - 50f);
        g.fill((int) bx - 5, (int) by - 5, (int) bx + 5, (int) by + 5, Theme.AMBER_GOLD);
        g.fill((int) bx - 2, (int) by - 2, (int) bx + 2, (int) by + 2, 0xFFFFFCE8);
    }

    // ==================== 13. MYSTERY CHESTS ====================
    private void renderMysteryChests(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order) {
        int count = Math.min(10, players.size());
        int cols = Math.min(5, Math.max(2, count)), rows = (int) Math.ceil(count / (double) cols);
        int cellW = (aw - 100) / cols, cellH = ah / Math.max(1, rows);
        for (int i = 0; i < count; i++) {
            int cx = ax + (i % cols) * cellW + cellW / 2;
            int cy = ay + (i / cols) * cellH + cellH / 2 + 12;
            boolean open = t > 0.72f;
            boolean isWin = (i == winnerIdx);
            int shake = (!open && t > 0.35f) ? (int) Math.round(Math.sin(age * 0.04 + i) * 2) : 0;
            g.fill(cx - 14 + shake, cy - 8, cx + 14 + shake, cy + 8, open && isWin ? Theme.AMBER_GOLD : 0xFF78350F);
            drawBorder(g, cx - 14 + shake, cy - 8, 28, 16, 0xFFD97706);
            g.fill(cx - 2 + shake, cy - 2, cx + 2 + shake, cy + 3, 0xFFFDE047);
            if (open && isWin) g.fill(cx - 10, cy - 26, cx + 10, cy - 8, 0x55FBBF24);
            gm.drawSkinHead(g, players.get(i), cx - 8, cy - 26, 2);
            drawNameTag(g, players.get(i), cx, cy - 36, open && isWin, open && !isWin);
        }
    }

    // ==================== 14. DICE DUEL (REAL PIP DICE!) ====================
    private void renderDiceDuel(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order) {
        int count = Math.min(10, players.size());
        int cols = Math.min(5, Math.max(2, count)), rows = (int) Math.ceil(count / (double) cols);
        int cellW = (aw - 100) / cols, cellH = ah / Math.max(1, rows);
        for (int i = 0; i < count; i++) {
            int cx = ax + (i % cols) * cellW + cellW / 2;
            int cy = ay + (i / cols) * cellH + cellH / 2;
            int roll = (t >= 0.85f) ? (i == winnerIdx ? 6 : (1 + (i % 5))) : (1 + ((int) (age / 90 + i * 3) % 6));
            drawFullBodyCharacter(g, gm, players.get(i), cx - 12, cy + 16, 0, i == winnerIdx && t >= 0.85f, false, i);
            int dx = cx + 6, dy = cy - 4;
            g.fill(dx, dy, dx + 18, dy + 18, 0xFFF8FAFC);
            drawBorder(g, dx, dy, 18, 18, i == winnerIdx && t >= 0.85f ? Theme.AMBER_GOLD : 0xFF334155);
            // Draw real dice pips
            int pc = 0xFF0F172A;
            if (roll % 2 == 1) g.fill(dx + 8, dy + 8, dx + 10, dy + 10, pc);
            if (roll >= 2) { g.fill(dx + 4, dy + 4, dx + 6, dy + 6, pc); g.fill(dx + 12, dy + 12, dx + 14, dy + 14, pc); }
            if (roll >= 4) { g.fill(dx + 12, dy + 4, dx + 14, dy + 6, pc); g.fill(dx + 4, dy + 12, dx + 6, dy + 14, pc); }
            if (roll == 6) { g.fill(dx + 4, dy + 8, dx + 6, dy + 10, pc); g.fill(dx + 12, dy + 8, dx + 14, dy + 10, pc); }
        }
    }

    // ==================== 15. ROULETTE RING (SWEEPING SPOTLIGHT!) ====================
    private void renderRouletteRing(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order) {
        int count = Math.min(12, players.size());
        int cx = ax + aw / 2 - 24, cy = ay + ah / 2 + 4, rad = Math.min(aw - 130, ah - 60) / 2;
        int active = t >= 1f ? winnerIdx : ((int) (Math.pow(t, 0.42) * 36 + winnerIdx) % Math.max(1, count));
        for (int i = 0; i < count; i++) {
            double ang = (i / (double) Math.max(1, count)) * Math.PI * 2.0;
            int px = cx + (int) Math.round(Math.cos(ang) * rad);
            int py = cy + (int) Math.round(Math.sin(ang) * (rad * 0.72));
            if (i == active) {
                g.fill(px - 16, py - 24, px + 16, py + 16, 0x55FBBF24);
                drawBorder(g, px - 16, py - 24, 32, 40, Theme.AMBER_GOLD);
            }
            gm.drawSkinHead(g, players.get(i), px - 8, py - 8, 2);
            drawNameTag(g, players.get(i), px, py - 18, i == active, false);
        }
    }

    // ==================== 16. COIN FLIP 1v1 ====================
    private void renderCoinFlip(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order) {
        int cx = ax + aw / 2 - 20, cy = ay + ah / 2 - 4;
        String challenger = players.get((winnerIdx + 1) % players.size());
        // Left vs Right duelists
        drawFullBodyCharacter(g, gm, players.get(winnerIdx), cx - 72, cy + 28, 0, t > 0.85f, false, winnerIdx);
        drawFullBodyCharacter(g, gm, challenger, cx + 72, cy + 28, 0, false, t > 0.85f, (winnerIdx + 1) % players.size());
        // Giant spinning coin in center
        int wSpin = Math.max(4, (int) Math.round(Math.abs(Math.cos(age * 0.015)) * 28));
        g.fill(cx - wSpin, cy - 28, cx + wSpin, cy + 28, Theme.AMBER_GOLD);
        drawBorder(g, cx - wSpin, cy - 28, wSpin * 2, 56, 0xFFFFFCE8);
        if (wSpin > 12) g.drawString(font, t > 0.85f ? "WIN" : "?", cx - 9, cy - 4, 0xFF78350F, false);
    }

    // ==================== 17 & 20. SUMO KNOCKBACK / KING OF HILL (GRASSY ISLAND!) ====================
    private void renderFloatingIslandBattle(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order, boolean kingMode) {
        int cx = ax + aw / 2, cy = ay + ah / 2 + 16;
        drawEllipse(g, cx, cy + 16, Math.min(aw / 2 - 12, 225), Math.min(ah / 2 - 22, 72), 0xFF5C3A21);
        drawEllipse(g, cx, cy + 6, Math.min(aw / 2 - 12, 225), Math.min(ah / 2 - 22, 72), 0xFF78C23D);
        drawEllipse(g, cx, cy + 2, Math.min(aw / 3, 150), Math.min(ah / 3, 46), 0xFF5C3A21);
        drawEllipse(g, cx, cy - 4, Math.min(aw / 3, 150), Math.min(ah / 3, 46), 0xFF8CD646);
        drawEllipse(g, cx, cy - 6, 56, 20, 0xFFB45309);
        drawEllipse(g, cx, cy - 11, 56, 20, 0xFFFACC15);
        if (kingMode) g.fill(cx - 24, ay + 1, cx + 24, cy - 12, 0x33FACC15); // Golden capture beam!

        drawTinyTree(g, cx - Math.min(aw / 2 - 30, 190), cy - 4, 0xFF4ADE80);
        drawTinyTree(g, cx + Math.min(aw / 2 - 30, 190), cy - 4, 0xFF4ADE80);
        drawTinyTree(g, cx - Math.min(aw / 2 - 60, 145), cy + 34, 0xFF22C55E);
        drawTinyTree(g, cx + Math.min(aw / 2 - 60, 145), cy + 34, 0xFF22C55E);

        order.sort((a, b) -> a == winnerIdx ? -1 : (b == winnerIdx ? 1 : Double.compare(elimTimes.get(b), elimTimes.get(a))));
        int count = Math.min(18, players.size());
        for (int i = 0; i < count; i++) {
            boolean alive = t < elimTimes.get(i);
            double ang = (i / (double) Math.max(1, count)) * Math.PI * 2.0 + age * 0.0018;
            double distX = alive ? (i == winnerIdx ? (1.0 - t) * 90.0 : 56.0 + Math.sin(age * 0.005 + i) * 30.0 + (i % 3) * 24.0)
                    : Math.min(aw / 2.0 - 20, 165.0 + (t - elimTimes.get(i)) * 40.0);
            int px = Math.max(ax + 16, Math.min(ax + aw - 16, cx + (int) Math.round(Math.cos(ang) * distX)));
            int py = Math.max(ay + 36, Math.min(ay + ah - 8, cy + (int) Math.round(Math.sin(ang) * distX * 0.34)));
            drawFullBodyCharacter(g, gm, players.get(i), px, py, alive ? (int) Math.round(Math.sin(age * 0.02 + i) * 2) : 0, i == winnerIdx && t > 0.35f, !alive, i);
        }
    }

    // ==================== 18. BOW ARENA (FLYING ARROWS!) ====================
    private void renderBowArena(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order) {
        int count = Math.min(8, players.size());
        for (int a = 0; a < 5; a++) {
            int arrowX = ax + (((int) (age * 0.25) + a * 110) % Math.max(40, aw - 30));
            int arrowY = ay + 48 + a * 34;
            g.fill(arrowX, arrowY, arrowX + 16, arrowY + 2, 0xFF78350F);
            g.fill(arrowX + 14, arrowY - 1, arrowX + 18, arrowY + 3, 0xFFE2E8F0);
            g.fill(arrowX - 3, arrowY - 2, arrowX + 1, arrowY + 4, 0xFFFFFFFF);
        }
        order.sort((a, b) -> a == winnerIdx ? -1 : (b == winnerIdx ? 1 : Double.compare(elimTimes.get(b), elimTimes.get(a))));
        for (int i = 0; i < count; i++) {
            boolean alive = t < elimTimes.get(i);
            int px = (i % 2 == 0) ? (ax + 54 + (i / 2) * 34) : (ax + aw - 140 - (i / 2) * 28);
            int py = ay + 56 + (i / 2) * 44;
            drawFullBodyCharacter(g, gm, players.get(i), px, py, 0, i == winnerIdx && t > 0.6f, !alive, i);
        }
    }

    // ==================== 19. RPS TOURNEY (ROCK / PAPER / SCISSORS!) ====================
    private void renderRpsTourney(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm, List<Integer> order) {
        String[] picks = {"R", "P", "S"};
        int count = Math.min(10, players.size());
        int cols = Math.min(5, Math.max(2, count)), rows = (int) Math.ceil(count / (double) cols);
        int cellW = (aw - 100) / cols, cellH = ah / Math.max(1, rows);
        order.sort((a, b) -> a == winnerIdx ? -1 : (b == winnerIdx ? 1 : Double.compare(elimTimes.get(b), elimTimes.get(a))));
        for (int i = 0; i < count; i++) {
            boolean alive = t < elimTimes.get(i);
            int cx = ax + (i % cols) * cellW + cellW / 2;
            int cy = ay + (i / cols) * cellH + cellH / 2 + 12;
            String pick = picks[((int) (age / 240) + i) % 3];
            g.fill(cx - 10, cy - 48, cx + 10, cy - 36, alive ? 0xFF1E293B : 0x88450A0A);
            drawBorder(g, cx - 10, cy - 48, 20, 12, i == winnerIdx ? Theme.AMBER_GOLD : Theme.CREAM_TEXT);
            g.drawString(font, pick, cx - 3, cy - 45, alive ? Theme.AMBER_GOLD : Theme.INGEN_RED, false);
            drawFullBodyCharacter(g, gm, players.get(i), cx, cy, 0, i == winnerIdx && t > 0.6f, !alive, i);
        }
    }

    // ==================== SHARED HELPERS ====================
    private void drawFinishArch(GuiGraphics g, int finishX, int y0, int y1, long age) {
        for (int yy = y0; yy < y1; yy += 6) {
            boolean even = ((yy / 6) % 2 == 0);
            g.fill(finishX, yy, finishX + 5, Math.min(y1, yy + 3), even ? 0xFFFFFFFF : 0xFF111827);
            g.fill(finishX + 5, yy, finishX + 10, Math.min(y1, yy + 3), even ? 0xFF111827 : 0xFFFFFFFF);
        }
        g.fill(finishX - 2, y0 - 10, finishX + 12, y0, ((age / 200) % 2 == 0) ? Theme.AMBER_GOLD : 0xFFFFFFFF);
        g.drawString(font, "FIN", finishX - 1, y0 - 8, 0xFF111827, false);
    }

    private void drawFullBodyCharacter(GuiGraphics g, GiveawayManager gm, String ign, int cx, int groundY, int legSwing, boolean isLeader, boolean hitFlash, int idx) {
        int shirt = hitFlash ? 0xFFEF4444 : SHIRT_COLS[idx % SHIRT_COLS.length];
        int pants = hitFlash ? 0xFF991B1B : 0xFF1E3A8A;
        g.fill(cx - 5, groundY - 1, cx + 5, groundY + 1, 0x44000000);
        g.fill(cx - 4, groundY - 7 + legSwing / 2, cx - 1, groundY, pants);
        g.fill(cx + 1, groundY - 7 - legSwing / 2, cx + 4, groundY, pants);
        g.fill(cx - 4, groundY - 15, cx + 4, groundY - 7, shirt);
        g.fill(cx - 6, groundY - 14 - legSwing / 2, cx - 4, groundY - 8 - legSwing / 2, shirt);
        g.fill(cx + 4, groundY - 14 + legSwing / 2, cx + 6, groundY - 8 + legSwing / 2, shirt);
        gm.drawSkinHead(g, ign, cx - 4, groundY - 23, 1);
        if (hitFlash) g.fill(cx - 4, groundY - 23, cx + 4, groundY - 15, 0x66EF4444);
        if (isLeader) {
            g.fill(cx - 4, groundY - 26, cx + 4, groundY - 23, Theme.AMBER_GOLD);
            g.fill(cx - 1, groundY - 29, cx + 1, groundY - 26, Theme.AMBER_GOLD);
        }
        drawNameTag(g, ign, cx, groundY - (isLeader ? 37 : 32), isLeader, hitFlash);
    }

    private void drawNameTag(GuiGraphics g, String ign, int cx, int y, boolean gold, boolean red) {
        String lbl = ign == null ? "" : (ign.length() > 11 ? ign.substring(0, 11) : ign);
        int tw = font.width(lbl);
        g.fill(cx - tw / 2 - 2, y - 1, cx + tw / 2 + 2, y + 8, 0xAA0B0F14);
        g.drawString(font, lbl, cx - tw / 2, y, gold ? Theme.AMBER_GOLD : (red ? 0xFFF87171 : 0xFFFFFFFF), false);
    }

    private void drawLeaderboardCard(GuiGraphics g, int x, int y, int w, int h, List<Integer> order) {
        g.fill(x, y, x + w, y + h, 0xD80F172A);
        drawBorder(g, x, y, w, h, Theme.AMBER_GOLD);
        g.fill(x + 1, y + 1, x + w - 1, y + 12, 0xCC1E293B);
        g.drawString(font, "★ Leaders", x + 6, y + 3, Theme.AMBER_GOLD, false);
        for (int i = 0; i < Math.min(3, order.size()); i++) {
            int ry = y + 15 + i * 9;
            String nm = players.get(order.get(i));
            if (nm.length() > 9) nm = nm.substring(0, 9);
            int badgeCol = i == 0 ? Theme.AMBER_GOLD : (i == 1 ? 0xFFCBD5E1 : 0xFFFB923C);
            g.fill(x + 5, ry, x + 13, ry + 7, badgeCol);
            g.drawString(font, String.valueOf(i + 1), x + 7, ry, 0xFF0F172A, false);
            g.drawString(font, nm, x + 17, ry, i == 0 ? Theme.AMBER_GOLD : 0xFFE5E7EB, false);
        }
    }

    /**
     * Compact, clean center victory podium: crowned winning player standing next to a
     * randomly selected pixel-art dinosaur (T-Rex, Brachiosaurus, Mosasaurus, Pterodactyl, or Raptor).
     */
    private void drawWinnerWithDino(GuiGraphics g, GiveawayManager gm, int cx, int cy, long age, String prize) {
        int bw = 196, bh = 96;
        int bx = cx - bw / 2;
        int by = cy - bh / 2;

        // Soft glow & compact dark floating stage
        g.fill(bx - 3, by - 3, bx + bw + 3, by + bh + 3, 0x33FBBF24);
        g.fill(bx + 3, by + 3, bx + bw + 3, by + bh + 3, 0xBB000000);
        g.fill(bx, by, bx + bw, by + bh, 0xEE0F141B);
        drawBorder(g, bx, by, bw, bh, Theme.AMBER_GOLD);
        g.fill(bx + 1, by + 1, bx + bw - 1, by + 2, Theme.AMBER_GOLD);

        // Ground pedestal strip inside stage
        int groundY = by + 64;
        g.fill(bx + 12, groundY, bx + bw - 12, groundY + 4, 0xFF3F6212);
        g.fill(bx + 12, groundY + 4, bx + bw - 12, groundY + 7, 0xFF5C3A21);

        // LEFT: Winning player wearing a golden crown with cheering arms!
        int px = cx - 44;
        int cheer = (int) Math.round(Math.abs(Math.sin(age * 0.012)) * 2.0);
        int py = groundY - cheer;
        int shirt = SHIRT_COLS[winnerIdx % SHIRT_COLS.length];
        g.fill(px - 6, py - 10, px - 1, py, 0xFF1E3A8A);
        g.fill(px + 1, py - 10, px + 6, py, 0xFF1E3A8A);
        g.fill(px - 6, py - 22, px + 6, py - 10, shirt);
        // Raised cheering arms
        g.fill(px - 10, py - 27 - cheer, px - 6, py - 16, shirt);
        g.fill(px + 6, py - 27 - cheer, px + 10, py - 16, shirt);
        // Real Minecraft skin head (2x)
        gm.drawSkinHead(g, winner, px - 8, py - 38, 2);
        // Golden Crown sitting on head!
        g.fill(px - 8, py - 42, px + 8, py - 38, Theme.AMBER_GOLD);
        g.fill(px - 8, py - 45, px - 5, py - 42, Theme.AMBER_GOLD);
        g.fill(px - 2, py - 47, px + 2, py - 42, Theme.AMBER_GOLD);
        g.fill(px + 5, py - 45, px + 8, py - 42, Theme.AMBER_GOLD);
        g.fill(px - 1, py - 41, px + 1, py - 39, 0xFFEF4444); // center ruby

        // RIGHT: Upgraded high-detail pixel-art Dinosaur sprite!
        int bob = (int) Math.round(Math.sin(age * 0.008) * 1.5);
        int ps = 2;
        String[] rows = DINO_SPRITES[victoryDinoIdx];
        int sw = rows[0].length() * ps;
        int sh = rows.length * ps;
        int dx = cx + 10 + (64 - sw) / 2;
        int dy = groundY - sh - (victoryDinoIdx == 3 ? 6 : (victoryDinoIdx == 2 ? 3 : 0)) + bob;
        if (victoryDinoIdx == 2) {
            g.fill(dx - 2, groundY - 2, dx + sw + 2, groundY, 0xFF0EA5E9);
        }
        drawSprite(g, rows, victoryDinoIdx, dx, dy, ps);

        // Crisp winner caption underneath stage
        String title = "★ " + winner + " ★";
        g.drawString(font, title, cx - font.width(title) / 2, by + 74, Theme.AMBER_GOLD, false);
        String sub = "with " + VICTORY_DINOS[victoryDinoIdx] + (prize.isEmpty() ? "" : ("  •  " + prize));
        g.drawString(font, sub, cx - font.width(sub) / 2, by + 84, 0xFF7DD3FC, false);
    }

    private void drawTinyTree(GuiGraphics g, int x, int groundY, int leafCol) {
        g.fill(x - 1, groundY - 12, x + 2, groundY, 0xFF5C3A21);
        g.fill(x - 7, groundY - 22, x + 8, groundY - 11, leafCol);
        g.fill(x - 4, groundY - 26, x + 5, groundY - 22, leafCol);
    }

    private void drawEllipse(GuiGraphics g, int cx, int cy, int rx, int ry, int color) {
        for (int dy = -ry; dy <= ry; dy++) {
            double norm = dy / (double) Math.max(1, ry);
            int hw = (int) Math.round(Math.sqrt(Math.max(0.0, 1.0 - norm * norm)) * rx);
            if (hw > 0) g.fill(cx - hw, cy + dy, cx + hw, cy + dy + 1, color);
        }
    }

    private void drawPill(GuiGraphics g, int x, int y, int w, int h, String text, int bg, int fg, int border, Runnable action) {
        int r = Math.min(5, Math.min(w, h) / 2 - 1);
        for (int row = 0; row < h; row++) {
            int dy = row < r ? r - row : (row >= h - r ? row - (h - r - 1) : 0);
            int inset = dy <= 0 ? 0 : r - (int) Math.floor(Math.sqrt(Math.max(0, r * r - dy * dy)));
            g.fill(x + inset, y + row, x + w - inset, y + row + 1, border);
            if (row > 0 && row < h - 1) g.fill(x + inset + 1, y + row, x + w - inset - 1, y + row + 1, bg);
        }
        g.drawString(font, text, x + (w - font.width(text)) / 2, y + (h - 7) / 2, fg, false);
        hitboxes.add(new HitRect(x, y, w, h, action));
    }

    private void drawBorder(GuiGraphics g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y, x + 1, y + h, col);
        g.fill(x + w - 1, y, x + w, y + h, col);
    }

    private static final String[][] DINO_SPRITES = {
        { // 0: T-Rex
            "................DDDDDD..",
            "...............DGLGGGGD.",
            "..............DGGGGEGNGD",
            "..............DGGGGGGGGD",
            "..............DGGGGGGGD.",
            "..............DMTTTTTD..",
            "..............DMMMMMD...",
            ".............DGGTTTTD...",
            "............DGGGGGGD....",
            "...........DGGGGGD......",
            "DD........DGGGLGGD......",
            "DGD......DGGGGGGGD......",
            ".DGD....DGGGGGGGDGDD....",
            "..DGGDDGGGGGGGBBD..D....",
            "...DGGGGGGGGGBBBBD......",
            "....DDGGGGGGGBBBD.......",
            "......DDGGGGGBBD........",
            "........DGGD.DGGD.......",
            "........DGD...DGD.......",
            "........DGD...DGD.......",
            ".......DGDD..DGDD......."
        },
        { // 1: Brachiosaurus
            ".................DDDD...",
            "................DGLGGD..",
            "................DGEWGGD.",
            "................DGGGGGD.",
            "................DGGGGD..",
            "...............DGGGD....",
            "...............DGGGD....",
            "..............DGLGGD....",
            "..............DGGGGD....",
            ".............DGGGGD.....",
            ".............DGSGGD.....",
            "............DGGGGGD.....",
            "...........DGGGSGGD.....",
            "..........DGGGGGGGD.....",
            ".......DDDGGGSGGGGGD....",
            ".....DDGGGGGGGGGGGGD....",
            "...DDGGGGSGGGGGBBGGD....",
            ".DDGGGGGGGGGGGBBBBGD....",
            "DGGGGGGGDGGGGGBBGGD.....",
            ".DDDD...DGGGD.DGGGD.....",
            "........DGGD...DGGD.....",
            "........DGGD...DGGD.....",
            "........DDDD...DDDD....."
        },
        { // 2: Mosasaurus
            "DD......................",
            "DCD................DDD..",
            ".DCD..............DLLCD.",
            ".DCCD...DDDDDD...DCCECCD",
            "..DCCDDDCLCCLLDDDCCCCCC.",
            "...DCCCCCCCCCCCCCCCTTTT.",
            "....DCCCCCCCCCCCCCMMMMM.",
            ".....DCCCCBBBCCCCCMTTTT.",
            "......DCBBBBBBBCCCDDDDD.",
            ".......DDDBBBDDDD.......",
            ".....DD...DCCD...WW.....",
            "....DCDD..DCCD..W..W....",
            "...DDDD...DDDD.........."
        },
        { // 3: Pterodactyl
            "DD..............CCCC....",
            "DOD............CCOOCC...",
            ".OOD..........DCOOOOD...",
            ".DOOD........DCOEWOBBBD.",
            "..DOOOD.....DCOOOOBBBBBD",
            "...DOOOOD..DCOOOOOBBDDD.",
            "....DOOOODDDCOOOOOD.....",
            ".....DLOOOOOOOOODDDD....",
            "......DLOOOOOOOODLOOD...",
            ".......DDLOOOOOOODLOOD..",
            ".........DDDOOOOODDOOD..",
            "...........DDOOOD..DDD..",
            "............D..D........",
            "...........DD..DD......."
        },
        { // 4: Raptor (Blue)
            ".................DDDDD..",
            "................DSLLLSD.",
            "...............DSSSEWSD.",
            "...............DSBBBSSD.",
            "...............DSSWSSSD.",
            "...............DSSSSSD..",
            "DDD...........DSSSSSD...",
            "DSLD.........DSSBSSD....",
            ".DSBDDDDDDD.DSSBSSD.....",
            "..DSSBBBBBBBBBBSSD......",
            "...DSSSWWWSSSSSSSD......",
            "....DDSSSSSSSSSSSDD.....",
            "......DDSSSSSSSD..DD....",
            "........DSSD.DSSD..C....",
            "........DSD...DSD.......",
            ".......DSD....DSD.......",
            ".......DCSD...DCSD......"
        }
    };

    private void drawSprite(GuiGraphics g, String[] rows, int dinoIdx, int ox, int oy, int ps) {
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            for (int c = 0; c < row.length(); c++) {
                char k = row.charAt(c);
                if (k == '.') continue;
                int col = switch (dinoIdx) {
                    case 0 -> switch (k) { // T-Rex
                        case 'D' -> 0xFF14532D; case 'G' -> 0xFF16A34A; case 'L' -> 0xFF4ADE80;
                        case 'B' -> 0xFFBEF264; case 'E' -> 0xFFFBBF24; case 'T' -> 0xFFFFFFFF;
                        case 'M' -> 0xFF7F1D1D; case 'N' -> 0xFF052E16; default -> 0;
                    };
                    case 1 -> switch (k) { // Brachiosaurus
                        case 'D' -> 0xFF365314; case 'G' -> 0xFF65A30D; case 'L' -> 0xFFA3E635;
                        case 'S' -> 0xFF3F6212; case 'B' -> 0xFFD9F99D; case 'E' -> 0xFF0F172A;
                        case 'W' -> 0xFFFFFFFF; default -> 0;
                    };
                    case 2 -> switch (k) { // Mosasaurus
                        case 'D' -> 0xFF083344; case 'C' -> 0xFF0891B2; case 'L' -> 0xFF22D3EE;
                        case 'B' -> 0xFFBAE6FD; case 'E' -> 0xFFFBBF24; case 'T' -> 0xFFFFFFFF;
                        case 'M' -> 0xFF4C0519; case 'W' -> 0xFF38BDF8; default -> 0;
                    };
                    case 3 -> switch (k) { // Pterodactyl
                        case 'D' -> 0xFF78350F; case 'O' -> 0xFFD97706; case 'L' -> 0xFFFBBF24;
                        case 'C' -> 0xFFB45309; case 'B' -> 0xFFFDE047; case 'E' -> 0xFF0F172A;
                        case 'W' -> 0xFFFFFFFF; default -> 0;
                    };
                    default -> switch (k) { // Raptor (Blue)
                        case 'D' -> 0xFF0F172A; case 'S' -> 0xFF334155; case 'L' -> 0xFF64748B;
                        case 'B' -> 0xFF38BDF8; case 'W' -> 0xFFFFFFFF; case 'E' -> 0xFFFBBF24;
                        case 'C' -> 0xFFCBD5E1; default -> 0;
                    };
                };
                if (col != 0) {
                    g.fill(ox + c * ps, oy + r * ps, ox + (c + 1) * ps, oy + (r + 1) * ps, col);
                }
            }
        }
    }
}
