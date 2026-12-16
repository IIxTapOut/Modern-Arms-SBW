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
        /** Typ -> wo das Exemplar draußen zuletzt gesehen wurde: {dim, x, y, z}. */
        final Map<String, CompoundTag> last = new LinkedHashMap<>();

        static Data load(CompoundTag t) {
            Data d = new Data();
            CompoundTag o = t.getCompound("out");
            for (String k : o.getAllKeys()) d.out.put(k, o.getUUID(k));
            for (Tag x : t.getList("stored", Tag.TAG_COMPOUND)) d.stored.add((CompoundTag) x);
            CompoundTag la = t.getCompound("last");
            for (String k : la.getAllKeys()) d.last.put(k, la.getCompound(k));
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
            CompoundTag la = new CompoundTag();
            last.forEach(la::put);
            t.put("last", la);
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
        d.last.remove(id(t));
        if (v != null) seen(d, v);
        d.setDirty();
    }

    private static void seen(Data d, VehicleEntity v) {
        CompoundTag c = new CompoundTag();
        c.putString("dim", v.level().dimension().location().toString());
        c.putDouble("x", v.getX());
        c.putDouble("y", v.getY());
        c.putDouble("z", v.getZ());
        d.last.put(id(v.getType()), c);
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
        d.last.remove(id(v.getType()));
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
            d.last.remove(id);
            d.setDirty();
        }
    }

    // ------------------------------------------------------------------ zurückrufen

    /** Strom (MFE), den das Zurückrufen eines Fahrzeugs kostet (nur, wenn die Basis Strom zählt). */
    public static final double RECALL_COST = 40;
    /** Wie lange ein Rückruf auf ein Fahrzeug in einem nicht geladenen Gebiet wartet (Ticks). */
    static final int RECALL_WAIT = 200;

    /** Ein Rückruf, der wartet, bis das Gebiet des Fahrzeugs geladen ist. */
    record Pending(String type, UUID uuid, String fac, net.minecraft.core.BlockPos terminal, UUID player,
                   net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim, net.minecraft.world.level.ChunkPos chunk,
                   long until) {}

    private static final List<Pending> PENDING = new ArrayList<>();

    /** Die Exemplare der Basis draußen: Typ -> {uuid, dim, x, y, z, loaded}. */
    public static Map<String, CompoundTag> outside(ServerLevel level) {
        Data d = data(level);
        Map<String, CompoundTag> out = new LinkedHashMap<>();
        d.out.forEach((type, uuid) -> {
            if (CRATED.equals(uuid)) return;
            CompoundTag c = d.last.getOrDefault(type, new CompoundTag()).copy();
            c.putUUID("uuid", uuid);
            Entity e = find(level.getServer(), uuid);
            c.putBoolean("loaded", e != null);
            if (e instanceof VehicleEntity v) {
                c.putString("dim", v.level().dimension().location().toString());
                c.putDouble("x", v.getX());
                c.putDouble("y", v.getY());
                c.putDouble("z", v.getZ());
                c.putFloat("health", v.getHealth());
                c.putFloat("max", v.getMaxHealth());
                c.putBoolean("busy", v.isVehicle());
            }
            out.put(type, c);
        });
        return out;
    }

    @Nullable
    static Entity find(net.minecraft.server.MinecraftServer server, UUID uuid) {
        for (ServerLevel l : server.getAllLevels()) {
            Entity e = l.getEntity(uuid);
            if (e != null) return e;
        }
        return null;
    }

    /** Was beim Zurückrufen geschah. */
    public enum Recall { SPOT, DEPOT, WAITING, NO_POWER, OCCUPIED, LOST, NOT_OURS }

    /**
     * Ruft das Exemplar dieses Typs zur Anlage f zurück: auf einen freien Platz (der des Terminals zuerst), sonst ins
     * Depot. Steht es in einem nicht geladenen Gebiet, wird das kurz geladen (WAITING, der Spieler bekommt die Meldung
     * später). Wo es zuletzt war, ist es nicht mehr: verloren, der Typ wird frei.
     */
    public static Recall recall(net.minecraft.server.level.ServerPlayer p, FobPlan.Facility f, net.minecraft.core.BlockPos terminal, String type) {
        ServerLevel level = p.serverLevel();
        Data d = data(level);
        UUID uuid = d.out.get(type);
        if (uuid == null || CRATED.equals(uuid)) return Recall.NOT_OURS;
        Entity e = find(level.getServer(), uuid);
        if (e instanceof VehicleEntity v) {
            if (v.getPassengers().stream().anyMatch(x -> x instanceof net.minecraft.world.entity.player.Player)) return Recall.OCCUPIED;
            if (!pay(level)) return Recall.NO_POWER;
            return bring(level, v, f, terminal);
        }
        CompoundTag c = d.last.get(type);
        if (c == null) {
            d.out.remove(type);
            d.setDirty();
            return Recall.LOST;
        }
        var dim = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                new ResourceLocation(c.getString("dim")));
        ServerLevel there = level.getServer().getLevel(dim);
        if (there == null) {
            d.out.remove(type);
            d.setDirty();
            return Recall.LOST;
        }
        if (!pay(level)) return Recall.NO_POWER;
        var chunk = new net.minecraft.world.level.ChunkPos(net.minecraft.core.BlockPos.containing(c.getDouble("x"), 0, c.getDouble("z")));
        there.setChunkForced(chunk.x, chunk.z, true);
        PENDING.add(new Pending(type, uuid, f.id(), terminal, p.getUUID(), dim, chunk, level.getGameTime() + RECALL_WAIT));
        return Recall.WAITING;
    }

    private static boolean pay(ServerLevel level) {
        if (!FobFuel.needed()) return true;
        if (FobFuel.stock(level) < RECALL_COST) return false;
        FobFuel.take(level, RECALL_COST);
        return true;
    }

    /** Holt das Fahrzeug auf einen freien Platz der Anlage, sonst ins Depot. */
    static Recall bring(ServerLevel level, VehicleEntity v, FobPlan.Facility f, net.minecraft.core.BlockPos terminal) {
        v.ejectPassengers();
        if (v.level() != level) {
            // aus einer anderen Dimension: dort einlagern, hier aus dem Depot holen
            store((ServerLevel) v.level(), v);
            int idx = data(level).stored.size() - 1;
            VehicleWorkshop.Spot s = VehicleWorkshop.freeSpot(level, f, v.getType(), VehicleWorkshop.homeSpot(level, f, terminal));
            if (s == null) return Recall.DEPOT;
            VehicleEntity back = restore(level, idx, VehicleWorkshop.placeOn(s, SbwVehicles.size(level, v.getType())), s.yaw());
            return back != null ? Recall.SPOT : Recall.DEPOT;
        }
        VehicleWorkshop.Spot s = VehicleWorkshop.freeSpot(level, f, v.getType(), VehicleWorkshop.homeSpot(level, f, terminal));
        if (s == null) {
            store(level, v);
            return Recall.DEPOT;
        }
        Vec3 at = VehicleWorkshop.placeOn(s, SbwVehicles.size(level, v.getType()));
        v.setDeltaMovement(Vec3.ZERO);
        v.teleportTo(at.x, at.y, at.z);
        v.setYRot(s.yaw());
        v.setYHeadRot(s.yaw());
        v.fallDistance = 0;
        Data d = data(level);
        seen(d, v);
        d.setDirty();
        return Recall.SPOT;
    }

    /** Wo die Exemplare draußen sind (alle 5 s), und die wartenden Rückrufe. */
    @SubscribeEvent
    public static void tick(net.minecraftforge.event.TickEvent.ServerTickEvent e) {
        if (e.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        var server = e.getServer();
        ServerLevel ow = server.overworld();
        if (server.getTickCount() % 100 == 0) {
            Data d = data(ow);
            boolean dirty = false;
            for (var en : d.out.entrySet()) {
                if (CRATED.equals(en.getValue())) continue;
                if (find(server, en.getValue()) instanceof VehicleEntity v) {
                    seen(d, v);
                    dirty = true;
                }
            }
            if (dirty) d.setDirty();
        }
        if (PENDING.isEmpty()) return;
        for (var it = PENDING.iterator(); it.hasNext(); ) {
            Pending pd = it.next();
            ServerLevel there = server.getLevel(pd.dim());
            Entity found = find(server, pd.uuid());
            boolean timeUp = ow.getGameTime() >= pd.until();
            if (!(found instanceof VehicleEntity) && !timeUp) continue;
            it.remove();
            if (there != null) there.setChunkForced(pd.chunk().x, pd.chunk().z, false);
            var player = server.getPlayerList().getPlayer(pd.player());
            FobPlan.Facility f = VehicleWorkshop.facility(ow, pd.fac());
            Recall r;
            if (found instanceof VehicleEntity v && f != null) r = bring(ow, v, f, pd.terminal());
            else {
                Data d = data(ow);
                if (pd.uuid().equals(d.out.get(pd.type()))) {
                    d.out.remove(pd.type());
                    d.last.remove(pd.type());
                    d.setDirty();
                }
                r = Recall.LOST;
            }
            if (player != null) player.displayClientMessage(message(r, pd.type()), false);
        }
    }

    /** Die Meldung zum Ergebnis eines Rückrufs. */
    public static net.minecraft.network.chat.Component message(Recall r, String type) {
        EntityType<?> t = VehicleWorkshop.typeOf(type);
        net.minecraft.network.chat.Component name = t == null ? net.minecraft.network.chat.Component.literal(type) : t.getDescription();
        var c = net.minecraft.network.chat.Component.translatable("message.masbw.depot.recall." + r.name().toLowerCase(java.util.Locale.ROOT),
                name, (int) RECALL_COST);
        return c.withStyle(switch (r) {
            case SPOT, DEPOT -> net.minecraft.ChatFormatting.GREEN;
            case WAITING -> net.minecraft.ChatFormatting.GRAY;
            default -> net.minecraft.ChatFormatting.RED;
        });
    }

    /** Für die Tests: alles vergessen. */
    public static void testClear(ServerLevel level) {
        Data d = data(level);
        d.out.clear();
        d.stored.clear();
        d.setDirty();
    }
}
