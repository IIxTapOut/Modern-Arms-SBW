package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import de.masbw.fob.MercPosts;
import de.masbw.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Söldnerposten: Lager, Händler, friedlich bis zum ersten Schuss, Banditen feindlich, Entstehen im Land. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class MercPostGameTests {
    private static final String RANGE = "range";

    /** Ein Platz abseits der anderen Tests, die Chunks fest geladen (damit die Söldner denken). */
    private static BlockPos place(GameTestHelper h, int dx, boolean force) {
        ServerLevel sl = h.getLevel();
        BlockPos c = h.absolutePos(new BlockPos(4, 1, 6)).offset(dx, 0, -3000);
        for (int x = -3; x <= 3; x++)
            for (int z = -3; z <= 3; z++) sl.setChunkForced((c.getX() >> 4) + x, (c.getZ() >> 4) + z, force);
        return c;
    }

    private static List<MercenaryEntity> crew(ServerLevel sl, MercPosts.Post p) {
        return sl.getEntitiesOfClass(MercenaryEntity.class, new AABB(p.center).inflate(40, 20, 40), m -> m.postId() == p.id);
    }

    private static void cleanup(ServerLevel sl, MercPosts.Post p) {
        crew(sl, p).forEach(MercenaryEntity::discard);
        MercPosts.forget(sl, p);
    }

    /** Ein Handelsposten: HESCO-Wall, Drachenzähne vor dem Tor, Händler mit Angeboten, fünf Mann, alle friedlich. */
    @GameTest(template = RANGE, timeoutTicks = 60, batch = "post_trade")
    public static void tradePostStands(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos c = place(h, 0, true);
        h.runAtTickTime(30, () -> trade(h, sl, c));
    }

    private static void trade(GameTestHelper h, ServerLevel sl, BlockPos c) {
        MercPosts.Post p = MercPosts.buildHere(sl, c, false);
        try {
            int hesco = 0, teeth = 0;
            for (BlockPos b : BlockPos.betweenClosed(p.center.offset(-20, 0, -20), p.center.offset(20, 2, 20))) {
                var st = sl.getBlockState(b);
                if (st.is(ModBlocks.HESCO_BARRIER.get())) hesco++;
                if (BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString().equals("superbwarfare:dragon_teeth")) teeth++;
            }
            h.assertTrue(hesco > 120, "HESCO-Wall: " + hesco);
            h.assertTrue(teeth >= 10, "Drachenzähne vor dem Tor: " + teeth);
            List<MercenaryEntity> crew = crew(sl, p);
            h.assertTrue(crew.size() == 5, "fünf Mann: " + crew.size() + " " + crew.stream().map(m -> m.role() + "@" + m.blockPosition().toShortString()).toList() + " c=" + p.center.toShortString());
            MercenaryEntity trader = crew.stream().filter(MercenaryEntity::trader).findFirst().orElse(null);
            h.assertTrue(trader != null && trader.neutral(), "ein friedlicher Händler");
            var offers = trader.getOffers();
            h.assertTrue(offers.size() >= 10, "Angebote: " + offers.size());
            h.assertTrue(offers.stream().anyMatch(o -> o.getCostA().is(Items.EMERALD)), "verkauft gegen Smaragde");
            h.assertTrue(offers.stream().anyMatch(o -> o.getCostA().is(Items.ROTTEN_FLESH) && o.getResult().is(Items.EMERALD)),
                    "kauft Zombiefleisch");
        } finally {
            cleanup(sl, p);
            place(h, 0, false);
        }
        h.succeed();
    }

    /** Friedlich: ein Soldat daneben, keiner greift den anderen an. Ein Schuss von dir macht den Posten feindlich. */
    @GameTest(template = RANGE, timeoutTicks = 170, batch = "post_peace")
    public static void peacefulUntilProvoked(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos c = place(h, 400, true);
        MercPosts.Post[] post = new MercPosts.Post[1];
        SoldierEntity[] sol = new SoldierEntity[1];
        h.runAtTickTime(30, () -> {
            post[0] = MercPosts.buildHere(sl, c, false);
            sol[0] = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, Vec3.atBottomCenterOf(post[0].center.offset(2, 0, -2)), UUID.randomUUID());
        });
        h.runAtTickTime(130, () -> {
            MercPosts.Post p = post[0];
            SoldierEntity s = sol[0];
            try {
                for (MercenaryEntity m : crew(sl, p))
                    h.assertTrue(m.getTarget() != s, "der Söldner greift den Soldaten nicht an");
                h.assertFalse(s.getTarget() instanceof MercenaryEntity, "der Soldat greift den Posten nicht an: " + s.getTarget());
                var fp = net.minecraftforge.common.util.FakePlayerFactory.get(sl, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Schütze"));
                MercenaryEntity victim = crew(sl, p).get(0);
                victim.hurt(sl.damageSources().playerAttack(fp), 1f);
                h.assertTrue(p.hostile && !victim.neutral(), "nach dem Schuss feindlich");
            } finally {
                s.discard();
                cleanup(sl, p);
                place(h, 400, false);
            }
            h.succeed();
        });
    }

    /** Ein Banditenlager ist feindlich: seine Leute nehmen einen Soldaten in der Nähe ins Visier. */
    @GameTest(template = RANGE, timeoutTicks = 240, batch = "post_bandits")
    public static void banditsAttack(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos c = place(h, 800, true);
        h.runAtTickTime(30, () -> bandits(h, sl, c));
    }

    private static void bandits(GameTestHelper h, ServerLevel sl, BlockPos c) {
        MercPosts.Post p = MercPosts.buildHere(sl, c, true);
        int n = crew(sl, p).size();
        h.assertTrue(n >= 6 && n <= 7, "sechs bis sieben Banditen: " + n);
        SoldierEntity s = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, Vec3.atBottomCenterOf(p.center.offset(4, 0, 0)), UUID.randomUUID());
        s.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        s.setHealth(1000); // unverwundbar ginge nicht: Unverwundbare sieht niemand als Gegner
        h.succeedWhen(() -> {
            List<MercenaryEntity> crew = crew(sl, p);
            h.assertTrue(crew.stream().noneMatch(MercenaryEntity::neutral), "feindlich");
            h.assertTrue(crew.stream().anyMatch(m -> m.getTarget() == s), "sie greifen den Soldaten an: "
                    + crew.stream().map(m -> m.role() + "->" + m.getTarget() + " ai=" + !m.isNoAi() + " d=" + (int) m.distanceTo(s)).toList()
                    + " soldat " + s.isAlive() + " " + s.blockPosition().toShortString());
            s.discard();
            cleanup(sl, p);
            place(h, 800, false);
        });
    }

    /** Posten entstehen 250 bis 600 Blöcke vom Spieler, nicht doppelt in derselben Gegend. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "post_plan")
    public static void postsAppearInTheLand(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 1, 6)).offset(20000, 0, 20000);
        MercPosts m = MercPosts.get(sl);
        int before = m.posts.size();
        MercPosts.Post made;
        try {
            for (int i = 0; i < 10 && m.posts.size() == before; i++) de.masbw.devtest.Access.planPost(sl, at);
            h.assertTrue(m.posts.size() == before + 1, "ein Posten geplant");
            made = m.posts.get(m.posts.size() - 1);
            double d = Math.hypot(made.center.getX() - at.getX(), made.center.getZ() - at.getZ());
            h.assertTrue(d >= 250 && d <= 600, "Abstand " + d);
            h.assertFalse(made.built, "gebaut wird erst, wenn jemand näher kommt");
            for (int i = 0; i < 30; i++) de.masbw.devtest.Access.planPost(sl, at);
            List<MercPosts.Post> mine = m.posts.subList(before, m.posts.size());
            h.assertTrue(mine.size() <= 2, "höchstens zwei in der Gegend: " + mine.size());
            if (mine.size() == 2) {
                double apart = Math.hypot(mine.get(0).center.getX() - mine.get(1).center.getX(), mine.get(0).center.getZ() - mine.get(1).center.getZ());
                h.assertTrue(apart >= 500, "500 Blöcke auseinander: " + apart);
            }
        } finally {
            while (m.posts.size() > before) m.posts.remove(m.posts.size() - 1);
        }
        h.succeed();
    }

    /** Stacheldraht verletzt, wer hindurchläuft (früher stürzte der Server dabei ab: Schadensart fehlte). */
    @GameTest(template = RANGE, timeoutTicks = 60, batch = "post_wire")
    public static void barbedWireHurts(GameTestHelper h) {
        BlockPos w = new BlockPos(4, 1, 6);
        h.setBlock(w, ModBlocks.BARBED_WIRE.get());
        var husk = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK, w);
        float hp = husk.getHealth();
        h.succeedWhen(() -> {
            h.assertTrue(husk.getHealth() < hp, "der Draht sticht");
            husk.discard();
        });
    }
}
