package de.masbw.client.ui;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Turnable 3D views inside menus: a whole vehicle (a stand-in that never enters the world) and an item model drawn
 * large, turned and zoomed onto a point of it (the gunsmith's view of the gun).
 */
public final class Preview3D {
    private Preview3D() {}

    private static final Map<EntityType<?>, Entity> DUMMIES = new HashMap<>();
    private static Level dummiesOf;

    /** Ein Fahrzeug dieser Art zum Zeichnen; nicht in der Welt. */
    public static Entity dummy(EntityType<?> t) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || t == null) return null;
        if (dummiesOf != mc.level) {
            DUMMIES.clear();
            dummiesOf = mc.level;
        }
        return DUMMIES.computeIfAbsent(t, k -> k.create(mc.level));
    }

    /** Gemessene Ausdehnung der Modelle (Blöcke): minX, minY, minZ, maxX, maxY, maxZ; leer, wenn nicht messbar. */
    private static final Map<EntityType<?>, float[]> BOUNDS = new HashMap<>();

    /**
     * Wie groß das Modell wirklich ist: einmal in einen Puffer gezeichnet, der nur die Eckpunkte mitschreibt. Die
     * Größenangaben der Fahrzeugmods (Hülle, Trefferzonen) sind bei manchen Flugzeugen viel kleiner als das Modell.
     */
    private static float[] bounds(Entity v) {
        return BOUNDS.computeIfAbsent(v.getType(), t -> {
            float[] b = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
            com.mojang.blaze3d.vertex.VertexConsumer rec = new com.mojang.blaze3d.vertex.VertexConsumer() {
                public com.mojang.blaze3d.vertex.VertexConsumer vertex(double x, double y, double z) {
                    b[0] = Math.min(b[0], (float) x); b[1] = Math.min(b[1], (float) y); b[2] = Math.min(b[2], (float) z);
                    b[3] = Math.max(b[3], (float) x); b[4] = Math.max(b[4], (float) y); b[5] = Math.max(b[5], (float) z);
                    return this;
                }
                public com.mojang.blaze3d.vertex.VertexConsumer color(int r, int g, int bl, int a) { return this; }
                public com.mojang.blaze3d.vertex.VertexConsumer uv(float u, float w) { return this; }
                public com.mojang.blaze3d.vertex.VertexConsumer overlayCoords(int u, int w) { return this; }
                public com.mojang.blaze3d.vertex.VertexConsumer uv2(int u, int w) { return this; }
                public com.mojang.blaze3d.vertex.VertexConsumer normal(float x, float y, float z) { return this; }
                public void endVertex() {}
                public void defaultColor(int r, int g, int bl, int a) {}
                public void unsetDefaultColor() {}
            };
            var d = Minecraft.getInstance().getEntityRenderDispatcher();
            d.setRenderShadow(false);
            try {
                d.render(v, 0, 0, 0, 0f, 1f, new PoseStack(), type -> rec, LightTexture.FULL_BRIGHT);
            } catch (Exception ignored) {
                // nicht messbar: dann gelten die Angaben des Mods
            } finally {
                d.setRenderShadow(true);
            }
            return b[3] > b[0] && b[4] > b[1] ? b : new float[0];
        });
    }

    /**
     * Zeichnet ein Fahrzeug in den Rahmen (x0, y0) bis (x1, y1), so groß, dass es bei jeder Drehung um die Hochachse
     * und beim eingestellten Kippen ganz hineinpasst, gedreht um yaw (Grad) und um pitch zum Betrachter gekippt. Die
     * Größe kommt aus dem Modell selbst ({@link #bounds}); nur wenn das nicht geht, aus span und height.
     */
    public static void vehicle(GuiGraphics g, Entity v, int x0, int y0, int x1, int y1, float yaw, float pitch, float span, float height) {
        if (v == null) return;
        float[] b = bounds(v);
        float mx = 0, my = height / 2f, mz = 0, diag = Math.max(1f, span), tall = Math.max(0.5f, height);
        if (b.length == 6) {
            mx = (b[0] + b[3]) / 2f; my = (b[1] + b[4]) / 2f; mz = (b[2] + b[5]) / 2f;
            diag = (float) Math.max(1, Math.hypot(b[3] - b[0], b[5] - b[2]));
            tall = Math.max(0.5f, b[4] - b[1]);
            // Vorsicht vor Ausreißern (ein Strahl, ein Leuchtkegel im Modell): das größte Fahrzeug (Mi-8 mit Rotor)
            // misst diagonal gut 30 Blöcke
            diag = Math.min(diag, 40f);
            tall = Math.min(tall, 16f);
        }
        double p = Math.toRadians(pitch);
        float upright = (float) (tall * Math.abs(Math.cos(p)) + diag * Math.abs(Math.sin(p)));
        float s = Math.min((x1 - x0) * 0.94f / diag, (y1 - y0) * 0.94f / Math.max(0.5f, upright));
        Minecraft mc = Minecraft.getInstance();
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate((x0 + x1) / 2f, (y0 + y1) / 2f, 200);
        // Tiefe gestaucht: das Bild bleibt gleich, aber es kommt dem nicht in die Quere, was das Menü davor zeichnet
        ps.scale(s, s, -s * 0.3f);
        ps.mulPose(Axis.ZP.rotationDegrees(180f));
        ps.mulPose(Axis.XP.rotationDegrees(-pitch));
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        ps.translate(-mx, -my, -mz);
        Lighting.setupForEntityInInventory();
        var d = mc.getEntityRenderDispatcher();
        d.setRenderShadow(false);
        try {
            RenderSystem.runAsFancy(() -> d.render(v, 0, 0, 0, 0f, 1f, ps, g.bufferSource(), LightTexture.FULL_BRIGHT));
        } catch (Exception ignored) {
            // manche Fahrzeuge zeichnen sich außerhalb der Welt nicht – dann eben ohne Bild
        }
        g.flush();
        d.setRenderShadow(true);
        Lighting.setupFor3DItems();
        ps.popPose();
    }

    /**
     * Draws an item model large: {@code size} pixels for what fills a 16 pixel slot, turned by yaw and pitch, and
     * moved so that {@code focus} (a point in the model's GUI space, see {@link #guiPoint}) sits at (cx, cy).
     */
    public static void item(GuiGraphics g, ItemStack stack, BakedModel model, float cx, float cy, float size,
                            float yaw, float pitch, Vector3f focus) {
        Minecraft mc = Minecraft.getInstance();
        if (model == null) model = mc.getItemRenderer().getModel(stack, mc.level, mc.player, 0);
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(cx, cy, 60);
        ps.scale(size, -size, size * 0.3f);
        ps.mulPose(Axis.XP.rotationDegrees(pitch));
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        if (focus != null) ps.translate(-focus.x, -focus.y, -focus.z);
        Lighting.setupFor3DItems();
        mc.getItemRenderer().render(stack, ItemDisplayContext.GUI, false, ps, g.bufferSource(), LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, model);
        g.flush();
        ps.popPose();
    }

    /** Where a point of the model (block units, 0..1 across the model's 16 pixel grid) ends up in its GUI view. */
    public static Vector3f guiPoint(BakedModel model, Vector3f modelPoint) {
        PoseStack ps = new PoseStack();
        model.applyTransform(ItemDisplayContext.GUI, ps, false);
        ps.translate(-0.5f, -0.5f, -0.5f);
        return ps.last().pose().transformPosition(new Vector3f(modelPoint));
    }

    /** Centre of everything a baked model draws (block units), or null if it draws nothing. */
    public static Vector3f centre(BakedModel model) {
        if (model == null) return null;
        float[] min = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE}, max = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        RandomSource r = RandomSource.create(42);
        boolean any = false;
        for (Direction dir : new Direction[]{null, Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            for (var q : model.getQuads(null, dir, r)) {
                int[] v = q.getVertices();
                int stride = v.length / 4;
                for (int i = 0; i < 4; i++) {
                    for (int a = 0; a < 3; a++) {
                        float f = Float.intBitsToFloat(v[i * stride + a]);
                        min[a] = Math.min(min[a], f);
                        max[a] = Math.max(max[a], f);
                    }
                    any = true;
                }
            }
        }
        if (!any) return null;
        return new Vector3f((min[0] + max[0]) / 2f, (min[1] + max[1]) / 2f, (min[2] + max[2]) / 2f);
    }
}
