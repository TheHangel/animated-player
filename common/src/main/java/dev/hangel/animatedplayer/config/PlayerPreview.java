package dev.hangel.animatedplayer.config;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import dev.hangel.animatedplayer.client.ClientProxy;
import dev.hangel.animatedplayer.client.ModelPlayer;
import dev.hangel.animatedplayer.client.PlayerData;
import dev.hangel.animatedplayer.client.PlayerSkin;
import dev.hangel.animatedplayer.client.SkinInfo;
import dev.hangel.animatedplayer.compat.Mth;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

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
    public static final ResourceLocation STEVE = new ResourceLocation("animatedplayer", "textures/skins/wide/steve.png");

    private final PlayerData data = new PlayerData();
    private ModelPlayer wideModel;
    private ModelPlayer slimModel;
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
    public ResourceLocation skinOverride;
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

    /** Draws the preview centred in the box, the head following the mouse (or looking around for that demo). */
    public void render(int x0, int y0, int x1, int y1, int mouseX, int mouseY, float partialTick) {
        if (this.frozen) {
            partialTick = 1.0F;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        ResourceLocation texture = STEVE;
        SkinInfo info = SkinInfo.get(STEVE);
        boolean slim = false;
        if (this.skinOverride != null && SkinInfo.get(this.skinOverride) != null) {
            texture = this.skinOverride;
            info = SkinInfo.get(this.skinOverride);
            slim = this.skinOverride.getPath().contains("/slim/");
        } else if (this.ownSkin) {
            PlayerSkin skin = ownSkin();
            // Same texture as in game: default skins are drawn with the mod's copies of them.
            ResourceLocation animated = ClientProxy.animatedDefaultSkin(skin.texture());
            ResourceLocation ownTexture = animated != null && ModSettings.ENABLED.on() ? animated : skin.texture();
            // The skin is shown even before its info is read (face animation then appears when it is).
            texture = ownTexture;
            info = SkinInfo.get(ownTexture);
            slim = skin.model() == PlayerSkin.Model.SLIM;
        }
        this.data.textureInfo.setFrom(info);
        ModelPlayer model = this.model(slim);
        model.applyLayout(slim, true, true, true, true, true, true);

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
            headYaw = Mth.clamp((float) Math.atan((cx - mouseX) / 40.0F) * 40.0F, -60.0F, 60.0F)
                    * Mth.cos((this.yaw - 180.0F) * ((float) Math.PI / 180.0F));
            headPitch = Mth.clamp(-(float) Math.atan((cy - size * 0.9F - mouseY) / 40.0F) * 20.0F, -30.0F, 30.0F);
        }
        float swing = Mth.lerp(partialTick, this.prevLimbSwing, this.limbSwing);
        float amount = Mth.lerp(partialTick, this.prevLimbAmount, this.limbAmount);
        float attack = this.swingTick < 0 ? 0.0F : Math.min(1.0F, (this.swingTick + partialTick) / 6.0F);
        boolean sword = this.demo == Demo.SWORD || this.holdSword;
        if (this.demo == Demo.VANILLA) {
            model.poseVanillaPreview(this.data, swing, amount, headYaw, headPitch);
        } else {
            model.posePreview(this.data, this.foodLevel, swing, amount, this.tick + partialTick, headYaw, headPitch,
                    partialTick, attack, sword);
        }

        float bodyYaw = this.yaw;
        ScaledResolution resolution = new ScaledResolution(minecraft);
        int scale = resolution.getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x0 * scale, minecraft.displayHeight - y1 * scale, (x1 - x0) * scale, (y1 - y0) * scale);
        GlStateManager.enableColorMaterial();
        GlStateManager.pushMatrix();
        // Same transforms as GuiInventory#drawEntityOnScreen, then RenderLivingBase#doRender.
        GlStateManager.translate(cx, cy, 100.0F);
        GlStateManager.scale(size, size, -size);
        GlStateManager.translate(0.0F, 0.9F, 0.0F);
        GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);
        GlStateManager.rotate(180.0F - bodyYaw, 0.0F, 1.0F, 0.0F);
        RenderHelper.enableStandardItemLighting();
        GlStateManager.scale(-1.0F, -1.0F, 1.0F);
        GlStateManager.scale(0.9375F, 0.9375F, 0.9375F);
        GlStateManager.translate(0.0F, -1.501F, 0.0F);
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableDepth();
        GlStateManager.enableAlpha();
        GlStateManager.disableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        minecraft.getTextureManager().bindTexture(texture);
        if (this.demo == Demo.VANILLA) {
            // The vanilla parts, posed by poseVanillaPreview (rendering the vanilla model would pose them from an entity).
            for (net.minecraft.client.model.ModelRenderer part : new net.minecraft.client.model.ModelRenderer[]{model.bipedHead,
                    model.bipedHeadwear, model.bipedBody, model.bipedBodyWear, model.bipedRightArm, model.bipedLeftArm,
                    model.bipedRightArmwear, model.bipedLeftArmwear, model.bipedRightLeg, model.bipedLeftLeg,
                    model.bipedRightLegwear, model.bipedLeftLegwear}) {
                part.render(0.0625F);
            }
        } else {
            model.renderAnimated(-1);
        }
        if (sword) {
            GlStateManager.pushMatrix();
            model.postRenderArm(0.0625F, EnumHandSide.RIGHT);
            // LayerHeldItem#renderHeldItem.
            GlStateManager.rotate(-90.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.translate(1.0F / 16.0F, 0.125F, -0.625F);
            minecraft.getRenderItem().renderItem(new ItemStack(Items.IRON_SWORD), ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND);
            GlStateManager.popMatrix();
        }
        GlStateManager.enableCull();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableColorMaterial();
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    /** Profile with its textures, fetched once from the session server (the session's profile has none). */
    private static CompletableFuture<GameProfile> ownProfile;

    /**
     * The player's own skin: the one drawn in game when in a world; otherwise looked up from the account's profile
     * (default skin while it loads).
     */
    private static PlayerSkin ownSkin() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.player != null) {
            return PlayerSkin.of(minecraft.player);
        }
        GameProfile session = minecraft.getSession().getProfile();
        if (ownProfile == null) {
            ownProfile = CompletableFuture.supplyAsync(() -> minecraft.getSessionService().fillProfileProperties(session, false))
                    .exceptionally(e -> session);
        }
        GameProfile profile = ownProfile.getNow(null);
        if (profile != null) {
            Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> textures = minecraft.getSkinManager().loadSkinFromCache(profile);
            MinecraftProfileTexture skin = textures.get(MinecraftProfileTexture.Type.SKIN);
            if (skin != null) {
                ResourceLocation location = minecraft.getSkinManager().loadSkin(skin, MinecraftProfileTexture.Type.SKIN);
                return new PlayerSkin(location, null, null, PlayerSkin.Model.byName(skin.getMetadata("model")));
            }
        }
        return new PlayerSkin(DefaultPlayerSkin.getDefaultSkin(session.getId()), null, null,
                PlayerSkin.Model.byName(DefaultPlayerSkin.getSkinType(session.getId())));
    }

    private ModelPlayer model(boolean slim) {
        if (slim) {
            if (this.slimModel == null) {
                this.slimModel = new ModelPlayer(true, 0.0F, false);
            }
            return this.slimModel;
        }
        if (this.wideModel == null) {
            this.wideModel = new ModelPlayer(false, 0.0F, false);
        }
        return this.wideModel;
    }
}
