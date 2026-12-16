package de.masbw.registry;

import net.minecraftforge.registries.RegistryObject;
import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.SeatEntity;
import de.masbw.entity.SoldierEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;

/** Weitere Entities der Basis; Soldat und Söldner stehen in {@link ModRegistry}, hier nur durchgereicht. */
public final class ModEntities {
    private ModEntities() {}

    public static final DeferredRegister<EntityType<?>> REGISTER = DeferredRegister.create(Registries.ENTITY_TYPE, MaSbw.MODID);

    public static final RegistryObject<EntityType<SoldierEntity>> SOLDIER = ModRegistry.SOLDIER;
    public static final RegistryObject<EntityType<MercenaryEntity>> MERCENARY = ModRegistry.MERCENARY;

    /** Unsichtbarer Sitz auf Bänken und Stühlen (Soldaten in der Freizeit). */
    public static final RegistryObject<EntityType<SeatEntity>> SEAT = REGISTER.register("seat",
            () -> EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC).sized(0.2f, 0.2f).clientTrackingRange(8).noSave().build("seat"));

    /** Der Marschflugkörper aus dem Raketensilo, im Flug. */
    public static final RegistryObject<EntityType<de.masbw.silo.CruiseMissileEntity>> CRUISE_MISSILE = REGISTER.register("cruise_missile",
            () -> EntityType.Builder.<de.masbw.silo.CruiseMissileEntity>of(de.masbw.silo.CruiseMissileEntity::new, MobCategory.MISC)
                    .sized(0.8f, 0.8f).clientTrackingRange(16).updateInterval(1).build("cruise_missile"));

    /** Eine Versorgungskiste am Fallschirm. */
    public static final RegistryObject<EntityType<de.masbw.world.SupplyDropEntity>> SUPPLY_DROP = REGISTER.register("supply_drop",
            () -> EntityType.Builder.<de.masbw.world.SupplyDropEntity>of(de.masbw.world.SupplyDropEntity::new, MobCategory.MISC)
                    .sized(1f, 1f).clientTrackingRange(16).updateInterval(2).build("supply_drop"));
}
