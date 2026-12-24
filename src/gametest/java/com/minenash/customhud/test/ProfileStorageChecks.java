package com.minenash.customhud.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.minenash.customhud.ConfigManager;
import com.minenash.customhud.ProfileManager;
import com.minenash.customhud.data.Profile;
import com.minenash.customhud.data.Toggle;
import com.minenash.customhud.errors.ErrorType;
import com.minenash.customhud.errors.Errors;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Objects;
import java.util.Set;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class ProfileStorageChecks {
    private ProfileStorageChecks() {}

    static void run(ClientGameTestContext context) {
        context.runOnClient(client -> {
            unreadableProfile();
            selectionSurvivesDisabling();
            hideOnChat();
            toggleKeysSurviveRestarting();
            unknownKeysAreLeftUnbound();
            toggleStatesSurviveRestarting();
        });
        pressedToggleIsSaved(context);
    }

    private static void unreadableProfile() {
        String name = "Not UTF-8";
        Profile original = ProfileFixtures.parseText(name, "§aReadable");
        ProfileManager.add(original);
        try {
            Profile broken = ProfileFixtures.parseBytes(name, "§aUnreadable".getBytes(StandardCharsets.ISO_8859_1));
            check(broken != null, "A profile that is not UTF-8 was parsed as null");
            check(Errors.getErrors(name).size() == 1 && Errors.getErrors(name).getFirst().type() == ErrorType.IO,
                    "Unexpected errors for an unreadable profile: " + Errors.getErrors(name));
            check(Errors.getErrors(name).getFirst().source().equals(name + ".txt"),
                    "The error does not name the file: " + Errors.getErrors(name).getFirst().source());
            check(broken.keyBinding != null, "An unreadable profile has no key mapping");
            ProfileManager.replace(broken);
            ConfigManager.save();

            ProfileManager.replace(ProfileFixtures.parseText(name, "§aReadable again"));
            check(!Errors.hasErrors(name), "Errors remained after the profile was repaired");
        } finally {
            ProfileManager.getProfiles().removeIf(profile -> profile.name.equals(name));
        }
    }

    private static void selectionSurvivesDisabling() {
        Profile selected = ProfileManager.getProfiles().getLast();
        check(selected != ProfileManager.getProfiles().getFirst(), "This check needs at least two installed profiles");
        ProfileManager.setActive(selected);
        ProfileManager.enabled = false;
        try {
            ConfigManager.save();
            check(savedSelection().equals(selected.name), "Disabling the HUD saved the selection as '" + savedSelection() + "'");

            ProfileManager.getProfiles().clear();
            ProfileManager.setActive(null);
            ConfigManager.load();
            check(!ProfileManager.enabled, "The HUD was enabled by reloading the config");
            ProfileManager.enabled = true;
            check(ProfileManager.getActive().name.equals(selected.name),
                    "Restarting switched the profile to " + ProfileManager.getActive().name);
        } finally {
            ProfileManager.enabled = true;
            ProfileManager.setActive(null);
        }
    }

    private static void toggleKeysSurviveRestarting() {
        String name = "Saved toggles";
        InputConstants.Key key = InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_K);
        InputConstants.Key modifier = InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_LSHIFT);
        Toggle original = ProfileFixtures.install(name, "{toggle:show_coords}").toggles.get("show_coords");
        original.key.setKey(key);
        original.modifier.setKey(modifier);
        try {
            ConfigManager.save();
            checkRestoredToggle(name, key, modifier, "Restarting");

            Files.writeString(ConfigManager.CONFIG, Files.readString(ConfigManager.CONFIG)
                    .replace("\"name\": \"show_coords\"", "\"name\": \"show coords\""));
            checkRestoredToggle(name, key, modifier, "Updating from an older version");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            ProfileManager.remove(findProfile(name), true);
        }
    }

    private static void toggleStatesSurviveRestarting() {
        String name = "Saved toggles";
        String text = "{toggle:show_coords} {toggle:off} {toggle_key:keyboard.j}";
        String direct = Toggle.DIRECT_PREFIX + "key.keyboard.j";
        var original = ProfileFixtures.install(name, text).toggles;
        original.get("show_coords").key.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_K));
        original.get("off").key.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_L));
        original.get("show_coords").value = original.get(direct).value = true;
        try {
            ConfigManager.save();
            var restored = restart(name).toggles;
            check(restored.get("show_coords").getValue() && restored.get(direct).getValue() && !restored.get("off").getValue(),
                    "Restarting changed which toggles are on");

            JsonObject config = readConfig();
            savedEntry(config, "toggleBinds", "show_coords").add("value", JsonNull.INSTANCE);
            Files.writeString(ConfigManager.CONFIG, config.toString());
            restored = restart(name).toggles;
            check(!restored.get("show_coords").getValue() && restored.get(direct).getValue(), "A toggle without a saved state was not left off");

            ProfileFixtures.writeInstalled(name, "{toggle:show_coords} {toggle:off}");
            check(restart(name).toggles.keySet().equals(Set.of("show_coords", "off")),
                    "A removed key toggle came back: " + findProfile(name).toggles.keySet());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            ProfileManager.remove(findProfile(name), true);
        }
    }

    private static void pressedToggleIsSaved(ClientGameTestContext context) {
        String name = "Pressed toggle";
        context.setScreen(() -> null);
        context.runOnClient(client -> ProfileManager.setActive(ProfileFixtures.install(name, "{toggle_key:keyboard.j}")));
        try {
            context.getInput().pressKey(InputConstants.KEY_J);
            context.waitTicks(120);
            context.runOnClient(client -> check(restart(name).toggles.values().iterator().next().getValue(),
                    "Pressing a toggle did not save its state"));
        } finally {
            context.runOnClient(client -> {
                ProfileManager.remove(findProfile(name), true);
                ProfileManager.setActive(null);
            });
        }
    }

    private static void unknownKeysAreLeftUnbound() {
        String name = "Unknown keys";
        Profile original = ProfileFixtures.install(name, "{toggle:unknown_key} {toggle:no_key} {toggle:unknown_modifier} {toggle:impossible_modifier} {toggle_key:keyboard.j} {toggle:known}");
        original.cycle = false;
        for (Toggle toggle : original.toggles.values()) {
            toggle.key.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_K));
            toggle.modifier.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_LSHIFT));
        }
        String direct = Toggle.DIRECT_PREFIX + "key.keyboard.j";
        try {
            ConfigManager.save();
            JsonObject config = readConfig();
            savedEntry(config, "profiles", name).addProperty("key", "removed.86");
            savedEntry(config, "toggleBinds", "unknown_key").addProperty("key", "key.keyboard.removed");
            savedEntry(config, "toggleBinds", "no_key").addProperty("key", "key.keyboard");
            savedEntry(config, "toggleBinds", "unknown_modifier").addProperty("modifier", "key.keyboard.removed");
            savedEntry(config, "toggleBinds", "impossible_modifier").addProperty("modifier", "key.keyboard.9999");
            savedEntry(config, "toggleBinds", direct).addProperty("modifier", "removed.86");
            Files.writeString(ConfigManager.CONFIG, config.toString());

            Profile restored = restart(name);
            check(restored.keyBinding.isUnbound() && !restored.cycle, "An unknown profile key was not replaced by no key");
            for (var toggle : restored.toggles.entrySet())
                check(toggle.getValue().key.isUnbound() != toggle.getKey().equals("known"),
                        "The toggle '" + toggle.getKey() + "' has the key " + toggle.getValue().key.saveString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            ProfileManager.remove(findProfile(name), true);
        }
    }

    private static JsonObject readConfig() throws IOException {
        return JsonParser.parseString(Files.readString(ConfigManager.CONFIG)).getAsJsonObject();
    }

    private static JsonObject savedEntry(JsonObject config, String list, String name) {
        for (JsonElement entry : config.getAsJsonArray(list))
            if (entry.getAsJsonObject().get("name").getAsString().equals(name))
                return entry.getAsJsonObject();
        throw new AssertionError(name + " was not saved in " + list);
    }

    private static Profile restart(String profile) {
        ProfileManager.getProfiles().clear();
        ProfileManager.setActive(null);
        ConfigManager.load();
        return findProfile(profile);
    }

    private static void checkRestoredToggle(String profile, InputConstants.Key key, InputConstants.Key modifier, String action) {
        var toggles = restart(profile).toggles;
        check(toggles.keySet().equals(Set.of("show_coords")), action + " left the toggles " + toggles.keySet());
        Toggle toggle = toggles.get("show_coords");
        check(toggle.key.key.equals(key) && toggle.modifier.key.equals(modifier),
                action + " changed the toggle key to " + toggle.modifier.saveString() + " + " + toggle.key.saveString());
    }

    private static Profile findProfile(String name) {
        return Objects.requireNonNull(ProfileManager.find(name), name);
    }

    private static String savedSelection() {
        try {
            return JsonParser.parseString(Files.readString(ConfigManager.CONFIG)).getAsJsonObject()
                    .get("activeProfileName").getAsString();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void hideOnChat() {
        check(hidesOnChat("==section:topleft,,,true=="), "Hide on chat was ignored without a y offset");
        check(hidesOnChat("==section:topleft,0,0,true=="), "Hide on chat was ignored with a y offset");
        check(!hidesOnChat("==section:topleft,0,0,false=="), "Hide on chat was enabled by 'false'");
        check(!hidesOnChat("==section:topleft=="), "Hide on chat was enabled by default");
    }

    private static boolean hidesOnChat(String header) {
        return ProfileFixtures.parseText("Section options", header + "\nText").sections.getFirst().hideOnChat;
    }
}
