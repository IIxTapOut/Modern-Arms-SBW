package de.masbw.client;

import de.masbw.client.ui.Preview3D;
import de.masbw.fob.VehicleWorkshop;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Das Fahrzeug-Terminal (SBW-Fahrzeuge). Reiter „Bauen“: links die Fahrzeuge, die diese Anlage baut, rechts das
 * gewählte als drehbares 3D-Modell mit Maßen, Hülle, Energie, Plätzen und der Stückliste. Reiter „Aufrüsten“: die
 * Fahrzeuge auf den Plätzen, rechts ihre Werte und die Bausätze, die passen.
 */
public class WorkshopScreen extends Screen {
    private static final int W = 420, H = 236, ROW = 21, PER_PAGE = 9;
    private final BlockPos pos;
    private final CompoundTag data;
    private final List<CompoundTag> build = new ArrayList<>(), veh = new ArrayList<>();
    private int tab, page, sel;
    private float spinYaw = 210f, spinPitch = 16f;
    private boolean dragging;

    public WorkshopScreen(BlockPos pos, CompoundTag data, int tab, int page, int sel) {
        super(Component.translatable("screen.masbw.workshop"));
        this.pos = pos;
        this.data = data;
        for (Tag t : data.getList("build", Tag.TAG_COMPOUND)) build.add((CompoundTag) t);
        for (Tag t : data.getList("veh", Tag.TAG_COMPOUND)) veh.add((CompoundTag) t);
        this.tab = tab;
        this.page = page;
        this.sel = sel;
    }

    /** Vom Server: öffnen oder, wenn es schon offen ist, mit neuen Daten auffrischen (Reiter und Auswahl bleiben). */
    public static void open(BlockPos pos, CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof WorkshopScreen w && w.pos.equals(pos)) mc.setScreen(new WorkshopScreen(pos, data, w.tab, w.page, w.sel));
        else mc.setScreen(new WorkshopScreen(pos, data, 0, 0, 0));
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    private List<CompoundTag> rows() {
        return tab == 0 ? build : veh;
    }

    private static EntityType<?> type(CompoundTag t) {
        ResourceLocation rl = ResourceLocation.tryParse(t.getString("type"));
        return rl == null ? null : BuiltInRegistries.ENTITY_TYPE.get(rl);
    }

    private static Component name(CompoundTag t) {
        EntityType<?> e = type(t);
        return e == null ? Component.literal(t.getString("type")) : e.getDescription();
    }

    @Override
    protected void init() {
        int l = left(), tp = top();
        addRenderableWidget(Button.builder(Component.translatable("screen.masbw.workshop.tab_build"), b -> switchTab(0))
                .bounds(l, tp - 22, 100, 20).build()).active = tab != 0;
        addRenderableWidget(Button.builder(Component.translatable("screen.masbw.workshop.tab_kits"), b -> switchTab(1))
                .bounds(l + 104, tp - 22, 100, 20).build()).active = tab != 1;
        List<CompoundTag> rows = rows();
        int pages = Math.max(1, (rows.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.min(page, pages - 1);
        sel = rows.isEmpty() ? 0 : Math.min(sel, rows.size() - 1);
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= rows.size()) break;
            CompoundTag r = rows.get(idx);
            Component label = tab == 0 ? name(r) : Component.translatable("screen.masbw.workshop.spot" + r.getInt("kind"), r.getInt("bay"))
                    .append(" · ").append(name(r));
            Button b = Button.builder(label, x -> {
                sel = idx;
                rebuildWidgets();
            }).bounds(l + 4, tp + 22 + i * ROW, 150, 20).build();
            b.active = idx != sel;
            addRenderableWidget(b);
        }
        if (pages > 1) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                page = (page + pages - 1) % pages;
                rebuildWidgets();
            }).bounds(l + 4, tp + H - 24, 20, 20).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                page = (page + 1) % pages;
                rebuildWidgets();
            }).bounds(l + 134, tp + H - 24, 20, 20).build());
        }
        if (rows.isEmpty()) return;
        CompoundTag r = rows.get(sel);
        if (tab == 0) {
            boolean crate = r.getBoolean("crate");
            boolean level = crate || data.getInt("level") >= r.getInt("need");
            Button b = Button.builder(Component.translatable(crate ? "screen.masbw.workshop.build_crate" : "screen.masbw.workshop.build"),
                    x -> PacketDistributor.sendToServer(new VehicleWorkshop.Action(pos, 0, r.getString("type"), 0)))
                    .bounds(l + W - 124, tp + H - 24, 120, 20).build();
            b.active = level && (creative() || affordable(r.getList("cost", Tag.TAG_COMPOUND)));
            addRenderableWidget(b);
        } else {
            ListTag kits = r.getList("kits", Tag.TAG_COMPOUND);
            for (int i = 0; i < kits.size(); i++) {
                CompoundTag k = kits.getCompound(i);
                if (k.getBoolean("has")) continue;
                Button b = Button.builder(Component.translatable("screen.masbw.workshop.fit"),
                        x -> PacketDistributor.sendToServer(new VehicleWorkshop.Action(pos, 1, k.getString("id"), r.getInt("eid"))))
                        .bounds(l + W - 64, tp + 92 + i * 24, 60, 20).build();
                b.active = creative() || affordable(k.getList("cost", Tag.TAG_COMPOUND));
                addRenderableWidget(b);
            }
        }
    }

    private void switchTab(int t) {
        tab = t;
        page = 0;
        sel = 0;
        rebuildWidgets();
    }

    private static boolean creative() {
        var p = Minecraft.getInstance().player;
        return p != null && p.getAbilities().instabuild;
    }

    private static int have(List<Item> items) {
        var p = Minecraft.getInstance().player;
        int n = 0;
        if (p != null) for (ItemStack st : p.getInventory().items) if (items.contains(st.getItem())) n += st.getCount();
        return n;
    }

    private static List<Item> items(CompoundTag c) {
        List<Item> out = new ArrayList<>();
        for (Tag t : c.getList("items", Tag.TAG_STRING)) {
            ResourceLocation rl = ResourceLocation.tryParse(t.getAsString());
            if (rl != null) out.add(BuiltInRegistries.ITEM.get(rl));
        }
        return out;
    }

    /** Was im Inventar liegt, reicht (was fehlt, kann noch im Nachschublager liegen: das prüft der Server). */
    private static boolean affordable(ListTag cost) {
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int l = left(), tp = top();
        g.fill(l - 2, tp - 2, l + W + 2, tp + H + 2, 0xC0101010);
        g.fill(l + 158, tp + 20, l + 159, tp + H - 4, 0x60FFFFFF);
        Component head = Component.translatable("screen.masbw.workshop.fac_" + data.getString("fac"), data.getInt("level"));
        g.drawString(font, head, l + 4, tp + 6, 0xFFE8C547);
        // die Knöpfe noch einmal obendrauf, sie lagen unter dem Hintergrund
        for (var w : renderables) w.render(g, mx, my, pt);
        List<CompoundTag> rows = rows();
        if (rows.isEmpty()) {
            g.drawWordWrap(font, Component.translatable(tab == 0 ? "screen.masbw.workshop.none" : "screen.masbw.workshop.no_vehicles"),
                    l + 166, tp + 26, W - 172, 0xFFAAAAAA);
            return;
        }
        CompoundTag r = rows.get(sel);
        int px = l + 166, py = tp + 22;
        EntityType<?> et = type(r);
        Entity show = tab == 1 && Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getEntity(r.getInt("eid")) : null;
        if (show == null) show = Preview3D.dummy(et);
        if (!dragging) spinYaw += pt * 0.6f;
        float span = Math.max(r.getFloat("len"), Math.max(r.getFloat("wid"), r.getFloat("rotor")));
        if (span <= 0 && show != null) span = Math.max(3f, show.getBbWidth() * 2.5f);
        float hgt = r.contains("hgt") ? r.getFloat("hgt") : show == null ? 2 : show.getBbHeight();
        g.enableScissor(px, py, px + 150, py + 96);
        Preview3D.vehicle(g, show, px + 75, py + 52, 120, spinYaw, spinPitch, span, hgt);
        g.disableScissor();
        g.drawString(font, name(r), px + 156, py, 0xFFFFFFFF);
        if (tab == 0) renderBuild(g, r, px + 156, py + 12);
        else renderKits(g, r, px, py);
    }

    private void renderBuild(GuiGraphics g, CompoundTag r, int x, int y) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("screen.masbw.workshop.size", fmt(r.getFloat("len")), fmt(r.getFloat("wid")), fmt(r.getFloat("hgt"))));
        if (r.getFloat("rotor") > 0) lines.add(Component.translatable("screen.masbw.workshop.rotor", fmt(r.getFloat("rotor"))));
        lines.add(Component.translatable("screen.masbw.workshop.hull", Math.round(r.getFloat("hull"))));
        if (r.getInt("energy") > 0) lines.add(Component.translatable("screen.masbw.workshop.energy", r.getInt("energy") / 1000));
        lines.add(Component.translatable("screen.masbw.workshop.crew", r.getInt("seats")));
        for (Component c : lines) {
            g.drawString(font, c, x, y, 0xFFCCCCCC);
            y += 10;
        }
        y += 2;
        Component state;
        if (r.getBoolean("crate")) state = Component.translatable(r.getBoolean("fits") ? "screen.masbw.workshop.crated"
                : "screen.masbw.workshop.crated_big").withStyle(ChatFormatting.GOLD);
        else if (data.getInt("level") < r.getInt("need")) state = Component.translatable("screen.masbw.workshop.needs_level").withStyle(ChatFormatting.RED);
        else state = Component.translatable("screen.masbw.workshop.fits").withStyle(ChatFormatting.GREEN);
        g.drawWordWrap(font, state, x, y, W - (x - left()) - 4, 0xFFFFFFFF);
        // die Stückliste unter dem Bild, über die ganze rechte Seite
        int cx = left() + 166, cy = top() + 124;
        g.drawString(font, Component.translatable("screen.masbw.workshop.parts"), cx, cy, 0xFFE8C547);
        cy += 12;
        int col = 0;
        for (Tag t : r.getList("cost", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            List<Item> items = items(c);
            if (items.isEmpty()) continue;
            Item shown = items.get((int) (System.currentTimeMillis() / 1000 % items.size()));
            int n = c.getInt("n"), have = have(items);
            int ix = cx + col * 82, iy = cy;
            g.renderItem(new ItemStack(shown), ix, iy);
            g.drawString(font, (have >= n || creative() ? "§a" : "§c") + Math.min(have, 999) + "/" + n, ix + 18, iy + 4, 0xFFFFFFFF);
            col++;
            if (col == 3) {
                col = 0;
                cy += 18;
            }
        }
    }

    private void renderKits(GuiGraphics g, CompoundTag r, int px, int py) {
        CompoundTag st = r.getCompound("stats");
        int x = px + 156, y = py + 12;
        g.drawString(font, Component.translatable("screen.masbw.workshop.hull_now", Math.round(r.getFloat("health")), Math.round(st.getFloat("hull"))), x, y, 0xFFCCCCCC);
        g.drawString(font, Component.translatable("screen.masbw.workshop.armor_now", Math.round((1 - st.getFloat("armor")) * 100)), x, y + 10, 0xFFCCCCCC);
        if (st.getInt("energy") > 0)
            g.drawString(font, Component.translatable("screen.masbw.workshop.energy", st.getInt("energy") / 1000), x, y + 20, 0xFFCCCCCC);
        g.drawString(font, Component.translatable(st.getBoolean("decoy") ? "screen.masbw.workshop.decoy_yes" : "screen.masbw.workshop.decoy_no"), x, y + 30, 0xFFCCCCCC);
        ListTag kits = r.getList("kits", Tag.TAG_COMPOUND);
        int ky = top() + 92;
        for (int i = 0; i < kits.size(); i++) {
            CompoundTag k = kits.getCompound(i);
            int yy = ky + i * 24;
            String id = k.getString("id");
            g.drawString(font, Component.translatable("kit.masbw." + id).withStyle(k.getBoolean("has") ? ChatFormatting.GREEN : ChatFormatting.WHITE), px, yy, 0xFFFFFFFF);
            g.drawString(font, Component.translatable("kit.masbw." + id + ".desc"), px, yy + 10, 0xFF999999);
            if (k.getBoolean("has")) {
                g.drawString(font, Component.translatable("screen.masbw.workshop.fitted"), left() + W - 60, yy + 6, 0xFF7FDF7F);
                continue;
            }
            int cx = px + 150;
            for (Tag t : k.getList("cost", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                List<Item> items = items(c);
                if (items.isEmpty()) continue;
                int n = c.getInt("n"), have = have(items);
                g.renderItem(new ItemStack(items.get(0)), cx, yy + 1);
                g.drawString(font, (have >= n || creative() ? "§a" : "§c") + n, cx + 17, yy + 6, 0xFFFFFFFF);
                cx += 34;
            }
        }
    }

    private static String fmt(float f) {
        return String.format(Locale.ROOT, "%.1f", f);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int px = left() + 166, py = top() + 22;
        if (mx >= px && mx < px + 150 && my >= py && my < py + 96) {
            dragging = true;
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging) {
            spinYaw += (float) dx * 1.5f;
            spinPitch = Math.max(-10f, Math.min(60f, spinPitch + (float) dy));
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        renderTransparentBackground(g);
    }
}
