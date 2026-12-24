package com.jurassicpay;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Re-styles DonutSMP payment chat messages in Jurassic Park amber/jungle/red theme
 * using high-contrast colors that stay clearly readable when Minecraft chat is open.
 */
public final class ChatFormat {
    private ChatFormat() {}

    public static Component formatPayment(PaymentParser.Payment p) {
        String amount = Money.format(p.amount());
        if (p.incoming()) {
            MutableComponent prefix = Component.literal("[").withStyle(ChatFormatting.YELLOW)
                    .append(Component.literal("PARK+").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                    .append(Component.literal("] ").withStyle(ChatFormatting.YELLOW));
            return prefix
                    .append(Component.literal(p.player()).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD))
                    .append(Component.literal(" paid you ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(amount).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
        } else {
            MutableComponent prefix = Component.literal("[").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("OUT-").withStyle(ChatFormatting.RED, ChatFormatting.BOLD))
                    .append(Component.literal("] ").withStyle(ChatFormatting.GRAY));
            return prefix
                    .append(Component.literal("You paid ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(p.player()).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD))
                    .append(Component.literal(" ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(amount).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
    }
}
