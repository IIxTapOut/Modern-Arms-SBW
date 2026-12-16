package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.MercenaryRole;
import de.masbw.entity.NationTrades;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import de.masbw.fob.MercPosts;
import de.masbw.nation.Nation;
import de.masbw.nation.NationData;
import de.masbw.nation.Nations;
import de.masbw.world.Sperrzonen;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Großmächte: Gebiete, nur außerhalb der Städte, Ruf, Freund und Feind, Patrouillen, Handel nach Ruf, Stützpunkte. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class NationGameTests {
    private static final String RANGE = "range";

    /** Ruf aller Nationen merken und danach zurücksetzen (er gilt für die ganze Welt). */
    private static Map<Nation, Integer> saveRep(ServerLevel sl) {
        Map<Nation, Integer> m = new EnumMap<>(Nation.class);
        for (Nation n : Nation.values()) m.put(n, NationData.get(sl).rep(n));
        return m;
    }

    private static void restoreRep(ServerLevel sl, Map<Nation, Integer> m) {
        m.forEach((n, v) -> NationData.get(sl).set(n, v));
    }

    /** Ein freier Platz weit abseits, Chunks fest geladen. */
    private static BlockPos place(GameTestHelper h, int dx, int r, boolean force) {
        ServerLevel sl = h.getLevel();
        BlockPos c = h.absolutePos(new BlockPos(4, 1, 6)).offset(dx, 0, 6200);
        for (int x = -r; x <= r; x++)
            for (int z = -r; z <= r; z++) sl.setChunkForced((c.getX() >> 4) + x, (c.getZ() >> 4) + z, force);
        int y = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
        return new BlockPos(c.getX(), y, c.getZ());
    }

    /** Die Gebiete: fest aus dem Seed, alle drei Nationen kommen vor, Nachbarn sind nicht alle gleich. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "nation_map")
    public static void territoriesAreStable(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        Map<Nation, Integer> count = new EnumMap<>(Nation.class);
        for (int rx = -6; rx < 6; rx++)
            for (int rz = -6; rz < 6; rz++) {
                Nation a = Nations.territoryOf(sl.getSeed(), rx, rz);
                h.assertTrue(a == Nations.territoryOf(sl.getSeed(), rx, rz), "immer dieselbe");
                count.merge(a, 1, Integer::sum);
            }
        for (Nation n : Nation.values()) h.assertTrue(count.getOrDefault(n, 0) >= 20, n + " kommt vor: " + count);
        h.assertTrue(Nations.territory(sl, 10, 10) == Nations.territoryOf(sl.getSeed(), 0, 0)
                && Nations.territory(sl, -10, 10) == Nations.territoryOf(sl.getSeed(), -1, 0), "Gebiet nach Lage");
        h.succeed();
    }

    /** Nur außerhalb der Städte: nicht in einer Sperrzone und nicht in 64 Blöcken davor; draußen erlaubt. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "nation_city")
    public static void patrolsStayOutOfCities(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos c = h.absolutePos(new BlockPos(0, 1, 0)).offset(9000, 0, 9000);
        var zone = Sperrzonen.Zone.of(c.getX() - 100, c.getZ() - 100, c.getX() + 100, c.getZ() + 100);
        Sperrzonen.get(sl).zones.add(zone);
        try {
            h.assertFalse(Nations.allowed(sl, c), "mitten in der Stadt nicht");
            h.assertFalse(Nations.allowed(sl, c.offset(140, 0, 0)), "40 Blöcke vor der Stadt nicht");
            h.assertTrue(Nations.allowed(sl, c.offset(260, 0, 0)), "weit draußen ja");
        } finally {
            Sperrzonen.get(sl).zones.remove(zone);
        }
        h.succeed();
    }

    /** Ruf: neutral lassen sie dich in Ruhe; ein Abschuss kostet 12, bei ihren Feinden gibt er 3; ab -30 feindlich. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "nation_rep")
    public static void reputationDecidesWhoFights(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos c = place(h, 0, 1, true);
        // erst wenn das Land geladen ist (sonst findet der Trupp seine Leute nicht)
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(sl.isPositionEntityTicking(c), "Land geladen"))
                .thenExecute(() -> reputation(h, sl, c))
                .thenSucceed();
    }

    private static void reputation(GameTestHelper h, ServerLevel sl, BlockPos c) {
        var rep = saveRep(sl);
        List<MercenaryEntity> made = new ArrayList<>();
        try {
            for (Nation n : Nation.values()) NationData.get(sl).set(n, 0);
            MercenaryEntity east = Nations.spawn(sl, c, Nation.EAST, MercenaryRole.RIFLEMAN);
            made.add(east);
            h.assertTrue(east.neutral() && east.nation() == Nation.EAST, "neutral bei Ruf 0");
            h.assertTrue(east.getMainHandItem().hasTag(), "eine Waffe seiner Armee");
            var fp = net.minecraftforge.common.util.FakePlayerFactory.get(sl, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Schütze"));
            fp.moveTo(c.getX(), c.getY(), c.getZ() + 3);
            MercenaryEntity victim = Nations.spawn(sl, c.offset(2, 0, 0), Nation.EAST, MercenaryRole.RIFLEMAN);
            made.add(victim);
            victim.hurt(sl.damageSources().playerAttack(fp), 1000f);
            h.assertTrue(NationData.get(sl).rep(Nation.EAST) == Nations.PROVOKE + Nations.KILL,
                    "Angriff auf eine friedliche Gruppe und Abschuss: " + NationData.get(sl).rep(Nation.EAST));
            h.assertTrue(NationData.get(sl).rep(Nation.WEST) == 3, "beim Feind Ruf gewonnen: " + NationData.get(sl).rep(Nation.WEST));
            h.assertTrue(NationData.get(sl).rep(Nation.PEOPLES) == 0, "die Verbündeten des Ostblocks: unverändert");
            h.assertTrue(east.provoked() && !east.neutral(), "sein Trupp wehrt sich");
            NationData.get(sl).set(Nation.EAST, -40);
            MercenaryEntity fresh = Nations.spawn(sl, c.offset(0, 0, -3), Nation.EAST, MercenaryRole.RIFLEMAN);
            made.add(fresh);
            h.assertTrue(!fresh.neutral(), "feindlicher Ruf: greifen an");
            NationData.get(sl).set(Nation.EAST, 0);
            h.assertTrue(fresh.neutral(), "wieder neutral");
            NationData.get(sl).set(Nation.EAST, -40);
            // Notwehr: gegen eine feindliche Macht kostet der Kampf nichts mehr, und tiefer als -50 geht es nicht
            MercenaryEntity foe = Nations.spawn(sl, c.offset(-2, 0, 0), Nation.EAST, MercenaryRole.RIFLEMAN);
            made.add(foe);
            foe.hurt(sl.damageSources().playerAttack(fp), 1000f);
            h.assertTrue(NationData.get(sl).rep(Nation.EAST) == -40, "Notwehr kostet nichts: " + NationData.get(sl).rep(Nation.EAST));
            NationData.get(sl).set(Nation.EAST, -500);
            h.assertTrue(NationData.get(sl).rep(Nation.EAST) == NationData.MIN, "Untergrenze -50");
        } finally {
            made.forEach(MercenaryEntity::discard);
            restoreRep(sl, rep);
            place(h, 0, 1, false);
        }
    }

    /** Freund und Feind: Westallianz und Ostblock bekämpfen sich, Ostblock und Volksrepublik nicht; Banditen sind Gegner aller. */
    @GameTest(template = RANGE, timeoutTicks = 300, batch = "nation_fight")
    public static void enemiesFightEachOther(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos c = place(h, 400, 2, true);
        MercenaryEntity[] m = new MercenaryEntity[4];
        h.startSequence().thenWaitUntil(() -> h.assertTrue(sl.isPositionEntityTicking(c), "Land geladen")).thenExecute(() -> {
            m[0] = Nations.spawn(sl, c, Nation.WEST, MercenaryRole.RIFLEMAN);
            m[1] = Nations.spawn(sl, c.offset(14, 0, 0), Nation.EAST, MercenaryRole.RIFLEMAN);
            m[2] = Nations.spawn(sl, c.offset(14, 0, 4), Nation.PEOPLES, MercenaryRole.RIFLEMAN);
            for (MercenaryEntity e : List.of(m[0], m[1], m[2])) {
                e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
                e.setHealth(1000);
            }
            h.assertTrue(MercenaryEntity.sameSide(m[1], m[2]) && !MercenaryEntity.sameSide(m[0], m[1]), "Lager");
        }).thenWaitUntil(() -> {
            h.assertTrue(m[0].getTarget() instanceof MercenaryEntity t && t.nation() != Nation.WEST, "der Westsoldat greift an: " + m[0].getTarget());
            h.assertTrue(!(m[1].getTarget() instanceof MercenaryEntity t2 && t2.nation() == Nation.PEOPLES), "der Ostblock nicht die Volksrepublik");
        }).thenExecute(() -> {
            for (MercenaryEntity e : m) if (e != null) e.discard();
            place(h, 400, 2, false);
        }).thenSucceed();
    }

    /** Patrouille: 4–6 Mann der Nation des Gebiets, außer Sicht des Spielers; beim Grenzgefecht dazu ihr Feind. */
    @GameTest(template = RANGE, timeoutTicks = 60, batch = "nation_patrol")
    public static void patrolsAppear(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos c = place(h, 800, 7, true);
        ServerPlayer[] p = {null};
        h.startSequence().thenIdle(10).thenExecute(() -> {
            p[0] = TruppGameTests.player(h, Vec3.atBottomCenterOf(c));
            List<MercenaryEntity> got = new ArrayList<>();
            try {
                got.addAll(Nations.patrolNear(sl, p[0], true));
                h.assertTrue(got.size() >= 8, "zwei Trupps: " + got.size());
                java.util.Set<Nation> nations = new java.util.HashSet<>();
                for (MercenaryEntity e : got) {
                    nations.add(e.nation());
                    double d = e.distanceTo(p[0]);
                    h.assertTrue(d >= 40, "außer Reichweite aufgetaucht: " + d);
                }
                h.assertTrue(nations.size() == 2, "zwei Nationen: " + nations);
                var it = nations.iterator();
                h.assertTrue(it.next().enemyOf(it.next()), "verfeindet");
                h.assertTrue(Nations.patrolNear(sl, p[0], false).isEmpty(), "nicht noch eine, solange welche in der Nähe sind");
            } finally {
                got.forEach(MercenaryEntity::discard);
                TruppGameTests.gone(p[0]);
                place(h, 800, 7, false);
            }
        }).thenSucceed();
    }

    /**
     * Handel nach Ruf, gemessen an den früheren Handelsposten (Gewehr 18, Pistole 10, Munition 1 für 20): neutral nur
     * Munition und Versorgung, geschätzt dazu Waffen und Aufsätze zu denselben Preisen, verbündet MG und
     * Präzisionsgewehr und 25 statt 20 Schuss je Smaragd.
     */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "nation_trade")
    public static void tradeGrowsWithStanding(GameTestHelper h) {
        var r = h.getLevel().random;
        for (Nation n : Nation.values()) {
            MerchantOffers neutral = NationTrades.offers(n, NationData.Standing.NEUTRAL, r);
            MerchantOffers respected = NationTrades.offers(n, NationData.Standing.RESPECTED, r);
            MerchantOffers allied = NationTrades.offers(n, NationData.Standing.ALLIED, r);
            h.assertTrue(guns(neutral) == 0, n + " neutral: keine Waffen");
            h.assertTrue(guns(respected) == 2, n + " geschätzt: Seitenwaffe und Gewehr, " + guns(respected));
            h.assertTrue(guns(allied) == 4, n + " verbündet: dazu MG und Präzisionsgewehr, " + guns(allied));
            h.assertTrue(neutral.size() < respected.size() && respected.size() < allied.size(), n + " Angebot wächst");
            for (var o : respected) if (com.tacz.guns.api.item.IGun.getIGunOrNull(o.getResult()) != null)
                h.assertTrue(o.getCostA().getCount() == NationTrades.SIDEARM || o.getCostA().getCount() == NationTrades.RIFLE,
                        n + ": Preise wie früher, " + o.getCostA().getCount());
            h.assertTrue(ammo(neutral) == 20 && ammo(allied) == 25, n + " Munition je Smaragd: " + ammo(neutral) + "/" + ammo(allied));
            h.assertTrue(neutral.stream().anyMatch(o -> o.getCostA().is(Items.ROTTEN_FLESH)), "kauft Zombiefleisch");
        }
        h.succeed();
    }

    private static long guns(MerchantOffers o) {
        return o.stream().filter(x -> com.tacz.guns.api.item.IGun.getIGunOrNull(x.getResult()) != null).count();
    }

    /** Schuss je Smaragd im ersten Munitionsangebot. */
    private static int ammo(MerchantOffers o) {
        for (var x : o) if (x.getResult().getItem() instanceof com.tacz.guns.api.item.IAmmo && x.getCostA().is(Items.EMERALD))
            return x.getResult().getCount() / x.getCostA().getCount();
        return -1;
    }

    /**
     * Aufträge der Großmächte: Unter den Angeboten kommen welche von der Macht des Zielgebiets, nie von einer feindlichen;
     * geschafft bringt der Auftrag 10 Ruf, gescheitert kostet er 3. Der Lagetisch zeigt den Auftraggeber.
     */
    @GameTest(template = RANGE, timeoutTicks = 40, batch = "nation_missions")
    public static void powersGiveMissions(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        var rep = saveRep(sl);
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0)).offset(-7000, 0, 0);
        Object[] old = de.masbw.fob.FobManager.pretendBase(sl, home, home.getY());
        var d = de.masbw.fob.Missions.data(sl);
        try {
            for (Nation n : Nation.values()) NationData.get(sl).set(n, 0);
            NationData.get(sl).set(Nation.EAST, -50);
            // so lange neu würfeln, bis das letzte Angebot einen Auftraggeber hat (Zufall: früher nach 12 Versuchen
            // manchmal keiner, oder einer nur in einem früheren Angebot)
            int patrons = 0;
            boolean inLast = false;
            for (int i = 0; i < 60 && !(patrons >= 2 && inLast); i++) {
                d.active = null;
                de.masbw.fob.Missions.refresh(sl, true);
                inLast = false;
                for (var m : d.offers) {
                    if (m.patron.isEmpty()) continue;
                    patrons++;
                    inLast = true;
                    h.assertTrue(!m.patron.equals("east"), "keine Aufträge vom feindlichen Ostblock");
                    h.assertTrue(Nations.territory(sl, m.target.getX(), m.target.getZ()).id().equals(m.patron), "die Macht des Zielgebiets");
                }
            }
            h.assertTrue(patrons > 0, "Aufträge von Großmächten kommen vor");
            var menu = de.masbw.fob.Missions.menu(sl);
            h.assertTrue(menu.getList("offers", 10).stream().anyMatch(t -> !((net.minecraft.nbt.CompoundTag) t).getString("patron").isEmpty()),
                    "der Lagetisch zeigt den Auftraggeber");
            var m = d.offers.stream().filter(x -> !x.patron.isEmpty()).findFirst().orElseThrow();
            Nation n = Nation.byId(m.patron);
            int before = NationData.get(sl).rep(n);
            d.active = m;
            de.masbw.fob.Missions.end(sl, d, true, null);
            h.assertTrue(NationData.get(sl).rep(n) == before + de.masbw.fob.Missions.PATRON_REP, "geschafft: +10");
            m.player = null;
            d.active = m;
            de.masbw.fob.Missions.end(sl, d, false, null);
            h.assertTrue(NationData.get(sl).rep(n) == before + de.masbw.fob.Missions.PATRON_REP + de.masbw.fob.Missions.PATRON_FAIL, "gescheitert: -3");
        } finally {
            d.active = null;
            d.offers.clear();
            restoreRep(sl, rep);
            de.masbw.fob.FobManager.restoreBase(sl, old);
        }
        h.succeed();
    }

    /**
     * Angriffe: Ist eine Macht feindlich, kann sie die Basis angreifen (zu Fuß, in Uniform, 4–7 Mann); eine verbündete,
     * die mit den Angreifern verfeindet ist, schickt eine Patrouille zur Hilfe, die nach einer Weile wieder abzieht.
     */
    @GameTest(template = RANGE, timeoutTicks = 60, batch = "nation_attack")
    public static void hostilePowersAttackAlliesHelp(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        var rep = saveRep(sl);
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0)).offset(7000, 0, -7000);
        var forced = SiloGameTests.forceChunks(h, Vec3.atCenterOf(home.offset(95, 0, 0)), 6);
        Object[][] old = {null};
        List<MercenaryEntity> made = new ArrayList<>();
        h.startSequence().thenWaitUntil(() -> h.assertTrue(sl.isPositionEntityTicking(home.offset(95, 0, 0)), "Land geladen")).thenExecute(() -> {
            BlockPos at = new BlockPos(home.getX(), sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    home.getX(), home.getZ()), home.getZ());
            old[0] = de.masbw.fob.FobManager.pretendBase(sl, at, at.getY() - 1);
            try {
                for (Nation n : Nation.values()) NationData.get(sl).set(n, 0);
                h.assertTrue(de.masbw.fob.FobAttacks.hostileNation(sl) == null, "niemand feindlich: keine Großmacht greift an");
                NationData.get(sl).set(Nation.EAST, -60);
                NationData.get(sl).set(Nation.WEST, 60);
                h.assertTrue(de.masbw.fob.FobAttacks.hostileNation(sl) == Nation.EAST, "der Ostblock ist feindlich");
                de.masbw.fob.FobAttacks.allExtras = true;
                var r = de.masbw.fob.FobAttacks.nationAttack(sl, Nation.EAST, de.masbw.fob.FobAttacks.Side.NORTH);
                // die Angreifer aus dem Angriff selbst (ihr Land ist vielleicht noch nicht geladen)
                List<MercenaryEntity> att = new ArrayList<>(de.masbw.fob.FobAttacks.lastNationSquad);
                h.assertTrue(r != null && r.total == att.size(), "der Angriff zählt sie");
                made.addAll(att);
                h.assertTrue(att.size() >= 4 && att.size() <= de.masbw.fob.FobAttacks.NATION_SQUAD, "ein Trupp zu Fuß: " + att.size());
                h.assertTrue(att.stream().noneMatch(MercenaryEntity::neutral), "feindlich");
                h.assertTrue(att.stream().noneMatch(m -> m.isPassenger()), "ohne Fahrzeuge");
                List<MercenaryEntity> help = sl.getEntitiesOfClass(MercenaryEntity.class, new AABB(at).inflate(400, 64, 400),
                        m -> m.nation() == Nation.WEST && m.getPersistentData().contains(Nations.LEAVE));
                made.addAll(help);
                h.assertTrue(help.size() >= 4, "die verbündete Westallianz hilft: " + help.size());
                h.assertTrue(help.stream().allMatch(MercenaryEntity::neutral), "die Helfer sind dir freundlich");
                h.assertTrue(!MercenaryEntity.sameSide(help.get(0), att.get(0)), "und gegen die Angreifer");
                if (r != null) r.finished = true;
                de.masbw.fob.FobAlarm.stop(sl, false);
            } finally {
                de.masbw.fob.FobAttacks.allExtras = false;
                restoreRep(sl, rep);
            }
        }).thenExecute(() -> {
            made.forEach(MercenaryEntity::discard);
            de.masbw.fob.FobManager.restoreBase(sl, old[0]);
            SiloGameTests.unforce(h, forced);
        }).thenSucceed();
    }

    /**
     * Wegpunkt-Link für Xaero's Minimap: das Format, das Xaero beim Klick abfängt und in sein Fenster „Neuer Wegpunkt“
     * übernimmt (im echten Spiel geprüft mit -Pxaeroprobe -PmitKomfort); Doppelpunkte im Namen würden es zerreißen.
     */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "nation_xaero")
    public static void xaeroWaypointLink(GameTestHelper h) {
        String c = de.masbw.compat.XaeroWaypoints.command("Stützpunkt Adler: Ost", "SPX", 100, 64, -200, 11);
        h.assertTrue(c.equals("/xaero_waypoint_add:Stützpunkt Adler  Ost:SP:100:64:-200:11:false:0:Internal-overworld-waypoints"), c);
        h.assertTrue(c.split(":").length == 10, "zehn Felder");
        h.succeed();
    }

    /** Ein friedlicher Posten ist ein Stützpunkt: alle in der Uniform der Nation des Gebiets, der Quartiermeister handelt. */
    @GameTest(template = RANGE, timeoutTicks = 60, batch = "nation_post")
    public static void strongholdsBelongToANation(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos c = place(h, 1200, 3, true);
        h.runAtTickTime(30, () -> {
            MercPosts.Post p = MercPosts.buildHere(sl, c, false);
            List<MercenaryEntity> crew = sl.getEntitiesOfClass(MercenaryEntity.class, new AABB(p.center).inflate(40, 20, 40), m -> m.postId() == p.id);
            try {
                Nation n = Nations.territory(sl, c.getX(), c.getZ());
                h.assertTrue(p.nation() == n, "Nation des Gebiets: " + p.nation);
                h.assertTrue(!crew.isEmpty() && crew.stream().allMatch(m -> m.nation() == n), "alle in Uniform");
                MercenaryEntity qm = crew.stream().filter(MercenaryEntity::trader).findFirst().orElse(null);
                h.assertTrue(qm != null && qm.neutral(), "ein friedlicher Quartiermeister");
                SoldierEntity s = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, Vec3.atBottomCenterOf(c.offset(3, 0, 0)), UUID.randomUUID());
                h.assertTrue(!s.isAlliedTo(qm) && s.getTarget() == null, "der Soldat lässt ihn in Ruhe");
                s.discard();
            } finally {
                crew.forEach(MercenaryEntity::discard);
                MercPosts.forget(sl, p);
                place(h, 1200, 3, false);
            }
            h.succeed();
        });
    }
}
