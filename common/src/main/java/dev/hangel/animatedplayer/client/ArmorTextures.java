package dev.hangel.animatedplayer.client;

import java.util.Locale;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.ForgeHooksClient;

/** Armor texture: the vanilla path, through Forge's hook so modded armor can customize it (as LayerArmorBase does). */
public final class ArmorTextures {
    private ArmorTextures() {
    }

    /** {@code overlay}: null for the base layer, "overlay" for the undyed layer of dyeable armor. */
    static ResourceLocation texture(AbstractClientPlayer player, ItemStack stack, EntityEquipmentSlot slot, boolean inner, String overlay) {
        String name = ((ItemArmor) stack.getItem()).getArmorMaterial().getName();
        String domain = "minecraft";
        int idx = name.indexOf(':');
        if (idx != -1) {
            domain = name.substring(0, idx);
            name = name.substring(idx + 1);
        }
        String texture = String.format(Locale.ROOT, "%s:textures/models/armor/%s_layer_%d%s.png", domain, name, inner ? 2 : 1,
                overlay == null ? "" : "_" + overlay);
        return new ResourceLocation(ForgeHooksClient.getArmorTexture(player, stack, texture, slot, overlay));
    }
}
