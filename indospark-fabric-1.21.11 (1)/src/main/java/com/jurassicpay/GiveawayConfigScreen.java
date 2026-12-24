package com.jurassicpay;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Editable Giveaway Setup & Character Customization popup inspired by the user's screenshots.
 * Sidebar tabs: Start & Rules (Prize presets, timers, limits, test run), Characters (style/size/hat/tags), HUD Display.
 */
public class GiveawayConfigScreen extends Screen {
    private enum Section {
        RULES("Start & Rules"),
        CHARACTERS("Characters"),
        HUD("HUD Display");

        final String label;
        Section(String label) { this.label = label; }
    }

    private record HitRect(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private final Screen parent;
    private Section active = Section.RULES;
    private final List<HitRect> hitboxes = new ArrayList<>();
    private EditBox prizeBox;
    private EditBox hudTitleBox;

    public GiveawayConfigScreen(Screen parent) {
        super(Component.literal("Giveaway Setup"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        GiveawayManager gm = GiveawayManager.get();

        prizeBox = new EditBox(font, 0, 0, 120, 16, Component.literal("Prize"));
        prizeBox.setMaxLength(40);
        prizeBox.setValue(gm.prize == null ? "" : gm.prize);
        prizeBox.setHint(Component.literal("e.g. 50M"));
        prizeBox.setResponder(v -> gm.prize = v == null ? "" : v);
        prizeBox.setVisible(false);
        prizeBox.active = false;
        addRenderableWidget(prizeBox);

        hudTitleBox = new EditBox(font, 0, 0, 140, 16, Component.literal("HUD Title"));
        hudTitleBox.setMaxLength(28);
        hudTitleBox.setValue(gm.hudTitle == null ? "" : gm.hudTitle);
        hudTitleBox.setHint(Component.literal("Jurassic Giveaways"));
        hudTitleBox.setResponder(v -> gm.hudTitle = v == null || v.isBlank() ? "Jurassic Giveaways" : v);
        hudTitleBox.setVisible(false);
        hudTitleBox.active = false;
        addRenderableWidget(hudTitleBox);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double mx = event.x();
        double my = event.y();
        for (int i = hitboxes.size() - 1; i >= 0; i--) {
            HitRect hr = hitboxes.get(i);
            if (hr.contains(mx, my)) {
                hr.action().run();
                return true;
            }
        }
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        hitboxes.clear();
        Theme.SquadTheme th = Theme.active();
        GiveawayManager gm = GiveawayManager.get();
        JurassicPayConfig cfg = JurassicPayConfig.get();

        g.fill(0, 0, width, height, 0xB0000000);
        int ww = Math.max(430, Math.min(600, Math.round(width * 0.86f)));
        int wh = Math.max(255, Math.min(350, Math.round(height * 0.84f)));
        int wx = (width - ww) / 2;
        int wy = (height - wh) / 2;

        // Window shadow & frame
        g.fill(wx + 4, wy + 4, wx + ww + 4, wy + wh + 4, 0xAA000000);
        g.fill(wx, wy, wx + ww, wy + wh, th.bg);
        drawBorder(g, wx, wy, ww, wh, th.accent);

        // Header
        g.fill(wx + 1, wy + 1, wx + ww - 1, wy + 24, th.panel);
        g.fill(wx + 1, wy + 24, wx + ww - 1, wy + 25, th.accent);
        drawPill(g, wx + 8, wy + 4, 48, 16, "← Back", th.sparkBg, th.accent, th.accent, () -> {
            cfg.save();
            minecraft.setScreen(parent);
        });
        g.drawString(font, "GIVEAWAY SETUP & CHARACTERS", wx + 64, wy + 8, Theme.AMBER_GOLD, false);

        // Left sidebar (matching reference image_63a51c.png)
        int sideW = 104;
        int sy = wy + 30;
        g.fill(wx + 6, sy, wx + sideW, wy + wh - 8, th.sparkBg);
        drawBorder(g, wx + 6, sy, sideW - 6, wh - 38, th.border);
        int ty = sy + 6;
        for (Section s : Section.values()) {
            boolean sel = (s == active);
            int bg = sel ? Theme.mix(th.panel, th.accent, 0.30f) : th.panel;
            int fg = sel ? 0xFFFFFFFF : th.muted;
            int bd = sel ? th.accent : th.border;
            drawPill(g, wx + 10, ty, sideW - 18, 22, s.label, bg, fg, bd, () -> active = s);
            if (sel) g.fill(wx + 10, ty + 4, wx + 13, ty + 18, th.accent);
            ty += 26;
        }

        // Content area
        int cx = wx + sideW + 10;
        int cy = wy + 32;
        int cw = ww - sideW - 20;
        int ch = wh - 42;

        // Toggle EditBox visibility per section
        if (prizeBox != null) {
            boolean show = (active == Section.RULES);
            prizeBox.setVisible(show);
            prizeBox.active = show;
            if (!show) prizeBox.setFocused(false);
        }
        if (hudTitleBox != null) {
            boolean show = (active == Section.HUD);
            hudTitleBox.setVisible(show);
            hudTitleBox.active = show;
            if (!show) hudTitleBox.setFocused(false);
        }

        switch (active) {
            case RULES -> renderRules(g, cx, cy, cw, ch, th, gm);
            case CHARACTERS -> renderCharacters(g, cx, cy, cw, ch, th, gm);
            case HUD -> renderHudDisplay(g, cx, cy, cw, ch, th, gm, cfg);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderRules(GuiGraphics g, int x, int y, int w, int h, Theme.SquadTheme th, GiveawayManager gm) {
        // Banner with selected game + Change game button
        g.fill(x, y, x + w, y + 32, Theme.mix(th.panel, gm.selectedGame.category.color, 0.18f));
        drawBorder(g, x, y, w, 32, gm.selectedGame.category.color);
        g.drawString(font, gm.selectedGame.title, x + 10, y + 6, Theme.CREAM_TEXT, false);
        g.drawString(font, gm.selectedGame.desc, x + 10, y + 18, th.muted, false);
        drawPill(g, x + w - 82, y + 7, 74, 18, "Change game", th.sparkBg, th.accentSoft, th.accent,
                () -> minecraft.setScreen(new GiveawayArcadeScreen(this)));
        y += 40;

        // Prize EditBox + quick presets (50M, 100M, 250M, 500M, 1B)
        g.drawString(font, "Prize", x, y + 4, Theme.CREAM_TEXT, false);
        if (prizeBox != null) {
            prizeBox.setX(x + w - 130);
            prizeBox.setY(y);
            prizeBox.setWidth(130);
        }
        y += 22;
        String[] presets = {"50M", "100M", "250M", "500M", "1B"};
        int pw = (w - (presets.length - 1) * 4) / presets.length;
        int px = x;
        for (String p : presets) {
            boolean activePreset = p.equalsIgnoreCase(gm.prize.trim());
            drawPill(g, px, y, pw, 16, p,
                    activePreset ? Theme.mix(th.panel, Theme.AMBER_GOLD, 0.30f) : th.panel,
                    activePreset ? Theme.AMBER_GOLD : Theme.CREAM_TEXT,
                    activePreset ? Theme.AMBER_GOLD : th.border,
                    () -> {
                        gm.prize = p;
                        if (prizeBox != null) prizeBox.setValue(p);
                    });
            px += pw + 4;
        }
        y += 24;

        // Steppers matching reference image_63a539.png
        y = stepperRow(g, x, y, w, "Time to join", gm.timerMinutes == 0 ? "no timer" : (gm.timerMinutes + ":00"), th,
                () -> gm.timerMinutes = cyclePrev(gm.timerMinutes, new int[]{0, 1, 2, 3, 5, 10}),
                () -> gm.timerMinutes = cycleNext(gm.timerMinutes, new int[]{0, 1, 2, 3, 5, 10}));

        y = stepperRow(g, x, y, w, "Game length", gm.gameLengthSec + " s", th,
                () -> gm.gameLengthSec = cyclePrev(gm.gameLengthSec, new int[]{6, 10, 15, 30, 45, 60}),
                () -> gm.gameLengthSec = cycleNext(gm.gameLengthSec, new int[]{6, 10, 15, 30, 45, 60}));

        y = stepperRow(g, x, y, w, "Max players", gm.maxPlayers == 0 ? "no limit" : String.valueOf(gm.maxPlayers), th,
                () -> gm.maxPlayers = cyclePrev(gm.maxPlayers, new int[]{0, 8, 16, 32, 64}),
                () -> gm.maxPlayers = cycleNext(gm.maxPlayers, new int[]{0, 8, 16, 32, 64}));

        y = stepperRow(g, x, y, w, "Winners", String.valueOf(gm.winnersCount), th,
                () -> gm.winnersCount = Math.max(1, gm.winnersCount - 1),
                () -> gm.winnersCount = Math.min(5, gm.winnersCount + 1));

        y = stepperRow(g, x, y, w, "Players in a test run", String.valueOf(gm.testRunPlayers), th,
                () -> gm.testRunPlayers = cyclePrev(gm.testRunPlayers, new int[]{4, 8, 12, 20, 30}),
                () -> gm.testRunPlayers = cycleNext(gm.testRunPlayers, new int[]{4, 8, 12, 20, 30}));

        // Bottom Test Run & Start buttons
        int by = y + 4;
        drawPill(g, x, by, w / 2 - 4, 20, "Launch Test Run (" + gm.testRunPlayers + ")",
                Theme.mix(th.panel, th.accent, 0.25f), th.accentSoft, th.accent, () -> {
                    gm.seedTestPlayers(gm.testRunPlayers);
                    minecraft.setScreen(new GiveawayGameScreen(this, gm.selectedGame));
                });
        drawPill(g, x + w / 2 + 4, by, w / 2 - 4, 20, gm.acceptingEntries ? "Stop Giveaway" : "Start Giveaway",
                Theme.mix(th.panel, gm.acceptingEntries ? Theme.INGEN_RED : Theme.JUNGLE_GREEN, 0.25f),
                gm.acceptingEntries ? Theme.INGEN_RED : Theme.JUNGLE_GREEN,
                gm.acceptingEntries ? Theme.INGEN_RED : Theme.JUNGLE_GREEN, () -> {
                    if (gm.acceptingEntries) gm.stopGame();
                    else gm.startGame();
                });
    }

    private void renderCharacters(GuiGraphics g, int x, int y, int w, int h, Theme.SquadTheme th, GiveawayManager gm) {
        g.drawString(font, "CHARACTER OPTIONS", x, y, th.accent, false);
        y += 14;

        // Live preview strip showing how entrants will look inside minigames
        int prevH = 56;
        g.fill(x, y, x + w, y + prevH, 0xFF0B1016);
        drawBorder(g, x, y, w, prevH, th.border);
        String[] sample = {"VelociFan99", "AmberMC", "DinoKid_MC", "StegoPlays"};
        int slotW = w / sample.length;
        for (int i = 0; i < sample.length; i++) {
            int cx = x + i * slotW + slotW / 2;
            gm.drawCharacter(g, font, sample[i], cx, y + 32, i == 0);
        }
        y += prevH + 10;

        y = optionRow(g, x, y, w, "Character Style", new String[]{"Head Only", "Full Skin", "Chibi Mini"}, gm.charStyle, th,
                val -> gm.charStyle = val);
        y = optionRow(g, x, y, w, "Character Size", new String[]{"Small (2x)", "Medium (3x)", "Large (4x)"},
                gm.charSize <= 2 ? "Small (2x)" : (gm.charSize == 3 ? "Medium (3x)" : "Large (4x)"), th,
                val -> gm.charSize = val.startsWith("Small") ? 2 : (val.startsWith("Medium") ? 3 : 4));
        y = optionRow(g, x, y, w, "Name Tags", new String[]{"Above Skin", "Crown 1st", "Hidden"}, gm.nameTagMode, th,
                val -> gm.nameTagMode = val);
        optionRow(g, x, y, w, "Hat / Accessory", new String[]{"None", "Crown", "Raptor Cap", "Dino Mask"}, gm.accessory, th,
                val -> gm.accessory = val);
    }

    private void renderHudDisplay(GuiGraphics g, int x, int y, int w, int h, Theme.SquadTheme th, GiveawayManager gm, JurassicPayConfig cfg) {
        g.drawString(font, "ON-SCREEN GIVEAWAY HUD", x, y, th.accent, false);
        y += 14;

        // Toggle ON/OFF
        g.fill(x, y, x + w, y + 20, th.panel);
        drawBorder(g, x, y, w, 20, th.border);
        g.drawString(font, "Show Giveaway HUD on screen", x + 8, y + 6, Theme.CREAM_TEXT, false);
        drawPill(g, x + w - 44, y + 2, 40, 16, cfg.showGiveawayHud ? "ON" : "OFF",
                cfg.showGiveawayHud ? Theme.JUNGLE_GREEN : th.bg,
                cfg.showGiveawayHud ? 0xFF0A1016 : Theme.INGEN_RED,
                cfg.showGiveawayHud ? Theme.JUNGLE_GREEN : th.border,
                () -> {
                    cfg.showGiveawayHud = !cfg.showGiveawayHud;
                    cfg.save();
                });
        y += 28;

        // Editable HUD Title
        g.drawString(font, "HUD Title", x, y + 4, Theme.CREAM_TEXT, false);
        if (hudTitleBox != null) {
            hudTitleBox.setX(x + w - 150);
            hudTitleBox.setY(y);
            hudTitleBox.setWidth(150);
        }
        y += 28;

        // Live preview card inside panel
        g.drawString(font, "LIVE PREVIEW:", x, y, th.muted, false);
        y += 12;
        JurassicHud.drawGiveawayCard(g, minecraft, x + 8, y, 1.0f);
        y += JurassicHud.GIVEAWAY_H + 14;

        drawPill(g, x, y, 130, 20, "Drag HUD on Screen", Theme.mix(th.panel, Theme.AMBER_GOLD, 0.25f), Theme.AMBER_GOLD, Theme.AMBER_GOLD,
                () -> minecraft.setScreen(new HudEditorScreen(this)));
    }

    private int stepperRow(GuiGraphics g, int x, int y, int w, String label, String val, Theme.SquadTheme th, Runnable dec, Runnable inc) {
        g.fill(x, y, x + w, y + 19, th.panel);
        drawBorder(g, x, y, w, 19, th.border);
        g.drawString(font, label, x + 8, y + 6, Theme.CREAM_TEXT, false);
        int right = x + w - 4;
        drawPill(g, right - 18, y + 2, 18, 15, "+", th.sparkBg, th.accent, th.border, inc);
        int valW = 58;
        g.fill(right - 20 - valW, y + 2, right - 20, y + 17, th.sparkBg);
        g.drawString(font, val, right - 20 - valW / 2 - font.width(val) / 2, y + 6, Theme.AMBER_GOLD, false);
        drawPill(g, right - 40 - valW, y + 2, 18, 15, "-", th.sparkBg, th.accent, th.border, dec);
        return y + 22;
    }

    private int optionRow(GuiGraphics g, int x, int y, int w, String label, String[] opts, String activeOpt, Theme.SquadTheme th, java.util.function.Consumer<String> onPick) {
        g.drawString(font, label, x, y, th.muted, false);
        y += 11;
        int ox = x;
        for (String opt : opts) {
            int bw = Math.max(46, font.width(opt) + 12);
            boolean sel = opt.equalsIgnoreCase(activeOpt);
            drawPill(g, ox, y, bw, 16, opt,
                    sel ? Theme.mix(th.panel, th.accent, 0.30f) : th.panel,
                    sel ? th.accentSoft : Theme.CREAM_TEXT,
                    sel ? th.accent : th.border,
                    () -> onPick.accept(opt));
            ox += bw + 4;
        }
        return y + 24;
    }

    private int cycleNext(int cur, int[] arr) {
        for (int i = 0; i < arr.length; i++) {
            if (arr[i] == cur) return arr[Math.min(arr.length - 1, i + 1)];
        }
        return arr[0];
    }

    private int cyclePrev(int cur, int[] arr) {
        for (int i = 0; i < arr.length; i++) {
            if (arr[i] == cur) return arr[Math.max(0, i - 1)];
        }
        return arr[0];
    }

    private void drawPill(GuiGraphics g, int x, int y, int w, int h, String text, int bg, int fg, int border, Runnable action) {
        int r = Math.min(5, Math.min(w, h) / 2 - 1);
        for (int row = 0; row < h; row++) {
            int dy = row < r ? r - row : (row >= h - r ? row - (h - r - 1) : 0);
            int inset = dy <= 0 ? 0 : r - (int) Math.floor(Math.sqrt(Math.max(0, r * r - dy * dy)));
            g.fill(x + inset, y + row, x + w - inset, y + row + 1, border);
            if (row > 0 && row < h - 1) {
                g.fill(x + inset + 1, y + row, x + w - inset - 1, y + row + 1, bg);
            }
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
