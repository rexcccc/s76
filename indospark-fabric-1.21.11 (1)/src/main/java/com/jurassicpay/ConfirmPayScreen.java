package com.jurassicpay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.math.BigDecimal;

/**
 * Clean, themed High-Voltage /pay confirmation modal matching the Raptor Squad dashboard.
 * Uses custom dark buttons (zero vanilla grey widgets), bolted rivets, hazard header bar,
 * amount hero box, command preview chip, and an optional 1.5s confirm safety cooldown.
 */
public class ConfirmPayScreen extends Screen {
    private static final long COOLDOWN_MS = 1500L;

    private final Screen parent;
    private final String recipient;
    private final BigDecimal amount;
    private final String rawCommand;
    private final long openedMs;

    private int mx0, my0, mw, mh;
    private int abortX, abortY, abortW, abortH;
    private int okX, okY, okW, okH;
    private int closeX, closeY;

    public ConfirmPayScreen(Screen parent, String recipient, BigDecimal amount, String rawCommand) {
        super(Component.literal("High-Voltage Transfer"));
        this.parent = parent;
        this.recipient = recipient;
        this.amount = amount;
        this.rawCommand = rawCommand.startsWith("/") ? rawCommand.substring(1) : rawCommand;
        this.openedMs = System.currentTimeMillis();
    }

    private boolean isCooldownActive() {
        return JurassicPayConfig.get().confirmCooldown && (System.currentTimeMillis() - openedMs) < COOLDOWN_MS;
    }

    private float cooldownProgress() {
        if (!JurassicPayConfig.get().confirmCooldown) return 1f;
        return Math.max(0f, Math.min(1f, (System.currentTimeMillis() - openedMs) / (float) COOLDOWN_MS));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();

        if (hit(mx, my, closeX, closeY, 16, 16) || hit(mx, my, abortX, abortY, abortW, abortH)) {
            Minecraft.getInstance().setScreen(parent);
            return true;
        }
        if (hit(mx, my, okX, okY, okW, okH)) {
            if (!isCooldownActive()) {
                Minecraft mc = Minecraft.getInstance();
                JurassicPayClient.allowNextPay = true;
                if (mc.getConnection() != null) {
                    mc.getConnection().sendCommand(rawCommand);
                }
                mc.setScreen(parent);
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Theme.SquadTheme th = Theme.active();
        JurassicPayConfig cfg = JurassicPayConfig.get();

        // Dim live world
        g.fill(0, 0, width, height, 0x99000000);

        mw = 264;
        mh = 148;
        mx0 = (width - mw) / 2;
        my0 = (height - mh) / 2;

        // Drop shadow & main translucent paddock card
        g.fill(mx0 + 4, my0 + 4, mx0 + mw + 4, my0 + mh + 4, 0x99000000);
        g.fill(mx0, my0, mx0 + mw, my0 + mh, Theme.withAlpha(th.bg, Math.max(0.85f, cfg.getPopupOpacity())));
        drawBorder(g, mx0, my0, mw, mh, Theme.INGEN_RED);

        // Header bar with electric-fence caution ticks
        g.fill(mx0 + 1, my0 + 1, mx0 + mw - 1, my0 + 24, Theme.mix(th.bg, th.panel, 0.75f));
        g.fill(mx0 + 1, my0 + 24, mx0 + mw - 1, my0 + 25, Theme.INGEN_RED);
        for (int sx = mx0 + 2; sx < mx0 + mw - 8; sx += 18) {
            g.fill(sx, my0 + 1, sx + 8, my0 + 3, Theme.AMBER_GOLD);
        }

        // Amber warning icon badge
        g.fill(mx0 + 8, my0 + 6, mx0 + 20, my0 + 19, Theme.mix(th.bg, Theme.INGEN_RED, 0.35f));
        g.fill(mx0 + 13, my0 + 8, mx0 + 15, my0 + 14, Theme.AMBER_GOLD);
        g.fill(mx0 + 13, my0 + 16, mx0 + 15, my0 + 18, Theme.AMBER_GOLD);

        g.drawString(font, "HIGH-VOLTAGE /PAY", mx0 + 25, my0 + 9, Theme.AMBER_GOLD, false);

        // Top-right X close button
        closeX = mx0 + mw - 20;
        closeY = my0 + 4;
        boolean closeHov = hit(mouseX, mouseY, closeX, closeY, 16, 16);
        g.fill(closeX, closeY, closeX + 16, closeY + 16, closeHov ? Theme.INGEN_RED : th.panel);
        drawBorder(g, closeX, closeY, 16, 16, closeHov ? Theme.INGEN_RED : th.border);
        g.drawString(font, "X", closeX + 8 - font.width("X") / 2, closeY + 4, closeHov ? 0xFFFFFFFF : Theme.CREAM_TEXT, false);

        // Bolted corner rivets
        int rivet = Theme.mix(th.bg, Theme.INGEN_RED, 0.65f);
        g.fill(mx0 + 5, my0 + mh - 7, mx0 + 7, my0 + mh - 5, rivet);
        g.fill(mx0 + mw - 7, my0 + mh - 7, mx0 + mw - 5, my0 + mh - 5, rivet);

        // Amount hero card
        int hx = mx0 + 14, hy = my0 + 34, hw = mw - 28, hh = 52;
        g.fill(hx, hy, hx + hw, hy + hh, th.sparkBg);
        drawBorder(g, hx, hy, hw, hh, th.border);
        g.fill(hx, hy, hx + 3, hy + hh, Theme.AMBER_GOLD);

        g.drawCenteredString(font, "SENDING TO " + recipient.toUpperCase(), width / 2, hy + 8, th.muted);
        // Scale amount cleanly with MC 1.21.11 Matrix3x2fStack
        String amtStr = Money.format(amount);
        g.pose().pushMatrix();
        float sc = 1.6f;
        g.pose().translate(width / 2f - (font.width(amtStr) * sc) / 2f, hy + 21);
        g.pose().scale(sc, sc);
        g.drawString(font, amtStr, 0, 0, Theme.CREAM_TEXT, true);
        g.pose().popMatrix();

        // Command preview chip
        int cy = hy + hh + 7;
        String cmdStr = "/" + rawCommand;
        int cw = Math.min(hw, font.width(cmdStr) + 18);
        int cx = (width - cw) / 2;
        g.fill(cx, cy, cx + cw, cy + 16, th.panel);
        drawBorder(g, cx, cy, cw, 16, th.border);
        g.drawCenteredString(font, cmdStr, width / 2, cy + 4, th.accentSoft);

        // Custom dark action buttons (Abort left, Confirm right)
        abortW = (hw - 10) / 2;
        abortH = 22;
        abortX = hx;
        abortY = my0 + mh - abortH - 12;

        okW = abortW;
        okH = abortH;
        okX = hx + abortW + 10;
        okY = abortY;

        boolean abortHov = hit(mouseX, mouseY, abortX, abortY, abortW, abortH);
        g.fill(abortX, abortY, abortX + abortW, abortY + abortH, abortHov ? Theme.mix(th.panel, Theme.INGEN_RED, 0.28f) : th.panel);
        drawBorder(g, abortX, abortY, abortW, abortH, abortHov ? Theme.INGEN_RED : th.border);
        g.drawString(font, "Abort", abortX + (abortW - font.width("Abort")) / 2, abortY + 7, abortHov ? 0xFFFFFFFF : Theme.CREAM_TEXT, false);

        boolean cooling = isCooldownActive();
        boolean okHov = !cooling && hit(mouseX, mouseY, okX, okY, okW, okH);
        int okBg = cooling ? th.panel : (okHov ? Theme.mix(th.bg, Theme.JUNGLE_GREEN, 0.35f) : Theme.mix(th.bg, Theme.JUNGLE_GREEN, 0.20f));
        int okBd = cooling ? th.border : Theme.JUNGLE_GREEN;
        g.fill(okX, okY, okX + okW, okY + okH, okBg);
        if (cooling) {
            int pw = Math.round(cooldownProgress() * (okW - 2));
            g.fill(okX + 1, okY + okH - 3, okX + 1 + pw, okY + okH - 1, Theme.AMBER_GOLD);
            long left = Math.max(1, (COOLDOWN_MS - (System.currentTimeMillis() - openedMs) + 99) / 100);
            g.drawCenteredString(font, String.format("Wait %.1fs", left / 10.0), okX + okW / 2, okY + 7, Theme.AMBER_GOLD);
        } else {
            g.drawString(font, "Confirm /pay", okX + (okW - font.width("Confirm /pay")) / 2, okY + 7, Theme.JUNGLE_GREEN, false);
        }
        drawBorder(g, okX, okY, okW, okH, okBd);

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawBorder(GuiGraphics g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y, x + 1, y + h, col);
        g.fill(x + w - 1, y, x + w, y + h, col);
    }

    private boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
