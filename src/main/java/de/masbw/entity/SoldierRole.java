package de.masbw.entity;

import java.util.List;
import java.util.Locale;

/**
 * Was ein angeworbener Soldat macht. Preis in Smaragden, TaCZ-Waffen (eine aus der Liste), Leben, Tempo und Streuung
 * in Grad (zusätzlich zur Streuung der Waffe):
 * <ul>
 *     <li>RIFLEMAN: Sturmgewehr, Allrounder.</li>
 *     <li>MACHINE_GUNNER: MG, lange Feuerstöße, hält nieder.</li>
 *     <li>MARKSMAN: Scharfschützengewehr, kämpft von weit weg.</li>
 *     <li>MEDIC: MP, verbindet Verwundete und den Kommandeur.</li>
 *     <li>ANTI_TANK: Gewehr plus Javelin (SBW) für Fahrzeuge mit feindlicher Besatzung und große Monster.</li>
 *     <li>ENGINEER: Flinte, repariert SBW-Fahrzeuge der eigenen Seite.</li>
 *     <li>RADIO: Gewehr und Funkgerät, ruft Mörserfeuer auf weiter entfernte Gegner.</li>
 * </ul>
 */
public enum SoldierRole {
    RIFLEMAN(8, de.masbw.combat.Warzone.with(List.of("m4a1", "hk416d", "scar_l", "g36k"), de.masbw.combat.Warzone.RIFLES_WEST), 30, 0.30, 1.6f),
    MACHINE_GUNNER(14, de.masbw.combat.Warzone.with(List.of("m249", "pkm"), de.masbw.combat.Warzone.MG_WEST), 40, 0.27, 2.2f),
    MARKSMAN(14, de.masbw.combat.Warzone.with(List.of("ai_awp", "mk14", "scar_mk20"), de.masbw.combat.Warzone.SNIPERS, de.masbw.combat.Warzone.MARKSMAN_WEST), 26, 0.30, 0.4f),
    MEDIC(10, de.masbw.combat.Warzone.with(List.of("hk_mp5a5", "vector45"), de.masbw.combat.Warzone.SMGS_WEST), 30, 0.32, 2.0f),
    ANTI_TANK(16, de.masbw.combat.Warzone.with(List.of("m4a1", "hk416d"), de.masbw.combat.Warzone.RIFLES_WEST), 32, 0.29, 1.7f),
    ENGINEER(12, de.masbw.combat.Warzone.with(List.of("m870", "aa12", "m1014"), de.masbw.combat.Warzone.SHOTGUNS), 32, 0.30, 2.0f),
    RADIO(15, de.masbw.combat.Warzone.with(List.of("m4a1", "hk416d", "scar_l"), de.masbw.combat.Warzone.RIFLES_WEST), 30, 0.30, 1.6f);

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
