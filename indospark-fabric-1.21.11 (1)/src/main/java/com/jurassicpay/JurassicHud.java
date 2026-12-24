package com.jurassicpay;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.math.BigDecimal;
import java.util.List;

/**
 * Heavily themed Raptor Squad Park Profit HUD (full paddock card + compact bar mode),
 * with bolted rivets, amber fossil badge, darkened sparkline w/ T-Rex & Triceratops tip,
 * and integrated animated creature strip (Blue raptor, Echo Pterodactyl, Delta bush dino, Charlie Mosasaurus).
 */
public final class JurassicHud {
    public static final int PROFIT_W = 216, PROFIT_H = 88;
    public static final int COMPACT_W = 196, COMPACT_H = 18;
    public static final int STREAK_W = 160, STREAK_H = 34;
    public static final int TAX_W    = 160, TAX_H    = 34;
    public static final int GIVEAWAY_W = 204, GIVEAWAY_H = 122;

    private JurassicHud() {}

    public static void renderAll(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) return;
        JurassicPayConfig cfg = JurassicPayConfig.get();
        ProfitTracker pt = ProfitTracker.get();
        float scale = cfg.getHudScale();

        if (cfg.showProfitHud) {
            if (cfg.compactProfitHud) {
                drawCompactProfitBar(g, mc, cfg.profitHudX, cfg.profitHudY, pt, cfg.taxPercent, scale);
            } else {
                drawProfitCard(g, mc, cfg.profitHudX, cfg.profitHudY, pt, scale);
            }
        }
        if (cfg.showStreakHud) {
            drawStreakCard(g, mc, cfg.streakHudX, cfg.streakHudY, pt, scale);
        }
        if (cfg.showTaxHud) {
            drawTaxCard(g, mc, cfg.taxHudX, cfg.taxHudY, pt, cfg.taxPercent, scale);
        }
        if (cfg.showGiveawayHud) {
            drawGiveawayCard(g, mc, cfg.giveawayHudX, cfg.giveawayHudY, scale);
        }

        // Toast notifications (bottom-right)
        List<Notices.NoteView> notes = Notices.active();
        if (!notes.isEmpty()) {
            int sw = mc.getWindow().getGuiScaledWidth();
            int sh = mc.getWindow().getGuiScaledHeight();
            int ny = sh - 28;
            Theme.SquadTheme th = Theme.active();
            for (Notices.NoteView n : notes) {
                int tw = mc.font.width(n.text()) + 16;
                int nx = sw - tw - 10;
                g.fill(nx, ny, nx + tw, ny + 18, Theme.withAlpha(th.bg, n.alpha() * 0.92f));
                g.fill(nx, ny, nx + 3, ny + 18, Theme.withAlpha(n.accentColor(), n.alpha()));
                g.drawString(mc.font, n.text(), nx + 8, ny + 5, Theme.withAlpha(Theme.CREAM_TEXT, n.alpha()), false);
                ny -= 22;
            }
        }
    }

    public static void drawProfitCard(GuiGraphics g, Minecraft mc, int x, int y, ProfitTracker pt, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);

        Theme.SquadTheme th = Theme.active();
        BigDecimal net = pt.getNetProfit();
        boolean isDown = net.signum() < 0;
        int accent = isDown ? Theme.INGEN_RED : th.accent;
        int valCol = isDown ? Theme.INGEN_RED : th.accentSoft;

        // Drop shadow + base paddock frame
        g.fill(2, 2, PROFIT_W + 2, PROFIT_H + 2, 0x66000000);
        g.fill(0, 0, PROFIT_W, PROFIT_H, th.bg);

        // Subtle corner texture per Raptor Squad theme
        drawCornerTexture(g, th, isDown);

        // Outer border + thick left electric bar
        g.fill(0, 0, PROFIT_W, 1, accent);
        g.fill(0, PROFIT_H - 1, PROFIT_W, PROFIT_H, accent);
        g.fill(0, 0, 1, PROFIT_H, accent);
        g.fill(PROFIT_W - 1, 0, PROFIT_W, PROFIT_H, accent);
        g.fill(0, 3, 4, PROFIT_H - 3, accent);

        // Bolted corner rivets
        int rivet = Theme.mix(th.bg, accent, 0.72f);
        g.fill(6, 4, 8, 6, rivet);
        g.fill(PROFIT_W - 6, 4, PROFIT_W - 4, 6, rivet);
        g.fill(6, PROFIT_H - 6, 8, PROFIT_H - 4, rivet);
        g.fill(PROFIT_W - 6, PROFIT_H - 6, PROFIT_W - 4, PROFIT_H - 4, rivet);

        // Amber fossil mosquito-gem badge
        g.fill(9, 6, 19, 16, Theme.mix(th.bg, accent, 0.22f));
        g.fill(12, 8, 16, 14, Theme.AMBER_GOLD);
        g.fill(13, 10, 15, 12, 0xFF78350F);

        g.drawString(mc.font, th.id + "  •  PARK PROFIT", 23, 7, th.accent, false);

        // LIVE / DOWN pill
        String liveTxt = !pt.tracking ? "PAUSED" : (isDown ? "DOWN" : "LIVE");
        int liveCol = !pt.tracking ? Theme.AMBER_GOLD : (isDown ? Theme.INGEN_RED : Theme.JUNGLE_GREEN);
        int pw = mc.font.width(liveTxt) + 12;
        int px = PROFIT_W - pw - 8;
        g.fill(px, 6, px + pw, 16, Theme.mix(th.bg, liveCol, 0.16f));
        g.fill(px + 3, 10, px + 5, 12, liveCol);
        g.drawString(mc.font, liveTxt, px + 8, 7, liveCol, false);

        // Big net profit figure
        g.drawString(mc.font, Money.formatSigned(net), 9, 22, valCol, true);
        g.drawString(mc.font, isDown ? "▼ Fence Alert" : "▲ Paddock Active", 9, 34, Theme.mix(th.bg, Theme.CREAM_TEXT, 0.65f), false);

        // Darkened theme-tinted sparkline w/ tiny dino tip
        drawMiniSparkline(g, PROFIT_W - 88, 20, 80, 29, th, accent, isDown);

        // Divider + 4-stat compact row
        g.fill(8, 52, PROFIT_W - 8, 53, Theme.mix(th.bg, accent, 0.35f));
        g.drawString(mc.font, "IN " + Money.format(pt.getReceived()), 9, 56, Theme.JUNGLE_GREEN, false);
        g.drawString(mc.font, "OUT " + Money.format(pt.getSent()), 68, 56, Theme.INGEN_RED, false);
        g.drawString(mc.font, "S " + Money.format(pt.getSellTotal()), 128, 56, Theme.AMBER_GOLD, false);
        g.drawString(mc.font, "B " + Money.format(pt.getBuyTotal()), 172, 56, th.accentSoft, false);

        // Integrated animated bottom creature strip (18px tall)
        int stripY = PROFIT_H - 19;
        g.fill(4, stripY, PROFIT_W - 1, PROFIT_H - 1, th.stripBg);
        g.fill(4, stripY, PROFIT_W - 1, stripY + 1, Theme.mix(th.bg, accent, 0.42f));
        drawThemeCreatureStrip(g, 4, stripY + 1, PROFIT_W - 5, 17, th, false);

        g.pose().popMatrix();
    }

    public static void drawCompactProfitBar(GuiGraphics g, Minecraft mc, int x, int y, ProfitTracker pt, double taxPct, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);

        Theme.SquadTheme th = Theme.active();
        BigDecimal net = pt.getNetProfit();
        boolean isDown = net.signum() < 0;
        int accent = isDown ? Theme.INGEN_RED : th.accent;
        int gem = isDown ? Theme.INGEN_RED : Theme.JUNGLE_GREEN;

        g.fill(0, 0, COMPACT_W, COMPACT_H, th.bg);
        g.fill(0, 0, COMPACT_W, 1, accent);
        g.fill(0, COMPACT_H - 1, COMPACT_W, COMPACT_H, accent);
        g.fill(0, 0, 1, COMPACT_H, accent);
        g.fill(COMPACT_W - 1, 0, COMPACT_W, COMPACT_H, accent);
        g.fill(5, 6, 10, 11, gem);

        String line = th.id + "  " + Money.formatSigned(net) + " | STR " + pt.streak + "W | TAX " + String.format("%.0f%%", taxPct);
        g.drawString(mc.font, line, 14, 5, isDown ? Theme.INGEN_RED : th.accentSoft, false);

        g.pose().popMatrix();
    }

    public static void drawStreakCard(GuiGraphics g, Minecraft mc, int x, int y, ProfitTracker pt, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        Theme.SquadTheme th = Theme.active();
        drawCardFrame(g, 0, 0, STREAK_W, STREAK_H, Theme.JUNGLE_GREEN, th);
        g.drawString(mc.font, "HUNT STREAK", 8, 6, Theme.JUNGLE_GREEN, false);
        g.drawString(mc.font, "Current: " + pt.streak + "   Best: " + pt.bestStreak, 8, 19, Theme.CREAM_TEXT, false);
        g.pose().popMatrix();
    }

    public static void drawTaxCard(GuiGraphics g, Minecraft mc, int x, int y, ProfitTracker pt, double pct, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        Theme.SquadTheme th = Theme.active();
        drawCardFrame(g, 0, 0, TAX_W, TAX_H, Theme.INGEN_RED, th);
        g.drawString(mc.font, "FENCE TAX (" + String.format("%.1f", pct) + "%)", 8, 6, Theme.INGEN_RED, false);
        g.drawString(mc.font, Money.format(pt.getTaxTotal()), 8, 19, Theme.CREAM_TEXT, false);
        g.pose().popMatrix();
    }

    private static void drawCardFrame(GuiGraphics g, int x, int y, int w, int h, int accent, Theme.SquadTheme th) {
        g.fill(x, y, x + w, y + h, th.bg);
        g.fill(x, y, x + 3, y + h, accent);
        g.fill(x, y, x + w, y + 1, th.border);
        g.fill(x, y + h - 1, x + w, y + h, th.border);
        g.fill(x + w - 1, y, x + w, y + h, th.border);
    }

    private static void drawCornerTexture(GuiGraphics g, Theme.SquadTheme th, boolean isDown) {
        if (isDown) {
            int col = Theme.mix(th.bg, Theme.INGEN_RED, 0.40f);
            for (int i = 0; i < 4; i++) {
                int sx = PROFIT_W - 46 + i * 10;
                g.fill(sx, 1, sx + 5, 4, col);
            }
            return;
        }
        switch (th) {
            case BLUE -> {
                int col = Theme.mix(th.bg, th.accent, 0.16f);
                for (int i = 0; i < 3; i++) {
                    int sx = PROFIT_W - 38 + i * 9;
                    g.fill(sx, 4, sx + 2, 18, col);
                }
            }
            case ECHO -> {
                int col = Theme.mix(th.bg, th.accent, 0.16f);
                for (int i = 0; i < 4; i++) {
                    int sx = PROFIT_W - 48 + i * 12;
                    g.fill(sx, 2, sx + 6, 16, col);
                }
            }
            case DELTA -> {
                int col = Theme.mix(th.bg, th.accent, 0.18f);
                g.fill(PROFIT_W - 22, 3, PROFIT_W - 6, 5, col);
                g.fill(PROFIT_W - 14, 6, PROFIT_W - 4, 8, col);
            }
            case CHARLIE -> {
                int col = Theme.mix(th.bg, th.accent, 0.16f);
                g.fill(PROFIT_W - 36, 4, PROFIT_W - 12, 6, col);
            }
        }
    }

    private static void drawMiniSparkline(GuiGraphics g, int x, int y, int w, int h, Theme.SquadTheme th, int lineCol, boolean isDown) {
        g.fill(x, y, x + w, y + h, th.sparkBg);
        g.fill(x, y, x + w, y + 1, Theme.mix(th.sparkBg, lineCol, 0.45f));
        g.fill(x, y + h - 1, x + w, y + h, Theme.mix(th.sparkBg, lineCol, 0.45f));
        g.fill(x, y, x + 1, y + h, Theme.mix(th.sparkBg, lineCol, 0.45f));
        g.fill(x + w - 1, y, x + w, y + h, Theme.mix(th.sparkBg, lineCol, 0.45f));

        List<BalanceHistory.Point> pts = BalanceHistory.get().points;
        int n = pts.size();
        int[] xs, ys;
        if (n >= 2) {
            int start = Math.max(0, n - 10);
            int count = n - start;
            double mn = Double.MAX_VALUE, mx = -Double.MAX_VALUE;
            for (int i = start; i < n; i++) {
                mn = Math.min(mn, pts.get(i).value());
                mx = Math.max(mx, pts.get(i).value());
            }
            if (Math.abs(mx - mn) < 0.01) { mn -= 1; mx += 1; }
            xs = new int[count];
            ys = new int[count];
            for (int i = 0; i < count; i++) {
                xs[i] = x + 4 + Math.round((i / (float) Math.max(1, count - 1)) * (w - 14));
                double norm = (pts.get(start + i).value() - mn) / (mx - mn);
                ys[i] = y + h - 5 - (int) Math.round(norm * (h - 12));
            }
        } else {
            xs = new int[]{x + 4, x + w - 10};
            int mid = y + h / 2;
            ys = isDown ? new int[]{mid - 4, mid + 5} : new int[]{mid + 5, mid - 4};
        }

        // Translucent area fill + crisp segments + amber payment dots
        int fillCol = Theme.withAlpha(lineCol, 0.22f);
        for (int i = 0; i < xs.length - 1; i++) {
            drawSegment(g, xs[i], ys[i], xs[i + 1], ys[i + 1], lineCol, fillCol, y + h - 1);
        }
        for (int i = 1; i < xs.length - 1; i++) {
            g.fill(xs[i] - 1, ys[i] - 1, xs[i] + 1, ys[i] + 1, Theme.AMBER_GOLD);
        }
        int tx = xs[xs.length - 1], ty = ys[ys.length - 1];
        g.fill(tx - 1, ty - 1, tx + 2, ty + 2, 0xFFFFFFFF);
        // Tiny T-Rex (up) or Triceratops (down) dot on sparkline tip
        if (isDown) {
            g.fill(tx + 2, ty - 4, tx + 7, ty, Theme.INGEN_RED);
            g.fill(tx + 6, ty - 5, tx + 8, ty - 3, Theme.CREAM_TEXT);
        } else {
            g.fill(tx + 2, ty - 6, tx + 6, ty - 2, lineCol);
            g.fill(tx + 5, ty - 5, tx + 6, ty - 4, 0xFFFEF08A);
            g.fill(tx + 1, ty - 2, tx + 4, ty, lineCol);
        }
    }

    private static void drawSegment(GuiGraphics g, int x0, int y0, int x1, int y1, int col, int fillCol, int bottomY) {
        int steps = Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int i = 0; i <= steps; i++) {
            int px = x0 + Math.round((x1 - x0) * (i / (float) steps));
            int py = y0 + Math.round((y1 - y0) * (i / (float) steps));
            if (py < bottomY) {
                g.fill(px, py, px + 1, bottomY, fillCol);
            }
            g.fill(px, py, px + 2, py + 2, col);
        }
    }

    /**
     * Reusable animated Raptor Squad bottom strip — used by both Profit HUD cards and SettingsScreen!
     */
    public static void drawThemeCreatureStrip(GuiGraphics g, int x, int y, int w, int h, Theme.SquadTheme th, boolean large) {
        double time = System.currentTimeMillis() / 1000.0;
        String spd = JurassicPayConfig.get().swimSpeed;
        double mult = switch (spd) {
            case "Slow" -> 0.5;
            case "Fast" -> 1.6;
            case "Turbo" -> 2.4;
            default -> 1.0;
        };
        double t = time * mult;
        int gy = y + h - 3;

        switch (th) {
            case BLUE -> {
                // Electric paddock horizon + dashed track
                g.fill(x, gy, x + w, gy + 1, th.accent);
                int off = (int) ((t * 28) % 24);
                for (int dx = x - off; dx < x + w; dx += 24) {
                    int sx = Math.max(x, dx), ex = Math.min(x + w, dx + 10);
                    if (ex > sx) g.fill(sx, gy + 2, ex, gy + 3, Theme.mix(th.stripBg, th.accentSoft, 0.45f));
                }
                // Small sprinting Velociraptor "Blue"
                int span = Math.max(20, w - 30);
                int rx = x + 10 + (int) ((t * (large ? 38 : 20)) % span);
                int ry = gy - (large ? 14 : 11) + (Math.sin(t * 14) > 0 ? 0 : 1);
                // Speed lines
                g.fill(Math.max(x, rx - 14), ry + 4, rx - 2, ry + 5, Theme.withAlpha(th.accentSoft, 0.55f));
                g.fill(Math.max(x, rx - 10), ry + 7, rx - 3, ry + 8, Theme.withAlpha(th.accentSoft, 0.40f));
                int stride = (int) Math.round(Math.sin(t * 16) * 2);
                drawBlueRaptorPixel(g, rx, ry, th.accent, stride);
            }
            case ECHO -> {
                // Warm diagonal dinosaur tiger stripes
                int stripeCol = Theme.mix(th.stripBg, th.accent, 0.16f);
                for (int sx = x; sx < x + w; sx += 18) {
                    g.fill(sx, y, Math.min(x + w, sx + 7), y + h, stripeCol);
                }
                // Canyon ridge
                for (int cx = x; cx < x + w; cx += 4) {
                    int ry = gy - 2 - (int) Math.round(Math.sin(cx * 0.08) * 2 + 1);
                    g.fill(cx, ry, Math.min(x + w, cx + 4), y + h, Theme.mix(th.stripBg, 0xFFB45309, 0.6f));
                }
                // Flying pixel-art Pterodactyl
                int span = Math.max(20, w - 34);
                int px = x + 12 + (int) ((t * (large ? 34 : 18)) % span);
                int py = y + 3 + (int) Math.round(Math.sin(t * 4.5) * 2);
                int wing = Math.sin(t * 10) > 0 ? -2 : 2;
                drawPterodactylPixel(g, px, py, th.accent, wing);
            }
            case DELTA -> {
                // Rolling mossy ground
                g.fill(x, gy - 1, x + w, y + h, Theme.mix(th.stripBg, 0xFF166534, 0.72f));
                g.fill(x, gy - 1, x + w, gy, Theme.mix(th.stripBg, th.accent, 0.55f));
                // Bushes & pines spaced along strip
                for (int bx = x + 16; bx < x + w - 8; bx += 38) {
                    g.fill(bx - 5, gy - 6, bx + 5, gy - 1, 0xFF165C32);
                    g.fill(bx - 3, gy - 8, bx + 3, gy - 4, 0xFF228B4C);
                }
                // Glowing fireflies
                for (int i = 0; i < 4; i++) {
                    int fx = x + ((i * 53 + (int) (t * 8)) % Math.max(10, w - 8)) + 4;
                    int fy = y + 3 + (int) Math.round(Math.sin(t * 2.5 + i) * 2);
                    g.fill(fx, fy, fx + 2, fy + 2, 0xFFECFCCB);
                }
                // Strolling forest dino weaving around bushes
                int span = Math.max(24, w - 34);
                int dx = x + 8 + (int) ((t * (large ? 22 : 12)) % span);
                int dy = gy - 12;
                int step = (int) Math.round(Math.sin(t * 9) * 1.5);
                drawForestDinoPixel(g, dx, dy, th.accent, step);
            }
            case CHARLIE -> {
                // Two-layer teal ocean waves
                for (int wx = x; wx < x + w; wx += 4) {
                    int wave = (int) Math.round(Math.sin(wx * 0.08 + t * 2.2) * 2);
                    g.fill(wx, gy - 4 + wave, Math.min(x + w, wx + 4), y + h, Theme.mix(th.stripBg, 0xFF0E7490, 0.72f));
                }
                // Swimming pixel-art Mosasaurus (jaw, teeth, dorsal ridge, flippers & forked tail)
                int span = Math.max(28, w - 42);
                double cycle = (t * 0.14) % 2.0;
                boolean right = cycle < 1.0;
                int mx = x + 8 + (int) ((right ? cycle : 2.0 - cycle) * span);
                int my = gy - 12 + (int) Math.round(Math.sin(t * 3.0) * 1.5);
                int wag = Math.sin(t * 7.5) > 0 ? -1 : 1;
                drawMosasaurusPixel(g, mx, my, th.accent, right, wag);
                // Front translucent wave crest
                for (int wx = x; wx < x + w; wx += 4) {
                    int wave = (int) Math.round(Math.cos(wx * 0.09 - t * 2.6) * 1.5);
                    g.fill(wx, gy - 1 + wave, Math.min(x + w, wx + 4), y + h, Theme.withAlpha(0xFF0891B2, 0.55f));
                }
            }
        }
    }

    private static void drawMosasaurusPixel(GuiGraphics g, int x, int y, int body, boolean right, int wag) {
        int dark = 0xFF0F4C5C;
        int mid = 0xFF14808E;
        int belly = 0xFFCCFBF1;
        int eye = 0xFFFACC15;
        int teeth = 0xFFFFFFFF;
        int splash = 0xFFA5F3FC;
        // Local 26x11 sprite helper (auto-flips horizontally when swimming left)
        pxFlip(g, x, y, 0, 1 + wag, 2, 3, dark, right);   // upper tail fin
        pxFlip(g, x, y, 1, 2 + wag, 2, 2, mid, right);
        pxFlip(g, x, y, 0, 5 + wag, 2, 3, dark, right);   // lower tail fin
        pxFlip(g, x, y, 1, 4 + wag, 2, 2, mid, right);
        pxFlip(g, x, y, 3, 3, 4, 3, mid, right);          // tapered tail
        pxFlip(g, x, y, 5, 2, 3, 1, dark, right);
        pxFlip(g, x, y, 6, 3, 4, 3, body, right);
        pxFlip(g, x, y, 9, 2, 9, 5, body, right);         // torso
        pxFlip(g, x, y, 9, 1, 8, 1, dark, right);         // dorsal ridge
        pxFlip(g, x, y, 11, 0, 2, 1, dark, right);
        pxFlip(g, x, y, 14, 0, 2, 1, dark, right);
        pxFlip(g, x, y, 9, 6, 9, 2, belly, right);        // pale belly
        pxFlip(g, x, y, 10, 7, 3, 2, dark, right);        // back flipper
        pxFlip(g, x, y, 11, 9, 2, 1, mid, right);
        pxFlip(g, x, y, 15, 7, 3, 3, dark, right);        // front flipper
        pxFlip(g, x, y, 16, 10, 2, 1, mid, right);
        pxFlip(g, x, y, 18, 2, 3, 4, body, right);        // neck
        pxFlip(g, x, y, 18, 1, 3, 1, dark, right);
        pxFlip(g, x, y, 20, 2, 5, 2, mid, right);         // upper snout
        pxFlip(g, x, y, 21, 1, 3, 1, dark, right);
        pxFlip(g, x, y, 20, 5, 5, 1, belly, right);       // lower jaw
        pxFlip(g, x, y, 21, 4, 1, 1, teeth, right);       // teeth
        pxFlip(g, x, y, 23, 4, 1, 1, teeth, right);
        pxFlip(g, x, y, 21, 2, 1, 1, eye, right);         // golden eye
        pxFlip(g, x, y, 26, 1, 1, 1, splash, right);      // splash droplets
        pxFlip(g, x, y, 25, 0, 1, 1, splash, right);
        pxFlip(g, x, y, 4, 0, 1, 1, splash, right);
    }

    private static void pxFlip(GuiGraphics g, int x, int y, int gx, int gy, int gw, int gh, int col, boolean right) {
        int sx = right ? x + gx : x + (26 - gx - gw);
        g.fill(sx, y + gy, sx + gw, y + gy + gh, col);
    }

    private static void drawBlueRaptorPixel(GuiGraphics g, int x, int y, int stripe, int stride) {
        int slate = 0xFF475F76;
        int dark = 0xFF2C3E50;
        int belly = 0xFF9FB6C8;
        // Long balanced tail with Blue stripe tip
        g.fill(x - 8, y + 4, x - 3, y + 5, dark);
        g.fill(x - 6, y + 5, x - 1, y + 6, slate);
        g.fill(x - 4, y + 4, x - 2, y + 5, stripe);
        g.fill(x - 1, y + 4, x + 3, y + 7, slate);
        // Torso + belly + Blue's electric racing stripe
        g.fill(x + 2, y + 3, x + 10, y + 7, slate);
        g.fill(x + 3, y + 6, x + 9, y + 8, belly);
        g.fill(x + 1, y + 4, x + 9, y + 5, stripe);
        g.fill(x + 9, y + 3, x + 11, y + 4, stripe);
        // Small clawed forearm
        g.fill(x + 8, y + 6, x + 11, y + 7, dark);
        g.fill(x + 11, y + 7, x + 12, y + 8, 0xFFE2E8F0);
        // Neck & sleek raptor head
        g.fill(x + 9, y + 1, x + 12, y + 4, slate);
        g.fill(x + 10, y, x + 16, y + 3, slate);
        g.fill(x + 11, y, x + 15, y + 1, stripe);     // crown stripe
        g.fill(x + 13, y + 1, x + 14, y + 2, Theme.AMBER_GOLD); // golden eye
        g.fill(x + 12, y + 3, x + 16, y + 4, dark);   // jaw
        // Sprinting legs with sickle claws
        g.fill(x + 2 + stride, y + 7, x + 4 + stride, y + 10, dark);
        g.fill(x + 2 + stride, y + 10, x + 5 + stride, y + 11, slate);
        g.fill(x + 6 - stride, y + 7, x + 8 - stride, y + 10, dark);
        g.fill(x + 6 - stride, y + 10, x + 9 - stride, y + 11, slate);
    }

    private static void drawPterodactylPixel(GuiGraphics g, int x, int y, int accent, int wing) {
        int body = 0xFF9A3412;
        int dark = 0xFF7C2D12;
        int crest = 0xFFFDE047;
        // Back wing membrane (anchored cleanly to body)
        g.fill(x - 2, y + 2 + (wing / 2), x + 4, y + 4, dark);
        g.fill(x - 5, y + 1 + wing, x - 1, y + 3 + (wing / 2), accent);
        // Sleek body
        g.fill(x + 2, y + 3, x + 10, y + 6, body);
        g.fill(x + 1, y + 4, x + 3, y + 5, dark);     // tail nub
        // Front wing membrane arching up/down
        g.fill(x + 4, y + 1 - wing, x + 11, y + 3 - wing, accent);
        g.fill(x + 6, y - wing, x + 10, y + 1 - wing, crest);
        // Head crest, eye & long beak
        g.fill(x + 9, y + 1, x + 12, y + 3, dark);    // rear crest
        g.fill(x + 10, y + 2, x + 14, y + 5, body);
        g.fill(x + 12, y + 2, x + 13, y + 3, 0xFFFFFBEB); // eye
        g.fill(x + 14, y + 3, x + 19, y + 4, crest);  // sharp beak
        g.fill(x + 14, y + 4, x + 17, y + 5, accent);
    }

    private static void drawForestDinoPixel(GuiGraphics g, int x, int y, int lightGreen, int step) {
        int dark = 0xFF14532D;
        int mid = 0xFF16A34A;
        int belly = 0xFFBBF7D0;
        // Curved tail
        g.fill(x - 7, y + 5, x - 2, y + 6, dark);
        g.fill(x - 4, y + 6, x, y + 7, mid);
        // Chunky body + dorsal spots + pale belly
        g.fill(x, y + 3, x + 9, y + 7, mid);
        g.fill(x + 1, y + 2, x + 3, y + 3, dark);
        g.fill(x + 5, y + 2, x + 7, y + 3, dark);
        g.fill(x + 1, y + 6, x + 8, y + 8, belly);
        g.fill(x + 2, y + 4, x + 7, y + 5, lightGreen);
        // Upright neck & friendly rounded head
        g.fill(x + 8, y + 1, x + 11, y + 5, mid);
        g.fill(x + 9, y, x + 15, y + 3, lightGreen);
        g.fill(x + 12, y + 1, x + 13, y + 2, Theme.AMBER_GOLD); // eye
        g.fill(x + 10, y + 3, x + 14, y + 4, dark);             // smile/jaw
        // Strolling legs
        g.fill(x + 1 + step, y + 8, x + 3 + step, y + 11, dark);
        g.fill(x + 6 - step, y + 8, x + 8 - step, y + 11, dark);
    }

    public static void drawGiveawayCard(GuiGraphics g, Minecraft mc, int x, int y, float scale) {
        GiveawayManager gm = GiveawayManager.get();
        Theme.SquadTheme th = Theme.active();
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);

        // Dark translucent floating panel matching reference screenshot
        g.fill(0, 0, GIVEAWAY_W, GIVEAWAY_H, 0xCC12171D);
        // Header strip
        g.fill(0, 0, GIVEAWAY_W, 17, 0xCC24292E);
        String title = gm.hudTitle == null || gm.hudTitle.isBlank() ? "Jurassic Giveaways" : gm.hudTitle;
        g.drawString(mc.font, title, 7, 5, 0xFFFFFFFF, false);

        // Clock icon + live timer on right
        String timer = gm.getRemainingTimerText();
        int tx = GIVEAWAY_W - mc.font.width(timer) - 7;
        g.fill(tx - 11, 4, tx - 3, 12, Theme.AMBER_GOLD);
        g.fill(tx - 9, 6, tx - 5, 10, 0xFF1E3A8A);
        g.drawString(mc.font, timer, tx, 5, 0xFFFFFFFF, false);

        // Cyan/accent shrinking progress bar under header
        float prog = gm.getTimerProgress();
        g.fill(0, 17, GIVEAWAY_W, 19, 0x6638BDF8);
        g.fill(0, 17, Math.max(2, Math.round(GIVEAWAY_W * prog)), 19, th.accent);

        // Game icon + name (left) and gold bar + Prize (right)
        g.fill(7, 25, 14, 30, gm.selectedGame.category.color);
        g.fill(9, 23, 12, 25, Theme.AMBER_GOLD);
        g.drawString(mc.font, gm.selectedGame.title, 18, 24, Theme.CREAM_TEXT, false);

        String pz = gm.prize == null || gm.prize.isBlank() ? "50M" : gm.prize;
        if (pz.length() > 10) pz = pz.substring(0, 10);
        int px = GIVEAWAY_W - mc.font.width(pz) - 7;
        g.fill(px - 11, 25, px - 3, 30, Theme.AMBER_GOLD);
        g.fill(px - 10, 26, px - 4, 28, 0xFFFFFCE8);
        g.drawString(mc.font, pz, px, 24, Theme.AMBER_GOLD, false);

        // Green left-bar "!join <ingame name>" pill
        g.fill(7, 36, GIVEAWAY_W - 7, 50, 0x5522422B);
        g.fill(7, 36, 9, 50, Theme.JUNGLE_GREEN);
        String kw = gm.joinWord == null || gm.joinWord.isBlank() ? "!join" : gm.joinWord;
        g.drawString(mc.font, kw, 14, 40, Theme.JUNGLE_GREEN, false);
        g.drawString(mc.font, gm.joinByIgn ? " <ingame name>" : " (chat)", 14 + mc.font.width(kw), 40, 0xFFD1D5DB, false);

        // Live entrant status header
        g.fill(7, 53, GIVEAWAY_W - 7, 54, 0x33FFFFFF);
        g.fill(8, 59, 11, 62, Theme.JUNGLE_GREEN);
        String st = gm.entrants.isEmpty() ? "Be the first to join!" : ("LATEST JOINED (" + gm.entrants.size() + ")");
        g.drawString(mc.font, st, 15, 57, gm.entrants.isEmpty() ? 0xFFD1D5DB : th.accentSoft, false);

        // Latest 5 joined entrants (most recent at top)
        int total = gm.entrants.size();
        int shown = Math.min(5, total);
        int ry = 69;
        for (int i = 0; i < shown; i++) {
            String ign = gm.entrants.get(total - 1 - i);
            float fx = gm.getJoinEffectAlpha(ign);
            if (fx > 0.02f) {
                // Pulsing electric-blue glow + bright cyan sweep bar on newly joined username
                int bgAlpha = Math.min(180, Math.round(fx * 135f));
                int bgCol = (bgAlpha << 24) | 0x0EA5E9;
                g.fill(6, ry - 1, GIVEAWAY_W - 6, ry + 9, bgCol);
                g.fill(6, ry - 1, 8, ry + 9, Theme.withAlpha(0xFF38BDF8, Math.min(1f, fx + 0.2f)));
                int sweepX = 8 + (int) (((System.currentTimeMillis() / 6) % Math.max(20, GIVEAWAY_W - 24)));
                g.fill(sweepX, ry - 1, Math.min(GIVEAWAY_W - 6, sweepX + 10), ry + 9, Theme.withAlpha(0xFFBAE6FD, fx * 0.45f));
            } else if (i == 0) {
                g.fill(6, ry - 1, GIVEAWAY_W - 6, ry + 9, 0x2238BDF8);
            }
            gm.drawSkinHead(g, ign, 10, ry, 1);
            String disp = ign.length() > 16 ? ign.substring(0, 16) : ign;
            int nameCol = fx > 0.15f ? 0xFF7DD3FC : (i == 0 ? Theme.AMBER_GOLD : 0xFFE5E7EB);
            g.drawString(mc.font, disp, 21, ry, nameCol, false);
            String tag = i == 0 ? "NEW" : ("#" + (total - i));
            int tagCol = fx > 0.15f ? 0xFFFFFFFF : (i == 0 ? Theme.JUNGLE_GREEN : 0xFF94A3B8);
            g.drawString(mc.font, tag, GIVEAWAY_W - mc.font.width(tag) - 8, ry, tagCol, false);
            ry += 10;
        }

        g.pose().popMatrix();
    }
}
