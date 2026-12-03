package dev.hangel.animatedplayer.client;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

/** A player's textures and arm model, the way 1.20.2+ groups them (1.20.1 has separate getters). */
public record PlayerSkin(ResourceLocation texture, ResourceLocation capeTexture, ResourceLocation elytraTexture, Model model) {
    public enum Model {
        SLIM,
        WIDE;

        public static Model byName(String name) {
            return "slim".equals(name) ? SLIM : WIDE;
        }
    }

    public static PlayerSkin of(AbstractClientPlayer player) {
        return new PlayerSkin(player.getSkinTextureLocation(), player.getCloakTextureLocation(), player.getElytraTextureLocation(),
                Model.byName(player.getModelName()));
    }
}
