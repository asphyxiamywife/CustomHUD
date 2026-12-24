package com.minenash.customhud.test;

import com.google.gson.JsonParser;
import com.minenash.customhud.ConfigManager;
import com.minenash.customhud.ProfileManager;
import com.minenash.customhud.data.Profile;
import com.minenash.customhud.errors.ErrorType;
import com.minenash.customhud.errors.Errors;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class ProfileStorageChecks {
    private ProfileStorageChecks() {}

    static void run(ClientGameTestContext context) {
        context.runOnClient(client -> {
            unreadableProfile();
            selectionSurvivesDisabling();
            hideOnChat();
        });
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
