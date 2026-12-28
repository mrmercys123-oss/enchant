package com.example.gojo;

import com.example.gojo.net.ActionPayload;
import com.example.gojo.net.StatePayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;

public class GojoMod implements ModInitializer {
    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(ActionPayload.ID, ActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(StatePayload.ID, StatePayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ActionPayload.ID,
                (payload, context) -> Powers.handle(context.player(), payload.action()));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                Meteor.tick(player);
                Powers.tick(player);
            }
            Orbs.tick();
            Bosses.tick(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            Orbs.clear();
            Powers.clear();
            Meteor.clear();
            Bosses.clear();
        });

        // Infinity и защита Сукуны от боссов
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(Bosses::allowDamage);
        Bosses.register();

        // Силы сохраняются после смерти
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            for (String tag : oldPlayer.getCommandTags()) {
                if (tag.startsWith("gojo_")) newPlayer.addCommandTag(tag);
            }
        });

        // После смерти возвращаем 1000 HP и лечим полностью
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (Powers.anyHero(newPlayer)) {
                Powers.boostHealth(newPlayer);
                if (!alive) newPlayer.setHealth(newPlayer.getMaxHealth());
            }
        });

        // Предметы героев в конце вкладки «Инструменты» в креативе
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> {
            for (int hero = 0; hero < 3; hero++) entries.add(Meteor.heroItem(hero));
        });

        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getStackInHand(hand);
            boolean eye = isRelic(stack, Items.ENDER_EYE, "gojo_eye");
            boolean finger = isRelic(stack, Items.BONE, "sukuna_finger");
            boolean glove = isRelic(stack, Items.LEATHER, "saitama_glove");
            if (!eye && !finger && !glove) return ActionResult.PASS;
            if (player instanceof ServerPlayerEntity sp) {
                if (!sp.isCreative()) stack.decrement(1);
                Powers.choose(sp, eye ? 0 : finger ? 1 : 2);
                sp.sendMessage(Text.literal(eye ? "§bТы получил силу Бесконечности!"
                        : finger ? "§cСила Сукуны пробудилась!"
                        : "§eТы получил силу Сайтамы!"), false);
            }
            return ActionResult.SUCCESS;
        });
    }

    private static boolean isRelic(ItemStack stack, Item item, String key) {
        if (!stack.isOf(item)) return false;
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data != null && data.copyNbt().getBoolean(key);
    }
}
