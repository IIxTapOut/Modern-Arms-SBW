package de.masbw.devtest;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.recipe.vehicle.VehicleAssemblingRecipe;
import de.masbw.MaSbw;
import de.masbw.compat.Hidden;
import de.masbw.fob.SbwVehicles;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Ausgeblendete SBW-Inhalte und das Vintage Vehicle Pack: was es gibt, was nicht, und dass jedes Fahrzeug baubar ist. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class HiddenGameTests {
    /** Fahrzeuge ohne Bauplan am Montagetisch: Geschütze und Gestelle, die anders entstehen, und der Tisch selbst. */
    static final Set<String> NO_RECIPE = Set.of("superbwarfare:tow", "superbwarfare:drone", "superbwarfare:mortar",
            "superbwarfare:vehicle_assembling_table", "vvp:ags_30", "vvp:kornet", "vvp:d30");

    /** Kein Rezept macht eine ausgeblendete Waffe, einen ihrer Baupläne oder ein ausgeblendetes Fahrzeug. */
    @GameTest(template = "range", timeoutTicks = 20, batch = "hidden")
    public static void noRecipeForHiddenThings(GameTestHelper h) {
        var sl = h.getLevel();
        List<String> bad = new ArrayList<>();
        for (var r : sl.getRecipeManager().getRecipes())
            if (Hidden.recipe(r, sl.registryAccess())) bad.add(r.getId().toString());
        h.assertTrue(bad.isEmpty(), "Rezepte für Ausgeblendetes: " + bad);
        h.assertTrue(Hidden.item(BuiltInRegistries.ITEM.get(new ResourceLocation("superbwarfare", "ak_47"))), "die SBW-AK ist ausgeblendet");
        h.assertTrue(!Hidden.item(BuiltInRegistries.ITEM.get(new ResourceLocation("superbwarfare", "javelin"))), "der Javelin bleibt");
        h.assertTrue(!Hidden.item(BuiltInRegistries.ITEM.get(new ResourceLocation("superbwarfare", "igla_9k38"))), "die Igla bleibt");
        h.assertTrue(!Hidden.item(BuiltInRegistries.ITEM.get(new ResourceLocation("superbwarfare", "repair_tool"))), "das Reparaturwerkzeug bleibt");
        // Zubehör der ausgeblendeten Waffen geht, was Fahrzeuge laden, bleibt
        for (String gone : new String[]{"handgun_ammo", "shotgun_ammo", "grenade_40mm", "taser_electrode", "empty_perk", "ap_bullet", "lucky_container"})
            h.assertTrue(Hidden.item(BuiltInRegistries.ITEM.get(new ResourceLocation("superbwarfare", gone))), gone + " ist ausgeblendet");
        for (String keep : new String[]{"rifle_ammo", "heavy_ammo", "rpg_rocket_standard", "javelin_missile", "small_shell_he"})
            h.assertTrue(!Hidden.item(BuiltInRegistries.ITEM.get(new ResourceLocation("superbwarfare", keep))), keep + " bleibt");
        h.assertTrue(Hidden.vehicle("vvp:nh_90"), "das NH90 ohne Fahrzeugdaten ist ausgeblendet");
        h.succeed();
    }

    /** Jedes Fahrzeug, das es gibt (SBW ohne die ausgeblendeten, alle des Vintage Vehicle Packs), hat einen Bauplan. */
    @GameTest(template = "range", timeoutTicks = 20, batch = "hidden")
    public static void everyVehicleCanBeBuilt(GameTestHelper h) {
        var sl = h.getLevel();
        Set<EntityType<?>> built = new HashSet<>();
        for (VehicleAssemblingRecipe r : SbwVehicles.recipes(sl)) built.add(SbwVehicles.resultType(r));
        List<String> missing = new ArrayList<>();
        int vvp = 0;
        for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) {
            if (!(t.create(sl) instanceof VehicleEntity v)) continue;
            v.discard();
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(t).toString();
            if (id.startsWith("vvp:")) vvp++;
            if (Hidden.vehicle(t)) {
                h.assertTrue(!built.contains(t), id + " ist ausgeblendet, steht aber im Terminal");
                continue;
            }
            if (!built.contains(t) && !NO_RECIPE.contains(id)) missing.add(id);
        }
        h.assertTrue(vvp >= 40, "das Vintage Vehicle Pack ist geladen: " + vvp + " Fahrzeuge");
        h.assertTrue(missing.isEmpty(), "ohne Bauplan: " + missing);
        h.succeed();
    }

    /** Die Beute aus SBW-Kisten enthält keine ausgeblendeten Baupläne mehr. */
    @GameTest(template = "range", timeoutTicks = 20, batch = "hidden")
    public static void lootHasNoHiddenThings(GameTestHelper h) {
        var sl = h.getLevel();
        var table = sl.getServer().getLootData().getLootTable(new ResourceLocation("superbwarfare", "chests/blue_print_rare"));
        int rolled = 0;
        for (int i = 0; i < 200; i++) {
            LootParams p = new LootParams.Builder(sl).withParameter(LootContextParams.ORIGIN, h.absoluteVec(new net.minecraft.world.phys.Vec3(1, 1, 1)))
                    .create(LootContextParamSets.CHEST);
            for (ItemStack st : table.getRandomItems(p)) {
                rolled++;
                h.assertTrue(!Hidden.stack(st), "ausgeblendet in der Beute: " + st);
            }
        }
        h.assertTrue(rolled > 0, "die SBW-Kiste gibt überhaupt etwas her");
        h.succeed();
    }
}
