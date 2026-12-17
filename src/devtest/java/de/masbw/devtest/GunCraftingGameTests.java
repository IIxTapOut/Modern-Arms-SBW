package de.masbw.devtest;

import de.masbw.MaSbw;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class GunCraftingGameTests {

    /** Einheitliches Waffen-Crafting: Waffen und Aufsätze nur aus den drei Waffenteilen, Munition aus Kupfer, Schwarzpulver, Eisen */
    @GameTest(template = "range", batch = "waffen_bau")
    public static void gunsUseThreeParts(GameTestHelper h) {
        var server = h.getLevel().getServer();
        de.masbw.combat.GunCrafting.apply(server);
        var parts = java.util.Set.of(de.masbw.registry.ModItems.GUN_STEEL.get(), de.masbw.registry.ModItems.GUN_MECHANISM.get(),
                de.masbw.registry.ModItems.PRECISION_PART.get());
        int guns = 0, other = 0, rounds = 0, atts = 0;
        List<String> bad = new ArrayList<>();
        StringBuilder sample = new StringBuilder();
        var raw = java.util.Set.of(net.minecraft.world.item.Items.COPPER_INGOT, net.minecraft.world.item.Items.GUNPOWDER,
                net.minecraft.world.item.Items.IRON_INGOT);
        for (var r : server.getRecipeManager().getRecipes()) {
            if (!(r instanceof com.tacz.guns.crafting.GunSmithTableRecipe g)) continue;
            var out = g.getOutput();
            boolean ammo = com.tacz.guns.api.item.IAmmo.getIAmmoOrNull(out) != null;
            boolean att = com.tacz.guns.api.item.IAttachment.getIAttachmentOrNull(out) != null;
            if (ammo || att) {
                if (ammo) rounds++;
                else atts++;
                for (var in : g.getInputs()) {
                    var items = in.getIngredient().getItems();
                    boolean ok = items.length > 0 && java.util.Arrays.stream(items).anyMatch(st -> (ammo ? raw : parts).contains(st.getItem()));
                    if (!ok) bad.add(r.getId() + ":" + (items.length > 0 ? items[0] : "leer"));
                }
                if (r.getId().getPath().endsWith("556nato") || r.getId().getPath().endsWith("9mm") || r.getId().getPath().endsWith("rpg_rocket")) {
                    sample.append(r.getId()).append('(').append(out.getCount()).append(")=");
                    for (var in : g.getInputs()) sample.append(in.getCount()).append(' ').append(in.getIngredient().getItems()[0].getItem()).append(", ");
                }
                continue;
            }
            if (com.tacz.guns.api.item.IGun.getIGunOrNull(out) == null) {
                other++;
                continue;
            }
            guns++;
            for (var in : g.getInputs())
                for (var st : in.getIngredient().getItems())
                    if (!parts.contains(st.getItem())) bad.add(r.getId() + ":" + st.getItem());
            if (r.getId().getPath().endsWith("ak47") || r.getId().getPath().endsWith("ai_awp") || r.getId().getPath().endsWith("glock_17")) {
                sample.append(r.getId().getPath()).append('=');
                for (var in : g.getInputs()) sample.append(in.getCount()).append(' ').append(in.getIngredient().getItems()[0].getItem()).append(", ");
            }
        }
        h.assertTrue(bad.isEmpty(), "andere Zutaten in Waffenrezepten: " + bad.subList(0, Math.min(5, bad.size())));
        h.assertTrue(guns >= 60 && rounds >= 10 && atts >= 20, "Waffen " + guns + ", Munition " + rounds + ", Aufsätze " + atts);
        MaSbw.LOG.info("Waffen-Crafting: {} Waffen, {} Munition, {} Aufsätze, {} andere; {}", guns, rounds, atts, other, sample);
        h.succeed();
    }
}
