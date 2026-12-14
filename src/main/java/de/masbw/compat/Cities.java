package de.masbw.compat;

import de.masbw.MaSbw;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent;

/** Städte aus anderen Mods (The Lost Cities), ohne dass das Addon sie braucht. */
@EventBusSubscriber(modid = MaSbw.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class Cities {
    private Cities() {}

    private static boolean lostCities;

    @SubscribeEvent
    public static void enqueue(InterModEnqueueEvent e) {
        lostCities = ModList.get().isLoaded("lostcities");
        if (lostCities) LostCitiesCompat.enqueue();
    }

    /** Ein Stadt-Chunk von The Lost Cities (falsch ohne Lost Cities oder in Welten ohne Lost Cities). */
    public static boolean lostCity(ServerLevel level, int x, int z) {
        return lostCities && LostCitiesCompat.city(level, x, z);
    }

    /** Erzeugt Lost Cities in dieser Welt Städte? */
    public static boolean lostCitiesActive(ServerLevel level) {
        return lostCities && LostCitiesCompat.active(level);
    }
}
