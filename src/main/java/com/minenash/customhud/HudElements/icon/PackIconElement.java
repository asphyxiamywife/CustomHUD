package com.minenash.customhud.HudElements.icon;

import com.google.common.collect.MapMaker;
import com.google.common.hash.Hashing;
import com.minenash.customhud.CustomHud;
import com.minenash.customhud.data.Flags;
import com.minenash.customhud.render.RenderPiece;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.resources.IoSupplier;
import org.joml.Matrix3x2fStack;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static com.minenash.customhud.CustomHud.CLIENT;

public class PackIconElement extends IconElement {

    private static final Identifier UNKNOWN_PACK = Identifier.parse("textures/misc/unknown_pack.png");
    private static final Set<Identifier> UPLOADED = new HashSet<>();

    private final Map<Pack, Identifier> icons = new MapMaker().weakKeys().makeMap();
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

        context.blit(GuiPipeline.TEXTURED, icons.computeIfAbsent(pack, PackIconElement::loadPackIcon), 0, 0, 0, 0, width, width, width, width);
    }

    // Named after the image, so that equal icons are uploaded once and packs with the same id keep their own.
    public static Identifier loadPackIcon(Pack pack) {
        try (PackMetadataResources files = pack.openMetadata()) {
            IoSupplier<InputStream> icon = files.getRootResource("pack.png");
            if (icon == null)
                return UNKNOWN_PACK;

            byte[] png;
            try (InputStream stream = icon.get()) {
                png = stream.readAllBytes();
            }
            Identifier id = Identifier.fromNamespaceAndPath("custom_hud", "pack/" + Hashing.sha1().hashBytes(png));
            if (!UPLOADED.contains(id)) {
                // NativeImage.read(byte[]) runs out of stack space if the file is just as large as LWJGL's stack.
                try (NativeImage image = NativeImage.read(new ByteArrayInputStream(png))) {
                    CLIENT.getTextureManager().registerProvider(id, new ExternalTextureProvider(TextureResources.from2dImage(id::toString, image)));
                }
                UPLOADED.add(id);
            }
            return id;
        } catch (Exception e) {
            CustomHud.LOGGER.warn("[CustomHud] Failed to load icon from pack {}", pack.getId(), e);
            return UNKNOWN_PACK;
        }
    }

}
