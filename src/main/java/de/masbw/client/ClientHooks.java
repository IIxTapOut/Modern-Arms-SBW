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
        e.registerEntityRenderer(ModRegistry.QUARTERMASTER.get(), ctx -> new net.minecraft.client.renderer.entity.HumanoidMobRenderer<
                de.masbw.entity.QuartermasterEntity, net.minecraft.client.model.HumanoidModel<de.masbw.entity.QuartermasterEntity>>(ctx,
                new net.minecraft.client.model.HumanoidModel<>(ctx.bakeLayer(net.minecraft.client.model.geom.ModelLayers.ZOMBIE)), 0.5f) {
            private static final net.minecraft.resources.ResourceLocation TEX = de.masbw.MaSbw.id("textures/entity/quartermaster.png");

            @Override
            public net.minecraft.resources.ResourceLocation getTextureLocation(de.masbw.entity.QuartermasterEntity q) {
                return TEX;
            }
        });
        e.registerEntityRenderer(de.masbw.registry.ModEntities.SEAT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        e.registerBlockEntityRenderer(de.masbw.registry.ModBlocks.SLIDING_GATE_BE.get(), GateRenderers.SlidingGate::new);
        e.registerBlockEntityRenderer(de.masbw.registry.ModBlocks.BOOM_BARRIER_BE.get(), GateRenderers.Barrier::new);
        e.registerBlockEntityRenderer(de.masbw.registry.ModBlocks.SILO_BE.get(), SiloRenderers.Pad::new);
        e.registerBlockEntityRenderer(de.masbw.registry.ModBlocks.SILO_HATCH_BE.get(), SiloRenderers.Door::new);
        e.registerEntityRenderer(de.masbw.registry.ModEntities.CRUISE_MISSILE.get(), SiloRenderers.Flight::new);
        e.registerEntityRenderer(de.masbw.registry.ModEntities.SUPPLY_DROP.get(), SupplyDropRenderer::new);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        SiloRenderers.registerLayers(e);
    }

    @SubscribeEvent
    public static void keys(net.minecraftforge.client.event.RegisterKeyMappingsEvent e) {
        e.register(ModKeys.MAP);
        e.register(ModKeys.SETTINGS);
        e.register(ModKeys.SKILLS);
        e.register(ModKeys.TRUPP);
    }

    @SubscribeEvent
    public static void overlays(net.minecraftforge.client.event.RegisterGuiOverlaysEvent e) {
        e.registerAbove(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.CROSSHAIR.id(), "map_target",
                (gui, g, pt, w, h) -> de.masbw.client.map.MapClient.renderHud(g, pt));
    }

    public static void openBarracks(BlockPos pos) {
        Minecraft.getInstance().setScreen(new BarracksScreen(pos));
    }

    /**
     * Eine Zeile je Rolle: was sie kann, was sie kostet, ein Knopf zum Anwerben. Passen nicht alle Rollen auf den
     * Bildschirm (große GUI-Skalierung), blättert das Mausrad; die Liste wird schmaler, wenn der Bildschirm schmal ist.
     */
    public static class BarracksScreen extends Screen {
        private final BlockPos pos;
        private static final int ROW = 38;
        private static int first;

        public BarracksScreen(BlockPos pos) {
            super(Component.translatable("screen.masbw.barracks"));
            this.pos = pos;
        }

        private static int count() {
            return SoldierRole.values().length;
        }

        private int w() {
            return Math.min(344, width - 24);
        }

        private int left() {
            return width / 2 - w() / 2;
        }

        private int visible() {
            return Math.max(1, Math.min(count(), (height - 34 - 14) / ROW));
        }

        private int top() {
            return Math.max(34, height / 2 - (visible() * ROW) / 2 + 8);
        }

        @Override
        public void init() {
            first = Math.max(0, Math.min(first, count() - visible()));
            int left = left();
            for (SoldierRole r : SoldierRole.values()) {
                int i = r.ordinal() - first;
                if (i < 0 || i >= visible()) continue;
                int y = top() + i * ROW;
                addRenderableWidget(Button.builder(Component.translatable("screen.masbw.barracks.hire", r.cost),
                        b -> de.masbw.net.Net.sendToServer(new RecruitPayload(pos, r.ordinal()))).bounds(left + w() - 94, y + 6, 90, 20).build());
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
            int left = left(), w = w();
            g.drawCenteredString(font, title, width / 2, top() - 30, 0xFFE8C547);
            g.drawCenteredString(font, Component.translatable("screen.masbw.barracks.emeralds", emeralds()), width / 2, top() - 17, 0xFF7FDF7F);
            for (SoldierRole r : SoldierRole.values()) {
                int i = r.ordinal() - first;
                if (i < 0 || i >= visible()) continue;
                int y = top() + i * ROW;
                g.fill(left - 4, y - 2, left + w, y + ROW - 3, 0x80000000);
                g.renderItem(icon(r), left, y + 8);
                g.drawString(font, Component.translatable("soldier_role.masbw." + r.id()), left + 22, y + 2, 0xFFFFFFFF);
                // Beschreibung: zwei Zeilen links vom Knopf, was nicht passt, wird gekürzt
                var lines = font.split(Component.translatable("soldier_role.masbw." + r.id() + ".desc"), w - 22 - 100);
                for (int k = 0; k < Math.min(2, lines.size()); k++)
                    g.drawString(font, lines.get(k), left + 22, y + 14 + k * 10, 0xFFAAAAAA);
            }
            int below = top() + visible() * ROW + 2;
            if (visible() < count())
                g.drawCenteredString(font, Component.translatable("screen.masbw.scroll", first + 1, first + visible(), count()),
                        width / 2, Math.min(height - 10, below), 0xFF999999);
            else
                g.drawCenteredString(font, Component.translatable("screen.masbw.barracks.help"), width / 2, below, 0xFF999999);
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double delta) {
            int n = Math.max(0, Math.min(count() - visible(), first - (int) Math.signum(delta)));
            if (n != first) {
                first = n;
                rebuildWidgets();
            }
            return true;
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
