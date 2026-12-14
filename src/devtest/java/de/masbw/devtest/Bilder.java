package de.masbw.devtest;

import de.masbw.MaSbw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Bildschirmfotos der Menüs, ohne Welt: ./gradlew runClient -Pbilder (vorher runGameTestServer, der Test menuSnapshot
 * schreibt run-gametest/menu.dat). Öffnet nacheinander Bauen (mit jeder Kategorie), Lage, Aufträge und Kaserne in zwei
 * GUI-Größen, legt die Fotos in run/screenshots/menu-*.png und beendet das Spiel.
 */
@EventBusSubscriber(modid = MaSbw.MODID, value = Dist.CLIENT)
public final class Bilder {
    private Bilder() {}

    private record Shot(String name, int scale, Supplier<Screen> screen) {}

    private static List<Shot> shots;
    private static int step, wait;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        String src = System.getProperty("masbw.bilder");
        if (src == null || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (shots == null) {
            // beim ersten Start fragt Minecraft erst nach Bedienhilfen: überspringen
            if (mc.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) {
                mc.options.onboardAccessibility = false;
                mc.options.save();
                mc.setScreen(new TitleScreen());
                return;
            }
            if (!(mc.screen instanceof TitleScreen)) return;
            // auf Deutsch wie beim Besitzer (die Texte sind länger als die englischen)
            if (!"de_de".equals(mc.options.languageCode)) {
                mc.options.languageCode = "de_de";
                mc.getLanguageManager().setSelected("de_de");
                mc.options.save();
                mc.reloadResourcePacks();
                return;
            }
            if (mc.getOverlay() != null) return;
            shots = plan(new File(src));
            wait = 40;
            return;
        }
        if (mc.getOverlay() != null) return; // Ressourcen laden noch (Sprachwechsel)
        if (wait-- > 0) return;
        if (step >= shots.size() * 2) {
            MaSbw.LOG.info("Bilder fertig: {}", shots.size());
            mc.stop();
            return;
        }
        Shot s = shots.get(step / 2);
        if (step % 2 == 0) {
            mc.options.guiScale().set(s.scale());
            mc.resizeDisplay();
            mc.setScreen(s.screen().get());
            wait = 6;
        } else {
            Screenshot.grab(mc.gameDirectory, "menu-" + s.name() + "-gui" + s.scale() + ".png", mc.getMainRenderTarget(),
                    c -> MaSbw.LOG.info("Bild: {}", c.getString()));
            wait = 2;
        }
        step++;
    }

    private static List<Shot> plan(File f) {
        List<Shot> out = new ArrayList<>();
        CompoundTag data;
        try {
            data = NbtIo.readCompressed(f);
        } catch (Exception ex) {
            MaSbw.LOG.error("Keine Lagetisch-Daten in {}", f, ex);
            return out;
        }
        BlockPos table = BlockPos.ZERO;
        for (int scale : new int[]{3, 2}) {
            for (int cat = 0; cat < de.masbw.client.FobScreen.CATS.length; cat++) {
                int c = cat;
                out.add(new Shot("bauen-" + de.masbw.client.FobScreen.CATS[cat], scale, () -> {
                    de.masbw.client.FobScreen.lastTab = 0;
                    de.masbw.client.FobScreen.lastCat = c;
                    return new de.masbw.client.FobScreen(table, data, 0);
                }));
            }
            for (int tab : new int[]{1, 2, 4}) {
                int t = tab;
                out.add(new Shot("tab" + tab, scale, () -> {
                    de.masbw.client.FobScreen.lastTab = t;
                    return new de.masbw.client.FobScreen(table, data, 0);
                }));
            }
            for (String[] ws : new String[][]{{"ws_motor", "all"}, {"ws_motor", "tank"}, {"ws_hangar", "all"}})
                if (data.contains(ws[0])) out.add(new Shot(ws[0].substring(3) + "-" + ws[1], scale, () -> {
                    de.masbw.client.WorkshopScreen.lastGroup = ws[1];
                    return new de.masbw.client.WorkshopScreen(table, data.getCompound(ws[0]), 0, 0, 0);
                }));
            if (data.contains("radio"))
                out.add(new Shot("funk", scale, () -> new de.masbw.client.RadioScreen(table, data.getCompound("radio"))));
            for (de.masbw.settings.Settings.Tab st : de.masbw.settings.Settings.Tab.values())
                out.add(new Shot("einstellungen-" + st.name().toLowerCase(java.util.Locale.ROOT), scale, () -> {
                    de.masbw.client.SettingsScreen.firstTab = st;
                    return de.masbw.client.SettingsScreen.open(new TitleScreen());
                }));
            out.add(new Shot("auftraege", scale, () -> new de.masbw.client.MissionScreen(table, data)));
            out.add(new Shot("personal", scale, () -> new de.masbw.client.PersonnelScreen(table, data)));
            out.add(new Shot("kaserne", scale, () -> new de.masbw.client.ClientHooks.BarracksScreen(table)));
        }
        return out;
    }
}
