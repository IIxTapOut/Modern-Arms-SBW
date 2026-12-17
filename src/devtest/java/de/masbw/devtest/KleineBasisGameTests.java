package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import de.masbw.fob.FobManager;
import de.masbw.fob.FobPiece;
import de.masbw.fob.FobPlan;
import de.masbw.fob.FobWorkshop;
import de.masbw.fob.SlidingGateBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Die kleine Basis: ihr Plan ist stimmig (jedes Stück lesbar, jeder Fahrzeugplatz im Bereich seines Terminals), sie
 * lässt sich gründen und ganz ausbauen, ohne dass der Zaun Lücken hat, das Haupttor geht über die volle Breite auf und
 * zu, die Werkstatt legt Material in ihre Kisten, und die Eckbunker schießen nicht in die Basis.
 */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class KleineBasisGameTests {

    @GameTest(template = "range", batch = "kleine_basis_plan")
    public static void smallPlanIsConsistent(GameTestHelper h) {
        var server = h.getLevel().getServer();
        FobPlan plan = FobPlan.get(server, FobPlan.KLEIN);
        h.assertTrue(FobPlan.KLEIN.equals(plan.layout) && !plan.stages.isEmpty(), "kein Plan der kleinen Basis");
        h.assertTrue(plan.zones.size() == 1 && plan.zones.containsKey("core"), "kleine Basis: nur der Kern wird eingeebnet");
        h.assertTrue(!plan.stages.containsKey("silo_1") && !plan.stages.containsKey("range_1"), "kein Silo, kein Schießstand");
        for (FobPlan.Building b : plan.buildings)
            h.assertTrue(plan.stages.containsKey(b.id()), "Gebäude ohne Stufe: " + b.id());
        h.assertTrue(plan.withFound.contains("barracks_1"), "die Unterkunft steht von Anfang an");
        // Fahrzeugplätze im Bereich einer Einrichtung (dort baut ihr Terminal)
        int spots = 0;
        for (var e : plan.spots.entrySet())
            for (int[] s : e.getValue()) {
                spots++;
                boolean in = plan.facilities.values().stream().anyMatch(f -> f.stages().contains(e.getKey())
                        && f.contains(s[0], s[1]) && f.contains(s[2], s[3]));
                h.assertTrue(in, "Platz außerhalb seiner Einrichtung: " + e.getKey() + " " + java.util.Arrays.toString(s));
            }
        h.assertTrue(spots == 3 + 5 + 2 + 2, "Fahrzeugplätze: " + spots);
        long crams = plan.defenses.stream().filter(d -> d.type().equals("defense_cram")).count();
        long sams = plan.defenses.stream().filter(d -> d.type().equals("defense_sam")).count();
        long corner = plan.defenses.stream().filter(d -> d.id().startsWith("eck") && d.arc() > 0).count();
        h.assertTrue(crams == 1 && sams == 1 && corner == 4, "Verteidigung: " + crams + " C-RAM, " + sams + " Flugabwehr, " + corner + " Eckbunker");
        h.assertTrue(plan.workshopStage != null && !plan.workshopChests.isEmpty(), "keine Werkstatt");
        // über den Kisten der Werkstatt steht nichts Festes (sonst gehen sie nicht auf, 17.12.)
        for (var pair : java.util.List.of(java.util.Map.entry("depot_1", plan.workshopChests), java.util.Map.entry("depot_2", plan.workshopChests2))) {
            FobPiece p = FobPiece.get(server, pair.getKey());
            java.util.Map<Long, net.minecraft.world.level.block.state.BlockState> at = new java.util.HashMap<>();
            for (int i = 0; i < p.size(); i++)
                at.put(net.minecraft.core.BlockPos.asLong(p.blocks[i * 4], p.blocks[i * 4 + 1], p.blocks[i * 4 + 2]), p.palette[p.blocks[i * 4 + 3]]);
            for (int[] c : pair.getValue()) {
                var above = at.get(net.minecraft.core.BlockPos.asLong(c[0], c[1] + 1, c[2]));
                h.assertTrue(above == null || above.isAir(), "über der Kiste " + java.util.Arrays.toString(c) + " in " + pair.getKey() + " steht " + above);
            }
        }
        // die Lagerhalle lässt sich erneuern, auch wenn die Werkstatt Stufe 2 steht (eigenes Gebäude daneben)
        var built = java.util.Set.of("found", "depot_1", "depot_2", "motor_pool_1", "motor_pool_2");
        for (FobPlan.Building b : plan.buildings) {
            if (b.id().equals("depot_1") || b.id().equals("depot_2"))
                h.assertTrue(FobManager.renewable(plan, built, b), b.id() + " lässt sich nicht erneuern");
            if (b.id().equals("motor_pool_1"))
                h.assertTrue(!FobManager.renewable(plan, built, b), "Fahrzeughalle 1 unter Stufe 2 dürfte nicht erneuerbar sein");
        }
        // Nachbesserung 1 für schon gebaute kleine Basen
        h.assertTrue(plan.fixes.contains("fix_1") && plan.withFound.contains("fix_1") && !plan.stages.get("fix_1").isEmpty(),
                "Nachbesserung 1 fehlt");
        h.succeed();
    }

    @GameTest(template = "range", timeoutTicks = 900, batch = "kleine_basis_bau")
    public static void smallBaseFoundsAndBuilds(GameTestHelper h) {
        var sl = h.getLevel();
        // fester Ort weit draußen (die Basis bleibt in der Testwelt stehen)
        BlockPos home = new BlockPos(70000, h.absolutePos(BlockPos.ZERO).getY() + 1, 60000);
        var forced = SiloGameTests.forceChunks(h, Vec3.atCenterOf(home.offset(90, 0, 80)), 9);
        h.startSequence().thenIdle(10).thenExecute(() -> {
            String layoutBefore = FobManager.data(sl).layout;
            int ground = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, home.getX(), home.getZ());
            BlockPos at = new BlockPos(home.getX(), ground, home.getZ());
            // sanfte Hügel, bis zu sechs Blöcke
            for (int x = -30; x < 220; x++)
                for (int z = -30; z < 200; z++) {
                    int hgt = (int) Math.round(3 + 2 * Math.sin(x / 11.0) + Math.cos(z / 7.0));
                    for (int y = 0; y < hgt; y++)
                        sl.setBlock(at.offset(x, y, z), y == hgt - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
                }
            Object[] old = FobManager.pretendBase(sl, at, at.getY() - 1);
            var stagesBefore = new ArrayList<>(FobManager.testStages(sl));
            for (String st : stagesBefore) FobManager.pretendStage(sl, st, false);
            var levelledBefore = FobManager.testLevelled(sl, java.util.List.of());
            FobManager.setLayout(sl, FobPlan.KLEIN);
            try {
                FobPlan plan = FobPlan.get(sl.getServer());
                h.assertTrue(FobPlan.KLEIN.equals(plan.layout), "Grundriss nicht umgestellt");
                for (var e : plan.stages.entrySet())
                    for (String piece : e.getValue()) {
                        FobPiece p = FobPiece.get(sl.getServer(), piece.contains("@") ? piece.substring(0, piece.indexOf('@')) : piece);
                        h.assertTrue(p.size() > 0 && p.bad == 0, "Stück " + piece + ": " + p.size() + " Blöcke, " + p.bad + " unlesbar");
                    }
                FobManager.testFoundComplete(sl, FobManager.world(sl, plan.gateX, 0, plan.standZ - 2).atY(at.getY() + 6));
                h.assertTrue(FobManager.stages(sl).contains("barracks_1") && FobManager.stages(sl).contains("defense_mg_1"),
                        "Unterkunft und Bunker fehlen nach der Gründung: " + FobManager.stages(sl));
                h.assertTrue(FobManager.soldierLimit(sl) >= de.masbw.Config.SOLDIER_LIMIT.get() + 4, "Unterkunft zählt nicht");
                for (FobPlan.Building b : plan.buildings) FobManager.buildNowComplete(sl, b.id());
                var gaps = FobManager.testFenceReport(sl);
                h.assertTrue(gaps.isEmpty(), gaps.size() + " Lücken im Zaun, z. B. " + gaps.subList(0, Math.min(8, gaps.size())));
                int loose = FobManager.testFenceUnconnected(sl);
                h.assertTrue(loose == 0, loose + " Zaunteile nicht verbunden");
                // das Haupttor: Antrieb da, läuft über die ganze Breite (27)
                int[] g = plan.ecpGate;
                BlockPos drive = FobManager.world(sl, g[0], g[1], g[2]);
                h.assertTrue(sl.getBlockState(drive).getBlock() instanceof SlidingGateBlock, "kein Torantrieb bei " + drive);
                if (sl.getBlockEntity(drive) instanceof de.masbw.fob.SlidingGateBlockEntity be)
                    h.assertTrue(be.testMeasure() >= 27, "Tor reicht nur " + be.testMeasure() + " weit");
                // jede Einrichtung hat ihr Terminal in ihrem Bereich
                for (FobPlan.Facility f : plan.facilities.values()) {
                    boolean found = false;
                    for (String st : f.stages())
                        for (String piece : plan.stages.getOrDefault(st, java.util.List.of())) {
                            FobPiece p = FobPiece.get(sl.getServer(), piece.contains("@") ? piece.substring(0, piece.indexOf('@')) : piece);
                            for (int b = 0; b < p.blocks.length; b += 4)
                                if (p.palette[p.blocks[b + 3]].is(de.masbw.registry.ModBlocks.VEHICLE_TERMINAL.get())
                                        && f.contains(p.blocks[b], p.blocks[b + 2])) found = true;
                        }
                    h.assertTrue(found, "kein Terminal im Bereich von " + f.id());
                }
                // jedes Fahrzeug, das an einen Platz passt, findet dort auch einen freien Platz ohne Blöcke im Weg
                java.util.List<String> noRoom = new java.util.ArrayList<>(), crated = new java.util.ArrayList<>();
                for (String fac : new String[]{"motor", "heli", "air"}) {
                    var f = de.masbw.fob.VehicleWorkshop.facility(sl, fac);
                    for (var r : de.masbw.fob.SbwVehicles.recipes(sl)) {
                        if (!de.masbw.fob.VehicleWorkshop.builds(f.kind(), r) || de.masbw.fob.VehicleWorkshop.crated(r)) continue;
                        var type = de.masbw.fob.SbwVehicles.resultType(r);
                        String id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
                        if (!de.masbw.fob.VehicleWorkshop.everFits(sl, f, type)) {
                            crated.add(id + " " + de.masbw.fob.SbwVehicles.size(sl, type));
                            continue;
                        }
                        if (de.masbw.fob.VehicleWorkshop.freeSpot(sl, f, type, null) == null) {
                            noRoom.add(id);
                            var size = de.masbw.fob.SbwVehicles.size(sl, type);
                            for (var sp : de.masbw.fob.VehicleWorkshop.spots(sl, f)) {
                                if (!sp.fits(size)) continue;
                                var at2 = de.masbw.fob.VehicleWorkshop.placeOn(sp, size);
                                var room = de.masbw.fob.VehicleWorkshop.room(sp, at2, size);
                                for (var shape : sl.getBlockCollisions(null, room)) {
                                    var b = shape.bounds();
                                    BlockPos bp = BlockPos.containing(b.minX + 0.01, b.minY + 0.01, b.minZ + 0.01);
                                    int[] pl = FobManager.toPlan(sl, bp);
                                    MaSbw.LOG.info("Kleine Basis: {} {} auf Platz {} stößt an {} bei Plan {},{} y {}", id, size, sp.number(),
                                            sl.getBlockState(bp), pl[0], pl[1], bp.getY());
                                    break;
                                }
                                break;
                            }
                        }
                    }
                }
                MaSbw.LOG.info("Kleine Basis: verladen (passt nirgends): {}", crated);
                h.assertTrue(noRoom.isEmpty(), "passt, findet aber keinen freien Platz: " + noRoom);
                // Nachplanieren: ein Erdhügel mit Baum und schwebendes Laub auf dem Gelände kommen weg, die Basis bleibt
                int by = FobManager.world(sl, 0, 0, 0).getY();
                BlockPos hill = FobManager.world(sl, 133, 0, 94);
                int baseY = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, hill.getX(), hill.getZ()) - 1;
                for (int y = 1; y <= 4; y++) sl.setBlock(hill.atY(baseY + y), Blocks.DIRT.defaultBlockState(), 2);
                BlockPos ore = hill.offset(-2, 0, 0).atY(baseY + 3);
                sl.setBlock(ore, Blocks.COAL_ORE.defaultBlockState(), 2);
                sl.setBlock(ore.above(), Blocks.DEEPSLATE_IRON_ORE.defaultBlockState(), 2);
                for (int y = 5; y <= 10; y++) sl.setBlock(hill.atY(baseY + y), Blocks.SPRUCE_LOG.defaultBlockState(), 2);
                sl.setBlock(hill.atY(baseY + 11), Blocks.SPRUCE_LEAVES.defaultBlockState(), 2);
                BlockPos leaf = hill.offset(3, 0, 0).atY(baseY + 7);
                sl.setBlock(leaf, Blocks.SPRUCE_LEAVES.defaultBlockState(), 2);
                int fenceBefore = FobManager.fenceGaps(sl);
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++) de.masbw.fob.FobRelevel.testChunk(sl, hill.offset(dx * 16, 0, dz * 16));
                h.assertTrue(sl.getBlockState(hill.atY(baseY + 1)).isAir() && sl.getBlockState(hill.atY(baseY + 7)).isAir()
                        && sl.getBlockState(leaf).isAir() && sl.getBlockState(ore).isAir() && sl.getBlockState(ore.above()).isAir(),
                        "Hügel, Baum, Laub und Erz über der Basis sind weg");
                h.assertTrue(FobManager.fenceGaps(sl) == fenceBefore, "der Zaun bleibt");
                // die Feldküche kocht, und ein Soldat in der Basis heilt schneller
                h.assertTrue(FobWorkshop.cook(sl) > 0, "Feldküche kocht nichts");
                var soldier = de.masbw.entity.SoldierEntity.create(sl, de.masbw.entity.SoldierRole.RIFLEMAN,
                        Vec3.atBottomCenterOf(FobManager.world(sl, 88, 1, 100)), null);
                soldier.setHealth(4f);
                FobWorkshop.healSoldiers(sl);
                h.assertTrue(soldier.getHealth() >= 4f + FobWorkshop.HEAL - 0.01f, "Soldat heilt in der Basis: " + soldier.getHealth());
                soldier.discard();
                // der Quartiermeister steht im Versorgungshof
                h.assertTrue(de.masbw.fob.Quartermaster.ensure(sl) != null, "kein Quartiermeister im Versorgungshof");
                // die Werkstatt liefert
                int made = FobWorkshop.deliver(sl);
                int one = FobWorkshop.DELIVERY.stream().mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
                h.assertTrue(made == 2 * one, "Werkstatt mit Halle 2 liefert doppelt: " + made + " statt " + 2 * one);
                MaSbw.LOG.info("Kleine Basis: Werkstatt lieferte {} Gegenstände", made);
            } finally {
                for (String st : new ArrayList<>(FobManager.testStages(sl))) FobManager.pretendStage(sl, st, false);
                for (String st : stagesBefore) FobManager.pretendStage(sl, st, true);
                FobManager.testLevelled(sl, levelledBefore);
                FobManager.setLayout(sl, layoutBefore);
                FobManager.restoreBase(sl, old);
                SiloGameTests.unforce(h, forced);
            }
        }).thenSucceed();
    }

    /**
     * Hangar-Befehl „Auf die Startbahn“: ein Jet steht danach am näheren Ende der Bahn, die Nase die Bahn entlang;
     * ein zweiter kommt nicht dazu, solange der erste dort steht.
     */
    @GameTest(template = "range", timeoutTicks = 200, batch = "kleine_basis_bahn")
    public static void jetGoesToRunway(GameTestHelper h) {
        var sl = h.getLevel();
        BlockPos home = new BlockPos(74000, h.absolutePos(BlockPos.ZERO).getY() + 1, 60000);
        var forced = SiloGameTests.forceChunks(h, Vec3.atCenterOf(home.offset(30, 0, 14)), 4);
        forced.addAll(SiloGameTests.forceChunks(h, Vec3.atCenterOf(home.offset(150, 0, 14)), 3));
        h.startSequence().thenIdle(10).thenExecute(() -> {
            String layoutBefore = FobManager.data(sl).layout;
            int ground = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, home.getX(), home.getZ());
            BlockPos at = new BlockPos(home.getX(), ground, home.getZ());
            Object[] old = FobManager.pretendBase(sl, at, at.getY() - 1);
            var stagesBefore = new ArrayList<>(FobManager.testStages(sl));
            for (String st : stagesBefore) FobManager.pretendStage(sl, st, false);
            FobManager.setLayout(sl, FobPlan.KLEIN);
            var made = new ArrayList<com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity>();
            try {
                FobPlan plan = FobPlan.get(sl.getServer());
                h.assertTrue(plan.runway != null && "found".equals(plan.runwayStage), "keine Startbahn im Plan");
                var jet = (com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity) de.masbw.fob.SbwVehicles.type("superbwarfare:a_10a").create(sl);
                BlockPos hangar = FobManager.world(sl, 50, 0, 55);
                jet.moveTo(hangar.getX() + 0.5, hangar.getY(), hangar.getZ() + 0.5, 0, 0);
                sl.addFreshEntity(jet);
                made.add(jet);
                h.assertTrue("none".equals(de.masbw.fob.VehicleWorkshop.toRunway(sl, jet, null)), "ohne Gründung gibt es keine Bahn");
                FobManager.pretendStage(sl, "found", true);
                String r = de.masbw.fob.VehicleWorkshop.toRunway(sl, jet, null);
                h.assertTrue("ok".equals(r), "nicht auf die Bahn gestellt: " + r);
                int[] rw = plan.runway;
                BlockPos start = FobManager.world(sl, rw[0] + de.masbw.fob.VehicleWorkshop.RUNWAY_START, 0, (rw[1] + rw[3]) / 2);
                h.assertTrue(jet.blockPosition().distManhattan(start) <= 1, "steht bei " + jet.blockPosition() + " statt " + start);
                BlockPos ahead = FobManager.world(sl, rw[0] + de.masbw.fob.VehicleWorkshop.RUNWAY_START + 10, 0, (rw[1] + rw[3]) / 2);
                Vec3 nose = Vec3.directionFromRotation(0, jet.getYRot());
                Vec3 want = new Vec3(ahead.getX() - start.getX(), 0, ahead.getZ() - start.getZ()).normalize();
                h.assertTrue(nose.dot(want) > 0.99, "Nase zeigt nicht die Bahn entlang: " + jet.getYRot());
                var second = (com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity) de.masbw.fob.SbwVehicles.type("superbwarfare:a_10a").create(sl);
                second.moveTo(hangar.getX() + 0.5, hangar.getY(), hangar.getZ() + 0.5, 0, 0);
                sl.addFreshEntity(second);
                made.add(second);
                h.assertTrue("blocked".equals(de.masbw.fob.VehicleWorkshop.toRunway(sl, second, null)), "Bahn trotz Jet frei");
            } finally {
                for (var v : made) v.discard();
                for (String st : new ArrayList<>(FobManager.testStages(sl))) FobManager.pretendStage(sl, st, false);
                for (String st : stagesBefore) FobManager.pretendStage(sl, st, true);
                FobManager.setLayout(sl, layoutBefore);
                FobManager.restoreBase(sl, old);
                SiloGameTests.unforce(h, forced);
            }
        }).thenSucceed();
    }

    /** Ein Eckbunker-Schütze (Sektor nach außen) nimmt einen Gegner hinter sich, in der Basis, nicht ins Visier. */
    /**
     * Geschütztürme der HPJ-11 (0.28.2): Beide HPJ-11 der kleinen Basis stehen 4 Blöcke hoch auf festem Boden, haben von
     * der Mündung freie Schussbahn über den Zaun auf Ziele 8 Blöcke draußen (Kopfhöhe eines Zombies) und rundum keine
     * Blöcke über Turmhöhe in 3 Blöcken Abstand. Ein Geschütz, das noch unten in der alten Stellung steht, kommt hinauf.
     */
    @GameTest(template = "range", timeoutTicks = 300, batch = "kleine_basis_turm")
    public static void hpjTowersSeeOverFence(GameTestHelper h) {
        var sl = h.getLevel();
        BlockPos home = new BlockPos(78000, h.absolutePos(BlockPos.ZERO).getY() + 1, 64000);
        var forced = SiloGameTests.forceChunks(h, Vec3.atCenterOf(home.offset(90, 0, 90)), 7);
        h.startSequence().thenIdle(10).thenExecute(() -> {
            String layoutBefore = FobManager.data(sl).layout;
            int ground = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, home.getX(), home.getZ());
            BlockPos at = new BlockPos(home.getX(), ground, home.getZ());
            Object[] old = FobManager.pretendBase(sl, at, at.getY() - 1);
            var stagesBefore = new ArrayList<>(FobManager.testStages(sl));
            for (String st : stagesBefore) FobManager.pretendStage(sl, st, false);
            FobManager.setLayout(sl, FobPlan.KLEIN);
            com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity low = null;
            try {
                FobPlan plan = FobPlan.get(sl.getServer());
                FobManager.buildNowComplete(sl, "found");
                FobManager.pretendStage(sl, "found", true);
                for (String st : List.of("defense_cram_1", "defense_sam_1")) {
                    FobManager.buildNowComplete(sl, st);
                    FobManager.pretendStage(sl, st, true);
                }
                int[] f = {24, 34, 152, 154};                    // Zaun der kleinen Basis (x0, z0, x1, z1)
                for (FobPlan.Defense df : plan.defenses) {
                    if (!df.type().equals("defense_cram") && !df.type().equals("defense_sam")) continue;
                    int[] p = df.pos();
                    h.assertTrue(p[1] == 4, df.id() + " steht nicht auf dem Turm: y = " + p[1]);
                    BlockPos gun = FobManager.world(sl, p[0], p[1], p[2]);
                    h.assertTrue(sl.getBlockState(gun.below()).isSolidRender(sl, gun.below()), df.id() + ": kein Boden unter dem Geschütz");
                    Vec3 muzzle = Vec3.atBottomCenterOf(gun).add(0, 1.5, 0);
                    // die zwei nächsten Zaunseiten: 8 Blöcke dahinter, Kopfhöhe
                    int nx = p[0] - f[0] < f[2] - p[0] ? f[0] - 8 : f[2] + 8;
                    int nz = p[2] - f[1] < f[3] - p[2] ? f[1] - 8 : f[3] + 8;
                    for (int[] t : new int[][]{{nx, p[2]}, {p[0], nz}}) {
                        Vec3 to = Vec3.atBottomCenterOf(FobManager.world(sl, t[0], 0, t[1])).add(0, 1.6, 0);
                        var hit = sl.clip(new net.minecraft.world.level.ClipContext(muzzle, to,
                                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, null));
                        h.assertTrue(hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS,
                                df.id() + ": Schuss nach " + t[0] + "," + t[1] + " trifft " + sl.getBlockState(hit.getBlockPos()) + " bei " + hit.getBlockPos());
                    }
                    for (int dx = -3; dx <= 3; dx++)
                        for (int dz = -3; dz <= 3; dz++)
                            for (int dy = 0; dy <= 3; dy++) {
                                BlockPos q = gun.offset(dx, dy, dz);
                                h.assertTrue(sl.getBlockState(q).getCollisionShape(sl, q).isEmpty(), df.id() + ": Block im Schwenkbereich bei " + q);
                            }
                }
                // ein HPJ-11 der Basis unten in der alten Stellung kommt auf den Turm
                FobPlan.Defense cram = plan.defenses.stream().filter(d -> d.id().equals("cram1")).findFirst().orElseThrow();
                BlockPos top = FobManager.world(sl, cram.pos()[0], cram.pos()[1], cram.pos()[2]);
                low = (com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity) de.masbw.fob.SbwVehicles.type("hpj_11").create(sl);
                low.moveTo(top.getX() + 0.5, top.getY() - 4, top.getZ() + 0.5, 0, 0);
                low.getPersistentData().putBoolean("masbw_post", true);
                sl.addFreshEntity(low);
                de.masbw.fob.FobDefense.place(sl, false);
                h.assertTrue(Math.abs(low.getY() - top.getY()) < 0.01, "Geschütz nicht hinaufgestellt: y = " + low.getY() + " statt " + top.getY());
                h.assertTrue(de.masbw.fob.FobDefense.standing(sl, top, de.masbw.fob.FobDefense.Role.CRAM) == low, "ein zweites Geschütz aufgestellt");
            } finally {
                for (var v : sl.getEntitiesOfClass(com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity.class,
                        new net.minecraft.world.phys.AABB(home).inflate(200, 40, 200), v -> true)) v.discard();
                for (String st : new ArrayList<>(FobManager.testStages(sl))) FobManager.pretendStage(sl, st, false);
                for (String st : stagesBefore) FobManager.pretendStage(sl, st, true);
                FobManager.setLayout(sl, layoutBefore);
                FobManager.restoreBase(sl, old);
                de.masbw.fob.FobDefense.reset();
                SiloGameTests.unforce(h, forced);
            }
        }).thenSucceed();
    }

    @GameTest(template = "range", timeoutTicks = 200, batch = "kleine_basis_sektor")
    public static void cornerGunnerKeepsToHisSector(GameTestHelper h) {
        var sl = h.getLevel();
        Vec3 at = CombatGameTests.at(h, 8, 8);
        SoldierEntity s = de.masbw.fob.FobDefense.spawnCrew(sl, null, 7, "test_eck", at, 180f);
        // Blick nach Norden (-z), 110 Grad zu jeder Seite: vorn und seitlich ja, hinten nein
        s.setSector(180f, 110f);
        Husk front = EntityType.HUSK.create(sl), back = EntityType.HUSK.create(sl);
        front.moveTo(at.x, at.y, at.z - 6);
        back.moveTo(at.x, at.y, at.z + 6);
        h.assertTrue(s.inSector(front), "Gegner vorn liegt nicht im Sektor");
        h.assertTrue(!s.inSector(back), "Gegner hinten (in der Basis) liegt im Sektor");
        Husk side = EntityType.HUSK.create(sl);
        side.moveTo(at.x + 6, at.y, at.z);
        h.assertTrue(s.inSector(side), "Gegner seitlich liegt nicht im Sektor");
        s.discard();
        h.succeed();
    }
}
