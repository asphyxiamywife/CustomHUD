package com.minenash.customhud.test;

import net.minecraft.client.renderer.state.gui.ColoredRectangleRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.GuiProfilerChartRenderState;

import java.util.ArrayList;
import java.util.List;

public final class FrameProbe {
    private FrameProbe() {}
    static int profilerCharts;
    static List<HudText> texts = List.of();
    static List<Integer> rectangleColors = List.of();

    public static void capture(GuiRenderState frame) {
        int[] charts = {0};
        frame.forEachPictureInPicture(state -> {
            if (state instanceof GuiProfilerChartRenderState) charts[0]++;
        });
        profilerCharts = charts[0];
        texts = HudText.of(frame);
        List<Integer> colors = new ArrayList<>();
        frame.forEachElement(element -> {
            if (element instanceof ColoredRectangleRenderState rectangle) colors.add(rectangle.col1());
        }, GuiRenderState.TraverseRange.ALL);
        rectangleColors = colors;
    }

    static long count(String text) {
        return texts.stream().filter(line -> line.string().equals(text)).count();
    }
}
