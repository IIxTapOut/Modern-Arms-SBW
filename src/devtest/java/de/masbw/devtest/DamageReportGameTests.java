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
        // gemessen: echter Beschuss
        b.append("\n== Gemessen (echter Beschuss, Schaden nach Rüstung)\n");
        Vec3 sp = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 1)));
        SoldierEntity soldier = SoldierEntity.create(sl, SoldierRole.RIFLEMAN, sp, UUID.randomUUID());
        soldier.setItemSlot(EquipmentSlot.MAINHAND, TaczGuns.create("m4a1", 1f));
        MercenaryEntity merc = ModRegistry.MERCENARY.get().create(sl);
        Vec3 mp = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 1, 1)));
        merc.moveTo(mp.x, mp.y, mp.z, 0f, 0f);
        merc.setRole(MercenaryRole.RIFLEMAN);
        merc.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(mp)), MobSpawnType.MOB_SUMMONED, null, null);
        sl.addFreshEntity(merc);
        merc.setItemSlot(EquipmentSlot.MAINHAND, TaczGuns.create("ak47", fm));
        MercenaryEntity shotgun = ModRegistry.MERCENARY.get().create(sl);
        Vec3 gp = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(7, 1, 1)));
        shotgun.moveTo(gp.x, gp.y, gp.z, 0f, 0f);
        shotgun.setRole(MercenaryRole.RIFLEMAN);
        shotgun.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(gp)), MobSpawnType.MOB_SUMMONED, null, null);
        sl.addFreshEntity(shotgun);
        shotgun.setItemSlot(EquipmentSlot.MAINHAND, TaczGuns.create("m870", fm));
        Zombie za = husk(sl, h.absolutePos(new BlockPos(4, 1, 11)), false);
        Zombie zm = husk(sl, h.absolutePos(new BlockPos(1, 1, 11)), true);
        Zombie zs = husk(sl, h.absolutePos(new BlockPos(7, 1, 9)), false);
        for (Zombie z : new Zombie[]{za, zm, zs}) {
            HITS.put(z.getUUID(), new ArrayList<>());
            BULLETS.put(z.getUUID(), new ArrayList<>());
        }
        soldier.setTarget(za);
        merc.setTarget(zm);
        long[] last = {System.nanoTime()};
        int[] ticks = {0};
        h.onEachTick(() -> {
            long wait = 50_000_000L - (System.nanoTime() - last[0]);
            if (wait > 0) try {
                Thread.sleep(wait / 1_000_000L, (int) (wait % 1_000_000L));
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            last[0] = System.nanoTime();
            ticks[0]++;
            if (za.isAlive()) soldier.setTarget(za);
            if (zm.isAlive()) merc.setTarget(zm);
            if (zs.isAlive()) shotgun.setTarget(zs);
        });
        h.succeedWhen(() -> {
            if ((za.isAlive() || zm.isAlive() || zs.isAlive()) && ticks[0] < 1000) throw new net.minecraft.gametest.framework.GameTestAssertException("läuft");
            b.append(line("Soldat (M4A1) gegen Zombie", HITS.get(za.getUUID()), za));
            b.append(line("Söldner (AK-47) gegen Wüstenzombie in Eisenrüstung (wie du)", HITS.get(zm.getUUID()), zm));
            b.append(line("Söldner (M870, 10 Blöcke) gegen Zombie", HITS.get(zs.getUUID()), zs));
            b.append("  Kugeln laut TaCZ (Grundschaden, K = Kopf): Soldat ").append(BULLETS.get(za.getUUID()))
                    .append(" | Söldner AK ").append(BULLETS.get(zm.getUUID())).append(" | Söldner M870 ").append(BULLETS.get(zs.getUUID())).append('\n');
            HITS.clear();
            BULLETS.clear();
            shotgun.discard();
            zs.discard();
            soldier.discard();
            merc.discard();
            za.discard();
            zm.discard();
            try {
                Files.writeString(new File(sl.getServer().getServerDirectory(), "schaden.txt").toPath(), b.toString());
            } catch (IOException ex) {
                throw new RuntimeException(ex);
            }
            MaSbw.LOG.info("Schadensbericht:\n{}", b);
        });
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
