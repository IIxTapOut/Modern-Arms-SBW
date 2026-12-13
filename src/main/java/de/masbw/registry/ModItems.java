package de.masbw.registry;

import de.masbw.MaSbw;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Gegenstände der Basis: Blockitems, Stützpunkt-Planer, Kanister. */
public final class ModItems {
    private ModItems() {}

    public static final DeferredRegister.Items REGISTER = DeferredRegister.createItems(MaSbw.MODID);

    public static final DeferredItem<BlockItem> SANDBAGS = REGISTER.registerSimpleBlockItem(ModBlocks.SANDBAGS);
    public static final DeferredItem<BlockItem> BARBED_WIRE = REGISTER.registerSimpleBlockItem(ModBlocks.BARBED_WIRE);
    public static final DeferredItem<BlockItem> CHAIN_LINK_FENCE = REGISTER.registerSimpleBlockItem(ModBlocks.CHAIN_LINK_FENCE);
    public static final DeferredItem<BlockItem> CHAIN_LINK_FENCE_TOP = REGISTER.registerSimpleBlockItem(ModBlocks.CHAIN_LINK_FENCE_TOP);
    public static final DeferredItem<BlockItem> HESCO_BARRIER = REGISTER.registerSimpleBlockItem(ModBlocks.HESCO_BARRIER);
    public static final DeferredItem<BlockItem> CORRUGATED_METAL = REGISTER.registerSimpleBlockItem(ModBlocks.CORRUGATED_METAL);
    public static final DeferredItem<BlockItem> CORRUGATED_METAL_SLAB = REGISTER.registerSimpleBlockItem(ModBlocks.CORRUGATED_METAL_SLAB);
    public static final DeferredItem<BlockItem> CORRUGATED_METAL_STAIRS = REGISTER.registerSimpleBlockItem(ModBlocks.CORRUGATED_METAL_STAIRS);
    public static final DeferredItem<BlockItem> OLIVE_METAL = REGISTER.registerSimpleBlockItem(ModBlocks.OLIVE_METAL);
    public static final DeferredItem<BlockItem> OLIVE_METAL_SLAB = REGISTER.registerSimpleBlockItem(ModBlocks.OLIVE_METAL_SLAB);
    public static final DeferredItem<BlockItem> OLIVE_METAL_STAIRS = REGISTER.registerSimpleBlockItem(ModBlocks.OLIVE_METAL_STAIRS);
    public static final DeferredItem<BlockItem> ASPHALT = REGISTER.registerSimpleBlockItem(ModBlocks.ASPHALT);
    public static final DeferredItem<BlockItem> ASPHALT_LINE = REGISTER.registerSimpleBlockItem(ModBlocks.ASPHALT_LINE);
    public static final DeferredItem<BlockItem> CONCRETE_PLATE = REGISTER.registerSimpleBlockItem(ModBlocks.CONCRETE_PLATE);
    public static final DeferredItem<BlockItem> PAVING_STONES = REGISTER.registerSimpleBlockItem(ModBlocks.PAVING_STONES);
    public static final DeferredItem<BlockItem> PLYWOOD = REGISTER.registerSimpleBlockItem(ModBlocks.PLYWOOD);
    public static final DeferredItem<BlockItem> SITUATION_BOARD = REGISTER.registerSimpleBlockItem(ModBlocks.SITUATION_BOARD);
    public static final DeferredItem<BlockItem> CHAIN_LINK_GATE = REGISTER.registerSimpleBlockItem(ModBlocks.CHAIN_LINK_GATE);
    public static final DeferredItem<BlockItem> BOOM_BARRIER = REGISTER.registerSimpleBlockItem(ModBlocks.BOOM_BARRIER);
    public static final DeferredItem<BlockItem> SLIDING_GATE = REGISTER.registerSimpleBlockItem(ModBlocks.SLIDING_GATE);
    public static final DeferredItem<BlockItem> GATE_HOUSING = REGISTER.registerSimpleBlockItem(ModBlocks.GATE_HOUSING);
    public static final DeferredItem<BlockItem> FLOODLIGHT = REGISTER.registerSimpleBlockItem(ModBlocks.FLOODLIGHT);
    public static final DeferredItem<BlockItem> GENERATOR = REGISTER.registerSimpleBlockItem(ModBlocks.GENERATOR);
    public static final DeferredItem<BlockItem> VEHICLE_TERMINAL = REGISTER.registerSimpleBlockItem(ModBlocks.VEHICLE_TERMINAL);
    public static final DeferredItem<BlockItem> T_WALL = REGISTER.registerSimpleBlockItem(ModBlocks.T_WALL);
    public static final DeferredItem<BlockItem> T_WALL_BASE = REGISTER.registerSimpleBlockItem(ModBlocks.T_WALL_BASE);
    public static final DeferredItem<BlockItem> FUEL_PUMP = REGISTER.registerSimpleBlockItem(ModBlocks.FUEL_PUMP);
    public static final DeferredItem<BlockItem> RANGE_TARGET = REGISTER.registerSimpleBlockItem(ModBlocks.RANGE_TARGET);
    public static final DeferredItem<BlockItem> PIPE = REGISTER.registerSimpleBlockItem(ModBlocks.PIPE);
    public static final DeferredItem<BlockItem> WARNING_LIGHT = REGISTER.registerSimpleBlockItem(ModBlocks.WARNING_LIGHT);
    public static final DeferredItem<BlockItem> SIREN = REGISTER.registerSimpleBlockItem(ModBlocks.SIREN);
    public static final DeferredItem<BlockItem> LOUDSPEAKER = REGISTER.registerSimpleBlockItem(ModBlocks.LOUDSPEAKER);
    public static final DeferredItem<BlockItem> FOB_COMMAND = REGISTER.registerSimpleBlockItem(ModBlocks.FOB_COMMAND);
    public static final DeferredItem<BlockItem> SUPPLY_CRATE = REGISTER.registerSimpleBlockItem(ModBlocks.SUPPLY_CRATE);
    public static final DeferredItem<BlockItem> REFINERY = REGISTER.registerSimpleBlockItem(ModBlocks.REFINERY);
    public static final DeferredItem<BlockItem> AMMO_CRATE = REGISTER.registerSimpleBlockItem(ModBlocks.AMMO_CRATE);
    public static final DeferredItem<de.masbw.fob.FobPlannerItem> FOB_PLANNER = REGISTER.registerItem("fob_planner",
            de.masbw.fob.FobPlannerItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<de.masbw.fob.JerryCanItem> JERRY_CAN = REGISTER.register("jerry_can",
            () -> new de.masbw.fob.JerryCanItem(new Item.Properties().stacksTo(1).component(ModComponents.FUEL.get(), 0)));
    public static final DeferredItem<de.masbw.map.MilitaryMapItem> MILITARY_MAP = REGISTER.registerItem("military_map",
            de.masbw.map.MilitaryMapItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<BlockItem> LAUNCH_CONSOLE = REGISTER.registerSimpleBlockItem(ModBlocks.LAUNCH_CONSOLE);
    /** Marschflugkörper für das Raketensilo der Basis. */
    public static final DeferredItem<de.masbw.silo.CruiseMissileItem> CRUISE_MISSILE = REGISTER.registerItem("cruise_missile",
            de.masbw.silo.CruiseMissileItem::new, new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE));
    public static final DeferredItem<BlockItem> OUTPOST_RADIO = REGISTER.registerSimpleBlockItem(ModBlocks.OUTPOST_RADIO);
    public static final DeferredItem<de.masbw.fob.OutpostPlannerItem> OUTPOST_PLANNER = REGISTER.registerItem("outpost_planner",
            de.masbw.fob.OutpostPlannerItem::new, new Item.Properties().stacksTo(1));
}
