package de.masbw.registry;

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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Alles, was das Addon registriert. */
public final class ModRegistry {
    private ModRegistry() {}

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MaSbw.MODID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MaSbw.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MaSbw.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MaSbw.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<SoldierEntity>> SOLDIER = ENTITIES.register("soldier",
            () -> EntityType.Builder.<SoldierEntity>of(SoldierEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f).eyeHeight(1.62f).ridingOffset(-0.6f).clientTrackingRange(10).build("soldier"));
    public static final DeferredHolder<EntityType<?>, EntityType<MercenaryEntity>> MERCENARY = ENTITIES.register("mercenary",
            () -> EntityType.Builder.<MercenaryEntity>of(MercenaryEntity::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f).eyeHeight(1.62f).ridingOffset(-0.6f).clientTrackingRange(10).build("mercenary"));

    public static final DeferredBlock<BarracksBlock> BARRACKS = BLOCKS.registerBlock("barracks", BarracksBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).instrument(NoteBlockInstrument.BASS).strength(2.5f).sound(SoundType.WOOD));

    public static final DeferredItem<BlockItem> BARRACKS_ITEM = ITEMS.registerSimpleBlockItem(BARRACKS);
    public static final DeferredItem<RadioItem> RADIO = ITEMS.registerItem("radio", RadioItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<DeferredSpawnEggItem> MERCENARY_SPAWN_EGG = ITEMS.registerItem("mercenary_spawn_egg",
            p -> new DeferredSpawnEggItem(MERCENARY, 0x5C5A3E, 0x1E1E1E, p), new Item.Properties());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.masbw"))
            .icon(() -> RADIO.get().getDefaultInstance())
            .displayItems((params, out) -> {
                out.accept(BARRACKS_ITEM);
                out.accept(RADIO);
                out.accept(MERCENARY_SPAWN_EGG);
                out.accept(de.masbw.registry.ModItems.FOB_PLANNER);
                out.accept(de.masbw.registry.ModItems.JERRY_CAN);
                for (var it : de.masbw.registry.ModItems.REGISTER.getEntries())
                    if (it.get() != de.masbw.registry.ModItems.FOB_PLANNER.get() && it.get() != de.masbw.registry.ModItems.JERRY_CAN.get())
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
