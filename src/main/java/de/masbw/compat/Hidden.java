package de.masbw.compat;

import com.atsuishio.superbwarfare.item.gun.GunItem;
import com.atsuishio.superbwarfare.recipe.vehicle.VehicleAssemblingRecipe;
import de.masbw.MaSbw;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Was von Superb Warfare ausgeblendet wird, ohne SBW zu ändern: die futuristischen Fahrzeuge, die SBW-Fassungen der
 * Fahrzeuge, die das Vintage Vehicle Pack besser hat, und die Handwaffen, die TaCZ ersetzt (es bleiben Javelin und Igla,
 * die TaCZ nicht hat, und das Reparaturwerkzeug, das keine Waffe ist), samt ihrem Zubehör ({@link #EXTRA_ITEMS}).
 * Dazu kaputte Fahrzeuge anderer Mods ({@link #BROKEN}).
 * <p>
 * Ausgeblendet heißt: kein Rezept (auch kein Bauplan am Montagetisch), nicht in der Beute (eigener Beute-Modifikator nach
 * denen von SBW), nicht im Kreativinventar, nicht im Fahrzeugterminal der Basis. Wer so ein Ding schon hat, behält es.
 */
public final class Hidden {
    private Hidden() {}

    public static final String SBW = "superbwarfare";

    /**
     * SBW-Fahrzeuge, die es nicht mehr gibt: futuristisch oder Spaß, und die Dopplungen mit dem Vintage Vehicle Pack.
     * Der Bradley bleibt: der des Vintage Vehicle Pack ist kaputt ({@link #BROKEN}).
     */
    public static final Set<String> VEHICLES = Set.of(
            "prism_tank", "kirov", "annihilator", "laser_tower", "waveforce_tower", "kv_16", "yx_100",
            "air_sheep", "happiest_ghast", "wheel_chair", "tom_6",
            "bmp_2", "mi_28", "m_1a_2", "t_90a");

    /** SBW-"Waffen", die bleiben: Javelin, Igla, das Reparaturwerkzeug und die interne Fahrzeugwaffe. */
    public static final Set<String> KEEP_GUNS = Set.of("javelin", "igla_9k38", "repair_tool", "vehicle_gun");

    /**
     * Zubehör, das nur den ausgeblendeten SBW-Handwaffen dient, und SBW-Spaßinhalte: Pistolen-, Scharfschützen- und
     * Schrotmunition samt Kisten, Taser-Elektroden, 40-mm-Granaten (M79/M32), die Tandem-RPG-Rakete, der Umschmiedetisch
     * und die Perks. Gewehr- und schwere Munition bleiben: Fahrzeug-MGs laden sie. Die Standard-RPG-Rakete bleibt: Die
     * Pautina verschießt sie. Dazu die Spaß-Waffe BEAST, die Spawn-Eier der Spaß-Wesen (die spawnen bei SBW ohnehin
     * nicht von selbst) und der Glückscontainer aus dem Kreativinventar (er würfelt auch ausgeblendete Fahrzeuge aus).
     */
    public static final Set<String> EXTRA_ITEMS = Set.of(
            "handgun_ammo", "sniper_ammo", "shotgun_ammo", "handgun_ammo_box", "sniper_ammo_box", "shotgun_ammo_box",
            "taser_electrode", "grenade_40mm", "rpg_rocket_tbg", "reforging_table", "empty_perk",
            "ammo_perk_data_chip", "functional_perk_data_chip", "damage_perk_data_chip",
            "beast", "senpai_spawn_egg", "steel_coil_spawn_egg", "lucky_container");

    /**
     * Fahrzeuge anderer Mods, die kaputt ankommen: das NH90 des Vintage Vehicle Pack 0.2.1 hat keine Fahrzeugdaten (die
     * Datei heißt nh90, das Fahrzeug nh_90) und wäre ein Kasten ohne Sitze und Rotor. Der M3A3 Bradley des Vintage
     * Vehicle Pack 0.2.1 zeigt eine zerstückelte Textur (mit und ohne Shader, Foto mit -Pfahrzeugbilder); dafür gibt es
     * den heilen M2 Bradley von SBW. Mit einem VVP-Update prüfen.
     * <p>
     * Aus AshVehicle 4.6: „Zelenskyy“ (ein Spaßfahrzeug, das eine reale Person zeigt), die MiG-15 (ohne Fahrzeugdaten),
     * die USS Zumwalt (ein Kriegsschiff, kein Bauplan) und die M777 (ohne Fahrzeugdaten). T-90 und UH-60 finden ihre
     * Fahrzeugdaten nicht (Dateien t-90 und uh-60, Fahrzeuge t_90 und uh_60): ohne Energie, Art und Bausätze. Dafür gibt
     * es den T-90M des Vintage Vehicle Pack und den MH-60M von AshVehicle.
     */
    public static final Set<String> BROKEN = Set.of("vvp:nh_90", "vvp:bradley",
            "ashvehicle:zelensky", "ashvehicle:mig_15", "ashvehicle:zumwalt", "ashvehicle:m_777",
            "ashvehicle:t_90", "ashvehicle:uh_60",
            // vom Besitzer aussortiert (15.12.)
            "ashvehicle:b52", "ashvehicle:kv-2", "ashvehicle:gepard-1a2", "ashvehicle:sapsan-grim2");

    /** Gegenstände anderer Mods, die es nicht gibt: die Atombombe von AshVehicle (wird auch nicht aufmunitioniert). */
    public static final Set<String> OTHER_ITEMS = Set.of("ashvehicle:nuclearbombitem");

    public static boolean vehicle(@Nullable EntityType<?> type) {
        if (type == null) return false;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return (id.getNamespace().equals(SBW) && VEHICLES.contains(id.getPath())) || BROKEN.contains(id.toString());
    }

    public static boolean vehicle(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && ((rl.getNamespace().equals(SBW) && VEHICLES.contains(rl.getPath())) || BROKEN.contains(rl.toString()));
    }

    /** Eine ausgeblendete SBW-Waffe, ihr Bauplan oder der Bauplan eines ausgeblendeten Fahrzeugs. */
    public static boolean item(Item it) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(it);
        if (!id.getNamespace().equals(SBW)) return BROKEN.contains(id.toString()) || OTHER_ITEMS.contains(id.toString());
        String p = id.getPath();
        if (it instanceof GunItem) return !KEEP_GUNS.contains(p);
        if (EXTRA_ITEMS.contains(p) || it instanceof com.atsuishio.superbwarfare.item.misc.PerkItem) return true;
        if (p.endsWith("_blueprint")) {
            String of = p.substring(0, p.length() - "_blueprint".length());
            if (VEHICLES.contains(of)) return true;
            Item base = BuiltInRegistries.ITEM.get(new ResourceLocation(SBW, of));
            return base instanceof GunItem && !KEEP_GUNS.contains(of);
        }
        return false;
    }

    /** Ein Gegenstand, der ausgeblendet ist, oder ein SBW-Container mit einem ausgeblendeten Fahrzeug darin. */
    public static boolean stack(ItemStack st) {
        if (st.isEmpty()) return false;
        if (item(st.getItem())) return true;
        CompoundTag be = st.getTag() == null ? null : st.getTag().getCompound("BlockEntityTag");
        return be != null && be.contains("EntityType") && vehicle(be.getString("EntityType"));
    }

    public static boolean recipe(Recipe<?> r, net.minecraft.core.RegistryAccess access) {
        if (r instanceof VehicleAssemblingRecipe v) {
            if (vehicle(v.result.entityTypeString)) return true;
            if (!v.result.entityTypeString.isEmpty()) {
                // ein Bauplan für ein Fahrzeug, das es nicht gibt (im Vintage Vehicle Pack: vvp:m1a2, vvp:m1a2_sep)
                ResourceLocation e = ResourceLocation.tryParse(v.result.entityTypeString);
                if (e == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(e)) return true;
            }
            ResourceLocation item = ResourceLocation.tryParse(v.result.itemString);
            return item != null && !v.result.itemString.isEmpty() && item(BuiltInRegistries.ITEM.get(item));
        }
        try {
            return stack(r.getResultItem(access));
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Nimmt die Rezepte der ausgeblendeten Dinge aus der Rezeptliste. Gibt zurück, wie viele es waren. */
    public static int filter(RecipeManager rm, net.minecraft.core.RegistryAccess access) {
        List<Recipe<?>> keep = new ArrayList<>();
        int gone = 0;
        for (Recipe<?> r : rm.getRecipes()) {
            if (recipe(r, access)) gone++;
            else keep.add(r);
        }
        if (gone > 0) rm.replaceRecipes(keep);
        return gone;
    }

    @Mod.EventBusSubscriber(modid = MaSbw.MODID)
    public static final class GameEvents {
        /** Nach dem Laden der Rezepte (die Zuhörer laufen in der Reihenfolge, in der sie dazukamen: nach den Rezepten). */
        @SubscribeEvent
        public static void reload(AddReloadListenerEvent e) {
            RecipeManager rm = e.getServerResources().getRecipeManager();
            var access = e.getRegistryAccess();
            e.addListener(new SimplePreparableReloadListener<Void>() {
                @Override
                protected Void prepare(ResourceManager m, ProfilerFiller p) {
                    return null;
                }

                @Override
                protected void apply(Void v, ResourceManager m, ProfilerFiller p) {
                    int n = filter(rm, access);
                    MaSbw.LOG.info("Ausgeblendete SBW-Inhalte: {} Rezepte entfernt", n);
                }
            });
        }
    }

    @Mod.EventBusSubscriber(modid = MaSbw.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        @SubscribeEvent
        public static void tabs(BuildCreativeModeTabContentsEvent e) {
            List<ItemStack> gone = new ArrayList<>();
            for (var en : e.getEntries()) if (stack(en.getKey())) gone.add(en.getKey());
            for (ItemStack st : gone) e.getEntries().remove(st);
        }
    }
}
