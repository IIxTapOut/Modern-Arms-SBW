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
        de.masbw.registry.ModBlocks.REGISTER.register(bus);
        de.masbw.registry.CheapAmmo.REGISTER.register(bus);
        de.masbw.registry.ModBlocks.BLOCK_ENTITIES.register(bus);
        de.masbw.registry.ModItems.REGISTER.register(bus);
        de.masbw.registry.ModComponents.REGISTER.register(bus);
        de.masbw.registry.ModSounds.REGISTER.register(bus);
        de.masbw.registry.ModEntities.REGISTER.register(bus);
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
        // Basis: Lagetisch (Bauen, Vorschau, Menü) und Fahrzeug-Terminal
        r.playToServer(de.masbw.fob.FobPayloads.Build.TYPE, de.masbw.fob.FobPayloads.Build.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.fob.FobManager.buildRequested(sp, p.table(), p.id()));
        });
        r.playToServer(de.masbw.fob.FobPayloads.PreviewRequest.TYPE, de.masbw.fob.FobPayloads.PreviewRequest.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.fob.FobManager.previewRequested(sp, p.table(), p.id()));
        });
        r.playToClient(de.masbw.fob.FobPayloads.Preview.TYPE, de.masbw.fob.FobPayloads.Preview.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.FobClientHooks.preview(p)));
        r.playToClient(de.masbw.fob.FobPayloads.Menu.TYPE, de.masbw.fob.FobPayloads.Menu.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.FobClientHooks.menu(p)));
        r.playToServer(de.masbw.fob.VehicleWorkshop.Action.TYPE, de.masbw.fob.VehicleWorkshop.Action.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.fob.VehicleWorkshop.handle(sp, p));
        });
        r.playToClient(de.masbw.fob.VehicleWorkshop.Open.TYPE, de.masbw.fob.VehicleWorkshop.Open.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.FobClientHooks.workshop(p)));
        // Raketensilo
        r.playToServer(de.masbw.silo.SiloPayloads.Order.TYPE, de.masbw.silo.SiloPayloads.Order.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.silo.SiloPayloads.handle(sp, p));
        });
        r.playToClient(de.masbw.silo.SiloPayloads.State.TYPE, de.masbw.silo.SiloPayloads.State.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.SiloScreen.open(p.console(), p.data())));
        // Außenposten
        r.playToServer(de.masbw.fob.OutpostPayloads.Action.TYPE, de.masbw.fob.OutpostPayloads.Action.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.fob.OutpostPayloads.handle(sp, p));
        });
        r.playToClient(de.masbw.fob.OutpostPayloads.Open.TYPE, de.masbw.fob.OutpostPayloads.Open.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.RadioScreen.open(p.radio(), p.data())));
        // Einstellungen und Schwierigkeit
        r.playToServer(de.masbw.settings.Settings.Request.TYPE, de.masbw.settings.Settings.Request.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.settings.Settings.requested(sp));
        });
        r.playToServer(de.masbw.settings.Settings.Save.TYPE, de.masbw.settings.Settings.Save.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.settings.Settings.saved(sp, p.values()));
        });
        r.playToClient(de.masbw.settings.Settings.View.TYPE, de.masbw.settings.Settings.View.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.SettingsScreen.view(p)));
        // Militärkarte
        r.playToServer(de.masbw.map.MapPayloads.Request.TYPE, de.masbw.map.MapPayloads.Request.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.map.MapPayloads.Request.handle(sp, p));
        });
        r.playToClient(de.masbw.map.MapPayloads.Intel.TYPE, de.masbw.map.MapPayloads.Intel.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.map.MapClient.intel(p.markers())));
        r.playToClient(de.masbw.map.Recon.TilePayload.TYPE, de.masbw.map.Recon.TilePayload.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.map.MapTiles.recon(p.tx(), p.tz(), p.data())));
    }
}
