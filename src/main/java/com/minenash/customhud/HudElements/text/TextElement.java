package com.minenash.customhud.HudElements.text;

import com.minenash.customhud.HudElements.functional.FunctionalElement;
import net.minecraft.network.chat.Component;

public abstract class TextElement extends FunctionalElement {

    public abstract Component getText();
    public int getColor(int current) {
        return  current;
    }
}
