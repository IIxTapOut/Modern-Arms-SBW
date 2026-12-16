package de.masbw.client;

import de.masbw.MaSbw;
import de.masbw.fob.ParkedVehicles;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Geparkte Fahrzeuge auf dem Client: um den ganzen Client-Tick herum schlafen legen und wecken (siehe {@link ParkedVehicles}). */
@Mod.EventBusSubscriber(modid = MaSbw.MODID, value = Dist.CLIENT)
public final class ParkedVehiclesClient {
    private ParkedVehiclesClient() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (e.phase == TickEvent.Phase.START) {
            if (!Minecraft.getInstance().isPaused()) ParkedVehicles.sleep(level);
        } else ParkedVehicles.wake(level);
    }
}
