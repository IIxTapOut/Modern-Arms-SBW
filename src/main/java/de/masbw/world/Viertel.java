package de.masbw.world;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import de.masbw.map.MapMarker;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Stadtviertel säubern: Die Stadt (jede Sperrzone) ist in Viertel von 64 × 64 Blöcken geteilt. Zombies, die du, deine
 * Soldaten oder ein Fahrzeug mit euch darin dort erledigen, zählen für das Viertel. Sind es {@link Config#DISTRICT_KILLS},
 * ist es gesäubert: {@link Config#DISTRICT_DAYS} Tage lang kommen dort keine neuen Zombies nach (Horden und Nachzügler
 * aus den Nachbarvierteln schon), und wer mitten in gesäuberten Vierteln steht, hat höchstens ein Viertel der sonstigen
 * Zombies um sich. Danach sickern sie zurück. Wer einen Tag lang nichts erledigt, fängt im Viertel wieder bei null an.
 * Die Militärkarte zeigt die Viertel rot (unberührt), gelb (angefangen) und grün (gesäubert).
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class Viertel extends SavedData {
    private static final String NAME = "masbw_viertel";
    public static final int SIZE = 64;
    /** So weit um den Spieler zeigt die Karte Viertel (in Vierteln). */
    static final int MAP_CELLS = 24;
    /** Im gesäuberten Viertel: dieser Anteil der Stadt-Zombies um den Spieler. */
    public static final float CLEARED_SHARE = 0.25f;

    static final class Entry {
        int kills;
        long lastKill, clearedUntil;
    }

    private final Map<Long, Entry> entries = new HashMap<>();
    /** Liegt die Mitte dieses Viertels in einer Sperrzone? Einmal je Sitzung nachgesehen. */
    private static final Map<Long, Boolean> CITY = new HashMap<>();
    /** Stand der Sperrzonen, zu dem {@link #CITY} gilt (ändert sich mit /sperrzone). */
    private static int zonesSeen;

    public enum State { OPEN, STARTED, CLEARED }

    public static Viertel get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Viertel::load, Viertel::new, NAME);
    }

    static Viertel load(CompoundTag t) {
        Viertel v = new Viertel();
        for (Tag x : t.getList("Viertel", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            Entry e = new Entry();
            e.kills = c.getInt("Kills");
            e.lastKill = c.getLong("Last");
            e.clearedUntil = c.getLong("Until");
            v.entries.put(c.getLong("Cell"), e);
        }
        return v;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        ListTag list = new ListTag();
        entries.forEach((k, e) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("Cell", k);
            c.putInt("Kills", e.kills);
            c.putLong("Last", e.lastKill);
            c.putLong("Until", e.clearedUntil);
            list.add(c);
        });
        t.put("Viertel", list);
        return t;
    }

    public static int cellX(int x) {
        return Math.floorDiv(x, SIZE);
    }

    public static int cellZ(int z) {
        return Math.floorDiv(z, SIZE);
    }

    static long key(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
    }

    /** Gehört das Viertel zur Stadt (liegt seine Mitte in einer Sperrzone)? */
    public static boolean city(ServerLevel sl, int cx, int cz) {
        int zones = Sperrzonen.get(sl).zones.hashCode();
        if (zones != zonesSeen) {
            CITY.clear();
            zonesSeen = zones;
        }
        return CITY.computeIfAbsent(key(cx, cz), k -> Sperrzonen.blocked(sl, cx * SIZE + SIZE / 2, cz * SIZE + SIZE / 2, 0));
    }

    public static State state(ServerLevel sl, int x, int z) {
        if (sl.dimension() != Level.OVERWORLD) return State.OPEN;
        Entry e = get(sl).entries.get(key(cellX(x), cellZ(z)));
        long now = sl.getGameTime();
        if (e == null) return State.OPEN;
        if (e.clearedUntil > now) return State.CLEARED;
        return e.kills > 0 && now - e.lastKill < 24000 ? State.STARTED : State.OPEN;
    }

    /** Ist die Stelle in einem gesäuberten Viertel? Dort kommen keine neuen Zombies nach. */
    public static boolean cleared(ServerLevel sl, BlockPos p) {
        return Config.DISTRICTS.get() && state(sl, p.getX(), p.getZ()) == State.CLEARED;
    }

    /** Ein erledigter Zombie im Viertel; gibt true zurück, wenn es damit gesäubert ist. */
    public static boolean kill(ServerLevel sl, BlockPos at) {
        int cx = cellX(at.getX()), cz = cellZ(at.getZ());
        if (!city(sl, cx, cz)) return false;
        Viertel v = get(sl);
        long now = sl.getGameTime();
        Entry e = v.entries.computeIfAbsent(key(cx, cz), k -> new Entry());
        v.setDirty();
        if (e.clearedUntil > now) return false;
        if (now - e.lastKill >= 24000) e.kills = 0;
        e.kills++;
        e.lastKill = now;
        if (e.kills < Config.DISTRICT_KILLS.get()) return false;
        e.kills = 0;
        e.clearedUntil = now + Config.DISTRICT_DAYS.get() * 24000L;
        Component msg = Component.translatable("message.masbw.district.cleared", name(sl, cx, cz), Config.DISTRICT_DAYS.get());
        double mx = cx * SIZE + SIZE / 2.0, mz = cz * SIZE + SIZE / 2.0;
        for (ServerPlayer p : sl.players())
            if (Math.hypot(p.getX() - mx, p.getZ() - mz) < 160) p.displayClientMessage(msg, false);
        return true;
    }

    /** Ein Trupp im Einsatz hat das Viertel gesäubert (zählt wie die nötigen Abschüsse). */
    public static void clear(ServerLevel sl, int cx, int cz) {
        Viertel v = get(sl);
        Entry e = v.entries.computeIfAbsent(key(cx, cz), k -> new Entry());
        e.kills = 0;
        e.lastKill = sl.getGameTime();
        e.clearedUntil = sl.getGameTime() + Config.DISTRICT_DAYS.get() * 24000L;
        v.setDirty();
    }

    /**
     * Der Name eines Viertels wie ein Planquadrat, gezählt ab der Nordwestecke der Sperrzonen: Buchstaben für die Spalte
     * (A–Z, dann AA, AB …), Zahl für die Zeile ab 1, also etwa „C7“. Viertel außerhalb der Sperrzonen (Lost-Cities-Städte)
     * zählen ab einem festen Raster der Welt, ebenfalls ohne Minus.
     */
    public static String name(ServerLevel sl, int cx, int cz) {
        List<Sperrzonen.Zone> zones = Sperrzonen.get(sl).zones;
        int col, row;
        int x = cx * SIZE + SIZE / 2, z = cz * SIZE + SIZE / 2;
        if (zones.stream().anyMatch(zn -> zn.contains(x, z, 0))) {
            int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
            for (Sperrzonen.Zone zn : zones) {
                minX = Math.min(minX, zn.x1());
                minZ = Math.min(minZ, zn.z1());
            }
            col = cx - Math.floorDiv(minX, SIZE);
            row = cz - Math.floorDiv(minZ, SIZE) + 1;
        } else {
            col = Math.floorMod(cx, 26 * 27);
            row = Math.floorMod(cz, 99) + 1;
        }
        return letters(col) + row;
    }

    /** 0 → A, 25 → Z, 26 → AA … */
    static String letters(int n) {
        String s = "";
        n++;
        while (n > 0) {
            n--;
            s = (char) ('A' + n % 26) + s;
            n /= 26;
        }
        return s;
    }

    /** Wer hat den Zombie erledigt: du, deine Soldaten oder ein Fahrzeug mit einem von euch drin? */
    static boolean ours(Entity killer) {
        if (killer instanceof Player p) return !p.isSpectator();
        if (killer instanceof SoldierEntity s) return s.getOwnerUUID() != null;
        if (killer != null && !(killer instanceof net.minecraft.world.entity.LivingEntity))
            for (Entity e : killer.getPassengers()) if (e instanceof Player || e instanceof SoldierEntity s && s.getOwnerUUID() != null) return true;
        return false;
    }

    @SubscribeEvent
    public static void died(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof Zombie z) || !(z.level() instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) return;
        if (!Config.DISTRICTS.get() || !ours(e.getSource().getEntity())) return;
        kill(sl, z.blockPosition());
    }

    /** Das Viertel an dieser Stelle zurück auf unberührt (für Tests). */
    public static void forget(ServerLevel sl, BlockPos p) {
        get(sl).entries.remove(key(cellX(p.getX()), cellZ(p.getZ())));
        get(sl).setDirty();
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) {
        CITY.clear();
    }

    /**
     * Die Viertel um den Spieler für die Karte: Lage (Ecke des Viertels), Zustand im Winkel (0 rot, 1 gelb, 2 grün) und
     * im Namen "Name;Abschüsse;nötig;Stunden übrig".
     */
    public static List<MapMarker> markers(ServerPlayer p) {
        List<MapMarker> out = new ArrayList<>();
        ServerLevel sl = p.serverLevel();
        if (!Config.DISTRICTS.get() || sl.dimension() != Level.OVERWORLD) return out;
        Viertel v = get(sl);
        long now = sl.getGameTime();
        int pcx = cellX(p.getBlockX()), pcz = cellZ(p.getBlockZ());
        for (int cx = pcx - MAP_CELLS; cx <= pcx + MAP_CELLS; cx++)
            for (int cz = pcz - MAP_CELLS; cz <= pcz + MAP_CELLS; cz++) {
                if (!city(sl, cx, cz)) continue;
                State st = state(sl, cx * SIZE, cz * SIZE);
                Entry e = v.entries.get(key(cx, cz));
                int kills = st == State.STARTED ? e.kills : 0;
                long hours = st == State.CLEARED ? (e.clearedUntil - now + 999) / 1000 : 0;
                int away = de.masbw.soldier.Einsatz.secondsLeft(sl, p.getUUID(), cx, cz);
                out.add(new MapMarker(MapMarker.Kind.DISTRICT, cx * SIZE, cz * SIZE, away >= 0 && st != State.CLEARED ? 3 : st.ordinal(),
                        name(sl, cx, cz) + ";" + kills + ";" + Config.DISTRICT_KILLS.get() + ";" + hours + ";" + away + ";"
                                + (away >= 0 && de.masbw.soldier.Einsatz.returning(sl, p.getUUID(), cx, cz) ? 1 : 0)));
            }
        return out;
    }
}
