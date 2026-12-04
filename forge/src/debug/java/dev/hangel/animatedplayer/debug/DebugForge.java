package dev.hangel.animatedplayer.debug;

import net.minecraftforge.fml.client.GuiModList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Forge entry of the debug harness (runDebugClient): ticks DebugHarness and gives it Forge's mod list. */
public final class DebugForge {
    static {
        DebugHarness.modListScreen = GuiModList::new;
    }

    private DebugForge() {
    }

    /** Called by the mod (reflection, debug runs only): the debug classes are not scanned as part of the mod. */
    public static void init() {
        MinecraftForge.EVENT_BUS.register(DebugForge.class);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            DebugHarness.onTick();
        }
    }

    /**
     * Vanilla never draws the local player when another entity is the camera: the side camera would show an empty
     * world, so the player is drawn here.
     */
    @SubscribeEvent
    public static void onRenderWorldLast(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.getRenderViewEntity() == mc.player) {
            return;
        }
        RenderHelper.enableStandardItemLighting();
        mc.entityRenderer.enableLightmap();
        // RenderPlayer also skips the local player unless it is the render view entity.
        net.minecraft.entity.Entity view = mc.getRenderManager().renderViewEntity;
        mc.getRenderManager().renderViewEntity = mc.player;
        mc.getRenderManager().renderEntityStatic(mc.player, event.getPartialTicks(), false);
        mc.getRenderManager().renderViewEntity = view;
        mc.entityRenderer.disableLightmap();
        RenderHelper.disableStandardItemLighting();
    }
}
