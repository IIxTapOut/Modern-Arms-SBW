package de.masbw.fob;

import de.masbw.Config;
import de.masbw.MaSbw;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Zombie-Horden gegen die Basis: Alle paar Nächte (einstellbar, im Schnitt jede sechste) zieht bei Einbruch der Nacht
 * eine Horde aus einer Richtung gegen die Basis, in drei Wellen im Abstand von 40 Sekunden, solange du in der Basis
 * bist. Die Sirene geht, ein Balken zählt die Zombies, die Wachen kämpfen von ihren Posten. Fallen neun von zehn, liegt
 * zum Dank eine Belohnung im Lager (Smaragde, Munition, Verbandszeug) und jeder Spieler in der Basis bekommt Erfahrung.
 * Bei Tagesanbruch ist es vorbei. Die Zombies brechen keine Türen auf, Blöcke bleiben heil.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class FobHordes {
    private FobHordes() {}

    /** Wellen je Horde, Ticks zwischen zwei Wellen; ab diesem Anteil Gefallener ist sie abgewehrt. */
    public static final int WAVES = 3, WAVE_EVERY = 800;
    public static final double DEFEATED = 0.9;
    /** Wie weit draußen sie auftauchen (über die Sturmstellung vor der Seite hinaus). */
    public static final int FROM = 42;
    /** Erfahrung je Spieler in der Basis für eine abgewehrte Horde. */
    public static final double XP = 60;

    /** Zombies je Horde nach der Stärke der Angriffe. */
    public static int size(FobAttacks.Intensity in) {
        return switch (in) {
            case LIGHT -> 15;
            case NORMAL -> 24;
            case HEAVY -> 36;
            case EXTREME -> 48;
        };
    }

    public static final class Data extends SavedData {
        /** Der Tag (Spieltag), an dem frühestens die nächste Horde kommt. */
        long nextDay;
        /** Die laufende Horde: Zombies, Größe, Seite, Wellen schon gekommen, nächste Welle. */
        final List<UUID> zombies = new ArrayList<>();
        int total, wavesDone, side = -1;
        long nextWave, until;
        boolean active;

        static Data load(CompoundTag t) {
            Data d = new Data();
            d.nextDay = t.getLong("nextDay");
            d.active = t.getBoolean("active");
            d.total = t.getInt("total");
            d.wavesDone = t.getInt("waves");
            d.side = t.getInt("side");
            d.nextWave = t.getLong("nextWave");
            d.until = t.getLong("until");
            for (Tag x : t.getList("zombies", Tag.TAG_INT_ARRAY)) d.zombies.add(net.minecraft.nbt.NbtUtils.loadUUID(x));
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            t.putLong("nextDay", nextDay);
            t.putBoolean("active", active);
            t.putInt("total", total);
            t.putInt("waves", wavesDone);
            t.putInt("side", side);
            t.putLong("nextWave", nextWave);
            t.putLong("until", until);
            ListTag l = new ListTag();
            for (UUID u : zombies) l.add(net.minecraft.nbt.NbtUtils.createUUID(u));
            t.put("zombies", l);
            return t;
        }
    }

    public static Data data(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, "masbw_hordes");
    }

    @Nullable private static ServerBossEvent bar;

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.getServer().getTickCount() % 20 != 7) return;
        ServerLevel level = e.getServer().overworld();
        FobManager.Data base = FobManager.data(level);
        Data d = data(level);
        if (d.active) {
            run(level, d);
            return;
        }
        if (!base.founded || base.job != null || !Config.HORDES.get() || level.getDifficulty() == Difficulty.PEACEFUL) return;
        long day = level.getDayTime() / 24000, time = level.getDayTime() % 24000;
        if (d.nextDay == 0) {
            d.nextDay = day + nightsUntilNext(level);
            d.setDirty();
            return;
        }
        // bei Einbruch der Nacht, nur mit jemandem in der Basis
        if (day < d.nextDay || time < 13000 || time > 14000 || playersAtBase(level).isEmpty()) return;
        start(level, FobAttacks.pickSide(level));
    }

    private static long nightsUntilNext(ServerLevel level) {
        int n = Config.HORDE_NIGHTS.get();
        return Math.max(1, Math.round(n * (0.6 + level.random.nextDouble() * 0.8)));
    }

    static List<ServerPlayer> playersAtBase(ServerLevel level) {
        Vec3 mid = middle(level);
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players())
            if (!p.isSpectator() && p.position().distanceTo(mid) < FobAttacks.AT_BASE + 40) out.add(p);
        return out;
    }

    private static Vec3 middle(ServerLevel level) {
        int[] b = FobAttacks.box(level);
        return Vec3.atBottomCenterOf(FobManager.world(level, (b[0] + b[2]) / 2, 0, (b[1] + b[3]) / 2));
    }

    /** Eine Horde jetzt, von dieser Seite (für die Tests öffentlich). */
    public static void start(ServerLevel level, FobAttacks.Side side) {
        Data d = data(level);
        if (d.active) return;
        d.active = true;
        d.side = side.ordinal();
        d.total = size(Config.BASE_ATTACK_STRENGTH.get());
        d.wavesDone = 0;
        d.nextWave = level.getGameTime();
        // bis Tagesanbruch (etwa eine Nacht lang)
        d.until = level.getGameTime() + 10000;
        d.zombies.clear();
        d.setDirty();
        FobAlarm.start(level, false, null);
        FobAlarm.tellAll(level, Component.translatable("message.masbw.horde.coming", FobAttacks.compass(level, side), d.total)
                .withStyle(ChatFormatting.DARK_RED));
        run(level, d);
    }

    private static void run(ServerLevel level, Data d) {
        FobAttacks.Side side = FobAttacks.Side.values()[Math.max(0, d.side)];
        long now = level.getGameTime();
        if (d.wavesDone < WAVES && now >= d.nextWave) {
            int n = d.total / WAVES + (d.wavesDone < d.total % WAVES ? 1 : 0);
            wave(level, d, side, n);
            d.wavesDone++;
            d.nextWave = now + WAVE_EVERY;
            d.setDirty();
        }
        // wer schon ohne Ziel herumsteht, zieht weiter auf die Basis
        int[] a = FobAttacks.assault(level, side);
        Vec3 goal = Vec3.atBottomCenterOf(FobManager.world(level, a[0], 0, a[1]));
        int alive = 0;
        for (UUID u : d.zombies)
            if (level.getEntity(u) instanceof Zombie z && z.isAlive()) {
                alive++;
                if (z.getTarget() == null && z.getNavigation().isDone()) z.getNavigation().moveTo(goal.x, goal.y, goal.z, 1.0);
            }
        // nur zählen, was wirklich tot ist: entladene Zombies gelten nicht als gefallen
        int fallen = 0;
        for (UUID u : d.zombies) if (dead(level, u)) fallen++;
        updateBar(level, d, d.total - fallen);
        boolean allIn = d.wavesDone >= WAVES;
        if (allIn && fallen >= Math.ceil(d.total * DEFEATED)) end(level, d, true);
        else if (now > d.until) end(level, d, false);
    }

    /** Tote, die die Horde schon verloren hat (für die Tests öffentlich). */
    private static final java.util.Set<UUID> DEAD = new java.util.HashSet<>();

    private static boolean dead(ServerLevel level, UUID u) {
        if (DEAD.contains(u)) return true;
        var e = level.getEntity(u);
        return e != null && !e.isAlive();
    }

    @SubscribeEvent
    public static void died(net.minecraftforge.event.entity.living.LivingDeathEvent e) {
        if (e.getEntity() instanceof Zombie z && z.getPersistentData().getBoolean("masbw_horde")) DEAD.add(z.getUUID());
    }

    private static void wave(ServerLevel level, Data d, FobAttacks.Side side, int n) {
        for (int i = 0; i < n; i++) {
            BlockPos at = FobAttacks.outFrom(level, side, FROM + level.random.nextInt(12), 18);
            int r = level.random.nextInt(10);
            EntityType<? extends Zombie> type = r < 6 ? EntityType.ZOMBIE : r < 9 ? EntityType.HUSK : EntityType.ZOMBIE_VILLAGER;
            Zombie z = type.create(level);
            if (z == null) continue;
            z.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
            z.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
            z.setBaby(false);
            z.setCanBreakDoors(false);
            z.setPersistenceRequired();
            z.getPersistentData().putBoolean("masbw_horde", true);
            var follow = z.getAttribute(Attributes.FOLLOW_RANGE);
            if (follow != null) follow.setBaseValue(64);
            level.addFreshEntity(z);
            d.zombies.add(z.getUUID());
        }
        FobAlarm.tellAll(level, Component.translatable("message.masbw.horde.wave", d.wavesDone + 1, WAVES).withStyle(ChatFormatting.RED));
    }

    private static void updateBar(ServerLevel level, Data d, int left) {
        if (bar == null) {
            bar = new ServerBossEvent(Component.translatable("bossbar.masbw.horde"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        }
        bar.setName(Component.translatable("bossbar.masbw.horde.left", Math.max(0, left), d.total));
        bar.setProgress(Math.max(0f, Math.min(1f, left / (float) Math.max(1, d.total))));
        List<ServerPlayer> near = playersAtBase(level);
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!near.contains(p)) bar.removePlayer(p);
        for (ServerPlayer p : near) bar.addPlayer(p);
    }

    /** Vorbei: abgewehrt (Belohnung) oder die Nacht ist um. */
    static void end(ServerLevel level, Data d, boolean won) {
        d.active = false;
        d.nextDay = level.getDayTime() / 24000 + nightsUntilNext(level);
        if (bar != null) {
            bar.removeAllPlayers();
            bar = null;
        }
        // Übrige verlieren ihr Ziel Basis; im Morgengrauen bleiben sie normale Zombies
        for (UUID u : d.zombies) if (level.getEntity(u) instanceof Zombie z) z.getPersistentData().remove("masbw_horde");
        d.zombies.forEach(DEAD::remove);
        d.zombies.clear();
        d.setDirty();
        FobAlarm.stop(level, false);
        if (won) {
            int emeralds = reward(level, d.total);
            for (ServerPlayer p : playersAtBase(level)) de.masbw.skill.Skills.addXp(p, XP);
            FobAlarm.tellAll(level, Component.translatable("message.masbw.horde.won", emeralds).withStyle(ChatFormatting.GREEN));
        } else FobAlarm.tellAll(level, Component.translatable("message.masbw.horde.over").withStyle(ChatFormatting.GRAY));
    }

    /** Die Belohnung ins Lager (sonst dem ersten Spieler in der Basis); gibt die Smaragde zurück. */
    static int reward(ServerLevel level, int total) {
        int emeralds = Math.max(4, total / 3);
        List<ItemStack> loot = new ArrayList<>(List.of(new ItemStack(Items.EMERALD, emeralds), new ItemStack(Items.IRON_INGOT, total / 2),
                new ItemStack(Items.GUNPOWDER, total / 2), new ItemStack(Items.GOLDEN_APPLE, 1)));
        List<Container> depot = FobRepair.depot(level);
        List<ServerPlayer> near = playersAtBase(level);
        for (ItemStack st : loot) {
            ItemStack left = st;
            for (Container c : depot) {
                if (left.isEmpty()) break;
                left = put(c, left);
            }
            if (!left.isEmpty() && !near.isEmpty() && !near.get(0).getInventory().add(left)) near.get(0).drop(left, false);
        }
        return emeralds;
    }

    private static ItemStack put(Container c, ItemStack st) {
        for (int i = 0; i < c.getContainerSize() && !st.isEmpty(); i++) {
            ItemStack in = c.getItem(i);
            if (in.isEmpty()) {
                c.setItem(i, st.copy());
                st = ItemStack.EMPTY;
            } else if (ItemStack.isSameItemSameTags(in, st) && in.getCount() < in.getMaxStackSize()) {
                int n = Math.min(st.getCount(), in.getMaxStackSize() - in.getCount());
                in.grow(n);
                st.shrink(n);
            }
        }
        c.setChanged();
        return st;
    }

    /** Für die Tests: die Zombies der laufenden Horde. */
    public static List<UUID> testZombies(ServerLevel level) {
        return List.copyOf(data(level).zombies);
    }

    public static boolean active(ServerLevel level) {
        return data(level).active;
    }

    /** Für die Tests: einen Durchgang jetzt; die Horde beenden. */
    public static void testRun(ServerLevel level) {
        Data d = data(level);
        if (d.active) run(level, d);
    }

    /** Für die Tests: die nächste Welle sofort. */
    public static void testNextWave(ServerLevel level) {
        Data d = data(level);
        d.nextWave = 0;
        if (d.active) run(level, d);
    }

    public static void testEnd(ServerLevel level) {
        Data d = data(level);
        if (d.active) end(level, d, false);
    }
}
