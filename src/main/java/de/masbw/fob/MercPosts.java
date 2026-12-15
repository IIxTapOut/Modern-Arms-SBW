package de.masbw.fob;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.MercenaryRole;
import de.masbw.entity.SoldierEntity;
import de.masbw.map.MapMarker;
import de.masbw.registry.ModBlocks;
import de.masbw.registry.ModEntities;
import de.masbw.world.CityLoot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Söldnerposten: andere Überlebende draußen im Land, mit denen man handelt oder kämpft.
 * <ul>
 *     <li><b>Handelsposten</b> (zwei von drei): ein Händler und vier Wachen. Sie lassen dich und deine Soldaten in Ruhe,
 *     solange niemand auf sie schießt, und halten sich die Zombies vom Leib. Beim Händler (Rechtsklick) gibt es für
 *     Smaragde Munition, Medkits, Granaten, Essen, Aufsätze und Waffen; er kauft verrottetes Fleisch, Eisen, Gold und
 *     Schwarzpulver. Jeden Tag füllt er nach. Wer auf einen von ihnen schießt, macht den ganzen Posten zum Feind.</li>
 *     <li><b>Banditenlager</b>: sechs bis sieben Söldner, feindlich, mit mehr Beute in den Fässern.</li>
 * </ul>
 * Ein Posten entsteht 250 bis 600 Blöcke von einem Spieler, höchstens zwei im Umkreis von 1200 Blöcken, nie in einer
 * Sperrzone oder Stadt, nicht nah an der Basis, an Außenposten oder an einem anderen Posten. Gebaut wird er erst, wenn
 * jemand auf 112 Blöcke herankommt (dann ist das Gelände geladen): Lager aus HESCO-Wällen, Stacheldraht davor,
 * Drachenzähne (SBW) vor dem Tor, Sandsäcke, Wachturm mit Scheinwerfer, Unterstände aus Wellblech, Fässer. Wer auf 80
 * Blöcke herankommt, hat ihn entdeckt: Er steht dann auf der Militärkarte. Sind alle tot, ist er geräumt.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class MercPosts extends SavedData {
    private static final String NAME = "masbw_merc_posts";
    static final int MIN = 250, MAX = 600, AREA = 1200, PER_AREA = 2, APART = 500, FROM_BASE = 350, FROM_OUTPOST = 250;
    static final int BUILD = 112, DISCOVER = 80, R = 10;
    static final String[] NAMES = {"Adler", "Fuchs", "Bär", "Wolf", "Falke", "Luchs", "Dachs", "Rabe", "Biber", "Elch", "Otter",
            "Marder", "Krähe", "Keiler", "Hirsch", "Habicht"};

    public static final class Post {
        public int id;
        public BlockPos center;
        public int rot;
        public boolean hostile, built, discovered, cleared;
        public String name = "";
        /** Stützpunkt einer Nation (ihre id); leer: ein Banditenlager (oder ein Handelsposten aus einer alten Welt). */
        public String nation = "";
        /** Seit wann (Spielzeit) ein Stützpunkt feindlich ist: nach einem Tag beruhigt er sich, wenn der Ruf es zulässt. */
        public long hostileSince;

        @Nullable
        public de.masbw.nation.Nation nation() {
            return de.masbw.nation.Nation.byId(nation);
        }

        public boolean trade() {
            return !hostile && !cleared;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("Id", id);
            t.put("Center", NbtUtils.writeBlockPos(center));
            t.putInt("Rot", rot);
            t.putBoolean("Hostile", hostile);
            t.putBoolean("Built", built);
            t.putBoolean("Discovered", discovered);
            t.putBoolean("Cleared", cleared);
            t.putString("Name", name);
            t.putString("Nation", nation);
            t.putLong("HostileSince", hostileSince);
            return t;
        }

        static Post load(CompoundTag t) {
            Post p = new Post();
            p.id = t.getInt("Id");
            p.center = NbtUtils.readBlockPos(t.getCompound("Center"));
            p.rot = t.getInt("Rot");
            p.hostile = t.getBoolean("Hostile");
            p.built = t.getBoolean("Built");
            p.discovered = t.getBoolean("Discovered");
            p.cleared = t.getBoolean("Cleared");
            p.name = t.getString("Name");
            p.nation = t.getString("Nation");
            p.hostileSince = t.getLong("HostileSince");
            return p;
        }
    }

    public final List<Post> posts = new ArrayList<>();
    int nextId = 1;

    public static MercPosts get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(MercPosts::load, MercPosts::new, NAME);
    }

    static MercPosts load(CompoundTag t) {
        MercPosts m = new MercPosts();
        m.nextId = Math.max(1, t.getInt("Next"));
        for (Tag e : t.getList("Posts", Tag.TAG_COMPOUND)) m.posts.add(Post.load((CompoundTag) e));
        return m;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putInt("Next", nextId);
        ListTag l = new ListTag();
        for (Post p : posts) l.add(p.save());
        t.put("Posts", l);
        return t;
    }

    @Nullable
    public Post byId(int id) {
        for (Post p : posts) if (p.id == id) return p;
        return null;
    }

    /** Gehört der Söldner zu einem Handelsposten, der (noch) friedlich ist? */
    public static boolean neutral(ServerLevel level, int id) {
        if (id == 0) return false;
        Post p = get(level).byId(id);
        return p != null && !p.hostile;
    }

    // ------------------------------------------------------------------ Entstehen, Bauen, Entdecken

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) return;
        if (!Config.MERC_POSTS.get() || sl.getGameTime() % 100 != 7) return;
        MercPosts m = get(sl);
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator()) continue;
            if (sl.getGameTime() % 600 == 7) plan(sl, m, p.blockPosition());
            for (Post post : m.posts) {
                double d = Math.hypot(post.center.getX() - p.getX(), post.center.getZ() - p.getZ());
                if (d < BUILD) nationUpkeep(sl, m, post);
                if (!post.built && d < BUILD && sl.isLoaded(post.center)) build(sl, m, post);
                if (post.built && !post.discovered && d < DISCOVER) {
                    post.discovered = true;
                    m.setDirty();
                    p.displayClientMessage(Component.translatable(post.hostile ? "message.masbw.post.found_hostile" : "message.masbw.post.found_trade",
                            label(post)), true);
                    de.masbw.compat.XaeroWaypoints.offer(p, label(post), post.center, post.nation() != null ? "SP" : "BL",
                            post.nation() != null ? de.masbw.compat.XaeroWaypoints.AQUA : de.masbw.compat.XaeroWaypoints.RED);
                }
                if (post.built && !post.cleared && d < 96) checkCleared(sl, m, post);
            }
        }
    }

    /** Neue Posten in der Gegend festlegen (noch ohne Bau). */
    static void plan(ServerLevel sl, MercPosts m, BlockPos at) {
        int near = 0;
        for (Post p : m.posts) {
            double d = dist(p.center, at);
            if (d < APART) return;
            if (d < AREA) near++;
        }
        if (near >= PER_AREA) return;
        RandomSource rnd = sl.random;
        BlockPos s = Missions.site(sl, at, rnd, MIN, MAX);
        if (s == null || !fits(sl, m, s)) return;
        Post p = new Post();
        p.id = m.nextId++;
        p.center = s;
        p.rot = rnd.nextInt(4);
        p.hostile = rnd.nextInt(3) == 0;
        // ein friedlicher Posten ist ein Stützpunkt der Nation, der das Gebiet gehört; feindliche sind Banditenlager
        if (!p.hostile && Config.NATIONS.get()) p.nation = de.masbw.nation.Nations.territory(sl, s.getX(), s.getZ()).id();
        p.name = NAMES[(p.id - 1) % NAMES.length] + (p.id > NAMES.length ? " " + (1 + (p.id - 1) / NAMES.length) : "");
        m.posts.add(p);
        m.setDirty();
    }

    static boolean fits(ServerLevel sl, MercPosts m, BlockPos s) {
        if (de.masbw.world.Sperrzonen.blocked(sl, s.getX(), s.getZ(), 48)) return false;
        for (Post p : m.posts) if (dist(p.center, s) < APART) return false;
        FobManager.Data d = FobManager.data(sl);
        if (d.founded && dist(d.origin, s) < FROM_BASE) return false;
        for (Outposts.Outpost o : Outposts.all(sl)) if (dist(o.centre(), s) < FROM_OUTPOST) return false;
        return true;
    }

    static double dist(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    static Component label(Post p) {
        if (p.nation() != null) return Component.translatable("map.masbw.nation_post_" + p.nation + "", p.name);
        return Component.translatable(p.hostile ? "map.masbw.bandit_camp_named" : "map.masbw.trade_post_named", p.name);
    }

    /** Für Tests: einen Posten in der Gegend planen (wie im Spiel, ohne Bau). */
    public static void testPlan(ServerLevel sl, BlockPos at) {
        plan(sl, get(sl), at);
    }

    /** Für Tests: einen Posten genau hier anlegen und gleich bauen. */
    public static Post buildHere(ServerLevel sl, BlockPos center, boolean hostile) {
        MercPosts m = get(sl);
        Post p = new Post();
        p.id = m.nextId++;
        p.center = center;
        p.hostile = hostile;
        p.name = "Test " + p.id;
        if (!hostile && Config.NATIONS.get()) p.nation = de.masbw.nation.Nations.territory(sl, center.getX(), center.getZ()).id();
        m.posts.add(p);
        build(sl, m, p);
        return p;
    }

    /** Für Tests: den Posten wieder austragen. */
    public static void forget(ServerLevel sl, Post p) {
        get(sl).posts.remove(p);
    }

    // ------------------------------------------------------------------ das Lager

    static void build(ServerLevel sl, MercPosts m, Post p) {
        p.built = true;
        m.setDirty();
        int y0 = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.center.getX(), p.center.getZ());
        p.center = new BlockPos(p.center.getX(), y0, p.center.getZ());
        RandomSource r = sl.random;
        // Boden: auf y0 einebnen (oben frei räumen, unten auffüllen), Kies und grobe Erde
        for (int lx = -R - 6; lx <= R + 6; lx++)
            for (int lz = -R - 8; lz <= R + 6; lz++) {
                BlockPos c = at(p, lx, 0, lz);
                int top = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
                for (int y = y0; y <= Math.min(top + 1, y0 + 10); y++) sl.setBlock(c.atY(y), Blocks.AIR.defaultBlockState(), 2);
                for (int y = Math.max(top - 1, y0 - 6); y < y0; y++)
                    if (sl.getBlockState(c.atY(y)).canBeReplaced()) sl.setBlock(c.atY(y), Blocks.DIRT.defaultBlockState(), 2);
                if (Math.abs(lx) <= R && Math.abs(lz) <= R)
                    sl.setBlock(c.atY(y0 - 1), (r.nextInt(3) == 0 ? Blocks.GRAVEL : Blocks.COARSE_DIRT).defaultBlockState(), 2);
                else if (Math.abs(lx) <= 1 && lz < -R) sl.setBlock(c.atY(y0 - 1), Blocks.DIRT_PATH.defaultBlockState(), 2);
            }
        // Wall aus HESCO, zwei hoch, Tor im Norden (lokal -z)
        for (int i = -R; i <= R; i++)
            for (int[] w : new int[][]{{i, -R}, {i, R}, {-R, i}, {R, i}}) {
                if (w[1] == -R && Math.abs(w[0]) <= 1) continue;
                for (int h = 0; h < 2; h++) set(sl, p, w[0], h, w[1], ModBlocks.HESCO_BARRIER.get().defaultBlockState());
            }
        // Stacheldraht davor (mit Lücken), Drachenzähne vor dem Tor, Sandsäcke am Tor
        var wire = ModBlocks.BARBED_WIRE.get().defaultBlockState();
        for (int i = -R - 2; i <= R + 2; i += 1)
            for (int[] w : new int[][]{{i, -R - 2}, {i, R + 2}, {-R - 2, i}, {R + 2, i}}) {
                if (w[1] == -R - 2 && Math.abs(w[0]) <= 2) continue;
                if (r.nextInt(4) != 0) set(sl, p, w[0], 0, w[1], wire);
            }
        BlockState teeth = block("superbwarfare:dragon_teeth", Blocks.STONE_BRICK_WALL.defaultBlockState());
        for (int lx : new int[]{-6, -4, -2, 2, 4, 6}) {
            set(sl, p, lx, 0, -R - 5, teeth);
            set(sl, p, lx + (lx < 0 ? 1 : -1), 0, -R - 7, teeth);
        }
        var bags = ModBlocks.SANDBAGS.get().defaultBlockState();
        for (int lx : new int[]{-3, -2, 2, 3}) set(sl, p, lx, 0, -R + 1, bags);
        // Wachturm in der Ecke hinten rechts: vier Pfosten, Plattform, Leiter, Scheinwerfer
        int tx = R - 3, tz = R - 3;
        for (int h = 0; h < 4; h++)
            for (int[] c : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}})
                set(sl, p, tx + c[0], h, tz + c[1], Blocks.SPRUCE_LOG.defaultBlockState());
        for (int a = -1; a <= 1; a++)
            for (int b = -1; b <= 1; b++) set(sl, p, tx + a, 4, tz + b, ModBlocks.PLYWOOD.get().defaultBlockState());
        for (int a = -1; a <= 1; a++) {
            if (a != 0) set(sl, p, tx + a, 5, tz - 1, bags);
            set(sl, p, tx + 1, 5, tz + a, bags);
        }
        // Leiter an der Vorderseite, mit Pfosten dahinter; oben steigt man auf die Plattform
        for (int h = 0; h < 4; h++) set(sl, p, tx, h, tz - 1, Blocks.SPRUCE_LOG.defaultBlockState());
        for (int h = 0; h <= 4; h++) set(sl, p, tx, h, tz - 2, Blocks.LADDER.defaultBlockState()
                .setValue(LadderBlock.FACING, face(p, Direction.NORTH)));
        set(sl, p, tx - 1, 5, tz + 1, ModBlocks.FLOODLIGHT.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, face(p, Direction.NORTH)).setValue(BlockStateProperties.LIT, true));
        // zwei Unterstände: Wände aus olivem Blech, Dach aus Wellblech
        shelter(sl, p, -7, -7, -3, -3);
        shelter(sl, p, -7, 2, -3, 6);
        // Lagerfeuer, Generator, Warnleuchte
        set(sl, p, 0, 0, -3, Blocks.CAMPFIRE.defaultBlockState());
        set(sl, p, 4, 0, -7, ModBlocks.GENERATOR.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, face(p, Direction.WEST)));
        set(sl, p, 2, 2, -R, ModBlocks.WARNING_LIGHT.get().defaultBlockState());
        List<BlockPos> barrels = new ArrayList<>();
        if (p.hostile) {
            // Beute der Banditen: vier Fässer
            for (int[] b : new int[][]{{-6, -6}, {-6, 5}, {5, 2}, {6, 2}}) barrels.add(at(p, b[0], 0, b[1]));
        } else {
            // Händlerstand: Tresen aus Sperrholz, dahinter Fässer und eine Versorgungskiste
            for (int lx = -1; lx <= 1; lx++) set(sl, p, lx, 0, 3, ModBlocks.PLYWOOD.get().defaultBlockState());
            barrels.add(at(p, -1, 0, 6));
            set(sl, p, 1, 0, 6, ModBlocks.SUPPLY_CRATE.get().defaultBlockState());
        }
        for (BlockPos b : barrels) {
            sl.setBlock(b, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), 2);
            if (sl.getBlockEntity(b) instanceof BarrelBlockEntity be) {
                List<ItemStack> loot = new ArrayList<>();
                for (int i = 0; i < (p.hostile ? 3 : 1); i++) loot.addAll(CityLoot.roll(r, p.hostile ? "mega" : "kitchen"));
                // jeder Fund in ein eigenes, zufälliges Fach (nicht über einen anderen)
                List<Integer> free = new ArrayList<>();
                for (int i = 0; i < be.getContainerSize(); i++) if (be.getItem(i).isEmpty()) free.add(i);
                for (ItemStack st : loot) {
                    if (free.isEmpty()) break;
                    be.setItem(free.remove(r.nextInt(free.size())), st);
                }
                be.getPersistentData().putBoolean("masbw_city_loot", true);
            }
        }
        spawnCrew(sl, p);
    }

    static void shelter(ServerLevel sl, Post p, int x1, int z1, int x2, int z2) {
        var wall = ModBlocks.OLIVE_METAL.get().defaultBlockState();
        var roof = ModBlocks.CORRUGATED_METAL_SLAB.get().defaultBlockState();
        for (int lx = x1; lx <= x2; lx++)
            for (int lz = z1; lz <= z2; lz++) {
                boolean edge = lx == x1 || lz == z1 || lz == z2;
                if (edge) for (int h = 0; h < 2; h++) set(sl, p, lx, h, lz, wall);
                set(sl, p, lx, 2, lz, roof);
            }
        set(sl, p, x1 + 1, 0, z1 + 1, Blocks.RED_BED.defaultBlockState());
    }

    /**
     * Stützpunkte einer Nation: Ein Handelsposten aus einer alten Welt wird einer (die Nation des Gebiets, seine Leute
     * bekommen ihre Uniform und Waffen); ein feindlicher beruhigt sich nach einem Tag, wenn der Ruf nicht feindlich ist.
     */
    static void nationUpkeep(ServerLevel sl, MercPosts m, Post p) {
        if (!Config.NATIONS.get() || p.cleared) return;
        if (!p.hostile && p.nation.isEmpty()) {
            p.nation = de.masbw.nation.Nations.territory(sl, p.center.getX(), p.center.getZ()).id();
            m.setDirty();
        }
        de.masbw.nation.Nation n = p.nation();
        if (n == null || !p.built || !sl.isLoaded(p.center)) return;
        for (MercenaryEntity merc : sl.getEntitiesOfClass(MercenaryEntity.class, new AABB(p.center).inflate(64, 32, 64),
                x -> x.postId() == p.id && x.nation() == null)) {
            merc.makeNation(n, sl.random);
            if (merc.trader()) merc.makeTrader(sl.random);
        }
        if (p.hostile && sl.getGameTime() - p.hostileSince > 24000
                && de.masbw.nation.NationData.get(sl).standing(n) != de.masbw.nation.NationData.Standing.HOSTILE) {
            p.hostile = false;
            m.setDirty();
            for (MercenaryEntity merc : sl.getEntitiesOfClass(MercenaryEntity.class, new AABB(p.center).inflate(64, 32, 64),
                    x -> x.postId() == p.id)) merc.calmDown();
        }
    }

    static void spawnCrew(ServerLevel sl, Post p) {
        List<Object[]> crew = new ArrayList<>();
        if (p.hostile) {
            crew.add(new Object[]{MercenaryRole.OFFICER, 0, 0, 6});
            crew.add(new Object[]{MercenaryRole.HEAVY, 0, -R + 2, 3});
            crew.add(new Object[]{MercenaryRole.SNIPER, R - 3, R - 3, 1});
            crew.add(new Object[]{MercenaryRole.MEDIC, -2, 2, 6});
            for (int i = 0; i < 2 + sl.random.nextInt(2); i++) crew.add(new Object[]{MercenaryRole.RIFLEMAN, 3 - i * 3, -2, 8});
        } else {
            crew.add(new Object[]{MercenaryRole.RIFLEMAN, 0, 4, 1, true});
            crew.add(new Object[]{MercenaryRole.HEAVY, 0, -R + 2, 3});
            crew.add(new Object[]{MercenaryRole.SNIPER, R - 3, R - 3, 1});
            crew.add(new Object[]{MercenaryRole.RIFLEMAN, -3, 0, 8});
            crew.add(new Object[]{MercenaryRole.RIFLEMAN, 4, -3, 8});
        }
        for (Object[] c : crew) {
            int lx = (int) c[1], lz = (int) c[2];
            boolean tower = c[0] == MercenaryRole.SNIPER;
            BlockPos at = at(p, lx, tower ? 5 : 0, lz);
            MercenaryEntity m = ModEntities.MERCENARY.get().create(sl);
            if (m == null) continue;
            m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, sl.random.nextFloat() * 360f, 0f);
            m.setRole((MercenaryRole) c[0]);
            m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
            m.setPost(p.id);
            m.setPatrol(Vec3.atBottomCenterOf(at), (int) c[3]);
            if (p.nation() != null) m.makeNation(p.nation(), sl.random);
            if (c.length > 4) m.makeTrader(sl.random);
            sl.addFreshEntity(m);
        }
    }

    // ------------------------------------------------------------------ Freund und Feind

    /** Wer auf einen friedlichen Posten schießt (du oder deine Soldaten), macht ihn zum Feind. */
    @SubscribeEvent
    public static void hurt(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof MercenaryEntity m) || m.postId() == 0 || !(m.level() instanceof ServerLevel sl)) return;
        var src = e.getSource().getEntity();
        if (!(src instanceof Player) && !(src instanceof SoldierEntity)) return;
        provoke(sl, m.postId(), src);
    }

    public static void provoke(ServerLevel sl, int id, @Nullable net.minecraft.world.entity.Entity by) {
        MercPosts m = get(sl);
        Post p = m.byId(id);
        if (p == null || p.hostile) return;
        p.hostile = true;
        p.hostileSince = sl.getGameTime();
        m.setDirty();
        for (MercenaryEntity merc : sl.getEntitiesOfClass(MercenaryEntity.class, new AABB(p.center).inflate(64, 32, 64), x -> x.postId() == id)) {
            merc.stopTrading();
            if (by instanceof net.minecraft.world.entity.LivingEntity le) merc.setTarget(le);
        }
        Player who = by instanceof Player pl ? pl : by instanceof SoldierEntity s && s.owner() instanceof Player o ? o : null;
        if (who != null) who.displayClientMessage(Component.translatable("message.masbw.post.provoked", label(p)), false);
    }

    static void checkCleared(ServerLevel sl, MercPosts m, Post p) {
        if (!sl.isLoaded(p.center)) return;
        boolean any = !sl.getEntitiesOfClass(MercenaryEntity.class, new AABB(p.center).inflate(64, 32, 64),
                x -> x.isAlive() && x.postId() == p.id).isEmpty();
        if (any) return;
        p.cleared = true;
        m.setDirty();
        for (ServerPlayer pl : sl.players())
            if (dist(pl.blockPosition(), p.center) < 128) pl.displayClientMessage(Component.translatable("message.masbw.post.cleared", label(p)), true);
    }

    /** Was die Militärkarte zeigt: entdeckte Posten. */
    public static List<MapMarker> markers(ServerLevel sl) {
        List<MapMarker> out = new ArrayList<>();
        for (Post p : get(sl).posts) {
            if (!p.discovered) continue;
            de.masbw.nation.Nation n = p.nation();
            if (n != null && !p.cleared) {
                // Stützpunkt einer Nation, in ihrer Farbe (Nation im Winkel, +1), auch wenn er gerade feindlich ist
                out.add(new MapMarker(MapMarker.Kind.TRADE_POST, p.center.getX(), p.center.getZ(), n.ordinal() + 1,
                        "map.masbw.nation_post_" + n.id() + "|" + p.name));
                continue;
            }
            MapMarker.Kind k = p.cleared ? MapMarker.Kind.CAMP_CLEARED : p.hostile ? MapMarker.Kind.CAMP : MapMarker.Kind.TRADE_POST;
            out.add(new MapMarker(k, p.center.getX(), p.center.getZ(), 0f, p.name));
        }
        return out;
    }

    // ------------------------------------------------------------------ Hilfen

    /** Lokal (Tor im Norden) nach Welt, um die Drehung des Postens gedreht. */
    static BlockPos at(Post p, int lx, int dy, int lz) {
        int x = lx, z = lz;
        for (int i = 0; i < p.rot; i++) {
            int t = x;
            x = -z;
            z = t;
        }
        return p.center.offset(x, dy, z);
    }

    static Direction face(Post p, Direction d) {
        for (int i = 0; i < p.rot; i++) d = d.getClockWise();
        return d;
    }

    static void set(ServerLevel sl, Post p, int lx, int dy, int lz, BlockState s) {
        sl.setBlock(at(p, lx, dy, lz), s, 2);
    }

    static BlockState block(String id, BlockState fallback) {
        var b = ForgeRegistries.BLOCKS.getValue(net.minecraft.resources.ResourceLocation.tryParse(id));
        return b == null || b == Blocks.AIR ? fallback : b.defaultBlockState();
    }
}
