package com.example.gojo.mixin;

import com.example.gojo.Powers;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ProjectileEntity.class)
public class ProjectileEntityMixin {
    // Стрелы и другие снаряды не могут попасть в игрока с Infinity
    @Inject(method = "canHit(Lnet/minecraft/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void gojo$infinity(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (target instanceof ServerPlayerEntity player && Powers.infinity(player)) {
            cir.setReturnValue(false);
        }
    }
}
