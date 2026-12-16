package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.fob.FobManager;
import de.masbw.fob.FobPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;

/**
 * Der Zaun schließt auch in hügeligem Land: Hügel bis zu zehn Blöcke hoch rund um die Basis, alle Gebäude in der
 * Reihenfolge des Plans gebaut, danach darf keine Stelle von Maschendraht, Tor oder Stacheldraht fehlen.
 */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class ZaunGameTests {

    @GameTest(template = "range", timeoutTicks = 600, batch = "zaun_hills")
    public static void fenceClosedOnHills(GameTestHelper h) {
        var sl = h.getLevel();
        // fester Ort weit draußen: die Basis bleibt in der Testwelt stehen und darf keinem anderen Test in die Quere kommen
        BlockPos home = new BlockPos(60000, h.absolutePos(BlockPos.ZERO).getY() + 1, 60000);
        var forced = SiloGameTests.forceChunks(h, Vec3.atCenterOf(home.offset(150, 0, 60)), 13);
        h.startSequence().thenIdle(10).thenExecute(() -> {
            int ground = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, home.getX(), home.getZ());
            BlockPos at = new BlockPos(home.getX(), ground, home.getZ());
            // Hügel: Wellen in beide Richtungen, bis zu 10 Blöcke über dem flachen Boden
            for (int x = -40; x < 340; x++)
                for (int z = -60; z < 260; z++) {
                    int hgt = (int) Math.round(5 + 3 * Math.sin(x / 13.0) + 2 * Math.cos(z / 9.0));
                    for (int y = 0; y < hgt; y++)
                        sl.setBlock(at.offset(x, y, z), y == hgt - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
                }
            Object[] old = FobManager.pretendBase(sl, at, at.getY() - 1);
            var stagesBefore = new ArrayList<>(FobManager.testStages(sl));
            for (String st : stagesBefore) FobManager.pretendStage(sl, st, false);
            var levelledBefore = FobManager.testLevelled(sl, java.util.List.of());
            try {
                // gegründet wie im Spiel: der Spieler steht am Tor (Plan gateX, 0)
                FobManager.testFoundComplete(sl, FobManager.world(sl, FobPlan.get(sl.getServer()).gateX, 0, -6).atY(at.getY() + 6));
                MaSbw.LOG.info("Zaun: nach found {} Lücken", FobManager.fenceGaps(sl));
                for (FobPlan.Building b : FobPlan.get(sl.getServer()).buildings) {
                    FobManager.buildNowComplete(sl, b.id());
                    MaSbw.LOG.info("Zaun: nach {} {} Lücken, {} unverbunden", b.id(), FobManager.fenceGaps(sl), FobManager.testFenceUnconnected(sl));
                }
                var gaps = FobManager.testFenceReport(sl);
                try {
                    java.nio.file.Files.write(sl.getServer().getServerDirectory().toPath().resolve("zaun.txt"), gaps);
                } catch (java.io.IOException ignored) {
                }
                h.assertTrue(gaps.isEmpty(), gaps.size() + " Lücken, z. B. " + gaps.subList(0, Math.min(8, gaps.size())));
                int loose = FobManager.testFenceUnconnected(sl);
                h.assertTrue(loose == 0, loose + " Zaunteile nicht mit ihren Nachbarn verbunden");
            } finally {
                for (String st : new ArrayList<>(FobManager.testStages(sl))) FobManager.pretendStage(sl, st, false);
                for (String st : stagesBefore) FobManager.pretendStage(sl, st, true);
                FobManager.testLevelled(sl, levelledBefore);
                FobManager.restoreBase(sl, old);
                SiloGameTests.unforce(h, forced);
            }
        }).thenSucceed();
    }
}
