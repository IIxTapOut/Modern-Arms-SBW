package de.masbw.fob;

import com.atsuishio.superbwarfare.data.vehicle.VehicleData;
import com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.init.ModRecipes;
import com.atsuishio.superbwarfare.recipe.vehicle.VehicleAssemblingRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Was die Basis über SBW-Fahrzeuge wissen muss: ihre echten Maße (aus den Trefferboxen samt Turm und Rohr gemessen,
 * Rotoren dazugerechnet), was für ein Fahrzeug es ist und wie man es baut (die Baupläne des SBW-Montagetischs).
 */
public final class SbwVehicles {
    private SbwVehicles() {}

    /**
     * Maße eines Fahrzeugs mit der Nase nach vorn: Länge, Breite, Höhe der Hülle; wie weit sie vor und hinter dem
     * Mittelpunkt reicht; Rotorkreis (0: keiner).
     */
    public record Size(double length, double width, double height, double front, double back, double rotor) {
        /** Breite samt Rotor oder Spannweite (was unter einem Dach Platz braucht). */
        public double span() {
            return Math.max(width, rotor);
        }

        /** Länge samt Rotor. */
        public double reach() {
            return Math.max(length, rotor);
        }
    }

    /** Rotorkreise der SBW-Hubschrauber (aus den Modellen: Blattlänge mal zwei plus Nabe). */
    private static final Map<String, Double> ROTOR = Map.of("ah_6", 8.8, "mi_28", 15.2);
    private static final Map<EntityType<?>, Size> SIZES = new HashMap<>();

    public static String id(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
    }

    @Nullable
    public static EntityType<?> type(String id) {
        ResourceLocation rl = id.contains(":") ? ResourceLocation.tryParse(id) : ResourceLocation.fromNamespaceAndPath("superbwarfare", id);
        if (rl == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) return null;
        return BuiltInRegistries.ENTITY_TYPE.get(rl);
    }

    public static VehicleType kindOf(EntityType<?> type) {
        try {
            return VehicleData.getDefault(type).getType();
        } catch (Exception e) {
            return VehicleType.EMPTY;
        }
    }

    public static boolean helicopter(EntityType<?> type) {
        return kindOf(type) == VehicleType.HELICOPTER;
    }

    /** Flugzeuge und Luftschiffe. */
    public static boolean fixedWing(EntityType<?> type) {
        VehicleType k = kindOf(type);
        return k == VehicleType.AIRPLANE || k == VehicleType.AIRSHIP;
    }

    /** Kampfpanzer und Panzerhaubitzen: die braucht die ausgebaute Halle mit dem Kran. */
    public static boolean heavy(EntityType<?> type) {
        return kindOf(type) == VehicleType.TANK;
    }

    /** Die Maße eines Fahrzeugs (einmal gemessen, dann gemerkt). */
    public static Size size(Level level, EntityType<?> type) {
        Size s = SIZES.get(type);
        if (s != null) return s;
        s = measure(level, type);
        SIZES.put(type, s);
        return s;
    }

    private static Size measure(Level level, EntityType<?> type) {
        double rotor = ROTOR.getOrDefault(id(type), 0.0);
        if (!(type.create(level) instanceof VehicleEntity v)) {
            double w = type.getWidth(), h = type.getHeight();
            return new Size(w, w, h, w / 2, w / 2, rotor);
        }
        try {
            v.moveTo(0, 0, 0, 0f, 0f);
            v.updateOBB();
            double minX = 0, maxX = 0, maxY = 0, minZ = 0, maxZ = 0;
            boolean any = false;
            for (var obb : v.getOBBs()) {
                for (Vector3d c : obb.getVertices()) {
                    if (!any) {
                        minX = maxX = c.x;
                        minZ = maxZ = c.z;
                        maxY = c.y;
                        any = true;
                    }
                    minX = Math.min(minX, c.x);
                    maxX = Math.max(maxX, c.x);
                    maxY = Math.max(maxY, c.y);
                    minZ = Math.min(minZ, c.z);
                    maxZ = Math.max(maxZ, c.z);
                }
            }
            if (!any) {
                double w = type.getWidth(), h = type.getHeight();
                return new Size(w, w, h, w / 2, w / 2, rotor);
            }
            if (helicopter(type) && rotor == 0) rotor = Math.max(maxZ - minZ, maxX - minX);
            // Yaw 0 schaut nach Süden (+z): vorn ist +z
            return new Size(maxZ - minZ, maxX - minX, maxY, maxZ, -minZ, rotor);
        } catch (Exception e) {
            double w = type.getWidth(), h = type.getHeight();
            return new Size(w, w, h, w / 2, w / 2, rotor);
        } finally {
            v.discard();
        }
    }

    /** Alle Baupläne des SBW-Montagetischs, die ein Fahrzeug ergeben. */
    public static List<VehicleAssemblingRecipe> recipes(Level level) {
        List<VehicleAssemblingRecipe> out = new ArrayList<>();
        for (RecipeHolder<?> h : level.getRecipeManager().getAllRecipesFor(ModRecipes.VEHICLE_ASSEMBLING_TYPE.get())) {
            if (h.value() instanceof VehicleAssemblingRecipe r && !r.result.entityTypeString.isEmpty() && resultType(r) != null) out.add(r);
        }
        return out;
    }

    @Nullable
    public static EntityType<?> resultType(VehicleAssemblingRecipe r) {
        return type(r.result.entityTypeString);
    }

    @Nullable
    public static VehicleAssemblingRecipe recipeFor(Level level, EntityType<?> type) {
        for (VehicleAssemblingRecipe r : recipes(level)) if (resultType(r) == type) return r;
        return null;
    }
}
