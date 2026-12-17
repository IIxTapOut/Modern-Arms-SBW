package de.masbw.devtest;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.MaSbw;
import de.masbw.combat.GentleShells;
import de.masbw.combat.TaczGuns;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import de.masbw.fob.SbwVehicles;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class HpjGameTests {

    /**
     * Das HPJ-11 zerstört kein Gelände: Es schießt 10 Sekunden auf zähe Wüstenzombies, die auf Stein vor einer
     * Steinmauer stehen. Die Zombies nehmen Schaden (die Explosionen wirken), kein Steinblock fehlt danach.
     */
    @GameTest(template = "range", timeoutTicks = 320, batch = "hpj")
    public static void hpjLeavesTerrain(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        de.masbw.fob.FobDefense.reset();
        GentleShells.caught = 0;
        Vec3 c = CombatGameTests.at(h, 4, 0).add(-3700, 0, -4300);
        int cx = (int) Math.floor(c.x) >> 4, cz = (int) Math.floor(c.z) >> 4;
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) sl.setChunkForced(cx + x, cz + z, true);
        int bx = (int) Math.floor(c.x), bz = (int) Math.floor(c.z);
        int gy = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
        // Steinboden unter den Zielen, dahinter eine Mauer, darüber frei
        List<BlockPos> stone = new ArrayList<>();
        for (int x = -6; x <= 6; x++)
            for (int z = 20; z <= 28; z++)
                for (int y = -1; y <= 6; y++) {
                    BlockPos p = new BlockPos(bx + x, gy + y, bz + z);
                    boolean solid = y == -1 || (z == 28 && y <= 4);
                    sl.setBlockAndUpdate(p, solid ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
                    if (solid) stone.add(p);
                }
        VehicleEntity gun = (VehicleEntity) SbwVehicles.type("hpj_11").create(sl);
        gun.moveTo(c.x, gy, c.z, 0f, 0f);
        if (gun instanceof com.atsuishio.superbwarfare.entity.vehicle.base.AutoAimableEntity a) {
            a.setOwnerUUID(java.util.UUID.randomUUID());
            a.setActive(true);
        }
        gun.setEnergy(gun.getMaxEnergy());
        sl.addFreshEntity(gun);
        de.masbw.fob.FobDefense.post(gun);
        List<Husk> husks = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Husk z = EntityType.HUSK.create(sl);
            z.moveTo(c.x - 2 + i * 2, gy, c.z + 26, 180f, 0f);
            z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
            z.setHealth(1000);
            z.setNoAi(true);
            z.setPersistenceRequired();
            sl.addFreshEntity(z);
            husks.add(z);
        }
        int[] tick = {0};
        h.onEachTick(() -> {
            if (tick[0]++ < 20) return;
            if (tick[0] % de.masbw.fob.FobDefense.FEED == 0) de.masbw.fob.FobDefense.feedGuns(sl);
            if (tick[0] != 220) return;
            float hurt = 0;
            for (Husk z : husks) hurt += 1000 - z.getHealth();
            long gone = stone.stream().filter(p -> !sl.getBlockState(p).is(Blocks.STONE)).count();
            MaSbw.LOG.info("HPJ-11 ohne Geländeschaden: {} Blocktreffer abgefangen, {} Schaden an den Zielen, {} Steine weg",
                    GentleShells.caught, hurt, gone);
            try {
                h.assertTrue(hurt > 0, "die Ziele haben keinen Schaden genommen");
                h.assertTrue(gone == 0, gone + " Steinblöcke zerstört");
            } finally {
                gun.discard();
                husks.forEach(Husk::discard);
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) sl.setChunkForced(cx + x, cz + z, false);
                de.masbw.fob.FobDefense.reset();
            }
            h.succeed();
        });
    }

    /** Ein Soldat mit einer Waffe, deren Paket fehlt (Warzone bis 0.28.1), bekommt eine vorhandene der Rolle. */
    @GameTest(template = "range", timeoutTicks = 200, batch = "hpj")
    public static void soldierSwapsMissingGun(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        var s = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, CombatGameTests.at(h, 2, 2), java.util.UUID.randomUUID());
        var stale = TaczGuns.create("ak47", 1f);
        com.tacz.guns.api.item.IGun.getIGunOrNull(stale).setGunId(stale, new ResourceLocation("wz", "gibt_es_nicht"));
        s.setItemSlot(EquipmentSlot.MAINHAND, stale);
        h.assertTrue(TaczGuns.missing(s.getMainHandItem()), "die Testwaffe gilt nicht als fehlend");
        h.succeedWhen(() -> {
            h.assertTrue(TaczGuns.isGun(s.getMainHandItem()) && !TaczGuns.missing(s.getMainHandItem()),
                    "noch keine vorhandene Waffe in der Hand");
            s.discard();
        });
    }

    /**
     * Die Basis ist explosionsfest: TNT mitten in der Basis und eine SBW-Kanonengranate (ohne HPJ-11 in der Nähe), die
     * in eine Steinmauer einschlägt, lassen alle Blöcke stehen; draußen vor der Basis sprengt dasselbe TNT ein Loch.
     */
    @GameTest(template = "range", timeoutTicks = 200, batch = "hpj")
    public static void baseIsBlastProof(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0)).offset(-5400, 0, 4600);
        var forced = SiloGameTests.forceChunks(h, Vec3.atCenterOf(home.offset(80, 0, 80)), 8);
        List<BlockPos> inside = new ArrayList<>(), outside = new ArrayList<>();
        h.startSequence().thenIdle(5).thenExecute(() -> {
            BlockPos at = new BlockPos(home.getX(), sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, home.getX(), home.getZ()), home.getZ());
            Object[] old = de.masbw.fob.FobManager.pretendBase(sl, at, at.getY() - 1);
            try {
                BlockPos mid = at.offset(70, 0, 80), far = at.offset(-120, 0, -120);
                h.assertTrue(de.masbw.fob.FobPeace.inBase(sl, mid) && !de.masbw.fob.FobPeace.inBase(sl, far), "Testorte liegen falsch");
                for (BlockPos c : List.of(mid, far))
                    for (int x = -4; x <= 4; x++)
                        for (int z = -4; z <= 6; z++)
                            for (int y = -2; y <= 4; y++) {
                                BlockPos p = c.offset(x, y, z);
                                boolean solid = y < 0 || z == 6;
                                sl.setBlockAndUpdate(p, solid ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
                                if (solid) (c == mid ? inside : outside).add(p);
                            }
                de.masbw.fob.FobBlastProof.restored = 0;
                de.masbw.fob.FobBlastProof.spared = 0;
                for (BlockPos c : List.of(mid, far))
                    sl.explode(null, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 4f, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
                // Kanonengranate auf die Mauer in der Basis, von Hand getickt (die Basis gilt nur in diesem Tick)
                var shell = new com.atsuishio.superbwarfare.entity.projectile.SmallCannonShellEntity(
                        (EntityType<com.atsuishio.superbwarfare.entity.projectile.SmallCannonShellEntity>)
                                net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(new ResourceLocation("superbwarfare:small_cannon_shell")), sl);
                shell.setPos(mid.getX() + 0.5, mid.getY() + 1.5, mid.getZ() + 3.5);
                shell.setDeltaMovement(0, 0, 2);
                shell.setExplosionDamage(5);
                shell.setExplosionRadius(2);
                sl.addFreshEntity(shell);
                for (int i = 0; i < 10 && shell.isAlive(); i++) shell.tick();
            } finally {
                de.masbw.fob.FobManager.restoreBase(sl, old);
            }
        }).thenIdle(2).thenExecute(() -> {
            long goneIn = inside.stream().filter(p -> !sl.getBlockState(p).is(Blocks.STONE)).count();
            long goneOut = outside.stream().filter(p -> !sl.getBlockState(p).is(Blocks.STONE)).count();
            MaSbw.LOG.info("Basis explosionsfest: {} Sprengblöcke verschont, {} Blöcke zurückgesetzt, drinnen {} weg, draußen {} weg",
                    de.masbw.fob.FobBlastProof.spared, de.masbw.fob.FobBlastProof.restored, goneIn, goneOut);
            SiloGameTests.unforce(h, forced);
            h.assertTrue(goneOut > 0, "draußen hat das TNT nichts gesprengt (Test taugt nicht)");
            h.assertTrue(goneIn == 0, goneIn + " Steinblöcke in der Basis zerstört");
        }).thenSucceed();
    }
}
