package de.masbw.world;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.combat.TaczGuns;
import de.masbw.fob.SbwSupplies;
import de.masbw.fob.SupplyCrateBlockEntity;
import de.masbw.map.MapMarker;
import de.masbw.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Versorgungsabwürfe: Im Schnitt alle 40 Minuten (einstellbar) wirft ein Flugzeug 150 bis 450 Blöcke von einem Spieler
 * eine Kiste am Fallschirm ab. Funkspruch mit Himmelsrichtung, auf der Militärkarte ein gelber Ring, mit Xaeros Minimap
 * ein Wegpunkt. Die Kiste sinkt eine halbe Minute, dann steht sie mit rotem Rauch am Boden: Munition für die Waffe in
 * der Hand, Verbandskästen, Granaten, Smaragde, ein Aufsatz und etwas Seltenes. Das lockt Zombies: die in der Nähe
 * laufen hin, und ein paar kommen dazu. Nach 20 Minuten oder sobald sie geöffnet ist, ist der Abwurf vom Radar.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class SupplyDrops {
    private SupplyDrops() {}

    public static final int MIN = 150, MAX = 450, HEIGHT = 80, ZOMBIES = 5;
    /** So lange (Ticks) steht der Abwurf auf der Karte und raucht. */
    public static final int LASTS = 24000;

    public static final class Data extends SavedData {
        long next;
        /** Laufende Abwürfe: {x, y, z, bis, gelandet}. */
        final List<long[]> drops = new ArrayList<>();

        static Data load(CompoundTag t) {
            Data d = new Data();
            d.next = t.getLong("next");
            for (Tag x : t.getList("drops", Tag.TAG_LONG_ARRAY)) d.drops.add(((net.minecraft.nbt.LongArrayTag) x).getAsLongArray());
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            t.putLong("next", next);
            ListTag l = new ListTag();
            for (long[] a : drops) l.add(new net.minecraft.nbt.LongArrayTag(a));
            t.put("drops", l);
            return t;
        }
    }

    public static Data data(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, "masbw_supply_drops");
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.getServer().getTickCount() % 20 != 3) return;
        ServerLevel level = e.getServer().overworld();
        Data d = data(level);
        long now = level.getGameTime();
        // laufende: rauchen, bis sie geöffnet oder alt sind
        boolean changed = d.drops.removeIf(a -> {
            BlockPos at = new BlockPos((int) a[0], (int) a[1], (int) a[2]);
            if (now > a[3]) return true;
            if (a[4] == 1 && level.isLoaded(at)) {
                if (!(level.getBlockEntity(at) instanceof SupplyCrateBlockEntity be) || be.isEmpty()) return true;
                level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.9f, 0.15f, 0.1f), 3f),
                        at.getX() + 0.5, at.getY() + 1.5, at.getZ() + 0.5, 6, 0.3, 0.8, 0.3, 0);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,
                        at.getX() + 0.5, at.getY() + 1.2, at.getZ() + 0.5, 1, 0.1, 0.2, 0.1, 0.01);
            }
            return false;
        });
        if (changed) d.setDirty();
        if (!Config.SUPPLY_DROPS.get()) return;
        if (d.next == 0) {
            d.next = now + interval(level.random);
            d.setDirty();
            return;
        }
        if (now < d.next) return;
        d.next = now + interval(level.random);
        d.setDirty();
        List<ServerPlayer> ps = level.players().stream().filter(p -> !p.isSpectator()).toList();
        if (ps.isEmpty()) return;
        drop(level, ps.get(level.random.nextInt(ps.size())));
    }

    private static long interval(RandomSource r) {
        return (long) (Config.SUPPLY_DROP_MINUTES.get() * 1200 * (0.6 + r.nextDouble() * 0.8));
    }

    /** Ein Abwurf bei diesem Spieler (für die Tests öffentlich); gibt den Landepunkt zurück oder null. */
    @Nullable
    public static BlockPos drop(ServerLevel level, ServerPlayer near) {
        for (int i = 0; i < 16; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = MIN + level.random.nextDouble() * (MAX - MIN);
            int x = (int) (near.getX() + Math.cos(a) * r), z = (int) (near.getZ() + Math.sin(a) * r);
            BlockPos at = dropAt(level, x, z);
            if (at != null) {
                tell(level, near, at);
                return at;
            }
        }
        return null;
    }

    /** Ein Abwurf genau hier (Landepunkt am Boden) oder null, wenn dort Wasser ist. */
    @Nullable
    public static BlockPos dropAt(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        if (!level.getFluidState(ground.below()).isEmpty() || !level.getFluidState(ground).isEmpty()) return null;
        // das Gebiet bleibt geladen, bis die Kiste unten ist
        ChunkPos cp = new ChunkPos(ground);
        level.setChunkForced(cp.x, cp.z, true);
        SupplyDropEntity e = de.masbw.registry.ModEntities.SUPPLY_DROP.get().create(level);
        if (e == null) return null;
        e.moveTo(x + 0.5, ground.getY() + HEIGHT, z + 0.5, 0, 0);
        level.addFreshEntity(e);
        Data d = data(level);
        d.drops.add(new long[]{x, ground.getY(), z, level.getGameTime() + LASTS, 0});
        d.setDirty();
        return ground;
    }

    private static void tell(ServerLevel level, ServerPlayer p, BlockPos at) {
        Component dir = Component.translatable("direction.masbw." + de.masbw.fob.Outposts.direction(at.getX() - p.getX(), at.getZ() - p.getZ()));
        int dist = (int) Math.round(Math.hypot(at.getX() - p.getX(), at.getZ() - p.getZ()));
        for (ServerPlayer o : level.players())
            o.displayClientMessage(Component.translatable("message.masbw.drop.incoming", dist, dir, at.getX(), at.getZ())
                    .withStyle(ChatFormatting.GOLD), false);
        de.masbw.compat.XaeroWaypoints.offer(p, Component.translatable("map.masbw.drop"), at, "V", de.masbw.compat.XaeroWaypoints.YELLOW);
    }

    /** Die Kiste setzt auf: hinstellen, füllen, Zombies anlocken, Gebiet wieder freigeben. */
    static void land(ServerLevel level, BlockPos at) {
        BlockPos pos = at;
        for (int i = 0; i < 4 && !level.getBlockState(pos).canBeReplaced(); i++) pos = pos.above();
        level.setBlock(pos, ModBlocks.SUPPLY_CRATE.get().defaultBlockState(), 3);
        if (level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity be) {
            List<ItemStack> loot = loot(level, level.random);
            for (int i = 0; i < loot.size() && i < be.getContainerSize(); i++) be.setItem(i, loot.get(i));
            be.setChanged();
        }
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.WOOD_FALL, net.minecraft.sounds.SoundSource.BLOCKS, 1.5f, 0.6f);
        Data d = data(level);
        for (long[] a : d.drops)
            if (a[4] == 0 && Math.abs(a[0] - pos.getX()) < 6 && Math.abs(a[2] - pos.getZ()) < 6) {
                a[0] = pos.getX();
                a[1] = pos.getY();
                a[2] = pos.getZ();
                a[4] = 1;
            }
        d.setDirty();
        lure(level, pos);
        ChunkPos cp = new ChunkPos(pos);
        level.setChunkForced(cp.x, cp.z, false);
    }

    /** Zombies in der Nähe laufen zur Kiste, und ein paar kommen dazu. */
    static void lure(ServerLevel level, BlockPos at) {
        for (Zombie z : level.getEntitiesOfClass(Zombie.class, new AABB(at).inflate(80)))
            if (z.getTarget() == null) z.getNavigation().moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 1.0);
        for (int i = 0; i < ZOMBIES; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = 18 + level.random.nextInt(14);
            BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    at.offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r)));
            if (!level.getFluidState(p).isEmpty() || !level.isLoaded(p)) continue;
            Zombie z = (level.random.nextInt(4) == 0 ? EntityType.HUSK : EntityType.ZOMBIE).create(level);
            if (z == null) continue;
            z.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, level.random.nextFloat() * 360, 0);
            z.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.EVENT, null, null);
            z.setBaby(false);
            level.addFreshEntity(z);
            z.getNavigation().moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 1.0);
        }
    }

    /** Was in der Kiste liegt. Für die Tests öffentlich. */
    public static List<ItemStack> loot(ServerLevel level, RandomSource r) {
        List<ItemStack> out = new ArrayList<>();
        // Munition für die Waffen der Spieler (sonst gängige Kaliber)
        for (ServerPlayer p : level.players()) {
            ItemStack gun = p.getMainHandItem();
            if (TaczGuns.isGun(gun)) {
                ItemStack a = TaczGuns.ammo(gun, 60);
                if (!a.isEmpty()) out.add(a);
            }
            if (out.size() >= 2) break;
        }
        while (out.size() < 2) out.add(SbwSupplies.taczAmmo(CityLoot.CALIBRES[r.nextInt(CityLoot.CALIBRES.length)], 45));
        sbwItem(out, "medical_kit", 2);
        sbwItem(out, "hand_grenade", 2 + r.nextInt(2));
        out.add(new ItemStack(Items.EMERALD, 6 + r.nextInt(7)));
        out.add(com.tacz.guns.api.item.builder.AttachmentItemBuilder.create()
                .setId(TaczGuns.id(CityLoot.ATTACHMENTS[r.nextInt(CityLoot.ATTACHMENTS.length)])).build());
        out.add(CityLoot.treasure(r));
        out.add(new ItemStack(Items.COOKED_BEEF, 6));
        out.removeIf(ItemStack::isEmpty);
        return out;
    }

    private static void sbwItem(List<ItemStack> out, String sbwId, int n) {
        var it = SbwSupplies.sbw(sbwId);
        if (it != Items.AIR) out.add(new ItemStack(it, n));
    }

    /** Die Abwürfe auf der Militärkarte. */
    public static List<MapMarker> markers(ServerLevel level) {
        List<MapMarker> out = new ArrayList<>();
        for (long[] a : data(level).drops)
            out.add(new MapMarker(MapMarker.Kind.EVENT, (int) a[0], (int) a[2], 0f, "map.masbw.drop|"));
        return out;
    }
}
