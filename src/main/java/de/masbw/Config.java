package de.masbw;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Einstellungen (config/masbw-common.toml). Grundsatz: casual – die eigene Seite darf stärker sein als der Gegner. */
public final class Config {
    private Config() {}

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue MERCENARY_SPAWNS = B
            .comment("Söldner spawnen selten unter freiem Himmel in der Oberwelt.")
            .define("mercenarySpawns", true);
    public static final ModConfigSpec.DoubleValue MERCENARY_DAMAGE = B
            .comment("Schaden der Söldner-Waffen gegenüber derselben SBW-Waffe in Spielerhand (1 = gleich).")
            .defineInRange("mercenaryDamage", 0.45, 0.05, 2.0);
    public static final ModConfigSpec.DoubleValue SOLDIER_DAMAGE = B
            .comment("Schaden der Waffen deiner Soldaten gegenüber derselben SBW-Waffe in Spielerhand.")
            .defineInRange("soldierDamage", 1.0, 0.05, 3.0);
    public static final ModConfigSpec.DoubleValue AIM_ERROR = B
            .comment("Faktor auf die Streuung aller KI-Schützen (kleiner = treffsicherer).")
            .defineInRange("aimError", 1.0, 0.1, 4.0);
    public static final ModConfigSpec.IntValue SOLDIER_LIMIT = B
            .comment("Wie viele Soldaten ein Spieler gleichzeitig führen kann.")
            .defineInRange("soldierLimit", 8, 1, 64);
    public static final ModConfigSpec.BooleanValue WOUNDED_SOLDIERS = B
            .comment("Schwer getroffene Soldaten gehen verwundet zu Boden, statt zu sterben, und werden von Kameraden geborgen.")
            .define("woundedSoldiers", true);
    public static final ModConfigSpec.BooleanValue FLANKING = B
            .comment("Kämpfer flankieren ein Ziel, das sich hinter Deckung verschanzt.")
            .define("flanking", true);
    public static final ModConfigSpec.BooleanValue NO_FRIENDLY_FIRE = B
            .comment("Kugeln fliegen durch die eigenen Leute (du und deine Soldaten; Söldner untereinander).")
            .define("noFriendlyFire", true);

    public static final ModConfigSpec.BooleanValue MERCENARY_RAIDS = B
            .comment("Söldnertrupps überfallen ab und zu das Dorf, in dem sich ein Spieler aufhält.")
            .define("mercenaryRaids", true);
    public static final ModConfigSpec.DoubleValue RAID_CHANCE = B
            .comment("Chance je 30 Sekunden im Dorf, dass ein Überfall beginnt (höchstens einer je Spieler alle 3 Tage).")
            .defineInRange("raidChance", 0.03, 0.0, 1.0);

    // ------------------------------------------------------------------ Basis
    public static final ModConfigSpec.BooleanValue BASE_ATTACKS = B
            .comment("Söldner greifen ab und zu die Basis an (nur während du dort bist).")
            .define("baseAttacks", true);
    public static final ModConfigSpec.IntValue BASE_ATTACK_DAYS = B
            .comment("Tage (Spielzeit) zwischen zwei Angriffen auf die Basis, im Schnitt.")
            .defineInRange("baseAttackDays", 3, 1, 30);
    public static final ModConfigSpec.EnumValue<de.masbw.fob.FobAttacks.Intensity> BASE_ATTACK_STRENGTH = B
            .comment("Stärke der Angriffe: LIGHT, NORMAL, STRONG, EXTREME.")
            .defineEnum("baseAttackStrength", de.masbw.fob.FobAttacks.Intensity.LIGHT);
    public static final ModConfigSpec.BooleanValue BASE_NO_MONSTERS = B
            .comment("In der Basis spawnen keine Monster von selbst.")
            .define("noMonstersInBase", true);
    public static final ModConfigSpec.BooleanValue BASE_DIESEL = B
            .comment("Die Basis braucht Strom (von der Raffinerie): für Ladestationen, Fahrzeugplätze, Geschütze, Flutlicht, Fabrik, Silo. Aus = alles kostenlos.")
            .define("baseDiesel", true);
    public static final ModConfigSpec.BooleanValue BASE_AMMO = B
            .comment("Die Basis zählt Munition: Aufmunitionieren nimmt aus dem Vorrat des Munitionslagers.")
            .define("baseAmmo", true);
    public static final ModConfigSpec.BooleanValue BASE_REPAIR = B
            .comment("Pioniere setzen zerstörte Blöcke der Basis wieder ein (Material aus dem Nachschublager).")
            .define("baseRepair", true);
    public static final ModConfigSpec.BooleanValue BASE_LIFE = B
            .comment("Leben in der Basis: Soldaten ohne Auftrag haben einen Tagesablauf (Wecken, Antreten, Schießstand, Freizeit).")
            .define("baseLife", true);
    public static final ModConfigSpec.BooleanValue BASE_RADIO = B
            .comment("Die Lautsprecher an den Flutlichtmasten spielen Musik.")
            .define("baseRadio", true);
    public static final ModConfigSpec.BooleanValue RADIO_CALLS = B
            .comment("Meldungen der Basis kommen als Funkspruch (mit kurzem Funkgeräusch).")
            .define("radioCalls", true);
    public static final ModConfigSpec.DoubleValue BUILD_COST = B
            .comment("Faktor auf die Baukosten der Basis und die Teile am Fahrzeug-Terminal (0 = kostenlos).")
            .defineInRange("buildCostMultiplier", 1.0, 0.0, 4.0);
    public static final ModConfigSpec.BooleanValue CHEAP_AMMO = B
            .comment("Günstige Rezepte für SBW-Munition (Eisen, Kupfer, Schwarzpulver, TNT statt Stahl, Wolfram und Gefechtsköpfen). Wirkt nach einem Neustart oder /reload.")
            .define("cheapAmmo", true);
    public static final ModConfigSpec.IntValue OUTPOSTS = B
            .comment("Wie viele Außenposten (mit dem Außenposten-Planer, abseits der Basis) es geben darf; 0 = keine.")
            .defineInRange("outposts", 4, 0, 12);
    public static final ModConfigSpec.BooleanValue OUTPOST_SUPPLY = B
            .comment("Außenposten schicken alle paar Minuten Strom und Munition an die Basis.")
            .define("outpostSupply", true);
    public static final ModConfigSpec.BooleanValue OUTPOST_DEFENSE = B
            .comment("Außenposten haben zwei Lasertürme und zwei eigene Wachen.")
            .define("outpostDefense", true);
    public static final ModConfigSpec.DoubleValue MISSION_REWARD = B
            .comment("Faktor auf die Smaragde, die Aufträge bringen.")
            .defineInRange("missionRewardMultiplier", 1.0, 0.25, 4.0);
    public static final ModConfigSpec.BooleanValue RECON = B
            .comment("Aufklärung: Die Basis erkundet das Land 500 Blöcke um sich herum, es erscheint auf der Militärkarte.")
            .define("recon", true);
    public static final ModConfigSpec.BooleanValue MAP_DISCOVERY = B
            .comment("Feindliche Stellungen kommen auf die Militärkarte, sobald jemand in ihre Nähe kommt.")
            .define("mapDiscovery", true);

    public static final ModConfigSpec SPEC = B.build();
}
