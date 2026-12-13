package de.masbw.devtest;

import com.atsuishio.superbwarfare.data.gun.GunData;
import de.masbw.MaSbw;
import de.masbw.combat.SbwGuns;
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
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Soldaten und Söldner mit SBW-Waffen: ausgerüstet, schießen, treffen, keine Kugeln in die eigenen Leute. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class CombatGameTests {
    private static final String RANGE = "range";

    /** Der Boden an dieser Stelle der Teststrecke: die erste freie Stelle über festem Block. */
    private static Vec3 at(GameTestHelper h, int x, int z) {
        BlockPos p = h.absolutePos(new BlockPos(x, -2, z));
        var level = h.getLevel();
        for (int i = 0; i < 8; i++, p = p.above()) {
            if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()
                    && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP))
                return Vec3.atBottomCenterOf(p);
        }
        return Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 1, z)));
    }

    /** Jede Rolle bekommt eine SBW-Waffe mit vollem Magazin und Reserve. */
    @GameTest(template = RANGE, timeoutTicks = 20)
    public static void soldiersAreArmed(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        for (SoldierRole r : SoldierRole.values()) {
            SoldierEntity s = SoldierEntity.create(sl, r, at(h, 4, 6), null);
            ItemStack gun = s.getMainHandItem();
            h.assertTrue(SbwGuns.isGun(gun), r + " trägt eine SBW-Waffe, nicht " + gun);
            GunData d = GunData.from(gun);
            h.assertTrue(d.ammo.get() > 0, r + ": Magazin geladen (" + d.ammo.get() + ")");
            h.assertTrue(d.virtualAmmo.get() > 0, r + ": Reserve dabei");
            s.discard();
        }
        h.succeed();
    }

    /** Ein frischer Söldner trägt eine abgeschwächte SBW-Waffe; fallen gelassen ist sie wieder eine normale. */
    @GameTest(template = RANGE, timeoutTicks = 20)
    public static void mercenaryArmed(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        for (int i = 0; i < 8; i++) {
            MercenaryEntity m = ModRegistry.MERCENARY.get().create(sl);
            Vec3 p = at(h, 4, 6);
            m.moveTo(p.x, p.y, p.z);
            m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(p)), MobSpawnType.NATURAL, null);
            ItemStack gun = m.getMainHandItem();
            h.assertTrue(SbwGuns.isGun(gun), m.role() + " trägt eine SBW-Waffe, nicht " + gun);
            String over = GunData.from(gun).propertyOverrideString.get();
            h.assertTrue(over.contains("Damage"), "Söldnerwaffe abgeschwächt: " + over);
            h.assertTrue(GunData.from(SbwGuns.forDrop(gun)).propertyOverrideString.get().isEmpty(), "fallen gelassen: normale Waffe");
            m.discard();
        }
        h.succeed();
    }

    /** Ein Schütze bekämpft einen Zombie mit seiner SBW-Waffe – Schuss, Treffer, Nachladen laufen über SBW. */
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
        int[] shots = {0}, last = {GunData.from(s.getMainHandItem()).ammo.get()};
        h.onEachTick(() -> {
            int a = GunData.from(s.getMainHandItem()).ammo.get();
            if (a < last[0]) shots[0] += last[0] - a;
            last[0] = a;
        });
        h.succeedWhen(() -> {
            h.assertTrue(shots[0] > 0, "der Soldat hat geschossen (Ziel " + s.getTarget() + ")");
            h.assertTrue(!z.isAlive() || z.getHealth() < z.getMaxHealth(), "der Zombie wurde getroffen (" + shots[0] + " Schuss)");
        });
    }

    /** Ein Soldat erledigt einen Söldner (der auf ihn losgeht). */
    @GameTest(template = RANGE, timeoutTicks = 600, batch = "mercenary")
    public static void soldierBeatsMercenary(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        SoldierEntity s = SoldierEntity.create(sl, SoldierRole.MACHINE_GUNNER, at(h, 4, 1), UUID.randomUUID());
        MercenaryEntity m = ModRegistry.MERCENARY.get().create(sl);
        Vec3 p = at(h, 4, 11);
        m.moveTo(p.x, p.y, p.z, 180f, 0f);
        m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(p)), MobSpawnType.MOB_SUMMONED, null);
        sl.addFreshEntity(m);
        s.setTarget(m);
        m.setTarget(s);
        h.succeedWhen(() -> h.assertTrue(!m.isAlive(), "der Söldner fällt (Soldat " + s.getHealth() + " / Söldner " + m.getHealth() + ")"));
    }

    /** Kugeln fliegen durch Kameraden: ein Soldat schießt durch einen anderen hindurch auf einen Zombie. */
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
        h.onEachTick(() -> h.assertTrue(buddy.getHealth() >= buddy.getMaxHealth(),
                "der Kamerad in der Schusslinie bleibt unverletzt: " + buddy.getHealth()));
        // erst fertig, wenn durch ihn hindurch getroffen wurde
        h.succeedWhen(() -> h.assertTrue(!z.isAlive() || z.getHealth() < z.getMaxHealth(), "der Zombie hinter dem Kameraden wird getroffen"));
    }
}
