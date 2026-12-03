package dev.hangel.animatedplayer.forge;

import dev.hangel.animatedplayer.AnimatedPlayer;
import dev.hangel.animatedplayer.client.ArmorTextures;
import dev.hangel.animatedplayer.client.ClientProxy;
import dev.hangel.animatedplayer.config.ModSettings;
import dev.hangel.animatedplayer.config.SettingsScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.network.FMLNetworkConstants;
import org.apache.commons.lang3.tuple.Pair;

/** Forge entry point, client only. The renderer setup is done by the common mixins (see MixinPlayerRenderer). */
@Mod(AnimatedPlayer.MODID)
public class AnimatedPlayerForge {
    public AnimatedPlayerForge() {
        // Client-only mod: servers do not need it.
        ModLoadingContext.get().registerExtensionPoint(ExtensionPoint.DISPLAYTEST,
                () -> Pair.of(() -> FMLNetworkConstants.IGNORESERVERONLY, (version, network) -> true));
        if (FMLEnvironment.dist == Dist.CLIENT) {
            Client.init();
        }
    }

    private static final class Client {
        static void init() {
            ModSettings.load(FMLPaths.CONFIGDIR.get());
            ArmorTextures.provider = new ForgeArmorTextures();
            // "Config" button of the mod in the Mods list.
            ModLoadingContext.get().registerExtensionPoint(ExtensionPoint.CONFIGGUIFACTORY,
                    () -> (minecraft, parent) -> new SettingsScreen(parent));
            MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
                if (event.phase == TickEvent.Phase.END) {
                    ClientProxy.onClientTick();
                }
            });
        }
    }
}
