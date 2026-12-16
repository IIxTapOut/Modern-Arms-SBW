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
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/**
 * Was Geschosse (TaCZ-Kugeln, SBW-Projektile) mit unseren Kämpfern machen: Kugeln fliegen durch die eigenen Leute
 * (Kommandeur und seine Soldaten, Söldner untereinander), Einschläge dicht neben einem Kämpfer halten ihn nieder, und
 * der Schadensfaktor an der Waffe eines Kämpfers (abgeschwächte Söldner, stärkere eigene Soldaten) wirkt, bei Söldnern
 * auch für ihre Handgranaten.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class CombatEvents {
    private CombatEvents() {}

    @SubscribeEvent
    public static void onHitEntity(ProjectileHitEvent.HitEntity e) {
        Entity owner = e.getOwner();
        Entity target = e.getTarget();
        if (owner == null || target.level().isClientSide) return;
        if ((Config.NO_FRIENDLY_FIRE.get() && friends(owner, target)) || spared(owner, target)) {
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

    @SubscribeEvent
    public static void onGunHurt(com.tacz.guns.api.event.common.EntityHurtByGunEvent.Pre e) {
        if (e.getLogicalSide() != net.minecraftforge.fml.LogicalSide.SERVER) return;
        LivingEntity owner = e.getAttacker();
        Entity target = e.getHurtEntity();
        if (owner == null || target == null) return;
        if ((Config.NO_FRIENDLY_FIRE.get() && friends(owner, target)) || spared(owner, target)) {
            e.setCanceled(true);
            return;
        }
        float f = liveFactor(owner);
        if (owner instanceof net.minecraft.world.entity.player.Player pl) {
            f *= de.masbw.skill.Skills.gunFactor(pl);
            double hs = de.masbw.skill.Skills.stat(pl, "headshot");
            if (hs > 0 && e.isHeadShot()) e.setHeadshotMultiplier((float) (e.getHeadshotMultiplier() + hs));
        }
        if (f != 1f) e.setBaseAmount(e.getBaseAmount() * f);
        // Söldner treffen den Kopf nicht doppelt so hart (gemütlich: die eigene Seite ist stärker)
        if (owner instanceof de.masbw.entity.MercenaryEntity && e.isHeadShot()) e.setHeadshotMultiplier(Math.min(e.getHeadshotMultiplier(), 1.25f));
        nearMiss(owner, target.getBoundingBox().getCenter(), target);
    }

    /**
     * Schadensfaktor im Moment des Treffers, nach den aktuellen Einstellungen (nicht dem, was beim Ausrüsten in die Waffe
     * geschrieben wurde): Soldaten {@link Config#SOLDIER_DAMAGE}; Söldner {@link Config#MERCENARY_DAMAGE}, mit Schrotflinte
     * zusätzlich {@link de.masbw.entity.MercenaryEntity#SHOTGUN_DAMAGE}, Plünderer zusätzlich
     * {@link de.masbw.entity.MercenaryEntity#LOOTER_DAMAGE}; alle anderen der Faktor der Waffe (Spieler: 1).
     */
    public static float liveFactor(LivingEntity owner) {
        if (owner instanceof SoldierEntity s) return Config.SOLDIER_DAMAGE.get().floatValue() * de.masbw.skill.Skills.squadDamage(s);
        if (owner instanceof de.masbw.entity.MercenaryEntity m) {
            float f = Config.MERCENARY_DAMAGE.get().floatValue();
            if ("shotgun".equals(TaczGuns.type(m.getMainHandItem()))) f *= de.masbw.entity.MercenaryEntity.SHOTGUN_DAMAGE;
            if (m.looter()) f *= de.masbw.entity.MercenaryEntity.LOOTER_DAMAGE;
            return f;
        }
        return TaczGuns.damageFactor(owner.getMainHandItem());
    }

    /** Söldner-Handgranaten sind abgeschwächt wie ihre Waffen ({@link de.masbw.Config#MERCENARY_DAMAGE}). */
    @SubscribeEvent
    public static void onGrenadeHurt(net.minecraftforge.event.entity.living.LivingHurtEvent e) {
        if (e.getEntity().level().isClientSide) return;
        if (e.getSource().getDirectEntity() instanceof com.atsuishio.superbwarfare.entity.projectile.HandGrenadeEntity g
                && g.getOwner() instanceof de.masbw.entity.MercenaryEntity)
            e.setAmount(e.getAmount() * de.masbw.Config.MERCENARY_DAMAGE.get().floatValue());
    }

    @SubscribeEvent
    public static void onGunHitBlock(com.tacz.guns.api.event.server.AmmoHitBlockEvent e) {
        Entity owner = e.getAmmo().getOwner();
        if (owner == null || owner.level().isClientSide) return;
        nearMiss(owner, e.getHitResult().getLocation(), null);
    }

    /**
     * Ein friedlicher Söldnerposten und deine Seite treffen sich nicht aus Versehen: ein Söldner des Postens nicht dich
     * oder deine Soldaten (er schießt auf einen Zombie neben dir), deine Soldaten nicht ihn. Schießt du selbst auf ihn,
     * zählt das: Der Posten wird feindlich.
     */
    public static boolean spared(Entity owner, Entity target) {
        if (owner instanceof de.masbw.entity.MercenaryEntity m && m.neutral())
            return target instanceof net.minecraft.world.entity.player.Player || target instanceof SoldierEntity;
        return owner instanceof SoldierEntity && target instanceof de.masbw.entity.MercenaryEntity m && m.neutral();
    }

    /** Gleiche Seite: Kommandeur und Soldaten, oder Söldner untereinander. */
    public static boolean friends(Entity a, Entity b) {
        if (a == b) return false;
        if (SoldierEntity.allied(a, b)) return true;
        return a instanceof de.masbw.entity.MercenaryEntity ma && b instanceof de.masbw.entity.MercenaryEntity mb
                && de.masbw.entity.MercenaryEntity.sameSide(ma, mb);
    }

    private static void nearMiss(Entity owner, Vec3 at, Entity hit) {
        double r = Suppression.RADIUS;
        for (LivingEntity e : owner.level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r),
                e -> e instanceof ArmedMob && e.isAlive() && e != owner && !friends(owner, e))) {
            if (e == hit || e.getBoundingBox().inflate(r).contains(at)) {
                Suppression.hit(e);
                // ein MG-Schütze ab Unteroffizier hält doppelt so stark nieder
                if (owner instanceof SoldierEntity s && s.role() == de.masbw.entity.SoldierRole.MACHINE_GUNNER && s.veteran()) Suppression.hit(e);
            }
        }
    }
}
