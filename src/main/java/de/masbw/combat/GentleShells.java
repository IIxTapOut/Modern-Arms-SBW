package de.masbw.combat;

import com.atsuishio.superbwarfare.entity.projectile.SmallCannonShellEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.MaSbw;
import de.masbw.fob.SbwVehicles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import java.lang.reflect.Method;

/**
 * Die 30-mm-Granaten des HPJ-11 zerstören kein Gelände: Sie explodieren wie gewohnt mit Flächenwirkung gegen Gegner,
 * Fahrzeuge und Flugkörper, lassen aber Blöcke stehen (Zaun, Basis, Landschaft). Gilt für jedes HPJ-11, ob die Basis
 * es lenkt oder ein Spieler darin sitzt.
 * <p>
 * SBW bricht Blöcke an zwei Stellen: beim Treffer auf einen Block direkt ({@code destroyBlock}, je nach Härte) und in
 * der Explosion. Den Blocktreffer fangen wir vor SBW ab ({@link ProjectileImpactEvent}) und lassen die Granate dort mit
 * SBWs eigener Explosion zerplatzen, so wie sie es bei einem Treffer auf ein Lebewesen tut (das bricht keine Blöcke);
 * aus der Explosion selbst nehmen wir die Blöcke heraus ({@link ExplosionEvent.Detonate}).
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class GentleShells {
    /** Markierung an einer Granate aus einem HPJ-11. */
    public static final String TAG = "masbw_ohne_gelaende";
    /** Wie weit eine neue Granate vom HPJ-11 weg sein darf (die Mündung liegt etwa 2,6 Blöcke vor dem Turm). */
    public static final double NEAR = 5;
    /** Für die Tests: abgefangene Blocktreffer. */
    public static int caught;

    private static Method explode;

    private GentleShells() {}

    @SubscribeEvent
    public static void spawn(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof SmallCannonShellEntity shell)) return;
        var hpj = SbwVehicles.type("hpj_11");
        if (hpj == null) return;
        if (!e.getLevel().getEntitiesOfClass(VehicleEntity.class, shell.getBoundingBox().inflate(NEAR),
                v -> v.getType() == hpj).isEmpty()) shell.addTag(TAG);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void impact(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof SmallCannonShellEntity shell) || !shell.getTags().contains(TAG)) return;
        if (!(shell.level() instanceof ServerLevel) || e.getRayTraceResult().getType() != HitResult.Type.BLOCK) return;
        e.setImpactResult(ProjectileImpactEvent.ImpactResult.STOP_AT_CURRENT_NO_DAMAGE);   // SBWs onHitBlock fällt aus
        Vec3 at = e.getRayTraceResult().getLocation();
        try {
            if (explode == null) {
                explode = SmallCannonShellEntity.class.getDeclaredMethod("causeExplode", Vec3.class, boolean.class);
                explode.setAccessible(true);
            }
            explode.invoke(shell, at, true);                                                    // true: Blöcke bleiben
        } catch (ReflectiveOperationException ex) {
            MaSbw.LOG.warn("HPJ-11-Granate: SBW-Explosion nicht erreichbar ({}), sie verpufft", ex.toString());
        }
        caught++;
        shell.discard();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void detonate(ExplosionEvent.Detonate e) {
        Entity src = e.getExplosion().getExploder();
        if (src != null && src.getTags().contains(TAG)) e.getAffectedBlocks().clear();
    }
}
