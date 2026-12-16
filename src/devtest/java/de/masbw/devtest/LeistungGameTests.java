package de.masbw.devtest;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.MaSbw;
import de.masbw.fob.ParkedVehicles;
import de.masbw.fob.SbwVehicles;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Leistung: geparkte Fahrzeuge schlafen, wachen aber auf, wenn jemand einsteigt, und werden nie schlafend gespeichert. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class LeistungGameTests {

    @GameTest(template = "range", timeoutTicks = 200, batch = "leistung")
    public static void parkedVehiclesSleep(GameTestHelper h) {
        var sl = h.getLevel();
        var type = SbwVehicles.type("vvp:gaz_tigr");
        h.assertTrue(type != null, "Tigr da");
        VehicleEntity v = (VehicleEntity) type.create(sl);
        Vec3 at = CombatGameTests.at(h, 8, 8);
        v.moveTo(at.x, at.y, at.z, 0, 0);
        sl.addFreshEntity(v);
        int[] before = new int[1];
        h.runAfterDelay(60, () -> {
            h.assertTrue(ParkedVehicles.parked(v), "steht still und leer: geparkt (Bewegung " + v.getDeltaMovement() + ", Boden " + v.onGround() + ")");
            h.assertTrue(v.canUpdate(), "zwischen den Ticks immer wach (so wird es gespeichert)");
            before[0] = v.tickCount;
        });
        h.runAfterDelay(100, () -> {
            var tag = v.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            h.assertTrue(!tag.contains("CanUpdate") || tag.getBoolean("CanUpdate"), "nie schlafend gespeichert");
            var soldier = de.masbw.entity.SoldierEntity.create(sl, de.masbw.entity.SoldierRole.RIFLEMAN, at.add(2, 0, 0), java.util.UUID.randomUUID());
            soldier.startRiding(v, true);
            h.assertTrue(!ParkedVehicles.parked(v), "mit Besatzung wach");
            soldier.discard();
            v.discard();
            h.succeed();
        });
    }
}
