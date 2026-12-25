package com.minenash.customhud.test;

import com.minenash.customhud.HudElements.RomanNumeralElement;
import com.minenash.customhud.HudElements.SettingsElement;
import com.minenash.customhud.HudElements.icon.IconElement;
import com.minenash.customhud.HudElements.interfaces.HudElement;
import com.minenash.customhud.HudElements.list.AttributeHelpers;
import com.minenash.customhud.HudElements.list.Attributers;
import com.minenash.customhud.HudElements.list.ListProviderSet;
import com.minenash.customhud.HudElements.supplier.NumberSupplierElement;
import com.minenash.customhud.HudElements.supplier.StringSupplierElement;
import com.minenash.customhud.ProfileManager;
import com.minenash.customhud.VariableParser;
import com.minenash.customhud.complex.ComplexData;
import com.minenash.customhud.data.Flags;
import com.minenash.customhud.data.HudTheme;
import com.minenash.customhud.data.Profile;
import com.minenash.customhud.errors.ErrorType;
import com.minenash.customhud.errors.Errors;
import com.minenash.customhud.registry.CustomHudRegistry;
import com.minenash.customhud.render.CustomHudRenderer3;
import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.Library;
import com.terraformersmc.modmenu.ModMenu;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class AttributeChecks {
    private static final String BOSS = "CustomHUD test boss bar";

    private AttributeChecks() {}

    static void run(ClientGameTestContext context) {
        context.runOnClient(client -> {
            enchantments(client);
            listAttributes(client);
            playerTeam(client);
            registeredLists(client);
            objectiveScores(client);
            loops(client);
            iconsAreNotNumbers(client);
            parentMod();
            receivedPower();
            lastHitEntity(client);
            durability(client);
            namespaces();
            bossBars();
            settings();
            sounds(client);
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
        ItemStack original = holdSharpSword(client);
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

    private static ItemStack holdSharpSword(Minecraft client) {
        ItemStack original = client.player.getMainHandItem();
        ItemStack sword = original.copy();
        sword.enchant(client.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);
        client.player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        return original;
    }

    private static void listAttributes(Minecraft client) {
        ItemStack original = holdSharpSword(client);
        try {
            expectLine(client, "{hotbar_items, \"{i:enchants.id}{enchants.id} \"}", "11 00 00 00 00 00 00 00 00 ");
            expectLine(client, "{hotbar_items, \"{i:id}\", i:enchants.id has \"minecraft:sharpness\"}", "minecraft:diamond_sword");
            expectLine(client, "before \n=for: hotbar_items=\n=for: i:enchants.id=\n{e:name} \n=endfor=\n=endfor=\nafter", "before Sharpness after");
            for (String list : new String[]{"item:main:enchants.name", "hotbar_items.name", "attribute:attack_damage:modifiers.op_name", "effects.name"}) {
                expectLine(client, "{{" + list + " has \"nothing\", \"yes\", \"no\"}}", "no");
                expect(list, value(list.substring(0, list.lastIndexOf('.'))).getString());
            }
            expectLine(client, "{{item:main:enchants.name has \"Sharpness\", \"yes\", \"no\"}}", "yes");
            expectLine(client, "{{hotbar_items.id has \"minecraft:cobblestone\", \"yes\", \"no\"}}", "yes");
            expectLine(client, "{{hotbar_items.enchant:sharpness:num has 3, \"yes\", \"no\"}}", "yes");
            expectLine(client, "{hotbar_items, \"{i:enchants.id -pre:a, \"{a:name}\"}\"}", "Sharpness");
            expectLine(client, "{hotbar_items, \"{i:enchants, '{e:name}'}\"}", "Sharpness");
            for (String attribute : new String[]{"exit", "continue", "icon"}) {
                expectLine(client, "{{hotbar_items." + attribute + " has 1, \"yes\", \"no\"}}", "no");
                expectLine(client, "{hotbar_items, \"{{i:" + attribute + " = 1, \"yes\", \"no\"}}\"}", "no".repeat(9));
            }
            expect("hotbar_items.id  -r", "9");
            expectLine(client, "{item:main:enchants  -r, \"{e:num  -p1}\"}", "3.0");
            expectLine(client, "{hotbar_items, \"{i:enchants  -r, '{e:name}'}\"}", "Sharpness");
            expectLine(client, "=for: hotbar_items=\n=for: i:enchants  -r=\n{e:name}\n=endfor=\n=endfor=", "Sharpness");
            for (String list : new String[]{"target_villager_offers", "target_villager_offers.result:id", "score:.BedrockPlayer", "itag:mymod:foo.bar"})
                expect(list, "0");
            expectError("item:main:enchants.nmae", ErrorType.UNKNOWN_ATTRIBUTE, "nmae");
            expectError("hotbar_items.enchants", ErrorType.UNKNOWN_ATTRIBUTE, "enchants");
            expectError("effects.nmae, \"{e:name}\"", ErrorType.UNKNOWN_ATTRIBUTE, "nmae");
            expectError("item:main:enchants.nmae, \"{e:name}\"", ErrorType.UNKNOWN_ATTRIBUTE, "nmae");
            for (String list : new String[]{"effects.nmae", "item:main:enchants.nmae", "loop[3].nmae"}) {
                Profile profile = ProfileFixtures.parseText("Unknown attribute", "\n=for: " + list + "=\nText\n=endfor=");
                checkError("=for: " + list + "=", profile, "2", ErrorType.UNKNOWN_ATTRIBUTE, "nmae");
            }
            checkError("=for: without =endfor=", ProfileFixtures.parseText("Open list", "=for: hotbar_items=\nText"), "3", ErrorType.LIST_NOT_ENDED, "");
            checkError("==leftchart: fsp==", ProfileFixtures.parseText("Unknown chart", "==leftchart: fsp=="), "1", ErrorType.UNKNOWN_CHART, "fsp");

            int attributers = Attributers.ATTRIBUTER_MAP.size();
            for (String list : new String[]{"{target_villager_offers, \"{o:uses}\"}", "=for: target_villager_offers=\n{o:uses}\n=endfor="}) {
                Profile profile = ProfileFixtures.parseText("Default attribute", list);
                check(!Errors.hasErrors(profile.name), list + " has errors: " + Errors.getErrors(profile.name));
                check(Attributers.ATTRIBUTER_MAP.size() == attributers, list + " registers the default attribute of its list");
            }
        } finally {
            client.player.setItemInHand(InteractionHand.MAIN_HAND, original);
            ProfileManager.setActive(null);
        }
    }

    private static void playerTeam(Minecraft client) {
        for (String list : new String[]{"pteam:members", "team:customhud:members", "objective:customhud:scores", "player:Nobody:team:members", "player:Nobody:team:members.member"})
            expect(list, "0");
        var scoreboard = client.level.getScoreboard();
        var team = scoreboard.addPlayerTeam("customhud");
        try {
            scoreboard.addPlayerToTeam(client.player.getScoreboardName(), team);
            expect("pteam:id", "customhud");
            expect("pteam:members", "1");
            String name = client.player.getScoreboardName();
            expectLine(client, "{pteam:members, \"<{member}>\"}", "<" + name + ">");
            expectLine(client, "=for: pteam:members=\n<{member}>\n=endfor=", "<" + name + ">");
            for (String list : new String[]{"pteam:members", "pteam:members.member"}) {
                expectLine(client, "{{" + list + " has \"" + name + "\", \"yes\", \"no\"}}", "yes");
                expectLine(client, "{{" + list + " has \"nobody\", \"yes\", \"no\"}}", "no");
            }
            expectLine(client, "{{players.team:id has \"customhud\", \"yes\", \"no\"}}", "yes");
            expectError("pteam:nmae", ErrorType.UNKNOWN_TEAM_METHOD, "nmae");
        } finally {
            scoreboard.removePlayerTeam(team);
            ProfileManager.setActive(null);
        }
    }

    private static void loops(Minecraft client) {
        try {
            expect("loop[0.5,3.5]", "3");
            expect("loop[0, 5].value", "5");
            expect("loop[0,3], \"{loop:value}\"", "012");
            for (String empty : new String[]{"loop[0,2,0]", "loop[0,2,-1]", "loop[1/0]", "loop[0,2,0/0]"})
                expect(empty, "0");
            expectLine(client, "{loop[3] -r, \"{loop:value}\"}", "210");
            expectLine(client, "{hotbar_items -pre:loop1, \"{loop1:id}\", loop1:count > 1}", "minecraft:cobblestone");
            for (String loop : new String[]{"loop[0,3].value", "loop[0, 3].value", "loop[ 0, loop[ 3 ] ].value"}) {
                expectLine(client, "{{" + loop + " has 2, \"yes\", \"no\"}}", "yes");
                expectLine(client, "{{" + loop + " has 9, \"yes\", \"no\"}}", "no");
            }
            expectError("loop[0, 5].bad", ErrorType.UNKNOWN_ATTRIBUTE, "bad");
            expectError("loop[5]value", ErrorType.MALFORMED_LOOP, "value");
        } finally {
            ProfileManager.setActive(null);
        }
    }

    private static void iconsAreNotNumbers(Minecraft client) {
        try {
            for (int number : new int[]{0, 1})
                expectLine(client, "{{players.head has " + number + ", \"yes\", \"no\"}}", "no");
            expectLine(client, "{$player_head ?? 5}", "5");
            ProfileManager.setActive(ProfileFixtures.parseText("Icon color", "§l&{player_head}X"));
            var text = HudText.extract(client);
            check(text.size() == 1 && text.getFirst().styles().stream().allMatch(Style::isBold), "Using an icon as a color changed the formatting: " + text);
        } finally {
            ProfileManager.setActive(null);
        }
    }

    private static void objectiveScores(Minecraft client) {
        var scoreboard = AttributeHelpers.scoreboard();
        var objective = scoreboard.addObjective("customhud", ObjectiveCriteria.DUMMY, Component.literal("Test"), ObjectiveCriteria.RenderType.INTEGER, false, null);
        try {
            scoreboard.getOrCreatePlayerScore(client.player, objective).set(7);
            scoreboard.getOrCreatePlayerScore(ScoreHolder.forNameOnly("offline"), objective).set(9);
            String player = client.player.getScoreboardName();
            expectLine(client, "{objectives, \"{o:online_scores, '{os:name} {os:value}'}\", o:id = \"customhud\"}", player + " 7");
            expectLine(client, "=for: objectives, o:id = \"customhud\"=\n=for: o:online_scores=\n{os:name} {os:value}\n=endfor=\n=endfor=", player + " 7");
        } finally {
            scoreboard.removeObjective(objective);
            ProfileManager.setActive(null);
        }
    }

    private static void registeredLists(Minecraft client) {
        for (String name : new String[]{"customhud.test_list", "loopers.items"})
            registeredList(client, name);
        registeredListData("customhud.test_list");
    }

    private static void registeredList(Minecraft client, String name) {
        CustomHudRegistry.registerList(name, "test", () -> List.of("first", "second"),
                (_, value, attribute, _, _) -> attribute.equals("value") ? new StringSupplierElement(() -> (String) value.get()) : null);
        try {
            check(CustomHudRegistry.hasList(name), "The registry does not know the list " + name);
            expect(name, "2");
            expectLine(client, "{" + name + " -r, \"{test:value} \"}", "second first ");
            expectLine(client, "{{" + name + ".value has \"second\", \"yes\", \"no\"}}", "yes");
            expectError(name + ".vlaue", ErrorType.UNKNOWN_ATTRIBUTE, "vlaue");
        } finally {
            CustomHudRegistry.unregisterList(name);
            ProfileManager.setActive(null);
        }
        check(!CustomHudRegistry.hasList(name), "The registry still knows the removed list " + name);
    }

    private static void registeredListData(String name) {
        var data = new ComplexData.Enabled();
        data.world = true;
        Attributers.Attributer attributer = (_, _, _, _, _) -> null;
        CustomHudRegistry.registerList(name, "test", () -> List.of("first"), attributer, data);
        check(collectsWorld(name), "The list " + name + " does not collect its data");
        CustomHudRegistry.registerList(name, "test", () -> List.of("first"), attributer);
        check(!collectsWorld(name), "The list " + name + " still collects the data of the list it replaced");
        CustomHudRegistry.registerList(name, "test", () -> List.of("first"), attributer, data);
        CustomHudRegistry.unregisterList(name);
        check(!collectsWorld(name), "The removed list " + name + " still collects its data");
    }

    private static boolean collectsWorld(String list) {
        var enabled = new ComplexData.Enabled();
        CustomHudRegistry.getList(list, enabled);
        return enabled.world;
    }

    private static void parentMod() {
        var icon = (IconElement) value("mod:fabric-lifecycle-events-v1:parent:icon");
        check(icon.getPieceValue() == ModMenu.MODS.get("fabric-api"), "The icon of the parent mod belongs to " + icon.getPieceValue());
        expect("mod:fabric-lifecycle-events-v1:parent:id", "fabric-api");
        expect("mod:fabric-api:parent:id", "-");
        for (String list : new String[]{"mod:fabric-api:parent", "mod:fabric-api:parent:children"})
            expect(list, "0");
    }

    private static void receivedPower() {
        var power = new AttributeHelpers.ReceivedPower(Direction.UP, 0, 0);
        for (var direction : Map.of("direction", "up", "dir", "up", "opposite_direction", "down", "odir", "down").entrySet()) {
            String actual = Attributers.RECEIVED_POWER.get(null, () -> power, direction.getKey(), new Flags(), null).getString();
            check(actual.equals(direction.getValue()), "The " + direction.getKey() + " of power from above is " + actual);
        }
    }

    private static void lastHitEntity(Minecraft client) {
        var stand = new ArmorStand(client.level, 0, 0, 0);
        var hitPosition = ComplexData.targetEntityHitPos;
        ComplexData.targetEntityHitPos = client.player.position();
        try {
            client.player.attack(stand);
            check(ComplexData.lastHitEntity == stand, "The last hit entity is " + ComplexData.lastHitEntity + " instead of the armor stand");
            client.player.attack(new Interaction(EntityTypes.INTERACTION, client.level));
            check(ComplexData.lastHitEntity == stand, "An interaction entity, which cannot be attacked, counts as hit");
        } finally {
            ComplexData.targetEntityHitPos = hitPosition;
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
        expectError("player:Nobody:nmae", ErrorType.UNKNOWN_PLAYER_METHOD, "nmae");
        expectError("item:main:durability.nmae", ErrorType.UNKNOWN_ITEM_METHOD, "durability.nmae");
        expectError("target_block_property:facing:nmae", ErrorType.UNKNOWN_BLOCK_PROPERTY_METHOD, "nmae");
    }

    private static void bossBars() {
        var boss = (BossEvent) AttributeHelpers.bossbars(false).getFirst();
        check(AttributeHelpers.getBossBar(boss.getId().toString()) == boss, "The boss bar was not found by its UUID");
        check(AttributeHelpers.getBossBar(BOSS) == boss, "The boss bar was not found by its name");
        expect("all_bossbars, \"{b:id}\"", "customhud:test");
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
        var options = Minecraft.getInstance().options;
        expect("setting:chatVisibility", "Shown");
        expect("setting:mainHand", "Right");
        expect("setting:renderClouds", options.cloudStatus().get().caption().getString());
        expect("setting:graphicsPreset", I18n.get(options.graphicsPreset().get().getKey()));
        expect("setting:inactivityFpsLimit", options.inactivityFpsLimit().get().caption().getString());
        expect("setting:prioritizeChunkUpdates", options.prioritizeChunkUpdates().get().caption().getString());
    }

    private static void sounds(Minecraft client) {
        var library = client.getSoundManager().soundEngine.library;
        int blocks = library.staticChannels.getMaxCount();
        int music = library.streamingChannels.getMaxCount();
        check(blocks != music, "Both sound pools hold " + blocks + " sounds");
        for (String name : new String[]{"max_sounds", "max_static_sounds"})
            expect(name, String.valueOf(blocks));
        expect("max_streaming_sounds", String.valueOf(music));

        List<Channel> playing = new ArrayList<>();
        try {
            do {
                playing.add(library.acquireChannel(Library.Pool.STATIC));
            } while (library.staticChannels.getUsedCount() == library.streamingChannels.getUsedCount());
            for (String name : new String[]{"sounds", "static_sounds"})
                expect(name, String.valueOf(library.staticChannels.getUsedCount()));
            expect("streaming_sounds", String.valueOf(library.streamingChannels.getUsedCount()));
        } finally {
            playing.forEach(library::releaseChannel);
        }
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
        check(!Errors.hasErrors("Single line"), profile + " has errors: " + Errors.getErrors("Single line"));
        check(actual.equals(expected), profile + ": expected " + expected + ", got " + actual);
    }

    private static HudElement value(String name) {
        return ValueChecks.value(Profile.create(name), name);
    }

    private static void expectError(String name, ErrorType type, String context) {
        Profile profile = Profile.create(name);
        VariableParser.parseElement("{" + name + "}", profile, 0, profile.enabled, new ListProviderSet());
        checkError("{" + name + "}", profile, "1", type, context);
    }

    private static void checkError(String source, Profile profile, String line, ErrorType type, String context) {
        var errors = Errors.getErrors(profile.name);
        check(errors.size() == 1 && errors.getFirst().line().equals(line) && errors.getFirst().type() == type && errors.getFirst().context().equals(context),
                source + ": expected " + type + " for " + context + " in line " + line + ", got " + errors);
    }

    private static void expect(String name, String expected) {
        expect(Profile.create(name), name, expected);
    }

    private static void expect(Profile profile, String name, String expected) {
        String actual = ValueChecks.value(profile, name).getString();
        check(actual.equals(expected), "{" + name + "}: expected " + expected + ", got " + actual);
    }
}
