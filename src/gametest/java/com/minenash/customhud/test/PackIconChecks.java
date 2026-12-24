package com.minenash.customhud.test;

import com.minenash.customhud.HudElements.icon.PackIconElement;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.resources.IoSupplier;

import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.util.List;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class PackIconChecks {
    private PackIconChecks() {}

    static void run(Minecraft client) {
        IoSupplier<InputStream> icon = () -> client.getResourceManager().open(Identifier.parse("textures/item/diamond.png"));
        packIsClosed(client, "an icon", icon);
        packIsClosed(client, "no icon", null);
        packIsClosed(client, "a broken icon", InputStream::nullInputStream);
    }

    private static void packIsClosed(Minecraft client, String description, IoSupplier<InputStream> icon) {
        int[] closed = {0};
        var resources = (PackMetadataResources) Proxy.newProxyInstance(PackMetadataResources.class.getClassLoader(), new Class<?>[]{PackMetadataResources.class},
                (proxy, method, arguments) -> {
                    if (method.getName().equals("close")) closed[0]++;
                    return method.getName().equals("getRootResource") ? icon : null;
                });
        Pack vanilla = client.getResourcePackRepository().getPack("vanilla");
        var metadata = new Pack.Metadata(vanilla.getDescription(), vanilla.getCompatibility(), vanilla.getRequestedFeatures(), List.of());
        PackIconElement.loadPackIcon(client.getTextureManager(), new Pack(vanilla.location(), null, metadata, vanilla.selectionConfig()) {
            @Override
            public PackMetadataResources openMetadata() {
                return resources;
            }
        });
        check(closed[0] == 1, "A pack with " + description + " was closed " + closed[0] + " times");
    }
}
