package dev.hangel.animatedplayer.debug.mixin;

import com.mojang.math.Transformation;
import net.minecraftforge.client.extensions.IForgeTransformationMatrix;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Dev runs only (Architectury Loom, Forge 1.16.5, Mojang names): Forge's patched BlockMath still calls these two
 * Transformation methods by their SRG names, which the dev Minecraft jar no longer has. They lead to Forge's
 * IForgeTransformationMatrix methods. Not needed in production, where everything is SRG.
 */
@Mixin(Transformation.class)
public abstract class MixinTransformationDev {
    public Transformation func_227987_b_() {
        return ((IForgeTransformationMatrix) this).blockCenterToCorner();
    }

    public Transformation func_227985_a_(Transformation other) {
        return ((IForgeTransformationMatrix) this).compose(other);
    }
}
