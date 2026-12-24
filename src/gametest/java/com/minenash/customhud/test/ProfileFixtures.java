package com.minenash.customhud.test;

import com.minenash.customhud.CustomHud;
import com.minenash.customhud.ProfileManager;
import com.minenash.customhud.data.Profile;
import com.minenash.customhud.errors.Errors;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileSystems;
import java.nio.file.StandardOpenOption;
import java.nio.file.StandardWatchEventKinds;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

final class ProfileFixtures {
    private ProfileFixtures() {}

    static Map<String, Profile> load() {
        try {
            return loadProfiles();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void report(String message) {
        try {
            Files.writeString(FabricLoader.getInstance().getGameDir().resolve("hud-test-results.txt"),
                    message + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Map<String, Profile> loadProfiles() throws IOException {
        Map<String, Profile> profiles = new LinkedHashMap<>();
        Path fixtures = FabricLoader.getInstance().getModContainer("custom_hud_tests")
                .orElseThrow().findPath("profiles").orElseThrow();
        try (var paths = Files.list(fixtures)) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".txt")).sorted().toList()) {
                Profile profile = parse(path);
                profiles.put(profile.name, profile);
            }
        }
        check(profiles.size() == 13, "Expected thirteen profile fixtures, got " + profiles.keySet());

        Path examples = FabricLoader.getInstance().getModContainer("custom_hud")
                .orElseThrow().findPath("assets/custom_hud/profiles").orElseThrow();
        try (var paths = Files.list(examples)) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".txt")).sorted().toList()) {
                Profile example = parse(path);
                profiles.put("Bundled - " + example.name, example);
            }
        }
        return profiles;
    }

    private static Profile parse(Path path) {
        String name = path.getFileName().toString().replaceFirst("\\.txt$", "");
        Profile profile = Profile.parseProfile(path, name);
        check(profile != null && !Errors.hasErrors(name), name + ": " + Errors.getErrors(name));
        check(!profile.sections.isEmpty(), name + " has no sections");
        return profile;
    }

    static void stopWatchingProfiles() {
        try {
            CustomHud.profileWatcher.close();
            CustomHud.profileWatcher = FileSystems.getDefault().newWatchService();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void watchProfiles() {
        stopWatchingProfiles();
        try {
            CustomHud.PROFILE_FOLDER.register(CustomHud.profileWatcher, StandardWatchEventKinds.ENTRY_CREATE,
                    StandardWatchEventKinds.ENTRY_MODIFY, StandardWatchEventKinds.ENTRY_DELETE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Profile install(String name, String text) {
        writeInstalled(name, text);
        Profile profile = Profile.parseProfile(installedPath(name), name);
        ProfileManager.add(profile);
        return profile;
    }

    static void writeInstalled(String name, String text) {
        try {
            Files.writeString(installedPath(name), text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Path installedPath(String name) {
        return CustomHud.PROFILE_FOLDER.resolve(name + ".txt");
    }

    static String fixtureText(String name) {
        try {
            return Files.readString(FabricLoader.getInstance().getModContainer("custom_hud_tests")
                    .orElseThrow().findPath("profiles/" + name + ".txt").orElseThrow());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Profile parseText(String name, String text) {
        return parseBytes(name, text.getBytes(StandardCharsets.UTF_8));
    }

    static Profile parseBytes(String name, byte[] content) {
        try {
            Path directory = Files.createTempDirectory("customhud-test");
            Path file = directory.resolve(name + ".txt");
            try {
                Files.write(file, content);
                return Profile.parseProfile(file, name);
            } finally {
                Files.deleteIfExists(file);
                Files.delete(directory);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void check(boolean condition, String message) {
        if (!condition)
            throw new AssertionError(message);
    }
}
