package de.masbw.map;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.net.ByteBufCodecs;
import de.masbw.net.CustomPacketPayload;
import de.masbw.net.StreamCodec;
import de.masbw.world.Sperrzonen;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import javax.annotation.Nullable;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * Die Stadtkarte: Die Stadt (jede Sperrzone) wird einmal aus der gespeicherten Welt vermessen, Block für Block, in
 * denselben Farben wie selbst gesehenes Land (Dächer, Straßen, Wasser, Höhenlinien alle 8 Blöcke). So liegt unter den
 * Stadtvierteln der Militärkarte die echte Stadt, auch wo noch niemand war. Gelesen werden nur Chunks, die schon auf der
 * Platte liegen (bei Mosslorn die ganze Stadt); erzeugt wird nichts, Lebewesen werden nicht geladen.
 * <p>
 * Die Vermessung läuft auf dem Server-Thread in kleinen Häppchen ({@link #BUDGET_NS} je Tick), etwa vier Minuten für
 * Mosslorn, und wird als PNG je 512er-Region in {@code data/masbw_stadtkarte} der Welt gespeichert. Jeder Spieler bekommt
 * die Karte einmal (in Kacheln von 64 × 64 Blöcken); der Client behält sie wie selbst gesehenes Land.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class CityMap extends SavedData {
    private static final String NAME = "masbw_stadtkarte";
    public static final int REGION = 512, TILE = 64;
    /** So viel Zeit je Tick für die Vermessung. */
    static final long BUDGET_NS = 8_000_000L;
    /** Alle so viele Ticks gehen neu vermessene Kacheln an die Spieler und die Regionen auf die Platte. */
    static final int FLUSH = 40;

    // gespeicherter Stand
    private int cursor;
    private boolean done;
    private int zonesHash;
    private final Set<UUID> sent = new HashSet<>();

    // im Speicher (pro Sitzung)
    private static final Map<Long, int[]> REGIONS = new HashMap<>();
    private static final Set<Long> DIRTY_TILES = new LinkedHashSet<>(), DIRTY_REGIONS = new HashSet<>();
    @Nullable private static List<ChunkPos> plan;

    public static CityMap get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(CityMap::load, CityMap::new, NAME);
    }

    static CityMap load(CompoundTag t) {
        CityMap m = new CityMap();
        m.cursor = t.getInt("Cursor");
        m.done = t.getBoolean("Done");
        m.zonesHash = t.getInt("Zones");
        for (Tag x : t.getList("Sent", Tag.TAG_INT_ARRAY)) m.sent.add(NbtUtils.loadUUID(x));
        return m;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putInt("Cursor", cursor);
        t.putBoolean("Done", done);
        t.putInt("Zones", zonesHash);
        ListTag l = new ListTag();
        for (UUID u : sent) l.add(NbtUtils.createUUID(u));
        t.put("Sent", l);
        return t;
    }

    private static long key(int a, int b) {
        return ((long) a << 32) ^ (b & 0xffffffffL);
    }

    /** Alle Chunks der Sperrzonen, zeilenweise von Norden nach Süden. */
    public static List<ChunkPos> plan(List<Sperrzonen.Zone> zones) {
        Set<Long> seen = new HashSet<>();
        List<ChunkPos> out = new ArrayList<>();
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE, minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        for (Sperrzonen.Zone z : zones) {
            minX = Math.min(minX, z.x1() >> 4);
            maxX = Math.max(maxX, z.x2() >> 4);
            minZ = Math.min(minZ, z.z1() >> 4);
            maxZ = Math.max(maxZ, z.z2() >> 4);
        }
        for (int cz = minZ; cz <= maxZ; cz++)
            for (int cx = minX; cx <= maxX; cx++)
                for (Sperrzonen.Zone z : zones)
                    if (z.overlaps(cx << 4, cz << 4, (cx << 4) + 15, (cz << 4) + 15) && seen.add(key(cx, cz))) {
                        out.add(new ChunkPos(cx, cz));
                        break;
                    }
        return out;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !Config.CITY_MAP.get()) return;
        ServerLevel sl = e.getServer().overworld();
        CityMap m = get(sl);
        List<Sperrzonen.Zone> zones = Sperrzonen.get(sl).zones;
        if (zones.isEmpty()) return;
        if (zones.hashCode() != m.zonesHash) {
            // neue oder geänderte Sperrzonen: von vorn (was schon vermessen ist, bleibt in den Bildern)
            m.zonesHash = zones.hashCode();
            m.cursor = 0;
            m.done = false;
            m.sent.clear();
            plan = null;
            m.setDirty();
        }
        if (!m.done) {
            if (plan == null) plan = plan(zones);
            long end = System.nanoTime() + BUDGET_NS;
            while (m.cursor < plan.size() && System.nanoTime() < end) survey(sl, plan.get(m.cursor++));
            m.setDirty();
            if (m.cursor >= plan.size()) {
                m.done = true;
                flush(sl, m);
                MaSbw.LOG.info("Stadtkarte fertig: {} Chunks", plan.size());
                for (ServerPlayer sp : sl.getServer().getPlayerList().getPlayers()) sendAll(sp, m);
                return;
            }
        }
        if (sl.getServer().getTickCount() % FLUSH == 0) flush(sl, m);
    }

    /** Ein Chunk von der Platte (ohne ihn zu erzeugen) in die Regionsbilder. Gibt false zurück, wenn es ihn noch nicht gibt. */
    public static boolean survey(ServerLevel sl, ChunkPos cp) {
        ChunkAccess c = sl.getChunkSource().getChunk(cp.x, cp.z, ChunkStatus.EMPTY, true);
        if (c == null || !c.getStatus().isOrAfter(ChunkStatus.FULL)) return false;
        int rx = Math.floorDiv(cp.getMinBlockX(), REGION), rz = Math.floorDiv(cp.getMinBlockZ(), REGION);
        int[] img = region(sl, rx, rz);
        int minY = sl.getMinBuildHeight();
        int[] h = new int[18 * 18];
        // Höhen des Chunks, dazu die Reihe im Norden und die Spalte im Westen (für Schattierung und Höhenlinien)
        ChunkAccess north = neighbour(sl, cp.x, cp.z - 1), west = neighbour(sl, cp.x - 1, cp.z);
        for (int z = -1; z < 16; z++)
            for (int x = -1; x < 16; x++) {
                ChunkAccess src = z < 0 ? (x < 0 ? null : north) : x < 0 ? west : c;
                int lx = x & 15, lz = z & 15;
                h[(z + 1) * 18 + x + 1] = src == null ? Integer.MIN_VALUE : top(src, lx, lz, minY);
            }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int ox = cp.getMinBlockX() - rx * REGION, oz = cp.getMinBlockZ() - rz * REGION;
        for (int z = 0; z < 16; z++)
            for (int x = 0; x < 16; x++) {
                int hh = h[(z + 1) * 18 + x + 1];
                if (hh < minY) continue;
                int col = colour(c, minY, pos, cp.getMinBlockX() + x, cp.getMinBlockZ() + z, hh, h[z * 18 + x + 1], h[(z + 1) * 18 + x]);
                img[(oz + z) * REGION + ox + x] = col;
            }
        DIRTY_TILES.add(key(Math.floorDiv(cp.getMinBlockX(), TILE), Math.floorDiv(cp.getMinBlockZ(), TILE)));
        DIRTY_REGIONS.add(key(rx, rz));
        return true;
    }

    @Nullable
    private static ChunkAccess neighbour(ServerLevel sl, int cx, int cz) {
        ChunkAccess c = sl.getChunkSource().getChunk(cx, cz, ChunkStatus.EMPTY, true);
        return c != null && c.getStatus().isOrAfter(ChunkStatus.FULL) ? c : null;
    }

    /** Der oberste Block (wie die Höhenkarte), zur Not von oben gesucht. */
    private static int top(ChunkAccess c, int lx, int lz, int minY) {
        int y = c.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz);
        if (y > minY) return y;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int yy = c.getMaxBuildHeight() - 1; yy > minY; yy--)
            if (!c.getBlockState(p.set(c.getPos().getMinBlockX() + lx, yy, c.getPos().getMinBlockZ() + lz)).isAir()) return yy;
        return Integer.MIN_VALUE;
    }

    /** Wie der Client selbst gesehenes Land färbt (MapTiles), hier aus dem Chunk auf der Platte. ABGR. */
    static int colour(ChunkAccess chunk, int minY, BlockPos.MutableBlockPos pos, int wx, int wz, int h, int north, int west) {
        int y = h;
        BlockState st = chunk.getBlockState(pos.set(wx, y, wz));
        MapColor mc = st.getMapColor(chunk, pos);
        for (int i = 0; mc == MapColor.NONE && i < 6 && y > minY; i++) {
            st = chunk.getBlockState(pos.set(wx, --y, wz));
            mc = st.getMapColor(chunk, pos);
        }
        if (!st.getFluidState().isEmpty()) {
            int depth = 0;
            while (depth < 12 && y - depth > minY && !chunk.getBlockState(pos.set(wx, y - depth - 1, wz)).getFluidState().isEmpty()) depth++;
            MapColor.Brightness b = depth > 7 ? MapColor.Brightness.LOW : depth > 2 ? MapColor.Brightness.NORMAL : MapColor.Brightness.HIGH;
            return tint(mc.calculateRGBColor(b), 0.18f);
        }
        MapColor.Brightness b = MapColor.Brightness.NORMAL;
        if (north != Integer.MIN_VALUE) b = h > north ? MapColor.Brightness.HIGH : h < north ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
        int c = tint(mc.calculateRGBColor(b), 0.28f);
        boolean contour = (north != Integer.MIN_VALUE && Math.floorDiv(north, 8) != Math.floorDiv(h, 8))
                || (west != Integer.MIN_VALUE && Math.floorDiv(west, 8) != Math.floorDiv(h, 8));
        return contour ? darken(c, Math.floorMod(Math.floorDiv(h, 8), 4) == 0 ? 0.55f : 0.72f) : c;
    }

    static int tint(int abgr, float k) {
        int r = abgr & 0xff, g = abgr >> 8 & 0xff, b = abgr >> 16 & 0xff;
        r = (int) (r + (214 - r) * k);
        g = (int) (g + (204 - g) * k);
        b = (int) (b + (166 - b) * k);
        return 0xff000000 | b << 16 | g << 8 | r;
    }

    static int darken(int abgr, float k) {
        int r = (int) ((abgr & 0xff) * k), g = (int) ((abgr >> 8 & 0xff) * k), b = (int) ((abgr >> 16 & 0xff) * k);
        return 0xff000000 | b << 16 | g << 8 | r;
    }

    // ------------------------------------------------------------------ Bilder

    private static Path dir(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(NAME);
    }

    /** Ein Regionsbild (ABGR, 0 = unbekannt), von der Platte oder neu. */
    static int[] region(ServerLevel sl, int rx, int rz) {
        return REGIONS.computeIfAbsent(key(rx, rz), k -> {
            int[] img = new int[REGION * REGION];
            Path f = dir(sl.getServer()).resolve("r." + rx + "." + rz + ".png");
            if (Files.isRegularFile(f)) {
                try {
                    BufferedImage b = ImageIO.read(f.toFile());
                    if (b != null && b.getWidth() == REGION && b.getHeight() == REGION)
                        for (int y = 0; y < REGION; y++)
                            for (int x = 0; x < REGION; x++) img[y * REGION + x] = swap(b.getRGB(x, y));
                } catch (IOException e) {
                    MaSbw.LOG.warn("Stadtkarte: {} nicht lesbar: {}", f, e.toString());
                }
            }
            return img;
        });
    }

    /** ARGB ↔ ABGR (Rot und Blau tauschen). */
    static int swap(int c) {
        return (c & 0xff00ff00) | (c >> 16 & 0xff) | (c & 0xff) << 16;
    }

    /** Neue Kacheln an alle, geänderte Regionen auf die Platte. */
    static void flush(ServerLevel sl, CityMap m) {
        if (!DIRTY_TILES.isEmpty()) {
            List<ServerPlayer> to = sl.getServer().getPlayerList().getPlayers();
            for (long k : DIRTY_TILES) {
                TilePayload p = tile(sl, (int) (k >> 32), (int) k);
                if (p != null) for (ServerPlayer sp : to) if (sp.level() == sl) de.masbw.net.Net.sendToPlayer(sp, p);
            }
            DIRTY_TILES.clear();
        }
        for (long k : DIRTY_REGIONS) {
            int rx = (int) (k >> 32), rz = (int) k;
            int[] img = REGIONS.get(k);
            if (img == null) continue;
            try {
                Files.createDirectories(dir(sl.getServer()));
                BufferedImage b = new BufferedImage(REGION, REGION, BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < REGION; y++)
                    for (int x = 0; x < REGION; x++) b.setRGB(x, y, swap(img[y * REGION + x]));
                ImageIO.write(b, "png", dir(sl.getServer()).resolve("r." + rx + "." + rz + ".png").toFile());
            } catch (IOException e) {
                MaSbw.LOG.warn("Stadtkarte: Region {} {} nicht gespeichert: {}", rx, rz, e.toString());
            }
        }
        DIRTY_REGIONS.clear();
    }

    /** Eine Kachel (64 × 64 Blöcke) zum Senden; null, wenn darin nichts vermessen ist. */
    @Nullable
    static TilePayload tile(ServerLevel sl, int tx, int tz) {
        int bx = tx * TILE, bz = tz * TILE, rx = Math.floorDiv(bx, REGION), rz = Math.floorDiv(bz, REGION);
        int[] img = region(sl, rx, rz);
        int ox = bx - rx * REGION, oz = bz - rz * REGION;
        byte[] raw = new byte[TILE * TILE * 4];
        boolean any = false;
        for (int z = 0; z < TILE; z++)
            for (int x = 0; x < TILE; x++) {
                int c = img[(oz + z) * REGION + ox + x];
                if (c != 0) any = true;
                int i = (z * TILE + x) * 4;
                raw[i] = (byte) (c >> 24);
                raw[i + 1] = (byte) (c >> 16);
                raw[i + 2] = (byte) (c >> 8);
                raw[i + 3] = (byte) c;
            }
        if (!any) return null;
        Deflater d = new Deflater(Deflater.BEST_SPEED);
        d.setInput(raw);
        d.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream(8192);
        byte[] buf = new byte[8192];
        while (!d.finished()) out.write(buf, 0, d.deflate(buf));
        d.end();
        return new TilePayload(tx, tz, out.toByteArray());
    }

    /** Alles Vermessene an einen Spieler (einmal je Welt, wenn die Vermessung fertig ist). */
    static void sendAll(ServerPlayer sp, CityMap m) {
        if (!m.done || m.sent.contains(sp.getUUID()) || sp.level().dimension() != Level.OVERWORLD) return;
        ServerLevel sl = sp.serverLevel();
        if (plan == null) plan = plan(Sperrzonen.get(sl).zones);
        Set<Long> tiles = new LinkedHashSet<>();
        for (ChunkPos cp : plan) tiles.add(key(Math.floorDiv(cp.getMinBlockX(), TILE), Math.floorDiv(cp.getMinBlockZ(), TILE)));
        int n = 0;
        for (long k : tiles) {
            TilePayload p = tile(sl, (int) (k >> 32), (int) k);
            if (p != null) {
                de.masbw.net.Net.sendToPlayer(sp, p);
                n++;
            }
        }
        m.sent.add(sp.getUUID());
        m.setDirty();
        MaSbw.LOG.info("Stadtkarte an {}: {} Kacheln", sp.getGameProfile().getName(), n);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp && Config.CITY_MAP.get()) sendAll(sp, get(sp.serverLevel()));
    }

    @SubscribeEvent
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp && Config.CITY_MAP.get()) sendAll(sp, get(sp.serverLevel()));
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) {
        REGIONS.clear();
        DIRTY_TILES.clear();
        DIRTY_REGIONS.clear();
        plan = null;
    }

    /** Für Fotos und Tests: die ganze Stadt sofort vermessen und an alle schicken. Gibt die Zahl der Chunks zurück. */
    public static int surveyAllNow(ServerLevel sl) {
        CityMap m = get(sl);
        List<ChunkPos> all = plan(Sperrzonen.get(sl).zones);
        int n = 0;
        for (ChunkPos cp : all) if (survey(sl, cp)) n++;
        m.zonesHash = Sperrzonen.get(sl).zones.hashCode();
        m.cursor = all.size();
        m.done = true;
        m.sent.clear();
        m.setDirty();
        plan = all;
        DIRTY_TILES.clear();
        flush(sl, m);
        for (ServerPlayer sp : sl.getServer().getPlayerList().getPlayers()) sendAll(sp, m);
        return n;
    }

    /** Für Tests: der Stand der Vermessung (fertig?) und die Farbe an einem Block (ABGR, 0 = unbekannt). */
    public static boolean done(ServerLevel sl) {
        return get(sl).done;
    }

    public static int at(ServerLevel sl, int wx, int wz) {
        return region(sl, Math.floorDiv(wx, REGION), Math.floorDiv(wz, REGION))[Math.floorMod(wz, REGION) * REGION + Math.floorMod(wx, REGION)];
    }

    /** Für den Client: eine Kachel entpacken (64 × 64 ABGR) oder null. */
    @Nullable
    public static int[] unpack(byte[] packed) {
        Inflater in = new Inflater();
        in.setInput(packed);
        byte[] raw = new byte[TILE * TILE * 4];
        try {
            int n = 0;
            while (n < raw.length && !in.finished()) {
                int r = in.inflate(raw, n, raw.length - n);
                if (r == 0 && (in.needsInput() || in.needsDictionary())) break;
                n += r;
            }
            if (n != raw.length) return null;
        } catch (DataFormatException e) {
            return null;
        } finally {
            in.end();
        }
        int[] out = new int[TILE * TILE];
        for (int i = 0; i < out.length; i++)
            out[i] = (raw[i * 4] & 0xff) << 24 | (raw[i * 4 + 1] & 0xff) << 16 | (raw[i * 4 + 2] & 0xff) << 8 | raw[i * 4 + 3] & 0xff;
        return out;
    }

    /** Server an Client: eine Kachel der Stadtkarte (64 × 64 Blöcke, ABGR, gepackt). */
    public record TilePayload(int tx, int tz, byte[] data) implements CustomPacketPayload {
        public static final Type<TilePayload> TYPE = new Type<>(MaSbw.id("city_tile"));
        public static final StreamCodec<ByteBuf, TilePayload> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, TilePayload::tx, ByteBufCodecs.VAR_INT, TilePayload::tz,
                ByteBufCodecs.byteArray(1 << 16), TilePayload::data, TilePayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
