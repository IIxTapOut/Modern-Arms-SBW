package de.masbw.compat;

import de.masbw.Config;
import de.masbw.MaSbw;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Einmalig ab 0.10: Soldaten machen 70 % des Spielerschadens statt 100 % (der Spieler soll der Stärkste sein, Soldaten
 * gewinnen trotzdem locker gegen Söldner mit 45 %). Steht der Wert noch auf dem alten Standard 1,0, wird er auf 0,7
 * gesetzt; wer ihn selbst geändert hat, behält seinen Wert. Merkt sich das in config/masbw-schaden.txt.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class DamageMigration {
    private DamageMigration() {}

    @SubscribeEvent
    public static void start(ServerAboutToStartEvent e) {
        Path marker = FMLPaths.CONFIGDIR.get().resolve("masbw-schaden.txt");
        if (Files.exists(marker)) return;
        String done = "unverändert (" + Config.SOLDIER_DAMAGE.get() + ")";
        if (Math.abs(Config.SOLDIER_DAMAGE.get() - 1.0) < 1e-6) {
            Config.SOLDIER_DAMAGE.set(0.7);
            Config.SPEC.save();
            done = "soldierDamage 1.0 -> 0.7";
        }
        try {
            Files.writeString(marker, "# Modern Arms SBW: Soldatenschaden einmal angepasst (Datei löschen = noch einmal prüfen)\n" + done + "\n");
        } catch (Exception ex) {
            MaSbw.LOG.warn("Konnte {} nicht schreiben", marker, ex);
        }
        MaSbw.LOG.info("Soldatenschaden: {}", done);
    }
}
