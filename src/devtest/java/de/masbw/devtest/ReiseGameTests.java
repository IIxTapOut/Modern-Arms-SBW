package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.fob.FastTravel;
import de.masbw.fob.FobFuel;
import de.masbw.fob.FobManager;
import de.masbw.fob.Outposts;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Schnellreise: von der Basis zum Außenposten und zurück, kostet Strom, geht nicht von irgendwo und nicht im Fahrzeug. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class ReiseGameTests {

    @GameTest(template = "range", timeoutTicks = 100, batch = "reise")
    public static void fastTravelBetweenBaseAndOutpost(GameTestHelper h) {
        var level = h.getLevel();
        Outposts.clear(level);
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0)).offset(-9000, 0, 9000);
        level.getChunk(home);
        Object[] old = FobManager.pretendBase(level, home, home.getY());
        BlockPos stand = home.offset(3000, 0, 0);
        level.getChunk(stand);
        stand = new BlockPos(stand.getX(), level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                stand.getX(), stand.getZ()), stand.getZ());
        var p = TruppGameTests.player(h, Vec3.atBottomCenterOf(FobManager.world(level, 95, 1, 42)));
        double fuel0 = FobFuel.stock(level);
        try {
            var o = Outposts.buildNow(level, stand, Rotation.NONE);
            h.assertTrue(FastTravel.where(p) == FastTravel.BASE, "an der Basis");
            FobFuel.set(level, 100);
            String r = FastTravel.travel(p, o.id);
            h.assertTrue("done".equals(r), "zum Außenposten: " + r);
            h.assertTrue(FastTravel.where(p) == o.id, "jetzt am Außenposten: " + p.position());
            if (FobFuel.needed()) h.assertTrue(Math.abs(FobFuel.stock(level) - (100 - FastTravel.COST)) < 0.01, "Strom bezahlt: " + FobFuel.stock(level));
            h.assertTrue("done".equals(FastTravel.travel(p, FastTravel.BASE)), "zurück zur Basis");
            h.assertTrue(FastTravel.where(p) == FastTravel.BASE, "wieder an der Basis: " + p.position());
            p.moveTo(home.getX() + 1500, home.getY() + 5, home.getZ() + 1500);
            h.assertTrue("not_here".equals(FastTravel.travel(p, o.id)), "nicht von irgendwo");
        } finally {
            FobFuel.set(level, fuel0);
            TruppGameTests.gone(p);
            Outposts.clear(level);
            FobManager.restoreBase(level, old);
        }
        h.succeed();
    }
}
