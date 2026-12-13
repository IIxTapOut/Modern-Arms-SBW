package de.masbw.fob;

import net.minecraft.server.level.ServerLevel;

import java.util.List;

/** Außenposten: kommen in einer späteren Etappe. Bis dahin gibt es keine. */
public final class Outposts {
    private Outposts() {}

    /** Soldaten mehr je arbeitendem Außenposten. */
    public static final int SOLDIERS = 2;

    public static List<Object> all(ServerLevel level) {
        return List.of();
    }

    public static int working(ServerLevel level) {
        return 0;
    }

    public static long untilRun(ServerLevel level) {
        return 0;
    }
}
