package de.masbw.fob;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Aufträge: kommen in einer späteren Etappe. Bis dahin ist die Auftragsliste leer. */
public final class Missions {
    private Missions() {}

    public static boolean accept(ServerPlayer p, int index) {
        return false;
    }

    public static void abandon(ServerPlayer p) {
    }

    public static CompoundTag menu(ServerLevel level) {
        return new CompoundTag();
    }
}
