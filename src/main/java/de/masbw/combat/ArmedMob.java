package de.masbw.combat;

import com.atsuishio.superbwarfare.entity.projectile.HandGrenadeEntity;
import com.atsuishio.superbwarfare.entity.projectile.M18SmokeGrenadeEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Ein Kämpfer mit einer SBW-Waffe (Söldner, Soldaten). {@link GunFightGoal} führt ihn; der Kämpfer sagt, auf welche
 * Entfernung er am liebsten kämpft, wie lang seine Feuerstöße sind und ob er seinen Posten verlassen darf.
 */
public interface ArmedMob {
    PathfinderMob self();

    /** Trägt er eine SBW-Waffe in der Hand? */
    default boolean armed() {
        return SbwGuns.isGun(self().getMainHandItem());
    }

    int grenades();

    void setGrenades(int n);

    /** Streuung in Grad, die er dem SBW-Schuss mitgibt (beim Spieler: Hüfte ~ 2-6, Zielen ~ 0-1). */
    float spread(boolean moving);

    /** Bevorzugte Entfernung zum Ziel: {nächste, weiteste}. */
    float[] band();

    /** Wartet auf ruhiges Zielen (und blitzt mit dem Zielfernrohr), kämpft von weit weg. */
    default boolean sniper() {
        return false;
    }

    /** Schüsse in einem Feuerstoß einer Automatikwaffe. */
    default int burst(RandomSource rnd) {
        return 3 + rnd.nextInt(4);
    }

    /** Erster Blick auf ein neues Ziel (ein Offizier funkt es herum). */
    default void engaged(LivingEntity target) {
    }

    /** Ein Posten, von dem er sich im Gefecht nicht weit entfernen darf (null: frei). */
    @Nullable
    default Vec3 post() {
        return null;
    }

    default double postRadius() {
        return GunFightGoal.POST_RADIUS;
    }

    /** Geht zum Nachladen in Deckung. */
    default boolean takesCover() {
        return false;
    }

    /** Darf hier eine Granate landen? (Soldaten werfen nicht auf die eigenen Leute.) */
    default boolean mayGrenade(Vec3 at) {
        return true;
    }

    default SoundSource soundSource() {
        return SoundSource.HOSTILE;
    }

    /** Ein einzelner Schuss mit der SBW-Waffe auf einen Punkt (Schießstand: ohne Ziel, Reserve bleibt voll). */
    static boolean fireAt(PathfinderMob mob, Vec3 aim, float spread) {
        if (!(mob.level() instanceof ServerLevel sl) || !SbwGuns.isGun(mob.getMainHandItem())) return false;
        var d = com.atsuishio.superbwarfare.data.gun.GunData.from(mob.getMainHandItem());
        SbwGuns.topUp(d);
        if (!d.hasEnoughAmmoToShoot(mob)) d.reloadAmmo(null);
        Vec3 eye = mob.getEyePosition();
        mob.getLookControl().setLookAt(aim.x, aim.y, aim.z, 360f, 360f);
        d.shoot(new com.atsuishio.superbwarfare.data.gun.ShootParameters(mob, mob, sl, eye, aim.subtract(eye).normalize(), d, spread,
                false, null, null));
        d.save();
        return true;
    }

    /** Wirft eine SBW-Splittergranate, so dass sie in der Nähe des Punkts landet. */
    static void lob(PathfinderMob mob, Vec3 at, SoundSource src) {
        if (!(mob.level() instanceof ServerLevel sl)) return;
        HandGrenadeEntity g = new HandGrenadeEntity(mob, sl);
        g.setLife(55 + mob.getRandom().nextInt(20));
        throwAt(mob, g, at);
        sl.addFreshEntity(g);
        sl.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.SNOWBALL_THROW, src, 0.6f, 0.6f);
        mob.swing(InteractionHand.MAIN_HAND);
    }

    /** Wirft eine SBW-Rauchgranate (M18) zwischen sich und den Gegner. */
    static void smoke(PathfinderMob mob, Vec3 at, SoundSource src) {
        if (!(mob.level() instanceof ServerLevel sl)) return;
        M18SmokeGrenadeEntity g = new M18SmokeGrenadeEntity(mob, sl, 20);
        throwAt(mob, g, at);
        sl.addFreshEntity(g);
        sl.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.SNOWBALL_THROW, src, 0.6f, 0.6f);
        mob.swing(InteractionHand.MAIN_HAND);
    }

    /** Ein Wurf im Bogen: je weiter, desto steiler und kräftiger. */
    private static void throwAt(PathfinderMob mob, Projectile p, Vec3 at) {
        Vec3 from = mob.getEyePosition().add(0, -0.1, 0);
        p.setPos(from.x, from.y, from.z);
        Vec3 d = at.subtract(from);
        double horiz = d.horizontalDistance();
        float speed = (float) Mth.clamp(0.45 + horiz * 0.045, 0.5, 1.5);
        p.shoot(d.x, d.y + horiz * 0.35, d.z, speed, 2f);
    }
}
