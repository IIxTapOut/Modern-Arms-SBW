package de.masbw.entity;

import net.minecraft.util.RandomSource;

import java.util.List;
import java.util.Locale;

/**
 * Was ein Söldner in seinem Trupp macht – jede Rolle mit eigenem Aussehen, eigenen SBW-Waffen und Verhalten:
 * Schütze (Allrounder), Scharfschütze (Ghillie, Zielfernrohr blitzt), Schwerer (MG, zäh), Sanitäter, Offizier
 * (funkt sein Ziel an alle Söldner in der Nähe).
 */
public enum MercenaryRole {
    RIFLEMAN(55, null, 24, 0.30, 2.6f),
    SNIPER(11, List.of("svd", "mosin_nagant", "k_98", "hunting_rifle"), 22, 0.30, 0.9f),
    HEAVY(12, List.of("rpk", "m_60"), 36, 0.25, 3.2f),
    MEDIC(12, List.of("mp_5", "glock_17"), 24, 0.32, 2.8f),
    OFFICER(10, List.of("m_1911", "ak_12", "m_4"), 28, 0.30, 2.2f);

    public final int weight;
    /** null = allgemeiner Waffenpool (Pistole, MP, Gewehr, Flinte) */
    public final List<String> guns;
    public final double health, speed;
    /** Streuung in Grad. */
    public final float spread;

    MercenaryRole(int weight, List<String> guns, double health, double speed, float spread) {
        this.weight = weight;
        this.guns = guns;
        this.health = health;
        this.speed = speed;
        this.spread = spread;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static MercenaryRole random(RandomSource rnd) {
        int total = 0;
        for (MercenaryRole r : values()) total += r.weight;
        int roll = rnd.nextInt(total);
        for (MercenaryRole r : values()) {
            roll -= r.weight;
            if (roll < 0) return r;
        }
        return RIFLEMAN;
    }

    public static MercenaryRole byId(int id) {
        MercenaryRole[] v = values();
        return id >= 0 && id < v.length ? v[id] : RIFLEMAN;
    }
}
