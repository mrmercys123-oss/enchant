package com.example.moreenchants;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;

public class MoreEnchants implements ModInitializer {
	public static final String MOD_ID = "moreenchants";
	public static final RegistryKey<Enchantment> DRILL = key("drill");
	public static final RegistryKey<Enchantment> MAGNET = key("magnet");

	private static RegistryKey<Enchantment> key(String name) {
		return RegistryKey.of(RegistryKeys.ENCHANTMENT, Identifier.of(MOD_ID, name));
	}

	@Override
	public void onInitialize() {
		// Запоминаем грань, по которой игрок начал ломать блок
		AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
			if (player instanceof ServerPlayerEntity serverPlayer) {
				BreakHandler.rememberFace(serverPlayer, pos, direction);
			}
			return ActionResult.PASS;
		});
	}
}
