package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.compat.Hidden;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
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

    /** Bericht: erzeugt Lost Cities in dieser Welt Städte, und wo? (für die Mosslorn-Probe mit Lost Cities) */
    @GameTest(template = "range", timeoutTicks = 400, batch = "report_lc", required = false)
    public static void lostCitiesReport(GameTestHelper h) {
        density(h.getLevel());
        var sl = h.getLevel();
        StringBuilder b = new StringBuilder("LC-BERICHT aktiv=" + de.masbw.compat.Cities.lostCitiesActive(sl)
                + " Sperrzonen=" + de.masbw.world.Sperrzonen.get(sl).zones);
        for (int[] c : new int[][]{{0, 0}, {212, 199}, {3000, 3000}, {-3000, 0}, {2000, -2500}}) {
            int city = 0, n = 0;
            for (int dx = -160; dx <= 160; dx += 16)
                for (int dz = -160; dz <= 160; dz += 16) {
                    n++;
                    if (de.masbw.compat.Cities.lostCity(sl, c[0] + dx, c[1] + dz)) city++;
                }
            b.append(String.format(" | um %d,%d: %d von %d Chunks Stadt, gesperrt %s", c[0], c[1], city, n,
                    de.masbw.world.Sperrzonen.blocked(sl, c[0], c[1], 0)));
        }
        // einen Stadt-Chunk weit draußen wirklich erzeugen und schauen, ob dort Gebäude stehen
        outer:
        for (int x = 3000; x < 4000; x += 16)
            for (int z = 3000; z < 3200; z += 16)
                if (de.masbw.compat.Cities.lostCity(sl, x, z)) {
                    var ch = sl.getChunk(x >> 4, z >> 4);
                    int built = 0;
                    for (int y = sl.getSeaLevel(); y < sl.getSeaLevel() + 60; y++)
                        for (int i = 0; i < 16; i++) {
                            var st = ch.getBlockState(new net.minecraft.core.BlockPos(x + i, y, z + i));
                            String id = BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
                            if (id.contains("brick") || id.contains("glass") || id.contains("concrete") || id.contains("planks") || id.contains("stone_brick")) built++;
                        }
                    b.append(String.format(" | Stadt-Chunk %d,%d erzeugt: %d Gebäudeblöcke auf der Diagonale", x, z, built));
                    break outer;
                }
        de.masbw.MaSbw.LOG.info(b.toString());
        h.succeed();
    }

    /** Wie viel Stadt: Anteil der Stadt-Chunks auf 6 x 6 km und wie viele getrennte Städte (zusammenhängende Flächen). */
    static void density(net.minecraft.server.level.ServerLevel sl) {
        int n = 375, city = 0; // 375 x 375 Chunks = 6 x 6 km
        boolean[][] c = new boolean[n][n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                if (c[i][j] = de.masbw.compat.Cities.lostCity(sl, 8000 + i * 16, 8000 + j * 16)) city++;
        int blobs = 0, big = 0;
        boolean[][] seen = new boolean[n][n];
        java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++) {
                if (!c[i][j] || seen[i][j]) continue;
                blobs++;
                int size = 0;
                q.add(new int[]{i, j});
                seen[i][j] = true;
                while (!q.isEmpty()) {
                    int[] p = q.poll();
                    size++;
                    for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        int a = p[0] + d[0], b = p[1] + d[1];
                        if (a >= 0 && b >= 0 && a < n && b < n && c[a][b] && !seen[a][b]) {
                            seen[a][b] = true;
                            q.add(new int[]{a, b});
                        }
                    }
                }
                if (size >= 20) big++;
            }
        de.masbw.MaSbw.LOG.info(String.format("LC-DICHTE auf 6x6 km: %.1f %% Stadt, %d Städte (davon %d mit mindestens 20 Chunks)",
                100.0 * city / (n * n), blobs, big));
    }

    /**
     * Die Daten des Lagetischs einer gegründeten Basis (einige Gebäude stehen) nach run-gametest/menu.dat: daraus macht
     * der Entwicklungs-Client mit -Pbilder Bildschirmfotos der Menüs (Bauen, Lage, Aufträge, Kaserne).
     */
    @GameTest(template = "range", timeoutTicks = 40, batch = "report_menu", required = false)
    public static void menuSnapshot(GameTestHelper h) {
        var sl = h.getLevel();
        BlockPos origin = h.absolutePos(new BlockPos(0, 1, 0));
        Object[] old = de.masbw.fob.FobManager.pretendBase(sl, origin, origin.getY() - 1);
        var stages = de.masbw.fob.FobManager.testStages(sl);
        java.util.List<String> added = new java.util.ArrayList<>();
        for (String s : new String[]{"found", "motor_pool_1", "motor_pool_2", "barracks_1", "depot_1", "defense_mg_1", "power_1", "airfield_1"})
            if (!stages.contains(s)) {
                stages.add(s);
                added.add(s);
            }
        var p = net.minecraftforge.common.util.FakePlayerFactory.get(sl, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Kommandeur"));
        p.moveTo(origin.getX() + 95, origin.getY(), origin.getZ() + 45);
        // Personalakte: ein paar Soldaten verschiedener Ränge und Aufträge, einer im Lazarett
        java.util.List<de.masbw.entity.SoldierEntity> crew = new java.util.ArrayList<>();
        de.masbw.entity.SoldierRole[] roles = de.masbw.entity.SoldierRole.values();
        int[] xps = {160, 80, 34, 12, 3, 0, 45};
        for (int i = 0; i < roles.length; i++) {
            var s = de.masbw.entity.SoldierEntity.recruit(p, roles[i], net.minecraft.world.phys.Vec3.atBottomCenterOf(origin.offset(90 + i, 1, 40)));
            s.setXp(xps[i]);
            for (int k = 0; k < xps[i] * 2 / 3; k++) s.addKill();
            if (i == 1) s.setInTrupp(true);
            if (i == 2) s.orderHold(s.position());
            if (i == 4) s.setHealth(s.getMaxHealth() * 0.4f);
            s.report();
            crew.add(s);
        }
        de.masbw.soldier.Lazarett.admit(crew.get(6));
        try {
            var t = de.masbw.fob.FobManager.menuTag(p);
            crew.forEach(net.minecraft.world.entity.Entity::discard);
            de.masbw.soldier.Lazarett.get(sl).patients.removeIf(pt -> pt.owner.equals(p.getUUID()));
            // die Terminals: Fahrzeughalle, ein Hangar, der Tower (zeigt alles)
            var motor = de.masbw.fob.VehicleWorkshop.facility(sl, "motor");
            var air = de.masbw.fob.VehicleWorkshop.facility(sl, "air");
            for (var sp : de.masbw.fob.VehicleWorkshop.spots(sl, motor)) {
                var tag = de.masbw.fob.VehicleWorkshop.menuTag(p, BlockPos.containing(sp.box().getCenter()));
                if (tag != null) t.put("ws_motor", tag);
                break;
            }
            for (var sp : de.masbw.fob.VehicleWorkshop.spots(sl, air))
                if (sp.kind() == 3) {
                    var tag = de.masbw.fob.VehicleWorkshop.menuTag(p, BlockPos.containing(sp.box().getCenter()));
                    if (tag != null) t.put("ws_hangar", tag);
                    break;
                }
            // ein Außenposten 500 Blöcke östlich: das Menü seines Funkgeräts
            BlockPos hq = de.masbw.fob.Outposts.baseCentre(sl);
            if (hq != null) {
                var o = de.masbw.fob.Outposts.found(sl, new BlockPos(hq.getX() + 500 - de.masbw.fob.Outposts.OW / 2, 0,
                        hq.getZ() - de.masbw.fob.Outposts.OD / 2), net.minecraft.world.level.block.Rotation.NONE, origin.getY() - 1, new int[0], null);
                o.state = de.masbw.fob.Outposts.State.WORKING;
                t.put("radio", de.masbw.fob.OutpostPayloads.data(p, o));
            }
            java.io.File f = new java.io.File(sl.getServer().getServerDirectory(), "menu.dat");
            net.minecraft.nbt.NbtIo.writeCompressed(t, f);
            de.masbw.MaSbw.LOG.info("Lagetisch-Daten geschrieben: {} ({} Gebäude, {} Aufträge, Halle {}, Hangar {} Fahrzeuge)", f.getAbsolutePath(),
                    t.getList("b", 10).size(), t.getCompound("missions").getList("offers", 10).size(),
                    t.getCompound("ws_motor").getList("build", 10).size(), t.getCompound("ws_hangar").getList("build", 10).size());
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        } finally {
            stages.removeAll(added);
            de.masbw.fob.Outposts.clear(sl);
            de.masbw.fob.FobManager.restoreBase(sl, old);
        }
        h.succeed();
    }
}
