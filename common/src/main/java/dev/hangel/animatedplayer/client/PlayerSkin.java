package dev.hangel.animatedplayer.client;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

/** A player's textures and arm model, the way 1.20.2+ groups them (1.20.1 has separate getters). */
public final class PlayerSkin {
    private final ResourceLocation texture;
    private final ResourceLocation capeTexture;
    private final ResourceLocation elytraTexture;
    private final Model model;

    public PlayerSkin(ResourceLocation texture, ResourceLocation capeTexture, ResourceLocation elytraTexture, Model model) {
        this.texture = texture;
        this.capeTexture = capeTexture;
        this.elytraTexture = elytraTexture;
        this.model = model;
    }

    public ResourceLocation texture() {
        return this.texture;
    }

    public ResourceLocation capeTexture() {
        return this.capeTexture;
    }

    public ResourceLocation elytraTexture() {
        return this.elytraTexture;
    }

    public Model model() {
        return this.model;
    }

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
