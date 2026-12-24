package com.minenash.customhud.test;

import com.minenash.customhud.HudElements.RomanNumeralElement;
import com.minenash.customhud.HudElements.SettingsElement;
import com.minenash.customhud.HudElements.interfaces.HudElement;
import com.minenash.customhud.HudElements.list.AttributeHelpers;
import com.minenash.customhud.HudElements.list.ListProviderSet;
import com.minenash.customhud.HudElements.supplier.NumberSupplierElement;
import com.minenash.customhud.ProfileManager;
import com.minenash.customhud.VariableParser;
import com.minenash.customhud.complex.ComplexData;
import com.minenash.customhud.data.Flags;
import com.minenash.customhud.data.HudTheme;
import com.minenash.customhud.data.Profile;
import com.minenash.customhud.errors.ErrorType;
import com.minenash.customhud.errors.Errors;
import com.minenash.customhud.render.CustomHudRenderer3;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class AttributeChecks {
    private static final String BOSS = "CustomHUD test boss bar";

    private AttributeChecks() {}

    static void run(ClientGameTestContext context) {
        context.runOnClient(client -> {
            enchantments(client);
            durability(client);
            namespaces();
            bossBars();
            settings();
            romanNumerals(client);
            romanNumeral(0.02, "N");
            romanNumeral(-0.02, "N");
            romanNumeral(-3.99, "-IV");
            romanNumeral(Double.POSITIVE_INFINITY, "-");
        });
    }

    static void targetEntity() {
        Profile profile = ProfileFixtures.parseText("Target attribute", "{tea:max_health:value}");
        ComplexData.targetEntity = null;
        ComplexData.update(profile);
        expect(profile, "tea:max_health:value", "10");
    }

    private static void enchantments(Minecraft client) {
        ItemStack original = client.player.getMainHandItem();
        ItemStack sword = original.copy();
        sword.enchant(client.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);
        client.player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        try {
            for (String enchantment : new String[]{"sharpness", "minecraft:sharpness"}) {
                String prefix = "item:main:enchant:" + enchantment + ":";
                expect(prefix + "name", "Sharpness");
                expect(prefix + "id", "minecraft:sharpness");
                expect(prefix + "full", "Sharpness III");
                expect(prefix + "num", "3");
                expect(prefix + "max_num", "5");
                expect(prefix + "level", "III");
                expect(prefix + "max_level", "V");
                expect(prefix + "num -p1", "3.0");
                expect(prefix + "id -path", "sharpness");
                expect(prefix + "name -uc", "SHARPNESS");
            }
            expect("item:main:enchant:minecraft:sharpness", value("item:main:enchant:sharpness").getString());
            expect("item:main:enchants, \"{e:full} of {e:max_level}\"", "Sharpness III of V");
        } finally {
            client.player.setItemInHand(InteractionHand.MAIN_HAND, original);
        }
    }

    private static void durability(Minecraft client) {
        ItemStack mainHand = client.player.getMainHandItem();
        ItemStack offHand = client.player.getOffhandItem();
        ItemStack damaged = mainHand.copy();
        damaged.setDamageValue(100);
        client.player.setItemInHand(InteractionHand.MAIN_HAND, damaged);
        client.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.WOODEN_AXE));
        try {
            check(value("item:off:durability").getBoolean(), "The offhand item counts as broken because the main hand item is damaged");
        } finally {
            client.player.setItemInHand(InteractionHand.MAIN_HAND, mainHand);
            client.player.setItemInHand(InteractionHand.OFF_HAND, offHand);
        }
    }

    private static void namespaces() {
        expect("attribute:max_health:value", "20");
        expect("attribute:minecraft:max_health:value", "20");
        expect("attribute:minecraft:max_health:value -p1", "20.0");
        expect("effect:speed:name", "Speed");
        expect("effect:minecraft:speed:name", "Speed");
        expect("bossbar:customhud:test:name", BOSS);

        expect("effect:minecraft:speed", value("effect:speed").getString());
        expect("effect:minecraft:speed -uc", value("effect:speed -uc").getString());
        expect("attribute:minecraft:max_health", value("attribute:max_health").getString());
        expectError("effect:speed:nmae", ErrorType.UNKNOWN_EFFECT_METHOD, "nmae");
        expectError("effect:minecraft:spede", ErrorType.UNKNOWN_EFFECT_ID, "minecraft:spede");
        expectError("bossbar:test:nmae", ErrorType.UNKNOWN_BOSSBAR_METHOD, "nmae");
    }

    private static void bossBars() {
        var boss = (BossEvent) AttributeHelpers.bossbars(false).getFirst();
        check(AttributeHelpers.getBossBar(boss.getId().toString()) == boss, "The boss bar was not found by its UUID");
        String list = "bossbars, \"{b:name} {b:value -p2} {b:color}\"";
        expect(list, BOSS + " 0.65 White");
        MultiplayerProbe.run(() -> expect(list, BOSS + " 0.65 White"));
    }

    private static void settings() {
        value("setting:fov");
        for (String name : SettingsElement.simpleOptions.keySet()) {
            String setting = value("setting:" + name).getString();
            check(!setting.isBlank() && !setting.equals("-"), "{setting:" + name + "} is '" + setting + "'");
        }
        check(value("setting:particles").getBoolean() && value("setting:chatVisibility").getBoolean() && !value("setting:mainHand").getBoolean(),
                "Shown particles, a shown chat and a right main hand should be true, true and false");
    }

    private static void romanNumerals(Minecraft client) {
        check(client.player.getX() == 0.5 && client.player.getY() == -60, "The player moved to " + client.player.position());
        try {
            expectLine(client, "{x -rn}", "S");
            expectLine(client, "{x -rn -p0}", "N");
            expectLine(client, "{y -rn}", "-LX");
            expectLine(client, "{upload_queue -rn}", "-");
        } finally {
            ProfileManager.setActive(null);
        }
    }

    private static void romanNumeral(double number, String expected) {
        Flags flags = new Flags();
        flags.precision = 1;
        CustomHudRenderer3.theme = HudTheme.defaults();
        try {
            String actual = new RomanNumeralElement(new NumberSupplierElement(() -> number, flags)).expand().get(1).getString();
            check(actual.equals(expected), number + " is written as '" + actual + "' instead of '" + expected + "'");
        } finally {
            CustomHudRenderer3.theme = null;
        }
    }

    private static void expectLine(Minecraft client, String profile, String expected) {
        String actual = HudText.extractLine(client, profile);
        check(actual.equals(expected), profile + ": expected " + expected + ", got " + actual);
    }

    private static HudElement value(String name) {
        return ValueChecks.value(Profile.create(name), name);
    }

    private static void expectError(String name, ErrorType type, String context) {
        Profile profile = Profile.create(name);
        VariableParser.parseElement("{" + name + "}", profile, 0, profile.enabled, new ListProviderSet());
        var errors = Errors.getErrors(profile.name);
        check(errors.size() == 1 && errors.getFirst().type() == type && errors.getFirst().context().equals(context),
                "{" + name + "}: expected " + type + " for " + context + ", got " + errors);
    }

    private static void expect(String name, String expected) {
        expect(Profile.create(name), name, expected);
    }

    private static void expect(Profile profile, String name, String expected) {
        String actual = ValueChecks.value(profile, name).getString();
        check(actual.equals(expected), "{" + name + "}: expected " + expected + ", got " + actual);
    }
}
