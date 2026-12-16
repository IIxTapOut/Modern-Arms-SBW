package de.masbw.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.masbw.registry.ModBlocks;
import de.masbw.world.SupplyDropEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;

/** Die Versorgungskiste am Fallschirm: die Kiste und darüber ein olivgrüner Schirm. */
public class SupplyDropRenderer extends EntityRenderer<SupplyDropEntity> {
    public SupplyDropRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.6f;
    }

    @Override
    public void render(SupplyDropEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        float swing = (float) Math.sin((e.tickCount + pt) * 0.05) * 4f;
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(swing));
        pose.pushPose();
        pose.translate(-0.5, 0, -0.5);
        net.minecraft.client.Minecraft.getInstance().getBlockRenderer().renderSingleBlock(ModBlocks.SUPPLY_CRATE.get().defaultBlockState(),
                pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        pose.translate(0, 1, 0);
        Parachute.render(pose, buffers, light, 4.5f, 4.5f, Blocks.GREEN_WOOL.defaultBlockState(), Blocks.LIME_WOOL.defaultBlockState());
        pose.popPose();
        super.render(e, yaw, pt, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(SupplyDropEntity e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
