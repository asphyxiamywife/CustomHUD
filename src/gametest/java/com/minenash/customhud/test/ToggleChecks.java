package com.minenash.customhud.test;

import com.minenash.customhud.ProfileManager;
import com.minenash.customhud.data.Profile;
import com.minenash.customhud.data.Toggle;
import com.minenash.customhud.gui.TogglesScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.KeyMapping;

import java.util.List;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class ToggleChecks {
    private ToggleChecks() {}

    static void run(ClientGameTestContext context) {
        Profile profile = context.computeOnClient(client ->
                ProfileFixtures.parseText("Toggles", "{toggle:named} {toggle_key:keyboard.j} {toggle_key:mouse.4}"));
        Toggle named = profile.toggles.get("named");
        Toggle keyboard = profile.toggles.get(" key.keyboard.j");
        Toggle mouse = profile.toggles.get(" key.mouse.4");
        check(named != null && keyboard != null && mouse != null,
                "Toggle fixtures were not registered: " + profile.toggles.keySet());

        context.setScreen(() -> null);
        context.runOnClient(client -> {
            ProfileManager.setActive(profile);
            ProfileManager.enabled = true;
            named.key.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_K));
        });
        try {
            for (boolean expected : new boolean[]{true, false}) {
                pressAndExpect(context, "{toggle:named}", named, InputConstants.KEY_K, false, expected);
                pressAndExpect(context, "{toggle_key:keyboard.j}", keyboard, InputConstants.KEY_J, false, expected);
                pressAndExpect(context, "{toggle_key:mouse.4}", mouse, InputConstants.MOUSE_BUTTON_4, true, expected);
            }
            context.runOnClient(client -> KeyMapping.resetMapping());
            pressAndExpect(context, "{toggle:named} after remapping", named, InputConstants.KEY_K, false, true);
            modifierHeldForLessThanATick(context, named);
            pressedTogetherWithAProfileKey(context, profile, named);

            context.getInput().pressKey(InputConstants.MOUSE_BUTTON_4);
            context.waitTicks(3);
            context.runOnClient(client -> check(mouse.lastPressed != 0 && !mouse.getValue(),
                    "{toggle_key:mouse.4} reacted to the keyboard key with the same code"));

            context.setScreen(() -> new TogglesScreen(null, profile));
            context.runOnClient(client -> ((TogglesScreen) client.gui.screen()).selectedKeybind = named.key);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTick();
            context.runOnClient(client -> check(named.key.isUnbound(),
                    "Escape did not clear the toggle key, it is now " + named.key.saveString()));
            context.runOnClient(client -> reloadingKeepsTheKeyRegistryClean());
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(client -> ProfileManager.setActive(null));
        }
    }

    private static void modifierHeldForLessThanATick(ClientGameTestContext context, Toggle toggle) {
        context.runOnClient(client -> toggle.modifier.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_LSHIFT)));
        pressAndExpect(context, "{toggle:named} without its modifier", toggle, InputConstants.KEY_K, false, true);
        context.getInput().holdKey(InputConstants.KEY_LSHIFT);
        context.getInput().holdKey(InputConstants.KEY_K);
        context.getInput().releaseKey(InputConstants.KEY_K);
        context.getInput().releaseKey(InputConstants.KEY_LSHIFT);
        context.waitTicks(3);
        context.runOnClient(client -> {
            check(!toggle.getValue(), "A quick press of Shift+K was ignored");
            toggle.modifier.setKey(InputConstants.UNKNOWN);
        });
    }

    private static void pressedTogetherWithAProfileKey(ClientGameTestContext context, Profile profile, Toggle toggle) {
        Profile other = context.computeOnClient(client -> {
            Profile added = ProfileFixtures.parseText("Without toggles", "Text");
            added.keyBinding.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_L));
            ProfileManager.add(added);
            return added;
        });
        for (int key : new int[]{InputConstants.KEY_K, InputConstants.KEY_K, InputConstants.KEY_K, InputConstants.KEY_L}) {
            context.getInput().holdKey(key);
            context.getInput().releaseKey(key);
        }
        context.waitTick();
        context.runOnClient(client -> {
            check(ProfileManager.getActive() == other, "The profile key did not switch profile");
            check(toggle.getValue(), "A toggle pressed right before switching profile was not switched");
            check(toggle.key.clickCount == 0, toggle.key.clickCount + " presses still wait for coming back to their profile");
            ProfileManager.setActive(profile);
            toggle.toggle();
            ProfileManager.remove(other, false);
        });
    }

    private static void reloadingKeepsTheKeyRegistryClean() {
        String text = "{toggle:one} {toggle:two} {toggle_key:keyboard.j}";
        ProfileManager.add(ProfileFixtures.parseText("Reloaded toggles", text));
        try {
            int before = registeredKeyMappings();
            for (int i = 0; i < 10; i++)
                ProfileManager.replace(ProfileFixtures.parseText("Reloaded toggles", text));
            check(registeredKeyMappings() == before,
                    "Ten reloads registered " + (registeredKeyMappings() - before) + " key mappings");
        } finally {
            ProfileManager.getProfiles().removeIf(profile -> profile.name.equals("Reloaded toggles"));
        }
    }

    private static int registeredKeyMappings() {
        return KeyMapping.ALL.size() + KeyMapping.MAP.values().stream().mapToInt(List::size).sum();
    }

    private static void pressAndExpect(ClientGameTestContext context, String label, Toggle toggle, int code, boolean isMouse, boolean expected) {
        if (isMouse)
            context.getInput().pressMouse(code);
        else
            context.getInput().pressKey(code);
        context.waitTicks(3);
        context.runOnClient(client -> check(toggle.getValue() == expected, label + " is not " + expected + " after its key was pressed"));
    }
}
