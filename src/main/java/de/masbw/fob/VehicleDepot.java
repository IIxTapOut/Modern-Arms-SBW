package de.masbw.fob;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.Config;
import de.masbw.MaSbw;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Das Fahrzeugdepot der Basis: Am Terminal lässt sich ein Fahrzeug, das auf einem Platz der Anlage steht, einlagern. Es
 * verschwindet aus der Welt und wird ganz gespeichert (alle Daten des Fahrzeugs: Hülle, Strom, Munition, Bausätze, ...).
 * Ausrollen stellt es genau so wieder auf einen freien Platz. Dazu merkt sich das Depot, welche Fahrzeuge die Basis
 * gebaut hat: Mit der Einstellung „Jedes Fahrzeug nur einmal“ lässt sich ein Typ erst wieder bauen, wenn das eine
 * Exemplar zerstört ist (es steht sonst draußen oder liegt im Depot).
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class VehicleDepot {
    private VehicleDepot() {}

    /** Merkt sich im Fahrzeug, dass es gerade eingelagert wird (dann ist sein Verschwinden kein Verlust). */
    static final String STORING = "masbw_storing";
    /** Platzhalter für ein Fahrzeug, das als Container verladen wurde und noch nicht aufgestellt ist. */
    static final UUID CRATED = new UUID(0, 0);

    public enum State { NONE, OUT, STORED }

    public static final class Data extends SavedData {
        /** Typ -> das Exemplar draußen (oder {@link #CRATED}). */
        final Map<String, UUID> out = new LinkedHashMap<>();
        /** Eingelagert: je {type, nbt, when}. */
        final List<CompoundTag> stored = new ArrayList<>();

        static Data load(CompoundTag t) {
            Data d = new Data();
            CompoundTag o = t.getCompound("out");
            for (String k : o.getAllKeys()) d.out.put(k, o.getUUID(k));
            for (Tag x : t.getList("stored", Tag.TAG_COMPOUND)) d.stored.add((CompoundTag) x);
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            CompoundTag o = new CompoundTag();
            out.forEach(o::putUUID);
            t.put("out", o);
            ListTag l = new ListTag();
            l.addAll(stored);
            t.put("stored", l);
            return t;
        }
    }

    public static Data data(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, "masbw_vehicle_depot");
    }

    public static String id(EntityType<?> t) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(t).toString();
    }

    /** Ob ein Typ schon da ist: draußen (von der Basis gebaut) oder eingelagert. */
    public static State state(ServerLevel level, EntityType<?> t) {
        Data d = data(level);
        String id = id(t);
        for (CompoundTag s : d.stored) if (s.getString("type").equals(id)) return State.STORED;
        return d.out.containsKey(id) ? State.OUT : State.NONE;
    }

    /** Ob dieser Typ gebaut werden darf (die Einstellung, und es gibt ihn noch nicht). */
    public static boolean mayBuild(ServerLevel level, EntityType<?> t) {
        return !Config.VEHICLE_ONCE.get() || state(level, t) == State.NONE;
    }

    /** Ein frisch gebautes Fahrzeug merken (v null: als Container verladen, wird beim Aufstellen zugeordnet). */
    public static void built(ServerLevel level, EntityType<?> t, @Nullable VehicleEntity v) {
        Data d = data(level);
        d.out.put(id(t), v == null ? CRATED : v.getUUID());
        d.setDirty();
    }

    /** Die eingelagerten Fahrzeuge einer Art (ground, rotor, fixed), mit ihrem Platz in der Liste. */
    public static List<CompoundTag> stored(ServerLevel level) {
        return data(level).stored;
    }

    /** Lagert das Fahrzeug ein: speichert alles, nimmt es aus der Welt. */
    public static CompoundTag store(ServerLevel level, VehicleEntity v) {
        CompoundTag nbt = new CompoundTag();
        v.saveWithoutId(nbt);
        nbt.remove("Passengers");
        CompoundTag e = new CompoundTag();
        e.putString("type", id(v.getType()));
        e.put("nbt", nbt);
        e.putLong("when", level.getGameTime());
        e.putFloat("health", v.getHealth());
        e.putFloat("max", v.getMaxHealth());
        e.putInt("energy", v.getEnergy());
        e.putInt("maxEnergy", v.getMaxEnergy());
        Data d = data(level);
        d.stored.add(e);
        d.out.remove(id(v.getType()));
        d.setDirty();
        v.getPersistentData().putBoolean(STORING, true);
        v.ejectPassengers();
        v.discard();
        return e;
    }

    /** Holt das Fahrzeug Nummer index aus dem Depot an diese Stelle; null, wenn es nicht geht (bleibt dann im Depot). */
    @Nullable
    public static VehicleEntity restore(ServerLevel level, int index, Vec3 at, float yaw) {
        Data d = data(level);
        if (index < 0 || index >= d.stored.size()) return null;
        CompoundTag e = d.stored.get(index);
        ResourceLocation rl = ResourceLocation.tryParse(e.getString("type"));
        EntityType<?> type = rl == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(rl).orElse(null);
        if (type == null || !(type.create(level) instanceof VehicleEntity v)) return null;
        CompoundTag nbt = e.getCompound("nbt").copy();
        v.load(nbt);
        v.getPersistentData().remove(STORING);
        // gleiche Kennung nur, wenn keine andere Figur sie trägt
        if (level.getEntity(v.getUUID()) != null) v.setUUID(UUID.randomUUID());
        v.setDeltaMovement(Vec3.ZERO);
        v.moveTo(at.x, at.y, at.z, yaw, 0f);
        v.setYHeadRot(yaw);
        if (!level.addFreshEntity(v)) return null;
        d.stored.remove(index);
        d.out.put(id(type), v.getUUID());
        d.setDirty();
        return v;
    }

    /** Ein verladenes Fahrzeug, das aufgestellt wird, gehört zum Platzhalter seines Typs. */
    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof VehicleEntity v)) return;
        if (!(e.getLevel() instanceof ServerLevel sl)) return;
        Data d = data(sl);
        String id = id(v.getType());
        if (CRATED.equals(d.out.get(id))) {
            d.out.put(id, v.getUUID());
            d.setDirty();
        }
    }

    /** Zerstört oder weggeräumt (nicht nur entladen, nicht eingelagert): der Typ ist wieder frei. */
    @SubscribeEvent
    public static void left(EntityLeaveLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof VehicleEntity v)) return;
        if (!(e.getLevel() instanceof ServerLevel sl)) return;
        Entity.RemovalReason why = v.getRemovalReason();
        if (why == null || !why.shouldDestroy() || v.getPersistentData().getBoolean(STORING)) return;
        Data d = data(sl);
        String id = id(v.getType());
        if (v.getUUID().equals(d.out.get(id))) {
            d.out.remove(id);
            d.setDirty();
        }
    }

    /** Für die Tests: alles vergessen. */
    public static void testClear(ServerLevel level) {
        Data d = data(level);
        d.out.clear();
        d.stored.clear();
        d.setDirty();
    }
}
