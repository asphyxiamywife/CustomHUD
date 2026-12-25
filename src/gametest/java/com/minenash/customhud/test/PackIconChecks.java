package com.minenash.customhud.test;

import com.minenash.customhud.HudElements.icon.PackIconElement;
import com.minenash.customhud.data.Flags;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.resources.IoSupplier;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class PackIconChecks {
    private PackIconChecks() {}

    static void run(Minecraft client) {
        IoSupplier<InputStream> icon = () -> client.getResourceManager().open(Identifier.parse("textures/item/diamond.png"));
        checkIcon(client, "an icon", icon, true);
        checkIcon(client, "an icon as large as LWJGL's stack", () -> new ByteArrayInputStream(Arrays.copyOf(icon.get().readAllBytes(), 64 * 1024)), true);
        checkIcon(client, "no icon", null, false);
        checkIcon(client, "a broken icon", InputStream::nullInputStream, false);
        packsWithTheSameId(client, icon);
    }

    private static void checkIcon(Minecraft client, String description, IoSupplier<InputStream> icon, boolean valid) {
        int[] closed = {0};
        Identifier texture = PackIconElement.loadPackIcon(pack(client, icon, () -> closed[0]++));
        check(texture.getNamespace().equals("custom_hud") == valid, "A pack with " + description + " shows " + texture);
        check(closed[0] == 1, "A pack with " + description + " was closed " + closed[0] + " times");
    }

    private static void packsWithTheSameId(Minecraft client, IoSupplier<InputStream> icon) {
        Pack first = pack(client, icon, () -> {});
        Pack second = pack(client, () -> client.getResourceManager().open(Identifier.parse("textures/item/emerald.png")), () -> {});
        Pack[] shown = {first};
        var element = new PackIconElement(null, () -> shown[0], new Flags());
        var firstTexture = IconChecks.texture(client, element);
        shown[0] = second;
        check(IconChecks.texture(client, element) != firstTexture, "Two packs with the same id show the same icon");
        shown[0] = first;
        check(IconChecks.texture(client, element) == firstTexture, "The icon of a pack changed after showing another pack with the same id");
    }

    private static Pack pack(Minecraft client, IoSupplier<InputStream> icon, Runnable onClose) {
        var resources = (PackMetadataResources) Proxy.newProxyInstance(PackMetadataResources.class.getClassLoader(), new Class<?>[]{PackMetadataResources.class},
                (proxy, method, arguments) -> {
                    if (method.getName().equals("close")) onClose.run();
                    return method.getName().equals("getRootResource") ? icon : null;
                });
        Pack vanilla = client.getResourcePackRepository().getPack("vanilla");
        var metadata = new Pack.Metadata(vanilla.getDescription(), vanilla.getCompatibility(), vanilla.getRequestedFeatures(), List.of());
        return new Pack(vanilla.location(), null, metadata, vanilla.selectionConfig()) {
            @Override
            public PackMetadataResources openMetadata() {
                return resources;
            }
        };
    }
}
