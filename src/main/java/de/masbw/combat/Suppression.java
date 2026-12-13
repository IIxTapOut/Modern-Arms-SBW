package de.masbw.combat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Niederhalten für unsere Kämpfer: Kugeln, die dicht neben ihnen einschlagen oder sie treffen, drücken sie in die
 * Hocke und machen ihre Hand unruhiger. Gezählt werden Einschläge (SBW meldet jeden Treffer, siehe {@link CombatEvents});
 * jede Stufe hält ein paar Sekunden und baut sich dann ab.
 */
public final class Suppression {
    private Suppression() {}

    /** Bis so weit neben einem Kämpfer zählt ein Einschlag als Beinahetreffer. */
    public static final double RADIUS = 2.5;
    public static final int MAX_LEVEL = 4;
    /** Ticks, die eine Stufe anhält. */
    public static final int HOLD = 60;
    /** Streuung je Stufe. */
    public static final float SPREAD_PER_LEVEL = 0.3f;

    private record State(int level, long until) {}

    private static final Map<LivingEntity, State> STATE = new WeakHashMap<>();

    public static void hit(LivingEntity e) {
        long now = e.level().getGameTime();
        State s = STATE.get(e);
        int lvl = s == null || s.until < now ? 0 : s.level;
        STATE.put(e, new State(Math.min(MAX_LEVEL, lvl + 1), now + HOLD));
    }

    /** -1: nicht niedergehalten, sonst Stufe 0 bis 3. */
    public static int level(LivingEntity e) {
        State s = STATE.get(e);
        if (s == null) return -1;
        long now = e.level().getGameTime();
        if (s.until < now) {
            STATE.remove(e);
            return -1;
        }
        // jede volle Haltezeit ohne neuen Einschlag eine Stufe weniger
        return Math.max(0, s.level - 1);
    }

    public static float spreadFactor(PathfinderMob m) {
        int l = level(m);
        return l < 0 ? 1f : 1f + SPREAD_PER_LEVEL * (l + 1);
    }
}
