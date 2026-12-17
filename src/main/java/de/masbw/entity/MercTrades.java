package de.masbw.entity;

import de.masbw.combat.TaczGuns;
import de.masbw.fob.SbwSupplies;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.ArrayList;
import java.util.List;

/**
 * Was der Händler eines Söldnerpostens anbietet. Bezahlt wird mit Smaragden (gibt es in der Stadt, bei Söldnern und
 * beim Händler selbst für Altmetall und Zombiefleisch). Jeder Händler hat eine eigene Auswahl; jeden Tag füllt er nach.
 * <ul>
 *     <li>Verkauft: TaCZ-Munition (2 Kaliber, 1 Smaragd für 20 Schuss), Medkit (4), Splittergranate (2),
 *     Rauchgranate (2), Brot und Steak (1 für 4 bzw. 3), ein Aufsatz (6), eine Pistole (10) oder Langwaffe (18), dazu
 *     zwei Rohstoffe zu den Preisen des Quartiermeisters ({@link QuartermasterTrades}), je acht Mal.</li>
 *     <li>Kauft: 24 verrottetes Fleisch, 6 Eisenbarren, 3 Goldbarren oder 8 Schwarzpulver für je 1 Smaragd.</li>
 * </ul>
 */
public final class MercTrades {
    private MercTrades() {}

    static final String[] CALIBRES = {"9mm", "45acp", "556x45", "762x39", "545x39", "12g", "308", "762x54"};
    static final String[] PISTOLS = de.masbw.combat.Warzone.with(new String[]{"glock_17", "m1911", "cz75", "m9a4"}, de.masbw.combat.Warzone.PISTOLS);
    static final String[] LONG_GUNS = de.masbw.combat.Warzone.with(new String[]{"ak47", "m4a1", "sks_tactical", "m870", "ump45", "hk_mp5a5", "m700"}, de.masbw.combat.Warzone.LOOT_LONG);
    static final String[] ATTACHMENTS = {"sight_rmr_dot", "sight_t1", "scope_acog_ta31", "scope_elcan_4x", "grip_vertical_military",
            "laser_peq15", "muzzle_silencer_knight_qd", "extended_mag_1"};

    public static MerchantOffers offers(RandomSource r) {
        List<MerchantOffer> out = new ArrayList<>();
        // Munition: zwei Kaliber
        String a = CALIBRES[r.nextInt(CALIBRES.length)], b;
        do b = CALIBRES[r.nextInt(CALIBRES.length)]; while (b.equals(a));
        out.add(sell(1, SbwSupplies.taczAmmo(a, 20), 12));
        out.add(sell(1, SbwSupplies.taczAmmo(b, 20), 12));
        out.add(sell(4, sbw("medical_kit", 1), 4));
        out.add(sell(2, sbw("hand_grenade", 1), 6));
        out.add(sell(2, sbw("m18_smoke_grenade", 1), 4));
        out.add(sell(1, new ItemStack(Items.BREAD, 4), 16));
        out.add(sell(1, new ItemStack(Items.COOKED_BEEF, 3), 16));
        out.add(sell(6, com.tacz.guns.api.item.builder.AttachmentItemBuilder.create()
                .setId(TaczGuns.id(ATTACHMENTS[r.nextInt(ATTACHMENTS.length)])).build(), 2));
        if (r.nextBoolean()) out.add(sell(10, TaczGuns.forDrop(TaczGuns.pick(java.util.List.of(PISTOLS), r, 1f)), 1));
        else out.add(sell(18, TaczGuns.forDrop(TaczGuns.pick(java.util.List.of(LONG_GUNS), r, 1f)), 1));
        // zwei Rohstoffe aus der Liste des Quartiermeisters
        out.addAll(QuartermasterTrades.forTrader(r));
        // Ankauf
        out.add(buy(new ItemStack(Items.ROTTEN_FLESH, 24), 16));
        out.add(buy(new ItemStack(Items.IRON_INGOT, 6), 12));
        out.add(buy(new ItemStack(Items.GOLD_INGOT, 3), 12));
        out.add(buy(new ItemStack(Items.GUNPOWDER, 8), 12));
        out.removeIf(o -> o.getResult().isEmpty() || o.getCostA().isEmpty());
        MerchantOffers offers = new MerchantOffers();
        offers.addAll(out);
        return offers;
    }

    static MerchantOffer sell(int emeralds, ItemStack what, int uses) {
        return new MerchantOffer(new ItemStack(Items.EMERALD, emeralds), what, uses, 0, 0f);
    }

    static MerchantOffer buy(ItemStack what, int uses) {
        return new MerchantOffer(what, new ItemStack(Items.EMERALD), uses, 0, 0f);
    }

    static ItemStack sbw(String id, int n) {
        Item it = SbwSupplies.sbw(id);
        return it == Items.AIR ? ItemStack.EMPTY : new ItemStack(it, n);
    }

    static ItemStack gun(String id) {
        return TaczGuns.forDrop(TaczGuns.create(id, 1f));
    }
}
