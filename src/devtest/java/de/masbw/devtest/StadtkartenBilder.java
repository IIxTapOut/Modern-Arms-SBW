package de.masbw.devtest;

import de.masbw.MaSbw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/**
 * Fotos der Stadtkarte in einer echten Stadt: ./gradlew runClient -Pstadtkarte=&lt;Weltordner in run/saves&gt; (etwa eine
 * Kopie von Mosslorn; nur auf dem eigenen Rechner, nie ins Repo). Lädt die Welt, vermisst die Stadt sofort, öffnet die
 * Militärkarte über der ganzen Stadt und näher an einem Viertel (run/screenshots/stadtkarte-*.png) und beendet das Spiel.
 */
@EventBusSubscriber(modid = MaSbw.MODID, value = Dist.CLIENT)
public final class StadtkartenBilder {
    private StadtkartenBilder() {}

    private static boolean loading;
    private static int step = -1, wait;
    private static volatile double cityX, cityZ;
    private static volatile boolean surveyed;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        String world = System.getProperty("masbw.stadtkarte");
        if (world == null || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (!loading) {
            if (mc.screen instanceof AccessibilityOnboardingScreen) {
                mc.options.onboardAccessibility = false;
                mc.options.save();
                mc.setScreen(new TitleScreen());
                return;
            }
            if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
            loading = true;
            mc.getLanguageManager().setSelected("de_de");
            mc.options.languageCode = "de_de";
            mc.createWorldOpenFlows().loadLevel(mc.screen, world);
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        var server = mc.getSingleplayerServer();
        if (step < 0) {
            step = 0;
            wait = 100;
            server.execute(() -> {
                var sl = server.overworld();
                sl.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, server);
                for (var sp : server.getPlayerList().getPlayers())
                    sp.getInventory().add(new net.minecraft.world.item.ItemStack(de.masbw.registry.ModItems.MILITARY_MAP.get()));
                var zones = de.masbw.world.Sperrzonen.get(sl).zones;
                int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
                for (var z : zones) {
                    minX = Math.min(minX, z.x1());
                    maxX = Math.max(maxX, z.x2());
                    minZ = Math.min(minZ, z.z1());
                    maxZ = Math.max(maxZ, z.z2());
                }
                cityX = (minX + maxX) / 2.0;
                cityZ = (minZ + maxZ) / 2.0;
                long t0 = System.currentTimeMillis();
                int n = de.masbw.map.CityMap.surveyAllNow(sl);
                MaSbw.LOG.info("Stadtkarte: {} Zonen, {} Chunks vermessen in {} ms", zones.size(), n, System.currentTimeMillis() - t0);
                // ein paar Viertel einfärben: gesäubert, angefangen
                int s = de.masbw.world.Viertel.SIZE;
                int cx = de.masbw.world.Viertel.cellX((int) cityX), cz = de.masbw.world.Viertel.cellZ((int) cityZ);
                de.masbw.world.Viertel.clear(sl, cx, cz);
                de.masbw.world.Viertel.clear(sl, cx + 1, cz);
                for (int i = 0; i < 7; i++) de.masbw.world.Viertel.kill(sl, new net.minecraft.core.BlockPos((cx - 1) * s + 10, 0, cz * s + 10));
                surveyed = true;
            });
            return;
        }
        if (!surveyed) return;
        if (wait-- > 0) return;
        switch (step) {
            case 0 -> {
                mc.setScreen(new de.masbw.client.map.MilitaryMapScreen(Component.translatable("screen.masbw.military_map"), cityX, cityZ, 0) {});
                wait = 100;
            }
            case 1 -> {
                Screenshot.grab(mc.gameDirectory, "stadtkarte-ganz.png", mc.getMainRenderTarget(), m -> MaSbw.LOG.info("Bild: {}", m.getString()));
                wait = 10;
            }
            case 2 -> {
                mc.setScreen(new de.masbw.client.map.MilitaryMapScreen(Component.translatable("screen.masbw.military_map"), cityX, cityZ, 2) {});
                wait = 60;
            }
            case 3 -> {
                Screenshot.grab(mc.gameDirectory, "stadtkarte-nah.png", mc.getMainRenderTarget(), m -> MaSbw.LOG.info("Bild: {}", m.getString()));
                wait = 10;
            }
            default -> {
                MaSbw.LOG.info("Stadtkartenbilder fertig");
                mc.stop();
            }
        }
        step++;
    }
}
