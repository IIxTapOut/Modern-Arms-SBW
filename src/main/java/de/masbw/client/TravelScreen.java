package de.masbw.client;

import de.masbw.fob.FastTravel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

/** Schnellreise: die Basis und die arbeitenden Außenposten, je ein Knopf; oben die Kosten und der Strom der Basis. */
public class TravelScreen extends Screen {
    private final CompoundTag data;

    public TravelScreen(CompoundTag data) {
        super(Component.translatable("screen.masbw.travel"));
        this.data = data;
    }

    public static void open(CompoundTag data) {
        Minecraft.getInstance().setScreen(new TravelScreen(data));
    }

    /** Ziele anfordern (öffnet den Bildschirm, wenn man an der Basis oder einem Außenposten steht). */
    public static void request() {
        de.masbw.net.Net.sendToServer(new FastTravel.Go(0));
    }

    private int w() {
        return Math.min(260, width - 16);
    }

    @Override
    public void init() {
        var dests = data.getList("dests", Tag.TAG_COMPOUND);
        int l = (width - w()) / 2, t = Math.max(40, height / 2 - 20 - dests.size() * 11);
        int cost = data.getInt("cost"), here = data.getInt("here");
        for (int i = 0; i < dests.size(); i++) {
            CompoundTag d = dests.getCompound(i);
            int id = d.getInt("id");
            Component name = id == FastTravel.BASE ? Component.translatable("screen.masbw.travel.base") : Component.literal(d.getString("name"));
            Component label = Component.translatable("screen.masbw.travel.dest", name, d.getInt("dist"));
            Button b = Button.builder(label, x -> {
                de.masbw.net.Net.sendToServer(new FastTravel.Go(id));
                onClose();
            }).bounds(l, t + i * 22, w(), 20).build();
            b.active = id != here && (cost == 0 || data.getInt("stock") >= cost);
            addRenderableWidget(b);
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), x -> onClose())
                .bounds(width / 2 - 40, t + dests.size() * 22 + 8, 80, 20).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        var dests = data.getList("dests", Tag.TAG_COMPOUND);
        int t = Math.max(40, height / 2 - 20 - dests.size() * 11);
        g.drawCenteredString(font, title, width / 2, t - 30, 0xFFE8C547);
        int cost = data.getInt("cost");
        Component sub = cost > 0 ? Component.translatable("screen.masbw.travel.cost", cost, data.getInt("stock"))
                : Component.translatable("screen.masbw.travel.free");
        g.drawCenteredString(font, sub, width / 2, t - 16, 0xFFBBBBBB);
        super.render(g, mx, my, pt);
    }
}
