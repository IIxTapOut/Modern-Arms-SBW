package de.masbw.fob;

import de.masbw.Config;
import de.masbw.MaSbw;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Die Basis ist explosionsfest (Einstellung {@link Config#BASE_BLAST_PROOF}): Explosionen (Granaten der Soldaten,
 * Creeper, TNT, SBW-Granaten und Raketen) zerstören in der Basis keine Blöcke, Lebewesen und Fahrzeuge nehmen aber
 * weiter Schaden. Abbauen von Hand geht wie immer.
 * <p>
 * Zwei Wege, auf denen Blöcke sonst brechen:
 * <ul>
 *     <li>Explosionen: aus der Liste der Blöcke, die sie sprengen würde, fliegt alles heraus, was in der Basis liegt
 *     ({@link ExplosionEvent.Detonate}; auch Feuer entsteht dann dort nicht).</li>
 *     <li>Geschosse, die einen getroffenen Block selbst brechen (SBW-Granaten, Kanonen, Bomben): Beim Einschlag in der
 *     Basis merken wir uns die Blöcke rundum ({@link #AROUND}), was am Ende des Ticks fehlt, kommt mit Inhalt zurück,
 *     und die Gegenstände, die beim Brechen herausfallen würden, entstehen nicht.</li>
 * </ul>
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class FobBlastProof {
    /** Halbe Kantenlänge des Würfels um einen Einschlag, der zurückgesetzt wird. */
    public static final int AROUND = 3;

    private record Saved(BlockState state, @Nullable CompoundTag nbt) {}

    /** Die Blöcke um die Einschläge dieses Ticks (der erste Stand zählt). */
    private static final Map<BlockPos, Saved> SAVED = new HashMap<>();
    /** Wo in diesem Tick herausfallende Gegenstände nicht entstehen. */
    private static final List<AABB> WATCH = new ArrayList<>();
    private static long tick = -1;
    /** Für die Tests: zurückgesetzte Blöcke und herausgenommene Explosionsblöcke. */
    public static int restored, spared;

    private FobBlastProof() {}

    private static boolean on(ServerLevel level) {
        return Config.BASE_BLAST_PROOF.get() && level == level.getServer().overworld() && FobManager.data(level).founded;
    }

    /** Vor FobRepair (das sich sonst gesprengte Blöcke merkt), nach GentleShells ist egal. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void detonate(ExplosionEvent.Detonate e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !on(level)) return;
        int before = e.getAffectedBlocks().size();
        e.getAffectedBlocks().removeIf(p -> FobPeace.inBase(level, p));
        spared += before - e.getAffectedBlocks().size();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void impact(ProjectileImpactEvent e) {
        if (e.getRayTraceResult().getType() != HitResult.Type.BLOCK) return;
        if (!(e.getProjectile().level() instanceof ServerLevel level) || !on(level)) return;
        BlockPos hit = ((BlockHitResult) e.getRayTraceResult()).getBlockPos();
        if (!FobPeace.inBase(level, hit)) return;
        if (tick != level.getGameTime()) {
            flush(level);
            tick = level.getGameTime();
        }
        for (BlockPos p : BlockPos.betweenClosed(hit.offset(-AROUND, -AROUND, -AROUND), hit.offset(AROUND, AROUND, AROUND))) {
            if (SAVED.containsKey(p)) continue;
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !FobPeace.inBase(level, p)) continue;
            BlockEntity be = level.getBlockEntity(p);
            SAVED.put(p.immutable(), new Saved(s, be == null ? null : be.saveWithoutMetadata()));
        }
        WATCH.add(new AABB(hit).inflate(AROUND + 0.5));
    }

    /** Was beim Brechen herausfällt (Block, Truheninhalt), entsteht nicht: der Block kommt ja zurück. */
    @SubscribeEvent
    public static void drop(EntityJoinLevelEvent e) {
        if (WATCH.isEmpty() || !(e.getEntity() instanceof ItemEntity item) || !(e.getLevel() instanceof ServerLevel level)) return;
        if (level.getGameTime() != tick || item.tickCount > 0) return;
        for (AABB b : WATCH)
            if (b.contains(item.position())) {
                e.setCanceled(true);
                return;
            }
    }

    @SubscribeEvent
    public static void endTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && !SAVED.isEmpty()) flush(e.getServer().overworld());
    }

    private static void flush(ServerLevel level) {
        for (var en : SAVED.entrySet()) {
            BlockPos p = en.getKey();
            BlockState now = level.getBlockState(p);
            Saved was = en.getValue();
            if (now == was.state() || !(now.isAir() || now.canBeReplaced())) continue;
            level.setBlock(p, was.state(), 2);
            if (was.nbt() != null) {
                BlockEntity be = level.getBlockEntity(p);
                if (be != null) {
                    be.load(was.nbt());
                    be.setChanged();
                }
            }
            restored++;
        }
        SAVED.clear();
        WATCH.clear();
    }
}
