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

    /**
     * Zeichnet ein Fahrzeug mittig auf (cx, cy), so dass seine größte Ausdehnung ({@code span}) {@code box} Pixel
     * breit ist, gedreht um yaw (Grad, um die Hochachse) und um pitch zum Betrachter gekippt.
     */
    public static void vehicle(GuiGraphics g, Entity v, float cx, float cy, float box, float yaw, float pitch, float span, float height) {
        if (v == null) return;
        Minecraft mc = Minecraft.getInstance();
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(cx, cy, 200);
        float s = box / Math.max(1f, span);
        // Tiefe gestaucht: das Bild bleibt gleich, aber es kommt dem nicht in die Quere, was das Menü davor zeichnet
        ps.scale(s, s, -s * 0.3f);
        ps.mulPose(Axis.ZP.rotationDegrees(180f));
        ps.mulPose(Axis.XP.rotationDegrees(-pitch));
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        ps.translate(0, -height / 2f, 0);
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
