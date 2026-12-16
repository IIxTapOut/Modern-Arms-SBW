package de.masbw.devtest;

import com.atsuishio.superbwarfare.block.entity.ChargingStationBlockEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.MaSbw;
import de.masbw.entity.MercTeam;
import de.masbw.entity.MercenaryEntity;
import de.masbw.fob.FobAmmo;
import de.masbw.fob.FobFuel;
import de.masbw.fob.FobManager;
import de.masbw.fob.FobPower;
import de.masbw.fob.FobServices;
import de.masbw.fob.SbwVehicles;
import de.masbw.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Die Versorgung im Zusammenspiel mit SBW: Strom aus Diesel für Ladestationen, Munition für jede Granatsorte, Geschütze. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class SupplyGameTests {
    /** Eine SBW-Ladestation auf dem Gelände der Basis wird aus dem Diesel vollgeladen. */
    @GameTest(template = "range", timeoutTicks = 40, batch = "supply_power")
    public static void baseFeedsChargingStations(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0));
        Object[] old = FobManager.pretendBase(sl, home, home.getY());
        try {
            BlockPos at = new BlockPos(4, 1, 6);
            h.setBlock(at, BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("superbwarfare:charging_station")).defaultBlockState());
            var cs = (ChargingStationBlockEntity) h.getBlockEntity(at);
            h.assertTrue(cs.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY).orElseThrow(IllegalStateException::new).getEnergyStored() == 0, "leer aufgestellt");
            FobFuel.set(sl, 100);
            double litres = FobPower.feed(sl);
            var es = cs.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY).orElseThrow(IllegalStateException::new);
            h.assertTrue(es.getEnergyStored() == es.getMaxEnergyStored(), "voll: " + es.getEnergyStored());
            if (FobFuel.needed())
                h.assertTrue(Math.abs(FobFuel.stock(sl) - (100 - litres)) < 0.01 && Math.abs(litres - es.getMaxEnergyStored() / 1e6) < 0.01,
                        "Strom aus dem Speicher: " + litres + " MFE");
            // eine Ladesäule lädt einen SBW-Akku in der Hand
            ItemStack pack = new ItemStack(de.masbw.fob.SbwSupplies.sbw("medium_battery_pack"));
            double before = FobFuel.stock(sl);
            double got = FobFuel.chargeItem(sl, pack);
            var pe = pack.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY).orElse(null);
            h.assertTrue(pe != null && pe.getEnergyStored() == pe.getMaxEnergyStored() && got > 0, "der Akku ist voll: " + got);
            if (FobFuel.needed()) h.assertTrue(Math.abs(before - FobFuel.stock(sl) - got) < 0.01, "aus dem Speicher bezahlt");
        } finally {
            FobManager.restoreBase(sl, old);
        }
        h.succeed();
    }

    /** Aufmunitionieren legt jede Munitionssorte jeder Waffe in den Laderaum (M1A2 SEP II: Wuchtgeschoss, Spreng, MG). */
    @GameTest(template = "range", timeoutTicks = 40, batch = "supply_arm")
    public static void everyShellTypeIsLoaded(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        VehicleEntity v = (VehicleEntity) SbwVehicles.type("vvp:m1a2_sep_ii").create(sl);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 6)));
        v.moveTo(at.x, at.y, at.z);
        sl.addFreshEntity(v);
        h.runAtTickTime(2, () -> {
            FobAmmo.set(sl, 500);
            for (int i = 0; i < 6; i++) FobServices.service(v, List.of("arm"));
            Set<String> got = new HashSet<>();
            for (int i = 0; i < v.getContainerSize(); i++) {
                ItemStack st = v.getItem(i);
                if (!st.isEmpty()) got.add(BuiltInRegistries.ITEM.getKey(st.getItem()).getPath());
            }
            h.assertTrue(got.contains("ap_shell") && got.contains("he_shell"), "beide Granatsorten: " + got);
            h.assertTrue(got.size() >= 3, "dazu die MG-Munition: " + got);
            if (FobAmmo.needed()) h.assertTrue(FobAmmo.stock(sl) < 500, "aus dem Vorrat bezahlt");
            v.discard();
            h.succeed();
        });
    }

    /**
     * Panzerabwehr: die Feuerleitung findet einen Pickup mit Söldner am Steuer und schießt einen gelenkten Flugkörper
     * darauf; der Pickup nimmt schweren Schaden. Ein leerer Pickup (erbeutet) ist kein Ziel.
     */
    @GameTest(template = "range", timeoutTicks = 300, batch = "supply_at")
    public static void antiTankPostHitsAnEnemyVehicle(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        de.masbw.fob.FobDefense.reset();
        // die Schusslinie freiräumen: Die Teststrecke ist auf Schusshöhe leer (Vorlage), dahinter liegt flaches Land.
        // Ein Block, den ein anderer Test liegen ließ (einmal Stein bei z=10), verdeckte sonst ab und zu das Ziel.
        for (int x = 1; x <= 7; x++)
            for (int z = 1; z <= 36; z++)
                for (int y = z <= 12 ? 1 : -1; y <= 6; y++) {
                    BlockPos b = h.absolutePos(new BlockPos(x, y, z));
                    if (!sl.getBlockState(b).isAir()) sl.setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
        VehicleEntity tow = (VehicleEntity) de.masbw.fob.FobDefense.Role.AT.type().create(sl);   // die Kornet der Torbunker
        Vec3 ta = CombatGameTests.at(h, 4, 0);
        tow.moveTo(ta.x, ta.y, ta.z, 0f, 0f);
        tow.getPersistentData().putBoolean("masbw_post", true);
        sl.addFreshEntity(tow);
        VehicleEntity empty = (VehicleEntity) SbwVehicles.type("sodayo_pick_up").create(sl);
        Vec3 ea = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, -1, 30)));
        empty.moveTo(ea.x, ea.y + 0.5, ea.z + 4, 90f, 0f);
        sl.addFreshEntity(empty);
        VehicleEntity truck = (VehicleEntity) SbwVehicles.type("sodayo_pick_up").create(sl);
        // hinter der Teststrecke auf dem flachen Land (zwei Blöcke tiefer), weiter weg als der Javelin zum Lenken braucht
        Vec3 va = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, -1, 26)));
        truck.moveTo(va.x, va.y + 0.5, va.z, 90f, 0f);
        sl.addFreshEntity(truck);
        MercenaryEntity driver = ModRegistry.MERCENARY.get().create(sl);
        driver.moveTo(va.x, va.y + 1, va.z);
        driver.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(va)), MobSpawnType.STRUCTURE, null, null);
        driver.setNoAi(true);
        sl.addFreshEntity(driver);
        driver.startRiding(truck, true);
        MercTeam.join(driver);
        MercTeam.join(truck);
        float full = truck.getHealth();
        int before = de.masbw.fob.FobDefense.launched;
        h.startSequence()
                .thenExecuteAfter(20, () -> {
                    FobAmmo.set(sl, 100);
                    FobFuel.set(sl, 100);
                    h.assertTrue(de.masbw.fob.FobDefense.armourTarget(truck, tow), "der Pickup mit Söldner ist ein Ziel");
                    h.assertTrue(!de.masbw.fob.FobDefense.armourTarget(empty, tow), "ein leerer Pickup nicht");
                    de.masbw.fob.FobDefense.watch(tow);
                    de.masbw.fob.FobDefense.antiTankNow(sl);
                    h.assertTrue(de.masbw.fob.FobDefense.launched == before + 1, "ein Flugkörper ist gestartet (Ziel: "
                            + de.masbw.fob.FobDefense.pickForTest(sl, tow) + ", Werfer: " + de.masbw.combat.SbwGuns.create("javelin", 1f) + ")");
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(!truck.isAlive() || truck.isWreck() || truck.getHealth() < full * 0.7f,
                        "getroffen: " + truck.getHealth() + "/" + full);
                })
                .thenExecute(() -> {
                    for (var e : List.<net.minecraft.world.entity.Entity>of(tow, truck, empty, driver)) e.discard();
                    de.masbw.fob.FobDefense.reset();
                })
                .thenSucceed();
    }

    /**
     * Basisverteidigung: ein HPJ-11 der Basis schießt mit Strom ohne Munitionsgrenze. Über 10 Sekunden auf zähe
     * Wüstenzombies müssen es weit mehr Schuss sein als die vier Granaten, die früher im Laderaum lagen.
     */
    @GameTest(template = "range", timeoutTicks = 320, batch = "supply_ciws")
    public static void baseGunsFireWithoutPause(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        de.masbw.fob.FobDefense.reset();
        // weit weg von allen anderen Tests: das Geschütz sucht sich Ziele im Umkreis von 256 Blöcken
        Vec3 c = CombatGameTests.at(h, 4, 0).add(-3600, 0, -4200);
        int cx = (int) Math.floor(c.x) >> 4, cz = (int) Math.floor(c.z) >> 4;
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) sl.setChunkForced(cx + x, cz + z, true);
        int gy = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(c.x), (int) Math.floor(c.z));
        VehicleEntity gun = (VehicleEntity) SbwVehicles.type("hpj_11").create(sl);
        gun.moveTo(c.x, gy, c.z, 0f, 0f);
        if (gun instanceof com.atsuishio.superbwarfare.entity.vehicle.base.AutoAimableEntity a) {
            a.setOwnerUUID(java.util.UUID.randomUUID());
            a.setActive(true);
        }
        gun.setEnergy(gun.getMaxEnergy());
        sl.addFreshEntity(gun);
        de.masbw.fob.FobDefense.post(gun);
        List<Husk> husks = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Husk z = EntityType.HUSK.create(sl);
            double zx = c.x - 3 + i * 2, zz = c.z + 24;
            z.moveTo(zx, sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(zx), (int) Math.floor(zz)), zz, 180f, 0f);
            z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
            z.setHealth(1000);
            z.setNoAi(true);
            z.setPersistenceRequired();
            sl.addFreshEntity(z);
            husks.add(z);
        }
        Set<java.util.UUID> shells = new HashSet<>();
        var shellType = BuiltInRegistries.ENTITY_TYPE.get(new net.minecraft.resources.ResourceLocation("superbwarfare:small_cannon_shell"));
        int[] tick = {0};
        h.onEachTick(() -> {
            if (tick[0]++ < 20) return;
            if (tick[0] % de.masbw.fob.FobDefense.FEED == 0) de.masbw.fob.FobDefense.feedGuns(sl);
            for (var e : sl.getEntities(shellType, gun.getBoundingBox().inflate(40), x -> true)) shells.add(e.getUUID());
            if (tick[0] == 220) {
                float hurt = 0;
                for (Husk z : husks) hurt += 1000 - z.getHealth();
                MaSbw.LOG.info("Basisverteidigung: HPJ-11 in 10 Sekunden {} Schuss, {} Schaden an den Zielen", shells.size(), hurt);
                try {
                    h.assertTrue(shells.size() >= 60, "in 10 Sekunden nur " + shells.size() + " Schuss (Schaden an den Zielen "
                            + hurt + ", Laderaum " + FobServices.count(gun, new ItemStack(de.masbw.fob.SbwSupplies.sbw("small_shell_ap"))) + ")");
                } finally {
                    gun.discard();
                    husks.forEach(Husk::discard);
                    for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) sl.setChunkForced(cx + x, cz + z, false);
                    de.masbw.fob.FobDefense.reset();
                }
                h.succeed();
            }
        });
    }

    /** MG-Stellungen: die Basis stellt auf jede Stellung einen MG-Schützen, der nicht zum Trupp zählt. */
    @GameTest(template = "range", timeoutTicks = 80, batch = "supply_mg")
    public static void mgPostsAreManned(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0));
        Object[] old = FobManager.pretendBase(sl, home, home.getY());
        de.masbw.fob.FobDefense.reset();
        FobManager.pretendStage(sl, "defense_mg_1", true);
        var plan = de.masbw.fob.FobPlan.get(sl.getServer());
        var df = plan.defenses.stream().filter(x -> x.stage().equals("defense_mg_1")).findFirst().orElseThrow();
        BlockPos at = FobManager.world(sl, df.pos()[0], df.pos()[1], df.pos()[2]);
        // das Land der Stellung (55 Blöcke weiter) muss mit seinen Wesen geladen sein; freigeben nur, was dieser Test
        // festhält (der Chunk kann zu einem Nachbartest gehören, der sonst entladen würde)
        var forced = SiloGameTests.forceChunks(h, Vec3.atCenterOf(at), 0);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(sl.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(at)), "Land geladen"))
                .thenExecute(() -> {
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                        sl.setBlockAndUpdate(at.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                    h.assertTrue(de.masbw.fob.FobDefense.place(sl, true) >= 1, "aufgestellt");
                })
                .thenExecuteAfter(2, () -> {
                    try {
                        var crew = de.masbw.fob.FobDefense.crew(sl, at, "base:" + df.id());
                        h.assertTrue(crew != null, "die Stellung ist besetzt");
                        h.assertTrue(crew.role() == de.masbw.entity.SoldierRole.MACHINE_GUNNER && de.masbw.combat.TaczGuns.isGun(crew.getMainHandItem()),
                                "ein MG-Schütze mit SBW-MG");
                        h.assertTrue(crew.garrison() == de.masbw.fob.FobDefense.BASE_CREW, "eine Wache der Basis");
                        // nur diese Stellung zählt: andere bekommen ihren Schützen, sobald ihr Land zufällig geladen ist
                        de.masbw.fob.FobDefense.place(sl, true);
                        long here = sl.getEntitiesOfClass(de.masbw.entity.SoldierEntity.class, new net.minecraft.world.phys.AABB(at).inflate(24),
                                x -> x.isAlive() && ("base:" + df.id()).equals(x.guardPost())).size();
                        h.assertTrue(here == 1, "besetzt bleibt besetzt: " + here + " Schützen");
                    } finally {
                        // immer aufräumen: eine stehen gebliebene Basis samt Schützen bringt die Nachbartests durcheinander
                        for (var d2 : plan.defenses) {
                            if (!d2.stage().equals("defense_mg_1")) continue;
                            BlockPos p2 = FobManager.world(sl, d2.pos()[0], d2.pos()[1], d2.pos()[2]);
                            sl.getEntitiesOfClass(de.masbw.entity.SoldierEntity.class, new net.minecraft.world.phys.AABB(p2).inflate(24),
                                    x -> ("base:" + d2.id()).equals(x.guardPost())).forEach(de.masbw.entity.SoldierEntity::discard);
                        }
                        SiloGameTests.unforce(h, forced);
                        de.masbw.fob.FobDefense.reset();
                        FobManager.pretendStage(sl, "defense_mg_1", false);
                        FobManager.restoreBase(sl, old);
                    }
                })
                .thenSucceed();
    }

    /**
     * Der Schütze im MG-Nest trifft: Über die halbhohe Brüstung hinweg nimmt er einen Wüstenzombie 14 Blöcke vor dem
     * Nest unter Feuer (in Echtzeit, TaCZ rechnet Schusspausen in Millisekunden). Früher war die Brüstung vorn zwei
     * Sandsäcke hoch und verdeckte ihm die Sicht: kein Schaden.
     */
    @GameTest(template = "range", timeoutTicks = 400, batch = "supply_nest")
    public static void mgNestGunnerHits(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0)).offset(-3000, 0, -5600);
        var plan = de.masbw.fob.FobPlan.get(sl.getServer());
        var df = plan.defenses.stream().filter(x -> x.id().equals("mg1")).findFirst().orElseThrow();
        BlockPos nest = home.offset(df.pos()[0], 0, df.pos()[2]);
        var forced = SiloGameTests.forceChunks(h, Vec3.atCenterOf(nest), 2);
        forced.addAll(SiloGameTests.forceChunks(h, Vec3.atCenterOf(home.offset(95, 0, 0)), 1));
        Object[][] old = {null};
        de.masbw.entity.SoldierEntity[] crew = {null};
        Husk[] husk = {null};
        long[] lastTick = {0};
        String[] start = {""};
        Runnable cleanup = () -> {
            if (husk[0] != null) husk[0].discard();
            for (var d2 : plan.defenses) {
                if (!d2.stage().equals("defense_mg_1")) continue;
                BlockPos p2 = FobManager.world(sl, d2.pos()[0], d2.pos()[1], d2.pos()[2]);
                sl.getEntitiesOfClass(de.masbw.entity.SoldierEntity.class, new net.minecraft.world.phys.AABB(p2).inflate(24),
                        x -> ("base:" + d2.id()).equals(x.guardPost())).forEach(de.masbw.entity.SoldierEntity::discard);
            }
            de.masbw.fob.FobDefense.reset();
            FobManager.pretendStage(sl, "defense_mg_1", false);
            if (old[0] != null) FobManager.restoreBase(sl, old[0]);
            SiloGameTests.unforce(h, forced);
        };
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(sl.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(nest)), "Land geladen"))
                .thenExecute(() -> {
                    try {
                        BlockPos at = new BlockPos(home.getX(), sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                home.getX(), home.getZ()), home.getZ());
                        old[0] = FobManager.pretendBase(sl, at, at.getY() - 1);
                        FobManager.pretendStage(sl, "defense_mg_1", false);
                        de.masbw.fob.FobDefense.reset();
                        FobManager.buildNowComplete(sl, "defense_mg_1");
                        h.assertTrue(de.masbw.fob.FobDefense.place(sl, true) >= 1, "aufgestellt");
                        BlockPos post = FobManager.world(sl, df.pos()[0], df.pos()[1], df.pos()[2]);
                        crew[0] = de.masbw.fob.FobDefense.crew(sl, post, "base:" + df.id());
                        h.assertTrue(crew[0] != null, "das Nest ist besetzt");
                        start[0] = "Post " + post + ", Schütze anfangs " + crew[0].position() + ", Halteplatz " + crew[0].holdPosition()
                                + ", Stufen " + FobManager.testStages(sl);
                        // der Zombie vor dem Nest (nach außen ist -z), zäh und ohne KI
                        Husk z = EntityType.HUSK.create(sl);
                        BlockPos zp = post.offset(0, 0, -14);
                        zp = new BlockPos(zp.getX(), sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                zp.getX(), zp.getZ()), zp.getZ());
                        z.moveTo(zp.getX() + 0.5, zp.getY(), zp.getZ() + 0.5, 0f, 0f);
                        z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
                        z.setHealth(1000);
                        z.setNoAi(true);
                        z.setPersistenceRequired();
                        sl.addFreshEntity(z);
                        // erst jetzt hinstellen: wer in der Basis (das Vorfeld zählt dazu) erscheint, wird nach draußen
                        // gesetzt (ZombieSpawns.joined); im Spiel laufen sie von dort heran
                        z.moveTo(zp.getX() + 0.5, zp.getY(), zp.getZ() + 0.5, 0f, 0f);
                        husk[0] = z;
                        crew[0].setTarget(z);
                    } catch (RuntimeException e) {
                        cleanup.run();
                        throw e;
                    }
                    lastTick[0] = System.nanoTime();
                })
                .thenExecuteFor(240, () -> {
                    long wait = 50_000_000L - (System.nanoTime() - lastTick[0]);
                    if (wait > 0) try {
                        Thread.sleep(wait / 1_000_000L, (int) (wait % 1_000_000L));
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                    lastTick[0] = System.nanoTime();
                    if (crew[0] != null && crew[0].getTarget() == null && husk[0] != null) crew[0].setTarget(husk[0]);
                })
                .thenExecute(() -> {
                    try {
                        float hp = husk[0].getHealth();
                        h.assertTrue(hp < 1000, "der Schütze trifft: Zombie hat " + hp + "/1000, Schütze bei "
                                + crew[0].position() + ", Zombie bei " + husk[0].position() + ", sieht ihn: "
                                + crew[0].getSensing().hasLineOfSight(husk[0]) + "; " + start[0]);
                    } finally {
                        cleanup.run();
                    }
                })
                .thenSucceed();
    }

    /** Torbunker: die Basis stellt die Kornet aufs Dach und einen MG-Schützen hinein. */
    @GameTest(template = "range", timeoutTicks = 80, batch = "supply_bunker")
    public static void gateBunkersAreManned(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0)).offset(3000, 0, -5600);
        var plan = de.masbw.fob.FobPlan.get(sl.getServer());
        // das Land der Bunker (Planfeld 81/109, -8 von hier) fest laden und warten, bis seine Wesen geladen sind
        BlockPos b1 = home.offset(GATE_LEFT, 0, -8), b2 = home.offset(GATE_RIGHT, 0, -8);
        var forced = SiloGameTests.forceChunks(h, Vec3.atCenterOf(b1), 2);
        forced.addAll(SiloGameTests.forceChunks(h, Vec3.atCenterOf(home), 1));
        forced.addAll(SiloGameTests.forceChunks(h, Vec3.atCenterOf(b2), 2));
        final BlockPos base = home;
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(sl.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(b1))
                        && sl.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(b2)), "Land geladen"))
                .thenExecute(() -> bunkersOnce(h, sl, plan, base, forced))
                .thenSucceed();
    }

    static final int GATE_LEFT = 81, GATE_RIGHT = 109;

    private static void bunkersOnce(GameTestHelper h, ServerLevel sl, de.masbw.fob.FobPlan plan, BlockPos home,
                                    List<net.minecraft.world.level.ChunkPos> forced) {
        // die Höhe erst jetzt, wo das Land geladen ist
        home = new BlockPos(home.getX(), sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                home.getX(), home.getZ()), home.getZ());
        // alles in einem Tick: Basis vortäuschen, Vorfeld einebnen, Bunker bauen, besetzen; dann wieder austragen
        // (eine über Ticks stehen gelassene Basis stört die Nachbartests)
        Object[] old = FobManager.pretendBase(sl, home, home.getY() - 1);
        boolean had = FobManager.pretendStage(sl, "defense_at_1", false);
        de.masbw.fob.FobDefense.reset();
        List<net.minecraft.world.entity.Entity> made = new java.util.ArrayList<>();
        try {
            FobManager.buildNowComplete(sl, "defense_at_1");
            h.assertTrue(FobManager.stages(sl).contains("defense_at_1"), "die Bunker stehen");
            h.assertTrue(de.masbw.fob.FobDefense.place(sl, true) >= 4, "aufgestellt");
            // ein altes Geschütz der Basis ohne Stellung (wie ein TOW-Gestell von früher) wird abgeräumt, die neuen bleiben
            VehicleEntity stale = (VehicleEntity) SbwVehicles.type("tow").create(sl);
            stale.moveTo(home.getX() + 30.5, home.getY(), home.getZ() + 30.5);
            stale.getPersistentData().putBoolean("masbw_post", true);
            stale.tickCount = de.masbw.fob.FobDefense.RETIRE_AGE + 1;
            sl.addFreshEntity(stale);
            made.add(stale);
            for (var e : sl.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(home).inflate(200),
                    e -> (e instanceof VehicleEntity v && de.masbw.fob.FobDefense.posted(v)) || e instanceof de.masbw.entity.SoldierEntity))
                e.tickCount = Math.max(e.tickCount, de.masbw.fob.FobDefense.RETIRE_AGE + 1);
            int gone = de.masbw.fob.FobDefense.retire(sl);
            h.assertTrue(!stale.isAlive() && gone == 1, "nur das alte Gestell abgeräumt: " + gone);
            for (var df : plan.defenses) {
                if (!df.stage().equals("defense_at_1")) continue;
                BlockPos at = FobManager.world(sl, df.pos()[0], df.pos()[1], df.pos()[2]);
                h.assertTrue(sl.getBlockState(at.below()).isSolid(), df.id() + ": fester Boden unter " + at);
                if (df.type().equals("defense_at")) {
                    var t = de.masbw.fob.FobDefense.standing(sl, at, de.masbw.fob.FobDefense.Role.AT);
                    h.assertTrue(t != null, df.id() + ": Kornet auf dem Dach");
                    made.add(t);
                } else {
                    var crew = de.masbw.fob.FobDefense.crew(sl, at, "base:" + df.id());
                    h.assertTrue(crew != null, df.id() + ": MG-Schütze im Bunker");
                    made.add(crew);
                }
            }
        } finally {
            made.forEach(net.minecraft.world.entity.Entity::discard);
            de.masbw.fob.FobDefense.reset();
            FobManager.pretendStage(sl, "defense_at_1", had);
            FobManager.restoreBase(sl, old);
            SiloGameTests.unforce(h, forced);
        }

    }

    /**
     * Quartiermeister: Steht das Lager, steht ein Quartiermeister an den Kisten (nur einer). Er verkauft Baumaterial zu
     * festen Preisen und geht nie leer aus.
     */
    @GameTest(template = "range", timeoutTicks = 100, batch = "supply_quartermaster")
    public static void quartermasterInTheDepot(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0)).offset(-4400, 0, 5600);
        BlockPos depot = home.offset(76, 0, 55);
        var forced = SiloGameTests.forceChunks(h, Vec3.atCenterOf(depot), 2);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(sl.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(depot)), "Land geladen"))
                .thenExecute(() -> {
                    // die Höhe am Lager (dort ist das Land geladen)
                    BlockPos at = new BlockPos(home.getX(), sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                            depot.getX(), depot.getZ()), home.getZ());
                    Object[] old = FobManager.pretendBase(sl, at, at.getY() - 1);
                    boolean had = FobManager.stages(sl).contains("depot_1");
                    de.masbw.entity.QuartermasterEntity q = null;
                    try {
                        FobManager.buildNowComplete(sl, "depot_1");
                        q = de.masbw.fob.Quartermaster.ensure(sl);
                        h.assertTrue(q != null, "Quartiermeister steht im Lager (Lager " + FobManager.stages(sl).contains("depot_1") + ", Kisten "
                                + de.masbw.fob.FobRepair.depot(sl).size() + ", Platz " + de.masbw.fob.Quartermaster.spot(sl) + ")");
                        h.assertTrue(de.masbw.fob.Quartermaster.ensure(sl) == q, "kein zweiter");
                        var offers = q.getOffers();
                        h.assertTrue(offers.stream().anyMatch(o -> o.getResult().is(net.minecraft.world.item.Items.IRON_INGOT)), "verkauft Eisen");
                        h.assertTrue(offers.stream().anyMatch(o -> o.getResult().is(de.masbw.fob.SbwSupplies.sbw("steel_ingot"))), "verkauft Stahl");
                        h.assertTrue(offers.stream().anyMatch(o -> o.getResult().is(net.minecraft.world.item.Items.NETHERITE_INGOT)), "verkauft Netherit");
                        var iron = offers.stream().filter(o -> o.getResult().is(net.minecraft.world.item.Items.IRON_INGOT)).findFirst().get();
                        for (int i = 0; i < 100; i++) {
                            iron.increaseUses();
                            q.notifyTrade(iron);
                        }
                        h.assertFalse(iron.isOutOfStock(), "nie ausverkauft");
                        h.assertTrue(q.isInvulnerableTo(sl.damageSources().generic()), "unverwundbar");
                        // Verwerten: Schleichen + Rechtsklick mit Waffe bzw. Aufsatz
                        var p = net.minecraftforge.common.util.FakePlayerFactory.get(sl, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Verwerter"));
                        p.getInventory().clearContent();
                        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
                        p.setItemInHand(hand, de.masbw.combat.TaczGuns.create("glock_17", 1f));
                        p.setShiftKeyDown(true);
                        q.mobInteract(p, hand);
                        var steel = de.masbw.fob.SbwSupplies.sbw("steel_ingot");
                        h.assertTrue(p.getInventory().countItem(steel) == de.masbw.entity.QuartermasterTrades.STEEL_PER_GUN, "Waffe gibt Stahl: " + p.getInventory().countItem(steel));
                        h.assertTrue(com.tacz.guns.api.item.IGun.getIGunOrNull(p.getItemInHand(hand)) == null, "Waffe ist weg");
                        p.setItemInHand(hand, com.tacz.guns.api.item.builder.AttachmentItemBuilder.create()
                                .setId(new net.minecraft.resources.ResourceLocation("tacz", "sight_t1")).build());
                        q.mobInteract(p, hand);
                        h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.IRON_INGOT) == de.masbw.entity.QuartermasterTrades.IRON_PER_ATTACHMENT, "Aufsatz gibt Eisen");
                        p.setItemInHand(hand, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT));
                        h.assertTrue(q.mobInteract(p, hand) == net.minecraft.world.InteractionResult.PASS, "Erde verwertet er nicht");
                        p.setShiftKeyDown(false);
                        p.getInventory().clearContent();
                    } finally {
                        if (q != null) q.discard();
                        FobManager.pretendStage(sl, "depot_1", had);
                        FobManager.restoreBase(sl, old);
                        SiloGameTests.unforce(h, forced);
                    }
                })
                .thenSucceed();
    }

    /** Günstige SBW-Munition: die Rezepte sind geladen (Einstellung an) und machen SBW-Munition. */
    @GameTest(template = "range", timeoutTicks = 20, batch = "supply_recipes")
    public static void cheapAmmoRecipesLoad(GameTestHelper h) {
        var rm = h.getLevel().getServer().getRecipeManager();
        int n = 0;
        for (var r : rm.getRecipes()) {
            if (!r.getId().getNamespace().equals("masbw") || !r.getId().getPath().startsWith("cheap_ammo/")) continue;
            var out = r.getResultItem(h.getLevel().registryAccess());
            h.assertTrue(BuiltInRegistries.ITEM.getKey(out.getItem()).getNamespace().equals("superbwarfare") && out.getCount() > 0,
                    r.getId() + " macht SBW-Munition: " + out);
            n++;
        }
        h.assertTrue(!de.masbw.Config.CHEAP_AMMO.get() || n >= 15, "günstige Rezepte geladen: " + n);
        h.succeed();
    }

    /**
     * Fahrzeug-Bauteile beim Quartiermeister: Jedes teure Teil ist dort käuflich, und ein Kampfpanzer kostet in
     * Bauteilen höchstens etwa sechs Aufträge (großer Akku, schweres Waffenmodul, großer Motor).
     */
    @GameTest(template = "range", timeoutTicks = 20, batch = "supply_parts")
    public static void vehiclePartsAreForSale(GameTestHelper h) {
        var offers = de.masbw.entity.QuartermasterTrades.quartermaster();
        java.util.Map<String, Integer> sold = new java.util.HashMap<>();
        for (var o : offers)
            sold.put(BuiltInRegistries.ITEM.getKey(o.getResult().getItem()).toString(), o.getBaseCostA().getCount());
        for (var e : de.masbw.entity.QuartermasterTrades.partPrices().entrySet())
            h.assertTrue(e.getValue().equals(sold.get(e.getKey())), e.getKey() + " für " + e.getValue() + " Smaragde: " + sold.get(e.getKey()));
        int tank = sold.get("superbwarfare:large_battery_pack") + sold.get("superbwarfare:heavy_armament_module")
                + sold.get("superbwarfare:large_motor");
        h.assertTrue(tank <= 80, "Bauteile eines Kampfpanzers: " + tank);
        h.assertTrue(sold.containsKey("superbwarfare:charging_station"), "Ladestation für unterwegs im Angebot");
        h.succeed();
    }
}
