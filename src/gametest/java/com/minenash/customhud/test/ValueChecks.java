package com.minenash.customhud.test;

import com.minenash.customhud.ProfileManager;
import com.minenash.customhud.VariableParser;
import com.minenash.customhud.HudElements.icon.IconElement;
import com.minenash.customhud.HudElements.interfaces.HudElement;
import com.minenash.customhud.HudElements.list.AttributeFunctions;
import com.minenash.customhud.HudElements.list.ListProviderSet;
import com.minenash.customhud.HudElements.supplier.IntegerSuppliers;
import com.minenash.customhud.complex.ComplexData;
import com.minenash.customhud.complex.MusicAndRecordTracker;
import com.minenash.customhud.complex.SubtitleTracker;
import com.minenash.customhud.data.Profile;
import com.minenash.customhud.errors.Errors;
import com.minenash.customhud.render.RenderPiece;
import com.minenash.customhud.test.mixin.OptionInstanceAccessor;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.debugchart.LocalSampleLogger;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.block.LevelEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Logger;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class ValueChecks {
    private ValueChecks() {}

    static void run(ClientGameTestContext context, TestSingleplayerContext world, Map<String, Profile> profiles) {
        Profile player = profiles.get("HUD Test 09 - Player Values");
        context.runOnClient(client -> ProfileManager.setActive(player));
        context.waitTicks(3);
        context.runOnClient(client -> {
            number(player, "health", client.player.getHealth());
            number(player, "max_health", client.player.getMaxHealth());
            number(player, "food", client.player.getFoodData().getFoodLevel());
            number(player, "armor", client.player.getArmorValue());
            number(player, "xp_level", client.player.experienceLevel);
            number(player, "air", 20);
            number(player, "x", client.player.getX());
            number(player, "y", client.player.getY());
            number(player, "z", client.player.getZ());
            check(value(player, "singleplayer").getBoolean(), "Singleplayer value is false");
            check(value(player, "survival").getBoolean(), "Survival value is false");
            check(!value(player, "creative").getBoolean(), "Creative value is true in survival");
            check(value(player, "username").getString().equals(client.getUser().getName()), "Username mismatch");
            check(!value(player, "item:main").getString().isBlank(), "Held item value is empty");
        });
        context.runOnClient(client -> {
            graphicsMode(player, client);
            twelveHourClock();
            check(value(player, "upload_queue").getString().equals("-"), "The upload queue is shown although it cannot be measured");
            elytraPitchHelperListener();
            itemCounts(player, client);
            metrics();
            musicDiscs(client);
            subtitles(client);
        });
        world.getServer().runOnServer(server -> world.getConnection().getServerPlayer().setHealth(14));
        context.waitTicks(2);
        world.getConnection().waitForClientboundPackets();
        context.waitFor(client -> client.player.getHealth() == 14);
        context.runOnClient(client -> number(player, "health", 14));
        context.takeScreenshot("values_player_health_changed");

        Profile target = profiles.get("HUD Test 10 - Targets");
        context.runOnClient(client -> ProfileManager.setActive(target));
        world.getServer().runCommand("execute at @p run setblock ~2 ~1 ~4 minecraft:oak_log[axis=x]");
        context.waitTick();
        world.getConnection().waitForClientboundPackets();
        context.getInput().lookAt(context.computeOnClient(client -> client.player.blockPosition().offset(2, 1, 4)));
        context.waitTicks(3);
        context.runOnClient(client -> {
            ComplexData.update(target);
            check(value(target, "target_block_id").getString().equals("minecraft:oak_log"), "Target block did not update");
        });
        context.takeScreenshot("values_target_block_properties");
        world.getServer().runCommand("execute at @p run setblock ~2 ~1 ~4 minecraft:water");
        context.waitTick();
        world.getConnection().waitForClientboundPackets();
        context.waitTicks(3);
        context.runOnClient(client -> {
            ComplexData.update(target);
            check(value(target, "target_fluid_id").getString().equals("minecraft:water"), "Target fluid did not update");
        });
        context.takeScreenshot("values_target_fluid");
        world.getServer().runCommand("execute at @p run fill ~-8 ~ ~-4 ~12 ~2 ~12 minecraft:air replace minecraft:water");
        world.getServer().runCommand("execute at @p run setblock ~2 ~1 ~4 minecraft:oak_log[axis=x]");
        context.waitTick();
        world.getConnection().waitForClientboundPackets();
        context.runOnClient(client -> ProfileFixtures.report("PASS: evaluated player/world values, graphics mode, 12-hour clock, item counts, music discs, subtitles, live health update, target block/fluid and property list"));
    }

    private static void graphicsMode(Profile profile, Minecraft client) {
        GraphicsPreset original = client.options.graphicsPreset().get();
        var option = (OptionInstanceAccessor) (Object) client.options.graphicsPreset();
        try {
            for (GraphicsPreset preset : GraphicsPreset.values()) {
                option.customhud$setValueSilently(preset);
                HudElement mode = value(profile, "graphics_mode");
                check(mode.getString().equals(preset.getSerializedName()),
                        "graphics_mode: expected " + preset.getSerializedName() + ", got " + mode.getString());
                number(profile, "graphics_mode", preset.ordinal());
            }
        } finally {
            option.customhud$setValueSilently(original);
        }
    }

    private static void twelveHourClock() {
        int[] hours = {0, 1, 11, 12, 13, 23};
        int[] expected = {12, 1, 11, 12, 1, 11};
        for (int i = 0; i < hours.length; i++)
            check(IntegerSuppliers.toTwelveHour(hours[i]) == expected[i],
                    hours[i] + ":00 is shown as " + IntegerSuppliers.toTwelveHour(hours[i]));
    }

    private static void elytraPitchHelperListener() {
        boolean listening = ((Logger) LogManager.getRootLogger()).getAppenders().containsKey("CustomHudInProcessRecords");
        check(listening == FabricLoader.getInstance().isModLoaded("elytrapitchhelper"),
                listening ? "Every log record is inspected without Elytra Pitch Helper" : "Elytra Pitch Helper is not tracked");
    }

    private static void itemCounts(Profile profile, Minecraft client) {
        for (String icon : List.of("itemcount_icon:minecraft:cobblestone", "item:h1:icon -rich")) {
            var state = new GuiRenderState();
            var element = (IconElement) value(profile, icon);
            element.extractRenderState(new GuiGraphicsExtractor(client, state, 0, 0),
                    new RenderPiece(element, null, 0, 0, 0xFFFFFFFF, 0, false, false));
            int[] texts = {0};
            state.forEachText(text -> texts[0]++);
            check(texts[0] == 1, "{" + icon + "} drew " + texts[0] + " item counts");
        }
    }

    private static void metrics() {
        var log = new LocalSampleLogger(1);
        for (int sample = 1; sample <= 2; sample++)
            log.logSample(sample * 50_000_000L);
        checkMetrics(log, 75, 50, 100, 2);
        for (int sample = 1; sample <= 300; sample++)
            log.logSample(sample * 1_000_000L);
        checkMetrics(log, 240.5, 181, 300, 120);
        double[] tps = new double[4];
        ComplexData.processTPSLog(log, tps);
        check(Math.abs(tps[1] - 1000 / 300.0) < 0.001 && tps[3] == 120, "The latest ticks give " + Arrays.toString(tps) + " TPS");
    }

    private static void checkMetrics(LocalSampleLogger log, double... expected) {
        double[] actual = new double[4];
        ComplexData.processLog(log, 0.000001, 120, actual);
        for (int i = 0; i < expected.length; i++)
            check(Math.abs(actual[i] - expected[i]) < 0.001,
                    "Average, minimum, maximum and count are " + Arrays.toString(actual) + " instead of " + Arrays.toString(expected));
    }

    private static void musicDiscs(Minecraft client) {
        var songs = client.level.registryAccess().lookupOrThrow(Registries.JUKEBOX_SONG);
        BlockPos jukebox = client.player.blockPosition();
        MusicAndRecordTracker.records.clear();
        try {
            MultiplayerProbe.run(() -> songs.listElements().forEach(song -> {
                client.level.levelEvent(LevelEvent.SOUND_PLAY_JUKEBOX_SONG, jukebox, songs.getId(song.value()));
                ItemStack icon = MusicAndRecordTracker.records.getLast().icon;
                check(JukeboxSong.fromStack(icon).flatMap(Holder::unwrapKey).equals(song.unwrapKey()),
                        song.key().identifier() + " has the icon " + icon + " in multiplayer");
            }));
        } finally {
            client.level.levelEvent(LevelEvent.SOUND_STOP_JUKEBOX_SONG, jukebox, 0);
            MusicAndRecordTracker.records.clear();
        }
    }

    private static void subtitles(Minecraft client) {
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.getValue(Identifier.parse("minecraft:entity.cow.ambient"));
        SubtitleTracker.INSTANCE.setEnable(true);
        try {
            client.getSoundManager().play(SimpleSoundInstance.forPreview(sound, SoundSource.NEUTRAL, 1));
            check(SubtitleTracker.INSTANCE.entries.size() == 1,
                    "Expected one tracked subtitle, got " + SubtitleTracker.INSTANCE.entries.size());
            var subtitle = SubtitleTracker.INSTANCE.entries.getFirst();
            double total = AttributeFunctions.SUBTITLE_AGE.apply(subtitle).doubleValue() + AttributeFunctions.SUBTITLE_TIME.apply(subtitle).doubleValue();
            double shown = 3 * client.options.notificationDisplayTime().get();
            check(Math.abs(total - shown) < 0.1, "The age and the time left of a subtitle add up to " + total + " instead of " + shown + " seconds");
        } finally {
            SubtitleTracker.INSTANCE.setEnable(false);
            SubtitleTracker.INSTANCE.entries.clear();
        }
    }

    static HudElement value(Profile profile, String name) {
        HudElement value = VariableParser.parseElement("{" + name + "}", profile, 0, profile.enabled, new ListProviderSet());
        check(value != null && !Errors.hasErrors(profile.name), "Invalid value " + name + ": " + Errors.getErrors(profile.name));
        return value;
    }

    private static void number(Profile profile, String name, double expected) {
        Number actual = value(profile, name).getNumber();
        check(actual != null && Math.abs(actual.doubleValue() - expected) < 0.001,
                name + ": expected " + expected + ", got " + actual);
    }
}
