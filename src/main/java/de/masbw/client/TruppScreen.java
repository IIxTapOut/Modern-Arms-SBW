package de.masbw.client;

import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import de.masbw.soldier.TruppMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import java.util.ArrayList;
import java.util.List;

/**
 * Das Truppenmenü (Taste H): links die Soldaten mit Rang, Name, Leben und Waffe, rechts der gewählte mit Erfahrung,
 * Abschüssen, Auftrag und seinen Befehlen; unten die Befehle an alle. Frischt sich alle zwei Sekunden auf.
 */
@EventBusSubscriber(modid = de.masbw.MaSbw.MODID, value = net.minecraftforge.api.distmarker.Dist.CLIENT)
public class TruppScreen extends Screen {
    private static final int ROW = 26;
    private static final int GOLD = 0xFFE8C547;
    @org.jetbrains.annotations.Nullable private static String selected;
    private CompoundTag data;
    private final List<CompoundTag> rows = new ArrayList<>();
    private int first;
    private long asked;

    public TruppScreen(CompoundTag data) {
        super(Component.translatable("screen.masbw.trupp"));
        set(data);
    }

    private void set(CompoundTag d) {
        data = d;
        rows.clear();
        for (Tag t : d.getList("soldiers", Tag.TAG_COMPOUND)) rows.add((CompoundTag) t);
        if (selected == null || rows.stream().noneMatch(r -> r.getString("id").equals(selected)))
            selected = rows.isEmpty() ? null : rows.get(0).getString("id");
    }

    /** Vom Server: öffnen oder auffrischen. */
    public static void open(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TruppScreen t) {
            t.set(data);
            t.rebuildWidgets();
        } else if (mc.screen == null) mc.setScreen(new TruppScreen(data));
    }

    @SubscribeEvent
    public static void key(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        while (ModKeys.TRUPP.consumeClick())
            if (mc.screen == null) send(-1, "");
    }

    private static void send(int cmd, String soldier) {
        de.masbw.net.Net.sendToServer(new TruppMenu.Action(cmd, soldier));
    }

    private int w() {
        return Math.min(420, width - 8);
    }

    private int h() {
        return Math.min(236, height - 8);
    }

    private int left() {
        return (width - w()) / 2;
    }

    private int top() {
        return (height - h()) / 2;
    }

    private int listW() {
        return Math.min(206, w() / 2);
    }

    private int perPage() {
        return Math.max(2, (h() - 22 - 46) / ROW);
    }

    @org.jetbrains.annotations.Nullable
    private CompoundTag sel() {
        for (CompoundTag r : rows) if (r.getString("id").equals(selected)) return r;
        return null;
    }

    @Override
    public void init() {
        int l = left(), t = top(), W = w(), H = h();
        // Befehle an alle, unten über die ganze Breite
        // zwei Reihen, damit die Beschriftungen auch bei großer GUI ganz zu lesen sind
        TruppMenu.Cmd[] all = {TruppMenu.Cmd.FOLLOW, TruppMenu.Cmd.HOLD, TruppMenu.Cmd.COME, TruppMenu.Cmd.MOUNT,
                TruppMenu.Cmd.FIRE_FREE, TruppMenu.Cmd.HOLD_FIRE, TruppMenu.Cmd.DISMOUNT};
        int label = font.width(Component.translatable("screen.masbw.trupp.all")) + 6;
        int bw = (W - 8 - label - 3 * 2) / 4;
        for (int i = 0; i < all.length; i++) {
            TruppMenu.Cmd c = all[i];
            Button b = Button.builder(Component.translatable("screen.masbw.trupp.cmd." + key(c)), x -> send(c.ordinal(), ""))
                    .bounds(l + 4 + label + (i % 4) * (bw + 2), t + H - 40 + (i / 4) * 19, bw, 18).build();
            b.setTooltip(Tooltip.create(Component.translatable("screen.masbw.trupp.cmd." + key(c) + ".tip")));
            b.active = !rows.isEmpty() && (c != TruppMenu.Cmd.MOUNT || true);
            addRenderableWidget(b);
        }
        // Hubschrauber-Taxi, oben rechts
        Button taxi = Button.builder(Component.translatable("screen.masbw.trupp.taxi"), x -> send(TruppMenu.TAXI, ""))
                .bounds(l + W - 4 - 110, t + 2, 110, 16).build();
        taxi.setTooltip(Tooltip.create(Component.translatable("screen.masbw.trupp.taxi.tip")));
        addRenderableWidget(taxi);
        // Blättern in der Liste
        int pages = Math.max(1, (rows.size() + perPage() - 1) / perPage());
        first = Math.min(first, (pages - 1) * perPage());
        if (pages > 1) {
            addRenderableWidget(Button.builder(Component.literal("▲"), b -> {
                first = Math.max(0, first - perPage());
                rebuildWidgets();
            }).bounds(l + listW() - 36, t + 3, 16, 14).build()).active = first > 0;
            addRenderableWidget(Button.builder(Component.literal("▼"), b -> {
                first = Math.min((pages - 1) * perPage(), first + perPage());
                rebuildWidgets();
            }).bounds(l + listW() - 18, t + 3, 16, 14).build()).active = first + perPage() < rows.size();
        }
        // Befehle an den Gewählten
        CompoundTag r = sel();
        if (r == null) return;
        String id = r.getString("id");
        boolean hold = r.getBoolean("holdFire"), riding = "RIDE".equals(r.getString("order"));
        TruppMenu.Cmd[] one = {TruppMenu.Cmd.FOLLOW, TruppMenu.Cmd.HOLD, TruppMenu.Cmd.COME,
                hold ? TruppMenu.Cmd.FIRE_FREE : TruppMenu.Cmd.HOLD_FIRE, riding ? TruppMenu.Cmd.DISMOUNT : TruppMenu.Cmd.MOUNT,
                TruppMenu.Cmd.TRUPP};
        int rx = l + listW() + 10, rw = (l + W - 4 - rx - 4) / 2;
        int by = t + H - 44 - 3 * 20;
        for (int i = 0; i < one.length; i++) {
            TruppMenu.Cmd c = one[i];
            Component lab = c == TruppMenu.Cmd.TRUPP
                    ? Component.translatable(r.getBoolean("inTrupp") ? "screen.masbw.trupp.leave" : "screen.masbw.trupp.join")
                    : Component.translatable("screen.masbw.trupp.cmd." + key(c));
            Button b = Button.builder(lab, x -> send(c.ordinal(), id)).bounds(rx + (i % 2) * (rw + 4), by + (i / 2) * 20, rw, 18).build();
            String order = r.getString("order");
            b.active = switch (c) {
                case FOLLOW -> !"FOLLOW".equals(order);
                case HOLD -> !"HOLD".equals(order);
                default -> true;
            };
            if (c != TruppMenu.Cmd.TRUPP) b.setTooltip(Tooltip.create(Component.translatable("screen.masbw.trupp.cmd." + key(c) + ".tip")));
            addRenderableWidget(b);
        }
    }

    private static String key(TruppMenu.Cmd c) {
        return c.name().toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    public void tick() {
        if (Util.getMillis() - asked > 2000) {
            asked = Util.getMillis();
            send(-1, "");
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int l = left(), t = top();
        if (button == 0 && mx >= l + 2 && mx < l + listW() && my >= t + 20) {
            int i = (int) ((my - t - 20) / ROW);
            if (i >= 0 && i < perPage() && first + i < rows.size()) {
                selected = rows.get(first + i).getString("id");
                rebuildWidgets();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        int before = first;
        first = Math.max(0, Math.min(Math.max(0, rows.size() - perPage()), first - (int) Math.signum(delta)));
        if (first != before) rebuildWidgets();
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static Component name(CompoundTag r) {
        Component c = Component.Serializer.fromJson(r.getString("name"));
        return c == null ? Component.literal("?") : c;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int l = left(), t = top(), W = w(), H = h();
        g.fill(l - 2, t - 2, l + W + 2, t + H + 2, 0xE0101410);
        g.fill(l + listW() + 4, t + 20, l + listW() + 5, t + H - 44, 0x60FFFFFF);
        long inTrupp = rows.stream().filter(r -> r.getBoolean("inTrupp")).count();
        g.drawString(font, title, l + 6, t + 6, GOLD);
        g.drawString(font, Component.translatable("screen.masbw.trupp.count", inTrupp, rows.size() - inTrupp), l + 6 + font.width(title) + 8,
                t + 6, 0xFF9A9A9A);
        g.drawString(font, Component.translatable("screen.masbw.trupp.all"), l + 4, t + H - 35, 0xFFBBBBBB);
        if (rows.isEmpty()) {
            g.drawWordWrap(font, Component.translatable("screen.masbw.trupp.empty"), l + 8, t + 26, W - 16, 0xFFAAAAAA);
            super.render(g, mx, my, pt);
            return;
        }
        // die Liste
        for (int i = 0; i < perPage() && first + i < rows.size(); i++) {
            CompoundTag r = rows.get(first + i);
            int y = t + 20 + i * ROW, x = l + 4;
            boolean isSel = r.getString("id").equals(selected);
            boolean hover = mx >= l + 2 && mx < l + listW() && my >= y && my < y + ROW - 2;
            g.fill(x - 2, y, l + listW(), y + ROW - 2, isSel ? 0x6060704A : hover ? 0x40FFFFFF : 0x20FFFFFF);
            ItemStack weapon = ItemStack.of(r.getCompound("weapon"));
            if (!weapon.isEmpty()) g.renderItem(weapon, x, y + 4);
            int nx = x + 19;
            Component nm = name(r);
            String s = font.plainSubstrByWidth(nm.getString(), listW() - 60 - (r.getBoolean("inTrupp") ? 8 : 0));
            g.drawString(font, (r.getBoolean("inTrupp") ? "§6★ §r" : "") + s, nx, y + 3, 0xFFFFFFFF, false);
            // Lebensbalken und Auftrag
            float f = r.getFloat("health") / Math.max(1f, r.getFloat("max"));
            int bw = 54;
            g.fill(nx, y + 15, nx + bw, y + 19, 0xFF3A1010);
            g.fill(nx, y + 15, nx + Math.round(bw * Math.min(1f, f)), y + 19, f > 0.6f ? 0xFF4CC24C : f > 0.3f ? 0xFFE0B030 : 0xFFD04040);
            Component st = state(r);
            g.drawString(font, st, nx + bw + 6, y + 13, 0xFFB0B0B0, false);
            String d = r.getInt("dist") + " m";
            g.drawString(font, d, l + listW() - 4 - font.width(d), y + 3, 0xFF8A8A8A, false);
        }
        // der Gewählte
        CompoundTag r = sel();
        if (r != null) detail(g, r, l + listW() + 10, t + 20);
        super.render(g, mx, my, pt);
    }

    private static Component state(CompoundTag r) {
        if (r.getBoolean("wounded")) return Component.translatable("screen.masbw.trupp.state.wounded").withStyle(ChatFormatting.RED);
        Component o = Component.translatable("screen.masbw.trupp.state." + r.getString("order").toLowerCase(java.util.Locale.ROOT));
        return r.getBoolean("holdFire") ? o.copy().append(Component.translatable("screen.masbw.trupp.state.holdfire")) : o;
    }

    private void detail(GuiGraphics g, CompoundTag r, int x, int y) {
        int room = left() + w() - x - 4;
        g.drawString(font, font.plainSubstrByWidth(name(r).getString(), room), x, y, 0xFFFFFFFF, false);
        y += 11;
        SoldierRole role = SoldierRole.values()[Math.max(0, Math.min(SoldierRole.values().length - 1, r.getInt("role")))];
        g.drawString(font, Component.translatable("rank.masbw." + r.getInt("rank")).append(" · ")
                .append(Component.translatable("soldier_role.masbw." + role.id())), x, y, GOLD, false);
        y += 12;
        // Erfahrung bis zum nächsten Rang
        int xp = r.getInt("xp"), from = r.getInt("xpFrom"), to = r.getInt("xpTo");
        int bw = Math.min(room, 150);
        g.fill(x, y, x + bw, y + 5, 0xFF202830);
        float f = to < 0 ? 1f : (xp - from) / (float) Math.max(1, to - from);
        g.fill(x, y, x + Math.round(bw * Math.max(0, Math.min(1, f))), y + 5, 0xFF5AA0E0);
        y += 7;
        g.drawString(font, to < 0 ? Component.translatable("screen.masbw.trupp.xp_max", xp)
                : Component.translatable("screen.masbw.trupp.xp", xp, to), x, y, 0xFFB0B0B0, false);
        y += 11;
        g.drawString(font, Component.translatable("screen.masbw.trupp.health", Math.round(r.getFloat("health")), Math.round(r.getFloat("max")),
                r.getInt("armor")), x, y, 0xFFB0B0B0, false);
        y += 10;
        g.drawString(font, Component.translatable("screen.masbw.trupp.kills", r.getInt("kills")), x, y, 0xFFB0B0B0, false);
        y += 10;
        ItemStack weapon = ItemStack.of(r.getCompound("weapon"));
        Component wn = weapon.isEmpty() ? Component.translatable("screen.masbw.trupp.no_weapon") : weapon.getHoverName();
        g.drawString(font, Component.translatable("screen.masbw.trupp.weapon").append(font.plainSubstrByWidth(wn.getString(), room - 40)),
                x, y, 0xFFB0B0B0, false);
        y += 10;
        Component st = state(r);
        if (r.contains("vehicle")) {
            Component v = Component.Serializer.fromJson(r.getString("vehicle"));
            if (v != null) st = st.copy().append(": ").append(v);
        }
        g.drawString(font, Component.literal(font.plainSubstrByWidth(st.getString(), room)), x, y, 0xFFD0D0D0, false);
    }
}
