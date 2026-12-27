package dev.hangel.animatedplayer.config;

import dev.hangel.animatedplayer.client.AnimatedState;
import dev.hangel.animatedplayer.client.ClientProxy;
import dev.hangel.animatedplayer.client.PlayerData;
import dev.hangel.animatedplayer.client.SkinInfo;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The animated player of the settings screen. No player entity is needed (it works from the title screen): the
 * mod's model is posed directly, with an animation state driven here to demonstrate the option being looked at.
 * Settings are read live by the model, so toggling an option changes the preview right away.
 */
public final class PlayerPreview {
    /** What the preview acts out. */
    public enum Demo {
        /** Stands, walks, sprints, in a loop. */
        CYCLE, IDLE, WALK, SWORD, CREATIVE_FLIGHT, EYEBROWS, HUNGER, BREATHLESS, LOOK_AROUND, VANILLA,
        /** Bent elbows and knees: sneaking, then hovering. */
        JOINTS,
        /** Single poses, for promotional renders. */
        SPRINT, JUMP, SNEAK, HOVER, EAT, CLIMB, SWIM, CRAWL
    }

    /** The mod's copy of the default wide Steve, with face animation pixels. */
    public static final Identifier STEVE = Identifier.fromNamespaceAndPath("animatedplayer", "textures/skins/wide/steve.png");

    private final PlayerData data = new PlayerData();
    private Demo demo = Demo.CYCLE;
    private int tick;
    private float limbSwing;
    private float prevLimbSwing;
    private float limbAmount;
    private float prevLimbAmount;
    private int swingTick = -1;
    private int foodLevel = 20;
    /** Body yaw, turned by dragging the preview. 180: facing the viewer; 205: turned towards the options on the left. */
    private float yaw = 205.0F;
    private boolean ownSkin;
    /** Skin shown instead of Steve / the player's skin (tests); its info must be readable by SkinInfo. */
    public Identifier skinOverride;
    /** Pauses the demo on its current frame (side-by-side comparisons). */
    public boolean frozen;
    /** Shows the sword in hand whatever the demo (promotional renders). */
    public boolean holdSword;
    /** Head straight ahead instead of following the mouse (promotional renders). */
    public boolean fixedHead;

    public void setDemo(Demo demo) {
        if (this.demo != demo) {
            this.demo = demo;
            this.tick = 0;
        }
    }

    public Demo demo() {
        return this.demo;
    }

    public void rotate(float degrees) {
        this.yaw += degrees;
    }

    public boolean usesOwnSkin() {
        return this.ownSkin;
    }

    public void setOwnSkin(boolean ownSkin) {
        this.ownSkin = ownSkin;
    }

    /** One game tick of the demo: the same state the mod's client tick computes for real players. */
    public void tick() {
        if (this.frozen) {
            return;
        }
        this.tick++;
        PlayerData d = this.data;
        boolean moving;
        boolean sprinting = false;
        boolean flying = false;
        boolean arch = false;
        boolean breathless = false;
        boolean sneaking = false;
        boolean forceHover = false;
        boolean jumping = false;
        boolean eating = false;
        boolean climbing = false;
        boolean swimming = false;
        boolean crawling = false;
        this.foodLevel = 20;
        switch (this.demo) {
            case CYCLE, VANILLA -> {
                int t = this.tick % 160;
                moving = t >= 40 && t < 140;
                sprinting = t >= 95 && t < 140;
            }
            case WALK -> moving = true;
            case SWORD -> {
                moving = false;
                arch = true;
                if (this.tick % 25 == 5) {
                    this.swingTick = 0;
                }
            }
            case CREATIVE_FLIGHT -> {
                moving = true;
                flying = true;
            }
            case EYEBROWS -> {
                moving = false;
                arch = this.tick % 60 < 30;
            }
            case JOINTS -> {
                int t = this.tick % 120;
                sneaking = t < 60;
                moving = sneaking;
                flying = !sneaking;
                forceHover = true;
            }
            case SPRINT -> {
                moving = true;
                sprinting = true;
            }
            case JUMP -> {
                // Jump every second: 12 ticks in the air, then landing.
                moving = true;
                jumping = this.tick % 20 < 12;
            }
            case SNEAK -> {
                moving = true;
                sneaking = true;
            }
            case HOVER -> {
                moving = false;
                flying = true;
                forceHover = true;
            }
            case EAT -> {
                moving = false;
                eating = true;
            }
            case CLIMB -> {
                moving = false;
                climbing = true;
            }
            case SWIM -> {
                moving = true;
                swimming = true;
            }
            case CRAWL -> {
                moving = true;
                crawling = true;
            }
            case HUNGER -> {
                moving = false;
                this.foodLevel = 2;
            }
            case BREATHLESS -> {
                moving = false;
                breathless = true;
            }
            default -> moving = false;
        }

        // Limb swing, as LivingEntity#calculateEntityAnimation (0.2 blocks/tick walking, 0.28 sprinting).
        this.prevLimbSwing = this.limbSwing;
        this.prevLimbAmount = this.limbAmount;
        float speed = moving ? Math.min(1.0F, (sprinting ? 0.28F : sneaking || crawling ? 0.065F : 0.2F) * 4.0F) : 0.0F;
        this.limbAmount += (speed - this.limbAmount) * 0.4F;
        this.limbSwing += this.limbAmount;

        // Arm swing (Player#swing: 6 ticks).
        if (this.swingTick >= 0 && ++this.swingTick > 6) {
            this.swingTick = -1;
        }

        d.moveBackwards = false;
        d.moveBackwards2 = d.moveBackwards;
        d.holdingSword = this.demo == Demo.SWORD && ModSettings.SWORD_ANIMATION.on();
        d.isAirborne = flying || jumping;
        d.prevEatTick = d.eatTick;
        d.eatTick = step(d.eatTick, eating, 8);
        d.prevClimbingTick = d.climbingTick;
        d.climbingTick = step(d.climbingTick, climbing, 8);
        d.prevClimbingOffset = d.climbingOffset;
        if (climbing) {
            d.climbingOffset += 0.6F;
        }
        d.prevSwimTick = d.swimTick;
        d.swimTick = swimming ? Math.min(16, d.swimTick + 1) : Math.max(0, d.swimTick - 2);
        d.prevSwimSwing = d.swimSwing;
        d.swimSwing += Math.min(this.limbAmount, 0.4F);
        d.prevCrawlTick = d.crawlTick;
        d.crawlTick = step(d.crawlTick, crawling, 6);
        d.prevSprintTick = d.sprintTick;
        d.sprintTick = step(d.sprintTick, sprinting, 8);
        d.prevBrowTick = d.browTick;
        d.browTick = step(d.browTick, arch || sprinting, 8);
        d.prevJumpTick = d.jumpTick;
        d.jumpTick = flying || jumping ? Math.min(10, d.jumpTick + 1) : 0;
        d.prevSneakTick = d.sneakTick;
        d.sneakTick = step(d.sneakTick, sneaking, 6);
        d.prevExhaustionTick = d.exhaustionTick;
        d.exhaustionTick = step(d.exhaustionTick, breathless, 10);
        boolean superman = flying && !forceHover && ModSettings.SUPERMAN_FLY.on();
        d.prevFlyingTick = d.flyingTick;
        d.flyingTick = step(d.flyingTick, superman, 5);
        d.prevHoverTick = d.hoverTick;
        d.hoverTick = step(d.hoverTick, flying && !superman, 5);
        d.prevPosTick = d.posTick;
        float pos = moving ? (d.moveBackwards ? -0.5F : 0.9F) : 0.0F;
        d.posTick = d.prevPosTick + (pos - d.prevPosTick) * 0.3F;
        d.prevPitch = d.pitch;
        d.pitch = d.pitch * 0.9F;
    }

    private static int step(int value, boolean up, int max) {
        return up ? Math.min(max, value + 1) : Math.max(0, value - 1);
    }

    /**
     * Draws the preview centred in the box, the head following the mouse (or looking around for that demo). The
     * player is drawn by the game's own player renderer from a render state made here, which carries the
     * preview's pose inputs to the mod's model (see AnimatedState).
     */
    public void render(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int mouseX, int mouseY, float partialTick) {
        if (this.frozen) {
            partialTick = 1.0F;
        }
        Identifier texture = STEVE;
        SkinInfo info = SkinInfo.get(STEVE);
        boolean slim = false;
        if (this.skinOverride != null && SkinInfo.get(this.skinOverride) != null) {
            texture = this.skinOverride;
            info = SkinInfo.get(this.skinOverride);
            slim = this.skinOverride.getPath().contains("/slim/");
        } else if (this.ownSkin) {
            PlayerSkin skin = ownSkin();
            // Same texture as in game: default skins are drawn with the mod's copies of them.
            Identifier own = skin.body().texturePath();
            Identifier animated = ClientProxy.animatedDefaultSkin(own);
            Identifier ownTexture = animated != null && ModSettings.ENABLED.on() ? animated : own;
            // The skin is shown even before its info is read (face animation then appears when it is).
            texture = ownTexture;
            info = SkinInfo.get(ownTexture);
            slim = skin.model() == PlayerModelType.SLIM;
        }
        this.data.textureInfo.setFrom(info);

        float cx = (x0 + x1) / 2.0F;
        float cy = (y0 + y1) / 2.0F;
        float size = Math.min((x1 - x0) * 0.6F, (y1 - y0) / 2.1F);
        float headYaw;
        float headPitch;
        if (this.demo == Demo.LOOK_AROUND) {
            float t = this.tick + partialTick;
            headYaw = Mth.sin(t * 0.06F) * 50.0F;
            headPitch = Mth.sin(t * 0.045F) * 20.0F;
        } else if (this.fixedHead) {
            headYaw = 0.0F;
            headPitch = 0.0F;
        } else {
            // Same mapping as the inventory player: the head turns towards the mouse.
            headYaw = Math.clamp((float) Math.atan((cx - mouseX) / 40.0F) * 40.0F, -60.0F, 60.0F)
                    * Mth.cos((this.yaw - 180.0F) * Mth.DEG_TO_RAD);
            headPitch = Math.clamp(-(float) Math.atan((cy - size * 0.9F - mouseY) / 40.0F) * 20.0F, -30.0F, 30.0F);
        }
        float swing = Mth.lerp(partialTick, this.prevLimbSwing, this.limbSwing);
        float amount = Mth.lerp(partialTick, this.prevLimbAmount, this.limbAmount);
        float attack = this.swingTick < 0 ? 0.0F : Math.min(1.0F, (this.swingTick + partialTick) / 6.0F);
        boolean sword = this.demo == Demo.SWORD || this.holdSword;

        AvatarRenderState state = new AvatarRenderState();
        state.entityType = EntityTypes.PLAYER;
        ClientAsset.Texture body = new ClientAsset.ResourceTexture(texture, texture);
        state.skin = PlayerSkin.insecure(body, null, null, slim ? PlayerModelType.SLIM : PlayerModelType.WIDE);
        state.boundingBoxWidth = 0.6F;
        state.boundingBoxHeight = 1.8F;
        state.bodyRot = this.yaw;
        state.yRot = headYaw;
        state.xRot = headPitch;
        state.walkAnimationPos = swing;
        state.walkAnimationSpeed = amount;
        state.ageInTicks = this.tick + partialTick;
        state.swingAnimation = attack;
        if (sword) {
            ItemStack stack = new ItemStack(Items.IRON_SWORD);
            state.rightHandItemStack = stack;
            state.rightArmPose = HumanoidModel.ArmPose.ITEM;
            Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.rightHandItemState, stack,
                    ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, null, null, 0);
        }
        ((AnimatedState) state).animatedplayer$setPreview(new AnimatedState.Preview(this.data, this.demo == Demo.VANILLA,
                this.foodLevel, swing, amount, this.tick + partialTick, headYaw, headPitch, partialTick, attack, sword));
        // Same placement as InventoryScreen#extractEntityInInventoryFollowsMouse.
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
        Vector3f translation = new Vector3f(0.0F, state.boundingBoxHeight / 2.0F, 0.0F);
        graphics.entity(state, size, translation, rotation, null, x0, y0, x1, y1);
    }

    /** The account's skin, looked up from its profile (default skin while it loads). */
    private static Supplier<PlayerSkin> ownSkinLookup;

    /** The player's own skin: the one drawn in game when in a world; otherwise looked up from the account's profile. */
    private static PlayerSkin ownSkin() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            return minecraft.player.getSkin();
        }
        if (ownSkinLookup == null) {
            ownSkinLookup = minecraft.getSkinManager().createLookup(minecraft.getGameProfile(), false);
        }
        return ownSkinLookup.get();
    }

}
