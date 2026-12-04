package dev.hangel.animatedplayer.debug;

import dev.hangel.animatedplayer.config.ModSettings;
import dev.hangel.animatedplayer.config.SettingsScreen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.EntityParrot;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.CPacketEntityAction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

/**
 * Dev-only test driver (runDebugClient): creates/opens a flat creative world, poses the player through the
 * animations and saves screenshots to run/screenshots, then quits. Not part of the shipped jar.
 * Scenarios (-Pscenario=): full (default), skins, config, toggle.
 */
public final class DebugHarness {
    /** Loader-specific screens, set by the loader's debug entry point (DebugForge). */
    static UnaryOperator<GuiScreen> modListScreen = parent -> null;

    private static final String WORLD = "aptest";
    private static final boolean ENABLED = Boolean.getBoolean("animatedplayer.debug");
    private static final Map<Integer, Runnable> STEPS = new HashMap<>();
    private static boolean started;
    /** Set when a scenario leaves the world on purpose: steps keep running on the title screen. */
    private static boolean leavingWorld;
    private static int tick;
    private static int cursor;
    /** Client-only entity used as a side camera that follows the player at 3 blocks on its right. */
    private static EntityArmorStand sideCam;
    /** x, y, z, yaw, pitch of a fixed camera (skins tour), or null to follow the player. */
    private static double[] fixedCam;
    private static final List<TestSkins.FakePlayer> FAKES = new ArrayList<>();
    private static int nextFakeId = -1000;

    private DebugHarness() {
    }

    private static void after(int delay, Runnable action) {
        cursor += delay;
        STEPS.put(cursor, action);
    }

    private static Minecraft mc() {
        return Minecraft.getMinecraft();
    }

    static {
        String scenario = System.getProperty("animatedplayer.debug.scenario");
        if ("skins".equals(scenario)) {
            skinsTour();
        } else if ("config".equals(scenario)) {
            configTour();
        } else if ("toggle".equals(scenario)) {
            toggleTour();
        } else {
            fullTour();
        }
    }

    private static void flatArena() {
        cmd("clear @s");
        cmd("gamerule doDaylightCycle false");
        cmd("time set 6000");
        cmd("weather clear");
        cmd("fill -8 4 -8 8 10 40 air");
        cmd("fill -8 3 -8 8 3 40 grass");
    }

    private static void fullTour() {
        after(20, () -> {
            mc().gameSettings.hideGUI = true;
            mc().gameSettings.thirdPersonView = 2;
            flatArena();
            cmd("tp @s 0 4 0 0 0");
            fly(false);
        });
        after(40, () -> shot("01_idle_front"));
        after(10, () -> press(mc().gameSettings.keyBindForward, true));
        after(30, () -> shot("02_walk"));
        after(10, () -> press(mc().gameSettings.keyBindSprint, true));
        after(30, () -> shot("03_sprint"));
        after(10, () -> {
            stopMoving();
            press(mc().gameSettings.keyBindSneak, true);
        });
        after(25, () -> shot("04_sneak"));
        after(5, () -> {
            press(mc().gameSettings.keyBindSneak, false);
            cmd("tp @s 0 4 0 0 0");
            cmd("replaceitem entity @s slot.armor.head diamond_helmet");
            cmd("replaceitem entity @s slot.armor.chest diamond_chestplate");
            cmd("replaceitem entity @s slot.armor.legs diamond_leggings");
            cmd("replaceitem entity @s slot.armor.feet diamond_boots");
            cmd("replaceitem entity @s slot.weapon.mainhand diamond_sword");
        });
        after(40, () -> shot("05_armor_sword"));
        after(5, () -> mc().player.swingArm(EnumHand.MAIN_HAND));
        after(2, () -> shot("06_swing"));
        after(13, () -> press(mc().gameSettings.keyBindJump, true));
        after(5, () -> shot("07_jump"));
        after(1, () -> press(mc().gameSettings.keyBindJump, false));
        after(14, () -> mc().gameSettings.thirdPersonView = 1);
        after(10, () -> shot("08_back"));
        after(5, () -> {
            mc().gameSettings.thirdPersonView = 2;
            cmd("replaceitem entity @s slot.armor.head air");
            cmd("replaceitem entity @s slot.armor.chest leather_chestplate 1 0 {display:{color:16711680}}");
            cmd("replaceitem entity @s slot.weapon.mainhand bread");
        });
        after(10, () -> press(mc().gameSettings.keyBindUseItem, true));
        after(15, () -> shot("09_eat"));
        after(5, () -> {
            press(mc().gameSettings.keyBindUseItem, false);
            cmd("replaceitem entity @s slot.weapon.mainhand bow");
        });
        after(5, () -> press(mc().gameSettings.keyBindUseItem, true));
        after(20, () -> shot("10_bow"));
        after(5, () -> {
            press(mc().gameSettings.keyBindUseItem, false);
            cmd("replaceitem entity @s slot.weapon.mainhand torch");
            fly(true);
            press(mc().gameSettings.keyBindForward, true);
        });
        after(25, () -> shot("11_fly"));

        // Side view.
        after(5, () -> {
            stopMoving();
            fly(false);
            cmd("tp @s 0 4 0 0 0");
            cmd("clear @s");
            cmd("replaceitem entity @s slot.weapon.mainhand iron_sword");
            cmd("replaceitem entity @s slot.weapon.offhand shield");
            sideCam = new EntityArmorStand(mc().world);
            mc().gameSettings.thirdPersonView = 0;
        });
        after(30, () -> shot("13_side_idle"));
        after(5, () -> press(mc().gameSettings.keyBindForward, true));
        after(30, () -> shot("14_side_walk"));
        after(5, () -> press(mc().gameSettings.keyBindSprint, true));
        after(30, () -> shot("15_side_sprint"));
        after(5, DebugHarness::stopMoving);
        after(20, () -> mc().player.swingArm(EnumHand.MAIN_HAND));
        after(3, () -> shot("16_side_swing"));
        after(10, () -> press(mc().gameSettings.keyBindSneak, true));
        after(25, () -> shot("17_side_sneak"));
        after(5, () -> {
            press(mc().gameSettings.keyBindSneak, false);
            press(mc().gameSettings.keyBindUseItem, true); // raise shield (off hand)
        });
        after(20, () -> shot("18_side_block"));
        after(5, () -> {
            press(mc().gameSettings.keyBindUseItem, false);
            cmd("tp @s 0 4 0 0 0");
            cmd("fill -6 1 -6 6 6 40 water");
        });
        after(20, () -> press(mc().gameSettings.keyBindForward, true));
        after(40, () -> shot("19_side_swim"));
        after(5, () -> {
            stopMoving();
            cmd("fill -8 1 -8 8 10 40 air");
            cmd("fill -8 1 -8 8 3 40 grass");
            cmd("tp @s 0 4 0 0 0");
            cmd("summon horse 0 4 0 {Tame:1b,SaddleItem:{id:\"minecraft:saddle\",Count:1b}}");
        });
        after(20, () -> rideNearest(true));
        after(20, () -> shot("20_side_ride"));
        after(5, () -> {
            rideNearest(false);
            cmd("kill @e[type=horse]");
            cmd("tp @s 0 7 0 0 0");
            fly(true);
        });
        after(25, () -> shot("22_side_hover"));
        after(5, () -> press(mc().gameSettings.keyBindForward, true));
        after(25, () -> shot("23_side_fly_move"));
        after(5, () -> {
            stopMoving();
            fly(false);
            cmd("replaceitem entity @s slot.armor.chest elytra");
            cmd("tp @s 0 4 0 0 0");
        });
        after(20, () -> shot("25_side_elytra_idle"));
        after(5, () -> cmd("tp @s 0 45 0 0 25"));
        after(8, () -> mc().player.connection.sendPacket(new CPacketEntityAction(mc().player, CPacketEntityAction.Action.START_FALL_FLYING)));
        after(20, () -> shot("26_side_elytra_glide"));
        after(2, () -> {
            mc().setRenderViewEntity(mc().player);
            sideCam = null;
            mc().gameSettings.thirdPersonView = 1;
        });
        after(3, () -> shot("27_back_elytra_glide"));
        // Parrots on both shoulders, standing then walking.
        after(40, () -> {
            cmd("tp @s 0 4 0 0 0");
            cmd("clear @s");
        });
        after(20, DebugHarness::putParrotsOnShoulders);
        after(10, () -> mc().gameSettings.thirdPersonView = 2);
        after(20, () -> shot("30_parrots_front"));
        after(2, () -> {
            sideCam = new EntityArmorStand(mc().world);
            mc().gameSettings.thirdPersonView = 0;
            press(mc().gameSettings.keyBindForward, true);
        });
        after(20, () -> shot("31_side_parrots_walk"));
        after(2, () -> {
            stopMoving();
            sideCam = null;
            mc().setRenderViewEntity(mc().player);
            mc().gameSettings.thirdPersonView = 2;
            mc().gameSettings.hideGUI = false;
            mc().displayGuiScreen(new GuiInventory(mc().player));
        });
        after(15, () -> shot("21_inventory"));
        after(10, () -> mc().shutdown());
    }

    /** Fixed camera looking at a row of client-side players wearing test and default skins. */
    private static void skinsTour() {
        after(20, () -> {
            mc().gameSettings.hideGUI = true;
            mc().gameSettings.thirdPersonView = 0;
            flatArena();
            cmd("tp @s 0 4 -4 0 0");
        });
        after(20, () -> {
            String[] names = {"wide_test", "slim_test", "alex", "steve", "legacy"};
            boolean[] slim = {false, true, true, false, false};
            ResourceLocation[] skins = {
                    TestSkins.generate("wide_test", false),
                    TestSkins.generate("slim_test", true),
                    new ResourceLocation("textures/entity/alex.png"),
                    new ResourceLocation("textures/entity/steve.png"),
                    // The mod's copy of the default Steve (face animation pixels).
                    new ResourceLocation("animatedplayer", "textures/skins/wide/steve.png")};
            for (int i = 0; i < names.length; i++) {
                TestSkins.FakePlayer fake = new TestSkins.FakePlayer(mc().world, names[i], skins[i], null, slim[i]);
                place(fake, 3.0 - i * 2.0, 4.0, 4.0);
            }
            FAKES.get(1).setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            FAKES.get(2).setItemStackToSlot(EntityEquipmentSlot.OFFHAND, new ItemStack(Blocks.TORCH));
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
        after(2, () -> {
            for (TestSkins.FakePlayer fake : FAKES) {
                fake.setItemStackToSlot(EntityEquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
            }
            camera(0.0, 4.0, -1.5, 0.0F, 8.0F);
        });
        after(20, () -> shot("s07_elytra_back"));
        after(2, () -> turnFakes(90.0F));
        after(10, () -> shot("s08_elytra_side"));
        after(2, () -> {
            for (TestSkins.FakePlayer fake : FAKES) {
                fake.setItemStackToSlot(EntityEquipmentSlot.CHEST, ItemStack.EMPTY);
                fake.giveParrots();
            }
        });
        after(5, () -> shot("s08b_parrots_side"));
        after(2, () -> turnFakes(180.0F));
        after(5, () -> shot("s08c_parrots_front"));
        // A cape on a standing player.
        after(2, () -> {
            for (Entity fake : FAKES) {
                mc().world.removeEntityFromWorld(fake.getEntityId());
            }
            FAKES.clear();
            ResourceLocation cape = TestSkins.generateCape("cape");
            TestSkins.FakePlayer caped = new TestSkins.FakePlayer(mc().world, "caped", TestSkins.generate("caped", false), cape, false);
            place(caped, 0.0, 4.0, 2.0);
            turnFakes(0.0F);
            camera(0.0, 4.6, -1.0, 0.0F, 8.0F);
        });
        after(20, () -> shot("s09_cape_back"));
        after(2, () -> turnFakes(90.0F));
        after(10, () -> shot("s10_cape_side"));
        after(10, () -> mc().shutdown());
    }

    /** The settings screen and its preview, in game then from the title screen. */
    private static void configTour() {
        after(20, () -> {
            flatArena();
            cmd("tp @s 0 4 0 0 0");
            mc().gameSettings.hideGUI = false;
        });
        after(20, () -> mc().displayGuiScreen(modListScreen.apply(null)));
        after(20, () -> shot("k03_mod_list"));
        after(2, () -> mc().displayGuiScreen(new SettingsScreen(null)));
        after(30, () -> shot("k04_config_screen"));
        String[] options = {"SwordAnimation", "SupermanFly", "HungerEyebrows", "BreathlessMouth", "Intensity", "AnimateFace", "RoundedLimbs"};
        for (String option : options) {
            after(2, () -> {
                if (mc().currentScreen instanceof SettingsScreen) {
                    ((SettingsScreen) mc().currentScreen).showOption(option);
                }
            });
            after(30, () -> shot("k05_" + option));
        }
        after(2, () -> ModSettings.ENABLED.set(false));
        after(25, () -> shot("k11_preview_vanilla"));
        after(2, () -> {
            ModSettings.resetAll();
            leavingWorld = true;
            mc().world.sendQuittingDisconnectingPacket();
            mc().loadWorld(null);
            mc().displayGuiScreen(new GuiMainMenu());
        });
        after(40, () -> mc().displayGuiScreen(new SettingsScreen(new GuiMainMenu())));
        after(30, () -> shot("k12_title_screen_preview"));
        after(10, () -> mc().shutdown());
    }

    /** The mod turned off and on again while walking: the vanilla model must come back intact. */
    private static void toggleTour() {
        after(20, () -> {
            mc().gameSettings.hideGUI = true;
            flatArena();
            cmd("tp @s 0 4 0 0 0");
            cmd("replaceitem entity @s slot.weapon.mainhand iron_sword");
            cmd("replaceitem entity @s slot.weapon.offhand shield");
            sideCam = new EntityArmorStand(mc().world);
            mc().gameSettings.thirdPersonView = 0;
            press(mc().gameSettings.keyBindForward, true);
        });
        after(30, () -> shot("t01_walk_on"));
        after(2, () -> ModSettings.ENABLED.set(false));
        after(10, () -> shot("t02_walk_off"));
        after(2, () -> {
            stopMoving();
            press(mc().gameSettings.keyBindSneak, true);
        });
        after(15, () -> shot("t03_sneak_off"));
        after(2, () -> {
            press(mc().gameSettings.keyBindSneak, false);
            ModSettings.ENABLED.set(true);
            press(mc().gameSettings.keyBindForward, true);
        });
        after(15, () -> shot("t04_walk_on_again"));
        after(2, () -> {
            stopMoving();
            sideCam = null;
            mc().setRenderViewEntity(mc().player);
            mc().gameSettings.thirdPersonView = 2;
            ModSettings.ENABLED.set(false);
        });
        after(15, () -> shot("t05_front_off"));
        after(2, () -> ModSettings.ENABLED.set(true));
        after(15, () -> shot("t06_front_on"));
        after(5, () -> {
            ModSettings.resetAll();
            mc().shutdown();
        });
    }

    private static void place(TestSkins.FakePlayer fake, double x, double y, double z) {
        fake.setPosition(x, y, z);
        fake.prevPosX = fake.lastTickPosX = x;
        fake.prevPosY = fake.lastTickPosY = y;
        fake.prevPosZ = fake.lastTickPosZ = z;
        fake.onGround = true;
        mc().world.addEntityToWorld(nextFakeId--, fake);
        FAKES.add(fake);
    }

    private static void turnFakes(float yaw) {
        for (TestSkins.FakePlayer fake : FAKES) {
            fake.rotationYaw = fake.prevRotationYaw = yaw;
            fake.renderYawOffset = fake.prevRenderYawOffset = yaw;
            fake.rotationYawHead = fake.prevRotationYawHead = yaw;
        }
    }

    private static void camera(double x, double y, double z, float yaw, float pitch) {
        if (sideCam == null) {
            sideCam = new EntityArmorStand(mc().world);
        }
        fixedCam = new double[]{x, y, z, yaw, pitch};
    }

    /** Shoulder parrots are server state: tame two parrots on the integrated server and seat them. */
    private static void putParrotsOnShoulders() {
        MinecraftServer server = mc().getIntegratedServer();
        UUID id = mc().player.getUniqueID();
        server.addScheduledTask(() -> {
            EntityPlayerMP player = server.getPlayerList().getPlayerByUUID(id);
            for (int i = 0; i < 2; i++) {
                EntityParrot parrot = new EntityParrot(player.world);
                parrot.setVariant(i * 2);
                parrot.setTamedBy(player);
                parrot.setPosition(player.posX, player.posY, player.posZ);
                player.world.spawnEntity(parrot);
                parrot.setEntityOnShoulder(player);
            }
        });
    }

    /** Mounts the nearest horse, or dismounts (server side). */
    private static void rideNearest(boolean mount) {
        MinecraftServer server = mc().getIntegratedServer();
        UUID id = mc().player.getUniqueID();
        server.addScheduledTask(() -> {
            EntityPlayerMP player = server.getPlayerList().getPlayerByUUID(id);
            if (!mount) {
                player.dismountRidingEntity();
                return;
            }
            List<AbstractHorse> horses = player.world.getEntitiesWithinAABB(AbstractHorse.class, player.getEntityBoundingBox().grow(8.0));
            if (!horses.isEmpty()) {
                player.startRiding(horses.get(0), true);
            }
        });
    }

    /** Called by the loader's debug entry point at the end of every client tick. */
    static void onTick() {
        if (!ENABLED) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null) {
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
                mc.shutdown();
                return;
            }
            if (!started && mc.currentScreen instanceof GuiMainMenu) {
                started = true;
                mc.gameSettings.pauseOnLostFocus = false;
                if (mc.getSaveLoader().canLoadWorld(WORLD)) {
                    mc.launchIntegratedServer(WORLD, WORLD, null);
                } else {
                    WorldSettings settings = new WorldSettings(42L, GameType.CREATIVE, false, false, WorldType.FLAT);
                    settings.enableCommands();
                    mc.launchIntegratedServer(WORLD, WORLD, settings);
                }
            }
            return;
        }
        if (mc.currentScreen != null && !(mc.currentScreen instanceof GuiInventory) && !(mc.currentScreen instanceof SettingsScreen)
                && !"config".equals(System.getProperty("animatedplayer.debug.scenario"))) {
            mc.displayGuiScreen(null);
        }
        EntityPlayerSP player = mc.player;
        if (sideCam != null && fixedCam != null) {
            sideCam.setPosition(fixedCam[0], fixedCam[1], fixedCam[2]);
            sideCam.prevPosX = sideCam.lastTickPosX = fixedCam[0];
            sideCam.prevPosY = sideCam.lastTickPosY = fixedCam[1];
            sideCam.prevPosZ = sideCam.lastTickPosZ = fixedCam[2];
            aim(sideCam, (float) fixedCam[3], (float) fixedCam[4]);
        } else if (sideCam != null) {
            sideCam.setPosition(player.posX - 3.0, player.posY, player.posZ);
            sideCam.prevPosX = sideCam.lastTickPosX = player.prevPosX - 3.0;
            sideCam.prevPosY = sideCam.lastTickPosY = player.prevPosY;
            sideCam.prevPosZ = sideCam.lastTickPosZ = player.prevPosZ;
            aim(sideCam, -90.0F, 10.0F);
        }
        if (sideCam != null && mc.getRenderViewEntity() != sideCam) {
            mc.setRenderViewEntity(sideCam);
        }
        Runnable step = STEPS.get(++tick);
        if (step != null) {
            step.run();
        }
    }

    private static void aim(Entity entity, float yaw, float pitch) {
        entity.rotationYaw = entity.prevRotationYaw = yaw;
        entity.rotationPitch = entity.prevRotationPitch = pitch;
        if (entity instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase) entity;
            living.rotationYawHead = living.prevRotationYawHead = yaw;
        }
    }

    private static void fly(boolean flying) {
        EntityPlayerSP player = mc().player;
        player.capabilities.isFlying = flying;
        player.sendPlayerAbilities();
    }

    private static void stopMoving() {
        press(mc().gameSettings.keyBindSprint, false);
        press(mc().gameSettings.keyBindForward, false);
        mc().player.setSprinting(false);
    }

    private static void press(KeyBinding key, boolean down) {
        KeyBinding.setKeyBindState(key.getKeyCode(), down);
    }

    private static void cmd(String command) {
        mc().player.sendChatMessage("/" + command);
    }

    private static void shot(String name) {
        Minecraft mc = mc();
        System.out.println("[AnimatedPlayer debug] " + ScreenShotHelper.saveScreenshot(mc.gameDir, name + ".png",
                mc.displayWidth, mc.displayHeight, mc.getFramebuffer()).getUnformattedText());
    }
}
