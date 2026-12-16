package de.masbw.client;

import de.masbw.client.map.MapClient;
import de.masbw.client.map.MilitaryMapScreen;
import de.masbw.map.MapMarker;
import de.masbw.silo.CruiseMissileEntity;
import de.masbw.silo.SiloPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/**
 * The fire control at the silo's launch console: the military map centred on the silo with its least and greatest
 * range drawn in, right-click to put the target, the course line to it; beside the map the state of the silo
 * (missile, door, sequence), distance and flight time, and the launch - made safe until it is armed, and armed only
 * for a few seconds.
 */
public class SiloScreen extends MilitaryMapScreen {
    private static final int PANEL = 168, RED = 0xFFD8322A, GREEN = 0xFF5BC46A, AMBER = 0xFFE8B030, TEXT = 0xFFE8E2C8, DIM = 0xFF9C9880;
    /** Ticks the launch stays armed after arming. */
    private static final int ARMED = 100;
    private final BlockPos console;
    private CompoundTag data;
    private Integer tx, tz;
    private int armed, poll;
    private Button arm, launch, abort, take, build;
    /** Knopfreihen unten im Feld (je 22 hoch). */
    private static final int ROWS = 3;

    private int buttonsTop() {
        return height - 30 - ROWS * 22;
    }

    public SiloScreen(BlockPos console, CompoundTag data) {
        super(Component.translatable("screen.masbw.silo"), data.getInt("sx"), data.getInt("sz"), 0);
        this.console = console;
        this.data = data;
    }

    /** Opens the fire control, or refreshes it in place (keeping the target and the view). */
    public static void open(BlockPos console, CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof SiloScreen s && s.console.equals(console)) {
            s.data = data;
            s.update();
            return;
        }
        mc.setScreen(new SiloScreen(console, data));
    }

    @Override
    public boolean showsPlaces() {
        return false;
    }

    @Override
    public int panel() {
        return PANEL;
    }

    @Override
    public void init() {
        super.init();
        int px = width - PANEL - 2, w = PANEL - 8, half = (w - 2) / 2;
        int by = buttonsTop();
        take = addRenderableWidget(Button.builder(Component.translatable("screen.masbw.silo.take"), b -> takeMapTarget())
                .bounds(px, by, half, 20).tooltip(Tooltip.create(Component.translatable("screen.masbw.silo.take.tip"))).build());
        build = addRenderableWidget(Button.builder(Component.translatable("screen.masbw.silo.build"), b -> {
            de.masbw.net.Net.sendToServer(new SiloPayloads.Order(console, 3, 0, 0));
        }).bounds(px + half + 2, by, half, 20).tooltip(Tooltip.create(Component.translatable("screen.masbw.silo.build.tip"))).build());
        arm = addRenderableWidget(Button.builder(Component.translatable("screen.masbw.silo.arm"), b -> {
            armed = ARMED;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.LEVER_CLICK, 0.6f));
            update();
        }).bounds(px, by + 22, half, 20).build());
        launch = addRenderableWidget(Button.builder(Component.translatable("screen.masbw.silo.launch").withStyle(net.minecraft.ChatFormatting.RED),
                b -> {
                    if (tx == null) return;
                    de.masbw.net.Net.sendToServer(new SiloPayloads.Order(console, 1, tx, tz));
                    armed = 0;
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.STONE_BUTTON_CLICK_ON, 0.5f));
                    update();
                }).bounds(px + half + 2, by + 22, half, 20).build());
        abort = addRenderableWidget(Button.builder(Component.translatable("screen.masbw.silo.abort"),
                b -> de.masbw.net.Net.sendToServer(new SiloPayloads.Order(console, 2, 0, 0))).bounds(px, by + 44, w, 20).build());
        update();
    }

    private String phase() {
        return data.getString("phase");
    }

    private boolean idle() {
        return phase().isEmpty() || phase().equals("IDLE");
    }

    private double distance() {
        if (tx == null) return 0;
        return Math.hypot(tx + 0.5 - data.getInt("sx"), tz + 0.5 - data.getInt("sz"));
    }

    private boolean inRange() {
        double d = distance();
        return tx != null && d >= data.getInt("min") && d <= data.getInt("max");
    }

    private void update() {
        if (arm == null) return;
        boolean ready = data.getBoolean("found") && data.getBoolean("loaded") && idle() && inRange();
        take.active = idle() && data.contains("mapX");
        build.active = data.getBoolean("found") && !data.getBoolean("loaded") && idle();
        arm.active = ready && armed <= 0;
        launch.active = ready && armed > 0;
        launch.visible = true;
        abort.active = phase().equals("OPENING");
    }

    /** Puts the target (as a right-click on the map would). */
    public void aim(int x, int z) {
        tx = x;
        tz = z;
        update();
    }

    /** Das Ziel, das der Spieler auf seiner Militärkarte gesetzt hat (der Server schickt es mit dem Zustand). */
    private void takeMapTarget() {
        if (!data.contains("mapX")) return;
        tx = data.getInt("mapX");
        tz = data.getInt("mapZ");
        armed = 0;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1.2f));
        update();
    }

    @Override
    public void tick() {
        super.tick();
        if (armed > 0 && --armed == 0) update();
        if (++poll % 10 == 0) de.masbw.net.Net.sendToServer(new SiloPayloads.Order(console, 0, 0, 0));
    }

    @Override
    public double fromX() {
        return data.getInt("sx") + 0.5;
    }

    @Override
    public double fromZ() {
        return data.getInt("sz") + 0.5;
    }

    @Override
    public void rightClick(double mx, double my, int wx, int wz) {
        if (!idle()) return;
        tx = wx;
        tz = wz;
        armed = 0;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1.2f));
        update();
    }

    @Override
    public void drawOver(GuiGraphics g, int mx, int my) {
        double sxs = sx(fromX()), sys = sy(fromZ());
        // the least and the greatest range
        ring(g, sxs, sys, data.getInt("min") * scale(), 0xAAD8322A);
        ring(g, sxs, sys, data.getInt("max") * scale(), 0xCC2A4A8A);
        // the silo
        g.fill((int) sxs - 4, (int) sys - 4, (int) sxs + 5, (int) sys + 5, 0xFF1E1E18);
        g.fill((int) sxs - 3, (int) sys - 3, (int) sxs + 4, (int) sys + 4, 0xFF2E6BD8);
        Integer x = tx, z = tz;
        if (!idle()) {
            x = data.getInt("tx");
            z = data.getInt("tz");
        }
        if (x == null) return;
        double ex = sx(x + 0.5), ey = sy(z + 0.5);
        // the course, dashed, and the target cross
        double len = Math.hypot(ex - sxs, ey - sys);
        int c = inRange() || !idle() ? 0xFFB8202A : 0xFF6A6A6A;
        for (double t = 0; t < len; t += 6) {
            double a = t / Math.max(1, len), b = Math.min(1, (t + 3) / Math.max(1, len));
            int x0 = (int) Mth.lerp(a, sxs, ex), y0 = (int) Mth.lerp(a, sys, ey);
            int x1 = (int) Mth.lerp(b, sxs, ex), y1 = (int) Mth.lerp(b, sys, ey);
            g.fill(Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1) + 1, Math.max(y0, y1) + 1, c);
        }
        int cx = (int) ex, cy = (int) ey;
        g.fill(cx - 10, cy, cx - 3, cy + 1, c);
        g.fill(cx + 4, cy, cx + 11, cy + 1, c);
        g.fill(cx, cy - 10, cx + 1, cy - 3, c);
        g.fill(cx, cy + 4, cx + 1, cy + 11, c);
        ring(g, cx + 0.5, cy + 0.5, 6, c);
    }

    /** A circle of dots. */
    private static void ring(GuiGraphics g, double x, double y, double r, int color) {
        if (r < 2) return;
        int n = (int) Mth.clamp(r * 1.2, 24, 720);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            int px = (int) Math.round(x + Math.cos(a) * r), py = (int) Math.round(y + Math.sin(a) * r);
            g.fill(px, py, px + 1, py + 1, color);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int px = width - PANEL - 2, y = 22;
        int bottom = buttonsTop() - 4;
        g.fill(px - 4, 18, width - 4, bottom, 0xFF1A1E14);
        g.enableScissor(px - 4, 18, width - 4, bottom);
        g.drawString(font, Component.translatable("screen.masbw.silo.panel"), px, y, AMBER, false);
        y += 14;
        if (!data.getBoolean("found")) {
            g.drawWordWrap(font, Component.translatable("screen.masbw.silo.nosilo"), px, y, PANEL - 10, RED);
            g.disableScissor();
            return;
        }
        boolean loaded = data.getBoolean("loaded");
        line(g, px, y, "screen.masbw.silo.missile", Component.translatable(loaded ? "screen.masbw.silo.missile.yes"
                : "screen.masbw.silo.missile.no"), loaded ? GREEN : RED);
        y += 11;
        int door = data.getInt("door");
        line(g, px, y, "screen.masbw.silo.door", Component.translatable("screen.masbw.silo.door." + Math.max(0, door)),
                door == 2 ? AMBER : door == 1 ? AMBER : TEXT);
        y += 11;
        String ph = idle() ? "idle" : phase().toLowerCase(java.util.Locale.ROOT);
        line(g, px, y, "screen.masbw.silo.state", Component.translatable("screen.masbw.silo.phase." + ph),
                idle() ? (loaded ? GREEN : DIM) : RED);
        y += 16;
        if (tx == null && idle()) {
            g.drawWordWrap(font, Component.translatable("screen.masbw.silo.pick"), px, y, PANEL - 10, DIM);
            y += 30;
        } else {
            int x = idle() ? tx : data.getInt("tx"), z = idle() ? tz : data.getInt("tz");
            double d = Math.hypot(x + 0.5 - fromX(), z + 0.5 - fromZ());
            line(g, px, y, "screen.masbw.silo.target", Component.literal(x + " / " + z), TEXT);
            y += 11;
            boolean ok = d >= data.getInt("min") && d <= data.getInt("max");
            line(g, px, y, "screen.masbw.silo.distance", Component.literal(Math.round(d) + " m"), ok ? TEXT : RED);
            y += 11;
            line(g, px, y, "screen.masbw.silo.time", Component.literal("~" + Math.round(CruiseMissileEntity.flightTicks(d) / 20f) + " s"), TEXT);
            y += 11;
            if (!ok && idle()) {
                g.drawWordWrap(font, Component.translatable(d < data.getInt("min") ? "screen.masbw.silo.close" : "screen.masbw.silo.far"),
                        px, y, PANEL - 10, RED);
                y += 20;
            }
        }
        y += 4;
        // Startfreigabe zuerst (wichtig), Reichweite und Strom nur, wenn Platz ist (die Ringe stehen auf der Karte)
        if (armed > 0) {
            boolean blink = (armed / 5) % 2 == 0;
            g.drawString(font, Component.translatable("screen.masbw.silo.armed", (armed + 19) / 20), px, y, blink ? RED : AMBER, false);
            y += 11;
        }
        if (y + 9 <= bottom - 2) {
            g.drawString(font, Component.translatable("screen.masbw.silo.range", data.getInt("min"), data.getInt("max")), px, y, DIM, false);
            y += 11;
        }
        if (y + 9 <= bottom - 2)
            g.drawString(font, Component.translatable("screen.masbw.silo.diesel", Math.round(data.getDouble("diesel"))), px, y, DIM, false);
        g.disableScissor();
    }

    private void line(GuiGraphics g, int x, int y, String key, Component value, int color) {
        Component k = Component.translatable(key);
        g.drawString(font, k, x, y, DIM, false);
        g.drawString(font, value, x + font.width(k) + 4, y, color, false);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        // the map key does not close the fire control
        if (ModKeys.MAP.matches(key, scan)) return true;
        return super.keyPressed(key, scan, mods);
    }
}
