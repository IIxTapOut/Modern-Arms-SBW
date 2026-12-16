package de.masbw.world;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Eine Versorgungskiste am Fallschirm: sinkt langsam, pendelt ein wenig und wird beim Aufsetzen zur Kiste mit Beute
 * (siehe {@link SupplyDrops#land}).
 */
public class SupplyDropEntity extends Entity {
    /** Sinkgeschwindigkeit (Blöcke je Tick). */
    public static final double SINK = 0.16;

    public SupplyDropEntity(EntityType<? extends SupplyDropEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    public void tick() {
        super.tick();
        // für Fotos: in der Luft stehen bleiben
        if (getPersistentData().getBoolean("masbw_hover")) return;
        double sway = Math.sin(tickCount * 0.05) * 0.02;
        setDeltaMovement(sway, -SINK, Math.cos(tickCount * 0.04) * 0.02);
        move(MoverType.SELF, getDeltaMovement());
        if (level() instanceof ServerLevel sl) {
            if (tickCount % 4 == 0)
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, getX(), getY(), getZ(), 1, 0.1, 0.1, 0.1, 0.01);
            if (onGround() || isInWater() || tickCount > 6000) {
                SupplyDrops.land(sl, BlockPos.containing(getX(), getY() + 0.2, getZ()));
                discard();
            }
        }
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 256 * 256;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {}

}
