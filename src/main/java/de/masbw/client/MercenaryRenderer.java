package de.masbw.client;

import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

public class MercenaryRenderer extends HumanoidMobRenderer<MercenaryEntity, MercenaryRenderer.Model> {
    private static final ResourceLocation[] TEX = new ResourceLocation[de.masbw.entity.MercenaryRole.values().length];

    static {
        for (var r : de.masbw.entity.MercenaryRole.values()) {
            TEX[r.ordinal()] = MaSbw.id("textures/entity/mercenary" + (r == de.masbw.entity.MercenaryRole.RIFLEMAN ? "" : "_" + r.id()) + ".png");
        }
    }

    public MercenaryRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(ModelLayers.ZOMBIE)), 0.5f);
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE_INNER_ARMOR)),
                new HumanoidArmorModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR)), ctx.getModelManager()));
    }

    /** Crouched: drawn lower, like a sneaking player. */
    @Override
    public net.minecraft.world.phys.Vec3 getRenderOffset(MercenaryEntity e, float pt) {
        return e.isCrouching() ? new net.minecraft.world.phys.Vec3(0, -0.125, 0) : super.getRenderOffset(e, pt);
    }

    private static final ResourceLocation LOOTER = MaSbw.id("textures/entity/looter.png");

    /** Uniformen der Großmächte: je Nation eine für die Truppe und eine für Offiziere (Barett statt Helm). */
    private static final ResourceLocation[][] NATION_TEX = new ResourceLocation[de.masbw.nation.Nation.values().length][2];

    static {
        for (var n : de.masbw.nation.Nation.values()) {
            NATION_TEX[n.ordinal()][0] = MaSbw.id("textures/entity/nation_" + n.id() + ".png");
            NATION_TEX[n.ordinal()][1] = MaSbw.id("textures/entity/nation_" + n.id() + "_officer.png");
        }
    }

    @Override
    public ResourceLocation getTextureLocation(MercenaryEntity e) {
        if (e.looter()) return LOOTER;
        var n = e.nation();
        if (n != null) return NATION_TEX[n.ordinal()][e.role() == de.masbw.entity.MercenaryRole.OFFICER ? 1 : 0];
        return TEX[e.role().ordinal()];
    }

    /** Holds the gun with both hands, shouldered while in a fight. */
    public static class Model extends HumanoidModel<MercenaryEntity> {
        public Model(ModelPart root) {
            super(root);
        }

        @Override
        public void prepareMobModel(MercenaryEntity e, float limbSwing, float limbSwingAmount, float partial) {
            rightArmPose = ArmPose.EMPTY;
            leftArmPose = ArmPose.EMPTY;
            if (e.armed()) rightArmPose = e.isAggressive() ? ArmPose.CROSSBOW_HOLD : ArmPose.ITEM;
            crouching = e.isCrouching();
            super.prepareMobModel(e, limbSwing, limbSwingAmount, partial);
        }
    }
}
