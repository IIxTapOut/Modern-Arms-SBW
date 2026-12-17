package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.fob.FobManager;
import de.masbw.fob.HeliTaxi;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Hubschrauber-Taxi: kommt, landet beim Spieler, fliegt ihn zum Landeplatz der Basis, fliegt ohne ihn weg. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class TaxiGameTests {

    @GameTest(template = "range", timeoutTicks = 1600, batch = "taxi")
    public static void taxiFliesPlayerHome(GameTestHelper h) {
        var sl = h.getLevel();
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0)).offset(-12000, 0, -12000);
        Object[] old = FobManager.pretendBase(sl, home, home.getY());
        boolean had = FobManager.stages(sl).contains("helipads_1");
        FobManager.pretendStage(sl, "helipads_1", true);
        Vec3 pad = HeliTaxi.basePad(sl);
        Vec3 start = pad.add(170, 0, 60);
        java.util.List<net.minecraft.world.level.ChunkPos> forced = new java.util.ArrayList<>();
        for (int i = 0; i <= 10; i++) forced.addAll(SiloGameTests.forceChunks(h, pad.add(start.subtract(pad).scale(i / 10.0)), 3));
        forced.addAll(SiloGameTests.forceChunks(h, start, 9));
        int gy = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) start.x, (int) start.z);
        var p = TruppGameTests.player(h, new Vec3(start.x, gy, start.z));
        Runnable cleanup = () -> {
            HeliTaxi.testClear();
            TruppGameTests.gone(p);
            FobManager.pretendStage(sl, "helipads_1", had);
            FobManager.restoreBase(sl, old);
            SiloGameTests.unforce(h, forced);
        };
        h.startSequence().thenIdle(5).thenExecute(() -> {
            String r = HeliTaxi.call(p);
            if (!"called".equals(r)) cleanup.run();
            h.assertTrue("called".equals(r), "gerufen: " + r);
        }).thenWaitUntil(() -> h.assertTrue(HeliTaxi.testPhase(p) == HeliTaxi.Phase.WAITING, "noch nicht gelandet: " + HeliTaxi.testPhase(p)
                + " " + (HeliTaxi.testHeli(p) == null ? "" : HeliTaxi.testHeli(p).position())))
                .thenExecute(() -> {
                    var heli = HeliTaxi.testHeli(p);
                    h.assertTrue(heli.distanceTo(p) < 16, "landet bei mir: " + heli.distanceTo(p));
                    p.startRiding(heli, true);
                    h.assertTrue(p.getVehicle() == heli, "eingestiegen");
                })
                .thenWaitUntil(() -> h.assertTrue(HeliTaxi.testPhase(p) == HeliTaxi.Phase.LANDED, "noch unterwegs: "
                        + HeliTaxi.testPhase(p) + " " + (HeliTaxi.testHeli(p) == null ? "weg" : HeliTaxi.testHeli(p).position())))
                .thenExecute(() -> {
                    var heli = HeliTaxi.testHeli(p);
                    h.assertTrue(heli.position().distanceTo(pad) < 3, "auf dem Landeplatz: " + heli.position() + " statt " + pad);
                    p.stopRiding();
                })
                .thenWaitUntil(() -> h.assertTrue(HeliTaxi.testPhase(p) == null, "fliegt nicht weg: " + HeliTaxi.testPhase(p)))
                .thenExecute(cleanup).thenSucceed();
    }
}
