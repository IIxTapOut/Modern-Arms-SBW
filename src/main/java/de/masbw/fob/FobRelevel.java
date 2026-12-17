package de.masbw.fob;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Nachplanieren: Bis 0.23.1 vermaß der Planer Chunks, die gerade nicht geladen waren, falsch (als lägen sie am Boden
 * der Welt). Dort blieben Hügel, Bäume und schwebendes Laub über der Basis stehen. Jede Basis wird darum einmal Chunk
 * für Chunk nachgearbeitet, sobald der Chunk geladen ist: Auf dem eingeebneten Gelände kommt alles Gewachsene über der
 * Basishöhe weg (Erde, Stein, Bäume, Laub, Pflanzen), in der Böschung alles über einer Neigung von 45 Grad. Was die
 * Basis selbst gebaut hat, bleibt (auch Sandsäcke, Laubdächer und Kies der Wege). Fassung 2 (0.26.1) räumt auch die
 * Erze weg, die Fassung 1 schwebend stehen ließ.
 */
public final class FobRelevel {
    private FobRelevel() {}

    /** Steigt sie, wird jede Basis noch einmal ganz nachgearbeitet. */
    static final int VERSION = 2;
    /** Chunks je Durchgang (jede Sekunde einer). */
    static final int PER_PASS = 3;
    /** So hoch über der Basis wird höchstens geräumt. */
    static final int HEIGHT = 96;

    private static List<String> builtKey = List.of();
    private static Set<Long> built = Set.of();

    /** Alle Stellen (Plan x, y, z), an denen die gebauten Stufen einen Block setzen. */
    static Set<Long> built(ServerLevel level, FobPlan plan, FobManager.Data d) {
        List<String> key = new java.util.ArrayList<>(d.stages);
        key.add(plan.layout);
        if (key.equals(builtKey)) return built;
        Set<Long> out = new HashSet<>();
        for (String stage : d.stages)
            for (String raw : plan.stages.getOrDefault(stage, List.of())) {
                String name = FobManager.pieceFor(level, raw);
                if (name == null) continue;
                FobPiece piece = FobPiece.get(level.getServer(), name);
                for (int b = 0; b < piece.blocks.length; b += 4)
                    out.add(BlockPos.asLong(piece.blocks[b], piece.blocks[b + 1], piece.blocks[b + 2]));
            }
        builtKey = key;
        built = out;
        return out;
    }

    static void tick(ServerLevel level, FobPlan plan, FobManager.Data d) {
        if (d.relevelVersion >= VERSION || d.origin == null || d.job != null) return;
        // nicht im Testserver: dort stehen vorgetäuschte Basen auf Testgelände, das niemand abtragen soll
        if (level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) return;
        // die Chunks des eingeebneten Geländes samt Böschung
        int[] box = null;
        for (String z : d.levelled) {
            int[] r = plan.zones.get(z);
            if (r == null) continue;
            box = box == null ? r.clone() : new int[]{Math.min(box[0], r[0]), Math.min(box[1], r[1]), Math.max(box[2], r[2]), Math.max(box[3], r[3])};
        }
        if (box == null) {
            done(d);
            return;
        }
        BlockPos a = FobManager.world(level, box[0] - plan.blend, 0, box[1] - plan.blend);
        BlockPos b = FobManager.world(level, box[2] + plan.blend, 0, box[3] + plan.blend);
        int cx0 = Math.min(a.getX(), b.getX()) >> 4, cx1 = Math.max(a.getX(), b.getX()) >> 4;
        int cz0 = Math.min(a.getZ(), b.getZ()) >> 4, cz1 = Math.max(a.getZ(), b.getZ()) >> 4;
        int worked = 0;
        boolean open = false;
        for (int cx = cx0; cx <= cx1 && worked < PER_PASS; cx++)
            for (int cz = cz0; cz <= cz1 && worked < PER_PASS; cz++) {
                long key = ChunkPos.asLong(cx, cz);
                if (d.relevelled.contains(key)) continue;
                if (!level.hasChunk(cx, cz)) {
                    open = true;
                    continue;
                }
                chunk(level, plan, d, cx, cz);
                d.relevelled.add(key);
                worked++;
            }
        if (worked > 0) d.setDirty();
        if (worked == 0 && !open) done(d);
    }

    private static void done(FobManager.Data d) {
        d.relevelVersion = VERSION;
        d.relevelled.clear();
        d.setDirty();
    }

    /** Ein Chunk: gibt zurück, wie viele Blöcke weg sind. Öffentlich für die Tests (über {@link #testChunk}). */
    static int chunk(ServerLevel level, FobPlan plan, FobManager.Data d, int cx, int cz) {
        Set<Long> ours = built(level, plan, d);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int removed = 0;
        for (int x = cx * 16; x < cx * 16 + 16; x++)
            for (int z = cz * 16; z < cz * 16 + 16; z++) {
                int[] p = FobManager.toPlan(level, new BlockPos(x, 0, z));
                double dist = distance(plan, d, p[0], p[1]);
                if (dist > plan.blend) continue;
                // Höchste erlaubte Höhe: auf dem Gelände die Basis, in der Böschung höchstens 45 Grad nach dem ebenen Streifen
                int cap = dist <= FobManager.APRON ? d.baseY : d.baseY + (int) Math.floor(dist - FobManager.APRON);
                int top = Math.min(level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, d.baseY + HEIGHT);
                boolean cut = false;
                for (int y = top; y > cap; y--) {
                    if (ours.contains(BlockPos.asLong(p[0], y - d.baseY - 1, p[1]))) continue;
                    BlockState s = level.getBlockState(m.set(x, y, z));
                    if (s.isAir() || !grown(s)) continue;
                    if (s.is(BlockTags.LOGS)) FobManager.fell(level, m.immutable());
                    level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
                    removed++;
                    cut = true;
                }
                if (!cut) continue;
                // die neue Oberfläche begrünen, wo nackte Erde frei liegt
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                if (y <= d.baseY + HEIGHT && !ours.contains(BlockPos.asLong(p[0], y - d.baseY - 1, p[1]))
                        && level.getBlockState(m.set(x, y, z)).is(Blocks.DIRT))
                    level.setBlock(m, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        return removed;
    }

    /** Gewachsen: Boden, Bäume, Laub (nicht dauerhaftes), Pflanzen, Schnee. Kein Wasser. */
    static boolean grown(BlockState s) {
        if (!s.getFluidState().isEmpty()) return false;
        if (s.is(BlockTags.LEAVES)) return !(s.hasProperty(LeavesBlock.PERSISTENT) && s.getValue(LeavesBlock.PERSISTENT));
        return FobManager.natural(s) || s.is(BlockTags.LOGS) || FobManager.notGround(s) || s.is(Blocks.MOSS_BLOCK)
                || s.is(Blocks.CLAY) || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.MUD)
                // Erze und was sonst im Gestein steckt: blieb in 0.23.2 schwebend stehen
                || s.is(net.minecraftforge.common.Tags.Blocks.ORES) || s.is(Blocks.CALCITE) || s.is(Blocks.DRIPSTONE_BLOCK)
                || s.is(Blocks.POINTED_DRIPSTONE) || s.is(Blocks.AMETHYST_BLOCK) || s.is(Blocks.BUDDING_AMETHYST)
                || s.is(Blocks.SMOOTH_BASALT) || s.is(Blocks.RAW_IRON_BLOCK) || s.is(Blocks.RAW_COPPER_BLOCK)
                || s.is(Blocks.MOSSY_COBBLESTONE) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.PACKED_ICE) || s.is(Blocks.ICE) || s.is(Blocks.POWDER_SNOW);
    }

    private static double distance(FobPlan plan, FobManager.Data d, int px, int pz) {
        double best = Double.MAX_VALUE;
        for (String name : d.levelled) {
            int[] r = plan.zones.get(name);
            if (r == null) continue;
            double dx = Math.max(0, Math.max(r[0] - px, px - (r[2] - 1)));
            double dz = Math.max(0, Math.max(r[1] - pz, pz - (r[3] - 1)));
            best = Math.min(best, Math.hypot(dx, dz));
        }
        return best;
    }

    /** Für die Tests: einen Chunk an der Weltposition nacharbeiten; gibt die entfernten Blöcke zurück. */
    public static int testChunk(ServerLevel level, BlockPos at) {
        FobManager.Data d = FobManager.data(level);
        return chunk(level, FobPlan.get(level.getServer()), d, at.getX() >> 4, at.getZ() >> 4);
    }
}
