package de.masbw.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * An invisible seat on a bench or chair (stairs): a soldier off duty sits on it (riding it), and it goes away as
 * soon as nobody sits on it any more. Never saved.
 */
public class SeatEntity extends Entity {
    public SeatEntity(EntityType<? extends SeatEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    public void defineSynchedData() {}

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (tickCount > 20 && getPassengers().isEmpty() || tickCount > 24000)) discard();
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {}

    @Override
    public void addAdditionalSaveData(CompoundTag t) {}

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public double getPassengersRidingOffset() {
        return 0;
    }
}
