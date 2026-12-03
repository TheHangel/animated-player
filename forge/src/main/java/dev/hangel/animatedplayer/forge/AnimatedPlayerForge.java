package dev.hangel.animatedplayer.forge;

import dev.hangel.animatedplayer.AnimatedPlayer;
import dev.hangel.animatedplayer.client.ArmorTextures;
import dev.hangel.animatedplayer.client.ClientProxy;
import dev.hangel.animatedplayer.config.ModSettings;
import dev.hangel.animatedplayer.config.SettingsScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * Forge (and NeoForge 1.20.1) entry point, client only. The renderer setup is done by the common mixins
 * (see MixinPlayerRenderer).
 */
@Mod(AnimatedPlayer.MODID)
public class AnimatedPlayerForge {
    public AnimatedPlayerForge() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            Client.init();
        }
    }

    private static final class Client {
        static void init() {
            ModSettings.load(FMLPaths.CONFIGDIR.get());
            ArmorTextures.provider = new ForgeArmorTextures();
            // "Config" button of the mod in the Mods list.
            ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                    () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> new SettingsScreen(parent)));
            MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
                if (event.phase == TickEvent.Phase.END) {
                    ClientProxy.onClientTick();
                }
            });
        }
    }
}
