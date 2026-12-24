package com.jurassicpay;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Drag-and-drop editor for repositioning Indo'sPark HUD cards (MC 1.21.11 MouseButtonEvent API).
 */
public class HudEditorScreen extends Screen {
    private final Screen parent;
    private int dragging = -1; // 0=profit, 1=streak, 2=tax, 3=giveaway
    private int dragOffX, dragOffY;

    public HudEditorScreen(Screen parent) {
        super(Component.literal("Indo'sPark HUD Editor"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> {
            JurassicPayConfig.get().save();
            minecraft.setScreen(parent);
        }).bounds(width / 2 - 40, height - 30, 80, 20).build());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double mx = event.x();
        double my = event.y();
        JurassicPayConfig cfg = JurassicPayConfig.get();
        float s = cfg.getHudScale();
        int pw = Math.round((cfg.compactProfitHud ? JurassicHud.COMPACT_W : JurassicHud.PROFIT_W) * s);
        int ph = Math.round((cfg.compactProfitHud ? JurassicHud.COMPACT_H : JurassicHud.PROFIT_H) * s);

        if (hit(mx, my, cfg.profitHudX, cfg.profitHudY, pw, ph)) {
            dragging = 0; dragOffX = (int) mx - cfg.profitHudX; dragOffY = (int) my - cfg.profitHudY; return true;
        }
        if (hit(mx, my, cfg.streakHudX, cfg.streakHudY, Math.round(JurassicHud.STREAK_W * s), Math.round(JurassicHud.STREAK_H * s))) {
            dragging = 1; dragOffX = (int) mx - cfg.streakHudX; dragOffY = (int) my - cfg.streakHudY; return true;
        }
        if (hit(mx, my, cfg.taxHudX, cfg.taxHudY, Math.round(JurassicHud.TAX_W * s), Math.round(JurassicHud.TAX_H * s))) {
            dragging = 2; dragOffX = (int) mx - cfg.taxHudX; dragOffY = (int) my - cfg.taxHudY; return true;
        }
        if (hit(mx, my, cfg.giveawayHudX, cfg.giveawayHudY, Math.round(JurassicHud.GIVEAWAY_W * s), Math.round(JurassicHud.GIVEAWAY_H * s))) {
            dragging = 3; dragOffX = (int) mx - cfg.giveawayHudX; dragOffY = (int) my - cfg.giveawayHudY; return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging == -1) return super.mouseDragged(event, dx, dy);
        JurassicPayConfig cfg = JurassicPayConfig.get();
        int nx = Math.max(0, Math.min(width - 40, (int) event.x() - dragOffX));
        int ny = Math.max(0, Math.min(height - 20, (int) event.y() - dragOffY));
        switch (dragging) {
            case 0 -> { cfg.profitHudX = nx; cfg.profitHudY = ny; }
            case 1 -> { cfg.streakHudX = nx; cfg.streakHudY = ny; }
            case 2 -> { cfg.taxHudX = nx; cfg.taxHudY = ny; }
            case 3 -> { cfg.giveawayHudX = nx; cfg.giveawayHudY = ny; }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = -1;
        return super.mouseReleased(event);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x66000000);
        Theme.SquadTheme th = Theme.active();
        g.drawCenteredString(font, "Drag any Indo'sPark card to move it  •  HUD Scale: " + JurassicPayConfig.get().hudScalePercent + "%", width / 2, 12, th.accent);
        JurassicPayConfig cfg = JurassicPayConfig.get();
        ProfitTracker pt = ProfitTracker.get();
        if (cfg.compactProfitHud) {
            JurassicHud.drawCompactProfitBar(g, minecraft, cfg.profitHudX, cfg.profitHudY, pt, cfg.taxPercent, cfg.getHudScale());
        } else {
            JurassicHud.drawProfitCard(g, minecraft, cfg.profitHudX, cfg.profitHudY, pt, cfg.getHudScale());
        }
        JurassicHud.drawStreakCard(g, minecraft, cfg.streakHudX, cfg.streakHudY, pt, cfg.getHudScale());
        JurassicHud.drawTaxCard(g, minecraft, cfg.taxHudX, cfg.taxHudY, pt, cfg.taxPercent, cfg.getHudScale());
        JurassicHud.drawGiveawayCard(g, minecraft, cfg.giveawayHudX, cfg.giveawayHudY, cfg.getHudScale());
        super.render(g, mouseX, mouseY, partialTick);
    }

    private boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
