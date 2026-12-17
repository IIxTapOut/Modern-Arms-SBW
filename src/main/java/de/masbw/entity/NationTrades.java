package de.masbw.entity;

import de.masbw.combat.TaczGuns;
import de.masbw.nation.Nation;
import de.masbw.nation.NationData;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.ArrayList;
import java.util.List;

/**
 * Was der Quartiermeister eines Stützpunkts einer Nation anbietet. Ausgelegt als Ersatz für die früheren
 * Söldner-Handelsposten, mit denselben Grundpreisen ({@link MercTrades}): Neutral gibt es nur Munition für die
 * Waffen dieser Armee und Versorgung; mit gutem Ruf kommen ihre Waffen und Aufsätze dazu, verbündet ihre schweren
 * Waffen und etwas bessere Preise. Bezahlt wird mit Smaragden.
 * <ul>
 *     <li>Neutral: Munition für ihr Gewehr (1 Smaragd für 20), Medkit (4), Splitter- und Rauchgranate (je 2), Brot
 *     und Steak (1). Ankauf wie bei den Banditen: 24 verrottetes Fleisch, 6 Eisen, 3 Gold, 8 Schwarzpulver je 1.</li>
 *     <li>Geschätzt (Ruf ab 15): dazu MG-Munition (1 für 20), ein Aufsatz (6), ihre Seitenwaffe (10), ihr Gewehr (18)
 *     und zwei Rohstoffe zu Quartiermeister-Preisen.</li>
 *     <li>Verbündet (Ruf ab 40): dazu ihr MG (26) und ihr Präzisionsgewehr (24); Munition 1 für 25, Medkit 3,
 *     Eisen schon ab 5.</li>
 * </ul>
 */
public final class NationTrades {
    private NationTrades() {}

    public static final int RIFLE = 18, SIDEARM = 10, MG = 26, MARKSMAN = 24, ATTACHMENT = 6;

    public static MerchantOffers offers(Nation n, NationData.Standing st, RandomSource r) {
        boolean respected = st == NationData.Standing.RESPECTED || st == NationData.Standing.ALLIED;
        boolean allied = st == NationData.Standing.ALLIED;
        int rounds = allied ? 25 : 20;
        List<MerchantOffer> out = new ArrayList<>();
        out.add(MercTrades.sell(1, TaczGuns.ammo(TaczGuns.create(TaczGuns.present(n.rifles).get(0), 1f), rounds), 12));
        if (respected) out.add(MercTrades.sell(1, TaczGuns.ammo(TaczGuns.create(TaczGuns.present(n.machineGuns).get(0), 1f), rounds), 8));
        out.add(MercTrades.sell(allied ? 3 : 4, MercTrades.sbw("medical_kit", 1), 4));
        out.add(MercTrades.sell(2, MercTrades.sbw("hand_grenade", 1), 6));
        out.add(MercTrades.sell(2, MercTrades.sbw("m18_smoke_grenade", 1), 4));
        out.add(MercTrades.sell(1, new ItemStack(Items.BREAD, 4), 16));
        out.add(MercTrades.sell(1, new ItemStack(Items.COOKED_BEEF, 3), 16));
        if (respected) {
            out.add(MercTrades.sell(ATTACHMENT, com.tacz.guns.api.item.builder.AttachmentItemBuilder.create()
                    .setId(TaczGuns.id(MercTrades.ATTACHMENTS[r.nextInt(MercTrades.ATTACHMENTS.length)])).build(), 2));
            out.add(MercTrades.sell(SIDEARM, MercTrades.gun(TaczGuns.present(n.medic).get(TaczGuns.present(n.medic).size() - 1)), 1));
            out.add(MercTrades.sell(RIFLE, MercTrades.gun(TaczGuns.present(n.rifles).get(r.nextInt(TaczGuns.present(n.rifles).size()))), 1));
            out.addAll(QuartermasterTrades.forTrader(r));
        }
        if (allied) {
            out.add(MercTrades.sell(MG, MercTrades.gun(TaczGuns.present(n.machineGuns).get(0)), 1));
            out.add(MercTrades.sell(MARKSMAN, MercTrades.gun(TaczGuns.present(n.marksman).get(0)), 1));
        }
        out.add(MercTrades.buy(new ItemStack(Items.ROTTEN_FLESH, 24), 16));
        out.add(MercTrades.buy(new ItemStack(Items.IRON_INGOT, allied ? 5 : 6), 12));
        out.add(MercTrades.buy(new ItemStack(Items.GOLD_INGOT, 3), 12));
        out.add(MercTrades.buy(new ItemStack(Items.GUNPOWDER, 8), 12));
        out.removeIf(o -> o.getResult().isEmpty() || o.getCostA().isEmpty());
        MerchantOffers offers = new MerchantOffers();
        offers.addAll(out);
        return offers;
    }
}
