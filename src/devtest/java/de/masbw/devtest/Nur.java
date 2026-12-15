package de.masbw.devtest;

import de.masbw.MaSbw;
import net.minecraft.gametest.framework.GameTestBatch;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Nur einzelne Testgruppen laufen lassen: {@code ./gradlew runGameTestServer -Pnur=supply_nest,trupp_doors} (Anfänge
 * der Batch-Namen). Spart beim Suchen eines Fehlers die vier Minuten des ganzen Laufs. Ohne -Pnur laufen alle.
 */
@Mod.EventBusSubscriber(modid = MaSbw.MODID)
public final class Nur {
    private Nur() {
    }

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public static void filter(ServerAboutToStartEvent e) {
        String only = System.getProperty("masbw.nur");
        if (only == null || only.isBlank() || !(e.getServer() instanceof GameTestServer gs)) return;
        String[] want = only.split(",");
        try {
            var f = GameTestServer.class.getDeclaredField("testBatches");
            f.setAccessible(true);
            List<GameTestBatch> batches = (List<GameTestBatch>) f.get(gs);
            batches.removeIf(b -> {
                for (String w : want) if (b.getName().startsWith(w.trim())) return false;
                return true;
            });
            org.slf4j.LoggerFactory.getLogger("masbw").info("Nur diese Testgruppen: {}", batches.stream().map(GameTestBatch::getName).toList());
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Testgruppen nicht filterbar", ex);
        }
    }
}
