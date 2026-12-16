package de.masbw.world;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.combat.TaczGuns;
import de.masbw.entity.SoldierEntity;
import de.masbw.fob.FobManager;
import de.masbw.fob.SbwSupplies;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/**
 * Was Zombies fallen lassen: mit {@link Config#ZOMBIE_LOOT_CHANCE} (in der Stadt das Anderthalbfache, dazu der Skill
 * „Plünderer“) einen kleinen Fund. Patronen sind einzelne Schuss, wie TaCZ sie zählt (4 bis 10), und passen zur Waffe
 * dessen, der getroffen hat. Nur wenn der Spieler oder ein Soldat den Zombie erlegt; in der Basis nur durch den Spieler
 * selbst, damit die Geschütze keine Beutehaufen vor das Tor legen.
 */
@Mod.EventBusSubscriber(modid = MaSbw.MODID)
public final class ZombieLoot {
    private ZombieLoot() {}

    public static final double CITY_FACTOR = 1.5;

    /** Gewichte: Patronen, kleines Material, Essen, Medkit, Schrott, Smaragd, Granate, Aufsatz (zusammen 100). */
    static final int[] WEIGHTS = {45, 20, 12, 5, 8, 5, 3, 2};

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof Zombie z) || !(z.level() instanceof ServerLevel sl) || !Config.ZOMBIE_LOOT.get()) return;
        Entity src = e.getSource().getEntity();
        Player player = src instanceof Player p ? p : null;
        LivingEntity shooter = player;
        if (src instanceof SoldierEntity s) {
            shooter = s;
            if (FobManager.data(sl).founded && FobManager.area(sl).contains(z.position())) return;
            if (s.owner() instanceof Player owner) player = owner;
        }
        if (shooter == null) return;
        boolean city = Sperrzonen.blocked(sl, z.getBlockX(), z.getBlockZ(), 0);
        double chance = Config.ZOMBIE_LOOT_CHANCE.get() * (city ? CITY_FACTOR : 1)
                * (1 + (player != null ? de.masbw.skill.Skills.stat(player, "loot_chance") : 0));
        ItemStack st = roll(z.getRandom(), shooter.getMainHandItem(), chance);
        if (st.isEmpty()) return;
        ItemEntity it = new ItemEntity(sl, z.getX(), z.getY() + 0.5, z.getZ(), st);
        it.setDefaultPickUpDelay();
        e.getDrops().add(it);
    }

    /** Ein Fund oder nichts. {@code gun}: die Waffe des Schützen, deren Patronen es geben kann. */
    public static ItemStack roll(RandomSource r, @Nullable ItemStack gun, double chance) {
        if (r.nextDouble() >= chance) return ItemStack.EMPTY;
        int pick = r.nextInt(100);
        int kind = 0;
        while ((pick -= WEIGHTS[kind]) >= 0) kind++;
        return switch (kind) {
            case 0 -> {
                int n = 4 + r.nextInt(7);
                ItemStack a = gun != null && TaczGuns.isGun(gun) && r.nextInt(4) != 0 ? TaczGuns.ammo(gun, n) : ItemStack.EMPTY;
                yield a.isEmpty() ? SbwSupplies.taczAmmo(CityLoot.CALIBRES[r.nextInt(CityLoot.CALIBRES.length)], n) : a;
            }
            case 1 -> one(r, new Item[]{Items.IRON_NUGGET, Items.IRON_NUGGET, Items.GUNPOWDER, Items.COPPER_INGOT, Items.STRING, Items.BONE}, 1, 4);
            case 2 -> one(r, new Item[]{Items.BREAD, Items.APPLE, Items.CARROT, Items.POTATO, Items.COOKED_CHICKEN}, 1, 2);
            case 3 -> sbw("medical_kit");
            case 4 -> CityLoot.scrap(r);
            case 5 -> new ItemStack(Items.EMERALD);
            case 6 -> sbw("hand_grenade");
            default -> com.tacz.guns.api.item.builder.AttachmentItemBuilder.create()
                    .setId(TaczGuns.id(CityLoot.ATTACHMENTS[r.nextInt(CityLoot.ATTACHMENTS.length)])).build();
        };
    }

    private static ItemStack one(RandomSource r, Item[] items, int min, int max) {
        return new ItemStack(items[r.nextInt(items.length)], min + r.nextInt(max - min + 1));
    }

    private static ItemStack sbw(String id) {
        Item it = SbwSupplies.sbw(id);
        return it == Items.AIR ? new ItemStack(Items.BREAD) : new ItemStack(it);
    }
}
