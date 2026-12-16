package de.masbw.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ein Fallschirm aus Blockstücken: eine gewölbte Kappe (Mitte und vier geneigte Bahnen) und vier Fangleinen, über dem
 * Ursprung, Kappe in der Höhe {@code up}. Für Versorgungskisten und den Fallschirm des Spielers.
 */
public final class Parachute {
    private Parachute() {}

    public static void render(PoseStack pose, MultiBufferSource buffers, int light, float up, float size, BlockState cloth, BlockState trim) {
        var br = Minecraft.getInstance().getBlockRenderer();
        float half = size / 2, t = 0.12f;
        // Mitte
        box(pose, buffers, light, br, cloth, -half / 2, up, -half / 2, half, t, half);
        // vier Bahnen, nach außen geneigt
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(90 * i));
            pose.translate(0, up, half / 2);
            pose.mulPose(Axis.XP.rotationDegrees(28));
            box(pose, buffers, light, br, i % 2 == 0 ? cloth : trim, -half, 0, 0, size, t, half * 0.95f);
            pose.popPose();
        }
        // Fangleinen von den Ecken der Kappe zum Ursprung
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(45 + 90 * i));
            float reach = half * 1.25f;
            float len = (float) Math.sqrt(reach * reach + up * up);
            float tilt = (float) Math.toDegrees(Math.atan2(reach, up));
            pose.mulPose(Axis.XP.rotationDegrees(tilt));
            box(pose, buffers, light, br, Blocks.WHITE_CONCRETE.defaultBlockState(), -0.02f, 0, -0.02f, 0.04f, len, 0.04f);
            pose.popPose();
        }
    }

    private static void box(PoseStack pose, MultiBufferSource buffers, int light, net.minecraft.client.renderer.block.BlockRenderDispatcher br,
                            BlockState state, float x, float y, float z, float sx, float sy, float sz) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(sx, sy, sz);
        br.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
