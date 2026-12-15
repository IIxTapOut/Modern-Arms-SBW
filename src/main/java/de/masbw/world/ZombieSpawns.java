package de.masbw.world;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import de.masbw.fob.FobPeace;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Mehr Zombies, damit sich die Stadt überrannt anfühlt und draußen Rudel herumziehen:
 * <ul>
 *     <li>In einer Sperrzone (der Stadt) hält das Addon um jeden Spieler {@link Config#CITY_ZOMBIES} Zombies im Umkreis von
 *     48 Blöcken, Tag und Nacht, in 2 bis 4er-Gruppen, auf Straßen und in Häusern (nicht auf Dächern, wenn es darunter
 *     Platz gibt).</li>
 *     <li>Außerhalb ziehen Rudel von 4 bis 7 herum, bis {@link Config#WILD_ZOMBIES} im Umkreis von 64 Blöcken (tagsüber die
 *     Hälfte), höchstens ein neues Rudel je Minute und Spieler. Ein Rudel wandert gemeinsam von Punkt zu Punkt.</li>
 *     <li>In der Stadt werden Skelette, Creeper, Spinnen, Endermen und Hexen beim natürlichen Spawnen zu 85 % durch
 *     Zombies ersetzt.</li>
 * </ul>
 * Nie in der Basis (samt Rand), nie näher als 24 Blöcke am Spieler und nicht in seinem Blickfeld unter 40 Blöcken. Ohne
 * The Hordes verbrennen Zombies in der Sonne: Tagsüber unter freiem Himmel kommen dann Wüstenzombies. Die Zombies
 * verschwinden wie normale Monster, wenn sich niemand nähert.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class ZombieSpawns {
    private ZombieSpawns() {}

    static final int CITY_RANGE = 48, WILD_RANGE = 64, INTERVAL = 100, PACK_COOLDOWN = 1200;
    private static final Map<UUID, Long> lastPack = new HashMap<>();
    /** Ersatz-Zombies für verdrängte Stadtmonster, im nächsten Tick gesetzt (nicht mitten im Spawnen der Welt). */
    private static final List<BlockPos> replace = new ArrayList<>();

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) return;
        if (!replace.isEmpty()) {
            List<BlockPos> todo = new ArrayList<>(replace);
            replace.clear();
            for (BlockPos p : todo) spawnOne(sl, p, sl.random);
        }
        if (sl.getGameTime() % INTERVAL != 0 || sl.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) return;
        if (!sl.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)) return;
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator()) continue;
            populate(sl, p.blockPosition(), p);
        }
    }

    /**
     * Füllt die Gegend um einen Punkt auf (eine Runde): in der Stadt eine Gruppe, draußen höchstens ein Rudel. Gibt die
     * Zahl der neuen Zombies zurück. {@code who} ist der Spieler (für Blickfeld und Rudel-Abstand), in Tests null.
     */
    public static int populate(ServerLevel sl, BlockPos at, ServerPlayer who) {
        boolean city = Sperrzonen.blocked(sl, at.getX(), at.getZ(), 0);
        int target = city ? Config.CITY_ZOMBIES.get() : Config.WILD_ZOMBIES.get();
        if (!city && sl.isDay()) target /= 2;
        // mitten im gesäuberten Viertel: nur noch ein Viertel davon (Nachzügler aus der Nachbarschaft)
        if (city && Viertel.cleared(sl, at)) target = Math.round(target * Viertel.CLEARED_SHARE);
        if (target <= 0) return 0;
        int range = city ? CITY_RANGE : WILD_RANGE;
        int have = sl.getEntitiesOfClass(Zombie.class, new AABB(at).inflate(range, 48, range)).size();
        if (have >= target) return 0;
        RandomSource r = sl.random;
        if (!city && who != null) {
            Long last = lastPack.get(who.getUUID());
            if (last != null && sl.getGameTime() - last < PACK_COOLDOWN) return 0;
        }
        int group = city ? 2 + r.nextInt(3) : 4 + r.nextInt(4);
        group = Math.min(group, target - have);
        for (int tries = 0; tries < 8; tries++) {
            double a = r.nextDouble() * Mth.TWO_PI;
            int d = city ? 24 + r.nextInt(20) : 40 + r.nextInt(20);
            BlockPos base = spot(sl, at.offset((int) (Math.cos(a) * d), 0, (int) (Math.sin(a) * d)), city, r);
            if (base == null || !fits(sl, base, who, at) || city && Viertel.cleared(sl, base)) continue;
            Pack pack = city ? null : new Pack(Vec3.atBottomCenterOf(base));
            int made = 0;
            for (int i = 0; i < group; i++) {
                BlockPos p = i == 0 ? base : spot(sl, base.offset(r.nextInt(5) - 2, 0, r.nextInt(5) - 2), city, r);
                if (p == null || !fits(sl, p, who, at) || city && Viertel.cleared(sl, p)) continue;
                Zombie z = spawnOne(sl, p, r);
                if (z == null) continue;
                made++;
                if (pack != null) z.goalSelector.addGoal(6, new PackWander(z, pack));
            }
            if (made > 0 && !city && who != null) lastPack.put(who.getUUID(), sl.getGameTime());
            if (made > 0) return made;
        }
        return 0;
    }

    /** Eine Stelle zum Stehen in der Spalte: in der Stadt eher unten (Straße, Erdgeschoss), sonst die Oberfläche. */
    public static BlockPos spot(ServerLevel sl, BlockPos col, boolean city, RandomSource r) {
        if (!sl.hasChunkAt(col)) return null;
        int top = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col.getX(), col.getZ());
        if (!city) return stand(sl, new BlockPos(col.getX(), top, col.getZ())) ? new BlockPos(col.getX(), top, col.getZ()) : null;
        // die ganze Spalte bis knapp unter den Meeresspiegel (Keller, U-Bahn), nicht in die Höhlen darunter
        List<BlockPos> ok = new ArrayList<>();
        int low = top < sl.getSeaLevel() ? top - 32 : sl.getSeaLevel() - 8;
        low = Math.max(sl.getMinBuildHeight() + 1, low);
        for (int y = top; y >= low && ok.size() < 48; y--) {
            BlockPos p = new BlockPos(col.getX(), y, col.getZ());
            if (stand(sl, p)) ok.add(p);
        }
        if (ok.isEmpty()) return null;
        // meist die unteren Plätze: Straße und untere Stockwerke statt Dach
        int n = ok.size();
        return r.nextFloat() < 0.7f ? ok.get(n - 1 - r.nextInt(Math.max(1, n / 3))) : ok.get(r.nextInt(n));
    }

    static boolean stand(ServerLevel sl, BlockPos p) {
        BlockPos below = p.below();
        return sl.getBlockState(below).isFaceSturdy(sl, below, net.minecraft.core.Direction.UP)
                && sl.getBlockState(p).getCollisionShape(sl, p).isEmpty() && sl.getFluidState(p).isEmpty()
                && sl.getBlockState(p.above()).getCollisionShape(sl, p.above()).isEmpty() && sl.getFluidState(p.above()).isEmpty();
    }

    /** Nicht in der Basis, nicht zu nah am Spieler, nicht vor seinen Augen. */
    public static boolean fits(ServerLevel sl, BlockPos p, ServerPlayer who, BlockPos at) {
        if (FobPeace.inBase(sl, p)) return false;
        for (ServerPlayer o : sl.players()) if (o.blockPosition().distSqr(p) < 24 * 24) return false;
        if (who != null && who.blockPosition().distSqr(p) < 40 * 40) {
            Vec3 eye = who.getEyePosition(), to = Vec3.atCenterOf(p.above());
            if (sl.clip(new ClipContext(eye, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, who)).getType() == HitResult.Type.MISS)
                return false;
        }
        return true;
    }

    static Zombie spawnOne(ServerLevel sl, BlockPos p, RandomSource r) {
        boolean burns = !ModList.get().isLoaded("hordes") && sl.isDay() && sl.canSeeSky(p);
        EntityType<? extends Zombie> type = burns || r.nextFloat() < 0.15f ? EntityType.HUSK
                : r.nextFloat() < 0.06f ? EntityType.ZOMBIE_VILLAGER : EntityType.ZOMBIE;
        Zombie z = type.create(sl);
        if (z == null) return null;
        z.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, r.nextFloat() * 360f, 0f);
        ForgeEventFactory.onFinalizeSpawn(z, sl, sl.getCurrentDifficultyAt(p), MobSpawnType.EVENT, null, null);
        z.addTag(TAG);
        sl.addFreshEntityWithPassengers(z);
        return z;
    }

    /** Markiert unsere Zombies (für Tests und zum Zählen). */
    public static final String TAG = "masbw_zombie";

    /** In der Stadt: andere Monster beim natürlichen Spawnen meist durch Zombies ersetzen. */
    @SubscribeEvent
    public static void natural(MobSpawnEvent.FinalizeSpawn e) {
        if (!Config.CITY_ONLY_ZOMBIES.get() || e.getSpawnType() != MobSpawnType.NATURAL) return;
        if (!(e.getEntity() instanceof Enemy) || e.getEntity() instanceof Zombie || e.getEntity() instanceof MercenaryEntity) return;
        ServerLevel sl = e.getLevel().getLevel();
        if (sl.dimension() != Level.OVERWORLD) return;
        if (!Sperrzonen.blocked(sl, (int) e.getX(), (int) e.getZ(), 0) || sl.random.nextFloat() >= 0.85f) return;
        e.setSpawnCancelled(true);
        // im gesäuberten Viertel: kein Ersatz, dort kommt nichts nach
        if (replace.size() < 64 && !Viertel.cleared(sl, BlockPos.containing(e.getX(), e.getY(), e.getZ()))) replace.add(BlockPos.containing(e.getX(), e.getY(), e.getZ()));
    }

    /**
     * Zombies, die in der Basis zur Welt kämen (Horden von The Hordes, Umwandlungen, Spawn-Eier), werden nach draußen
     * gesetzt: in der Richtung vom nächsten Spieler weg, bis hinter den Rand der Basis. Von dort greifen sie an.
     */
    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getEntity() instanceof Zombie z) || !(e.getLevel() instanceof ServerLevel sl)) return;
        if (sl.dimension() != Level.OVERWORLD || !FobPeace.inBase(sl, z.blockPosition())) return;
        Vec3 out = outside(sl, z.position());
        if (out != null) z.moveTo(out.x, out.y, out.z, z.getYRot(), z.getXRot());
    }

    /** Der nächste Punkt hinter dem Basisrand (16 Blöcke Abstand), vom nächsten Spieler aus gesehen. */
    public static Vec3 outside(ServerLevel sl, Vec3 from) {
        var near = sl.getNearestPlayer(from.x, from.y, from.z, -1, false);
        Vec3 dir = near == null ? new Vec3(1, 0, 0) : new Vec3(from.x - near.getX(), 0, from.z - near.getZ());
        if (dir.lengthSqr() < 1e-4) dir = new Vec3(Math.cos(sl.random.nextDouble() * 6.283), 0, Math.sin(sl.random.nextDouble() * 6.283));
        dir = dir.normalize();
        for (int d = 8; d <= 480; d += 8) {
            int x = Mth.floor(from.x + dir.x * d), z = Mth.floor(from.z + dir.z * d);
            int x2 = Mth.floor(from.x + dir.x * (d + 16)), z2 = Mth.floor(from.z + dir.z * (d + 16));
            int y = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x2, z2);
            if (!FobPeace.inBase(sl, new BlockPos(x, y, z)) && !FobPeace.inBase(sl, new BlockPos(x2, y, z2)))
                return new Vec3(x2 + 0.5, y, z2 + 0.5);
        }
        return null;
    }

    /** Gemeinsames Ziel eines Rudels. */
    static final class Pack {
        Vec3 goal;
        long next;

        Pack(Vec3 at) {
            this.goal = at;
        }
    }

    /** Das Rudel zieht gemeinsam weiter: alle 15 bis 30 Sekunden ein neuer Punkt 20 bis 40 Blöcke weiter. */
    static final class PackWander extends Goal {
        private final Zombie z;
        private final Pack pack;
        private final double dx, dz;

        PackWander(Zombie z, Pack pack) {
            this.z = z;
            this.pack = pack;
            this.dx = z.getRandom().nextDouble() * 4 - 2;
            this.dz = z.getRandom().nextDouble() * 4 - 2;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return z.getTarget() == null && z.level().getGameTime() % 20 == z.getId() % 20;
        }

        @Override
        public boolean canContinueToUse() {
            return z.getTarget() == null && !z.getNavigation().isDone();
        }

        @Override
        public void start() {
            long now = z.level().getGameTime();
            if (now >= pack.next) {
                RandomSource r = z.getRandom();
                double a = r.nextDouble() * Mth.TWO_PI, d = 20 + r.nextInt(20);
                pack.goal = pack.goal.add(Math.cos(a) * d, 0, Math.sin(a) * d);
                pack.next = now + 300 + r.nextInt(300);
            }
            z.getNavigation().moveTo(pack.goal.x + dx, pack.goal.y, pack.goal.z + dz, 0.9);
        }
    }
}
