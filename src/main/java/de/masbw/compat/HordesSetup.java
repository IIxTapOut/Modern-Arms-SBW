package de.masbw.compat;

import de.masbw.MaSbw;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Stellt The Hordes einmal auf Casual: 12 statt 25 Zombies je Welle (eine Horde hat 6 Wellen in 5 Minuten). Nur wenn
 * der Wert noch auf der Werkseinstellung steht, und nur beim ersten Start: Was du danach in config/hordes-common.toml
 * einträgst, bleibt. Erledigt steht in config/masbw-horden.txt (löschen = beim nächsten Start noch einmal prüfen).
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class HordesSetup {
    private HordesSetup() {}

    public static final int WAVE = 12;

    @SubscribeEvent
    public static void starting(ServerAboutToStartEvent e) {
        if (!ModList.get().isLoaded("hordes")) return;
        Path marker = FMLPaths.CONFIGDIR.get().resolve("masbw-horden.txt");
        if (Files.exists(marker)) return;
        String done = "unverändert";
        try {
            for (ModConfig c : ConfigTracker.INSTANCE.configSets().get(ModConfig.Type.COMMON)) {
                if (!c.getModId().equals("hordes") || !(c.getSpec() instanceof ForgeConfigSpec spec)) continue;
                Object v = spec.getValues().get(List.of("Horde Event", "spawnAmount"));
                // The Hordes legt den Wert als ConfigValue<Integer> an, nicht als IntValue
                if (v instanceof ForgeConfigSpec.ConfigValue<?> cv && Integer.valueOf(25).equals(cv.get())) {
                    @SuppressWarnings("unchecked") var amount = (ForgeConfigSpec.ConfigValue<Integer>) cv;
                    amount.set(WAVE);
                    spec.save();
                    done = "spawnAmount 25 -> " + WAVE;
                }
            }
            Files.writeString(marker, "# Modern Arms SBW: The Hordes beim ersten Start angepasst (Datei löschen = noch einmal prüfen)\n" + done + "\n");
            MaSbw.LOG.info("The Hordes: {}", done);
        } catch (Exception ex) {
            MaSbw.LOG.warn("The Hordes nicht angepasst: {}", ex.toString());
        }
    }
}
