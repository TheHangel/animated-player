package dev.hangel.animatedplayer.debug;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;

/** Small helpers over 26.x client APIs for the debug harness. */
final class DebugCompat {
    private DebugCompat() {
    }

    /** F1: the HUD is now a toggle of Gui#hud. */
    static void hideGui(boolean hide) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.hud.isHidden() != hide) {
            mc.gui.hud.toggle();
        }
    }

    /** A texture made from an image in memory (26.4: no DynamicTexture any more). The image is not kept. */
    static void registerImage(Identifier location, NativeImage image) {
        try (image) {
            TextureResources texture = TextureResources.from2dImage(location::toString, image);
            Minecraft.getInstance().getTextureManager().registerProvider(location, new ExternalTextureProvider(texture));
        }
    }

    static ClientAsset.Texture texture(Identifier location) {
        return location == null ? null : new ClientAsset.ResourceTexture(location, location);
    }
}
