package de.masbw.devtest;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.combat.TaczGuns;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.MercenaryRole;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import de.masbw.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Schadensbericht (nicht Pflicht): Wer braucht wie viele Treffer für wen? Schreibt run-gametest/schaden.txt.
 * <ol>
 *     <li>Gerechnet aus den TaCZ-Daten jeder Waffe (Schaden je Kugel, Anteil gegen Rüstung, Kadenz) und unseren Faktoren
 *     (Soldaten {@link Config#SOLDIER_DAMAGE}, Söldner {@link Config#MERCENARY_DAMAGE}), gegen Zombie, Söldner, eigenen
 *     Soldaten und den Spieler ohne und mit Rüstung.</li>
 *     <li>Gemessen: Ein Soldat und ein Söldner schießen echt auf Wüstenzombies, einer davon in Eisenrüstung (steht für
 *     den Spieler: 20 Leben wie er). Gezählt wird der Schaden nach Rüstung.</li>
 * </ol>
 */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = MaSbw.MODID)
public class DamageReportGameTests {
    static final Map<UUID, List<Float>> HITS = new HashMap<>();

    /** Je Ziel die Kugeln laut TaCZ: Grundschaden, Kopfschuss. */
    static final Map<UUID, List<String>> BULLETS = new HashMap<>();

    @SubscribeEvent
    public static void bullet(com.tacz.guns.api.event.common.EntityHurtByGunEvent.Post e) {
        if (e.getHurtEntity() == null) return;
        List<String> l = BULLETS.get(e.getHurtEntity().getUUID());
        if (l != null) l.add(String.format(Locale.ROOT, "%.1f%s", e.getBaseAmount(), e.isHeadShot() ? "K" : ""));
    }

    @SubscribeEvent
    public static void damaged(LivingDamageEvent e) {
        List<Float> l = HITS.get(e.getEntity().getUUID());
        if (l != null) l.add(e.getAmount());
    }

    /** Ziel: Leben, Rüstung, Härte. */
    record Target(String name, float hp, float armor, float tough) {}

    static float afterArmor(float dmg, float ignore, Target t) {
        float normal = dmg * (1 - ignore), through = dmg * ignore;
        return CombatRules.getDamageAfterAbsorb(normal, t.armor, t.tough) + through;
    }

    static float[] armorOf(String... ids) {
        float a = 0, tg = 0;
        for (String id : ids) {
            var it = BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(id));
            if (it instanceof ArmorItem ai) {
                a += ai.getDefense();
                tg += ai.getToughness();
            }
        }
        return new float[]{a, tg};
    }

    /**
     * Schadensfaktoren im Moment des Treffers: Soldaten 70 % (der Spieler ist der Stärkste), Söldner 45 %, ihre
     * Schrotflinten davon ein Viertel, Plünderer drei Viertel. Gilt auch für Waffen, die noch einen alten Faktor tragen.
     */
    @GameTest(template = "range", timeoutTicks = 20, batch = "damage_factors")
    public static void damageFactors(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        SoldierEntity s = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 1))), UUID.randomUUID());
        s.setItemSlot(EquipmentSlot.MAINHAND, TaczGuns.create("m4a1", 1f)); // alter Faktor 1,0 in der Waffe
        MercenaryEntity m = ModRegistry.MERCENARY.get().create(sl);
        m.moveTo(h.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        sl.addFreshEntity(m);
        try {
            h.assertTrue(Math.abs(de.masbw.combat.CombatEvents.liveFactor(s) - 0.7f) < 1e-4, "Soldat 70 %: " + de.masbw.combat.CombatEvents.liveFactor(s));
            m.setItemSlot(EquipmentSlot.MAINHAND, TaczGuns.create("ak47", 1f));
            h.assertTrue(Math.abs(de.masbw.combat.CombatEvents.liveFactor(m) - 0.45f) < 1e-4, "Söldner 45 %");
            m.setItemSlot(EquipmentSlot.MAINHAND, TaczGuns.create("m870", 1f));
            h.assertTrue(Math.abs(de.masbw.combat.CombatEvents.liveFactor(m) - 0.45f * MercenaryEntity.SHOTGUN_DAMAGE) < 1e-4, "Söldner-Schrot");
            m.makeLooter(sl.random);
            h.assertTrue(de.masbw.combat.CombatEvents.liveFactor(m) <= 0.45f * MercenaryEntity.LOOTER_DAMAGE + 1e-4, "Plünderer");
        } finally {
            s.discard();
            m.discard();
        }
        h.succeed();
    }

    @GameTest(template = "range", timeoutTicks = 1200, batch = "report_damage", required = false)
    public static void damageReport(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        StringBuilder b = new StringBuilder();
        float fs = Config.SOLDIER_DAMAGE.get().floatValue(), fm = Config.MERCENARY_DAMAGE.get().floatValue();
        float[] vvp = armorOf("vvp:multicamhelmet", "vvp:multicamchest");
        float[] pmc = armorOf("vvp:pmc_helmet", "vvp:pmc_chest");
        List<Target> targets = List.of(
                new Target("Zombie", 20, 2, 0),
                new Target("Söldner (Schütze)", 24, 2, 0),
                new Target("dein Soldat (Schütze)", 30, 4, 0),
                new Target("du ohne Rüstung", 20, 0, 0),
                new Target("du in Eisen", 20, 15, 0),
                new Target("du in Diamant", 20, 20, 8),
                new Target("du mit VVP Multicam Helm+Weste", 20, vvp[0], vvp[1]),
                new Target("du mit VVP PMC Helm+Weste", 20, pmc[0], pmc[1]));
        b.append("Faktoren: Spieler 1.0, Soldaten ").append(fs).append(", Söldner ").append(fm).append(" (Söldner-Kopfschuss höchstens 1,25)\n");
        b.append(String.format(Locale.ROOT, "VVP-Rüstung: Multicam %.0f Rüstung/%.0f Härte, PMC %.0f/%.0f%n%n", vvp[0], vvp[1], pmc[0], pmc[1]));
        Object[][] shooters = {
                {"Spieler", 1f, List.of("glock_17", "hk_mp5a5", "m4a1", "ak47", "m870", "ai_awp")},
                {"Soldat", fs, List.of("m4a1", "hk416d", "m249", "mk14", "hk_mp5a5", "m870")},
                {"Söldner", fm, List.of("glock_17", "uzi", "ak47", "m870", "svd", "rpk")}};
        for (Object[] sh : shooters) {
            float f = (float) sh[1];
            b.append("== ").append(sh[0]).append('\n');
            @SuppressWarnings("unchecked") List<String> guns = (List<String>) sh[2];
            for (String g : guns) {
                var d = TaczGuns.data(TaczGuns.create(g, 1f));
                if (d.isEmpty()) {
                    b.append("  ").append(g).append(": unbekannt\n");
                    continue;
                }
                var gd = d.get();
                var bd = gd.getBulletData();
                float per = bd.getDamageAmount() * Math.max(1, bd.getBulletAmount()) * f;
                float ign = bd.getExtraDamage() == null ? 0 : bd.getExtraDamage().getArmorIgnore();
                int rpm = Math.max(1, gd.getRoundsPerMinute());
                b.append(String.format(Locale.ROOT, "  %-10s %5.1f je Schuss%s, %3.0f %% durch Rüstung, %4d Schuss/min:", g, per,
                        bd.getBulletAmount() > 1 ? " (" + bd.getBulletAmount() + " Schrot)" : "", ign * 100, rpm));
                for (Target t : targets) {
                    if (t.name.startsWith("du") && !"Söldner".equals(sh[0]) && !t.name.equals("du ohne Rüstung")) continue;
                    float hit = afterArmor(per, ign, t);
                    int n = (int) Math.ceil(t.hp / Math.max(0.01f, hit));
                    b.append(String.format(Locale.ROOT, " %s %d (%.1f s)", t.name, n, (n - 1) * 60f / rpm)).append(';');
                }
                b.append('\n');
            }
            b.append('\n');
        }
        // Zombie im Nahkampf gegen den Spieler (Wüstenzombie: 3 Angriff, Schwierigkeit leicht/normal/schwer)
        b.append("== Zombie (Nahkampf, 3 Angriff) gegen dich: Schläge bis tot\n");
        for (Target t : targets)
            if (t.name.startsWith("du")) {
                b.append("  ").append(t.name).append(':');
                for (Object[] diff : new Object[][]{{"leicht", 2.5f}, {"normal", 3f}, {"schwer", 4.5f}}) {
                    float hit = CombatRules.getDamageAfterAbsorb((float) diff[1], t.armor, t.tough);
                    b.append(String.format(Locale.ROOT, " %s %d (%.1f je Schlag)", diff[0], (int) Math.ceil(20 / hit), hit));
                }
                b.append('\n');
            }
        try {
            Files.writeString(new File(sl.getServer().getServerDirectory(), "schaden.txt").toPath(), b.toString());
        } catch (IOException ex) {
            throw new RuntimeException(ex);
        }
        h.succeed();
    }

    /**
     * Ein Duell, allein in seinem Testlauf: Schütze (Soldat oder Söldner mit dieser Waffe) gegen einen Wüstenzombie mit
     * 20 Leben wie der Spieler, auf diese Entfernung, ohne oder mit Eisenrüstung. Gezählt werden die Schüsse (Ticks mit
     * Schaden) und der Schaden nach Rüstung; das Ergebnis kommt an run-gametest/schaden.txt angehängt.
     */
    static void duel(GameTestHelper h, String label, boolean soldier, String gun, int dist, boolean iron) {
        ServerLevel sl = h.getLevel();
        float fm = Config.MERCENARY_DAMAGE.get().floatValue();
        Vec3 sp = CombatGameTests.at(h, 4, 1);
        LivingEntity shooter;
        if (soldier) {
            SoldierEntity s = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, sp, UUID.randomUUID());
            s.setItemSlot(EquipmentSlot.MAINHAND, TaczGuns.create(gun, 1f));
            shooter = s;
        } else {
            MercenaryEntity m = ModRegistry.MERCENARY.get().create(sl);
            m.moveTo(sp.x, sp.y, sp.z, 0f, 0f);
            m.setRole(MercenaryRole.RIFLEMAN);
            m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(sp)), MobSpawnType.MOB_SUMMONED, null, null);
            sl.addFreshEntity(m);
            m.setItemSlot(EquipmentSlot.MAINHAND, TaczGuns.create(gun, fm));
            shooter = m;
        }
        Zombie z = husk(sl, BlockPos.containing(CombatGameTests.at(h, 4, 1 + dist)), iron);
        Map<Long, Float> perTick = new java.util.TreeMap<>();
        HITS.put(z.getUUID(), new ArrayList<>());
        long[] last = {System.nanoTime()};
        int[] ticks = {0};
        float[] hp = {z.getHealth()};
        h.onEachTick(() -> {
            long wait = 50_000_000L - (System.nanoTime() - last[0]);
            if (wait > 0) try {
                Thread.sleep(wait / 1_000_000L, (int) (wait % 1_000_000L));
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            last[0] = System.nanoTime();
            ticks[0]++;
            if (z.isAlive() && shooter instanceof net.minecraft.world.entity.Mob mob) mob.setTarget(z);
            if (z.getHealth() < hp[0]) perTick.merge(sl.getGameTime(), hp[0] - z.getHealth(), Float::sum);
            hp[0] = z.getHealth();
        });
        h.succeedWhen(() -> {
            if (z.isAlive() && ticks[0] < 600) throw new net.minecraft.gametest.framework.GameTestAssertException("läuft");
            if (!z.isAlive() && hp[0] > 0) perTick.merge(sl.getGameTime(), hp[0], Float::sum);
            StringBuilder b = new StringBuilder();
            b.append(String.format(Locale.ROOT, "  %s: %d Schüsse trafen, Schaden je Schuss %s, Ziel %s nach %.1f s%n", label, perTick.size(),
                    perTick.values().stream().map(v -> String.format(Locale.ROOT, "%.1f", v)).toList(),
                    z.isAlive() ? "lebt (" + z.getHealth() + ")" : "tot", ticks[0] / 20f));
            HITS.remove(z.getUUID());
            shooter.discard();
            z.discard();
            try {
                Files.writeString(new File(sl.getServer().getServerDirectory(), "schaden-duelle.txt").toPath(), b.toString(),
                        java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
            } catch (IOException ex) {
                throw new RuntimeException(ex);
            }
            MaSbw.LOG.info("Duell: {}", b.toString().trim());
        });
    }

    @GameTest(template = "range", timeoutTicks = 700, batch = "report_damage_a", required = false)
    public static void duelSoldierZombie(GameTestHelper h) {
        duel(h, "dein Soldat (M4A1, 70 %) gegen Zombie, 10 Blöcke", true, "m4a1", 10, false);
    }

    @GameTest(template = "range", timeoutTicks = 700, batch = "report_damage_b", required = false)
    public static void duelMercAkYou(GameTestHelper h) {
        duel(h, "Söldner (AK-47) gegen dich ohne Rüstung, 10 Blöcke", false, "ak47", 10, false);
    }

    @GameTest(template = "range", timeoutTicks = 700, batch = "report_damage_c", required = false)
    public static void duelMercAkIron(GameTestHelper h) {
        duel(h, "Söldner (AK-47) gegen dich in Eisen, 10 Blöcke", false, "ak47", 10, true);
    }

    @GameTest(template = "range", timeoutTicks = 700, batch = "report_damage_d", required = false)
    public static void duelMercShotgunClose(GameTestHelper h) {
        duel(h, "Söldner (M870) gegen dich ohne Rüstung, 3 Blöcke", false, "m870", 3, false);
    }

    @GameTest(template = "range", timeoutTicks = 700, batch = "report_damage_e", required = false)
    public static void duelMercPistol(GameTestHelper h) {
        duel(h, "Söldner (Glock 17) gegen dich ohne Rüstung, 10 Blöcke", false, "glock_17", 10, false);
    }

    static String line(String what, List<Float> hits, LivingEntity t) {
        double sum = 0;
        for (float f : hits) sum += f;
        return String.format(Locale.ROOT, "  %s: %d Treffer, im Schnitt %.1f, zusammen %.1f, Ziel %s%n", what, hits.size(),
                hits.isEmpty() ? 0 : sum / hits.size(), sum, t.isAlive() ? "lebt (" + t.getHealth() + ")" : "tot");
    }

    static Zombie husk(ServerLevel sl, BlockPos at, boolean iron) {
        Zombie z = EntityType.HUSK.create(sl);
        z.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180f, 0f);
        z.setNoAi(true);
        if (iron) {
            z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            z.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            z.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            z.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        }
        sl.addFreshEntity(z);
        return z;
    }
}
