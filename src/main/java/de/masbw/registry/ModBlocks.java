package de.masbw.registry;

import net.minecraftforge.registries.RegistryObject;
import de.masbw.MaSbw;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraftforge.registries.DeferredRegister;

/** Die Blöcke der Basis (aus Modern Arms übernommen). Blockitems legt {@link ModItems} an. */
public final class ModBlocks {
    public static final DeferredRegister<net.minecraft.world.level.block.Block> REGISTER = DeferredRegister.create(net.minecraft.core.registries.Registries.BLOCK, MaSbw.MODID);

    public static final RegistryObject<net.minecraft.world.level.block.Block> SANDBAGS = Reg.simple(REGISTER, "sandbags",
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.2f, 6.0f).sound(SoundType.SAND));

    public static final RegistryObject<de.masbw.fob.BarbedWireBlock> BARBED_WIRE = Reg.block(REGISTER, "barbed_wire",
            de.masbw.fob.BarbedWireBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5f, 1.0f)
                    .sound(SoundType.CHAIN).noOcclusion().noCollission().requiresCorrectToolForDrops()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    public static final RegistryObject<de.masbw.fob.ChainLinkFenceBlock> CHAIN_LINK_FENCE = Reg.block(REGISTER, "chain_link_fence",
            de.masbw.fob.ChainLinkFenceBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6.0f)
                    .sound(SoundType.CHAIN).noOcclusion().requiresCorrectToolForDrops());
    public static final RegistryObject<de.masbw.fob.ChainLinkFenceBlock> CHAIN_LINK_FENCE_TOP = Reg.block(REGISTER, "chain_link_fence_top",
            de.masbw.fob.ChainLinkFenceBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6.0f)
                    .sound(SoundType.CHAIN).noOcclusion().requiresCorrectToolForDrops());
    public static final RegistryObject<net.minecraft.world.level.block.Block> HESCO_BARRIER = Reg.simple(REGISTER, "hesco_barrier",
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.5f, 9.0f).sound(SoundType.GRAVEL));
    public static final RegistryObject<net.minecraft.world.level.block.Block> CORRUGATED_METAL = Reg.simple(REGISTER, "corrugated_metal", metal());
    public static final RegistryObject<net.minecraft.world.level.block.SlabBlock> CORRUGATED_METAL_SLAB = Reg.block(REGISTER, "corrugated_metal_slab",
            net.minecraft.world.level.block.SlabBlock::new, metal());
    public static final RegistryObject<net.minecraft.world.level.block.StairBlock> CORRUGATED_METAL_STAIRS = Reg.block(REGISTER, "corrugated_metal_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(CORRUGATED_METAL.get().defaultBlockState(), p), metal());
    public static final RegistryObject<net.minecraft.world.level.block.Block> OLIVE_METAL = Reg.simple(REGISTER, "olive_metal", metal());
    public static final RegistryObject<net.minecraft.world.level.block.SlabBlock> OLIVE_METAL_SLAB = Reg.block(REGISTER, "olive_metal_slab",
            net.minecraft.world.level.block.SlabBlock::new, metal());
    public static final RegistryObject<net.minecraft.world.level.block.StairBlock> OLIVE_METAL_STAIRS = Reg.block(REGISTER, "olive_metal_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(OLIVE_METAL.get().defaultBlockState(), p), metal());
    public static final RegistryObject<net.minecraft.world.level.block.Block> ASPHALT = Reg.simple(REGISTER, "asphalt",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.5f, 6.0f).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final RegistryObject<net.minecraft.world.level.block.Block> ASPHALT_LINE = Reg.simple(REGISTER, "asphalt_line",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.5f, 6.0f).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final RegistryObject<net.minecraft.world.level.block.Block> CONCRETE_PLATE = Reg.simple(REGISTER, "concrete_plate",
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(1.8f, 6.0f).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final RegistryObject<net.minecraft.world.level.block.Block> PAVING_STONES = Reg.simple(REGISTER, "paving_stones",
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(1.5f, 6.0f).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final RegistryObject<net.minecraft.world.level.block.Block> PLYWOOD = Reg.simple(REGISTER, "plywood",
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(2.0f, 3.0f)
                    .sound(SoundType.WOOD).ignitedByLava());
    public static final RegistryObject<de.masbw.fob.SituationBoardBlock> SITUATION_BOARD = Reg.block(REGISTER, "situation_board",
            de.masbw.fob.SituationBoardBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0f)
                    .sound(SoundType.WOOD).noOcclusion().noCollission());
    public static final RegistryObject<de.masbw.fob.ChainLinkGateBlock> CHAIN_LINK_GATE = Reg.block(REGISTER, "chain_link_gate",
            de.masbw.fob.ChainLinkGateBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6.0f)
                    .sound(SoundType.CHAIN).noOcclusion().requiresCorrectToolForDrops());
    public static final RegistryObject<de.masbw.fob.BoomBarrierBlock> BOOM_BARRIER = Reg.block(REGISTER, "boom_barrier",
            de.masbw.fob.BoomBarrierBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(3.0f, 6.0f)
                    .sound(SoundType.METAL).requiresCorrectToolForDrops());
    public static final RegistryObject<de.masbw.fob.SlidingGateBlock> SLIDING_GATE = Reg.block(REGISTER, "sliding_gate",
            de.masbw.fob.SlidingGateBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(4.0f, 9.0f)
                    .sound(SoundType.METAL).requiresCorrectToolForDrops());
    public static final RegistryObject<de.masbw.fob.GateHousingBlock> GATE_HOUSING = Reg.block(REGISTER, "gate_housing",
            de.masbw.fob.GateHousingBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(4.0f, 9.0f)
                    .sound(SoundType.METAL).requiresCorrectToolForDrops());
    public static final RegistryObject<de.masbw.fob.GateLeafBlock> GATE_LEAF = Reg.block(REGISTER, "gate_leaf",
            de.masbw.fob.GateLeafBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0f, 9.0f)
                    .sound(SoundType.CHAIN).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
    public static final RegistryObject<de.masbw.fob.BoomArmBlock> BOOM_ARM = Reg.block(REGISTER, "boom_arm",
            de.masbw.fob.BoomArmBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(2.0f, 6.0f)
                    .sound(SoundType.METAL).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
    public static final RegistryObject<de.masbw.fob.FloodlightBlock> FLOODLIGHT = Reg.block(REGISTER, "floodlight",
            de.masbw.fob.FloodlightBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 4.0f)
                    .sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops()
                    .lightLevel(s -> s.getValue(de.masbw.fob.FloodlightBlock.LIT) ? 15 : 0));
    public static final RegistryObject<de.masbw.fob.GeneratorBlock> GENERATOR = Reg.block(REGISTER, "generator",
            de.masbw.fob.GeneratorBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(3.0f, 6.0f)
                    .sound(SoundType.METAL).requiresCorrectToolForDrops()
                    .lightLevel(s -> s.getValue(de.masbw.fob.GeneratorBlock.LIT) ? 4 : 0));
    public static final RegistryObject<de.masbw.fob.VehicleTerminalBlock> VEHICLE_TERMINAL = Reg.block(REGISTER, "vehicle_terminal",
            de.masbw.fob.VehicleTerminalBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(3.0f, 6.0f)
                    .sound(SoundType.METAL).requiresCorrectToolForDrops());
    public static final RegistryObject<de.masbw.fob.TWallBlock> T_WALL = Reg.block(REGISTER, "t_wall",
            p -> new de.masbw.fob.TWallBlock(p, false), BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(4.0f, 12.0f).sound(SoundType.STONE).noOcclusion().requiresCorrectToolForDrops());
    public static final RegistryObject<de.masbw.fob.TWallBlock> T_WALL_BASE = Reg.block(REGISTER, "t_wall_base",
            p -> new de.masbw.fob.TWallBlock(p, true), BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(4.0f, 12.0f).sound(SoundType.STONE).noOcclusion().requiresCorrectToolForDrops());
    public static final RegistryObject<de.masbw.fob.FuelPumpBlock> FUEL_PUMP = Reg.block(REGISTER, "fuel_pump",
            de.masbw.fob.FuelPumpBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(3.0f, 6.0f)
                    .sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops());
    public static final RegistryObject<de.masbw.fob.RangeTargetBlock> RANGE_TARGET = Reg.block(REGISTER, "range_target",
            de.masbw.fob.RangeTargetBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0f)
                    .sound(SoundType.WOOD).noOcclusion());
    public static final RegistryObject<de.masbw.fob.PipeBlock> PIPE = Reg.block(REGISTER, "pipe",
            de.masbw.fob.PipeBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6.0f)
                    .sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops());
    public static final RegistryObject<de.masbw.fob.WarningLightBlock> WARNING_LIGHT = Reg.block(REGISTER, "warning_light",
            de.masbw.fob.WarningLightBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.5f, 4.0f)
                    .sound(SoundType.METAL).noOcclusion()
                    .lightLevel(s -> s.getValue(de.masbw.fob.WarningLightBlock.LIT) ? 12 : 0));
    public static final RegistryObject<de.masbw.fob.SirenBlock> SIREN = Reg.block(REGISTER, "siren",
            de.masbw.fob.SirenBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 6.0f)
                    .sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops());
    public static final RegistryObject<de.masbw.fob.LoudspeakerBlock> LOUDSPEAKER = Reg.block(REGISTER, "loudspeaker",
            de.masbw.fob.LoudspeakerBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 6.0f)
                    .sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops());
    public static final RegistryObject<de.masbw.fob.FobCommandBlock> FOB_COMMAND = Reg.block(REGISTER, "fob_command",
            de.masbw.fob.FobCommandBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(2.5f)
                    .sound(SoundType.WOOD).noOcclusion());

    public static final net.minecraftforge.registries.DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES =
            net.minecraftforge.registries.DeferredRegister.create(net.minecraft.core.registries.Registries.BLOCK_ENTITY_TYPE, MaSbw.MODID);
    public static final java.util.function.Supplier<net.minecraft.world.level.block.entity.BlockEntityType<de.masbw.fob.LoudspeakerBlockEntity>> LOUDSPEAKER_BE =
            BLOCK_ENTITIES.register("loudspeaker", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(de.masbw.fob.LoudspeakerBlockEntity::new, LOUDSPEAKER.get()).build(null));

    public static final RegistryObject<de.masbw.fob.SupplyCrateBlock> SUPPLY_CRATE = Reg.block(REGISTER, "supply_crate",
            de.masbw.fob.SupplyCrateBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN)
                    .instrument(NoteBlockInstrument.BASS).strength(2.5f).sound(SoundType.WOOD));
    public static final java.util.function.Supplier<net.minecraft.world.level.block.entity.BlockEntityType<de.masbw.fob.SupplyCrateBlockEntity>> SUPPLY_CRATE_BE =
            BLOCK_ENTITIES.register("supply_crate", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(de.masbw.fob.SupplyCrateBlockEntity::new, SUPPLY_CRATE.get()).build(null));

    public static final RegistryObject<de.masbw.fob.RefineryBlock> REFINERY = Reg.block(REGISTER, "refinery",
            de.masbw.fob.RefineryBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f)
                    .sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops()
                    .lightLevel(s -> s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT) ? 11 : 0));
    public static final java.util.function.Supplier<net.minecraft.world.level.block.entity.BlockEntityType<de.masbw.fob.RefineryBlockEntity>> REFINERY_BE =
            BLOCK_ENTITIES.register("refinery", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(de.masbw.fob.RefineryBlockEntity::new, REFINERY.get()).build(null));

    public static final RegistryObject<de.masbw.fob.AmmoCrateBlock> AMMO_CRATE = Reg.block(REGISTER, "ammo_crate",
            de.masbw.fob.AmmoCrateBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN)
                    .instrument(NoteBlockInstrument.BASS).strength(2.0f, 3.0f).sound(SoundType.WOOD).noOcclusion().noLootTable());
    public static final java.util.function.Supplier<net.minecraft.world.level.block.entity.BlockEntityType<de.masbw.fob.AmmoCrateBlockEntity>> AMMO_CRATE_BE =
            BLOCK_ENTITIES.register("ammo_crate", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(de.masbw.fob.AmmoCrateBlockEntity::new, AMMO_CRATE.get()).build(null));

    public static final java.util.function.Supplier<net.minecraft.world.level.block.entity.BlockEntityType<de.masbw.fob.SlidingGateBlockEntity>> SLIDING_GATE_BE =
            BLOCK_ENTITIES.register("sliding_gate", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(de.masbw.fob.SlidingGateBlockEntity::new, SLIDING_GATE.get()).build(null));
    public static final java.util.function.Supplier<net.minecraft.world.level.block.entity.BlockEntityType<de.masbw.fob.BoomBarrierBlockEntity>> BOOM_BARRIER_BE =
            BLOCK_ENTITIES.register("boom_barrier", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(de.masbw.fob.BoomBarrierBlockEntity::new, BOOM_BARRIER.get()).build(null));


    /** Raketensilo: das Tor (vom Antrieb gezeichnet), der Antrieb, der Startstand, das Startpult. */
    public static final RegistryObject<de.masbw.silo.SiloLidBlock> SILO_LID = Reg.block(REGISTER, "silo_lid",
            de.masbw.silo.SiloLidBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(-1.0f, 3600000f)
                    .noLootTable().noOcclusion().sound(SoundType.STONE));
    public static final RegistryObject<de.masbw.silo.SiloHatchBlock> SILO_HATCH = Reg.block(REGISTER, "silo_hatch",
            de.masbw.silo.SiloHatchBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(50f, 1200f)
                    .noLootTable().sound(SoundType.METAL).requiresCorrectToolForDrops());
    public static final RegistryObject<de.masbw.silo.SiloPadBlock> SILO_PAD = Reg.block(REGISTER, "silo_pad",
            de.masbw.silo.SiloPadBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(50f, 1200f)
                    .noLootTable().sound(SoundType.METAL).requiresCorrectToolForDrops());
    public static final RegistryObject<de.masbw.silo.LaunchConsoleBlock> LAUNCH_CONSOLE = Reg.block(REGISTER, "launch_console",
            de.masbw.silo.LaunchConsoleBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(3.0f, 6.0f)
                    .sound(SoundType.METAL).requiresCorrectToolForDrops());
    public static final java.util.function.Supplier<net.minecraft.world.level.block.entity.BlockEntityType<de.masbw.silo.SiloHatchBlockEntity>> SILO_HATCH_BE =
            BLOCK_ENTITIES.register("silo_hatch", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(de.masbw.silo.SiloHatchBlockEntity::new, SILO_HATCH.get()).build(null));
    public static final java.util.function.Supplier<net.minecraft.world.level.block.entity.BlockEntityType<de.masbw.silo.SiloBlockEntity>> SILO_BE =
            BLOCK_ENTITIES.register("silo", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(de.masbw.silo.SiloBlockEntity::new, SILO_PAD.get()).build(null));
    /** Funkgerät eines Außenpostens: solange es steht, arbeitet der Außenposten. */
    public static final RegistryObject<de.masbw.fob.OutpostRadioBlock> OUTPOST_RADIO = Reg.block(REGISTER, "outpost_radio",
            de.masbw.fob.OutpostRadioBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(3.0f, 6.0f)
                    .sound(SoundType.METAL).requiresCorrectToolForDrops());
}
