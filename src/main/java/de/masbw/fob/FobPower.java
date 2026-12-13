package de.masbw.fob;

import com.atsuishio.superbwarfare.block.entity.ChargingStationBlockEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.AutoAimableEntity;
import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.TickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Strom der Basis für SBW: Aus dem Energiespeicher der Basis (den die Raffinerie füllt) speist die Basis jede
 * SBW-Ladestation auf ihrem Gelände, auch selbst aufgestellte. Die Ladestationen laden,
 * wie in SBW üblich, alles in 8 Blöcken Umkreis: Fahrzeuge, Geschütze, Akkus. Unter jedem Fahrzeugplatz liegt eine im
 * Boden. Dazu hält sie die Energie der SBW-Geschütze der Basis (HPJ-11) voll. Ohne Strom-Pflicht (Einstellung) kostet
 * nichts.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class FobPower {
    public static final int INTERVAL = 20;
    /** FE je Einheit des Basis-Stroms (die Basis zählt in MFE): ein Kampfpanzer lädt 10 MFE. */
    public static final double FE_PER_UNIT = 1_000_000;

    private FobPower() {}

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (e.getServer().getTickCount() % INTERVAL != 11) return;
        ServerLevel level = e.getServer().overworld();
        if (!FobManager.data(level).founded()) return;
        feed(level);
    }

    /** Eine Runde: alle Ladestationen und Geschütze der Basis auffüllen. Gibt den verbrauchten Strom (MFE) zurück (für Tests). */
    public static double feed(ServerLevel level) {
        AABB area = FobManager.area(level);
        double used = 0;
        for (ChargingStationBlockEntity cs : stations(level, area)) {
            IEnergyStorage es = cs.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY).orElse(null);
            if (es == null) continue;
            used += fill(level, es.getMaxEnergyStored() - es.getEnergyStored(), fe -> es.receiveEnergy(fe, false));
            cs.setChanged();
        }
        for (AutoAimableEntity t : level.getEntitiesOfClass(AutoAimableEntity.class, area, t -> t.isAlive() && !t.isWreck()
                && !SoldierEntity.hostileCrew(t, t))) {
            int room = t.getMaxEnergy() - t.getEnergy();
            used += fill(level, room, fe -> {
                t.setEnergy(t.getEnergy() + fe);
                return fe;
            });
        }
        return used;
    }

    /** Füllt bis zu `room` FE nach, bezahlt aus dem Speicher. Gibt die MFE zurück. */
    private static double fill(ServerLevel level, int room, java.util.function.IntUnaryOperator put) {
        if (room <= 0) return 0;
        double litres = room / FE_PER_UNIT;
        double got = FobFuel.needed() ? FobFuel.take(level, litres) : litres;
        if (got <= 0) return 0;
        int fe = (int) Math.min(room, Math.round(got * FE_PER_UNIT));
        put.applyAsInt(fe);
        return FobFuel.needed() ? got : 0;
    }

    /** Die SBW-Ladestationen in einem Gebiet (nur geladenes Land). */
    public static List<ChargingStationBlockEntity> stations(ServerLevel level, AABB area) {
        List<ChargingStationBlockEntity> out = new ArrayList<>();
        int cx0 = (int) Math.floor(area.minX) >> 4, cz0 = (int) Math.floor(area.minZ) >> 4;
        int cx1 = (int) Math.floor(area.maxX) >> 4, cz1 = (int) Math.floor(area.maxZ) >> 4;
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                LevelChunk ch = level.getChunkSource().getChunkNow(cx, cz);
                if (ch == null) continue;
                for (BlockEntity be : ch.getBlockEntities().values())
                    if (be instanceof ChargingStationBlockEntity cs && area.contains(be.getBlockPos().getCenter())) out.add(cs);
            }
        }
        return out;
    }
}
