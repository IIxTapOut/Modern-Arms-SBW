package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.fob.FobAttacks;
import de.masbw.fob.FobHordes;
import de.masbw.fob.FobManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Zombie-Horden: drei Wellen gegen die Basis; sind sie gefallen, gibt es die Belohnung. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class HordenGameTests {

    @GameTest(template = "range", timeoutTicks = 200, batch = "horden")
    public static void hordeComesInWavesAndPays(GameTestHelper h) {
        var sl = h.getLevel();
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0)).offset(9000, 0, -7000);
        var forced = SiloGameTests.forceChunks(h, Vec3.atCenterOf(home.offset(95, 0, 20)), 8);
        Object[] old = FobManager.pretendBase(sl, home, home.getY() - 1);
        var p = TruppGameTests.player(h, Vec3.atBottomCenterOf(FobManager.world(sl, 95, 1, 42)));
        h.startSequence().thenIdle(5).thenExecute(() -> {
            try {
                FobHordes.start(sl, FobAttacks.Side.NORTH);
                h.assertTrue(FobHordes.active(sl), "Horde läuft");
                int first = FobHordes.testZombies(sl).size();
                h.assertTrue(first >= 5, "erste Welle: " + first);
                for (int w = 0; w < FobHordes.WAVES; w++) {
                    for (var u : FobHordes.testZombies(sl))
                        if (sl.getEntity(u) instanceof Zombie z && z.isAlive()) {
                            h.assertTrue(z.getPersistentData().getBoolean("masbw_horde"), "Hordenzombie markiert");
                            z.kill();
                        }
                    FobHordes.testNextWave(sl);
                }
                h.assertFalse(FobHordes.active(sl), "alle gefallen: abgewehrt");
                h.assertTrue(p.getInventory().countItem(Items.EMERALD) >= 4, "Belohnung: " + p.getInventory().countItem(Items.EMERALD) + " Smaragde");
            } finally {
                FobHordes.testEnd(sl);
                TruppGameTests.gone(p);
                FobManager.restoreBase(sl, old);
                SiloGameTests.unforce(h, forced);
            }
        }).thenSucceed();
    }
}
