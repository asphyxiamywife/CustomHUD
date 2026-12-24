package com.minenash.customhud.test;

import com.minenash.customhud.ProfileManager;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.contextualbar.LocatorBarRenderer;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.world.waypoints.TrackedWaypoint;
import net.minecraft.world.waypoints.Waypoint;

import java.util.UUID;
import java.util.function.Supplier;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class VisibilityChecks {
    private static final String TEXT = "Visibility";
    private static final int BACKGROUND = 0xFF2468AC;
    private static final int SCREEN_DIMMING = 0xC0101010;
    private static final Supplier<Screen> NO_SCREEN = () -> null;
    private static final Supplier<Screen> CHAT = () -> new ChatScreen("", false);
    private static final Supplier<Screen> INVENTORY = () -> new InventoryScreen(Minecraft.getInstance().player);

    private VisibilityChecks() {}

    static void run(ClientGameTestContext context) {
        try {
            expect(context, "show", NO_SCREEN, true);
            expect(context, "hide", NO_SCREEN, true);
            expect(context, "show", INVENTORY, true);
            inventoryDimsTheHud(context);
            context.setScreen(NO_SCREEN);

            context.getInput().pressKey(InputConstants.KEY_F1);
            expect(context, "show", NO_SCREEN, true);
            context.takeScreenshot("f1_whenhudhidden_show");
            expect(context, "showifscreen", NO_SCREEN, false);
            expect(context, "hide", NO_SCREEN, false);
            expect(context, "showifscreen", CHAT, true);
            context.takeScreenshot("f1_whenhudhidden_showifscreen_chat");
            expect(context, "showifscreen", INVENTORY, true);
            expect(context, "hide", CHAT, false);
            context.setScreen(NO_SCREEN);
            context.getInput().pressKey(InputConstants.KEY_F1);
            context.runOnClient(VisibilityChecks::locatorBar);
        } finally {
            context.setScreen(NO_SCREEN);
            context.runOnClient(client -> ProfileManager.setActive(null));
        }
    }

    private static void expect(ClientGameTestContext context, String mode, Supplier<Screen> screen, boolean visible) {
        context.setScreen(screen);
        context.runOnClient(client -> {
            ProfileManager.enabled = true;
            ProfileManager.setActive(ProfileFixtures.parseText("Visibility", "==whenhudhidden:" + mode + "==\n" + TEXT));
        });
        context.waitTicks(3);
        context.runOnClient(client -> check(FrameProbe.count(TEXT) == (visible ? 1 : 0), "whenhudhidden:" + mode + " with hidden HUD "
                + client.options.hideGui + " and screen " + client.screen + " drew the HUD " + FrameProbe.count(TEXT) + " times"));
    }

    private static void inventoryDimsTheHud(ClientGameTestContext context) {
        context.setScreen(INVENTORY);
        context.runOnClient(client -> ProfileManager.setActive(
                ProfileFixtures.parseText("Visibility", "==backgroundcolor:#" + Integer.toHexString(BACKGROUND) + "==\n" + TEXT)));
        context.waitTicks(3);
        context.takeScreenshot("inventory_dims_hud");
        context.runOnClient(client -> {
            int hud = FrameProbe.rectangleColors.indexOf(BACKGROUND), dimming = FrameProbe.rectangleColors.indexOf(SCREEN_DIMMING);
            check(hud >= 0 && dimming >= 0, "Missing HUD or dimming: " + FrameProbe.rectangleColors);
            check(hud < dimming, "The HUD is drawn over the dimming of the inventory");
        });
    }

    private static void locatorBar(Minecraft client) {
        var waypoint = TrackedWaypoint.setPosition(UUID.randomUUID(), new Waypoint.Icon(),
                client.player.blockPosition().relative(client.player.getDirection(), 12));
        var waypoints = client.player.connection.getWaypointManager();
        waypoints.trackWaypoint(waypoint);
        try {
            check(locatorBarElements(client, "Text") > 1, "The locator bar shows no waypoint");
            for (String element : new String[]{"locator", "lower"}) {
                int elements = locatorBarElements(client, "==disable:" + element + "==\nText");
                check(elements == 0, "disable:" + element + " left " + elements + " parts of the locator bar");
            }
        } finally {
            waypoints.untrackWaypoint(waypoint);
        }
    }

    private static int locatorBarElements(Minecraft client, String profile) {
        ProfileManager.setActive(ProfileFixtures.parseText("Locator bar", profile));
        var state = new GuiRenderState();
        var graphics = new GuiGraphicsExtractor(client, state, 0, 0);
        var locatorBar = new LocatorBarRenderer(client);
        locatorBar.extractBackground(graphics, client.getDeltaTracker());
        locatorBar.extractRenderState(graphics, client.getDeltaTracker());
        int[] elements = {0};
        state.forEachElement(element -> elements[0]++, GuiRenderState.TraverseRange.ALL);
        return elements[0];
    }
}
