package de.masbw.world;

import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import de.masbw.Config;
import de.masbw.MaSbw;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Schüsse locken Zombies an: TaCZ spielt den Knall nur bei den Spielern ab, Zombies (auch die von Zombie Awareness)
 * hören ihn nicht. Bei jedem Schuss, höchstens einmal je Sekunde und Schütze, laufen Zombies ohne Ziel im Umkreis von
 * {@link Config#SHOT_ALERT} Blöcken zur Stelle des Schusses. Mit Schalldämpfer ist es ein Viertel.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class ShotAlert {
    private ShotAlert() {}

    private static final Map<UUID, Long> last = new HashMap<>();

    @SubscribeEvent
    public static void fired(GunFireEvent e) {
        if (e.getLogicalSide() != LogicalSide.SERVER) return;
        LivingEntity shooter = e.getShooter();
        if (!(shooter.level() instanceof ServerLevel sl)) return;
        int range = Config.SHOT_ALERT.get();
        if (range <= 0) return;
        long now = sl.getGameTime();
        Long before = last.get(shooter.getUUID());
        if (before != null && now - before < 20) return;
        last.put(shooter.getUUID(), now);
        if (last.size() > 512) last.clear();
        if (suppressed(e.getGunItemStack())) range = Math.max(4, range / 4);
        alert(sl, shooter, range);
    }

    /** Zombies ohne Ziel im Umkreis laufen zum Schützen. Gibt zurück, wie viele losgelaufen sind. */
    public static int alert(ServerLevel sl, LivingEntity shooter, int range) {
        int n = 0;
        for (Zombie z : sl.getEntitiesOfClass(Zombie.class, new AABB(shooter.blockPosition()).inflate(range, 24, range),
                z -> z.getTarget() == null && z.isAlive() && !z.isNoAi())) {
            if (z.distanceToSqr(shooter) > (double) range * range) continue;
            if (z.getNavigation().moveTo(shooter.getX(), shooter.getY(), shooter.getZ(), 1.1)) n++;
        }
        return n;
    }

    static boolean suppressed(ItemStack gun) {
        IGun g = IGun.getIGunOrNull(gun);
        if (g == null) return false;
        return silencer(g.getAttachmentId(gun, AttachmentType.MUZZLE)) || silencer(g.getBuiltInAttachmentId(gun, AttachmentType.MUZZLE));
    }

    private static boolean silencer(ResourceLocation id) {
        return id != null && (id.getPath().contains("silencer") || id.getPath().contains("suppressor"));
    }
}
