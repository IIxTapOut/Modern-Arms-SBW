package de.masbw.map;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent;

import javax.annotation.Nullable;
import java.util.Map;

/**
 * Enemy sites on the military map: a mercenary camp, a checkpoint or a bunker goes onto it once a player has come
 * within {@link #REACH} blocks of it (or flown the drone that close). Seen again close up, it is marked as cleared
 * while no mercenary is left in it, and as held again when there are some.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class MapDiscovery {
    private MapDiscovery() {}

    /** How near one has to come to find a site; how near to see whether anybody holds it. */
    public static final double REACH = 88, CLOSE = 40;
    private static final int INTERVAL = 40;

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (e.getServer().getTickCount() % INTERVAL != 7 || !Config.MAP_DISCOVERY.get()) return;
        ServerLevel level = e.getServer().overworld();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            look(level, p.position(), REACH);
        }
    }

    /** Whether a player (or a player's drone) is within r blocks of a point (the bases ask). */
    public static boolean seen(ServerLevel level, Vec3 at, double r) {
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            if (p.position().distanceToSqr(at.x, p.getY(), at.z) <= r * r) return true;
        }
        return false;
    }

    /** The kind of map marker for one of our structures, or null for any other. */
    @Nullable
    public static MapMarker.Kind kindOf(ResourceLocation id) {
        if (id == null || !id.getNamespace().equals(MaSbw.MODID)) return null;
        String p = id.getPath();
        if (p.startsWith("mercenary_camp")) return MapMarker.Kind.CAMP;
        if (p.startsWith("checkpoint")) return MapMarker.Kind.CHECKPOINT;
        if (p.startsWith("bunker")) return MapMarker.Kind.BUNKER;
        if (p.startsWith("ruin_")) return MapMarker.Kind.RUIN;
        return null;
    }

    /** Looks round a point: every one of our sites whose middle is within reach goes onto the map. */
    public static void look(ServerLevel level, Vec3 eye, double reach) {
        if (level.dimension() != Level.OVERWORLD) return;
        var reg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        int r = (int) Math.ceil((reach + 48) / 16);
        ChunkPos c = new ChunkPos(BlockPos.containing(eye));
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                LevelChunk ch = level.getChunkSource().getChunkNow(c.x + dx, c.z + dz);
                if (ch == null) continue;
                for (Map.Entry<Structure, StructureStart> en : ch.getAllStarts().entrySet()) {
                    StructureStart start = en.getValue();
                    if (start == null || !start.isValid()) continue;
                    MapMarker.Kind kind = kindOf(reg.getKey(en.getKey()));
                    if (kind == null) continue;
                    found(level, start.getBoundingBox(), kind, eye, reach);
                }
            }
        }
    }

    /**
     * A site seen from eye: on the map if within reach; close up, held or cleared by whether mercenaries are in it.
     * Public for the tests.
     */
    public static void found(ServerLevel level, BoundingBox box, MapMarker.Kind kind, Vec3 eye, double reach) {
        BlockPos mid = new BlockPos(box.getCenter().getX(), box.minY(), box.getCenter().getZ());
        double d = Math.hypot(mid.getX() + 0.5 - eye.x, mid.getZ() + 0.5 - eye.z);
        if (d > reach) return;
        MapMarker.Kind known = MapIntel.kindAt(level, mid);
        MapMarker.Kind now = known == null ? kind : known;
        if (d <= CLOSE && level.isLoaded(mid)) {
            AABB area = AABB.of(box).inflate(10, 6, 10);
            boolean held = !level.getEntitiesOfClass(MercenaryEntity.class, area, m -> m.isAlive()).isEmpty();
            now = now.clearedTo(!held);
        }
        if (known == now) return;
        MapIntel.note(level, mid, now);
        if (known == null || known.cleared() != now.cleared()) {
            Component msg = Component.translatable(now.cleared() ? "message.masbw.map.cleared" : known == null
                    ? "message.masbw.map.found" : "message.masbw.map.held",
                    Component.translatable("map.masbw." + now.name().toLowerCase(java.util.Locale.ROOT)));
            for (ServerPlayer p : level.players())
                if (p.position().distanceTo(Vec3.atCenterOf(mid)) < reach + 64 && MapPayloads.carriesMap(p))
                    p.displayClientMessage(msg, true);
        }
    }
}
