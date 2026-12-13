package de.masbw.fob;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import de.masbw.combat.SbwGuns;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Nachschub mit SBW-Munition: Munitionskisten der Basis und Beutekisten geben für jede SBW-Waffe, die jemand dabeihat,
 * die passende Munition. Ein Punkt Vorrat = zwei Magazine für eine Waffe (bei Werfern zwei Geschosse) oder eine Granate.
 */
public final class SbwSupplies {
    private SbwSupplies() {}

    /** Was eine Kiste an Punkten hat. */
    public interface Stock {
        int left();

        void take();
    }

    public static final int MAGS_PER_POINT = 2, TOP_UP_MAGS = 4;

    private static final Map<String, String> PLAYER_AMMO = Map.of(
            "@HandgunAmmo", "handgun_ammo", "@RifleAmmo", "rifle_ammo", "@ShotgunAmmo", "shotgun_ammo",
            "@SniperAmmo", "sniper_ammo", "@HeavyAmmo", "heavy_ammo");

    public static Item sbw(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(SbwGuns.SBW, id));
    }

    /** Die Munition, die diese SBW-Waffe verschießt (Luft, wenn unbekannt). */
    public static Item ammoFor(ItemStack gun) {
        if (!SbwGuns.isGun(gun)) return Items.AIR;
        try {
            String a = GunData.from(gun).selectedAmmoConsumer(GunData.from(gun).get(GunProp.AMMO_CONSUMER)).getAmmo();
            if (a == null || a.isEmpty()) return Items.AIR;
            if (a.startsWith("@")) {
                String id = PLAYER_AMMO.get(a);
                return id == null ? Items.AIR : sbw(id);
            }
            ResourceLocation rl = ResourceLocation.tryParse(a.startsWith("#") ? a.substring(1) : a);
            return rl == null ? Items.AIR : BuiltInRegistries.ITEM.get(rl);
        } catch (Exception e) {
            return Items.AIR;
        }
    }

    public static int count(Inventory inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(item)) n += inv.getItem(i).getCount();
        return n;
    }

    private static void give(Player p, Item item, int n) {
        while (n > 0) {
            ItemStack s = new ItemStack(item, Math.min(n, item.getDefaultMaxStackSize()));
            n -= s.getCount();
            if (!p.getInventory().add(s)) p.drop(s, false);
        }
    }

    /** Munition für jede SBW-Waffe, die der Spieler trägt, und eine Granate, wenn er keine hat. Gibt die Punkte zurück. */
    public static int player(Player p, Stock stock) {
        int given = 0;
        Inventory inv = p.getInventory();
        Set<Item> done = new HashSet<>();
        for (int i = 0; i < inv.getContainerSize() && stock.left() > 0; i++) {
            ItemStack gun = inv.getItem(i);
            Item ammo = ammoFor(gun);
            if (ammo == Items.AIR || !done.add(ammo)) continue;
            int mag = Math.max(1, GunData.from(gun).get(GunProp.MAGAZINE));
            boolean launcher = mag <= 2 && !ammo.toString().endsWith("_ammo");
            int per = launcher ? 2 : mag * MAGS_PER_POINT;
            if (count(inv, ammo) >= (launcher ? 4 : mag * TOP_UP_MAGS)) continue;
            give(p, ammo, per);
            stock.take();
            given++;
        }
        Item grenade = sbw("hand_grenade");
        if (stock.left() > 0 && grenade != Items.AIR && count(inv, grenade) == 0) {
            give(p, grenade, 1);
            stock.take();
            given++;
        }
        return given;
    }

    /** Ein Soldat nimmt sich eine Granate, die Panzerabwehr ihre Raketen. Gibt die Punkte zurück. */
    public static int soldier(SoldierEntity s, Stock stock) {
        int given = 0;
        if (s.grenades() < 1 && stock.left() > 0) {
            s.setGrenades(1);
            stock.take();
            given++;
        }
        if (s.role() == SoldierRole.ANTI_TANK) {
            while (s.rockets() < SoldierEntity.MAX_ROCKETS && stock.left() > 0) {
                s.addRocket();
                stock.take();
                given++;
            }
        }
        return given;
    }
}
