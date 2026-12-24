package com.minenash.customhud.test.mixin;

import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiTextRenderState.class)
public interface GuiTextRenderStateAccessor {
    @Accessor("text") FormattedCharSequence customhud$text();
    @Accessor("x") int customhud$x();
    @Accessor("y") int customhud$y();
}
