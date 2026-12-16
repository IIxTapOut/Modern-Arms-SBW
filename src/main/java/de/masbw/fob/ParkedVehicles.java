package de.masbw.fob;

import com.atsuishio.superbwarfare.entity.vehicle.base.AutoAimableEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.Config;
import de.masbw.MaSbw;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Geparkte Fahrzeuge schlafen: Ein SBW-Fahrzeug, in dem niemand sitzt, das steht, heil ist und an das kein Spieler
 * näher als {@link #AWAKE} Blöcke herankommt, rechnet nur jeden {@link #EVERY}. Tick. SBW rechnet sonst für jedes
 * abgestellte Fahrzeug in jedem Tick Waffen, Motor und Gelände durch; bei vollem Fuhrpark war das ein Drittel der
 * Rechenzeit. Geschütze (automatisch zielende Fahrzeuge wie das HPJ-11) bleiben immer wach.
 *
 * <p>Forge überspringt den Tick eines Objekts, dessen {@code canUpdate} aus ist. Das Addon schaltet es nur innerhalb des
 * Welt-Ticks aus und am Ende wieder an, so wird es nie mit „aus“ gespeichert; beim Laden wird es zur Sicherheit
 * eingeschaltet. Server und Client machen es je für sich.
 */
@Mod.EventBusSubscriber(modid = MaSbw.MODID)
public final class ParkedVehicles {
    private ParkedVehicles() {}

    public static final int EVERY = 4;
    public static final double AWAKE = 16;

    private static final Map<Level, Set<VehicleEntity>> VEHICLES = new WeakHashMap<>();
    private static final Map<Level, Set<VehicleEntity>> SLEEPING = new WeakHashMap<>();

    private static Set<VehicleEntity> set(Map<Level, Set<VehicleEntity>> m, Level l) {
        return m.computeIfAbsent(l, k -> Collections.newSetFromMap(new WeakHashMap<>()));
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof VehicleEntity v && !(v instanceof AutoAimableEntity)) {
            v.canUpdate(true);
            set(VEHICLES, e.getLevel()).add(v);
        }
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent e) {
        if (e.getEntity() instanceof VehicleEntity v) {
            v.canUpdate(true);
            set(VEHICLES, e.getLevel()).remove(v);
            set(SLEEPING, e.getLevel()).remove(v);
        }
    }

    /** Darf dieses Fahrzeug jetzt schlafen? */
    public static boolean parked(VehicleEntity v) {
        if (v.isRemoved() || v.isVehicle() || v.isPassenger() || v.getHealth() <= 0) return false;
        // Auf dem Client bewegt der Server das Fahrzeug; Boden und Tempo kennt dort nur der Server
        if (!v.level().isClientSide && (!v.onGround() || v.getDeltaMovement().lengthSqr() > 1e-4)) return false;
        if (v.isOnFire() || v.engineRunning()) return false;
        for (Player p : v.level().players()) if (!p.isSpectator() && p.distanceToSqr(v) < AWAKE * AWAKE) return false;
        return true;
    }

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent e) {
        // Der Client tickt seine Objekte außerhalb dieses Ereignisses: dort übernimmt ParkedVehiclesClient
        if (e.level.isClientSide) return;
        if (e.phase == TickEvent.Phase.START) sleep(e.level);
        else wake(e.level);
    }

    /** Vor dem Tick der Objekte: geparkte Fahrzeuge, die diesmal nicht dran sind, schlafen legen. */
    public static void sleep(Level level) {
        if (!Config.PARKED_VEHICLES.get()) return;
        Set<VehicleEntity> sleeping = set(SLEEPING, level);
        long t = level.getGameTime();
        for (VehicleEntity v : set(VEHICLES, level)) {
            if ((t + v.getId()) % EVERY == 0 || !parked(v)) continue;
            v.canUpdate(false);
            sleeping.add(v);
        }
    }

    /** Nach dem Tick: alle wieder wach (so wird nie ein schlafendes gespeichert). */
    public static void wake(Level level) {
        Set<VehicleEntity> sleeping = set(SLEEPING, level);
        for (VehicleEntity v : sleeping) v.canUpdate(true);
        sleeping.clear();
    }

    /** Für Tests: schläft dieses Fahrzeug im laufenden Tick? */
    public static boolean asleep(Entity v) {
        return !v.canUpdate();
    }
}
