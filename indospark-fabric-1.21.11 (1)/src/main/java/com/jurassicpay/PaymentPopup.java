package com.jurassicpay;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Animated incoming-only Jurassic Park payout banner.
 * For 500M+ incoming payouts, triggers the full cinematic Meteor Shower:
 * widescreen letterbox bars, atmospheric sunset-to-inferno sky gradient,
 * hero blazing Chicxulub meteor + shockwave ring + impact flash + subtle screen shake,
 * fleeing Pterodactyls, prehistoric ridge, upgraded dinosaur silhouettes, and rising embers.
 */
public final class PaymentPopup {
    private static final long SHOW_MS = 4800L;
    private static final Random RNG = new Random();
    private static Alert activeAlert;
    private static final List<Particle> PARTICLES = new ArrayList<>();

    private record Alert(String headline, String subline, String amountText, int accent, long startMs, boolean meteorShower) {}
    private static class Particle {
        float x, y, vx, vy, life, maxLife;
        int color;
    }

    private PaymentPopup() {}

    public static void trigger(boolean incoming, String player, BigDecimal amount) {
        // Outgoing payments never trigger an animation
        if (!incoming || !JurassicPayConfig.get().popupEnabled) return;
        boolean meteor = amount.compareTo(BigDecimal.valueOf(500_000_000L)) >= 0;
        String headline = meteor ? "METEOR SHOWER PAYOUT!" : "APEX PAYOUT!";
        String subline = "From " + player + (meteor ? " • Extinction Event • Amber Vault" : " • Amber Vault");
        int accent = Theme.AMBER_GOLD;
        activeAlert = new Alert(headline, subline, Money.formatSigned(amount), accent, System.currentTimeMillis(), meteor);

        Minecraft mc = Minecraft.getInstance();
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        int count = meteor ? (int) (36 + JurassicPayConfig.get().animationIntensity * 44) : 28;
        PARTICLES.clear();
        for (int i = 0; i < count; i++) {
            Particle p = new Particle();
            p.x = meteor ? RNG.nextFloat() * sw : (sw / 2f + (RNG.nextFloat() - 0.5f) * 140f);
            p.y = meteor ? (sh * 0.55f + RNG.nextFloat() * sh * 0.4f) : (46 + (RNG.nextFloat() - 0.5f) * 18f);
            p.vx = (RNG.nextFloat() - 0.5f) * 1.4f;
            p.vy = -0.6f - RNG.nextFloat() * 1.8f;
            p.maxLife = 50f + RNG.nextFloat() * 45f;
            p.life = p.maxLife;
            p.color = switch (RNG.nextInt(3)) {
                case 0 -> 0xFFFFE599;
                case 1 -> 0xFFFB923C;
                default -> 0xFFF87171;
            };
            PARTICLES.add(p);
        }
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        if (activeAlert == null) return;
        long age = System.currentTimeMillis() - activeAlert.startMs();
        if (age > SHOW_MS) {
            activeAlert = null;
            PARTICLES.clear();
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        float t = age / (float) SHOW_MS;
        float alpha = t < 0.10f ? (t / 0.10f) : (t > 0.80f ? (1f - t) / 0.20f : 1f);
        alpha = Math.max(0f, Math.min(1f, alpha));
        float slide = t < 0.12f ? (1f - (t / 0.12f)) * -22f : 0f;

        // Subtle screen shake: peak roar for Apex Payout, peak impact for Meteor Shower
        float shakeX = 0f, shakeY = 0f;
        if (activeAlert.meteorShower() && t >= 0.30f && t <= 0.56f) {
            float decay = 1f - ((t - 0.30f) / 0.26f);
            shakeX = (float) Math.sin(age * 0.09) * 3.0f * decay;
            shakeY = (float) Math.cos(age * 0.13) * 2.0f * decay;
        } else if (!activeAlert.meteorShower() && t >= 0.10f && t <= 0.45f) {
            float decay = 1f - ((t - 0.10f) / 0.35f);
            shakeX = (float) Math.sin(age * 0.11) * 1.8f * decay;
            shakeY = (float) Math.cos(age * 0.15) * 1.2f * decay;
        }

        g.pose().pushMatrix();
        g.pose().translate(shakeX, shakeY);

        if (activeAlert.meteorShower()) {
            renderCinematicMeteorShower(g, sw, sh, age, t, alpha);
        }

        // Banner card
        int w = activeAlert.meteorShower() ? 248 : 210;
        int h = 52;
        int x = (sw - w) / 2;
        int y = Math.round((activeAlert.meteorShower() ? 34 : 20) + slide);

        if (!activeAlert.meteorShower()) {
            renderFlankingTRexRoar(g, x, y, w, h, age, t, alpha);
        }

        g.fill(x, y, x + w, y + h, Theme.withAlpha(0x120A0C, alpha * 0.90f));
        g.fill(x, y, x + w, y + 3, Theme.withAlpha(0xFFFB923C, alpha));
        g.fill(x, y + h - 3, x + w, y + h, Theme.withAlpha(0xFFEF4444, alpha));
        g.fill(x, y, x + 2, y + h, Theme.withAlpha(Theme.AMBER_GOLD, alpha * 0.85f));
        g.fill(x + w - 2, y, x + w, y + h, Theme.withAlpha(Theme.AMBER_GOLD, alpha * 0.85f));

        g.drawCenteredString(mc.font, activeAlert.headline(), sw / 2, y + 8, Theme.withAlpha(Theme.AMBER_GOLD, alpha));
        g.drawCenteredString(mc.font, activeAlert.amountText(), sw / 2, y + 21, Theme.withAlpha(0xFFFFF8DC, alpha));
        g.drawCenteredString(mc.font, activeAlert.subline(), sw / 2, y + 35, Theme.withAlpha(0xFFFDBA74, alpha));

        // Rising embers / sparkles
        Iterator<Particle> it = PARTICLES.iterator();
        while (it.hasNext()) {
            Particle p = it.next();
            p.x += p.vx;
            p.y += p.vy;
            p.life -= 1f;
            if (p.life <= 0) {
                it.remove();
            } else {
                float pa = (p.life / p.maxLife) * alpha;
                int px = Math.round(p.x);
                int py = Math.round(p.y);
                g.fill(px, py, px + 2, py + 2, Theme.withAlpha(p.color, pa));
            }
        }

        g.pose().popMatrix();
    }

    private static void renderCinematicMeteorShower(GuiGraphics g, int sw, int sh, long age, float t, float alpha) {
        // 1. Atmospheric sunset-to-inferno sky gradient (banded for crisp 60fps rendering)
        int bands = 14;
        for (int i = 0; i < bands; i++) {
            float k = i / (float) (bands - 1);
            int y0 = (i * sh) / bands;
            int y1 = ((i + 1) * sh) / bands;
            int col = k < 0.45f ? 0x1E0D1C : (k < 0.72f ? 0x6B1D1B : (k < 0.88f ? 0xB83C16 : 0xEB6B1F));
            g.fill(0, y0, sw, y1, Theme.withAlpha(col, alpha * (0.28f + k * 0.40f)));
        }

        // 2. Background meteor shower (depth layers)
        for (int i = 0; i < 9; i++) {
            float spd = 0.08f + (i % 3) * 0.04f;
            float mx = ((i * 157f + age * spd) % (sw + 140)) - 60f;
            float my = ((i * 61f + age * (spd * 0.68f)) % (sh * 0.70f));
            for (int s = 0; s < 12; s++) {
                float k = 1f - s / 12f;
                int tx = Math.round(mx - s * 4.5f);
                int ty = Math.round(my - s * 3.0f);
                int c = s < 2 ? 0xFFFFF5CC : (s < 5 ? 0xFFFBBF24 : 0xFFEA580C);
                int sz = s < 2 ? 3 : 2;
                g.fill(tx, ty, tx + sz, ty + sz, Theme.withAlpha(c, alpha * k * 0.85f));
            }
        }

        // 3. Hero blazing Chicxulub meteor streaking across sky
        float hx = sw * 0.14f + t * (sw * 0.72f);
        float hy = sh * 0.12f + t * (sh * 0.44f);
        for (int s = 0; s < 26; s++) {
            float k = 1f - s / 26f;
            int tx = Math.round(hx - s * 6.5f);
            int ty = Math.round(hy - s * 4.2f);
            int rad = Math.max(2, Math.round(10 * k));
            int c = s < 3 ? 0xFFFFFCE8 : (s < 8 ? 0xFFFCD34D : (s < 16 ? 0xFFF97316 : 0xFFB91C1C));
            g.fill(tx - rad, ty - rad, tx + rad, ty + rad, Theme.withAlpha(c, alpha * k * 0.88f));
        }
        // White-hot core
        g.fill(Math.round(hx) - 8, Math.round(hy) - 8, Math.round(hx) + 8, Math.round(hy) + 8, Theme.withAlpha(0xFFFB923C, alpha));
        g.fill(Math.round(hx) - 5, Math.round(hy) - 5, Math.round(hx) + 5, Math.round(hy) + 5, Theme.withAlpha(0xFFFFFCE8, alpha));

        // 4. Impact flash burst (t = 0.28..0.44)
        if (t >= 0.28f && t <= 0.44f) {
            float f = 1f - Math.abs(t - 0.34f) / 0.10f;
            if (f > 0f) g.fill(0, 0, sw, sh, Theme.withAlpha(0xFFFFE4A0, f * 0.24f * alpha));
        }

        // 5. Distant ridge + dark prehistoric ground + fleeing Pterodactyls
        int groundY = sh - 34;
        g.fill(0, groundY - 10, sw, sh, Theme.withAlpha(0x220A0E, alpha * 0.85f));
        int sil = Theme.withAlpha(0x0A0609, alpha * 0.96f);
        g.fill(0, groundY, sw, sh, sil);

        // Fleeing Pterodactyl silhouettes
        for (int i = 0; i < 3; i++) {
            int px = Math.round(((i * 210f + age * 0.055f) % (sw + 60)) - 30);
            int py = (int) Math.round(sh * 0.42f + i * 24 + Math.sin(age * 0.008 + i) * 5);
            int wing = Math.sin(age * 0.015 + i) > 0 ? -3 : 2;
            g.fill(px - 6, py + wing, px, py + 2, sil);
            g.fill(px, py, px + 8, py + 2, sil);
            g.fill(px + 2, py - wing, px + 9, py + 1, sil);
        }

        // Upgraded dinosaur silhouettes along horizon
        int gy = groundY;
        // Brachiosaurus (left)
        g.fill(26, gy - 12, 44, gy, sil);
        g.fill(40, gy - 32, 46, gy - 10, sil);
        g.fill(44, gy - 35, 56, gy - 30, sil);
        g.fill(16, gy - 8, 28, gy - 3, sil);
        // Roaring T-Rex (center-left)
        int rx = sw / 3;
        g.fill(rx, gy - 14, rx + 12, gy, sil);
        g.fill(rx + 6, gy - 24, rx + 20, gy - 13, sil);
        g.fill(rx - 14, gy - 9, rx + 2, gy - 4, sil);
        // Triceratops (right)
        int cx = (sw * 2) / 3;
        g.fill(cx, gy - 12, cx + 18, gy, sil);
        g.fill(cx + 16, gy - 20, cx + 22, gy - 6, sil);
        g.fill(cx + 20, gy - 14, cx + 30, gy - 6, sil);

        // 6. Cinematic widescreen letterbox bars (slide in smoothly)
        int barH = Math.round(22 * Math.min(1f, t / 0.14f) * Math.min(1f, (1f - t) / 0.16f));
        if (barH > 0) {
            g.fill(0, 0, sw, barH, 0xF5050406);
            g.fill(0, sh - barH, sw, sh, 0xF5050406);
            g.fill(0, barH, sw, barH + 1, Theme.withAlpha(Theme.AMBER_GOLD, alpha * 0.7f));
            g.fill(0, sh - barH - 1, sw, sh - barH, Theme.withAlpha(Theme.AMBER_GOLD, alpha * 0.7f));
        }
    }

    /**
     * Two roaring pixel-art T-Rex heads flanking the Apex Payout banner,
     * with pulsing sonic roar arcs and amber energy bursts toward the center.
     */
    private static void renderFlankingTRexRoar(GuiGraphics g, int bx, int by, int bw, int bh, long age, float t, float alpha) {
        int green = Theme.withAlpha(0x228B4C, alpha);
        int bright = Theme.withAlpha(0x4ADE80, alpha);
        int dark = Theme.withAlpha(0x14532D, alpha);
        int mouthIn = Theme.withAlpha(0x7F1D1D, alpha);
        int tongue = Theme.withAlpha(0xF87171, alpha);
        int teeth = Theme.withAlpha(0xFFFFFF, alpha);
        int eye = Theme.withAlpha(0xFBBF24, alpha);
        int pupil = Theme.withAlpha(0x0A0A0C, alpha);

        int jawPulse = (t > 0.08f && t < 0.72f) ? (int) Math.round(Math.abs(Math.sin(age * 0.018)) * 2.0) : 0;
        int slideIn = Math.round((1f - Math.min(1f, t / 0.14f)) * 26f);

        // Left T-Rex (facing right -> roaring inward)
        drawRoaringTRexHead(g, bx - 64 - slideIn, by + 2, 2, true, jawPulse, green, bright, dark, mouthIn, tongue, teeth, eye, pupil);
        // Right T-Rex (facing left -> roaring inward)
        drawRoaringTRexHead(g, bx + bw + 20 + slideIn, by + 2, 2, false, jawPulse, green, bright, dark, mouthIn, tongue, teeth, eye, pupil);

        // Pulsing sonic roar wave bars ((( )))
        float pulse = (age % 650L) / 650f;
        int cy = by + bh / 2;
        for (int i = 0; i < 3; i++) {
            float k = (pulse + i * 0.33f) % 1f;
            float wa = alpha * (1f - k) * 0.85f;
            int off = 4 + Math.round(k * 18f);
            int halfH = 6 + Math.round(k * 12f);
            int col = Theme.withAlpha(i == 0 ? 0xFFFDE68A : 0xFFFBBF24, wa);
            // Left side roar wave moving right toward banner
            int lx = bx - 22 + off;
            g.fill(lx, cy - halfH, lx + 2, cy + halfH, col);
            // Right side roar wave moving left toward banner
            int rx = bx + bw + 20 - off;
            g.fill(rx, cy - halfH, rx + 2, cy + halfH, col);
        }
    }

    private static void drawRoaringTRexHead(GuiGraphics g, int ox, int oy, int s, boolean faceRight, int jawOpen,
                                            int green, int bright, int dark, int mouthIn, int tongue, int teeth, int eye, int pupil) {
        // Thick neck
        trexPx(g, ox, oy, s, 0, 6, 7, 14, dark, faceRight);
        trexPx(g, ox, oy, s, 1, 5, 6, 13, green, faceRight);
        trexPx(g, ox, oy, s, 3, 8, 4, 9, bright, faceRight);
        // Upper skull / snout
        trexPx(g, ox, oy, s, 5, 1, 13, 6, green, faceRight);
        trexPx(g, ox, oy, s, 6, 0, 10, 2, dark, faceRight);
        trexPx(g, ox, oy, s, 14, 2, 6, 4, green, faceRight);
        trexPx(g, ox, oy, s, 18, 3, 2, 2, dark, faceRight);
        // Glowing amber eye
        trexPx(g, ox, oy, s, 10, 2, 3, 2, eye, faceRight);
        trexPx(g, ox, oy, s, 11, 2, 1, 2, pupil, faceRight);
        // Upper teeth
        for (int tx : new int[]{10, 12, 14, 16, 18}) {
            trexPx(g, ox, oy, s, tx, 6, 1, 2, teeth, faceRight);
        }
        // Wide-open roaring mouth & tongue
        trexPx(g, ox, oy, s, 6, 7, 11, 5 + jawOpen, mouthIn, faceRight);
        trexPx(g, ox, oy, s, 8, 10 + jawOpen, 6, 2, tongue, faceRight);
        // Lower jaw
        trexPx(g, ox, oy, s, 6, 12 + jawOpen, 13, 3, green, faceRight);
        trexPx(g, ox, oy, s, 7, 14 + jawOpen, 11, 2, dark, faceRight);
        // Lower teeth
        for (int tx : new int[]{10, 13, 16}) {
            trexPx(g, ox, oy, s, tx, 10 + jawOpen, 1, 2, teeth, faceRight);
        }
    }

    private static void trexPx(GuiGraphics g, int ox, int oy, int s, int gx, int gy, int gw, int gh, int col, boolean faceRight) {
        int rx = faceRight ? gx : (22 - gx - gw);
        g.fill(ox + rx * s, oy + gy * s, ox + (rx + gw) * s, oy + (gy + gh) * s, col);
    }
}
