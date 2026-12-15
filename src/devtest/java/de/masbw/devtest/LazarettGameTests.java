package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import de.masbw.fob.FobManager;
import de.masbw.soldier.Lazarett;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Feste Soldaten fallen nicht: Lazarett statt Tod, zurück an der Sanitätsstation. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class LazarettGameTests {

    @GameTest(template = "range", timeoutTicks = 80, batch = "lazarett")
    public static void soldiersGoToHospitalInsteadOfDying(GameTestHelper h) {
        var sl = h.getLevel();
        BlockPos origin = h.absolutePos(new BlockPos(0, 1, 0)).offset(9000, 0, 0);
        Object[] old = FobManager.pretendBase(sl, origin, origin.getY() - 1);
        var stages = FobManager.testStages(sl);
        boolean had = stages.contains("medical_1");
        if (!had) stages.add("medical_1");
        int[] r = de.masbw.fob.FobPlan.get(sl.getServer()).plots.get("medical");
        BlockPos st = FobManager.world(sl, (r[0] + r[2]) / 2, 0, (r[1] + r[3]) / 2);
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++) sl.setChunkForced((st.getX() >> 4) + x, (st.getZ() >> 4) + z, true);
        UUID owner = UUID.randomUUID();
        Lazarett laz = Lazarett.get(sl);
        int before = laz.patients.size();
        UUID[] id = new UUID[1];
        Runnable cleanup = () -> {
            while (laz.patients.size() > before) laz.patients.remove(laz.patients.size() - 1);
            if (!had) stages.remove("medical_1");
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++) sl.setChunkForced((st.getX() >> 4) + x, (st.getZ() >> 4) + z, false);
            FobManager.restoreBase(sl, old);
        };
        try {
            SoldierEntity s = SoldierEntity.create(sl, SoldierRole.MEDIC, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 6))), owner);
            s.setCustomName(Component.literal("Gefreiter Krause"));
            id[0] = s.getUUID();
            s.hurt(sl.damageSources().generic(), 10000f);
            h.assertTrue(s.isRemoved(), "aus der Welt genommen");
            h.assertTrue(Lazarett.count(sl, owner) == 1, "liegt im Lazarett und zählt zum Limit");
            // Besatzung (garrison) fällt wie bisher
            SoldierEntity crew = SoldierEntity.garrison(sl, owner, 7, SoldierRole.RIFLEMAN, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 1, 6))), 0f);
            crew.hurt(sl.damageSources().generic(), 10000f);
            h.assertTrue(Lazarett.count(sl, owner) == 1, "Besatzung kommt nicht ins Lazarett");
            crew.discard();
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
        // nach der Genesung (hier sofort) zurück an der Sanitätsstation
        h.runAtTickTime(30, () -> {
            laz.patients.get(laz.patients.size() - 1).ready = sl.getGameTime();
            Lazarett.release(sl);
        });
        h.runAtTickTime(45, () -> {
            try {
                h.assertTrue(Lazarett.count(sl, owner) == 0, "entlassen");
                var back = sl.getEntity(id[0]);
                h.assertTrue(back instanceof SoldierEntity, "derselbe Soldat ist zurück");
                SoldierEntity b = (SoldierEntity) back;
                h.assertTrue(b.isAlive() && b.getHealth() == b.getMaxHealth(), "mit vollem Leben");
                h.assertTrue("Gefreiter Krause".equals(b.getCustomName() == null ? "" : b.getCustomName().getString()), "mit seinem Namen");
                h.assertTrue(b.role() == SoldierRole.MEDIC && owner.equals(b.getOwnerUUID()), "Rolle und Kommandeur bleiben");
                h.assertTrue(b.position().distanceTo(Vec3.atCenterOf(st)) < 12, "an der Sanitätsstation: " + b.blockPosition() + " / " + st);
                b.discard();
            } finally {
                cleanup.run();
            }
            h.succeed();
        });
    }

    /**
     * Erfahrung: Angeworbene Soldaten heißen „Rang Nachname“; Abschüsse befördern sie (10 → Gefreiter), mit mehr Leben und
     * weniger Streuung. Der Rang übersteht das Lazarett (er steckt in den gespeicherten Daten).
     */
    @GameTest(template = "range", timeoutTicks = 20, batch = "lazarett_rang")
    public static void killsPromoteSoldiers(GameTestHelper h) {
        var sl = h.getLevel();
        var p = net.minecraftforge.common.util.FakePlayerFactory.get(sl, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Kommandeur"));
        SoldierEntity s = SoldierEntity.recruit(p, SoldierRole.RIFLEMAN, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 6))));
        try {
            String name = s.getCustomName() == null ? "" : s.getCustomName().getString();
            h.assertTrue(name.startsWith("Rekrut ") || name.startsWith("Recruit "), "Name mit Rang: " + name);
            float hp0 = s.getMaxHealth(), sp0 = s.spread(false);
            s.setXp(9);
            var husk = h.spawn(net.minecraft.world.entity.EntityType.HUSK, new BlockPos(6, 1, 6));
            husk.hurt(sl.damageSources().mobAttack(s), 1000f);
            h.assertTrue(s.rank() == 1, "befördert nach dem zehnten Abschuss: Rang " + s.rank() + ", " + s.xp() + " Erfahrung");
            String now = s.getCustomName().getString();
            h.assertTrue(now.startsWith("Gefreiter ") || now.startsWith("Private "), "Name: " + now);
            h.assertTrue(s.getMaxHealth() == hp0 + SoldierEntity.HEALTH_PER_RANK, "mehr Leben: " + s.getMaxHealth());
            h.assertTrue(s.spread(false) < sp0, "ruhigere Hand");
            var tag = new net.minecraft.nbt.CompoundTag();
            s.saveWithoutId(tag);
            h.assertTrue(tag.getInt("Xp") == 10 && !tag.getString("Surname").isEmpty(), "Erfahrung und Name gespeichert");
        } finally {
            s.discard();
        }
        h.succeed();
    }

    /**
     * Rüstung: Rechtsklick mit einem Brustpanzer zieht ihn dem Soldaten an, das Kettenhemd kommt zurück; die Rüstung
     * zählt. Schleichend mit leerer Hand gibt er alles ab.
     */
    @GameTest(template = "range", timeoutTicks = 30, batch = "lazarett_ruestung")
    public static void soldiersWearGivenArmor(GameTestHelper h) {
        var sl = h.getLevel();
        var p = net.minecraftforge.common.util.FakePlayerFactory.get(sl, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Kommandeur"));
        p.getInventory().clearContent();
        SoldierEntity s = SoldierEntity.recruit(p, SoldierRole.RIFLEMAN, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 6))));
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        int[] before = {0};
        h.runAtTickTime(2, () -> {
            before[0] = s.getArmorValue();
            p.setItemInHand(hand, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE));
            s.mobInteract(p, hand);
            h.assertTrue(s.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE), "trägt Diamant");
            h.assertTrue(p.getInventory().contains(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CHAINMAIL_CHESTPLATE)), "Kettenhemd zurück");
            h.assertFalse(p.getInventory().contains(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE)), "Brustpanzer abgegeben");
            p.setItemInHand(hand, net.minecraft.world.item.ItemStack.EMPTY);
        });
        h.runAtTickTime(6, () -> {
            try {
                h.assertTrue(s.getArmorValue() > before[0], "mehr Rüstung: " + before[0] + " -> " + s.getArmorValue());
                p.setShiftKeyDown(true);
                s.mobInteract(p, hand);
                p.setShiftKeyDown(false);
                h.assertTrue(s.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty()
                        && s.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty(), "alles abgegeben");
                h.assertTrue(p.getInventory().contains(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE)), "Diamant zurück");
            } finally {
                s.discard();
                p.getInventory().clearContent();
            }
            h.succeed();
        });
    }

    /**
     * Rangvorteile: Ab Unteroffizier trifft der Scharfschütze weiter und die Panzerabwehr trägt mehr Flugkörper; ein
     * Feldwebel in der Nähe macht die anderen Soldaten seines Kommandeurs ruhiger.
     */
    @GameTest(template = "range", timeoutTicks = 20, batch = "lazarett_vorteile")
    public static void veteransGetPerks(GameTestHelper h) {
        var sl = h.getLevel();
        var p = net.minecraftforge.common.util.FakePlayerFactory.get(sl, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Kommandeur"));
        SoldierEntity sniper = SoldierEntity.recruit(p, SoldierRole.MARKSMAN, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 1, 6))));
        SoldierEntity at = SoldierEntity.recruit(p, SoldierRole.ANTI_TANK, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 6))));
        SoldierEntity rifle = SoldierEntity.recruit(p, SoldierRole.RIFLEMAN, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(6, 1, 6))));
        try {
            float far = sniper.band()[1];
            h.assertTrue(at.maxRockets() == SoldierEntity.MAX_ROCKETS && !sniper.veteran(), "Rekruten ohne Vorteil");
            sniper.setXp(SoldierEntity.RANK_XP[SoldierEntity.VETERAN_RANK]);
            at.setXp(SoldierEntity.RANK_XP[SoldierEntity.VETERAN_RANK]);
            h.assertTrue(sniper.veteran() && sniper.band()[1] > far, "Scharfschütze weiter: " + sniper.band()[1]);
            h.assertTrue(at.maxRockets() == SoldierEntity.VETERAN_ROCKETS, "mehr Flugkörper");
            float spread = rifle.spread(false);
            rifle.updateLead();
            h.assertFalse(rifle.led(), "kein Feldwebel da");
            at.setXp(SoldierEntity.RANK_XP[SoldierEntity.RANK_XP.length - 1]);
            rifle.updateLead();
            h.assertTrue(rifle.led() && rifle.spread(false) < spread, "Feldwebel daneben macht ruhiger");
        } finally {
            sniper.discard();
            at.discard();
            rifle.discard();
        }
        h.succeed();
    }

    /**
     * Personalakte: Ein angeworbener Soldat steht in der Akte (auch wenn er gerade nicht da ist), im Lazarett mit Restzeit;
     * umbenennen und in den Trupp holen gehen vom Lagetisch; wer endgültig fällt, ist gestrichen.
     */
    @GameTest(template = "range", timeoutTicks = 20, batch = "lazarett_personal")
    public static void personnelFile(GameTestHelper h) {
        var sl = h.getLevel();
        var p = net.minecraftforge.common.util.FakePlayerFactory.get(sl, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Kommandeur"));
        p.moveTo(h.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        SoldierEntity s = SoldierEntity.recruit(p, SoldierRole.MEDIC, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 6))));
        SoldierEntity b = SoldierEntity.recruit(p, SoldierRole.RIFLEMAN, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(6, 1, 6))));
        try {
            var menu = de.masbw.soldier.Personal.menu(p);
            h.assertTrue(menu.size() == 2, "zwei in der Akte: " + menu.size());
            de.masbw.soldier.Personal.act(p, new de.masbw.soldier.Personal.Action(BlockPos.ZERO, s.getUUID(), 0, "Doc"));
            h.assertTrue("Doc".equals(s.getCustomName().getString()), "umbenannt");
            de.masbw.soldier.Personal.act(p, new de.masbw.soldier.Personal.Action(BlockPos.ZERO, s.getUUID(), 1, ""));
            h.assertTrue(s.inTrupp(), "im Trupp");
            de.masbw.soldier.Personal.act(p, new de.masbw.soldier.Personal.Action(BlockPos.ZERO, s.getUUID(), 0, ""));
            h.assertTrue(s.getCustomName().getString().contains(" "), "leer: wieder Rang und Name: " + s.getCustomName().getString());
            // ins Lazarett: bleibt in der Akte, mit Restzeit
            h.assertTrue(Lazarett.admit(s), "ins Lazarett");
            var row = de.masbw.soldier.Personal.menu(p).stream().map(t -> (net.minecraft.nbt.CompoundTag) t)
                    .filter(t -> t.getUUID("Id").equals(s.getUUID())).findFirst().orElse(null);
            h.assertTrue(row != null && row.getInt("Order") == de.masbw.soldier.Personal.LAZARETT && row.getInt("Left") > 0, "im Lazarett mit Restzeit: " + row);
            h.assertTrue(de.masbw.soldier.Personal.count(p) == 2, "fürs Limit zählen beide, einer im Lazarett: " + de.masbw.soldier.Personal.count(p));
            // umbenennen, während er weg ist: gilt bei seiner nächsten Meldung
            de.masbw.soldier.Personal.act(p, new de.masbw.soldier.Personal.Action(BlockPos.ZERO, s.getUUID(), 0, "Sanni"));
            de.masbw.soldier.Personal.report(s, de.masbw.soldier.Personal.HOLD);
            h.assertTrue(s.getCustomName() != null && "Sanni".equals(s.getCustomName().getString()), "Name übernommen, als er zurück war");
            // endgültig gefallen (z. B. entfernt): gestrichen
            b.discard();
            h.assertTrue(de.masbw.soldier.Personal.menu(p).size() == 1, "der andere gestrichen");
        } finally {
            Lazarett.get(sl).patients.removeIf(pt -> pt.owner.equals(p.getUUID()));
            s.discard();
            b.discard();
            de.masbw.soldier.Personal.strike(sl, s.getUUID());
        }
        h.succeed();
    }
}
