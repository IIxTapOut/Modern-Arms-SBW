package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.fob.FobPlan;
import de.masbw.fob.SbwVehicles;
import de.masbw.fob.VehicleWorkshop;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Ökonomie-Bericht (kein Prüfschritt, nur Zahlen): Was kostet jedes Fahrzeug der Terminals und jedes Gebäude, in
 * Smaragden zu den Preisen des Quartiermeisters? Zutaten, die er nicht verkauft, stehen gesondert da. Schreibt
 * run-gametest/oekonomie.txt.
 */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class EconomyReport {

    /** Preis je Stück in Smaragden beim Quartiermeister. */
    static Map<Item, Double> prices() {
        Map<Item, Double> p = new LinkedHashMap<>();
        p.put(Items.IRON_INGOT, 1 / 3.0);
        p.put(Items.COPPER_INGOT, 1 / 4.0);
        p.put(Items.REDSTONE, 1 / 6.0);
        p.put(Items.LAPIS_LAZULI, 1 / 6.0);
        p.put(Items.COAL, 1 / 8.0);
        p.put(Items.GLASS, 1 / 8.0);
        p.put(Items.COBBLESTONE, 1 / 32.0);
        p.put(item("superbwarfare:steel_ingot"), 1 / 2.0);
        p.put(item("superbwarfare:tungsten_ingot"), 2.0);
        p.put(item("superbwarfare:cemented_carbide_ingot"), (double) de.masbw.entity.QuartermasterTrades.CARBIDE);
        p.put(Items.DIAMOND, 6.0);
        p.put(Items.NETHERITE_INGOT, 12.0);
        p.put(item("superbwarfare:common_blueprint_data_chip"), 10.0);
        // Bauteile beim Quartiermeister (QuartermasterTrades.PARTS)
        for (var e : de.masbw.entity.QuartermasterTrades.partPrices().entrySet()) p.put(item(e.getKey()), (double) e.getValue());
        // Blöcke aus käuflichen Barren (9 Stück)
        p.put(Items.IRON_BLOCK, 3.0);
        p.put(Items.COPPER_BLOCK, 9 / 4.0);
        p.put(Items.REDSTONE_BLOCK, 1.5);
        p.put(item("superbwarfare:steel_block"), 4.5);
        p.put(item("superbwarfare:cemented_carbide_block"), 9.0 * de.masbw.entity.QuartermasterTrades.CARBIDE);
        return p;
    }

    /**
     * Preis eines Stücks in Smaragden: beim Quartiermeister, sonst über das billigste Werkbankrezept (Form oder formlos)
     * bis auf käufliche Rohstoffe zurückgerechnet; null, wenn das nicht geht.
     */
    static Double unit(net.minecraft.server.level.ServerLevel level, Item it, Map<Item, Double> price, int depth) {
        if (price.containsKey(it)) return price.get(it);
        if (depth > 6) return null;
        if (MEMO.containsKey(it)) return MEMO.get(it);
        MEMO.put(it, null);   // gegen Kreise
        Double best = null;
        for (var r : level.getRecipeManager().getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING)) {
            ItemStack res = r.getResultItem(level.registryAccess());
            if (res.getItem() != it || res.isEmpty()) continue;
            double sum = 0;
            boolean ok = true;
            for (var ing : r.getIngredients()) {
                if (ing.isEmpty()) continue;
                Double low = null;
                for (ItemStack o : ing.getItems()) {
                    Double pr = unit(level, o.getItem(), price, depth + 1);
                    if (pr != null && (low == null || pr < low)) low = pr;
                }
                if (low == null) {
                    ok = false;
                    break;
                }
                sum += low;
            }
            if (ok && (best == null || sum / res.getCount() < best)) best = sum / res.getCount();
        }
        MEMO.put(it, best);
        return best;
    }

    static final Map<Item, Double> MEMO = new java.util.HashMap<>();

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(new ResourceLocation(id));
    }

    @GameTest(template = "range", timeoutTicks = 20, batch = "report_economy")
    public static void economyReport(GameTestHelper h) throws Exception {
        var level = h.getLevel();
        Map<Item, Double> price = prices();
        MEMO.clear();
        // Grundstoffe, die man draußen leicht findet oder herstellt (nicht beim Quartiermeister): Schätzwert
        price.put(Items.SAND, 1 / 64.0);
        price.put(Items.GRAVEL, 1 / 64.0);
        price.put(Items.OAK_PLANKS, 1 / 64.0);
        price.put(Items.OAK_LOG, 1 / 16.0);
        price.put(Items.STRING, 1 / 16.0);
        price.put(Items.LEATHER, 1 / 8.0);
        price.put(Items.GUNPOWDER, 1 / 8.0);
        price.put(Items.BONE_MEAL, 1 / 32.0);
        price.put(Items.WHITE_WOOL, 1 / 16.0);
        price.put(Items.CLAY_BALL, 1 / 32.0);
        price.put(Items.GLOWSTONE_DUST, 1 / 4.0);
        price.put(Items.QUARTZ, 1 / 4.0);
        price.put(Items.OBSIDIAN, 1 / 2.0);
        price.put(Items.GOLD_INGOT, 1 / 3.0);
        price.put(Items.SLIME_BALL, 1 / 4.0);
        price.put(Items.BLACK_WOOL, 1 / 12.0);
        price.put(Items.BRICKS, 1 / 8.0);
        for (Item dye : List.of(Items.BLACK_DYE, Items.GREEN_DYE, Items.YELLOW_DYE, Items.RED_DYE, Items.WHITE_DYE)) price.put(dye, 1 / 16.0);
        List<String> out = new ArrayList<>();
        Map<String, Integer> missing = new TreeMap<>();
        out.add("# Fahrzeuge (Terminal-Art; Smaragde zu Quartiermeister-Preisen; nicht käufliche Zutaten)");
        for (String kind : List.of("ground", "rotor", "fixed")) {
            List<String[]> rows = new ArrayList<>();
            for (var r : SbwVehicles.recipes(level)) {
                if (!VehicleWorkshop.builds(kind, r)) continue;
                double em = 0;
                StringBuilder parts = new StringBuilder(), odd = new StringBuilder();
                for (var c : VehicleWorkshop.costOf(r)) {
                    ItemStack[] opts = c.ingredient().getItems();
                    Double best = null;
                    for (ItemStack o : opts) {
                        Double pr = unit(level, o.getItem(), price, 0);
                        if (pr != null && (best == null || pr < best)) best = pr;
                    }
                    String name = opts.length == 0 ? "?" : BuiltInRegistries.ITEM.getKey(opts[0].getItem()).getPath();
                    parts.append(c.n()).append(' ').append(name).append(", ");
                    if (best == null) {
                        odd.append(c.n()).append(' ').append(name).append(", ");
                        missing.merge(name, 1, Integer::sum);
                    } else em += best * c.n();
                }
                var t = SbwVehicles.resultType(r);
                rows.add(new String[]{String.format(java.util.Locale.ROOT, "%5.0f", em),
                        BuiltInRegistries.ENTITY_TYPE.getKey(t).toString(), parts.toString(), odd.toString()});
            }
            rows.sort((a, b) -> Double.compare(Double.parseDouble(a[0].trim()), Double.parseDouble(b[0].trim())));
            out.add("## " + kind + " (" + rows.size() + ")");
            for (String[] row : rows) out.add(row[0] + " | " + row[1] + " | " + row[2] + (row[3].isEmpty() ? "" : " | NICHT KÄUFLICH: " + row[3]));
        }
        out.add("");
        out.add("# Gebäude (Smaragde; nicht käufliche Zutaten)");
        double total = 0;
        for (FobPlan.Building b : FobPlan.get(level.getServer()).buildings) {
            double em = 0;
            StringBuilder odd = new StringBuilder();
            for (var c : b.cost().entrySet()) {
                Item it = item(c.getKey());
                Double pr = unit(level, it, price, 0);
                int n = de.masbw.fob.FobManager.scaled(c.getValue(), de.masbw.Config.BUILD_COST.get());
                if (pr == null) odd.append(n).append(' ').append(c.getKey()).append(", ");
                else em += pr * n;
            }
            total += em;
            out.add(String.format(java.util.Locale.ROOT, "%5.0f | %s | %s%s", em, b.id(), b.cost(), odd.length() == 0 ? "" : " | NICHT KÄUFLICH: " + odd));
        }
        out.add(String.format(java.util.Locale.ROOT, "Summe aller Gebäude: %.0f Smaragde", total));
        out.add("");
        out.add("# Bauteile (Smaragde je Stück)");
        for (String id : List.of("large_motor", "motor", "small_battery_pack", "medium_battery_pack", "large_battery_pack",
                "light_armament_module", "medium_armament_module", "heavy_armament_module", "wheel", "track", "propeller",
                "large_propeller", "cemented_carbide_block", "tungsten_block", "steel_block", "cannon_core"))
            out.add(String.format(java.util.Locale.ROOT, "%7.1f | %s", java.util.Objects.requireNonNullElse(unit(level, item("superbwarfare:" + id), price, 0), -1.0), id));
        Double fan = unit(level, item("ashvehicle:enginefanitem"), price, 0);
        out.add("    " + fan + " | ashvehicle:enginefanitem");
        out.add("# Nicht käufliche Zutaten (in wie vielen Fahrzeugen): " + missing);
        Files.write(Path.of("oekonomie.txt"), out);
        h.succeed();
    }
}
