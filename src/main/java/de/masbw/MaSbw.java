package de.masbw;

import com.mojang.logging.LogUtils;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.SoldierEntity;
import de.masbw.registry.ModRegistry;
import de.masbw.soldier.RecruitPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

/**
 * Modern Arms SBW: Soldaten, Söldner (und später Basis und Großmächte) aus Modern Arms als Addon für Superb Warfare.
 * Waffen, Munition und Fahrzeuge kommen von SBW.
 */
@Mod(MaSbw.MODID)
public class MaSbw {
    public static final String MODID = "masbw";
    public static final Logger LOG = LogUtils.getLogger();

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    public MaSbw(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        ModRegistry.register(bus);
        bus.addListener(MaSbw::attributes);
        bus.addListener(MaSbw::spawnPlacements);
        bus.addListener(MaSbw::payloads);
    }

    private static void attributes(EntityAttributeCreationEvent e) {
        e.put(ModRegistry.SOLDIER.get(), SoldierEntity.createAttributes().build());
        e.put(ModRegistry.MERCENARY.get(), MercenaryEntity.createAttributes().build());
    }

    private static void spawnPlacements(RegisterSpawnPlacementsEvent e) {
        // selten, an der Oberfläche, bei jedem Licht (es sind Menschen, keine Untoten), abschaltbar
        e.register(ModRegistry.MERCENARY.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> Config.MERCENARY_SPAWNS.get()
                        && (reason != MobSpawnType.NATURAL || level.canSeeSky(pos))
                        && Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    private static void payloads(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        r.playToServer(RecruitPayload.TYPE, RecruitPayload.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> RecruitPayload.handle(sp, p));
        });
    }
}
