package de.masbw.fob;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import de.masbw.combat.SbwGuns;
import de.masbw.combat.TaczGuns;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Nachschub: Munitionskisten der Basis und Beutekisten geben für jede Waffe, die jemand dabeihat, die passende Munition -
 * TaCZ-Patronen für die Handwaffen, SBW-Flugkörper für Javelin und Igla. Ein Punkt Vorrat = zwei Magazine für eine
 * Waffe (bei Werfern zwei Flugkörper) oder eine Granate.
 */
public final class SbwSupplies {
    private SbwSupplies() {}

    /** Was eine Kiste an Punkten hat. */
    public interface Stock {
        int left();

        void take();
    }

    public static final int MAGS_PER_POINT = 2, TOP_UP_MAGS = 4;
    /** Gängige Patronen für Kisten ohne bestimmte Waffe (TaCZ-Standardpaket). */
    public static final List<String> COMMON_AMMO = List.of("556x45", "762x39", "9mm", "12g", "308", "545x39");

    public static Item sbw(String id) {
        return BuiltInRegistries.ITEM.get(new ResourceLocation(SbwGuns.SBW, id));
    }

    /** TaCZ-Patronen nach Namen (ohne Namensraum: tacz). */
    public static ItemStack taczAmmo(String id, int n) {
        return com.tacz.guns.api.item.builder.AmmoItemBuilder.create().setId(TaczGuns.id(id)).setCount(n).build();
    }

    /** Die Munition dieser Waffe, ein Stück (leer, wenn unbekannt): TaCZ-Patronen oder der SBW-Flugkörper. */
    public static ItemStack ammoFor(ItemStack gun) {
        if (TaczGuns.isGun(gun)) return TaczGuns.ammo(gun, 1);
        if (!SbwGuns.isGun(gun)) return ItemStack.EMPTY;
        try {
            String a = GunData.from(gun).selectedAmmoConsumer(GunData.from(gun).get(GunProp.AMMO_CONSUMER)).getAmmo();
            if (a == null || a.isEmpty() || a.startsWith("@")) return ItemStack.EMPTY;
            ResourceLocation rl = ResourceLocation.tryParse(a.startsWith("#") ? a.substring(1) : a);
            Item it = rl == null ? Items.AIR : BuiltInRegistries.ITEM.get(rl);
            return it == Items.AIR ? ItemStack.EMPTY : new ItemStack(it);
        } catch (Exception e) {
            return ItemStack.EMPTY;
        }
    }

    public static int count(Inventory inv, ItemStack like) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (ItemStack.isSameItemSameTags(inv.getItem(i), like)) n += inv.getItem(i).getCount();
        return n;
    }

    public static int count(Inventory inv, Item item) {
        return count(inv, new ItemStack(item));
    }

    private static void give(Player p, ItemStack like, int n) {
        while (n > 0) {
            ItemStack s = like.copyWithCount(Math.min(n, like.getMaxStackSize()));
            n -= s.getCount();
            if (!p.getInventory().add(s)) p.drop(s, false);
        }
    }

    /** Munition für jede Waffe, die der Spieler trägt, und eine Granate, wenn er keine hat. Gibt die Punkte zurück. */
    public static int player(Player p, Stock stock) {
        int given = 0;
        Inventory inv = p.getInventory();
        List<ItemStack> done = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize() && stock.left() > 0; i++) {
            ItemStack gun = inv.getItem(i);
            ItemStack ammo = ammoFor(gun);
            if (ammo.isEmpty() || done.stream().anyMatch(d -> ItemStack.isSameItemSameTags(d, ammo))) continue;
            done.add(ammo);
            boolean launcher = !TaczGuns.isGun(gun);
            int mag = launcher ? 1 : Math.max(1, TaczGuns.magazine(gun));
            int per = launcher ? 2 : mag * MAGS_PER_POINT;
            if (count(inv, ammo) >= (launcher ? 4 : mag * TOP_UP_MAGS)) continue;
            give(p, ammo, per);
            stock.take();
            given++;
        }
        Item grenade = sbw("hand_grenade");
        if (stock.left() > 0 && grenade != Items.AIR && count(inv, grenade) == 0) {
            give(p, new ItemStack(grenade), 1);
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
