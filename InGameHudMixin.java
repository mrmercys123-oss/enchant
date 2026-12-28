package com.example.gojo.mixin;

import com.example.gojo.client.HealthHud;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public class InGameHudMixin {
    // При огромном здоровье заменяем стандартные сердца компактной панелью
    @Inject(method = "renderStatusBars", at = @At("HEAD"), cancellable = true)
    private void gojo$compactHealth(DrawContext context, CallbackInfo ci) {
        if (HealthHud.render(context)) ci.cancel();
    }
}
