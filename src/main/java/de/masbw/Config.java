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

    public static final ModConfigSpec SPEC = B.build();
}
