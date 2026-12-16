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
                        FobPiece p = FobPiece.get(sl.getServer(), piece);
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
                            FobPiece p = FobPiece.get(sl.getServer(), piece);
                            for (int b = 0; b < p.blocks.length; b += 4)
                                if (p.palette[p.blocks[b + 3]].is(de.masbw.registry.ModBlocks.VEHICLE_TERMINAL.get())
                                        && f.contains(p.blocks[b], p.blocks[b + 2])) found = true;
                        }
                    h.assertTrue(found, "kein Terminal im Bereich von " + f.id());
                }
                // der Quartiermeister steht im Versorgungshof
                h.assertTrue(de.masbw.fob.Quartermaster.ensure(sl) != null, "kein Quartiermeister im Versorgungshof");
                // die Werkstatt liefert
                int made = FobWorkshop.deliver(sl);
                h.assertTrue(made > 0, "Werkstatt liefert nichts");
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

    /** Ein Eckbunker-Schütze (Sektor nach außen) nimmt einen Gegner hinter sich, in der Basis, nicht ins Visier. */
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
