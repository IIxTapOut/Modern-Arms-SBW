package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.combat.TaczGuns;
import de.masbw.entity.MercenaryEntity;
import de.masbw.registry.ModRegistry;
import de.masbw.world.CityLoot;
import de.masbw.world.Sperrzonen;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Sperrzonen, Stadtbeute, Zombies gegen alle. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class WorldGameTests {
    private static final String RANGE = "range";

    /** Eine Sperrzone um die Teststrecke, die am Ende wieder verschwindet. */
    private static Sperrzonen.Zone zoneHere(GameTestHelper h, int r) {
        BlockPos c = h.absolutePos(new BlockPos(4, 1, 6));
        var z = Sperrzonen.Zone.of(c.getX() - r, c.getZ() - r, c.getX() + r, c.getZ() + r);
        Sperrzonen s = Sperrzonen.get(h.getLevel());
        s.zones.add(z);
        return z;
    }

    private static void drop(GameTestHelper h, Sperrzonen.Zone z) {
        Sperrzonen.get(h.getLevel()).zones.remove(z);
    }

    /** In einer Sperrzone gibt es keine Auftragsorte, keine Außenposten und keine Basis. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "world_zone")
    public static void nothingIsBuiltInASperrzone(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos c = h.absolutePos(new BlockPos(4, 1, 6));
        var z = zoneHere(h, 400);
        try {
            var rnd = net.minecraft.util.RandomSource.create(7);
            for (int i = 0; i < 40; i++) {
                BlockPos s = de.masbw.devtest.Access.site(sl, c, rnd, 200, 900);
                h.assertTrue(s == null || !Sperrzonen.blocked(sl, s.getX(), s.getZ(), 0), "Auftragsort in der Sperrzone: " + s);
            }
            h.assertTrue(de.masbw.devtest.Access.site(sl, c, rnd, 0, 300) == null, "ganz in der Sperrzone gibt es keinen Ort");
            h.assertTrue(Sperrzonen.blocked(sl, c.getX() + 399, c.getZ(), 0) && !Sperrzonen.blocked(sl, c.getX() + 401, c.getZ(), 0),
                    "Grenze genau");
            h.assertTrue(Sperrzonen.overlaps(sl, c.getX() + 350, c.getZ(), c.getX() + 500, c.getZ() + 10), "Rechteck ragt hinein");
        } finally {
            drop(h, z);
        }
        h.succeed();
    }

    /** Ein Fass in der Sperrzone bekommt beim ersten Öffnen Stadtbeute, ein zweites Mal nicht; draußen gar nichts. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "world_loot")
    public static void barrelsInTheCityHaveLoot(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        CityLoot.testChance = 1.0;
        BlockPos in = new BlockPos(2, 1, 2), out = new BlockPos(6, 1, 2);
        h.setBlock(in, Blocks.BARREL);
        h.setBlock(out, Blocks.BARREL);
        BlockPos inA = h.absolutePos(in), outA = h.absolutePos(out);
        var z = Sperrzonen.Zone.of(inA.getX() - 1, inA.getZ() - 1, inA.getX() + 1, inA.getZ() + 1);
        Sperrzonen.get(sl).zones.add(z);
        try {
            h.assertTrue(CityLoot.fill(sl, inA, null), "das Fass in der Stadt bekommt etwas");
            h.assertTrue(!CityLoot.fill(sl, inA, null), "nur beim ersten Öffnen");
            h.assertTrue(!CityLoot.fill(sl, outA, null), "draußen nichts");
            var barrel = (BarrelBlockEntity) sl.getBlockEntity(inA);
            int n = 0;
            for (int i = 0; i < barrel.getContainerSize(); i++) if (!barrel.getItem(i).isEmpty()) n++;
            h.assertTrue(n >= 1 && n <= 3, "ein bis drei Funde: " + n);
            // viele Würfe: von allem etwas, auch Patronen und Waffen
            var rnd = net.minecraft.util.RandomSource.create(3);
            int ammo = 0, guns = 0;
            for (int i = 0; i < 400; i++)
                for (ItemStack st : CityLoot.roll(rnd, "city")) {
                    if (TaczGuns.isGun(st)) guns++;
                    if (st.hasTag() && st.getTag().contains("AmmoId")) ammo++;
                }
            h.assertTrue(ammo > 100 && guns > 3, "Patronen " + ammo + ", Waffen " + guns);
        } finally {
            Sperrzonen.get(sl).zones.remove(z);
            CityLoot.testChance = null;
        }
        h.succeed();
    }

    /**
     * Jedes Thema kennt jeden Fund. Schrott (Stahl, Kupfer ...) gibt es in Autos reichlich, Schätze (Diamanten, Netherit,
     * starke Waffen) fast nur in der Megastruktur und in Bibliotheken; in gewöhnlichen Wohnungen keine.
     */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "world_loot")
    public static void scrapAndTreasure(GameTestHelper h) {
        CityLoot.testChance = 1.0;
        try {
            for (var e : CityLoot.THEMES.entrySet())
                h.assertTrue(e.getValue().length == CityLoot.Kind.values().length, "Thema " + e.getKey() + " kennt jeden Fund");
            var rnd = net.minecraft.util.RandomSource.create(7);
            java.util.Map<String, int[]> got = new java.util.HashMap<>();
            var treasure = java.util.Set.of(net.minecraft.world.item.Items.DIAMOND, net.minecraft.world.item.Items.NETHERITE_SCRAP,
                    de.masbw.fob.SbwSupplies.sbw("tungsten_ingot"), de.masbw.fob.SbwSupplies.sbw("cemented_carbide_ingot"));
            for (String theme : new String[]{"car", "mega", "house"}) {
                int[] n = new int[2];
                for (int i = 0; i < 1000; i++)
                    for (ItemStack st : CityLoot.roll(rnd, theme)) {
                        if (st.is(de.masbw.fob.SbwSupplies.sbw("steel_ingot")) || st.is(net.minecraft.world.item.Items.COPPER_INGOT)) n[0]++;
                        if (treasure.contains(st.getItem())) n[1]++;
                    }
                got.put(theme, n);
            }
            h.assertTrue(got.get("car")[0] > 100, "Schrott im Auto: " + got.get("car")[0]);
            h.assertTrue(got.get("mega")[1] > 50, "Schätze in der Megastruktur: " + got.get("mega")[1]);
            h.assertTrue(got.get("house")[1] == 0, "keine Schätze in Wohnungen: " + got.get("house")[1]);
        } finally {
            CityLoot.testChance = null;
        }
        h.succeed();
    }

    /** Die Kisten der Map mit kaputtem Tabellennamen bekommen über die Beutetabelle Stadtbeute (Thema Haus). */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "world_loot")
    public static void mapLootTablesGetCityLoot(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        CityLoot.testChance = 1.0;
        try {
            var table = sl.getServer().getLootData().getLootTable(new ResourceLocation("minecraft", "chests/loot_table_name"));
            int items = 0;
            for (int i = 0; i < 20; i++) {
                LootParams p = new LootParams.Builder(sl).withParameter(LootContextParams.ORIGIN, h.absoluteVec(new Vec3(1, 1, 1)))
                        .create(LootContextParamSets.CHEST);
                items += table.getRandomItems(p).size();
            }
            h.assertTrue(items >= 20, "Stadtbeute aus der Tabelle: " + items);
        } finally {
            CityLoot.testChance = null;
        }
        h.succeed();
    }

    /** Ein Wüstenzombie geht auf einen Söldner los, und der Söldner wehrt sich. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "world_zombie")
    public static void zombiesAndMercenariesFight(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        MercenaryEntity m = ModRegistry.MERCENARY.get().create(sl);
        Vec3 p = CombatGameTests.at(h, 4, 1);
        m.moveTo(p.x, p.y, p.z, 0f, 0f);
        m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(p)), MobSpawnType.MOB_SUMMONED, null, null);
        sl.addFreshEntity(m);
        Zombie z = EntityType.HUSK.create(sl); // Wüstenzombie: verbrennt nicht in der Sonne
        Vec3 q = CombatGameTests.at(h, 4, 10);
        z.moveTo(q.x, q.y, q.z, 180f, 0f);
        sl.addFreshEntity(z);
        h.succeedWhen(() -> h.assertTrue(z.getTarget() == m && (m.getTarget() == z || !z.isAlive()),
                "Zombie greift an (" + z.getTarget() + "), Söldner wehrt sich (" + m.getTarget() + ")"));
    }

    /** Ein Platz weit weg von den anderen Tests (deren Wüstenzombies zählen sonst mit), Chunks geladen. */
    private static BlockPos faraway(GameTestHelper h, int dx) {
        ServerLevel sl = h.getLevel();
        BlockPos c = h.absolutePos(new BlockPos(4, 1, 6)).offset(dx, 0, 3000);
        for (int x = -5; x <= 5; x++)
            for (int z = -5; z <= 5; z++) sl.getChunk((c.getX() >> 4) + x, (c.getZ() >> 4) + z);
        int y = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
        return new BlockPos(c.getX(), y, c.getZ());
    }

    private static void clearOurZombies(ServerLevel sl, BlockPos c) {
        for (Zombie z : sl.getEntitiesOfClass(Zombie.class, new net.minecraft.world.phys.AABB(c).inflate(80, 64, 80),
                z -> z.getTags().contains(de.masbw.world.ZombieSpawns.TAG))) z.discard();
    }

    /** In der Stadt füllt das Addon auf: bis zu 24 Zombies um den Spieler, nie näher als 24 Blöcke. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "world_spawns")
    public static void cityFillsWithZombies(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos c = faraway(h, 0);
        var zone = Sperrzonen.Zone.of(c.getX() - 200, c.getZ() - 200, c.getX() + 200, c.getZ() + 200);
        Sperrzonen.get(sl).zones.add(zone);
        try {
            int made = 0;
            for (int i = 0; i < 20; i++) made += de.masbw.world.ZombieSpawns.populate(sl, c, null);
            var ours = sl.getEntitiesOfClass(Zombie.class, new net.minecraft.world.phys.AABB(c).inflate(60, 64, 60),
                    z -> z.getTags().contains(de.masbw.world.ZombieSpawns.TAG));
            h.assertTrue(made >= 12 && ours.size() >= 12, "Zombies in der Stadt: " + made + " gesetzt, " + ours.size() + " da");
            int all = sl.getEntitiesOfClass(Zombie.class, new net.minecraft.world.phys.AABB(c).inflate(48, 48, 48)).size();
            h.assertTrue(all <= de.masbw.Config.CITY_ZOMBIES.get() + 4, "nicht mehr als die Obergrenze: " + all);
            for (Zombie z : ours) h.assertTrue(z.distanceToSqr(Vec3.atCenterOf(c)) >= 20 * 20, "zu nah: " + z.blockPosition());
        } finally {
            clearOurZombies(sl, c);
            Sperrzonen.get(sl).zones.remove(zone);
        }
        h.succeed();
    }

    /** Draußen kommt ein Rudel (4 bis 7, tagsüber höchstens 4), das gemeinsam weiterzieht. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "world_spawns_wild")
    public static void packsRoamOutside(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos c = faraway(h, 600);
        try {
            // was schon an Zombies von anderen Tests herumsteht, zählt mit
            int have = sl.getEntitiesOfClass(Zombie.class, new net.minecraft.world.phys.AABB(c).inflate(64, 48, 64)).size();
            int room = (sl.isDay() ? de.masbw.Config.WILD_ZOMBIES.get() / 2 : de.masbw.Config.WILD_ZOMBIES.get()) - have;
            int made = de.masbw.world.ZombieSpawns.populate(sl, c, null);
            var ours = sl.getEntitiesOfClass(Zombie.class, new net.minecraft.world.phys.AABB(c).inflate(80, 64, 80),
                    z -> z.getTags().contains(de.masbw.world.ZombieSpawns.TAG));
            h.assertTrue(room <= 0 ? made == 0 : made >= Math.min(4, room) && ours.size() == made, "ein Rudel: " + made + " (Platz für " + room + ")");
            for (Zombie z : ours)
                h.assertTrue(z.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal().getClass().getSimpleName().equals("PackWander")),
                        "Rudel zieht gemeinsam");
        } finally {
            clearOurZombies(sl, c);
        }
        h.succeed();
    }

    /** In der Stadt werden andere Monster beim natürlichen Spawnen meist zu Zombies. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "world_spawns_replace")
    public static void cityReplacesOtherMonsters(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos c = h.absolutePos(new BlockPos(4, 1, 6));
        var zone = zoneHere(h, 200);
        try {
            int cancelled = 0;
            for (int i = 0; i < 40; i++) {
                var sk = EntityType.SKELETON.create(sl);
                var e = new net.minecraftforge.event.entity.living.MobSpawnEvent.FinalizeSpawn(sk, sl, c.getX(), c.getY(), c.getZ(),
                        sl.getCurrentDifficultyAt(c), MobSpawnType.NATURAL, null, null, null);
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(e);
                if (e.isSpawnCancelled()) cancelled++;
                // ein Zombie bleibt ein Zombie
                var z = EntityType.ZOMBIE.create(sl);
                var ez = new net.minecraftforge.event.entity.living.MobSpawnEvent.FinalizeSpawn(z, sl, c.getX(), c.getY(), c.getZ(),
                        sl.getCurrentDifficultyAt(c), MobSpawnType.NATURAL, null, null, null);
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(ez);
                h.assertFalse(ez.isSpawnCancelled(), "Zombies spawnen weiter");
            }
            h.assertTrue(cancelled >= 26 && cancelled < 40, "Skelette ersetzt: " + cancelled + " von 40 (85 %)");
        } finally {
            drop(h, zone);
        }
        h.runAfterDelay(2, () -> {
            clearOurZombies(sl, c);
            h.succeed();
        });
    }

    /** Ein Zombie, der in der Basis zur Welt käme (Horde, Spawn-Ei), steht danach hinter dem Basisrand. */
    @GameTest(template = RANGE, timeoutTicks = 40, batch = "world_horde")
    public static void zombiesBornInTheBaseGoOutside(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos c = h.absolutePos(new BlockPos(4, 1, 6));
        var plan = de.masbw.fob.FobPlan.get(sl.getServer());
        int[] zz = plan.zones.values().iterator().next();
        BlockPos origin = new BlockPos(c.getX() - (zz[0] + zz[2]) / 2, c.getY(), c.getZ() - (zz[1] + zz[3]) / 2);
        Object[] old = de.masbw.fob.FobManager.testBase(sl, origin);
        try {
            h.assertTrue(de.masbw.fob.FobPeace.inBase(sl, c), "die Teststrecke liegt in der Basis");
            Zombie z = EntityType.HUSK.create(sl);
            z.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0f, 0f);
            sl.addFreshEntity(z);
            h.assertFalse(de.masbw.fob.FobPeace.inBase(sl, z.blockPosition()), "Zombie steht draußen: " + z.blockPosition());
            z.discard();
        } finally {
            de.masbw.fob.FobManager.testRestore(sl, old);
        }
        h.succeed();
    }

    /** Ein Schuss lockt Zombies ohne Ziel an: sie laufen zur Stelle des Schützen, weiter entfernte nicht. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "world_shot")
    public static void shotsDrawZombies(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        // abseits der anderen Tests: dort kämpfen Soldaten, und Zombies mit Ziel hören nicht auf Schüsse
        BlockPos c = faraway(h, 1200);
        Zombie shooter = EntityType.HUSK.create(sl), near = EntityType.HUSK.create(sl), far = EntityType.HUSK.create(sl);
        shooter.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0f, 0f);
        near.moveTo(c.getX() + 10.5, c.getY(), c.getZ() + 0.5, 0f, 0f);
        far.moveTo(c.getX() + 60.5, c.getY(), c.getZ() + 0.5, 0f, 0f);
        for (Zombie z : new Zombie[]{shooter, near, far}) {
            z.setOnGround(true);
            sl.addFreshEntity(z);
        }
        shooter.setNoAi(true);
        try {
            int n = de.masbw.world.ShotAlert.alert(sl, shooter, 40);
            var path = near.getNavigation().getPath();
            h.assertTrue(n == 1 && path != null && path.getTarget().closerToCenterThan(shooter.position(), 3),
                    "der nahe Zombie läuft zum Schützen (" + n + "): " + (path == null ? null : path.getTarget()));
            h.assertTrue(far.getNavigation().getPath() == null, "der ferne Zombie hört nichts");
        } finally {
            for (Zombie z : new Zombie[]{shooter, near, far}) z.discard();
        }
        h.succeed();
    }

    /** Keine Baby-Zombies: ein Baby-Zombie kommt als Erwachsener in die Welt. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "world_baby")
    public static void noBabyZombies(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        Zombie z = EntityType.ZOMBIE.create(sl);
        z.setBaby(true);
        Vec3 q = CombatGameTests.at(h, 4, 6);
        z.moveTo(q.x, q.y, q.z, 0f, 0f);
        sl.addFreshEntity(z);
        h.assertFalse(z.isBaby(), "erwachsen");
        z.discard();
        h.succeed();
    }

    /**
     * Plünderer: In der Stadt kommt eine Gruppe von 2–3 mit einfachen Waffen (keine Schrotflinte), wenig Leben und eigenem
     * Namen; solange sie da sind, keine zweite; außerhalb der Stadt keine. Sie greifen Soldaten an.
     */
    @GameTest(template = RANGE, timeoutTicks = 260, batch = "world_looters")
    public static void lootersInTheCity(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos c = faraway(h, 900);
        var zone = Sperrzonen.Zone.of(c.getX() - 200, c.getZ() - 200, c.getX() + 200, c.getZ() + 200);
        java.util.List<de.masbw.entity.MercenaryEntity> made = new java.util.ArrayList<>();
        BlockPos out = faraway(h, 1800);
        h.assertTrue(de.masbw.world.Looters.spawnGroup(sl, out, null).isEmpty(), "draußen keine Plünderer");
        Sperrzonen.get(sl).zones.add(zone);
        // die Chunks ticken lassen, sonst denkt dort niemand
        Runnable unforce = () -> {
            for (int x = -4; x <= 4; x++)
                for (int z = -4; z <= 4; z++) sl.setChunkForced((c.getX() >> 4) + x, (c.getZ() >> 4) + z, false);
        };
        for (int x = -4; x <= 4; x++)
            for (int z = -4; z <= 4; z++) sl.setChunkForced((c.getX() >> 4) + x, (c.getZ() >> 4) + z, true);
        try {
            for (int i = 0; i < 10 && made.isEmpty(); i++) made.addAll(de.masbw.world.Looters.spawnGroup(sl, c, null));
            h.assertTrue(made.size() >= 2 && made.size() <= 3, "eine Gruppe von 2–3: " + made.size());
            for (var m : made) {
                h.assertTrue(m.looter(), "als Plünderer markiert");
                h.assertTrue(m.getMaxHealth() == de.masbw.entity.MercenaryEntity.LOOTER_HEALTH, "18 Leben: " + m.getMaxHealth());
                String gun = de.masbw.combat.TaczGuns.type(m.getMainHandItem());
                h.assertFalse("shotgun".equals(gun), "keine Schrotflinte");
                h.assertTrue(m.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty(), "keine Rüstung");
            }
            h.assertTrue(de.masbw.world.Looters.spawnGroup(sl, c, null).isEmpty(), "keine zweite Gruppe, solange die erste da ist");
            var soldier = de.masbw.entity.SoldierEntity.create(sl, de.masbw.entity.SoldierRole.RIFLEMAN,
                    Vec3.atBottomCenterOf(made.get(0).blockPosition().offset(3, 0, 0)), java.util.UUID.randomUUID());
            // bis sich einer den anderen als Ziel nimmt (die Zielsuche läuft nur ab und zu), höchstens 12 Sekunden
            boolean[] done = {false};
            Runnable end = () -> {
                done[0] = true;
                soldier.discard();
                made.forEach(net.minecraft.world.entity.Entity::discard);
                Sperrzonen.get(sl).zones.remove(zone);
                unforce.run();
            };
            h.onEachTick(() -> {
                if (done[0]) return;
                if (made.stream().anyMatch(m -> m.getTarget() == soldier) || soldier.getTarget() instanceof de.masbw.entity.MercenaryEntity) {
                    end.run();
                    h.succeed();
                }
            });
            h.runAtTickTime(250, () -> {
                if (done[0]) return;
                end.run();
                h.fail("Plünderer und Soldaten bekämpfen sich");
            });
        } catch (RuntimeException e) {
            made.forEach(net.minecraft.world.entity.Entity::discard);
            Sperrzonen.get(sl).zones.remove(zone);
            unforce.run();
            throw e;
        }
    }

    /**
     * Stadtviertel: Abschüsse zählen für das Viertel, ab der eingestellten Zahl ist es gesäubert. Dort und rundum gesäubert
     * kommen keine neuen Zombies nach, ein unberührtes Viertel füllt sich. Die Karte zeigt es grün, draußen gibt es keine Viertel.
     */
    @GameTest(template = RANGE, timeoutTicks = 40, batch = "world_districts")
    public static void clearingDistricts(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos at = faraway(h, 2400);
        int cx = de.masbw.world.Viertel.cellX(at.getX()), cz = de.masbw.world.Viertel.cellZ(at.getZ());
        int size = de.masbw.world.Viertel.SIZE;
        // mitten ins Viertel
        BlockPos c = new BlockPos(cx * size + size / 2, at.getY(), cz * size + size / 2);
        c = new BlockPos(c.getX(), sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ()), c.getZ());
        var zone = Sperrzonen.Zone.of(c.getX() - 300, c.getZ() - 300, c.getX() + 300, c.getZ() + 300);
        Sperrzonen.get(sl).zones.add(zone);
        final BlockPos center = c;
        for (int x = -5; x <= 5; x++)
            for (int z = -5; z <= 5; z++) sl.setChunkForced((c.getX() >> 4) + x, (c.getZ() >> 4) + z, true);
        java.util.List<BlockPos> cells = new java.util.ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) cells.add(c.offset(dx * size, 0, dz * size));
        Runnable cleanup = () -> {
            for (BlockPos p : cells) de.masbw.world.Viertel.forget(sl, p);
            sl.getEntitiesOfClass(Zombie.class, new net.minecraft.world.phys.AABB(center).inflate(120, 64, 120)).forEach(Zombie::discard);
            Sperrzonen.get(sl).zones.remove(zone);
            for (int x = -5; x <= 5; x++)
                for (int z = -5; z <= 5; z++) sl.setChunkForced((center.getX() >> 4) + x, (center.getZ() >> 4) + z, false);
        };
        try {
            for (BlockPos p : cells) de.masbw.world.Viertel.forget(sl, p);
            int need = de.masbw.Config.DISTRICT_KILLS.get();
            h.assertTrue(de.masbw.world.Viertel.state(sl, c.getX(), c.getZ()) == de.masbw.world.Viertel.State.OPEN, "erst unberührt");
            // ein echter Abschuss durch einen Spieler zählt
            var player = net.minecraftforge.common.util.FakePlayerFactory.get(sl, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Viertel"));
            player.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
            Zombie z = EntityType.HUSK.create(sl);
            z.moveTo(c.getX() + 3.5, c.getY(), c.getZ() + 0.5);
            sl.addFreshEntity(z);
            z.hurt(sl.damageSources().playerAttack(player), 1000f);
            h.assertTrue(de.masbw.world.Viertel.state(sl, c.getX(), c.getZ()) == de.masbw.world.Viertel.State.STARTED, "nach einem Abschuss angefangen");
            boolean done = false;
            for (int i = 1; i < need; i++) done = de.masbw.world.Viertel.kill(sl, c);
            h.assertTrue(done, "nach " + need + " Abschüssen gesäubert");
            h.assertTrue(de.masbw.world.Viertel.cleared(sl, c), "gesäubert");
            // Namen: ab der Nordwestecke der Sperrzonen, ohne Minus
            int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
            for (var zn : Sperrzonen.get(sl).zones) {
                minX = Math.min(minX, zn.x1());
                minZ = Math.min(minZ, zn.z1());
            }
            String here = de.masbw.world.Viertel.name(sl, cx, cz);
            h.assertTrue(here.matches("[A-Z]+[0-9]+"), "Name ohne Minus: " + here);
            if (minX == zone.x1() && minZ == zone.z1()) {
                int ax = Math.floorDiv(minX, size), az = Math.floorDiv(minZ, size);
                // die Ecke selbst liegt nicht unbedingt mit ihrer Mitte in der Zone; das Viertel daneben schon
                h.assertTrue(de.masbw.world.Viertel.name(sl, ax + 1, az + 1).equals("B2"), "Ecke: " + de.masbw.world.Viertel.name(sl, ax + 1, az + 1));
            }
            // ein Viertel draußen gibt es nicht
            h.assertFalse(de.masbw.world.Viertel.kill(sl, c.offset(1000, 0, 0)), "außerhalb der Stadt zählt nichts");
            // Karte: das Viertel grün, nur Viertel der Stadt
            var marks = de.masbw.world.Viertel.markers(player);
            h.assertTrue(marks.stream().anyMatch(m -> m.x() == cx * size && m.z() == cz * size && Math.round(m.yaw()) == 2), "auf der Karte grün");
            h.assertTrue(marks.size() <= 121, "nur die Stadt (10 × 10 Viertel): " + marks.size());
            // alles rundum gesäubert: es kommt nichts nach
            for (BlockPos p : cells) for (int i = 0; i < need && !de.masbw.world.Viertel.cleared(sl, p); i++) de.masbw.world.Viertel.kill(sl, p);
            int made = 0;
            for (int i = 0; i < 10; i++) made += de.masbw.world.ZombieSpawns.populate(sl, c, null);
            h.assertTrue(made == 0, "im gesäuberten Viertel keine neuen Zombies: " + made);
            // unberührt füllt es sich
            for (BlockPos p : cells) de.masbw.world.Viertel.forget(sl, p);
            for (int i = 0; i < 10; i++) made += de.masbw.world.ZombieSpawns.populate(sl, c, null);
            h.assertTrue(made > 0, "im unberührten Viertel kommen Zombies");
        } finally {
            cleanup.run();
        }
        h.succeed();
    }

    /**
     * Viertel säubern lassen: Der Trupp zieht ab (aus der Welt, in der Akte „im Einsatz“), das Viertel wird gesäubert,
     * die Soldaten kommen mit Erfahrung zurück (oder verwundet ins Lazarett).
     */
    @GameTest(template = RANGE, timeoutTicks = 40, batch = "world_einsatz")
    public static void squadClearsDistrict(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos at = faraway(h, 3100);
        int size = de.masbw.world.Viertel.SIZE;
        int cx = de.masbw.world.Viertel.cellX(at.getX()), cz = de.masbw.world.Viertel.cellZ(at.getZ());
        BlockPos c = new BlockPos(cx * size + size / 2, 0, cz * size + size / 2);
        var zone = Sperrzonen.Zone.of(c.getX() - 200, c.getZ() - 200, c.getX() + 200, c.getZ() + 200);
        Sperrzonen.get(sl).zones.add(zone);
        // bis ins Nachbarviertel östlich laden: Dorthin geht der zweite Einsatz, und ohne Gefechtsstand und Kommandeur in
        // der Welt kommt der Trupp in der Mitte des Viertels zurück (nur, wenn das Land dort geladen ist)
        for (int x = -3; x <= 7; x++) for (int z = -3; z <= 3; z++) sl.setChunkForced((c.getX() >> 4) + x, (c.getZ() >> 4) + z, true);
        var p = net.minecraftforge.common.util.FakePlayerFactory.get(sl, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Kommandeur"));
        p.moveTo(h.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        var a = de.masbw.entity.SoldierEntity.recruit(p, de.masbw.entity.SoldierRole.RIFLEMAN, net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 1, 3))));
        var b = de.masbw.entity.SoldierEntity.recruit(p, de.masbw.entity.SoldierRole.MEDIC, net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 1, 3))));
        java.util.UUID ia = a.getUUID(), ib = b.getUUID();
        try {
            de.masbw.world.Viertel.forget(sl, c);
            h.assertTrue(de.masbw.soldier.Einsatz.start(p, c.getX(), c.getZ()) != null, "ohne Trupp geht es nicht");
            a.setInTrupp(true);
            b.setInTrupp(true);
            h.assertTrue(de.masbw.soldier.Einsatz.start(p, c.getX() + 1000, c.getZ()) != null, "außerhalb der Stadt nicht");
            String why = de.masbw.soldier.Einsatz.start(p, c.getX(), c.getZ());
            h.assertTrue(why == null, "Trupp rückt ab: " + why);
            h.assertTrue(sl.getEntity(ia) == null && sl.getEntity(ib) == null, "aus der Welt");
            h.assertTrue(de.masbw.soldier.Einsatz.secondsLeft(sl, ia) > 0, "unterwegs");
            var row = de.masbw.soldier.Personal.menu(p).stream().map(x -> (net.minecraft.nbt.CompoundTag) x)
                    .filter(x -> x.getUUID("Id").equals(ia)).findFirst().orElse(null);
            h.assertTrue(row != null && row.getInt("Order") == de.masbw.soldier.Personal.EINSATZ, "Akte: im Einsatz");
            h.assertFalse(de.masbw.world.Viertel.cleared(sl, c), "noch nicht gesäubert");
            de.masbw.soldier.Einsatz.finishNow(sl, p.getUUID());
            de.masbw.soldier.Einsatz.update(sl);
            h.assertTrue(de.masbw.world.Viertel.cleared(sl, c), "gesäubert");
            h.assertTrue(de.masbw.soldier.Einsatz.secondsLeft(sl, ia) < 0, "zurück");
            int back = 0, xp = 0;
            for (var id : java.util.List.of(ia, ib)) {
                if (sl.getEntity(id) instanceof de.masbw.entity.SoldierEntity s) {
                    back++;
                    xp += s.xp();
                    h.assertFalse(s.inTrupp(), "nicht mehr im Trupp");
                } else if (de.masbw.soldier.Lazarett.get(sl).patients.stream().anyMatch(pt -> pt.entity.getUUID("UUID").equals(id))) {
                    back++;
                    xp += 10;
                }
            }
            h.assertTrue(back == 2, "beide zurück oder im Lazarett: " + back);
            h.assertTrue(xp >= 10, "Erfahrung für die Abschüsse: " + xp);
            // zurückrufen: noch einmal in ein Nachbarviertel, dann gleich umkehren lassen
            BlockPos n = c.offset(size, 0, 0);
            de.masbw.world.Viertel.forget(sl, n);
            // nur wer nicht im Lazarett liegt, geht noch einmal mit (ob einer verwundet wurde, ist Zufall)
            java.util.List<java.util.UUID> sent = new java.util.ArrayList<>();
            for (var id : java.util.List.of(ia, ib))
                if (sl.getEntity(id) instanceof de.masbw.entity.SoldierEntity s) {
                    s.setInTrupp(true);
                    sent.add(id);
                }
            if (!de.masbw.entity.SoldierEntity.trupp(p).isEmpty()) {
                h.assertTrue(de.masbw.soldier.Einsatz.start(p, n.getX(), n.getZ()) == null, "zweiter Einsatz");
                h.assertTrue("message.masbw.einsatz.recall_ok".equals(de.masbw.soldier.Einsatz.start(p, n.getX(), n.getZ())), "zurückgerufen");
                h.assertTrue("message.masbw.einsatz.on_way_back".equals(de.masbw.soldier.Einsatz.start(p, n.getX(), n.getZ())), "schon auf dem Rückweg");
                sl.getChunk(n.getX() >> 4, n.getZ() >> 4);   // gleich laden, nicht erst in ein paar Ticks
                de.masbw.soldier.Einsatz.finishNow(sl, p.getUUID());
                de.masbw.soldier.Einsatz.update(sl);
                h.assertFalse(de.masbw.world.Viertel.cleared(sl, n), "zurückgerufen: nicht gesäubert");
                for (var id : sent)
                    h.assertTrue(de.masbw.soldier.Einsatz.secondsLeft(sl, id) < 0, "zurück nach dem Rückruf");
            }
        } finally {
            for (var id : java.util.List.of(ia, ib)) {
                if (sl.getEntity(id) != null) sl.getEntity(id).discard();
                de.masbw.soldier.Personal.strike(sl, id);
            }
            de.masbw.soldier.Lazarett.get(sl).patients.removeIf(pt -> pt.owner.equals(p.getUUID()));
            de.masbw.world.Viertel.forget(sl, c);
            Sperrzonen.get(sl).zones.remove(zone);
            for (int x = -3; x <= 7; x++) for (int z = -3; z <= 3; z++) sl.setChunkForced((c.getX() >> 4) + x, (c.getZ() >> 4) + z, false);
        }
        h.succeed();
    }

    /**
     * Stadtkarte: Chunks, die es schon gibt, werden Block für Block vermessen (jeder Block hat eine Farbe); Land, das
     * noch nie erzeugt wurde, bleibt unbekannt und wird dabei auch nicht erzeugt.
     */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "world_stadtkarte")
    public static void cityMapSurveysTheCity(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 1, 4));
        var zone = Sperrzonen.Zone.of(at.getX() - 20, at.getZ() - 20, at.getX() + 20, at.getZ() + 20);
        var plan = de.masbw.map.CityMap.plan(java.util.List.of(zone));
        h.assertTrue(plan.size() >= 9, "Chunks der Zone: " + plan.size());
        for (var cp : plan) h.assertTrue(de.masbw.map.CityMap.survey(sl, cp), "vermessen: " + cp);
        int known = 0;
        for (int x = -16; x <= 16; x++) for (int z = -16; z <= 16; z++) if (de.masbw.map.CityMap.at(sl, at.getX() + x, at.getZ() + z) != 0) known++;
        h.assertTrue(known == 33 * 33, "jeder Block hat eine Farbe: " + known);
        // weit draußen, nie erzeugt: bleibt unbekannt, wird nicht erzeugt
        var far = new net.minecraft.world.level.ChunkPos((at.getX() >> 4) + 4000, (at.getZ() >> 4) - 4000);
        h.assertFalse(de.masbw.map.CityMap.survey(sl, far), "nie erzeugtes Land bleibt unbekannt");
        h.assertFalse(sl.getChunkSource().hasChunk(far.x, far.z), "und wird nicht erzeugt");
        h.succeed();
    }
}
