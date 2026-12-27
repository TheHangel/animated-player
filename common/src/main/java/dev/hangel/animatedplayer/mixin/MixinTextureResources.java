package dev.hangel.animatedplayer.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.renderpearl.api.textures.GpuSampler;
import java.util.function.Supplier;
import net.minecraft.client.renderer.texture.TextureResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.hangel.animatedplayer.client.SkinInfo;

/**
 * Since 26.4 a texture keeps no CPU copy of its pixels once uploaded (no DynamicTexture any more): skins made in
 * memory (by other mods, or not downloaded through the game) are read here, while they are still an image.
 */
@Mixin(TextureResources.class)
public abstract class MixinTextureResources {
    @Inject(method = "from2dImage(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/platform/NativeImage;Lcom/mojang/renderpearl/api/textures/GpuSampler;)Lnet/minecraft/client/renderer/texture/TextureResources;",
            at = @At("HEAD"))
    private static void animatedplayer$readSkin(Supplier<String> label, NativeImage image, GpuSampler sampler,
                                                CallbackInfoReturnable<TextureResources> cir) {
        SkinInfo.onImageUploaded(label, image);
    }
}
