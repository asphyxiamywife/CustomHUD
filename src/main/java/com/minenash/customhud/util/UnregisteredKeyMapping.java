package com.minenash.customhud.util;

import com.minenash.customhud.CustomHud;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

public final class UnregisteredKeyMapping {

    private UnregisteredKeyMapping() {}

    public static KeyMapping create(String name) {
        return create(name, InputConstants.UNKNOWN);
    }

    public static KeyMapping create(String name, InputConstants.Key key) {
        KeyMapping mapping = new KeyMapping(name, key.getType(), key.getValue(), CustomHud.TOGGLES_KB_CAT);
        KeyMapping.ALL.remove(name, mapping);
        KeyMapping.MAP.get(mapping.key).remove(mapping);
        return mapping;
    }

}
