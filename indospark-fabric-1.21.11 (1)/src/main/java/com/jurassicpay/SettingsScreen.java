package com.jurassicpay;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.fabricmc.loader.api.FabricLoader;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.ArrayList;
import java.util.List;

/**
 * Centered floating Indo'sPark / Jurassic Reborn popup dashboard (MC 1.21.11 API compliant).
 * 7 tabs: Main, Safety, Animations, Alerts, Logs, Hotkeys, Settings.
 * Uses custom dark-themed clickable hitboxes (zero vanilla grey buttons overlapping bottom strips).
 */
public class SettingsScreen extends Screen {
    public enum Tab {
        MAIN("Main"),
        HISTORY("History"),
        SAFETY("Safety"),
        ALERTS_FX("Alerts & FX"),
        STREAM_CHAT("Stream Chat"),
        HOTKEYS("Hotkeys"),
        THEMES("Themes"),
        SETTINGS("Settings");

        public final String label;
        Tab(String label) { this.label = label; }
    }

    private record HitRect(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private final Screen parent;
    private Tab activeTab = Tab.MAIN;
    private KeyMapping rebindingKey = null;
    private YearMonth historyMonth = YearMonth.now();
    private LocalDate selectedHistoryDay = LocalDate.now();
    private final List<HitRect> hitboxes = new ArrayList<>();
    private int sliderX, sliderY, sliderW, sliderH;
    private boolean draggingSlider = false;
    private EditBox channelBox;
    private EditBox prizeBox;

    // Floating popup bounds calculated per frame/init
    private int wx, wy, ww, wh;
    private static final int HEADER_H = 24;
    private static final int FOOTER_H = 22;

    public SettingsScreen(Screen parent) {
        super(Component.literal("Jurassic Reborn"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        computeWindowBounds();
        StreamChatClient sc = StreamChatClient.get();
        GiveawayManager gm = GiveawayManager.get();

        channelBox = new EditBox(font, 0, 0, 100, 16, Component.literal("Channel"));
        channelBox.setMaxLength(32);
        channelBox.setValue(sc.channel == null ? "" : sc.channel);
        channelBox.setHint(Component.literal("channel name"));
        channelBox.setResponder(v -> {
            String clean = v == null ? "" : v.trim().toLowerCase().replaceAll("^[@#]", "");
            sc.channel = clean;
        });
        channelBox.setVisible(false);
        channelBox.active = false;
        addRenderableWidget(channelBox);

        prizeBox = new EditBox(font, 0, 0, 80, 16, Component.literal("Prize"));
        prizeBox.setMaxLength(40);
        prizeBox.setValue(gm.prize == null ? "" : gm.prize);
        prizeBox.setHint(Component.literal("e.g. $500M"));
        prizeBox.setResponder(v -> gm.prize = v == null ? "" : v);
        prizeBox.setVisible(false);
        prizeBox.active = false;
        addRenderableWidget(prizeBox);
    }

    private void computeWindowBounds() {
        ww = Math.max(410, Math.min(650, Math.round(width * 0.88f)));
        wh = Math.max(240, Math.min(390, Math.round(height * 0.84f)));
        wx = (width - ww) / 2;
        wy = (height - wh) / 2;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        if (activeTab == Tab.ALERTS_FX && sliderW > 0
                && mx >= sliderX && mx <= sliderX + sliderW
                && my >= sliderY - 4 && my <= sliderY + sliderH + 6) {
            draggingSlider = true;
            updateSlider(mx);
            return true;
        }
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
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingSlider) {
            updateSlider(event.x());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingSlider) {
            draggingSlider = false;
            JurassicPayConfig.get().save();
            return true;
        }
        return super.mouseReleased(event);
    }

    private void updateSlider(double mx) {
        double v = Math.max(0.0, Math.min(1.0, (mx - sliderX) / (double) Math.max(1, sliderW)));
        JurassicPayConfig.get().animationIntensity = v;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (rebindingKey != null) {
            int code = event.key();
            if (code == GLFW.GLFW_KEY_ESCAPE) {
                rebindingKey = null;
                return true;
            }
            if (code == GLFW.GLFW_KEY_BACKSPACE || code == GLFW.GLFW_KEY_DELETE) {
                rebindingKey.setKey(InputConstants.UNKNOWN);
                Notices.push("Keybind cleared", Theme.AMBER_GOLD);
            } else {
                rebindingKey.setKey(InputConstants.Type.KEYSYM.getOrCreate(code));
                Notices.push("Bound to " + rebindingKey.getTranslatedKeyMessage().getString(), Theme.JUNGLE_GREEN);
            }
            KeyMapping.resetMapping();
            if (minecraft != null && minecraft.options != null) {
                minecraft.options.save();
            }
            rebindingKey = null;
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        computeWindowBounds();
        hitboxes.clear();
        sliderW = 0;

        Theme.SquadTheme th = Theme.active();
        JurassicPayConfig cfg = JurassicPayConfig.get();

        // Dim live Minecraft world behind floating popup
        g.fill(0, 0, width, height, 0x88000000);

        // Popup shadow & body
        g.fill(wx + 4, wy + 4, wx + ww + 4, wy + wh + 4, 0x99000000);
        g.fill(wx, wy, wx + ww, wy + wh, Theme.withAlpha(th.bg, cfg.getPopupOpacity()));
        drawBorder(g, wx, wy, ww, wh, th.accent);

        // Header bar
        g.fill(wx + 1, wy + 1, wx + ww - 1, wy + HEADER_H, Theme.mix(th.bg, th.panel, 0.7f));
        g.fill(wx + 1, wy + HEADER_H, wx + ww - 1, wy + HEADER_H + 1, th.accent);

        // Dynamic theme-matched pixel-art dino head emblem right next to Jurassic Reborn
        g.fill(wx + 8, wy + 3, wx + 26, wy + 21, th.sparkBg);
        drawBorder(g, wx + 8, wy + 3, 18, 18, th.accent);
        g.pose().pushMatrix();
        g.pose().translate(wx + 17f, wy + 12.5f);
        g.pose().scale(0.34f, 0.34f);
        drawThemeDinoHead(g, 0, 1, th);
        g.pose().popMatrix();

        g.drawString(font, "Jurassic Reborn", wx + 31, wy + 8, Theme.AMBER_GOLD, false);

        // Top-right credit (scaled smaller using MC 1.21.11 Matrix3x2fStack) + X close button
        int closeX = wx + ww - 20;
        int closeY = wy + 4;
        boolean closeHover = mouseX >= closeX && mouseX <= closeX + 16 && mouseY >= closeY && mouseY <= closeY + 16;
        drawBtn(g, closeX, closeY, 16, 16, "X", closeHover ? Theme.INGEN_RED : th.panel, closeHover ? 0xFFFFFFFF : Theme.CREAM_TEXT, closeHover ? Theme.INGEN_RED : th.border,
                () -> minecraft.setScreen(parent));

        String credit = "Created by indominrex";
        g.pose().pushMatrix();
        float sc = 0.75f;
        g.pose().translate(closeX - 8 - font.width(credit) * sc, wy + 9);
        g.pose().scale(sc, sc);
        g.drawString(font, credit, 0, 0, th.muted, false);
        g.pose().popMatrix();

        // 7-tab pill bar
        Tab[] tabs = Tab.values();
        int tabY = wy + HEADER_H + 6;
        int tabGap = 4;
        int tabH = 16;
        int totalW = ww - 24;
        int tabW = (totalW - (tabs.length - 1) * tabGap) / tabs.length;
        int tx = wx + 12;
        for (Tab t : tabs) {
            boolean active = (t == activeTab);
            boolean hov = mouseX >= tx && mouseX <= tx + tabW && mouseY >= tabY && mouseY <= tabY + tabH;
            int bg = active ? th.accent : (hov ? Theme.mix(th.panel, th.accent, 0.25f) : th.panel);
            int fg = active ? 0xFF0A1016 : Theme.CREAM_TEXT;
            int bd = active ? th.accent : th.border;
            drawBtn(g, tx, tabY, tabW, tabH, t.label, bg, fg, bd, () -> activeTab = t);
            tx += tabW + tabGap;
        }

        // Content area (strictly above footer strip!)
        int cx = wx + 12;
        int cy = tabY + tabH + 8;
        int cw = ww - 24;
        int ch = (wy + wh - FOOTER_H - 6) - cy;
        int sideW = 104;
        int mainW = cw - sideW - 10;

        if (channelBox != null) {
            boolean show = (activeTab == Tab.STREAM_CHAT);
            channelBox.setVisible(show);
            channelBox.active = show;
            if (!show) channelBox.setFocused(false);
        }
        if (prizeBox != null) {
            boolean show = (activeTab == Tab.STREAM_CHAT);
            prizeBox.setVisible(show);
            prizeBox.active = show;
            if (!show) prizeBox.setFocused(false);
        }

        switch (activeTab) {
            case MAIN -> renderMainTab(g, cx, cy, mainW, sideW, ch, mouseX, mouseY, th);
            case HISTORY -> renderHistoryTab(g, cx, cy, cw, ch, mouseX, mouseY, th);
            case SAFETY -> renderSafetyTab(g, cx, cy, mainW, sideW, ch, th, cfg);
            case ALERTS_FX -> renderAlertsFxTab(g, cx, cy, mainW, sideW, ch, th, cfg);
            case STREAM_CHAT -> renderStreamChatTab(g, cx, cy, cw, ch, th);
            case HOTKEYS -> renderHotkeysTab(g, cx, cy, cw, ch, th);
            case THEMES -> renderThemesTab(g, cx, cy, cw, ch, mouseX, mouseY, th, cfg);
            case SETTINGS -> renderSettingsTab(g, cx, cy, mainW, sideW, ch, th, cfg);
        }

        // Bottom animated Raptor Squad strip (strictly inside footer!)
        if (cfg.showBottomCreatureStrip) {
            int fy = wy + wh - FOOTER_H;
            g.fill(wx + 1, fy, wx + ww - 1, wy + wh - 1, th.stripBg);
            g.fill(wx + 1, fy, wx + ww - 1, fy + 1, Theme.mix(th.bg, th.accent, 0.45f));
            JurassicHud.drawThemeCreatureStrip(g, wx + 1, fy + 1, ww - 2, FOOTER_H - 2, th, true);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderMainTab(GuiGraphics g, int x, int y, int mainW, int sideW, int availH, int mx, int my, Theme.SquadTheme th) {
        ProfitTracker pt = ProfitTracker.get();
        BalanceHistory bh = BalanceHistory.get();
        BigDecimal net = pt.getNetProfit();
        int netCol = net.signum() > 0 ? Theme.JUNGLE_GREEN : (net.signum() < 0 ? Theme.INGEN_RED : Theme.CREAM_TEXT);

        // TODAY summary card
        int sumH = 34;
        g.fill(x, y, x + mainW, y + sumH, th.panel);
        drawBorder(g, x, y, mainW, sumH, th.border);
        g.fill(x, y, x + 3, y + sumH, th.accent);
        g.drawString(font, "TODAY", x + 10, y + 4, th.muted, false);
        g.drawString(font, Money.formatSigned(net), x + 10, y + 14, netCol, true);
        String track = pt.tracking ? "TRACKING" : "PAUSED";
        g.drawString(font, track, x + mainW - font.width(track) - 10, y + 12, pt.tracking ? Theme.JUNGLE_GREEN : Theme.AMBER_GOLD, false);

        // Connected TODAY BALANCE chart
        int chartLabelY = y + sumH + 6;
        g.drawString(font, "TODAY BALANCE", x, chartLabelY, Theme.CREAM_TEXT, false);
        String tag = "Daily graph";
        g.drawString(font, tag, x + mainW - font.width(tag), chartLabelY, th.muted, false);

        int chartY = chartLabelY + 11;
        int btnH = 18;
        int btnY = y + availH - btnH;
        int statsY = btnY - 22;
        int chartH = Math.max(54, statsY - chartY - 14);
        int chartW = mainW - 46;

        g.fill(x, chartY, x + chartW, chartY + chartH, th.sparkBg);
        drawBorder(g, x, chartY, chartW, chartH, th.border);

        // Time gridlines
        String[] times = {"00:00", "06:00", "12:00", "18:00", "24:00"};
        for (int i = 0; i < times.length; i++) {
            int gx = x + Math.round((chartW - 1) * (i / 4f));
            g.fill(gx, chartY + 1, gx + 1, chartY + chartH - 1, Theme.mix(th.sparkBg, 0xFFFFFFFF, 0.06f));
            int lx = i == 4 ? gx - font.width(times[i]) : (i == 0 ? gx : gx - font.width(times[i]) / 2);
            g.drawString(font, times[i], lx, chartY + chartH + 2, th.muted, false);
        }

        // Build chart points anchored at $0 so line is ALWAYS connected
        List<BalanceHistory.Point> raw = bh.points;
        double minV = 0, maxV = 1, curV = net.doubleValue();
        for (BalanceHistory.Point p : raw) {
            minV = Math.min(minV, p.value());
            maxV = Math.max(maxV, p.value());
        }
        minV = Math.min(minV, curV);
        maxV = Math.max(maxV, curV);
        if (Math.abs(maxV - minV) < 1.0) { minV -= 100; maxV += 100; }
        double padV = (maxV - minV) * 0.16;
        minV -= padV;
        maxV += padV;

        int zeroY = chartY + chartH - (int) Math.round(((0 - minV) / (maxV - minV)) * (chartH - 14)) - 7;
        g.fill(x + 1, zeroY, x + chartW - 1, zeroY + 1, Theme.withAlpha(Theme.AMBER_GOLD, 0.40f));

        // Y-axis labels
        g.drawString(font, Money.format(BigDecimal.valueOf(maxV)), x + chartW + 3, chartY + 2, th.muted, false);
        g.drawString(font, Money.format(BigDecimal.valueOf(minV)), x + chartW + 3, chartY + chartH - 9, th.muted, false);

        int lastPx = x + 6;
        int lastPy = zeroY;
        int lineCol = net.signum() < 0 ? Theme.INGEN_RED : th.accent;
        int fillCol = Theme.withAlpha(lineCol, 0.20f);

        if (raw.isEmpty()) {
            // Flat baseline anchored at $0
            drawChartSegment(g, x + 6, zeroY, x + chartW - 16, zeroY, lineCol, fillCol, chartY + chartH - 1);
            lastPx = x + chartW - 16;
            lastPy = zeroY;
        } else {
            int n = raw.size();
            int prevX = x + 6, prevY = zeroY;
            for (int i = 0; i < n; i++) {
                BalanceHistory.Point p = raw.get(i);
                int px = x + 6 + (int) Math.round((i / (double) Math.max(1, n - 1)) * (chartW - 22));
                int py = chartY + chartH - (int) Math.round(((p.value() - minV) / (maxV - minV)) * (chartH - 14)) - 7;
                drawChartSegment(g, prevX, prevY, px, py, lineCol, fillCol, chartY + chartH - 1);
                if (i < n - 1) g.fill(px - 1, py - 1, px + 2, py + 2, Theme.AMBER_GOLD);
                prevX = px;
                prevY = py;
            }
            lastPx = prevX;
            lastPy = prevY;
        }

        // Current balance Y-axis pill
        int pillY = Math.max(chartY, Math.min(chartY + chartH - 11, lastPy - 5));
        g.fill(x + chartW + 2, pillY, x + mainW, pillY + 11, lineCol);
        String yPillTxt = pt.hasBalance() ? Money.format(pt.getBalance()) : Money.formatSigned(net);
        g.drawString(font, yPillTxt, x + chartW + 4, pillY + 2, 0xFF0A1016, false);

        // Dynamic dino tracker right on the live tip (T-Rex if >= $0, Triceratops if < $0)
        drawDinoTracker(g, lastPx - 4, lastPy - 12, net.signum() >= 0);

        // 4-stat row
        int colW = mainW / 4;
        drawStat(g, x, statsY, "TOTAL NET", Money.formatSigned(net), netCol, th);
        drawStat(g, x + colW, statsY, "BEST DAY", Money.formatSigned(bh.getBestDay()), Theme.JUNGLE_GREEN, th);
        drawStat(g, x + colW * 2, statsY, "WORST DAY", Money.formatSigned(bh.getWorstDay()), Theme.INGEN_RED, th);
        drawStat(g, x + colW * 3, statsY, "AVG / DAY", Money.formatSigned(bh.getAverageDay()), Theme.AMBER_GOLD, th);

        // Custom dark themed action buttons lifted cleanly above footer!
        int bw = (mainW - 8) / 2;
        drawBtn(g, x, btnY, bw, btnH, pt.tracking ? "PAUSE SESSION" : "START SESSION", th.panel, Theme.CREAM_TEXT, th.accent,
                pt::toggleTracking);
        drawBtn(g, x + bw + 8, btnY, bw, btnH, "RESET TODAY", th.panel, Theme.INGEN_RED, Theme.INGEN_RED, () -> {
            pt.resetDay();
            bh.points.clear();
            bh.save();
            Notices.push("Park profit reset to $0", th.accent);
        });

        // Right-side IN-GAME BALANCE card + live 3D player skin card (stops cleanly above footer!)
        int rx = x + mainW + 10;
        drawBtn(g, rx, y, sideW, 18, "HUD Editor", th.panel, th.accentSoft, th.accent,
                () -> minecraft.setScreen(new HudEditorScreen(this)));

        // Live In-Game Balance card
        int by = y + 23;
        int balH = 36;
        g.fill(rx, by, rx + sideW, by + balH, Theme.mix(th.panel, Theme.AMBER_GOLD, 0.14f));
        drawBorder(g, rx, by, sideW, balH, Theme.AMBER_GOLD);
        g.fill(rx, by, rx + sideW, by + 2, Theme.AMBER_GOLD);
        g.fill(rx + 6, by + 7, rx + 12, by + 13, Theme.AMBER_GOLD);
        g.fill(rx + 7, by + 8, rx + 11, by + 12, 0xFFFFFCE8);
        String balLbl = pt.hasBalance() ? "BALANCE" : "NET PROFIT";
        g.drawString(font, balLbl, rx + 15, by + 6, th.muted, false);
        String balTxt = pt.hasBalance() ? Money.format(pt.getBalance()) : Money.formatSigned(pt.getNetProfit());
        if (balTxt.length() > 13) balTxt = balTxt.substring(0, 13);
        int balCol = pt.hasBalance() ? Theme.AMBER_GOLD : (pt.getNetProfit().signum() >= 0 ? Theme.JUNGLE_GREEN : Theme.INGEN_RED);
        g.drawString(font, balTxt, rx + sideW / 2 - font.width(balTxt) / 2, by + 20, balCol, false);

        int sy = by + balH + 6;
        int sh = Math.max(48, (y + availH) - sy);
        g.fill(rx, sy, rx + sideW, sy + sh, th.panel);
        drawBorder(g, rx, sy, sideW, sh, th.border);
        g.fill(rx, sy, rx + 2, sy + sh, th.accent);

        if (minecraft != null && minecraft.player != null) {
            int sc = Math.min(42, Math.max(24, sh / 3));
            float lockX = rx + sideW / 2f;
            float lockY = sy + (sh - 18) / 2f;
            // Locked facing forward (pass center instead of mouseX/mouseY)
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                    g, rx + 4, sy + 4, rx + sideW - 4, sy + sh - 18,
                    sc, 0.0625f, lockX, lockY, minecraft.player
            );
            // Draw distinct species pixel-art Dinosaur Head per active theme
            int hx = rx + sideW / 2;
            int hy = sy + (sh - 18) / 2 - Math.round(sc * 0.62f);
            drawThemeDinoHead(g, hx, hy, th);

            String name = minecraft.player.getName().getString();
            g.drawString(font, name, rx + sideW / 2 - font.width(name) / 2, sy + sh - 13, Theme.CREAM_TEXT, false);
        }
    }

    private static final String[] HEAD_BLUE = {
            ".........OOOOOO.........",
            "........OCLLHHCO........",
            "......OOOCMMMMCOOO......",
            ".....OMMMLDDDDLMMMO.....",
            "...OOBBMMLLLLLLMMBBOO...",
            "..OBBLLBMMDDDDMMBLLBBO..",
            ".OBLBBMMOOOOOOOOOMMBBLO.",
            ".OBBBMOOGGPMMMPGGOOBBBO.",
            ".OMBBMOGWPPMMMPWGOOBMMO.",
            "..OMMMOOEEEMMMMEEOOMMO..",
            "...OMMLMMMMMMMMMMLMMO...",
            "...OMMDDDDMLLMMDDDMMO...",
            "...OMMLLDDMLLMMDDLLMO...",
            "..ODMMLLOMMDMMDMOLMMDO..",
            "..ODMMDDDDDDDDDDDDMMDO..",
            "..ODMOOWOOOWWOOOWOOMDO..",
            "..ODMORWWRRWWWRRWORMDO..",
            "...ODMOWWWRRRRWWWOMDO...",
            "....ODMMMMMMMMMMMMDO....",
            ".....OOOOOOOOOOOOOO....."
    };

    private static final String[] HEAD_ECHO = {
            "...........OO...........",
            "..........OCLO..........",
            ".........OCHLCO.........",
            "........OCHHLLCO........",
            ".......OCHHHLLLCO.......",
            "......OOCHHHLLLCOO......",
            "....OODMMHHHHLLMMDOO....",
            "...ODMMLLMMMMMMLLMMDO...",
            "..ODMOOOGGMLLMGGOOOMDO..",
            ".ODMMOGWPMMLMMMPWGOOMDO.",
            ".ODMMOGGPPMMMMMPGGOMMDO.",
            "..ODMMOOEEMMMMMEEOOMDO..",
            "...ODMMMMMLLLLMMMMMDO...",
            ".....OOBBBBHHBBBBOO.....",
            "......OBBBNHHNBBBO......",
            ".......OBBBHHBBBO.......",
            "........OBBHHBBO........",
            ".........OBHHBO.........",
            "..........OHBO..........",
            "...........OO..........."
    };

    private static final String[] HEAD_DELTA = {
            "..OOOOO..........OOOOO..",
            ".OLLMMMO..OOOO..OMMMLLO.",
            "OMLLHHMMOOMLLLMOOMMHHMO.",
            "ODMMMMMMLLMMMMLLMMMMMMDO",
            "ODMSSMMLMSSSSSSMLMSSMMDO",
            "ODMMMMMLLDDDDDDLLMMMMMDO",
            "ODMMOOOGGMMLLMMGGOOOMMDO",
            "ODMMOGGWPMMLLMMPWGOMMMDO",
            "ODMMOGGPPMMMMMMPGGOMMMDO",
            "ODMMMOOEEMMLLMMMEEOMMMDO",
            ".ODMMMMMLLMMMMLLMMMMMDO.",
            "..ODMMMLONNDDNNOLMMMDO..",
            ".ODMMMMDDDDDDDDDDMMMMDO.",
            ".ODMOOWWOOWWWWOOWWOOMDO.",
            ".ODMORWWRRRRRRRRWWRRMDO.",
            ".ODMORRRRTTRRTTRRRROMDO.",
            ".ODMORRWWRTTTTWRRWORMDO.",
            "..ODMOOWWWWOOWWWWOOMDO..",
            "...ODMMMMMMMMMMMMMMDO...",
            "....OOOOOOOOOOOOOOOO...."
    };

    private static final String[] HEAD_CHARLIE = {
            ".......OOOOOOOOOO.......",
            ".....OODMMLLLLMMDOO.....",
            "....ODMMMBBHHBBMMMDO....",
            "...ODMMLLMMMMMMLLMMDO...",
            "..ODMMMLLMBHHBMLLMMMDO..",
            "OOBBBMMMDDDDDDDDMMMBBBOO",
            "OHBGLMMOOIIMMIIMMOOLGBHO",
            "OHBGLMOIWPMMMMPWIOOLGBHO",
            "OHBGLMOIPPMMMMPPIOOLGBHO",
            "OOBGLMMOOEEMMEEMMOOLGBOO",
            ".ODDDMMMDDDDDDDDMMMDDDO.",
            "..ODMMMONNDDDDNNOMMMDO..",
            "..ODMMMMDDDDDDDDMMMMDO..",
            "..ODMOOWWOOWWOOWWOOMDO..",
            "..ODMORWWRWWRWWRRWOMDO..",
            "...ODMRRWWWRRWWWRRMDO...",
            "...ODMOWWWRRWWWWOOMDO...",
            "....ODMMMMMMMMMMMMDO....",
            ".....ODDDDDDDDDDDDO.....",
            "......OOOOOOOOOOOO......"
    };

    private void drawThemeDinoHead(GuiGraphics g, int hx, int hy, Theme.SquadTheme th) {
        String[] rows = switch (th) {
            case ECHO -> HEAD_ECHO;
            case DELTA -> HEAD_DELTA;
            case CHARLIE -> HEAD_CHARLIE;
            default -> HEAD_BLUE;
        };
        int px = 2; // crisp 48x40 pixel-art mascot head
        int ox = hx - (rows[0].length() * px) / 2;
        int oy = hy - (rows.length * px) / 2 - 2;
        for (int ry = 0; ry < rows.length; ry++) {
            String row = rows[ry];
            for (int rx = 0; rx < row.length(); rx++) {
                char c = row.charAt(rx);
                if (c == '.') continue;
                int col = switch (th) {
                   case ECHO -> switch (c) { case 'O' -> 0xFF2A1205; case 'D' -> 0xFF7C2D12; case 'M' -> 0xFFC2410C; case 'L' -> 0xFFEA580C; case 'C' -> 0xFFD97706; case 'B' -> 0xFFF59E0B; case 'H' -> 0xFFFDE68A; case 'E' -> 0xFF431407; case 'G' -> 0xFFFEF08A; case 'P' -> 0xFF0F172A; case 'W' -> 0xFFFFFFFF; case 'N' -> 0xFF451A03; default -> 0; };
                    case DELTA -> switch (c) { case 'O' -> 0xFF041A0D; case 'D' -> 0xFF0A3A1E; case 'M' -> 0xFF15803D; case 'L' -> 0xFF22C55E; case 'S' -> 0xFF4ADE80; case 'H' -> 0xFF86EFAC; case 'E' -> 0xFF062915; case 'G' -> 0xFFFBBF24; case 'P' -> 0xFF0A0F14; case 'W' -> 0xFFFFFFFF; case 'N' -> 0xFF052E16; case 'R' -> 0xFF7F1D1D; case 'T' -> 0xFFDC2626; default -> 0; };
                    case CHARLIE -> switch (c) { case 'O' -> 0xFF041A24; case 'D' -> 0xFF0B3B4E; case 'M' -> 0xFF0E7490; case 'L' -> 0xFF06B6D4; case 'B' -> 0xFF2DD4BF; case 'H' -> 0xFFA5F3FC; case 'G' -> 0xFF14B8A6; case 'I' -> 0xFF67E8F9; case 'E' -> 0xFF082F49; case 'P' -> 0xFF020617; case 'W' -> 0xFFFFFFFF; case 'N' -> 0xFF052330; case 'R' -> 0xFF083344; default -> 0; };
                    default -> switch (c) { case 'O' -> 0xFF06131F; case 'D' -> 0xFF0D3A50; case 'M' -> 0xFF155E75; case 'L' -> 0xFF2289A6; case 'C' -> 0xFF0284C7; case 'B' -> 0xFF38BDF8; case 'H' -> 0xFFBAE6FD; case 'E' -> 0xFF0F2B3D; case 'G' -> 0xFFFBBF24; case 'P' -> 0xFF090D16; case 'W' -> 0xFFFFFFFF; case 'R' -> 0xFF7F1D1D; default -> 0; };
                };
                if (col != 0) {
                    g.fill(ox + rx * px, oy + ry * px, ox + (rx + 1) * px, oy + (ry + 1) * px, col);
                }
            }
        }
    }

    private void renderHistoryTab(GuiGraphics g, int x, int y, int cw, int ch, int mx, int my, Theme.SquadTheme th) {
        BalanceHistory bh = BalanceHistory.get();
        ProfitTracker pt = ProfitTracker.get();
        LocalDate today = LocalDate.now();

        // Top toolbar: [ < ]  December 2026  [ > ]  [ Today ]   Month -$3.4B
        int barH = 16;
        drawBtn(g, x, y, 18, barH, "<", th.panel, Theme.CREAM_TEXT, th.border, () -> {
            historyMonth = historyMonth.minusMonths(1);
        });
        String mTitle = historyMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));
        int titleW = Math.max(82, font.width(mTitle) + 10);
        g.drawString(font, mTitle, x + 22 + (titleW - font.width(mTitle)) / 2, y + 4, th.accentSoft, false);
        int nx = x + 24 + titleW;
        drawBtn(g, nx, y, 18, barH, ">", th.panel, Theme.CREAM_TEXT, th.border, () -> {
            historyMonth = historyMonth.plusMonths(1);
        });
        drawBtn(g, nx + 22, y, 42, barH, "Today", th.panel, Theme.CREAM_TEXT, th.accent, () -> {
            historyMonth = YearMonth.now();
            selectedHistoryDay = LocalDate.now();
        });

        BigDecimal monthNet = bh.getMonthNet(historyMonth);
        int mCol = monthNet.signum() > 0 ? Theme.JUNGLE_GREEN : (monthNet.signum() < 0 ? Theme.INGEN_RED : th.muted);
        String mTxt = "Month " + Money.formatSigned(monthNet);
        g.drawString(font, mTxt, nx + 72, y + 4, mCol, false);

        String dayLabel = "Selected: " + selectedHistoryDay.toString();
        g.drawString(font, dayLabel, x + cw - font.width(dayLabel), y + 4, th.muted, false);

        // Weekday header (Mon .. Sun)
        int gridY = y + barH + 5;
        int colW = cw / 7;
        int gapX = 1;
        int gapY = 1;
        String[] wk = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
        for (int c = 0; c < 7; c++) {
            int cx = x + c * colW;
            g.drawString(font, wk[c], cx + (colW - font.width(wk[c])) / 2, gridY, th.muted, false);
        }
        gridY += 10;

        // Calculate rows needed for this month (Mon=0 .. Sun=6)
        LocalDate first = historyMonth.atDay(1);
        int firstOffset = first.getDayOfWeek().getValue() - 1;
        int daysInMonth = historyMonth.lengthOfMonth();
        int totalRows = (firstOffset + daysInMonth + 6) / 7;
        int calH = Math.min(78, Math.max(58, (ch * 42) / 100));
        int cellH = Math.max(10, (calH - (totalRows - 1) * gapY) / totalRows);

        for (int day = 1; day <= daysInMonth; day++) {
            LocalDate d = historyMonth.atDay(day);
            int slot = firstOffset + (day - 1);
            int row = slot / 7;
            int col = slot % 7;
            int cellX = x + col * colW;
            int cellY = gridY + row * (cellH + gapY);
            int cellW = (col == 6) ? (x + cw - cellX) : (colW - gapX);

            BigDecimal val = bh.getDayNet(d);
            boolean hasData = (val != null && val.signum() != 0);
            boolean isSel = d.equals(selectedHistoryDay);
            boolean isToday = d.equals(today);
            boolean hov = mx >= cellX && mx <= cellX + cellW && my >= cellY && my <= cellY + cellH;

            int bg = th.panel;
            if (hasData) {
                bg = val.signum() > 0 ? Theme.mix(th.bg, 0xFF15803D, 0.58f) : Theme.mix(th.bg, 0xFF991B1B, 0.62f);
            }
            if (hov && !isSel) {
                bg = Theme.mix(bg, th.accent, 0.18f);
            }

            g.fill(cellX, cellY, cellX + cellW, cellY + cellH, bg);
            if (isSel) {
                drawBorder(g, cellX, cellY, cellW, cellH, 0xFFFFFFFF);
            } else if (isToday) {
                drawBorder(g, cellX, cellY, cellW, cellH, th.accent);
            } else {
                drawBorder(g, cellX, cellY, cellW, cellH, Theme.mix(th.bg, th.border, 0.7f));
            }

            // Day number left
            g.drawString(font, String.valueOf(day), cellX + 3, cellY + Math.max(1, (cellH - 8) / 2), isSel ? 0xFFFFFFFF : Theme.CREAM_TEXT, false);

            // Signed net right
            if (hasData) {
                String amt = Money.formatSigned(val);
                int maxAmtW = cellW - font.width(String.valueOf(day)) - 6;
                if (font.width(amt) <= maxAmtW) {
                    g.drawString(font, amt, cellX + cellW - font.width(amt) - 2, cellY + Math.max(1, (cellH - 8) / 2),
                            val.signum() > 0 ? 0xFFDCFCE7 : 0xFFFEE2E2, false);
                }
            }

            final LocalDate pick = d;
            hitboxes.add(new HitRect(cellX, cellY, cellW, cellH, () -> selectedHistoryDay = pick));
        }

        // Bottom Graph for selected day
        int graphLabelY = gridY + totalRows * (cellH + gapY) + 5;
        g.drawString(font, "GRAPH - " + selectedHistoryDay.toString(), x, graphLabelY, th.accent, false);

        int statsH = 22;
        int axisH = 10;
        int chartY = graphLabelY + 10;
        int chartH = Math.max(32, (y + ch - statsH - axisH) - chartY);
        int pillW = 48;
        int chartW = cw - pillW - 4;

        g.fill(x, chartY, x + chartW, chartY + chartH, th.sparkBg);
        drawBorder(g, x, chartY, chartW, chartH, th.border);

        // Gridlines
        for (int i = 1; i < 4; i++) {
            int gy = chartY + (chartH * i) / 4;
            g.fill(x + 1, gy, x + chartW - 1, gy + 1, Theme.mix(th.sparkBg, 0xFFFFFFFF, 0.06f));
        }
        for (int i = 1; i < 4; i++) {
            int gx = x + (chartW * i) / 4;
            g.fill(gx, chartY + 1, gx + 1, chartY + chartH - 1, Theme.mix(th.sparkBg, 0xFFFFFFFF, 0.05f));
        }

        List<BalanceHistory.Point> pts = bh.getDayPoints(selectedHistoryDay);
        BigDecimal selNet = bh.getDayNet(selectedHistoryDay);
        if (selNet == null) selNet = BigDecimal.ZERO;

        double minV = 0.0, maxV = 0.0;
        for (BalanceHistory.Point p : pts) {
            if (p.value() < minV) minV = p.value();
            if (p.value() > maxV) maxV = p.value();
        }
        double span = Math.max(1.0, maxV - minV);
        minV -= span * 0.12;
        maxV += span * 0.12;
        span = maxV - minV;

        int zeroY = chartY + chartH - 3 - (int) (((0.0 - minV) / span) * (chartH - 6));
        zeroY = Math.max(chartY + 2, Math.min(chartY + chartH - 2, zeroY));
        g.fill(x + 1, zeroY, x + chartW - 1, zeroY + 1, Theme.withAlpha(Theme.AMBER_GOLD, 0.40f));

        int lineCol = selNet.signum() < 0 ? Theme.INGEN_RED : th.accent;
        int fillCol = Theme.withAlpha(lineCol, 0.16f);
        int lastPx = x + 4;
        int lastPy = zeroY;

        if (pts.isEmpty()) {
            // Flat baseline anchored at $0 + clear hint when a clicked day has no events
            g.fill(x + 2, zeroY, x + chartW - 2, zeroY + 1, Theme.withAlpha(lineCol, 0.45f));
            String emptyTxt = "No events recorded on " + selectedHistoryDay.toString();
            g.drawString(font, emptyTxt, x + (chartW - font.width(emptyTxt)) / 2, chartY + (chartH - 8) / 2 - 4, th.muted, false);
            lastPx = x + chartW - 6;
            lastPy = zeroY;
        } else {
            int n = pts.size();
            int prevX = x + 2, prevY = zeroY;
            for (int i = 0; i < n; i++) {
                BalanceHistory.Point p = pts.get(i);
                int px = x + 4 + (int) ((p.minuteOfDay() / 1440.0) * (chartW - 10));
                int py = chartY + chartH - 3 - (int) (((p.value() - minV) / span) * (chartH - 6));
                py = Math.max(chartY + 2, Math.min(chartY + chartH - 2, py));
                if (i == 0) {
                    prevX = px;
                    prevY = py;
                } else {
                    drawLine(g, prevX, prevY, px, py, lineCol);
                    int loX = Math.min(prevX, px), hiX = Math.max(prevX, px);
                    for (int fx = loX; fx <= hiX; fx += 2) {
                        int topY = Math.min(prevY, py);
                        g.fill(fx, topY, fx + 1, Math.max(topY, zeroY), fillCol);
                    }
                    prevX = px;
                    prevY = py;
                }
                lastPx = px;
                lastPy = py;
            }
            g.fill(lastPx - 2, lastPy - 2, lastPx + 3, lastPy + 3, 0xFFFFFFFF);
        }

        // Right-edge Y-axis side pill (matches reference!)
        int pillY = Math.max(chartY, Math.min(chartY + chartH - 11, lastPy - 5));
        g.fill(x + chartW + 2, pillY, x + cw, pillY + 11, lineCol);
        String yPill = (selectedHistoryDay.equals(today) && pt.hasBalance())
                ? Money.format(pt.getBalance())
                : Money.formatSigned(selNet);
        g.drawString(font, yPill, x + chartW + 4, pillY + 2, 0xFF0A1016, false);

        // Time axis ticks
        int axY = chartY + chartH + 2;
        String[] ticks = {"00:00", "06:00", "12:00", "18:00", "24:00"};
        for (int i = 0; i < ticks.length; i++) {
            int tx = x + (chartW * i) / (ticks.length - 1);
            int ox = (i == ticks.length - 1) ? (tx - font.width(ticks[i])) : (i == 0 ? tx : tx - font.width(ticks[i]) / 2);
            g.drawString(font, ticks[i], ox, axY, th.muted, false);
        }

        // Bottom 4-stat bar
        int sy = y + ch - statsH;
        int sw = cw / 4;
        int netCol = selNet.signum() > 0 ? Theme.JUNGLE_GREEN : (selNet.signum() < 0 ? Theme.INGEN_RED : Theme.CREAM_TEXT);
        drawStat(g, x, sy, "DAY NET", Money.formatSigned(selNet), netCol, th);
        drawStat(g, x + sw, sy, "EVENTS", String.valueOf(bh.getDayEvents(selectedHistoryDay)), Theme.CREAM_TEXT, th);
        String balTxt = pt.hasBalance() ? Money.format(pt.getBalance()) : Money.formatSigned(pt.getNetProfit());
        drawStat(g, x + sw * 2, sy, "BALANCE", balTxt, Theme.AMBER_GOLD, th);
        String shortDate = selectedHistoryDay.format(DateTimeFormatter.ofPattern("MM-dd"));
        drawStat(g, x + sw * 3, sy, "DATE", shortDate, th.accentSoft, th);
    }

    private void renderSafetyTab(GuiGraphics g, int x, int y, int mainW, int sideW, int availH, Theme.SquadTheme th, JurassicPayConfig cfg) {
        g.drawString(font, "SAFETY / HIGH-VOLTAGE /PAY", x, y, th.accent, false);
        int ry = y + 16;
        ry = toggleRow(g, x, ry, mainW, "High-Voltage /pay Confirm", cfg.confirmPayEnabled, th, () -> { cfg.confirmPayEnabled = !cfg.confirmPayEnabled; cfg.save(); });
        ry = toggleRow(g, x, ry, mainW, "Max Single /pay Cap", cfg.maxSingleCapEnabled, th, () -> { cfg.maxSingleCapEnabled = !cfg.maxSingleCapEnabled; cfg.save(); });
        ry = toggleRow(g, x, ry, mainW, "Duplicate /pay Guard (10s)", cfg.duplicatePayGuard, th, () -> { cfg.duplicatePayGuard = !cfg.duplicatePayGuard; cfg.save(); });
        ry = toggleRow(g, x, ry, mainW, "Confirm Cooldown (1.5s)", cfg.confirmCooldown, th, () -> { cfg.confirmCooldown = !cfg.confirmCooldown; cfg.save(); });

        ry += 6;
        g.drawString(font, "CONFIRM THRESHOLD", x, ry, th.muted, false);
        ry += 11;
        chipRow(g, x, ry, new String[]{"100M", "500M", "1B", "5B", "10B"}, cfg.confirmPayThreshold, th, val -> { cfg.confirmPayThreshold = val; cfg.save(); });

        ry += 24;
        g.drawString(font, "HARD CAP LIMIT", x, ry, th.muted, false);
        ry += 11;
        chipRow(g, x, ry, new String[]{"5B", "10B", "25B", "50B", "OFF"}, cfg.hardCapLimit, th, val -> { cfg.hardCapLimit = val; cfg.save(); });

        // Right-side status panel
        int rx = x + mainW + 10;
        g.fill(rx, y, rx + sideW, y + availH, th.panel);
        drawBorder(g, rx, y, sideW, availH, cfg.confirmPayEnabled ? Theme.JUNGLE_GREEN : Theme.INGEN_RED);
        g.drawCenteredString(font, cfg.confirmPayEnabled ? "FENCE ACTIVE" : "FENCE OFF", rx + sideW / 2, y + 12, cfg.confirmPayEnabled ? Theme.JUNGLE_GREEN : Theme.INGEN_RED);
        g.drawCenteredString(font, "Gate: $" + cfg.confirmPayThreshold, rx + sideW / 2, y + 30, Theme.CREAM_TEXT);
        g.drawCenteredString(font, "Cap: " + cfg.hardCapLimit, rx + sideW / 2, y + 44, th.muted);
        drawBtn(g, rx + 8, y + availH - 26, sideW - 16, 18, "Test Modal", th.bg, th.accentSoft, th.accent, () -> {
            minecraft.setScreen(new ConfirmPayScreen(this, "RexHost", Money.parseCompact("5B"), "pay RexHost 5B"));
        });
    }

    private void renderAlertsFxTab(GuiGraphics g, int x, int y, int mainW, int sideW, int availH, Theme.SquadTheme th, JurassicPayConfig cfg) {
        g.drawString(font, "ALERTS & ANIMATIONS", x, y, th.accent, false);

        // Compact 2-column toggle grid (all 6 toggles preserved!)
        int ry = y + 13;
        int colGap = 6;
        int halfW = (mainW - colGap) / 2;
        miniToggle(g, x, ry, halfW, "Pay Animation", cfg.payAnimationEnabled, th, () -> { cfg.payAnimationEnabled = !cfg.payAnimationEnabled; cfg.save(); });
        miniToggle(g, x + halfW + colGap, ry, halfW, "Big Pay Popup", cfg.popupEnabled, th, () -> { cfg.popupEnabled = !cfg.popupEnabled; cfg.save(); });
        ry += 17;
        miniToggle(g, x, ry, halfW, "Creature Strip", cfg.showBottomCreatureStrip, th, () -> { cfg.showBottomCreatureStrip = !cfg.showBottomCreatureStrip; cfg.save(); });
        miniToggle(g, x + halfW + colGap, ry, halfW, "Sound Alerts", cfg.soundEffects, th, () -> { cfg.soundEffects = !cfg.soundEffects; cfg.save(); });
        ry += 17;
        miniToggle(g, x, ry, halfW, "Toast Notices", cfg.toastNotices, th, () -> { cfg.toastNotices = !cfg.toastNotices; cfg.save(); });
        miniToggle(g, x + halfW + colGap, ry, halfW, "Streak Alert", cfg.streakAlerts, th, () -> { cfg.streakAlerts = !cfg.streakAlerts; cfg.save(); });

        // Payout intensity slider (10M -> 1B+)
        ry += 20;
        g.drawString(font, "PAYOUT INTENSITY (10M → 1B+)", x, ry, th.muted, false);
        ry += 10;
        sliderX = x;
        sliderY = ry;
        sliderW = mainW - 6;
        sliderH = 9;
        g.fill(sliderX, sliderY, sliderX + sliderW, sliderY + sliderH, th.sparkBg);
        drawBorder(g, sliderX, sliderY, sliderW, sliderH, th.border);
        int fillW = Math.round((float) cfg.animationIntensity * (sliderW - 2));
        g.fill(sliderX + 1, sliderY + 1, sliderX + 1 + fillW, sliderY + sliderH - 1, th.accent);
        int knobX = sliderX + fillW;
        g.fill(knobX - 2, sliderY - 2, knobX + 4, sliderY + sliderH + 2, Theme.AMBER_GOLD);

        // Speed & Popup style chip rows
        ry += 15;
        g.drawString(font, "SPEED", x, ry, th.muted, false);
        ry += 10;
        chipRow(g, x, ry, new String[]{"Slow", "Normal", "Fast", "Turbo"}, cfg.swimSpeed, th, val -> { cfg.swimSpeed = val; cfg.save(); });

        ry += 18;
        g.drawString(font, "POPUP STYLE (500M+)", x, ry, th.muted, false);
        ry += 10;
        chipRow(g, x, ry, new String[]{"Slide Down", "Roar Zoom", "Amber Flash", "Minimal"}, cfg.popupStyle, th, val -> { cfg.popupStyle = val; cfg.save(); });

        ry += 18;
        g.drawString(font, "ALERT THRESHOLD", x, ry, th.muted, false);
        ry += 10;
        chipRow(g, x, ry, new String[]{"100M", "500M", "1B", "5B"}, cfg.bigPopupThreshold, th, val -> { cfg.bigPopupThreshold = val; cfg.save(); });

        ry += 18;
        g.drawString(font, "SOUND STYLE", x, ry, th.muted, false);
        ry += 10;
        chipRow(g, x, ry, new String[]{"Amber Chime", "T-Rex Roar", "Electric Fence", "Muted"}, cfg.alertSoundStyle, th, val -> { cfg.alertSoundStyle = val; cfg.save(); });

        // Right-side stacked sidebar: HUD OVERLAYS + TEST ALERTS
        int rx = x + mainW + 10;
        int topH = Math.min(108, Math.max(92, (availH * 56) / 100));
        g.fill(rx, y, rx + sideW, y + topH, th.panel);
        drawBorder(g, rx, y, sideW, topH, th.border);
        g.drawCenteredString(font, "HUD OVERLAYS", rx + sideW / 2, y + 6, th.accent);
        int oy = y + 19;
        oy = miniToggle(g, rx + 6, oy, sideW - 12, "Profit HUD", cfg.showProfitHud, th, () -> { cfg.showProfitHud = !cfg.showProfitHud; cfg.save(); });
        oy = miniToggle(g, rx + 6, oy, sideW - 12, "Compact Bar", cfg.compactProfitHud, th, () -> { cfg.compactProfitHud = !cfg.compactProfitHud; cfg.save(); });
        oy = miniToggle(g, rx + 6, oy, sideW - 12, "Streak HUD", cfg.showStreakHud, th, () -> { cfg.showStreakHud = !cfg.showStreakHud; cfg.save(); });
        oy = miniToggle(g, rx + 6, oy, sideW - 12, "Tax HUD", cfg.showTaxHud, th, () -> { cfg.showTaxHud = !cfg.showTaxHud; cfg.save(); });
        drawBtn(g, rx + 6, y + topH - 20, sideW - 12, 15, "Drag Editor", th.bg, th.accentSoft, th.accent,
                () -> minecraft.setScreen(new HudEditorScreen(this)));

        int ty = y + topH + 6;
        int thH = Math.max(66, (y + availH) - ty);
        g.fill(rx, ty, rx + sideW, ty + thH, th.panel);
        drawBorder(g, rx, ty, sideW, thH, th.border);
        g.drawCenteredString(font, "TEST ALERTS", rx + sideW / 2, ty + 6, th.accent);
        int by = ty + 19;
        drawBtn(g, rx + 6, by, sideW - 12, 16, "Apex Payout", th.bg, Theme.AMBER_GOLD, Theme.AMBER_GOLD, () -> {
            PaymentPopup.trigger(true, "RexHost", Money.parseCompact("250M"));
            minecraft.setScreen(null);
        });
        drawBtn(g, rx + 6, by + 20, sideW - 12, 16, "500M+ Meteor", th.bg, Theme.INGEN_RED, Theme.INGEN_RED, () -> {
            PaymentPopup.trigger(true, "IndomRex", Money.parseCompact("1B"));
            minecraft.setScreen(null);
        });
        drawBtn(g, rx + 6, by + 40, sideW - 12, 16, "Toast Notice", th.bg, Theme.JUNGLE_GREEN, Theme.JUNGLE_GREEN, () -> {
            Notices.push("Test payout +$50M!", th.accent);
        });
    }

    private void renderThemesTab(GuiGraphics g, int x, int y, int cw, int ch, int mx, int my, Theme.SquadTheme th, JurassicPayConfig cfg) {
        g.drawString(font, "RAPTOR SQUAD THEMES", x, y, th.accent, false);
        String hint = "Click any card to equip theme & dino head";
        g.drawString(font, hint, x + cw - font.width(hint), y, th.muted, false);

        Theme.SquadTheme[] all = Theme.SquadTheme.values();
        int gap = 8;
        int cardW = (cw - gap * (all.length - 1)) / all.length;
        int cardY = y + 14;
        int cardH = Math.max(88, ch - 16);

        for (int i = 0; i < all.length; i++) {
            Theme.SquadTheme t = all[i];
            int cx = x + i * (cardW + gap);
            boolean sel = (t == th);
            boolean hov = mx >= cx && mx <= cx + cardW && my >= cardY && my <= cardY + cardH;

            String species = switch (t) {
                case ECHO -> "Pterodactyl";
                case DELTA -> "T-Rex";
                case CHARLIE -> "Mosasaurus";
                default -> "Velociraptor";
            };

            // Card background, border & glowing left accent strip
            int cardBg = hov ? Theme.mix(t.panel, t.accent, 0.14f) : t.panel;
            g.fill(cx, cardY, cx + cardW, cardY + cardH, cardBg);
            drawBorder(g, cx, cardY, cardW, cardH, sel ? t.accent : (hov ? t.accentSoft : t.border));
            g.fill(cx, cardY, cx + (sel ? 3 : 2), cardY + cardH, sel ? t.accent : Theme.withAlpha(t.accent, 0.65f));

            // Theme title & dino species
            g.drawString(font, t.id, cx + 8, cardY + 7, t.accent, false);
            g.drawString(font, species, cx + 8, cardY + 18, t.muted, false);

            // Active check badge in top-right when selected
            if (sel) {
                String badge = "ACTIVE";
                int bw = font.width(badge) + 6;
                g.fill(cx + cardW - bw - 5, cardY + 6, cx + cardW - 5, cardY + 16, t.accent);
                g.drawString(font, badge, cx + cardW - bw - 2, cardY + 7, 0xFF0A1016, false);
            }

            // Locked mini character torso + 24x20 high-detail Dino Head
            int midX = cx + cardW / 2;
            int headY = cardY + Math.max(46, (cardH - 28) / 2 + 4);
            int torsoY = headY + 18;
            if (torsoY + 24 < cardY + cardH - 24) {
                g.fill(midX - 10, torsoY, midX + 10, torsoY + 16, 0xFF0284C7);
                g.fill(midX - 14, torsoY, midX - 10, torsoY + 15, 0xFF0369A1);
                g.fill(midX + 10, torsoY, midX + 14, torsoY + 15, 0xFF0369A1);
                g.fill(midX - 9, torsoY + 16, midX - 1, torsoY + 24, 0xFF1E3A8A);
                g.fill(midX + 1, torsoY + 16, midX + 9, torsoY + 24, 0xFF1E3A8A);
            }
            drawThemeDinoHead(g, midX, headY, t);

            // Bottom action pill button
            int btnY = cardY + cardH - 20;
            String btnTxt = sel ? "EQUIPPED" : "SELECT";
            int bBg = sel ? t.accent : t.bg;
            int bFg = sel ? 0xFF0A1016 : Theme.CREAM_TEXT;
            g.fill(cx + 8, btnY, cx + cardW - 8, btnY + 14, bBg);
            drawBorder(g, cx + 8, btnY, cardW - 16, 14, t.accent);
            g.drawString(font, btnTxt, midX - font.width(btnTxt) / 2, btnY + 3, bFg, false);

            // Entire card is clickable
            final Theme.SquadTheme picked = t;
            hitboxes.add(new HitRect(cx, cardY, cardW, cardH, () -> {
                cfg.theme = picked.id;
                cfg.save();
                Notices.push("Theme: " + picked.label, picked.accent);
            }));
        }
    }

    private void renderSettingsTab(GuiGraphics g, int x, int y, int mainW, int sideW, int availH, Theme.SquadTheme th, JurassicPayConfig cfg) {
        g.drawString(font, "SETTINGS", x, y, th.accent, false);
        int ry = y + 16;
        ry = toggleRow(g, x, ry, mainW, "Sound Effects", cfg.soundEffects, th, () -> { cfg.soundEffects = !cfg.soundEffects; cfg.save(); });
        ry = toggleRow(g, x, ry, mainW, "Chat Colors", cfg.chatColors, th, () -> { cfg.chatColors = !cfg.chatColors; cfg.save(); });
        ry = toggleRow(g, x, ry, mainW, "Track Sells & Buys", cfg.trackSells, th, () -> {
            boolean nv = !cfg.trackSells;
            cfg.trackSells = nv;
            cfg.trackBuys = nv;
            cfg.save();
        });
        ry = toggleRow(g, x, ry, mainW, "Save Data on Exit", cfg.saveDataOnExit, th, () -> { cfg.saveDataOnExit = !cfg.saveDataOnExit; cfg.save(); });

        // HUD SIZE stepper: [ - ] [ 100% ] [ + ]
        ry += 5;
        g.drawString(font, "HUD SIZE", x, ry + 5, th.muted, false);
        int sx = x + 94;
        drawBtn(g, sx, ry, 22, 16, "-", th.panel, Theme.CREAM_TEXT, th.border, () -> {
            cfg.hudScalePercent = Math.max(50, cfg.hudScalePercent - 10);
            cfg.save();
        });
        g.fill(sx + 26, ry, sx + 74, ry + 16, th.sparkBg);
        drawBorder(g, sx + 26, ry, 48, 16, th.accent);
        { String s = cfg.hudScalePercent + "%"; g.drawString(font, s, sx + 50 - font.width(s) / 2, ry + 5, Theme.CREAM_TEXT, false); }
        drawBtn(g, sx + 78, ry, 22, 16, "+", th.panel, Theme.CREAM_TEXT, th.border, () -> {
            cfg.hudScalePercent = Math.min(150, cfg.hudScalePercent + 10);
            cfg.save();
        });

        // POPUP OPACITY stepper right below HUD SIZE: [ - ] [ 90% ] [ + ]
        ry += 21;
        g.drawString(font, "POPUP OPACITY", x, ry + 5, th.muted, false);
        drawBtn(g, sx, ry, 22, 16, "-", th.panel, Theme.CREAM_TEXT, th.border, () -> {
            cfg.popupOpacityPercent = Math.max(30, cfg.popupOpacityPercent - 10);
            cfg.save();
        });
        g.fill(sx + 26, ry, sx + 74, ry + 16, th.sparkBg);
        drawBorder(g, sx + 26, ry, 48, 16, th.accent);
        { String s = cfg.popupOpacityPercent + "%"; g.drawString(font, s, sx + 50 - font.width(s) / 2, ry + 5, Theme.CREAM_TEXT, false); }
        drawBtn(g, sx + 78, ry, 22, 16, "+", th.panel, Theme.CREAM_TEXT, th.border, () -> {
            cfg.popupOpacityPercent = Math.min(100, cfg.popupOpacityPercent + 10);
            cfg.save();
        });

        // Right-side MOD INFO panel
        int rx = x + mainW + 10;
        g.fill(rx, y, rx + sideW, y + availH, th.panel);
        drawBorder(g, rx, y, sideW, availH, th.border);
        g.drawCenteredString(font, "MOD INFO", rx + sideW / 2, y + 8, th.accent);
        g.drawString(font, "Indo'sPark", rx + 8, y + 26, Theme.CREAM_TEXT, false);
        g.drawString(font, "Version 1.0.0", rx + 8, y + 38, th.muted, false);
        g.drawString(font, "MC 1.21.11", rx + 8, y + 50, th.muted, false);
        g.drawString(font, "By indominrex", rx + 8, y + 62, th.accentSoft, false);
        g.drawString(font, "Theme: " + th.label, rx + 8, y + 74, th.accent, false);

        drawBtn(g, rx + 8, y + availH - 48, sideW - 16, 18, "Open Config", th.bg, Theme.CREAM_TEXT, th.border,
                () -> Util.getPlatform().openPath(FabricLoader.getInstance().getConfigDir()));
        drawBtn(g, rx + 8, y + availH - 26, sideW - 16, 18, "Reset Defaults", th.bg, Theme.INGEN_RED, Theme.INGEN_RED, () -> {
            cfg.resetDefaults();
            Notices.push("Settings reset to defaults", Theme.AMBER_GOLD);
        });
    }

    private void renderStreamChatTab(GuiGraphics g, int x, int y, int totalW, int availH, Theme.SquadTheme th) {
        StreamChatClient sc = StreamChatClient.get();
        GiveawayManager gm = GiveawayManager.get();
        gm.isTimerExpired();

        int gap = 8;
        int rightW = Math.min(196, Math.max(166, (totalW * 38) / 100));
        int leftW = totalW - rightW - gap;

        // === LEFT: STREAM CHAT ===
        g.drawString(font, "STREAM CHAT", x, y, th.accent, false);
        int cy = y + 11;

        // Connection bar
        g.fill(x, cy, x + leftW, cy + 20, th.panel);
        drawBorder(g, x, cy, leftW, 20, th.border);
        boolean isTw = "Twitch".equalsIgnoreCase(sc.platform);
        drawBtn(g, x + 3, cy + 2, 40, 16, "Twitch", isTw ? 0xFF5C2D91 : th.sparkBg, isTw ? 0xFFFFFFFF : th.muted, isTw ? 0xFFA855F7 : th.border,
                () -> sc.platform = "Twitch");
        drawBtn(g, x + 46, cy + 2, 46, 16, "YouTube", !isTw ? 0xFF991B1B : th.sparkBg, !isTw ? 0xFFFFFFFF : th.muted, !isTw ? Theme.INGEN_RED : th.border,
                () -> sc.platform = "YouTube");

        // Channel box (click Paste to load from clipboard)
        int pasteW = 36;
        int connW = 54;
        int chBoxX = x + 96;
        int chBoxW = Math.max(40, leftW - 96 - pasteW - connW - 12);
        if (channelBox != null) {
            channelBox.setX(chBoxX);
            channelBox.setY(cy + 2);
            channelBox.setWidth(chBoxW);
        }

        drawBtn(g, chBoxX + chBoxW + 3, cy + 2, pasteW, 16, "Paste", th.sparkBg, th.accentSoft, th.border, () -> {
            String clip = minecraft != null ? minecraft.keyboardHandler.getClipboard() : "";
            if (clip != null && !clip.isBlank()) {
                String clean = clip.trim().toLowerCase().replaceAll("^[@#]", "").split("\\s+")[0];
                sc.channel = clean;
                if (channelBox != null) channelBox.setValue(clean);
            }
        });
        drawBtn(g, x + leftW - connW - 3, cy + 2, connW, 16, sc.connected ? "Leave" : "Connect",
                sc.connected ? 0xFF450A0A : Theme.mix(th.panel, Theme.JUNGLE_GREEN, 0.25f),
                sc.connected ? Theme.INGEN_RED : Theme.JUNGLE_GREEN,
                sc.connected ? Theme.INGEN_RED : Theme.JUNGLE_GREEN, () -> {
                    if (sc.connected) sc.disconnect();
                    else sc.connect(sc.channel);
                });

        // Live Chat Mirror
        int feedY = cy + 24;
        int feedH = Math.max(70, availH - 72);
        g.fill(x, feedY, x + leftW, feedY + feedH, th.sparkBg);
        drawBorder(g, x, feedY, leftW, feedH, th.border);
        g.drawString(font, sc.statusText, x + 6, feedY + 4, sc.connected ? Theme.JUNGLE_GREEN : th.accent, false);
        drawBtn(g, x + leftW - 58, feedY + 2, 54, 12, "Test !join", th.panel, Theme.AMBER_GOLD, Theme.AMBER_GOLD, sc::addTestJoin);
        g.fill(x + 4, feedY + 16, x + leftW - 4, feedY + 17, th.border);

        int maxRows = Math.max(1, (feedH - 22) / 13);
        int totalMsgs = sc.messages.size();
        int startIdx = Math.max(0, totalMsgs - maxRows);
        int my = feedY + 20;
        for (int i = startIdx; i < totalMsgs; i++) {
            final int delIdx = i;
            StreamChatClient.ChatMsg m = sc.messages.get(i);
            String line = m.user() + ": " + m.text();
            int maxChars = Math.max(16, (leftW - 32) / 5);
            if (line.length() > maxChars) line = line.substring(0, maxChars - 2) + "..";
            g.drawString(font, line, x + 6, my, m.badgeColor() == 0xFF38BDF8 ? th.accentSoft : Theme.CREAM_TEXT, false);
            drawBtn(g, x + leftW - 16, my - 1, 12, 11, "x", th.panel, Theme.INGEN_RED, th.border, () -> sc.removeMessage(delIdx));
            my += 13;
        }

        // Quick filter toggles along bottom of left column
        int togY = feedY + feedH + 6;
        int tw3 = (leftW - 8) / 3;
        drawBtn(g, x, togY, tw3, 16, "Badges: " + (sc.showBadges ? "ON" : "OFF"),
                sc.showBadges ? Theme.mix(th.panel, Theme.JUNGLE_GREEN, 0.22f) : th.panel,
                sc.showBadges ? Theme.JUNGLE_GREEN : th.muted, sc.showBadges ? Theme.JUNGLE_GREEN : th.border,
                () -> sc.showBadges = !sc.showBadges);
        drawBtn(g, x + tw3 + 4, togY, tw3, 16, "Hide !: " + (sc.hideCommands ? "ON" : "OFF"),
                sc.hideCommands ? Theme.mix(th.panel, th.accent, 0.22f) : th.panel,
                sc.hideCommands ? th.accentSoft : th.muted, sc.hideCommands ? th.accent : th.border,
                () -> sc.hideCommands = !sc.hideCommands);
        drawBtn(g, x + (tw3 + 4) * 2, togY, tw3, 16, "Drag HUD", th.panel, Theme.AMBER_GOLD, Theme.AMBER_GOLD,
                () -> minecraft.setScreen(new HudEditorScreen(this)));

        // === RIGHT: GIVEAWAY BOX ===
        int rx = x + leftW + gap;
        g.drawString(font, "GIVEAWAY", rx, y, Theme.AMBER_GOLD, false);
        int gy0 = cy;
        int gh = availH - 12;
        g.fill(rx, gy0, rx + rightW, gy0 + gh, th.panel);
        drawBorder(g, rx, gy0, rightW, gh, th.accent);
        g.fill(rx + 6, gy0, rx + rightW - 6, gy0 + 2, Theme.AMBER_GOLD);

        int pad = 6;
        int halfW = (rightW - pad * 3) / 2;
        int ry = gy0 + 6;

        // Row 1: Game: <mode> (opens 20-game GiveawayArcadeScreen!) | Join: IGN
        String gLabel = gm.selectedGame.title;
        if (gLabel.length() > 11) gLabel = gLabel.substring(0, 10) + ".";
        drawBtn(g, rx + pad, ry, halfW, 18, "Game: " + gLabel, Theme.mix(th.sparkBg, th.accent, 0.22f), th.accentSoft, th.accent,
                () -> minecraft.setScreen(new GiveawayArcadeScreen(this)));
        drawBtn(g, rx + pad * 2 + halfW, ry, halfW, 18, "Setup & Chars", Theme.mix(th.sparkBg, Theme.AMBER_GOLD, 0.22f), Theme.AMBER_GOLD, Theme.AMBER_GOLD,
                () -> minecraft.setScreen(new GiveawayConfigScreen(this)));
        ry += 22;

        // Row 2: Join word | Prize (with Paste support)
        g.fill(rx + pad, ry, rx + pad + halfW, ry + 16, th.sparkBg);
        drawBorder(g, rx + pad, ry, halfW, 16, th.border);
        g.drawString(font, gm.joinWord + (gm.joinByIgn ? " <ign>" : ""), rx + pad + 4, ry + 4, Theme.CREAM_TEXT, false);

        if (prizeBox != null) {
            prizeBox.setX(rx + pad * 2 + halfW);
            prizeBox.setY(ry);
            prizeBox.setWidth(halfW);
        }
        ry += 20;

        // Row 3: Start game | Play / Spin!
        drawBtn(g, rx + pad, ry, halfW, 18, gm.acceptingEntries ? "Stop Entry" : "Start game",
                Theme.mix(th.sparkBg, gm.acceptingEntries ? Theme.INGEN_RED : Theme.JUNGLE_GREEN, 0.24f),
                gm.acceptingEntries ? Theme.INGEN_RED : Theme.JUNGLE_GREEN,
                gm.acceptingEntries ? Theme.INGEN_RED : Theme.JUNGLE_GREEN, () -> {
                    if (gm.acceptingEntries) gm.stopGame();
                    else gm.startGame();
                });
        drawBtn(g, rx + pad * 2 + halfW, ry, halfW, 18, "Play Game",
                Theme.mix(th.sparkBg, Theme.AMBER_GOLD, 0.28f), Theme.AMBER_GOLD, Theme.AMBER_GOLD,
                () -> minecraft.setScreen(new GiveawayGameScreen(this, gm.selectedGame)));
        ry += 22;

        // Row 4: Reroll | Winners: N | Timer: Nm | Clear
        int qW = (rightW - pad * 5) / 4;
        drawBtn(g, rx + pad, ry, qW, 15, "Reroll", th.sparkBg, th.muted, th.border, () -> {
            String w = gm.pickRandomWinner();
            if (!w.isEmpty()) Notices.push("Winner: " + w, Theme.AMBER_GOLD);
        });
        drawBtn(g, rx + pad * 2 + qW, ry, qW, 15, "Win:" + gm.winnersCount, th.sparkBg, Theme.CREAM_TEXT, th.border,
                () -> gm.winnersCount = (gm.winnersCount % 5) + 1);
        drawBtn(g, rx + pad * 3 + qW * 2, ry, qW, 15, gm.getRemainingTimerText(), th.sparkBg, th.accentSoft, th.border,
                () -> gm.timerMinutes = (gm.timerMinutes >= 10) ? 0 : gm.timerMinutes + 1);
        drawBtn(g, rx + pad * 4 + qW * 3, ry, qW, 15, "Clear", th.sparkBg, Theme.INGEN_RED, th.border, gm::clearEntrants);
        ry += 20;

        // Entrants strip with live Minecraft skin heads!
        int entH = Math.max(30, (gy0 + gh - 16) - ry);
        g.fill(rx + pad, ry, rx + rightW - pad, ry + entH, th.sparkBg);
        drawBorder(g, rx + pad, ry, rightW - pad * 2, entH, th.border);
        g.drawString(font, "ENTRANTS (" + gm.entrants.size() + ")", rx + pad + 5, ry + 3, th.accent, false);
        int ex = rx + pad + 6;
        int ey = ry + 15;
        int shown = 0;
        for (String ign : gm.entrants) {
            if (ey + 18 > ry + entH - 2) break;
            gm.drawSkinHead(g, ign, ex, ey, 2);
            ex += 22;
            shown++;
            if (ex + 22 > rx + rightW - pad - 4) {
                ex = rx + pad + 6;
                ey += 20;
            }
            if (shown >= 24) break;
        }

        // Bottom status line
        String st = gm.acceptingEntries ? ("OPEN: " + gm.joinWord + " (" + gm.entrants.size() + ")")
                : (!gm.lastWinner.isEmpty() ? ("Last win: " + gm.lastWinner) : "No game running");
        g.drawString(font, st, rx + pad, gy0 + gh - 12, gm.acceptingEntries ? Theme.JUNGLE_GREEN : Theme.AMBER_GOLD, false);
    }

    private void renderHotkeysTab(GuiGraphics g, int x, int y, int w, int availH, Theme.SquadTheme th) {
        g.drawString(font, "HOTKEYS", x, y + 2, th.accent, false);
        drawBtn(g, x + w - 82, y - 2, 82, 15, "Reset Defaults", th.panel, Theme.CREAM_TEXT, th.border, () -> {
            rebindingKey = null;
            JurassicPayClient.resetDefaultKeys(minecraft);
            Notices.push("Hotkeys reset to defaults", Theme.AMBER_GOLD);
        });

        String[] labels = {
            "Open Jurassic Reborn Dashboard",
            "Open HUD Drag Editor",
            "Start / Pause Profit Tracking",
            "Reset Today's Profit",
            "Hunt Streak +1",
            "Reset Hunt Streak",
        };
        KeyMapping[] keys = {
            JurassicPayClient.openSettingsKey,
            JurassicPayClient.editHudKey,
            JurassicPayClient.toggleProfitKey,
            JurassicPayClient.resetProfitKey,
            JurassicPayClient.winStreakKey,
            JurassicPayClient.loseStreakKey,
        };

        int ry = y + 18;
        int rowH = 19;
        for (int i = 0; i < labels.length; i++) {
            KeyMapping km = keys[i];
            boolean listening = (km != null && km == rebindingKey);

            g.fill(x, ry, x + w, ry + rowH, th.panel);
            drawBorder(g, x, ry, w, rowH, listening ? Theme.AMBER_GOLD : th.border);
            g.fill(x, ry, x + 2, ry + rowH, listening ? Theme.AMBER_GOLD : th.accent);
            g.drawString(font, labels[i], x + 8, ry + 6, Theme.CREAM_TEXT, false);

            // Keybind button + small unbind X button
            int unbindW = 16;
            int btnW = 78;
            int ux = x + w - unbindW - 4;
            int bx = ux - btnW - 4;
            String keyTxt = listening ? "> Press key <" : (km != null ? km.getTranslatedKeyMessage().getString() : "None");
            int kBg = listening ? Theme.mix(th.bg, Theme.AMBER_GOLD, 0.28f) : th.sparkBg;
            int kFg = listening ? Theme.AMBER_GOLD : th.accentSoft;
            int kBd = listening ? Theme.AMBER_GOLD : th.accent;

            drawBtn(g, bx, ry + 2, btnW, rowH - 4, keyTxt, kBg, kFg, kBd, () -> {
                if (km != null) {
                    rebindingKey = (rebindingKey == km) ? null : km;
                }
            });
            drawBtn(g, ux, ry + 2, unbindW, rowH - 4, "x", th.bg, Theme.INGEN_RED, th.border, () -> {
                if (km != null) {
                    rebindingKey = null;
                    km.setKey(InputConstants.UNKNOWN);
                    KeyMapping.resetMapping();
                    if (minecraft != null && minecraft.options != null) minecraft.options.save();
                    Notices.push("Keybind cleared", Theme.AMBER_GOLD);
                }
            });
            ry += rowH + 4;
        }
        String hint = rebindingKey != null
                ? "Press any key to bind  •  ESC cancels  •  Backspace clears"
                : "Click a key button to rebind  •  Syncs with Minecraft Controls";
        g.drawString(font, hint, x, ry + 5, rebindingKey != null ? Theme.AMBER_GOLD : th.muted, false);
    }

    private int toggleRow(GuiGraphics g, int x, int y, int w, String label, boolean state, Theme.SquadTheme th, Runnable onToggle) {
        g.fill(x, y, x + w, y + 17, th.panel);
        drawBorder(g, x, y, w, 17, th.border);
        g.drawString(font, label, x + 8, y + 5, Theme.CREAM_TEXT, false);
        int bw = 38;
        drawBtn(g, x + w - bw - 3, y + 2, bw, 13, state ? "ON" : "OFF", state ? Theme.JUNGLE_GREEN : th.bg, state ? 0xFF0A1016 : Theme.INGEN_RED, state ? Theme.JUNGLE_GREEN : th.border, onToggle);
        return y + 20;
    }

    private int miniToggle(GuiGraphics g, int x, int y, int w, String label, boolean state, Theme.SquadTheme th, Runnable onToggle) {
        drawBtn(g, x, y, w, 16, label + ": " + (state ? "ON" : "OFF"), state ? Theme.mix(th.bg, th.accent, 0.25f) : th.bg, state ? th.accentSoft : th.muted, state ? th.accent : th.border, onToggle);
        return y + 19;
    }

    private void chipRow(GuiGraphics g, int x, int y, String[] opts, String active, Theme.SquadTheme th, java.util.function.Consumer<String> onSelect) {
        int cx = x;
        for (String opt : opts) {
            int cw = Math.max(36, font.width(opt) + 12);
            boolean sel = opt.equalsIgnoreCase(active);
            drawBtn(g, cx, y, cw, 16, opt, sel ? th.accent : th.panel, sel ? 0xFF0A1016 : Theme.CREAM_TEXT, sel ? th.accent : th.border, () -> onSelect.accept(opt));
            cx += cw + 4;
        }
    }

    private void drawBtn(GuiGraphics g, int x, int y, int w, int h, String text, int bg, int fg, int border, Runnable action) {
        // Rounded pill shape (smooth stair-stepped corners matching mockups)
        int r = Math.min(5, Math.min(w, h) / 2 - 1);
        drawRoundedPill(g, x, y, w, h, r, bg, border);
        // Disable Minecraft's muddy drop shadow on buttons so text stays razor-sharp!
        int tx = x + (w - font.width(text)) / 2;
        int ty = y + (h - 7) / 2;
        g.drawString(font, text, tx, ty, fg, false);
        hitboxes.add(new HitRect(x, y, w, h, action));
    }

    private void drawRoundedPill(GuiGraphics g, int x, int y, int w, int h, int r, int bg, int border) {
        // Outer border layer
        for (int row = 0; row < h; row++) {
            int inset = cornerInset(row, h, r);
            g.fill(x + inset, y + row, x + w - inset, y + row + 1, border);
        }
        // Inner fill layer (1px inside border)
        for (int row = 1; row < h - 1; row++) {
            int inset = cornerInset(row, h, r) + 1;
            int prev = cornerInset(row - 1, h, r);
            int next = cornerInset(row + 1, h, r);
            int innerInset = Math.max(inset, Math.max(prev + 1, next + 1));
            if (x + w - innerInset > x + innerInset) {
                g.fill(x + innerInset, y + row, x + w - innerInset, y + row + 1, bg);
            }
        }
    }

    private static int cornerInset(int row, int h, int r) {
        if (r <= 0) return 0;
        int dy = -1;
        if (row < r) dy = r - row;
        else if (row >= h - r) dy = row - (h - r - 1);
        if (dy <= 0) return 0;
        return r - (int) Math.floor(Math.sqrt(Math.max(0, r * r - dy * dy)));
    }

    private void drawStat(GuiGraphics g, int x, int y, String label, String value, int col, Theme.SquadTheme th) {
        g.drawString(font, label, x, y, th.muted, false);
        g.drawString(font, value, x, y + 9, col, false);
    }

    private void drawBorder(GuiGraphics g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y, x + 1, y + h, col);
        g.fill(x + w - 1, y, x + w, y + h, col);
    }
private void drawLine(GuiGraphics g, int x0, int y0, int x1, int y1, int col) {
        int steps = Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int i = 0; i <= steps; i++) {
            int px = x0 + Math.round((x1 - x0) * (i / (float) steps));
            int py = y0 + Math.round((y1 - y0) * (i / (float) steps));
            g.fill(px, py, px + 2, py + 2, col);
        }
    }
    private void drawChartSegment(GuiGraphics g, int x0, int y0, int x1, int y1, int col, int fillCol, int bottomY) {
        int steps = Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int i = 0; i <= steps; i++) {
            int px = x0 + Math.round((x1 - x0) * (i / (float) steps));
            int py = y0 + Math.round((y1 - y0) * (i / (float) steps));
            if (py < bottomY) g.fill(px, py, px + 1, bottomY, fillCol);
            g.fill(px, py, px + 2, py + 2, col);
        }
    }

    private void drawDinoTracker(GuiGraphics g, int x, int y, boolean up) {
        if (up) {
            // Detailed pixel-art T-Rex (when >= $0)
            int green = Theme.JUNGLE_GREEN, dark = 0xFF15803D, belly = 0xFFBBF7D0, teeth = 0xFFFFFFFF;
            g.fill(x - 6, y + 6, x - 1, y + 8, dark);    // tail
            g.fill(x - 2, y + 5, x + 2, y + 9, green);
            g.fill(x + 1, y + 4, x + 7, y + 9, green);   // torso
            g.fill(x + 2, y + 8, x + 6, y + 10, belly);  // belly
            g.fill(x + 2, y + 3, x + 6, y + 4, dark);    // back ridge
            g.fill(x + 7, y + 6, x + 10, y + 7, Theme.AMBER_GOLD); // tiny arm
            g.fill(x + 5, y, x + 13, y + 4, green);      // big head
            g.fill(x + 6, y, x + 12, y + 1, dark);       // brow
            g.fill(x + 9, y + 1, x + 10, y + 2, 0xFF0A1016); // eye
            g.fill(x + 6, y + 4, x + 12, y + 5, dark);   // lower jaw
            g.fill(x + 9, y + 3, x + 10, y + 4, teeth);  // teeth
            g.fill(x + 11, y + 3, x + 12, y + 4, teeth);
            g.fill(x + 1, y + 9, x + 3, y + 12, dark);   // legs
            g.fill(x + 5, y + 9, x + 7, y + 12, dark);
        } else {
            // Detailed pixel-art Triceratops (when < $0)
            int red = Theme.INGEN_RED, dark = Theme.INGEN_RED_DARK, horn = Theme.CREAM_TEXT, belly = 0xFFFECACA;
            g.fill(x - 7, y + 6, x - 3, y + 8, dark);    // tail
            g.fill(x - 4, y + 4, x + 4, y + 9, red);     // body
            g.fill(x - 3, y + 8, x + 3, y + 10, belly);  // belly
            g.fill(x + 3, y, x + 7, y + 7, dark);        // armored frill
            g.fill(x + 4, y - 1, x + 6, y + 1, Theme.AMBER_GOLD); // frill rim
            g.fill(x + 6, y + 3, x + 12, y + 8, red);    // head
            g.fill(x + 8, y + 4, x + 9, y + 5, 0xFF0A1016); // eye
            g.fill(x + 6, y + 1, x + 10, y + 2, horn);   // upper horns
            g.fill(x + 9, y + 2, x + 13, y + 3, horn);
            g.fill(x + 12, y + 5, x + 14, y + 6, horn);  // nose horn
            g.fill(x - 3, y + 9, x - 1, y + 12, dark);   // four sturdy legs
            g.fill(x + 2, y + 9, x + 4, y + 12, dark);
            g.fill(x + 7, y + 8, x + 9, y + 11, dark);
        }
    }
}
