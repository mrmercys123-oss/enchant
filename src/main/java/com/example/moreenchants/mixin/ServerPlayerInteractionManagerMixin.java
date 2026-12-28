package com.example.moreenchants.mixin;

import com.example.moreenchants.BreakHandler;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.network.ServerPlayerInteractionManager;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ServerPlayerInteractionManager.class)
public abstract class ServerPlayerInteractionManagerMixin {
	@Shadow @Final protected ServerPlayerEntity player;

	@WrapMethod(method = "tryBreakBlock")
	private boolean moreenchants$tryBreakBlock(BlockPos pos, Operation<Boolean> original) {
		return BreakHandler.handle(this.player, pos, () -> original.call(pos));
	}
}
