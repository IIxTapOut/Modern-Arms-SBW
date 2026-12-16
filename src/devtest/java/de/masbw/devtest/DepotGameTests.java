package de.masbw.devtest;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.MaSbw;
import de.masbw.fob.SbwKits;
import de.masbw.fob.SbwVehicles;
import de.masbw.fob.VehicleDepot;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Das Fahrzeugdepot: Einlagern nimmt das Fahrzeug aus der Welt, Ausrollen bringt es genau so zurück (Hülle, Strom,
 * Bausätze); jeder Typ nur einmal, bis er zerstört ist.
 */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class DepotGameTests {

    @GameTest(template = "range", timeoutTicks = 600, batch = "depot")
    public static void storeKeepsStateAndOncePerType(GameTestHelper h) {
        var sl = h.getLevel();
        VehicleDepot.testClear(sl);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 6)));
        EntityType<?> t = SbwVehicles.type("superbwarfare:bradley");
        VehicleEntity v = (VehicleEntity) t.create(sl);
        v.moveTo(at.x, at.y, at.z);
        sl.addFreshEntity(v);
        VehicleDepot.built(sl, t, v);
        h.runAtTickTime(2, () -> {
            h.assertTrue(VehicleDepot.state(sl, t) == VehicleDepot.State.OUT, "gebaut: steht draußen");
            h.assertFalse(VehicleDepot.mayBuild(sl, t), "ein zweiter Bradley darf nicht gebaut werden");
            SbwKits.fit(v, SbwKits.Kit.APPLIQUE);
            SbwKits.fit(v, SbwKits.Kit.ERA);
            var husk = EntityType.HUSK.create(sl);
            v.hurt(sl.damageSources().explosion(husk, husk), 60f);
            float health = v.getHealth(), max = v.getMaxHealth();
            int energy = Math.max(0, v.getMaxEnergy() / 3);
            v.setEnergy(energy);
            h.assertTrue(health < max, "beschädigt: " + health + " / " + max);
            VehicleDepot.store(sl, v);
            h.assertTrue(v.isRemoved(), "eingelagert: aus der Welt");
            h.assertTrue(VehicleDepot.state(sl, t) == VehicleDepot.State.STORED, "liegt im Depot");
            h.assertFalse(VehicleDepot.mayBuild(sl, t), "auch eingelagert nicht noch einmal baubar");
            h.runAtTickTime(6, () -> {
                VehicleEntity back = VehicleDepot.restore(sl, 0, at.add(0, 0, 2), 90f);
                h.assertTrue(back != null && back.isAlive(), "ausgerollt");
                h.assertTrue(Math.abs(back.getHealth() - health) < 0.5f, "Hülle bleibt: " + back.getHealth() + " statt " + health);
                h.assertTrue(Math.abs(back.getMaxHealth() - max) < 0.5f, "Zusatzpanzerung bleibt: " + back.getMaxHealth() + " statt " + max);
                h.assertTrue(back.getEnergy() == energy, "Strom bleibt: " + back.getEnergy() + " statt " + energy);
                h.assertTrue(SbwKits.has(back, SbwKits.Kit.APPLIQUE) && SbwKits.has(back, SbwKits.Kit.ERA), "Bausätze bleiben");
                h.assertTrue(VehicleDepot.stored(sl).isEmpty(), "Depot wieder leer");
                h.assertTrue(VehicleDepot.state(sl, t) == VehicleDepot.State.OUT, "wieder draußen");
                // zerstört: der Typ ist wieder frei
                var husk2 = EntityType.HUSK.create(sl);
                for (int i = 0; i < 20 && back.isAlive(); i++) back.hurt(sl.damageSources().explosion(husk2, husk2), 5000f);
                h.succeedWhen(() -> {
                    h.assertTrue(VehicleDepot.mayBuild(sl, t), "nach der Zerstörung wieder baubar: " + VehicleDepot.state(sl, t)
                            + ", Wrack noch da: " + !back.isRemoved());
                    VehicleDepot.testClear(sl);
                });
            });
        });
    }

    /**
     * Zurückrufen: ein Bradley der Basis 400 Blöcke weg (in einem nicht geladenen Gebiet) kommt auf einen Platz der
     * Fahrzeughalle; was nicht mehr dort ist, wo es zuletzt stand, wird abgeschrieben.
     */
    @GameTest(template = "range", timeoutTicks = 400, batch = "depot_recall")
    public static void recallBringsVehicleHome(GameTestHelper h) {
        var sl = h.getLevel();
        VehicleDepot.testClear(sl);
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0)).offset(0, 0, 3000);
        // der Boden der Halle: fest und frei (die Halle selbst ist nur vorgetäuscht)
        var forcedHome = new java.util.ArrayList<net.minecraft.world.level.ChunkPos>();
        Object[] old = de.masbw.fob.FobManager.pretendBase(sl, home, home.getY());
        boolean had = de.masbw.fob.FobManager.stages(sl).contains("motor_pool_1");
        de.masbw.fob.FobManager.pretendStage(sl, "motor_pool_1", true);
        var f = de.masbw.fob.VehicleWorkshop.facility(sl, "motor");
        for (int[] sp : de.masbw.fob.FobPlan.get(sl.getServer()).spots.get("motor_pool_1")) {
            for (int x = sp[0] - 1; x <= sp[2] + 1; x++)
                for (int z = sp[1] - 1; z <= sp[3] + 1; z++) {
                    BlockPos w = de.masbw.fob.FobManager.world(sl, x, 0, z);
                    var cp = new net.minecraft.world.level.ChunkPos(w);
                    if (!forcedHome.contains(cp)) {
                        forcedHome.add(cp);
                        sl.setChunkForced(cp.x, cp.z, true);
                    }
                    sl.setBlock(w.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                    for (int y = 0; y < 8; y++) sl.setBlock(w.above(y), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
        }
        // weit draußen: Bradley abstellen, dann das Gebiet wieder entladen lassen
        BlockPos far = home.offset(400, 0, 0);
        var farChunk = new net.minecraft.world.level.ChunkPos(far);
        sl.setChunkForced(farChunk.x, farChunk.z, true);
        EntityType<?> t = SbwVehicles.type("superbwarfare:bradley");
        VehicleEntity[] v = {null};
        var p = TruppGameTests.player(h, Vec3.atBottomCenterOf(home.offset(5, 0, 5)));
        Runnable cleanup = () -> {
            for (var cp : forcedHome) sl.setChunkForced(cp.x, cp.z, false);
            sl.setChunkForced(farChunk.x, farChunk.z, false);
            de.masbw.fob.FobManager.pretendStage(sl, "motor_pool_1", had);
            de.masbw.fob.FobManager.restoreBase(sl, old);
            TruppGameTests.gone(p);
            VehicleDepot.testClear(sl);
        };
        h.startSequence().thenIdle(5).thenExecute(() -> {
            int gy = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, far.getX(), far.getZ());
            v[0] = (VehicleEntity) t.create(sl);
            v[0].moveTo(far.getX() + 0.5, gy, far.getZ() + 0.5);
            sl.addFreshEntity(v[0]);
            VehicleDepot.built(sl, t, v[0]);
            sl.setChunkForced(farChunk.x, farChunk.z, false);
        }).thenWaitUntil(() -> h.assertTrue(sl.getEntity(v[0].getUUID()) == null, "das Gebiet draußen ist entladen"))
                .thenExecute(() -> {
                    var r = VehicleDepot.recall(p, f, home, VehicleDepot.id(t));
                    h.assertTrue(r == VehicleDepot.Recall.WAITING || r == VehicleDepot.Recall.SPOT, "Rückruf: " + r);
                })
                .thenWaitUntil(() -> {
                    var back = sl.getEntity(v[0].getUUID());
                    h.assertTrue(back instanceof VehicleEntity, "zurück: noch nicht da");
                    boolean onSpot = false;
                    for (var s : de.masbw.fob.VehicleWorkshop.spots(sl, f)) if (s.holds((VehicleEntity) back)) onSpot = true;
                    h.assertTrue(onSpot, "auf einem Platz der Halle: " + back.position());
                })
                .thenExecute(() -> {
                    try {
                        // eines, das verschwunden ist (nicht mehr da, wo es zuletzt stand): abgeschrieben
                        var back = (VehicleEntity) sl.getEntity(v[0].getUUID());
                        back.getPersistentData().putBoolean("masbw_storing", true);   // still weg, ohne Zerstörung
                        back.discard();
                        var r = VehicleDepot.recall(p, f, home, VehicleDepot.id(t));
                        h.assertTrue(r == VehicleDepot.Recall.WAITING || r == VehicleDepot.Recall.LOST, "Rückruf ins Leere: " + r);
                    } catch (RuntimeException e) {
                        cleanup.run();
                        throw e;
                    }
                })
                .thenWaitUntil(() -> h.assertTrue(VehicleDepot.mayBuild(sl, t), "abgeschrieben: wieder baubar"))
                .thenExecute(cleanup).thenSucceed();
    }
}
