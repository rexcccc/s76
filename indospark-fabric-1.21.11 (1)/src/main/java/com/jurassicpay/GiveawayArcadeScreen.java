package com.jurassicpay;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Visual Giveaway Arcade selector featuring 20 games across 4 categories.
 * Every game card renders a live miniature pixel-art preview banner so you can see
 * exactly what the game looks like before clicking into it!
 */
public class GiveawayArcadeScreen extends Screen {
    private record HitRect(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private final Screen parent;
    private GiveawayManager.Category activeCat = GiveawayManager.Category.ALL;
    private int page = 0;
    private final List<HitRect> hitboxes = new ArrayList<>();

    public GiveawayArcadeScreen(Screen parent) {
        super(Component.literal("Giveaway Arcade"));
        this.parent = parent;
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
        long age = System.currentTimeMillis();

        g.fill(0, 0, width, height, 0xB8000000);
        int ww = Math.max(450, Math.min(646, Math.round(width * 0.91f)));
        int wh = Math.max(270, Math.min(392, Math.round(height * 0.89f)));
        int wx = (width - ww) / 2;
        int wy = (height - wh) / 2;

        // Window shadow & body
        g.fill(wx + 5, wy + 5, wx + ww + 5, wy + wh + 5, 0xAA000000);
        g.fill(wx, wy, wx + ww, wy + wh, th.bg);
        drawBorder(g, wx, wy, ww, wh, th.accent);
        g.fill(wx + 1, wy + 1, wx + ww - 1, wy + 2, Theme.AMBER_GOLD);

        // Header bar
        g.fill(wx + 1, wy + 2, wx + ww - 1, wy + 25, th.panel);
        g.fill(wx + 1, wy + 25, wx + ww - 1, wy + 26, th.accent);
        drawPill(g, wx + 8, wy + 5, 48, 16, "← Back", th.sparkBg, th.accent, th.accent, () -> minecraft.setScreen(parent));
        g.drawString(font, "GIVEAWAY ARCADE  •  20 GAMES", wx + 64, wy + 9, Theme.AMBER_GOLD, false);
        String hint = "Preview every game live";
        g.drawString(font, hint, wx + ww - font.width(hint) - 10, wy + 9, th.muted, false);

        // Category Filter Pills
        int tabY = wy + 31;
        int tx = wx + 12;
        for (GiveawayManager.Category c : GiveawayManager.Category.values()) {
            int cnt = GiveawayManager.GameMode.byCategory(c).size();
            String label = c.label + " (" + cnt + ")";
            int tw = Math.max(54, font.width(label) + 12);
            boolean active = (c == activeCat);
            int bg = active ? c.color : th.panel;
            int fg = active ? 0xFF0A1016 : c.color;
            drawPill(g, tx, tabY, tw, 15, label, bg, fg, c.color, () -> {
                activeCat = c;
                page = 0;
            });
            tx += tw + 5;
        }

        // Visual card grid (3 cols x 2 rows = 6 big crisp preview cards per page)
        List<GiveawayManager.GameMode> list = GiveawayManager.GameMode.byCategory(activeCat);
        int cols = 3;
        int perPage = 6;
        int maxPages = Math.max(1, (int) Math.ceil(list.size() / (double) perPage));
        if (page >= maxPages) page = maxPages - 1;
        int start = page * perPage;
        int end = Math.min(list.size(), start + perPage);

        int gridX = wx + 12;
        int gridY = tabY + 22;
        int gridW = ww - 24;
        int gridH = wh - 86;
        int gapX = 8;
        int gapY = 8;
        int cardW = (gridW - gapX * (cols - 1)) / cols;
        int cardH = (gridH - gapY) / 2;

        for (int idx = start; idx < end; idx++) {
            int local = idx - start;
            GiveawayManager.GameMode mode = list.get(idx);
            int gx = gridX + (local % cols) * (cardW + gapX);
            int gy = gridY + (local / cols) * (cardH + gapY);
            boolean sel = (gm.selectedGame == mode);
            boolean hov = mouseX >= gx && mouseX <= gx + cardW && mouseY >= gy && mouseY <= gy + cardH;

            int ccol = mode.category.color;
            int cardBg = sel ? Theme.mix(th.panel, ccol, 0.24f) : (hov ? Theme.mix(th.panel, ccol, 0.12f) : th.panel);
            int bd = sel ? Theme.AMBER_GOLD : (hov ? ccol : th.border);
            g.fill(gx, gy, gx + cardW, gy + cardH, cardBg);
            drawBorder(g, gx, gy, cardW, cardH, bd);

            // Live miniature pixel-art preview banner at top of card!
            int pvX = gx + 4;
            int pvY = gy + 4;
            int pvW = cardW - 8;
            int pvH = Math.max(46, cardH - 34);
            renderCardPreview(g, mode, pvX, pvY, pvW, pvH, age);
            drawBorder(g, pvX, pvY, pvW, pvH, 0x44FFFFFF);

            // Small color category dot + title + 1-line description
            int infoY = pvY + pvH + 5;
            g.fill(gx + 6, infoY + 2, gx + 12, infoY + 8, ccol);
            g.drawString(font, mode.title, gx + 16, infoY, sel ? Theme.AMBER_GOLD : Theme.CREAM_TEXT, false);
            String desc = mode.desc;
            int maxDesc = Math.max(16, (cardW - 14) / 5);
            if (desc.length() > maxDesc) desc = desc.substring(0, maxDesc - 2) + "..";
            g.drawString(font, desc, gx + 6, infoY + 12, th.muted, false);

            hitboxes.add(new HitRect(gx, gy, cardW, cardH, () -> {
                gm.selectedGame = mode;
                minecraft.setScreen(parent);
            }));
        }

        // Footer bar: Selected info | Page controls | Launch Play button
        int fy = wy + wh - 24;
        g.drawString(font, "Selected: " + gm.selectedGame.title, wx + 12, fy + 5, Theme.CREAM_TEXT, false);

        if (maxPages > 1) {
            int midX = wx + ww / 2;
            drawPill(g, midX - 54, fy, 22, 16, "<", th.sparkBg, th.accent, th.border, () -> page = Math.max(0, page - 1));
            String pgTxt = (page + 1) + "/" + maxPages;
            g.drawString(font, pgTxt, midX - font.width(pgTxt) / 2, fy + 5, Theme.AMBER_GOLD, false);
            drawPill(g, midX + 32, fy, 22, 16, ">", th.sparkBg, th.accent, th.border, () -> page = Math.min(maxPages - 1, page + 1));
        }

        drawPill(g, wx + ww - 92, fy, 80, 16, "Play Game!", Theme.mix(th.panel, Theme.JUNGLE_GREEN, 0.28f), Theme.JUNGLE_GREEN, Theme.JUNGLE_GREEN,
                () -> minecraft.setScreen(new GiveawayGameScreen(this, gm.selectedGame)));

        super.render(g, mouseX, mouseY, partialTick);
    }

    // ==================== MINI PIXEL-ART THUMBNAIL PER GAME ====================
    private void renderCardPreview(GuiGraphics g, GiveawayManager.GameMode mode, int x, int y, int w, int h, long age) {
        int anim = (int) ((age / 55) % Math.max(20, w));
        int cy = y + h / 2;
        int cx = x + w / 2;

        switch (mode) {
            case DINO_RACE -> {
                // Bright sky + volcano + green track + tiny colored dinos racing!
                g.fill(x, y, x + w, y + h / 2, 0xFF38BDF8);
                g.fill(x, y + h / 2, x + w, y + h, 0xFF3F6212);
                g.fill(cx - 16, y + h / 2 - 18, cx + 16, y + h / 2, 0xFF44403C);
                g.fill(cx - 6, y + h / 2 - 20, cx + 6, y + h / 2 - 16, 0xFFF97316);
                int[] dc = {0xFF15803D, 0xFF0284C7, 0xFFD97706};
                for (int i = 0; i < 3; i++) {
                    int dx = x + 10 + ((anim + i * 38) % Math.max(20, w - 26));
                    int dy = y + h / 2 + 4 + i * 9;
                    g.fill(dx, dy, dx + 12, dy + 6, dc[i]);
                    g.fill(dx + 9, dy - 4, dx + 15, dy + 2, dc[i]);
                    g.fill(dx + 12, dy - 3, dx + 13, dy - 2, Theme.AMBER_GOLD);
                    g.fill(dx + 3, dy - 6, dx + 8, dy, 0xFFE0B28A); // tiny rider head
                }
            }
            case BRIDGE_DASH -> {
                g.fill(x, y, x + w, y + h, 0xFF0F172A);
                for (int i = 0; i < 3; i++) {
                    int by = y + 12 + i * 16;
                    int px = x + 14 + ((anim + i * 28) % Math.max(20, w - 34));
                    for (int bx = px - 10; bx < x + w - 4; bx += 12) {
                        g.fill(bx, by + 6, bx + 10, by + 9, 0xFFD97706);
                    }
                    g.fill(px, by - 2, px + 6, by + 6, 0xFF38BDF8);
                    g.fill(px, by - 6, px + 6, by - 1, 0xFFE0B28A);
                }
            }
            case LAVA_PARKOUR -> {
                g.fill(x, y, x + w, y + h, 0xFF451A03);
                g.fill(x, y + h - 10, x + w, y + h, 0xFFEA580C);
                for (int s = 0; s < 5; s++) {
                    int sx = x + 10 + s * ((w - 30) / 5);
                    int sy = y + h - 16 - s * 8;
                    g.fill(sx, sy, sx + 18, y + h - 10, 0xFF475569);
                    g.fill(sx, sy, sx + 18, sy + 2, s == 4 ? Theme.AMBER_GOLD : 0xFF94A3B8);
                }
                int lx = x + 16 + (anim % Math.max(20, w - 40));
                int ly = y + h - 22 - ((anim % Math.max(20, w - 40)) * 28 / Math.max(20, w));
                g.fill(lx, ly, lx + 5, ly + 8, 0xFF4ADE80);
            }
            case ELYTRA_GLIDER -> {
                g.fill(x, y, x + w, y + h, 0xFF60A5FA);
                g.fill(x, y + 6, x + 28, y + 12, 0xAAFFFFFF);
                for (int r = 0; r < 3; r++) {
                    int rx = x + 28 + r * (w / 3);
                    int ry = cy + (r % 2 == 0 ? -4 : 6);
                    drawBorder(g, rx, ry - 12, 6, 24, Theme.AMBER_GOLD);
                }
                int px = x + 10 + (anim % Math.max(20, w - 24));
                g.fill(px - 6, cy - 3, px + 4, cy + 3, 0xFF475569);
                g.fill(px + 2, cy - 3, px + 6, cy + 2, 0xFFE0B28A);
            }
            case BOAT_ICE_DRIFT -> {
                g.fill(x, y, x + w, y + 12, 0xFF4ADE80);
                g.fill(x, y + 12, x + w, y + h, 0xFF0284C7);
                for (int i = 0; i < 4; i++) {
                    int bx = x + 10 + ((anim + i * 34) % Math.max(20, w - 24));
                    int by = y + 18 + i * 10;
                    g.fill(bx, by, bx + 14, by + 5, 0xFF92400E);
                    g.fill(bx + 4, by - 5, bx + 9, by, 0xFFE0B28A);
                }
            }
            case METEOR_DROP -> {
                g.fill(x, y, x + w, y + h, 0xFF451A03);
                g.fill(x, y + h - 14, x + w, y + h, 0xFF78350F);
                for (int m = 0; m < 4; m++) {
                    int mx = x + 18 + m * ((w - 24) / 4);
                    int my = y + ((anim + m * 19) % Math.max(12, h - 14));
                    g.fill(mx - 4, my - 6, mx, my, 0x88F97316);
                    g.fill(mx, my, mx + 5, my + 5, Theme.INGEN_RED);
                    g.fill(mx + 1, my + 1, mx + 4, my + 4, Theme.AMBER_GOLD);
                }
            }
            case TNT_RUN -> {
                g.fill(x, y, x + w, y + h, 0xFF1E1B18);
                int tw = 16, th = 12;
                for (int r = 0; r < h / th; r++) {
                    for (int c = 0; c < w / tw; c++) {
                        if ((r + c * 3) % 5 == 0) continue;
                        int tx = x + c * tw, ty = y + r * th;
                        g.fill(tx + 1, ty + 1, tx + tw - 1, ty + th - 1, 0xFFDC2626);
                        g.fill(tx + 1, ty + 5, tx + tw - 1, ty + 7, 0xFFFFFFFF);
                    }
                }
            }
            case SPLEEF_ARENA -> {
                g.fill(x, y, x + w, y + h, 0xFF0C4A6E);
                int tw = 16, th = 12;
                for (int r = 0; r < h / th; r++) {
                    for (int c = 0; c < w / tw; c++) {
                        if ((r * 2 + c) % 4 == 0) continue;
                        int tx = x + c * tw, ty = y + r * th;
                        g.fill(tx + 1, ty + 1, tx + tw - 1, ty + th - 1, 0xFFE2E8F0);
                    }
                }
            }
            case FALLING_ANVILS -> {
                g.fill(x, y, x + w, y + h, 0xFF1E293B);
                g.fill(x, y + h - 10, x + w, y + h, 0xFF475569);
                for (int a = 0; a < 4; a++) {
                    int ax = x + 16 + a * ((w - 24) / 4);
                    int ay = y + ((anim + a * 17) % Math.max(12, h - 14));
                    g.fill(ax, ay, ax + 10, ay + 4, 0xFF94A3B8);
                    g.fill(ax + 3, ay + 4, ax + 7, ay + 8, 0xFF0F172A);
                    g.fill(ax - 1, ay + 8, ax + 11, ay + 10, 0xFF334155);
                }
            }
            case RISING_LAVA -> {
                g.fill(x, y, x + w, y + h, 0xFF280C12);
                int lh = 16 + (int) (Math.abs(Math.sin(age * 0.002)) * (h / 2f));
                g.fill(x, y + h - lh, x + w, y + h, 0xFFEA580C);
                g.fill(x, y + h - lh, x + w, y + h - lh + 3, 0xFFFDE047);
                for (int i = 0; i < 4; i++) {
                    int px = x + 18 + i * ((w - 30) / 4);
                    g.fill(px - 6, y + 18, px + 10, y + 22, 0xFF64748B);
                    g.fill(px, y + 10, px + 6, y + 18, 0xFF38BDF8);
                }
            }
            case SPIN_THE_WHEEL -> {
                g.fill(x, y, x + w, y + h, 0xFF1E1B4B);
                int[] wc = {0xFFEF4444, 0xFFF59E0B, 0xFF22C55E, 0xFF3B82F6, 0xFFA855F7, 0xFFEC4899};
                double rot = age * 0.0025;
                int rad = Math.min(w, h) / 2 - 6;
                for (int a = 0; a < 36; a++) {
                    double ang = (a / 36.0) * Math.PI * 2.0 + rot;
                    int px = cx + (int) Math.round(Math.cos(ang) * rad);
                    int py = cy + (int) Math.round(Math.sin(ang) * rad);
                    g.fill(px - 2, py - 2, px + 2, py + 2, wc[a % wc.length]);
                }
                g.fill(cx - 2, cy - rad - 6, cx + 2, cy - rad, Theme.AMBER_GOLD);
            }
            case AMBER_PLINKO -> {
                g.fill(x, y, x + w, y + h, 0xFF1E1B4B);
                for (int r = 0; r < 4; r++) {
                    int pegs = r + 3;
                    int sx = cx - pegs * 8;
                    for (int p = 0; p < pegs; p++) g.fill(sx + p * 16, y + 10 + r * 10, sx + p * 16 + 2, y + 12 + r * 10, 0xFFFFFFFF);
                }
                int bx = cx + (int) Math.round(Math.sin(age * 0.008) * 14);
                int by = y + 8 + ((int) (age / 40) % Math.max(12, h - 16));
                g.fill(bx - 3, by - 3, bx + 3, by + 3, Theme.AMBER_GOLD);
            }
            case MYSTERY_CHESTS -> {
                g.fill(x, y, x + w, y + h, 0xFF1E1B4B);
                for (int c = 0; c < 3; c++) {
                    int bx = x + 16 + c * ((w - 30) / 3);
                    g.fill(bx, cy - 6, bx + 20, cy + 8, c == 1 ? Theme.AMBER_GOLD : 0xFF78350F);
                    drawBorder(g, bx, cy - 6, 20, 14, 0xFFD97706);
                    g.fill(bx + 8, cy, bx + 12, cy + 4, 0xFFFDE047);
                }
            }
            case DICE_DUEL -> {
                g.fill(x, y, x + w, y + h, 0xFF065F46);
                for (int d = 0; d < 2; d++) {
                    int dx = cx - 22 + d * 26;
                    g.fill(dx, cy - 10, dx + 20, cy + 10, 0xFFF8FAFC);
                    drawBorder(g, dx, cy - 10, 20, 20, 0xFF334155);
                    g.fill(dx + 5, cy - 5, dx + 8, cy - 2, 0xFF0F172A);
                    g.fill(dx + 12, cy + 2, dx + 15, cy + 5, 0xFF0F172A);
                }
            }
            case ROULETTE_RING -> {
                g.fill(x, y, x + w, y + h, 0xFF1E1B4B);
                int act = (int) ((age / 220) % 6);
                for (int i = 0; i < 6; i++) {
                    double ang = (i / 6.0) * Math.PI * 2.0;
                    int px = cx + (int) Math.round(Math.cos(ang) * 28);
                    int py = cy + (int) Math.round(Math.sin(ang) * 14);
                    g.fill(px - 5, py - 5, px + 5, py + 5, i == act ? Theme.AMBER_GOLD : 0xFF475569);
                }
            }
            case COIN_FLIP -> {
                g.fill(x, y, x + w, y + h, 0xFF312E81);
                int ws = Math.max(3, (int) Math.round(Math.abs(Math.cos(age * 0.008)) * 16));
                g.fill(cx - ws, cy - 16, cx + ws, cy + 16, Theme.AMBER_GOLD);
                drawBorder(g, cx - ws, cy - 16, ws * 2, 32, 0xFFFFFCE8);
            }
            case SUMO_KNOCKBACK, KING_OF_HILL -> {
                g.fill(x, y, x + w, y + h, 0xFF3B82F6);
                g.fill(x + 12, cy + 8, x + w - 12, cy + 18, 0xFF5C3A21);
                g.fill(x + 12, cy + 2, x + w - 12, cy + 10, 0xFF78C23D);
                g.fill(cx - 16, cy - 2, cx + 16, cy + 6, 0xFFFACC15);
                if (mode == GiveawayManager.GameMode.KING_OF_HILL) g.fill(cx - 10, y, cx + 10, cy - 2, 0x44FACC15);
                g.fill(cx - 12, cy - 12, cx - 6, cy - 2, 0xFFEF4444);
                g.fill(cx + 6, cy - 12, cx + 12, cy - 2, 0xFF38BDF8);
            }
            case BOW_ARENA -> {
                g.fill(x, y, x + w, y + h, 0xFF78350F);
                g.fill(x + 12, cy - 4, x + 20, cy + 12, 0xFF38BDF8);
                g.fill(x + w - 20, cy - 4, x + w - 12, cy + 12, 0xFFEF4444);
                int ax = x + 24 + (anim % Math.max(20, w - 50));
                g.fill(ax, cy, ax + 12, cy + 2, 0xFFFFFFFF);
            }
            case RPS_TOURNEY -> {
                g.fill(x, y, x + w, y + h, 0xFF1E1B4B);
                String[] ps = {"R", "P", "S"};
                for (int i = 0; i < 3; i++) {
                    int px = x + 18 + i * ((w - 30) / 3);
                    g.fill(px, cy - 10, px + 18, cy + 10, 0xFF334155);
                    drawBorder(g, px, cy - 10, 18, 20, Theme.AMBER_GOLD);
                    g.drawString(font, ps[i], px + 6, cy - 4, Theme.AMBER_GOLD, false);
                }
            }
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
}
