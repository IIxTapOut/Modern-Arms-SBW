package de.masbw.registry;

import net.minecraftforge.registries.RegistryObject;
import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.SoldierEntity;
import de.masbw.soldier.BarracksBlock;
import de.masbw.soldier.RadioItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;

/** Alles, was das Addon registriert. */
public final class ModRegistry {
    private ModRegistry() {}

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MaSbw.MODID);
    public static final DeferredRegister<net.minecraft.world.level.block.Block> BLOCKS = DeferredRegister.create(net.minecraft.core.registries.Registries.BLOCK, MaSbw.MODID);
    public static final DeferredRegister<net.minecraft.world.item.Item> ITEMS = DeferredRegister.create(net.minecraft.core.registries.Registries.ITEM, MaSbw.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MaSbw.MODID);

    public static final RegistryObject<EntityType<SoldierEntity>> SOLDIER = ENTITIES.register("soldier",
            () -> EntityType.Builder.<SoldierEntity>of(SoldierEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f).clientTrackingRange(10).build("soldier"));
    public static final RegistryObject<EntityType<MercenaryEntity>> MERCENARY = ENTITIES.register("mercenary",
            () -> EntityType.Builder.<MercenaryEntity>of(MercenaryEntity::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f).clientTrackingRange(10).build("mercenary"));
    public static final RegistryObject<EntityType<de.masbw.entity.QuartermasterEntity>> QUARTERMASTER = ENTITIES.register("quartermaster",
            () -> EntityType.Builder.<de.masbw.entity.QuartermasterEntity>of(de.masbw.entity.QuartermasterEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f).clientTrackingRange(10).build("quartermaster"));

    public static final RegistryObject<BarracksBlock> BARRACKS = Reg.block(BLOCKS, "barracks", BarracksBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).instrument(NoteBlockInstrument.BASS).strength(2.5f).sound(SoundType.WOOD));

    public static final RegistryObject<BlockItem> BARRACKS_ITEM = Reg.blockItem(ITEMS, BARRACKS);
    public static final RegistryObject<RadioItem> RADIO = Reg.item(ITEMS, "radio", RadioItem::new, new Item.Properties().stacksTo(1));
    public static final RegistryObject<ForgeSpawnEggItem> MERCENARY_SPAWN_EGG = Reg.item(ITEMS, "mercenary_spawn_egg",
            p -> new ForgeSpawnEggItem(MERCENARY, 0x5C5A3E, 0x1E1E1E, p), new Item.Properties());

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.masbw"))
            .icon(() -> RADIO.get().getDefaultInstance())
            .displayItems((params, out) -> {
                out.accept(BARRACKS_ITEM.get());
                out.accept(RADIO.get());
                out.accept(MERCENARY_SPAWN_EGG.get());
                out.accept(de.masbw.registry.ModItems.FOB_PLANNER.get());
                for (var it : de.masbw.registry.ModItems.REGISTER.getEntries())
                    if (it.get() != de.masbw.registry.ModItems.FOB_PLANNER.get())
                        out.accept(it.get());
            })
            .build());

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
    }
}
