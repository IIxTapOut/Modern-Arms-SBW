package de.masbw.fob;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Hubschrauber-Taxi: Im Truppenmenü ruft man einen Hubschrauber (eine AH-6 Little Bird mit Pilot aus der Basis). Er
 * kommt angeflogen und landet bei dir; du steigst auf einen der Plätze, dein Trupp in der Nähe steigt mit ein. Dann
 * fliegt der Pilot dich zum Landeplatz der Basis und landet dort. Steigst du aus, fliegt er weg. Er ist unverwundbar,
 * kostet {@link #COST} MFE Strom der Basis (ohne Stromzählung umsonst) und braucht die Hubschrauberlandeplätze.
 * Der Flug wird vom Server gesteuert: Kurs, Höhe über Gelände und Gebäuden, Landung.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class HeliTaxi {
    private HeliTaxi() {}

    public static final String TYPE = "superbwarfare:ah_6";
    public static final double COST = 40;
    /** Fluggeschwindigkeit, Steig-/Sinkrate (Blöcke je Tick), Reiseflughöhe über dem Höchsten voraus. */
    public static final double SPEED = 1.6, CLIMB = 0.5, ABOVE = 28;
    /** Von wie weit er zur Abholung anfliegt; wie lange er am Boden wartet (Ticks). */
    public static final int APPROACH = 110, WAIT = 1800, LEAVE_AFTER = 200;

    public enum Phase { INBOUND, WAITING, FLYING, LANDED, LEAVING }

    static final class Taxi {
        final UUID player;
        final VehicleEntity heli;
        final SoldierEntity pilot;
        Phase phase = Phase.INBOUND;
        Vec3 target;
        long since;

        Taxi(UUID player, VehicleEntity heli, SoldierEntity pilot, Vec3 target, long now) {
            this.player = player;
            this.heli = heli;
            this.pilot = pilot;
            this.target = target;
            this.since = now;
        }
    }

    private static final Map<UUID, Taxi> TAXIS = new HashMap<>();

    /** Wo er an der Basis landet: auf dem ersten Hubschrauberplatz; null ohne Landeplätze. */
    @Nullable
    public static Vec3 basePad(ServerLevel ow) {
        FobManager.Data d = FobManager.data(ow);
        if (!d.founded) return null;
        FobPlan plan = FobPlan.get(ow.getServer());
        for (var e : plan.spots.entrySet()) {
            if (!d.stages.contains(e.getKey())) continue;
            for (int[] s : e.getValue())
                if (s.length > 7 && s[7] == 2) {
                    BlockPos c = FobManager.world(ow, (s[0] + s[2]) / 2, 0, (s[1] + s[3]) / 2);
                    return new Vec3(c.getX() + 0.5, d.baseY + 1, c.getZ() + 0.5);
                }
        }
        return null;
    }

    /** Ruft das Taxi; gibt den Grund zurück: called, busy, no_pad, no_power, dimension, failed. Für die Tests öffentlich. */
    public static String call(ServerPlayer p) {
        ServerLevel ow = p.server.overworld();
        if (p.level() != ow) return "dimension";
        if (TAXIS.containsKey(p.getUUID())) return "busy";
        Vec3 pad = basePad(ow);
        if (pad == null) return "no_pad";
        if (FobFuel.needed()) {
            if (FobFuel.stock(ow) < COST) return "no_power";
            FobFuel.take(ow, COST);
        }
        Vec3 landing = landingNear(ow, p.position());
        Vec3 dir = pad.subtract(p.position()).multiply(1, 0, 1);
        dir = dir.lengthSqr() < 1 ? new Vec3(1, 0, 0) : dir.normalize();
        Vec3 from = landing.add(dir.scale(APPROACH)).add(0, ABOVE + 20, 0);
        ow.getChunk(BlockPos.containing(from));
        var type = SbwVehicles.type(TYPE);
        if (type == null || !(type.create(ow) instanceof VehicleEntity heli)) return "failed";
        heli.moveTo(from.x, from.y, from.z, yawTo(from, landing), 0);
        heli.setInvulnerable(true);
        heli.getPersistentData().putBoolean("masbw_taxi", true);
        ow.addFreshEntity(heli);
        SoldierEntity pilot = SoldierEntity.create(ow, SoldierRole.RIFLEMAN, from, null);
        pilot.setNoAi(true);
        pilot.setInvulnerable(true);
        pilot.setCustomName(Component.translatable("entity.masbw.taxi_pilot"));
        pilot.getPersistentData().putBoolean("masbw_taxi", true);
        pilot.startRiding(heli, true);
        TAXIS.put(p.getUUID(), new Taxi(p.getUUID(), heli, pilot, landing, ow.getGameTime()));
        return "called";
    }

    /** Eine Stelle zum Landen nahe beim Spieler: möglichst eben, kein Wasser. */
    static Vec3 landingNear(ServerLevel level, Vec3 near) {
        Vec3 best = null;
        int bestSpread = Integer.MAX_VALUE;
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            int x = (int) Math.floor(near.x + Math.cos(a) * 9), z = (int) Math.floor(near.z + Math.sin(a) * 9);
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
            boolean wet = false;
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++) {
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz);
                    lo = Math.min(lo, y);
                    hi = Math.max(hi, y);
                    wet |= !level.getFluidState(new BlockPos(x + dx, y - 1, z + dz)).isEmpty();
                }
            int spread = hi - lo + (wet ? 100 : 0);
            if (spread < bestSpread) {
                bestSpread = spread;
                best = new Vec3(x + 0.5, hi, z + 0.5);
            }
        }
        return best != null ? best : near;
    }

    private static float yawTo(Vec3 from, Vec3 to) {
        return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || TAXIS.isEmpty()) return;
        ServerLevel ow = e.getServer().overworld();
        TAXIS.values().removeIf(t -> step(ow, t));
    }

    /** Ein Tick eines Taxis; true, wenn es fertig ist (dann ist es weg). */
    static boolean step(ServerLevel ow, Taxi t) {
        long now = ow.getGameTime();
        ServerPlayer p = ow.getPlayerByUUID(t.player) instanceof ServerPlayer sp ? sp : null;
        if (!t.heli.isAlive()) {
            t.pilot.discard();
            return true;
        }
        boolean aboard = p != null && p.getVehicle() == t.heli;
        switch (t.phase) {
            case INBOUND -> {
                if (fly(ow, t.heli, t.target, true)) {
                    t.phase = Phase.WAITING;
                    t.since = now;
                    if (p != null) p.displayClientMessage(Component.translatable("message.masbw.taxi.landed").withStyle(ChatFormatting.GOLD), false);
                }
            }
            case WAITING -> {
                hold(t.heli);
                if (aboard) {
                    // der Trupp in der Nähe steigt mit ein
                    for (SoldierEntity s : SoldierEntity.trupp(p))
                        if (s.distanceTo(t.heli) < 32 && !s.isPassenger()) s.orderBoard(t.heli);
                    if (now - t.since > 60 || truppAboard(p, t.heli)) {
                        t.target = basePad(ow);
                        if (t.target == null) return leave(t);
                        t.phase = Phase.FLYING;
                        p.displayClientMessage(Component.translatable("message.masbw.taxi.off").withStyle(ChatFormatting.GOLD), true);
                    }
                } else if (now - t.since > WAIT || p == null) return leave(t);
            }
            case FLYING -> {
                if (fly(ow, t.heli, t.target, true)) {
                    t.phase = Phase.LANDED;
                    t.since = now;
                    if (p != null && aboard)
                        p.displayClientMessage(Component.translatable("message.masbw.taxi.arrived").withStyle(ChatFormatting.GREEN), false);
                }
            }
            case LANDED -> {
                hold(t.heli);
                boolean anyone = t.heli.getPassengers().stream().anyMatch(x -> x instanceof Player);
                if (!anyone && now - t.since > 40) {
                    t.phase = Phase.LEAVING;
                    t.since = now;
                    // die Soldaten steigen auf dem Landeplatz aus
                    for (Entity x : t.heli.getPassengers()) if (x instanceof SoldierEntity s && s != t.pilot) s.stopRiding();
                    t.target = t.heli.position().add(0, 40, 0).add(Vec3.directionFromRotation(0, t.heli.getYRot()).scale(60));
                }
            }
            case LEAVING -> {
                if (fly(ow, t.heli, t.target, false) || now - t.since > LEAVE_AFTER) {
                    t.heli.ejectPassengers();
                    t.pilot.discard();
                    t.heli.discard();
                    return true;
                }
            }
        }
        // wer mitten im Flug aussteigt (mit Fallschirm), lässt den Hubschrauber allein weiterfliegen und landen
        return false;
    }

    private static boolean truppAboard(ServerPlayer p, VehicleEntity heli) {
        for (SoldierEntity s : SoldierEntity.trupp(p)) if (s.distanceTo(heli) < 32 && s.getVehicle() != heli) return false;
        return true;
    }

    private static boolean leave(Taxi t) {
        t.phase = Phase.LEAVING;
        t.since = t.heli.level().getGameTime();
        t.target = t.heli.position().add(0, 40, 0).add(Vec3.directionFromRotation(0, t.heli.getYRot()).scale(60));
        for (Entity x : t.heli.getPassengers()) if (x != t.pilot) x.stopRiding();
        return false;
    }

    /** Am Boden: stehen, Rotor dreht. */
    private static void hold(VehicleEntity heli) {
        heli.setDeltaMovement(Vec3.ZERO);
        heli.setPower(0.05f);
        heli.fallDistance = 0;
    }

    /**
     * Ein Flugschritt Richtung Ziel: erst auf Reisehöhe (über allem, was voraus liegt), dann hin, über dem Ziel senkrecht
     * hinunter (land) bzw. nur hin. true, wenn angekommen.
     */
    static boolean fly(ServerLevel level, VehicleEntity heli, Vec3 target, boolean land) {
        Vec3 pos = heli.position();
        Vec3 flat = new Vec3(target.x - pos.x, 0, target.z - pos.z);
        double dist = flat.length();
        Vec3 dir = dist > 1e-3 ? flat.scale(1 / dist) : Vec3.ZERO;
        // Reisehöhe: über dem Höchsten hier und 40 Blöcke voraus
        double ground = Math.max(top(level, pos), top(level, pos.add(dir.scale(20))));
        ground = Math.max(ground, top(level, pos.add(dir.scale(40))));
        double cruise = ground + ABOVE;
        double nx = pos.x, ny = pos.y, nz = pos.z;
        float yaw = heli.getYRot(), pitch = 0;
        if (dist > 2.5) {
            // erst steigen, wenn zu tief, dann waagerecht hin
            if (pos.y < cruise - 4) ny = pos.y + CLIMB;
            else {
                double step = Math.min(SPEED, dist);
                nx += dir.x * step;
                nz += dir.z * step;
                ny = pos.y + Math.max(-CLIMB, Math.min(CLIMB, cruise - pos.y));
                pitch = 8;
            }
            yaw = turn(yaw, yawTo(pos, target), 6);
        } else if (land) {
            nx = target.x;
            nz = target.z;
            double floor = target.y;
            if (pos.y - floor > 0.3) ny = Math.max(floor, pos.y - (pos.y - floor > 8 ? CLIMB : 0.15));
            else {
                heli.setPos(nx, floor, nz);
                hold(heli);
                return true;
            }
        } else return true;
        heli.setDeltaMovement(nx - pos.x, ny - pos.y, nz - pos.z);
        heli.setPos(nx, ny, nz);
        heli.setYRot(yaw);
        heli.setYHeadRot(yaw);
        heli.setXRot(pitch);
        heli.setPower(0.08f);
        heli.fallDistance = 0;
        return false;
    }

    private static double top(ServerLevel level, Vec3 at) {
        int x = (int) Math.floor(at.x), z = (int) Math.floor(at.z);
        if (!level.hasChunk(x >> 4, z >> 4)) return at.y - ABOVE;
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
    }

    private static float turn(float from, float to, float most) {
        float d = net.minecraft.util.Mth.wrapDegrees(to - from);
        return from + Math.max(-most, Math.min(most, d));
    }

    /** Für die Tests: das Taxi dieses Spielers, seine Phase. */
    @Nullable
    public static VehicleEntity testHeli(ServerPlayer p) {
        Taxi t = TAXIS.get(p.getUUID());
        return t == null ? null : t.heli;
    }

    @Nullable
    public static Phase testPhase(ServerPlayer p) {
        Taxi t = TAXIS.get(p.getUUID());
        return t == null ? null : t.phase;
    }

    public static void testClear() {
        for (Taxi t : TAXIS.values()) {
            t.heli.ejectPassengers();
            t.pilot.discard();
            t.heli.discard();
        }
        TAXIS.clear();
    }
}
