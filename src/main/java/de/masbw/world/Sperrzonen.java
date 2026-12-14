package de.masbw.world;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/**
 * Sperrzonen: Gebiete, in denen das Addon nichts baut - keine Basis, keine Außenposten, keine Söldnerlager, Absturzstellen
 * oder Aufklärungspunkte. Gedacht für eine fertige Map (zum Beispiel eine verlassene Stadt), die so bleiben soll, wie sie
 * ist. In einer Sperrzone bekommen Kisten beim ersten Öffnen Stadtbeute ({@link CityLoot}). Festgelegt mit
 * {@code /masbw sperrzone}; gespeichert in der Welt.
 */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = de.masbw.MaSbw.MODID)
public final class Sperrzonen extends SavedData {
    private static final String NAME = "masbw_sperrzonen";

    /** Ein Rechteck in Blockkoordinaten (x1 <= x2, z1 <= z2, beide eingeschlossen). */
    public record Zone(int x1, int z1, int x2, int z2) {
        public static Zone of(int ax, int az, int bx, int bz) {
            return new Zone(Math.min(ax, bx), Math.min(az, bz), Math.max(ax, bx), Math.max(az, bz));
        }

        public boolean contains(int x, int z, int margin) {
            return x >= x1 - margin && x <= x2 + margin && z >= z1 - margin && z <= z2 + margin;
        }

        public boolean overlaps(int ax1, int az1, int ax2, int az2) {
            return ax1 <= x2 && ax2 >= x1 && az1 <= z2 && az2 >= z1;
        }

        @Override
        public String toString() {
            return x1 + " " + z1 + " bis " + x2 + " " + z2;
        }
    }

    public final List<Zone> zones = new ArrayList<>();
    /** Ob beim ersten Start schon nach einer bekannten Map geschaut wurde. */
    public boolean mapChecked;
    /** Ob in Mosslorn die Befehle schon einmal eingeschaltet wurden (danach entscheidet der Spieler). */
    public boolean commandsOn;

    /**
     * Die Stadt der Map Mosslorn (Fassung 4.0 für 1.20): alle Kisten der Stadt liegen darin, mit etwa 60 Blöcken Rand.
     * Ausgemessen an den Beutekisten der Map; draußen erzeugt die Welt ganz normales Land.
     */
    /**
     * Mosslorn, aus den Regionsdateien der Karte vermessen (Chunks mit gebauten Blöcken über Meereshöhe): die Stadtinsel
     * samt Norddistrikt mit 100 Blöcken Rand, dazu die Brücken nach Westen und Osten und der Steg im Süden bis an Land,
     * jeweils mit gut 50 Blöcken Rand.
     */
    public static final List<Zone> MOSSLORN = List.of(
            new Zone(-750, -935, 645, 1060),    // Stadt, Wasserring innen
            new Zone(-1010, 140, -750, 415),    // Brücke nach Westen
            new Zone(645, 48, 1040, 290),       // Brücke nach Osten
            new Zone(-700, 1060, -560, 1170));  // Steg nach Süden
    /** Die erste, zu kleine Fassung (ohne Norddistrikt und Brücken): wird in alten Spielständen ersetzt. */
    private static final Zone MOSSLORN_OLD = new Zone(-700, -620, 680, 930);

    public static Sperrzonen get(ServerLevel level) {
        ServerLevel ow = level.getServer().getLevel(Level.OVERWORLD);
        return (ow == null ? level : ow).getDataStorage().computeIfAbsent(Sperrzonen::load, Sperrzonen::new, NAME);
    }

    static Sperrzonen load(CompoundTag t) {
        Sperrzonen s = new Sperrzonen();
        s.mapChecked = t.getBoolean("mapChecked");
        s.commandsOn = t.getBoolean("commandsOn");
        for (Tag e : t.getList("zones", Tag.TAG_INT_ARRAY)) {
            int[] a = ((net.minecraft.nbt.IntArrayTag) e).getAsIntArray();
            if (a.length == 4) s.zones.add(new Zone(a[0], a[1], a[2], a[3]));
        }
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        ListTag l = new ListTag();
        for (Zone z : zones) l.add(new net.minecraft.nbt.IntArrayTag(new int[]{z.x1, z.z1, z.x2, z.z2}));
        t.put("zones", l);
        t.putBoolean("mapChecked", mapChecked);
        t.putBoolean("commandsOn", commandsOn);
        return t;
    }

    /** Liegt der Punkt (mit so viel Abstand drumherum) in einer Sperrzone? Nur in der Oberwelt. */
    /**
     * Liegt der Punkt (mit Abstand) in einer Sperrzone? Städte von The Lost Cities zählen mit: geprüft werden der Punkt
     * und die vier Ecken im Abstand.
     */
    public static boolean blocked(ServerLevel level, int x, int z, int margin) {
        if (level.dimension() != Level.OVERWORLD) return false;
        for (Zone zone : get(level).zones) if (zone.contains(x, z, margin)) return true;
        if (de.masbw.compat.Cities.lostCity(level, x, z)) return true;
        if (margin > 0)
            for (int[] c : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}})
                if (de.masbw.compat.Cities.lostCity(level, x + c[0] * margin, z + c[1] * margin)) return true;
        return false;
    }

    /** Berührt das Rechteck eine Sperrzone? */
    public static boolean overlaps(ServerLevel level, int ax1, int az1, int ax2, int az2) {
        if (level.dimension() != Level.OVERWORLD) return false;
        for (Zone zone : get(level).zones)
            if (zone.overlaps(Math.min(ax1, ax2), Math.min(az1, az2), Math.max(ax1, ax2), Math.max(az1, az2))) return true;
        // Lost Cities: jeden Chunk der Fläche fragen
        if (de.masbw.compat.Cities.lostCitiesActive(level))
            for (int x = Math.min(ax1, ax2); x <= Math.max(ax1, ax2); x += 16)
                for (int z = Math.min(az1, az2); z <= Math.max(az1, az2); z += 16)
                    if (de.masbw.compat.Cities.lostCity(level, x, z)) return true;
        return false;
    }

    /**
     * Beim ersten Start einer Welt: Ist es die Map Mosslorn (ihr Datenpaket mosslorn_loot liegt im Weltordner), wird
     * die Stadt gleich zur Sperrzone.
     */
    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void started(net.minecraftforge.event.server.ServerStartedEvent e) {
        ServerLevel ow = e.getServer().getLevel(Level.OVERWORLD);
        if (ow == null) return;
        Sperrzonen s = get(ow);
        if (s.zones.remove(MOSSLORN_OLD)) {
            for (Zone z : MOSSLORN) if (!s.zones.contains(z)) s.zones.add(z);
            s.setDirty();
            de.masbw.MaSbw.LOG.info("Sperrzone Mosslorn erweitert: {}", MOSSLORN);
        }
        if (s.mapChecked) return;
        s.mapChecked = true;
        s.setDirty();
        java.nio.file.Path dir = e.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR);
        if (java.nio.file.Files.isDirectory(dir.resolve("mosslorn_loot")) && s.zones.isEmpty()) {
            s.zones.addAll(MOSSLORN);
            de.masbw.MaSbw.LOG.info("Map Mosslorn erkannt: Stadt, Brücken und Wasser drumherum sind Sperrzone {}", MOSSLORN);
        }
    }

    public static boolean any(ServerLevel level) {
        return !get(level).zones.isEmpty();
    }
}
