package com.minenash.customhud.test;

import com.minenash.customhud.render.CustomHudRenderer3;
import com.minenash.customhud.test.mixin.GuiTextRenderStateAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;

record HudText(String string, List<Style> styles, int x, int width) {

    static List<HudText> extract(Minecraft client) {
        var state = new GuiRenderState();
        CustomHudRenderer3.extractRenderState(new GuiGraphicsExtractor(client, state, 0, 0), client.getDeltaTracker());
        List<HudText> texts = new ArrayList<>();
        state.forEachText(rendered -> {
            var accessor = (GuiTextRenderStateAccessor) (Object) rendered;
            StringBuilder string = new StringBuilder();
            List<Style> styles = new ArrayList<>();
            accessor.customhud$text().accept((index, style, codePoint) -> {
                string.appendCodePoint(codePoint);
                styles.add(style);
                return true;
            });
            texts.add(new HudText(string.toString(), styles, accessor.customhud$x(), client.font.width(accessor.customhud$text())));
        });
        return texts;
    }
}
