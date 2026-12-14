package de.masbw.fob;

import com.atsuishio.superbwarfare.data.vehicle.VehicleData;
import com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.init.ModRecipes;
import com.atsuishio.superbwarfare.recipe.vehicle.VehicleAssemblingRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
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

    /**
     * Rotorkreise der Hubschrauber, aus den Modellen gemessen (weitester Punkt der Blätter von der Rotorachse, mal zwei).
     * SBW und das Vintage Vehicle Pack geben sie nicht an; ohne Eintrag gilt die längste Seite der Hülle.
     */
    private static final Map<String, Double> ROTOR = Map.of(
            "superbwarfare:ah_6", 8.8, "superbwarfare:mi_28", 15.2,
            "vvp:ah_64", 18.5, "vvp:mi_28", 18.5, "vvp:mi_24", 23.5, "vvp:mi_8", 25.9, "vvp:cobra", 14.4);
    private static final Map<EntityType<?>, Size> SIZES = new HashMap<>();

    public static String id(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
    }

    @Nullable
    public static EntityType<?> type(String id) {
        ResourceLocation rl = id.contains(":") ? ResourceLocation.tryParse(id) : new ResourceLocation("superbwarfare", id);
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

    /** Flugzeuge. */
    public static boolean fixedWing(EntityType<?> type) {
        VehicleType k = kindOf(type);
        return k == VehicleType.AIRPLANE;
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
        double rotor = ROTOR.getOrDefault(String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(type)), 0.0);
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
    /**
     * Die Baupläne der Terminals, je Fahrzeug einer. Gibt es für ein Fahrzeug auch ein Rezept des Addons (Namensraum
     * masbw, etwa der M1A1 Abrams von AshVehicle mit Kosten wie die anderen Kampfpanzer statt 50 Stahlblöcken), gilt
     * dieses.
     */
    public static List<VehicleAssemblingRecipe> recipes(Level level) {
        java.util.Map<EntityType<?>, VehicleAssemblingRecipe> byType = new java.util.LinkedHashMap<>();
        for (Object h : level.getRecipeManager().getAllRecipesFor(ModRecipes.VEHICLE_ASSEMBLING_TYPE.get())) {
            if (!(h instanceof VehicleAssemblingRecipe r) || r.result.entityTypeString.isEmpty()) continue;
            EntityType<?> t = resultType(r);
            if (t == null || de.masbw.compat.Hidden.vehicle(t)) continue;
            VehicleAssemblingRecipe old = byType.get(t);
            if (old == null || ours(r) && !ours(old)) byType.put(t, r);
        }
        return new ArrayList<>(byType.values());
    }

    private static boolean ours(VehicleAssemblingRecipe r) {
        return de.masbw.MaSbw.MODID.equals(r.getId().getNamespace());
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
