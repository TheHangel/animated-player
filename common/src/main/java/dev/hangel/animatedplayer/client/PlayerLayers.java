package dev.hangel.animatedplayer.client;

import dev.hangel.animatedplayer.compat.Mth;
import dev.hangel.animatedplayer.compat.PoseStack;
import dev.hangel.animatedplayer.compat.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelParrot;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderParrot;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.client.renderer.entity.layers.LayerArrow;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.entity.layers.LayerCape;
import net.minecraft.client.renderer.entity.layers.LayerCustomHead;
import net.minecraft.client.renderer.entity.layers.LayerDeadmau5Head;
import net.minecraft.client.renderer.entity.layers.LayerElytra;
import net.minecraft.client.renderer.entity.layers.LayerEntityOnShoulder;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

/**
 * Puts the mod into the player renderers: the vanilla ones are replaced by {@link Renderer}, which uses the mod's
 * model and draws the layers the mod reimplements (armor on every joint, held items on the forearms, stuck arrows,
 * deadmau5 ears, cape, elytra, shoulder parrots) its own way. Layers added by other mods are kept.
 */
public final class PlayerLayers {
    private static final EntityEquipmentSlot[] ARMOR_SLOTS = {EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET};

    private PlayerLayers() {
    }

    /** Swaps the renderers of the render manager (wide and slim) for the mod's. */
    public static void install(RenderManager manager) {
        Map<String, RenderPlayer> skinMap = ObfuscationReflectionHelper.getPrivateValue(RenderManager.class, manager, "field_178636_l");
        Renderer wide = new Renderer(manager, false, skinMap.get("default"));
        Renderer slim = new Renderer(manager, true, skinMap.get("slim"));
        skinMap.put("default", wide);
        skinMap.put("slim", slim);
        ObfuscationReflectionHelper.setPrivateValue(RenderManager.class, manager, wide, "field_178637_m");
    }

    /** The vanilla player renderer with the mod's model and layers. */
    public static final class Renderer extends RenderPlayer {
        @SuppressWarnings({"unchecked", "rawtypes"})
        Renderer(RenderManager manager, boolean slim, RenderPlayer original) {
            super(manager, slim);
            this.mainModel = new ModelPlayer(slim, 0.0F, false);
            List<LayerRenderer> layers = new ArrayList<>(original != null
                    ? ObfuscationReflectionHelper.<List, net.minecraft.client.renderer.entity.RenderLivingBase>getPrivateValue(
                            net.minecraft.client.renderer.entity.RenderLivingBase.class, original, "field_177097_h")
                    : (List) this.layerRenderers);
            this.layerRenderers.clear();
            for (LayerRenderer layer : layers) {
                // Exact classes only: subclasses come from other mods and stay.
                Class<?> type = layer.getClass();
                LayerRenderer replacement = layer;
                if (type == LayerBipedArmor.class) {
                    replacement = new AnimatedArmorLayer(this, new LayerBipedArmor(this));
                } else if (type == LayerHeldItem.class) {
                    replacement = new AnimatedHeldItemLayer(this);
                } else if (type == LayerArrow.class) {
                    replacement = new StuckArrowsLayer(this, new LayerArrow(this));
                } else if (type == LayerDeadmau5Head.class) {
                    replacement = new EarsLayer(this, new LayerDeadmau5Head(this));
                } else if (type == LayerCape.class) {
                    replacement = new CloakLayer(this, new LayerCape(this));
                } else if (type == LayerElytra.class) {
                    replacement = new WingsLayer(this, new LayerElytra(this));
                } else if (type == LayerEntityOnShoulder.class) {
                    replacement = new ShoulderParrotLayer(this, new LayerEntityOnShoulder(manager));
                } else if (type == LayerCustomHead.class) {
                    // Head items follow the model's head part: the new model's.
                    replacement = new LayerCustomHead(this.getMainModel().bipedHead);
                }
                this.layerRenderers.add(replacement);
            }
        }

        ModelPlayer model() {
            return (ModelPlayer) this.getMainModel();
        }

        @Override
        public void doRender(AbstractClientPlayer entity, double x, double y, double z, float entityYaw, float partialTicks) {
            // The sneaking pose is animated: no lowering of the whole body.
            if (entity.isSneaking() && !ClientProxy.useVanilla(entity)) {
                y += 0.125D;
            }
            super.doRender(entity, x, y, z, entityYaw, partialTicks);
        }

        /** The elytra gliding pose is animated: the whole-body rotation vanilla adds for it is taken back. */
        @Override
        protected void applyRotations(AbstractClientPlayer entity, float ageInTicks, float rotationYaw, float partialTicks) {
            super.applyRotations(entity, ageInTicks, rotationYaw, partialTicks);
            if (!entity.isElytraFlying() || entity.isPlayerSleeping() || ClientProxy.useVanilla(entity)) {
                return;
            }
            float f = entity.getTicksElytraFlying() + partialTicks;
            float f1 = Mth.clamp(f * f / 100.0F, 0.0F, 1.0F);
            Vec3d look = entity.getLook(partialTicks);
            double d0 = entity.motionX * entity.motionX + entity.motionZ * entity.motionZ;
            double d1 = look.x * look.x + look.z * look.z;
            if (d0 > 0.0D && d1 > 0.0D) {
                double d2 = (entity.motionX * look.x + entity.motionZ * look.z) / (Math.sqrt(d0) * Math.sqrt(d1));
                double d3 = entity.motionX * look.z - entity.motionZ * look.x;
                GlStateManager.rotate(-(float) (Math.signum(d3) * Math.acos(d2)) * 180.0F / (float) Math.PI, 0.0F, 1.0F, 0.0F);
            }
            GlStateManager.rotate(-f1 * (-90.0F - entity.rotationPitch), 1.0F, 0.0F, 0.0F);
        }

        @Override
        public ResourceLocation getEntityTexture(AbstractClientPlayer entity) {
            ResourceLocation texture = ClientProxy.skinOverride(entity);
            return texture != null ? texture : super.getEntityTexture(entity);
        }

        /** First-person arms stay vanilla: the model must not animate (nor move the vanilla arm) meanwhile. */
        @Override
        public void renderRightArm(AbstractClientPlayer player) {
            ModelPlayer.renderingFirstPersonHand = true;
            try {
                super.renderRightArm(player);
            } finally {
                ModelPlayer.renderingFirstPersonHand = false;
            }
        }

        @Override
        public void renderLeftArm(AbstractClientPlayer player) {
            ModelPlayer.renderingFirstPersonHand = true;
            try {
                super.renderLeftArm(player);
            } finally {
                ModelPlayer.renderingFirstPersonHand = false;
            }
        }
    }

    /** Moves the GL frame to the mod's chest, which pivots at the waist. */
    private static void toChest(ModelPlayer model) {
        PoseStack pose = new PoseStack();
        model.pelvis.translateAndRotate(pose);
        model.chest.translateAndRotate(pose);
        pose.applyToGl();
    }

    private abstract static class AnimatedLayer implements LayerRenderer<AbstractClientPlayer> {
        final Renderer renderer;
        /** The vanilla layer this one replaces, used while the player is drawn the vanilla way. */
        final LayerRenderer<? super AbstractClientPlayer> original;

        @SuppressWarnings("unchecked")
        AnimatedLayer(Renderer renderer, LayerRenderer<?> original) {
            this.renderer = renderer;
            this.original = (LayerRenderer<? super AbstractClientPlayer>) original;
        }

        @Override
        public final void doRenderLayer(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
                                        float ageInTicks, float netHeadYaw, float headPitch, float scale) {
            if (this.renderer.model().vanillaPose) {
                this.original.doRenderLayer(player, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale);
            } else {
                this.renderAnimated(player, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale);
            }
        }

        abstract void renderAnimated(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
                                     float ageInTicks, float netHeadYaw, float headPitch, float scale);

        @Override
        public boolean shouldCombineTextures() {
            return this.original.shouldCombineTextures();
        }
    }

    /** Port of shouldRenderPass(): armor drawn with ModelPlayer instances so it follows every joint. */
    private static final class AnimatedArmorLayer extends AnimatedLayer {
        private final ModelPlayer mainArmor = new ModelPlayer(false, 0.5F, true);
        private final ModelPlayer chestArmor = new ModelPlayer(false, 1.0F, true);
        private final ModelPlayer headArmor = new ModelPlayer(false, 0.5F, true);

        AnimatedArmorLayer(Renderer renderer, LayerBipedArmor original) {
            super(renderer, original);
            this.headArmor.chest.cubeList.clear();
        }

        @Override
        void renderAnimated(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
                            float ageInTicks, float netHeadYaw, float headPitch, float scale) {
            ModelPlayer main = this.renderer.model();
            for (int par2 = 0; par2 < 4; par2++) {
                EntityEquipmentSlot slot = ARMOR_SLOTS[par2];
                ItemStack itemstack = player.getItemStackFromSlot(slot);
                if (!(itemstack.getItem() instanceof ItemArmor) || ((ItemArmor) itemstack.getItem()).getEquipmentSlot() != slot
                        || !main.isVanillaPartVisible(slot)) {
                    continue;
                }
                ItemArmor armorItem = (ItemArmor) itemstack.getItem();
                ModelPlayer model = par2 == 2 ? this.mainArmor : this.chestArmor;
                if (par2 == 0) {
                    model = this.headArmor;
                }

                model.head.showModel = par2 == 0;
                model.headwear.showModel = par2 == 0;
                model.chest.showModel = par2 == 1 || par2 == 2 || par2 == 0;
                model.arm1.showModel = par2 == 1;
                model.arm2.showModel = par2 == 1;
                model.leg1.showModel = par2 == 2 || par2 == 3;
                model.leg2.showModel = par2 == 2 || par2 == 3;
                model.foot1.showModel = par2 == 2 || par2 == 3;
                model.foot2.showModel = par2 == 2 || par2 == 3;

                model.swingProgress = main.swingProgress;
                model.isRiding = main.isRiding;
                model.isChild = main.isChild;
                model.partialTick = main.partialTick;
                model.heldItemRight = main.heldItemRight;
                model.aimedBow = main.aimedBow;
                model.chargingSpear = main.chargingSpear;
                model.itemPose = main.itemPose;
                model.itemPoseRight = main.itemPoseRight;
                model.itemPoseProgress = main.itemPoseProgress;
                model.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, player);

                boolean inner = slot == EntityEquipmentSlot.LEGS;
                this.renderer.bindTexture(ArmorTextures.texture(player, itemstack, slot, inner, null));
                if (armorItem.hasOverlay(itemstack)) {
                    model.renderAnimated(0xFF000000 | armorItem.getColor(itemstack));
                    this.renderer.bindTexture(ArmorTextures.texture(player, itemstack, slot, inner, "overlay"));
                }
                model.renderAnimated(-1);
                if (itemstack.hasEffect()) {
                    LayerArmorBase.renderEnchantedGlint(this.renderer, player, model, limbSwing, limbSwingAmount, partialTicks,
                            ageInTicks, netHeadYaw, headPitch, scale);
                }
            }
        }
    }

    /** Held items on the forearms; the sneaking pose is animated, so without vanilla's sneaking offset. */
    private static final class AnimatedHeldItemLayer extends LayerHeldItem {
        private final Renderer renderer;

        AnimatedHeldItemLayer(Renderer renderer) {
            super(renderer);
            this.renderer = renderer;
        }

        @Override
        public void doRenderLayer(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float partialTicks,
                                  float ageInTicks, float netHeadYaw, float headPitch, float scale) {
            if (this.renderer.model().vanillaPose) {
                super.doRenderLayer(entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale);
                return;
            }
            boolean rightHanded = entity.getPrimaryHand() == EnumHandSide.RIGHT;
            ItemStack left = rightHanded ? entity.getHeldItemOffhand() : entity.getHeldItemMainhand();
            ItemStack right = rightHanded ? entity.getHeldItemMainhand() : entity.getHeldItemOffhand();
            if (!left.isEmpty() || !right.isEmpty()) {
                GlStateManager.pushMatrix();
                this.renderItem(entity, right, ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND, EnumHandSide.RIGHT);
                this.renderItem(entity, left, ItemCameraTransforms.TransformType.THIRD_PERSON_LEFT_HAND, EnumHandSide.LEFT);
                GlStateManager.popMatrix();
            }
        }

        private void renderItem(EntityLivingBase entity, ItemStack stack, ItemCameraTransforms.TransformType transform, EnumHandSide side) {
            if (stack.isEmpty()) {
                return;
            }
            GlStateManager.pushMatrix();
            this.translateToHand(side);
            GlStateManager.rotate(-90.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
            boolean left = side == EnumHandSide.LEFT;
            GlStateManager.translate((left ? -1 : 1) / 16.0F, 0.125F, -0.625F);
            Minecraft.getMinecraft().getItemRenderer().renderItemSide(entity, stack, transform, left);
            GlStateManager.popMatrix();
        }
    }

    /** Arrows stuck in the player, on the mod's joints (1.7.10 renderArrowsStuckInEntity). */
    private static final class StuckArrowsLayer extends AnimatedLayer {
        StuckArrowsLayer(Renderer renderer, LayerArrow original) {
            super(renderer, original);
        }

        @Override
        void renderAnimated(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
                            float ageInTicks, float netHeadYaw, float headPitch, float scale) {
            int count = player.getArrowCountInEntity();
            if (count <= 0) {
                return;
            }
            EntityTippedArrow arrow = new EntityTippedArrow(player.world, player.posX, player.posY, player.posZ);
            Random random = new Random(player.getEntityId());
            RenderHelper.disableStandardItemLighting();
            for (int j = 0; j < count; j++) {
                GlStateManager.pushMatrix();
                PoseStack pose = new PoseStack();
                float[] box = this.renderer.model().randomArrowTarget(random, pose);
                pose.applyToGl();
                float f1 = random.nextFloat();
                float f2 = random.nextFloat();
                float f3 = random.nextFloat();
                float f4 = (box[0] + (box[3] - box[0]) * f1) / 16.0F;
                float f5 = (box[1] + (box[4] - box[1]) * f2) / 16.0F;
                float f6 = (box[2] + (box[5] - box[2]) * f3) / 16.0F;
                GlStateManager.translate(f4, f5, f6);
                f1 = -(f1 * 2.0F - 1.0F);
                f2 = -(f2 * 2.0F - 1.0F);
                f3 = -(f3 * 2.0F - 1.0F);
                float f7 = Mth.sqrt(f1 * f1 + f3 * f3);
                arrow.rotationYaw = (float) (Math.atan2(f1, f3) * 180.0 / Math.PI);
                arrow.rotationPitch = (float) (Math.atan2(f2, f7) * 180.0 / Math.PI);
                arrow.prevRotationYaw = arrow.rotationYaw;
                arrow.prevRotationPitch = arrow.rotationPitch;
                this.renderer.getRenderManager().renderEntity(arrow, 0.0, 0.0, 0.0, 0.0F, partialTicks, false);
                GlStateManager.popMatrix();
            }
            RenderHelper.enableStandardItemLighting();
        }
    }

    private static final class EarsLayer extends AnimatedLayer {
        EarsLayer(Renderer renderer, LayerDeadmau5Head original) {
            super(renderer, original);
        }

        @Override
        void renderAnimated(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
                            float ageInTicks, float netHeadYaw, float headPitch, float scale) {
            if (!"deadmau5".equals(player.getName()) || !player.hasSkin() || player.isInvisible()) {
                return;
            }
            ModelPlayer playerModel = this.renderer.model();
            this.renderer.bindTexture(player.getLocationSkin());
            for (int i = 0; i < 2; i++) {
                float f5 = player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTicks
                        - (player.prevRenderYawOffset + (player.renderYawOffset - player.prevRenderYawOffset) * partialTicks);
                float f3 = player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * partialTicks;
                GlStateManager.pushMatrix();
                GlStateManager.rotate(f5, 0.0F, 1.0F, 0.0F);
                GlStateManager.rotate(f3, 1.0F, 0.0F, 0.0F);
                GlStateManager.translate(0.375F * (i * 2 - 1), 0.0F, 0.0F);
                GlStateManager.translate(0.0F, -0.375F, 0.0F);
                GlStateManager.rotate(-f3, 1.0F, 0.0F, 0.0F);
                GlStateManager.rotate(-f5, 0.0F, 1.0F, 0.0F);
                float f4 = 1.3333334F;
                GlStateManager.scale(f4, f4, f4);
                // 1.7.10 copied the angles of the never-animated ModelBiped head, i.e. zero.
                playerModel.bipedEars.rotateAngleY = 0.0F;
                playerModel.bipedEars.rotateAngleX = 0.0F;
                playerModel.bipedEars.rotationPointX = 0.0F;
                playerModel.bipedEars.rotationPointY = 0.0F;
                VertexConsumer consumer = VertexConsumer.begin(false);
                playerModel.bipedEars.render(new PoseStack(), consumer, 0, 0, -1);
                VertexConsumer.end();
                GlStateManager.popMatrix();
            }
        }
    }

    /** 1.7.10 cape formula, attached to the mod's chest. */
    private static final class CloakLayer extends AnimatedLayer {
        CloakLayer(Renderer renderer, LayerCape original) {
            super(renderer, original);
        }

        @Override
        void renderAnimated(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
                            float ageInTicks, float netHeadYaw, float headPitch, float scale) {
            ResourceLocation cape = player.getLocationCape();
            if (!player.hasPlayerInfo() || cape == null || player.isInvisible() || !player.isWearing(EnumPlayerModelParts.CAPE)
                    || player.getItemStackFromSlot(EntityEquipmentSlot.CHEST).getItem() == Items.ELYTRA) {
                return;
            }
            ModelPlayer playerModel = this.renderer.model();
            this.renderer.bindTexture(cape);
            GlStateManager.pushMatrix();
            double d0 = player.prevChasingPosX + (player.chasingPosX - player.prevChasingPosX) * partialTicks - (player.prevPosX + (player.posX - player.prevPosX) * partialTicks);
            double d1 = player.prevChasingPosY + (player.chasingPosY - player.prevChasingPosY) * partialTicks - (player.prevPosY + (player.posY - player.prevPosY) * partialTicks);
            double d2 = player.prevChasingPosZ + (player.chasingPosZ - player.prevChasingPosZ) * partialTicks - (player.prevPosZ + (player.posZ - player.prevPosZ) * partialTicks);
            float f6 = player.prevRenderYawOffset + (player.renderYawOffset - player.prevRenderYawOffset) * partialTicks;
            double d3 = Mth.sin(f6 * (float) Math.PI / 180.0F);
            double d4 = -Mth.cos(f6 * (float) Math.PI / 180.0F);
            float f7 = (float) d1 * 10.0F;
            f7 = Mth.clamp(f7, -6.0F, 32.0F);
            float f8 = (float) (d0 * d3 + d2 * d4) * 100.0F;
            // 1.7.10 had no upper bound: at fast creative flight speeds the cape swung past horizontal and
            // pointed straight up. Later versions cap it at 150 (cape at most ~80° with level flight).
            f8 = Mth.clamp(f8, 0.0F, 150.0F);
            float f10 = player.prevCameraYaw + (player.cameraYaw - player.prevCameraYaw) * partialTicks;
            f7 += Mth.sin((player.prevDistanceWalkedModified + (player.distanceWalkedModified - player.prevDistanceWalkedModified) * partialTicks) * 6.0F) * 32.0F * f10;
            // The cape hangs from the chest, which the animation can tilt forward (up to horizontal in the superman
            // flight pose): the angle computed above is from the vertical, so remove that tilt, without letting the
            // cape go into the back.
            float lean = (playerModel.pelvis.rotateAngleX + playerModel.chest.rotateAngleX) * 180.0F / (float) Math.PI;
            float angle = Math.max(6.0F, 6.0F + f8 / 2.0F + f7 - Math.max(0.0F, lean));
            playerModel.bipedCloak.rotateAngleX = -angle * (float) Math.PI / 180.0F;
            playerModel.bipedCloak.rotateAngleY = (float) Math.PI;
            toChest(playerModel);
            VertexConsumer consumer = VertexConsumer.begin(false);
            playerModel.bipedCloak.render(new PoseStack(), consumer, 0, 0, -1);
            VertexConsumer.end();
            GlStateManager.popMatrix();
        }
    }

    /** Elytras did not exist in 1.7.10: the vanilla layer, attached to the mod's animated chest. */
    private static final class WingsLayer extends AnimatedLayer {
        WingsLayer(Renderer renderer, LayerElytra original) {
            super(renderer, original);
        }

        @Override
        void renderAnimated(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
                            float ageInTicks, float netHeadYaw, float headPitch, float scale) {
            GlStateManager.pushMatrix();
            toChest(this.renderer.model());
            // The mod's chest pivots at the waist; vanilla wings hang from the shoulders.
            GlStateManager.translate(0.0F, -0.75F, 0.0F);
            this.original.doRenderLayer(player, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale);
            GlStateManager.popMatrix();
        }
    }

    /** Vanilla LayerEntityOnShoulder places parrots relative to the whole entity; here they sit on the animated chest. */
    private static final class ShoulderParrotLayer extends AnimatedLayer {
        private final ModelParrot parrotModel = new ModelParrot();

        ShoulderParrotLayer(Renderer renderer, LayerEntityOnShoulder original) {
            super(renderer, original);
        }

        @Override
        void renderAnimated(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
                            float ageInTicks, float netHeadYaw, float headPitch, float scale) {
            GlStateManager.enableRescaleNormal();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            this.renderParrot(player, player.getLeftShoulderEntity(), limbSwing, limbSwingAmount, partialTicks, netHeadYaw, headPitch, scale, true);
            this.renderParrot(player, player.getRightShoulderEntity(), limbSwing, limbSwingAmount, partialTicks, netHeadYaw, headPitch, scale, false);
            GlStateManager.disableRescaleNormal();
        }

        private void renderParrot(AbstractClientPlayer player, NBTTagCompound tag, float limbSwing, float limbSwingAmount,
                                  float partialTicks, float netHeadYaw, float headPitch, float scale, boolean left) {
            if (tag.isEmpty() || !"minecraft:parrot".equals(tag.getString("id"))) {
                return;
            }
            int variant = tag.getInteger("Variant");
            this.renderer.bindTexture(RenderParrot.PARROT_TEXTURES[Math.floorMod(variant, RenderParrot.PARROT_TEXTURES.length)]);
            GlStateManager.pushMatrix();
            toChest(this.renderer.model());
            // Vanilla offsets, from the neck (12 pixels above the mod's chest pivot); sneaking is in the animation.
            GlStateManager.translate(left ? 0.4F : -0.4F, -0.75F - 1.5F, 0.0F);
            this.parrotModel.setLivingAnimations(player, limbSwing, limbSwingAmount, partialTicks);
            this.parrotModel.setRotationAngles(limbSwing, limbSwingAmount, 0.0F, netHeadYaw, headPitch, scale, player);
            this.parrotModel.render(player, limbSwing, limbSwingAmount, 0.0F, netHeadYaw, headPitch, scale);
            GlStateManager.popMatrix();
        }
    }
}
