package com.minenash.customhud.test;

import com.minenash.customhud.ProfileManager;
import com.minenash.customhud.data.Profile;
import com.minenash.customhud.render.CustomHudRenderer3;
import com.minenash.customhud.render.HudScale;
import com.minenash.customhud.test.mixin.GuiTextRenderStateAccessor;
import com.minenash.customhud.test.mixin.OptionInstanceAccessor;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class HudScaleChecks {
    private HudScaleChecks() {}

    static void run(Minecraft client, Profile profile) {
        var window = client.getWindow();
        int savedScale = window.getGuiScale();
        Profile savedProfile = ProfileManager.getActive();
        boolean savedEnabled = ProfileManager.enabled;
        Integer savedHudScale = profile.baseTheme.hudScale;
        try {
            ProfileManager.setActive(profile);
            ProfileManager.enabled = true;
            for (String theme : List.of("scale:1", "nicescale:2", "nicescale:+1")) {
                check(profile.baseTheme.parse(true, theme, profile.name, 0), "Invalid theme fixture: " + theme);
                Set<TextPosition> expected = null;
                for (int guiScale : new int[]{1, 2, 3, 4}) {
                    window.setGuiScale(guiScale);
                    Set<TextPosition> text = textPixels(client, profile);
                    check(!text.isEmpty(), "No text extracted for " + theme);
                    check(expected == null || text.equals(expected), theme + " with GUI scale " + guiScale + " moved the text from " + expected + " to " + text);
                    check(window.getGuiScale() == guiScale, "Window scale leaked at GUI " + guiScale);
                    expected = text;
                }
            }

            window.setGuiScale(3);
            var graphics = new GuiGraphicsExtractor(client, new GuiRenderState(), 0, 0);
            var before = new Matrix3x2f(graphics.pose());
            RuntimeException expected = new RuntimeException("deliberate extraction failure");
            try {
                HudScale.extract(graphics, profile, () -> { throw expected; });
                throw new AssertionError("Extraction exception was swallowed");
            } catch (RuntimeException actual) {
                check(actual == expected, "Wrong extraction exception");
            }
            check(window.getGuiScale() == 3 && before.equals(graphics.pose()), "Scale/matrix leaked after exception");

            relativeHudScale(client);
            relativeNiceScale(client);
            renderedScale(client, null, 3);
        } finally {
            profile.baseTheme.hudScale = savedHudScale;
            profile.baseTheme.parse(true, "scale:1", profile.name, 0);
            window.setGuiScale(savedScale);
            ProfileManager.setActive(savedProfile);
            ProfileManager.enabled = savedEnabled;
        }
    }

    private static void relativeHudScale(Minecraft client) {
        var guiScale = (OptionInstanceAccessor) (Object) client.options.guiScale();
        int original = client.options.guiScale().get();
        try {
            for (int setting : new int[]{3, 0}) {
                guiScale.customhud$setValueSilently(setting);
                renderedScale(client, "-1", 2);
                renderedScale(client, "+1", 4);
                renderedScale(client, "-9", 1);
                renderedScale(client, "2", 2);
            }
        } finally {
            guiScale.customhud$setValueSilently(original);
        }
    }

    private static void relativeNiceScale(Minecraft client) {
        for (int offset : new int[]{-1, -2, -3, -9}) {
            float scale = ProfileFixtures.parseText("Nice scale", "==nicescale:" + offset + "==\nText").baseTheme.getScale();
            float expected = Math.max(1, 3 + offset) / 3F;
            check(scale == expected, "nicescale:" + offset + " with GUI scale " + client.getWindow().getGuiScale()
                    + " is scaled by " + scale + " instead of " + expected);
        }
    }

    private static void renderedScale(Minecraft client, String hudScale, int expected) {
        Profile profile = ProfileFixtures.parseText("Relative scale", hudScale == null ? "Text" : "==hudscale:" + hudScale + "==\nText");
        int[] scale = new int[1];
        HudScale.extract(new GuiGraphicsExtractor(client, new GuiRenderState(), 0, 0), profile, () -> scale[0] = client.getWindow().getGuiScale());
        check(scale[0] == expected, "hudscale:" + hudScale + " with GUI scale 3 set to "
                + client.options.guiScale().get() + " rendered at " + scale[0]);
    }

    private static Set<TextPosition> textPixels(Minecraft client, Profile profile) {
        var state = new GuiRenderState();
        var graphics = new GuiGraphicsExtractor(client, state, 0, 0);
        var before = new Matrix3x2f(graphics.pose());
        HudScale.extract(graphics, profile, () -> CustomHudRenderer3.extractRenderState(graphics, DeltaTracker.ZERO));
        check(before.equals(graphics.pose()), "Extraction leaked its pose");
        int guiScale = client.getWindow().getGuiScale();
        Set<TextPosition> text = new HashSet<>();
        state.forEachText(value -> {
            var accessor = (GuiTextRenderStateAccessor) (Object) value;
            Vector2f position = value.pose.transformPosition(accessor.customhud$x(), accessor.customhud$y(), new Vector2f()).mul(guiScale);
            text.add(new TextPosition(Math.round(position.x), Math.round(position.y), Math.round(value.pose.m00() * guiScale * 100)));
        });
        return text;
    }

    private record TextPosition(int x, int y, int scalePercent) {}
}
