package de.masbw.nation;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.MercenaryRole;
import de.masbw.entity.SoldierEntity;
import de.masbw.fob.FobManager;
import de.masbw.fob.MercPosts;
import de.masbw.fob.Outposts;
import de.masbw.map.MapMarker;
import de.masbw.registry.ModRegistry;
import de.masbw.world.Sperrzonen;
import de.masbw.world.ZombieSpawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Die Großmächte draußen im Land: Gebiete, Patrouillen, Ruf.
 * <ul>
 *     <li><b>Gebiete:</b> Das Land ist in Quadrate von {@link #REGION} Blöcken geteilt; jedes gehört einer Nation (fest
 *     aus dem Weltseed). Die Militärkarte zeigt sie getönt.</li>
 *     <li><b>Patrouillen</b> (4–6 Mann zu Fuß) tauchen selten auf, nur außerhalb der Städte (Sperrzonen und Städte von
 *     Lost Cities, mit {@link #CITY_MARGIN} Blöcken Abstand), nicht nahe der Basis, den Außenposten oder einem Posten.
 *     Manchmal trifft eine auf eine Patrouille ihres Feindes: ein Grenzgefecht.</li>
 *     <li><b>Ruf:</b> Abschüsse ihrer Leute kosten Ruf, Abschüsse ihrer Feinde (der anderen Seite und der Banditen)
 *     bringen welchen, Handel auch. Ist der Ruf feindlich, greifen ihre Leute dich und deine Soldaten an.</li>
 * </ul>
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class Nations {
    private Nations() {}

    /** Merker an Helfern einer verbündeten Macht: bis wann (Spielzeit) sie bleiben; fünf Minuten. */
    public static final String LEAVE = "masbw_leave";
    public static final long ALLY_STAY = 6000;

    /** Kantenlänge eines Gebiets in Blöcken. */
    public static final int REGION = 1024;
    /** Prüfung alle 5 Sekunden je Spieler, Chance 1 zu ODDS: im Schnitt alle 10 Minuten eine Patrouille. */
    public static final int INTERVAL = 100, ODDS = 120;
    /** Abstand zu Städten, Basis, Außenposten und Posten. */
    public static final int CITY_MARGIN = 64, FROM_BASE = 220, FROM_OUTPOST = 150, FROM_POST = 120, NEAR = 160;
    /**
     * Ruf: eine friedliche Gruppe angreifen (einmal je Gruppe), danach je Abschuss; Abschuss eines ihrer Feinde, eines
     * Banditen in ihrem Gebiet. Ist die Macht schon feindlich, kostet der Kampf gegen sie nichts mehr (Notwehr): So
     * schaukelt sich der Ruf nicht hoch.
     */
    public static final int PROVOKE = -5, KILL = -2, ENEMY_KILL = 3, BANDIT_KILL = 1;

    // ------------------------------------------------------------------ Gebiete

    /** Wem das Gebiet an dieser Stelle gehört. */
    public static Nation territory(ServerLevel level, int x, int z) {
        return territoryOf(level.getSeed(), Math.floorDiv(x, REGION), Math.floorDiv(z, REGION));
    }

    public static Nation territoryOf(long seed, int rx, int rz) {
        long h = seed ^ (rx * 0x9E3779B97F4A7C15L) ^ (rz * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return Nation.values()[(int) Math.floorMod(h, Nation.values().length)];
    }

    /** Was die Militärkarte zeigt: die Gebiete um den Spieler (Ecke, Nation im Winkel, im Namen "id;Ruf"). */
    public static List<MapMarker> markers(ServerPlayer p) {
        List<MapMarker> out = new ArrayList<>();
        if (!Config.NATIONS.get() || !(p.level() instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) return out;
        NationData d = NationData.get(sl);
        int rx = Math.floorDiv(p.getBlockX(), REGION), rz = Math.floorDiv(p.getBlockZ(), REGION);
        for (int i = -2; i <= 2; i++)
            for (int j = -2; j <= 2; j++) {
                Nation n = territoryOf(sl.getSeed(), rx + i, rz + j);
                out.add(new MapMarker(MapMarker.Kind.TERRITORY, (rx + i) * REGION, (rz + j) * REGION, n.ordinal(), n.id() + ";" + d.rep(n)));
            }
        return out;
    }

    // ------------------------------------------------------------------ Patrouillen

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) return;
        if (sl.getGameTime() % INTERVAL != 70) return;
        NationData.get(sl).newDay(sl.getDayTime() / 24000L);
        // Helfer bei einem Angriff auf die Basis: nach ihrer Zeit und ohne Gegner ziehen sie ab
        for (MercenaryEntity m : sl.getEntities(ModRegistry.MERCENARY.get(), x -> x.getPersistentData().contains(LEAVE)))
            if (sl.getGameTime() > m.getPersistentData().getLong(LEAVE) && m.getTarget() == null) m.discard();
        if (!Config.NATIONS.get() || !Config.NATION_PATROLS.get() || sl.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) return;
        if (!sl.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)) return;
        for (ServerPlayer p : sl.players())
            // nicht bei unechten Spielern (Mods, Tests)
            if (!p.isSpectator() && !(p instanceof net.minecraftforge.common.util.FakePlayer) && sl.random.nextDouble() * ODDS < Config.NATION_PATROL_RATE.get())
                patrolNear(sl, p, sl.random.nextFloat() < 0.25f);
    }

    /** Eine Patrouille in der Nähe des Spielers (außer Sicht), wenn der Ort passt; mit skirmish dazu eine feindliche. */
    public static List<MercenaryEntity> patrolNear(ServerLevel sl, ServerPlayer p, boolean skirmish) {
        List<MercenaryEntity> out = new ArrayList<>();
        if (!sl.getEntitiesOfClass(MercenaryEntity.class, p.getBoundingBox().inflate(NEAR, 64, NEAR),
                m -> m.nation() != null && m.postId() == 0).isEmpty()) return out;
        RandomSource r = sl.random;
        for (int tries = 0; tries < 10 && out.isEmpty(); tries++) {
            double a = r.nextDouble() * Mth.TWO_PI;
            int d = 56 + r.nextInt(33);
            BlockPos at = p.blockPosition().offset((int) (Math.cos(a) * d), 0, (int) (Math.sin(a) * d));
            if (!allowed(sl, at)) continue;
            Nation n = territory(sl, at.getX(), at.getZ());
            out.addAll(patrol(sl, at, n, p));
            if (out.isEmpty() || !skirmish) continue;
            // der Feind kommt von der anderen Seite: 30 Blöcke weiter weg vom Spieler
            Vec3 away = Vec3.atCenterOf(at).subtract(p.position()).multiply(1, 0, 1).normalize().scale(30);
            BlockPos at2 = at.offset((int) away.x, 0, (int) away.z);
            Nation foe = null;
            for (Nation o : Nation.values()) if (n.enemyOf(o) && (foe == null || r.nextBoolean())) foe = o;
            if (foe != null && allowed(sl, at2)) out.addAll(patrol(sl, at2, foe, p));
        }
        return out;
    }

    /** Darf hier eine Patrouille auftauchen? Nicht in oder nahe einer Stadt, nicht nahe Basis, Außenposten, Posten. */
    public static boolean allowed(ServerLevel sl, BlockPos at) {
        if (Sperrzonen.blocked(sl, at.getX(), at.getZ(), CITY_MARGIN)) return false;
        if (FobManager.data(sl).founded) {
            var box = FobManager.area(sl).inflate(FROM_BASE, 0, FROM_BASE);
            if (at.getX() >= box.minX && at.getX() <= box.maxX && at.getZ() >= box.minZ && at.getZ() <= box.maxZ) return false;
        }
        for (Outposts.Outpost o : Outposts.all(sl)) if (dist(o.centre(), at) < FROM_OUTPOST) return false;
        for (MercPosts.Post post : MercPosts.get(sl).posts) if (dist(post.center, at) < FROM_POST) return false;
        return true;
    }

    static double dist(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    /** Ein Trupp: Offizier, MG-Schütze, Sanitäter, 1–3 Schützen, manchmal ein Scharfschütze. */
    public static List<MercenaryEntity> patrol(ServerLevel sl, BlockPos at, Nation n, @Nullable ServerPlayer who) {
        List<MercenaryEntity> out = new ArrayList<>();
        RandomSource r = sl.random;
        BlockPos base = ZombieSpawns.spot(sl, at, false, r);
        if (base == null || (who != null && !ZombieSpawns.fits(sl, base, who, who.blockPosition()))) return out;
        List<MercenaryRole> roles = new ArrayList<>(List.of(MercenaryRole.OFFICER, MercenaryRole.HEAVY, MercenaryRole.MEDIC));
        for (int i = 0; i < 1 + r.nextInt(3); i++) roles.add(MercenaryRole.RIFLEMAN);
        if (r.nextFloat() < 0.3f) roles.add(MercenaryRole.SNIPER);
        for (MercenaryRole role : roles) {
            BlockPos q = out.isEmpty() ? base : ZombieSpawns.spot(sl, base.offset(r.nextInt(7) - 3, 0, r.nextInt(7) - 3), false, r);
            if (q == null) continue;
            MercenaryEntity m = spawn(sl, q, n, role);
            if (m == null) continue;
            m.setPatrol(Vec3.atBottomCenterOf(base), 40);
            out.add(m);
        }
        return out;
    }

    /** Ein Soldat einer Nation an dieser Stelle. */
    @Nullable
    public static MercenaryEntity spawn(ServerLevel sl, BlockPos q, Nation n, MercenaryRole role) {
        MercenaryEntity m = ModRegistry.MERCENARY.get().create(sl);
        if (m == null) return null;
        m.moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, sl.random.nextFloat() * 360f, 0f);
        m.setRole(role);
        m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(q), MobSpawnType.EVENT, null, null);
        m.makeNation(n, sl.random);
        sl.addFreshEntity(m);
        return m;
    }

    // ------------------------------------------------------------------ Ruf

    /** Wer hinter einem Treffer steckt: der Spieler selbst oder der Besitzer des Soldaten. */
    @Nullable
    static Player culprit(@Nullable Entity src) {
        if (src instanceof Player p) return p;
        if (src instanceof SoldierEntity s && s.owner() instanceof Player o) return o;
        return null;
    }

    @SubscribeEvent
    public static void hurt(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof MercenaryEntity m) || m.nation() == null || !(m.level() instanceof ServerLevel sl)) return;
        Player who = culprit(e.getSource().getEntity());
        if (who == null) return;
        // wer angegriffen wird, wehrt sich, und sein Trupp mit ihm (auch bei neutralem Ruf); der Angriff auf eine
        // friedliche Gruppe kostet einmal Ruf
        if (!m.provoked()) {
            boolean peaceful = m.neutral();
            for (MercenaryEntity o : sl.getEntitiesOfClass(MercenaryEntity.class, m.getBoundingBox().inflate(32),
                    x -> x.nation() == m.nation() && x.postId() == m.postId())) o.provoke();
            if (m.postId() != 0) MercPosts.provoke(sl, m.postId(), e.getSource().getEntity());
            if (peaceful) change(sl, m.nation(), loss(PROVOKE));
        }
    }

    /** Rufverlust mit der Einstellung {@link Config#NATION_REP_LOSS} (aufgerundet, damit er nie ganz verschwindet außer bei 0). */
    static int loss(int base) {
        double f = Config.NATION_REP_LOSS.get();
        return f <= 0 ? 0 : (int) Math.floor(base * f);
    }

    @SubscribeEvent
    public static void died(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof MercenaryEntity m) || !(m.level() instanceof ServerLevel sl)) return;
        if (culprit(e.getSource().getEntity()) == null) return;
        Nation n = m.nation();
        if (n != null) {
            if (NationData.get(sl).standing(n) != NationData.Standing.HOSTILE) change(sl, n, loss(KILL));
            for (Nation o : Nation.values()) if (n.enemyOf(o)) change(sl, o, ENEMY_KILL);
        } else if (!m.looter() && !Sperrzonen.blocked(sl, m.getBlockX(), m.getBlockZ(), 0)) {
            change(sl, territory(sl, m.getBlockX(), m.getBlockZ()), BANDIT_KILL);
        }
    }

    /** Ruf ändern; kippt er in eine andere Stufe, erfahren es alle Spieler. */
    public static void change(ServerLevel sl, Nation n, int delta) {
        NationData d = NationData.get(sl);
        var before = d.standing(n);
        d.add(n, delta);
        announce(sl, n, before);
    }

    /** Ein Handel mit einer Nation (bringt bis zum Tageslimit Ruf). */
    public static void traded(ServerLevel sl, Nation n) {
        NationData d = NationData.get(sl);
        var before = d.standing(n);
        d.traded(n);
        announce(sl, n, before);
    }

    static void announce(ServerLevel sl, Nation n, NationData.Standing before) {
        var after = NationData.get(sl).standing(n);
        if (before == after) return;
        Component msg = Component.translatable("message.masbw.nation." + after.name().toLowerCase(java.util.Locale.ROOT),
                Component.translatable(n.key() + ".the")).withStyle(after == NationData.Standing.HOSTILE ? ChatFormatting.RED
                : after == NationData.Standing.ALLIED ? ChatFormatting.GREEN : ChatFormatting.GOLD);
        for (ServerPlayer p : sl.players()) p.displayClientMessage(msg, false);
    }
}
