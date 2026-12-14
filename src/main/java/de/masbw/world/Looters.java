package de.masbw.world;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.MercenaryRole;
import de.masbw.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import java.util.ArrayList;
import java.util.List;

/**
 * Plünderer: andere Überlebende, die in der Stadt nach Beute suchen und auf alles schießen. Selten: Wer in der Stadt
 * ist, trifft im Schnitt etwa alle 6–7 Minuten auf eine Gruppe von 2–3, nie, solange schon welche in 96 Blöcken
 * unterwegs sind. Sie tauchen 36–56 Blöcke entfernt auf, außer Sicht, nicht in der Basis. Waffen und Stärke:
 * {@link MercenaryEntity#makeLooter}.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class Looters {
    private Looters() {}

    /** Prüfung alle 5 Sekunden je Spieler, Chance 1 zu 80: im Schnitt alle 400 s eine Gruppe. */
    static final int INTERVAL = 100, ODDS = 80, NEAR = 96;

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) return;
        if (sl.getGameTime() % INTERVAL != 50 || !Config.LOOTERS.get() || sl.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) return;
        if (!sl.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)) return;
        for (ServerPlayer p : sl.players())
            if (!p.isSpectator() && sl.random.nextInt(ODDS) == 0) spawnGroup(sl, p.blockPosition(), p);
    }

    /** Eine Gruppe um diesen Punkt, wenn er in der Stadt liegt und noch keine da sind. Gibt die Plünderer zurück. */
    public static List<MercenaryEntity> spawnGroup(ServerLevel sl, BlockPos at, ServerPlayer who) {
        List<MercenaryEntity> out = new ArrayList<>();
        if (!Sperrzonen.blocked(sl, at.getX(), at.getZ(), 0)) return out;
        if (!sl.getEntitiesOfClass(MercenaryEntity.class, new AABB(at).inflate(NEAR, 48, NEAR), MercenaryEntity::looter).isEmpty()) return out;
        RandomSource r = sl.random;
        int n = 2 + r.nextInt(2);
        for (int tries = 0; tries < 8 && out.isEmpty(); tries++) {
            double a = r.nextDouble() * Mth.TWO_PI;
            int d = 36 + r.nextInt(21);
            BlockPos base = ZombieSpawns.spot(sl, at.offset((int) (Math.cos(a) * d), 0, (int) (Math.sin(a) * d)), true, r);
            if (base == null || !ZombieSpawns.fits(sl, base, who, at)) continue;
            for (int i = 0; i < n; i++) {
                BlockPos p = i == 0 ? base : ZombieSpawns.spot(sl, base.offset(r.nextInt(5) - 2, 0, r.nextInt(5) - 2), true, r);
                if (p == null || !ZombieSpawns.fits(sl, p, who, at)) continue;
                MercenaryEntity m = ModRegistry.MERCENARY.get().create(sl);
                if (m == null) continue;
                m.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, r.nextFloat() * 360f, 0f);
                m.setRole(MercenaryRole.RIFLEMAN);
                m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(p), MobSpawnType.EVENT, null, null);
                m.makeLooter(r);
                sl.addFreshEntity(m);
                out.add(m);
            }
        }
        return out;
    }
}
