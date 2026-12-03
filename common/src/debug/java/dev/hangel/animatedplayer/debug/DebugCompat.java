package dev.hangel.animatedplayer.debug;

import net.minecraft.client.Minecraft;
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

    static ClientAsset.Texture texture(Identifier location) {
        return location == null ? null : new ClientAsset.ResourceTexture(location, location);
    }
}
