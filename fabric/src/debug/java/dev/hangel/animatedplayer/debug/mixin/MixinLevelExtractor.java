package dev.hangel.animatedplayer.debug.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.hangel.animatedplayer.debug.DebugHarness;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;

/** Vanilla never draws the local player when another entity is the camera: the side camera would show an empty world. */
@Mixin(LevelExtractor.class)
public abstract class MixinLevelExtractor {
    @WrapOperation(method = "extractVisibleEntities", constant = @Constant(classValue = LocalPlayer.class))
    private boolean animatedplayer$showPlayerToSideCam(Object entity, Operation<Boolean> original) {
        return original.call(entity) && DebugHarness.sideCamera() == null;
    }
}
