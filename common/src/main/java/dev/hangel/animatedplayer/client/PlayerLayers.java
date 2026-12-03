package dev.hangel.animatedplayer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.model.animal.parrot.ParrotModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.projectile.ArrowModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.ParrotRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.TippableArrowRenderer;
import net.minecraft.client.renderer.entity.layers.ArrowLayer;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.Deadmau5EarsLayer;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ParrotOnShoulderLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.ParrotRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import dev.hangel.animatedplayer.client.model.ModelRenderer;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import dev.hangel.animatedplayer.mixin.LivingEntityRendererAccessor;

/**
 * Puts the mod into a vanilla player renderer: the model is swapped and the vanilla layers that the mod draws its own
 * way (armor on every joint, stuck arrows, deadmau5 ears, cape, elytra, shoulder parrots) are replaced in place.
 * Everything else is left alone: vanilla held items, head items, spin attack and bee stingers, and every layer
 * added by other mods, which find the vanilla parts posed on the animated body.
 */
public final class PlayerLayers {
    private static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.HEAD};

    /** Armor pieces left to the mod by the vanilla layer, while {@link #collectingArmor} (render thread only). */
    private static final Set<EquipmentSlot> VANILLA_ARMOR_PIECES = EnumSet.noneOf(EquipmentSlot.class);
    private static boolean collectingArmor;

    private PlayerLayers() {
    }

    /** Called by MixinHumanoidArmorLayer for a plain piece vanilla is about to draw; true to skip it. */
    public static boolean takeVanillaArmorPiece(EquipmentSlot slot) {
        if (!collectingArmor) {
            return false;
        }
        VANILLA_ARMOR_PIECES.add(slot);
        return true;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void install(AvatarRenderer<?> renderer, EntityRendererProvider.Context context, boolean slim) {
        ModelPlayer model = new ModelPlayer(context.bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim, 0.0F, false);
        LivingEntityRendererAccessor access = (LivingEntityRendererAccessor) renderer;
        access.animatedplayer$setModel(model);
        List<RenderLayer> layers = (List) access.animatedplayer$getLayers();
        RenderLayerParent<AvatarRenderState, PlayerModel> parent = (RenderLayerParent) renderer;
        for (int i = 0; i < layers.size(); i++) {
            // Exact classes only: subclasses come from other mods and stay.
            Class<?> type = layers.get(i).getClass();
            AnimatedLayer replacement = null;
            if (type == HumanoidArmorLayer.class) {
                replacement = new AnimatedArmorLayer(parent, new ArmorModels(context), context.getEquipmentRenderer());
            } else if (type == ArrowLayer.class) {
                replacement = new StuckArrowsLayer(parent, context);
            } else if (type == Deadmau5EarsLayer.class) {
                replacement = new EarsLayer(parent);
            } else if (type == CapeLayer.class) {
                replacement = new CloakLayer(parent);
            } else if (type == WingsLayer.class) {
                replacement = new AnimatedWingsLayer(parent);
            } else if (type == ParrotOnShoulderLayer.class) {
                replacement = new ShoulderParrotLayer(parent, context);
            }
            if (replacement != null) {
                replacement.original = layers.get(i);
                layers.set(i, replacement);
            }
        }
    }

    /** Model part drawing deferred to the moment the frame's geometry is built (submit system). */
    private static PoseStack stackOf(PoseStack.Pose pose) {
        PoseStack stack = new PoseStack();
        stack.last().set(pose);
        return stack;
    }

    private abstract static class AnimatedLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
        /** The vanilla layer this one replaces, used while the player is drawn the vanilla way. */
        RenderLayer<AvatarRenderState, PlayerModel> original;

        AnimatedLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
            super(renderer);
        }

        @Override
        public final void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
            if (!ClientProxy.animates(state) || this.model().vanillaPose) {
                this.original.submit(poseStack, collector, light, state, yRot, xRot);
            } else {
                this.submitAnimated(poseStack, collector, light, state, yRot, xRot);
            }
        }

        abstract void submitAnimated(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot);

        ModelPlayer model() {
            return (ModelPlayer) this.getParentModel();
        }

        /** Moves to the mod's chest frame, which pivots at the waist. */
        void toChest(PoseStack poseStack) {
            this.model().pelvis.translateAndRotate(poseStack);
            this.model().chest.translateAndRotate(poseStack);
        }
    }

    /** Port of shouldRenderPass(): armor drawn with ModelPlayer instances so it follows every joint. */
    private static final class AnimatedArmorLayer extends AnimatedLayer {
        private final ArmorModels armor;
        private final EquipmentLayerRenderer equipmentRenderer;

        AnimatedArmorLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer, ArmorModels armor, EquipmentLayerRenderer equipmentRenderer) {
            super(renderer);
            this.armor = armor;
            this.equipmentRenderer = equipmentRenderer;
        }

        @Override
        void submitAnimated(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
            ModelPlayer main = this.model();
            // Run the vanilla layer first, for mods that draw their own armor from it; the plain pieces it would
            // draw are recorded instead and drawn below on the animated body.
            VANILLA_ARMOR_PIECES.clear();
            collectingArmor = true;
            try {
                this.original.submit(poseStack, collector, light, state, yRot, xRot);
            } finally {
                collectingArmor = false;
            }
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                if (!VANILLA_ARMOR_PIECES.contains(slot) || !main.isVanillaPartVisible(slot)) {
                    continue;
                }
                ItemStack stack = switch (slot) {
                    case HEAD -> state.headEquipment;
                    case CHEST -> state.chestEquipment;
                    case LEGS -> state.legsEquipment;
                    default -> state.feetEquipment;
                };
                Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
                if (equippable == null || equippable.assetId().isEmpty()) {
                    continue;
                }
                // The armor model is posed from the same render state as the body when it is drawn (setupAnim).
                EquipmentClientInfo.LayerType layerType = slot == EquipmentSlot.LEGS
                        ? EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS : EquipmentClientInfo.LayerType.HUMANOID;
                this.equipmentRenderer.renderLayers(layerType, equippable.assetId().get(), this.armor.get(slot), state, stack,
                        poseStack, collector, light, state.outlineColor);
            }
        }
    }

    /** Arrows stuck in the player, on the mod's joints (1.7.10 renderArrowsStuckInEntity). */
    private static final class StuckArrowsLayer extends AnimatedLayer {
        private final ArrowModel arrowModel;
        private final ArrowRenderState arrowState = new ArrowRenderState();

        StuckArrowsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer, EntityRendererProvider.Context context) {
            super(renderer);
            this.arrowModel = new ArrowModel(context.bakeLayer(ModelLayers.ARROW));
        }

        @Override
        void submitAnimated(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
            int count = state.arrowCount;
            if (count <= 0) {
                return;
            }
            RandomSource random = RandomSource.create(state.id);
            for (int j = 0; j < count; j++) {
                poseStack.pushPose();
                float[] box = this.model().randomArrowTarget(random, poseStack);
                float f1 = random.nextFloat();
                float f2 = random.nextFloat();
                float f3 = random.nextFloat();
                float f4 = (box[0] + (box[3] - box[0]) * f1) / 16.0F;
                float f5 = (box[1] + (box[4] - box[1]) * f2) / 16.0F;
                float f6 = (box[2] + (box[5] - box[2]) * f3) / 16.0F;
                poseStack.translate(f4, f5, f6);
                f1 = -(f1 * 2.0F - 1.0F);
                f2 = -(f2 * 2.0F - 1.0F);
                f3 = -(f3 * 2.0F - 1.0F);
                float f7 = Mth.sqrt(f1 * f1 + f3 * f3);
                // Arrow entity rotations, as the arrow renderer applies them.
                poseStack.rotate(Axis.YP.rotationDegrees((float) (Math.atan2(f1, f3) * 180.0 / Math.PI) - 90.0F));
                poseStack.rotate(Axis.ZP.rotationDegrees((float) (Math.atan2(f2, f7) * 180.0 / Math.PI)));
                collector.submitModel(this.arrowModel, this.arrowState, poseStack, TippableArrowRenderer.NORMAL_ARROW_LOCATION, light,
                        OverlayTexture.NO_OVERLAY, state.outlineColor);
                poseStack.popPose();
            }
        }
    }

    private static final class EarsLayer extends AnimatedLayer {
        EarsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
            super(renderer);
        }

        @Override
        void submitAnimated(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
            if (!state.showExtraEars || state.isInvisible) {
                return;
            }
            ModelRendererDraw ears = new ModelRendererDraw(this.model().bipedEars, light, LivingEntityRenderer.getOverlayCoords(state, 0.0F));
            for (int i = 0; i < 2; i++) {
                // Head yaw relative to the body, and pitch.
                float f5 = yRot;
                float f3 = xRot;
                poseStack.pushPose();
                poseStack.rotate(Axis.YP.rotationDegrees(f5));
                poseStack.rotate(Axis.XP.rotationDegrees(f3));
                poseStack.translate(0.375F * (i * 2 - 1), 0.0F, 0.0F);
                poseStack.translate(0.0F, -0.375F, 0.0F);
                poseStack.rotate(Axis.XP.rotationDegrees(-f3));
                poseStack.rotate(Axis.YP.rotationDegrees(-f5));
                float f4 = 1.3333334F;
                poseStack.scale(f4, f4, f4);
                collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(state.skin.body().texturePath()), ears);
                poseStack.popPose();
            }
        }
    }

    /** Draws one of the mod's parts, unrotated, where it is submitted. */
    private record ModelRendererDraw(ModelRenderer part, int light, int overlay) implements SubmitNodeCollector.CustomGeometryRenderer {
        @Override
        public void render(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer) {
            // 1.7.10 copied the angles of the never-animated ModelBiped head, i.e. zero.
            this.part.rotateAngleY = 0.0F;
            this.part.rotateAngleX = 0.0F;
            this.part.rotationPointX = 0.0F;
            this.part.rotationPointY = 0.0F;
            this.part.render(stackOf(pose), buffer, this.light, this.overlay, -1);
        }
    }

    /** 1.7.10 cape formula, attached to the mod's chest. */
    private static final class CloakLayer extends AnimatedLayer {
        CloakLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
            super(renderer);
        }

        @Override
        void submitAnimated(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
            ClientAsset.Texture cape = state.skin.cape();
            if (cape == null || state.isInvisible || !state.showCape || state.chestEquipment.is(Items.ELYTRA)) {
                return;
            }
            ModelPlayer playerModel = this.model();
            // The game computes the 1.7.10 cape inputs into the render state: f7 is capeFlap, f8 capeLean
            // (bounded to 150: 1.7.10 had no bound, and the cape pointed straight up in fast creative flight).
            float f7 = state.capeFlap;
            float f8 = state.capeLean;
            // The cape hangs from the chest, which the animation can tilt forward (up to horizontal in the superman
            // flight pose): the angle computed above is from the vertical, so remove that tilt, without letting the
            // cape go into the back.
            float lean = (playerModel.pelvis.rotateAngleX + playerModel.chest.rotateAngleX) * 180.0F / (float) Math.PI;
            float angle = Math.max(6.0F, 6.0F + f8 / 2.0F + f7 - Math.max(0.0F, lean));
            ModelRenderer cloak = playerModel.bipedCloak;
            poseStack.pushPose();
            this.toChest(poseStack);
            collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(cape.texturePath()), (pose, buffer) -> {
                cloak.rotateAngleX = -angle * (float) Math.PI / 180.0F;
                cloak.rotateAngleY = (float) Math.PI;
                cloak.render(stackOf(pose), buffer, light, OverlayTexture.NO_OVERLAY, -1);
            });
            poseStack.popPose();
        }
    }

    /** Elytras did not exist in 1.7.10: the vanilla wings, attached to the mod's animated chest. */
    private static final class AnimatedWingsLayer extends AnimatedLayer {
        AnimatedWingsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
            super(renderer);
        }

        @Override
        void submitAnimated(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
            poseStack.pushPose();
            this.toChest(poseStack);
            // The mod's chest pivots at the waist; vanilla wings hang from the shoulders.
            poseStack.translate(0.0F, -0.75F, 0.0F);
            this.original.submit(poseStack, collector, light, state, yRot, xRot);
            poseStack.popPose();
        }
    }

    /** Vanilla ParrotOnShoulderLayer places parrots relative to the whole entity; here they sit on the animated chest. */
    private static final class ShoulderParrotLayer extends AnimatedLayer {
        private final ParrotModel parrotModel;

        ShoulderParrotLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer, EntityRendererProvider.Context context) {
            super(renderer);
            this.parrotModel = new ParrotModel(context.bakeLayer(ModelLayers.PARROT));
        }

        @Override
        void submitAnimated(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
            if (state.parrotOnLeftShoulder != null) {
                this.submitParrot(poseStack, collector, light, state, state.parrotOnLeftShoulder, yRot, xRot, true);
            }
            if (state.parrotOnRightShoulder != null) {
                this.submitParrot(poseStack, collector, light, state, state.parrotOnRightShoulder, yRot, xRot, false);
            }
        }

        private void submitParrot(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state,
                                  Parrot.Variant variant, float yRot, float xRot, boolean left) {
            poseStack.pushPose();
            this.toChest(poseStack);
            // Vanilla offsets, from the neck (12 pixels above the mod's chest pivot); sneaking is in the animation.
            poseStack.translate(left ? 0.4F : -0.4F, -0.75F - 1.5F, 0.0F);
            ParrotRenderState parrotState = new ParrotRenderState();
            parrotState.pose = ParrotModel.Pose.ON_SHOULDER;
            parrotState.ageInTicks = state.ageInTicks;
            parrotState.walkAnimationPos = state.walkAnimationPos;
            parrotState.walkAnimationSpeed = state.walkAnimationSpeed;
            parrotState.yRot = yRot;
            parrotState.xRot = xRot;
            collector.submitModel(this.parrotModel, parrotState, poseStack, ParrotRenderer.getVariantTexture(variant), light,
                    OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }

    /** One armor model per slot, each showing only the joints its piece covers (they are drawn later, see setupAnim). */
    private static final class ArmorModels {
        final ModelPlayer head;
        final ModelPlayer chest;
        final ModelPlayer legs;
        final ModelPlayer feet;

        ArmorModels(EntityRendererProvider.Context context) {
            this.head = armor(context, 0.5F, EquipmentSlot.HEAD);
            this.head.chest.cubeList.clear();
            this.chest = armor(context, 1.0F, EquipmentSlot.CHEST);
            this.legs = armor(context, 0.5F, EquipmentSlot.LEGS);
            this.feet = armor(context, 1.0F, EquipmentSlot.FEET);
        }

        private static ModelPlayer armor(EntityRendererProvider.Context context, float inflate, EquipmentSlot slot) {
            ModelPlayer model = new ModelPlayer(context.bakeLayer(ModelLayers.PLAYER), false, inflate, true);
            model.showArmorSlot(slot);
            return model;
        }

        ModelPlayer get(EquipmentSlot slot) {
            return switch (slot) {
                case HEAD -> this.head;
                case CHEST -> this.chest;
                case LEGS -> this.legs;
                default -> this.feet;
            };
        }
    }
}
