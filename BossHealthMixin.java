package com.example.gojo.mixin;

import com.example.gojo.Bosses;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Игра не даёт больше 1024 HP, поэтому у босса 1000 HP и он получает 1/10 урона. */
@Mixin(LivingEntity.class)
public class BossHealthMixin {
    @Inject(method = "modifyAppliedDamage", at = @At("RETURN"), cancellable = true)
    private void gojo$bossHealth(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
        if (((LivingEntity) (Object) this).getCommandTags().contains(Bosses.TAG)) {
            cir.setReturnValue(cir.getReturnValueF() / 10.0f);
        }
    }
}
