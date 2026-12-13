package de.masbw.devtest;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.MaSbw;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

import java.util.Locale;

/** Misst alle SBW-Fahrzeuge (Hitboxen samt Turm und Rohr, Nase nach Süden) und schreibt die Maße ins Log. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class VehicleSizeGameTests {
    @GameTest(template = "range", timeoutTicks = 40, batch = "measure")
    public static void measureSbwVehicles(GameTestHelper h) {
        var sl = h.getLevel();
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 6)));
        StringBuilder out = new StringBuilder("\nSBW-MASSE id breite(x) laenge(z) hoehe vorn hinten\n");
        for (var type : BuiltInRegistries.ENTITY_TYPE) {
            var key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (!key.getNamespace().equals("superbwarfare")) continue;
            Entity e;
            try {
                e = type.create(sl);
            } catch (Exception ex) {
                continue;
            }
            if (!(e instanceof VehicleEntity v)) continue;
            v.moveTo(at.x, at.y, at.z, 0f, 0f);
            try {
                v.updateOBB();
            } catch (Exception ex) {
                // manche brauchen einen Tick in der Welt
            }
            double minX = 0, maxX = 0, minY = 0, maxY = 0, minZ = 0, maxZ = 0;
            boolean any = false;
            for (var obb : v.getOBBs()) {
                for (Vector3d c : obb.getVertices()) {
                    double x = c.x - at.x, y = c.y - at.y, z = c.z - at.z;
                    if (!any) {
                        minX = maxX = x;
                        minY = maxY = y;
                        minZ = maxZ = z;
                        any = true;
                    }
                    minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                    minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);
                }
            }
            var bb = v.getBoundingBox();
            if (!any) {
                minX = bb.minX - at.x; maxX = bb.maxX - at.x; minY = 0; maxY = bb.getYsize(); minZ = bb.minZ - at.z; maxZ = bb.maxZ - at.z;
            }
            out.append(String.format(Locale.ROOT, "SBW-MASSE %s %.1f %.1f %.1f %.1f %.1f %s%n", key.getPath(), maxX - minX, maxZ - minZ,
                    maxY, maxZ, -minZ, any ? "" : "(nur AABB)"));
            v.discard();
        }
        MaSbw.LOG.info(out.toString());
        h.succeed();
    }
}
