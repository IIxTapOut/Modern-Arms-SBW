package de.masbw.combat;

import de.masbw.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Feuergefecht mit einer TaCZ-Waffe – die Taktik aus Modern Arms (Abstand halten, seitlich ausweichen, Deckung zum
 * Nachladen, flankieren, Granaten, Rauch wenn festgenagelt), das Schießen selbst macht TaCZ: Magazin, Nachladen,
 * Verschluss, Kadenz, Projektil, Sound.
 */
public class GunFightGoal extends Goal {
    /** Wie weit sich ein Kämpfer mit Posten von diesem entfernen darf. */
    public static final double POST_RADIUS = 5.0;
    /** Ticks, die ein niedergehaltener Kämpfer nach dem letzten Einschlag unten bleibt. */
    public static final int KEEP_LOW = 40;
    /** So lange (Ticks) außer Sicht, während ein Kamerad dasselbe Ziel bekämpft: einer flankiert. */
    public static final int FLANK_AFTER = 12;
    /** Während einer flankiert, halten die anderen so lange die Front. */
    public static final int HOLD_FRONT = 140;
    /** Ein Flankierer je Ziel. */
    private static final Map<LivingEntity, PathfinderMob> FLANKERS = new WeakHashMap<>();

    private final ArmedMob armed;
    private final PathfinderMob mob;
    private LivingEntity target;
    private int seeTime, unseenTime, cooldown, burstLeft, grenadeCooldown, strafeTime;
    private int keepLow, coverRun, coverCooldown;
    private boolean smokeUsed, strafeLeft, strafeBack, wasReloading;
    @Nullable
    private Vec3 flankTo;
    private int flankTime, flankCooldown, lastHurt;
    /** Ticks, die er noch zur Seite tritt, weil ein Kamerad in der Schusslinie stand. */
    private int blocked;
    private boolean blockedLeft;
    /** Nach dem Ausweichen eine Weile auf der freien Seite bleiben, statt zurück in die Linie zu tänzeln. */
    private int sideStick;
    /** Eben erst blockiert: die Ausweichseite wird einmal gewählt, nicht jeden Tick neu (sonst Zappeln auf der Stelle). */
    private boolean blockedNew;

    public GunFightGoal(ArmedMob armed) {
        this.armed = armed;
        this.mob = armed.self();
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity t = mob.getTarget();
        return t != null && t.isAlive() && armed.armed() && !mob.isPassenger();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        target = mob.getTarget();
        if (target != null) armed.engaged(target);
        mob.setAggressive(true);
        cooldown = 12 + mob.getRandom().nextInt(10); // Reaktionszeit
        smokeUsed = false;
        grenadeCooldown = 60;
    }

    @Override
    public void stop() {
        endFlank();
        crouch(false);
        keepLow = coverRun = 0;
        mob.setAggressive(false);
        mob.getMoveControl().strafe(0, 0);
        mob.getNavigation().stop();
        seeTime = unseenTime = 0;
        target = null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        target = mob.getTarget();
        if (target == null || !armed.armed()) return;
        double dist = mob.distanceTo(target);
        boolean sees = mob.getSensing().hasLineOfSight(target);
        if (sees) {
            seeTime++;
            unseenTime = 0;
        } else {
            seeTime = 0;
            unseenTime++;
        }
        float[] band = armed.band();
        mob.getLookControl().setLookAt(target, 30f, 30f);

        // unter Beschuss: unten bleiben, und wenn es dicht wird, in Deckung springen
        int pinned = Suppression.level(mob);
        if (pinned >= 0) keepLow = KEEP_LOW;
        else if (keepLow > 0) keepLow--;
        crouch(keepLow > 0 && coverRun <= 0);
        if (coverCooldown > 0) coverCooldown--;
        if (coverRun > 0) coverRun--;
        if (pinned >= 1 && coverCooldown <= 0 && coverRun <= 0) {
            coverCooldown = 120 + mob.getRandom().nextInt(60);
            if (seekCover()) coverRun = 30;
            else if (pinned >= 2 && !smokeUsed && dist > 6) {
                // festgenagelt im Freien: Rauch dazwischen
                smokeUsed = true;
                Vec3 to = target.position().subtract(mob.position());
                ArmedMob.smoke(mob, mob.position().add(to.normalize().scale(Math.min(8, dist * 0.35))), armed.soundSource());
                cooldown = Math.max(cooldown, 15);
            }
        }
        // getroffen im Freien: erst aus der Schusslinie
        if (mob.getLastHurtByMobTimestamp() != lastHurt) {
            lastHurt = mob.getLastHurtByMobTimestamp();
            if (mob.tickCount - lastHurt < 2 && coverCooldown <= 0 && coverRun <= 0 && flankTo == null
                    && armed.takesCover() && mob.getHealth() < mob.getMaxHealth() * 0.7f) {
                coverCooldown = 100 + mob.getRandom().nextInt(60);
                if (seekCover()) coverRun = 30;
            }
        }

        ItemStack stack = mob.getMainHandItem();
        TaczGuns.tick(mob);
        boolean reloading = TaczGuns.reloading(mob);
        if (reloading && !wasReloading) {
            burstLeft = 0;
            if (armed.takesCover() && sees) seekCover();
        }
        wasReloading = reloading;

        if (flankCooldown > 0) flankCooldown--;
        if (flank(sees, dist)) {
            // auf dem Weg um die Flanke: geschossen wird erst, wenn das Ziel wieder in Sicht ist
        } else if (!reloading && coverRun <= 0) move(dist, sees, band);
        if (coverRun > 0 && mob.getNavigation().isDone()) coverRun = 0;

        // Granate: wer hinter Deckung sitzt, wird herausgeholt
        if (grenadeCooldown > 0) grenadeCooldown--;
        if (armed.grenades() > 0 && grenadeCooldown <= 0 && dist > 6 && dist < 18
                && (unseenTime > 30 || (sees && mob.getRandom().nextInt(300) == 0)) && armed.mayGrenade(target.position())) {
            armed.setGrenades(armed.grenades() - 1);
            ArmedMob.lob(mob, target.position(), armed.soundSource());
            grenadeCooldown = 200 + mob.getRandom().nextInt(200);
            cooldown = Math.max(cooldown, 15);
        }

        {
            if (reloading) return;
            if (cooldown > 0) {
                cooldown--;
                return;
            }
            boolean sniper = armed.sniper();
            if (sniper && sees && seeTime < 30 && seeTime % 6 == 0 && mob.level() instanceof ServerLevel sl) {
                // Zielfernrohr blitzt: das Zeichen, dass jemand anlegt
                Vec3 g = mob.getEyePosition().add(target.getEyePosition().subtract(mob.getEyePosition()).normalize().scale(0.5));
                sl.sendParticles(ParticleTypes.END_ROD, g.x, g.y, g.z, 1, 0, 0, 0, 0);
            }
            double maxRange = sniper ? 90 : TaczGuns.explosive(stack) ? 60 : 48;
            if (!sees || seeTime < (sniper ? 30 : 5) || dist > maxRange) return;
            boolean moving = mob.getDeltaMovement().horizontalDistanceSqr() > 0.002;
            // stehend über Kimme und Korn (TaCZ braucht dafür einen Moment), im Laufen aus der Hüfte
            com.tacz.guns.api.entity.IGunOperator.fromLivingEntity(mob).aim(!moving);
            if (!TaczGuns.ready(mob)) return;
            // ein Kamerad in der Schusslinie: nicht schießen, zur Seite treten (TaCZ-Kugeln fliegen nicht durch Leute)
            if (friendInLine()) {
                if (blocked <= 0) blockedNew = true;
                blocked = 20;
                return;
            }
            fire(moving, sniper);

            int interval = Math.max(2, (int) Math.round(1200.0 / TaczGuns.rpm(stack)));
            boolean auto = TaczGuns.auto(stack);
            if (auto) {
                if (burstLeft <= 0) burstLeft = armed.burst(mob.getRandom());
                burstLeft--;
                cooldown = burstLeft > 0 ? interval - 1 : 14 + mob.getRandom().nextInt(16);
                // niedergehalten: kürzere Stöße, längere Pausen
                if (pinned >= 2) {
                    burstLeft = Math.min(burstLeft, 1);
                    if (burstLeft <= 0) cooldown += 10 * pinned;
                }
            } else if (TaczGuns.boltAction(stack)) {
                cooldown = Math.max(interval, 22) + mob.getRandom().nextInt(8);
            } else {
                cooldown = Math.max(interval, 7) + mob.getRandom().nextInt(7);
            }
        }
    }

    /** Ein Schuss: vom Auge Richtung Ziel (Körpermitte, beim Scharfschützen etwas höher), Streuung von der KI. */
    private void fire(boolean moving, boolean sniper) {
        if (!(mob.level() instanceof ServerLevel)) return;
        Vec3 eye = mob.getEyePosition();
        Vec3 aim = target.getBoundingBox().getCenter().add(0, target.getBbHeight() * (sniper ? 0.25 : 0.1), 0);
        // ein bewegtes Ziel ein wenig vorhalten
        aim = aim.add(target.getDeltaMovement().scale(Math.min(6, eye.distanceTo(aim) / 12)));
        mob.lookAt(target, 360f, 360f);
        float spread = armed.spread(moving) * Suppression.spreadFactor(mob) * Config.AIM_ERROR.get().floatValue();
        if (mob.getPose() == Pose.CROUCHING) spread *= 0.8f;
        TaczGuns.fire(mob, aim, spread, !moving);
    }

    /** Auf welcher Seite der Linie zum Ziel die Kameraden stehen (positiv: links, vom Schützen aus gesehen). */
    private double sideOfFriend() {
        Vec3 to = target.position().subtract(mob.position());
        double sum = 0;
        for (LivingEntity e : mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(16),
                e -> e != mob && e.isAlive() && CombatEvents.friends(mob, e))) {
            Vec3 d = e.position().subtract(mob.position());
            sum += to.x * d.z - to.z * d.x;
        }
        return sum == 0 ? (mob.getRandom().nextBoolean() ? 1 : -1) : sum;
    }

    /** Steht ein Kamerad (oder der Kommandeur) zwischen ihm und dem Ziel? */
    private boolean friendInLine() {
        Vec3 eye = mob.getEyePosition(), aim = target.getBoundingBox().getCenter();
        for (LivingEntity e : mob.level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(eye, aim).inflate(1),
                e -> e != mob && e != target && e.isAlive() && CombatEvents.friends(mob, e)))
            if (e.getBoundingBox().inflate(0.3).clip(eye, aim).isPresent()) return true;
        return false;
    }

    /** Herankommen, zurückweichen oder seitlich ausweichen – im bevorzugten Abstand und in Reichweite des Postens. */
    private void move(double dist, boolean sees, float[] band) {
        Vec3 post = armed.post();
        if (blocked > 0) {
            // weg von der Linie zum Ziel, auf die Seite, auf der kein Kamerad steht
            if (blockedNew) {
                blockedNew = false;
                blockedLeft = sideOfFriend() < 0;
                sideStick = 80;
            }
            blocked--;
            mob.getNavigation().stop();
            mob.getMoveControl().strafe(0, blockedLeft ? 0.6f : -0.6f);
            return;
        }
        if (post != null) {
            if (mob.position().distanceToSqr(post) > armed.postRadius() * armed.postRadius()) {
                mob.getMoveControl().strafe(0, 0);
                mob.getNavigation().moveTo(post.x, post.y, post.z, 1.1);
                return;
            }
            if (!sees || dist > band[1] || armed.postRadius() < 2) {
                mob.getNavigation().stop();
                mob.getMoveControl().strafe(0, 0);
                return;
            }
        }
        if (!sees && unseenTime < HOLD_FRONT && friendFlanking()) {
            mob.getNavigation().stop();
            mob.getMoveControl().strafe(0, 0);
            crouch(true);
        } else if (!sees || dist > band[1]) {
            mob.getMoveControl().strafe(0, 0);
            mob.getNavigation().moveTo(target, 1.0);
        } else if (dist < band[0]) {
            mob.getNavigation().stop();
            Vec3 away = DefaultRandomPos.getPosAway(mob, 8, 4, target.position());
            if (away != null && (post == null || away.distanceToSqr(post) < armed.postRadius() * armed.postRadius()))
                mob.getNavigation().moveTo(away.x, away.y, away.z, 1.1);
        } else {
            mob.getNavigation().stop();
            if (armed.holdsGround()) {
                // MG und Scharfschütze: stehen bleiben, über Kimme und Korn. Nicht von selbst ducken: hinter halbhoher
                // Deckung verlöre er dabei das Ziel aus den Augen (geduckt wird nur, wenn er niedergehalten wird)
                mob.getMoveControl().strafe(0, 0);
                return;
            }
            if (sideStick > 0) {
                // eben einem Kameraden aus der Linie gegangen: stehen bleiben und schießen, nicht zurücktänzeln
                sideStick--;
                mob.getMoveControl().strafe(0, 0);
                return;
            }
            if (--strafeTime <= 0) {
                strafeTime = 20 + mob.getRandom().nextInt(30);
                strafeLeft = mob.getRandom().nextBoolean();
                strafeBack = mob.getRandom().nextFloat() < 0.3f;
            }
            mob.getMoveControl().strafe(strafeBack ? -0.3f : 0.1f, strafeLeft ? 0.45f : -0.45f);
        }
    }

    /** Das Ziel ist abgetaucht und ein Kamerad ist noch dran: einer arbeitet sich seitlich herum. */
    private boolean flank(boolean sees, double dist) {
        if (flankTo != null) {
            if (sees || --flankTime <= 0 || mob.position().distanceToSqr(flankTo) < 4.0) {
                endFlank();
                flankCooldown = 160 + mob.getRandom().nextInt(80);
                return false;
            }
            if (mob.getNavigation().isDone() && !mob.getNavigation().moveTo(flankTo.x, flankTo.y, flankTo.z, 1.2)) {
                endFlank();
                flankCooldown = 100;
                return false;
            }
            return true;
        }
        if (!Config.FLANKING.get()) return false;
        if (sees || unseenTime < FLANK_AFTER || flankCooldown > 0 || coverRun > 0 || armed.post() != null || armed.sniper() || dist > 40)
            return false;
        PathfinderMob other = FLANKERS.get(target);
        if (other != null && other != mob && other.isAlive() && other.getTarget() == target) return false;
        if (!friendOnTarget()) return false;
        Vec3 to = flankPoint(dist);
        flankCooldown = 60;
        if (to == null || !mob.getNavigation().moveTo(to.x, to.y, to.z, 1.2)) return false;
        mob.getMoveControl().strafe(0, 0);
        crouch(false);
        flankTo = to;
        flankTime = 200;
        FLANKERS.put(target, mob);
        return true;
    }

    private void endFlank() {
        if (target != null && FLANKERS.get(target) == mob) FLANKERS.remove(target);
        if (flankTo != null) mob.getNavigation().stop();
        flankTo = null;
    }

    private boolean friendFlanking() {
        PathfinderMob f = FLANKERS.get(target);
        return f != null && f != mob && f.isAlive() && f.getTarget() == target;
    }

    private boolean friendOnTarget() {
        return !mob.level().getEntitiesOfClass(PathfinderMob.class, mob.getBoundingBox().inflate(32),
                m -> m != mob && m.getClass() == mob.getClass() && m.isAlive() && m.getTarget() == target).isEmpty();
    }

    /** Ein Punkt seitlich vom Ziel, auf Kampfentfernung, mit freier Sicht. */
    @Nullable
    private Vec3 flankPoint(double dist) {
        Vec3 t = target.position();
        Vec3 dir = mob.position().subtract(t).multiply(1, 0, 1);
        if (dir.lengthSqr() < 1e-4) return null;
        dir = dir.normalize();
        double r = Mth.clamp(dist, 5, 16);
        int first = mob.getRandom().nextBoolean() ? 1 : -1;
        Vec3 eye = target.getEyePosition();
        for (double rr : new double[]{r, r * 0.65}) {
            for (int side : new int[]{first, -first}) {
                for (double deg : new double[]{75, 100, 50}) {
                    double a = Math.toRadians(deg * side);
                    Vec3 dd = new Vec3(dir.x * Math.cos(a) - dir.z * Math.sin(a), 0, dir.x * Math.sin(a) + dir.z * Math.cos(a));
                    Vec3 spot = ground(t.add(dd.scale(rr)));
                    if (spot == null) continue;
                    var hit = mob.level().clip(new ClipContext(spot.add(0, mob.getEyeHeight(), 0), eye, ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE, mob));
                    if (hit.getType() == HitResult.Type.MISS) return spot;
                }
            }
        }
        return null;
    }

    @Nullable
    private Vec3 ground(Vec3 at) {
        var level = mob.level();
        int x = Mth.floor(at.x), z = Mth.floor(at.z), y0 = Mth.floor(mob.getY());
        for (int dy = 3; dy >= -5; dy--) {
            BlockPos p = new BlockPos(x, y0 + dy, z);
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) continue;
            if (!level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) continue;
            BlockPos below = p.below();
            var floor = level.getBlockState(below);
            if (floor.isFaceSturdy(level, below, Direction.UP) && !floor.is(Blocks.BARRIER)) return new Vec3(x + 0.5, p.getY(), z + 0.5);
        }
        return null;
    }

    private void crouch(boolean low) {
        Pose want = low ? Pose.CROUCHING : Pose.STANDING;
        if (mob.getPose() != want && (mob.getPose() == Pose.STANDING || mob.getPose() == Pose.CROUCHING)) mob.setPose(want);
    }

    /** Eine Stelle in der Nähe, die das Ziel nicht sieht (Mauer, Baum, Hügel). */
    private boolean seekCover() {
        if (target == null) return false;
        Vec3 eye = target.getEyePosition();
        Vec3 post = armed.post();
        for (int i = 0; i < 14; i++) {
            Vec3 p = DefaultRandomPos.getPosAway(mob, 7, 3, target.position());
            if (p == null) continue;
            if (post != null && p.distanceToSqr(post) > armed.postRadius() * armed.postRadius()) continue;
            Vec3 head = p.add(0, mob.getEyeHeight(), 0);
            var hit = mob.level().clip(new ClipContext(eye, head, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target));
            if (hit.getType() == HitResult.Type.MISS) continue;
            mob.getMoveControl().strafe(0, 0);
            mob.getNavigation().moveTo(p.x, p.y, p.z, 1.25);
            return true;
        }
        return false;
    }
}
