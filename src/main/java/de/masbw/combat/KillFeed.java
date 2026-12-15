package de.masbw.combat;

import com.atsuishio.superbwarfare.api.event.PreKillEvent;
import com.atsuishio.superbwarfare.network.message.receive.LivingGunKillMessage;
import com.atsuishio.superbwarfare.tools.MinecraftUtil;
import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import java.util.ArrayList;
import java.util.List;

/**
 * Die Abschussliste von SBW (oben rechts) zeigt sonst jeden Abschuss mit einer Waffe, an alle Spieler. Mit Basisschützen,
 * Wachen und Söldnern läuft sie voll. Es bleiben: Abschüsse von Spielern und von eigenen Soldaten, die nicht auf Posten
 * stehen; diese sieht nur, wer höchstens {@link #RANGE} Blöcke vom Soldaten entfernt ist.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class KillFeed {
    /** Bis zu dieser Entfernung zum Soldaten erscheint sein Abschuss. */
    public static final double RANGE = 64;

    private KillFeed() {
    }

    @SubscribeEvent
    public static void onKillMessage(PreKillEvent.SendKillMessage e) {
        LivingEntity killer = e.getEntity();
        if (killer instanceof Player) return;
        e.setCanceled(true);
        List<ServerPlayer> to = recipients(killer);
        if (to.isEmpty()) return;
        var key = e.getSource().typeHolder().unwrapKey().orElse(DamageTypes.GENERIC);
        boolean headshot = com.atsuishio.superbwarfare.tools.DamageTypeTool.isHeadshotDamage(e.getSource());
        var msg = new LivingGunKillMessage(killer.getId(), e.getTarget().getId(), headshot, key);
        for (ServerPlayer p : to) MinecraftUtil.sendPacketTo(p, msg);
    }

    /** Wer den Abschuss sieht: bei einem eigenen Soldaten ohne Posten die Spieler in der Nähe, sonst niemand. */
    public static List<ServerPlayer> recipients(LivingEntity killer) {
        List<ServerPlayer> out = new ArrayList<>();
        if (!(killer instanceof SoldierEntity s) || s.onPost() || !(s.level() instanceof ServerLevel sl)) return out;
        for (ServerPlayer p : sl.players())
            if (p.distanceToSqr(s) <= RANGE * RANGE) out.add(p);
        return out;
    }
}
