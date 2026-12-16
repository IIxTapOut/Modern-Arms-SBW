package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.fob.SupplyCrateBlockEntity;
import de.masbw.map.MapMarker;
import de.masbw.world.SupplyDrops;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Versorgungsabwurf: die Kiste sinkt am Schirm herab, steht dann voller Beute am Boden, lockt Zombies, steht auf der Karte. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class AbwurfGameTests {

    @GameTest(template = "range", timeoutTicks = 900, batch = "abwurf")
    public static void supplyDropLandsWithLoot(GameTestHelper h) {
        var sl = h.getLevel();
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0)).offset(11000, 0, -8000);
        var forced = SiloGameTests.forceChunks(h, Vec3.atCenterOf(home), 3);
        BlockPos[] at = {null};
        h.startSequence().thenIdle(5).thenExecute(() -> {
            at[0] = SupplyDrops.dropAt(sl, home.getX(), home.getZ());
            h.assertTrue(at[0] != null, "kein Abwurf");
            h.assertTrue(SupplyDrops.markers(sl).stream().anyMatch(m -> m.kind() == MapMarker.Kind.EVENT
                    && Math.abs(m.x() - home.getX()) < 2), "Abwurf auf der Karte");
        }).thenWaitUntil(() -> {
            boolean found = false;
            for (int dy = -1; dy < 4; dy++)
                for (int dx = -4; dx <= 4; dx++)
                    for (int dz = -4; dz <= 4; dz++)
                        if (sl.getBlockEntity(at[0].offset(dx, dy, dz)) instanceof SupplyCrateBlockEntity be && !be.isEmpty()) found = true;
            h.assertTrue(found, "noch keine Kiste am Boden");
        }).thenExecute(() -> {
            try {
                long zombies = sl.getEntitiesOfClass(Zombie.class, new AABB(at[0]).inflate(40)).size();
                h.assertTrue(zombies >= 3, "Zombies angelockt: " + zombies);
                for (Zombie z : sl.getEntitiesOfClass(Zombie.class, new AABB(at[0]).inflate(40))) z.discard();
                for (int dy = -1; dy < 4; dy++)
                    for (int dx = -4; dx <= 4; dx++)
                        for (int dz = -4; dz <= 4; dz++)
                            if (sl.getBlockEntity(at[0].offset(dx, dy, dz)) instanceof SupplyCrateBlockEntity be) be.clearContent();
            } finally {
                SiloGameTests.unforce(h, forced);
            }
        }).thenSucceed();
    }
}
