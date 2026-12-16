package de.masbw.devtest;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.MaSbw;
import de.masbw.fob.SbwKits;
import de.masbw.fob.SbwVehicles;
import de.masbw.fob.VehicleDepot;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Das Fahrzeugdepot: Einlagern nimmt das Fahrzeug aus der Welt, Ausrollen bringt es genau so zurück (Hülle, Strom,
 * Bausätze); jeder Typ nur einmal, bis er zerstört ist.
 */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class DepotGameTests {

    @GameTest(template = "range", timeoutTicks = 600, batch = "depot")
    public static void storeKeepsStateAndOncePerType(GameTestHelper h) {
        var sl = h.getLevel();
        VehicleDepot.testClear(sl);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 6)));
        EntityType<?> t = SbwVehicles.type("superbwarfare:bradley");
        VehicleEntity v = (VehicleEntity) t.create(sl);
        v.moveTo(at.x, at.y, at.z);
        sl.addFreshEntity(v);
        VehicleDepot.built(sl, t, v);
        h.runAtTickTime(2, () -> {
            h.assertTrue(VehicleDepot.state(sl, t) == VehicleDepot.State.OUT, "gebaut: steht draußen");
            h.assertFalse(VehicleDepot.mayBuild(sl, t), "ein zweiter Bradley darf nicht gebaut werden");
            SbwKits.fit(v, SbwKits.Kit.APPLIQUE);
            SbwKits.fit(v, SbwKits.Kit.ERA);
            var husk = EntityType.HUSK.create(sl);
            v.hurt(sl.damageSources().explosion(husk, husk), 60f);
            float health = v.getHealth(), max = v.getMaxHealth();
            int energy = Math.max(0, v.getMaxEnergy() / 3);
            v.setEnergy(energy);
            h.assertTrue(health < max, "beschädigt: " + health + " / " + max);
            VehicleDepot.store(sl, v);
            h.assertTrue(v.isRemoved(), "eingelagert: aus der Welt");
            h.assertTrue(VehicleDepot.state(sl, t) == VehicleDepot.State.STORED, "liegt im Depot");
            h.assertFalse(VehicleDepot.mayBuild(sl, t), "auch eingelagert nicht noch einmal baubar");
            h.runAtTickTime(6, () -> {
                VehicleEntity back = VehicleDepot.restore(sl, 0, at.add(0, 0, 2), 90f);
                h.assertTrue(back != null && back.isAlive(), "ausgerollt");
                h.assertTrue(Math.abs(back.getHealth() - health) < 0.5f, "Hülle bleibt: " + back.getHealth() + " statt " + health);
                h.assertTrue(Math.abs(back.getMaxHealth() - max) < 0.5f, "Zusatzpanzerung bleibt: " + back.getMaxHealth() + " statt " + max);
                h.assertTrue(back.getEnergy() == energy, "Strom bleibt: " + back.getEnergy() + " statt " + energy);
                h.assertTrue(SbwKits.has(back, SbwKits.Kit.APPLIQUE) && SbwKits.has(back, SbwKits.Kit.ERA), "Bausätze bleiben");
                h.assertTrue(VehicleDepot.stored(sl).isEmpty(), "Depot wieder leer");
                h.assertTrue(VehicleDepot.state(sl, t) == VehicleDepot.State.OUT, "wieder draußen");
                // zerstört: der Typ ist wieder frei
                var husk2 = EntityType.HUSK.create(sl);
                for (int i = 0; i < 20 && back.isAlive(); i++) back.hurt(sl.damageSources().explosion(husk2, husk2), 5000f);
                h.succeedWhen(() -> {
                    h.assertTrue(VehicleDepot.mayBuild(sl, t), "nach der Zerstörung wieder baubar: " + VehicleDepot.state(sl, t)
                            + ", Wrack noch da: " + !back.isRemoved());
                    VehicleDepot.testClear(sl);
                });
            });
        });
    }
}
