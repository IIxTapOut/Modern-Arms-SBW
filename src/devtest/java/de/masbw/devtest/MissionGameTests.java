package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.SoldierEntity;
import de.masbw.fob.FobManager;
import de.masbw.fob.Missions;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Aufträge vom Lagetisch: Angebote, ein Söldnerlager ausheben, einen Piloten befreien. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class MissionGameTests {
    private static ServerPlayer player(GameTestHelper h, int x, int z) {
        ServerLevel sl = h.getLevel();
        ServerPlayer p = net.minecraftforge.common.util.FakePlayerFactory.get(sl,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "auftrag"));
        Vec3 a = CombatGameTests.at(h, x, z);
        p.moveTo(a.x, a.y, a.z);
        sl.addNewPlayer(p);
        return p;
    }

    private static Missions.Mission mission(GameTestHelper h, Missions.Type type, BlockPos rel, int squad, ServerPlayer p) {
        var m = new Missions.Mission();
        m.type = type;
        m.target = h.absolutePos(rel);
        m.squad = squad;
        m.emeralds = 9;
        m.player = p.getUUID();
        m.deadline = h.getLevel().getGameTime() + Missions.TIME;
        Missions.data(h.getLevel()).active = m;
        return m;
    }

    private static void leave(GameTestHelper h, ServerPlayer p, Object[] old) {
        h.getLevel().removePlayerImmediately(p, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        FobManager.restoreBase(h.getLevel(), old);
    }

    /** Die Angebote: nur, was im Addon geht (kein Geleitzug, kein Abwurf). */
    @GameTest(template = "range", timeoutTicks = 20, batch = "mission_offers")
    public static void offersOnlyWhatWorks(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0));
        Object[] old = FobManager.pretendBase(sl, home, home.getY());
        try {
            var d = Missions.data(sl);
            d.active = null;
            Missions.refresh(sl, true);
            h.assertTrue(!d.offers.isEmpty(), "es gibt Angebote");
            for (var m : d.offers) h.assertTrue(Missions.OFFERED.contains(m.type), "nur Aufträge, die gehen: " + m.type);
            var menu = Missions.menu(sl);
            h.assertTrue(menu.getList("offers", 10).size() == d.offers.size(), "der Lagetisch zeigt sie");
        } finally {
            FobManager.restoreBase(sl, old);
        }
        h.succeed();
    }

    /** Söldnerlager: der Trupp steht da, sobald jemand kommt; ist er gefallen, gibt es den Lohn. */
    @GameTest(template = "range", timeoutTicks = 120, batch = "mission_camp")
    public static void campMissionPaysOnceTheSquadIsDown(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0));
        Object[] old = FobManager.pretendBase(sl, home, home.getY());
        ServerPlayer p = player(h, 4, 1);
        var d = Missions.data(sl);
        var m = mission(h, Missions.Type.CAMP, new BlockPos(4, 2, 7), 2, p);
        Missions.spawn(sl, d, m);
        h.assertTrue(m.spawned && m.members.size() == 2, "der Trupp steht da: " + m.members);
        h.runAtTickTime(3, () -> {
            for (var id : java.util.List.copyOf(m.members))
                if (sl.getEntity(id) instanceof MercenaryEntity merc) merc.hurt(sl.damageSources().playerAttack(p), 1000f);
        });
        h.runAtTickTime(10, () -> {
            h.assertTrue(m.members.isEmpty(), "die Gefallenen sind gezählt: " + m.members);
            Missions.update(sl);
            h.assertTrue(d.active == null, "der Auftrag ist erledigt");
            h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.EMERALD) >= 9, "in Smaragden bezahlt");
            leave(h, p, old);
            h.succeed();
        });
    }

    /** Rettung: der Pilot ist gefangen, bis die Wachen fallen, dann folgt er dem, der ihn erreicht, mit SBW-Pistole. */
    @GameTest(template = "range", timeoutTicks = 120, batch = "mission_rescue")
    public static void rescuedPilotFollowsTheirRescuer(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        BlockPos home = h.absolutePos(new BlockPos(0, 1, 0));
        Object[] old = FobManager.pretendBase(sl, home, home.getY());
        // weiter als 5 Blöcke vom Piloten: befreit wird erst, wenn der Retter hingeht (sonst kommt der Auftragstakt zuvor)
        ServerPlayer p = player(h, 0, 0);
        var d = Missions.data(sl);
        var m = mission(h, Missions.Type.RESCUE, new BlockPos(4, 2, 7), 1, p);
        Missions.spawn(sl, d, m);
        var pilot = (SoldierEntity) sl.getEntity(m.pilot);
        h.assertTrue(pilot != null && pilot.isInvulnerable() && pilot.getOwnerUUID() == null, "ein gefangener Pilot, noch niemandes");
        h.runAtTickTime(3, () -> {
            for (var id : java.util.List.copyOf(m.members))
                if (sl.getEntity(id) instanceof MercenaryEntity merc) merc.hurt(sl.damageSources().playerAttack(p), 1000f);
        });
        h.runAtTickTime(10, () -> {
            p.moveTo(pilot.getX() + 1, pilot.getY(), pilot.getZ());
            Missions.update(sl);
            h.assertTrue(m.freed && p.getUUID().equals(pilot.getOwnerUUID()) && !pilot.isInvulnerable(), "befreit, folgt dem Retter");
            h.assertTrue(de.masbw.combat.TaczGuns.isGun(pilot.getMainHandItem()), "mit TaCZ-Pistole: " + pilot.getMainHandItem());
            h.assertTrue(d.active == m, "erst erledigt, wenn der Pilot in der Basis ist");
            d.active = null;
            pilot.discard();
            leave(h, p, old);
            h.succeed();
        });
    }
}
