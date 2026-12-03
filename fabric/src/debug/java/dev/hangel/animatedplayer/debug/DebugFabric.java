package dev.hangel.animatedplayer.debug;

import com.terraformersmc.modmenu.gui.ModsScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/**
 * Fabric entry of the debug harness (runDebugClient, its own "animatedplayer_debug" mod). Its mixin draws the local
 * player while the side camera is used (NeoForge patches that in).
 */
public final class DebugFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        DebugHarness.modListScreen = ModsScreen::new;
        ClientTickEvents.END_CLIENT_TICK.register(mc -> DebugHarness.onTick());
    }
}
