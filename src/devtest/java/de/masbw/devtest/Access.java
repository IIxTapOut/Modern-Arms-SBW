package de.masbw.devtest;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

/** Zugriff der Tests auf Paket-interne Methoden. */
final class Access {
    private Access() {}

    static BlockPos site(ServerLevel level, BlockPos origin, RandomSource rnd, int min, int max) {
        return de.masbw.fob.Missions.testSite(level, origin, rnd, min, max);
    }

    static void planPost(ServerLevel level, BlockPos at) {
        de.masbw.fob.MercPosts.testPlan(level, at);
    }
}
