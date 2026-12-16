package de.masbw.soldier;

import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Springt der Spieler weit (Teleport-Befehl, Wegpunkt der Minikarte, Enderperle, Dimensionswechsel), kommen die
 * Soldaten mit, die ihm folgen und in der Nähe der alten Stelle waren: Dort entladen sich sonst die Chunks, und sie
 * bleiben stehen, wo sie waren.
 */
@Mod.EventBusSubscriber(modid = MaSbw.MODID)
public final class TruppNachziehen {
    private TruppNachziehen() {}

    /** Ab so viel Blöcken in einem Tick gilt es als Sprung; wer so nah an der alten Stelle war, kommt mit. */
    public static final double JUMP = 32, RADIUS = 48;

    private record Last(ServerLevel level, Vec3 pos) {}

    private static final Map<UUID, Last> LAST = new HashMap<>();

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p instanceof net.minecraftforge.common.util.FakePlayer) return;
        Last last = LAST.put(p.getUUID(), new Last(p.serverLevel(), p.position()));
        if (last == null || p.isSpectator()) return;
        boolean jumped = last.level() != p.serverLevel() || last.pos().distanceToSqr(p.position()) > JUMP * JUMP;
        if (!jumped || p.isPassenger() && last.level() == p.serverLevel()) return;
        bring(p, last.level(), last.pos());
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        LAST.remove(e.getEntity().getUUID());
    }

    /** Die folgenden Soldaten des Spielers um die alte Stelle zu ihm holen. Gibt zurück, wie viele kamen. */
    public static int bring(ServerPlayer p, ServerLevel from, Vec3 at) {
        int n = 0;
        for (SoldierEntity s : from.getEntitiesOfClass(SoldierEntity.class, new AABB(at, at).inflate(RADIUS),
                s -> p.getUUID().equals(s.getOwnerUUID()) && s.order() == SoldierEntity.Order.FOLLOW && s.isAlive()))
            if (s.bringTo(p)) n++;
        return n;
    }
}
