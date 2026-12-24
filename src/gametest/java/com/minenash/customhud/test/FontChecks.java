package com.minenash.customhud.test;

import com.minenash.customhud.ProfileManager;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.List;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class FontChecks {
    private static final FontDescription ROMAN = new FontDescription.Resource(Identifier.parse("custom_hud:roman"));

    private FontChecks() {}

    static void run(ClientGameTestContext context) {
        context.runOnClient(client -> {
            ProfileManager.enabled = true;
            String name = client.player.getDisplayName().getString();

            List<HudText> roman = extract(client, "==font:custom_hud:roman==\n§lXIV {display_name}");
            check(roman.size() == 2 && roman.get(0).string().equals("XIV ") && roman.get(1).string().equals(name),
                    "Unexpected text: " + roman);
            for (HudText text : roman)
                checkFont(text, ROMAN);
            check(roman.get(0).styles().stream().allMatch(Style::isBold), "The custom font lost the bold formatting");
            check(roman.get(1).x() == roman.get(0).x() + roman.get(0).width(),
                    "Text after 'XIV ' starts " + (roman.get(1).x() - roman.get(0).x()) + " pixels in, but it is " + roman.get(0).width() + " wide");

            for (HudText text : extract(client, "XIV {display_name}"))
                checkFont(text, FontDescription.DEFAULT);

            for (String font : new String[]{"minecraft:default", "minecraft:uniform", "custom_hud:roman"})
                for (String text : new String[]{"XIV", "§lXIV", "§lX§rIV", "{display_name}", "{xp_level -rn}", "{m:roman}", "{m:first}", "{hotbar_items, \"{i:exit}X\"}",
                        "{hotbar_items, \"X{{i:count != 1, \"{i:exit}\"}}V\"}", "{hotbar_items, \"X{{i:count = 1, \"{i:continue}\"}}V\"}"})
                    spaceIsAsWideAsItsText(client, font, text);
        });
        context.runOnClient(client -> ProfileManager.setActive(ProfileFixtures.parseText("Fonts",
                "==font:custom_hud:roman==\nXIV xiv\n=font:minecraft:uniform=\nUniform {display_name}\n=font:minecraft:default=\nDefault {display_name}")));
        context.waitTicks(3);
        context.takeScreenshot("custom_font");
    }

    private static void spaceIsAsWideAsItsText(Minecraft client, String font, String text) {
        String theme = "==font:" + font + "==\n{setm:roman,\"{xp_level -rn}\"}{setm:first,\"{hotbar_items, '{i:exit}X'}\"}";
        int expected = extract(client, theme + text + "{display_name}").getLast().x();
        int actual = extract(client, theme + "{space:\"" + text + "\"}{display_name}").getLast().x();
        check(actual == expected, "{space:\"" + text + "\"} moves text to " + actual + " instead of " + expected + " with " + font);
    }

    private static List<HudText> extract(Minecraft client, String profile) {
        ProfileManager.setActive(ProfileFixtures.parseText("Fonts", profile));
        return HudText.extract(client);
    }

    private static void checkFont(HudText text, FontDescription font) {
        check(text.styles().stream().allMatch(style -> style.getFont().equals(font)),
                "'" + text.string() + "' is not drawn with " + font);
    }
}
