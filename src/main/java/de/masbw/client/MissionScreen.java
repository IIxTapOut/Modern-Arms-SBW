package de.masbw.client;

import de.masbw.fob.FobPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

/**
 * The mission page of the situation table: the offers of the day (what, where from the base, how many, the pay) and
 * the mission under way with how it stands.
 */
public class MissionScreen extends Screen {
    private static final int ROW = 46, ACTIVE = 62, BUTTON = 84;
    /** Erste sichtbare Zeile der Angebote (Mausrad blättert); bleibt beim Neuaufbau erhalten. */
    private static int first;
    private static final String[] DIRS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
    private final BlockPos table;
    private final CompoundTag data, missions;

    public MissionScreen(BlockPos table, CompoundTag data) {
        super(Component.translatable("screen.masbw.missions"));
        this.table = table;
        this.data = data;
        this.missions = data.getCompound("missions");
    }

    /** The offers (none shown while a mission is under way: they cannot be taken on then). */
    private ListTag offers() {
        return busy() ? new ListTag() : missions.getList("offers", Tag.TAG_COMPOUND);
    }

    private boolean busy() {
        return missions.contains("active");
    }

    /** Breite der Liste: höchstens 380, auf kleinen Bildschirmen (große GUI-Skalierung) schmaler. */
    private int w() {
        return Math.min(380, width - 24);
    }

    private int left() {
        return width / 2 - w() / 2;
    }

    /** Wie viele Angebote untereinander passen (der Rest per Mausrad). */
    private int visible() {
        return Math.max(1, (height - 8 - offersTopFor(top())) / ROW);
    }

    private int top() {
        int h = 20 + (busy() ? ACTIVE + 16 : 0) + offers().size() * ROW + 30;
        return Math.max(50, Math.min((height - h) / 2 + 12, height));
    }

    private int offersTopFor(int top) {
        return top + 20 + (busy() ? ACTIVE + 16 : 0);
    }

    /** Text auf eine Breite kürzen (mit …), damit nichts in die Knöpfe läuft. */
    private Component fit(Component c, int w) {
        if (font.width(c) <= w) return c;
        return Component.literal(font.plainSubstrByWidth(c.getString(), w - font.width("…")) + "…").withStyle(c.getStyle());
    }

    private int offersTop() {
        return offersTopFor(top());
    }

    @Override
    public void init() {
        int left = left(), W = w();
        first = Math.max(0, Math.min(first, offers().size() - visible()));
        FobScreen.tabs(this, this::addRenderableWidget, table, data, 3, top() - 26);
        if (busy()) {
            addRenderableWidget(Button.builder(Component.translatable("screen.masbw.missions.abandon"),
                    b -> de.masbw.net.Net.sendToServer(new FobPayloads.Build(table, "#mission:abandon")))
                    .bounds(left + W - 84, top() + 20 + ACTIVE - 24, 80, 20).build());
        }
        ListTag l = offers();
        for (int i = first; i < Math.min(l.size(), first + visible()); i++) {
            int idx = i;
            Button b = Button.builder(Component.translatable("screen.masbw.missions.accept"),
                    x -> de.masbw.net.Net.sendToServer(new FobPayloads.Build(table, "#mission:accept:" + idx)))
                    .bounds(left + W - BUTTON, offersTop() + (i - first) * ROW + 12, 80, 20).build();
            b.active = !busy();
            addRenderableWidget(b);
        }
    }

    private Component where(CompoundTag m) {
        Component w = Component.translatable("screen.masbw.missions.where", m.getInt("dist"),
                Component.translatable("screen.masbw.dir." + DIRS[Math.floorMod(m.getInt("dir"), 8)]), m.getInt("x"), m.getInt("z"));
        String place = m.getString("place");
        if (place.isEmpty()) return w;
        return w.copy().append(" · ").append(placeName(place));
    }

    /** The place of a mission: a village, or an outpost ("key|suffix"). */
    static Component placeName(String place) {
        if ("village".equals(place)) return Component.translatable("mission.masbw.place.village");
        String[] p = place.split("\\|", -1);
        return Component.translatable(p[0], p.length > 1 ? p[1] : "");
    }

    private Component pay(CompoundTag m) {
        Component pay = Component.translatable(m.getBoolean("blueprint") ? "screen.masbw.missions.pay_bp" : "screen.masbw.missions.pay",
                m.getInt("emeralds"));
        // Auftrag einer Großmacht: bringt dazu Ruf bei ihr
        if (!m.getString("patron").isEmpty())
            return pay.copy().append(Component.translatable("screen.masbw.missions.pay_rep", de.masbw.fob.Missions.PATRON_REP));
        return pay;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        int left = left(), top = top(), W = w(), text = W - BUTTON - 6;
        g.drawCenteredString(font, Component.translatable("screen.masbw.missions.title", missions.getInt("done")), width / 2, top - 40, 0xFFE8C547);
        if (busy()) {
            CompoundTag a = missions.getCompound("active");
            int y = top + 20;
            g.fill(left - 4, y - 2, left + W, y + ACTIVE, 0x90302810);
            String type = a.getString("type");
            g.drawString(font, fit(Component.translatable("screen.masbw.missions.active", title(a)), text), left, y + 1, 0xFFE8B030);
            g.drawString(font, fit(where(a), text), left, y + 13, 0xFFCCCCCC);
            String phase = a.getString("phase");
            Object a2 = phase.startsWith("village") ? String.format(java.util.Locale.ROOT, "%d:%02d", a.getInt("a1") / 60, a.getInt("a1") % 60) : a.getInt("a1");
            g.drawString(font, Component.translatable("screen.masbw.missions.phase." + phase, a.getInt("left"), a2, a.getInt("a2")), left, y + 25, 0xFFFFD27F);
            g.drawString(font, Component.translatable("screen.masbw.missions.days",
                    String.format(java.util.Locale.ROOT, "%.1f", a.getFloat("days"))), left, y + 37, 0xFFE07B5F);
            g.drawString(font, pay(a), left, y + 49, 0xFF7FD27F);
        }
        ListTag l = offers();
        int oy = offersTop();
        if (l.isEmpty())
            g.drawCenteredString(font, Component.translatable(busy() ? "screen.masbw.missions.after" : "screen.masbw.missions.none"),
                    width / 2, oy + 6, 0xFF999999);
        for (int i = first; i < Math.min(l.size(), first + visible()); i++) {
            CompoundTag m = l.getCompound(i);
            int y = oy + (i - first) * ROW;
            g.fill(left - 4, y - 2, left + W, y + ROW - 4, 0x80000000);
            String type = m.getString("type");
            g.drawString(font, fit(title(m), text), left, y + 1, busy() ? 0xFF999999 : 0xFFFFFFFF);
            g.drawString(font, fit(Component.translatable("mission.masbw." + type + ".desc"), text), left, y + 11, 0xFFAAAAAA);
            g.drawString(font, fit(where(m), text), left, y + 21, 0xFFCCCCCC);
            g.drawString(font, fit(pay(m).copy().append("  ·  ").append(Component.translatable("screen.masbw.missions.enemy", m.getInt("squad"))
                    .withStyle(net.minecraft.ChatFormatting.GRAY)), text), left, y + 31, 0xFF7FD27F);
        }
        if (l.size() > visible())
            g.drawCenteredString(font, Component.translatable("screen.masbw.scroll", first + 1, Math.min(l.size(), first + visible()), l.size()),
                    width / 2, Math.min(height - 10, oy + visible() * ROW), 0xFF999999);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        int max = Math.max(0, offers().size() - visible());
        int n = Math.max(0, Math.min(max, first - (int) Math.signum(delta)));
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

    /** Name des Auftrags, bei einer Großmacht mit ihrem Namen davor („Ostblock: Banditentrupp ausheben“). */
    private static Component title(CompoundTag m) {
        Component t = Component.translatable("mission.masbw." + m.getString("type"));
        String p = m.getString("patron");
        if (p.isEmpty()) return t;
        var n = de.masbw.nation.Nation.byId(p);
        return Component.translatable("mission.masbw.for", Component.translatable("nation.masbw." + p)
                .withStyle(st -> st.withColor(n == null ? 0xFFFFFF : n.color)), t);
    }
}
