package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.compat.Hidden;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Kein echter Test, sondern ein Bericht für die Durchsicht von Hand: jeder Gegenstand von SBW, Vintage Vehicle Pack und
 * TaCZ mit Art, ausgeblendet ja/nein, im Kreativinventar, wie viele Rezepte ihn machen und in wie vielen er Zutat ist.
 * Landet in run-gametest/inventar.txt.
 */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class ReportGameTests {
    @GameTest(template = "range", timeoutTicks = 20, batch = "report", required = false)
    public static void inventoryReport(GameTestHelper h) {
        var sl = h.getLevel();
        Map<Item, Integer> made = new HashMap<>(), used = new HashMap<>();
        Map<Item, Set<String>> madeBy = new HashMap<>();
        for (Recipe<?> r : sl.getRecipeManager().getRecipes()) {
            ItemStack out;
            try {
                out = r.getResultItem(sl.registryAccess());
            } catch (RuntimeException e) {
                out = ItemStack.EMPTY;
            }
            if (!out.isEmpty()) {
                made.merge(out.getItem(), 1, Integer::sum);
                madeBy.computeIfAbsent(out.getItem(), k -> new HashSet<>()).add(BuiltInRegistries.RECIPE_TYPE.getKey(r.getType()).toString());
            }
            Set<Item> seen = new HashSet<>();
            for (Ingredient in : r.getIngredients())
                for (ItemStack st : in.getItems()) if (seen.add(st.getItem())) used.merge(st.getItem(), 1, Integer::sum);
        }
        Set<Item> creative = new HashSet<>();
        String creativeNote = "";
        try {
            CreativeModeTabs.tryRebuildTabContents(FeatureFlags.DEFAULT_FLAGS, true, sl.registryAccess());
            for (CreativeModeTab tab : BuiltInRegistries.CREATIVE_MODE_TAB)
                for (ItemStack st : tab.getDisplayItems()) creative.add(st.getItem());
        } catch (Throwable t) {
            creativeNote = "Kreativinventar nicht lesbar: " + t;
        }
        Map<String, List<String>> lines = new TreeMap<>();
        for (Item it : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(it);
            String ns = id.getNamespace();
            if (!ns.equals("superbwarfare") && !ns.equals("vvp") && !ns.equals("tacz")) continue;
            lines.computeIfAbsent(ns, k -> new ArrayList<>()).add(String.format("%-45s %-28s %-7s %-9s %3d %-40s %3d", id.getPath(),
                    it.getClass().getSimpleName(), Hidden.item(it) ? "AUS" : "-", creative.contains(it) ? "kreativ" : "-",
                    made.getOrDefault(it, 0), String.join(",", madeBy.getOrDefault(it, Set.of())), used.getOrDefault(it, 0)));
        }
        StringBuilder sb = new StringBuilder(creativeNote).append('\n');
        // Fahrzeug-Baupläne: Zutaten, die ausgeblendet sind oder sich nicht herstellen lassen (Mod-Gegenstände ohne Rezept)
        sb.append("== Fahrzeug-Zutaten ohne Rezept oder ausgeblendet\n");
        for (var r : de.masbw.fob.SbwVehicles.recipes(sl)) {
            var t = de.masbw.fob.SbwVehicles.resultType(r);
            for (var in : r.inputs)
                for (ItemStack st : in.getIngredient().getItems()) {
                    ResourceLocation id = BuiltInRegistries.ITEM.getKey(st.getItem());
                    if (id.getNamespace().equals("minecraft")) continue;
                    boolean hidden = Hidden.item(st.getItem()), none = made.getOrDefault(st.getItem(), 0) == 0;
                    if (hidden || none) sb.append(String.format("%s braucht %s x%d%s%s%n", t == null ? "?" : BuiltInRegistries.ENTITY_TYPE.getKey(t),
                            id, in.count, hidden ? " AUSGEBLENDET" : "", none ? " ohne Rezept" : ""));
                }
        }
        sb.append(String.format("%-45s %-28s %-7s %-9s %3s %-40s %3s%n", "id", "Klasse", "ausbl.", "Kreativ", "Rz", "Rezeptarten", "Zut"));
        for (var e : lines.entrySet()) {
            sb.append("\n== ").append(e.getKey()).append('\n');
            for (String l : e.getValue()) sb.append(l).append('\n');
        }
        try {
            Files.writeString(Path.of("inventar.txt"), sb.toString());
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
        h.succeed();
    }
}
