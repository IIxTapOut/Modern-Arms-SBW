package de.masbw.devtest;

import de.masbw.MaSbw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/**
 * Probe mit Xaero's Minimap (-Pxaeroprobe, mit -PmitKomfort): öffnet ein Klick auf einen Wegpunkt-Link (wie ihn
 * {@link de.masbw.compat.XaeroWaypoints} in den Chat schreibt) Xaeros Fenster „Wegpunkt hinzufügen“? Schreibt das
 * Ergebnis ins Log und macht ein Foto (run/screenshots/xaero-*.png).
 */
@EventBusSubscriber(modid = MaSbw.MODID, value = Dist.CLIENT)
public final class XaeroProbe {
    private XaeroProbe() {}

    private static boolean created;
    private static int step = -1, wait;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (System.getProperty("masbw.xaeroprobe") == null || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (!created) {
            if (mc.screen instanceof AccessibilityOnboardingScreen) {
                mc.options.onboardAccessibility = false;
                mc.options.save();
                mc.setScreen(new TitleScreen());
                return;
            }
            if (!(mc.screen instanceof TitleScreen)) return;
            created = true;
            mc.getLanguageManager().setSelected("de_de");
            mc.options.languageCode = "de_de";
            mc.options.guiScale().set(3);
            mc.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
            mc.reloadResourcePacks();
            mc.createWorldOpenFlows().createFreshLevel("xaeroprobe-" + System.currentTimeMillis(),
                    new LevelSettings("xaeroprobe", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(7L, false, false),
                    ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (mc.player == null || mc.level == null || mc.getOverlay() != null) return;
        if (step < 0) {
            step = 0;
            wait = 100;
            return;
        }
        if (wait-- > 0) return;
        String link = de.masbw.compat.XaeroWaypoints.command("Basis Test", "B", 100, 64, 200, 2);
        switch (step) {
            case 0, 2 -> {
                String v = step == 0 ? link : link.substring(1);
                ChatScreen chat = new ChatScreen("");
                mc.setScreen(chat);
                boolean ok = chat.handleComponentClicked(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, v)));
                MaSbw.LOG.info("Xaero-Probe {}: Klick {} -> {}", step == 0 ? "mit /" : "ohne /", ok, mc.screen == null ? "-" : mc.screen.getClass().getName());
                wait = 40;
            }
            case 1, 3 -> {
                MaSbw.LOG.info("Xaero-Probe danach: {}", mc.screen == null ? "-" : mc.screen.getClass().getName());
                net.minecraft.client.Screenshot.grab(mc.gameDirectory, "xaero-" + step + ".png", mc.getMainRenderTarget(), m -> {});
                mc.setScreen(null);
                wait = 20;
            }
            default -> mc.stop();
        }
        step++;
    }
}
