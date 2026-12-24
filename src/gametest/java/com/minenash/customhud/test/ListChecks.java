package com.minenash.customhud.test;

import com.minenash.customhud.HudElements.functional.FunctionalElement;
import com.minenash.customhud.ProfileManager;
import com.minenash.customhud.complex.ComplexData;
import com.minenash.customhud.complex.ListManager;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Blocks;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class ListChecks {
    private ListChecks() {}

    static void run(ClientGameTestContext context) {
        context.runOnClient(client -> {
            var targetBlock = ComplexData.targetBlock;
            try {
                ComplexData.targetBlock = Blocks.OAK_STAIRS.defaultBlockState();
                reversed(client, "{target_block_properties%s, \"{p:name} \"}", 4);
                reversed(client, "{armor_items%s, \"{i:id} \"}", 4);
                reversed(client, "{hotbar_items%s, \"{i:id} \"}", 9);
                reversed(client, "{hotbar_items%s, \"{i:id} \", i:count > 0}", 2);
                reversed(client, "=for: hotbar_items%s=\n{i:id} \n=endfor=", 9);
                reversed(client, "=for: hotbar_items%s, i:count > 0=\n{i:id} \n=endfor=", 2);
                filteringEverythingKeepsTheHotbar(client);
                leavingLists(client);
            } finally {
                ComplexData.targetBlock = targetBlock;
                ProfileManager.setActive(null);
            }
        });
    }

    private static void reversed(Minecraft client, String list, int size) {
        var hotbar = client.player.getInventory().getNonEquipmentItems().subList(0, 9);
        var before = List.copyOf(hotbar);
        List<String> forwards = entries(client, list.formatted(""));
        List<String> backwards = entries(client, list.formatted(" -r"));
        check(forwards.size() == size, list + " has " + forwards.size() + " entries: " + forwards);
        check(backwards.equals(forwards.reversed()), list + " is " + forwards + " and " + backwards + " in reverse");
        check(hotbar.equals(before), list + " reordered the hotbar to " + hotbar);
    }

    private static void leavingLists(Minecraft client) {
        expectLine(client, "{loop[3], \"{loop:value}{loop:exit}X\"}Y", "0Y");
        expectLine(client, "{loop[3], \"{loop:value}{loop:continue}X\"}Y", "012Y");
        expectLine(client, "{loop[3] -pre:a, \"{a:value}{loop[2], '{a:exit}X'}X\"}Y", "0Y");
        expectLine(client, "{loop[3] -pre:a, \"{a:value}{loop[2], '{a:continue}X'}X\"}Y", "012Y");

        UUID inner = UUID.randomUUID();
        UUID outer = UUID.randomUUID();
        ListManager.push(inner, List.of("value"));
        int end = new FunctionalElement.ExitList(outer).skipToEnd(List.of(new FunctionalElement.PopList(inner), new FunctionalElement.PopList(outer)), 0);
        check(end == 1, "Leaving a list from a list inside it stopped at " + end);
        check(ListManager.getValue(inner) == null, "Leaving a list kept the values of the list inside it");
    }

    private static void expectLine(Minecraft client, String profile, String expected) {
        String actual = HudText.extractLine(client, profile);
        check(actual.equals(expected), profile + ": expected " + expected + ", got " + actual);
    }

    private static List<String> entries(Minecraft client, String profile) {
        return Arrays.asList(HudText.extractLine(client, profile).split(" "));
    }

    private static void filteringEverythingKeepsTheHotbar(Minecraft client) {
        var hotbar = client.player.getInventory().getNonEquipmentItems().subList(0, 9);
        var before = List.copyOf(hotbar);
        String text = HudText.extractLine(client, "{hotbar_items -r, \"{i:id}\", i:count > 10000}");
        check(text.isEmpty(), "Nothing should match, got " + text);
        check(hotbar.equals(before), "An empty reversed list reordered the hotbar to " + hotbar);
    }
}
