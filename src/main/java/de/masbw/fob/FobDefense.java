package de.masbw.fob;

import net.minecraft.server.level.ServerLevel;

/** Feste Verteidigung der Basis: kommt mit SBW-Geschützen in einer späteren Etappe (im Bau-Menü als „geplant“). */
public final class FobDefense {
    private FobDefense() {}

    /** {stehende Stellungen, alle Stellungen}. */
    public static int[] status(ServerLevel level) {
        return new int[]{0, 0};
    }
}
