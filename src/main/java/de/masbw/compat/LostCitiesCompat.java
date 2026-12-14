package de.masbw.compat;

import de.masbw.MaSbw;
import mcjty.lostcities.api.ILostCities;
import mcjty.lostcities.api.ILostCityInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.fml.InterModComms;

import java.util.function.Function;

/**
 * The Lost Cities: ob ein Chunk zu einer Stadt gehört. Lost-Cities-Städte zählen für das Addon wie die Sperrzone einer
 * Karte: mehr Zombies, Stadtbeute, und dort entstehen keine Aufträge, Außenposten oder Basis (die Gebäude bleiben heil).
 * Nur laden, wenn Lost Cities da ist ({@link Cities}).
 */
public final class LostCitiesCompat {
    private LostCitiesCompat() {}

    private static volatile ILostCities api;

    /** Beim Laden der Mods: Lost Cities um seine Schnittstelle bitten. */
    static void enqueue() {
        InterModComms.sendTo(ILostCities.LOSTCITIES, ILostCities.GET_LOST_CITIES, () -> (Function<ILostCities, Void>) a -> {
            api = a;
            MaSbw.LOG.info("The Lost Cities: Städte zählen als Stadt (Zombies, Beute, keine Bauten)");
            return null;
        });
    }

    /** Liegt der Block in einem Stadt-Chunk von Lost Cities? Falsch, wenn Lost Cities in dieser Welt nicht aktiv ist. */
    static boolean city(ServerLevel level, int x, int z) {
        ILostCities a = api;
        if (a == null) return false;
        try {
            ILostCityInformation info = a.getLostInfo(level);
            return info != null && info.getChunkInfo(x >> 4, z >> 4).isCity();
        } catch (RuntimeException e) {
            return false;
        }
    }

    static boolean active(ServerLevel level) {
        ILostCities a = api;
        try {
            return a != null && a.getLostInfo(level) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
