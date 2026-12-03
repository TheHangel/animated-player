package dev.hangel.animatedplayer.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.hangel.animatedplayer.client.PlayerLayers;

/**
 * While the mod runs the vanilla armor layer (see PlayerLayers.AnimatedArmorLayer), the plain armor pieces vanilla
 * would draw are recorded and skipped: the mod draws them on its animated body instead. Mods that draw their own
 * armor from this layer still run and draw on the synced vanilla parts.
 * The high priority places this check after other mods' injections, so a piece another mod took over is left to it.
 */
@Mixin(value = HumanoidArmorLayer.class, priority = 2000)
public abstract class MixinHumanoidArmorLayer {
    @Inject(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",
            at = @At("HEAD"), cancellable = true)
    private void animatedplayer$takePiece(PoseStack poseStack, SubmitNodeCollector collector, ItemStack stack, EquipmentSlot slot,
                                          int light, HumanoidRenderState state, CallbackInfo ci) {
        if (PlayerLayers.takeVanillaArmorPiece(slot)) {
            ci.cancel();
        }
    }
}
