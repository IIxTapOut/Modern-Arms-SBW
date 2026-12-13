package de.masbw.entity;

import java.util.List;
import java.util.Locale;

/**
 * Was ein angeworbener Soldat macht. Preis in Smaragden, SBW-Waffen (die erste vorhandene aus der Liste), Leben, Tempo
 * und Streuung in Grad (SBW-Maß; ein Spieler aus der Hüfte hat etwa 2-6):
 * <ul>
 *     <li>RIFLEMAN: Sturmgewehr, Allrounder.</li>
 *     <li>MACHINE_GUNNER: MG, lange Feuerstöße, hält nieder.</li>
 *     <li>MARKSMAN: Scharfschützengewehr, kämpft von weit weg.</li>
 *     <li>MEDIC: MP, verbindet Verwundete und den Kommandeur.</li>
 *     <li>ANTI_TANK: Gewehr plus RPG für Fahrzeuge mit feindlicher Besatzung und große Monster.</li>
 *     <li>ENGINEER: Flinte, repariert SBW-Fahrzeuge der eigenen Seite.</li>
 *     <li>RADIO: Gewehr und Funkgerät, ruft Mörserfeuer auf weiter entfernte Gegner.</li>
 * </ul>
 */
public enum SoldierRole {
    RIFLEMAN(8, List.of("m_4", "hk_416", "qbz_95", "ak_12"), 30, 0.30, 1.6f),
    MACHINE_GUNNER(14, List.of("m_60", "rpk"), 40, 0.27, 2.2f),
    MARKSMAN(14, List.of("m_98b", "svd", "mk_14"), 26, 0.30, 0.4f),
    MEDIC(10, List.of("mp_5", "vector"), 30, 0.32, 2.0f),
    ANTI_TANK(16, List.of("m_4", "hk_416"), 32, 0.29, 1.7f),
    ENGINEER(12, List.of("m_870", "aa_12"), 32, 0.30, 2.0f),
    RADIO(15, List.of("m_4", "hk_416", "qbz_95"), 30, 0.30, 1.6f);

    public final int cost;
    public final List<String> guns;
    public final double health, speed;
    /** Streuung in Grad beim Schuss. */
    public final float spread;

    SoldierRole(int cost, List<String> guns, double health, double speed, float spread) {
        this.cost = cost;
        this.guns = guns;
        this.health = health;
        this.speed = speed;
        this.spread = spread;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static SoldierRole byId(int id) {
        SoldierRole[] v = values();
        return id >= 0 && id < v.length ? v[id] : RIFLEMAN;
    }
}
