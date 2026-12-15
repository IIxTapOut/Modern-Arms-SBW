package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.MercenaryRole;
import de.masbw.nation.Nation;
import de.masbw.nation.NationData;
import de.masbw.nation.Nations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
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
 * Fotos der Großmächte: ./gradlew runClient -Pnationbilder -Pspeicher=3G (unter xvfb-run). Flache Welt, GUI-Größe 3:
 * die drei Armeen nebeneinander (Offizier, Schütze, MG-Schütze, Sanitäter, Scharfschütze), der Handel beim
 * Quartiermeister (neutral und verbündet) und die Militärkarte mit den Gebieten (run/screenshots/nation-*.png).
 */
@EventBusSubscriber(modid = MaSbw.MODID, value = Dist.CLIENT)
public final class NationBilder {
    private NationBilder() {}

    private static boolean created;
    private static int step = -1, wait;
    private static BlockPos at;
    private static MercenaryEntity[] traders = new MercenaryEntity[2];

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (System.getProperty("masbw.nationbilder") == null || e.phase != TickEvent.Phase.END) return;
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
            GameRules rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            LevelSettings settings = new LevelSettings("nationbilder", GameType.CREATIVE, false, Difficulty.EASY, true,
                    rules, WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("nationbilder-" + System.currentTimeMillis(), settings, new WorldOptions(7L, false, false),
                    ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        var server = mc.getSingleplayerServer();
        if (step < 0) {
            step = 0;
            wait = 60;
            server.execute(() -> {
                var sl = server.overworld();
                sl.setDayTime(5000);
                sl.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                // nahe einer Gebietsecke, damit die Karte mehrere Gebiete zeigt
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) sl.getChunk((1000 >> 4) + x, (1000 >> 4) + z);
                int y = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 1000, 1000);
                at = new BlockPos(1000, y, 1000);
                var sp = server.getPlayerList().getPlayers().get(0);
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(de.masbw.registry.ModItems.MILITARY_MAP.get()));
                sp.getAbilities().flying = true;
                sp.onUpdateAbilities();
                sp.teleportTo(sl, at.getX() + 0.5, at.getY(), at.getZ() - 7.5, 0f, 8f);
                MercenaryRole[] roles = {MercenaryRole.OFFICER, MercenaryRole.RIFLEMAN, MercenaryRole.HEAVY, MercenaryRole.MEDIC, MercenaryRole.SNIPER};
                for (Nation n : Nation.values())
                    for (int i = 0; i < roles.length; i++) {
                        // eine Reihe je Nation, nebeneinander
                        BlockPos q = at.offset((n.ordinal() - 1) * 6 + (i - 2), 0, i % 2);
                        MercenaryEntity m = Nations.spawn(sl, q, n, roles[i]);
                        if (m == null) continue;
                        m.setNoAi(true);
                        m.setPersistenceRequired();
                        m.moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, 180f, 0f);
                        m.setYHeadRot(180f);
                        m.setYBodyRot(180f);
                    }
            });
            return;
        }
        if (wait-- > 0) return;
        switch (step) {
            case 0 -> {
                mc.options.hideGui = true;
                wait = 240;
            }
            case 1 -> {
                Screenshot.grab(mc.gameDirectory, "nation-aufstellung.png", mc.getMainRenderTarget(), m -> MaSbw.LOG.info("Bild: {}", m.getString()));
                server.execute(() -> {
                    var sl = server.overworld();
                    var sp = server.getPlayerList().getPlayers().get(0);
                    sp.teleportTo(sl, at.getX() + 0.5, at.getY(), at.getZ() + 5.5, 0f, 25f);
                    for (int k = 0; k < 2; k++) {
                        MercenaryEntity q = Nations.spawn(sl, at.offset(k == 0 ? 0 : 3, 0, 8), k == 0 ? Nation.EAST : Nation.WEST, MercenaryRole.RIFLEMAN);
                        q.setNoAi(true);
                        q.makeTrader(sl.random);
                        traders[k] = q;
                    }
                    NationData.get(sl).set(Nation.EAST, 10);
                    NationData.get(sl).set(Nation.WEST, 45);
                    traders[0].mobInteract(sp, InteractionHand.MAIN_HAND);
                });
                mc.options.hideGui = false;
                wait = 60;
            }
            case 2 -> {
                Screenshot.grab(mc.gameDirectory, "nation-handel-neutral.png", mc.getMainRenderTarget(), m -> MaSbw.LOG.info("Bild: {}", m.getString()));
                mc.setScreen(null);
                server.execute(() -> {
                    traders[0].stopTrading();
                    traders[1].mobInteract(server.getPlayerList().getPlayers().get(0), InteractionHand.MAIN_HAND);
                });
                wait = 60;
            }
            case 3 -> {
                Screenshot.grab(mc.gameDirectory, "nation-handel-verbuendet.png", mc.getMainRenderTarget(), m -> MaSbw.LOG.info("Bild: {}", m.getString()));
                mc.setScreen(null);
                server.execute(() -> traders[1].stopTrading());
                wait = 30;
            }
            case 4 -> {
                de.masbw.client.map.MapClient.open();
                wait = 60;
            }
            case 5 -> {
                if (mc.screen instanceof de.masbw.client.map.MilitaryMapScreen ms) {
                    double cx = ms.width / 2.0, cy = ms.height / 2.0;
                    for (int i = 0; i < 6; i++) ms.mouseScrolled(cx, cy, -1);
                    // die Maus ein Stück nach Südosten: über das Nachbargebiet (zeigt Nation und Ruf)
                    double gx = ms.screenX(1100), gy = ms.screenY(1100), f = mc.getWindow().getGuiScale();
                    try {
                        var xf = net.minecraft.client.MouseHandler.class.getDeclaredField("xpos");
                        var yf = net.minecraft.client.MouseHandler.class.getDeclaredField("ypos");
                        xf.setAccessible(true);
                        yf.setAccessible(true);
                        xf.setDouble(mc.mouseHandler, gx * f);
                        yf.setDouble(mc.mouseHandler, gy * f);
                    } catch (ReflectiveOperationException ex) {
                        MaSbw.LOG.warn("Nationbilder: Maus nicht gesetzt: {}", ex.toString());
                    }
                }
                wait = 30;
            }
            case 6 -> {
                Screenshot.grab(mc.gameDirectory, "nation-karte.png", mc.getMainRenderTarget(), m -> MaSbw.LOG.info("Bild: {}", m.getString()));
                wait = 10;
            }
            default -> {
                MaSbw.LOG.info("Nationbilder fertig");
                mc.stop();
            }
        }
        step++;
    }
}
