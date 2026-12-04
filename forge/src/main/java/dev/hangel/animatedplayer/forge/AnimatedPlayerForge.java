package dev.hangel.animatedplayer.forge;

import dev.hangel.animatedplayer.AnimatedPlayer;
import dev.hangel.animatedplayer.client.ClientProxy;
import dev.hangel.animatedplayer.config.ModSettings;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Forge entry point, client only (name and version from mcmod.info). The player renderers are swapped in at
 * post-init (see PlayerLayers).
 */
@Mod(modid = AnimatedPlayer.MODID, useMetadata = true, clientSideOnly = true, acceptedMinecraftVersions = "[1.12.2,)",
        guiFactory = "dev.hangel.animatedplayer.forge.GuiFactory")
public class AnimatedPlayerForge {
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        ModSettings.load(event.getModConfigurationDirectory().toPath());
        MinecraftForge.EVENT_BUS.register(this);
        if (Boolean.getBoolean("animatedplayer.debug")) {
            // Dev runs only (runDebugClient): the debug harness, which is not part of the jar.
            try {
                Class.forName("dev.hangel.animatedplayer.debug.DebugForge").getMethod("init").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        ClientProxy.install();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ClientProxy.onClientTick();
        }
    }
}
