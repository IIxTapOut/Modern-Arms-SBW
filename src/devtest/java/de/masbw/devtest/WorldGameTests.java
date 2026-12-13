package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.combat.TaczGuns;
import de.masbw.entity.MercenaryEntity;
import de.masbw.registry.ModRegistry;
import de.masbw.world.CityLoot;
import de.masbw.world.Sperrzonen;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Sperrzonen, Stadtbeute, Zombies gegen alle. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class WorldGameTests {
    private static final String RANGE = "range";

    /** Eine Sperrzone um die Teststrecke, die am Ende wieder verschwindet. */
    private static Sperrzonen.Zone zoneHere(GameTestHelper h, int r) {
        BlockPos c = h.absolutePos(new BlockPos(4, 1, 6));
        var z = Sperrzonen.Zone.of(c.getX() - r, c.getZ() - r, c.getX() + r, c.getZ() + r);
        Sperrzonen s = Sperrzonen.get(h.getLevel());
        s.zones.add(z);
        return z;
    }

    private static void drop(GameTestHelper h, Sperrzonen.Zone z) {
        Sperrzonen.get(h.getLevel()).zones.remove(z);
    }

    /** In einer Sperrzone gibt es keine Auftragsorte, keine Außenposten und keine Basis. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "world_zone")
    public static void nothingIsBuiltInASperrzone(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos c = h.absolutePos(new BlockPos(4, 1, 6));
        var z = zoneHere(h, 400);
        try {
            var rnd = net.minecraft.util.RandomSource.create(7);
            for (int i = 0; i < 40; i++) {
                BlockPos s = de.masbw.devtest.Access.site(sl, c, rnd, 200, 900);
                h.assertTrue(s == null || !Sperrzonen.blocked(sl, s.getX(), s.getZ(), 0), "Auftragsort in der Sperrzone: " + s);
            }
            h.assertTrue(de.masbw.devtest.Access.site(sl, c, rnd, 0, 300) == null, "ganz in der Sperrzone gibt es keinen Ort");
            h.assertTrue(Sperrzonen.blocked(sl, c.getX() + 399, c.getZ(), 0) && !Sperrzonen.blocked(sl, c.getX() + 401, c.getZ(), 0),
                    "Grenze genau");
            h.assertTrue(Sperrzonen.overlaps(sl, c.getX() + 350, c.getZ(), c.getX() + 500, c.getZ() + 10), "Rechteck ragt hinein");
        } finally {
            drop(h, z);
        }
        h.succeed();
    }

    /** Ein Fass in der Sperrzone bekommt beim ersten Öffnen Stadtbeute, ein zweites Mal nicht; draußen gar nichts. */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "world_loot")
    public static void barrelsInTheCityHaveLoot(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        CityLoot.testChance = 1.0;
        BlockPos in = new BlockPos(2, 1, 2), out = new BlockPos(6, 1, 2);
        h.setBlock(in, Blocks.BARREL);
        h.setBlock(out, Blocks.BARREL);
        BlockPos inA = h.absolutePos(in), outA = h.absolutePos(out);
        var z = Sperrzonen.Zone.of(inA.getX() - 1, inA.getZ() - 1, inA.getX() + 1, inA.getZ() + 1);
        Sperrzonen.get(sl).zones.add(z);
        try {
            h.assertTrue(CityLoot.fill(sl, inA, null), "das Fass in der Stadt bekommt etwas");
            h.assertTrue(!CityLoot.fill(sl, inA, null), "nur beim ersten Öffnen");
            h.assertTrue(!CityLoot.fill(sl, outA, null), "draußen nichts");
            var barrel = (BarrelBlockEntity) sl.getBlockEntity(inA);
            int n = 0;
            for (int i = 0; i < barrel.getContainerSize(); i++) if (!barrel.getItem(i).isEmpty()) n++;
            h.assertTrue(n >= 1 && n <= 3, "ein bis drei Funde: " + n);
            // viele Würfe: von allem etwas, auch Patronen und Waffen
            var rnd = net.minecraft.util.RandomSource.create(3);
            int ammo = 0, guns = 0;
            for (int i = 0; i < 400; i++)
                for (ItemStack st : CityLoot.roll(rnd, "city")) {
                    if (TaczGuns.isGun(st)) guns++;
                    if (st.hasTag() && st.getTag().contains("AmmoId")) ammo++;
                }
            h.assertTrue(ammo > 100 && guns > 3, "Patronen " + ammo + ", Waffen " + guns);
        } finally {
            Sperrzonen.get(sl).zones.remove(z);
            CityLoot.testChance = null;
        }
        h.succeed();
    }

    /** Die Kisten der Map mit kaputtem Tabellennamen bekommen über die Beutetabelle Stadtbeute (Thema Haus). */
    @GameTest(template = RANGE, timeoutTicks = 20, batch = "world_loot")
    public static void mapLootTablesGetCityLoot(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        CityLoot.testChance = 1.0;
        try {
            var table = sl.getServer().getLootData().getLootTable(new ResourceLocation("minecraft", "chests/loot_table_name"));
            int items = 0;
            for (int i = 0; i < 20; i++) {
                LootParams p = new LootParams.Builder(sl).withParameter(LootContextParams.ORIGIN, h.absoluteVec(new Vec3(1, 1, 1)))
                        .create(LootContextParamSets.CHEST);
                items += table.getRandomItems(p).size();
            }
            h.assertTrue(items >= 20, "Stadtbeute aus der Tabelle: " + items);
        } finally {
            CityLoot.testChance = null;
        }
        h.succeed();
    }

    /** Ein Wüstenzombie geht auf einen Söldner los, und der Söldner wehrt sich. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "world_zombie")
    public static void zombiesAndMercenariesFight(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        MercenaryEntity m = ModRegistry.MERCENARY.get().create(sl);
        Vec3 p = CombatGameTests.at(h, 4, 1);
        m.moveTo(p.x, p.y, p.z, 0f, 0f);
        m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(p)), MobSpawnType.MOB_SUMMONED, null, null);
        sl.addFreshEntity(m);
        Zombie z = EntityType.HUSK.create(sl); // Wüstenzombie: verbrennt nicht in der Sonne
        Vec3 q = CombatGameTests.at(h, 4, 10);
        z.moveTo(q.x, q.y, q.z, 180f, 0f);
        sl.addFreshEntity(z);
        h.succeedWhen(() -> h.assertTrue(z.getTarget() == m && (m.getTarget() == z || !z.isAlive()),
                "Zombie greift an (" + z.getTarget() + "), Söldner wehrt sich (" + m.getTarget() + ")"));
    }
}
