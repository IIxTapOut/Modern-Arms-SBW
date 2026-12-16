package de.masbw.devtest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import de.masbw.MaSbw;
import de.masbw.combat.TaczGuns;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import de.masbw.skill.SkillDefs;
import de.masbw.skill.Skills;
import de.masbw.world.ZombieLoot;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Skillsystem und Zombie-Beute. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class SkillGameTests {

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = net.minecraftforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Schuetze"));
        p.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 1, 2))));
        return p;
    }

    /** Die drei Äste des Addons sind geladen, jede Voraussetzung gibt es, Plätze und Zahlen sind sinnvoll. */
    @GameTest(template = "range", timeoutTicks = 20, batch = "skills")
    public static void skillTreesLoad(GameTestHelper h) {
        SkillDefs.Book b = SkillDefs.book();
        h.assertTrue(b.trees().size() >= 3, "Äste: " + b.trees().size());
        h.assertTrue(b.skills().size() >= 16, "Skills: " + b.skills().size());
        int ranks = 0;
        for (SkillDefs.Skill s : b.skills().values()) {
            for (String r : s.requires()) h.assertTrue(b.skills().containsKey(r), s.id() + " braucht " + r);
            h.assertTrue(s.row() >= 0 && s.row() < 5 && s.col() >= 0 && s.col() < 3, s.id() + " Platz");
            h.assertTrue(!s.effects().isEmpty(), s.id() + " wirkt");
            ranks += s.max() * s.cost();
        }
        // Es gibt mehr Ränge als Punkte: man muss sich entscheiden
        h.assertTrue(ranks > Skills.maxLevel() + 5, "Ränge " + ranks + " gegen Punkte " + Skills.maxLevel());
        h.succeed();
    }

    /** Stufen: 30 EP für Stufe 1, je 10 mehr; Stufe 30 bei 5250 EP. */
    @GameTest(template = "range", timeoutTicks = 20, batch = "skills")
    public static void levelCurve(GameTestHelper h) {
        h.assertTrue(Skills.totalFor(1) == 30 && Skills.totalFor(2) == 70, "erste Stufen");
        h.assertTrue(Skills.totalFor(30) == 5250, "Stufe 30: " + Skills.totalFor(30));
        h.assertTrue(Skills.levelFor(29) == 0 && Skills.levelFor(30) == 1 && Skills.levelFor(69) == 1 && Skills.levelFor(70) == 2, "levelFor");
        h.assertTrue(Skills.levelFor(1_000_000) == Skills.maxLevel(), "Deckel");
        h.succeed();
    }

    /** Abschüsse geben EP, Ränge kosten Punkte und brauchen ihre Voraussetzung, Leben steigt, Zurücksetzen gibt alles zurück. */
    @GameTest(template = "range", timeoutTicks = 40, batch = "skills")
    public static void learnAndReset(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        ServerPlayer p = player(h);
        Skills.testSet(p, 0, Map.of());
        Husk z = EntityType.HUSK.create(sl);
        z.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 4))));
        z.finalizeSpawn(sl, sl.getCurrentDifficultyAt(z.blockPosition()), MobSpawnType.MOB_SUMMONED, null, null);
        sl.addFreshEntity(z);
        z.hurt(sl.damageSources().playerAttack(p), 1000);
        h.assertTrue(Skills.xp(p) == Skills.XP_ZOMBIE, "EP für einen Zombie: " + Skills.xp(p));
        Skills.testSet(p, Skills.totalFor(3), Map.of());
        h.assertTrue(Skills.level(p) == 3 && Skills.points(p) == 3, "Stufe 3, 3 Punkte: " + Skills.points(p));
        h.assertTrue(!Skills.learn(p, "masbw:sanitaeter"), "Feldsanitäter braucht Zäh und Stufe 4");
        h.assertTrue(Skills.learn(p, "masbw:zaeh") && Skills.learn(p, "masbw:zaeh"), "Zäh zweimal");
        h.assertTrue(Math.abs(p.getAttributeValue(Attributes.MAX_HEALTH) - 24) < 0.01, "Leben 24: " + p.getAttributeValue(Attributes.MAX_HEALTH));
        h.assertTrue(Skills.learn(p, "masbw:treffsicher") && !Skills.learn(p, "masbw:treffsicher"), "dritter Punkt, dann keiner mehr");
        h.assertTrue(Math.abs(Skills.gunFactor(p) - 1.03f) < 1e-4, "Waffenschaden +3 %");
        Skills.reset(p);
        h.assertTrue(Skills.points(p) == 3 && Math.abs(p.getAttributeValue(Attributes.MAX_HEALTH) - 20) < 0.01, "zurückgesetzt");
        h.succeed();
    }

    /** Zweite Chance fängt einen tödlichen Treffer ab, danach Abklingzeit. */
    @GameTest(template = "range", timeoutTicks = 20, batch = "skills")
    public static void secondChance(GameTestHelper h) {
        ServerPlayer p = player(h);
        Skills.testSet(p, Skills.totalFor(20), Map.of("masbw:zweite_chance", 1));
        var src = h.getLevel().damageSources().generic();
        p.setHealth(0.5f);
        h.assertTrue(net.minecraftforge.common.ForgeHooks.onLivingDeath(p, src), "erster tödlicher Treffer abgefangen");
        h.assertTrue(p.getHealth() == Skills.SECOND_CHANCE_HEALTH, "drei Herzen: " + p.getHealth());
        h.assertTrue(!net.minecraftforge.common.ForgeHooks.onLivingDeath(p, src), "gleich danach nicht noch einmal");
        h.succeed();
    }

    /** Ausbilder und Feuerleitung wirken auf die Soldaten des Spielers. */
    @GameTest(template = "range", timeoutTicks = 20, batch = "skills")
    public static void squadSkills(GameTestHelper h) {
        ServerPlayer p = player(h);
        Skills.testSet(p, Skills.totalFor(10), Map.of("masbw:ausbilder", 3, "masbw:feuerleitung", 2, "masbw:truppfuehrer", 1));
        SoldierEntity s = SoldierEntity.create(h.getLevel(), SoldierRole.RIFLEMAN, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 1, 3))), p.getUUID());
        double base = s.getMaxHealth();
        Skills.applySquad(s, p);
        h.assertTrue(Math.abs(s.getMaxHealth() - base * 1.3) < 0.01, "Leben ×1,3: " + base + " -> " + s.getMaxHealth());
        h.assertTrue(Math.abs(Skills.stat(p, "squad_damage") - 0.10) < 1e-6 && Skills.squadSize(p) == 1, "Schaden +10 %, ein Soldat mehr");
        h.succeed();
    }

    /** Ein Datenpaket kann einen Ast erweitern; fällt ein Skill weg, sind seine Punkte wieder frei. */
    @GameTest(template = "range", timeoutTicks = 20, batch = "skills")
    public static void dataPacksExtendTrees(GameTestHelper h) {
        Map<ResourceLocation, JsonElement> files = new HashMap<>();
        files.put(new ResourceLocation("test", "base"), JsonParser.parseString(
                "{\"name\":\"Basis\",\"skills\":[{\"id\":\"a\",\"max\":2,\"effects\":[{\"stat\":\"gun_damage\",\"per_rank\":0.1}]}]}"));
        files.put(new ResourceLocation("other", "more"), JsonParser.parseString(
                "{\"tree\":\"test:base\",\"skills\":[{\"id\":\"b\",\"requires\":[\"test:a\"],\"row\":1,\"effects\":[{\"attribute\":\"minecraft:generic.armor\",\"per_rank\":2}]}]}"));
        SkillDefs.Book b = SkillDefs.parse(files);
        h.assertTrue(b.trees().size() == 1 && b.of("test:base").size() == 2, "Ast mit zwei Skills: " + b.skills().keySet());
        h.assertTrue(b.skills().get("other:b").requires().contains("test:a"), "Voraussetzung über Namensräume");
        SkillDefs.Book roundTrip = SkillDefs.Book.load(b.save());
        h.assertTrue(roundTrip.skills().keySet().equals(b.skills().keySet()), "übers Netz unverändert");
        ServerPlayer p = player(h);
        Skills.testSet(p, Skills.totalFor(5), Map.of("masbw:zaeh", 2, "gibts:nicht", 3));
        h.assertTrue(Skills.points(p) == 3, "unbekannter Skill kostet nichts: " + Skills.points(p));
        h.succeed();
    }

    /** Zombie-Beute: nie mehr als ein Fund, Patronen einzeln (4 bis 10), meist für die eigene Waffe; Chance 0 gibt nichts. */
    @GameTest(template = "range", timeoutTicks = 20, batch = "skills")
    public static void zombieLoot(GameTestHelper h) {
        RandomSource r = RandomSource.create(7);
        ItemStack gun = TaczGuns.create("m4a1", 1f);
        ResourceLocation ammoId = TaczGuns.ammoId(gun);
        int items = 0, ammo = 0, own = 0;
        for (int i = 0; i < 1000; i++) {
            ItemStack st = ZombieLoot.roll(r, gun, 1.0);
            h.assertTrue(!st.isEmpty(), "Chance 1 gibt immer etwas");
            items++;
            var ia = com.tacz.guns.api.item.IAmmo.getIAmmoOrNull(st);
            if (ia != null) {
                ammo++;
                h.assertTrue(st.getCount() >= 4 && st.getCount() <= 10, "4 bis 10 Schuss: " + st.getCount());
                if (ia.getAmmoId(st).equals(ammoId)) own++;
            }
        }
        h.assertTrue(ammo > 350 && ammo < 550, "etwa 45 % Patronen: " + ammo);
        h.assertTrue(own > ammo / 2, "meist für die eigene Waffe: " + own + " von " + ammo);
        for (int i = 0; i < 200; i++) h.assertTrue(ZombieLoot.roll(r, gun, 0).isEmpty(), "Chance 0");
        h.succeed();
    }
}
