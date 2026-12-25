package com.minenash.customhud.HudElements.icon;

import com.minenash.customhud.data.Flags;
import com.minenash.customhud.render.RenderPiece;
import com.terraformersmc.modmenu.util.mod.Mod;
import com.terraformersmc.modmenu.util.mod.fabric.FabricIconHandler;
import org.joml.Matrix3x2fStack;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

import static com.minenash.customhud.CustomHud.CLIENT;

public class ModIconElement extends IconElement {

    private static FabricIconHandler handler = new FabricIconHandler();

    private final Supplier<?> supplier;

    public ModIconElement(UUID providerID, Supplier<?> supplier, Flags flags) {
        super(flags, 11);
        this.providerID = providerID;
        this.supplier = supplier;
        handler.close();
        handler = new FabricIconHandler();
    }

    @Override
    public Object getPieceValue() {
        return supplier.get();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, RenderPiece piece) {
        Mod mod = (Mod) piece.value;
        if (mod == null)
            return;
        int size = (int)(10 * scale * CLIENT.options.guiScale().get());

        Identifier id;
        try {
            id = mod.getIcon(handler, size);
        }
        catch (Exception e) {
            id = Identifier.parse("textures/misc/unknown_pack.png");
        }

        Matrix3x2fStack matrices = context.pose();
        matrices.pushMatrix();
        try {
            matrices.translate(piece.x + shiftX, piece.y + shiftY - 2);
            if (!referenceCorner)
                matrices.translate(0, -(11*scale-11)/2F);
//        matrices.scale(scale, scale, 0);
            int w = (int) (11 * scale);
            rotate(matrices, w, w);

            context.blit(GuiPipeline.TEXTURED, id, 0, 0, 0, 0, w, w, w, w);
        }
        finally {
            matrices.popMatrix();
        }
    }

}
