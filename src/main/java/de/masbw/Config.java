package de.masbw;

import net.minecraftforge.common.ForgeConfigSpec;

/** Einstellungen (config/masbw-common.toml). Grundsatz: casual – die eigene Seite darf stärker sein als der Gegner. */
public final class Config {
    /** Schwierigkeit: LEICHT, NORMAL und SCHWER setzen die mit [Voreinstellung] markierten Werte; EIGEN lässt sie, wie sie sind. */
    public enum Preset { CUSTOM, RELAXED, NORMAL, HARD }

    private Config() {}

    private static final ForgeConfigSpec.Builder B = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue MERCENARY_SPAWNS = B
            .comment("Söldner spawnen selten unter freiem Himmel in der Oberwelt.")
            .define("mercenarySpawns", true);
    public static final ForgeConfigSpec.DoubleValue MERCENARY_DAMAGE = B
            .comment("Schaden der Söldner-Waffen gegenüber derselben SBW-Waffe in Spielerhand (1 = gleich).")
            .defineInRange("mercenaryDamage", 0.45, 0.05, 2.0);
    public static final ForgeConfigSpec.DoubleValue SOLDIER_DAMAGE = B
            .comment("Schaden der Waffen deiner Soldaten gegenüber derselben SBW-Waffe in Spielerhand.")
            .defineInRange("soldierDamage", 0.7, 0.05, 3.0);
    public static final ForgeConfigSpec.DoubleValue AIM_ERROR = B
            .comment("Faktor auf die Streuung aller KI-Schützen (kleiner = treffsicherer).")
            .defineInRange("aimError", 1.0, 0.1, 4.0);
    public static final ForgeConfigSpec.IntValue SOLDIER_LIMIT = B
            .comment("Wie viele Soldaten ein Spieler gleichzeitig führen kann.")
            .defineInRange("soldierLimit", 8, 1, 64);
    public static final ForgeConfigSpec.BooleanValue WOUNDED_SOLDIERS = B
            .comment("Schwer getroffene Soldaten gehen verwundet zu Boden, statt zu sterben, und werden von Kameraden geborgen.")
            .define("woundedSoldiers", true);
    public static final ForgeConfigSpec.BooleanValue SOLDIERS_SURVIVE = B
            .comment("Angeworbene Soldaten fallen nicht: tödlich getroffen kommen sie ins Lazarett der Basis und sind nach einigen Minuten wieder einsatzbereit.")
            .define("soldiersSurvive", true);
    public static final ForgeConfigSpec.BooleanValue FLANKING = B
            .comment("Kämpfer flankieren ein Ziel, das sich hinter Deckung verschanzt.")
            .define("flanking", true);
    public static final ForgeConfigSpec.BooleanValue NO_FRIENDLY_FIRE = B
            .comment("Kugeln fliegen durch die eigenen Leute (du und deine Soldaten; Söldner untereinander).")
            .define("noFriendlyFire", true);

    public static final ForgeConfigSpec.BooleanValue MERCENARY_RAIDS = B
            .comment("Söldnertrupps überfallen ab und zu das Dorf, in dem sich ein Spieler aufhält.")
            .define("mercenaryRaids", true);
    public static final ForgeConfigSpec.DoubleValue RAID_CHANCE = B
            .comment("Chance je 30 Sekunden im Dorf, dass ein Überfall beginnt (höchstens einer je Spieler alle 3 Tage).")
            .defineInRange("raidChance", 0.03, 0.0, 1.0);

    // ------------------------------------------------------------------ Basis
    public static final ForgeConfigSpec.BooleanValue BASE_ATTACKS = B
            .comment("Söldner greifen ab und zu die Basis an (nur während du dort bist).")
            .define("baseAttacks", true);
    public static final ForgeConfigSpec.IntValue BASE_ATTACK_DAYS = B
            .comment("Tage (Spielzeit) zwischen zwei Angriffen auf die Basis, im Schnitt.")
            .defineInRange("baseAttackDays", 3, 1, 30);
    public static final ForgeConfigSpec.EnumValue<de.masbw.fob.FobAttacks.Intensity> BASE_ATTACK_STRENGTH = B
            .comment("Stärke der Angriffe: LIGHT, NORMAL, STRONG, EXTREME.")
            .defineEnum("baseAttackStrength", de.masbw.fob.FobAttacks.Intensity.LIGHT);
    public static final ForgeConfigSpec.BooleanValue BASE_NO_MONSTERS = B
            .comment("In der Basis spawnen keine Monster von selbst.")
            .define("noMonstersInBase", true);
    public static final ForgeConfigSpec.BooleanValue BASE_DIESEL = B
            .comment("Die Basis braucht Strom (von der Raffinerie): für Ladestationen, Fahrzeugplätze, Geschütze, Flutlicht, Fabrik, Silo. Aus = alles kostenlos.")
            .define("baseDiesel", true);
    public static final ForgeConfigSpec.BooleanValue BASE_AMMO = B
            .comment("Die Basis zählt Munition: Aufmunitionieren nimmt aus dem Vorrat des Munitionslagers.")
            .define("baseAmmo", true);
    public static final ForgeConfigSpec.BooleanValue BASE_REPAIR = B
            .comment("Pioniere setzen zerstörte Blöcke der Basis wieder ein (Material aus dem Nachschublager).")
            .define("baseRepair", true);
    public static final ForgeConfigSpec.BooleanValue BASE_BLAST_PROOF = B
            .comment("Die Basis ist explosionsfest: Explosionen und Granaten zerstören keine Blöcke in der Basis (Schaden an Lebewesen und Fahrzeugen bleibt). Von Hand abbauen geht weiter.")
            .define("baseBlastProof", true);
    public static final ForgeConfigSpec.BooleanValue BASE_LIFE = B
            .comment("Leben in der Basis: Soldaten ohne Auftrag haben einen Tagesablauf (Wecken, Antreten, Schießstand, Freizeit).")
            .define("baseLife", true);
    public static final ForgeConfigSpec.BooleanValue BASE_RADIO = B
            .comment("Die Lautsprecher an den Flutlichtmasten spielen Musik.")
            .define("baseRadio", true);
    public static final ForgeConfigSpec.BooleanValue RADIO_CALLS = B
            .comment("Meldungen der Basis kommen als Funkspruch (mit kurzem Funkgeräusch).")
            .define("radioCalls", true);
    public static final ForgeConfigSpec.DoubleValue BUILD_COST = B
            .comment("Faktor auf die Baukosten der Basis und die Teile am Fahrzeug-Terminal (0 = kostenlos).")
            .defineInRange("buildCostMultiplier", 1.0, 0.0, 4.0);
    public static final ForgeConfigSpec.BooleanValue CHEAP_AMMO = B
            .comment("Günstige Rezepte für SBW-Munition (Eisen, Kupfer, Schwarzpulver, TNT statt Stahl, Wolfram und Gefechtsköpfen). Wirkt nach einem Neustart oder /reload.")
            .define("cheapAmmo", true);
    public static final ForgeConfigSpec.BooleanValue UNIFIED_GUNS = B
            .comment("Einheitliches Waffen-Crafting: Jede Schusswaffe entsteht am TaCZ-Waffentisch aus drei Waffenteilen (Waffenstahl, Mechanik, Präzisionsteil), Munition aus Kupfer und Schwarzpulver, Aufsätze aus den Waffenteilen. Aus = die Rezepte der Waffenpakete. Wirkt nach Neustart oder /reload.")
            .define("unifiedGuns", true);
    public static final ForgeConfigSpec.BooleanValue CITY_LOOT = B
            .comment("Kisten und Fässer in einer Sperrzone (/masbw sperrzone) bekommen beim ersten Öffnen Stadtbeute: Patronen, Essen, Material, selten Waffen.")
            .define("cityLoot", true);
    public static final ForgeConfigSpec.DoubleValue CITY_LOOT_CHANCE = B
            .comment("Wie viele dieser Kisten etwas bekommen (0 bis 1).")
            .defineInRange("cityLootChance", 0.75, 0.0, 1.0);
    public static final ForgeConfigSpec.BooleanValue ZOMBIE_LOOT = B
            .comment("Zombies lassen manchmal etwas fallen: Patronen (passend zur Waffe des Schützen), Rohstoffe, Essen, selten Medkit, Smaragd oder Aufsatz.")
            .define("zombieLoot", true);
    public static final ForgeConfigSpec.DoubleValue ZOMBIE_LOOT_CHANCE = B
            .comment("Wie oft ein Zombie etwas fallen lässt (0 bis 1). In der Stadt anderthalbmal so oft.")
            .defineInRange("zombieLootChance", 0.3, 0.0, 1.0);
    public static final ForgeConfigSpec.BooleanValue ZOMBIES_VS_ALL = B
            .comment("Zombies greifen auch Soldaten und Söldner an, Söldner wehren sich gegen Zombies.")
            .define("zombiesVsAll", true);
    public static final ForgeConfigSpec.IntValue CITY_ZOMBIES = B
            .comment("Zombies, die in einer Sperrzone (der Stadt) um jeden Spieler unterwegs sind (48 Blöcke), Tag und Nacht. 0 = nur die normalen.")
            .defineInRange("cityZombies", 24, 0, 80);
    public static final ForgeConfigSpec.IntValue WILD_ZOMBIES = B
            .comment("Zombies in Rudeln außerhalb der Stadt um jeden Spieler (64 Blöcke), nachts; tagsüber die Hälfte. 0 = nur die normalen.")
            .defineInRange("wildZombies", 8, 0, 40);
    public static final ForgeConfigSpec.BooleanValue CITY_ONLY_ZOMBIES = B
            .comment("In der Stadt werden Skelette, Creeper, Spinnen, Endermen und Hexen meist durch Zombies ersetzt.")
            .define("cityOnlyZombies", true);
    public static final ForgeConfigSpec.BooleanValue DISTRICTS = B
            .comment("Stadtviertel säubern: Wer in einem Viertel (64 x 64 Blöcke) genug Zombies erledigt, hat dort einige Tage Ruhe.")
            .define("districts", true);
    public static final ForgeConfigSpec.IntValue DISTRICT_KILLS = B
            .comment("So viele Zombies müssen in einem Viertel fallen (durch dich, deine Soldaten oder eure Fahrzeuge), bis es gesäubert ist.")
            .defineInRange("districtKills", 20, 1, 200);
    public static final ForgeConfigSpec.IntValue DISTRICT_DAYS = B
            .comment("So viele Tage bleibt ein gesäubertes Viertel ruhig, dann sickern die Zombies zurück.")
            .defineInRange("districtDays", 3, 1, 30);
    public static final ForgeConfigSpec.BooleanValue CITY_MAP = B
            .comment("Stadtkarte: die Stadt einmal aus der gespeicherten Welt vermessen und unter die Viertel der Militärkarte legen.")
            .define("cityMap", true);
    public static final ForgeConfigSpec.BooleanValue LOOTERS = B
            .comment("Plünderer in der Stadt: selten kleine Gruppen mit einfachen Waffen, schwächer als deine Soldaten.")
            .define("looters", true);
    public static final ForgeConfigSpec.BooleanValue MERC_POSTS = B
            .comment("Söldnerposten draußen im Land: Handelsposten (friedlich, mit Händler) und Banditenlager.")
            .define("mercPosts", true);
    public static final ForgeConfigSpec.BooleanValue NATIONS = B
            .comment("Großmächte draußen im Land (Westallianz, Ostblock, Volksrepublik): Gebiete, Stützpunkte mit Handel, Ruf.")
            .define("nations", true);
    public static final ForgeConfigSpec.BooleanValue NATION_PATROLS = B
            .comment("Patrouillen der Großmächte: selten 4–6 Mann zu Fuß, nur außerhalb der Städte; manchmal ein Grenzgefecht.")
            .define("nationPatrols", true);
    public static final ForgeConfigSpec.BooleanValue XAERO_WAYPOINTS = B
            .comment("Mit Xaero's Minimap: Basis, Außenposten, entdeckte Posten und Auftragsziele im Chat als Wegpunkt anbieten (ein Klick öffnet Xaeros Fenster).")
            .define("xaeroWaypoints", true);
    public static final ForgeConfigSpec.BooleanValue BABY_ZOMBIES = B
            .comment("Baby-Zombies (auch Baby-Wüstenzombies und -Ertrunkene). Aus: jeder Zombie ist erwachsen, auch die schon da sind.")
            .define("babyZombies", false);
    public static final ForgeConfigSpec.IntValue SHOT_ALERT = B
            .comment("Ein Schuss lockt Zombies bis zu so vielen Blöcken an, mit Schalldämpfer ein Viertel. 0 = aus.")
            .defineInRange("shotAlert", 40, 0, 96);
    public static final ForgeConfigSpec.IntValue OUTPOSTS = B
            .comment("Wie viele Außenposten (mit dem Außenposten-Planer, abseits der Basis) es geben darf; 0 = keine.")
            .defineInRange("outposts", 4, 0, 12);
    public static final ForgeConfigSpec.BooleanValue OUTPOST_SUPPLY = B
            .comment("Außenposten schicken alle paar Minuten Strom und Munition an die Basis.")
            .define("outpostSupply", true);
    public static final ForgeConfigSpec.BooleanValue OUTPOST_DEFENSE = B
            .comment("Außenposten haben zwei MG-Stellungen und zwei eigene Wachen.")
            .define("outpostDefense", true);
    public static final ForgeConfigSpec.DoubleValue MISSION_REWARD = B
            .comment("Faktor auf die Smaragde, die Aufträge bringen.")
            .defineInRange("missionRewardMultiplier", 1.0, 0.25, 4.0);
    public static final ForgeConfigSpec.BooleanValue RECON = B
            .comment("Aufklärung: Die Basis erkundet das Land 500 Blöcke um sich herum, es erscheint auf der Militärkarte.")
            .define("recon", true);
    public static final ForgeConfigSpec.BooleanValue MAP_DISCOVERY = B
            .comment("Feindliche Stellungen kommen auf die Militärkarte, sobald jemand in ihre Nähe kommt.")
            .define("mapDiscovery", true);
    public static final ForgeConfigSpec.DoubleValue NATION_PATROL_RATE = B
            .comment("Wie oft Patrouillen der Großmächte auftauchen: 1 = im Schnitt alle 10 Minuten, 2 = doppelt so oft, 0,5 = halb so oft.")
            .defineInRange("nationPatrolRate", 1.0, 0.1, 4.0);
    public static final ForgeConfigSpec.DoubleValue NATION_REP_LOSS = B
            .comment("Faktor auf den Rufverlust, wenn du eine friedliche Macht angreifst (-5) oder ihre Leute tötest (-2 je Mann). 0 = kein Verlust.")
            .defineInRange("nationReputationLoss", 1.0, 0.0, 3.0);
    public static final ForgeConfigSpec.BooleanValue PARKED_VEHICLES = B
            .comment("Geparkte Fahrzeuge (niemand drin, steht, kein Spieler näher als 16 Blöcke) rechnen nur jeden vierten Tick. Spart viel Leistung bei vollem Fuhrpark; Geschütze sind ausgenommen.")
            .define("parkedVehiclesSleep", true);
    public static final ForgeConfigSpec.BooleanValue HORDES = B
            .comment("Zombie-Horden gegen die Basis: alle paar Nächte zieht bei Einbruch der Nacht eine Horde in drei Wellen gegen die Basis (nur wenn du dort bist).")
            .define("hordes", true);
    public static final ForgeConfigSpec.IntValue HORDE_NIGHTS = B
            .comment("Im Schnitt jede wievielte Nacht eine Horde kommt.")
            .defineInRange("hordeNights", 6, 2, 30);
    public static final ForgeConfigSpec.BooleanValue SUPPLY_DROPS = B
            .comment("Versorgungsabwürfe: ab und zu landet 150 bis 450 Blöcke von dir eine Kiste am Fallschirm, mit guter Beute.")
            .define("supplyDrops", true);
    public static final ForgeConfigSpec.IntValue SUPPLY_DROP_MINUTES = B
            .comment("Im Schnitt alle wie viele Minuten ein Abwurf kommt.")
            .defineInRange("supplyDropMinutes", 40, 10, 240);
    public static final ForgeConfigSpec.BooleanValue VEHICLE_ONCE = B
            .comment("Jedes Fahrzeug nur einmal: Ein Typ, den die Basis schon gebaut hat (draußen oder im Fahrzeugdepot), lässt sich erst wieder bauen, wenn er zerstört ist.")
            .define("vehicleOnce", true);
    public static final ForgeConfigSpec.BooleanValue SKILLS = B
            .comment("Skillsystem: Erfahrung aus Abschüssen und Aufträgen, Stufen und Skillpunkte (Taste J).")
            .define("skills", true);
    public static final ForgeConfigSpec.DoubleValue SKILL_XP = B
            .comment("Faktor auf die Erfahrung (EP). 2 = doppelt so schnell aufsteigen.")
            .defineInRange("skillXpMultiplier", 1.0, 0.1, 5.0);
    public static final ForgeConfigSpec.IntValue SKILL_MAX_LEVEL = B
            .comment("Höchste Stufe.")
            .defineInRange("skillMaxLevel", 30, 5, 100);
    public static final ForgeConfigSpec.IntValue SKILL_POINTS = B
            .comment("Skillpunkte je Stufe.")
            .defineInRange("skillPointsPerLevel", 1, 1, 3);
    public static final ForgeConfigSpec.BooleanValue SKILL_FREE_RESET = B
            .comment("Skillpunkte jederzeit kostenlos neu verteilen.")
            .define("skillFreeReset", true);

    public static final ForgeConfigSpec.EnumValue<Preset> PRESET = B
            .comment("Schwierigkeit: RELAXED (leicht), NORMAL oder HARD (schwer) setzen Söldnerschaden, Überfälle, Basisangriffe,",
                    "Soldatenlimit, Baukosten und Lohn der Aufträge; CUSTOM lässt die Werte, wie sie unten stehen")
            .defineEnum("difficultyPreset", Preset.CUSTOM);

    public static final ForgeConfigSpec SPEC = B.build();

    /** Setzt die Werte der gewählten Schwierigkeit (beim Laden und bei jeder Änderung); speichert nur bei einer Änderung. */
    public static boolean applyPreset() {
        Preset p = PRESET.get();
        if (p == Preset.CUSTOM) return false;
        boolean changed = false;
        for (var e : presetValues(p).entrySet()) changed |= setRaw(e.getKey(), e.getValue());
        if (changed) SPEC.save();
        return changed;
    }

    /** Was eine Schwierigkeit setzt, Wert für Wert (leer für CUSTOM); das Menü zeigt es vor dem Speichern. */
    public static java.util.Map<ForgeConfigSpec.ConfigValue<?>, Object> presetValues(Preset p) {
        java.util.Map<ForgeConfigSpec.ConfigValue<?>, Object> m = new java.util.LinkedHashMap<>();
        if (p == Preset.CUSTOM) return m;
        boolean relaxed = p == Preset.RELAXED, hard = p == Preset.HARD;
        m.put(MERCENARY_DAMAGE, relaxed ? 0.35 : hard ? 0.8 : 0.45);
        m.put(SOLDIER_DAMAGE, relaxed ? 0.85 : hard ? 0.6 : 0.7);
        m.put(RAID_CHANCE, relaxed ? 0.02 : hard ? 0.08 : 0.03);
        m.put(BASE_ATTACK_DAYS, relaxed ? 5 : hard ? 2 : 3);
        m.put(BASE_ATTACK_STRENGTH, relaxed ? de.masbw.fob.FobAttacks.Intensity.LIGHT
                : hard ? de.masbw.fob.FobAttacks.Intensity.HEAVY : de.masbw.fob.FobAttacks.Intensity.NORMAL);
        m.put(SOLDIER_LIMIT, relaxed ? 12 : hard ? 6 : 8);
        m.put(BUILD_COST, relaxed ? 0.75 : hard ? 1.25 : 1.0);
        m.put(MISSION_REWARD, relaxed ? 1.25 : hard ? 0.8 : 1.0);
        return m;
    }

    /** Ob die Schwierigkeit diesen Wert setzt. */
    public static boolean inPreset(ForgeConfigSpec.ConfigValue<?> v) {
        return presetValues(Preset.NORMAL).containsKey(v);
    }

    @SuppressWarnings("unchecked")
    private static boolean setRaw(ForgeConfigSpec.ConfigValue<?> v, Object to) {
        var cv = (ForgeConfigSpec.ConfigValue<Object>) v;
        if (java.util.Objects.equals(cv.get(), to)) return false;
        cv.set(to);
        return true;
    }

    @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = MaSbw.MODID, bus = net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus.MOD)
    public static final class Events {
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void loaded(net.minecraftforge.fml.event.config.ModConfigEvent.Loading e) {
            if (e.getConfig().getSpec() == SPEC) applyPreset();
        }

        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void reloaded(net.minecraftforge.fml.event.config.ModConfigEvent.Reloading e) {
            if (e.getConfig().getSpec() != SPEC) return;
            de.masbw.settings.Settings.afterReload();
            applyPreset();
        }
    }
}
