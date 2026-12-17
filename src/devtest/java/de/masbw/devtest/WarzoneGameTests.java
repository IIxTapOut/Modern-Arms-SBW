package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.combat.TaczGuns;
import de.masbw.combat.Warzone;
import de.masbw.entity.SoldierRole;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Das Warzone-Waffenpaket (liegt nicht im Repo; lokal in run-gametest/tacz): Jede Waffe, die das Addon daraus nennt,
 * gibt es dort, sie lässt sich laden, hat Munition, und Soldaten bekommen auch Waffen daraus. Fehlt das Paket, sind die
 * Listen trotzdem brauchbar (die TaCZ-Waffen bleiben).
 */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class WarzoneGameTests {

    /** Einheitliches Waffen-Crafting: jede Waffe am Waffentisch nur aus den drei Waffenteilen, Munition wie gehabt, keine Kaufstation. */
    @GameTest(template = "range", batch = "warzone")
    public static void gunsUseThreeParts(GameTestHelper h) {
        var server = h.getLevel().getServer();
        de.masbw.combat.GunCrafting.apply(server);
        var parts = java.util.Set.of(de.masbw.registry.ModItems.GUN_STEEL.get(), de.masbw.registry.ModItems.GUN_MECHANISM.get(),
                de.masbw.registry.ModItems.PRECISION_PART.get());
        int guns = 0, other = 0, wz = 0;
        List<String> bad = new ArrayList<>();
        StringBuilder sample = new StringBuilder();
        for (var r : server.getRecipeManager().getRecipes()) {
            if (!(r instanceof com.tacz.guns.crafting.GunSmithTableRecipe g)) continue;
            var out = g.getOutput();
            if (com.tacz.guns.api.item.IGun.getIGunOrNull(out) == null) {
                other++;
                continue;
            }
            guns++;
            if (!r.getId().getNamespace().equals(TaczGuns.TACZ)) wz++;
            for (var in : g.getInputs())
                for (var st : in.getIngredient().getItems())
                    if (!parts.contains(st.getItem())) bad.add(r.getId() + ":" + st.getItem());
            if (r.getId().getPath().endsWith("ak47") || r.getId().getPath().endsWith("ai_awp") || r.getId().getPath().endsWith("glock_17")) {
                sample.append(r.getId().getPath()).append('=');
                for (var in : g.getInputs()) sample.append(in.getCount()).append(' ').append(in.getIngredient().getItems()[0].getItem()).append(", ");
            }
        }
        h.assertTrue(bad.isEmpty(), "andere Zutaten in Waffenrezepten: " + bad.subList(0, Math.min(5, bad.size())));
        h.assertTrue(guns >= 60 && other > 0, "Waffenrezepte " + guns + ", andere " + other);
        h.assertTrue(server.getRecipeManager().byKey(de.masbw.combat.GunCrafting.BUY_STATION).isEmpty(), "die Kaufstation ist noch baubar");
        MaSbw.LOG.info("Waffen-Crafting: {} Waffenrezepte ({} aus Warzone), {} andere bleiben; {}", guns, wz, other, sample);
        h.succeed();
    }

    @GameTest(template = "range", batch = "warzone")
    public static void warzoneGunsExist(GameTestHelper h) {
        // ohne Paket: jede Rolle findet weiter eine TaCZ-Waffe
        RandomSource r = RandomSource.create(7);
        for (SoldierRole role : SoldierRole.values())
            for (int i = 0; i < 20; i++) h.assertTrue(!TaczGuns.pick(role.guns, r, 1f).isEmpty(), "keine Waffe für " + role);
        if (!TaczGuns.exists("nmw2:m4")) {
            MaSbw.LOG.info("Warzone-Paket nicht installiert: nur die TaCZ-Waffen geprüft");
            h.succeed();
            return;
        }
        List<String> missing = new ArrayList<>();
        int n = 0;
        for (Field f : Warzone.class.getFields()) {
            if (!List.class.isAssignableFrom(f.getType())) continue;
            try {
                for (Object o : (List<?>) f.get(null)) {
                    String id = (String) o;
                    n++;
                    var gun = TaczGuns.create(id, 1f);
                    if (gun.isEmpty() || TaczGuns.ammoId(gun) == null || TaczGuns.ammo(gun, 1).isEmpty()) missing.add(id);
                }
            } catch (IllegalAccessException e) {
                throw new RuntimeException(e);
            }
        }
        h.assertTrue(missing.isEmpty(), "im Warzone-Paket nicht gefunden oder ohne Munition: " + missing);
        // ein Schütze greift auch zu Warzone-Waffen
        int wz = 0;
        for (int i = 0; i < 200; i++) {
            var g = TaczGuns.pick(SoldierRole.RIFLEMAN.guns, r, 1f);
            var id = com.tacz.guns.api.item.IGun.getIGunOrNull(g).getGunId(g);
            if (!id.getNamespace().equals(TaczGuns.TACZ)) wz++;
        }
        h.assertTrue(wz > 40, "Schützen mit Warzone-Waffe: " + wz + " von 200");
        // Stadtkisten (auch die seltenen starken Funde) enthalten Warzone-Waffen
        de.masbw.world.CityLoot.testChance = 1.0;
        int loot = 0, guns = 0;
        try {
            for (int i = 0; i < 3000; i++)
                for (var st : de.masbw.world.CityLoot.roll(r, "military")) {
                    var ig = com.tacz.guns.api.item.IGun.getIGunOrNull(st);
                    if (ig == null) continue;
                    guns++;
                    if (!ig.getGunId(st).getNamespace().equals(TaczGuns.TACZ)) loot++;
                }
        } finally {
            de.masbw.world.CityLoot.testChance = null;
        }
        h.assertTrue(loot > 0 && loot < guns, "Warzone-Waffen in der Stadtbeute: " + loot + " von " + guns);
        MaSbw.LOG.info("Warzone: {} Waffen gefunden, Schützen mit Warzone-Waffe {} von 200, Beute {} von {} Waffen", n, wz, loot, guns);
        h.succeed();
    }
}
