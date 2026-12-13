package de.masbw.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.masbw.MaSbw;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Löst einmal, beim ersten Start, Tastenkonflikte zwischen den Mods des Pakets, die im Spiel stören: Oculus lädt mit R
 * die Shader neu (R lädt bei TaCZ und SBW die Waffe nach), schaltet mit K die Shader aus (K ist bei SBW die
 * Wärmebildkamera) und öffnet mit O die Shaderauswahl (O ist bei TaCZ Interagieren und bei SBW die Einstellungen);
 * Curios öffnet mit G sein Inventar (G wechselt bei TaCZ den Feuermodus). Diese Tasten werden frei gemacht, wenn sie noch
 * auf der Werksbelegung stehen und die andere Mod da ist. Die Shaderauswahl bleibt unter Grafik, Curios über den Knopf
 * im Inventar. Danach nie wieder: was du später belegst, bleibt. Was geändert wurde, steht in config/masbw-tasten.txt.
 */
@EventBusSubscriber(modid = MaSbw.MODID, value = Dist.CLIENT)
public final class KeyClashes {
    private KeyClashes() {}

    /** Taste, die frei wird -> Taste der anderen Mod, mit der sie sich stört. */
    static final Map<String, String> FREE = Map.of(
            "iris.keybind.reload", "key.tacz.reload.desc",
            "iris.keybind.toggleShaders", "key.superbwarfare.active_thermal_imaging",
            "iris.keybind.shaderPackSelection", "key.tacz.interact.desc",
            "key.curios.open.desc", "key.tacz.fire_select.desc");

    private static boolean done;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (done || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null || mc.getOverlay() != null) return;
        done = true;
        Path marker = FMLPaths.CONFIGDIR.get().resolve("masbw-tasten.txt");
        if (Files.exists(marker)) return;
        List<String> changed = new ArrayList<>();
        for (KeyMapping k : mc.options.keyMappings) {
            String other = FREE.get(k.getName());
            if (other == null || k.isUnbound() || !k.getKey().equals(k.getDefaultKey())) continue;
            KeyMapping o = find(mc, other);
            // nur wenn die andere Taste da ist und wirklich auf derselben Taste liegt
            if (o == null || !o.getKey().equals(k.getKey())) continue;
            changed.add(k.getName() + " (" + k.getKey().getName() + ", wie " + other + ") -> frei");
            k.setKey(InputConstants.UNKNOWN);
        }
        if (!changed.isEmpty()) {
            KeyMapping.resetMapping();
            mc.options.save();
        }
        try {
            Files.writeString(marker, "# Modern Arms SBW: beim ersten Start frei gemachte Tasten (Datei löschen = beim nächsten Start noch einmal prüfen)\n"
                    + String.join("\n", changed) + "\n");
        } catch (Exception ex) {
            MaSbw.LOG.warn("Tastenliste nicht geschrieben: {}", ex.toString());
        }
        if (!changed.isEmpty()) MaSbw.LOG.info("Tastenkonflikte gelöst: {}", changed);
    }

    private static KeyMapping find(Minecraft mc, String name) {
        for (KeyMapping k : mc.options.keyMappings) if (k.getName().equals(name)) return k;
        return null;
    }
}
