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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Das Fahrzeug-Terminal (SBW-Fahrzeuge). Reiter „Bauen“: links die Fahrzeuge, die diese Anlage baut, rechts das
 * gewählte als drehbares 3D-Modell mit Maßen, Hülle, Energie, Plätzen und der Stückliste. Reiter „Aufrüsten“: die
 * Fahrzeuge auf den Plätzen, rechts ihre Werte und die Bausätze, die passen.
 */
public class WorkshopScreen extends Screen {
    private static final int ROW = 21;
    /** Die Nachrüstsätze rechts unter dem Bild: eine Zeile je Satz (Name, Kosten, Knopf), die Beschreibung im Tooltip. */
    private static final int KITS_TOP = 92, KIT_ROW = 19;
    /** Gewählte Gruppe der Bauliste („all“ oder eine aus {@link #group}); bleibt beim Auffrischen erhalten. */
    public static String lastGroup = "all";
    private final BlockPos pos;
    private final CompoundTag data;
    private final List<CompoundTag> build = new ArrayList<>(), veh = new ArrayList<>(), depot = new ArrayList<>();
    /** Die Bauliste der gewählten Gruppe, alphabetisch. */
    private final List<CompoundTag> shown = new ArrayList<>();
    /** Gruppen, die in der Bauliste vorkommen (in fester Reihenfolge). */
    private final List<String> groups = new ArrayList<>();
    private int tab, page, sel;
    private float spinYaw = 210f, spinPitch = 16f;
    private boolean dragging;

    public WorkshopScreen(BlockPos pos, CompoundTag data, int tab, int page, int sel) {
        super(Component.translatable("screen.masbw.workshop"));
        this.pos = pos;
        this.data = data;
        for (Tag t : data.getList("build", Tag.TAG_COMPOUND)) build.add((CompoundTag) t);
        for (Tag t : data.getList("veh", Tag.TAG_COMPOUND)) veh.add((CompoundTag) t);
        for (Tag t : data.getList("depot", Tag.TAG_COMPOUND)) depot.add((CompoundTag) t);
        this.tab = tab;
        this.page = page;
        this.sel = sel;
        for (String g : GROUPS) for (CompoundTag e : build) if (group(e).equals(g) && !groups.contains(g)) groups.add(g);
        if (!"all".equals(lastGroup) && !groups.contains(lastGroup)) lastGroup = "all";
        filter();
    }

    private static final java.util.Set<String> ARTILLERY = java.util.Set.of(
            "superbwarfare:plz_05", "ashvehicle:tos", "vvp:m142_himars");

    private static final String[] GROUPS = {"tank", "apc", "car", "support", "plane", "drone", "heli", "other"};

    /** Gruppe eines Fahrzeugs nach seiner SBW-Art. */
    private static String group(CompoundTag e) {
        // SBW führt einige Raketen- und Geschützwerfer als Panzer: die gehören zu Flak/Artillerie.
        if (ARTILLERY.contains(e.getString("type"))) return "support";
        return switch (e.getString("vt")) {
            case "TANK" -> "tank";
            case "APC" -> "apc";
            case "CAR" -> "car";
            case "AA", "ARTILLERY", "DEFENSE" -> "support";
            case "AIRPLANE" -> "plane";
            case "DRONE" -> "drone";
            case "HELICOPTER" -> "heli";
            default -> "other";
        };
    }

    private void filter() {
        shown.clear();
        for (CompoundTag e : build) if ("all".equals(lastGroup) || group(e).equals(lastGroup)) shown.add(e);
        shown.sort(java.util.Comparator.comparing(e -> name(e).getString().toLowerCase(Locale.ROOT)));
    }

    /** Fenster so breit und hoch, wie der Bildschirm erlaubt (große GUI-Skalierung: etwa 426 × 240). */
    private int w() {
        return Math.min(420, width - 8);
    }

    private int h() {
        return Math.min(236, height - 26);
    }

    /** Die Gruppen-Reihe gibt es nur in der Bauliste und nur, wenn mehr als eine Gruppe vorkommt. */
    private boolean chips() {
        return tab == 0 && groups.size() > 1;
    }

    /** Wo die Liste links beginnt. */
    private int listTop() {
        return top() + (chips() ? 38 : 22);
    }

    private int perPage() {
        return Math.max(3, (top() + h() - 26 - listTop()) / ROW);
    }

    /** Vom Server: öffnen oder, wenn es schon offen ist, mit neuen Daten auffrischen (Reiter und Auswahl bleiben). */
    public static void open(BlockPos pos, CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof WorkshopScreen w && w.pos.equals(pos)) mc.setScreen(new WorkshopScreen(pos, data, w.tab, w.page, w.sel));
        else mc.setScreen(new WorkshopScreen(pos, data, 0, 0, 0));
    }

    private int left() {
        return (width - w()) / 2;
    }

    private int top() {
        return (height - h()) / 2 + 11;
    }

    private List<CompoundTag> rows() {
        return tab == 0 ? shown : tab == 1 ? veh : depot;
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
    public void init() {
        int l = left(), tp = top();
        addRenderableWidget(Button.builder(Component.translatable("screen.masbw.workshop.tab_build"), b -> switchTab(0))
                .bounds(l, tp - 22, 100, 20).build()).active = tab != 0;
        addRenderableWidget(Button.builder(Component.translatable("screen.masbw.workshop.tab_kits"), b -> switchTab(1))
                .bounds(l + 104, tp - 22, 100, 20).build()).active = tab != 1;
        addRenderableWidget(Button.builder(Component.translatable("screen.masbw.workshop.tab_depot", depot.size()), b -> switchTab(2))
                .bounds(l + 208, tp - 22, 100, 20).build()).active = tab != 2;
        int W = w(), H = h();
        if (chips()) {
            // Gruppen der Bauliste: Alle, dann was vorkommt
            List<String> all = new ArrayList<>();
            all.add("all");
            all.addAll(groups);
            int x = l + 4;
            for (String g : all) {
                Component label = Component.translatable("screen.masbw.workshop.group." + g);
                int bw = font.width(label) + 10;
                Button b = Button.builder(label, btn -> {
                    lastGroup = g;
                    page = 0;
                    sel = 0;
                    filter();
                    rebuildWidgets();
                }).bounds(x, tp + 17, bw, 16).build();
                b.active = !g.equals(lastGroup);
                addRenderableWidget(b);
                x += bw + 2;
            }
        }
        List<CompoundTag> rows = rows();
        int per = perPage();
        int pages = Math.max(1, (rows.size() + per - 1) / per);
        page = Math.min(page, pages - 1);
        sel = rows.isEmpty() ? 0 : Math.min(sel, rows.size() - 1);
        for (int i = 0; i < per; i++) {
            int idx = page * per + i;
            if (idx >= rows.size()) break;
            CompoundTag r = rows.get(idx);
            Component label = tab == 0 ? buildLabel(r) : tab == 2 ? name(r) : vehLabel(r);
            if (font.width(label) > 142)
                label = Component.literal(font.plainSubstrByWidth(label.getString(), 136) + "…").withStyle(label.getStyle());
            Button b = Button.builder(label, x -> {
                sel = idx;
                rebuildWidgets();
            }).bounds(l + 4, listTop() + i * ROW, 150, 20).build();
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
                    x -> de.masbw.net.Net.sendToServer(new VehicleWorkshop.Action(pos, 0, r.getString("type"), 0)))
                    .bounds(l + W - 124, tp + H - 24, 120, 20).build();
            b.active = level && "NONE".equals(have(r)) && (creative() || affordable(r.getList("cost", Tag.TAG_COMPOUND)));
            addRenderableWidget(b);
        } else if (tab == 2) {
            addRenderableWidget(Button.builder(Component.translatable("screen.masbw.workshop.roll_out"),
                    x -> de.masbw.net.Net.sendToServer(new VehicleWorkshop.Action(pos, 3, r.getString("type"), r.getInt("idx"))))
                    .bounds(l + W - 124, tp + H - 24, 120, 20).build());
        } else if ("away".equals(r.getString("where"))) {
            int cost = data.getInt("recallCost");
            Button recall = Button.builder(Component.translatable(cost > 0 ? "screen.masbw.workshop.recall_cost" : "screen.masbw.workshop.recall", cost),
                    x -> de.masbw.net.Net.sendToServer(new VehicleWorkshop.Action(pos, 4, r.getString("type"), 0)))
                    .bounds(l + W - 124, tp + H - 24, 120, 20).build();
            recall.active = !r.getBoolean("busy");
            recall.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable(
                    r.getBoolean("busy") ? "screen.masbw.workshop.recall.busy" : "screen.masbw.workshop.recall.tip")));
            addRenderableWidget(recall);
        } else {
            Button store = Button.builder(Component.translatable("screen.masbw.workshop.store"),
                    x -> de.masbw.net.Net.sendToServer(new VehicleWorkshop.Action(pos, 2, r.getString("type"), r.getInt("eid"))))
                    .bounds(l + W - 124, tp + H - 24, 120, 20).build();
            store.active = !r.getBoolean("busy");
            store.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable(
                    r.getBoolean("busy") ? "screen.masbw.workshop.store.busy" : "screen.masbw.workshop.store.tip")));
            addRenderableWidget(store);
            if (r.getBoolean("runway")) {
                Button rw = Button.builder(Component.translatable("screen.masbw.workshop.runway"),
                        x -> de.masbw.net.Net.sendToServer(new VehicleWorkshop.Action(pos, 5, r.getString("type"), r.getInt("eid"))))
                        .bounds(l + W - 248, tp + H - 24, 120, 20).build();
                rw.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.masbw.workshop.runway.tip")));
                addRenderableWidget(rw);
            }
            ListTag kits = "spot".equals(r.getString("where")) || !r.contains("where") ? r.getList("kits", Tag.TAG_COMPOUND) : new ListTag();
            for (int i = 0; i < kits.size(); i++) {
                CompoundTag k = kits.getCompound(i);
                if (k.getBoolean("has")) continue;
                Button b = Button.builder(Component.translatable("screen.masbw.workshop.fit"),
                        x -> de.masbw.net.Net.sendToServer(new VehicleWorkshop.Action(pos, 1, k.getString("id"), r.getInt("eid"))))
                        .bounds(l + W - 64, tp + KITS_TOP + i * KIT_ROW, 60, 20).build();
                b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("kit.masbw." + k.getString("id"))
                        .append("\n").append(Component.translatable("kit.masbw." + k.getString("id") + ".desc"))));
                b.active = creative() || affordable(k.getList("cost", Tag.TAG_COMPOUND));
                addRenderableWidget(b);
            }
        }
    }

    /** Schon da (draußen oder im Depot): NONE, OUT, STORED. */
    private static String have(CompoundTag r) {
        return r.contains("have") ? r.getString("have") : "NONE";
    }

    /** Ein Fahrzeug im Reiter „Fahrzeuge“: wo es steht, dann sein Name. */
    private static Component vehLabel(CompoundTag r) {
        return switch (r.getString("where")) {
            case "base" -> Component.translatable("screen.masbw.workshop.where_base").append(" · ").append(name(r));
            case "away" -> Component.translatable("screen.masbw.workshop.where_away").append(" · ").append(name(r))
                    .withStyle(ChatFormatting.GOLD);
            default -> Component.translatable("screen.masbw.workshop.spot" + r.getInt("kind"), r.getInt("bay")).append(" · ").append(name(r));
        };
    }

    private static Component buildLabel(CompoundTag r) {
        return switch (have(r)) {
            case "OUT" -> name(r).copy().append(" ✔").withStyle(ChatFormatting.GRAY);
            case "STORED" -> name(r).copy().append(" ▣").withStyle(ChatFormatting.GRAY);
            default -> name(r);
        };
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
        renderBackground(g);
        super.render(g, mx, my, pt);
        int l = left(), tp = top(), W = w(), H = h();
        g.fill(l - 2, tp - 2, l + W + 2, tp + H + 2, 0xC0101010);
        g.fill(l + 158, rightTop() - 2, l + 159, tp + H - 4, 0x60FFFFFF);
        Component head = Component.translatable("screen.masbw.workshop.fac_" + data.getString("fac"), data.getInt("level"));
        g.drawString(font, head, l + 4, tp + 6, 0xFFE8C547);
        // die Knöpfe noch einmal obendrauf, sie lagen unter dem Hintergrund
        for (var w : renderables) w.render(g, mx, my, pt);
        List<CompoundTag> rows = rows();
        if (rows.isEmpty()) {
            g.drawWordWrap(font, Component.translatable(tab == 0 ? "screen.masbw.workshop.none" : tab == 1 ? "screen.masbw.workshop.no_vehicles"
                            : "screen.masbw.workshop.depot_empty"),
                    l + 166, rightTop() + 4, W - 172, 0xFFAAAAAA);
            return;
        }
        CompoundTag r = rows.get(sel);
        int px = l + 166, py = rightTop();
        EntityType<?> et = type(r);
        Entity show = tab == 1 && Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getEntity(r.getInt("eid")) : null;
        if (show == null) show = Preview3D.dummy(et);
        if (!dragging) spinYaw += pt * 0.6f;
        float span = Math.max(r.getFloat("len"), Math.max(r.getFloat("wid"), r.getFloat("rotor")));
        if (span <= 0 && show != null) span = Math.max(3f, show.getBbWidth() * 2.5f);
        float hgt = r.contains("hgt") ? r.getFloat("hgt") : show == null ? 2 : show.getBbHeight();
        int pb = Math.min(py + 96, top() + KITS_TOP - 2);        // nicht in die Bausätze darunter
        g.enableScissor(px, py, px + 150, pb);
        Preview3D.vehicle(g, show, px, py, px + 150, pb, spinYaw, spinPitch, span, hgt);
        g.disableScissor();
        int ny = wrap(g, name(r), px + 156, py, l + w() - px - 160, 0xFFFFFFFF);
        if (tab == 0) renderBuild(g, r, px + 156, ny + 2);
        else if (tab == 2) renderStored(g, r, px + 156, ny + 2);
        else if ("away".equals(r.getString("where"))) renderAway(g, r, px + 156, ny + 2);
        else {
            renderKits(g, r, px, py);
            kitTooltip(g, r, mx, my);
        }
    }

    /** Wo rechts Bild und Werte beginnen (unter der Gruppen-Reihe). */
    private int rightTop() {
        return top() + (chips() ? 38 : 22);
    }

    /** Text auf die Breite umbrechen; gibt die nächste freie Zeile zurück. */
    private int wrap(GuiGraphics g, Component c, int x, int y, int room, int color) {
        for (var line : font.split(c, Math.max(40, room))) {
            g.drawString(font, line, x, y, color);
            y += 10;
        }
        return y;
    }

    private void renderBuild(GuiGraphics g, CompoundTag r, int x, int y) {
        int W = w(), room = left() + W - x - 4;
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("screen.masbw.workshop.size", fmt(r.getFloat("len")), fmt(r.getFloat("wid")), fmt(r.getFloat("hgt"))));
        if (r.getFloat("rotor") > 0) lines.add(Component.translatable("screen.masbw.workshop.rotor", fmt(r.getFloat("rotor"))));
        lines.add(Component.translatable("screen.masbw.workshop.hull", Math.round(r.getFloat("hull"))));
        if (r.getInt("energy") > 0) lines.add(Component.translatable("screen.masbw.workshop.energy", mfe(r.getInt("energy"))));
        lines.add(Component.translatable("screen.masbw.workshop.crew", r.getInt("seats")));
        for (Component c : lines) y = wrap(g, c, x, y, room, 0xFFCCCCCC);
        y += 2;
        Component state;
        if ("OUT".equals(have(r))) state = Component.translatable("screen.masbw.workshop.have_out").withStyle(ChatFormatting.YELLOW);
        else if ("STORED".equals(have(r))) state = Component.translatable("screen.masbw.workshop.have_stored").withStyle(ChatFormatting.YELLOW);
        else if (r.getBoolean("crate")) state = Component.translatable(r.getBoolean("fits") ? "screen.masbw.workshop.crated"
                : "screen.masbw.workshop.crated_big").withStyle(ChatFormatting.GOLD);
        else if (data.getInt("level") < r.getInt("need")) state = Component.translatable("screen.masbw.workshop.needs_level").withStyle(ChatFormatting.RED);
        else state = Component.translatable("screen.masbw.workshop.fits").withStyle(ChatFormatting.GREEN);
        g.drawWordWrap(font, state, x, y, W - (x - left()) - 4, 0xFFFFFFFF);
        y += font.split(state, W - (x - left()) - 4).size() * 9;      // die Stückliste erst unter dem umbrochenen Hinweis
        // die Stückliste unter dem Bild, über die ganze rechte Seite
        int cx = left() + 166, cy = Math.max(rightTop() + 102, y + 4);
        g.drawString(font, Component.translatable("screen.masbw.workshop.parts"), cx, cy, 0xFFE8C547);
        cy += 12;
        int col = 0;
        for (Tag t : r.getList("cost", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            List<Item> items = items(c);
            if (items.isEmpty()) continue;
            Item shown = items.get((int) (System.currentTimeMillis() / 1000 % items.size()));
            int n = c.getInt("n"), have = have(items);
            int ix = cx + col * 62, iy = cy;
            g.renderItem(new ItemStack(shown), ix, iy);
            g.drawString(font, (have >= n || creative() ? "§a" : "§c") + Math.min(have, 999) + "/" + n, ix + 18, iy + 4, 0xFFFFFFFF);
            col++;
            if (col == 4) {
                col = 0;
                cy += 18;
            }
        }
    }

    /** Ein eingelagertes Fahrzeug: Zustand, Strom, eingebaute Bausätze, wie lange es schon steht. */
    private void renderStored(GuiGraphics g, CompoundTag r, int x, int y) {
        int room = left() + w() - x - 4;
        List<Component> lines = new ArrayList<>();
        float max = Math.max(1, r.getFloat("max"));
        int pct = Math.round(100 * r.getFloat("health") / max);
        lines.add(Component.translatable("screen.masbw.workshop.hull_now", Math.round(r.getFloat("health")), Math.round(max))
                .withStyle(pct >= 75 ? ChatFormatting.GREEN : pct >= 35 ? ChatFormatting.YELLOW : ChatFormatting.RED));
        if (r.getInt("maxEnergy") > 0)
            lines.add(Component.translatable("screen.masbw.workshop.energy_now", mfe(r.getInt("energy")), mfe(r.getInt("maxEnergy"))));
        var lv = Minecraft.getInstance().level;
        if (lv != null) {
            long days = Math.max(0, (lv.getGameTime() - r.getLong("when")) / 24000);
            lines.add(Component.translatable("screen.masbw.workshop.stored_since", days));
        }
        for (Component c : lines) y = wrap(g, c, x, y, room, 0xFFCCCCCC);
        int cx = left() + 166, cy = Math.max(rightTop() + 102, y + 4);
        g.drawString(font, Component.translatable("screen.masbw.workshop.kits_fitted"), cx, cy, 0xFFE8C547);
        cy += 12;
        ListTag kits = r.getList("kits", Tag.TAG_STRING);
        if (kits.isEmpty()) g.drawString(font, Component.translatable("screen.masbw.workshop.kits_none"), cx, cy, 0xFF999999);
        for (Tag t : kits) {
            g.drawString(font, Component.literal("• ").append(Component.translatable("kit.masbw." + t.getAsString())), cx, cy, 0xFF7FDF7F);
            cy += 10;
        }
    }

    /** Ein eigenes Fahrzeug außerhalb der Basis: wie weit weg, Zustand, ob das Gebiet geladen ist. */
    private void renderAway(GuiGraphics g, CompoundTag r, int x, int y) {
        int room = left() + w() - x - 4;
        int d = r.getInt("dist");
        y = wrap(g, d >= 0 ? Component.translatable("screen.masbw.workshop.away_dist", d)
                : Component.translatable("screen.masbw.workshop.away_dim"), x, y, room, 0xFFCCCCCC);
        if (r.contains("health"))
            y = wrap(g, Component.translatable("screen.masbw.workshop.hull_now", Math.round(r.getFloat("health")), Math.round(r.getFloat("max"))),
                    x, y, room, 0xFFCCCCCC);
        else y = wrap(g, Component.translatable("screen.masbw.workshop.away_unloaded"), x, y, room, 0xFF999999);
        int cx = left() + 166, cy = Math.max(rightTop() + 102, y + 4);
        g.drawWordWrap(font, Component.translatable("screen.masbw.workshop.recall.info"), cx, cy, left() + w() - cx - 4, 0xFFAAAAAA);
    }

    private void renderKits(GuiGraphics g, CompoundTag r, int px, int py) {
        int W = w();
        CompoundTag st = r.getCompound("stats");
        int x = px + 156, y = py + 12, room = left() + W - x - 4;
        y = wrap(g, Component.translatable("screen.masbw.workshop.hull_now", Math.round(r.getFloat("health")), Math.round(st.getFloat("hull"))), x, y, room, 0xFFCCCCCC);
        y = wrap(g, Component.translatable("screen.masbw.workshop.armor_now", Math.round((1 - st.getFloat("armor")) * 100)), x, y, room, 0xFFCCCCCC);
        if (st.getInt("energy") > 0)
            y = wrap(g, Component.translatable("screen.masbw.workshop.energy", mfe(st.getInt("energy"))), x, y, room, 0xFFCCCCCC);
        wrap(g, Component.translatable(st.getBoolean("decoy") ? "screen.masbw.workshop.decoy_yes" : "screen.masbw.workshop.decoy_no"), x, y, room, 0xFFCCCCCC);
        if ("base".equals(r.getString("where"))) {
            g.drawWordWrap(font, Component.translatable("screen.masbw.workshop.base_hint"), px, top() + KITS_TOP, W - (px - left()) - 4, 0xFFAAAAAA);
            return;
        }
        ListTag kits = r.getList("kits", Tag.TAG_COMPOUND);
        int ky = top() + KITS_TOP, button = left() + W - 64;
        for (int i = 0; i < kits.size(); i++) {
            CompoundTag k = kits.getCompound(i);
            int yy = ky + i * KIT_ROW;
            String id = k.getString("id");
            // Kosten rechtsbündig vor dem Knopf, der Name links davor (gekürzt, wenn es eng wird)
            int end = button - 4;
            List<Object[]> costs = new ArrayList<>();
            if (!k.getBoolean("has"))
                for (Tag t : k.getList("cost", Tag.TAG_COMPOUND)) {
                    CompoundTag c = (CompoundTag) t;
                    List<Item> items = items(c);
                    if (items.isEmpty()) continue;
                    String n = String.valueOf(c.getInt("n"));
                    costs.add(new Object[]{items, c.getInt("n"), 18 + font.width(n) + 4});
                }
            int cw = 0;
            for (Object[] c : costs) cw += (int) c[2];
            int cx = end - cw;
            for (Object[] c : costs) {
                @SuppressWarnings("unchecked") List<Item> items = (List<Item>) c[0];
                int n = (int) c[1];
                g.renderItem(new ItemStack(items.get(0)), cx, yy + 2);
                g.drawString(font, (have(items) >= n || creative() ? "§a" : "§c") + n, cx + 17, yy + 7, 0xFFFFFFFF);
                cx += (int) c[2];
            }
            Component name = Component.translatable("kit.masbw." + id);
            int nameRoom = (k.getBoolean("has") ? button : end - cw) - px - 4;
            String shown = name.getString();
            if (font.width(shown) > nameRoom) shown = font.plainSubstrByWidth(shown, Math.max(10, nameRoom - 6)) + "…";
            g.drawString(font, Component.literal(shown).withStyle(k.getBoolean("has") ? ChatFormatting.GREEN : ChatFormatting.WHITE), px, yy + 6, 0xFFFFFFFF);
            if (k.getBoolean("has"))
                g.drawString(font, Component.translatable("screen.masbw.workshop.fitted"), button, yy + 6, 0xFF7FDF7F);
        }
    }

    /** Die Beschreibung eines Nachrüstsatzes, wenn die Maus über seiner Zeile steht. */
    private void kitTooltip(GuiGraphics g, CompoundTag r, int mx, int my) {
        if (tab != 1 || "base".equals(r.getString("where")) || "away".equals(r.getString("where"))) return;
        ListTag kits = r.getList("kits", Tag.TAG_COMPOUND);
        int px = left() + 166, ky = top() + KITS_TOP, button = left() + w() - 64;
        for (int i = 0; i < kits.size(); i++) {
            int yy = ky + i * KIT_ROW;
            if (mx >= px && mx < button - 4 && my >= yy && my < yy + KIT_ROW - 2) {
                String id = kits.getCompound(i).getString("id");
                g.renderComponentTooltip(font, List.of(Component.translatable("kit.masbw." + id),
                        Component.translatable("kit.masbw." + id + ".desc").withStyle(ChatFormatting.GRAY)), mx, my);
            }
        }
    }

    /** Energie in MFE (Millionen FE, wie der Strom der Basis): kurz, damit die Werte in die schmale Spalte passen. */
    private static String mfe(int fe) {
        double m = fe / 1e6;
        return m >= 10 ? String.valueOf(Math.round(m)) : String.format(Locale.ROOT, "%.1f", m);
    }

    private static String fmt(float f) {
        return String.format(Locale.ROOT, "%.1f", f);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int px = left() + 166, py = rightTop();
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
    public void renderBackground(GuiGraphics g) {
        super.renderBackground(g);
    }
}
