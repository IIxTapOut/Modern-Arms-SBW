package de.masbw.client;

import de.masbw.skill.SkillDefs;
import de.masbw.skill.Skills;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Fähigkeiten (Taste J): oben Stufe, Erfahrung und freie Punkte, darunter bis zu drei Äste nebeneinander. Jeder Skill ist
 * ein Feld mit Symbol und Rängen; Linien zeigen, was er voraussetzt. Klick lernt einen Rang. Gibt es mehr als drei Äste
 * (aus Datenpaketen), blättern die Pfeile unten.
 */
@Mod.EventBusSubscriber(modid = de.masbw.MaSbw.MODID, value = Dist.CLIENT)
public class SkillScreen extends Screen {
    private static final int FRAME = 0xFF3B4628, FRAME_D = 0xFF1C2214, PANEL = 0xF0161A12, GOLD = 0xFFE8B030, TEXT = 0xFFE4E2D4,
            DIM = 0xFF8C8A7C, BOX = 22, PER_PAGE = 3;

    private static SkillDefs.Book book = SkillDefs.Book.EMPTY;
    private static CompoundTag progress = new CompoundTag();

    private int page;
    private boolean confirmReset;

    public SkillScreen() {
        super(Component.translatable("screen.masbw.skills"));
    }

    /** Neuer Stand vom Server. */
    public static void sync(CompoundTag b, CompoundTag p) {
        book = SkillDefs.Book.load(b);
        progress = p;
        if (Minecraft.getInstance().screen instanceof SkillScreen s) s.rebuildWidgets();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        while (ModKeys.SKILLS.consumeClick()) if (mc.screen == null) mc.setScreen(new SkillScreen());
    }

    // ------------------------------------------------------------------ Maße

    private int w() {
        return Math.min(420, width - 8);
    }

    private int h() {
        return Math.min(236, height - 12);
    }

    private int x0() {
        return (width - w()) / 2;
    }

    private int y0() {
        return (height - h()) / 2;
    }

    private int treeTop() {
        return y0() + 48;
    }

    private int treeBottom() {
        return y0() + h() - 28;
    }

    private int colW() {
        return (w() - 16) / PER_PAGE;
    }

    private List<SkillDefs.Tree> pageTrees() {
        List<SkillDefs.Tree> all = book.trees();
        int from = Math.min(page * PER_PAGE, Math.max(0, all.size() - 1));
        return all.subList(Math.max(0, from), Math.min(all.size(), from + PER_PAGE));
    }

    private int pages() {
        return Math.max(1, (book.trees().size() + PER_PAGE - 1) / PER_PAGE);
    }

    /** Mittelpunkt eines Skills auf dem Bildschirm. */
    private int[] center(int treeIndex, SkillDefs.Skill s, int rows) {
        int cx = x0() + 8 + treeIndex * colW() + colW() * (2 * Math.max(0, Math.min(2, s.col())) + 1) / 6;
        int top = treeTop() + 16, span = treeBottom() - top;
        int step = Math.min(44, span / Math.max(1, rows));
        int cy = top + step * s.row() + step / 2 - 4;
        return new int[]{cx, cy};
    }

    private static int rows(List<SkillDefs.Skill> skills) {
        int r = 1;
        for (SkillDefs.Skill s : skills) r = Math.max(r, s.row() + 1);
        return r;
    }

    // ------------------------------------------------------------------ Zustand

    private static int rank(String id) {
        return progress.getCompound("ranks").getInt(id);
    }

    private static Map<String, Integer> ranks() {
        Map<String, Integer> m = new HashMap<>();
        CompoundTag r = progress.getCompound("ranks");
        for (String k : r.getAllKeys()) m.put(k, r.getInt(k));
        return m;
    }

    private static String blocked(SkillDefs.Skill s) {
        return Skills.blocked(book, s, ranks(), progress.getInt("level"), progress.getInt("points"));
    }

    // ------------------------------------------------------------------ Knöpfe

    @Override
    protected void init() {
        page = Math.min(page, pages() - 1);
        int x = x0(), y = y0() + h() - 24, w = w();
        if (progress.getBoolean("freeReset")) {
            Button reset = Button.builder(Component.translatable(confirmReset ? "screen.masbw.skills.reset_sure" : "screen.masbw.skills.reset")
                    .withStyle(confirmReset ? ChatFormatting.RED : ChatFormatting.RESET), b -> {
                if (confirmReset) {
                    de.masbw.net.Net.sendToServer(new Skills.Action("", true));
                    confirmReset = false;
                } else confirmReset = true;
                rebuildWidgets();
            }).bounds(x + 8, y, 120, 20).build();
            reset.active = !progress.getCompound("ranks").isEmpty();
            addRenderableWidget(reset);
        }
        if (pages() > 1) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                page = (page + pages() - 1) % pages();
                rebuildWidgets();
            }).bounds(x + w / 2 - 44, y, 20, 20).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                page = (page + 1) % pages();
                rebuildWidgets();
            }).bounds(x + w / 2 + 24, y, 20, 20).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(x + w - 88, y, 80, 20).build());
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && progress.getBoolean("on")) {
            SkillDefs.Skill s = at(mx, my);
            if (s != null) {
                if (blocked(s) == null) {
                    de.masbw.net.Net.sendToServer(new Skills.Action(s.id(), false));
                    Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                            net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.2f));
                }
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private SkillDefs.Skill at(double mx, double my) {
        List<SkillDefs.Tree> trees = pageTrees();
        for (int i = 0; i < trees.size(); i++) {
            List<SkillDefs.Skill> skills = book.of(trees.get(i).id());
            int rows = rows(skills);
            for (SkillDefs.Skill s : skills) {
                int[] c = center(i, s, rows);
                if (Math.abs(mx - c[0]) <= BOX / 2 + 1 && Math.abs(my - c[1]) <= BOX / 2 + 1) return s;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ Zeichnen

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = x0(), y = y0(), w = w(), h = h();
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, FRAME_D);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, FRAME);
        g.fill(x, y, x + w, y + h, PANEL);
        g.drawCenteredString(font, Component.translatable("screen.masbw.skills").withStyle(ChatFormatting.BOLD), x + w / 2, y + 6, GOLD);
        g.fill(x + 6, y + 17, x + w - 6, y + 18, 0x60E8B030);
        if (!progress.getBoolean("on")) {
            g.drawCenteredString(font, Component.translatable("screen.masbw.skills.off"), x + w / 2, y + h / 2 - 4, DIM);
            super.render(g, mx, my, pt);
            return;
        }
        header(g, x, y, w);
        List<SkillDefs.Tree> trees = pageTrees();
        SkillDefs.Skill hover = null;
        for (int i = 0; i < trees.size(); i++) {
            SkillDefs.Tree t = trees.get(i);
            int cx = x + 8 + i * colW();
            if (i > 0) g.fill(cx - 1, treeTop(), cx, treeBottom(), 0x30FFFFFF);
            ItemStack icon = item(t.icon());
            Component name = text(t.name());
            int nw = font.width(name) + 18;
            int nx = cx + (colW() - nw) / 2;
            g.renderItem(icon, nx, treeTop() - 4);
            g.drawString(font, name, nx + 18, treeTop(), 0xFF000000 | t.color(), true);
            List<SkillDefs.Skill> skills = book.of(t.id());
            int rows = rows(skills);
            for (SkillDefs.Skill s : skills)
                for (String r : s.requires()) {
                    SkillDefs.Skill p = book.skills().get(r);
                    if (p != null && p.tree().equals(t.id())) line(g, center(i, p, rows), center(i, s, rows), rank(r) > 0 ? 0xFF000000 | t.color() : 0xFF505048);
                }
            for (SkillDefs.Skill s : skills) {
                int[] c = center(i, s, rows);
                boolean over = Math.abs(mx - c[0]) <= BOX / 2 + 1 && Math.abs(my - c[1]) <= BOX / 2 + 1;
                node(g, s, t, c, over);
                if (over) hover = s;
            }
        }
        if (pages() > 1)
            g.drawCenteredString(font, (page + 1) + " / " + pages(), x + w / 2, y + h - 18, TEXT);
        super.render(g, mx, my, pt);
        if (hover != null) g.renderTooltip(font, tooltip(hover), mx, my);
    }

    private void header(GuiGraphics g, int x, int y, int w) {
        int level = progress.getInt("level"), max = progress.getInt("max"), xp = progress.getInt("xp"), points = progress.getInt("points");
        g.drawString(font, Component.translatable("screen.masbw.skills.level", level, max), x + 10, y + 24, TEXT, false);
        Component pts = Component.translatable("screen.masbw.skills.points", points);
        g.drawString(font, pts, x + w - 10 - font.width(pts), y + 24, points > 0 ? 0xFF7CDC5A : DIM, false);
        int bx = x + 110, bw = w - 220, by = y + 25;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 7, 0xFF000000);
        g.fill(bx, by, bx + bw, by + 6, 0xFF2A2E22);
        Component label;
        if (level >= max) {
            g.fill(bx, by, bx + bw, by + 6, GOLD);
            label = Component.translatable("screen.masbw.skills.max");
        } else {
            int from = Skills.totalFor(level), to = Skills.totalFor(level + 1);
            int fill = (int) ((long) bw * (xp - from) / Math.max(1, to - from));
            g.fill(bx, by, bx + fill, by + 6, 0xFF7CB342);
            label = Component.translatable("screen.masbw.skills.xp", xp - from, to - from);
        }
        g.drawCenteredString(font, label, bx + bw / 2, y + 33, DIM);
    }

    private void node(GuiGraphics g, SkillDefs.Skill s, SkillDefs.Tree t, int[] c, boolean over) {
        int r = rank(s.id());
        String why = blocked(s);
        int col = 0xFF000000 | t.color();
        int x = c[0] - BOX / 2, y = c[1] - BOX / 2;
        int border = r >= s.max() ? col : why == null ? 0xFF7CDC5A : r > 0 ? col : 0xFF4A4A42;
        if (over) border = 0xFFFFFFFF;
        g.fill(x - 1, y - 1, x + BOX + 1, y + BOX + 1, border);
        g.fill(x, y, x + BOX, y + BOX, r > 0 ? darker(t.color()) : 0xFF1E211A);
        ItemStack icon = item(s.icon());
        g.renderItem(icon, x + 3, y + 3);
        if (r == 0 && why != null && !"points".equals(why)) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(x, y, x + BOX, y + BOX, 0x90101010);
            g.pose().popPose();
        }
        // Ränge als Punkte unter dem Feld
        int dots = s.max(), dw = 4, gap = 1, total = dots * dw + (dots - 1) * gap;
        int dx = c[0] - total / 2, dy = y + BOX + 3;
        if (dots <= 6) {
            for (int i = 0; i < dots; i++)
                g.fill(dx + i * (dw + gap), dy, dx + i * (dw + gap) + dw, dy + 3, i < r ? col : 0xFF3C3E34);
        } else {
            g.drawCenteredString(font, r + "/" + dots, c[0], dy, i(r, col));
        }
    }

    private static int i(int r, int col) {
        return r > 0 ? col : DIM;
    }

    private static int darker(int rgb) {
        int rr = (rgb >> 16 & 255) / 4, gg = (rgb >> 8 & 255) / 4, bb = (rgb & 255) / 4;
        return 0xFF000000 | rr << 16 | gg << 8 | bb;
    }

    private static void line(GuiGraphics g, int[] a, int[] b, int color) {
        int ax = a[0], ay = a[1] + BOX / 2 + 7, bx = b[0], by = b[1] - BOX / 2 - 1;
        int mid = (ay + by) / 2;
        g.fill(ax, ay, ax + 1, mid + 1, color);
        g.fill(Math.min(ax, bx), mid, Math.max(ax, bx) + 1, mid + 1, color);
        g.fill(bx, mid, bx + 1, by, color);
    }

    private List<FormattedCharSequence> tooltip(SkillDefs.Skill s) {
        List<Component> lines = new ArrayList<>();
        int r = rank(s.id());
        SkillDefs.Tree tree = null;
        for (SkillDefs.Tree t : book.trees()) if (t.id().equals(s.tree())) tree = t;
        int col = tree == null ? 0xE8B030 : tree.color();
        lines.add(text(s.name()).copy().withStyle(Style.EMPTY.withBold(true).withColor(TextColor.fromRgb(col))));
        lines.add(Component.translatable("screen.masbw.skills.rank", r, s.max()).withStyle(ChatFormatting.GRAY));
        if (!s.description().isEmpty()) lines.add(text(s.description()).copy().withStyle(ChatFormatting.WHITE));
        for (SkillDefs.Effect e : s.effects()) {
            if (r > 0) lines.add(Component.translatable("screen.masbw.skills.now", effect(e, r)).withStyle(ChatFormatting.GREEN));
            if (r < s.max()) lines.add(Component.translatable("screen.masbw.skills.next", effect(e, r + 1)).withStyle(ChatFormatting.AQUA));
        }
        String why = blocked(s);
        if (r < s.max()) {
            if (s.level() > 0) lines.add(Component.translatable("screen.masbw.skills.needs_level", s.level())
                    .withStyle(progress.getInt("level") >= s.level() ? ChatFormatting.DARK_GRAY : ChatFormatting.RED));
            for (String req : s.requires()) {
                SkillDefs.Skill p = book.skills().get(req);
                lines.add(Component.translatable("screen.masbw.skills.needs", p == null ? Component.literal(req) : text(p.name()))
                        .withStyle(rank(req) > 0 ? ChatFormatting.DARK_GRAY : ChatFormatting.RED));
            }
            if (s.cost() > 1) lines.add(Component.translatable("screen.masbw.skills.cost", s.cost()).withStyle(ChatFormatting.GOLD));
        }
        if (why == null) lines.add(Component.translatable("screen.masbw.skills.click").withStyle(ChatFormatting.YELLOW));
        else if ("points".equals(why)) lines.add(Component.translatable("screen.masbw.skills.no_points").withStyle(ChatFormatting.GRAY));
        List<FormattedCharSequence> out = new ArrayList<>();
        for (Component c : lines) out.addAll(font.split(c, 220));
        return out;
    }

    /** Was ein Effekt bei diesem Rang bewirkt, als Text. */
    static Component effect(SkillDefs.Effect e, int rank) {
        double v = e.at(rank);
        String num = switch (e.show()) {
            case "percent", "multiplier" -> "+" + fmt(v * 100) + " %";
            case "hearts" -> "+" + fmt(v / 2) + " ♥";
            case "none" -> "";
            default -> "+" + fmt(v);
        };
        if (!e.stat().isEmpty()) {
            String key = "skill.masbw.stat." + e.stat();
            return I18n.exists(key) ? Component.translatable(key, num) : Component.literal(e.stat() + " " + num);
        }
        String key = "skill.masbw.attr." + e.attribute().replace(':', '.');
        if (I18n.exists(key)) return Component.translatable(key, num);
        Attribute a = BuiltInRegistries.ATTRIBUTE.get(ResourceLocation.tryParse(e.attribute()));
        MutableComponent name = a == null ? Component.literal(e.attribute()) : Component.translatable(a.getDescriptionId());
        return Component.literal(num + " ").append(name);
    }

    private static String fmt(double v) {
        if (Math.abs(v - Math.round(v)) < 1e-6) return String.valueOf(Math.round(v));
        return String.format(Locale.GERMAN, "%.1f", v);
    }

    /** Übersetzungsschlüssel oder Klartext. */
    static Component text(String s) {
        return I18n.exists(s) ? Component.translatable(s) : Component.literal(s);
    }

    static ItemStack item(String id) {
        var it = BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(id));
        return new ItemStack(it == null || it == Items.AIR ? Items.BOOK : it);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
