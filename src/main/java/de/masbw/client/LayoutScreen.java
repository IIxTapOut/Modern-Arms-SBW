package de.masbw.client;

import de.masbw.fob.FobPlan;
import de.masbw.fob.LayoutChoice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Die Wahl beim ersten Rechtsklick mit dem Basisplaner: große oder kleine Basis. Zwei Karten nebeneinander mit einem
 * kleinen Grundriss, dem, was dazugehört, und einem Knopf.
 */
public class LayoutScreen extends Screen {
    private static final int GAP = 10;
    private int cardW = 180, cardH = 178, plotH = 50;
    private static final int OLIVE = 0xFF3B4020, OLIVE_DARK = 0xFF23270F, OLIVE_LIGHT = 0xFF5A6131, AMBER = 0xFFE8C060;
    private final String current;

    public LayoutScreen(String current) {
        super(Component.translatable("screen.masbw.layout"));
        this.current = current;
    }

    public static void open(String current) {
        Minecraft.getInstance().setScreen(new LayoutScreen(current));
    }

    /** Karten so groß, wie der Bildschirm es erlaubt. */
    private void size() {
        cardW = Math.min(200, (width - GAP - 16) / 2);
        cardH = Math.min(190, height - 44);
        plotH = Math.max(28, Math.min(56, cardH - 20 - 5 * 10 - 38));
    }

    private int left() {
        return (width - 2 * cardW - GAP) / 2;
    }

    private int top() {
        return Math.max(26, (height - cardH) / 2 + 8);
    }

    private void choose(String layout) {
        de.masbw.net.Net.sendToServer(new LayoutChoice.Choose(layout));
        onClose();
    }

    @Override
    public void init() {
        size();
        int l = left(), t = top();
        addRenderableWidget(Button.builder(Component.translatable("screen.masbw.layout.choose_small"), b -> choose(FobPlan.KLEIN))
                .bounds(l + 10, t + cardH - 28, cardW - 20, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.masbw.layout.choose_large"), b -> choose(FobPlan.GROSS))
                .bounds(l + cardW + GAP + 10, t + cardH - 28, cardW - 20, 20).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int l = left(), t = top();
        g.drawCenteredString(font, title, width / 2, t - 20, 0xFFFFFFFF);
        card(g, l, t, FobPlan.KLEIN);
        card(g, l + cardW + GAP, t, FobPlan.GROSS);
        super.render(g, mx, my, pt);
    }

    private void card(GuiGraphics g, int x, int y, String layout) {
        boolean small = FobPlan.KLEIN.equals(layout);
        g.fill(x - 1, y - 1, x + cardW + 1, y + cardH + 1, current.equals(layout) ? AMBER : 0xFF111408);
        g.fill(x, y, x + cardW, y + cardH, OLIVE);
        g.fill(x, y, x + cardW, y + 1, OLIVE_LIGHT);
        String key = "screen.masbw.layout." + (small ? "small" : "large");
        g.drawString(font, Component.translatable(key), x + 8, y + 7, AMBER, false);
        // der Grundriss
        int px = x + 8, py = y + 20, pw = cardW - 16, ph = plotH;
        g.fill(px, py, px + pw, py + ph, OLIVE_DARK);
        if (small) plotSmall(g, px, py, pw, ph);
        else plotLarge(g, px, py, pw, ph);
        // was dazugehört
        int ly = py + ph + 6;
        for (int i = 1; i <= 5; i++) {
            Component c = Component.translatable(key + "." + i);
            for (var line : font.split(c, cardW - 14)) {
                g.drawString(font, line, x + 8, ly, 0xFFDDE0C0, false);
                ly += 10;
            }
        }
    }

    /** Kompakt: Startbahn vor dem Tor, Mittelgang, links und rechts die Hallen, hinten der Gefechtsstand. */
    private void plotSmall(GuiGraphics g, int x, int y, int w, int h) {
        int cx = x + w / 2;
        g.fill(x + 4, y + h - 9, x + w - 4, y + h - 5, 0xFF555555);          // Startbahn
        g.fill(cx - 30, y + 4, cx + 30, y + h - 14, 0xFF6B6F48);              // Zaun innen
        g.fill(cx - 7, y + 4, cx + 7, y + h - 12, 0xFF8A8A7A);                // Mittelgang
        for (int i = 0; i < 3; i++) {
            g.fill(cx - 27, y + 16 + i * 10, cx - 10, y + 24 + i * 10, 0xFFB8B8A8);
            g.fill(cx + 10, y + 16 + i * 10, cx + 27, y + 24 + i * 10, 0xFFB8B8A8);
        }
        g.fill(cx - 20, y + 6, cx + 20, y + 13, 0xFF9A7A50);                  // Gefechtsstand + Unterkunft
    }

    /** Groß: Lager vorn, Flugfeld dahinter, Ostbereich daneben. */
    private void plotLarge(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 6, y + h - 26, x + 62, y + h - 4, 0xFF6B6F48);             // Lager
        for (int i = 0; i < 4; i++) g.fill(x + 9 + i * 13, y + h - 23, x + 19 + i * 13, y + h - 16, 0xFFB8B8A8);
        g.fill(x + 64, y + h - 26, x + w - 6, y + h - 4, 0xFF5A5E3C);         // Ostbereich
        g.fill(x + 6, y + 4, x + w - 6, y + h - 30, 0xFF4E5236);              // Flugfeld
        g.fill(x + 8, y + 8, x + w - 8, y + 13, 0xFF555555);                  // Startbahn
        for (int i = 0; i < 4; i++) g.fill(x + 12 + i * 34, y + 17, x + 36 + i * 34, y + h - 33, 0xFFB8B8A8);
    }
}
