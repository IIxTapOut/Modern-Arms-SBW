package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.fob.FobDefense;
import de.masbw.fob.FobManager;
import de.masbw.fob.FobPlan;
import de.masbw.fob.SbwVehicles;
import de.masbw.fob.VehicleWorkshop;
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
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import java.util.List;

/**
 * Fotos der voll ausgebauten Basis in einer echten Welt: ./gradlew runClient -Pbasisbilder -Pspeicher=3G (unter
 * xvfb-run). Legt eine flache Kreativwelt an, gründet dort die Basis, baut jede Ausbaustufe (mit Einebnen), stellt die
 * Verteidigung auf und ein paar Flugzeuge hin, fotografiert die Blickpunkte unten (run/screenshots/basis-*.png) und
 * beendet das Spiel.
 */
@EventBusSubscriber(modid = MaSbw.MODID, value = Dist.CLIENT)
public final class BasisBilder {
    private BasisBilder() {}

    /** Blickpunkt: Name, Kamera (Planfeld x, Höhe über der Basis, z), Ziel (Planfeld x, Höhe, z). */
    private record View(String name, double cx, double cy, double cz, double tx, double ty, double tz) {}

    private static final List<View> VIEWS = List.of(
            new View("vorfeld", 95, 22, -48, 95, 0, -4),
            new View("torbunker", 66, 6, -24, 81, 2, -8),
            new View("mg-nest", 26, 5, -18, 38, 0, -7),
            new View("flugabwehr", 122, 16, -22, 122, 0, 11),
            new View("flanke-west", -24, 8, 36, -8, 0, 25),
            new View("ueberblick", 95, 120, -70, 120, 0, 70),
            new View("flugfeld", 120, 45, 220, 120, 0, 110),
            new View("mg-nest-nah", 41, 3, -15, 38, 1, -7),
            new View("gefechtsstand-tuer", 97, 3, 53, 105, 1.5, 50),
            new View("kaserne-tuer", 120, 3, 36, 123, 1.5, 28),
            new View("tower-tuer", 99, 3, 94, 91, 1.5, 91));

    /** Die kleine Basis (-Pbasislayout=klein). */
    private static final List<View> KLEIN_VIEWS = List.of(
            new View("k-ueberblick", 88, 110, -60, 88, 0, 80),
            new View("k-vorfeld", 88, 14, 12, 88, 2, 40),
            new View("k-gang", 88, 8, 30, 88, 2, 110),
            new View("k-hangar", 92, 6, 56, 60, 2, 54),
            new View("k-hallen", 92, 6, 76, 64, 2, 98),
            new View("k-gefechtsstand", 86, 10, 70, 118, 2, 95),
            new View("k-versorgung", 76, 14, 112, 44, 0, 140),
            new View("k-eckbunker", 8, 8, 18, 24, 1, 34),
            new View("k-hinten", 88, 40, 190, 88, 0, 120),
            new View("k-kueche", 66, 22, 60, 40, 0, 100),
            new View("k-werkstatt2", 112, 14, 140, 139, 2, 115),
            new View("k-abwurf", 88, 4, 0, 88, 10, 14),
            new View("k-taxi", 60, 6, 0, 88, 1, 12),
            new View("k-schirm", 88, 30, 0, 88, 60, 2));

    private static boolean klein() {
        return "klein".equals(System.getProperty("masbw.basislayout"));
    }

    /** Die Blickpunkte dieses Laufs: alle, oder nur die bei -Pbasisbilder=name,name genannten. */
    private static List<View> views() {
        if (klein()) return KLEIN_VIEWS;
        String want = System.getProperty("masbw.basisbilder", "ja");
        if (want.isBlank() || want.equals("ja") || want.equals("true")) return VIEWS;
        var names = java.util.Set.of(want.split(","));
        return VIEWS.stream().filter(v -> names.contains(v.name())).toList();
    }

    private static boolean created;
    private static int step = -1, wait;
    private static BlockPos origin;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (System.getProperty("masbw.basisbilder") == null || e.phase != TickEvent.Phase.END) return;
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
            mc.options.renderDistance().set(14);
            mc.options.simulationDistance().set(16);
            LevelSettings settings = new LevelSettings("basisbilder", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                    new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("basisbilder-" + System.currentTimeMillis(), settings, new WorldOptions(7L, false, false),
                    ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        var server = mc.getSingleplayerServer();
        if (step < 0) {
            mc.options.hideGui = true;
            step = 0;
            wait = 40;
            server.execute(() -> {
                var sl = server.overworld();
                sl.setDayTime(5000);
                sl.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                sl.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                int y = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0) - 1;
                origin = new BlockPos(0, y, 0);
                if (klein()) FobManager.setLayout(sl, FobPlan.KLEIN);
                FobManager.pretendBase(sl, origin, y);
                long t0 = System.currentTimeMillis();
                FobManager.buildNowComplete(sl, "found");
                for (FobPlan.Building b : FobPlan.get(server).buildings) {
                    if (b.id().equals("airfield_2")) continue;     // Stufe 1 zeigt Ost- und B-52-Fläche ohne die Spiegelung
                    FobManager.buildNowComplete(sl, b.id());
                }
                MaSbw.LOG.info("Basisbilder: Basis gebaut in {} ms, Stufen {}", System.currentTimeMillis() - t0, FobManager.stages(sl));
                var air = VehicleWorkshop.facility(sl, "air");
                String[] planes = klein() ? new String[]{"ashvehicle:f_16", "ashvehicle:su-57"}
                        : new String[]{"ashvehicle:f_16", "ashvehicle:su-57", "ashvehicle:c130", "ashvehicle:b-2", "ashvehicle:f-22"};
                for (String id : planes) {
                    var type = SbwVehicles.type(id);
                    if (type != null) VehicleWorkshop.rollOut(sl, air, type);
                }
            });
            return;
        }
        if (wait-- > 0) return;
        if (step == 0) {
            // jetzt erst, wenn das Land um die Basis geladen ist: Schützen und Geschütze
            server.execute(() -> MaSbw.LOG.info("Basisbilder: aufgestellt {}", FobDefense.place(server.overworld(), true)));
            step = 1;
            wait = 60;
            return;
        }
        int n = (step - 1) / 2;
        if (n >= views().size()) {
            MaSbw.LOG.info("Basisbilder fertig: {}", views().size());
            mc.stop();
            return;
        }
        View v = views().get(n);
        if ((step - 1) % 2 == 0) {
            var sl = server.overworld();
            BlockPos c = FobManager.world(sl, (int) v.cx(), 0, (int) v.cz()), t = FobManager.world(sl, (int) v.tx(), 0, (int) v.tz());
            Vec3 cam = new Vec3(c.getX() + 0.5, origin.getY() + 1 + v.cy(), c.getZ() + 0.5);
            Vec3 tgt = new Vec3(t.getX() + 0.5, origin.getY() + 1 + v.ty(), t.getZ() + 0.5);
            Vec3 d = tgt.subtract(cam);
            float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
            String cmd = String.format(java.util.Locale.ROOT, "tp @p %.2f %.2f %.2f %.1f %.1f", cam.x, cam.y - 1.62, cam.z, yaw, pitch);
            if (v.name().equals("k-schirm")) de.masbw.client.ParachuteClient.state(mc.player.getId(), true);
            else de.masbw.client.ParachuteClient.state(mc.player.getId(), false);
            server.execute(() -> {
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), cmd);
                if (v.name().equals("k-abwurf")) {
                    var drop = de.masbw.registry.ModEntities.SUPPLY_DROP.get().create(sl);
                    drop.getPersistentData().putBoolean("masbw_hover", true);
                    drop.moveTo(tgt.x, tgt.y - 2, tgt.z);
                    sl.addFreshEntity(drop);
                }
                if (v.name().equals("k-taxi"))
                    for (var sp : server.getPlayerList().getPlayers()) {
                        sp.teleportTo(tgt.x, tgt.y, tgt.z);
                        MaSbw.LOG.info("Basisbilder: Taxi {}", de.masbw.fob.HeliTaxi.call(sp));
                        sp.teleportTo(cam.x, cam.y - 1.62, cam.z);
                    }
                for (var sp : server.getPlayerList().getPlayers()) {
                    sp.getAbilities().flying = true;               // schweben, nicht fallen
                    sp.onUpdateAbilities();
                }
            });
            wait = 320;                                     // die Software-Grafik braucht, bis das Land gezeichnet ist
        } else {
            Screenshot.grab(mc.gameDirectory, "basis-" + v.name() + ".png", mc.getMainRenderTarget(), m -> MaSbw.LOG.info("Bild: {}", m.getString()));
            wait = 4;
        }
        step++;
    }
}
