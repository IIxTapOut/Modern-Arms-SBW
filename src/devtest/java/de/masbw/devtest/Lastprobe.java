package de.masbw.devtest;

import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import de.masbw.fob.FobDefense;
import de.masbw.fob.FobManager;
import de.masbw.fob.FobPlan;
import de.masbw.fob.SbwVehicles;
import de.masbw.fob.VehicleWorkshop;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Lastprobe (-Plastprobe, runClient; mit -Pjfr zeichnet Java Flight Recorder auf): die voll ausgebaute Basis mit
 * Geschützen, acht Soldaten und einem vollen Fuhrpark. Der Spieler steht in der Mitte; alle 5 Sekunden steht im Log, wie
 * lange ein Servertick dauert, die Bilder je Sekunde und wie viele Objekte gezeichnet werden. Ohne Grafikkarte sind die
 * Bilder je Sekunde nur untereinander vergleichbar; wofür die Zeit draufgeht, zeigt die Aufzeichnung.
 */
@Mod.EventBusSubscriber(modid = MaSbw.MODID, value = Dist.CLIENT)
public final class Lastprobe {
    private Lastprobe() {}

    private static boolean created;
    private static int step = -1, ticks;
    private static BlockPos origin;

    static final String[] GROUND = {"vvp:m1a2_sep_ii", "vvp:leopard_2a7v", "vvp:t90_m", "vvp:puma", "vvp:bmp_3", "vvp:stryker",
            "vvp:gaz_tigr", "vvp:humvee_mk19", "superbwarfare:sodayo_pick_up", "vvp:pantsir_s1"};
    static final String[] ROTOR = {"vvp:ah_64", "vvp:mi_24", "vvp:mi_8", "ashvehicle:ka52"};
    static final String[] FIXED = {"ashvehicle:f_16", "ashvehicle:su-57", "ashvehicle:f-22", "superbwarfare:a_10a", "ashvehicle:c130", "ashvehicle:b-2"};

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (System.getProperty("masbw.lastprobe") == null || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (!created) {
            if (mc.screen == null || !(mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen)) return;
            created = true;
            mc.options.renderDistance().set(10);
            mc.options.simulationDistance().set(8);
            LevelSettings settings = new LevelSettings("lastprobe", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                    new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("lastprobe-" + System.currentTimeMillis(), settings, new WorldOptions(7L, false, false),
                    ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        var server = mc.getSingleplayerServer();
        ticks++;
        if (step < 0) {
            step = 0;
            ticks = 0;
            server.execute(() -> {
                var sl = server.overworld();
                sl.setDayTime(6000);
                sl.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                int y = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0) - 1;
                origin = new BlockPos(0, y, 0);
                FobManager.pretendBase(sl, origin, y);
                FobManager.buildNowComplete(sl, "found");
                for (FobPlan.Building b : FobPlan.get(server).buildings) FobManager.buildNowComplete(sl, b.id());
                MaSbw.LOG.info("Lastprobe: Basis gebaut, Stufen {}", FobManager.stages(sl).size());
            });
            return;
        }
        if (step == 0 && ticks > 100) {
            step = 1;
            server.execute(() -> {
                var sl = server.overworld();
                int n = 0;
                for (String[] list : new String[][]{GROUND, ROTOR, FIXED})
                    for (String id : list) {
                        var type = SbwVehicles.type(id);
                        String fac = list == GROUND ? "motor" : list == ROTOR ? "heli" : "air";
                        if (type != null && VehicleWorkshop.rollOut(sl, VehicleWorkshop.facility(sl, fac), type) != null) n++;
                    }
                MaSbw.LOG.info("Lastprobe: {} Fahrzeuge, Geschütze {}", n, FobDefense.place(sl, true));
                ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                BlockPos mid = FobManager.world(sl, 95, 0, 60);
                sp.teleportTo(sl, mid.getX() + 0.5, origin.getY() + 2, mid.getZ() + 0.5, 0, 10);
                for (int i = 0; i < 8; i++)
                    SoldierEntity.recruit(sp, SoldierRole.values()[i % SoldierRole.values().length], sp.position().add(2 + i % 4, 0, 2 + i / 4));
            });
            ticks = 0;
            return;
        }
        if (step == 1 && ticks % 100 == 0) {
            var sl = server.overworld();
            int entities = 0;
            for (var x : mc.level.entitiesForRendering()) entities++;
            MaSbw.LOG.info("Lastprobe {}s: Servertick {} ms, {} FPS, Objekte im Client {}, {}", ticks / 20,
                    String.format("%.2f", server.getAverageTickTime()), mc.getFps(), entities,
                    mc.levelRenderer.getEntityStatistics());
            if (ticks >= 20 * 60) {
                MaSbw.LOG.info("Lastprobe fertig");
                mc.stop();
            }
        }
    }
}
