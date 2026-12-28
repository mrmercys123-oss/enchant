package com.example.moreenchants.mixin;

import com.example.moreenchants.BreakHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerWorld.class)
public abstract class ServerWorldMixin {
	@Inject(method = "spawnEntity", at = @At("HEAD"), cancellable = true)
	private void moreenchants$magnetItems(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		ServerPlayerEntity player = BreakHandler.magnetPlayer();
		if (player == null || player.getServerWorld() != (Object) this || !(entity instanceof ItemEntity item)) return;

		ItemStack stack = item.getStack();
		if (player.getInventory().insertStack(stack)) {
			player.getServerWorld().playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 0.2F, 1.4F);
		}
		if (stack.isEmpty()) {
			cir.setReturnValue(true);
		} else {
			item.setStack(stack); // не влезло: остаток выпадает как обычно
		}
	}
}
