package de.masbw.entity;

import de.masbw.fob.SbwSupplies;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Was der Quartiermeister im Lager der Basis verkauft: feste Preise, nie ausverkauft. Was die Basis nicht selbst
 * herstellt (Munition macht die Munitionsfabrik, Diesel die Raffinerie): Baumaterial für Basis und Fahrzeuge, Stahl,
 * Wolfram und Hartmetall für die SBW-Fahrzeugteile, Diamanten, Netherit (Barren und Schmiedevorlage, damit niemand in
 * den Nether muss), Bauplan-Datenchips, Sanität und Granaten.
 * Die Söldnerhändler draußen haben zwei davon im Angebot, solange der Vorrat reicht.
 */
public final class QuartermasterTrades {
    private QuartermasterTrades() {}

    /** Preis in Smaragden und was es dafür gibt. */
    record Offer(int emeralds, Supplier<ItemStack> what) {}

    /** Rohstoffe für Basis und Fahrzeuge: die Liste, aus der auch die Söldnerhändler wählen. */
    static final List<Offer> MATERIALS = List.of(
            new Offer(1, () -> new ItemStack(Items.IRON_INGOT, 3)),
            new Offer(1, () -> new ItemStack(Items.COPPER_INGOT, 4)),
            new Offer(1, () -> new ItemStack(Items.REDSTONE, 6)),
            new Offer(1, () -> new ItemStack(Items.LAPIS_LAZULI, 6)),
            new Offer(1, () -> new ItemStack(Items.COAL, 8)),
            new Offer(1, () -> new ItemStack(Items.GLASS, 8)),
            new Offer(1, () -> new ItemStack(Items.COBBLESTONE, 32)),
            new Offer(1, () -> sbw("steel_ingot", 2)),
            new Offer(2, () -> sbw("tungsten_ingot", 1)),
            new Offer(3, () -> sbw("cemented_carbide_ingot", 1)));

    /** Darüber hinaus nur beim Quartiermeister. */
    static final List<Offer> EXTRA = List.of(
            new Offer(6, () -> new ItemStack(Items.DIAMOND)),
            // Netherit ohne Nether: Barren und Schmiedevorlage (für Netherit-Ausrüstung und das SBW-Rezept der Waffenmodule)
            new Offer(12, () -> new ItemStack(Items.NETHERITE_INGOT)),
            new Offer(12, () -> new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE)),
            new Offer(10, () -> sbw("common_blueprint_data_chip", 1)),
            new Offer(3, () -> sbw("medical_kit", 1)),
            new Offer(2, () -> sbw("hand_grenade", 1)),
            new Offer(2, () -> sbw("m18_smoke_grenade", 1)));

    /** Verwerten (Schleichen + Rechtsklick mit dem Gegenstand in der Hand): Waffe gibt Stahl, Aufsatz gibt Eisen. */
    public static final int STEEL_PER_GUN = 4, IRON_PER_ATTACHMENT = 3;

    /** Was das Verwerten dieses Gegenstands bringt (leer: nichts zu holen). Aufsätze auf einer Waffe zählen mit. */
    public static ItemStack salvage(ItemStack st) {
        com.tacz.guns.api.item.IGun g = com.tacz.guns.api.item.IGun.getIGunOrNull(st);
        if (g != null) {
            int extra = 0;
            for (var type : com.tacz.guns.api.item.attachment.AttachmentType.values())
                if (type != com.tacz.guns.api.item.attachment.AttachmentType.NONE && !g.getAttachment(st, type).isEmpty()) extra++;
            // je Aufsatz auf der Waffe ein Stahlbarren mehr (statt Eisen: alles in einem Stapel)
            return sbw("steel_ingot", STEEL_PER_GUN + extra);
        }
        if (com.tacz.guns.api.item.IAttachment.getIAttachmentOrNull(st) != null) return new ItemStack(Items.IRON_INGOT, IRON_PER_ATTACHMENT);
        return ItemStack.EMPTY;
    }

    /** Das ganze Angebot des Quartiermeisters, unbegrenzt. */
    public static MerchantOffers quartermaster() {
        MerchantOffers out = new MerchantOffers();
        for (List<Offer> l : List.of(MATERIALS, EXTRA))
            for (Offer o : l) {
                ItemStack st = o.what().get();
                if (!st.isEmpty()) out.add(new MerchantOffer(new ItemStack(Items.EMERALD, o.emeralds()), st, Integer.MAX_VALUE, 0, 0f));
            }
        return out;
    }

    /** Zwei Rohstoffe für einen Söldnerhändler, je acht Mal. */
    static List<MerchantOffer> forTrader(RandomSource r) {
        List<Offer> pool = new ArrayList<>(MATERIALS);
        List<MerchantOffer> out = new ArrayList<>();
        for (int i = 0; i < 2 && !pool.isEmpty(); i++) {
            Offer o = pool.remove(r.nextInt(pool.size()));
            ItemStack st = o.what().get();
            if (!st.isEmpty()) out.add(new MerchantOffer(new ItemStack(Items.EMERALD, o.emeralds()), st, 8, 0, 0f));
        }
        return out;
    }

    static ItemStack sbw(String id, int n) {
        Item it = SbwSupplies.sbw(id);
        return it == Items.AIR ? ItemStack.EMPTY : new ItemStack(it, n);
    }
}
