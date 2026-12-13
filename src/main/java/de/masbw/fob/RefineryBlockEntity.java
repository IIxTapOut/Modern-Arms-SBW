package de.masbw.fob;

import de.masbw.MaSbw;
import de.masbw.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Der Biogas-Generator (ein kleiner Block, aus der Diesel-Destille von Modern Arms): Biomasse und Hitze von unten
 * (Feuer, Lagerfeuer, Lava, Magma) oder Brennstoff machen Strom. Er speichert bis {@link #MAX_DIESEL} Einheiten zu je
 * {@link #MFE_PER_UNIT} MFE; steht er auf dem Gelände der Basis, gibt er alles an ihren Speicher ab. Mit einem Gerät mit
 * Energiespeicher in der Hand lädt man es direkt an ihm, auch fern jeder Basis.
 */
public class RefineryBlockEntity extends BlockEntity implements WorldlyContainer {
    public static final TagKey<Item> BIOMASS = TagKey.create(Registries.ITEM, MaSbw.id("biomass"));
    public static final TagKey<Item> BIOMASS_DENSE = TagKey.create(Registries.ITEM, MaSbw.id("biomass_dense"));
    public static final int MAX_BIOMASS = 128;
    public static final int MAX_DIESEL = 40;
    /** Strom je erzeugter Einheit. */
    public static final double MFE_PER_UNIT = 0.5;
    /** Biomass units per litre and ticks per litre. */
    public static final int BIOMASS_PER_LITRE = 3, TICKS_PER_LITRE = 60;
    private static final int MAX_BURN = 32000;

    private int biomass, diesel, burn, progress;
    private final NonNullList<ItemStack> input = NonNullList.withSize(1, ItemStack.EMPTY);

    public RefineryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.REFINERY_BE.get(), pos, state);
    }

    public static int biomassValue(ItemStack st) {
        if (st.is(BIOMASS_DENSE)) return 9;
        return st.is(BIOMASS) ? 1 : 0;
    }

    public static int burnTime(ItemStack st) {
        return st.getBurnTime(RecipeType.SMELTING);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RefineryBlockEntity be) {
        be.absorb(be.input.get(0), null);
        boolean external = externalHeat(level, pos.below());
        boolean working = be.biomass >= BIOMASS_PER_LITRE && be.diesel < MAX_DIESEL && (external || be.burn > 0);
        if (working) {
            if (!external) be.burn--;
            if (++be.progress >= TICKS_PER_LITRE) {
                be.progress = 0;
                be.biomass -= BIOMASS_PER_LITRE;
                be.diesel++;
                level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.5f, 0.8f);
                // auf dem Gelände der Basis: an ihren Speicher abgeben
                if (level instanceof net.minecraft.server.level.ServerLevel sl && FobManager.data(sl).founded()
                        && FobManager.area(sl).contains(pos.getCenter())) {
                    double in = FobFuel.put(sl, be.diesel * MFE_PER_UNIT);
                    be.diesel -= (int) Math.round(in / MFE_PER_UNIT);
                }
            }
            be.setChanged();
        } else if (be.progress > 0) {
            be.progress = Math.max(0, be.progress - 2);
        }
        int lvl = be.diesel == 0 ? 0 : 1 + Math.min(3, be.diesel * 3 / MAX_DIESEL);
        BlockState ns = state.setValue(RefineryBlock.LIT, working).setValue(RefineryBlock.LEVEL, lvl);
        if (ns != state) {
            level.setBlock(pos, ns, 3);
            level.updateNeighbourForOutputSignal(pos, ns.getBlock());
        }
    }

    private static boolean externalHeat(Level level, BlockPos below) {
        BlockState s = level.getBlockState(below);
        if (s.is(BlockTags.CAMPFIRES)) return s.getValue(CampfireBlock.LIT);
        return s.is(BlockTags.FIRE) || s.is(Blocks.LAVA) || s.is(Blocks.MAGMA_BLOCK);
    }

    /** Moves as much of the stack as fits into the tanks. Returns how many items were taken. */
    private int absorb(ItemStack st, @Nullable Player player) {
        if (st.isEmpty()) return 0;
        int taken = 0;
        int bio = biomassValue(st);
        if (bio > 0) {
            int n = Math.min(st.getCount(), (MAX_BIOMASS - biomass) / bio);
            biomass += n * bio;
            taken = n;
        } else {
            int t = burnTime(st);
            if (t > 0) {
                int n = Math.min(st.getCount(), (MAX_BURN - burn) / t);
                burn += n * t;
                taken = n;
                if (n > 0) {
                    ItemStack rest = st.getCraftingRemainingItem();
                    if (!rest.isEmpty() && player != null && !player.getInventory().add(rest.copyWithCount(n))) player.drop(rest.copyWithCount(n), false);
                }
            }
        }
        if (taken > 0) {
            if (player == null || !player.getAbilities().instabuild) st.shrink(taken);
            setChanged();
        }
        return taken;
    }

    public void feed(Player player, ItemStack st) {
        boolean fuel = biomassValue(st) == 0;
        int n = absorb(st, player);
        if (n <= 0) {
            player.displayClientMessage(Component.translatable(fuel ? "message.masbw.refinery.fuel_full" : "message.masbw.refinery.biomass_full"), true);
            return;
        }
        level.playSound(null, worldPosition, fuel ? SoundEvents.FIRECHARGE_USE : SoundEvents.COMPOSTER_FILL, SoundSource.BLOCKS, 0.6f, 1f);
        report(player);
    }

    /** Ein Gerät mit Energiespeicher aus dem eigenen Vorrat laden. */
    public void charge(Player player, ItemStack st) {
        var es = st.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM);
        if (es == null) return;
        int room = es.getMaxEnergyStored() - es.getEnergyStored();
        int units = (int) Math.min(diesel, Math.ceil(room / (MFE_PER_UNIT * FobPower.FE_PER_UNIT)));
        if (units <= 0) {
            player.displayClientMessage(Component.translatable(room <= 0 ? "message.masbw.fob.power.item_full" : "message.masbw.refinery.empty"), true);
            return;
        }
        int fe = (int) Math.min(room, units * MFE_PER_UNIT * FobPower.FE_PER_UNIT);
        es.receiveEnergy(fe, false);
        diesel -= units;
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.6f, 1.6f);
        player.displayClientMessage(Component.translatable("message.masbw.refinery.charged", FobFuel.mfe(fe / FobPower.FE_PER_UNIT),
                FobFuel.mfe(diesel * MFE_PER_UNIT)), true);
    }

    public void report(Player player) {
        boolean heated = burn > 0 || externalHeat(level, worldPosition.below());
        player.displayClientMessage(Component.translatable("message.masbw.refinery.status", FobFuel.mfe(diesel * MFE_PER_UNIT),
                FobFuel.mfe(MAX_DIESEL * MFE_PER_UNIT), biomass, MAX_BIOMASS,
                Component.translatable(heated ? "message.masbw.refinery.hot" : "message.masbw.refinery.cold")), true);
    }

    public int comparator() {
        return diesel == 0 ? 0 : 1 + diesel * 14 / MAX_DIESEL;
    }

    public int diesel() {
        return diesel;
    }

    public int biomass() {
        return biomass;
    }

    // ------------------------------------------------------------------ hopper access (one input slot)

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? new int[0] : new int[]{0};
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack st, @Nullable Direction dir) {
        return canPlaceItem(slot, st);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack st) {
        int bio = biomassValue(st);
        if (bio > 0) return biomass + bio <= MAX_BIOMASS;
        int t = burnTime(st);
        return t > 0 && burn + t <= MAX_BURN && st.getCraftingRemainingItem().isEmpty();
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack st, Direction dir) {
        return false;
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return input.get(0).isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return input.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        return ContainerHelper.removeItem(input, slot, amount);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(input, slot);
    }

    @Override
    public void setItem(int slot, ItemStack st) {
        input.set(slot, st);
        setChanged();
    }

    @Override
    public int getMaxStackSize() {
        return 1; // hoppers trickle items in one by one, each is absorbed on the next tick
    }

    @Override
    public boolean stillValid(Player player) {
        return false;
    }

    @Override
    public void clearContent() {
        input.clear();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.putInt("Biomass", biomass);
        tag.putInt("Diesel", diesel);
        tag.putInt("Burn", burn);
        tag.putInt("Progress", progress);
        ContainerHelper.saveAllItems(tag, input, reg);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        biomass = tag.getInt("Biomass");
        diesel = tag.getInt("Diesel");
        burn = tag.getInt("Burn");
        progress = tag.getInt("Progress");
        ContainerHelper.loadAllItems(tag, input, reg);
    }
}
