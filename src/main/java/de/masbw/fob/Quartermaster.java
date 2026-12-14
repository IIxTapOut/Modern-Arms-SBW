package de.masbw.fob;

import de.masbw.MaSbw;
import de.masbw.entity.QuartermasterEntity;
import de.masbw.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Sobald das Lager (depot_1) steht, steht dort ein Quartiermeister neben den Kisten. Fehlt er (oder ist das Lager neu
 * gebaut), stellt die Basis alle zehn Sekunden einen neuen hin, aber nur, wenn das Lager geladen ist.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class Quartermaster {
    private Quartermaster() {}

    static final int INTERVAL = 200;

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.getServer().getTickCount() % INTERVAL != 37) return;
        ensure(e.getServer().overworld());
    }

    /** Stellt den Quartiermeister hin, wenn das Lager steht und er fehlt. Gibt ihn zurück (oder null). Öffentlich für Tests. */
    @Nullable
    public static QuartermasterEntity ensure(ServerLevel level) {
        if (!FobManager.data(level).founded || !FobManager.stages(level).contains("depot_1")) return null;
        BlockPos spot = spot(level);
        if (spot == null || !level.isPositionEntityTicking(spot)) return null;
        List<QuartermasterEntity> there = level.getEntitiesOfClass(QuartermasterEntity.class, new AABB(spot).inflate(24));
        if (!there.isEmpty()) {
            for (int i = 1; i < there.size(); i++) there.get(i).discard();
            return there.get(0);
        }
        QuartermasterEntity q = ModRegistry.QUARTERMASTER.get().create(level);
        if (q == null) return null;
        q.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0f, 0f);
        level.addFreshEntity(q);
        return q;
    }

    /** Ein Platz zum Stehen nahe einer Kiste des Lagers (bis 3 Blöcke daneben, auch auf Teppich oder Stufe). */
    @Nullable
    public static BlockPos spot(ServerLevel level) {
        for (Container c : FobRepair.depot(level)) {
            if (!(c instanceof BlockEntity be)) continue;
            BlockPos chest = be.getBlockPos();
            for (int r = 1; r <= 3; r++)
                for (int dy = 0; dy >= -1; dy--)
                    for (int dx = -r; dx <= r; dx++)
                        for (int dz = -r; dz <= r; dz++) {
                            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                            BlockPos p = chest.offset(dx, dy, dz);
                            if (stand(level, p)) return p;
                        }
        }
        return null;
    }

    static boolean stand(ServerLevel level, BlockPos p) {
        var here = level.getBlockState(p).getCollisionShape(level, p);
        if (!here.isEmpty() && here.max(Direction.Axis.Y) > 0.5) return false;
        if (!level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) return false;
        if (!level.getFluidState(p).isEmpty()) return false;
        return !here.isEmpty() || level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP);
    }
}
