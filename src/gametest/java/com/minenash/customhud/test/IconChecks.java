package com.minenash.customhud.test;

import com.minenash.customhud.HudElements.icon.BossbarIcon;
import com.minenash.customhud.HudElements.icon.IconElement;
import com.minenash.customhud.HudElements.icon.ModIconElement;
import com.minenash.customhud.HudElements.icon.SupPlayerHeadIconElement;
import com.minenash.customhud.HudElements.list.ListProviderSet;
import com.minenash.customhud.ProfileManager;
import com.minenash.customhud.VariableParser;
import com.minenash.customhud.data.Flags;
import com.minenash.customhud.data.Profile;
import com.minenash.customhud.errors.ErrorType;
import com.minenash.customhud.errors.Errors;
import com.minenash.customhud.registry.CustomHudRegistry;
import com.minenash.customhud.render.CustomHudRenderer3;
import com.minenash.customhud.render.RenderPiece;
import com.mojang.authlib.GameProfile;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.terraformersmc.modmenu.gui.ModsScreen;
import com.terraformersmc.modmenu.util.mod.Mod;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import static com.minenash.customhud.test.ProfileFixtures.check;

final class IconChecks {
    private static final List<String> OLD_SLOT_ICONS = List.of("empty_armor_slot_helmet", "empty_armor_slot_chestplate", "empty_armor_slot_leggings",
            "empty_armor_slot_boots", "empty_armor_slot_shield", "empty_slot_pickaxe", "empty_slot_axe", "empty_slot_shovel", "empty_slot_hoe",
            "empty_slot_ingot", "empty_slot_diamond", "empty_slot_emerald", "empty_slot_quartz", "empty_slot_amethyst_shard", "empty_slot_lapis_lazuli",
            "empty_slot_redstone_dust", "empty_slot_smithing_template_armor_trim", "empty_slot_smithing_template_netherite_upgrade");
    private static final String PROVIDED_SLOT_ICON = "empty_slot_sword";

    private IconChecks() {}

    static void run(Minecraft client) {
        try {
            itemsRotateOnce(client);
            iconsKeepOtherTextInPlace(client);
            headsOfDistantPlayersHaveHats(client);
            nearlyDeadBossesHaveHealth(client);
            oldSlotIcons(client);
            packIcon(client);
            modIconSize(client);
        } finally {
            ProfileManager.setActive(null);
        }
    }

    static void keepTheirTextures(ClientGameTestContext context) {
        try {
            keepsItsTexture(context, "{resource_pack:vanilla:icon}", 128, client ->
                    new PackSelectionScreen(client.getResourcePackRepository(), _ -> {}, client.getResourcePackDirectory(), Component.empty()));
            keepsItsTexture(context, "{mod:custom_hud:icon}", 256, _ -> new ModsScreen(null));
        } finally {
            context.runOnClient(client -> ProfileManager.setActive(null));
        }
    }

    private static void keepsItsTexture(ClientGameTestContext context, String icon, int size, Function<Minecraft, Screen> screen) {
        GpuTexture before = context.computeOnClient(client -> texture(blits(render(client, icon))));
        check(before.getWidth(0) == size, icon + " is " + before.getWidth(0) + " pixels wide instead of " + size);
        context.setScreen(() -> screen.apply(Minecraft.getInstance()));
        context.waitTicks(5);
        context.runOnClient(client -> client.gui.screen().onClose());
        context.setScreen(() -> null);
        context.runOnClient(client -> check(texture(blits(extract(client))) == before, "Closing a screen with the same icon changed " + icon));
    }

    static GpuTexture texture(Minecraft client, IconElement icon) {
        return texture(blits(client, icon));
    }

    private static GpuTexture texture(List<BlitRenderState> blits) {
        check(blits.size() == 1, "Expected one icon instead of " + blits.size());
        return blits.getFirst().textureSetup().texure0().texture();
    }

    private static void itemsRotateOnce(Minecraft client) {
        for (String icon : new String[]{"icon:minecraft:stone", "item:main:icon", "itemcount_icon:minecraft:cobblestone"}) {
            Matrix3x2f upright = itemPose(render(client, "{" + icon + "}")), rotated = itemPose(render(client, "{" + icon + " -r45}"));
            long angle = Math.round(Math.toDegrees(Math.atan2(rotated.m01(), rotated.m00())));
            check(angle == 45, "{" + icon + " -r45} is rotated by " + angle);
            Vector2f center = upright.transformPosition(8, 8, new Vector2f()), rotatedCenter = rotated.transformPosition(8, 8, new Vector2f());
            check(center.distance(rotatedCenter) < 0.01F, "Rotating {" + icon + "} moves its center from " + center + " to " + rotatedCenter);
        }

        var state = render(client, "{itemcount_icon:minecraft:cobblestone -r45}");
        List<Matrix3x2fc> counts = new ArrayList<>();
        state.forEachText(text -> counts.add(text.pose));
        check(counts.equals(List.of(itemPose(state))), "The count is not drawn on its rotated item: " + counts);
    }

    private static Matrix3x2f itemPose(GuiRenderState state) {
        List<Matrix3x2f> poses = new ArrayList<>();
        state.forEachItem(item -> poses.add(item.pose()));
        check(poses.size() == 1, "Expected one item instead of " + poses.size());
        return poses.getFirst();
    }

    private static void iconsKeepOtherTextInPlace(Minecraft client) {
        String name = "customhud_test_failing_icon";
        int[] attempts = {0};
        CustomHudRegistry.registerElement(name, (flags, _) -> new IconElement(flags, 10) {
            @Override
            public void extractRenderState(GuiGraphicsExtractor context, RenderPiece piece) {
                attempts[0]++;
                context.pose().translate(50, 0);
                throw new IllegalStateException("deliberate icon failure");
            }
        });
        try {
            List<Float> offsets = new ArrayList<>();
            render(client, "{" + name + "}Text").forEachText(text -> offsets.add(text.pose.m20()));
            check(attempts[0] == 1, "The failing icon was drawn " + attempts[0] + " times");
            check(offsets.equals(List.of(0F)), "Text after an icon that failed is moved by " + offsets);
        } finally {
            CustomHudRegistry.unregisterElement(name);
        }
    }

    private static void headsOfDistantPlayersHaveHats(Minecraft client) {
        var distant = new PlayerInfo(new GameProfile(UUID.randomUUID(), "Distant"), false);
        for (boolean hat : new boolean[]{true, false}) {
            distant.setShowHat(hat);
            int layers = blits(client, new SupPlayerHeadIconElement(null, () -> distant, new Flags())).size();
            check(layers == (hat ? 2 : 1), "The head of a distant player " + (hat ? "with" : "without") + " a hat has " + layers + " layers");
        }
    }

    private static void nearlyDeadBossesHaveHealth(Minecraft client) {
        bossBar(client, BossEvent.BossBarOverlay.PROGRESS, 0, 182);
        bossBar(client, BossEvent.BossBarOverlay.PROGRESS, 0.001F, 182, 1);
        bossBar(client, BossEvent.BossBarOverlay.PROGRESS, 0.5F, 182, 91);
        bossBar(client, BossEvent.BossBarOverlay.PROGRESS, 1, 182, 182);
        bossBar(client, BossEvent.BossBarOverlay.NOTCHED_10, 0.001F, 182, 182, 1, 1);
    }

    private static void bossBar(Minecraft client, BossEvent.BossBarOverlay overlay, float health, Integer... expected) {
        var boss = new BossbarIcon.BasicBar(BossEvent.BossBarColor.RED, overlay);
        boss.setProgress(health);
        List<Integer> widths = blits(client, new BossbarIcon(null, () -> boss, new Flags())).stream().map(blit -> blit.x1() - blit.x0()).toList();
        check(widths.equals(List.of(expected)), "The " + overlay + " bar of a boss with " + health + " health has widths " + widths);
    }

    private static void oldSlotIcons(Minecraft client) {
        Set<Object> textures = new HashSet<>();
        for (String icon : OLD_SLOT_ICONS) {
            checkWidth(icon, 11);
            checkWidth(icon + ",0,0,16,16", 11);
            BlitRenderState blit = slotIcon(client, icon + ",0,0,8,16");
            check(blit.x1() - blit.x0() == 5 && blit.u0() == 0 && blit.u1() == 0.5F && blit.v0() == 0 && blit.v1() == 1, "The left half of " + icon + " is drawn as " + blit);
            textures.add(blit.textureSetup().texure0());
        }
        check(textures.size() == OLD_SLOT_ICONS.size(), "The old slot icons only have " + textures.size() + " different textures");
        checkWidth(PROVIDED_SLOT_ICON, 22);

        Profile profile = Profile.create("Unknown slot icon");
        VariableParser.parseElement("{icon:textures/item/empty_slot_unknown}", profile, 0, profile.enabled, new ListProviderSet());
        var errors = Errors.getErrors(profile.name);
        check(errors.size() == 1 && errors.getFirst().type() == ErrorType.UNKNOWN_ICON
                && errors.getFirst().context().equals("minecraft:textures/item/empty_slot_unknown.png"), "Unexpected errors for an unknown slot icon: " + errors);
    }

    private static void packIcon(Minecraft client) {
        GpuTexture first = texture(blits(render(client, "{resource_pack:vanilla:icon}")));
        check(texture(blits(render(client, "{resource_pack:vanilla:icon}"))) == first, "Reloading a profile uploads its pack icons again");
    }

    private static void modIconSize(Minecraft client) {
        List<Object> sizes = new ArrayList<>();
        Mod mod = (Mod) Proxy.newProxyInstance(Mod.class.getClassLoader(), new Class<?>[]{Mod.class}, (_, method, arguments) -> {
            if (!method.getName().equals("getIcon"))
                return "test_mod";
            sizes.add(arguments[1]);
            throw new IllegalStateException("no icon");
        });
        int guiScale = client.options.guiScale().get();
        client.options.guiScale().set(0);
        int expected = 10 * client.getWindow().getGuiScale();
        try {
            blits(client, new ModIconElement(null, () -> mod, new Flags()));
        } finally {
            client.options.guiScale().set(guiScale);
        }
        check(sizes.equals(List.of(expected)), "With an automatic GUI scale, mod icons are " + sizes + " pixels large");
    }

    private static BlitRenderState slotIcon(Minecraft client, String icon) {
        List<BlitRenderState> blits = blits(render(client, "{icon:textures/item/" + icon + "}"));
        check(blits.size() == 1, icon + " is drawn " + blits.size() + " times");
        return blits.getFirst();
    }

    private static void checkWidth(String icon, int expected) {
        String name = "icon:textures/item/" + icon;
        int width = ((IconElement) ValueChecks.value(Profile.create(name), name)).getTextWidth();
        check(width == expected, "{" + name + "} is " + width + " wide instead of " + expected);
    }

    private static List<BlitRenderState> blits(Minecraft client, IconElement icon) {
        var state = new GuiRenderState();
        icon.extractRenderState(new GuiGraphicsExtractor(client, state, 0, 0), new RenderPiece(icon, icon.getPieceValue(), 0, 0, 0xFFFFFFFF, false, false));
        return blits(state);
    }

    private static List<BlitRenderState> blits(GuiRenderState state) {
        List<BlitRenderState> blits = new ArrayList<>();
        state.forEachElement(element -> {
            if (element instanceof BlitRenderState blit)
                blits.add(blit);
        }, GuiRenderState.TraverseRange.ALL);
        return blits;
    }

    private static GuiRenderState render(Minecraft client, String text) {
        ProfileManager.enabled = true;
        ProfileManager.setActive(ProfileFixtures.parseText("Icons", text));
        check(!Errors.hasErrors("Icons"), text + " has errors: " + Errors.getErrors("Icons"));
        return extract(client);
    }

    private static GuiRenderState extract(Minecraft client) {
        var state = new GuiRenderState();
        CustomHudRenderer3.extractRenderState(new GuiGraphicsExtractor(client, state, 0, 0));
        return state;
    }
}
