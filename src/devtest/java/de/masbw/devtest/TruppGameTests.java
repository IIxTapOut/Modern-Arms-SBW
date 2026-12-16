package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import de.masbw.registry.ModRegistry;
import de.masbw.soldier.RadioItem;
import de.masbw.world.ZombieSpawns;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Trupp: Aufnahme per Funkgerät, Befehle nur an den Trupp, Formation, Feuerdisziplin. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class TruppGameTests {
    private static final String RANGE = "range";

    /**
     * Ein Spieler in der Welt (der Testspieler von Minecraft scheitert unter Forge an der fehlenden Verbindung): ein
     * Forge-FakePlayer, der als Spieler der Welt eingetragen wird, damit die Soldaten ihn als Kommandeur finden.
     */
    static ServerPlayer player(GameTestHelper h, Vec3 at) {
        var fp = net.minecraftforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Kommandeur"));
        fp.moveTo(at.x, at.y, at.z, 0f, 0f);
        h.getLevel().addNewPlayer(fp);
        return fp;
    }

    static void gone(ServerPlayer p) {
        ((ServerLevel) p.level()).removePlayerImmediately(p, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
    }

    /** Feinde vom Spieler fernhalten: sie würden die Soldaten ins Gefecht ziehen. */
    private static void noExtraZombies(ServerLevel sl, Vec3 at) {
        // dazu alles Feindliche, was die flache Testwelt von selbst bringt (Schleime)
        for (var m : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(BlockPos.containing(at)).inflate(80, 40, 80),
                m -> m instanceof net.minecraft.world.entity.monster.Enemy && !(m instanceof SoldierEntity))) m.discard();
    }

    /** Rechtsklick mit dem Funkgerät nimmt in den Trupp auf; Befehle gehen dann nur an den Trupp. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "trupp_radio")
    public static void radioOrdersOnlyTheTrupp(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        ServerPlayer p = player(h, CombatGameTests.at(h, 4, 6));
        List<SoldierEntity> all = new ArrayList<>();
        for (int i = 0; i < 3; i++) all.add(SoldierEntity.create(sl, SoldierRole.RIFLEMAN, CombatGameTests.at(h, 2 + i * 2, 2), p.getUUID()));
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModRegistry.RADIO.get()));
            all.get(0).mobInteract(p, InteractionHand.MAIN_HAND);
            all.get(1).mobInteract(p, InteractionHand.MAIN_HAND);
            h.assertTrue(SoldierEntity.trupp(p).size() == 2, "zwei im Trupp: " + SoldierEntity.trupp(p).size());
            int got = RadioItem.give(p, RadioItem.Command.HOLD_FIRE);
            h.assertTrue(got == 2 && all.get(0).holdFire() && all.get(1).holdFire() && !all.get(2).holdFire(),
                    "nur der Trupp hört den Befehl: " + got);
            RadioItem.give(p, RadioItem.Command.HOLD);
            h.assertTrue(all.get(0).order() == SoldierEntity.Order.HOLD && all.get(2).order() == SoldierEntity.Order.FOLLOW,
                    "Halten nur für den Trupp");
            all.get(1).mobInteract(p, InteractionHand.MAIN_HAND);
            h.assertTrue(SoldierEntity.trupp(p).size() == 1 && !all.get(1).inTrupp(), "entlassen");
        } finally {
            all.forEach(SoldierEntity::discard);
            gone(p);
        }
        h.succeed();
    }

    /**
     * Besatzung einer MG-Stellung und eine Wache auf ihrem Posten bleiben, wo sie sind: Rechtsklick mit leerer Hand
     * oder mit dem Funkgerät lässt sie nicht folgen, ein Funkbefehl erreicht sie nicht.
     */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "trupp_posts")
    public static void postsStayPut(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        ServerPlayer p = player(h, CombatGameTests.at(h, 4, 6));
        Vec3 mgAt = CombatGameTests.at(h, 2, 2), guardAt = CombatGameTests.at(h, 6, 2);
        SoldierEntity mg = de.masbw.fob.FobDefense.spawnCrew(sl, p.getUUID(), de.masbw.fob.FobDefense.BASE_CREW, "base:test", mgAt, 0f);
        SoldierEntity guard = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, guardAt, p.getUUID());
        guard.orderGuard("tower_test", guardAt);
        try {
            for (SoldierEntity s : List.of(mg, guard)) {
                h.assertTrue(s.onPost(), "auf Posten: " + s.guardPost());
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                s.mobInteract(p, InteractionHand.MAIN_HAND);
                h.assertTrue(s.order() == SoldierEntity.Order.HOLD && s.guardPost() != null, "Rechtsklick: bleibt auf Posten");
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModRegistry.RADIO.get()));
                s.mobInteract(p, InteractionHand.MAIN_HAND);
                h.assertTrue(!s.inTrupp() && s.guardPost() != null, "Funkgerät: nicht in den Trupp");
            }
            int got = RadioItem.give(p, RadioItem.Command.FOLLOW);
            h.assertTrue(got == 0 && guard.guardPost() != null && mg.guardPost() != null, "Funk: niemand folgt (" + got + ")");
        } finally {
            mg.discard();
            guard.discard();
            gone(p);
        }
        h.succeed();
    }

    /** Drei Soldaten folgen in Formation: nicht auf einem Haufen, jeder an seinem Platz, die Rückendeckung hinten. */
    @GameTest(template = RANGE, timeoutTicks = 260, batch = "trupp_formation")
    public static void followInFormation(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        // auf freiem Feld, weit weg von den Aufbauten der anderen Tests
        Vec3 c = CombatGameTests.at(h, 4, 2).add(2400, 0, 3000);
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) sl.getChunk(((int) c.x >> 4) + x, ((int) c.z >> 4) + z);
        c = new Vec3(c.x, sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) c.x, (int) c.z), c.z);
        // Chunks fest laden, damit alle drei Soldaten wirklich denken (sonst steht einer am Chunkrand still)
        int cx = (int) c.x >> 4, cz = (int) c.z >> 4;
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) sl.setChunkForced(cx + x, cz + z, true);
        ServerPlayer p = player(h, c);
        List<SoldierEntity> all = new ArrayList<>();
        for (int i = 0; i < 3; i++) all.add(SoldierEntity.create(sl, SoldierRole.RIFLEMAN, c.add(i - 1, 0, -1), p.getUUID()));
        int[] t = {0};
        h.onEachTick(() -> {
            noExtraZombies(sl, p.position());
            // der Kommandeur geht 40 Ticks lang nach Süden (+z), dann bleibt er stehen
            if (t[0]++ < 40) p.moveTo(p.getX(), p.getY(), p.getZ() + 0.15, 0f, 0f);
        });
        h.runAtTickTime(220, () -> {
            try {
                for (SoldierEntity s : all) {
                    Vec3 spot = s.formationSpot();
                    StringBuilder info = new StringBuilder();
                    for (SoldierEntity o : all) info.append(String.format(" [%.1f %.1f -> %s, Ziel %s, Weg fertig %s]", o.getX(), o.getZ(),
                            o.formationSpot(), o.getTarget(), o.getNavigation().isDone()));
                    h.assertTrue(spot != null && s.position().distanceTo(spot) < 2.5,
                            "am Platz (Kommandeur " + p.position() + "):" + info);
                }
                for (int i = 0; i < all.size(); i++)
                    for (int j = i + 1; j < all.size(); j++)
                        h.assertTrue(all.get(i).distanceTo(all.get(j)) > 2.0, "kein Haufen: " + all.get(i).distanceTo(all.get(j)));
                // gegangen ist er nach +z: alle stehen hinter ihm (kleineres z), einer deutlich weiter hinten
                double maxBack = 0;
                for (SoldierEntity s : all) {
                    double back = p.getZ() - s.getZ();
                    // die Plätze liegen 2,5 Blöcke hinter ihm, am Platz heißt bis 2,5 daneben: also nur „nicht neben ihm“
                    h.assertTrue(back > 0.5, "hinter dem Kommandeur: " + back);
                    maxBack = Math.max(maxBack, back);
                }
                h.assertTrue(maxBack > 4, "Rückendeckung weiter hinten: " + maxBack);
            } finally {
                all.forEach(SoldierEntity::discard);
                gone(p);
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) sl.setChunkForced(cx + x, cz + z, false);
            }
            h.succeed();
        });
    }

    /**
     * Stahltüren und Festhängen: Ein Soldat in einer Hütte mit Stahltür findet den Weg zu seinem Kommandeur draußen (acht
     * Blöcke weg, also ohne Teleport), macht die Tür selbst auf und hinter sich wieder zu. Ein zweiter, ganz
     * eingemauert und 20 Blöcke weg, holt nach drei Sekunden per Teleport auf.
     */
    @GameTest(template = RANGE, timeoutTicks = 400, batch = "trupp_doors")
    public static void soldiersUseSteelDoors(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        Vec3 c = CombatGameTests.at(h, 4, 2).add(-2400, 0, 3000);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) sl.getChunk(((int) c.x >> 4) + x, ((int) c.z >> 4) + z);
        int gy = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(c.x), (int) Math.floor(c.z));
        BlockPos o = new BlockPos((int) Math.floor(c.x), gy, (int) Math.floor(c.z));
        int cx = o.getX() >> 4, cz = o.getZ() >> 4;
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) sl.setChunkForced(cx + x, cz + z, true);
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        // freie Fläche, ein fester Boden
        for (int x = -6; x <= 6; x++)
            for (int z = -8; z <= 14; z++) {
                sl.setBlock(o.offset(x, -1, z), stone, 2);
                for (int y = 0; y <= 4; y++) sl.setBlock(o.offset(x, y, z), air, 2);
            }
        // Hütte: innen 3 x 3, Wände und Dach aus Stein, Stahltür in der Südwand (z = +2)
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++)
                for (int y = 0; y <= 3; y++)
                    if (Math.abs(x) == 2 || Math.abs(z) == 2 || y == 3) sl.setBlock(o.offset(x, y, z), stone, 2);
        var door = net.minecraft.world.level.block.Blocks.IRON_DOOR.defaultBlockState()
                .setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.NORTH);
        BlockPos dp = o.offset(0, 0, 2);
        sl.setBlock(dp, door.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), 2);
        sl.setBlock(dp.above(), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2);
        // die Zelle des zweiten: rundum zu, 20 Blöcke vom Kommandeur
        BlockPos cell = o.offset(0, 0, -6);
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++)
                for (int y = 0; y <= 2; y++)
                    if (x != 0 || z != 0 || y == 2) sl.setBlock(cell.offset(x, y, z), stone, 2);
        ServerPlayer p = player(h, Vec3.atBottomCenterOf(o.offset(0, 0, 10)));
        SoldierEntity in = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, Vec3.atBottomCenterOf(o), p.getUUID());
        SoldierEntity walled = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, Vec3.atBottomCenterOf(cell), p.getUUID());
        boolean[] opened = {false};
        h.onEachTick(() -> {
            noExtraZombies(sl, p.position());
            var st = sl.getBlockState(dp);
            if (st.getBlock() instanceof net.minecraft.world.level.block.DoorBlock && st.getValue(net.minecraft.world.level.block.DoorBlock.OPEN))
                opened[0] = true;
        });
        h.runAtTickTime(380, () -> {
            try {
                h.assertTrue(opened[0], "die Stahltür ging auf");
                h.assertTrue(in.getZ() > dp.getZ() + 1, "aus der Hütte heraus: bei " + in.position() + ", Tür bei " + dp);
                h.assertTrue(in.position().distanceTo(p.position()) < 8, "beim Kommandeur: " + in.position().distanceTo(p.position()));
                h.assertTrue(!sl.getBlockState(dp).getValue(net.minecraft.world.level.block.DoorBlock.OPEN), "die Tür ist wieder zu");
                h.assertTrue(walled.position().distanceTo(p.position()) < 6, "der Eingemauerte holt auf: " + walled.position().distanceTo(p.position()));
            } finally {
                in.discard();
                walled.discard();
                gone(p);
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) sl.setChunkForced(cx + x, cz + z, false);
            }
            h.succeed();
        });
    }

    /**
     * Schiebetor: Ein Soldat in einem Pferch, dessen einziger Ausgang ein geschlossenes Schiebetor der Basis ist, fährt
     * es auf, geht hindurch zu seinem Kommandeur (zehn Blöcke weg, also ohne Teleport) und schließt es hinter sich.
     */
    @GameTest(template = RANGE, timeoutTicks = 700, batch = "trupp_gate")
    public static void soldiersOpenSlidingGates(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        Vec3 c = CombatGameTests.at(h, 4, 2).add(-2400, 0, 3200);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) sl.getChunk(((int) c.x >> 4) + x, ((int) c.z >> 4) + z);
        int gy = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(c.x), (int) Math.floor(c.z));
        BlockPos o = new BlockPos((int) Math.floor(c.x), gy, (int) Math.floor(c.z));
        int cx = o.getX() >> 4, cz = o.getZ() >> 4;
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) sl.setChunkForced(cx + x, cz + z, true);
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        for (int x = -9; x <= 9; x++)
            for (int z = -9; z <= 14; z++) {
                sl.setBlock(o.offset(x, -1, z), stone, 2);
                for (int y = 0; y <= 4; y++) sl.setBlock(o.offset(x, y, z), air, 2);
            }
        // Pferch: x -6..6, z -6..2, drei hoch; in der Südwand (z = 2) das Tor von x = 3 (Antrieb) bis -3 (Pfosten)
        for (int x = -6; x <= 6; x++)
            for (int z = -6; z <= 2; z++)
                for (int y = 0; y <= 2; y++) {
                    boolean wall = Math.abs(x) == 6 || z == -6 || z == 2;
                    if (wall && !(z == 2 && x > -3 && x < 3)) sl.setBlock(o.offset(x, y, z), stone, 2);
                }
        BlockPos drive = o.offset(3, 0, 2);
        sl.setBlock(drive, de.masbw.registry.ModBlocks.SLIDING_GATE.get().defaultBlockState()
                .setValue(de.masbw.fob.SlidingGateBlock.FACING, net.minecraft.core.Direction.WEST)
                .setValue(de.masbw.fob.SlidingGateBlock.OPEN, true), 3);
        sl.setBlock(drive.above(), de.masbw.registry.ModBlocks.GATE_HOUSING.get().defaultBlockState()
                .setValue(de.masbw.fob.GateHousingBlock.FACING, net.minecraft.core.Direction.WEST), 3);
        ServerPlayer[] p = {null};
        SoldierEntity[] s = {null};
        boolean[] opened = {false};
        Runnable cleanup = () -> {
            if (s[0] != null) s[0].discard();
            if (p[0] != null) gone(p[0]);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) sl.setChunkForced(cx + x, cz + z, false);
        };
        h.startSequence()
                .thenExecuteAfter(2, () -> de.masbw.fob.SlidingGateBlock.setOpen(sl, drive, false))
                .thenWaitUntil(() -> h.assertTrue(de.masbw.fob.SlidingGateBlock.isShut(sl, drive), "das Tor ist zu"))
                .thenExecute(() -> {
                    p[0] = player(h, Vec3.atBottomCenterOf(o.offset(0, 0, 10)));
                    s[0] = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, Vec3.atBottomCenterOf(o.offset(0, 0, -3)), p[0].getUUID());
                })
                .thenWaitUntil(() -> {
                    noExtraZombies(sl, p[0].position());
                    if (de.masbw.fob.SlidingGateBlock.isOpen(sl, drive)) opened[0] = true;
                    var path = s[0].getNavigation().getPath();
                    h.assertTrue(s[0].getZ() > drive.getZ() + 2, "durch das Tor: Soldat bei " + s[0].position() + " (Tor bei " + drive
                            + ", offen " + de.masbw.fob.SlidingGateBlock.isOpen(sl, drive) + ", war offen " + opened[0] + ", Weg "
                            + (path == null ? "keiner" : path.getNodeCount() + " Punkte bis " + path.getTarget() + " erreicht " + path.canReach()
                            + ", nächster " + (path.isDone() ? "-" : path.getNextNodePos())) + "; Tor für die Wegfindung: "
                            + SoldierEntity.pathTypeAt(s[0], o.offset(0, 0, 2)) + ", Block " + sl.getBlockState(o.offset(0, 0, 2)) + ")");
                })
                .thenWaitUntil(() -> h.assertTrue(!de.masbw.fob.SlidingGateBlock.isOpen(sl, drive), "das Tor geht wieder zu"))
                .thenExecute(() -> {
                    try {
                        h.assertTrue(opened[0], "er hat es aufgefahren");
                        h.assertTrue(s[0].position().distanceTo(p[0].position()) < 8, "beim Kommandeur");
                    } finally {
                        cleanup.run();
                    }
                })
                .thenSucceed();
    }

    /**
     * Abschussliste: Abschüsse von Söldnern und von Soldaten auf Posten erscheinen nicht; die eines eigenen Soldaten
     * ohne Posten sieht, wer höchstens 64 Blöcke weg ist.
     */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "trupp_killfeed")
    public static void killFeedShowsOnlyOwnSoldiers(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        Vec3 c = CombatGameTests.at(h, 4, 2);
        ServerPlayer p = player(h, c);
        SoldierEntity near = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, c.add(0, 0, 3), p.getUUID());
        SoldierEntity far = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, c.add(0, 0, 3), p.getUUID());
        SoldierEntity guard = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, c.add(2, 0, 3), p.getUUID());
        var merc = ModRegistry.MERCENARY.get().create(sl);
        merc.moveTo(c.x, c.y, c.z + 5);
        sl.addFreshEntity(merc);
        Zombie victim = standingHusk(h);
        try {
            far.moveTo(c.x + 100, c.y, c.z);
            guard.orderGuard("test", guard.position());
            var src = sl.damageSources().generic();
            h.assertTrue(de.masbw.combat.KillFeed.recipients(near).contains(p), "eigener Soldat in der Nähe: erscheint");
            h.assertTrue(de.masbw.combat.KillFeed.recipients(far).isEmpty(), "100 Blöcke weg: nicht");
            h.assertTrue(de.masbw.combat.KillFeed.recipients(guard).isEmpty(), "auf Posten: nicht");
            h.assertTrue(net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                    new com.atsuishio.superbwarfare.api.event.PreKillEvent.SendKillMessage(merc, src, victim)), "Söldner: unterdrückt");
        } finally {
            near.discard();
            far.discard();
            guard.discard();
            merc.discard();
            victim.discard();
            gone(p);
        }
        h.succeed();
    }

    private static Zombie standingHusk(GameTestHelper h) {
        Zombie z = EntityType.HUSK.create(h.getLevel());
        Vec3 q = CombatGameTests.at(h, 4, 12);
        z.moveTo(q.x, q.y, q.z, 180f, 0f);
        z.setNoAi(true);
        h.getLevel().addFreshEntity(z);
        return z;
    }

    /** "Nur erwidern": ein Zombie in 11 Blöcken bleibt unbeachtet. */
    @GameTest(template = RANGE, timeoutTicks = 100, batch = "trupp_fire")
    public static void holdFireIgnoresFarTargets(GameTestHelper h) {
        SoldierEntity quiet = SoldierEntity.create(h.getLevel(), SoldierRole.RIFLEMAN, CombatGameTests.at(h, 4, 1), UUID.randomUUID());
        quiet.setHoldFire(true);
        Zombie z = standingHusk(h);
        h.onEachTick(() -> h.assertTrue(quiet.getTarget() == null, "nur erwidern: kein eigenes Ziel in 11 Blöcken: " + quiet.getTarget()));
        h.runAtTickTime(80, () -> {
            quiet.discard();
            z.discard();
            h.succeed();
        });
    }

    /** "Feuer frei" (Werkseinstellung): derselbe Zombie wird Ziel. */
    @GameTest(template = RANGE, timeoutTicks = 100, batch = "trupp_fire")
    public static void fireFreeEngages(GameTestHelper h) {
        SoldierEntity loud = SoldierEntity.create(h.getLevel(), SoldierRole.RIFLEMAN, CombatGameTests.at(h, 4, 1), UUID.randomUUID());
        Zombie z = standingHusk(h);
        h.succeedWhen(() -> {
            h.assertTrue(loud.getTarget() == z || !z.isAlive(), "Feuer frei: der Zombie ist Ziel: " + loud.getTarget());
            loud.discard();
            z.discard();
        });
    }

    /** Springt der Kommandeur weit, kommen die folgenden Soldaten von der alten Stelle mit; wer hält, bleibt. */
    @GameTest(template = RANGE, timeoutTicks = 40, batch = "trupp_sprung")
    public static void squadFollowsTeleport(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        ServerPlayer p = net.minecraftforge.common.util.FakePlayerFactory.get(sl, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Springer"));
        Vec3 old = CombatGameTests.at(h, 3, 3);
        SoldierEntity follow = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, old, p.getUUID());
        SoldierEntity hold = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, old.add(2, 0, 0), p.getUUID());
        hold.orderHold(hold.position());
        Vec3 there = CombatGameTests.at(h, 12, 12);
        h.runAfterDelay(5, () -> {
            p.moveTo(there.x, there.y, there.z);
            int n = de.masbw.soldier.TruppNachziehen.bring(p, sl, old);
            h.assertTrue(n == 1, "einer kam mit: " + n);
            h.assertTrue(follow.distanceTo(p) < 6, "der Folgende steht beim Kommandeur: " + follow.distanceTo(p));
            h.assertTrue(hold.position().distanceTo(old.add(2, 0, 0)) < 1, "wer hält, bleibt");
            follow.discard();
            hold.discard();
            h.succeed();
        });
    }

    /**
     * Das Truppenmenü: zeigt die eigenen Soldaten mit Rang, Leben und Waffe; Befehle an einen gehen nur an ihn, „Alle“
     * an den Trupp; „Zu mir“ holt einen Fernen heran, „Trupp“ nimmt auf.
     */
    @GameTest(template = RANGE, timeoutTicks = 40, batch = "trupp_menu")
    public static void squadMenuOrders(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        ServerPlayer p = player(h, CombatGameTests.at(h, 2, 2));
        SoldierEntity a = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, CombatGameTests.at(h, 4, 4), p.getUUID());
        SoldierEntity b = SoldierEntity.create(sl, SoldierRole.MACHINE_GUNNER, CombatGameTests.at(h, 12, 12), p.getUUID());
        h.runAfterDelay(3, () -> {
            try {
                var data = de.masbw.soldier.TruppMenu.data(p);
                var list = data.getList("soldiers", 10);
                h.assertTrue(list.size() == 2, "zwei Soldaten im Menü: " + list.size());
                var first = list.getCompound(0);
                h.assertTrue(first.contains("rank") && first.getFloat("max") > 0 && first.contains("weapon"), "Rang, Leben, Waffe: " + first);
                // Feuer halten nur für a
                de.masbw.soldier.TruppMenu.handle(p, new de.masbw.soldier.TruppMenu.Action(
                        de.masbw.soldier.TruppMenu.Cmd.HOLD_FIRE.ordinal(), a.getUUID().toString()));
                h.assertTrue(a.holdFire() && !b.holdFire(), "nur der eine hält das Feuer");
                // a in den Trupp: „Alle“ geht dann nur an ihn
                de.masbw.soldier.TruppMenu.handle(p, new de.masbw.soldier.TruppMenu.Action(
                        de.masbw.soldier.TruppMenu.Cmd.TRUPP.ordinal(), a.getUUID().toString()));
                h.assertTrue(a.inTrupp() && !b.inTrupp(), "a ist im Trupp");
                b.orderHold(b.position());
                de.masbw.soldier.TruppMenu.handle(p, new de.masbw.soldier.TruppMenu.Action(de.masbw.soldier.TruppMenu.Cmd.HOLD.ordinal(), ""));
                h.assertTrue(a.order() == SoldierEntity.Order.HOLD, "Alle: der Trupp hält");
                // „Zu mir“ für b: steht danach beim Kommandeur und folgt
                de.masbw.soldier.TruppMenu.handle(p, new de.masbw.soldier.TruppMenu.Action(
                        de.masbw.soldier.TruppMenu.Cmd.COME.ordinal(), b.getUUID().toString()));
                h.assertTrue(b.distanceTo(p) < 6 && b.order() == SoldierEntity.Order.FOLLOW, "b kam her: " + b.distanceTo(p));
            } finally {
                a.discard();
                b.discard();
                gone(p);
            }
            h.succeed();
        });
    }
}
