package de.masbw.combat;

import java.util.ArrayList;
import java.util.List;

/**
 * Waffen aus dem TaCZ-Waffenpaket „Call of Duty Warzone“ (TuziBeier, CurseForge, Fassung 1.1.8B). Das Paket gehört nicht
 * zum Addon (Lizenz des Autors). Seit 0.28.2 lädt Update.bat es nicht mehr: Modelle und Texturen brauchen den Mod
 * TaCZ:Arcana (verschlüsselt im Paket), ohne ihn sieht man lila-schwarze Würfel. Legt jemand Paket und Arcana selbst
 * in {@code tacz} bzw. {@code mods}, führen Soldaten,
 * Großmächte, Söldner, Stadtbeute und Händler auch diese Waffen; fehlt es, überspringt {@link TaczGuns#pick} sie von
 * selbst. Jede Liste unten wird an die TaCZ-Liste der Rolle angehängt, so kommt etwa die Hälfte der Waffen aus dem Paket.
 * Nicht zugeordnet: die übermächtigen JAK-Umbauten (Deathmarch, Hand Cannon …) und Waffen, die auf Distanz auf 1 Schaden
 * fallen (ISO 45, FSS, P890, Haymaker); siehe den Waffenvergleich.
 */
public final class Warzone {
    private Warzone() {}

    /** Sturmgewehre (5,56 mm NATO), westlich. */
    public static final List<String> RIFLES_WEST = List.of("nmw2:m4", "nmw2:m13b", "bo6:xm4", "nmw3:mcw", "nmw3:holger556",
            "nmw2:iso_hemlock_556", "bo7:m15mod0");
    /** Sturmgewehre (5,45 und 7,62 mm), östlich. */
    public static final List<String> RIFLES_EAST = List.of("nmw2:kastov762", "nmw2:kastov545", "nmw2:kastov74u",
            "bo6:aek973_fa", "nmw3:sva545", "jak:jak_requiem_762");
    /** Sturmgewehre der Volksrepublik. */
    public static final List<String> RIFLES_PEOPLES = List.of("bo6:cr56_amax", "nmw3:bal27", "nmw2:chimera");
    public static final List<String> MG_WEST = List.of("nmw3:holger26", "nmw2:raal");
    public static final List<String> MG_EAST = List.of("jak:jak_burnout");
    public static final List<String> MG_PEOPLES = List.of("bo6:feng82");
    public static final List<String> MARKSMAN_WEST = List.of("nmw2:so14", "nmw2:ebr14", "bo6:tr2", "nmw3:dm56");
    public static final List<String> MARKSMAN_EAST = List.of("nmw3:longbow", "bo6:aek973");
    /** Schwere Scharfschützengewehre (eigene Scharfschützen). */
    public static final List<String> SNIPERS = List.of("bo6:hdr", "bo7:hawker_hx", "nmw2:ebr14");
    // static_hv, vaznev9k, akita und kv_broadside fehlen hier: in NPC-Hand treffen sie nicht (Test npcWarzoneGunsFire).
    // Für Spieler bleiben sie baubar und im Fundgut.
    public static final List<String> SMGS_WEST = List.of("nmw2:vel46", "nmw3:amr9", "bo6:saug");
    public static final List<String> SMGS_EAST = List.of("bo6:ksv");
    public static final List<String> SHOTGUNS = List.of("bo6:marine_sp");
    public static final List<String> PISTOLS = List.of("nmw2:x12", "nmw3:renetti", "bo7:jager45");
    /** Stadtbeute und Händler: ein bunter Querschnitt. */
    public static final List<String> LOOT_LONG = List.of("nmw2:m4", "nmw2:kastov762", "nmw2:vaznev9k", "nmw3:amr9",
            "bo6:marine_sp", "bo7:akita", "nmw3:stg44", "nmw3:kar98k", "nmw2:m16", "nmw2:vel46");

    /** Seltene starke Funde (Schatz in Stadtkisten, Versorgungsabwürfe). */
    public static final List<String> LOOT_STRONG = List.of("nmw2:m13b", "bo7:mk35_isr", "nmw3:holger26", "bo6:tr2",
            "bo7:hawker_hx", "nmw2:vel46", "bo6:feng82");

    /** Die TaCZ-Liste mit den Warzone-Waffen dahinter (neue Liste). */
    @SafeVarargs
    public static List<String> with(List<String> base, List<String>... extra) {
        List<String> out = new ArrayList<>(base);
        for (List<String> e : extra) for (String s : e) if (!out.contains(s)) out.add(s);
        return List.copyOf(out);
    }

    /** Dasselbe für die Felder, die noch Arrays sind. */
    public static String[] with(String[] base, List<String> extra) {
        List<String> out = new ArrayList<>(List.of(base));
        for (String s : extra) if (!out.contains(s)) out.add(s);
        return out.toArray(new String[0]);
    }
}
