package com.minenash.customhud.test.mixin;

import com.minenash.customhud.test.MultiplayerProbe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class IntegratedServerProbeMixin {
    @Inject(method = "getSingleplayerServer", at = @At("HEAD"), cancellable = true)
    private void hideIntegratedServer(CallbackInfoReturnable<IntegratedServer> cir) {
        if (MultiplayerProbe.hideIntegratedServer && ((Minecraft) (Object) this).isSameThread())
            cir.setReturnValue(null);
    }
}
