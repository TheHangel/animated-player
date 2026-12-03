package dev.hangel.animatedplayer.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.core.ClientAsset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.hangel.animatedplayer.client.SkinInfo;

/** Reads what the mod needs from a downloaded skin while it is still a CPU image (download thread). */
@Mixin(SkinTextureDownloader.class)
public abstract class MixinSkinTextureDownloader {
    /** Face features by skin URL, between the legacy processing and the texture registration. */
    @Unique
    private static final Map<String, SkinInfo.FaceFeatures> animatedplayer$faces = new ConcurrentHashMap<>();

    /** Face features need the pixels as painted, before the game makes the head area opaque. */
    @Inject(method = "processLegacySkin", at = @At("HEAD"))
    private static void animatedplayer$readFace(NativeImage image, String url, CallbackInfoReturnable<NativeImage> cir) {
        animatedplayer$faces.put(url, SkinInfo.FaceFeatures.read(image));
    }

    /** Opaque pixels are taken from the final 64x64 image, the one that gets drawn. */
    @Inject(method = "registerTextureInManager", at = @At("HEAD"))
    private void animatedplayer$readPixels(ClientAsset.Texture texture, NativeImage contents,
                                           CallbackInfoReturnable<CompletableFuture<ClientAsset.Texture>> cir) {
        if (texture instanceof ClientAsset.DownloadedTexture downloaded) {
            SkinInfo.FaceFeatures face = animatedplayer$faces.remove(downloaded.url());
            SkinInfo.register(texture.texturePath(), SkinInfo.of(face != null ? face : SkinInfo.FaceFeatures.read(contents), contents));
        }
    }
}
