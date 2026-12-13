package de.masbw.combat;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import com.atsuishio.superbwarfare.item.gun.GunItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Brücke zu den Waffen von Superb Warfare. Unsere Kämpfer tragen echte SBW-Waffen: sie laden, schießen und klingen wie
 * beim Spieler, nur die Hand führt die KI. Die Reservemunition ist virtuell (SBW nennt das "virtualAmmo"): Soldaten und
 * Söldner haben genug Magazine dabei, müssen aber nachladen.
 */
public final class SbwGuns {
    private SbwGuns() {}

    public static final String SBW = "superbwarfare";
    /** Reserve, die ein Kämpfer immer dabeihat; wird aufgefüllt, sobald sie unter die Hälfte fällt. */
    public static final int RESERVE = 600;

    @Nullable
    public static Item item(String id) {
        ResourceLocation rl = id.contains(":") ? ResourceLocation.tryParse(id) : ResourceLocation.fromNamespaceAndPath(SBW, id);
        if (rl == null) return null;
        Item it = BuiltInRegistries.ITEM.get(rl);
        return it instanceof GunItem ? it : null;
    }

    public static boolean isGun(ItemStack st) {
        return !st.isEmpty() && st.getItem() instanceof GunItem;
    }

    /**
     * Eine geladene Waffe, fertig für einen Kämpfer.
     *
     * @param damageFactor Schadensfaktor gegenüber der SBW-Waffe (1 = wie beim Spieler); wird als Eigenschafts-Überschreibung
     *                     an der Waffe gespeichert und beim Fallenlassen entfernt
     */
    public static ItemStack create(String id, float damageFactor) {
        Item it = item(id);
        if (it == null) return ItemStack.EMPTY;
        ItemStack st = new ItemStack(it);
        GunData d = GunData.from(st);
        if (Math.abs(damageFactor - 1f) > 1e-3) {
            double dmg = d.get(GunProp.DAMAGE);
            d.propertyOverrideString.set(String.format(Locale.ROOT, "{\"Damage\": %.3f}", dmg * damageFactor));
        }
        d.virtualAmmo.set(RESERVE);
        d.reloadAmmo(null);
        d.virtualAmmo.set(RESERVE);
        d.save();
        return d.stack();
    }

    /** Erste Waffe aus der Liste, die es in dieser SBW-Version gibt (Waffen-IDs können sich ändern). */
    public static ItemStack pick(List<String> ids, RandomSource rnd, float damageFactor) {
        if (ids.isEmpty()) return ItemStack.EMPTY;
        int start = rnd.nextInt(ids.size());
        for (int i = 0; i < ids.size(); i++) {
            ItemStack st = create(ids.get((start + i) % ids.size()), damageFactor);
            if (!st.isEmpty()) return st;
        }
        return ItemStack.EMPTY;
    }

    /** Hält die Reserve voll (Soldaten und Söldner gehen nicht leer aus). */
    public static void topUp(GunData d) {
        if (d.virtualAmmo.get() < RESERVE / 2) d.virtualAmmo.set(RESERVE);
    }

    /** Eine Waffe, die ein Kämpfer fallen lässt, ist eine ganz normale SBW-Waffe: ohne Schadensabzug, ohne Reserve. */
    public static ItemStack forDrop(ItemStack st) {
        if (!isGun(st)) return st;
        ItemStack copy = st.copy();
        GunData d = GunData.from(copy);
        d.propertyOverrideString.set("");
        d.virtualAmmo.set(0);
        d.save();
        return d.stack();
    }

    public static double rpm(GunData d) {
        Integer r = d.get(GunProp.RPM);
        return r == null || r <= 0 ? 60 : r;
    }

    public static boolean boltAction(GunData d) {
        Integer t = d.get(GunProp.BOLT_ACTION_TIME);
        return t != null && t > 0;
    }

    /** Raketenwerfer, Granatwerfer: alles, was explodiert. */
    public static boolean explosive(GunData d) {
        Number e = d.get(GunProp.EXPLOSION_DAMAGE);
        return e != null && e.doubleValue() > 0;
    }

    public static com.atsuishio.superbwarfare.data.gun.GunType type(ItemStack st) {
        if (!isGun(st)) return com.atsuishio.superbwarfare.data.gun.GunType.SPECIAL;
        return GunData.from(st).get(GunProp.GUN_TYPE);
    }

    public static String id(ItemStack st) {
        return BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
    }

    /** Wer zuerst nachlädt: Flinten und Repetierer haben sonst keinen Ladeschub. */
    public static boolean reloading(GunData d) {
        return d.reloading();
    }

    /** Ob dieser Schütze gerade abdrücken kann (SBW prüft Verschluss, Nachladen, Munition, Hitze). */
    public static boolean ready(GunData d, Entity shooter) {
        return d.canShoot(shooter);
    }

    public static ItemStack empty() {
        return new ItemStack(Items.AIR);
    }
}
