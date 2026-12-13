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
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof Zombie z) || !Config.ZOMBIES_VS_ALL.get()) return;
        // gleiche Stufe wie Dorfbewohner (3): Spieler (2) bleiben das liebste Ziel
        z.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(z, SoldierEntity.class, true));
        z.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(z, MercenaryEntity.class, true));
    }
}
