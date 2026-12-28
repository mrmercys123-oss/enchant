package com.example.moreenchants.mixin;

import com.example.moreenchants.BreakHandler;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ExperienceOrbEntity.class)
public abstract class ExperienceOrbEntityMixin {
	@Inject(method = "spawn", at = @At("HEAD"), cancellable = true)
	private static void moreenchants$magnetXp(ServerWorld world, Vec3d pos, int amount, CallbackInfo ci) {
		ServerPlayerEntity player = BreakHandler.magnetPlayer();
		if (player == null || player.getServerWorld() != world) return;

		// Ванильный подбор сферы, чтобы работала Починка
		ExperienceOrbEntity orb = new ExperienceOrbEntity(world, player.getX(), player.getY(), player.getZ(), amount);
		player.experiencePickUpDelay = 0;
		orb.onPlayerCollision(player);
		ci.cancel();
	}
}
