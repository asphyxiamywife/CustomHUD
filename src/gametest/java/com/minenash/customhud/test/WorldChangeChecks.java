package com.minenash.customhud.test;

import com.minenash.customhud.ProfileManager;
import com.minenash.customhud.complex.ComplexData;
import com.minenash.customhud.data.Profile;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class WorldChangeChecks {
    private static Profile chunkValues;

    private WorldChangeChecks() {}

    static void beforeLeaving(ClientGameTestContext context, TestSingleplayerContext world) {
        chunkValues = context.computeOnClient(client -> ProfileFixtures.parseText("Chunk values", "{local_difficulty} {client_light}"));
        Profile heightMap = context.computeOnClient(client -> ProfileFixtures.parseText("Height map", "{server_height_map_surface}"));
        context.runOnClient(client -> ComplexData.serverWorld = null);
        show(context, heightMap);
        teleport(context, world, 40);
        context.runOnClient(client -> check(!heightMap.enabled.serverWorld && ComplexData.serverChunk != null
                        && ComplexData.serverChunk.getLevel() == serverLevel(client)
                        && ComplexData.serverChunk.getPos().equals(client.player.chunkPosition()),
                "Without other chunk values, the server chunk is " + ComplexData.serverChunk + " when the player is in " + client.player.chunkPosition()));
        moveToSharedPosition(context, world);
    }

    static void inAnotherWorld(ClientGameTestContext context) {
        context.runOnClient(client -> check(ComplexData.clientChunk == null && ComplexData.serverChunk == null,
                "Chunks of a closed world are still cached"));
        try (var world = context.worldBuilder().create()) {
            moveToSharedPosition(context, world);
        }
    }

    private static void moveToSharedPosition(ClientGameTestContext context, TestSingleplayerContext world) {
        show(context, chunkValues);
        teleport(context, world, 8);
        context.runOnClient(client -> {
            check(ComplexData.clientChunk != null && ComplexData.clientChunk.getLevel() == client.level && !ComplexData.clientChunk.isEmpty(),
                    "The client chunk is not from the current world: " + ComplexData.clientChunk);
            check(ComplexData.serverChunk != null && ComplexData.serverChunk.getLevel() == serverLevel(client),
                    "The server chunk is not from the current world: " + ComplexData.serverChunk);
        });
    }

    private static ServerLevel serverLevel(Minecraft client) {
        return client.getSingleplayerServer().getLevel(client.level.dimension());
    }

    private static void teleport(ClientGameTestContext context, TestSingleplayerContext world, int position) {
        world.getServer().runCommand("execute as @a at @s run tp @s " + position + " ~ " + position);
        context.waitFor(client -> client.player.blockPosition().getX() == position && client.player.blockPosition().getZ() == position);
        context.waitTicks(20);
    }

    private static void show(ClientGameTestContext context, Profile profile) {
        context.runOnClient(client -> {
            ProfileManager.setActive(profile);
            ProfileManager.enabled = true;
        });
    }
}
