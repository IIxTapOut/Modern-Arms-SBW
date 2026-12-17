package de.masbw.registry;

import net.minecraftforge.registries.RegistryObject;
import de.masbw.MaSbw;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;

/** Gegenstände der Basis: Blockitems, Stützpunkt-Planer, Kanister. */
public final class ModItems {
    private ModItems() {}

    public static final DeferredRegister<net.minecraft.world.item.Item> REGISTER = DeferredRegister.create(net.minecraft.core.registries.Registries.ITEM, MaSbw.MODID);

    public static final RegistryObject<BlockItem> SANDBAGS = Reg.blockItem(REGISTER, ModBlocks.SANDBAGS);
    public static final RegistryObject<BlockItem> BARBED_WIRE = Reg.blockItem(REGISTER, ModBlocks.BARBED_WIRE);
    public static final RegistryObject<BlockItem> CHAIN_LINK_FENCE = Reg.blockItem(REGISTER, ModBlocks.CHAIN_LINK_FENCE);
    public static final RegistryObject<BlockItem> CHAIN_LINK_FENCE_TOP = Reg.blockItem(REGISTER, ModBlocks.CHAIN_LINK_FENCE_TOP);
    public static final RegistryObject<BlockItem> HESCO_BARRIER = Reg.blockItem(REGISTER, ModBlocks.HESCO_BARRIER);
    public static final RegistryObject<BlockItem> CORRUGATED_METAL = Reg.blockItem(REGISTER, ModBlocks.CORRUGATED_METAL);
    public static final RegistryObject<BlockItem> CORRUGATED_METAL_SLAB = Reg.blockItem(REGISTER, ModBlocks.CORRUGATED_METAL_SLAB);
    public static final RegistryObject<BlockItem> CORRUGATED_METAL_STAIRS = Reg.blockItem(REGISTER, ModBlocks.CORRUGATED_METAL_STAIRS);
    public static final RegistryObject<BlockItem> OLIVE_METAL = Reg.blockItem(REGISTER, ModBlocks.OLIVE_METAL);
    public static final RegistryObject<BlockItem> OLIVE_METAL_SLAB = Reg.blockItem(REGISTER, ModBlocks.OLIVE_METAL_SLAB);
    public static final RegistryObject<BlockItem> OLIVE_METAL_STAIRS = Reg.blockItem(REGISTER, ModBlocks.OLIVE_METAL_STAIRS);
    public static final RegistryObject<BlockItem> ASPHALT = Reg.blockItem(REGISTER, ModBlocks.ASPHALT);
    public static final RegistryObject<BlockItem> ASPHALT_LINE = Reg.blockItem(REGISTER, ModBlocks.ASPHALT_LINE);
    public static final RegistryObject<BlockItem> CONCRETE_PLATE = Reg.blockItem(REGISTER, ModBlocks.CONCRETE_PLATE);
    public static final RegistryObject<BlockItem> PAVING_STONES = Reg.blockItem(REGISTER, ModBlocks.PAVING_STONES);
    public static final RegistryObject<BlockItem> PLYWOOD = Reg.blockItem(REGISTER, ModBlocks.PLYWOOD);
    public static final RegistryObject<BlockItem> SITUATION_BOARD = Reg.blockItem(REGISTER, ModBlocks.SITUATION_BOARD);
    public static final RegistryObject<BlockItem> CHAIN_LINK_GATE = Reg.blockItem(REGISTER, ModBlocks.CHAIN_LINK_GATE);
    public static final RegistryObject<BlockItem> BOOM_BARRIER = Reg.blockItem(REGISTER, ModBlocks.BOOM_BARRIER);
    public static final RegistryObject<BlockItem> SLIDING_GATE = Reg.blockItem(REGISTER, ModBlocks.SLIDING_GATE);
    public static final RegistryObject<BlockItem> GATE_HOUSING = Reg.blockItem(REGISTER, ModBlocks.GATE_HOUSING);
    public static final RegistryObject<BlockItem> FLOODLIGHT = Reg.blockItem(REGISTER, ModBlocks.FLOODLIGHT);
    public static final RegistryObject<BlockItem> GENERATOR = Reg.blockItem(REGISTER, ModBlocks.GENERATOR);
    public static final RegistryObject<BlockItem> VEHICLE_TERMINAL = Reg.blockItem(REGISTER, ModBlocks.VEHICLE_TERMINAL);
    public static final RegistryObject<BlockItem> T_WALL = Reg.blockItem(REGISTER, ModBlocks.T_WALL);
    public static final RegistryObject<BlockItem> T_WALL_BASE = Reg.blockItem(REGISTER, ModBlocks.T_WALL_BASE);
    public static final RegistryObject<BlockItem> FUEL_PUMP = Reg.blockItem(REGISTER, ModBlocks.FUEL_PUMP);
    public static final RegistryObject<BlockItem> RANGE_TARGET = Reg.blockItem(REGISTER, ModBlocks.RANGE_TARGET);
    public static final RegistryObject<BlockItem> PIPE = Reg.blockItem(REGISTER, ModBlocks.PIPE);
    public static final RegistryObject<BlockItem> WARNING_LIGHT = Reg.blockItem(REGISTER, ModBlocks.WARNING_LIGHT);
    public static final RegistryObject<BlockItem> SIREN = Reg.blockItem(REGISTER, ModBlocks.SIREN);
    public static final RegistryObject<BlockItem> LOUDSPEAKER = Reg.blockItem(REGISTER, ModBlocks.LOUDSPEAKER);
    public static final RegistryObject<BlockItem> FOB_COMMAND = Reg.blockItem(REGISTER, ModBlocks.FOB_COMMAND);
    public static final RegistryObject<BlockItem> SUPPLY_CRATE = Reg.blockItem(REGISTER, ModBlocks.SUPPLY_CRATE);
    public static final RegistryObject<BlockItem> REFINERY = Reg.blockItem(REGISTER, ModBlocks.REFINERY);
    public static final RegistryObject<BlockItem> AMMO_CRATE = Reg.blockItem(REGISTER, ModBlocks.AMMO_CRATE);
    public static final RegistryObject<de.masbw.fob.FobPlannerItem> FOB_PLANNER = Reg.item(REGISTER, "fob_planner",
            de.masbw.fob.FobPlannerItem::new, new Item.Properties().stacksTo(1));
    public static final RegistryObject<de.masbw.map.MilitaryMapItem> MILITARY_MAP = Reg.item(REGISTER, "military_map",
            de.masbw.map.MilitaryMapItem::new, new Item.Properties().stacksTo(1));
    public static final RegistryObject<BlockItem> LAUNCH_CONSOLE = Reg.blockItem(REGISTER, ModBlocks.LAUNCH_CONSOLE);
    /** Marschflugkörper für das Raketensilo der Basis. */
    public static final RegistryObject<de.masbw.silo.CruiseMissileItem> CRUISE_MISSILE = Reg.item(REGISTER, "cruise_missile",
            de.masbw.silo.CruiseMissileItem::new, new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE));
    public static final RegistryObject<BlockItem> OUTPOST_RADIO = Reg.blockItem(REGISTER, ModBlocks.OUTPOST_RADIO);
    public static final RegistryObject<de.masbw.fob.OutpostPlannerItem> OUTPOST_PLANNER = Reg.item(REGISTER, "outpost_planner",
            de.masbw.fob.OutpostPlannerItem::new, new Item.Properties().stacksTo(1));
    /** Die drei Waffenteile: daraus baut der TaCZ-Waffentisch jede Schusswaffe (combat/GunCrafting). */
    public static final RegistryObject<de.masbw.gear.TipItem> GUN_STEEL = Reg.item(REGISTER, "gun_steel", de.masbw.gear.TipItem::new, new Item.Properties());
    public static final RegistryObject<de.masbw.gear.TipItem> GUN_MECHANISM = Reg.item(REGISTER, "gun_mechanism", de.masbw.gear.TipItem::new, new Item.Properties());
    public static final RegistryObject<de.masbw.gear.TipItem> PRECISION_PART = Reg.item(REGISTER, "precision_part", de.masbw.gear.TipItem::new, new Item.Properties());
    /** Der Fallschirm: im freien Fall mit der Sprungtaste öffnen (64 Sprünge). */
    public static final RegistryObject<de.masbw.gear.ParachuteItem> PARACHUTE = Reg.item(REGISTER, "parachute",
            de.masbw.gear.ParachuteItem::new, new Item.Properties().durability(64));
}
