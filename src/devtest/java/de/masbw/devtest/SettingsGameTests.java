package de.masbw.devtest;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.settings.Settings;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Das Einstellungsmenü: jede Einstellung steht auf einer Seite, die Schwierigkeit setzt ihre Werte. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class SettingsGameTests {
    @GameTest(template = "range", timeoutTicks = 400, batch = "settings")
    public static void presetsSetTheirValues(GameTestHelper h) {
        // Forge liest die Datei nach jedem Speichern im Hintergrund neu ein: zwischen den Schritten etwas warten
        var before = Settings.snapshot();
        h.assertTrue(Settings.ENTRIES.size() >= 25, "alle Einstellungen im Menü: " + Settings.ENTRIES.size());
        h.startSequence()
                .thenExecute(() -> {
                    var t = Settings.snapshot();
                    t.putString(Settings.PRESET, Config.Preset.RELAXED.name());
                    Settings.apply(t);
                })
                .thenExecuteAfter(40, () -> h.assertTrue(Config.SOLDIER_LIMIT.get() == 12 && Config.BASE_ATTACK_DAYS.get() == 5
                        && Config.BASE_ATTACK_STRENGTH.get() == de.masbw.fob.FobAttacks.Intensity.LIGHT, "Entspannt gesetzt"))
                .thenExecute(() -> {
                    var t = Settings.snapshot();
                    t.putString(Settings.PRESET, Config.Preset.HARD.name());
                    Settings.apply(t);
                })
                .thenExecuteAfter(40, () -> h.assertTrue(Config.SOLDIER_LIMIT.get() == 6 && Config.MERCENARY_DAMAGE.get() > 0.7, "Schwer gesetzt"))
                .thenExecute(() -> {
                    var c = Settings.snapshot();
                    c.putString(Settings.PRESET, Config.Preset.CUSTOM.name());
                    c.putInt("soldierLimit", 20);
                    int n = Settings.apply(c);
                    MaSbw.LOG.info("Test Einstellungen: {} geändert, gleich danach {} {}", n, Config.SOLDIER_LIMIT.get(), Config.PRESET.get());
                })
                .thenExecuteAfter(40, () -> h.assertTrue(Config.SOLDIER_LIMIT.get() == 20, "eigener Wert bleibt: " + Config.SOLDIER_LIMIT.get()
                        + " " + Config.PRESET.get()))
                .thenExecute(() -> Settings.apply(before))
                .thenExecuteAfter(40, h::succeed);
    }
}
