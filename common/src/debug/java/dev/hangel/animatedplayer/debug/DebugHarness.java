package dev.hangel.animatedplayer.debug;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import dev.hangel.animatedplayer.config.ModSettings;
import dev.hangel.animatedplayer.config.PlayerPreview;
import dev.hangel.animatedplayer.config.SettingsScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import dev.hangel.animatedplayer.client.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import dev.hangel.animatedplayer.AnimatedPlayer;

/**
 * Dev-only test driver (runDebugClient): creates/opens a flat creative world, poses the player through the
 * animations and saves screenshots to run/screenshots, then quits. Not part of the shipped jar.
 */
public final class DebugHarness {
    /** Loader-specific screens, set by the loader's debug entry point (DebugNeoForge / DebugFabric). */
    static java.util.function.UnaryOperator<net.minecraft.client.gui.screens.Screen> modListScreen = parent -> null;
    static java.util.function.UnaryOperator<net.minecraft.client.gui.screens.Screen> configScreen = SettingsScreen::new;

    private static final String WORLD = "aptest";
    private static final boolean ENABLED = Boolean.getBoolean("animatedplayer.debug");
    private static final Map<Integer, Runnable> STEPS = new HashMap<>();
    private static boolean started;
    /** Set when a scenario leaves the world on purpose: steps keep running on the title screen. */
    private static boolean leavingWorld;
    /** Distance of the following side camera, in blocks. */
    private static double sideDistance = 3.0;
    private static TestSkins.FakePlayer limbsFake;
    private static int tick;
    private static int cursor;
    /** Client-only entity used as a side camera that follows the player at 3 blocks on its right. */
    private static ArmorStand sideCam;
    /** x, y, z, yaw, pitch of a fixed camera (skins tour), or null to follow the player. */
    private static double[] fixedCam;
    private static final List<TestSkins.FakePlayer> FAKES = new ArrayList<>();
    /** Fake player moved 1 block per tick along +Z, the camera following it. */
    private static TestSkins.FakePlayer flyer;

    private DebugHarness() {
    }

    private static void after(int delay, Runnable action) {
        cursor += delay;
        STEPS.put(cursor, action);
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    static {
        String scenario = System.getProperty("animatedplayer.debug.scenario");
        if ("skins".equals(scenario)) {
            skinsTour();
        } else if ("items".equals(scenario)) {
            itemsTour();
        } else if ("boat".equals(scenario)) {
            boatTour();
        } else if ("toggle".equals(scenario)) {
            toggleTour();
        } else if ("limbs".equals(scenario)) {
            limbsTour();
        } else if ("config".equals(scenario)) {
            configTour();
        } else {
            fullTour();
        }
    }

    /** Fixed camera looking at a row of client-side players wearing test and default skins. */
    private static void skinsTour() {
        after(20, () -> {
            mc().options.hideGui = true;
            mc().options.setCameraType(CameraType.FIRST_PERSON);
            cmd("clear @s");
            cmd("gamerule doDaylightCycle false");
            cmd("time set 6000");
            cmd("weather clear");
            cmd("fill -8 4 -8 8 10 40 air");
            cmd("fill -8 3 -8 8 3 40 grass_block");
            cmd("tp @s 0 4 -4 0 0");
        });
        after(20, () -> {
            String[] names = {"wide_test", "slim_test", "alex", "zuri", "legacy"};
            PlayerSkin[] skins = {
                    TestSkins.skin(TestSkins.generate("wide_test", false), false),
                    TestSkins.skin(TestSkins.generate("slim_test", true), true),
                    TestSkins.skin(new ResourceLocation("textures/entity/player/slim/alex.png"), true),
                    TestSkins.skin(new ResourceLocation("textures/entity/player/wide/zuri.png"), false),
                    // The mod's copy of the default Steve (face animation pixels).
                    TestSkins.skin(PlayerPreview.STEVE, false)};
            for (int i = 0; i < names.length; i++) {
                TestSkins.FakePlayer fake = new TestSkins.FakePlayer(mc().level, names[i], skins[i]);
                fake.setPos(3.0 - i * 2.0, 4.0, 4.0);
                fake.xo = fake.getX();
                fake.yo = fake.getY();
                fake.zo = fake.getZ();
                fake.setOnGround(true);
                mc().level.putNonPlayerEntity(fake.getId(), fake);
                FAKES.add(fake);
            }
            FAKES.get(1).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            FAKES.get(2).setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TORCH));
            turnFakes(180.0F);
            camera(0.0, 4.0, -1.5, 0.0F, 8.0F);
        });
        after(40, () -> shot("s01_front"));
        after(2, () -> turnFakes(0.0F));
        after(10, () -> shot("s02_back"));
        after(2, () -> turnFakes(90.0F));
        after(10, () -> shot("s03_side_right"));
        after(2, () -> turnFakes(-90.0F));
        after(10, () -> shot("s04_side_left"));
        after(2, () -> camera(2.0, 3.8, 1.3, 0.0F, 8.0F));
        after(2, () -> turnFakes(180.0F));
        after(10, () -> shot("s05_close_front"));
        after(2, () -> turnFakes(0.0F));
        after(10, () -> shot("s06_close_back"));
        after(2, () -> turnFakes(90.0F));
        after(10, () -> shot("s06b_close_right"));
        after(2, () -> turnFakes(-90.0F));
        after(10, () -> shot("s06c_close_left"));
        after(2, () -> {
            turnFakes(180.0F);
            camera(-2.0, 3.8, 1.3, 0.0F, 8.0F);
        });
        after(10, () -> shot("s06d_close_defaults"));
        after(2, () -> {
            for (TestSkins.FakePlayer fake : FAKES) {
                fake.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
            }
            camera(0.0, 4.0, -1.5, 0.0F, 8.0F);
        });
        after(20, () -> shot("s07_elytra_back"));
        after(2, () -> camera(2.0, 3.8, 1.3, 0.0F, 8.0F));
        after(10, () -> shot("s07b_elytra_close"));
        after(2, () -> camera(0.0, 4.0, -1.5, 0.0F, 8.0F));
        after(2, () -> turnFakes(90.0F));
        after(10, () -> shot("s08_elytra_side"));
        after(2, () -> {
            for (TestSkins.FakePlayer fake : FAKES) {
                fake.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                fake.giveParrots();
            }
        });
        after(5, () -> shot("s08b_parrots_side"));
        after(2, () -> turnFakes(180.0F));
        after(5, () -> shot("s08c_parrots_front"));
        // Fast creative flight with a cape: the cape must stay roughly horizontal.
        after(2, () -> {
            ResourceLocation cape = TestSkins.generateCape("cape");
            PlayerSkin skin = new PlayerSkin(TestSkins.generate("caped", false), cape, null, PlayerSkin.Model.WIDE);
            flyer = new TestSkins.FakePlayer(mc().level, "caped", skin);
            flyer.setPos(0.0, 10.0, 0.0);
            flyer.abilities.flying = true;
            mc().level.putNonPlayerEntity(flyer.getId(), flyer);
            FAKES.clear();
            FAKES.add(flyer);
            turnFakes(0.0F);
            camera(-3.0, 9.0, 0.0, -90.0F, 0.0F);
        });
        after(30, () -> shot("s09_cape_fast_flight"));
        after(1, () -> ModSettings.SUPERMAN_FLY.set(true));
        after(20, () -> shot("s09b_cape_superman"));
        after(1, () -> ModSettings.SUPERMAN_FLY.set(false));
        after(2, () -> flyer = null);
        after(30, () -> shot("s10_cape_hover"));
        after(10, () -> mc().stop());
    }

    /** Shoulder parrots are server state: tame two parrots on the integrated server and seat them. */
    private static void putParrotsOnShoulders() {
        MinecraftServer server = mc().getSingleplayerServer();
        UUID id = mc().player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            for (int i = 0; i < 2; i++) {
                Parrot parrot = EntityType.PARROT.create(player.getLevel());
                parrot.setVariant(i * 2);
                parrot.tame(player);
                parrot.moveTo(player.getX(), player.getY(), player.getZ());
                player.getLevel().addFreshEntity(parrot);
                parrot.setEntityOnShoulder(player);
            }
        });
    }

    /** Spyglass, goat horn, crossbow (loading, then loaded) from the front, then crawling in a glass tunnel. */
    private static void itemsTour() {
        after(20, () -> {
            mc().options.hideGui = true;
            cmd("time set 6000");
            cmd("kill @e[type=parrot]");
            cmd("kill @e[type=boat]");
            cmd("clear @s");
            cmd("fill -12 4 -12 12 20 60 air");
            cmd("fill -12 2 -12 12 3 60 grass_block");
            cmd("tp @s 0 4 0 0 0");
            fly(false);
            mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            cmd("replaceitem entity @s weapon.mainhand spyglass");
        });
        after(20, () -> press(mc().options.keyUse, true));
        after(15, () -> shot("i01_spyglass"));
        after(2, () -> {
            press(mc().options.keyUse, false);
            cmd("item replace entity @s weapon.mainhand with goat_horn[instrument=\"minecraft:ponder_goat_horn\"]");
        });
        after(10, () -> press(mc().options.keyUse, true));
        after(10, () -> shot("i02_horn"));
        after(1, () -> {
            mc().options.setCameraType(CameraType.FIRST_PERSON);
            sideDistance = 3.0;
            sideCam = new ArmorStand(EntityType.ARMOR_STAND, mc().level);
        });
        after(3, () -> shot("i02b_side_horn"));
        after(1, () -> {
            sideCam = null;
            mc().setCameraEntity(mc().player);
            mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        });
        after(2, () -> {
            press(mc().options.keyUse, false);
            cmd("replaceitem entity @s weapon.mainhand crossbow");
            cmd("give @s arrow 8");
        });
        after(10, () -> press(mc().options.keyUse, true));
        after(12, () -> shot("i03_crossbow_charge"));
        after(30, () -> press(mc().options.keyUse, false));
        after(10, () -> shot("i04_crossbow_loaded"));
        after(2, () -> {
            mc().options.setCameraType(CameraType.FIRST_PERSON);
            sideDistance = 3.0;
            sideCam = new ArmorStand(EntityType.ARMOR_STAND, mc().level);
        });
        after(10, () -> shot("i05_side_crossbow_loaded"));
        // Crawling: a one block high glass tunnel.
        after(2, () -> {
            cmd("clear @s");
            cmd("fill -1 5 -2 1 5 20 glass");
            cmd("tp @s 0 4 0 0 0");
        });
        after(20, () -> shot("i06_side_crawl_idle"));
        after(2, () -> press(mc().options.keyUp, true));
        after(15, () -> shot("i07_side_crawl_a"));
        after(4, () -> shot("i08_side_crawl_b"));
        after(2, () -> {
            stopMoving();
            sideCam = null;
            mc().setCameraEntity(mc().player);
            mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        });
        after(10, () -> shot("i09_front_crawl"));
        after(2, () -> {
            cmd("fill -1 5 -2 1 5 20 air");
            mc().stop();
        });
    }

    /** Rowing a boat forward, side view, several frames of the paddle cycle. */
    private static void boatTour() {
        after(20, () -> {
            mc().options.hideGui = true;
            cmd("kill @e[type=parrot]");
            cmd("clear @s");
            cmd("time set 6000");
            cmd("fill -12 4 -12 12 20 60 air");
            cmd("fill -12 2 -12 12 3 60 water");
            cmd("tp @s 0 4 0 0 0");
            cmd("summon boat 0 3 0 {Type:\"oak\"}");
            fly(false);
        });
        after(20, () -> rideNearest("boat"));
        after(10, () -> {
            sideDistance = 3.0;
            mc().options.setCameraType(CameraType.FIRST_PERSON);
            sideCam = new ArmorStand(EntityType.ARMOR_STAND, mc().level);
            press(mc().options.keyUp, true);
        });
        after(20, () -> shot("b01_row"));
        after(3, () -> shot("b02_row"));
        after(3, () -> shot("b03_row"));
        after(2, () -> {
            stopMoving();
            sideCam = null;
            mc().setCameraEntity(mc().player);
            mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            press(mc().options.keyUp, true);
        });
        after(10, () -> shot("b04_row_back"));
        after(2, () -> {
            stopMoving();
            rideNearest(null);
            cmd("kill @e[type=boat]");
            mc().stop();
        });
    }

    /** Animated player switched off and on again while walking, with a sword and a shield (vanilla pose check). */
    private static void toggleTour() {
        after(20, () -> {
            mc().options.hideGui = true;
            cmd("gamerule doDaylightCycle false");
            cmd("time set 6000");
            cmd("kill @e[type=parrot]");
            cmd("clear @s");
            cmd("fill -8 4 -8 8 10 40 air");
            cmd("fill -8 3 -8 8 3 40 grass_block");
            cmd("tp @s 0 4 0 0 0");
            cmd("replaceitem entity @s weapon.mainhand iron_sword");
            cmd("replaceitem entity @s weapon.offhand shield");
            fly(false);
            sideDistance = 3.0;
            mc().options.setCameraType(CameraType.FIRST_PERSON);
            sideCam = new ArmorStand(EntityType.ARMOR_STAND, mc().level);
        });
        after(20, () -> press(mc().options.keyUp, true));
        after(20, () -> shot("t01_walk_on"));
        after(2, () -> ModSettings.ENABLED.set(false));
        after(10, () -> shot("t02_walk_off"));
        after(2, () -> {
            stopMoving();
            press(mc().options.keyShift, true);
        });
        after(15, () -> shot("t03_sneak_off"));
        after(2, () -> {
            press(mc().options.keyShift, false);
            ModSettings.ENABLED.set(true);
            press(mc().options.keyUp, true);
        });
        after(15, () -> shot("t04_walk_on_again"));
        after(2, () -> {
            stopMoving();
            mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            mc().setCameraEntity(mc().player);
            sideCam = null;
            ModSettings.ENABLED.set(false);
        });
        after(10, () -> shot("t05_front_off"));
        after(2, () -> ModSettings.ENABLED.set(true));
        after(10, () -> shot("t06_front_on"));
        after(5, () -> {
            cmd("clear @s");
            mc().stop();
        });
    }

    /** Rounded mesh limbs (forearms, lower legs, chest) against plain cubes, close side view, same frame pairs. */
    private static void limbsTour() {
        after(20, () -> {
            ModSettings.resetAll();
            ModSettings.INTENSITY.set(150);
            SettingsScreen screen = new SettingsScreen(null);
            mc().setScreen(screen);
            screen.rotatePreview(-50.0F);
        });
        after(3, () -> showOption("AnimationIntensity"));
        String[] frames = {"l01_walk", "l02_walk", "l03_walk"};
        for (String frame : frames) {
            after(7, () -> freezePreview(true));
            after(1, () -> shot(frame + "_rounded"));
            after(1, () -> ModSettings.ROUNDED_LIMBS.set(false));
            after(1, () -> shot(frame + "_cubes"));
            after(1, () -> {
                ModSettings.ROUNDED_LIMBS.set(true);
                freezePreview(false);
            });
        }
        after(2, () -> showOption("RoundedLimbs"));
        after(80, () -> freezePreview(true));
        after(1, () -> shot("l04_hover_rounded"));
        after(1, () -> ModSettings.ROUNDED_LIMBS.set(false));
        after(1, () -> shot("l04_hover_cubes"));
        after(2, () -> {
            ModSettings.ROUNDED_LIMBS.set(true);
            if (mc().screen instanceof SettingsScreen screen) {
                screen.rotatePreview(-25.0F);
            }
        });
        after(2, () -> shot("l05_side_rounded"));
        after(1, () -> ModSettings.ROUNDED_LIMBS.set(false));
        after(1, () -> shot("l05_side_cubes"));
        // Test skin with a second layer (checkerboard), bent at the joints, from behind.
        after(1, () -> {
            if (mc().screen instanceof SettingsScreen screen) {
                screen.rotatePreview(-60.0F);
            }
        });
        after(2, () -> shot("l05_back_cubes_steve"));
        after(1, () -> ModSettings.ROUNDED_LIMBS.set(true));
        after(1, () -> shot("l05_back_rounded_steve"));
        after(1, () -> {
            ModSettings.ROUNDED_LIMBS.set(false);
            if (mc().screen instanceof SettingsScreen screen) {
                screen.previewSkin(TestSkins.generate("limbs_layers", false));
            }
        });
        after(1, () -> ModSettings.SKIN_LAYERS_3D.set(false));
        after(2, () -> shot("l05_back_cubes_edges"));
        after(1, () -> ModSettings.SKIN_LAYERS_3D.set(true));
        after(2, () -> shot("l05_back_cubes_ownskin"));
        after(1, () -> ModSettings.ROUNDED_LIMBS.set(true));
        after(1, () -> shot("l05_back_rounded_ownskin"));
        // Armor follows the same style (in game, on the player).
        after(2, () -> {
            ModSettings.ROUNDED_LIMBS.set(true);
            freezePreview(false);
            mc().setScreen(null);
            mc().options.hideGui = true;
            cmd("replaceitem entity @s armor.chest iron_chestplate");
            cmd("replaceitem entity @s armor.legs iron_leggings");
            cmd("replaceitem entity @s armor.feet iron_boots");
            sideDistance = 2.2;
            mc().options.setCameraType(CameraType.FIRST_PERSON);
            sideCam = new ArmorStand(EntityType.ARMOR_STAND, mc().level);
            press(mc().options.keyShift, true);
        });
        after(25, () -> shot("l06_armor_sneak_rounded"));
        after(1, () -> ModSettings.ROUNDED_LIMBS.set(false));
        after(1, () -> shot("l06_armor_sneak_cubes"));
        after(2, () -> {
            press(mc().options.keyShift, false);
            cmd("clear @s");
            ModSettings.resetAll();
        });
        after(10, () -> mc().stop());
    }

    /** Settings screens (Mods list, config screen) and live effect of the options on a test skin. */
    private static void configTour() {
        after(20, () -> {
            mc().options.hideGui = true;
            cmd("gamerule doDaylightCycle false");
            cmd("time set 6000");
            cmd("weather clear");
            cmd("fill -8 4 -8 8 10 40 air");
            cmd("fill -8 3 -8 8 3 40 grass_block");
            cmd("tp @s 4 4 -4 0 0");
            mc().options.setCameraType(CameraType.FIRST_PERSON);
        });
        after(20, () -> {
            TestSkins.FakePlayer fake = new TestSkins.FakePlayer(mc().level, "config_test",
                    TestSkins.skin(TestSkins.generate("config_test", false), false));
            fake.setPos(0.0, 4.0, -1.8);
            fake.xo = fake.getX();
            fake.yo = fake.getY();
            fake.zo = fake.getZ();
            fake.setOnGround(true);
            mc().level.putNonPlayerEntity(fake.getId(), fake);
            FAKES.add(fake);
            turnFakes(180.0F);
            // The fake faces north (yaw 180), towards the camera; the player stands aside, out of the shot.
            camera(0.0, 4.6, -4.2, 0.0F, 5.0F);
        });
        after(30, () -> shot("k01_options_on"));
        after(2, () -> {
            ModSettings.BETTER_HAT.set(false);
            ModSettings.SKIN_LAYERS_3D.set(false);
            ModSettings.ANIMATE_FACE.set(false);
        });
        after(5, () -> shot("k02_options_off"));
        after(2, () -> {
            ModSettings.resetAll();
            ModSettings.IDLE_ANIMATION.set(false);
        });
        after(5, () -> shot("k02b_idle_off"));
        after(2, () -> {
            ModSettings.resetAll();
            ModSettings.ENABLED.set(false);
        });
        after(5, () -> shot("k02c_mod_disabled"));
        after(2, () -> {
            ModSettings.resetAll();
            ModSettings.APPLY_TO.set(ModSettings.ApplyTo.SELF);
        });
        after(5, () -> shot("k02d_only_me"));
        after(2, () -> {
            ModSettings.resetAll();
            ModSettings.ANIMATION_DISTANCE.set(8);
            camera(0.0, 4.6, -14.0, 0.0F, 5.0F);
        });
        after(5, () -> shot("k02e_distance_8"));
        after(2, () -> {
            ModSettings.resetAll();
            sideCam = null;
            mc().setCameraEntity(mc().player);
            mc().options.hideGui = false;
            mc().setScreen(modListScreen.apply(null));
        });
        after(20, () -> shot("k03_mod_list"));
        after(2, () -> mc().setScreen(configScreen.apply(modListScreen.apply(null))));
        after(30, () -> shot("k04_config_screen"));
        after(2, () -> {
            if (mc().screen instanceof SettingsScreen screen) {
                screen.useOwnSkin(true);
                screen.showOption("AnimateFace");
            }
        });
        after(20, () -> shot("k04b_preview_own_skin"));
        after(2, () -> {
            if (mc().screen instanceof SettingsScreen screen) {
                screen.useOwnSkin(false);
            }
        });
        // Demo of each option in the preview, with the option on then off.
        String[][] demos = {{"SwordAnimation", "k05_sword"}, {"SupermanFly", "k06_superman"}, {"HungerEyebrows", "k07_hunger"},
                {"BreathlessMouth", "k08_breathless"}, {"AnimationIntensity", "k10_intensity"}};
        for (String[] demo : demos) {
            after(2, () -> showOption(demo[0]));
            after(25, () -> shot(demo[1]));
        }
        after(2, () -> {
            ModSettings.SUPERMAN_FLY.set(true);
            showOption("SupermanFly");
        });
        after(25, () -> shot("k06b_superman_on"));
        after(2, () -> {
            ModSettings.resetAll();
            ModSettings.INTENSITY.set(150);
            showOption("AnimationIntensity");
        });
        after(10, () -> shot("k10b_intensity_150"));
        after(2, () -> {
            ModSettings.resetAll();
            ModSettings.ENABLED.set(false);
        });
        after(25, () -> shot("k11_preview_vanilla"));
        // Same screen from the title screen (no world, no player entity).
        after(2, () -> {
            ModSettings.resetAll();
            leavingWorld = true;
            mc().level.disconnect();
            mc().clearLevel();
        });
        after(40, () -> mc().setScreen(new SettingsScreen(new TitleScreen())));
        after(30, () -> shot("k12_title_screen_preview"));
        after(2, () -> {
            if (mc().screen instanceof SettingsScreen screen) {
                screen.useOwnSkin(true);
            }
        });
        after(40, () -> shot("k13_title_own_skin"));
        after(10, () -> mc().stop());
    }

    private static void freezePreview(boolean frozen) {
        if (mc().screen instanceof SettingsScreen screen) {
            screen.freezePreview(frozen);
        }
    }

    private static void showOption(String key) {
        if (mc().screen instanceof SettingsScreen screen) {
            screen.showOption(key);
        }
    }

    private static void turnFakes(float yaw) {
        for (TestSkins.FakePlayer fake : FAKES) {
            fake.yRot = yaw;
            fake.yRotO = yaw;
            fake.yBodyRot = yaw;
            fake.yBodyRotO = yaw;
            fake.yHeadRot = yaw;
            fake.yHeadRotO = yaw;
        }
    }

    private static void camera(double x, double y, double z, float yaw, float pitch) {
        fixedCam = new double[]{x, y, z, yaw, pitch};
        if (sideCam == null) {
            sideCam = new ArmorStand(EntityType.ARMOR_STAND, mc().level);
        }
    }

    private static void fullTour() {
        after(20, () -> {
            mc().options.hideGui = true;
            mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            cmd("clear @s");
            cmd("gamerule doDaylightCycle false");
            cmd("time set 6000");
            cmd("weather clear");
            cmd("tp @s 0 5 0 0 0");
            cmd("fill -8 4 -8 8 10 40 air");
            cmd("fill -8 3 -8 8 3 40 grass_block");
            fly(false);
        });
        after(40, () -> shot("01_idle_front"));
        after(10, () -> press(mc().options.keyUp, true));
        after(30, () -> shot("02_walk"));
        after(10, () -> press(mc().options.keySprint, true));
        after(30, () -> shot("03_sprint"));
        after(10, () -> {
            stopMoving();
            press(mc().options.keyShift, true);
        });
        after(25, () -> shot("04_sneak"));
        after(5, () -> {
            press(mc().options.keyShift, false);
            cmd("tp @s 0 5 0 0 0");
            cmd("replaceitem entity @s armor.head diamond_helmet");
            cmd("replaceitem entity @s armor.chest diamond_chestplate");
            cmd("replaceitem entity @s armor.legs diamond_leggings");
            cmd("replaceitem entity @s armor.feet diamond_boots");
            cmd("replaceitem entity @s weapon.mainhand diamond_sword");
        });
        after(40, () -> shot("05_armor_sword"));
        after(5, () -> mc().player.swing(InteractionHand.MAIN_HAND));
        after(2, () -> shot("06_swing"));
        after(13, () -> press(mc().options.keyJump, true));
        after(5, () -> shot("07_jump"));
        after(1, () -> press(mc().options.keyJump, false));
        after(14, () -> mc().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        after(10, () -> shot("08_back"));
        after(5, () -> {
            mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            cmd("replaceitem entity @s armor.head air");
            cmd("replaceitem entity @s armor.chest leather_chestplate{display:{color:16711680}}");
            cmd("replaceitem entity @s weapon.mainhand bread");
        });
        after(10, () -> press(mc().options.keyUse, true));
        after(15, () -> shot("09_eat"));
        after(5, () -> {
            press(mc().options.keyUse, false);
            cmd("replaceitem entity @s weapon.mainhand bow");
        });
        after(5, () -> press(mc().options.keyUse, true));
        after(20, () -> shot("10_bow"));
        after(5, () -> {
            press(mc().options.keyUse, false);
            cmd("replaceitem entity @s weapon.mainhand torch");
            fly(true);
            press(mc().options.keyUp, true);
        });
        after(25, () -> shot("11_fly"));

        // Side view.
        after(5, () -> {
            stopMoving();
            fly(false);
            cmd("tp @s 0 5 0 0 0");
            cmd("clear @s");
            cmd("replaceitem entity @s weapon.mainhand iron_sword");
            cmd("replaceitem entity @s weapon.offhand shield");
            sideCam = new ArmorStand(EntityType.ARMOR_STAND, mc().level);
            mc().options.setCameraType(CameraType.FIRST_PERSON);
            mc().setCameraEntity(sideCam);
        });
        after(30, () -> shot("13_side_idle"));
        after(5, () -> press(mc().options.keyUp, true));
        after(30, () -> shot("14_side_walk"));
        after(5, () -> press(mc().options.keySprint, true));
        after(30, () -> shot("15_side_sprint"));
        after(5, () -> stopMoving());
        after(20, () -> mc().player.swing(InteractionHand.MAIN_HAND));
        after(3, () -> shot("16_side_swing"));
        after(10, () -> press(mc().options.keyShift, true));
        after(25, () -> shot("17_side_sneak"));
        after(5, () -> {
            press(mc().options.keyShift, false);
            press(mc().options.keyUse, true); // raise shield (off hand)
        });
        after(20, () -> shot("18_side_block"));
        after(5, () -> {
            press(mc().options.keyUse, false);
            cmd("tp @s 0 5 0 0 0");
            cmd("fill -6 1 -6 6 6 40 water");
        });
        after(20, () -> press(mc().options.keyUp, true));
        after(40, () -> shot("19_side_swim"));
        after(5, () -> {
            stopMoving();
            cmd("fill -8 1 -8 8 10 40 air");
            cmd("fill -8 1 -8 8 3 40 grass_block");
            cmd("tp @s 0 4 0 0 0");
            cmd("summon horse 0 4 0 {Tame:1b,SaddleItem:{id:\"minecraft:saddle\",Count:1b}}");
        });
        after(20, () -> rideNearest("horse"));
        after(20, () -> shot("20_side_ride"));
        after(5, () -> {
            rideNearest(null);
            cmd("kill @e[type=horse]");
            cmd("tp @s 0 7 0 0 0");
            fly(true);
        });
        after(25, () -> shot("22_side_hover"));
        after(5, () -> press(mc().options.keyUp, true));
        after(25, () -> shot("23_side_fly_move"));
        after(5, () -> {
            stopMoving();
            fly(false);
            cmd("fill -8 1 -8 8 10 60 water");
            cmd("tp @s 0 3 0 0 0");
        });
        after(20, () -> {
            press(mc().options.keyUp, true);
            press(mc().options.keySprint, true);
        });
        after(40, () -> shot("24_side_swim_sprint"));
        after(5, () -> {
            stopMoving();
            cmd("fill -8 1 -8 8 10 60 air");
            cmd("fill -8 1 -8 8 3 60 grass_block");
            cmd("replaceitem entity @s armor.chest elytra");
            cmd("tp @s 0 4 0 0 0");
        });
        after(20, () -> shot("25_side_elytra_idle"));
        after(5, () -> cmd("tp @s 0 45 0 0 25"));
        after(8, () -> {
            mc().player.startFallFlying();
            mc().player.connection.send(new ServerboundPlayerCommandPacket(mc().player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
        });
        after(20, () -> shot("26_side_elytra_glide"));
        after(2, () -> {
            mc().setCameraEntity(mc().player);
            sideCam = null;
            mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        });
        after(3, () -> shot("27_back_elytra_glide"));
        // Trident: charging, then a riptide spin in water.
        after(5, () -> {
            cmd("tp @s 0 4 0 0 0");
            cmd("clear @s");
            cmd("replaceitem entity @s weapon.mainhand trident");
            mc().options.setCameraType(CameraType.FIRST_PERSON);
            sideCam = new ArmorStand(EntityType.ARMOR_STAND, mc().level);
        });
        after(20, () -> press(mc().options.keyUse, true));
        after(15, () -> shot("28_side_trident_charge"));
        after(2, () -> {
            press(mc().options.keyUse, false);
            cmd("fill -8 1 -8 8 7 60 water");
            cmd("tp @s 0 4 0 0 0");
            cmd("replaceitem entity @s weapon.mainhand trident{Enchantments:[{id:\"minecraft:riptide\",lvl:3}]}");
        });
        after(20, () -> press(mc().options.keyUse, true));
        after(15, () -> press(mc().options.keyUse, false));
        after(3, () -> shot("29_side_riptide"));
        // Parrots on both shoulders, standing then walking.
        after(40, () -> {
            cmd("fill -8 1 -8 8 10 60 air");
            cmd("fill -8 1 -8 8 3 60 grass_block");
            cmd("tp @s 0 4 0 0 0");
            cmd("clear @s");
        });
        after(20, DebugHarness::putParrotsOnShoulders);
        after(10, () -> {
            sideCam = null;
            mc().setCameraEntity(mc().player);
            mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        });
        after(10, () -> shot("30_parrots_front"));
        after(2, () -> {
            mc().options.setCameraType(CameraType.FIRST_PERSON);
            sideCam = new ArmorStand(EntityType.ARMOR_STAND, mc().level);
            press(mc().options.keyUp, true);
        });
        after(20, () -> shot("31_side_parrots_walk"));
        after(2, () -> {
            stopMoving();
            cmd("tp @s 0 4 0 0 0");
            cmd("clear @s");
            mc().setCameraEntity(mc().player);
            sideCam = null;
            mc().gui.getChat().clearMessages(false);
            mc().getToasts().clear();
            // In creative, InventoryScreen immediately becomes the creative inventory, which has no player view.
            cmd("gamemode survival");
        });
        after(5, () -> {
            mc().options.hideGui = false;
            mc().setScreen(new InventoryScreen(mc().player));
        });
        after(15, () -> shot("21_inventory"));
        after(10, () -> mc().stop());
    }

    /** The camera entity of side views, or null (Fabric's entry point draws the player for it). */
    static ArmorStand sideCamera() {
        return sideCam;
    }

    /** Called by the loader's debug entry point at the end of every client tick. */
    static void onTick() {
        if (!ENABLED) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (leavingWorld) {
                Runnable step = STEPS.get(++tick);
                if (step != null) {
                    step.run();
                }
                return;
            }
            if (tick > 0) {
                // Lost the world mid-scenario (kicked, crash...): fail fast instead of idling on the menu.
                System.out.println("[AnimatedPlayer debug] ERROR: left the world at tick " + tick + ", stopping");
                mc.stop();
                return;
            }
            if (!started && mc.getOverlay() == null && mc.screen != null) {
                started = true;
                mc.options.pauseOnLostFocus = false;
                if (mc.getLevelSource().levelExists(WORLD)) {
                    mc.loadLevel(WORLD);
                } else {
                    // Same as the Superflat preset of the create world screen.
                    RegistryAccess.RegistryHolder registries = RegistryAccess.builtin();
                    Registry<Biome> biomes = registries.registryOrThrow(Registry.BIOME_REGISTRY);
                    Registry<DimensionType> dimensions = registries.registryOrThrow(Registry.DIMENSION_TYPE_REGISTRY);
                    Registry<NoiseGeneratorSettings> noise = registries.registryOrThrow(Registry.NOISE_GENERATOR_SETTINGS_REGISTRY);
                    WorldGenSettings generation = new WorldGenSettings(42L, false, false, WorldGenSettings.withOverworld(dimensions,
                            DimensionType.defaultDimensions(dimensions, biomes, noise, 42L),
                            new FlatLevelSource(FlatLevelGeneratorSettings.getDefault(biomes))));
                    LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), DataPackConfig.DEFAULT);
                    mc.createLevel(WORLD, settings, registries, generation);
                }
            }
            return;
        }
        if (mc.screen != null && !(mc.screen instanceof InventoryScreen) && !(mc.screen instanceof SettingsScreen)
                && !"config".equals(System.getProperty("animatedplayer.debug.scenario"))) {
            mc.setScreen(null);
        }
        LocalPlayer player = mc.player;
        if (flyer != null) {
            flyer.xo = flyer.getX();
            flyer.yo = flyer.getY();
            flyer.zo = flyer.getZ();
            flyer.setPos(flyer.getX(), flyer.getY(), flyer.getZ() + 1.0);
            fixedCam[2] += 1.0;
        }
        if (sideCam != null && fixedCam != null) {
            sideCam.setPos(fixedCam[0], fixedCam[1], fixedCam[2]);
            sideCam.xo = fixedCam[0];
            sideCam.yo = fixedCam[1];
            sideCam.zo = fixedCam[2] - (flyer != null ? 1.0 : 0.0);
            sideCam.yRot = (float) fixedCam[3];
            sideCam.yRotO = (float) fixedCam[3];
            sideCam.yHeadRot = (float) fixedCam[3];
            sideCam.yHeadRotO = (float) fixedCam[3];
            sideCam.xRot = (float) fixedCam[4];
            sideCam.xRotO = (float) fixedCam[4];
            if (mc.getCameraEntity() != sideCam) {
                mc.setCameraEntity(sideCam);
            }
        } else if (sideCam != null) {
            sideCam.setPos(player.getX() - sideDistance, player.getY(), player.getZ());
            sideCam.xo = player.xo - sideDistance;
            sideCam.yo = player.yo;
            sideCam.zo = player.zo;
            sideCam.yRot = -90.0F;
            sideCam.yRotO = -90.0F;
            sideCam.yHeadRot = -90.0F;
            sideCam.yHeadRotO = -90.0F;
            sideCam.xRot = 10.0F;
            sideCam.xRotO = 10.0F;
            if (mc.getCameraEntity() != sideCam) {
                mc.setCameraEntity(sideCam);
            }
        }
        Runnable step = STEPS.get(++tick);
        if (step != null) {
            step.run();
        }
    }

    private static void fly(boolean flying) {
        LocalPlayer player = Minecraft.getInstance().player;
        player.abilities.flying = flying;
        player.onUpdateAbilities();
    }

    private static void stopMoving() {
        Minecraft mc = Minecraft.getInstance();
        press(mc.options.keySprint, false);
        press(mc.options.keyUp, false);
        mc.player.setSprinting(false);
    }

    private static void press(KeyMapping key, boolean down) {
        key.setDown(down);
    }

    /** Only sends commands a mod registered when that mod is loaded, so runs without it stay error-free. */
    private static void cmdIfExists(String root, String command) {
        MinecraftServer server = mc().getSingleplayerServer();
        if (server != null && server.getCommands().getDispatcher().getRoot().getChild(root) != null) {
            cmd(command);
        }
    }

    /** Mounts the nearest entity of that type, or dismounts with null (no /ride command before 1.19.4). */
    private static void rideNearest(String type) {
        MinecraftServer server = mc().getSingleplayerServer();
        UUID id = mc().player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (type == null) {
                player.stopRiding();
                return;
            }
            EntityType.byString(type).ifPresent(entityType -> player.getLevel()
                    .getEntities(entityType, player.getBoundingBox().inflate(8.0), entity -> true)
                    .stream().findFirst().ifPresent(entity -> player.startRiding(entity, true)));
        });
    }

    private static void cmd(String command) {
        Minecraft.getInstance().player.chat("/" + command);
    }

    private static void shot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.getMainRenderTarget(), msg -> System.out.println("[AnimatedPlayer debug] " + msg.getString()));
    }
}
