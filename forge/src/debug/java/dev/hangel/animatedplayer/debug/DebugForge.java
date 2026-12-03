package dev.hangel.animatedplayer.debug;

import dev.hangel.animatedplayer.AnimatedPlayer;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ExtensionPoint;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.client.gui.screen.ModListScreen;
import net.minecraftforge.fml.common.Mod;

/** Forge entry of the debug harness (runDebugClient): ticks DebugHarness and gives it Forge's screens. */
@Mod.EventBusSubscriber(modid = AnimatedPlayer.MODID, value = Dist.CLIENT)
public final class DebugForge {
    static {
        DebugHarness.modListScreen = ModListScreen::new;
        DebugHarness.configScreen = parent -> ModList.get().getModContainerById(AnimatedPlayer.MODID).get()
                .getCustomExtension(ExtensionPoint.CONFIGGUIFACTORY).get()
                .apply(Minecraft.getInstance(), parent);
    }

    private DebugForge() {
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            DebugHarness.onTick();
        }
    }
}
