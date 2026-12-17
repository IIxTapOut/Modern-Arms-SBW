package de.masbw.world;

import com.tacz.guns.api.item.IGun;
import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.combat.TaczGuns;
import de.masbw.fob.SbwSupplies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Stadtbeute: was man in einer verlassenen Stadt findet - meist Patronen, Essen und Material für Munition, seltener
 * Verbandszeug, Granaten, Smaragde, Waffenaufsätze und ab und zu eine Waffe (TaCZ, halb angebrochen), je nach Thema der
 * Kiste (Küche: Essen, Bad: Verbandszeug, Auto: Patronen und Granaten ...). Zwei Wege:
 * <ul>
 *     <li>Kisten mit Beutetabelle der Map Mosslorn: {@link CityLootModifier} legt zur Beute der Map etwas dazu;</li>
 *     <li>Truhen und Fässer ohne Beutetabelle in einer {@link Sperrzonen Sperrzone}: beim ersten Öffnen, einmal je Kiste;
 *     selbst aufgestellte Kisten nie.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = MaSbw.MODID)
public final class CityLoot {
    private CityLoot() {}

    /** Merker an der Kiste (in ihren Forge-Daten): schon durchsucht oder selbst aufgestellt. */
    public static final String SEEN = "masbw_city_loot";

    // Patronen nach Häufigkeit: Pistole und Sturmgewehr oft, Scharfschütze selten
    static final String[] CALIBRES = {"9mm", "9mm", "45acp", "556x45", "556x45", "762x39", "762x39", "545x39", "12g", "12g",
            "308", "762x54", "57x28", "46x30"};
    static final String[] PISTOLS = de.masbw.combat.Warzone.with(new String[]{"glock_17", "m1911", "cz75", "m9a4", "p320", "deagle"}, de.masbw.combat.Warzone.PISTOLS);
    static final String[] LONG_GUNS = de.masbw.combat.Warzone.with(new String[]{"uzi", "ump45", "hk_mp5a5", "tec_9", "m870", "db_short", "m1897", "ak47", "m4a1",
            "sks_tactical", "m16a4", "m700", "kar98"}, de.masbw.combat.Warzone.LOOT_LONG);
    static final String[] ATTACHMENTS = {"sight_rmr_dot", "sight_t1", "sight_t2", "sight_exp3", "sight_okp7", "sight_srs_02",
            "scope_acog_ta31", "scope_elcan_4x", "scope_hamr", "scope_pso_1", "scope_standard_8x", "grip_vertical_military", "grip_magpul_afg",
            "grip_td", "laser_compact", "laser_peq15", "muzzle_silencer_knight_qd", "muzzle_silencer_ursus", "muzzle_brake_cyclone_d2",
            "stock_moe", "stock_tactical_ar", "extended_mag_1", "light_extended_mag_1", "shotgun_extended_mag_1"};

    /** Was man finden kann. */
    public enum Kind {
        AMMO(r -> SbwSupplies.taczAmmo(CALIBRES[r.nextInt(CALIBRES.length)], 8 + r.nextInt(23))),
        FOOD(r -> pickOf(r, new Item[]{Items.BREAD, Items.COOKED_BEEF, Items.APPLE, Items.BAKED_POTATO, Items.COOKED_CHICKEN,
                Items.CARROT, Items.DRIED_KELP}, 1, 5)),
        MATERIAL(r -> pickOf(r, new Item[]{Items.IRON_INGOT, Items.COPPER_INGOT, Items.COPPER_INGOT, Items.GUNPOWDER,
                Items.GUNPOWDER, Items.IRON_NUGGET, Items.REDSTONE}, 2, 8)),
        MEDICAL(r -> sbw("medical_kit", 1)),
        GRENADE(r -> r.nextInt(3) == 0 ? sbw("m18_smoke_grenade", 1 + r.nextInt(2)) : sbw("hand_grenade", 1 + r.nextInt(2))),
        EMERALD(r -> new ItemStack(Items.EMERALD, 1 + r.nextInt(4))),
        ATTACHMENT(r -> com.tacz.guns.api.item.builder.AttachmentItemBuilder.create()
                .setId(TaczGuns.id(ATTACHMENTS[r.nextInt(ATTACHMENTS.length)])).build()),
        GUN(CityLoot::gun),
        RARE(r -> new ItemStack(Items.GOLDEN_APPLE)),
        /** Schrott: Rohstoffe für Basis und Fahrzeuge (Stahl, Kupfer, Redstone, Eisen, Lapis, Kohle). */
        SCRAP(CityLoot::scrap),
        /** Ein Schatz: Diamanten, Netherit-Bruchstück, Wolfram, Hartmetall, ein Bauplan-Datenchip oder eine starke Waffe. */
        TREASURE(CityLoot::treasure);

        final Function<RandomSource, ItemStack> roll;

        Kind(Function<RandomSource, ItemStack> roll) {
            this.roll = roll;
        }
    }

    /**
     * Themen: welche Funde wie oft (Gewichte in der Reihenfolge von {@link Kind}: Patronen, Essen, Material, Sanität,
     * Granaten, Smaragde, Aufsätze, Waffen, Seltenes, Schrott, Schätze). "city" gilt für Kisten ohne eigenes Thema.
     * Munition gibt es reichlich, damit man draußen nicht ständig zurück muss. Schätze liegen vor allem in der
     * Megastruktur, in Bibliotheken und Bürotürmen (Tresore), in Lost-Cities-Städten und Verliesen.
     */
    public static final java.util.Map<String, int[]> THEMES = java.util.Map.of(
            "city", new int[]{40, 25, 18, 10, 6, 8, 4, 3, 1, 10, 0},
            "house", new int[]{35, 22, 15, 12, 3, 8, 3, 2, 0, 8, 0},
            "office", new int[]{30, 6, 20, 10, 3, 22, 5, 2, 1, 12, 1},
            "kitchen", new int[]{8, 80, 4, 4, 0, 2, 0, 0, 2, 2, 0},
            "bathroom", new int[]{8, 6, 4, 80, 0, 2, 0, 0, 0, 2, 0},
            "car", new int[]{40, 6, 20, 8, 10, 4, 7, 5, 0, 25, 1},
            "books", new int[]{20, 4, 10, 6, 2, 40, 12, 2, 4, 2, 6},
            "mega", new int[]{30, 0, 5, 5, 10, 5, 22, 18, 5, 12, 12},
            "lostcity", new int[]{40, 20, 15, 10, 6, 8, 5, 4, 1, 12, 3});

    private static ItemStack pickOf(RandomSource r, Item[] items, int min, int max) {
        return new ItemStack(items[r.nextInt(items.length)], min + r.nextInt(max - min + 1));
    }

    private static ItemStack sbw(String id, int n) {
        Item it = SbwSupplies.sbw(id);
        return it == Items.AIR ? new ItemStack(Items.BREAD, n) : new ItemStack(it, n);
    }

    static final String[] STRONG_GUNS = de.masbw.combat.Warzone.with(new String[]{"hk416d", "scar_l", "g36k", "m249", "pkm", "mk14",
            "scar_mk20", "ai_awp"}, de.masbw.combat.Warzone.LOOT_STRONG);

    static ItemStack scrap(RandomSource r) {
        return switch (r.nextInt(6)) {
            case 0 -> sbw("steel_ingot", 1 + r.nextInt(3));
            case 1 -> new ItemStack(Items.COPPER_INGOT, 3 + r.nextInt(6));
            case 2 -> new ItemStack(Items.REDSTONE, 3 + r.nextInt(6));
            case 3 -> new ItemStack(Items.IRON_INGOT, 2 + r.nextInt(4));
            case 4 -> new ItemStack(Items.LAPIS_LAZULI, 2 + r.nextInt(5));
            default -> new ItemStack(Items.COAL, 3 + r.nextInt(6));
        };
    }

    static ItemStack treasure(RandomSource r) {
        int pick = r.nextInt(13);
        if (pick < 3) return new ItemStack(Items.DIAMOND, 1 + r.nextInt(3));
        if (pick < 4) return new ItemStack(Items.NETHERITE_SCRAP);
        if (pick < 6) return sbw("tungsten_ingot", 3 + r.nextInt(4));
        if (pick < 8) return sbw("cemented_carbide_ingot", 2 + r.nextInt(3));
        if (pick < 10) return sbw(pick == 9 && r.nextInt(3) == 0 ? "rare_blueprint_data_chip" : "common_blueprint_data_chip", 1);
        ItemStack g = TaczGuns.forDrop(TaczGuns.pick(java.util.List.of(STRONG_GUNS), r, 1f));
        IGun ig = IGun.getIGunOrNull(g);
        if (ig == null) return new ItemStack(Items.DIAMOND, 2);
        ig.setCurrentAmmoCount(g, TaczGuns.magazine(g));
        return g;
    }

    /** Eine Waffe, meist eine Pistole, ohne Reserve und mit einem angebrochenen Magazin. */
    private static ItemStack gun(RandomSource r) {
        String[] pool = r.nextInt(3) == 0 ? LONG_GUNS : PISTOLS;
        ItemStack g = TaczGuns.forDrop(TaczGuns.pick(java.util.List.of(pool), r, 1f));
        IGun ig = IGun.getIGunOrNull(g);
        if (ig == null) return SbwSupplies.taczAmmo("9mm", 15);
        ig.setCurrentAmmoCount(g, r.nextInt(Math.max(1, TaczGuns.magazine(g)) + 1));
        return g;
    }

    /** Nur für die Tests: feste Wahrscheinlichkeit statt der Einstellung (die Konfigdatei bleibt unberührt). */
    public static Double testChance;

    /** Was eine Kiste bekommt: mit der eingestellten Wahrscheinlichkeit ein bis drei Funde nach dem Thema. */
    public static List<ItemStack> roll(RandomSource r, String theme) {
        List<ItemStack> out = new ArrayList<>();
        double chance = testChance != null ? testChance : Config.CITY_LOOT_CHANCE.get();
        if (!Config.CITY_LOOT.get() || r.nextDouble() >= chance) return out;
        int[] w = THEMES.getOrDefault(theme, THEMES.get("city"));
        int total = 0;
        for (int x : w) total += x;
        int n = 1 + r.nextInt(3);
        for (int i = 0; i < n; i++) {
            int pick = r.nextInt(total);
            for (Kind k : Kind.values()) {
                if ((pick -= w[k.ordinal()]) < 0) {
                    ItemStack st = k.roll.apply(r);
                    if (!st.isEmpty()) out.add(st);
                    break;
                }
            }
        }
        return out;
    }

    static boolean lootable(BlockEntity be) {
        return be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity;
    }

    /** Füllt die Kiste, wenn sie in einer Sperrzone steht und noch nicht durchsucht wurde. Gibt zurück, ob sie etwas bekam. */
    public static boolean fill(ServerLevel level, BlockPos pos, @javax.annotation.Nullable net.minecraft.world.entity.player.Player who) {
        if (!Config.CITY_LOOT.get()) return false;
        BlockEntity be = level.getBlockEntity(pos);
        if (!lootable(be) || be.getPersistentData().getBoolean(SEEN)) return false;
        if (!Sperrzonen.blocked(level, pos.getX(), pos.getZ(), 0)) return false;
        be.getPersistentData().putBoolean(SEEN, true);
        be.setChanged();
        // Kisten mit Beutetabelle (die Kisten der Map Mosslorn) bekommen ihre Stadtbeute über die Tabelle selbst
        // (CityLootModifier, nach Thema); hier nur die ohne
        if (be instanceof RandomizableContainerBlockEntity rc && hasLootTable(rc)) return false;
        Container c = (Container) be;
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).isEmpty()) free.add(i);
        boolean any = false;
        for (ItemStack st : roll(level.random, "city")) {
            if (free.isEmpty()) break;
            c.setItem(free.remove(level.random.nextInt(free.size())), st);
            any = true;
        }
        return any;
    }

    private static boolean hasLootTable(RandomizableContainerBlockEntity rc) {
        net.minecraft.nbt.CompoundTag t = rc.saveWithoutMetadata();
        return t.contains("LootTable");
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void open(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel sl) || e.getEntity().isSpectator()) return;
        fill(sl, e.getPos(), e.getEntity());
    }

    /** Selbst aufgestellte Kisten bleiben, wie sie sind. */
    @SubscribeEvent
    public static void placed(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof ServerLevel sl)) return;
        BlockEntity be = sl.getBlockEntity(e.getPos());
        if (lootable(be)) {
            be.getPersistentData().putBoolean(SEEN, true);
            be.setChanged();
        }
    }
}
