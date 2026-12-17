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
 * Üblichen der Art, Faktor 1 bis 2).
 *
 * <p>Munition (0.28.1) entsteht aus Kupfer und Schwarzpulver, schwere Patronen mit Eisen, Raketen und Granaten aus Eisen und
 * Schwarzpulver; wie viel, richtet sich nach dem Kaliber ({@link AmmoClass}, nach den Waffen, die sie verschießen) und der
 * Menge, die das Rezept macht. Aufsätze entstehen aus den Waffenteilen, je nach Art ({@link #ATTACHMENT}). Damit braucht
 * auch Warzone keine COD-Punkte mehr: ihr Rezept fällt weg, sobald nichts sie mehr verlangt.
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

    /** Munition nach Kaliber: je {@code per} Schuss so viel Kupfer, Schwarzpulver und Eisen. */
    public enum AmmoClass {
        PISTOL(30, 1, 1, 0), RIFLE(30, 2, 1, 0), SHELLS(12, 1, 1, 0), HEAVY(10, 2, 1, 1), EXPLOSIVE(1, 0, 2, 1);
        public final int per, copper, gunpowder, iron;

        AmmoClass(int per, int copper, int gunpowder, int iron) {
            this.per = per;
            this.copper = copper;
            this.gunpowder = gunpowder;
            this.iron = iron;
        }
    }

    /** Aufsätze: Waffenstahl, Mechanik, Präzisionsteile je Art. */
    public static final Map<com.tacz.guns.api.item.attachment.AttachmentType, Cost> ATTACHMENT = Map.of(
            com.tacz.guns.api.item.attachment.AttachmentType.SCOPE, new Cost(1, 0, 2, 0),
            com.tacz.guns.api.item.attachment.AttachmentType.MUZZLE, new Cost(2, 1, 0, 0),
            com.tacz.guns.api.item.attachment.AttachmentType.STOCK, new Cost(2, 0, 0, 0),
            com.tacz.guns.api.item.attachment.AttachmentType.GRIP, new Cost(2, 0, 0, 0),
            com.tacz.guns.api.item.attachment.AttachmentType.LASER, new Cost(0, 1, 1, 0),
            com.tacz.guns.api.item.attachment.AttachmentType.EXTENDED_MAG, new Cost(2, 1, 0, 0));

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
        Map<ResourceLocation, AmmoClass> ammo = ammoClasses();
        List<Recipe<?>> out = new ArrayList<>();
        int guns = 0, rounds = 0, parts = 0;
        for (Recipe<?> r : rm.getRecipes()) {
            if (r.getId().equals(BUY_STATION)) continue;
            if (r instanceof GunSmithTableRecipe g) {
                ItemStack st = output(g);
                List<GunSmithTableIngredient> in = null;
                if (IGun.getIGunOrNull(st) != null) {
                    Cost c = cost(st);
                    if (c != null) {
                        in = inputs(c);
                        guns++;
                    }
                } else if (com.tacz.guns.api.item.IAmmo.getIAmmoOrNull(st) != null) {
                    AmmoClass a = ammo.get(com.tacz.guns.api.item.IAmmo.getIAmmoOrNull(st).getAmmoId(st));
                    if (a != null) {       // Munition, die keine Waffe verschießt (COD-Punkte), bleibt erst einmal
                        in = ammoInputs(a, st.getCount());
                        rounds++;
                    }
                } else if (com.tacz.guns.api.item.IAttachment.getIAttachmentOrNull(st) != null) {
                    var index = TimelessAPI.getCommonAttachmentIndex(com.tacz.guns.api.item.IAttachment.getIAttachmentOrNull(st).getAttachmentId(st));
                    Cost c = index.map(i -> ATTACHMENT.get(i.getType())).orElse(null);
                    if (c != null) {
                        int level = Math.max(1, index.get().getData().getExtendedMagLevel());   // größere Magazine kosten mehr
                        in = inputs(new Cost(c.steel() * level, c.mechanism() * level, c.precision(), 0));
                        parts++;
                    }
                }
                if (in != null) {
                    out.add(new GunSmithTableRecipe(g.getId(), g.getResult(), in));
                    continue;
                }
            }
            out.add(r);
        }
        // was nichts mehr verlangt, fällt weg (die COD-Punkte des Warzone-Pakets)
        java.util.Set<ResourceLocation> wanted = new java.util.HashSet<>();
        for (Recipe<?> r : out)
            if (r instanceof GunSmithTableRecipe g)
                for (var i : g.getInputs())
                    for (ItemStack st : i.getIngredient().getItems()) {
                        var a = com.tacz.guns.api.item.IAmmo.getIAmmoOrNull(st);
                        if (a != null) wanted.add(a.getAmmoId(st));
                    }
        out.removeIf(r -> r instanceof GunSmithTableRecipe g && com.tacz.guns.api.item.IAmmo.getIAmmoOrNull(output(g)) != null
                && !ammo.containsKey(com.tacz.guns.api.item.IAmmo.getIAmmoOrNull(output(g)).getAmmoId(output(g)))
                && !wanted.contains(com.tacz.guns.api.item.IAmmo.getIAmmoOrNull(output(g)).getAmmoId(output(g))));
        rm.replaceRecipes(out);
        MaSbw.LOG.info("Waffen-Crafting vereinheitlicht: {} Waffen, {} Munition, {} Aufsätze", guns, rounds, parts);
        return guns + rounds + parts;
    }

    private static ItemStack output(GunSmithTableRecipe g) {
        try {
            g.init();
        } catch (RuntimeException ignored) {
            // schon fertig oder nicht nötig
        }
        ItemStack st = g.getOutput();
        return st == null ? ItemStack.EMPTY : st;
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

    /** Die Munitionsart jeder Patrone, nach den Waffen, die sie verschießen. Öffentlich für die Tests. */
    public static Map<ResourceLocation, AmmoClass> ammoClasses() {
        Map<ResourceLocation, List<com.tacz.guns.resource.index.CommonGunIndex>> users = new java.util.HashMap<>();
        for (var e : TimelessAPI.getAllCommonGunIndex())
            users.computeIfAbsent(e.getValue().getGunData().getAmmoId(), k -> new ArrayList<>()).add(e.getValue());
        Map<ResourceLocation, AmmoClass> out = new java.util.HashMap<>();
        users.forEach((id, guns) -> {
            boolean rpg = false, allShot = true, allSmall = true;
            float maxDmg = 0;
            for (var g : guns) {
                String t = g.getType();
                rpg |= "rpg".equals(t);
                allShot &= "shotgun".equals(t);
                allSmall &= "pistol".equals(t) || "smg".equals(t);
                maxDmg = Math.max(maxDmg, g.getGunData().getBulletData().getDamageAmount());
            }
            out.put(id, rpg ? AmmoClass.EXPLOSIVE : allShot ? AmmoClass.SHELLS : maxDmg >= 24 ? AmmoClass.HEAVY
                    : allSmall ? AmmoClass.PISTOL : AmmoClass.RIFLE);
        });
        return out;
    }

    private static List<GunSmithTableIngredient> ammoInputs(AmmoClass a, int count) {
        int units = Math.max(1, (int) Math.ceil(Math.max(1, count) / (double) a.per));
        List<GunSmithTableIngredient> in = new ArrayList<>();
        if (a.copper > 0) in.add(new GunSmithTableIngredient(tag("forge:ingots/copper"), a.copper * units));
        if (a.gunpowder > 0) in.add(new GunSmithTableIngredient(tag("forge:gunpowder"), a.gunpowder * units));
        if (a.iron > 0) in.add(new GunSmithTableIngredient(tag("forge:ingots/iron"), a.iron * units));
        return in;
    }

    private static Ingredient tag(String id) {
        return Ingredient.of(net.minecraft.tags.ItemTags.create(new ResourceLocation(id)));
    }

    private static List<GunSmithTableIngredient> inputs(Cost c) {
        List<GunSmithTableIngredient> in = new ArrayList<>();
        if (c.steel() > 0) in.add(new GunSmithTableIngredient(Ingredient.of(ModItems.GUN_STEEL.get()), c.steel()));
        if (c.mechanism() > 0) in.add(new GunSmithTableIngredient(Ingredient.of(ModItems.GUN_MECHANISM.get()), c.mechanism()));
        if (c.precision() > 0) in.add(new GunSmithTableIngredient(Ingredient.of(ModItems.PRECISION_PART.get()), c.precision()));
        return in;
    }
}
