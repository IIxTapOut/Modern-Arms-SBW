package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.fob.SbwVehicles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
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

import java.util.List;

/**
 * Fotos von Fahrzeugen in einer echten Welt: ./gradlew runClient -Pfahrzeugbilder=vvp:bradley,vvp:t72_b3m (unter
 * xvfb-run). Legt eine flache Kreativwelt an, stellt jedes Fahrzeug auf, fotografiert es schräg von vorn und von der
 * Seite (run/screenshots/fahrzeug-*.png) und beendet das Spiel. Zum Prüfen von Modellen und Texturen.
 */
@EventBusSubscriber(modid = MaSbw.MODID, value = Dist.CLIENT)
public final class FahrzeugBilder {
    private FahrzeugBilder() {}

    private static boolean created;
    private static int step = -1, wait;
    private static List<String> ids;

    /** Blickpunkte: Abstand, Winkel um das Fahrzeug (Grad), Höhe über Grund. */
    private static final double[][] VIEWS = {{11, 35, 4}, {12, 90, 2.5}};

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        String list = System.getProperty("masbw.fahrzeugbilder");
        if (list == null || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (!created) {
            // beim ersten Start fragt Minecraft erst nach Bedienhilfen: überspringen
            if (mc.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) {
                mc.options.onboardAccessibility = false;
                mc.options.save();
                mc.setScreen(new TitleScreen());
                return;
            }
            if (!(mc.screen instanceof TitleScreen)) return;
            created = true;
            ids = List.of(list.split(","));
            LevelSettings settings = new LevelSettings("fahrzeugbilder", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                    new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("fahrzeugbilder-" + System.currentTimeMillis(), settings, new WorldOptions(1L, false, false),
                    ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (step < 0) {
            mc.options.hideGui = true;
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var sl = server.overworld();
                sl.setDayTime(6000);
                sl.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                sl.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                for (int i = 0; i < ids.size(); i++) {
                    var type = SbwVehicles.type(ids.get(i));
                    if (type == null) {
                        MaSbw.LOG.error("Fahrzeugbilder: unbekannt {}", ids.get(i));
                        continue;
                    }
                    Entity v = type.create(sl);
                    v.moveTo(i * 40, -60, 0, 0f, 0f);
                    sl.addFreshEntity(v);
                }
            });
            step = 0;
            wait = 100;
            return;
        }
        if (wait-- > 0) return;
        int shots = ids.size() * VIEWS.length;
        if (step >= shots * 2) {
            MaSbw.LOG.info("Fahrzeugbilder fertig: {}", shots);
            mc.stop();
            return;
        }
        int n = step / 2, vi = n / VIEWS.length;
        double[] view = VIEWS[n % VIEWS.length];
        if (step % 2 == 0) {
            // der Spieler schwebt am Blickpunkt und schaut auf die Mitte des Fahrzeugs
            double a = Math.toRadians(view[1]), cx = vi * 40, cz = 0;
            double px = cx + Math.sin(a) * view[0], pz = cz + Math.cos(a) * view[0], py = -60 + view[2];
            float yaw = (float) Math.toDegrees(Math.atan2(-(cx - px), cz - pz));
            float pitch = (float) Math.toDegrees(Math.atan2(view[2] - 1.2, view[0]));
            String cmd = String.format(java.util.Locale.ROOT, "tp @p %.2f %.2f %.2f %.1f %.1f", px, py, pz, yaw, pitch);
            var server = mc.getSingleplayerServer();
            server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), cmd));
            mc.player.getAbilities().flying = true;
            wait = 30;
        } else {
            String name = "fahrzeug-" + ids.get(vi).replace(':', '_') + "-" + (n % VIEWS.length) + ".png";
            Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), c -> MaSbw.LOG.info("Bild: {}", c.getString()));
            wait = 4;
        }
        step++;
    }
}
