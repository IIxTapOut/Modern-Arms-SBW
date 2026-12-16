package de.masbw.fob;

import de.masbw.MaSbw;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import java.util.List;

/**
 * Die Werkstatt im Versorgungshof der kleinen Basis: Statt Raffinerie und Fabrik legt sie alle {@link #INTERVAL} Ticks
 * (fünf Minuten) eine Lieferung Baumaterial in ihre Kisten, solange dort Platz ist. Mit der Werkstatt Stufe 2 (zweite
 * Werkhalle) ist jede Lieferung doppelt so groß. So füllen sich die Vorräte von
 * selbst nach, ohne dass man Rohstoffe heranschaffen muss.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class FobWorkshop {
    public static final int INTERVAL = 6000;

    /** Eine Lieferung: was die Werkstatt jede Runde herstellt. */
    public static final List<ItemStack> DELIVERY = List.of(
            new ItemStack(Items.COBBLESTONE, 32), new ItemStack(Items.IRON_INGOT, 6), new ItemStack(Items.COPPER_INGOT, 4),
            new ItemStack(Items.REDSTONE, 4), new ItemStack(Items.COAL, 6), new ItemStack(Items.GUNPOWDER, 4),
            new ItemStack(Items.GLASS, 4), new ItemStack(Items.OAK_PLANKS, 8), new ItemStack(Items.SAND, 8));

    /** Was die Feldküche jede Runde kocht. */
    public static final List<ItemStack> MEALS = List.of(
            new ItemStack(Items.BREAD, 8), new ItemStack(Items.COOKED_BEEF, 4), new ItemStack(Items.BAKED_POTATO, 6),
            new ItemStack(Items.COOKED_CHICKEN, 4), new ItemStack(Items.CARROT, 6), new ItemStack(Items.APPLE, 4));

    /** Mit der Feldküche: Soldaten in der Basis heilen alle {@link #HEAL_EVERY} Ticks so viel. */
    public static final int HEAL_EVERY = 40;
    public static final float HEAL = 2f;

    private FobWorkshop() {}

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.getServer().getTickCount() % INTERVAL != 0) return;
        ServerLevel level = e.getServer().overworld();
        if (FobManager.data(level).founded) {
            deliver(level);
            cook(level);
        }
    }

    /** Feldküche: Soldaten in der Basis (nicht im Gefecht, nicht verwundet) heilen schneller. */
    @SubscribeEvent
    public static void heal(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.getServer().getTickCount() % HEAL_EVERY != 11) return;
        healSoldiers(e.getServer().overworld());
    }

    /** Eine Runde Heilen (für die Tests öffentlich). */
    public static void healSoldiers(ServerLevel level) {
        FobPlan plan = FobPlan.get(level.getServer());
        if (plan.kitchenStage == null || !FobManager.data(level).founded || !FobManager.stages(level).contains(plan.kitchenStage)) return;
        for (var en : level.getEntities(de.masbw.registry.ModRegistry.SOLDIER.get(), s -> s.isAlive() && s.getHealth() < s.getMaxHealth()
                && s.getTarget() == null && !s.wounded()))
            if (FobPeace.inBase(level, en.blockPosition())) en.heal(HEAL);
    }

    /** Eine Runde der Feldküche: Essen in ihre Vorratskisten; gibt die Zahl der Gegenstände zurück. Für die Tests öffentlich. */
    public static int cook(ServerLevel level) {
        FobPlan plan = FobPlan.get(level.getServer());
        if (plan.kitchenStage == null || !FobManager.stages(level).contains(plan.kitchenStage)) return 0;
        return fill(level, plan.kitchenChests, MEALS, 1);
    }

    private static int fill(ServerLevel level, java.util.List<int[]> chests, List<ItemStack> what, int factor) {
        int put = 0;
        for (ItemStack base : what) {
            ItemStack want = base.copyWithCount(base.getCount() * factor);
            ItemStack left = want.copy();
            for (int[] c : chests) {
                if (left.isEmpty()) break;
                BlockPos at = FobManager.world(level, c[0], c[1], c[2]);
                if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof Container con)) continue;
                left = insert(con, left);
            }
            put += want.getCount() - left.getCount();
        }
        return put;
    }

    /** Eine Runde: legt die Lieferung in die Kisten der Werkstatt; gibt die Zahl der Gegenstände zurück. Für die Tests öffentlich. */
    public static int deliver(ServerLevel level) {
        FobPlan plan = FobPlan.get(level.getServer());
        if (plan.workshopStage == null || !FobManager.stages(level).contains(plan.workshopStage)) return 0;
        // Stufe 2: die zweite Werkhalle verdoppelt jede Lieferung und bringt eigene Kisten mit
        boolean second = plan.workshopStage2 != null && FobManager.stages(level).contains(plan.workshopStage2);
        java.util.List<int[]> chests = new java.util.ArrayList<>(plan.workshopChests);
        if (second) chests.addAll(plan.workshopChests2);
        int put = 0;
        for (ItemStack base : DELIVERY) {
            ItemStack want = base.copyWithCount(base.getCount() * (second ? 2 : 1));
            ItemStack left = want.copy();
            for (int[] c : chests) {
                if (left.isEmpty()) break;
                BlockPos at = FobManager.world(level, c[0], c[1], c[2]);
                if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof Container con)) continue;
                left = insert(con, left);
            }
            put += want.getCount() - left.getCount();
        }
        return put;
    }

    /** Legt st so weit es geht in con (erst auf passende Stapel, dann in leere Plätze); gibt den Rest zurück. */
    private static ItemStack insert(Container con, ItemStack st) {
        Item item = st.getItem();
        for (int pass = 0; pass < 2 && !st.isEmpty(); pass++) {
            for (int i = 0; i < con.getContainerSize() && !st.isEmpty(); i++) {
                ItemStack in = con.getItem(i);
                if (pass == 0 && in.is(item) && ItemStack.isSameItemSameTags(in, st) && in.getCount() < in.getMaxStackSize()) {
                    int n = Math.min(st.getCount(), in.getMaxStackSize() - in.getCount());
                    in.grow(n);
                    st.shrink(n);
                } else if (pass == 1 && in.isEmpty()) {
                    con.setItem(i, st.copy());
                    st.setCount(0);
                }
            }
        }
        con.setChanged();
        return st;
    }
}
