package de.masbw.fob;

import com.atsuishio.superbwarfare.entity.vehicle.base.AutoAimableEntity;
import de.masbw.MaSbw;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Die festen Verteidigungsanlagen der Basis, am Lagetisch gebaut: SBW-Geschütze auf den Stellungen am Zaun. Sie zielen
 * selbst (SBW-Turm-KI) für den Besitzer der Basis auf Monster, auf Söldner und deren Fahrzeuge ({@link
 * de.masbw.entity.MercTeam}); der HPJ-11 schießt auch Mörsergranaten und Raketen ab, die auf ihn zufliegen. Strom kommt
 * aus dem Diesel der Basis ({@link FobPower}), die Granaten des HPJ-11 aus dem Munitionsvorrat. Ein Spieler kann sich
 * an jedes Geschütz setzen und selbst schießen. Ein zerstörtes Geschütz wird nach einer ruhigen Weile neu aufgestellt.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class FobDefense {
    public static final int CHECK = 100;
    /** Ticks Ruhe, bevor ein zerstörtes Geschütz neu aufgestellt wird. */
    public static final int REBUILD = 1200;

    /** Was auf welcher Art Stellung steht. */
    public enum Role {
        /** MG-Stellungen am Zaun, an den Flanken, am Flugfeld und am Silo: Laserturm gegen Infanterie und Monster. */
        MG("defense_mg", "laser_tower", 72),
        /** Nahbereichsschutz: HPJ-11, 30-mm-Gatling, holt Granaten und Raketen aus der Luft. */
        CRAM("defense_cram", "hpj_11", 256),
        /** Flugabwehr am Flugfeld: ebenfalls HPJ-11. */
        SAM("defense_sam", "hpj_11", 256),
        /** Panzerabwehr: Wellenturm, schwerer Treffer mit großer Explosion gegen Fahrzeuge. */
        AT("defense_at", "waveforce_tower", 128);

        public final String plan, sbw;
        public final int range;

        Role(String plan, String sbw, int range) {
            this.plan = plan;
            this.sbw = sbw;
            this.range = range;
        }

        @Nullable
        public static Role of(String planType) {
            for (Role r : values()) if (r.plan.equals(planType)) return r;
            return null;
        }

        public EntityType<?> type() {
            return SbwVehicles.type(sbw);
        }
    }

    /** Zerstörte Geschütze: seit wann, um sie nach einer Weile neu aufzustellen. */
    private static final Map<String, Long> MISSING = new HashMap<>();

    private FobDefense() {}

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (e.getServer().getTickCount() % CHECK != 0) return;
        ServerLevel level = e.getServer().overworld();
        if (!FobManager.data(level).founded()) return;
        place(level, false);
        tend(level);
    }

    /**
     * Stellt die Geschütze der gebauten Anlagen auf: neue sofort, zerstörte nach einer ruhigen Weile (now: sofort).
     * Gibt zurück, wie viele aufgestellt wurden. Öffentlich für die Tests.
     */
    public static int place(ServerLevel level, boolean now) {
        FobManager.Data d = FobManager.data(level);
        FobPlan plan = FobPlan.get(level.getServer());
        long time = level.getGameTime();
        int put = 0;
        for (FobPlan.Defense df : plan.defenses) {
            if (!d.stages.contains(df.stage())) continue;
            Role role = Role.of(df.type());
            if (role == null || role.type() == null) continue;
            BlockPos at = FobManager.world(level, df.pos()[0], df.pos()[1], df.pos()[2]);
            if (!level.isLoaded(at) || !level.areEntitiesLoaded(ChunkPos.asLong(at))) continue;
            AutoAimableEntity t = standing(level, at, role);
            if (t != null && !t.isWreck()) {
                MISSING.remove(df.id());
                continue;
            }
            if (d.defenses.contains(df.id()) && !now) {
                if (FobAlarm.on(level)) {
                    MISSING.put(df.id(), time);
                    continue;
                }
                long since = MISSING.computeIfAbsent(df.id(), k -> time);
                if (time - since < REBUILD) continue;
                tell(level, Component.translatable("message.masbw.defense.rebuilt",
                        Component.translatable("entity.superbwarfare." + role.sbw)).withStyle(ChatFormatting.GREEN));
            }
            if (t != null) t.discard();                         // das Wrack räumen
            if (spawn(level, df, role, at) != null) {
                put++;
                MISSING.remove(df.id());
                if (d.defenses.add(df.id())) d.setDirty();
            }
        }
        return put;
    }

    /** Hält die Geschütze bereit: Besitzer und Bereitschaft, Reparatur und Granaten (Strom: FobPower). */
    public static void tend(ServerLevel level) {
        java.util.UUID owner = FobManager.owner(level);
        for (AutoAimableEntity t : level.getEntitiesOfClass(AutoAimableEntity.class, FobManager.area(level), x -> x.isAlive() && !x.isWreck())) {
            if (!posted(t)) continue;
            if (owner != null && !owner.equals(t.getOwnerUUID())) t.setOwnerUUID(owner);
            if (!t.getActive()) t.setActive(true);
            if (!FobAlarm.on(level)) FobServices.service(t, List.of("repair", "arm"));
            else FobServices.service(t, List.of("arm"));
        }
    }

    /** Ein Geschütz der Basis (von ihr aufgestellt), kein selbst hingestelltes. */
    public static boolean posted(Entity e) {
        return e.getPersistentData().getBoolean("masbw_post");
    }

    /** Das Geschütz auf seiner Stellung, wenn es steht (auch als Wrack). */
    @Nullable
    public static AutoAimableEntity standing(ServerLevel level, BlockPos at, Role role) {
        List<AutoAimableEntity> l = level.getEntitiesOfClass(AutoAimableEntity.class, new AABB(at).inflate(2.5),
                v -> v.getType() == role.type() && v.isAlive());
        return l.isEmpty() ? null : l.get(0);
    }

    @Nullable
    private static AutoAimableEntity spawn(ServerLevel level, FobPlan.Defense df, Role role, BlockPos at) {
        if (!(role.type().create(level) instanceof AutoAimableEntity t)) return null;
        BlockPos o = FobManager.world(level, 0, 0, 0), dir = FobManager.world(level, df.out()[0], 0, df.out()[1]);
        float yaw = (float) Math.toDegrees(Math.atan2(-(dir.getX() - o.getX()), dir.getZ() - o.getZ()));
        t.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0f);
        t.getPersistentData().putBoolean("masbw_post", true);
        java.util.UUID owner = FobManager.owner(level);
        if (owner != null) t.setOwnerUUID(owner);
        t.setActive(true);
        // ein neues Geschütz kommt voll geladen; danach füllt die Basis nach
        t.setEnergy(t.getMaxEnergy());
        level.addFreshEntity(t);
        FobServices.service(t, List.of("arm"));
        FobServices.service(t, List.of("arm"));
        FobServices.service(t, List.of("arm"));
        return t;
    }

    /** Für den Lagetisch: stehende Geschütze und geplante (der gebauten Anlagen). */
    public static int[] status(ServerLevel level) {
        FobManager.Data d = FobManager.data(level);
        int up = 0, all = 0;
        for (FobPlan.Defense df : FobPlan.get(level.getServer()).defenses) {
            if (!d.stages.contains(df.stage())) continue;
            Role role = Role.of(df.type());
            if (role == null) continue;
            all++;
            BlockPos at = FobManager.world(level, df.pos()[0], df.pos()[1], df.pos()[2]);
            AutoAimableEntity t = level.isLoaded(at) ? standing(level, at, role) : null;
            if (!level.isLoaded(at) || t != null && !t.isWreck()) up++;
        }
        return new int[]{up, all};
    }

    private static void tell(ServerLevel level, Component c) {
        for (var p : level.players()) if (FobPeace.inBase(level, p.blockPosition())) p.displayClientMessage(c, false);
    }

    /** Für die Tests: Zeitgeber vergessen. */
    public static void reset() {
        MISSING.clear();
    }
}
