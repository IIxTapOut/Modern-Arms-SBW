package de.masbw.nation;

import de.masbw.entity.MercenaryRole;

import de.masbw.combat.Warzone;
import java.util.List;
import java.util.Locale;

/**
 * Die drei Großmächte. Jede hat ihr Gebiet draußen im Land ({@link Nations#territory}), eigene Uniformen, eigene
 * TaCZ-Waffen und ihren Ruf beim Spieler ({@link NationData}). Fahrzeuge haben sie nicht: Sie kämpfen zu Fuß.
 * Westallianz gegen Ostblock und Volksrepublik; Ostblock und Volksrepublik verstehen sich.
 */
public enum Nation {
    WEST(0x3B6FB6, Warzone.with(List.of("m4a1", "hk416d", "scar_l", "m16a4"), Warzone.RIFLES_WEST),
            Warzone.with(List.of("m249"), Warzone.MG_WEST), Warzone.with(List.of("mk14", "m700"), Warzone.MARKSMAN_WEST),
            Warzone.with(List.of("hk_mp5a5", "m9a4"), Warzone.SMGS_WEST), Warzone.with(List.of("p320", "scar_l"), Warzone.PISTOLS)),
    EAST(0xB03A2E, Warzone.with(List.of("ak74m", "ak12", "ak47"), Warzone.RIFLES_EAST),
            Warzone.with(List.of("pkm", "rpk"), Warzone.MG_EAST), Warzone.with(List.of("svd"), Warzone.MARKSMAN_EAST),
            Warzone.with(List.of("ak74m", "cz75"), Warzone.SMGS_EAST), Warzone.with(List.of("ak12", "cz75"), Warzone.PISTOLS)),
    PEOPLES(0xD4A017, Warzone.with(List.of("qbz_95", "qbz_191", "type_81"), Warzone.RIFLES_PEOPLES),
            Warzone.with(List.of("rpk"), Warzone.MG_PEOPLES), Warzone.with(List.of("svd", "sks_tactical"), Warzone.MARKSMAN_EAST),
            Warzone.with(List.of("ump45", "cz75"), Warzone.SMGS_EAST), Warzone.with(List.of("qbz_191", "cz75"), Warzone.PISTOLS));

    /** Farbe auf der Karte und am Ärmelabzeichen. */
    public final int color;
    public final List<String> rifles, machineGuns, marksman, medic, officer;

    Nation(int color, List<String> rifles, List<String> machineGuns, List<String> marksman, List<String> medic, List<String> officer) {
        this.color = color;
        this.rifles = rifles;
        this.machineGuns = machineGuns;
        this.marksman = marksman;
        this.medic = medic;
        this.officer = officer;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Sprachschlüssel des Namens ("Westallianz"). */
    public String key() {
        return "nation.masbw." + id();
    }

    /** Die Waffen einer Rolle in dieser Armee. */
    public List<String> guns(MercenaryRole role) {
        return switch (role) {
            case HEAVY -> machineGuns;
            case SNIPER -> marksman;
            case MEDIC -> medic;
            case OFFICER -> officer;
            default -> rifles;
        };
    }

    /** Verfeindet: Ihre Trupps bekämpfen sich, wo sie sich treffen. */
    public boolean enemyOf(Nation o) {
        return o != this && (this == WEST || o == WEST);
    }

    public static Nation byId(String id) {
        for (Nation n : values()) if (n.id().equals(id)) return n;
        return null;
    }

    public static Nation byOrdinal(int i) {
        return i >= 0 && i < values().length ? values()[i] : null;
    }
}
