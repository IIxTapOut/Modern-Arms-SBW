package de.masbw.world;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.SoldierEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Zombies gegen alle: Zombies (auch Wüstenzombies, Ertrunkene, Zombiedorfbewohner und die Hordenzombies von The Hordes,
 * die alle Zombies sind) greifen neben Spielern und Dorfbewohnern auch Soldaten und Söldner an. Soldaten bekämpfen
 * Monster ohnehin; Söldner wehren sich gegen Zombies und verteidigen ihre Lager (siehe {@link MercenaryEntity}).
 * Abschaltbar in den Einstellungen (wirkt auf neu geladene Zombies).
 */
@Mod.EventBusSubscriber(modid = MaSbw.MODID)
public final class ZombieWar {
    private ZombieWar() {}

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof Zombie z)) return;
        // keine Baby-Zombies (einstellbar): erwachsen machen, auch die schon gespeicherten; das Huhn darunter bleibt allein
        if (z.isBaby() && !Config.BABY_ZOMBIES.get()) {
            z.setBaby(false);
            if (z.getVehicle() instanceof net.minecraft.world.entity.animal.Chicken) z.stopRiding();
        }
        if (!Config.ZOMBIES_VS_ALL.get()) return;
        // nur einmal je Zombie, auch wenn er die Welt wechselt oder neu dazukommt
        for (var g : z.targetSelector.getAvailableGoals()) if (g.getGoal() instanceof Hunt) return;
        // gleiche Stufe wie Dorfbewohner (3): Spieler (2) bleiben das liebste Ziel
        z.targetSelector.addGoal(3, new Hunt<>(z, SoldierEntity.class));
        z.targetSelector.addGoal(3, new Hunt<>(z, MercenaryEntity.class));
    }

    /** Unser Ziel-Ziel, erkennbar, damit es nicht doppelt dazukommt. */
    static final class Hunt<T extends net.minecraft.world.entity.LivingEntity> extends NearestAttackableTargetGoal<T> {
        Hunt(Zombie z, Class<T> type) {
            super(z, type, true);
        }
    }
}
