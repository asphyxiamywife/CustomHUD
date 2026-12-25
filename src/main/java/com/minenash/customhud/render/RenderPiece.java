package com.minenash.customhud.render;

public class RenderPiece {

    public final Object element;
    public final Object value;
    public final int color;
    public final boolean shadow;
    public int y;
    public int x;
    public int lineWith;
    public boolean shiftTextUpOrFitItemIcon;

    public RenderPiece(Object element, Object value, int x, int y, int color, boolean shadow, boolean shiftTextUpOrFitItemIcon) {
        this.element = element;
        this.value = value;
        this.x = x;
        this.y = y;
        this.color = color;
        this.shadow = shadow;
        this.shiftTextUpOrFitItemIcon = shiftTextUpOrFitItemIcon;
    }

    public RenderPiece adjust(int x, int y) {
        this.x += x;
        this.y += y;
        return this;
    }

}
