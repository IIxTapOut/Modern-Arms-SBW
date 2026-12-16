package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.gear.Parachutes;
import de.masbw.registry.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Fallschirm: nur im freien Fall und nur mit Schirm im Inventar; kostet eine Nutzung; am Boden zu. */
@GameTestHolder(MaSbw.MODID)
@PrefixGameTestTemplate(false)
public class FallschirmGameTests {

    @GameTest(template = "range", timeoutTicks = 40, batch = "fallschirm")
    public static void parachuteOpensWhileFalling(GameTestHelper h) {
        var p = TruppGameTests.player(h, CombatGameTests.at(h, 6, 6).add(0, 20, 0));
        try {
            p.setOnGround(false);
            p.fallDistance = 10;
            p.setDeltaMovement(0, -1.2, 0);
            h.assertFalse(Parachutes.deploy(p), "ohne Schirm geht nichts");
            ItemStack chute = new ItemStack(ModItems.PARACHUTE.get());
            p.getInventory().add(chute);
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            h.assertTrue(Parachutes.deploy(p), "im freien Fall geht er auf");
            h.assertTrue(Parachutes.open(p) && p.fallDistance == 0, "offen, kein Fallschaden");
            h.assertTrue(Parachutes.find(p).getDamageValue() == 1, "eine Nutzung verbraucht");
            h.assertFalse(Parachutes.deploy(p), "nicht zweimal");
            p.setOnGround(true);
            MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, p));
            h.assertFalse(Parachutes.open(p), "am Boden zu");
            h.assertFalse(Parachutes.deploy(p), "am Boden geht er nicht auf");
        } finally {
            TruppGameTests.gone(p);
        }
        h.succeed();
    }
}
