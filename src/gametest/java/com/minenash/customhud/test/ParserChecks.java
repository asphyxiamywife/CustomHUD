package com.minenash.customhud.test;

import com.minenash.customhud.ProfileManager;
import com.minenash.customhud.data.Crosshairs;
import com.minenash.customhud.errors.ErrorType;
import com.minenash.customhud.errors.Errors;
import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.stream.Collectors;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class ParserChecks {
    private static final String NAME = "Broken line";

    private ParserChecks() {}

    static void run(Minecraft client) {
        try {
            for (String expression : new String[]{"-x > 0", "(1 > 0))", "1.2.3 > 0"}) {
                expectError(client, "=if: " + expression + "=\nInside\n=endif=", expression);
                expectError(client, "{{" + expression + ", \"Inside\"}}", expression);
            }
            expectError(client, "{$-x}", "-x");
            expectReported(client, "{$1000, 1}");
            expectError(client, "{bar, -x, 1}", "-x");
            expectError(client, "== section: topright, -x ==", "-x ");
            expectError(client, "=if: 1 > 0=\n=endfor=\nInside\n=endif=", "3", ErrorType.LIST_NOT_STARTED, "end");
            expectError(client, "=if: 1 > 0=\n=separator=\nInside\n=endif=", "3", ErrorType.LIST_NOT_STARTED, "separate");
            for (ErrorType type : ErrorType.values())
                check(type.link.lastIndexOf("https://") == 0, type + " links to " + type.link);
            closingSpaces();
            colors(client);
        } finally {
            ProfileManager.setActive(null);
        }
    }

    private static void expectError(Minecraft client, String broken, String context) {
        expectError(client, broken, "2", ErrorType.MALFORMED_CONDITIONAL, context);
    }

    private static void expectError(Minecraft client, String broken, String line, ErrorType type, String context) {
        expectReported(client, broken);
        var errors = Errors.getErrors(NAME);
        check(errors.size() == 1 && errors.getFirst().line().equals(line) && errors.getFirst().type() == type
                && errors.getFirst().context().equals(context), "Unexpected errors for " + broken + ": " + errors);
    }

    private static void expectReported(Minecraft client, String broken) {
        List<String> shown = extract(client, "Before\n" + broken + "\nAfter").stream().map(HudText::string).toList();
        check(shown.contains("Before") && shown.contains("After"), broken + " left only " + shown + " of its profile");
        check(Errors.hasErrors(NAME), broken + " is not reported");
    }

    private static void closingSpaces() {
        for (String tag : new String[]{"== crosshair: none ==", "== leftchart: fps ==", "== disable: chat ==", "== font: minecraft:uniform ==",
                "== backgroundcolor: #90505050 ==", "== section: topright, 5 ==", "= textshadow: false =", "=if: 1 > 0 =\nInside\n=endif=", "=for: hotbar_items =\nItem\n=endfor="}) {
            ProfileFixtures.parseText(NAME, tag + "\nText");
            check(!Errors.hasErrors(NAME), tag + " has errors: " + Errors.getErrors(NAME));
        }
        check(ProfileFixtures.parseText(NAME, "== crosshair: none ==").crosshair == Crosshairs.NONE, "== crosshair: none == does not hide the crosshair");
    }

    private static void colors(Minecraft client) {
        for (String color : new String[]{"&zm", "&zn", "&c"}) {
            String shown = extract(client, color + "Text").stream().map(HudText::string).collect(Collectors.joining());
            check(shown.equals("Text"), color + "Text is drawn as " + shown);
        }
    }

    private static List<HudText> extract(Minecraft client, String text) {
        ProfileManager.enabled = true;
        ProfileManager.setActive(ProfileFixtures.parseText(NAME, text));
        return HudText.extract(client);
    }
}
