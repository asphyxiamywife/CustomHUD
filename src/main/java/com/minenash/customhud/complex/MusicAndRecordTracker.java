package com.minenash.customhud.complex;

import com.minenash.customhud.mixin.music.MinecraftClientAccess;
import com.minenash.customhud.mixin.music.MusicTrackerAccess;
import org.apache.commons.lang3.text.WordUtils;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

public class MusicAndRecordTracker {

    public static boolean isMusicPlaying = false;
    public static Identifier musicId = null;
    public static String musicName = "";

    public static boolean isRecordPlaying = false;

    public static List<RecordInstance> records = new ArrayList<>();
    public static class RecordInstance {
        public SoundInstance sound = null;
        public Identifier id = null;
        public Component name = Component.literal("Unknown Music Disc");
        public int length = 0;
        public int elapsed = 0;
        public ItemStack icon = new ItemStack(Items.BARRIER);
    }

    public static RecordInstance getClosestRecord() {
        if (client.player == null) return records.get(records.size()-1);
        Vec3 pos = client.player.position();

        RecordInstance closestInstance = records.get(0);
        double closestDistance = pos.distanceToSqr(closestInstance.sound.getX(), closestInstance.sound.getY(), closestInstance.sound.getZ());


        for (int i = 1; i < records.size(); i++) {
            RecordInstance instance = records.get(i);
            double distance = pos.distanceToSqr(instance.sound.getX(), instance.sound.getY(), instance.sound.getZ());
            if (distance <= closestDistance) {
                closestDistance = distance;
                closestInstance = instance;
            }
        }

        return closestInstance;
    }

    private final static Minecraft client = Minecraft.getInstance();

    public static void tick() {
//        isRecordPlaying = recordInstance != null && client.getSoundManager().isPlaying(recordInstance);
//        if (isRecordPlaying)
//            recordElapsed++;


        Iterator<RecordInstance> iterator = records.iterator();
        while (iterator.hasNext()) {
            RecordInstance instance = iterator.next();
            if (!client.getSoundManager().isActive(instance.sound))
                iterator.remove();
            else
                instance.elapsed++;
        }
        isRecordPlaying = !records.isEmpty();


        SoundInstance music = ((MusicTrackerAccess)((MinecraftClientAccess)client).getMusicManager()).getCurrentMusic();
        isMusicPlaying =  client.getSoundManager().isActive(music);
        if (music != null) {
            musicId = music.getSound().getLocation();
            String idStr = musicId.toString();
            musicName = WordUtils.capitalize(idStr.substring(idStr.lastIndexOf('/')+1).replace("_", " ").replaceAll("(\\d+)", " $1"));
        }
    }

    public static void setRecord(Holder<JukeboxSong> song, SoundInstance instance, BlockPos jukeboxPos) {
        if (song == null)
            return;

        JukeboxSong jbs = song.value();

        RecordInstance record = new RecordInstance();
        record.sound = instance;
        record.id = song.unwrapKey().isPresent() ? song.unwrapKey().get().identifier() : null;
        record.name = jbs.description();
        record.length = jbs.lengthInTicks();

        ItemStack disc = ItemStack.EMPTY;
        if (client.getSingleplayerServer() != null && client.level != null) {
            BlockEntity state = client.getSingleplayerServer().getLevel(client.level.dimension()).getChunkAt(jukeboxPos).getBlockEntity(jukeboxPos, LevelChunk.EntityCreationType.IMMEDIATE);
            if (state instanceof JukeboxBlockEntity jbe)
                disc = jbe.getTheItem();
        }
        if (disc.isEmpty())
            disc = findDisc(song);
        if (!disc.isEmpty())
            record.icon = disc;

        records.add(record);
    }

    private static ItemStack findDisc(Holder<JukeboxSong> song) {
        var key = song.unwrapKey();
        if (key.isEmpty())
            return ItemStack.EMPTY;
        return BuiltInRegistries.ITEM.stream()
                .map(Item::getDefaultInstance)
                .filter(stack -> JukeboxSong.fromStack(stack).flatMap(Holder::unwrapKey).equals(key))
                .findFirst().orElse(ItemStack.EMPTY);
    }

}
