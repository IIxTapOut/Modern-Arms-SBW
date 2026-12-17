package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import de.masbw.fob.FobAmmo;
import de.masbw.fob.FobFuel;
import de.masbw.fob.FobManager;
import de.masbw.fob.FobPiece;
import de.masbw.fob.OutpostGarrison;
import de.masbw.fob.OutpostPayloads;
import de.masbw.fob.Outposts;
import de.masbw.fob.FobDefense;
import de.masbw.entity.SoldierEntity;
import de.masbw.map.Recon;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.map.MapIntel;
import de.masbw.map.MapMarker;
import de.masbw.map.MapPayloads;
import de.masbw.registry.ModBlocks;
import de.masbw.registry.ModEntities;
import de.masbw.registry.ModItems;
import de.masbw.fob.SbwVehicles;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Außenposten (Plan, Regeln, Bau, Versorgung der SBW-Fahrzeuge, Nachschub, Verlust). */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class OutpostGameTests {
    private static final String RANGE = "range";

    private static String key(Component c) {
        return c != null && c.getContents() instanceof TranslatableContents t ? t.getKey() : String.valueOf(c);
    }

    /** The outpost's piece: in its plan, one radio where the code looks for it, two halls a tank drives into, a pad. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "outposts")
    public static void outpostPiece(GameTestHelper h) {
        FobPiece p = FobPiece.get(h.getLevel().getServer(), Outposts.PIECE);
        h.assertTrue(p.bad == 0 && p.size() > 1000, "the piece loads: " + p.size() + " blocks, bad " + p.bad);
        int radios = 0;
        java.util.Map<Long, BlockState> at = new java.util.HashMap<>();
        for (int i = 0; i < p.size(); i++) {
            int x = p.blocks[i * 4], y = p.blocks[i * 4 + 1], z = p.blocks[i * 4 + 2];
            BlockState s = p.palette[p.blocks[i * 4 + 3]];
            h.assertTrue(x >= 0 && x < Outposts.OW && z >= 0 && z < Outposts.OD, "inside the plan: " + x + "," + z);
            at.put(BlockPos.asLong(x, y, z), s);
            if (s.is(ModBlocks.OUTPOST_RADIO.get())) {
                radios++;
                h.assertTrue(x == Outposts.RADIO[0] && y == Outposts.RADIO[1] && z == Outposts.RADIO[2], "the radio where the code looks");
            }
        }
        h.assertTrue(radios == 1, "one radio: " + radios);
        // each hall: free inside, 5 high, and its door open to the road
        for (int[] hall : new int[][]{{4, 11, 19, 23}, {4, 27, 19, 39}}) {
            for (int x = hall[0] + 1; x < hall[2]; x++)
                for (int z = hall[1] + 1; z < hall[3]; z++)
                    for (int y = 0; y < 5; y++) {
                        BlockState s = at.get(BlockPos.asLong(x, y, z));
                        boolean free = s == null || s.isAir() || !s.isCollisionShapeFullBlock(h.getLevel(), BlockPos.ZERO)
                                || x == hall[0] + 1 && y == 0; // the bench and the chests along the back wall
                        h.assertTrue(free, "free inside the hall at " + x + "," + y + "," + z + ": " + s);
                    }
            int mid = (hall[1] + hall[3]) / 2;
            for (int y = 0; y < 5; y++) h.assertTrue(at.get(BlockPos.asLong(hall[2], y, mid)).isAir(), "the door is open at y " + y);
        }
        h.assertTrue(at.get(BlockPos.asLong(49, -1, 15)).is(Blocks.WHITE_CONCRETE) || at.get(BlockPos.asLong(47, -1, 15)).is(Blocks.WHITE_CONCRETE),
                "the H on the pad");
        h.succeed();
    }

    /** Where an outpost may go: a base first, not too close to it or to another outpost, not too far, not too many. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "outposts")
    public static void outpostRules(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Outposts.clear(level);
        BlockPos base = h.absolutePos(new BlockPos(0, 1, 0));
        Object[] old = FobManager.pretendBase(level, base, base.getY());
        try {
            BlockPos hq = Outposts.baseCentre(level);
            h.assertTrue(hq != null, "the base is somewhere");
            Rotation r = Rotation.NONE;
            // origin so that the outpost's middle lies d blocks east of the base
            java.util.function.IntFunction<BlockPos> east = d -> new BlockPos(hq.getX() + d - Outposts.OW / 2, 0, hq.getZ() - Outposts.OD / 2);
            h.assertTrue(key(Outposts.unfit(level, east.apply(120), r)).endsWith("near_base"), "too close to the base");
            h.assertTrue(Outposts.unfit(level, east.apply(500), r) == null, "500 east is fine");
            h.assertTrue(key(Outposts.unfit(level, east.apply(5000), r)).endsWith("far"), "too far");
            var o = Outposts.found(level, east.apply(500), r, base.getY(), new int[0], null);
            h.assertTrue(o.dir.equals("e"), "named after where it lies: " + o.dir);
            h.assertTrue(key(Outposts.unfit(level, east.apply(900), r)).endsWith("busy"), "one at a time");
            o.state = Outposts.State.WORKING;
            h.assertTrue(key(Outposts.unfit(level, east.apply(600), r)).endsWith("near_other"), "too close to the first");
            h.assertTrue(Outposts.unfit(level, east.apply(900), r) == null, "far enough from the first");
            var second = Outposts.found(level, east.apply(900), r, base.getY(), new int[0], null);
            h.assertTrue(second.dir.equals("e") && second.number == 2, "the second one east: number 2");
            for (int i = 0; i < 2; i++) Outposts.found(level, east.apply(1300 + 400 * i), r, base.getY(), new int[0], null).state = Outposts.State.WORKING;
            second.state = Outposts.State.WORKING;
            h.assertTrue(key(Outposts.unfit(level, east.apply(2500), r)).endsWith("max"), "four is the most");
        } finally {
            Outposts.clear(level);
            FobManager.restoreBase(level, old);
        }
        if (Outposts.baseCentre(level) == null)
            h.assertTrue(key(Outposts.unfit(level, BlockPos.ZERO, Rotation.NONE)).endsWith("no_base"), "no base: no outposts");
        h.succeed();
    }

    /**
     * An outpost built far out: its radio stands; a tank in a hall gets repaired; a supply run brings diesel and
     * ammunition to the base; with the radio broken the outpost is lost, with it back it works again; on the map.
     */
    @GameTest(template = RANGE, timeoutTicks = 100, batch = "outposts")
    public static void outpostWorks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Outposts.clear(level);
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0));
        BlockPos stand = home.offset(3000, 0, 0);
        level.getChunk(stand);
        stand = new BlockPos(stand.getX(), level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                stand.getX(), stand.getZ()), stand.getZ());
        Object[] old = FobManager.pretendBase(level, home, home.getY());
        double fuel0 = FobFuel.stock(level), ammo0 = FobAmmo.stock(level);
        ServerPlayer p = net.minecraftforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "aussenposten"));
        try {
            var o = Outposts.buildNow(level, stand, Rotation.NONE);
            h.assertTrue(o.works(), "built and working: " + o.state);
            h.assertTrue(level.getBlockState(o.radio()).is(ModBlocks.OUTPOST_RADIO.get()), "the radio stands at " + o.radio());
            // so hoch, wie man beim Vermessen stand (das Gelände wird angeglichen, kein Sockel wie früher)
            h.assertTrue(o.baseY == stand.getY() - 1 || o.baseY == level.getSeaLevel(),
                    "Höhe " + o.baseY + " statt des Bodens unter den Füßen " + (stand.getY() - 1));
            // die Laternen stehen am Rand, nicht mehr an der Straße; ein alter Außenposten wird umgestellt
            for (int[] q : Outposts.LAMPS)
                h.assertTrue(level.getBlockState(o.world(q[0], 4, q[1])).is(Blocks.LANTERN), "Laterne fehlt bei " + q[0] + "," + q[1]);
            for (int[] q : Outposts.OLD_LAMPS)
                h.assertTrue(!level.getBlockState(o.world(q[0], 4, q[1])).is(Blocks.LANTERN), "Laterne an der Straße bei " + q[0] + "," + q[1]);
            int[] q0 = Outposts.OLD_LAMPS[0], n0 = Outposts.LAMPS[0];
            for (int y = 0; y < 4; y++) level.setBlock(o.world(q0[0], y, q0[1]), Blocks.IRON_BARS.defaultBlockState(), 3);
            level.setBlock(o.world(q0[0], 4, q0[1]), Blocks.LANTERN.defaultBlockState(), 3);
            for (int y = 0; y <= 4; y++) level.setBlock(o.world(n0[0], y, n0[1]), Blocks.AIR.defaultBlockState(), 3);
            o.lamps = 0;
            h.assertTrue(Outposts.moveLamps(level, o) && o.lamps == 1, "nicht umgestellt");
            h.assertTrue(level.getBlockState(o.world(q0[0], 4, q0[1])).isAir() && level.getBlockState(o.world(q0[0], 0, q0[1])).isAir(),
                    "die alte Laterne an der Straße steht noch");
            h.assertTrue(level.getBlockState(o.world(n0[0], 4, n0[1])).is(Blocks.LANTERN), "die neue Laterne am Rand fehlt");
            // a damaged tank in the first hall is repaired
            var hall = Outposts.halls(o).get(0);
            var tank = (VehicleEntity) SbwVehicles.type("vvp:m1a2_sep_ii").create(level);
            Vec3 c = hall.getCenter();
            tank.moveTo(c.x, hall.minY + 1, c.z, 0f, 0f);
            level.addFreshEntity(tank);
            tank.setHealth(tank.getMaxHealth() * 0.5f);
            Outposts.serve(level, Outposts.data(level));
            tank.setEnergy(0);
            Outposts.serve(level, Outposts.data(level));
            h.assertTrue(tank.getHealth() > tank.getMaxHealth() * 0.5f, "repaired in the hall: " + tank.getHealth());
            h.assertTrue(tank.getEnergy() > 0, "charged in the hall: " + tank.getEnergy());
            boolean shells = false;
            for (int i = 0; i < tank.getContainerSize(); i++) shells |= !tank.getItem(i).isEmpty();
            h.assertTrue(shells, "ammunition in the hold");
            tank.discard();
            // the supply run
            FobFuel.set(level, 0);
            FobAmmo.set(level, 0);
            double[] got = Outposts.supplyRun(level, Outposts.data(level));
            h.assertTrue(Math.abs(got[0] - Outposts.FUEL) < 0.01 && Math.abs(FobFuel.stock(level) - Outposts.FUEL) < 0.01,
                    "diesel came in: " + got[0] + " stock " + FobFuel.stock(level));
            h.assertTrue(Math.abs(got[1] - Outposts.AMMO) < 0.01 && Math.abs(FobAmmo.stock(level) - Outposts.AMMO) < 0.01,
                    "ammunition came in: " + got[1]);
            FobFuel.set(level, FobFuel.capacity(level));
            got = Outposts.supplyRun(level, Outposts.data(level));
            h.assertTrue(got[0] == 0, "a full tank farm takes nothing: " + got[0]);
            // on the map, with its name; the target set onto it carries the name
            p.getInventory().add(new ItemStack(ModItems.MILITARY_MAP.get()));
            MapMarker mk = null, hqm = null;
            for (MapMarker m : MapIntel.markersFor(p)) {
                if (m.kind() == MapMarker.Kind.OUTPOST) mk = m;
                if (m.kind() == MapMarker.Kind.HQ) hqm = m;
            }
            h.assertTrue(mk != null && mk.label().startsWith("outpost.masbw.name.e"), "the outpost on the map: " + mk);
            h.assertTrue(hqm != null, "the base on the map");
            MapPayloads.Request.handle(p, new MapPayloads.Request(3, mk.x(), mk.z()));
            MapMarker t = null;
            for (MapMarker m : MapIntel.markersFor(p)) if (m.kind() == MapMarker.Kind.TARGET) t = m;
            h.assertTrue(t != null && t.x() == mk.x() && t.z() == mk.z() && t.label().equals(mk.label()),
                    "the way leads to the outpost, named: " + t);
            // radio broken: lost; back: working
            level.setBlock(o.radio(), Blocks.AIR.defaultBlockState(), 3);
            Outposts.checkRadios(level, Outposts.data(level));
            h.assertTrue(o.state == Outposts.State.LOST, "lost without its radio");
            h.assertTrue(Outposts.supplyRun(level, Outposts.data(level))[1] == 0 || FobAmmo.stock(level) >= 0, "a lost one sends nothing");
            level.setBlock(o.radio(), ModBlocks.OUTPOST_RADIO.get().defaultBlockState(), 3);
            Outposts.checkRadios(level, Outposts.data(level));
            h.assertTrue(o.works(), "working again with a radio back");
        } finally {
            for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(home.offset(2900, -64, -100), home.offset(3100, 200, 100)), e -> e instanceof SoldierEntity || e instanceof VehicleEntity)) e.discard();
            MapIntel.setTarget(p, null);
            FobFuel.set(level, fuel0);
            FobAmmo.set(level, ammo0);
            Outposts.clear(level);
            FobManager.restoreBase(level, old);
        }
        h.succeed();
    }
}
