package com.minenash.customhud.HudElements.icon;

import com.google.common.hash.Hashing;
import com.minenash.customhud.CustomHud;
import com.minenash.customhud.data.Flags;
import com.minenash.customhud.render.RenderPiece;
import com.mojang.blaze3d.platform.NativeImage;
import com.terraformersmc.modmenu.util.mod.Mod;
import com.terraformersmc.modmenu.util.mod.fabric.FabricIconHandler;
import net.fabricmc.loader.api.ModContainer;
import org.joml.Matrix3x2fStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

import static com.minenash.customhud.CustomHud.CLIENT;

public class ModIconElement extends IconElement {

    // Mod Menu deletes the icons that its own handler registers when its screen closes.
    private static final FabricIconHandler HANDLER = new FabricIconHandler() {
        private final Map<String, Identifier> icons = new HashMap<>();

        @Override
        public Identifier createIcon(ModContainer mod, String path) {
            String name = mod.getMetadata().getId() + "/" + path;
            if (!icons.containsKey(name))
                icons.put(name, load(mod, path, Identifier.fromNamespaceAndPath("custom_hud", "mod/" + Hashing.sha1().hashUnencodedChars(name))));
            return icons.get(name);
        }

        private static Identifier load(ModContainer mod, String path, Identifier id) {
            Path file = mod.findPath(path).orElse(null);
            if (file == null)
                return null;
            try (NativeImage image = NativeImage.read(Files.newInputStream(file))) {
                if (image.getWidth() != image.getHeight())
                    throw new IOException("Mod icons must be square");
                CLIENT.getTextureManager().registerProvider(id, new ExternalTextureProvider(TextureResources.from2dImage(id::toString, image)));
                return id;
            }
            catch (Exception e) {
                CustomHud.LOGGER.warn("[CustomHud] Failed to load icon from mod {}", mod.getMetadata().getId(), e);
                return null;
            }
        }
    };

    private final Supplier<?> supplier;

    public ModIconElement(UUID providerID, Supplier<?> supplier, Flags flags) {
        super(flags, 11);
        this.providerID = providerID;
        this.supplier = supplier;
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
        int size = (int)(10 * scale * CLIENT.getWindow().getGuiScale());

        Identifier id;
        try {
            id = mod.getIcon(HANDLER, size);
        }
        catch (Exception e) {
            id = Identifier.parse("textures/misc/unknown_pack.png");
        }

        Matrix3x2fStack matrices = context.pose();
        matrices.translate(piece.x + shiftX, piece.y + shiftY - 2);
        if (!referenceCorner)
            matrices.translate(0, -(11*scale-11)/2F);
        int w = (int) (11 * scale);
        rotate(matrices, w, w);

        context.blit(GuiPipeline.TEXTURED, id, 0, 0, 0, 0, w, w, w, w);
    }

}
