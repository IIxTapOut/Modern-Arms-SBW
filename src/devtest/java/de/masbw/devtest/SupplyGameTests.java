package de.masbw.devtest;

import com.atsuishio.superbwarfare.block.entity.ChargingStationBlockEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.AutoAimableEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.MaSbw;
import de.masbw.entity.MercTeam;
import de.masbw.entity.MercenaryEntity;
import de.masbw.fob.FobAmmo;
import de.masbw.fob.FobFuel;
import de.masbw.fob.FobManager;
import de.masbw.fob.FobPower;
import de.masbw.fob.FobServices;
import de.masbw.fob.SbwVehicles;
import de.masbw.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Die Versorgung im Zusammenspiel mit SBW: Strom aus Diesel für Ladestationen, Munition für jede Granatsorte, Geschütze. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class SupplyGameTests {
    /** Eine SBW-Ladestation auf dem Gelände der Basis wird aus dem Diesel vollgeladen. */
    @GameTest(template = "range", timeoutTicks = 40, batch = "supply_power")
    public static void baseFeedsChargingStations(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0));
        Object[] old = FobManager.pretendBase(sl, home, home.getY());
        try {
            BlockPos at = new BlockPos(4, 1, 6);
            h.setBlock(at, BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("superbwarfare:charging_station")).defaultBlockState());
            var cs = (ChargingStationBlockEntity) h.getBlockEntity(at);
            h.assertTrue(cs.getEnergyStorage(null).getEnergyStored() == 0, "leer aufgestellt");
            FobFuel.set(sl, 500);
            double litres = FobPower.feed(sl);
            var es = cs.getEnergyStorage(null);
            h.assertTrue(es.getEnergyStored() == es.getMaxEnergyStored(), "voll: " + es.getEnergyStored());
            if (FobFuel.needed())
                h.assertTrue(Math.abs(FobFuel.stock(sl) - (500 - litres)) < 0.01 && litres > 0 && litres < 40,
                        "Diesel verbraucht: " + litres + " Liter");
            MaSbw.LOG.info("Ladestation ({} FE) aus {} Litern Diesel geladen", es.getMaxEnergyStored(), Math.round(litres * 10) / 10.0);
        } finally {
            FobManager.restoreBase(sl, old);
        }
        h.succeed();
    }

    /** Aufmunitionieren legt jede Munitionssorte jeder Waffe in den Laderaum (M1A2: Wuchtgeschoss, Spreng, MG). */
    @GameTest(template = "range", timeoutTicks = 40, batch = "supply_arm")
    public static void everyShellTypeIsLoaded(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        VehicleEntity v = (VehicleEntity) SbwVehicles.type("m_1a_2").create(sl);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 6)));
        v.moveTo(at.x, at.y, at.z);
        sl.addFreshEntity(v);
        h.runAtTickTime(2, () -> {
            FobAmmo.set(sl, 500);
            for (int i = 0; i < 6; i++) FobServices.service(v, List.of("arm"));
            Set<String> got = new HashSet<>();
            for (int i = 0; i < v.getContainerSize(); i++) {
                ItemStack st = v.getItem(i);
                if (!st.isEmpty()) got.add(BuiltInRegistries.ITEM.getKey(st.getItem()).getPath());
            }
            h.assertTrue(got.contains("large_shell_gs") && got.contains("large_shell_he"), "beide Granatsorten: " + got);
            h.assertTrue(got.size() >= 3, "dazu die MG-Munition: " + got);
            if (FobAmmo.needed()) h.assertTrue(FobAmmo.stock(sl) < 500, "aus dem Vorrat bezahlt");
            v.discard();
            h.succeed();
        });
    }

    /**
     * Ein SBW-Laserturm der Basis (Besitzer, Strom) schießt selbst auf einen Söldner im Söldner-Team und auf einen
     * Wüstenzombie; einen eigenen Soldaten lässt er in Ruhe.
     */
    @GameTest(template = "range", timeoutTicks = 400, batch = "supply_tower", skyAccess = true)
    public static void laserTowerShootsMercenaries(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        var owner = net.neoforged.neoforge.common.util.FakePlayerFactory.get(sl, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "basis"));
        Vec3 pa = CombatGameTests.at(h, 1, 1);
        owner.moveTo(pa.x, pa.y, pa.z);
        sl.addNewPlayer(owner);
        AutoAimableEntity t = (AutoAimableEntity) SbwVehicles.type("laser_tower").create(sl);
        Vec3 ta = CombatGameTests.at(h, 4, 1);
        t.moveTo(ta.x, ta.y, ta.z, 0f, 0f);
        t.setOwnerUUID(owner.getUUID());
        t.setActive(true);
        t.setEnergy(t.getMaxEnergy());
        sl.addFreshEntity(t);
        MercenaryEntity m = ModRegistry.MERCENARY.get().create(sl);
        Vec3 ma = CombatGameTests.at(h, 2, 11);
        m.moveTo(ma.x, ma.y, ma.z);
        m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(ma)), MobSpawnType.STRUCTURE, null);
        m.setNoAi(true);
        sl.addFreshEntity(m);
        MercTeam.join(m);
        Husk z = EntityType.HUSK.create(sl);
        Vec3 za = CombatGameTests.at(h, 6, 11);
        z.moveTo(za.x, za.y, za.z);
        z.setNoAi(true);
        sl.addFreshEntity(z);
        var soldier = de.masbw.entity.SoldierEntity.create(sl, de.masbw.entity.SoldierRole.RIFLEMAN, CombatGameTests.at(h, 4, 7), owner.getUUID());
        soldier.setNoAi(true);
        float mh = m.getMaxHealth(), zh = z.getMaxHealth(), sh = soldier.getHealth();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue((!m.isAlive() || m.getHealth() < mh) && (!z.isAlive() || z.getHealth() < zh),
                        "Söldner " + m.getHealth() + "/" + mh + ", Zombie " + z.getHealth() + "/" + zh + ", Energie " + t.getEnergy()))
                .thenExecute(() -> {
                    h.assertTrue(soldier.getHealth() >= sh, "der eigene Soldat bleibt heil: " + soldier.getHealth());
                    for (var e : List.of(t, m, z, soldier)) e.discard();
                    sl.removePlayerImmediately(owner, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                })
                .thenSucceed();
    }
}
