package de.masbw.devtest;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.MaSbw;
import de.masbw.fob.FobManager;
import de.masbw.fob.FobPiece;
import de.masbw.fob.FobPlan;
import de.masbw.fob.FobServices;
import de.masbw.fob.SbwKits;
import de.masbw.fob.SbwVehicles;
import de.masbw.fob.VehicleWorkshop;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Die Basis mit SBW: Plan und Gebäude laden, jedes SBW-Fahrzeug findet seinen Platz, Bausätze und Versorgung wirken. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class FobGameTests {
    /** Jedes Stück jeder Stufe liest sich mit bekannten Blockzuständen; Gebäude mit echten Kosten und bekannten Vorstufen. */
    @GameTest(template = "range", timeoutTicks = 20, batch = "fob_plan")
    public static void fobPlanAndPiecesLoad(GameTestHelper h) {
        var server = h.getLevel().getServer();
        FobPlan plan = FobPlan.get(server);
        h.assertTrue(plan.zones.containsKey("core") && plan.zones.containsKey("airfield_v2"), "Zonen im Plan");
        h.assertTrue(plan.stages.containsKey("found") && !plan.stages.get("found").isEmpty(), "Gründungsstufe");
        for (var stage : plan.stages.values()) {
            for (String entry : stage) {
                String name = entry.contains("@") ? entry.substring(0, entry.indexOf('@')) : entry;
                FobPiece p = FobPiece.get(server, name);
                h.assertTrue(p.size() > 0, name + " hat Blöcke");
                h.assertTrue(p.bad == 0, name + " hat " + p.bad + " unbekannte Blockzustände");
            }
        }
        for (FobPlan.Building b : plan.buildings) {
            for (String r : b.requires()) h.assertTrue(plan.stages.containsKey(r), b.id() + " braucht unbekanntes " + r);
            if (b.planned()) continue;
            h.assertTrue(plan.stages.containsKey(b.id()) && !plan.stages.get(b.id()).isEmpty(), b.id() + " hat Stücke");
            for (var c : b.cost().entrySet()) {
                var item = BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation(c.getKey()));
                h.assertTrue(item != net.minecraft.world.item.Items.AIR && c.getValue() > 0, b.id() + " kostet " + c.getKey());
            }
        }
        h.succeed();
    }

    /** Feste Blöcke (in Kniehöhe oder Kopfhöhe) eines Stücks, als Plan-Koordinaten x,z. */
    private static java.util.Set<Long> solid(FobPiece p) {
        java.util.Set<Long> out = new java.util.HashSet<>();
        for (int i = 0; i < p.blocks.length; i += 4)
            if ((p.blocks[i + 1] == 0 || p.blocks[i + 1] == 1) && p.palette[p.blocks[i + 3]].blocksMotion())
                out.add(((long) p.blocks[i] << 32) | (p.blocks[i + 2] & 0xffffffffL));
        return out;
    }

    /**
     * Die Hauptstraße hinter dem Tor ist frei (keine Schikane mehr: Panzer müssen durch), und zur Tür des Gefechtsstands
     * kommt man von der Straße aus zu Fuß (früher stand die Splitterschutzwand direkt hinter der Lücke im HESCO-Wall).
     */
    @GameTest(template = "range", timeoutTicks = 20, batch = "fob_plan")
    public static void roadAndHqDoorAreOpen(GameTestHelper h) {
        var server = h.getLevel().getServer();
        FobPlan plan = FobPlan.get(server);
        var ecp = solid(FobPiece.get(server, "core_ecp"));
        for (int x = plan.gateX - 3; x <= plan.gateX + 3; x++)
            for (int z = 0; z <= 16; z++)
                h.assertFalse(ecp.contains(((long) x << 32) | z), "Hindernis auf der Hauptstraße bei " + x + "," + z);
        var hq = solid(FobPiece.get(server, "hq_1"));
        int[] r = plan.plots.get("hq");
        int x0 = r[0] - 2, z0 = r[1] - 2, x1 = r[2] + 2, z1 = r[3] + 2;
        // Breitensuche von der Straße vor dem Hof (Westen) bis vor die Tür (Westwand des Gebäudes, x0+5, z0+10)
        int sx = r[0] - 1, sz = r[1] + 10, tx = r[0] + 4, tz = r[1] + 10;
        java.util.Set<Long> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
        q.add(new int[]{sx, sz});
        seen.add(((long) sx << 32) | sz);
        boolean found = false;
        while (!q.isEmpty() && !found) {
            int[] c = q.poll();
            if (c[0] == tx && c[1] == tz) found = true;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c[0] + d[0], z = c[1] + d[1];
                long k = ((long) x << 32) | (z & 0xffffffffL);
                if (x < x0 || z < z0 || x > x1 || z > z1 || hq.contains(k) || !seen.add(k)) continue;
                q.add(new int[]{x, z});
            }
        }
        h.assertTrue(found, "Weg zur Tür des Gefechtsstands");
        h.succeed();
    }

    /**
     * Die Basis kommt auf die Höhe, auf der man beim Vermessen steht, auch wenn das weit unter dem Meeresspiegel liegt
     * (flache Welt: Boden bei -61, Meeresspiegel 63). Früher wurde sie auf Meereshöhe gehoben: ein riesiges Plateau.
     */
    @GameTest(template = "range", timeoutTicks = 100, batch = "fob_height")
    public static void baseSitsWhereYouStand(GameTestHelper h) {
        var sl = h.getLevel();
        // die flache Testwelt hat Dörfer: liegt eins mit Brunnen oder Feldern im Kern, kommt die Basis zu Recht auf
        // Meereshöhe. Darum eine trockene Stelle suchen (höchstens vier Versuche, je 1500 Blöcke weiter)
        for (int tryNo = 0; tryNo < 4; tryNo++) {
            BlockPos stand = h.absolutePos(new BlockPos(4, 1, 6)).offset(-6000, 0, tryNo * 1500);
            for (int x = -12; x <= 12; x++)
                for (int z = -12; z <= 12; z++) sl.getChunk((stand.getX() >> 4) + x, (stand.getZ() >> 4) + z);
            int ground = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, stand.getX(), stand.getZ()) - 1;
            double[] r = de.masbw.fob.FobManager.testSurvey(sl, new BlockPos(stand.getX(), ground + 1, stand.getZ()));
            if (r[1] > 0) continue;
            h.assertTrue(ground < sl.getSeaLevel() - 10, "Testgelände liegt tief: Boden " + ground + ", Meer " + sl.getSeaLevel());
            h.assertTrue((int) r[0] == ground, "Basis auf Höhe " + (int) r[0] + ", Boden " + ground);
            h.succeed();
            return;
        }
        h.fail("keine trockene Stelle gefunden");
    }

    /**
     * Jedes SBW-Fahrzeug aus den Bauplänen: wo es in der voll ausgebauten Basis Platz hat (Halle, Abstellplatz,
     * Fahrzeugpark, Landeplatz, Hangar, große Abstellfläche) – oder dass es verladen kommt. Schreibt die Tabelle ins Log.
     * Alle Kampf- und Schützenpanzer passen in die Halle, alle Hubschrauber auf die Landeplätze, A-10 und Ju 87 in einen Hangar.
     */
    @GameTest(template = "range", timeoutTicks = 20, batch = "fob_fit")
    public static void sbwVehiclesFitTheBase(GameTestHelper h) {
        var sl = h.getLevel();
        FobPlan plan = FobPlan.get(sl.getServer());
        String[] names = {"Abstellplatz", "Halle", "Landeplatz", "Hangar", "Große Fläche", "Fahrzeugpark"};
        StringBuilder log = new StringBuilder("\nSBW-PLATZ id laenge breite hoehe rotor -> platz\n");
        List<String> problems = new ArrayList<>();
        for (var r : SbwVehicles.recipes(sl)) {
            EntityType<?> t = SbwVehicles.resultType(r);
            var size = SbwVehicles.size(sl, t);
            String where = "verladen";
            boolean anywhere = false;
            for (String kind : new String[]{"ground", "rotor", "fixed"}) {
                if (VehicleWorkshop.builds(kind, r)) anywhere = true;
                if (!VehicleWorkshop.builds(kind, r) || VehicleWorkshop.crated(r)) continue;
                List<VehicleWorkshop.Spot> spots = new ArrayList<>();
                switch (kind) {
                    case "ground" -> {
                        spots.addAll(VehicleWorkshop.planSpots(plan, "motor_pool_2"));
                        spots.addAll(VehicleWorkshop.planSpots(plan, "vehicle_park_1"));
                    }
                    case "rotor" -> spots.addAll(VehicleWorkshop.planSpots(plan, "helipads_1"));
                    default -> spots.addAll(VehicleWorkshop.planSpots(plan, "airfield_1"));
                }
                for (var s : spots) if (s.fits(size)) {
                    where = names[s.kind()];
                    break;
                }
            }
            String id = SbwVehicles.id(t);
            if (!anywhere) where = "nicht im Terminal";
            log.append(String.format(Locale.ROOT, "SBW-PLATZ %s %.1f %.1f %.1f %.1f -> %s%n", id, size.length(), size.width(), size.height(), size.rotor(), where));
            var k = SbwVehicles.kindOf(t);
            boolean armour = k == com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType.APC
                    || (k == com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType.TANK && size.length() < 14);
            if (!anywhere) continue;
            if (armour && !where.equals("Halle")) problems.add(id + " passt nicht in die Halle (" + where + ")");
            if (SbwVehicles.helicopter(t) && !where.equals("Landeplatz")) problems.add(id + " passt auf keinen Landeplatz");
            if ((id.equals("a_10a") || id.equals("ju_87")) && !where.equals("Hangar")) problems.add(id + " passt in keinen Hangar");
        }
        // alle Fahrzeugarten, die es gibt: welche ohne Bauplan sind
        var withRecipe = new java.util.HashSet<EntityType<?>>();
        for (var r : SbwVehicles.recipes(sl)) withRecipe.add(SbwVehicles.resultType(r));
        for (var t : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
            if (withRecipe.contains(t) || de.masbw.compat.Hidden.vehicle(t)) continue;
            if (!(t.create(sl) instanceof VehicleEntity v)) continue;
            v.discard();
            var size = SbwVehicles.size(sl, t);
            log.append(String.format(Locale.ROOT, "OHNE-REZEPT %s %s %.1f %.1f %.1f%n", net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(t),
                    SbwVehicles.kindOf(t), size.length(), size.width(), size.height()));
        }
        MaSbw.LOG.info(log.toString());
        h.assertTrue(problems.isEmpty(), String.join("; ", problems));
        h.succeed();
    }

    /**
     * Ein Fahrzeug, das dort steht, wo ein Gebäude hinkommt, steckt danach nicht in der Wand: Es fährt in eine freie
     * Bucht seiner Halle (Fahrzeughalle Stufe 1, Pickup mitten in der Hallenwand).
     */
    @GameTest(template = "range", timeoutTicks = 100, batch = "fob_rehouse")
    public static void vehiclesLeaveNewBuildings(GameTestHelper h) {
        var sl = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(0, 1, 0)).offset(4800, 0, -5200);
        for (int x = -2; x <= 14; x++) for (int z = -2; z <= 8; z++) sl.getChunk((o.getX() >> 4) + x, (o.getZ() >> 4) + z);
        int ground = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, o.getX(), o.getZ()) - 1;
        Object[] old = de.masbw.fob.FobManager.pretendBase(sl, new BlockPos(o.getX(), ground, o.getZ()), ground);
        boolean had = de.masbw.fob.FobManager.pretendStage(sl, "motor_pool_1", false);
        VehicleEntity v = null;
        try {
            FobPlan plan = FobPlan.get(sl.getServer());
            // ein Block der Hallenwand: fest, auf Bodenhöhe, mit festen Nachbarn links und rechts
            FobPiece piece = FobPiece.get(sl.getServer(), "motor_pool_1");
            java.util.Map<Long, Boolean> solidAt = new java.util.HashMap<>();
            for (int i = 0; i < piece.blocks.length; i += 4)
                if (piece.blocks[i + 1] == 1 && piece.palette[piece.blocks[i + 3]].isSolid()) solidAt.put(key(piece.blocks[i], 1, piece.blocks[i + 2]), true);
            int[] wall = null;
            for (int i = 0; i < piece.blocks.length && wall == null; i += 4) {
                int x = piece.blocks[i], z = piece.blocks[i + 2];
                if (piece.blocks[i + 1] == 1 && solidAt.containsKey(key(x, 1, z)) && solidAt.containsKey(key(x - 2, 1, z)) && solidAt.containsKey(key(x + 2, 1, z)))
                    wall = new int[]{x, z};
            }
            h.assertTrue(wall != null, "eine Hallenwand im Plan");
            BlockPos w = de.masbw.fob.FobManager.world(sl, wall[0], 0, wall[1]);
            v = (VehicleEntity) SbwVehicles.type("sodayo_pick_up").create(sl);
            v.moveTo(w.getX() + 0.5, ground + 1, w.getZ() + 0.5, 0f, 0f);
            sl.addFreshEntity(v);
            de.masbw.fob.FobManager.buildNow(sl, "motor_pool_1");
            h.assertTrue(de.masbw.fob.FobManager.stages(sl).contains("motor_pool_1"), "die Halle steht");
            h.assertTrue(!VehicleWorkshop.stuck(sl, v), "der Pickup steckt nicht in der Wand: " + v.position() + ", Wand bei " + w);
            boolean inBay = false;
            for (var s : VehicleWorkshop.spots(sl, VehicleWorkshop.facility(sl, "motor"))) if (s.holds(v) && s.kind() == 1) inBay = true;
            h.assertTrue(inBay, "der Pickup steht in einer Hallenbucht: " + v.position());
        } finally {
            if (v != null) v.discard();
            de.masbw.fob.FobManager.pretendStage(sl, "motor_pool_1", had);
            de.masbw.fob.FobManager.restoreBase(sl, old);
        }
        h.succeed();
    }

    /**
     * Flugfeld-Terminals: jeder Hangar und jede große Abstellfläche hat ein eigenes Terminal, auf den großen Flächen steht
     * nichts (kein Block über dem Boden), das Hangar-Terminal bietet A-10 und Ju 87 an, das an der großen Fläche nur, was
     * in keinen Hangar passt, der Tower alles.
     */
    @GameTest(template = "range", timeoutTicks = 20, batch = "fob_plan")
    public static void airfieldTerminalsPerSpot(GameTestHelper h) {
        var sl = h.getLevel();
        FobPlan plan = FobPlan.get(sl.getServer());
        List<String> problems = new ArrayList<>();
        for (String stage : new String[]{"airfield_1", "airfield_2"}) {
            FobPiece piece = FobPiece.get(sl.getServer(), stage);
            List<int[]> terminals = new ArrayList<>();
            List<net.minecraft.world.phys.AABB> solid = new ArrayList<>();
            for (int i = 0; i < piece.blocks.length; i += 4) {
                var st = piece.palette[piece.blocks[i + 3]];
                if (st.getBlock() instanceof de.masbw.fob.VehicleTerminalBlock) terminals.add(new int[]{piece.blocks[i], piece.blocks[i + 2]});
                var shape = st.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
                if (piece.blocks[i + 1] >= 0 && !shape.isEmpty()) solid.add(shape.bounds().move(piece.blocks[i], piece.blocks[i + 1], piece.blocks[i + 2]));
            }
            for (int[] sp : plan.spots.getOrDefault(stage, List.of())) {
                if (sp[7] != 3 && sp[7] != 4) continue;
                var box = new net.minecraft.world.phys.AABB(sp[0], 0, sp[1], sp[2] + 1, 12, sp[3] + 1);
                long own = terminals.stream().filter(t -> box.inflate(2, 0, 2).contains(t[0] + 0.5, 0.5, t[1] + 0.5)).count();
                if (own != 1) problems.add(stage + ": Platz " + sp[0] + "," + sp[1] + " hat " + own + " Terminals");
                if (sp[7] == 4) solid.stream().filter(box::intersects).findFirst()
                        .ifPresent(b -> problems.add(stage + ": auf der großen Fläche " + sp[0] + "," + sp[1] + " steht etwas bei " + b));
            }
        }
        // was die Terminals anbieten (in einer vorgetäuschten Basis, ohne Blöcke)
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0));
        Object[] old = de.masbw.fob.FobManager.pretendBase(sl, home, home.getY());
        boolean had = de.masbw.fob.FobManager.pretendStage(sl, "airfield_1", true);
        try {
            var f = VehicleWorkshop.facility(sl, "air");
            var a10 = SbwVehicles.type("a_10a");
            var ju87 = SbwVehicles.type("ju_87");
            int[] hg = plan.spots.get("airfield_1").stream().filter(x -> x[7] == 3).findFirst().orElseThrow();
            int[] st = plan.spots.get("airfield_1").stream().filter(x -> x[7] == 4).findFirst().orElseThrow();
            var hangarSpot = VehicleWorkshop.homeSpot(sl, f, de.masbw.fob.FobManager.world(sl, hg[0] + 3, 0, hg[1]));
            var standSpot = VehicleWorkshop.homeSpot(sl, f, de.masbw.fob.FobManager.world(sl, st[2] + 1, 0, (st[1] + st[3]) / 2));
            var towerSpot = VehicleWorkshop.homeSpot(sl, f, de.masbw.fob.FobManager.world(sl, 84, 0, 93));   // Terminal im Tower
            h.assertTrue(hangarSpot != null && hangarSpot.kind() == 3, "das Hangar-Terminal gehört zum Hangar");
            h.assertTrue(standSpot != null && standSpot.kind() == 4, "das Terminal am Rand gehört zur großen Fläche");
            h.assertTrue(towerSpot == null, "das Tower-Terminal gehört zu keinem Platz");
            h.assertTrue(VehicleWorkshop.offersAt(sl, f, hangarSpot, a10) && VehicleWorkshop.offersAt(sl, f, hangarSpot, ju87), "Hangar: A-10 und Ju 87");
            h.assertTrue(!VehicleWorkshop.offersAt(sl, f, standSpot, a10) && !VehicleWorkshop.offersAt(sl, f, standSpot, ju87), "große Fläche: nicht A-10 und Ju 87");
            h.assertTrue(VehicleWorkshop.offersAt(sl, f, null, a10), "Tower: alles");
        } finally {
            de.masbw.fob.FobManager.pretendStage(sl, "airfield_1", had);
            de.masbw.fob.FobManager.restoreBase(sl, old);
        }
        h.assertTrue(problems.isEmpty(), String.join("; ", problems));
        h.succeed();
    }

    /**
     * Die Verteidigung: Jede Stellung hat festen Boden unter dem Platz ihres Schützen oder Geschützes und darüber Luft
     * (HPJ-11: 3 x 3 x 3 frei), die Stellungen vor dem Zaun liegen in einer Zone, die ihre Stufe einebnet, und die
     * Flugabwehr steht innerhalb des Lagers.
     */
    @GameTest(template = "range", timeoutTicks = 20, batch = "fob_plan")
    public static void defencesStandRight(GameTestHelper h) {
        var server = h.getLevel().getServer();
        FobPlan plan = FobPlan.get(server);
        List<String> problems = new ArrayList<>();
        for (FobPlan.Defense df : plan.defenses) {
            FobPiece piece = FobPiece.get(server, df.stage());
            java.util.Map<Long, net.minecraft.world.level.block.state.BlockState> at = new java.util.HashMap<>();
            for (int i = 0; i < piece.blocks.length; i += 4)
                at.put(key(piece.blocks[i], piece.blocks[i + 1], piece.blocks[i + 2]), piece.palette[piece.blocks[i + 3]]);
            int x = df.pos()[0], y = df.pos()[1], z = df.pos()[2];
            var below = at.get(key(x, y - 1, z));
            if (below == null || !below.isSolid()) problems.add(df.id() + ": kein Boden unter " + x + "," + y + "," + z + " (" + below + ")");
            int r = df.type().equals("defense_cram") || df.type().equals("defense_sam") ? 1 : 0;
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                    for (int dy = 0; dy <= (r == 1 ? 2 : 1); dy++) {
                        var st = at.get(key(x + dx, y + dy, z + dz));
                        if (st != null && !st.isAir()) problems.add(df.id() + ": " + st.getBlock().getDescriptionId() + " im Platz bei " + (x + dx) + "," + (y + dy) + "," + (z + dz));
                    }
            // draußen (vor dem Plan) nur in einer Zone, die die Stufe einebnet
            var b = plan.building(df.stage());
            boolean inCore = x >= 0 && z >= 0;
            if (!inCore) {
                boolean covered = false;
                for (String zn : b == null ? new String[0] : b.level().split(",")) {
                    int[] zr = plan.zones.get(zn.trim());
                    if (zr != null && x - 3 >= zr[0] && x + 3 < zr[2] && z - 3 >= zr[1] && z + 3 < zr[3]) covered = true;
                }
                if (!covered) problems.add(df.id() + ": draußen ohne eingeebnete Zone");
            }
            if (df.type().equals("defense_cram") || df.type().equals("defense_sam")) {
                int[] core = plan.zones.get("core");
                if (x < core[0] + 4 || x > core[2] - 4 || z < 5 || z > core[3] - 4) problems.add(df.id() + ": Flugabwehr nicht im Lager");
            }
        }
        h.assertTrue(problems.isEmpty(), String.join("; ", problems));
        h.succeed();
    }

    /**
     * Der Zaun des Flugfelds bleibt ganz, egal ob Fahrzeugpark und Ostbereich vor oder nach ihm gebaut werden: Kein
     * anderes Stück legt Stacheldraht oder sonst etwas dorthin, wo das Flugfeld Maschendraht hat (früher lief die
     * Drahtrolle der Anbauten quer durch die Verbindungszäune und riss unten eine Lücke).
     */
    @GameTest(template = "range", timeoutTicks = 20, batch = "fob_plan")
    public static void airfieldFenceStaysWhole(GameTestHelper h) {
        var server = h.getLevel().getServer();
        List<String> problems = new ArrayList<>();
        for (String field : new String[]{"airfield_1", "airfield_2"}) {
            FobPiece af = FobPiece.get(server, field);
            java.util.Set<Long> fence = new java.util.HashSet<>();
            for (int i = 0; i < af.blocks.length; i += 4)
                if (af.palette[af.blocks[i + 3]].getBlock() instanceof de.masbw.fob.ChainLinkFenceBlock)
                    fence.add(key(af.blocks[i], af.blocks[i + 1], af.blocks[i + 2]));
            h.assertTrue(fence.size() > 500, field + ": Zaun gefunden (" + fence.size() + ")");
            for (String other : new String[]{"vehicle_park_1", "range_1", "refinery_1", "factory_1", "silo_1", "helipads_1", "helipads_2"}) {
                FobPiece p = FobPiece.get(server, other);
                for (int i = 0; i < p.blocks.length; i += 4) {
                    var st = p.palette[p.blocks[i + 3]];
                    if (st.isAir() || st.getBlock() instanceof de.masbw.fob.ChainLinkFenceBlock) continue;
                    if (fence.contains(key(p.blocks[i], p.blocks[i + 1], p.blocks[i + 2])))
                        problems.add(other + " legt " + st.getBlock().getDescriptionId() + " in den Zaun von " + field + " bei "
                                + p.blocks[i] + "," + p.blocks[i + 1] + "," + p.blocks[i + 2]);
                }
            }
        }
        h.assertTrue(problems.isEmpty(), String.join("; ", problems));
        h.succeed();
    }

    /**
     * Zaun flicken und Nachbesserung, an einer Basis weit abseits (alles in einem Tick, danach wieder ausgetragen):
     * Fehlen nach dem Gründen zwölf Stücke Maschendraht, setzt der nächste fertige Bau sie wieder. Eine alte Basis
     * (ohne Nachbesserung 1) bekommt das Schild des Gefechtsstands über die Tür, die T-Wände davor verschwinden.
     */
    @GameTest(template = "range", timeoutTicks = 200, batch = "fob_fix")
    public static void fenceAndSignsAreMended(GameTestHelper h) {
        var sl = h.getLevel();
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0)).offset(-5200, 0, 4400);
        var forced = SiloGameTests.forceChunks(h, Vec3.atCenterOf(home.offset(95, 0, 40)), 7);
        h.startSequence().thenIdle(5).thenExecute(() -> {
            BlockPos at = new BlockPos(home.getX(), sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    home.getX(), home.getZ()), home.getZ());
            Object[] old = FobManager.pretendBase(sl, at, at.getY() - 1);
            var stagesBefore = new ArrayList<>(FobManager.testStages(sl));
            for (String st : stagesBefore) FobManager.pretendStage(sl, st, false);
            try {
                FobManager.buildNowComplete(sl, "found");
                FobManager.pretendStage(sl, "found", true);
                h.assertTrue(FobManager.fenceGaps(sl) == 0, "nach dem Gründen ganz: " + FobManager.fenceGaps(sl) + " " + FobManager.testFenceReport(sl).stream().limit(6).toList());
                // zwölf Stücke Maschendraht weg
                FobPiece per = FobPiece.get(sl.getServer(), "core_perimeter");
                int cut = 0;
                for (int i = 0; i < per.blocks.length && cut < 12; i += 4)
                    if (per.palette[per.blocks[i + 3]].getBlock() instanceof de.masbw.fob.ChainLinkFenceBlock && per.blocks[i + 1] == 0) {
                        sl.setBlock(FobManager.world(sl, per.blocks[i], per.blocks[i + 1], per.blocks[i + 2]),
                                net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                        cut++;
                    }
                h.assertTrue(FobManager.fenceGaps(sl) == 12, "Lücken: " + FobManager.fenceGaps(sl));
                FobManager.buildNowComplete(sl, "defense_cram_1");
                h.assertTrue(FobManager.fenceGaps(sl) == 0, "nach dem nächsten Bau geflickt: " + FobManager.fenceGaps(sl));
                // alte Basis: T-Wand vor der Tür, ohne Nachbesserung
                BlockPos tw = FobManager.world(sl, 104, 1, 50), sign = FobManager.world(sl, 105, 2, 50);
                FobManager.pretendStage(sl, "fix_1", false);
                sl.setBlock(tw, de.masbw.registry.ModBlocks.T_WALL.get().defaultBlockState(), 2);
                sl.setBlock(sign, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                FobManager.testApplyFixes(sl);
                h.assertTrue(FobManager.testStages(sl).contains("fix_1"), "Nachbesserung eingetragen");
                h.assertTrue(sl.getBlockState(tw).isAir(), "T-Wand weg: " + sl.getBlockState(tw));
                h.assertTrue(sl.getBlockState(sign).getBlock() instanceof net.minecraft.world.level.block.WallSignBlock,
                        "Schild über der Tür: " + sl.getBlockState(sign));
                h.assertTrue(sl.getBlockState(sign.below(2)).getBlock() instanceof net.minecraft.world.level.block.DoorBlock
                        || sl.getBlockState(sign.offset(1, -2, 0)).getBlock() instanceof net.minecraft.world.level.block.DoorBlock,
                        "darunter die Tür");
            } finally {
                for (String st : new ArrayList<>(FobManager.testStages(sl))) FobManager.pretendStage(sl, st, false);
                for (String st : stagesBefore) FobManager.pretendStage(sl, st, true);
                FobManager.restoreBase(sl, old);
                SiloGameTests.unforce(h, forced);
            }
        }).thenSucceed();
    }

    private static long key(int x, int y, int z) {
        return ((long) x << 40) ^ ((long) (y & 0xff) << 32) ^ (z & 0xffffffffL);
    }

    /**
     * Jedes Flugzeug hat seinen Platz: Was in einen Hangar passt, rollt in einen Hangar (ohne an etwas darin zu stoßen),
     * die großen (C-130, AC-130, B-2) auf eine große Abstellfläche; keins kommt nur verladen (gerechnet wie beim
     * Bauen am Terminal, mit den Blöcken des Flugfeld-Stücks).
     */
    @GameTest(template = "range", timeoutTicks = 20, batch = "fob_plan")
    public static void aircraftRollIntoTheHangar(GameTestHelper h) {
        var sl = h.getLevel();
        FobPlan plan = FobPlan.get(sl.getServer());
        List<String> problems = new ArrayList<>();
        for (String stage : new String[]{"airfield_1", "airfield_2"}) {
            FobPiece piece = FobPiece.get(sl.getServer(), stage);
            List<net.minecraft.world.phys.AABB> solid = new ArrayList<>();
            for (int i = 0; i < piece.blocks.length; i += 4) {
                var shape = piece.palette[piece.blocks[i + 3]].getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
                if (!shape.isEmpty()) solid.add(shape.bounds().move(piece.blocks[i], piece.blocks[i + 1], piece.blocks[i + 2]));
            }
            for (var r : SbwVehicles.recipes(sl)) {
                if (!VehicleWorkshop.builds("fixed", r)) continue;
                EntityType<?> t = SbwVehicles.resultType(r);
                var size = SbwVehicles.size(sl, t);
                String where = null;
                for (int[] s : plan.spots.getOrDefault(stage, List.of())) {
                    int kind = s[7];
                    // der Platz wie in VehicleWorkshop.spots, in Plankoordinaten
                    var spot = new VehicleWorkshop.Spot(new net.minecraft.world.phys.AABB(s[0], 0, s[1], s[2] + 1, s[6] > 0 ? 7 : 16, s[3] + 1),
                            0f, new Vec3(s[4], 0, s[5]).normalize(), s[5] != 0 ? s[3] - s[1] + 1 : s[2] - s[0] + 1,
                            s[5] != 0 ? s[2] - s[0] + 1 : s[3] - s[1] + 1, s[6] > 0 ? s[6] / 10.0 : 0, kind, 0);
                    if (!spot.fits(size)) continue;
                    var room = VehicleWorkshop.room(spot, VehicleWorkshop.placeOn(spot, size), size);
                    var hit = solid.stream().filter(room::intersects).findFirst();
                    if (hit.isPresent()) {
                        if (kind == 3) problems.add(stage + ": " + SbwVehicles.id(t) + " stößt im Hangar bei " + s[0] + "," + s[1] + " an " + hit.get());
                        continue;
                    }
                    where = kind == 3 ? "Hangar" : "Art " + kind;
                    break;
                }
                boolean hangarSize = false;
                for (int[] sp : plan.spots.getOrDefault(stage, List.of()))
                    if (sp[7] == 3 && size.reach() <= sp[3] - sp[1] + 1 - 0.1 && size.span() <= sp[2] - sp[0] + 1 - 0.1 && size.height() <= sp[6] / 10.0)
                        hangarSize = true;
                if (where == null) problems.add(stage + ": " + SbwVehicles.id(t) + " hat keinen Platz (" + size + ")");
                else if (hangarSize && !"Hangar".equals(where)) problems.add(stage + ": " + SbwVehicles.id(t) + " kommt auf " + where + " statt in den Hangar");
            }
        }
        h.assertTrue(problems.isEmpty(), String.join("; ", problems));
        h.succeed();
    }

    /** Bausätze: Zusatzpanzerung gibt mehr Hülle, Reaktivpanzerung weniger Schaden je Treffer; was das Fahrzeug selbst kann (Täuschkörper), bleibt. */
    @GameTest(template = "range", timeoutTicks = 40, batch = "fob_kits")
    public static void kitsChangeTheVehicle(GameTestHelper h) {
        var sl = h.getLevel();
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 6)));
        EntityType<?> t = SbwVehicles.type("superbwarfare:bradley");
        VehicleEntity a = (VehicleEntity) t.create(sl), b = (VehicleEntity) t.create(sl);
        a.moveTo(at.x, at.y, at.z);
        b.moveTo(at.x, at.y + 8, at.z);
        sl.addFreshEntity(a);
        sl.addFreshEntity(b);
        float base = a.getMaxHealth();
        h.runAtTickTime(2, () -> {
            SbwKits.fit(a, SbwKits.Kit.APPLIQUE);
            h.assertTrue(Math.abs(a.getMaxHealth() - base * 1.25f) < 1f, "Zusatzpanzerung: " + base + " -> " + a.getMaxHealth());
            h.assertTrue(a.getHealth() > base * 1.2f, "volle Hülle bleibt voll: " + a.getHealth());
            SbwKits.fit(a, SbwKits.Kit.FIELD_REPAIR);
            SbwKits.fit(a, SbwKits.Kit.ERA);
            h.assertTrue(a.hasDecoy() == b.hasDecoy(), "Täuschkörper wie ab Werk: " + a.hasDecoy());
            h.assertFalse(SbwKits.Kit.SMOKE.fits(t) || SbwKits.Kit.FLARES.fits(t), "keine Täuschkörper-Bausätze mehr");
            float ha = a.getHealth(), hb = b.getHealth();
            // SBW nimmt Schaden ohne Verursacher nicht an: ein Wüstenzombie als Werfer
            var husk = EntityType.HUSK.create(sl);
            var src = sl.damageSources().explosion(husk, husk);
            a.hurt(src, 40f);
            b.hurt(src, 40f);
            float da = ha - a.getHealth(), db = hb - b.getHealth();
            h.assertTrue(db > 0 && da < db * 0.9f, "Reaktivpanzerung: Schaden " + da + " statt " + db);
            h.assertTrue(SbwKits.fitted(a).size() == 3, "drei Bausätze gemerkt");
            // der M1A2 SEP II hat ab Werk Nebelwerfer: alle Bausätze lassen sie ihm
            VehicleEntity m = (VehicleEntity) SbwVehicles.type("vvp:m1a2_sep_ii").create(sl);
            m.moveTo(at.x + 12, at.y, at.z);
            sl.addFreshEntity(m);
            boolean own = m.hasDecoy();
            for (SbwKits.Kit k : SbwKits.Kit.values()) if (k.fits(m.getType())) SbwKits.fit(m, k);
            h.assertTrue(own && m.hasDecoy(), "M1A2 SEP II behält seine Nebelwerfer: " + own + " -> " + m.hasDecoy());
            h.succeed();
        });
    }

    /**
     * Die Bauliste der Halle: keine Boote, Schiffsgeschütze und Geschütztürme, nicht Pautina und LAV-150; Kampf- und
     * Radpanzer, Pickups und Lkw schon. Der BTR-4 der Söldnerangriffe ist ein echtes Fahrzeug.
     */
    @GameTest(template = "range", timeoutTicks = 20, batch = "fob_list")
    public static void workshopListIsTidy(GameTestHelper h) {
        var sl = h.getLevel();
        java.util.Set<String> ground = new java.util.HashSet<>();
        for (var r : SbwVehicles.recipes(sl))
            if (de.masbw.fob.VehicleWorkshop.builds("ground", r)) ground.add(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(SbwVehicles.resultType(r)).toString());
        for (String gone : new String[]{"superbwarfare:mk_42", "superbwarfare:mle_1934", "superbwarfare:bl_132", "superbwarfare:tiny_speedboat",
                "superbwarfare:speedboat", "superbwarfare:hpj_11", "vvp:pautina", "superbwarfare:lav_150"})
            h.assertTrue(!ground.contains(gone), gone + " steht noch in der Halle");
        for (String keep : new String[]{"vvp:t90_m", "vvp:btr_4", "superbwarfare:bradley", "superbwarfare:sodayo_pick_up", "vvp:ural"})
            h.assertTrue(ground.contains(keep), keep + " fehlt in der Halle: " + ground);
        h.assertTrue(SbwVehicles.type(de.masbw.fob.FobAttacks.MRAP) != null, "Fahrzeug der Söldner: " + de.masbw.fob.FobAttacks.MRAP);
        h.succeed();
    }

    /** Der M1A1 Abrams von AshVehicle kostet so viel wie die anderen Kampfpanzer (nicht 50 Stahlblöcke), ein Bauplan je Fahrzeug. */
    @GameTest(template = "range", timeoutTicks = 20, batch = "fob_parts")
    public static void abramsCostsLikeOtherTanks(GameTestHelper h) {
        var sl = h.getLevel();
        var abrams = de.masbw.fob.SbwVehicles.type("ashvehicle:m1a1abrams");
        if (abrams == null) {
            h.succeed(); // ohne AshVehicle nichts zu prüfen
            return;
        }
        java.util.Set<Object> seen = new java.util.HashSet<>();
        int steel = -1;
        for (var r : de.masbw.fob.SbwVehicles.recipes(sl)) {
            var t = de.masbw.fob.SbwVehicles.resultType(r);
            h.assertTrue(seen.add(t), "zwei Baupläne für " + t);
            if (t != abrams) continue;
            steel = 0;
            for (var c : de.masbw.fob.VehicleWorkshop.costOf(r))
                for (var st : c.ingredient().getItems())
                    if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getPath().equals("steel_block")) {
                        steel += c.n();
                        break;
                    }
        }
        h.assertTrue(steel >= 0 && steel <= 5, "M1A1 braucht " + steel + " Stahlblöcke");
        h.succeed();
    }

    /**
     * Survival: Jedes Bauteil jedes Fahrzeugs, das die Terminals anbieten, lässt sich an Werkbank, Ofen, Hochofen oder
     * Schmiedetisch herstellen, oder es ist ein Vanilla-Gegenstand. (Die Triebwerksfans von AshVehicle gab es nur am
     * SBW-Montagetisch; dafür gibt es eigene Werkbank-Rezepte.)
     */
    @GameTest(template = "range", timeoutTicks = 20, batch = "fob_parts")
    public static void everyVehiclePartCanBeMade(GameTestHelper h) {
        var sl = h.getLevel();
        var ra = sl.registryAccess();
        java.util.Set<net.minecraft.world.item.Item> makeable = new java.util.HashSet<>();
        for (var r : sl.getRecipeManager().getRecipes()) {
            var type = r.getType();
            if (type == net.minecraft.world.item.crafting.RecipeType.CRAFTING || type == net.minecraft.world.item.crafting.RecipeType.SMELTING
                    || type == net.minecraft.world.item.crafting.RecipeType.BLASTING || type == net.minecraft.world.item.crafting.RecipeType.SMITHING)
                makeable.add(r.getResultItem(ra).getItem());
        }
        java.util.List<String> missing = new java.util.ArrayList<>();
        for (var r : de.masbw.fob.SbwVehicles.recipes(sl)) {
            boolean offered = false;
            for (String kind : new String[]{"ground", "rotor", "fixed"}) offered |= de.masbw.fob.VehicleWorkshop.builds(kind, r);
            if (!offered) continue;
            var type = de.masbw.fob.SbwVehicles.resultType(r);
            for (var c : de.masbw.fob.VehicleWorkshop.costOf(r)) {
                boolean ok = false;
                for (var st : c.ingredient().getItems()) {
                    var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem());
                    if ("minecraft".equals(id.getNamespace()) || makeable.contains(st.getItem())) ok = true;
                }
                if (!ok) {
                    var items = c.ingredient().getItems();
                    missing.add(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type) + " braucht "
                            + (items.length == 0 ? "?" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(items[0].getItem())));
                }
            }
        }
        h.assertTrue(missing.isEmpty(), "nicht herstellbar: " + String.join(", ", new java.util.TreeSet<>(missing)));
        h.succeed();
    }

    /**
     * Kampfpanzer ohne Netherit: Für das schwere Waffenmodul gibt es neben dem SBW-Rezept (10 Netherit, 4 Schmiedevorlagen
     * über das legendäre Materialpaket) ein eigenes mit Hartmetall und dem epischen Materialpaket.
     */
    @GameTest(template = "range", timeoutTicks = 20, batch = "fob_recipes")
    public static void heavyModuleWithoutNetherite(GameTestHelper h) {
        var sl = h.getLevel();
        var module = de.masbw.fob.SbwSupplies.sbw("heavy_armament_module");
        var bad = java.util.Set.of(net.minecraft.world.item.Items.NETHERITE_INGOT, de.masbw.fob.SbwSupplies.sbw("legendary_material_pack"));
        boolean ok = false;
        for (var r : sl.getRecipeManager().getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING)) {
            if (r.getResultItem(sl.registryAccess()).getItem() != module) continue;
            boolean clean = true;
            for (var ing : r.getIngredients()) for (var st : ing.getItems()) if (bad.contains(st.getItem())) clean = false;
            ok |= clean;
        }
        h.assertTrue(ok, "ein Rezept ohne Netherit");
        h.succeed();
    }

    /**
     * AshVehicle in der Basis: Jedes Fahrzeug mit Bauplan baut ein Terminal (Halle, Landeplätze oder Flugfeld; das
     * Schlauchboot nicht, Boote baut die Basis nicht), die Versorgung repariert, lädt die Energie und legt Munition für
     * jede Waffe in den Laderaum (außer der ausgeblendeten Atombombe), und die Bausätze lassen sich einbauen. Ein
     * Fahrzeug nach dem anderen, weit weg von den anderen Tests.
     */
    @GameTest(template = "range", timeoutTicks = 400, batch = "fob_ash")
    public static void ashVehiclesWorkWithTheBase(GameTestHelper h) {
        var sl = h.getLevel();
        List<com.atsuishio.superbwarfare.recipe.vehicle.VehicleAssemblingRecipe> ash = new ArrayList<>();
        for (var r : SbwVehicles.recipes(sl)) {
            EntityType<?> t = SbwVehicles.resultType(r);
            if (t != null && net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(t).getNamespace().equals("ashvehicle")) ash.add(r);
        }
        h.assertTrue(ash.size() >= 35, "AshVehicle ist geladen: " + ash.size() + " Baupläne");
        Vec3 c = CombatGameTests.at(h, 4, 0).add(5200, 0, 5200);
        var forced = SiloGameTests.forceChunks(h, c, 3);
        int y = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(c.x), (int) Math.floor(c.z));
        List<String> problems = new ArrayList<>();
        double oldAmmo = de.masbw.fob.FobAmmo.stock(sl), oldFuel = de.masbw.fob.FobFuel.stock(sl);
        int[] i = {0};
        VehicleEntity[] cur = {null};
        h.onEachTick(() -> {
            if (cur[0] != null) {
                VehicleEntity v = cur[0];
                String id = SbwVehicles.id(v.getType());
                de.masbw.fob.FobAmmo.set(sl, 100000);
                de.masbw.fob.FobFuel.set(sl, 100000);
                v.setHealth(v.getMaxHealth() * 0.5f);
                float hurt = v.getHealth();
                if (v.getMaxEnergy() > 0 && v.getEnergyStorage() != null) v.setEnergy(0);
                for (int k = 0; k < 20; k++) FobServices.service(v, List.of("repair", "fuel", "arm"));
                if (v.getHealth() <= hurt) problems.add(id + ": nicht repariert");
                if (v.getMaxEnergy() > 0 && v.getEnergyStorage() != null && v.getEnergy() <= 0) problems.add(id + ": keine Energie");
                for (var d : v.getGunDataMap().values()) {
                    var cs = d.get(com.atsuishio.superbwarfare.data.gun.GunProp.AMMO_CONSUMER);
                    if (cs == null) continue;
                    for (var cn : cs) {
                        boolean player = cn.getType() == com.atsuishio.superbwarfare.data.gun.AmmoConsumer.AmmoConsumeType.PLAYER_AMMO;
                        var st = cn.stack();
                        if (!player && (st == null || st.isEmpty())) continue;
                        if (!player && de.masbw.compat.Hidden.item(st.getItem())) continue;
                        if (cn.count(d, v) <= 0) problems.add(id + ": ohne Munition " + cn.getAmmo());
                    }
                }
                int kits = 0;
                for (SbwKits.Kit k : SbwKits.Kit.values()) {
                    if (!k.fits(v.getType())) continue;
                    try {
                        SbwKits.fit(v, k);
                        kits++;
                    } catch (RuntimeException e) {
                        problems.add(id + ": Bausatz " + k.id() + " " + e);
                    }
                }
                if (kits == 0 || SbwKits.fitted(v).size() != kits) problems.add(id + ": Bausätze " + SbwKits.fitted(v).size() + "/" + kits);
                v.discard();
                cur[0] = null;
                return;
            }
            if (i[0] >= ash.size()) {
                de.masbw.fob.FobAmmo.set(sl, oldAmmo);
                de.masbw.fob.FobFuel.set(sl, oldFuel);
                SiloGameTests.unforce(h, forced);
                h.assertTrue(problems.isEmpty(), String.join("; ", problems));
                h.succeed();
                return;
            }
            var r = ash.get(i[0]++);
            EntityType<?> t = SbwVehicles.resultType(r);
            String id = SbwVehicles.id(t);
            boolean built = false;
            for (String kind : new String[]{"ground", "rotor", "fixed"}) built |= VehicleWorkshop.builds(kind, r);
            if (!built && !id.equals("rubber_boat")) problems.add(id + ": baut kein Terminal");
            if (!(t.create(sl) instanceof VehicleEntity v)) {
                problems.add(id + ": kein Fahrzeug");
                return;
            }
            v.moveTo(c.x, y + 1, c.z, 0f, 0f);
            sl.addFreshEntity(v);
            cur[0] = v;
        });
    }

    /** Aufmunitionieren füllt jede Munitionssorte, auch das MG mit Gewehrmunition ("@RifleAmmo", M1A2) und schwerer Munition. */
    @GameTest(template = "range", timeoutTicks = 40, batch = "fob_arm")
    public static void serviceArmsEveryGun(GameTestHelper h) {
        var sl = h.getLevel();
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 6)));
        List<VehicleEntity> vs = new ArrayList<>();
        for (String id : new String[]{"superbwarfare:ztz_99a", "vvp:btr_4", "superbwarfare:bradley"}) {
            VehicleEntity v = (VehicleEntity) SbwVehicles.type(id).create(sl);
            v.moveTo(at.x + vs.size() * 12, at.y, at.z);
            sl.addFreshEntity(v);
            vs.add(v);
        }
        h.runAtTickTime(2, () -> {
            double old = de.masbw.fob.FobAmmo.stock(sl);
            de.masbw.fob.FobAmmo.set(sl, 100000);
            try {
                List<String> empty = new ArrayList<>();
                int mg = 0;
                for (VehicleEntity v : vs) {
                    for (int i = 0; i < 20; i++) FobServices.service(v, List.of("arm"));
                    for (var d : v.getGunDataMap().values()) {
                        var cs = d.get(com.atsuishio.superbwarfare.data.gun.GunProp.AMMO_CONSUMER);
                        if (cs == null) continue;
                        for (var c : cs) {
                            boolean player = c.getType() == com.atsuishio.superbwarfare.data.gun.AmmoConsumer.AmmoConsumeType.PLAYER_AMMO;
                            if (!player && (c.stack() == null || c.stack().isEmpty())) continue;
                            if (player) mg++;
                            if (c.count(d, v) <= 0) empty.add(SbwVehicles.id(v.getType()) + ":" + c.getAmmo());
                        }
                    }
                }
                h.assertTrue(mg >= 2, "MGs mit Gewehr- oder schwerer Munition gefunden: " + mg);
                h.assertTrue(empty.isEmpty(), "ohne Munition geblieben: " + empty);
                // voll heißt: nach Kaliber deutlich mehr als 4 Schuss (Bradley: Kanone, MG, TOW)
                VehicleEntity br = vs.get(2);
                for (int i = 0; i < 20; i++) FobServices.service(br, List.of("arm"));
                StringBuilder seen = new StringBuilder();
                for (var l : FobServices.loads(br)) {
                    int have = l.perItem() == 1 ? FobServices.count(br, l.ammo()) : l.consumer().count(l.gun(), br);
                    String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(l.ammo().getItem()).getPath();
                    seen.append(id).append('=').append(have).append('/').append(l.want()).append(' ');
                    h.assertTrue(have >= l.want(), "nicht voll: " + seen);
                    if (id.contains("missile")) h.assertTrue(have >= 8, "zu wenig Flugkörper: " + seen);
                    else h.assertTrue(have >= 40, "zu wenig Schuss: " + seen);
                }
                com.mojang.logging.LogUtils.getLogger().info("Bradley aufmunitioniert: {}", seen);
            } finally {
                de.masbw.fob.FobAmmo.set(sl, old);
            }
            h.succeed();
        });
    }

    /** Versorgung: ein beschädigtes SBW-Fahrzeug wird repariert, Munition landet im Laderaum. */
    @GameTest(template = "range", timeoutTicks = 40, batch = "fob_service")
    public static void serviceRepairsAndLoads(GameTestHelper h) {
        var sl = h.getLevel();
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 6)));
        VehicleEntity v = (VehicleEntity) SbwVehicles.type("superbwarfare:bradley").create(sl);
        v.moveTo(at.x, at.y, at.z);
        sl.addFreshEntity(v);
        h.runAtTickTime(2, () -> {
            v.setHealth(v.getMaxHealth() * 0.5f);
            float before = v.getHealth();
            FobServices.service(v, List.of("repair"));
            h.assertTrue(v.getHealth() > before, "repariert: " + before + " -> " + v.getHealth());
            var ammo = net.minecraft.world.item.ItemStack.EMPTY;
            for (var d : v.getGunDataMap().values()) {
                var st = d.selectedAmmoConsumer(d.get(com.atsuishio.superbwarfare.data.gun.GunProp.AMMO_CONSUMER)).stack();
                if (!st.isEmpty()) ammo = st;
            }
            h.assertTrue(!ammo.isEmpty(), "der Bradley hat eine Waffe mit Munition");
            int left = FobServices.insert(v, ammo.copyWithCount(10));
            h.assertTrue(left == 0, "Munition passt in den Laderaum");
            h.succeed();
        });
    }
}
