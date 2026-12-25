package com.minenash.customhud.HudElements.icon;

import com.minenash.customhud.data.Flags;
import com.minenash.customhud.render.RenderPiece;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class ItemCountIconElement extends IconElement {
    private static final Minecraft client = Minecraft.getInstance();

    private final Item item;
    private final int numSize;

    public ItemCountIconElement(Item item, Flags flags) {
        super(flags, 11);
        this.item = item;
        this.numSize = flags.numSize;
    }

    @Override
    public String getString() {
        return getNumber().toString();
    }

    @Override
    public Number getNumber() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? 0 : player.getInventory().countItem(item);
    }

    @Override
    public boolean getBoolean() {
        return getNumber().intValue() > 0;
    }

    @Override
    public int getTextWidth() {
        return width;
    }

    public void extractRenderState(GuiGraphicsExtractor context, RenderPiece piece) {
        ItemStack stack = new ItemStack(item, (int) getNumber());
        renderItemStack(context, piece.x, piece.y, stack, true);

        String string = String.valueOf(stack.getCount());
        string = numSize == 0 ? string : numSize == 1 ? Flags.subNums(string) : Flags.supNums(string);
        context.text(client.font, string, 19 - 2 - client.font.width(string), numSize == 2 ? 0 : 9, 0xFFFFFFFF, true);
    }

}
