package com.minenash.customhud;

import com.minenash.customhud.data.Profile;
import com.minenash.customhud.data.Toggle;
import com.minenash.customhud.errors.Errors;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static com.minenash.customhud.CustomHud.CLIENT;

public class ProfileManager {

    private static final List<Profile> profiles = new ArrayList<>();
    private static final Set<String> createdInGame = new HashSet<>();
    private static Profile active = null;
    public static boolean enabled = true;


    public static Profile getActive() {
        return enabled ? getSelected() : null;
    }

    public static Profile getSelected() {
        fallback();
        return active;
    }

    public static Profile setActive(Profile active) {
        return ProfileManager.active = active;
    }

    public static void add(Profile profile) {
        profiles.add(profile);
    }

    public static void remove(Profile profile, boolean deleteFile) {
        if (active == profile)
            active = null;
        profiles.remove(profile);

        if (deleteFile) {
            try {
                Files.delete(CustomHud.PROFILE_FOLDER.resolve(profile.name + ".txt"));
            }
            catch (Exception e) {
                CustomHud.LOGGER.error("Couldn't delete profile, IO Error");
            }
        }
    }

    public static void replace(Profile profile) {
        for (int i = 0; i < profiles.size(); i++) {
            Profile p = profiles.get(i);
            if (p.name.equals(profile.name)) {
                profile.cycle = p.cycle;
                profile.keyBinding = p.keyBinding;

                for (var entry : p.toggles.entrySet()) {
                    Toggle t = entry.getValue();
                    if (!t.direct && !t.key.isUnbound() && !profile.toggles.containsKey(entry.getKey())) {
                        entry.getValue().inProfile = false;
                        profile.toggles.put(entry.getKey(), t);
                    }

                    Toggle tt = profile.toggles.get(entry.getKey());
                    if (tt != null) {
                        Toggle oldT = entry.getValue();
                        tt.value = oldT.getValue();
                        tt.key = oldT.key;
                        tt.modifier = oldT.modifier;
                    }
                }

                profiles.set(i, profile);
                if (p == active)
                    active = profile;
                ConfigManager.save();
                return;
            }
        }
    }

    public static Profile find(String name) {
        for (Profile profile : profiles)
            if (profile.name.equals(name))
                return profile;
        return null;
    }

    // On macOS and Windows, a path in other case also leads to the file, so only the folder's own list tells its real name.
    public static boolean hasFile(String name) {
        try (Stream<Path> files = Files.list(CustomHud.PROFILE_FOLDER)) {
            return files.anyMatch(file -> file.getFileName().toString().equals(name + ".txt"));
        } catch (IOException e) {
            CustomHud.LOGGER.catching(e);
            return true;
        }
    }

    public static boolean consumeCreatedInGame(String name) {
        return createdInGame.remove(name);
    }

    public static void fallback() {
        if (active == null && !profiles.isEmpty())
            active = profiles.get(0);
    }

//    public static final String openTooltipStr = MinecraftClient.IS_SYSTEM_MAC ?
//            "Open in your text editor" :
//            "Open in your text editor\n\nNot opening? Shift-click to edit using the backup editor";
    public static final String openTooltipStr = "Open in your text editor";
    public static final Tooltip openTooltip = Tooltip.create(Component.literal(openTooltipStr));
    public static void open(Profile profile) {
        if (profile != null)
//            if (Screen.hasShiftDown() && !MinecraftClient.IS_SYSTEM_MAC)
//                EditorWindow.open(profile);
//            else
                new Thread(() -> Util.getPlatform().openFile(CustomHud.PROFILE_FOLDER.resolve(profile.name + ".txt").toFile())).start();

    }

    public static List<Profile> getProfiles() {
        return profiles;
    }

    public static void reorder(List<Profile> order, boolean save) {
        List<String> names = order.stream().map(p -> p.name).toList();
        profiles.sort(Comparator.comparingInt(p -> names.contains(p.name) ? names.indexOf(p.name) : names.size()));
        if (save)
            ConfigManager.save();
    }

    public static void rename(Profile profile, String name) {
        Path oldPath = CustomHud.PROFILE_FOLDER.resolve(profile.name + ".txt");
        try {
            Path newPath = CustomHud.PROFILE_FOLDER.resolve(name + ".txt");
            Files.move(oldPath, newPath);
            // On macOS and Windows, a normal move to the same name in other case succeeds without renaming the file.
            if (!hasFile(name))
                Files.move(oldPath, newPath, StandardCopyOption.ATOMIC_MOVE);
            Errors.moveErrors(profile.name, name);
            profile.name = name;
            createdInGame.add(name);
            ConfigManager.save();
        } catch (IOException e) {
            CustomHud.LOGGER.error("Can't rename profile, IO Exception");
            CustomHud.LOGGER.catching(e);
            CLIENT.gui.toastManager().addToast(new SystemToast(SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.literal("§cUnable to Rename Profile"),
                    Component.literal("§eIO Exception")
            ));
        }
    }

    public static Profile createBlank() {
        var profiles = ProfileManager.getProfiles().stream().map(p -> p.name).toList();
        String name;
        int index = 1;
        while (true) {
            name = "New Profile " + index;
            if (!profiles.contains(name))
                break;
            index++;
        }
        Profile p = Profile.create(name);
        try {
            Path path = CustomHud.PROFILE_FOLDER.resolve(name + ".txt");
            Files.createFile(path);
            createdInGame.add(name);
            p.updatedDateTime = Profile.lastModified(path);
        }
        catch (Exception e) {
            CustomHud.LOGGER.error("Can't create profile file, IO Error");
            return null;
        }

        ProfileManager.add(p);
        return p;
    }

    public static void cycle() {
        int index = profiles.indexOf(active);
        for (int i = index+1; i < profiles.size(); i++) {
            Profile p = profiles.get(i);
            if (p.cycle) {
                setActive(p);
                return;
            }
        }
        for (int i = 0; i <= index; i++) {
            Profile p = profiles.get(i);
            if (p.cycle) {
                setActive(p);
                return;
            }
        }
    }

}
