package de.masbw.devtest;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import de.masbw.fob.FobManager;
import de.masbw.fob.SbwVehicles;
import de.masbw.map.MapIntel;
import de.masbw.map.MapMarker;
import de.masbw.map.MapPayloads;
import de.masbw.map.Recon;
import de.masbw.registry.ModItems;
import de.masbw.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Die Militärkarte: was sie zeigt, das Kartenziel, die Basis und die Aufklärung um sie herum. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class MapGameTests {
    private static long count(List<MapMarker> ms, MapMarker.Kind k) {
        return ms.stream().filter(m -> m.kind() == k).count();
    }

    /** Ein Spieler ohne Verbindung: der Probe-Spieler von Minecraft löst beim Beitritt SBW-Pakete aus, die ins Leere gehen. */
    private static ServerPlayer player(GameTestHelper h) {
        return net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "kartentest"));
    }

    private static MercenaryEntity merc(GameTestHelper h, int x, int z) {
        ServerLevel sl = h.getLevel();
        MercenaryEntity m = ModRegistry.MERCENARY.get().create(sl);
        Vec3 a = CombatGameTests.at(h, x, z);
        m.moveTo(a.x, a.y, a.z);
        m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(a)), MobSpawnType.STRUCTURE, null);
        m.setNoAi(true);
        sl.addFreshEntity(m);
        return m;
    }

    /**
     * Eigener Soldat, markierter Söldner (der unmarkierte nicht), ein SBW-Fahrzeug mit Söldnerbesatzung in der Nähe,
     * das Kartenziel mit Bodenhöhe; ohne Karte lässt sich kein Ziel setzen.
     */
    @GameTest(template = "range", timeoutTicks = 60, batch = "map")
    public static void mapShowsTroopsEnemiesAndTheTarget(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        ServerPlayer p = player(h);
        Vec3 pa = CombatGameTests.at(h, 4, 1);
        p.moveTo(pa.x, pa.y, pa.z, 0f, 0f);
        p.getInventory().setItem(5, new ItemStack(ModItems.MILITARY_MAP.get()));
        h.assertTrue(MapPayloads.carriesMap(p), "die Karte ist dabei");

        SoldierEntity s = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, CombatGameTests.at(h, 2, 3), p.getUUID());
        s.setNoAi(true);
        MercenaryEntity hidden = merc(h, 2, 10);
        MercenaryEntity marked = merc(h, 6, 10);
        marked.addEffect(new MobEffectInstance(MobEffects.GLOWING, 600, 0, false, false, false));

        // ein Pickup mit Söldner am Steuer, außerhalb der Bahn, aber in Sichtweite
        VehicleEntity truck = (VehicleEntity) SbwVehicles.type("sodayo_pick_up_hmg").create(sl);
        Vec3 ta = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 30)));
        truck.moveTo(ta.x, ta.y + 1, ta.z);
        sl.addFreshEntity(truck);
        MercenaryEntity driver = merc(h, 4, 12);
        driver.startRiding(truck, true);

        h.runAtTickTime(5, () -> {
            List<MapMarker> ms = MapIntel.markersFor(p);
            h.assertTrue(count(ms, MapMarker.Kind.SOLDIER) == 1, "eigener Soldat auf der Karte: " + ms);
            h.assertTrue(ms.stream().anyMatch(m -> m.kind() == MapMarker.Kind.ENEMY && m.x() == marked.getBlockX() && m.z() == marked.getBlockZ())
                    && ms.stream().noneMatch(m -> m.kind() == MapMarker.Kind.ENEMY && m.x() == hidden.getBlockX() && m.z() == hidden.getBlockZ()),
                    "nur der markierte Söldner: " + ms);
            h.assertTrue(count(ms, MapMarker.Kind.ENEMY_VEHICLE) == 1, "das feindliche Fahrzeug: " + ms);
            h.assertTrue(count(ms, MapMarker.Kind.TARGET) == 0, "noch kein Ziel");

            BlockPos t = h.absolutePos(new BlockPos(7, 0, 7));
            MapPayloads.Request.handle(p, new MapPayloads.Request(1, t.getX(), t.getZ()));
            BlockPos got = MapIntel.target(p);
            h.assertTrue(got != null && got.getX() == t.getX() && got.getZ() == t.getZ() && got.getY() >= h.absolutePos(BlockPos.ZERO).getY(),
                    "Ziel mit Bodenhöhe gesetzt: " + got);
            h.assertTrue(count(MapIntel.markersFor(p), MapMarker.Kind.TARGET) == 1, "das Ziel steht auf der Karte");
            MapPayloads.Request.handle(p, new MapPayloads.Request(2, 0, 0));
            h.assertTrue(MapIntel.target(p) == null, "Ziel gelöscht");

            p.getInventory().setItem(5, ItemStack.EMPTY);
            MapPayloads.Request.handle(p, new MapPayloads.Request(1, t.getX(), t.getZ()));
            h.assertTrue(MapIntel.target(p) == null, "ohne Karte kein Ziel");
            for (var e : List.of(s, hidden, marked, driver, truck)) e.discard();
            h.succeed();
        });
    }

    /** Die Basis steht auf der Karte, egal wie weit; die Aufklärung erkundet 500 Blöcke um sie, von der Mitte aus. */
    @GameTest(template = "range", timeoutTicks = 100, batch = "map_recon")
    public static void baseOnTheMapAndRecon(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        Recon.reset(sl);
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0));
        Object[] old = FobManager.pretendBase(sl, home, home.getY());
        try {
            ServerPlayer p = player(h);
            p.moveTo(home.getX() + 3000, home.getY(), home.getZ());
            List<MapMarker> ms = MapIntel.markersFor(p);
            h.assertTrue(count(ms, MapMarker.Kind.HQ) == 1, "die Basis auch aus 3000 Blöcken: " + ms);

            List<Recon.Area> areas = Recon.areas(sl);
            h.assertTrue(areas.size() == 1 && areas.get(0).radius() == Recon.BASE_RADIUS, "die Basis erkundet 500 Blöcke: " + areas);
            Recon.Area a = areas.get(0);
            long t0 = System.nanoTime();
            Recon.work(sl, Recon.get(sl), t0 + 1_500_000_000L);
            MaSbw.LOG.info("Aufklärung: {} % der 500 Blöcke in 1,5 s", Math.round(Recon.progress(sl, a) * 100));
            h.assertTrue(Recon.progress(sl, a) > 0f, "die Aufklärung kommt voran");
            h.assertTrue(Recon.height(sl, a.x(), a.z()) != Short.MIN_VALUE, "die Mitte ist erkundet");
            h.assertTrue(Recon.height(sl, a.x() + 600, a.z()) == Short.MIN_VALUE, "außerhalb des Kreises nicht");
        } finally {
            Recon.reset(sl);
            FobManager.restoreBase(sl, old);
        }
        h.succeed();
    }
}
