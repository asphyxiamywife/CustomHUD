package com.minenash.customhud.HudElements.icon;

import com.google.common.collect.Maps;
import com.google.common.hash.Hashing;
import com.minenash.customhud.CustomHud;
import com.minenash.customhud.data.Flags;
import com.minenash.customhud.render.RenderPiece;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.util.Util;
import org.joml.Matrix3x2fStack;

import java.io.InputStream;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import static com.minenash.customhud.CustomHud.CLIENT;

public class PackIconElement extends IconElement {

    private final Map<String, Identifier> iconTextures = Maps.newHashMap();
    private final Supplier<?> supplier;

    public PackIconElement(UUID providerID, Supplier<?> supplier, Flags flags) {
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
        Pack pack = (Pack) piece.value;
        if (pack == null)
            return;
        Matrix3x2fStack matrices = context.pose();
        matrices.translate(piece.x + shiftX, piece.y + shiftY - 2);
        if (!referenceCorner)
            matrices.translate(0, -(11*scale-11)/2F);
        int width = (int) (11*scale);
        rotate(matrices, width, width);

        context.blit(GuiPipeline.TEXTURED, getPackIconTexture(pack), 0, 0, 0, 0, width, width, width, width);
    }

    private Identifier getPackIconTexture(Pack resourcePackProfile) {
        return this.iconTextures.computeIfAbsent(resourcePackProfile.getId(), (profileName) -> loadPackIcon(CLIENT.getTextureManager(), resourcePackProfile));
    }

    private static final Identifier UNKNOWN_PACK = Identifier.parse("textures/misc/unknown_pack.png");
    public static Identifier loadPackIcon(TextureManager textureManager, Pack resourcePackProfile) {
        try (PackMetadataResources resourcePack = resourcePackProfile.openMetadata()) {
            IoSupplier<InputStream> inputSupplier = resourcePack.getRootResource("pack.png");
            if (inputSupplier == null)
                return UNKNOWN_PACK;

            String name = resourcePackProfile.getId();
            String safeName = Util.sanitizeName(name, Identifier::validPathChar);
            // The resource pack screen registers its icons in the minecraft namespace and deletes them when it closes.
            Identifier identifier = Identifier.fromNamespaceAndPath("custom_hud", "pack/" + safeName + "/" + Hashing.sha1().hashUnencodedChars(name) + "/icon");

            try (InputStream inputStream = inputSupplier.get()) {
                try (NativeImage nativeImage = NativeImage.read(inputStream)) {
                    textureManager.registerProvider(identifier, new ExternalTextureProvider(TextureResources.from2dImage(identifier::toString, nativeImage)));
                }
                return identifier;
            }
        } catch (Exception var14) {
            CustomHud.LOGGER.warn("[CustomHud] Failed to load icon from pack {}", resourcePackProfile.getId(), var14);
            return UNKNOWN_PACK;
        }
    }

}
