package com.example.gojo.mixin;

import com.example.gojo.client.GojoClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    // Six Eyes: подсветка мобов, жителей и игроков сквозь стены (видна только тебе)
    @Inject(method = "hasOutline", at = @At("HEAD"), cancellable = true)
    private void gojo$sixEyes(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (GojoClient.sixEyesActive()
                && entity != MinecraftClient.getInstance().player
                && (entity instanceof MobEntity || entity instanceof PlayerEntity)) {
            cir.setReturnValue(true);
        }
    }
}
