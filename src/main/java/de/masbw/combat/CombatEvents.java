package de.masbw.combat;

import com.atsuishio.superbwarfare.api.event.ProjectileHitEvent;
import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * Was SBW-Projektile mit unseren Kämpfern machen: Kugeln fliegen durch die eigenen Leute (Kommandeur und seine
 * Soldaten, Söldner untereinander), und Einschläge dicht neben einem Kämpfer halten ihn nieder.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class CombatEvents {
    private CombatEvents() {}

    @SubscribeEvent
    public static void onHitEntity(ProjectileHitEvent.HitEntity e) {
        Entity owner = e.getOwner();
        Entity target = e.getTarget();
        if (owner == null || target.level().isClientSide) return;
        if (Config.NO_FRIENDLY_FIRE.get() && friends(owner, target)) {
            e.setCanceled(true);
            return;
        }
        nearMiss(owner, e.getHitVec(), target);
    }

    @SubscribeEvent
    public static void onHitBlock(ProjectileHitEvent.HitBlock e) {
        Entity owner = e.getOwner();
        if (owner == null || owner.level().isClientSide) return;
        nearMiss(owner, e.getHitVec(), null);
    }

    /** Gleiche Seite: Kommandeur und Soldaten, oder Söldner untereinander. */
    public static boolean friends(Entity a, Entity b) {
        if (a == b) return false;
        if (SoldierEntity.allied(a, b)) return true;
        return a instanceof de.masbw.entity.MercenaryEntity && b instanceof de.masbw.entity.MercenaryEntity;
    }

    private static void nearMiss(Entity owner, Vec3 at, Entity hit) {
        double r = Suppression.RADIUS;
        for (LivingEntity e : owner.level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r),
                e -> e instanceof ArmedMob && e.isAlive() && e != owner && !friends(owner, e))) {
            if (e == hit || e.getBoundingBox().inflate(r).contains(at)) Suppression.hit(e);
        }
    }
}
