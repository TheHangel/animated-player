package dev.hangel.animatedplayer.client;

import java.util.Locale;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/**
 * Armor texture. Same rule as vanilla HumanoidArmorLayer by default; a loader can replace {@link #provider}
 * with its own hooks (Forge lets modded armor customize it).
 */
public final class ArmorTextures {
    public interface Provider {
        /** {@code overlay}: null for the base layer, "overlay" for the undyed layer of dyeable armor. */
        ResourceLocation texture(AbstractClientPlayer player, ItemStack stack, EquipmentSlot slot, boolean inner, String overlay);
    }

    public static final Provider VANILLA = (player, stack, slot, inner, overlay) -> new ResourceLocation(defaultTexture(stack, inner, overlay));

    public static Provider provider = VANILLA;

    private ArmorTextures() {
    }

    /** "namespace:textures/models/armor/<material>_layer_<1|2>[_overlay].png", as vanilla (and Forge) build it. */
    public static String defaultTexture(ItemStack stack, boolean inner, String overlay) {
        String name = ((ArmorItem) stack.getItem()).getMaterial().getName();
        String domain = "minecraft";
        int idx = name.indexOf(':');
        if (idx != -1) {
            domain = name.substring(0, idx);
            name = name.substring(idx + 1);
        }
        return String.format(Locale.ROOT, "%s:textures/models/armor/%s_layer_%d%s.png", domain, name, inner ? 2 : 1,
                overlay == null ? "" : "_" + overlay);
    }

    static ResourceLocation texture(AbstractClientPlayer player, ItemStack stack, EquipmentSlot slot, boolean inner, String overlay) {
        return provider.texture(player, stack, slot, inner, overlay);
    }
}
