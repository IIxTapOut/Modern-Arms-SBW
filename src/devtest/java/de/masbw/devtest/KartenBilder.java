package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import de.masbw.world.Sperrzonen;
import de.masbw.world.Viertel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/**
 * Fotos der Militärkarte mit Stadtvierteln (rot, gelb, grün, blau mit Trupp im Einsatz) in einer flachen Welt:
 * ./gradlew runClient -Pkartenbilder (run/screenshots/karte-*.png). Die Maus steht über dem Viertel im Einsatz, damit
 * dessen Tooltip mit aufs Bild kommt.
 */
@EventBusSubscriber(modid = MaSbw.MODID, value = Dist.CLIENT)
public final class KartenBilder {
    private KartenBilder() {}

    private static boolean created;
    private static int step = -1, wait;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (System.getProperty("masbw.kartenbilder") == null || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (!created) {
            if (mc.screen instanceof AccessibilityOnboardingScreen) {
                mc.options.onboardAccessibility = false;
                mc.options.save();
                mc.setScreen(new TitleScreen());
                return;
            }
            if (!(mc.screen instanceof TitleScreen)) return;
            created = true;
            mc.getLanguageManager().setSelected("de_de");
            mc.options.languageCode = "de_de";
            mc.reloadResourcePacks();
            LevelSettings settings = new LevelSettings("kartenbilder", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                    new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("kartenbilder-" + System.currentTimeMillis(), settings, new WorldOptions(7L, false, false),
                    ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        var server = mc.getSingleplayerServer();
        if (step < 0) {
            step = 0;
            wait = 80;
            server.execute(() -> {
                var sl = server.overworld();
                var sp = server.getPlayerList().getPlayers().get(0);
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(de.masbw.registry.ModItems.MILITARY_MAP.get()));
                int px = sp.getBlockX(), pz = sp.getBlockZ();
                Sperrzonen.get(sl).zones.add(Sperrzonen.Zone.of(px - 200, pz - 200, px + 200, pz + 200));
                int cx = Viertel.cellX(px), cz = Viertel.cellZ(pz), s = Viertel.SIZE;
                Viertel.clear(sl, cx, cz);
                Viertel.clear(sl, cx + 1, cz);
                for (int i = 0; i < 7; i++) Viertel.kill(sl, new BlockPos((cx - 1) * s + 10, 0, cz * s + 10));
                for (int i = 0; i < 3; i++) {
                    var so = SoldierEntity.recruit(sp, SoldierRole.values()[i], sp.position().add(2 + i, 0, 2));
                    so.setInTrupp(true);
                }
                MaSbw.LOG.info("Kartenbilder: Einsatz {}", de.masbw.soldier.Einsatz.start(sp, (cx - 2) * s + 5, cz * s + 5));
            });
            return;
        }
        if (wait-- > 0) return;
        switch (step) {
            case 0 -> {
                mc.setScreen(new de.masbw.client.map.MilitaryMapScreen());
                wait = 60;
            }
            case 1 -> {
                // die Maus über das Viertel im Einsatz (zwei Viertel westlich)
                if (mc.screen instanceof de.masbw.client.map.MilitaryMapScreen ms) {
                    var m = de.masbw.client.map.MapClient.markers().stream().filter(x -> x.kind() == de.masbw.map.MapMarker.Kind.DISTRICT
                            && Math.round(x.yaw()) == 3).findFirst().orElse(null);
                    if (m != null) {
                        double gx = ms.screenX(m.x() + 32), gy = ms.screenY(m.z() + 32);
                        double f = mc.getWindow().getGuiScale();
                        // die Mausposition des Spiels direkt setzen (unter xvfb kommt kein echtes Mausereignis)
                        try {
                            var xf = net.minecraft.client.MouseHandler.class.getDeclaredField("xpos");
                            var yf = net.minecraft.client.MouseHandler.class.getDeclaredField("ypos");
                            xf.setAccessible(true);
                            yf.setAccessible(true);
                            xf.setDouble(mc.mouseHandler, gx * f);
                            yf.setDouble(mc.mouseHandler, gy * f);
                        } catch (ReflectiveOperationException ex) {
                            MaSbw.LOG.warn("Kartenbilder: Maus nicht gesetzt: {}", ex.toString());
                        }
                    }
                }
                wait = 20;
            }
            case 2 -> {
                Screenshot.grab(mc.gameDirectory, "karte-viertel.png", mc.getMainRenderTarget(), m -> MaSbw.LOG.info("Bild: {}", m.getString()));
                wait = 10;
            }
            default -> {
                MaSbw.LOG.info("Kartenbilder fertig");
                mc.stop();
            }
        }
        step++;
    }
}
