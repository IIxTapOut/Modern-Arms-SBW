package de.masbw;

import com.mojang.logging.LogUtils;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.SoldierEntity;
import de.masbw.registry.ModRegistry;
import de.masbw.soldier.RecruitPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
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
        return new ResourceLocation(MODID, path);
    }

    /** Der Beute-Modifikator, der ausgeblendete SBW-Dinge herausnimmt (data/masbw/loot_modifiers/hide_sbw.json). */
    public static final net.minecraftforge.registries.DeferredRegister<com.mojang.serialization.Codec<? extends net.minecraftforge.common.loot.IGlobalLootModifier>> LOOT_MODIFIERS =
            net.minecraftforge.registries.DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MODID);

    static {
        LOOT_MODIFIERS.register("hide_sbw", de.masbw.compat.HideLoot.CODEC);
        LOOT_MODIFIERS.register("city_loot", de.masbw.world.CityLootModifier.CODEC);
    }

    public MaSbw() {
        IEventBus bus = net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        ModRegistry.register(bus);
        de.masbw.registry.ModBlocks.REGISTER.register(bus);
        net.minecraftforge.common.crafting.CraftingHelper.register(de.masbw.registry.CheapAmmo.SERIALIZER);
        de.masbw.registry.ModBlocks.BLOCK_ENTITIES.register(bus);
        de.masbw.registry.ModItems.REGISTER.register(bus);
        de.masbw.registry.ModSounds.REGISTER.register(bus);
        de.masbw.registry.ModEntities.REGISTER.register(bus);
        LOOT_MODIFIERS.register(bus);
        bus.addListener(MaSbw::attributes);
        bus.addListener(MaSbw::spawnPlacements);
        payloads();
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist == net.minecraftforge.api.distmarker.Dist.CLIENT) de.masbw.client.MaSbwClient.init();
        bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent e) -> e.enqueueWork(de.masbw.net.Net::register));
    }

    private static void attributes(EntityAttributeCreationEvent e) {
        e.put(ModRegistry.SOLDIER.get(), SoldierEntity.createAttributes().build());
        e.put(ModRegistry.MERCENARY.get(), MercenaryEntity.createAttributes().build());
        e.put(ModRegistry.QUARTERMASTER.get(), de.masbw.entity.QuartermasterEntity.createAttributes().build());
    }

    private static void spawnPlacements(SpawnPlacementRegisterEvent e) {
        // selten, an der Oberfläche, bei jedem Licht (es sind Menschen, keine Untoten), abschaltbar
        e.register(ModRegistry.MERCENARY.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> Config.MERCENARY_SPAWNS.get()
                        && (reason != MobSpawnType.NATURAL || level.canSeeSky(pos))
                        && Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    private static void payloads() {
        de.masbw.net.Net.playToServer(RecruitPayload.TYPE, RecruitPayload.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> RecruitPayload.handle(sp, p));
        });
        // Basis: Lagetisch (Bauen, Vorschau, Menü) und Fahrzeug-Terminal
        de.masbw.net.Net.playToServer(de.masbw.fob.FobPayloads.Build.TYPE, de.masbw.fob.FobPayloads.Build.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.fob.FobManager.buildRequested(sp, p.table(), p.id()));
        });
        de.masbw.net.Net.playToServer(de.masbw.fob.FobPayloads.PreviewRequest.TYPE, de.masbw.fob.FobPayloads.PreviewRequest.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.fob.FobManager.previewRequested(sp, p.table(), p.id()));
        });
        de.masbw.net.Net.playToClient(de.masbw.fob.FobPayloads.Preview.TYPE, de.masbw.fob.FobPayloads.Preview.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.FobClientHooks.preview(p)));
        de.masbw.net.Net.playToClient(de.masbw.fob.FobPayloads.Menu.TYPE, de.masbw.fob.FobPayloads.Menu.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.FobClientHooks.menu(p)));
        de.masbw.net.Net.playToServer(de.masbw.soldier.Personal.Action.TYPE, de.masbw.soldier.Personal.Action.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.soldier.Personal.handle(sp, p));
        });
        de.masbw.net.Net.playToServer(de.masbw.fob.VehicleWorkshop.Action.TYPE, de.masbw.fob.VehicleWorkshop.Action.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.fob.VehicleWorkshop.handle(sp, p));
        });
        de.masbw.net.Net.playToClient(de.masbw.fob.VehicleWorkshop.Open.TYPE, de.masbw.fob.VehicleWorkshop.Open.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.FobClientHooks.workshop(p)));
        // Raketensilo
        de.masbw.net.Net.playToServer(de.masbw.silo.SiloPayloads.Order.TYPE, de.masbw.silo.SiloPayloads.Order.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.silo.SiloPayloads.handle(sp, p));
        });
        de.masbw.net.Net.playToClient(de.masbw.silo.SiloPayloads.State.TYPE, de.masbw.silo.SiloPayloads.State.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.SiloScreen.open(p.console(), p.data())));
        // Außenposten
        de.masbw.net.Net.playToServer(de.masbw.fob.OutpostPayloads.Action.TYPE, de.masbw.fob.OutpostPayloads.Action.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.fob.OutpostPayloads.handle(sp, p));
        });
        de.masbw.net.Net.playToClient(de.masbw.fob.OutpostPayloads.Open.TYPE, de.masbw.fob.OutpostPayloads.Open.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.RadioScreen.open(p.radio(), p.data())));
        // Schnellreise
        de.masbw.net.Net.playToServer(de.masbw.fob.FastTravel.Go.TYPE, de.masbw.fob.FastTravel.Go.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.fob.FastTravel.handle(sp, p));
        });
        de.masbw.net.Net.playToClient(de.masbw.fob.FastTravel.Open.TYPE, de.masbw.fob.FastTravel.Open.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.TravelScreen.open(p.data())));
        // Fallschirm
        de.masbw.net.Net.playToServer(de.masbw.gear.Parachutes.Deploy.TYPE, de.masbw.gear.Parachutes.Deploy.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.gear.Parachutes.deploy(sp));
        });
        de.masbw.net.Net.playToClient(de.masbw.gear.Parachutes.State.TYPE, de.masbw.gear.Parachutes.State.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.ParachuteClient.state(p.entity(), p.open())));
        // Truppenmenü
        de.masbw.net.Net.playToServer(de.masbw.soldier.TruppMenu.Action.TYPE, de.masbw.soldier.TruppMenu.Action.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.soldier.TruppMenu.handle(sp, p));
        });
        de.masbw.net.Net.playToClient(de.masbw.soldier.TruppMenu.Open.TYPE, de.masbw.soldier.TruppMenu.Open.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.TruppScreen.open(p.data())));
        // Wahl des Grundrisses der Basis
        de.masbw.net.Net.playToServer(de.masbw.fob.LayoutChoice.Choose.TYPE, de.masbw.fob.LayoutChoice.Choose.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.fob.LayoutChoice.handle(sp, p));
        });
        de.masbw.net.Net.playToClient(de.masbw.fob.LayoutChoice.Open.TYPE, de.masbw.fob.LayoutChoice.Open.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.LayoutScreen.open(p.current())));
        // Kennung der Welt (Kartenspeicher)
        de.masbw.net.Net.playToClient(de.masbw.map.WorldId.Payload.TYPE, de.masbw.map.WorldId.Payload.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.map.MapTiles.worldId(p.id())));
        // Skills
        de.masbw.net.Net.playToServer(de.masbw.skill.Skills.Action.TYPE, de.masbw.skill.Skills.Action.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.skill.Skills.handle(sp, p));
        });
        de.masbw.net.Net.playToClient(de.masbw.skill.Skills.Sync.TYPE, de.masbw.skill.Skills.Sync.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.SkillScreen.sync(p.book(), p.progress())));
        // Einstellungen und Schwierigkeit
        de.masbw.net.Net.playToServer(de.masbw.settings.Settings.Request.TYPE, de.masbw.settings.Settings.Request.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.settings.Settings.requested(sp));
        });
        de.masbw.net.Net.playToServer(de.masbw.settings.Settings.Save.TYPE, de.masbw.settings.Settings.Save.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.settings.Settings.saved(sp, p.values()));
        });
        de.masbw.net.Net.playToClient(de.masbw.settings.Settings.View.TYPE, de.masbw.settings.Settings.View.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.SettingsScreen.view(p)));
        // Militärkarte
        de.masbw.net.Net.playToServer(de.masbw.map.MapPayloads.Request.TYPE, de.masbw.map.MapPayloads.Request.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) ctx.enqueueWork(() -> de.masbw.map.MapPayloads.Request.handle(sp, p));
        });
        de.masbw.net.Net.playToClient(de.masbw.map.MapPayloads.Intel.TYPE, de.masbw.map.MapPayloads.Intel.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.map.MapClient.intel(p.markers())));
        de.masbw.net.Net.playToClient(de.masbw.map.CityMap.TilePayload.TYPE, de.masbw.map.CityMap.TilePayload.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.map.MapTiles.city(p.tx(), p.tz(), p.data())));
        de.masbw.net.Net.playToClient(de.masbw.map.Recon.TilePayload.TYPE, de.masbw.map.Recon.TilePayload.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> de.masbw.client.map.MapTiles.recon(p.tx(), p.tz(), p.data())));
    }
}
