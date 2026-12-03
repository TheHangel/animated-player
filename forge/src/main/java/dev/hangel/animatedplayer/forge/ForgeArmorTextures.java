package dev.hangel.animatedplayer.forge;

import dev.hangel.animatedplayer.client.ArmorTextures;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;

/** Armor texture through Forge's hook, so modded armor can customize it. */
final class ForgeArmorTextures implements ArmorTextures.Provider {
    @Override
    public ResourceLocation texture(AbstractClientPlayer player, ItemStack stack, EquipmentSlot slot, boolean inner, String overlay) {
        String texture = ArmorTextures.defaultTexture(stack, inner, overlay);
        return new ResourceLocation(ForgeHooksClient.getArmorTexture(player, stack, texture, slot, overlay));
    }
}
