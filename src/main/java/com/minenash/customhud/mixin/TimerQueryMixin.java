package com.minenash.customhud.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.TimerQuery;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.GpuQueryPool;
import net.minecraft.util.Util;
import org.lwjgl.opengl.GL33C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.OptionalLong;

// Minecraft measures GPU usage with GL_TIMESTAMP queries. Apple's OpenGL doesn't support them and always returns 0,
// so GPU usage, including F3's, stays at 0% on macOS with OpenGL. GL_TIME_ELAPSED queries work there.
@Mixin(TimerQuery.class)
public class TimerQueryMixin {

    @Unique private int customhud$elapsedQuery;
    @Unique private boolean customhud$measuresElapsed;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void createElapsedQuery(CallbackInfo ci) {
        if (Util.getPlatform() == Util.OS.OSX && "OpenGL".equals(RenderSystem.getDevice().getDeviceInfo().backendName()))
            customhud$elapsedQuery = GL33C.glGenQueries();
    }

    @WrapWithCondition(method = "beginProfile", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;writeTimestamp(Lcom/mojang/renderpearl/api/commands/GpuQueryPool;I)V"))
    private boolean beginElapsedQuery(CommandEncoder encoder, GpuQueryPool pool, int index) {
        customhud$measuresElapsed = customhud$elapsedQuery != 0 && GL33C.glGetQueryi(GL33C.GL_TIME_ELAPSED, GL33C.GL_CURRENT_QUERY) == 0;
        if (customhud$measuresElapsed)
            GL33C.glBeginQuery(GL33C.GL_TIME_ELAPSED, customhud$elapsedQuery);
        return !customhud$measuresElapsed;
    }

    @WrapWithCondition(method = "endProfile", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;writeTimestamp(Lcom/mojang/renderpearl/api/commands/GpuQueryPool;I)V"))
    private boolean endElapsedQuery(CommandEncoder encoder, GpuQueryPool pool, int index) {
        if (customhud$measuresElapsed)
            GL33C.glEndQuery(GL33C.GL_TIME_ELAPSED);
        return !customhud$measuresElapsed;
    }

    @WrapOperation(method = "getStatus", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/GpuQueryPool;getValues(II)[Ljava/util/OptionalLong;"))
    private OptionalLong[] readElapsedQuery(GpuQueryPool pool, int index, int count, Operation<OptionalLong[]> original) {
        if (!customhud$measuresElapsed)
            return original.call(pool, index, count);
        if (GL33C.glGetQueryObjecti(customhud$elapsedQuery, GL33C.GL_QUERY_RESULT_AVAILABLE) == 0)
            return new OptionalLong[]{OptionalLong.empty(), OptionalLong.empty()};
        return new OptionalLong[]{OptionalLong.of(0), OptionalLong.of(GL33C.glGetQueryObjecti64(customhud$elapsedQuery, GL33C.GL_QUERY_RESULT))};
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void deleteElapsedQuery(CallbackInfo ci) {
        if (customhud$elapsedQuery != 0)
            GL33C.glDeleteQueries(customhud$elapsedQuery);
    }

}
