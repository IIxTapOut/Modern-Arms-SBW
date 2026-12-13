package de.masbw.fob;

import de.masbw.entity.SoldierEntity;
import de.masbw.registry.ModEntities;
import de.masbw.entity.SoldierRole;
import com.atsuishio.superbwarfare.entity.vehicle.base.AutoAimableEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/**
 * The defence of an outpost, much lighter than the base's: two SBW laser towers (beside the entrance and on the
 * watchtower; they aim on their own, power comes from the base's diesel) and two guards of its own, who do not count
 * against the player's soldiers. No anti-tank, anti-aircraft or
 * close-in defence, no alarm. A destroyed post is put up again after a while, a fallen guard replaced; all of it only
 * while the outpost works (its radio stands) and only round outposts somebody is near (loaded).
 */
public final class OutpostGarrison {
    private OutpostGarrison() {}

    /** Ticks between two looks at the garrisons. */
    public static final int CHECK = 100;
    /** How far the outposts' MG posts reach (the base's reach 100). */
    public static final double RANGE = 60;
    /** Ticks before a destroyed post is put up again, before a fallen guard is replaced. */
    public static final int POST_REBUILD = 6000, GUARD_REPLACE = 3600;
    /** A guard this far from his post walks back; stuck or far off for this many looks, he is put back on it. */
    private static final double OFF_POST = 1.5;

    /** One look at every loaded outpost that works: posts up, guards there. Returns whether anything changed. */
    public static boolean tick(ServerLevel level, Outposts.Data d, long now) {
        boolean changed = false;
        for (Outposts.Outpost o : d.list) {
            if (!o.works() || !loaded(level, o)) continue;
            changed |= posts(level, o, now);
            changed |= guards(level, o, now);
        }
        return changed;
    }

    /** The outpost's ground and its entities are loaded (else a garrison would be put up twice). */
    public static boolean loaded(ServerLevel level, Outposts.Outpost o) {
        for (BlockPos p : new BlockPos[]{o.centre(), o.world(0, 0, 0), o.world(Outposts.OW - 1, 0, Outposts.OD - 1),
                o.world(0, 0, Outposts.OD - 1), o.world(Outposts.OW - 1, 0, 0)})
            if (!level.isLoaded(p) || !level.areEntitiesLoaded(ChunkPos.asLong(p))) return false;
        return true;
    }

    // ------------------------------------------------------------------ the MG posts

    public static Vec3 postAt(Outposts.Outpost o, int i) {
        double[] m = Outposts.MG[i];
        return o.worldVec(m[0], m[1], m[2]);
    }

    @Nullable
    public static AutoAimableEntity post(ServerLevel level, Outposts.Outpost o, int i) {
        AutoAimableEntity t = FobDefense.standing(level, BlockPos.containing(postAt(o, i)), FobDefense.Role.MG);
        return t == null || t.isWreck() ? null : t;
    }

    /** How many of the posts stand. */
    public static int postsUp(ServerLevel level, Outposts.Outpost o) {
        int n = 0;
        for (int i = 0; i < Outposts.MG.length; i++) if (!level.isLoaded(BlockPos.containing(postAt(o, i))) || post(level, o, i) != null) n++;
        return n;
    }

    private static boolean posts(ServerLevel level, Outposts.Outpost o, long now) {
        boolean changed = false;
        for (int i = 0; i < Outposts.MG.length; i++) {
            AutoAimableEntity up = post(level, o, i);
            if (up != null) {
                // Besitzer, Strom und Bereitschaft wie in der Basis (Strom aus dem Diesel der Basis)
                if (o.owner != null && !o.owner.equals(up.getOwnerUUID())) up.setOwnerUUID(o.owner);
                if (!up.getActive()) up.setActive(true);
                if (up.getEnergy() < up.getMaxEnergy()) {
                    double litres = (up.getMaxEnergy() - up.getEnergy()) / FobPower.FE_PER_LITRE;
                    double got = FobFuel.needed() ? FobFuel.take(level, litres) : litres;
                    up.setEnergy(Math.min(up.getMaxEnergy(), up.getEnergy() + (int) (got * FobPower.FE_PER_LITRE)));
                }
                if (o.postMissing[i] != 0) {
                    o.postMissing[i] = 0;
                    changed = true;
                }
                continue;
            }
            boolean first = (o.postsPut & 1 << i) == 0;
            if (!first) {
                if (o.postMissing[i] == 0) {
                    o.postMissing[i] = now;
                    changed = true;
                }
                if (now - o.postMissing[i] < POST_REBUILD) continue;
            }
            AutoAimableEntity wreck = FobDefense.standing(level, BlockPos.containing(postAt(o, i)), FobDefense.Role.MG);
            if (wreck != null) wreck.discard();
            if (spawnPost(level, o, i) == null) continue;
            if (!first) tell(level, o, Component.translatable("message.masbw.outpost.post_rebuilt", o.name()).withStyle(ChatFormatting.GREEN));
            o.postsPut |= 1 << i;
            o.postMissing[i] = 0;
            changed = true;
        }
        return changed;
    }

    @Nullable
    static AutoAimableEntity spawnPost(ServerLevel level, Outposts.Outpost o, int i) {
        if (!(FobDefense.Role.MG.type().create(level) instanceof AutoAimableEntity v)) return null;
        double[] m = Outposts.MG[i];
        Vec3 at = postAt(o, i);
        v.moveTo(at.x, at.y, at.z, o.yaw(m[3], m[4]), 0f);
        v.getPersistentData().putBoolean("masbw_post", true);
        if (o.owner != null) v.setOwnerUUID(o.owner);
        v.setActive(true);
        v.setEnergy(v.getMaxEnergy());
        level.addFreshEntity(v);
        return v;
    }

    // ------------------------------------------------------------------ the guards

    static String postId(Outposts.Outpost o, int n) {
        return "outpost:" + o.id + ":" + n;
    }

    public static Vec3 guardAt(Outposts.Outpost o, int n) {
        int[] g = Outposts.GUARDS[n];
        return o.worldVec(g[0] + 0.5, g[1], g[2] + 0.5);
    }

    /** The guards of this outpost (alive, round it). */
    public static List<SoldierEntity> garrison(ServerLevel level, Outposts.Outpost o) {
        return level.getEntitiesOfClass(SoldierEntity.class, o.area().inflate(32, 16, 32), s -> s.isAlive() && s.garrison() == o.id);
    }

    private static boolean guards(ServerLevel level, Outposts.Outpost o, long now) {
        List<SoldierEntity> there = garrison(level, o);
        boolean[] manned = new boolean[Outposts.GUARDS.length];
        for (SoldierEntity s : there) {
            String id = s.guardPost();
            int n = -1;
            for (int i = 0; i < manned.length; i++) if (postId(o, i).equals(id)) n = i;
            if (n < 0 || manned[n]) {
                // lost his post (or two on one): the first free one
                for (int i = 0; i < manned.length && n < 0; i++) if (!manned[i]) n = i;
                if (n < 0) continue;
                s.orderGuard(postId(o, n), guardAt(o, n));
            }
            manned[n] = true;
            keepOnPost(s, guardAt(o, n));
        }
        int missing = 0;
        for (boolean m : manned) if (!m) missing++;
        if (missing == 0) {
            if (o.guardsShort != 0) {
                o.guardsShort = 0;
                return true;
            }
            return false;
        }
        if (!o.manned) {
            for (int i = 0; i < manned.length; i++) if (!manned[i]) spawnGuard(level, o, i, guardAt(o, i));
            o.manned = true;
            return true;
        }
        if (o.guardsShort == 0) {
            o.guardsShort = now;
            return true;
        }
        if (now - o.guardsShort < GUARD_REPLACE) return false;
        // a replacement comes out of the barracks and goes to the free post
        for (int i = 0; i < manned.length; i++) {
            if (manned[i]) continue;
            int[] sp = Outposts.SPAWN;
            spawnGuard(level, o, i, o.worldVec(sp[0] + 0.5, sp[1], sp[2] + 0.5));
            tell(level, o, Component.translatable("message.masbw.outpost.guard_replaced", o.name()).withStyle(ChatFormatting.GREEN));
            break;
        }
        o.guardsShort = missing > 1 ? now : 0;
        return true;
    }

    private static void spawnGuard(ServerLevel level, Outposts.Outpost o, int n, Vec3 from) {
        Vec3 post = guardAt(o, n);
        SoldierEntity s = SoldierEntity.garrison(level, o.owner, o.id, SoldierRole.RIFLEMAN, from, o.yaw(0, -1));
        s.orderGuard(postId(o, n), post);
    }

    private static void keepOnPost(SoldierEntity s, Vec3 post) {
        if (s.isPassenger() || s.wounded()) return;
        double d = s.position().distanceTo(post);
        if (d <= OFF_POST) return;
        boolean belowIt = s.position().subtract(post).horizontalDistance() < 4 && Math.abs(s.getY() - post.y) > 1.5;
        if (belowIt || d > 48) {
            s.teleportTo(post.x, post.y, post.z);
            s.getNavigation().stop();
            return;
        }
        if (s.getNavigation().isDone() && s.getTarget() == null) s.getNavigation().moveTo(post.x, post.y, post.z, 1.1);
    }

    /** One of the garrison fell: the owner hears of it. */
    public static void fallen(ServerLevel level, SoldierEntity s) {
        Outposts.Outpost o = Outposts.byId(level, s.garrison());
        if (o == null) return;
        tell(level, o, Component.translatable("message.masbw.outpost.guard_fallen", o.name(), GUARD_REPLACE / 1200)
                .withStyle(ChatFormatting.RED));
    }

    private static void tell(ServerLevel level, Outposts.Outpost o, Component msg) {
        ServerPlayer p = o.owner == null ? null : level.getServer().getPlayerList().getPlayer(o.owner);
        if (p != null) RadioCalls.say(p, msg, msg.getStyle().getColor() != null && msg.getStyle().getColor().equals(
                net.minecraft.network.chat.TextColor.fromLegacyFormat(ChatFormatting.RED)) ? RadioCalls.Kind.CONTACT : RadioCalls.Kind.GOOD);
    }
}
