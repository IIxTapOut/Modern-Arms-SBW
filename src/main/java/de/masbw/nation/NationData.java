package de.masbw.nation;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.EnumMap;
import java.util.Map;

/**
 * Der Ruf bei den Großmächten, für die ganze Welt (das Spiel ist für einen Spieler gedacht): -50 bis 100, am Anfang 0
 * (neutral). Ab {@link #HOSTILE} abwärts feindlich, ab {@link #ALLIED} verbündet. Ein schlechter Ruf erholt sich langsam
 * ({@link #DRIFT} je Tag Richtung 0), ein guter bleibt.
 */
public final class NationData extends SavedData {
    private static final String NAME = "masbw_nations";
    public static final int HOSTILE = -30, RESPECTED = 15, ALLIED = 40, DRIFT = 5;
    /** Tiefer sinkt der Ruf nicht: Nach spätestens fünf Tagen ist eine Macht wieder neutral. */
    public static final int MIN = -50;
    /** So viel Ruf bringt Handel höchstens je Nation und Tag. */
    public static final int TRADE_PER_DAY = 6;

    public enum Standing {HOSTILE, NEUTRAL, RESPECTED, ALLIED}

    final Map<Nation, Integer> rep = new EnumMap<>(Nation.class);
    final Map<Nation, Integer> traded = new EnumMap<>(Nation.class);
    long day = -1;

    public static NationData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(NationData::load, NationData::new, NAME);
    }

    static NationData load(CompoundTag t) {
        NationData d = new NationData();
        for (Nation n : Nation.values()) {
            d.rep.put(n, t.getInt("Rep_" + n.id()));
            d.traded.put(n, t.getInt("Traded_" + n.id()));
        }
        d.day = t.getLong("Day");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        for (Nation n : Nation.values()) {
            t.putInt("Rep_" + n.id(), rep(n));
            t.putInt("Traded_" + n.id(), traded.getOrDefault(n, 0));
        }
        t.putLong("Day", day);
        return t;
    }

    public int rep(Nation n) {
        return rep.getOrDefault(n, 0);
    }

    public void set(Nation n, int v) {
        rep.put(n, Mth.clamp(v, MIN, 100));
        setDirty();
    }

    public void add(Nation n, int delta) {
        set(n, rep(n) + delta);
    }

    public Standing standing(Nation n) {
        return standing(rep(n));
    }

    public static Standing standing(int r) {
        return r <= HOSTILE ? Standing.HOSTILE : r >= ALLIED ? Standing.ALLIED : r >= RESPECTED ? Standing.RESPECTED : Standing.NEUTRAL;
    }

    /** Ruf für einen Handel, solange das Tageslimit nicht erreicht ist. */
    public void traded(Nation n) {
        int t = traded.getOrDefault(n, 0);
        if (t >= TRADE_PER_DAY) return;
        traded.put(n, t + 1);
        add(n, 1);
    }

    /** Einmal je Spieltag: schlechter Ruf erholt sich ein wenig, das Handelslimit beginnt neu. */
    void newDay(long d) {
        if (d == day) return;
        if (day >= 0)
            for (Nation n : Nation.values()) if (rep(n) < 0) set(n, Math.min(0, rep(n) + DRIFT));
        traded.clear();
        day = d;
        setDirty();
    }
}
