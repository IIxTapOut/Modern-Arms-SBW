package de.masbw.devtest;

import com.mojang.authlib.GameProfile;
import de.masbw.MaSbw;
import de.masbw.registry.ModItems;
import de.masbw.world.Sperrzonen;
import de.masbw.world.Start;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Der Anfang: Planer zum Start, aus Mosslorn heraus, Befehle an. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class StartGameTests {
    private static final String RANGE = "range";

    /** Beim ersten Betreten gibt es den Stützpunkt-Planer, aber nur einmal. */
    @GameTest(template = RANGE, timeoutTicks = 10, batch = "start_planner")
    public static void plannerOnFirstJoin(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        var p = FakePlayerFactory.get(sl, new GameProfile(UUID.randomUUID(), "Neuling"));
        try {
            Start.welcome(p);
            Start.welcome(p);
            int n = p.getInventory().countItem(ModItems.FOB_PLANNER.get());
            h.assertTrue(n == 1, "genau ein Planer: " + n);
        } finally {
            p.getInventory().clearContent();
        }
        h.succeed();
    }

    /** Mosslorn: draußen gibt es einen Platz ohne Wasser, weit weg von der Sperrzone; Befehle lassen sich einschalten. */
    @GameTest(template = RANGE, timeoutTicks = 10, batch = "start_mosslorn")
    public static void mosslornStartsOutside(GameTestHelper h) {
        ServerLevel sl = h.getLevel();
        Sperrzonen s = Sperrzonen.get(sl);
        var before = new java.util.ArrayList<>(s.zones);
        boolean had = sl.getServer().getWorldData().getAllowCommands();
        try {
            s.zones.clear();
            s.zones.addAll(Sperrzonen.MOSSLORN);
            h.assertTrue(Start.mosslorn(sl), "als Mosslorn erkannt");
            BlockPos at = Start.outside(sl, new BlockPos(-50, 0, 60));
            h.assertTrue(at != null, "ein Platz draußen");
            h.assertFalse(Sperrzonen.blocked(sl, at.getX(), at.getZ(), 200), "200 Blöcke Abstand zur Stadt: " + at);
            h.assertTrue(sl.getFluidState(at.below()).isEmpty(), "trockener Boden");
            Start.testDisallowCommands(sl.getServer());
            h.assertTrue(Start.allowCommands(sl.getServer()) && sl.getServer().getWorldData().getAllowCommands(), "Befehle an");
        } finally {
            s.zones.clear();
            s.zones.addAll(before);
            if (!had) Start.testDisallowCommands(sl.getServer());
        }
        h.succeed();
    }
}
