package de.masbw.client;

import de.masbw.fob.FobPayloads;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The situation table, in tabs:
 * <ul>
 *     <li>Build: every building of the master plan with what it does, what it costs (what you carry or the depot
 *     holds in green, what is missing in red) and a button to build it - up at once.</li>
 *     <li>Situation: the plan of the base (built, buildable, planned; guards, defence posts, you) and how the base
 *     stands (diesel, ammunition, defences, outposts, damage).</li>
 *     <li>Guard: posting guards, attacks on and off and how strong, the alarm.</li>
 *     <li>Missions (its own screen, with the same tabs).</li>
 *     <li>Depot: what the depot's chests and barrels hold - building takes from there what you do not carry.</li>
 * </ul>
 */
public class FobScreen extends Screen {
    private static final int W = 380;
    /** Below the list: the page line and the help line. */
    /**
     * Kleiner Bildschirm (große GUI-Skalierung, etwa 426 × 240): Zeilen des Baumenüs kompakt (Name und Kosten, die
     * Beschreibung als Tooltip am Namen), ohne Hinweiszeile darunter. So passen vier Gebäude statt zwei.
     */
    private boolean compact() {
        return height < 300;
    }

    private int row() {
        return compact() ? 30 : 40;
    }

    /** Platz unter der Liste: Blättern und (nicht kompakt) die Hinweiszeile. */
    private int below() {
        return compact() ? 24 : 30 + 14;
    }
    private static final String[] INTENSITY = {"light", "normal", "heavy", "extreme"};
    public static final String[] TABS = {"build", "situation", "guard", "missions", "depot", "personal", "travel"};
    /** The tab last open (kept while the game runs). */
    public static int lastTab;
    /** Kategorien des Baumenüs; gewählte bleibt beim Neuaufbau und beim nächsten Öffnen. */
    public static final String[] CATS = {"living", "vehicles", "supply", "defense"};
    public static int lastCat;
    /** Die Zeilen der gewählten Kategorie: je Gebäudefamilie eine (Stufe 2 erst, wenn Stufe 1 steht). */
    private final List<CompoundTag> shown = new ArrayList<>();
    private final BlockPos table;
    private final CompoundTag data;
    private final List<CompoundTag> rows = new ArrayList<>();
    private final java.util.Map<Item, Integer> store = new java.util.HashMap<>();
    private int page;
    private int tab;

    public FobScreen(BlockPos table, CompoundTag data, int page) {
        super(Component.translatable("screen.masbw.fob"));
        this.table = table;
        this.data = data;
        ListTag l = data.getList("b", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) rows.add(l.getCompound(i));
        ListTag st = data.getList("store", Tag.TAG_COMPOUND);
        for (int i = 0; i < st.size(); i++) store.merge(item(st.getCompound(i).getString("item")), st.getCompound(i).getInt("n"), Integer::sum);
        this.page = Math.max(0, page);
        fill();
        this.tab = data.getBoolean("founded") ? Math.max(0, Math.min(TABS.length - 1, lastTab)) : 0;
        if (this.tab == 3 || this.tab == 5) this.tab = 0;
    }

    /** Kategorie eines Gebäudes nach dem Anfang seiner id. */
    static int category(String id) {
        if (id.startsWith("defense") || id.startsWith("silo")) return 3;
        if (id.startsWith("motor_pool") || id.startsWith("vehicle_park") || id.startsWith("helipads") || id.startsWith("airfield")) return 1;
        if (id.startsWith("depot") || id.startsWith("ammo") || id.startsWith("factory") || id.startsWith("refinery")) return 2;
        return 0;
    }

    /** Familie: die id ohne die Stufe am Ende (motor_pool_2 → motor_pool). */
    static String family(String id) {
        return id.replaceFirst("_\\d+$", "");
    }

    /**
     * Welche Zeilen das Baumenü in der gewählten Kategorie zeigt. Je Familie nur eine: die niedrigste Stufe, die noch
     * nicht steht; stehen alle, die höchste (als gebaut). Oben, was sich bauen lässt, dann Gesperrtes, dann Gebautes.
     */
    private void fill() {
        shown.clear();
        java.util.Map<String, CompoundTag> pick = new java.util.LinkedHashMap<>();
        for (CompoundTag r : rows) {
            String id = r.getString("id");
            if (category(id) != lastCat) continue;
            String fam = family(id);
            CompoundTag cur = pick.get(fam);
            if (cur == null) pick.put(fam, r);
            else if (cur.getInt("state") == 0) pick.put(fam, r); // die vorige Stufe steht: die nächste zeigen
        }
        shown.addAll(pick.values());
        shown.sort(java.util.Comparator.comparingInt(r -> switch (r.getInt("state")) {
            case 1 -> 0;
            case 2 -> 1;
            case 0 -> 2;
            default -> 3;
        }));
    }

    /** The tab bar along the top of the table's screens; the missions tab opens the missions screen. */
    static void tabs(Screen s, java.util.function.Consumer<Button> add, BlockPos table, CompoundTag data, int current, int top) {
        if (!data.getBoolean("founded")) return;
        int w = Math.min(74, (s.width - 12) / TABS.length - 2), x0 = s.width / 2 - (TABS.length * (w + 2)) / 2;
        for (int i = 0; i < TABS.length; i++) {
            int idx = i;
            String key = "screen.masbw.fob.tab." + TABS[i];
            Component label = idx == 3 && data.getCompound("missions").contains("active")
                    ? Component.translatable(key).append(" ▶") : Component.translatable(key);
            Button b = Button.builder(label, btn -> {
                if (idx == 3) Minecraft.getInstance().setScreen(new MissionScreen(table, data));
                else if (idx == 5) Minecraft.getInstance().setScreen(new PersonnelScreen(table, data));
                else if (idx == 6) TravelScreen.request();
                else {
                    lastTab = idx;
                    Minecraft.getInstance().setScreen(new FobScreen(table, data, 0));
                }
            }).bounds(x0 + i * (w + 2), top, w, 18).build();
            b.active = idx != current;
            add.accept(b);
        }
    }

    /** Opens the menu, or refreshes it in place (same page) if it is already open. */
    public static void open(BlockPos table, CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof MissionScreen) {
            mc.setScreen(new MissionScreen(table, data));
            return;
        }
        if (mc.screen instanceof PersonnelScreen) {
            mc.setScreen(new PersonnelScreen(table, data));
            return;
        }
        int page = mc.screen instanceof FobScreen s ? s.page : 0;
        mc.setScreen(new FobScreen(table, data, page));
    }

    private int pages() {
        return Math.max(1, (shown.size() + perPage() - 1) / perPage());
    }

    /** Buildings on a page: up to seven, fewer in a small window so the lines below stay on the screen. */
    private int perPage() {
        return Math.max(2, Math.min(7, (height - 70 - below() - CAT_H) / row()));
    }

    /** Höhe der Kategorie-Reihe über der Liste des Baumenüs. */
    private static final int CAT_H = 22;

    /** Wo die Liste des Baumenüs beginnt (unter der Kategorie-Reihe). */
    private int listTop() {
        return top() + (tab == 0 && data.getBoolean("founded") ? CAT_H : 0);
    }

    /** Where the tab's content starts (under the title, the subtitle and the tab bar). */
    private int top() {
        return Math.max(62, (height - (perPage() * row() + below() + (tab == 0 ? CAT_H : 0))) / 2 + 24);
    }

    private int left() {
        return width / 2 - W / 2;
    }

    @Override
    public void init() {
        page = Math.min(page, pages() - 1);
        tabs(this, this::addRenderableWidget, table, data, tab, top() - 24);
        if (tab == 0) initBuild();
        else if (tab == 2) initGuard();
    }

    private void initBuild() {
        int left = left(), top = listTop();
        if (data.getBoolean("founded")) {
            int bw = (W + 4) / CATS.length - 4;
            for (int c = 0; c < CATS.length; c++) {
                int cat = c;
                boolean ready = false;
                for (CompoundTag r : rows)
                    if (category(r.getString("id")) == c && r.getInt("state") == 1 && affordable(r, store)) ready = true;
                Component label = Component.translatable("screen.masbw.fob.cat." + CATS[c]);
                if (ready) label = label.copy().append(Component.literal(" ●").withStyle(net.minecraft.ChatFormatting.GOLD));
                Button b = Button.builder(label, btn -> {
                    lastCat = cat;
                    page = 0;
                    fill();
                    rebuildWidgets();
                }).bounds(left - 4 + c * (bw + 4), top() , bw, 18)
                        .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.masbw.fob.cat." + CATS[c] + ".tip")))
                        .build();
                b.active = c != lastCat;
                addRenderableWidget(b);
            }
        }
        for (int k = 0; k < perPage(); k++) {
            int i = page * perPage() + k;
            if (i >= shown.size()) break;
            CompoundTag r = shown.get(i);
            int state = r.getInt("state");
            boolean renew = state == 0 && r.getBoolean("renew");
            Component label = switch (state) {
                case 0 -> Component.translatable(renew ? "screen.masbw.fob.renew" : "screen.masbw.fob.built");
                case 1 -> Component.translatable("screen.masbw.fob.build");
                case 2 -> Component.translatable("screen.masbw.fob.locked");
                default -> Component.translatable("screen.masbw.fob.planned");
            };
            String id = (renew ? "#renew:" : "") + r.getString("id");
            Button b = Button.builder(label, btn -> de.masbw.net.Net.sendToServer(new FobPayloads.Build(table, id)))
                    .bounds(left + W - 84, top + k * row() + (compact() ? 4 : 9), 80, 20)
                    .tooltip(renew ? net.minecraft.client.gui.components.Tooltip.create(
                            Component.translatable("screen.masbw.fob.renew.tip")) : null).build();
            b.active = (state == 1 || renew) && affordable(r, store) && !data.getBoolean("busy");
            addRenderableWidget(b);
            if (data.getBoolean("founded")) {
                // see it first: the building as a hologram where it will stand
                Button look = Button.builder(Component.translatable("screen.masbw.fob.preview"),
                                btn -> de.masbw.client.ui.BuildPreviewScreen.request(table, r, this))
                        .bounds(left + W - 84 - 62, top + k * row() + (compact() ? 4 : 9), 58, 20)
                        .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.masbw.fob.preview.tip")))
                        .build();
                addRenderableWidget(look);
            }
        }
        if (pages() > 1) {
            int y = top + perPage() * row() + 2;
            Button prev = Button.builder(Component.literal("<"), b -> {
                page--;
                rebuildWidgets();
            }).bounds(width / 2 - 50, y, 20, 20).build();
            Button next = Button.builder(Component.literal(">"), b -> {
                page++;
                rebuildWidgets();
            }).bounds(width / 2 + 30, y, 20, 20).build();
            prev.active = page > 0;
            next.active = page < pages() - 1;
            addRenderableWidget(prev);
            addRenderableWidget(next);
        }
    }

    private void initGuard() {
        int left = left();
        if (data.getBoolean("founded")) {
            int y = guardsY();
            Button send = Button.builder(Component.translatable("screen.masbw.fob.guards.send"),
                    b -> de.masbw.net.Net.sendToServer(new FobPayloads.Build(table, "#guards")))
                    .bounds(left + W - 84 - 124, y, 120, 20).build();
            send.active = data.getInt("guards") < data.getInt("posts");
            Button off = Button.builder(Component.translatable("screen.masbw.fob.guards.recall"),
                    b -> de.masbw.net.Net.sendToServer(new FobPayloads.Build(table, "#recall")))
                    .bounds(left + W - 84, y, 80, 20).build();
            off.active = data.getInt("guards") > 0;
            addRenderableWidget(send);
            addRenderableWidget(off);
            // attacks on the base: on / off and how strong
            int ay = y + 24;
            boolean on = data.getBoolean("attacks");
            Button att = Button.builder(Component.translatable(on ? "screen.masbw.fob.attacks.on" : "screen.masbw.fob.attacks.off"),
                    b -> de.masbw.net.Net.sendToServer(new FobPayloads.Build(table, "#attacks")))
                    .bounds(left + W - 84 - 124, ay, 120, 20)
                    .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.masbw.fob.attacks.tip"))).build();
            String in = INTENSITY[Math.max(0, Math.min(INTENSITY.length - 1, data.getInt("intensity")))];
            Button str = Button.builder(Component.translatable("screen.masbw.fob.intensity",
                            Component.translatable("fob.masbw.intensity." + in)),
                    b -> de.masbw.net.Net.sendToServer(new FobPayloads.Build(table, "#intensity")))
                    .bounds(left + W - 84, ay, 80, 20)
                    .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.masbw.fob.intensity.tip"))).build();
            att.active = str.active = data.getBoolean("mayset");
            addRenderableWidget(att);
            addRenderableWidget(str);
            // alarm: everyone to their battle stations, the siren; again: all clear
            boolean alarm = data.getBoolean("alarm");
            Button al = Button.builder(Component.translatable(alarm ? "screen.masbw.fob.alarm.off" : "screen.masbw.fob.alarm.on"),
                    b -> de.masbw.net.Net.sendToServer(new FobPayloads.Build(table, "#alarm")))
                    .bounds(left + W - 84 - 124, ay + 24, 120, 20)
                    .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.masbw.fob.alarm.tip"))).build();
            addRenderableWidget(al);
        }
    }

    /** The row of the guard buttons, under the help line. */
    private static final String[] FACTORY_STATES = {"none", "running", "no_powder", "no_metal", "no_diesel", "full"};

    private int guardsY() {
        return top() + 6;
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(new ResourceLocation(id));
    }

    public static int have(Item item) {
        var p = Minecraft.getInstance().player;
        int n = 0;
        if (p != null) for (ItemStack st : p.getInventory().items) if (st.is(item)) n += st.getCount();
        return n;
    }

    /** What you carry and the depot holds of an item. */
    private int haveWithStore(Item item) {
        return have(item) + store.getOrDefault(item, 0);
    }

    public static boolean creative() {
        var p = Minecraft.getInstance().player;
        return p != null && p.getAbilities().instabuild;
    }

    public static boolean affordable(CompoundTag r) {
        return affordable(r, java.util.Map.of());
    }

    public static boolean affordable(CompoundTag r, java.util.Map<Item, Integer> store) {
        if (creative()) return true;
        ListTag cost = r.getList("cost", Tag.TAG_COMPOUND);
        for (int i = 0; i < cost.size(); i++) {
            CompoundTag c = cost.getCompound(i);
            Item it = item(c.getString("item"));
            if (have(it) + store.getOrDefault(it, 0) < c.getInt("n")) return false;
        }
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        int top = top();
        g.drawCenteredString(font, Component.translatable("screen.masbw.fob.title." + TABS[tab]), width / 2, top - 52, 0xFFE8C547);
        Component sub = !data.getBoolean("founded") ? Component.translatable("screen.masbw.fob.none")
                : data.getBoolean("busy") ? Component.translatable("screen.masbw.fob.busy")
                : Component.translatable("screen.masbw.fob.state", data.getInt("baseY"));
        g.drawCenteredString(font, sub, width / 2, top - 39, 0xFF9FCF9F);
        switch (tab) {
            case 1 -> renderSituation(g, mx, my);
            case 2 -> renderGuard(g);
            case 4 -> renderDepot(g, mx, my);
            default -> renderBuild(g, mx, my);
        }
    }

    private void renderBuild(GuiGraphics g, int mx, int my) {
        int left = left(), top = listTop();
        Component hoverDesc = null;
        for (int k = 0; k < perPage(); k++) {
            int i = page * perPage() + k;
            if (i >= shown.size()) break;
            CompoundTag r = shown.get(i);
            int y = top + k * row(), state = r.getInt("state");
            g.fill(left - 4, y - 2, left + W, y + row() - 4, state == 0 ? 0x80203820 : 0x80000000);
            String name = r.getString("name");
            g.drawString(font, Component.translatable("fob.masbw.building." + name), left, y + 1,
                    state == 3 ? 0xFF888888 : 0xFFFFFFFF);
            Component descC = Component.translatable("fob.masbw.building." + name + ".desc");
            int room = W - (data.getBoolean("founded") ? 158 : 96);
            int cy = compact() ? y + 9 : y + 20;
            if (compact()) {
                // Beschreibung als Tooltip am Namen
                int nw = font.width(Component.translatable("fob.masbw.building." + name));
                if (mx >= left && mx < left + nw && my >= y && my < y + 9) hoverDesc = descC;
            } else {
                String desc = descC.getString();
                if (font.width(desc) > room) desc = font.plainSubstrByWidth(desc, room - font.width("…")) + "…";
                g.drawString(font, desc, left, y + 11, 0xFFAAAAAA);
            }
            ListTag cost = r.getList("cost", Tag.TAG_COMPOUND);
            int x = left;
            for (int c = 0; c < cost.size() && (state != 0 || r.getBoolean("renew")); c++) {
                CompoundTag ct = cost.getCompound(c);
                Item it = item(ct.getString("item"));
                int need = ct.getInt("n"), got = haveWithStore(it);
                String txt = need + "";
                if (x + 18 + font.width(txt) > left + W - (data.getBoolean("founded") ? 150 : 88)) {
                    g.drawString(font, "…", x, cy + 5, 0xFFAAAAAA);
                    break;
                }
                g.renderItem(new ItemStack(it), x, cy);
                g.drawString(font, txt, x + 17, cy + 5, creative() || got >= need ? 0xFF7FDF7F : 0xFFFF6B6B);
                x += 22 + font.width(txt);
                if (mx >= x - 22 - font.width(txt) && mx < x - 4 && my >= cy && my < cy + 16)
                    g.renderTooltip(font, Component.translatable("screen.masbw.fob.cost", new ItemStack(it).getHoverName(), got, need), mx, my);
            }
        }
        if (pages() > 1)
            g.drawCenteredString(font, (page + 1) + " / " + pages(), width / 2, top + perPage() * row() + 8, 0xFFCCCCCC);
        if (!compact())
            g.drawCenteredString(font, Component.translatable("screen.masbw.fob.help"), width / 2,
                    top + perPage() * row() + (pages() > 1 ? 30 : 6), 0xFF999999);
        if (hoverDesc != null)
            g.renderTooltip(font, font.split(hoverDesc, 200), mx, my);
    }

    private void renderGuard(GuiGraphics g) {
        int left = left();
        if (!data.getBoolean("founded")) return;
        g.drawString(font, Component.translatable("screen.masbw.fob.guards", data.getInt("guards"), data.getInt("posts")),
                left, guardsY() + 6, 0xFFE8C547);
        float days = data.getFloat("nextDays");
        Component next = !data.getBoolean("attacks") ? Component.translatable("screen.masbw.fob.attacks.none")
                : days < 0 ? Component.translatable("screen.masbw.fob.attacks.soon")
                : Component.translatable("screen.masbw.fob.attacks.next", String.format(java.util.Locale.ROOT, "%.1f", days));
        g.drawString(font, next, left, guardsY() + 30, 0xFFE07B5F);
        g.drawString(font, Component.translatable(data.getBoolean("alarm") ? "screen.masbw.fob.alarm.state_on" : "screen.masbw.fob.alarm.state_off"),
                left, guardsY() + 54, data.getBoolean("alarm") ? 0xFFFF5555 : 0xFF8FC97A);
        int y = guardsY() + 84;
        // Erklärung umbrochen auf die Breite (bei großer GUI-Skalierung lief sie rechts hinaus)
        if (data.getInt("defAll") > 0) {
            int up = data.getInt("defUp"), all = data.getInt("defAll");
            y = wrapped(g, Component.translatable("screen.masbw.fob.defense", up, all), left, y, W - 4, up < all ? 0xFFFF6B6B : 0xFF8FC97A) + 6;
        }
        for (String line : new String[]{"guard.help1", "guard.help2", "guard.help3"})
            y = wrapped(g, Component.translatable("screen.masbw.fob." + line), left, y, W - 4, 0xFF9A9A9A) + 2;
    }

    /** The plan of the base on the left, how it stands on the right. */
    private void renderSituation(GuiGraphics g, int mx, int my) {
        int left = left(), top = top();
        if (!data.getBoolean("founded")) return;
        CompoundTag lay = data.getCompound("layout");
        int pw = 230, ph = Math.max(80, Math.min(190, height - top - 30));
        int pw2 = lay.getInt("w"), pd = lay.getInt("d");
        float sc = Math.min(pw / (float) Math.max(1, pw2), ph / (float) Math.max(1, pd));
        int ox = left, oy = top;
        int dw = Math.round(pw2 * sc), dh = Math.round(pd * sc);
        // Gelände mit feinem Raster (alle 16 Blöcke)
        g.fill(ox - 2, oy - 2, ox + dw + 2, oy + dh + 2, 0xFF1C2016);
        g.fill(ox, oy, ox + dw, oy + dh, 0xFF3D4A2C);
        for (int b = 16; b < pw2; b += 16) g.fill(ox + Math.round(b * sc), oy, ox + Math.round(b * sc) + 1, oy + dh, 0x18FFFFFF);
        for (int b = 16; b < pd; b += 16) g.fill(ox, oy + Math.round(b * sc), ox + dw, oy + Math.round(b * sc) + 1, 0x18FFFFFF);
        int cell = Math.max(1, lay.getInt("cell"));
        CompoundTag cells = lay.getCompound("cells");
        // Straßen, Zaun und Plätze des Kerns: Beton
        for (int c : cells.getIntArray("found")) {
            int[] r = cellRect(c, cell, sc, ox, oy);
            g.fill(r[0], r[1], r[2], r[3], 0xFF7A7D6E);
        }
        // Gebäude je Familie (Stufe 1 und 2 zusammen): Fläche, Zustand der höchsten gebauten oder nächsten Stufe
        java.util.Map<String, java.util.List<Integer>> fam = new java.util.LinkedHashMap<>();
        java.util.Map<String, Integer> famState = new java.util.HashMap<>();
        java.util.Map<String, String> famName = new java.util.HashMap<>();
        for (String id : cells.getAllKeys()) {
            if ("found".equals(id)) continue;
            String f = family(id);
            for (int c : cells.getIntArray(id)) fam.computeIfAbsent(f, k -> new java.util.ArrayList<>()).add(c);
            int st = stateOf(id);
            // gebaut schlägt baubar schlägt gesperrt schlägt geplant: so zeigt die Karte, was dort schon steht
            int rank = switch (st) { case 0 -> 3; case 1 -> 2; case 2 -> 1; default -> 0; };
            Integer old = famState.get(f);
            int oldRank = old == null ? -1 : switch (old) { case 0 -> 3; case 1 -> 2; case 2 -> 1; default -> 0; };
            if (rank > oldRank) {
                famState.put(f, st);
                famName.put(f, nameOf(id));
            }
        }
        String hover = null;
        int[] hoverRect = null;
        java.util.List<Object[]> labels = new java.util.ArrayList<>();
        // erst Geplantes, dann Baubares, zuletzt Gebautes obenauf
        java.util.List<String> order = new java.util.ArrayList<>(fam.keySet());
        order.sort(java.util.Comparator.comparingInt(f -> switch (famState.get(f)) { case 0 -> 3; case 1 -> 2; case 2 -> 1; default -> 0; }));
        for (String f : order) {
            java.util.List<Integer> cs = fam.get(f);
            java.util.Set<Integer> set = new java.util.HashSet<>(cs);
            int st = famState.get(f);
            int fill = switch (st) {
                case 0 -> 0xFF4F8240;
                case 1 -> 0xFF9C7F2E;
                case 2 -> 0xFF4C4C46;
                default -> 0x00000000;
            };
            int edge = switch (st) {
                case 0 -> 0xFF9BE07F;
                case 1 -> 0xFFF0D060;
                case 2 -> 0xFF8A8A80;
                default -> 0xFFA0A098;
            };
            long sx = 0, sz = 0;
            int bx0 = Integer.MAX_VALUE, bx1 = Integer.MIN_VALUE;
            for (int c : cs) {
                int[] r = cellRect(c, cell, sc, ox, oy);
                if (st == 3) {
                    // geplant: schraffiert
                    for (int x = r[0]; x < r[2]; x++)
                        for (int z = r[1]; z < r[3]; z++)
                            if (((x + z) & 3) == 0) g.fill(x, z, x + 1, z + 1, 0x70FFFFFF);
                } else g.fill(r[0], r[1], r[2], r[3], fill);
                // Rand dort, wo die Nachbarzelle nicht zum Gebäude gehört
                if (!set.contains(c - 1)) g.fill(r[0], r[1], r[2], r[1] + 1, edge);
                if (!set.contains(c + 1)) g.fill(r[0], r[3] - 1, r[2], r[3], edge);
                if (!set.contains(c - 1000)) g.fill(r[0], r[1], r[0] + 1, r[3], edge);
                if (!set.contains(c + 1000)) g.fill(r[2] - 1, r[1], r[2], r[3], edge);
                if (mx >= r[0] && mx < r[2] && my >= r[1] && my < r[3]) {
                    hover = f;
                    hoverRect = r;
                }
                sx += r[0] + r[2];
                sz += r[1] + r[3];
                bx0 = Math.min(bx0, r[0]);
                bx1 = Math.max(bx1, r[2]);
            }
            // beschriften nur, was dicht beieinander liegt (keine verstreuten Stellungen) und wo die Mitte auf dem
            // Gebäude selbst liegt
            int lcx = (int) (sx / (2L * cs.size())), lcz = (int) (sz / (2L * cs.size()));
            int cmin = Integer.MAX_VALUE, cmax = Integer.MIN_VALUE, rmin = Integer.MAX_VALUE, rmax = Integer.MIN_VALUE;
            for (int c : cs) {
                cmin = Math.min(cmin, c / 1000);
                cmax = Math.max(cmax, c / 1000);
                rmin = Math.min(rmin, c % 1000);
                rmax = Math.max(rmax, c % 1000);
            }
            boolean dense = cs.size() >= 6 && cs.size() * 10 >= 3 * (cmax - cmin + 1) * (rmax - rmin + 1);
            int under = (int) Math.floor((lcx - ox) / (cell * sc)) * 1000 + (int) Math.floor((lcz - oy) / (cell * sc));
            if (dense && set.contains(under)) labels.add(new Object[]{famName.get(f), lcx, lcz, bx1 - bx0, st});
            else if (cs.size() >= 40) {
                // große Anlagen mit Freiflächen (Flugfeld): Name in die Mitte ihrer Fläche
                int[] a0 = cellRect(cmin * 1000 + rmin, cell, sc, ox, oy), a1 = cellRect(cmax * 1000 + rmax, cell, sc, ox, oy);
                labels.add(new Object[]{famName.get(f), (a0[0] + a1[2]) / 2, (a0[1] + a1[3]) / 2, a1[2] - a0[0], st});
            }
        }
        // Beschriftung in halber Größe am Schwerpunkt, wenn sie in die Breite passt und keine andere verdeckt
        java.util.List<int[]> placed = new java.util.ArrayList<>();
        labels.sort(java.util.Comparator.comparingInt(l -> -(int) l[3]));
        for (Object[] l : labels) {
            String full = Component.translatable("fob.masbw.building." + l[0]).getString();
            int cx = (int) l[1], cz = (int) l[2], wide = (int) l[3];
            String txt = full;
            if (font.width(txt) / 2 > wide - 2) txt = full.split("[ -]")[0];
            int tw = font.width(txt) / 2;
            if (tw > wide - 2) continue;
            int[] box = {cx - tw / 2 - 1, cz - 3, cx + tw / 2 + 1, cz + 3};
            boolean clash = false;
            for (int[] o : placed) if (box[0] < o[2] && o[0] < box[2] && box[1] < o[3] && o[1] < box[3]) clash = true;
            if (clash) continue;
            placed.add(box);
            g.pose().pushPose();
            g.pose().translate(cx, cz - 2, 0);
            g.pose().scale(0.5f, 0.5f, 1f);
            g.drawString(font, txt, -font.width(txt) / 2, 0, (int) l[4] == 3 ? 0xFFBBBBBB : 0xFFFFFFFF, true);
            g.pose().popPose();
        }
        if (hover != null) {
            // das ganze Gebäude unter der Maus weiß umranden
            java.util.Set<Integer> set = new java.util.HashSet<>(fam.get(hover));
            for (int c : set) {
                int[] r = cellRect(c, cell, sc, ox, oy);
                if (!set.contains(c - 1)) g.fill(r[0], r[1], r[2], r[1] + 1, 0xFFFFFFFF);
                if (!set.contains(c + 1)) g.fill(r[0], r[3] - 1, r[2], r[3], 0xFFFFFFFF);
                if (!set.contains(c - 1000)) g.fill(r[0], r[1], r[0] + 1, r[3], 0xFFFFFFFF);
                if (!set.contains(c + 1000)) g.fill(r[2] - 1, r[1], r[2], r[3], 0xFFFFFFFF);
            }
        }
        // das Haupttor (der Server schickt seine Lage; der Plan ist um das Vorfeld verschoben)
        int gx = lay.contains("gx") ? lay.getInt("gx") : 95, gz = lay.contains("gz") ? lay.getInt("gz") : 0;
        int gx0 = ox + Math.round((gx - 2) * sc), gx1 = ox + Math.round((gx + 3) * sc), gy = oy + Math.round(gz * sc);
        g.fill(gx0, gy - 3, gx1, gy + 1, 0xFFE8C547);
        g.pose().pushPose();
        g.pose().translate((gx0 + gx1) / 2f, gy - 8, 0);
        g.pose().scale(0.5f, 0.5f, 1f);
        Component gate = Component.translatable("screen.masbw.fob.map.gate");
        g.drawString(font, gate, -font.width(gate) / 2, 0, 0xFFE8C547, true);
        g.pose().popPose();
        for (var t : lay.getList("posts", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            int x = ox + Math.round(c.getInt("x") * sc), z = oy + Math.round(c.getInt("z") * sc);
            g.fill(x - 2, z - 2, x + 3, z + 3, 0xFF101010);
            g.fill(x - 1, z - 1, x + 2, z + 2, c.getBoolean("up") ? 0xFF6FDB6F : 0xFFFF5252);
        }
        for (var t : lay.getList("guards", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            int x = ox + Math.round(c.getFloat("x") * sc), z = oy + Math.round(c.getFloat("z") * sc);
            if (x >= ox && x < ox + dw && z >= oy && z < oy + dh) {
                g.fill(x - 2, z - 2, x + 3, z + 3, 0xFF0D1B3A);
                g.fill(x - 1, z - 1, x + 2, z + 2, 0xFF5C9DFF);
            }
        }
        CompoundTag you = lay.getCompound("you");
        int yx = ox + Math.round(you.getFloat("x") * sc), yz = oy + Math.round(you.getFloat("z") * sc);
        if (yx >= ox && yx < ox + dw && yz >= oy && yz < oy + dh && (net.minecraft.Util.getMillis() / 400) % 2 == 0) {
            g.fill(yx - 3, yz - 3, yx + 4, yz + 4, 0xFF000000);
            g.fill(yx - 2, yz - 2, yx + 3, yz + 3, 0xFFFFFFFF);
        }
        // Maßstab: 50 Blöcke
        int bar = Math.round(50 * sc);
        g.fill(ox + 3, oy + dh - 5, ox + 3 + bar, oy + dh - 4, 0xFFFFFFFF);
        g.fill(ox + 3, oy + dh - 7, ox + 4, oy + dh - 3, 0xFFFFFFFF);
        g.fill(ox + 2 + bar, oy + dh - 7, ox + 3 + bar, oy + dh - 3, 0xFFFFFFFF);
        g.pose().pushPose();
        g.pose().translate(ox + 6 + bar, oy + dh - 7, 0);
        g.pose().scale(0.5f, 0.5f, 1f);
        g.drawString(font, "50 m", 0, 0, 0xFFFFFFFF, true);
        g.pose().popPose();
        // Legende
        int ly = oy + dh + 5;
        int lx = ox;
        for (Object[] e : new Object[][]{{0xFF4F8240, "legend.built"}, {0xFF9C7F2E, "legend.buildable"}, {0xFF4C4C46, "legend.locked"},
                {0x30FFFFFF, "legend.planned"}, {0xFF5C9DFF, "legend.guard"}, {0xFF6FDB6F, "legend.post"}, {0xFFFFFFFF, "legend.you"}}) {
            g.fill(lx, ly + 1, lx + 6, ly + 7, (Integer) e[0]);
            g.renderOutline(lx, ly + 1, 6, 6, 0x60FFFFFF);
            Component c = Component.translatable("screen.masbw.fob." + e[1]);
            g.drawString(font, c, lx + 9, ly, 0xFFBBBBBB, false);
            lx += 14 + font.width(c);
            if (lx > ox + dw - 40) {
                lx = ox;
                ly += 10;
            }
        }
        if (hover != null) {
            String h = hover;
            int st = famState.get(h);
            g.renderTooltip(font, java.util.List.of(
                    Component.translatable("fob.masbw.building." + famName.get(h)).getVisualOrderText(),
                    Component.translatable("screen.masbw.fob.legend." + switch (st) {
                        case 0 -> "built";
                        case 1 -> "buildable";
                        case 2 -> "locked";
                        default -> "planned";
                    }).withStyle(net.minecraft.ChatFormatting.GRAY).getVisualOrderText()), mx, my);
        }
        // how the base stands
        int sx = left + dw + 12, line = top;
        int room = left + W - sx;
        {
            Component fuel = !data.getBoolean("dieselOn") ? Component.translatable("screen.masbw.fob.diesel.off")
                    : Component.translatable(data.getBoolean("refinery") ? "screen.masbw.fob.diesel.refinery" : "screen.masbw.fob.diesel",
                    data.getInt("diesel"), data.getInt("dieselCap"));
            int lowFuel = data.getInt("diesel") < 20 && data.getBoolean("dieselOn") ? 0xFFFF6B6B : 0xFFD9B44A;
            line = wrapped(g, fuel, sx, line, room, lowFuel);
            Component ammo = !data.getBoolean("ammoOn") ? Component.translatable("screen.masbw.fob.ammo.off")
                    : Component.translatable("screen.masbw.fob.ammo", data.getInt("ammo"), data.getInt("ammoCap"), data.getInt("ammoCrates"))
                    .append(Component.translatable(data.getBoolean("factory")
                            ? "screen.masbw.fob.factory." + FACTORY_STATES[Math.min(FACTORY_STATES.length - 1, data.getInt("factoryState"))]
                            : "screen.masbw.fob.factory.none"));
            int lowAmmo = data.getInt("ammo") + data.getInt("ammoCrates") < 30 && data.getBoolean("ammoOn") ? 0xFFFF6B6B : 0xFFC9A86A;
            line = wrapped(g, ammo, sx, line + 4, room, lowAmmo);
            if (data.getInt("defAll") > 0) {
                int up = data.getInt("defUp"), all = data.getInt("defAll");
                line = wrapped(g, Component.translatable("screen.masbw.fob.defense", up, all), sx, line + 4, room, up < all ? 0xFFFF6B6B : 0xFF8FC97A);
            }
            if (data.getInt("outposts") > 0) {
                int sec = data.getInt("outpostRun");
                line = wrapped(g, Component.translatable("screen.masbw.fob.outposts", data.getInt("outpostsWorking"), data.getInt("outposts"),
                        sec / 60, String.format("%02d", sec % 60)), sx, line + 4, room, 0xFF7FC8E8);
            }
            line = wrapped(g, Component.translatable("screen.masbw.fob.guards", data.getInt("guards"), data.getInt("posts")), sx, line + 4, room, 0xFFE8C547);
            // Ruf bei den Großmächten: eine Zeile je Macht, Name in ihrer Farbe, Stufe und Wert
            if (data.contains("nations")) {
                CompoundTag nat = data.getCompound("nations");
                line += 4;
                for (de.masbw.nation.Nation n : de.masbw.nation.Nation.values()) {
                    int rep = nat.getInt(n.id());
                    var st = de.masbw.nation.NationData.standing(rep);
                    int col = switch (st) {
                        case HOSTILE -> 0xFFFF6B6B;
                        case ALLIED -> 0xFF8FC97A;
                        case RESPECTED -> 0xFF7FC8E8;
                        default -> 0xFFBBBBBB;
                    };
                    Component c = Component.translatable("screen.masbw.fob.nation", Component.translatable(n.key()).withStyle(s -> s.withColor(n.color)),
                            Component.translatable("nation.masbw.standing." + st.name().toLowerCase(java.util.Locale.ROOT)), rep);
                    line = wrapped(g, c, sx, line, room, col);
                }
            }
            if (data.getInt("damage") > 0)
                line = wrapped(g, Component.translatable("screen.masbw.fob.damage", data.getInt("damage"), data.getInt("engineers")),
                        sx, line + 4, room, 0xFFFF9F43);
            if (data.getBoolean("alarm")) wrapped(g, Component.translatable("screen.masbw.fob.alarm.state_on"), sx, line + 4, room, 0xFFFF5555);
        }
    }

    /** A line, broken to fit; returns where the next one goes. */
    private int wrapped(GuiGraphics g, Component c, int x, int y, int w, int col) {
        for (var l : font.split(c, w)) {
            g.drawString(font, l, x, y, col, false);
            y += 10;
        }
        return y;
    }

    /** Bildschirm-Rechteck einer Zelle des Lageplans (x0, z0, x1, z1), mindestens ein Pixel groß. */
    private static int[] cellRect(int c, int cell, float sc, int ox, int oy) {
        int cx = c / 1000, cz = c % 1000;
        int x0 = ox + Math.round(cx * cell * sc), z0 = oy + Math.round(cz * cell * sc);
        int x1 = ox + Math.round((cx + 1) * cell * sc), z1 = oy + Math.round((cz + 1) * cell * sc);
        return new int[]{x0, z0, Math.max(x1, x0 + 1), Math.max(z1, z0 + 1)};
    }

    private int stateOf(String id) {
        for (CompoundTag r : rows) if (r.getString("id").equals(id)) return r.getInt("state");
        return 3;
    }

    private String nameOf(String id) {
        for (CompoundTag r : rows) if (r.getString("id").equals(id)) return r.getString("name");
        return id;
    }

    /** What the depot holds, as a grid of items with counts. */
    private void renderDepot(GuiGraphics g, int mx, int my) {
        int left = left(), top = top();
        if (!data.getBoolean("depot")) {
            g.drawString(font, Component.translatable("screen.masbw.fob.depot.none"), left, top + 4, 0xFFAAAAAA);
            return;
        }
        g.drawString(font, Component.translatable("screen.masbw.fob.depot.help"), left, top, 0xFF9FCF9F);
        ListTag st = data.getList("store", Tag.TAG_COMPOUND);
        if (st.isEmpty()) g.drawString(font, Component.translatable("screen.masbw.fob.depot.empty"), left, top + 18, 0xFFAAAAAA);
        int cols = W / 46, x0 = left, y0 = top + 16;
        for (int i = 0; i < st.size(); i++) {
            CompoundTag c = st.getCompound(i);
            int x = x0 + (i % cols) * 46, y = y0 + (i / cols) * 22;
            if (y > height - 30) break;
            g.fill(x - 1, y - 1, x + 44, y + 19, 0x60000000);
            ItemStack is = new ItemStack(item(c.getString("item")));
            g.renderItem(is, x + 1, y + 1);
            g.drawString(font, compact(c.getInt("n")), x + 19, y + 6, 0xFFFFFFFF);
            if (mx >= x && mx < x + 44 && my >= y && my < y + 18)
                g.renderTooltip(font, Component.translatable("screen.masbw.fob.depot.item", is.getHoverName(), c.getInt("n")), mx, my);
        }
    }

    private static String compact(int n) {
        return n >= 10000 ? (n / 1000) + "k" : String.valueOf(n);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
