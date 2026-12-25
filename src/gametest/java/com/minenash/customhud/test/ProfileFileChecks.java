package com.minenash.customhud.test;

import com.minenash.customhud.CustomHud;
import com.minenash.customhud.ProfileManager;
import com.minenash.customhud.data.Profile;
import com.minenash.customhud.errors.Errors;
import com.minenash.customhud.gui.ErrorsScreen;
import com.minenash.customhud.gui.NewConfigScreen;
import com.minenash.customhud.gui.TogglesScreen;
import com.minenash.customhud.gui.profiles_widget.LineEntry;
import com.minenash.customhud.gui.profiles_widget.ProfileLineEntry;
import com.minenash.customhud.gui.profiles_widget.ProfileLinesWidget;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.screens.Screen;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.WatchService;
import java.nio.file.attribute.FileTime;
import java.util.List;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class ProfileFileChecks {
    private static final int WATCHER_TIMEOUT = 1200;
    private static final FileTime SAME_TIME = FileTime.fromMillis(1_700_000_000_000L);

    private ProfileFileChecks() {}

    static void run(ClientGameTestContext context) {
        context.runOnClient(client -> {
            renamingToTakenName();
            openingTheListKeepsLongNames();
        });
        reloadingResourcesUpdatesOpenScreens(context);
        playingWithoutAWatcher(context);
        context.runOnClient(client -> ProfileFixtures.watchProfiles());
        try {
            deletedBeforeBeingNoticed(context);
            replacedByAnotherFile(context);
            createdInGame(context);
            openListFollowsTheFolder(context);
            changingTheCaseOfAName(context);
            typingANewName(context);
            refreshingWhileTyping(context);
            openScreensKeepTheirProfile(context);
        } finally {
            context.runOnClient(client -> ProfileFixtures.stopWatchingProfiles());
        }
    }

    private static void renamingToTakenName() {
        Profile first = ProfileFixtures.install("Rename first", "{not_a_variable}");
        Profile second = ProfileFixtures.install("Rename second", "Second");
        try {
            var list = new ProfileLinesWidget(new NewConfigScreen(null), 30, 200);
            ProfileLineEntry line = lineOf(list, first);
            line.editName.setValue(second.name);
            list.update();
            check(first.name.equals("Rename first") && line.editName.getValue().equals(first.name),
                    "After a failed rename the profile is '" + first.name + "' and shown as '" + line.editName.getValue() + "'");
            check(Errors.hasErrors(first.name) && !Errors.hasErrors(second.name), "A failed rename moved the errors");

            line.editName.setValue("Rename fourth");
            list.update();
            check(Errors.hasErrors(first.name) && !Errors.hasErrors("Rename first"),
                    "The errors of '" + first.name + "' were not renamed with it");
            ProfileManager.rename(first, "Rename first");
            ProfileManager.remove(first, true);
            check(!exists("Rename first") && exists("Rename second"), "Deleting one profile removed the file of another");

            line = lineOf(list, second);
            line.editName.setValue("Rename third");
            list.update();
            check(second.name.equals("Rename third") && exists("Rename third") && !exists("Rename second"),
                    "Renaming to a free name did not move the file");
        } finally {
            removeAll("Rename ");
        }
    }

    private static void openingTheListKeepsLongNames() {
        String name = "Rename - a name that is longer than thirty-two characters";
        Profile profile = ProfileFixtures.install(name, "Text");
        try {
            new ProfileLinesWidget(new NewConfigScreen(null), 30, 200).update();
            check(profile.name.equals(name) && exists(name), "Opening the profile list renamed the profile to '" + profile.name + "'");
        } finally {
            removeAll("Rename ");
        }
    }

    private static void reloadingResourcesUpdatesOpenScreens(ClientGameTestContext context) {
        try {
            for (boolean errors : new boolean[]{false, true}) {
                context.setScreen(() -> {
                    Profile profile = ProfileFixtures.install("Watched reload", "{toggle:one}");
                    return errors ? new ErrorsScreen(null, profile) : new TogglesScreen(null, profile);
                });
                context.runOnClient(client -> {
                    int size = rows(client.gui.screen());
                    if (client.gui.screen() instanceof TogglesScreen screen)
                        screen.selectedKeybind = ProfileManager.find("Watched reload").toggles.get("one").key;
                    ProfileFixtures.writeInstalled("Watched reload", "{toggle:one} {toggle:two} {not_a_variable} {nor_is_this}");
                    CustomHud.resourceTriggeredReload();
                    check(rows(client.gui.screen()) > size, "Reloading resources did not update " + client.gui.screen());
                    check(!(client.gui.screen() instanceof TogglesScreen screen) || screen.selectedKeybind == null, "A key is still being chosen after its row was replaced");
                    removeAll("Watched ");
                });
            }
            context.runOnClient(client -> ProfileFixtures.install("Watched reload", "Text"));
            context.setScreen(() -> new NewConfigScreen(null));
            context.runOnClient(client -> {
                var screen = (NewConfigScreen) client.gui.screen();
                screen.selectedKeybind = ProfileManager.find("Watched reload").keyBinding;
                CustomHud.resourceTriggeredReload();
                lineOf(listOf(screen), ProfileManager.find("Watched reload"));
                check(screen.selectedKeybind == null, "A profile key is still being chosen after its row was replaced");
            });
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(client -> removeAll("Watched "));
        }
    }

    private static void playingWithoutAWatcher(ClientGameTestContext context) {
        WatchService watcher = context.computeOnClient(client -> {
            WatchService previous = CustomHud.profileWatcher;
            CustomHud.profileWatcher = null;
            return previous;
        });
        context.waitTicks(2);
        context.runOnClient(client -> CustomHud.profileWatcher = watcher);
    }

    private static void changingTheCaseOfAName(ClientGameTestContext context) {
        context.runOnClient(client -> ProfileManager.rename(ProfileFixtures.install("Watched case", "Text"), "Watched CASE"));
        addProfile(context, "Watched marker");
        context.runOnClient(client -> {
            checkProfiles("Watched CASE", "Watched marker");
            rename("Watched CASE", "Watched case");
        });
        context.waitFor(client -> ProfileManager.find("Watched case") != null && ProfileManager.find("Watched CASE") == null, WATCHER_TIMEOUT);
        context.runOnClient(client -> {
            checkProfiles("Watched case", "Watched marker");
            removeAll("Watched ");
        });
    }

    private static void typingANewName(ClientGameTestContext context) {
        context.runOnClient(client -> ProfileManager.setActive(ProfileFixtures.install("Watched name", "Text")));
        context.setScreen(() -> new NewConfigScreen(null));
        try {
            context.runOnClient(client -> focusName(client.gui.screen()));
            addProfile(context, "Watched before typing");
            context.runOnClient(client -> {
                checkName(client.gui.screen(), "Watched name", true);
                activeLine(client.gui.screen()).editName.setValue("Watched half");
                activeLine(client.gui.screen()).editName.moveCursorTo(4, false);
            });
            context.getInput().pressKey(InputConstants.KEY_B);
            context.waitTick();
            context.runOnClient(client -> check(client.gui.screen() instanceof NewConfigScreen, "Pressing B while renaming a profile opened " + client.gui.screen()));
            addProfile(context, "Watched while typing");
            context.runOnClient(client -> {
                checkName(client.gui.screen(), "Watched half", true);
                int cursor = activeLine(client.gui.screen()).editName.getCursorPosition();
                check(cursor == 4, "After another profile appeared, the cursor is at " + cursor);
                activeLine(client.gui.screen()).editName.setFocused(false);
            });
            context.getInput().pressKey(InputConstants.KEY_B);
            context.waitTick();
            context.runOnClient(client -> check(client.gui.screen() instanceof ErrorsScreen, "Pressing B did not open the errors"));
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(client -> {
                ProfileManager.setActive(null);
                removeAll("Watched ");
            });
        }
    }

    private static void refreshingWhileTyping(ClientGameTestContext context) {
        Profile other = context.computeOnClient(client -> {
            ProfileManager.setActive(ProfileFixtures.install("Watched name", "Text"));
            return ProfileFixtures.install("Watched other", "Text");
        });
        context.setScreen(() -> new NewConfigScreen(null));
        try {
            context.runOnClient(client -> {
                var screen = (NewConfigScreen) client.gui.screen();
                lineOf(listOf(screen), other).editName.setValue("Watched other half");
                focusName(screen);
                activeLine(screen).editName.setValue("Watched half");
                screen.refresh();
                checkName(screen, "Watched half", true);
                String otherName = lineOf(listOf(screen), other).editName.getValue();
                check(otherName.equals("Watched other half"), "The other name being typed became '" + otherName + "'");

                ProfileManager.remove(ProfileManager.getActive(), true);
                screen.refresh();
                ProfileManager.setActive(ProfileFixtures.install("Watched name", "Another profile"));
                screen.refresh();
                checkName(screen, "Watched name", false);
            });
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(client -> {
                ProfileManager.setActive(null);
                removeAll("Watched ");
            });
        }
    }

    private static void deletedBeforeBeingNoticed(ClientGameTestContext context) {
        context.runOnClient(client -> {
            ProfileFixtures.writeInstalled("Watched temporary", "Text");
            delete("Watched temporary");
            ProfileFixtures.writeInstalled("Watched", "Before");
            setModified(ProfileFixtures.installedPath("Watched"));
        });
        context.waitFor(client -> ProfileManager.find("Watched") != null, WATCHER_TIMEOUT);
        context.runOnClient(client -> check(ProfileManager.find("Watched temporary") == null && !exists("Watched temporary"),
                "A deleted profile came back"));
    }

    private static void replacedByAnotherFile(ClientGameTestContext context) {
        context.waitTicks(20);
        Profile before = context.computeOnClient(client -> {
            replaceFile("Watched", "After {toggle:replaced}");
            return ProfileManager.find("Watched");
        });
        context.waitFor(client -> ProfileManager.find("Watched") != before, WATCHER_TIMEOUT);
        context.runOnClient(client -> {
            Profile after = ProfileManager.find("Watched");
            check(after != null && after.toggles.containsKey("replaced") && after.keyBinding == before.keyBinding,
                    "Replacing the file did not update the profile");
            delete("Watched");
        });
        context.waitFor(client -> ProfileManager.find("Watched") == null, WATCHER_TIMEOUT);
    }

    private static void createdInGame(ClientGameTestContext context) {
        Profile created = context.computeOnClient(client -> ProfileManager.createBlank());
        context.runOnClient(client -> ProfileFixtures.writeInstalled("Watched last", "Text"));
        context.waitFor(client -> ProfileManager.find("Watched last") != null, WATCHER_TIMEOUT);
        context.runOnClient(client -> {
            check(ProfileManager.find(created.name) == created, "A profile created in game was reloaded without being edited");
            ProfileManager.rename(created, "Watched renamed");
            ProfileFixtures.writeInstalled("Watched after renaming", "Text");
        });
        context.waitFor(client -> ProfileManager.find("Watched after renaming") != null, WATCHER_TIMEOUT);
        context.runOnClient(client -> {
            check(ProfileManager.find("Watched renamed") == created, "A profile renamed in game was reloaded without being edited");
            replaceFile("Watched renamed", "Edited");
        });
        context.waitFor(client -> ProfileManager.find("Watched renamed") != created, WATCHER_TIMEOUT);
        context.runOnClient(client -> removeAll("Watched "));
    }

    private static void openListFollowsTheFolder(ClientGameTestContext context) {
        context.setScreen(() -> new NewConfigScreen(null));
        try {
            context.runOnClient(client -> {
                for (String name : new String[]{"Watched one", "Watched two", "Watched three"})
                    ProfileFixtures.writeInstalled(name, "Text");
            });
            context.waitFor(client -> ProfileManager.find("Watched three") != null, WATCHER_TIMEOUT);
            context.waitFor(client -> listed(client.gui.screen()).containsAll(List.of("Watched one", "Watched two", "Watched three")));
            context.runOnClient(client -> {
                var screen = (NewConfigScreen) client.gui.screen();
                screen.mode = NewConfigScreen.Mode.REORDER;
                ProfileLinesWidget list = listOf(screen);
                list.move(lineOf(list, ProfileManager.find("Watched three")), -100);
                delete("Watched two");
            });
            context.waitFor(client -> ProfileManager.find("Watched two") == null, WATCHER_TIMEOUT);
            context.runOnClient(client -> {
                check(!listed(client.gui.screen()).contains("Watched two"), "A deleted profile is still listed");
                check(listed(client.gui.screen()).getFirst().equals("Watched three"), "Deleting a profile reset the new order to " + listed(client.gui.screen()));
                listOf(client.gui.screen()).doneMoving();
                check(ProfileManager.find("Watched two") == null, "Reordering brought a deleted profile back");
                check(ProfileManager.getProfiles().getFirst().name.equals("Watched three"), "The new order was not applied");
            });
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(client -> removeAll("Watched "));
        }
    }

    private static void openScreensKeepTheirProfile(ClientGameTestContext context) {
        context.runOnClient(client -> {
            ProfileFixtures.writeInstalled("Watched open", "{toggle:one}");
            ProfileFixtures.writeInstalled("Watched other", "Text");
        });
        context.waitFor(client -> ProfileManager.find("Watched open") != null && ProfileManager.find("Watched other") != null, WATCHER_TIMEOUT);
        try {
            for (boolean errors : new boolean[]{false, true}) {
                Profile open = context.computeOnClient(client -> ProfileManager.find("Watched open"));
                context.setScreen(() -> errors ? new ErrorsScreen(null, open) : new TogglesScreen(null, open));
                int size = context.computeOnClient(client -> rows(client.gui.screen()));
                int widgets = context.computeOnClient(client -> client.gui.screen().renderables.size());

                Profile other = context.computeOnClient(client -> {
                    ProfileFixtures.writeInstalled("Watched other", "{toggle:one} {toggle:two} {not_a_variable}");
                    return ProfileManager.find("Watched other");
                });
                context.waitFor(client -> ProfileManager.find("Watched other") != other, WATCHER_TIMEOUT);
                context.runOnClient(client -> {
                    check(rows(client.gui.screen()) == size, "Editing one profile changed what is shown for another");
                    ProfileFixtures.writeInstalled("Watched open", "{toggle:one} {toggle:two} {not_a_variable}" + (errors ? " {nor_is_this}" : ""));
                });
                context.waitFor(client -> ProfileManager.find("Watched open") != open, WATCHER_TIMEOUT);
                context.runOnClient(client -> {
                    check(rows(client.gui.screen()) > size, "Editing the shown profile did not update its screen");
                    check(client.gui.screen().renderables.size() == widgets,
                            "Updating the screen changed it from " + widgets + " to " + client.gui.screen().renderables.size() + " widgets");
                });
            }
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(client -> removeAll("Watched "));
        }
    }

    private static int rows(Screen screen) {
        for (var child : screen.children())
            if (child instanceof AbstractSelectionList<?> list)
                return list.children().size();
        throw new AssertionError(screen + " has no list");
    }

    private static ProfileLinesWidget listOf(Screen screen) {
        for (var child : screen.children())
            if (child instanceof ProfileLinesWidget list)
                return list;
        throw new AssertionError(screen + " has no profile list");
    }

    private static List<String> listed(Screen screen) {
        return listOf(screen).children().stream()
                .filter(ProfileLineEntry.class::isInstance).map(line -> ((ProfileLineEntry) line).profile.name).toList();
    }

    private static ProfileLineEntry lineOf(ProfileLinesWidget list, Profile profile) {
        for (LineEntry line : list.children())
            if (line instanceof ProfileLineEntry entry && entry.profile == profile)
                return entry;
        throw new AssertionError(profile.name + " is not in the list");
    }

    private static ProfileLineEntry activeLine(Screen screen) {
        return lineOf(listOf(screen), ProfileManager.getActive());
    }

    private static void focusName(Screen screen) {
        ProfileLineEntry line = activeLine(screen);
        screen.setFocused(listOf(screen));
        listOf(screen).setFocused(line);
        line.setFocused(line.editName);
    }

    private static void checkName(Screen screen, String name, boolean focused) {
        var edited = activeLine(screen).editName;
        check(edited.getValue().equals(name) && edited.isFocused() == focused,
                "The name being typed is '" + edited.getValue() + "' instead of '" + name + "' and is " + (edited.isFocused() ? "" : "not ") + "focused");
    }

    private static void addProfile(ClientGameTestContext context, String name) {
        context.runOnClient(client -> ProfileFixtures.writeInstalled(name, "Text"));
        context.waitFor(client -> ProfileManager.find(name) != null, WATCHER_TIMEOUT);
        context.waitTick();
    }

    private static void checkProfiles(String... expected) {
        List<String> loaded = ProfileManager.getProfiles().stream().map(profile -> profile.name).filter(name -> name.startsWith("Watched ")).sorted().toList();
        check(loaded.equals(List.of(expected)), "Expected the profiles " + List.of(expected) + " instead of " + loaded);
        try (var files = Files.list(CustomHud.PROFILE_FOLDER)) {
            List<String> names = files.map(file -> file.getFileName().toString()).filter(name -> name.startsWith("Watched ")).sorted().toList();
            check(names.equals(loaded.stream().map(name -> name + ".txt").toList()), "The profiles " + loaded + " have the files " + names);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static boolean exists(String name) {
        return Files.exists(ProfileFixtures.installedPath(name));
    }

    private static void replaceFile(String name, String text) {
        try {
            Path replacement = Files.writeString(CustomHud.PROFILE_FOLDER.resolve(name + ".tmp"), text);
            setModified(replacement);
            Files.move(replacement, ProfileFixtures.installedPath(name), StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void rename(String name, String newName) {
        try {
            Files.move(ProfileFixtures.installedPath(name), ProfileFixtures.installedPath(newName), StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void setModified(Path file) {
        try {
            Files.setLastModifiedTime(file, SAME_TIME);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void delete(String name) {
        try {
            Files.deleteIfExists(ProfileFixtures.installedPath(name));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void removeAll(String prefix) {
        ProfileManager.getProfiles().removeIf(profile -> profile.name.startsWith(prefix));
        try (var files = Files.list(CustomHud.PROFILE_FOLDER)) {
            for (Path file : files.filter(path -> path.getFileName().toString().startsWith(prefix)).toList())
                Files.delete(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
