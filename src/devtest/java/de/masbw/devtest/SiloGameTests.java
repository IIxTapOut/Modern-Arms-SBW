package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.fob.FobPiece;
import de.masbw.fob.FobPlan;
import de.masbw.registry.ModBlocks;
import de.masbw.registry.ModEntities;
import de.masbw.silo.CruiseMissileEntity;
import de.masbw.silo.CruiseStrikes;
import de.masbw.silo.SiloBlockEntity;
import de.masbw.silo.SiloHatchBlockEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.fob.SbwVehicles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Das Raketensilo: sein Platz im Plan, das Schiebetor, ein Start, der Flug und der Gefechtskopf (gegen SBW-Panzer). */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class SiloGameTests {
    private static final String RANGE = "range";

    static java.util.List<net.minecraft.world.level.ChunkPos> forceChunks(GameTestHelper h, Vec3 at, int r) {
        var level = h.getLevel();
        java.util.List<net.minecraft.world.level.ChunkPos> forced = new java.util.ArrayList<>();
        var c = new net.minecraft.world.level.ChunkPos(BlockPos.containing(at));
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++)
                if (level.setChunkForced(c.x + dx, c.z + dz, true)) forced.add(new net.minecraft.world.level.ChunkPos(c.x + dx, c.z + dz));
        return forced;
    }

    static void unforce(GameTestHelper h, java.util.List<net.minecraft.world.level.ChunkPos> forced) {
        for (var cp : forced) h.getLevel().setChunkForced(cp.x, cp.z, false);
    }

    /** The silo in the plan: a building of the east annex after power and the ammo store, its stand right under the door. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "silo_plan")
    public static void siloInThePlan(GameTestHelper h) {
        var server = h.getLevel().getServer();
        FobPlan plan = FobPlan.get(server);
        var b = plan.building("silo_1");
        h.assertTrue(b != null && b.level().equals("east") && b.requires().contains("power_1") && b.requires().contains("ammo_1"),
                "a building of the east annex: " + b);
        FobPiece p = FobPiece.get(server, "silo_1");
        int[] pad = null, drive = null;
        for (int i = 0; i < p.size(); i++) {
            BlockState s = p.palette[p.blocks[i * 4 + 3]];
            int[] at = {p.blocks[i * 4], p.blocks[i * 4 + 1], p.blocks[i * 4 + 2]};
            if (s.is(ModBlocks.SILO_PAD.get())) pad = at;
            if (s.is(ModBlocks.SILO_HATCH.get())) drive = at;
        }
        h.assertTrue(pad != null && drive != null, "stand and drive in the piece");
        // the stand finds its door where the piece put it (plan: facing south = +z)
        h.assertTrue(drive[1] - pad[1] == SiloBlockEntity.DOOR_UP && pad[2] - drive[2] == SiloBlockEntity.DOOR_BACK && pad[0] == drive[0],
                "the door right over the shaft: pad " + java.util.Arrays.toString(pad) + " drive " + java.util.Arrays.toString(drive));
        h.succeed();
    }

    /** The door: shut over the middle, the halves slide apart (the middle clear, the sides covered) and back. */
    @GameTest(template = RANGE, timeoutTicks = 400, batch = "silo_door")
    public static void doorSlidesOpenAndShut(GameTestHelper h) {
        BlockPos drive = new BlockPos(4, 2, 1);
        h.setBlock(drive, ModBlocks.SILO_HATCH.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        var lid = ModBlocks.SILO_LID.get();
        // across = east (+x), the rows south (+z), one up
        BlockPos middle = new BlockPos(4, 3, 6), side = new BlockPos(4 - 6, 3, 6);
        h.startSequence()
                .thenExecuteAfter(3, () -> {
                    h.assertTrue(h.getBlockState(middle).is(lid), "shut over the middle");
                    h.assertTrue(!h.getBlockState(side).is(lid), "nothing out to the side");
                    ((SiloHatchBlockEntity) h.getBlockEntity(drive)).setOpen(true);
                })
                .thenWaitUntil(() -> h.assertTrue(((SiloHatchBlockEntity) h.getBlockEntity(drive)).isOpen(), "open"))
                .thenExecute(() -> {
                    h.assertTrue(!h.getBlockState(middle).is(lid), "the middle is clear");
                    h.assertTrue(h.getBlockState(side).is(lid) && h.getBlockState(side.east(12)).is(lid), "both halves out to the side");
                    ((SiloHatchBlockEntity) h.getBlockEntity(drive)).setOpen(false);
                })
                .thenWaitUntil(() -> h.assertTrue(((SiloHatchBlockEntity) h.getBlockEntity(drive)).isShut(), "shut again"))
                .thenExecute(() -> {
                    h.assertTrue(h.getBlockState(middle).is(lid) && !h.getBlockState(side).is(lid), "back over the middle");
                    h.setBlock(drive, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    h.assertTrue(!h.getBlockState(middle).is(lid), "the door goes with its drive");
                })
                .thenSucceed();
    }

    /**
     * A launch: no missile, no launch; out of range, no launch; then the door opens, the booster lights and the missile
     * climbs out of the shaft; the stand is empty, the door shuts after a while.
     */
    @GameTest(template = RANGE, timeoutTicks = 900, batch = "silo_launch")
    public static void launchSequence(GameTestHelper h) {
        var lvl = h.getLevel();
        de.masbw.fob.FobFuel.set(lvl, 200);
        BlockPos pad = new BlockPos(4, 1, 7);
        h.setBlock(pad, ModBlocks.SILO_PAD.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        BlockPos drive = pad.above(SiloBlockEntity.DOOR_UP).relative(Direction.NORTH, SiloBlockEntity.DOOR_BACK);
        h.setBlock(drive, ModBlocks.SILO_HATCH.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        SiloBlockEntity silo = (SiloBlockEntity) h.getBlockEntity(pad);
        BlockPos abs = h.absolutePos(pad);
        int far = abs.getX() + 400, z = abs.getZ();
        h.startSequence()
                .thenExecuteAfter(2, () -> {
                    h.assertTrue("empty".equals(silo.launch(null, far, z)), "no missile, no launch");
                    h.assertTrue(silo.load() && !silo.load(), "one missile on the stand, not two");
                    h.assertTrue("close".equals(silo.launch(null, abs.getX() + 50, z)), "too close");
                    h.assertTrue("far".equals(silo.launch(null, abs.getX() + 9000, z)), "too far");
                    double before = de.masbw.fob.FobFuel.stock(lvl);
                    h.assertTrue(silo.launch(null, far, z) == null, "launches");
                    if (de.masbw.fob.FobFuel.needed())
                        h.assertTrue(de.masbw.fob.FobFuel.stock(lvl) <= before - SiloBlockEntity.DIESEL + 0.01, "diesel taken");
                    h.assertTrue(silo.phase() == SiloBlockEntity.Phase.OPENING, "the sequence runs");
                })
                .thenWaitUntil(() -> h.assertTrue(silo.phase() == SiloBlockEntity.Phase.AWAY, "lift-off"))
                .thenExecute(() -> {
                    h.assertTrue(!silo.loaded(), "the stand is empty");
                    var m = lvl.getEntitiesOfClass(CruiseMissileEntity.class, new net.minecraft.world.phys.AABB(abs).inflate(8, 40, 8));
                    h.assertTrue(m.size() == 1, "one missile in the air: " + m.size());
                })
                .thenWaitUntil(() -> {
                    var m = lvl.getEntitiesOfClass(CruiseMissileEntity.class, new net.minecraft.world.phys.AABB(abs).inflate(64, 128, 64));
                    h.assertTrue(m.isEmpty() || m.get(0).getY() > abs.getY() + 30, "climbs out");
                })
                .thenWaitUntil(() -> h.assertTrue(silo.phase() == SiloBlockEntity.Phase.IDLE
                        && ((SiloHatchBlockEntity) h.getBlockEntity(drive)).isShut(), "the door shuts again"))
                .thenExecute(() -> {
                    for (var m : lvl.getEntitiesOfClass(CruiseMissileEntity.class, new net.minecraft.world.phys.AABB(abs).inflate(600, 300, 600)))
                        m.discard();
                    h.setBlock(drive, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    de.masbw.fob.FobFuel.set(lvl, 1000);
                })
                .thenSucceed();
    }

    /** A short flight, all of it in sight: up, over and down onto a tank 260 blocks away - which does not survive it. */
    @GameTest(template = RANGE, timeoutTicks = 1200, batch = "silo_flight")
    public static void missileStrikesTarget(GameTestHelper h) {
        var lvl = h.getLevel();
        Vec3 from = h.absoluteVec(new Vec3(4.5, 8, 6.5));
        Vec3 to = from.add(260, 0, 0);
        var forced = forceChunks(h, to, 3);
        // round a real silo the land is loaded as far as the players see; the test world has to be told
        for (int d = 0; d < 260; d += 32) forced.addAll(forceChunks(h, from.add(d, 0, 0), 1));
        int before = CruiseStrikes.impacts;
        int[] off = {0, 9, 24};
        VehicleEntity[] tank = new VehicleEntity[3];
        h.startSequence()
                .thenExecuteAfter(40, () -> {
                    for (int i = 0; i < 3; i++) {
                        int y = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) to.x, (int) to.z + off[i]);
                        tank[i] = (VehicleEntity) SbwVehicles.type("vvp:m1a2_sep_ii").create(lvl);
                        tank[i].moveTo(to.x, y, to.z + off[i], 0f, 0f);
                        lvl.addFreshEntity(tank[i]);
                    }
                    lvl.addFreshEntity(new CruiseMissileEntity(lvl, from, to, null));
                })
                .thenWaitUntil(() -> h.assertTrue(CruiseStrikes.impacts > before, "it came down"))
                .thenExecute(() -> {
                    Vec3 at = CruiseStrikes.lastImpact;
                    h.assertTrue(at != null && at.horizontalDistance() > 0 && Math.hypot(at.x - to.x, at.z - to.z) < 6,
                            "on the target: " + at + " target " + to);
                    h.assertTrue(!tank[0].isAlive() || tank[0].getHealth() < tank[0].getMaxHealth() * 0.2f, "the tank is wrecked: " + tank[0].getHealth());
                    h.assertTrue(!tank[1].isAlive() || tank[1].getHealth() < tank[1].getMaxHealth() * 0.85f,
                            "the one 9 blocks off is hurt badly: " + tank[1].getHealth());
                    h.assertTrue(tank[2].isAlive() && tank[2].getHealth() < tank[2].getMaxHealth(), "the one 24 blocks off is hurt: " + tank[2].getHealth());
                    MaSbw.LOG.info("cruise missile test: tanks left {} {} {}", tank[0].getHealth(), tank[1].getHealth(), tank[2].getHealth());
                    for (VehicleEntity t : tank) if (t.isAlive()) t.discard();
                    unforce(h, forced);
                })
                .thenSucceed();
    }

    /**
     * A long flight with nobody watching: the missile leaves the simulation once it is clear of the silo, is not in the
     * world for the middle of the flight, and comes back to go off on the target 1500 blocks away.
     */
    @GameTest(template = RANGE, timeoutTicks = 4800, batch = "silo_far")
    public static void longFlightOutOfSight(GameTestHelper h) {
        var lvl = h.getLevel();
        Vec3 from = h.absoluteVec(new Vec3(4.5, 8, 6.5));
        Vec3 to = from.add(0, 0, 1500);
        int before = CruiseStrikes.impacts;
        // round a real silo the land is loaded as far as the players see; the test world has to be told
        var forced = new java.util.ArrayList<net.minecraft.world.level.ChunkPos>();
        for (int d = 0; d <= 256; d += 32) forced.addAll(forceChunks(h, from.add(0, 0, d), 1));
        h.startSequence()
                .thenExecuteAfter(40, () -> lvl.addFreshEntity(new CruiseMissileEntity(lvl, from, to, null)))
                .thenWaitUntil(() -> h.assertTrue(CruiseStrikes.pending() == 1, "out of sight"))
                .thenExecute(() -> unforce(h, forced))
                .thenExecute(() -> h.assertTrue(lvl.getEntitiesOfClass(CruiseMissileEntity.class,
                        new net.minecraft.world.phys.AABB(from, from).inflate(600, 400, 600)).isEmpty(), "gone from the world"))
                .thenWaitUntil(() -> {
                    if (CruiseStrikes.impacts > before) return;
                    // not yet: say where things stand, so that a failure here can be told apart (still out of sight,
                    // back in the world but not there yet, or lost)
                    var flying = lvl.getEntitiesOfClass(CruiseMissileEntity.class, new net.minecraft.world.phys.AABB(to, to).inflate(800, 400, 800));
                    h.fail("it came back and went off: pending " + CruiseStrikes.pending() + ", lost on the way " + CruiseStrikes.lostOnTheWay
                            + ", in the world " + flying.size()
                            + (flying.isEmpty() ? "" : " at " + flying.get(0).position() + " moving " + flying.get(0).getDeltaMovement())
                            + ", tick " + lvl.getGameTime());
                })
                .thenExecute(() -> {
                    Vec3 at = CruiseStrikes.lastImpact;
                    h.assertTrue(Math.hypot(at.x - to.x, at.z - to.z) < 8, "on the target: " + at + " target " + to);
                })
                .thenSucceed();
    }

    /** Am Startpult eine Rakete aus den Teilen im Inventar bauen und laden; ohne Teile geht es nicht. */
    @GameTest(template = RANGE, timeoutTicks = 40, batch = "silo_build")
    public static void buildMissileAtConsole(GameTestHelper h) {
        BlockPos pad = new BlockPos(4, 1, 7);
        h.setBlock(pad, ModBlocks.SILO_PAD.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        SiloBlockEntity silo = (SiloBlockEntity) h.getBlockEntity(pad);
        var p = net.minecraftforge.common.util.FakePlayerFactory.get(h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Raketenbauer"));
        p.moveTo(net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(pad.above())));
        h.runAfterDelay(2, () -> {
            de.masbw.silo.SiloPayloads.build(p, silo);
            h.assertTrue(!silo.loaded(), "ohne Teile keine Rakete");
            for (var e : de.masbw.silo.SiloPayloads.MISSILE_COST.entrySet())
                p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                        new net.minecraft.resources.ResourceLocation(e.getKey())), e.getValue()));
            de.masbw.silo.SiloPayloads.build(p, silo);
            h.assertTrue(silo.loaded(), "gebaut und geladen");
            h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.TNT) == 0, "Teile verbraucht");
            h.succeed();
        });
    }
}
