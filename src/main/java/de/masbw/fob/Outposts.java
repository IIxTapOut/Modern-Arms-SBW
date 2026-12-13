package de.masbw.fob;

import de.masbw.map.MapMarker;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import javax.annotation.Nullable;
import java.util.ArrayList;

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

    /** Die Mitte der Basis (der Gefechtsstand), oder null ohne Basis. */
    @Nullable
    public static BlockPos baseCentre(ServerLevel level) {
        FobManager.Data d = FobManager.data(level);
        if (!d.founded) return null;
        int[] hq = FobPlan.get(level.getServer()).plots.getOrDefault("hq", new int[]{101, 40, 125, 58});
        return FobManager.world(level, (hq[0] + hq[2]) / 2, -1, (hq[1] + hq[3]) / 2);
    }

    /** Was die Militärkarte von Basis und Außenposten zeigt. */
    public static List<MapMarker> markers(ServerLevel level) {
        List<MapMarker> out = new ArrayList<>();
        BlockPos base = baseCentre(level);
        if (base != null) out.add(new MapMarker(MapMarker.Kind.HQ, base.getX(), base.getZ(), 0f, "map.masbw.hq|"));
        return out;
    }
}
