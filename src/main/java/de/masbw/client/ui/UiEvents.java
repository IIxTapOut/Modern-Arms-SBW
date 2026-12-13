package de.masbw.client.ui;

import de.masbw.MaSbw;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** Ticks the showroom camera and the hologram; while the camera is away the hand and the HUD stay hidden. */
@EventBusSubscriber(modid = MaSbw.MODID, value = Dist.CLIENT)
public final class UiEvents {
    private UiEvents() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        ShowroomCamera.tick();
        Hologram.tick();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHand(RenderHandEvent e) {
        if (ShowroomCamera.away()) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHud(RenderGuiOverlayEvent.Pre e) {
        // the showroom camera shows the world only; the quick attachment menu has the screen to itself
        if (ShowroomCamera.away())
            e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent e) {
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) Hologram.render(e);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        ShowroomCamera.reset();
        Hologram.clear();
    }
}
