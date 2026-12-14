package de.masbw.world;

import de.masbw.MaSbw;
import de.masbw.fob.FobManager;
import de.masbw.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.jetbrains.annotations.Nullable;

/**
 * Der Anfang einer Welt.
 * <ul>
 *     <li>Jeder Spieler bekommt beim ersten Betreten den Stützpunkt-Planer, solange es noch keine Basis gibt.</li>
 *     <li>Mosslorn: Wer zum ersten Mal hereinkommt und in der Stadt steht, wird nach draußen gebracht, auf freies Land
 *     abseits von Stadt und Lost-Cities-Städten, wo Platz für die Basis ist. Dort liegt dann auch der Weltspawn.
 *     Außerdem werden Befehle (Cheats) in der Welt eingeschaltet, einmalig; die Karte selbst hat sie aus.</li>
 * </ul>
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class Start {
    private Start() {}

    static final String GIVEN = "masbw_planer", STARTED = "masbw_start";
    /** Mitte von Mosslorn, für die Suche nach einem Platz draußen und die Richtungsangabe. */
    static final BlockPos MOSSLORN_CENTRE = new BlockPos(-50, 0, 60);

    /** Läuft nach {@link Sperrzonen#started}, das Mosslorn erkennt. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void started(ServerStartedEvent e) {
        ServerLevel ow = e.getServer().getLevel(Level.OVERWORLD);
        if (ow == null || !mosslorn(ow)) return;
        Sperrzonen s = Sperrzonen.get(ow);
        if (s.commandsOn) return;
        s.commandsOn = true;
        s.setDirty();
        if (allowCommands(e.getServer())) MaSbw.LOG.info("Mosslorn: Befehle (Cheats) in der Welt eingeschaltet");
    }

    public static boolean mosslorn(ServerLevel level) {
        return Sperrzonen.get(level).zones.contains(Sperrzonen.MOSSLORN.get(0));
    }

    /** Schaltet Befehle in der Welt ein (wie „Cheats erlauben“ beim Erstellen). true, wenn es geklappt hat. */
    public static boolean allowCommands(MinecraftServer server) {
        if (!(server.getWorldData() instanceof PrimaryLevelData d) || d.getAllowCommands()) return false;
        LevelSettings o = d.getLevelSettings();
        LevelSettings n = new LevelSettings(o.levelName(), o.gameType(), o.hardcore(), o.difficulty(), true, o.gameRules(),
                o.getDataConfiguration(), o.getLifecycle());
        try {
            for (var f : PrimaryLevelData.class.getDeclaredFields())
                if (f.getType() == LevelSettings.class) {
                    f.setAccessible(true);
                    f.set(d, n);
                    return d.getAllowCommands();
                }
        } catch (ReflectiveOperationException ex) {
            MaSbw.LOG.warn("Befehle ließen sich nicht einschalten", ex);
        }
        return false;
    }

    /** Für Tests: Befehle wieder ausschalten. */
    public static void testDisallowCommands(MinecraftServer server) {
        if (!(server.getWorldData() instanceof PrimaryLevelData d)) return;
        LevelSettings o = d.getLevelSettings();
        LevelSettings n = new LevelSettings(o.levelName(), o.gameType(), o.hardcore(), o.difficulty(), false, o.gameRules(),
                o.getDataConfiguration(), o.getLifecycle());
        try {
            for (var f : PrimaryLevelData.class.getDeclaredFields())
                if (f.getType() == LevelSettings.class) {
                    f.setAccessible(true);
                    f.set(d, n);
                }
        } catch (ReflectiveOperationException ignored) {
        }
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) welcome(p);
    }

    /** Erstes Betreten: aus Mosslorn herausbringen, Planer geben. */
    public static void welcome(ServerPlayer p) {
        CompoundTag keep = kept(p);
        ServerLevel ow = p.server.getLevel(Level.OVERWORLD);
        if (ow == null) return;
        if (!keep.getBoolean(STARTED)) {
            keep.putBoolean(STARTED, true);
            if (p.level() == ow && mosslorn(ow) && Sperrzonen.blocked(ow, p.getBlockX(), p.getBlockZ(), 0)) {
                BlockPos at = outside(ow, MOSSLORN_CENTRE);
                if (at != null) {
                    p.teleportTo(ow, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, p.getYRot(), 0f);
                    ow.setDefaultSpawnPos(at, 0f);
                    p.displayClientMessage(Component.translatable("message.masbw.start.outside",
                            Component.translatable("direction.masbw." + direction(at, MOSSLORN_CENTRE))), false);
                }
            }
        }
        if (!keep.getBoolean(GIVEN) && !FobManager.data(ow).founded) {
            keep.putBoolean(GIVEN, true);
            ItemStack planner = new ItemStack(ModItems.FOB_PLANNER.get());
            if (!p.getInventory().add(planner)) p.drop(planner, false);
            p.displayClientMessage(Component.translatable("message.masbw.start.planner"), false);
        }
    }

    /** Daten am Spieler, die auch den Tod überstehen. */
    static CompoundTag kept(Player p) {
        CompoundTag all = p.getPersistentData();
        if (!all.contains(Player.PERSISTED_NBT_TAG)) all.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return all.getCompound(Player.PERSISTED_NBT_TAG);
    }

    /**
     * Ein Platz draußen: kein Wasser, mindestens 200 Blöcke von jeder Sperrzone und Lost-Cities-Stadt (Platz für die
     * Basis mit ihrem Auslauf). Gesucht wird in Ringen ab 1300 Blöcken um die Mitte. null, wenn nichts passt.
     */
    @Nullable
    public static BlockPos outside(ServerLevel level, BlockPos centre) {
        int generated = 0;
        for (int r = 1300; r <= 3500; r += 150)
            for (int a = 0; a < 360; a += 15) {
                double rad = Math.toRadians(a + r / 150 * 7);
                int x = centre.getX() + (int) (Math.cos(rad) * r), z = centre.getZ() + (int) (Math.sin(rad) * r);
                if (Sperrzonen.blocked(level, x, z, 200)) continue;
                var biome = level.getBiome(new BlockPos(x, 64, z));
                if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH)) continue;
                if (++generated > 24) return null;
                level.getChunk(x >> 4, z >> 4);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos at = new BlockPos(x, y, z);
                if (!level.getFluidState(at.below()).isEmpty() || !level.getFluidState(at).isEmpty()) continue;
                return at;
            }
        return null;
    }

    /** Himmelsrichtung von a nach b (north, northeast, …). */
    static String direction(BlockPos a, BlockPos b) {
        double ang = Math.toDegrees(Math.atan2(b.getX() - a.getX(), -(b.getZ() - a.getZ())));
        String[] names = {"north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"};
        return names[(int) Math.floorMod(Math.round(ang / 45.0), 8)];
    }
}
