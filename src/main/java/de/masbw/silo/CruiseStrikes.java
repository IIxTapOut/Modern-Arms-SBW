package de.masbw.silo;

import de.masbw.MaSbw;
import de.masbw.registry.ModSounds;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.tools.CustomExplosion;
import com.atsuishio.superbwarfare.tools.ParticleTool;
import com.atsuishio.superbwarfare.init.ModDamageTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.TickEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * The part of a cruise missile's flight nobody sees, and what it does when it arrives. Once the missile is far from
 * the silo and out of everyone's sight it is only a point on its course and the time it will be back: shortly before,
 * the land round the target is loaded, and the missile reappears {@link CruiseMissileEntity#REENTRY} blocks short of
 * it, flying in at its cruise height - whoever waits there sees and hears it come.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class CruiseStrikes {
    /** Schaden und Radius des Gefechtskopfs (SBW-Explosion), wie weit er Fahrzeuge zusätzlich trifft. */
    public static final float WARHEAD_DAMAGE = 600f, RADIUS = 18f;
    public static final double VEHICLE_REACH = 32;
    /** Schaden an einem Fahrzeug am Einschlagpunkt vor seiner Panzerung (SBW rechnet die ab; weiter weg weniger). */
    public static final float VEHICLE_DAMAGE = 8000f;
    /** Ticks before it is back that the land is loaded; how long to wait for it at most. */
    private static final int PRELOAD = 80, MAX_WAIT = 300;
    private static final TicketType<ChunkPos> STRIKE = TicketType.create("masbw_cruise_strike", Comparator.comparingLong(ChunkPos::toLong), 100);

    private record Strike(ResourceKey<Level> dim, Vec3 target, @Nullable UUID owner, long back, float bearing, double height) {}

    private static final List<Strike> PENDING = new ArrayList<>();
    /** For the tests: warheads gone off so far, and where the last one did. */
    public static int impacts;
    @Nullable
    public static Vec3 lastImpact;
    public static long lastImpactTime;

    private CruiseStrikes() {}

    /** A missile goes out of sight: it will be back near `target` in `ticks`, flying on `bearing` at `height` over the land. */
    static void schedule(ServerLevel level, Vec3 target, @Nullable UUID owner, int ticks, float bearing, double height) {
        PENDING.add(new Strike(level.dimension(), target, owner, level.getGameTime() + ticks, bearing, Math.max(30, height)));
    }

    /** A missile back in the world, and when it should have arrived at the latest. */
    private record Watch(UUID missile, Strike strike) {}

    private static final List<Watch> WATCH = new ArrayList<>();
    /** Missiles that went off (or were unloaded and handed back): no longer watched. */
    private static final java.util.Set<UUID> DONE = new java.util.HashSet<>();
    /** Ticks a missile back in the world may take to arrive before its warhead goes off on the target anyway. */
    private static final int IN_TIME = (int) (CruiseMissileEntity.REENTRY / CruiseMissileEntity.CRUISE) * 4 + 200;

    /** Warheads whose missile the land unloaded under on the way in: they go off on the target next tick. */
    private static final List<Strike> LOST = new ArrayList<>();
    /** For the tests: how many went that way. */
    public static int lostOnTheWay;

    /** A missile on its way in was unloaded with the land (see {@link CruiseMissileEntity#remove}). */
    static void lost(ServerLevel level, Vec3 target, @Nullable UUID owner, UUID missile) {
        if (!WATCH.isEmpty()) DONE.add(missile);
        LOST.add(new Strike(level.dimension(), target, owner, level.getGameTime(), 0f, 0));
        lostOnTheWay++;
    }

    /** Missiles out of sight just now (for tests). */
    public static int pending() {
        return PENDING.size();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer server = e.getServer();
        if (!LOST.isEmpty()) {
            List<Strike> lost = new ArrayList<>(LOST);
            LOST.clear();
            for (Strike s : lost) {
                ServerLevel level = server.getLevel(s.dim());
                if (level == null) continue;
                level.getChunk(BlockPos.containing(s.target()));
                impact(level, groundAt(level, s.target()), null, s.owner());
            }
        }
        for (Iterator<Watch> it = WATCH.iterator(); it.hasNext(); ) {
            Watch w = it.next();
            ServerLevel level = server.getLevel(w.strike().dim());
            if (level == null || DONE.remove(w.missile())) {
                it.remove();
                continue;
            }
            if (level.getGameTime() < w.strike().back()) continue;
            // not gone off in time: hanging somewhere the land is not simulated
            it.remove();
            net.minecraft.world.entity.Entity m = level.getEntity(w.missile());
            if (m != null) m.discard();
            lostOnTheWay++;
            level.getChunk(BlockPos.containing(w.strike().target()));
            impact(level, groundAt(level, w.strike().target()), null, w.strike().owner());
        }
        if (PENDING.isEmpty()) return;
        for (Iterator<Strike> it = PENDING.iterator(); it.hasNext(); ) {
            Strike s = it.next();
            ServerLevel level = server.getLevel(s.dim());
            if (level == null) {
                it.remove();
                continue;
            }
            long now = level.getGameTime();
            if (now < s.back() - PRELOAD) continue;
            Vec3 dir = Vec3.directionFromRotation(0, s.bearing());
            Vec3 at = s.target().subtract(dir.scale(CruiseMissileEntity.REENTRY));
            BlockPos a = BlockPos.containing(at), t = BlockPos.containing(s.target());
            if (now % 20 == 0 || now == s.back() - PRELOAD) {
                ChunkPos ca = new ChunkPos(a), ct = new ChunkPos(t);
                level.getChunkSource().addRegionTicket(STRIKE, ca, 3, ca);
                level.getChunkSource().addRegionTicket(STRIKE, ct, 3, ct);
                // and the land in between, so that it is there (generated, if nobody has been there, and simulated) when it flies over
                for (int d = 32; d < CruiseMissileEntity.REENTRY; d += 32) {
                    ChunkPos cp = new ChunkPos(BlockPos.containing(at.add(dir.scale(d))));
                    level.getChunkSource().addRegionTicket(STRIKE, cp, 2, cp);
                }
            }
            if (now < s.back()) continue;
            boolean ready = level.isPositionEntityTicking(a) && level.isPositionEntityTicking(t);
            if (!ready && now < s.back() + MAX_WAIT) continue;
            it.remove();
            if (!ready) {
                // the land never came to life (a busy server): the warhead goes off where it was aimed all the same
                level.getChunk(t);
                impact(level, groundAt(level, s.target()), null, s.owner());
                continue;
            }
            double ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, a.getX(), a.getZ());
            Vec3 from = new Vec3(at.x, Math.max(ground, groundAt(level, s.target()).y) + s.height(), at.z);
            CruiseMissileEntity m = CruiseMissileEntity.reentry(level, from, s.target(), dir.scale(CruiseMissileEntity.CRUISE), s.owner());
            level.addFreshEntity(m);
            // watched until it goes off: should the land ahead of it fall behind (a server that is far behind), it
            // would hang where the simulation ends - then its warhead goes off on the target all the same
            WATCH.add(new Watch(m.getUUID(), new Strike(s.dim(), s.target(), s.owner(), now + IN_TIME, s.bearing(), s.height())));
        }
    }

    static Vec3 groundAt(ServerLevel level, Vec3 p) {
        int x = Mth.floor(p.x), z = Mth.floor(p.z);
        return new Vec3(p.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), p.z);
    }

    /**
     * Der Gefechtskopf geht bei c hoch: die größte SBW-Explosion (Blockschaden nach der SBW-Einstellung), Fahrzeuge in
     * der Nähe zusätzlich schwer getroffen, ein Knall, den man weit hört.
     */
    public static void impact(ServerLevel sl, Vec3 c, @Nullable Entity source, @Nullable UUID owner) {
        impacts++;
        if (Boolean.getBoolean("masbw.debugImpacts")) MaSbw.LOG.info("Einschlag bei {}", c, new Throwable());
        if (source instanceof CruiseMissileEntity && !WATCH.isEmpty()) DONE.add(source.getUUID());
        lastImpact = c;
        lastImpactTime = sl.getGameTime();
        long t0 = System.nanoTime();
        ServerPlayer shooter = owner == null ? null : sl.getServer().getPlayerList().getPlayer(owner);
        LivingEntity by = shooter;
        Entity direct = source != null ? source : new CruiseMissileEntity(de.masbw.registry.ModEntities.CRUISE_MISSILE.get(), sl);
        if (source == null) direct.setPos(c.x, c.y, c.z);
        // Fahrzeuge in der Nähe trifft der Gefechtskopf zuerst direkt (danach sind sie für einen Moment unverwundbar)
        for (VehicleEntity v : sl.getEntitiesOfClass(VehicleEntity.class, new AABB(c, c).inflate(VEHICLE_REACH))) {
            double d = v.getBoundingBox().getCenter().distanceTo(c);
            double f = 1 - d / VEHICLE_REACH;
            if (f > 0) v.hurt(ModDamageTypes.causeCustomExplosionDamage(sl.registryAccess(), direct, by), (float) (VEHICLE_DAMAGE * f * f + 40 * f));
        }
        // die Explosion macht SBW: Schaden an Lebewesen und Fahrzeugen (über deren Hitboxen), Blockschaden nach der
        // SBW-Einstellung "explosion_destroy", der große Feuerpilz
        new CustomExplosion.Builder(direct).position(c).attacker(by).damage(WARHEAD_DAMAGE).radius(RADIUS)
                .fireTime(100).withParticleType(ParticleTool.ParticleType.GIANT).explode();
        int blocks = 0;
        var r = sl.random;
        sl.playSound(null, c.x, c.y, c.z, ModSounds.CRUISE_IMPACT.get(), SoundSource.NEUTRAL, 32f, 0.9f + r.nextFloat() * 0.1f);
        for (ServerPlayer p : sl.players()) {
            double d = p.position().distanceTo(c);
            if (d < 300 || d > 3000) continue;
            // far off: a deep thud from that direction, a moment later
            Vec3 at = p.getEyePosition().add(c.subtract(p.getEyePosition()).normalize().scale(24));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.CRUISE_FAR.get()), SoundSource.NEUTRAL,
                    at.x, at.y, at.z, (float) Mth.clamp(2.2 - d / 1500, 0.4, 2), 1f, r.nextLong()));
        }
        if (shooter != null)
            shooter.displayClientMessage(Component.translatable("message.masbw.silo.impact", Mth.floor(c.x), Mth.floor(c.z),
                    Math.round(shooter.position().distanceTo(c))).withStyle(ChatFormatting.GOLD), false);
        MaSbw.LOG.info("cruise missile impact at {} {} {}: {} blocks, {} ms", Mth.floor(c.x), Mth.floor(c.y), Mth.floor(c.z),
                blocks, (System.nanoTime() - t0) / 1_000_000);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) {
        PENDING.clear();
        WATCH.clear();
        DONE.clear();
        LOST.clear();
    }
}
