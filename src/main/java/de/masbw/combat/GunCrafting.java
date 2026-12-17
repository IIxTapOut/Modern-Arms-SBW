package de.masbw.combat;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.crafting.GunSmithTableIngredient;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.registry.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Einheitliches Waffen-Crafting (0.28.0, Wunsch des Besitzers): Statt 28 verschiedener Zutaten bei TaCZ und COD-Punkten
 * an der Warzone-Kaufstation baut der TaCZ-Waffentisch jede Schusswaffe aus drei Waffenteilen: Waffenstahl (2 Eisen,
 * 1 Kohle), Waffenmechanik (1 Eisen, 1 Kupfer, 2 Redstone) und Präzisionsteil (1 Gold, 1 Glasscheibe, 1 Redstone).
 * Wie viele, richtet sich nach der Art der Waffe ({@link #BASE}) und ihrer Stärke (Schaden pro Sekunde gegenüber dem
 * Üblichen der Art, Faktor 1 bis 2). Munition und Aufsätze bleiben, wie die Pakete sie vorsehen (Warzone: COD-Punkte, auch
 * die am Waffentisch).
 *
 * <p>Die Rezepte der Pakete werden nach jedem Laden der Datenpakete (Start, /reload) in der Rezeptverwaltung ersetzt,
 * bevor die Spieler sie bekommen; die Kaufstation verliert ihr Rezept (der Waffentisch zeigt ohnehin alle Rezepte).
 */
@Mod.EventBusSubscriber(modid = MaSbw.MODID)
public final class GunCrafting {
    private GunCrafting() {}

    /** Das Rezept der Warzone-Kaufstation (fällt weg). */
    public static final ResourceLocation BUY_STATION = new ResourceLocation("wz", "buy_station");

    /** Waffenstahl, Mechanik, Präzisionsteile je Art, und der übliche Schaden pro Sekunde der Art (für die Stärke). */
    public record Cost(int steel, int mechanism, int precision, double dps) {}

    public static final Map<String, Cost> BASE = Map.of(
            "pistol", new Cost(3, 1, 0, 60),
            "smg", new Cost(4, 2, 0, 110),
            "rifle", new Cost(6, 3, 0, 110),
            "dmr", new Cost(6, 3, 2, 85),
            "sniper", new Cost(8, 3, 3, 180),
            "shotgun", new Cost(5, 2, 0, 160),
            "mg", new Cost(10, 5, 0, 150),
            "rpg", new Cost(8, 4, 2, 60));

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        apply(e.getServer());
    }

    @SubscribeEvent
    public static void reloaded(TagsUpdatedEvent e) {
        if (e.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isReady()) apply(server);
    }

    /** Ersetzt die Waffenrezepte. Gibt zurück, wie viele es waren. Öffentlich für die Tests. */
    public static int apply(MinecraftServer server) {
        if (!Config.UNIFIED_GUNS.get()) return 0;
        var rm = server.getRecipeManager();
        List<Recipe<?>> out = new ArrayList<>();
        int changed = 0;
        for (Recipe<?> r : rm.getRecipes()) {
            if (r.getId().equals(BUY_STATION)) continue;
            if (r instanceof GunSmithTableRecipe g) {
                ItemStack gun = output(g);
                Cost c = gun.isEmpty() ? null : cost(gun);
                if (c != null) {
                    out.add(new GunSmithTableRecipe(g.getId(), g.getResult(), inputs(c)));
                    changed++;
                    continue;
                }
            }
            out.add(r);
        }
        rm.replaceRecipes(out);
        MaSbw.LOG.info("Waffen-Crafting vereinheitlicht: {} Waffenrezepte", changed);
        return changed;
    }

    private static ItemStack output(GunSmithTableRecipe g) {
        try {
            g.init();
        } catch (RuntimeException ignored) {
            // schon fertig oder nicht nötig
        }
        ItemStack st = g.getOutput();
        return st != null && IGun.getIGunOrNull(st) != null ? st : ItemStack.EMPTY;
    }

    /** Die Waffenteile für eine Waffe (null: keine TaCZ-Waffe). Öffentlich für die Tests. */
    public static Cost cost(ItemStack gun) {
        IGun ig = IGun.getIGunOrNull(gun);
        if (ig == null) return null;
        var index = TimelessAPI.getCommonGunIndex(ig.getGunId(gun));
        if (index.isEmpty()) return null;
        var d = index.get().getGunData();
        String type = index.get().getType();
        float dmg = d.getBulletData().getDamageAmount();
        int rpm = Math.max(1, d.getRoundsPerMinute());
        if ("rifle".equals(type) && dmg >= 11) type = "dmr";             // Kampfgewehre wie Präzisionsgewehre
        if ("sniper".equals(type) && rpm >= 250 && dmg < 24) type = "dmr";
        Cost b = BASE.getOrDefault(type, BASE.get("rifle"));
        double f = Mth.clamp(dmg * rpm / 60.0 / b.dps(), 1.0, 2.0);   // nie billiger als die Art, starke bis doppelt
        if ("sniper".equals(type) && dmg >= 60) f = Math.max(f, 1.5);  // Antimaterialgewehre
        return new Cost(Math.max(1, (int) Math.round(b.steel() * f)), Math.max(1, (int) Math.round(b.mechanism() * f)),
                (int) Math.round(b.precision() * f), b.dps());
    }

    private static List<GunSmithTableIngredient> inputs(Cost c) {
        List<GunSmithTableIngredient> in = new ArrayList<>();
        in.add(new GunSmithTableIngredient(Ingredient.of(ModItems.GUN_STEEL.get()), c.steel()));
        in.add(new GunSmithTableIngredient(Ingredient.of(ModItems.GUN_MECHANISM.get()), c.mechanism()));
        if (c.precision() > 0) in.add(new GunSmithTableIngredient(Ingredient.of(ModItems.PRECISION_PART.get()), c.precision()));
        return in;
    }
}
