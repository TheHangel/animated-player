package dev.hangel.animatedplayer.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.HttpTexture;
import java.io.File;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import dev.hangel.animatedplayer.client.SkinInfo;

/** Reads what the mod needs from a downloaded skin while it is still a CPU image (download or cache thread). */
@Mixin(HttpTexture.class)
public abstract class MixinHttpTexture implements SkinInfo.SkinInfoHolder {
    @Shadow
    @Final
    private File file;
    @Unique
    private volatile SkinInfo animatedplayer$skinInfo;

    @Shadow
    private static NativeImage processLegacySkin(NativeImage image) {
        throw new AssertionError();
    }

    /**
     * Face features need the pixels as painted, before the game makes the head area opaque; opaque pixels are taken
     * from the final 64x64 image, the one that gets drawn.
     */
    @Redirect(method = "load(Ljava/io/InputStream;)Lcom/mojang/blaze3d/platform/NativeImage;", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/HttpTexture;processLegacySkin(Lcom/mojang/blaze3d/platform/NativeImage;)Lcom/mojang/blaze3d/platform/NativeImage;"))
    private NativeImage animatedplayer$readSkin(NativeImage image) {
        SkinInfo.FaceFeatures face = SkinInfo.FaceFeatures.read(image);
        NativeImage processed = processLegacySkin(image);
        if (processed != null) {
            this.animatedplayer$skinInfo = SkinInfo.of(face, processed);
        }
        return processed;
    }

    @Override
    public SkinInfo animatedplayer$getSkinInfo() {
        return this.animatedplayer$skinInfo;
    }

    @Override
    public File animatedplayer$getCacheFile() {
        return this.file;
    }
}
