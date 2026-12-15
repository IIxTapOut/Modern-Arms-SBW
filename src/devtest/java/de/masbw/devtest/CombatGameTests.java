package de.masbw.devtest;

import com.tacz.guns.api.item.IGun;
import de.masbw.MaSbw;
import de.masbw.combat.TaczGuns;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import de.masbw.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Soldaten und Söldner mit SBW-Waffen: ausgerüstet, schießen, treffen, keine Kugeln in die eigenen Leute. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class CombatGameTests {
    private static final String RANGE = "range";

    /** Der Boden an dieser Stelle der Teststrecke: die erste freie Stelle über festem Block. */
    static Vec3 at(GameTestHelper h, int x, int z) {
        BlockPos p = h.absolutePos(new BlockPos(x, -2, z));
        var level = h.getLevel();
        for (int i = 0; i < 8; i++, p = p.above()) {
            if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()
                    && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP))
                return Vec3.atBottomCenterOf(p);
        }
        return Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 1, z)));
    }

    /** Jede Rolle bekommt eine TaCZ-Waffe mit vollem Magazin und Reserve. */
    @GameTest(template = RANGE, timeoutTicks = 20)
    public static void soldiersAreArmed(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        for (SoldierRole r : SoldierRole.values()) {
            SoldierEntity s = SoldierEntity.create(sl, r, at(h, 4, 6), null);
            ItemStack gun = s.getMainHandItem();
            h.assertTrue(TaczGuns.isGun(gun), r + " trägt eine TaCZ-Waffe, nicht " + gun);
            IGun g = IGun.getIGunOrNull(gun);
            h.assertTrue(g.getCurrentAmmoCount(gun) > 0, r + ": Magazin geladen (" + g.getCurrentAmmoCount(gun) + ")");
            h.assertTrue(g.getDummyAmmoAmount(gun) > 0, r + ": Reserve dabei");
            s.discard();
        }
        h.succeed();
    }

    /** Ein frischer Söldner trägt eine abgeschwächte TaCZ-Waffe; fallen gelassen ist sie wieder eine normale. */
    @GameTest(template = RANGE, timeoutTicks = 20)
    public static void mercenaryArmed(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        for (int i = 0; i < 8; i++) {
            MercenaryEntity m = ModRegistry.MERCENARY.get().create(sl);
            Vec3 p = at(h, 4, 6);
            m.moveTo(p.x, p.y, p.z);
            m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(p)), MobSpawnType.NATURAL, null, null);
            ItemStack gun = m.getMainHandItem();
            h.assertTrue(TaczGuns.isGun(gun), m.role() + " trägt eine TaCZ-Waffe, nicht " + gun);
            h.assertTrue(TaczGuns.damageFactor(gun) < 1f, "Söldnerwaffe abgeschwächt: " + TaczGuns.damageFactor(gun));
            ItemStack dropped = TaczGuns.forDrop(gun);
            h.assertTrue(TaczGuns.damageFactor(dropped) == 1f && !IGun.getIGunOrNull(dropped).useDummyAmmo(dropped),
                    "fallen gelassen: normale Waffe ohne Reserve");
            m.discard();
        }
        h.succeed();
    }

    /** Ein Schütze bekämpft einen Zombie mit seiner TaCZ-Waffe – Schuss, Treffer, Nachladen laufen über TaCZ. */
    @GameTest(template = RANGE, timeoutTicks = 400, batch = "zombie")
    public static void soldierShootsZombie(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        SoldierEntity s = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, at(h, 4, 1), UUID.randomUUID());
        Zombie z = EntityType.HUSK.create(sl); // Wüstenzombie: verbrennt nicht in der Sonne
        Vec3 p = at(h, 4, 11);
        z.moveTo(p.x, p.y, p.z, 180f, 0f);
        z.setPersistenceRequired();
        z.setNoAi(true);
        sl.addFreshEntity(z);
        s.setTarget(z);
        int[] shots = {0}, last = {ammo(s)};
        h.onEachTick(() -> {
            int a = ammo(s);
            if (a < last[0]) shots[0] += last[0] - a;
            last[0] = a;
        });
        h.succeedWhen(() -> {
            h.assertTrue(shots[0] > 0, "der Soldat hat geschossen (Ziel " + s.getTarget() + ")");
            h.assertTrue(!z.isAlive() || z.getHealth() < z.getMaxHealth(), "der Zombie wurde getroffen (" + shots[0] + " Schuss)");
        });
    }

    private static int ammo(SoldierEntity s) {
        ItemStack st = s.getMainHandItem();
        IGun g = IGun.getIGunOrNull(st);
        return g == null ? 0 : g.getCurrentAmmoCount(st) + (g.hasBulletInBarrel(st) ? 1 : 0);
    }

    /**
     * Ein Soldat erledigt einen Söldner (der auf ihn losgeht): einen einfachen Schützen mit seiner zufälligen Waffe (die
     * schwer gepanzerten MG-Söldner sind nicht Gegenstand dieses Tests).
     */
    @GameTest(template = RANGE, timeoutTicks = 1400, batch = "mercenary")
    public static void soldierBeatsMercenary(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        SoldierEntity s = SoldierEntity.create(sl, SoldierRole.MACHINE_GUNNER, at(h, 4, 1), UUID.randomUUID());
        MercenaryEntity m = ModRegistry.MERCENARY.get().create(sl);
        Vec3 p = at(h, 4, 11);
        m.moveTo(p.x, p.y, p.z, 180f, 0f);
        m.setRole(de.masbw.entity.MercenaryRole.RIFLEMAN);
        m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(p)), MobSpawnType.MOB_SUMMONED, null, null);
        sl.addFreshEntity(m);
        // erst beide Waffen ziehen (TaCZ: MG gut eine Sekunde), dann kämpfen
        s.setNoAi(true);
        m.setNoAi(true);
        boolean[] go = {false};
        int[] shots = {0}, last = {ammo(s)}, hits = {0};
        float[] hp = {m.getHealth()};
        String[] who = {"-"};
        long[] lastTick = {System.nanoTime()};
        // Auswertung für die Fehlermeldung: Ticks ohne Sicht, beim Nachladen, nicht schussbereit, geduckt; Abstand
        int[] diag = new int[5];
        double[] dist = {0, 0};
        h.onEachTick(() -> {
            // in Echtzeit: Der Testserver tickt viel schneller als 20 je Sekunde, TaCZ rechnet Zieh- und Schusspausen
            // aber in echten Millisekunden; sonst schießen die Waffen je Tick zehnmal seltener als im Spiel
            long wait = 50_000_000L - (System.nanoTime() - lastTick[0]);
            if (wait > 0) try {
                Thread.sleep(wait / 1_000_000L, (int) (wait % 1_000_000L));
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            lastTick[0] = System.nanoTime();
            if (!go[0]) {
                if (!de.masbw.combat.TaczGuns.ready(s) | !de.masbw.combat.TaczGuns.ready(m)) return;
                go[0] = true;
                s.setNoAi(false);
                m.setNoAi(false);
                s.setTarget(m);
                m.setTarget(s);
                last[0] = ammo(s);
            }
            diag[0]++;
            if (!s.getSensing().hasLineOfSight(m)) diag[1]++;
            if (de.masbw.combat.TaczGuns.reloading(s)) diag[2]++;
            if (!de.masbw.combat.TaczGuns.ready(s)) diag[3]++;
            if (s.getPose() == net.minecraft.world.entity.Pose.CROUCHING) diag[4]++;
            dist[0] += s.distanceTo(m);
            dist[1] = s.distanceTo(m);
            int a = ammo(s);
            if (a < last[0]) shots[0] += last[0] - a;
            last[0] = a;
            if (m.getHealth() < hp[0]) hits[0]++;
            hp[0] = m.getHealth();
            if (s.getLastDamageSource() != null) who[0] = s.getLastDamageSource().getMsgId() + " von " + s.getLastHurtByMob() + " bei " + h.relativePos(s.blockPosition());
        });
        h.succeedWhen(() -> h.assertTrue(!m.isAlive(), "der Söldner fällt (Soldat " + s.getHealth() + " / Söldner " + m.getHealth()
                + ", Söldner " + m.role() + " mit " + de.masbw.combat.TaczGuns.type(m.getMainHandItem()) + ", Soldat " + shots[0]
                + " Schuss, " + hits[0] + " Treffer, zuletzt getroffen: " + who[0] + "; von " + diag[0] + " Ticks ohne Sicht "
                + diag[1] + ", Nachladen " + diag[2] + ", nicht bereit " + diag[3] + ", geduckt " + diag[4] + ", Abstand Mittel "
                + String.format(java.util.Locale.ROOT, "%.1f", dist[0] / Math.max(1, diag[0])) + " zuletzt "
                + String.format(java.util.Locale.ROOT, "%.1f", dist[1]) + ", Soldat bei " + h.relativePos(s.blockPosition())
                + ", Söldner bei " + h.relativePos(m.blockPosition()) + ")"));
    }

    /** Kein Beschuss der eigenen Leute: steht ein Kamerad in der Schusslinie, tritt der Schütze zur Seite und trifft dann. */
    @GameTest(template = RANGE, timeoutTicks = 300, batch = "friends")
    public static void noFriendlyFire(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        UUID side = UUID.randomUUID();
        SoldierEntity shooter = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, at(h, 4, 1), side);
        SoldierEntity buddy = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, at(h, 4, 5), side);
        buddy.setNoAi(true);
        Zombie z = EntityType.HUSK.create(sl); // Wüstenzombie: verbrennt nicht in der Sonne
        Vec3 p = at(h, 4, 11);
        z.moveTo(p.x, p.y, p.z, 180f, 0f);
        z.setNoAi(true);
        sl.addFreshEntity(z);
        shooter.setTarget(z);
        int[] shots = {0}, last = {ammo(shooter)};
        h.onEachTick(() -> {
            h.assertTrue(buddy.getHealth() >= buddy.getMaxHealth(), "der Kamerad in der Schusslinie bleibt unverletzt: " + buddy.getHealth());
            int a = ammo(shooter);
            if (a < last[0]) shots[0] += last[0] - a;
            last[0] = a;
        });
        // erst fertig, wenn an ihm vorbei getroffen wurde
        h.succeedWhen(() -> h.assertTrue(!z.isAlive() || z.getHealth() < z.getMaxHealth(), "der Zombie hinter dem Kameraden wird getroffen ("
                + shots[0] + " Schuss, Schütze bei " + h.relativePos(shooter.blockPosition()) + ", Ziel " + shooter.getTarget() + ")"));
    }
}
