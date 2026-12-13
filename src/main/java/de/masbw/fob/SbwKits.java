package de.masbw.fob;

import com.atsuishio.superbwarfare.data.DataLoader;
import com.atsuishio.superbwarfare.data.vehicle.VehicleData;
import com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bausätze für SBW-Fahrzeuge (der Konfigurator am Fahrzeug-Terminal). SBW kann jedes einzelne Fahrzeug über eine
 * Eigenschafts-Überschreibung (JSON) verändern; ein Bausatz setzt dort Werte, ausgehend von den Grundwerten des Typs.
 * Welche Bausätze ein Fahrzeug hat, steht in seinen Entity-Daten ({@link #TAG}); die Überschreibung wird bei jedem Einbau
 * aus allen Bausätzen neu berechnet. Sichtbare Anbauteile gibt es nicht (SBW-Modelle haben keine Anbaupunkte).
 * <p>
 * Bausätze ändern nur Grundwerte (Hülle, Schutz, Gewicht, Energie, Selbstreparatur). Was ein Fahrzeug selbst mitbringt
 * (Nebelwerfer des M1A2, Flares der Hubschrauber, Waffen) bleibt unangetastet: Ob und wie ein Fahrzeug Täuschkörper wirft,
 * steckt bei SBW im Code des Fahrzeugs; nur ein- und ausschalten ginge über die Daten, und auf einem Fahrzeug ohne eigene
 * Nebelwerfer kämen dann Flares heraus. Darum gibt es keine Täuschkörper-Bausätze mehr.
 */
public final class SbwKits {
    private SbwKits() {}

    public static final String TAG = "masbw_kits";

    /** Für welche Fahrzeuge ein Bausatz taugt. */
    public enum For { GROUND, ARMOR, AIR, ANY }

    /**
     * Die Bausätze: was sie ändern (Faktoren auf Grundwerte), für wen, was sie kosten.
     * <ul>
     *     <li>APPLIQUE – Zusatzpanzerung: +25 % Hülle, schwerer.</li>
     *     <li>ERA – Reaktivpanzerung (nur Panzer und Schützenpanzer): jeder Treffer macht 20 % weniger Schaden.</li>
     *     <li>SMOKE, FLARES – früher Täuschkörper; nicht mehr angeboten und ohne Wirkung (alte Spielstände).</li>
     *     <li>FIELD_REPAIR – Feldinstandsetzung: das Fahrzeug flickt sich nach einem Treffer langsam selbst (1 % je Sekunde,
     *     nie weniger als es selbst kann).</li>
     *     <li>BATTERY – Zusatzakkus: 50 % mehr Energiespeicher.</li>
     * </ul>
     */
    public enum Kit {
        APPLIQUE(For.GROUND, 0.25, 0, 0, 0, 0.15),
        ERA(For.ARMOR, 0, 0.2, 0, 0, 0.05),
        SMOKE(For.GROUND, 0, 0, 6, 0, 0),
        FLARES(For.AIR, 0, 0, 8, 0, 0),
        FIELD_REPAIR(For.ANY, 0, 0, 0, 0.01, 0),
        BATTERY(For.ANY, 0, 0, 0, 0, 0.03);

        public final For fits;
        /** Mehr Hülle, weniger Schaden je Treffer, Täuschkörper-Salven, Selbstreparatur je Sekunde (Anteil der Hülle), mehr Gewicht. */
        public final double hull, armor, decoys, repair, mass;

        Kit(For fits, double hull, double armor, double decoys, double repair, double mass) {
            this.fits = fits;
            this.hull = hull;
            this.armor = armor;
            this.decoys = decoys;
            this.repair = repair;
            this.mass = mass;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** Was der Einbau kostet (Vanilla und SBW-Material). */
        public List<ItemStack> cost() {
            return switch (this) {
                case APPLIQUE -> List.of(new ItemStack(SbwSupplies.sbw("steel_ingot"), 24), new ItemStack(Items.IRON_BLOCK, 2));
                case ERA -> List.of(new ItemStack(SbwSupplies.sbw("steel_ingot"), 16), new ItemStack(Items.TNT, 8), new ItemStack(Items.REDSTONE, 8));
                case SMOKE -> List.of(new ItemStack(SbwSupplies.sbw("steel_ingot"), 6), new ItemStack(SbwSupplies.sbw("m18_smoke_grenade"), 6));
                case FLARES -> List.of(new ItemStack(SbwSupplies.sbw("steel_ingot"), 6), new ItemStack(Items.FIREWORK_ROCKET, 8), new ItemStack(Items.GLOWSTONE_DUST, 8));
                case FIELD_REPAIR -> List.of(new ItemStack(SbwSupplies.sbw("steel_ingot"), 8), new ItemStack(Items.ANVIL), new ItemStack(Items.REDSTONE, 16));
                case BATTERY -> List.of(new ItemStack(SbwSupplies.sbw("medium_battery_pack"), 2), new ItemStack(Items.COPPER_INGOT, 16));
            };
        }

        /** Wird der Bausatz noch angeboten? Die Täuschkörper nicht mehr (siehe oben). */
        public boolean offered() {
            return decoys == 0;
        }

        public boolean fits(EntityType<?> type) {
            if (!offered()) return false;
            VehicleType k = SbwVehicles.kindOf(type);
            boolean air = k == VehicleType.HELICOPTER || k == VehicleType.AIRPLANE;
            return switch (fits) {
                case GROUND -> !air && k != VehicleType.DEFENSE && k != VehicleType.DRONE && k != VehicleType.EMPTY;
                case ARMOR -> k == VehicleType.TANK || k == VehicleType.APC || k == VehicleType.AA;
                case AIR -> air;
                case ANY -> k != VehicleType.DRONE && k != VehicleType.EMPTY;
            };
        }
    }

    /** Die Bausätze, die in diesem Fahrzeug stecken. */
    public static List<Kit> fitted(VehicleEntity v) {
        List<Kit> out = new ArrayList<>();
        ListTag l = v.getPersistentData().getList(TAG, Tag.TAG_STRING);
        for (int i = 0; i < l.size(); i++)
            for (Kit k : Kit.values()) if (k.offered() && k.id().equals(l.getString(i))) out.add(k);
        return out;
    }

    public static boolean has(VehicleEntity v, Kit k) {
        return fitted(v).contains(k);
    }

    /** Baut einen Bausatz ein und schreibt die Überschreibung neu. */
    public static void fit(VehicleEntity v, Kit k) {
        if (has(v, k)) return;
        ListTag l = v.getPersistentData().getList(TAG, Tag.TAG_STRING);
        l.add(StringTag.valueOf(k.id()));
        v.getPersistentData().put(TAG, l);
        apply(v);
    }

    /** Die Werte, die die Bausätze dieses Fahrzeugs ändern, als Überschreibung (andere Einträge bleiben stehen). */
    public static void apply(VehicleEntity v) {
        List<Kit> kits = fitted(v);
        var def = VehicleData.getDefault(v.getType());
        JsonObject over;
        try {
            String old = v.getOverride();
            over = old == null || old.isBlank() ? new JsonObject() : JsonParser.parseString(old).getAsJsonObject();
        } catch (Exception e) {
            over = new JsonObject();
        }
        Map<String, JsonElement> set = new LinkedHashMap<>();
        double hull = 1, armor = 1, repair = 0, mass = 1, energy = 1;
        for (Kit k : kits) {
            hull += k.hull;
            armor *= 1 - k.armor;
            repair += k.repair;
            mass += k.mass;
            if (k == Kit.BATTERY) energy += 0.5;
        }
        float maxHealth = def.getMaxHealth();
        if (hull != 1) set.put("MaxHealth", new com.google.gson.JsonPrimitive((float) (maxHealth * hull)));
        if (mass != 1) set.put("Mass", new com.google.gson.JsonPrimitive((float) (def.getMass() * mass)));
        if (energy != 1 && def.getMaxEnergy() > 0) set.put("MaxEnergy", new com.google.gson.JsonPrimitive((int) Math.min(Integer.MAX_VALUE, def.getMaxEnergy() * energy)));
        if (repair > 0) {
            // RepairAmount ist je Tick, RepairCooldown die Wartezeit nach einem Treffer. Was das Fahrzeug selbst schon
            // kann, wird nie schlechter: die schnellere Wartezeit und die größere Menge gelten.
            float kit = (float) (maxHealth * hull * repair / 20);
            int wait = def.getRepairCooldown() > 0 ? Math.min(200, def.getRepairCooldown()) : 200;
            set.put("RepairCooldown", new com.google.gson.JsonPrimitive(wait));
            set.put("RepairAmount", new com.google.gson.JsonPrimitive(Math.max(kit, def.getRepairAmount())));
        }
        if (armor < 1) {
            // die Schadensregeln des Typs, und danach alles noch einmal mal dem Faktor
            JsonArray mods = new JsonArray();
            try {
                JsonElement d = DataLoader.GSON.toJsonTree(def).getAsJsonObject().get("DamageModifiers");
                if (d != null && d.isJsonArray()) mods.addAll(d.getAsJsonArray());
            } catch (Exception ignored) {
            }
            mods.add(String.format(Locale.ROOT, "All * %.3f", armor));
            set.put("DamageModifiers", mods);
        }
        for (String key : List.of("MaxHealth", "Mass", "MaxEnergy", "HasDecoy", "SmokeDecoy", "DecoyMagazineSize", "RepairCooldown",
                "RepairAmount", "DamageModifiers"))
            over.remove(key);
        for (var e : set.entrySet()) over.add(e.getKey(), e.getValue());
        float frac = v.getHealth() / Math.max(1f, v.getMaxHealth());
        v.setOverride(over.size() == 0 ? "" : over.toString());
        com.atsuishio.superbwarfare.data.vehicle.VehicleData.from(v).update(); // SBW 0.8.9 leert den Zwischenspeicher nur auf dem Client
        // Hülle anteilig mitnehmen: ein volles Fahrzeug bleibt voll
        v.setHealth(Math.min(v.getMaxHealth(), frac * v.getMaxHealth()));
    }

    /** Für den Konfigurator: was das Fahrzeug jetzt hat (Hülle, Schutzfaktor, Täuschkörper, Energie). */
    public static CompoundTag stats(VehicleEntity v) {
        CompoundTag t = new CompoundTag();
        t.putFloat("hull", v.getMaxHealth());
        float armor = 1;
        for (Kit k : fitted(v)) armor *= (float) (1 - k.armor);
        t.putFloat("armor", armor);
        t.putBoolean("decoy", v.hasDecoy());
        t.putInt("energy", v.getMaxEnergy());
        return t;
    }
}
