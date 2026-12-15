package de.masbw.client;

import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import de.masbw.soldier.Personal;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Die Personalakte am Lagetisch: alle deine festen Soldaten mit Rang und Erfahrung, Rolle, Abschüssen, Leben, Rüstung,
 * Auftrag und Ort (auch die weit weg und die im Lazarett). Ein Klick wählt einen aus; unten lässt er sich umbenennen
 * und in den Trupp holen oder entlassen (wenn er gerade in geladenem Land steht).
 */
public class PersonnelScreen extends Screen {
    private static final int ROW = 40;
    /** Erste sichtbare Zeile und Auswahl bleiben beim Neuaufbau (nach einer Handlung kommt das Menü frisch). */
    private static int first;
    @org.jetbrains.annotations.Nullable private static UUID selected;
    private final BlockPos table;
    private final CompoundTag data;
    private final List<CompoundTag> rows = new ArrayList<>();
    private EditBox name;
    private Button rename, trupp;

    public PersonnelScreen(BlockPos table, CompoundTag data) {
        super(Component.translatable("screen.masbw.personal"));
        this.table = table;
        this.data = data;
        for (Tag t : data.getList("personal", Tag.TAG_COMPOUND)) rows.add((CompoundTag) t);
        rows.sort(Comparator.<CompoundTag>comparingInt(r -> -r.getInt("Xp")).thenComparing(r -> name(r).getString()));
    }

    private int w() {
        return Math.min(400, width - 20);
    }

    private int left() {
        return width / 2 - w() / 2;
    }

    private int listTop() {
        return Math.max(56, height / 2 - (visible() * ROW + 44) / 2 + 14);
    }

    private int visible() {
        return Math.max(1, Math.min(rows.size(), (height - 56 - 48) / ROW));
    }

    @org.jetbrains.annotations.Nullable
    private CompoundTag selectedRow() {
        for (CompoundTag r : rows) if (selected != null && r.hasUUID("Id") && r.getUUID("Id").equals(selected)) return r;
        return null;
    }

    @Override
    protected void init() {
        first = Math.max(0, Math.min(first, rows.size() - visible()));
        FobScreen.tabs(this, this::addRenderableWidget, table, data, 5, listTop() - 26);
        int y = listTop() + visible() * ROW + 8, left = left(), W = w();
        CompoundTag sel = selectedRow();
        name = new EditBox(font, left, y, W - 190, 18, Component.translatable("screen.masbw.personal.name"));
        name.setMaxLength(32);
        name.setHint(Component.translatable("screen.masbw.personal.name_hint").withStyle(ChatFormatting.DARK_GRAY));
        if (sel != null) name.setValue(name(sel).getString());
        addRenderableWidget(name);
        rename = addRenderableWidget(Button.builder(Component.translatable("screen.masbw.personal.rename"), b -> send(0, name.getValue()))
                .bounds(left + W - 186, y, 90, 18).build());
        boolean inTrupp = sel != null && sel.getInt("Order") == Personal.TRUPP;
        trupp = addRenderableWidget(Button.builder(Component.translatable(inTrupp ? "screen.masbw.personal.leave" : "screen.masbw.personal.join"),
                b -> send(1, "")).bounds(left + W - 92, y, 92, 18).build());
        boolean here = sel != null && sel.getBoolean("Here");
        rename.active = sel != null;
        name.setEditable(sel != null);
        trupp.active = here && sel.getInt("Order") != Personal.POST && sel.getInt("Order") != Personal.LAZARETT;
    }

    private void send(int action, String text) {
        CompoundTag sel = selectedRow();
        if (sel == null) return;
        de.masbw.net.Net.sendToServer(new Personal.Action(table, sel.getUUID("Id"), action, text));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int top = listTop(), left = left();
        if (mx >= left && mx < left + w() && my >= top && my < top + visible() * ROW) {
            int i = first + (int) ((my - top) / ROW);
            if (i < rows.size()) {
                selected = rows.get(i).getUUID("Id");
                rebuildWidgets();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        first = Math.max(0, Math.min(rows.size() - visible(), first - (int) Math.signum(delta)));
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int top = listTop(), left = left(), W = w();
        g.drawCenteredString(font, Component.translatable("screen.masbw.fob.title.personal"), width / 2, top - 52, 0xFFE8C547);
        if (rows.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.masbw.personal.none"), width / 2, top + 10, 0xFFAAAAAA);
        }
        for (int k = 0; k < visible() && first + k < rows.size(); k++) {
            CompoundTag r = rows.get(first + k);
            int y = top + k * ROW;
            boolean sel = selected != null && r.getUUID("Id").equals(selected);
            g.fill(left, y, left + W, y + ROW - 2, sel ? 0x60406080 : 0x40000000);
            if (mx >= left && mx < left + W && my >= y && my < y + ROW - 2) g.renderOutline(left, y, W, ROW - 2, 0x80FFFFFF);
            int xp = r.getInt("Xp"), rank = rank(xp);
            SoldierRole role = SoldierRole.values()[Math.max(0, Math.min(SoldierRole.values().length - 1, r.getInt("Role")))];
            // Zeile 1: Name, Rolle, Auftrag und Ort
            Component nm = name(r).copy().withStyle(ChatFormatting.BOLD);
            g.drawString(font, nm, left + 4, y + 3, 0xFFFFFFFF, false);
            int nx = left + 8 + font.width(nm);
            g.drawString(font, Component.translatable("soldier_role.masbw." + role.id()), nx, y + 3, 0xFFB0B0B0, false);
            Component where = status(r);
            g.drawString(font, where, left + W - 4 - font.width(where), y + 3, 0xFFFFFFFF, false);
            // Zeile 2: Rang mit Fortschritt, Abschüsse, Leben, Rüstung
            int bx = left + 4, by = y + 16, bw = 90;
            g.fill(bx, by + 2, bx + bw, by + 7, 0xFF303030);
            if (rank < SoldierEntity.RANK_XP.length - 1) {
                int from = SoldierEntity.RANK_XP[rank], to = SoldierEntity.RANK_XP[rank + 1];
                g.fill(bx, by + 2, bx + bw * (xp - from) / Math.max(1, to - from), by + 7, 0xFFE8C547);
            } else g.fill(bx, by + 2, bx + bw, by + 7, 0xFFE8C547);
            Component rk = rank < SoldierEntity.RANK_XP.length - 1
                    ? Component.translatable("screen.masbw.personal.rank_next", Component.translatable("rank.masbw." + rank), xp,
                    SoldierEntity.RANK_XP[rank + 1])
                    : Component.translatable("rank.masbw." + rank);
            if (rank >= SoldierEntity.VETERAN_RANK) rk = rk.copy().append(" ★");
            g.drawString(font, rk, bx + bw + 4, by, 0xFFE8C547, false);
            Component stats = Component.translatable("screen.masbw.personal.stats", r.getInt("Kills"),
                    Math.round(r.getFloat("Health")), Math.round(r.getFloat("Max")), r.getInt("Armor"));
            g.drawString(font, stats, left + 4, y + 28, 0xFFB8B8B8, false);
        }
        if (rows.size() > visible()) {
            Component more = Component.translatable("screen.masbw.scroll", first + 1, Math.min(rows.size(), first + visible()), rows.size());
            g.drawString(font, more, left + W - font.width(more), top + visible() * ROW + 30, 0xFF808080, false);
        }
        CompoundTag sel = selectedRow();
        if (sel == null && !rows.isEmpty())
            g.drawString(font, fit(Component.translatable("screen.masbw.personal.pick"), W - 120), left, top + visible() * ROW + 30, 0xFF909090, false);
        else if (sel != null && !sel.getBoolean("Here"))
            g.drawString(font, fit(Component.translatable("screen.masbw.personal.away"), W - 120), left, top + visible() * ROW + 30, 0xFF909090, false);
        super.render(g, mx, my, pt);
    }

    /** Der gespeicherte Name (Text-Komponente; ältere Einträge: schlichter Text). */
    static Component name(CompoundTag r) {
        String n = r.getString("Name");
        if (n.startsWith("{") || n.startsWith("\"")) {
            try {
                Component c = Component.Serializer.fromJson(n);
                if (c != null) return c;
            } catch (Exception ignored) {
            }
        }
        return Component.literal(n);
    }

    static int rank(int xp) {
        int r = 0;
        for (int i = 0; i < SoldierEntity.RANK_XP.length; i++) if (xp >= SoldierEntity.RANK_XP[i]) r = i;
        return r;
    }

    /** Auftrag und Ort: „im Trupp“, „hält Stellung · in der Basis“, „im Lazarett · noch 2:40“, „auf Wache · 320 m“. */
    static Component status(CompoundTag r) {
        int o = r.getInt("Order");
        String key = switch (o) {
            case Personal.TRUPP -> "trupp";
            case Personal.HOLD -> "hold";
            case Personal.POST -> "post";
            case Personal.LAZARETT -> "lazarett";
            case Personal.EINSATZ -> "einsatz";
            default -> "follow";
        };
        ChatFormatting c = switch (o) {
            case Personal.TRUPP -> ChatFormatting.AQUA;
            case Personal.LAZARETT -> ChatFormatting.RED;
            case Personal.EINSATZ -> ChatFormatting.LIGHT_PURPLE;
            case Personal.POST -> ChatFormatting.GOLD;
            default -> ChatFormatting.GREEN;
        };
        Component place;
        if (o == Personal.LAZARETT || o == Personal.EINSATZ) {
            int s = r.getInt("Left");
            place = s <= 0 ? Component.translatable(o == Personal.EINSATZ ? "screen.masbw.personal.returning" : "screen.masbw.personal.ready")
                    : Component.translatable("screen.masbw.personal.left", s / 60, String.format("%02d", s % 60));
        } else if (r.getBoolean("Base")) place = Component.translatable("screen.masbw.personal.base");
        else place = Component.translatable("screen.masbw.personal.dist", r.getInt("Dist"));
        return Component.translatable("screen.masbw.personal.order." + key).withStyle(c).append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
                .append(place.copy().withStyle(ChatFormatting.GRAY));
    }

    private Component fit(Component c, int w) {
        if (font.width(c) <= w) return c;
        return Component.literal(font.plainSubstrByWidth(c.getString(), w - font.width("…")) + "…").withStyle(c.getStyle());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
