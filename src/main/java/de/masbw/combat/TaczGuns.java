package de.masbw.combat;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * Die Handwaffen der Kämpfer kommen von TaCZ (Timeless and Classics Zero). TaCZ lässt jedes Lebewesen eine Waffe führen
 * ({@link IGunOperator}): ziehen, schießen, nachladen, durchladen; Kadenz, Streuung, Rückstoß, Geschoss und Klang macht
 * TaCZ. Die Reserve ist TaCZ' "Dummy-Munition" an der Waffe: Soldaten und Söldner haben genug Magazine dabei, müssen
 * aber nachladen. Der Schadensfaktor (abgeschwächte Söldner, stärkere eigene Soldaten) steht an der Waffe und wirkt über
 * {@link CombatEvents}. Was ein Kämpfer fallen lässt, ist eine ganz normale TaCZ-Waffe.
 */
public final class TaczGuns {
    private TaczGuns() {}

    public static final String TACZ = "tacz";
    /** Schadensfaktor an der Waffe eines Kämpfers (fehlt: 1). */
    public static final String DAMAGE_TAG = "MasbwDamage";
    /** Reserve, die ein Kämpfer immer dabeihat; wird aufgefüllt, sobald sie unter die Hälfte fällt. */
    public static final int RESERVE = 600;

    /** Welche Waffe ein Kämpfer zuletzt gezogen hat (TaCZ muss jede neue Waffe erst ziehen). */
    private static final Map<LivingEntity, ItemStack> DRAWN = new WeakHashMap<>();

    public static ResourceLocation id(String id) {
        return id.contains(":") ? new ResourceLocation(id) : new ResourceLocation(TACZ, id);
    }

    public static boolean isGun(ItemStack st) {
        return !st.isEmpty() && IGun.getIGunOrNull(st) != null;
    }

    public static boolean exists(String id) {
        return TimelessAPI.getCommonGunIndex(id(id)).isPresent();
    }

    /** Nur die Waffen der Liste, die es gibt (ein Waffenpaket kann fehlen); ist keine da, die ganze Liste. */
    public static java.util.List<String> present(java.util.List<String> ids) {
        java.util.List<String> out = ids.stream().filter(TaczGuns::exists).toList();
        return out.isEmpty() ? ids : out;
    }

    /**
     * Eine TaCZ-Waffe, deren Waffenpaket nicht mehr da ist (etwa die Warzone-Waffen seit 0.28.2): kein Eintrag im
     * Waffenindex, sie schießt nicht. NPCs tauschen sie gegen eine vorhandene.
     */
    public static boolean missing(ItemStack st) {
        IGun g = st.isEmpty() ? null : IGun.getIGunOrNull(st);
        return g != null && TimelessAPI.getCommonGunIndex(g.getGunId(st)).isEmpty();
    }

    public static Optional<GunData> data(ItemStack st) {
        IGun g = IGun.getIGunOrNull(st);
        if (g == null) return Optional.empty();
        return TimelessAPI.getCommonGunIndex(g.getGunId(st)).map(i -> i.getGunData());
    }

    /** Die Art laut TaCZ: pistol, smg, rifle, dmr, sniper, shotgun, mg, rpg (leer, wenn keine TaCZ-Waffe). */
    public static String type(ItemStack st) {
        IGun g = IGun.getIGunOrNull(st);
        if (g == null) return "";
        return TimelessAPI.getCommonGunIndex(g.getGunId(st)).map(i -> i.getType()).orElse("");
    }

    /**
     * Eine geladene Waffe, fertig für einen Kämpfer (Dauerfeuer, wenn sie es kann).
     *
     * @param damageFactor Schadensfaktor gegenüber der Waffe beim Spieler (1 = gleich)
     */
    public static ItemStack create(String id, float damageFactor) {
        var index = TimelessAPI.getCommonGunIndex(id(id));
        if (index.isEmpty()) return ItemStack.EMPTY;
        GunData d = index.get().getGunData();
        List<FireMode> modes = d.getFireModeSet();
        FireMode mode = modes.contains(FireMode.AUTO) ? FireMode.AUTO : modes.isEmpty() ? FireMode.SEMI : modes.get(0);
        ItemStack st = GunItemBuilder.create().setId(id(id)).setAmmoCount(Math.max(1, d.getAmmoAmount())).setFireMode(mode)
                .setAmmoInBarrel(true).build();
        IGun g = IGun.getIGunOrNull(st);
        if (g == null) return ItemStack.EMPTY;
        g.setDummyAmmoAmount(st, RESERVE);
        if (Math.abs(damageFactor - 1f) > 1e-3) st.getOrCreateTag().putFloat(DAMAGE_TAG, damageFactor);
        return st;
    }

    /** Eine Waffe aus der Liste, zufällig; übersprungen wird, was es in diesem TaCZ-Waffenpaket nicht gibt. */
    public static ItemStack pick(List<String> ids, RandomSource rnd, float damageFactor) {
        if (ids.isEmpty()) return ItemStack.EMPTY;
        int start = rnd.nextInt(ids.size());
        for (int i = 0; i < ids.size(); i++) {
            ItemStack st = create(ids.get((start + i) % ids.size()), damageFactor);
            if (!st.isEmpty()) return st;
        }
        return ItemStack.EMPTY;
    }

    public static float damageFactor(ItemStack st) {
        return st.hasTag() && st.getTag().contains(DAMAGE_TAG) ? st.getTag().getFloat(DAMAGE_TAG) : 1f;
    }

    /** Hält die Reserve voll (Soldaten und Söldner gehen nicht leer aus). */
    public static void topUp(ItemStack st) {
        IGun g = IGun.getIGunOrNull(st);
        if (g != null && g.getDummyAmmoAmount(st) < RESERVE / 2) g.setDummyAmmoAmount(st, RESERVE);
    }

    /** Eine Waffe, die ein Kämpfer abgibt: ohne Schadensfaktor, ohne Reserve. */
    public static ItemStack forDrop(ItemStack st) {
        if (!isGun(st)) return st;
        ItemStack copy = st.copy();
        if (copy.hasTag()) {
            copy.getTag().remove(DAMAGE_TAG);
            copy.getTag().remove("DummyAmmo");
            copy.getTag().remove("MaxDummyAmmo");
        }
        return copy;
    }

    public static int magazine(ItemStack st) {
        return data(st).map(GunData::getAmmoAmount).orElse(1);
    }

    /** Patronen dieser Waffe (leer, wenn keine TaCZ-Waffe). */
    public static ItemStack ammo(ItemStack gun, int count) {
        return data(gun).map(d -> AmmoItemBuilder.create().setId(d.getAmmoId()).setCount(count).build()).orElse(ItemStack.EMPTY);
    }

    @Nullable
    public static ResourceLocation ammoId(ItemStack gun) {
        return data(gun).map(GunData::getAmmoId).orElse(null);
    }

    public static double rpm(ItemStack st) {
        IGun g = IGun.getIGunOrNull(st);
        int r = g == null ? 0 : g.getRPM(st);
        return r <= 0 ? 60 : r;
    }

    public static boolean auto(ItemStack st) {
        IGun g = IGun.getIGunOrNull(st);
        return g != null && g.getFireMode(st) == FireMode.AUTO;
    }

    public static boolean boltAction(ItemStack st) {
        return data(st).map(d -> d.getBolt() == Bolt.MANUAL_ACTION).orElse(false);
    }

    /** Raketen- und Granatwerfer. */
    public static boolean explosive(ItemStack st) {
        return "rpg".equals(type(st));
    }

    // ------------------------------------------------------------------ führen

    /** Zieht die Waffe in der Hand, wenn es eine neue ist. */
    private static IGunOperator draw(LivingEntity mob) {
        IGunOperator op = IGunOperator.fromLivingEntity(mob);
        ItemStack held = mob.getMainHandItem();
        if (DRAWN.get(mob) != held) {
            op.draw(mob::getMainHandItem);
            DRAWN.put(mob, held);
        }
        return op;
    }

    private static boolean loaded(IGun g, ItemStack st) {
        return g.getCurrentAmmoCount(st) > 0 || g.hasBulletInBarrel(st);
    }

    /** Jeden Tick: Waffe gezogen, Reserve voll, leer nachladen, Repetierer durchladen. */
    public static void tick(LivingEntity mob) {
        ItemStack st = mob.getMainHandItem();
        IGun g = IGun.getIGunOrNull(st);
        if (g == null) return;
        IGunOperator op = draw(mob);
        topUp(st);
        if (op.getSynDrawCoolDown() > 0 || reloading(mob)) return;
        if (!loaded(g, st)) op.reload();
        else if (!g.hasBulletInBarrel(st) && boltAction(st) && !op.getSynIsBolting()) op.bolt();
    }

    public static boolean reloading(LivingEntity mob) {
        return IGunOperator.fromLivingEntity(mob).getSynReloadState().getStateType().isReloading();
    }

    /** Ob dieser Kämpfer gerade abdrücken kann (gezogen, nicht beim Nachladen oder Durchladen, geladen). */
    public static boolean ready(LivingEntity mob) {
        ItemStack st = mob.getMainHandItem();
        IGun g = IGun.getIGunOrNull(st);
        if (g == null) return false;
        IGunOperator op = draw(mob);
        return op.getSynDrawCoolDown() <= 0 && op.getSynShootCoolDown() <= 0 && !op.getSynIsBolting() && !reloading(mob) && loaded(g, st);
    }

    /**
     * Ein Schuss auf einen Punkt.
     *
     * @param spread zusätzliche Streuung in Grad (Kämpfer zielen schlechter als TaCZ es von sich aus tut)
     * @param aim    über Kimme und Korn bzw. Zielfernrohr (genauer, braucht einen Moment)
     */
    public static boolean fire(LivingEntity mob, Vec3 at, float spread, boolean aim) {
        if (!isGun(mob.getMainHandItem())) return false;
        IGunOperator op = draw(mob);
        op.aim(aim);
        Vec3 eye = mob.getEyePosition();
        Vec3 d = at.subtract(eye);
        RandomSource r = mob.getRandom();
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f + (float) r.triangle(0, spread);
        float pitch = (float) -(Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG) + (float) r.triangle(0, spread);
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setXRot(pitch);
        return op.shoot(() -> pitch, () -> yaw) == ShootResult.SUCCESS;
    }
}
