package com.minenash.customhud.test;

import com.minenash.customhud.data.Profile;
import com.minenash.customhud.errors.ErrorType;
import com.minenash.customhud.errors.Errors;
import com.minenash.customhud.gui.ErrorsScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

import java.util.List;
import java.util.Set;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class ErrorsScreenChecks {
    private static final Set<ErrorType> WITHOUT_PAGE = Set.of(ErrorType.NONE, ErrorType.HEADER, ErrorType.UNKNOWN_ITEM_ID);
    private static final int SOURCE_X = 36;

    private ErrorsScreenChecks() {}

    static void run(ClientGameTestContext context) {
        for (ErrorType type : ErrorType.values())
            check(WITHOUT_PAGE.contains(type) ? type.link == null : type.link.lastIndexOf("https://") == 0, type + " links to " + type.link);

        context.setScreen(() -> {
            Profile profile = Profile.create("Errors screen");
            Errors.addError(profile.name, 1, "{itemcount:" + "a".repeat(60) + "}", ErrorType.UNKNOWN_ITEM_ID, "a".repeat(60));
            return new ErrorsScreen(null, profile);
        });
        try {
            context.runOnClient(ErrorsScreenChecks::longSourcesFillTheirColumn);
            context.runOnClient(ErrorsScreenChecks::longMessagesEndBeforeTheirLink);
            rowsWithoutAPage(context);
        } finally {
            context.setScreen(() -> null);
        }
    }

    private static void longSourcesFillTheirColumn(Minecraft client) {
        var screen = (ErrorsScreen) client.gui.screen();
        var state = new GuiRenderState();
        screen.extractRenderState(new GuiGraphicsExtractor(client, state, 0, 0), 0, 0, 0);
        HudText source = HudText.of(state).stream().filter(text -> text.x() == SOURCE_X && text.string().endsWith("…}")).findFirst().orElseThrow();
        int unused = screen.sourceSectionWidth - source.width();
        check(unused >= 0 && unused < client.font.width("a"), source.string() + " leaves " + unused + " pixels of its column unused");
    }

    private static void longMessagesEndBeforeTheirLink(Minecraft client) {
        ErrorType type = ErrorType.MALFORMED_VELOCITY_SMOOTHING;
        Profile profile = Profile.create("Long messages");
        Errors.addError(profile.name, 1, "Source", type, "a".repeat(60));
        for (int column = 100; column < 330; column++) {
            var screen = new ErrorsScreen(null, profile);
            screen.sourceSectionWidth = column;
            screen.init(client.gui.screen().width, client.gui.screen().height);
            var state = new GuiRenderState();
            screen.extractRenderState(new GuiGraphicsExtractor(client, state, 0, 0), 0, 0, 0);
            List<HudText> texts = HudText.of(state);
            int messageX = SOURCE_X + column + 15;
            HudText link = texts.stream().filter(text -> text.string().equals(type.linkText.getString())).findFirst().orElseThrow();
            int linkX = link.x();
            var shown = texts.stream().skip(texts.indexOf(link)).filter(text -> text.x() == messageX).findFirst();
            if (shown.isEmpty()) {
                check(messageX + client.font.width("…") > linkX - 4, "There is room for a message at " + messageX + ", its link starts at " + linkX);
                continue;
            }
            HudText message = shown.get();
            check(message.string().endsWith("…"), "'" + message.string() + "' does not show that it was shortened");
            check(messageX + message.width() < linkX, "'" + message.string() + "' ends at " + (messageX + message.width()) + ", its link starts at " + linkX);
        }
    }

    private static void rowsWithoutAPage(ClientGameTestContext context) {
        context.runOnClient(client -> {
            var screen = (ErrorsScreen) client.gui.screen();
            screen.sourceSectionWidth = screen.width;
            screen.init(screen.width, screen.height);
        });
        int linkX = context.computeOnClient(client -> client.gui.screen().width - 30);
        for (int row : new int[]{0, 1})
            for (int x : new int[]{0, linkX}) {
                context.runOnClient(client -> list(client).setSelected(null));
                pointAt(context, x, row);
                context.waitTicks(2);
                context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                context.waitTick();
                context.runOnClient(client -> check(list(client).children().indexOf(list(client).getSelected()) == (row == 0 ? -1 : row),
                        "Clicking at " + x + " in row " + row + " selected " + list(client).getSelected()));
            }
    }

    private static void pointAt(ClientGameTestContext context, int x, int row) {
        double[] position = context.computeOnClient(client -> {
            var window = client.getWindow();
            return new double[]{(double) x * window.getScreenWidth() / window.getGuiScaledWidth(),
                    (list(client).getRowTop(row) + 9.0) * window.getScreenHeight() / window.getGuiScaledHeight()};
        });
        context.getInput().setCursorPos(position[0], position[1]);
    }

    private static AbstractSelectionList<?> list(Minecraft client) {
        for (var child : client.gui.screen().children())
            if (child instanceof AbstractSelectionList<?> list)
                return list;
        throw new AssertionError(client.gui.screen() + " has no list");
    }
}
