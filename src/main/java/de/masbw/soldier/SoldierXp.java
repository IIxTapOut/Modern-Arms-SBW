package de.masbw.soldier;

import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.SoldierEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/**
 * Erfahrung für feste Soldaten: Jeder Gegner, den ein Soldat erledigt, zählt (Zombies und andere Monster 1, Söldner 3).
 * Ab 10 / 30 / 75 / 150 wird er befördert: Gefreiter, Obergefreiter, Unteroffizier, Feldwebel. Jeder Rang gibt 4 Leben
 * mehr und 8 % weniger Streuung.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class SoldierXp {
    private SoldierXp() {}

    @SubscribeEvent
    public static void killed(LivingDeathEvent e) {
        if (e.getEntity().level().isClientSide) return;
        if (!(e.getSource().getEntity() instanceof SoldierEntity s) || !s.regular() || !(e.getEntity() instanceof Enemy)) return;
        s.addKill();
        s.gainXp(e.getEntity() instanceof MercenaryEntity ? 3 : 1);
    }
}
