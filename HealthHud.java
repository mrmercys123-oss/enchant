package com.example.gojo.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/** Один ряд сердец, еды и брони вместо 50 рядов. */
public final class HealthHud {
    public static boolean render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null || player.getMaxHealth() < 1000) return false;

        int left = context.getScaledWindowWidth() / 2 - 91;
        int right = context.getScaledWindowWidth() / 2 + 91;
        int y = context.getScaledWindowHeight() - 39;

        // 10 сердец, каждое = 10% здоровья
        int halves = MathHelper.ceil(player.getHealth() / player.getMaxHealth() * 20);
        for (int i = 0; i < 10; i++) {
            int x = left + i * 8;
            icon(context, "heart/container", x, y);
            if (halves >= i * 2 + 2) icon(context, "heart/full", x, y);
            else if (halves == i * 2 + 1) icon(context, "heart/half", x, y);
        }
        context.drawTextWithShadow(client.textRenderer,
                MathHelper.ceil(player.getHealth() + player.getAbsorptionAmount()) + " / "
                        + MathHelper.ceil(player.getMaxHealth()),
                left, y - 10, 0xFFFF5555);

        int food = player.getHungerManager().getFoodLevel();
        for (int i = 0; i < 10; i++) {
            int x = right - i * 8 - 9;
            icon(context, "food_empty", x, y);
            if (food >= i * 2 + 2) icon(context, "food_full", x, y);
            else if (food == i * 2 + 1) icon(context, "food_half", x, y);
        }

        if (player.getArmor() > 0) {
            icon(context, "armor_full", left + 70, y - 11);
            context.drawTextWithShadow(client.textRenderer, String.valueOf(player.getArmor()),
                    left + 81, y - 10, 0xFFFFFFFF);
        }
        if (player.getAir() < player.getMaxAir()) {
            icon(context, "air", right - 9, y - 11);
            int percent = Math.max(0, player.getAir() * 100 / player.getMaxAir());
            context.drawTextWithShadow(client.textRenderer, percent + "%",
                    right - 36, y - 10, 0xFF9FD8FF);
        }
        return true;
    }

    private static void icon(DrawContext context, String name, int x, int y) {
        context.drawGuiTexture(RenderLayer::getGuiTextured,
                Identifier.ofVanilla("hud/" + name), x, y, 9, 9);
    }
}
