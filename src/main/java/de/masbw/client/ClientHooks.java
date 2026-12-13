package de.masbw.client;

import de.masbw.MaSbw;
import de.masbw.combat.SbwGuns;
import de.masbw.entity.SoldierRole;
import de.masbw.registry.ModRegistry;
import de.masbw.soldier.RecruitPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;

/** Client-Seite: Renderer und der Kasernen-Bildschirm. */
@EventBusSubscriber(modid = MaSbw.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientHooks {
    private ClientHooks() {}

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModRegistry.SOLDIER.get(), SoldierRenderer::new);
        e.registerEntityRenderer(ModRegistry.MERCENARY.get(), MercenaryRenderer::new);
        e.registerEntityRenderer(de.masbw.registry.ModEntities.SEAT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        e.registerBlockEntityRenderer(de.masbw.registry.ModBlocks.SLIDING_GATE_BE.get(), GateRenderers.SlidingGate::new);
        e.registerBlockEntityRenderer(de.masbw.registry.ModBlocks.BOOM_BARRIER_BE.get(), GateRenderers.Barrier::new);
        e.registerBlockEntityRenderer(de.masbw.registry.ModBlocks.SILO_BE.get(), SiloRenderers.Pad::new);
        e.registerBlockEntityRenderer(de.masbw.registry.ModBlocks.SILO_HATCH_BE.get(), SiloRenderers.Door::new);
        e.registerEntityRenderer(de.masbw.registry.ModEntities.CRUISE_MISSILE.get(), SiloRenderers.Flight::new);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        SiloRenderers.registerLayers(e);
    }

    @SubscribeEvent
    public static void keys(net.minecraftforge.client.event.RegisterKeyMappingsEvent e) {
        e.register(ModKeys.MAP);
        e.register(ModKeys.SETTINGS);
    }

    @SubscribeEvent
    public static void overlays(net.minecraftforge.client.event.RegisterGuiOverlaysEvent e) {
        e.registerAbove(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.CROSSHAIR.id(), "map_target",
                (gui, g, pt, w, h) -> de.masbw.client.map.MapClient.renderHud(g, pt));
    }

    public static void openBarracks(BlockPos pos) {
        Minecraft.getInstance().setScreen(new BarracksScreen(pos));
    }

    /** Eine Zeile je Rolle: was sie kann, was sie kostet, ein Knopf zum Anwerben. */
    public static class BarracksScreen extends Screen {
        private final BlockPos pos;
        private static final int ROW = 38;

        public BarracksScreen(BlockPos pos) {
            super(Component.translatable("screen.masbw.barracks"));
            this.pos = pos;
        }

        private int top() {
            return Math.max(34, height / 2 - (SoldierRole.values().length * ROW) / 2 + 8);
        }

        @Override
        public void init() {
            int left = width / 2 - 170;
            for (SoldierRole r : SoldierRole.values()) {
                int y = top() + r.ordinal() * ROW;
                addRenderableWidget(Button.builder(Component.translatable("screen.masbw.barracks.hire", r.cost),
                        b -> de.masbw.net.Net.sendToServer(new RecruitPayload(pos, r.ordinal()))).bounds(left + 250, y + 6, 90, 20).build());
            }
        }

        private int emeralds() {
            var p = Minecraft.getInstance().player;
            int n = 0;
            if (p != null) for (ItemStack st : p.getInventory().items) if (st.is(Items.EMERALD)) n += st.getCount();
            return n;
        }

        private static ItemStack icon(SoldierRole r) {
            for (String id : r.guns) {
                ItemStack st = de.masbw.combat.TaczGuns.create(id, 1f);
                if (!st.isEmpty()) return st;
            }
            return new ItemStack(Items.IRON_SWORD);
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float pt) {
            renderBackground(g);
            super.render(g, mx, my, pt);
            int left = width / 2 - 170;
            g.drawCenteredString(font, title, width / 2, top() - 30, 0xFFE8C547);
            g.drawCenteredString(font, Component.translatable("screen.masbw.barracks.emeralds", emeralds()), width / 2, top() - 17, 0xFF7FDF7F);
            for (SoldierRole r : SoldierRole.values()) {
                int y = top() + r.ordinal() * ROW;
                g.fill(left - 4, y - 2, left + 344, y + ROW - 3, 0x80000000);
                g.renderItem(icon(r), left, y + 8);
                g.drawString(font, Component.translatable("soldier_role.masbw." + r.id()), left + 22, y + 2, 0xFFFFFFFF);
                g.drawWordWrap(font, Component.translatable("soldier_role.masbw." + r.id() + ".desc"), left + 22, y + 14, 222, 0xFFAAAAAA);
            }
            g.drawCenteredString(font, Component.translatable("screen.masbw.barracks.help"), width / 2,
                    top() + SoldierRole.values().length * ROW + 2, 0xFF999999);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
