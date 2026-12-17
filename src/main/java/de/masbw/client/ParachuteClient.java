package de.masbw.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.masbw.MaSbw;
import de.masbw.gear.Parachutes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import java.util.HashSet;
import java.util.Set;

/**
 * Fallschirm auf dem Client: Sprungtaste im freien Fall öffnet ihn (der Server prüft), dann bremst das Sinken auf gut
 * 4 Blöcke je Sekunde und man gleitet in Blickrichtung. Der Schirm ist über jedem zu sehen, der einen offen hat, auch
 * über einem selbst in der Ich-Sicht beim Blick nach oben.
 */
@EventBusSubscriber(modid = MaSbw.MODID, value = Dist.CLIENT)
public final class ParachuteClient {
    private ParachuteClient() {}

    /** Figuren mit offenem Schirm (vom Server gemeldet). */
    private static final Set<Integer> OPEN = new HashSet<>();
    private static boolean jumpWas;

    public static void state(int entity, boolean open) {
        if (open) OPEN.add(entity);
        else OPEN.remove(entity);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) {
            OPEN.clear();
            return;
        }
        boolean jump = mc.options.keyJump.isDown();
        boolean open = OPEN.contains(p.getId());
        if (jump && !jumpWas && !open && !p.onGround() && !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying
                && (p.fallDistance >= Parachutes.MIN_FALL || p.getDeltaMovement().y < -0.5) && !Parachutes.find(p).isEmpty())
            de.masbw.net.Net.sendToServer(new Parachutes.Deploy());
        jumpWas = jump;
        if (open && (p.onGround() || p.isInWater())) OPEN.remove(p.getId());
        if (open && !p.onGround() && !p.getAbilities().flying) {
            // Sinken bremsen, in Blickrichtung gleiten (die Bewegungstasten lenken wie sonst in der Luft)
            Vec3 v = p.getDeltaMovement();
            double vy = Math.max(v.y * 0.8, -Parachutes.SINK);
            Vec3 look = Vec3.directionFromRotation(0, p.getYRot()).scale(Parachutes.GLIDE);
            double vx = v.x * 0.9 + look.x * 0.1, vz = v.z * 0.9 + look.z * 0.1;
            p.setDeltaMovement(vx, vy, vz);
            p.resetFallDistance();
        }
    }

    @SubscribeEvent
    public static void renderOthers(RenderPlayerEvent.Post e) {
        Player p = e.getEntity();
        if (!OPEN.contains(p.getId())) return;
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-p.getViewYRot(e.getPartialTick())));
        Parachute.render(pose, e.getMultiBufferSource(), e.getPackedLight(), 3.6f, 4.2f,
                Blocks.GREEN_WOOL.defaultBlockState(), Blocks.BROWN_WOOL.defaultBlockState());
        pose.popPose();
    }

    @SubscribeEvent
    public static void renderSelf(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !OPEN.contains(p.getId()) || !mc.options.getCameraType().isFirstPerson()) return;
        Vec3 cam = e.getCamera().getPosition();
        float pt = e.getPartialTick();
        double x = net.minecraft.util.Mth.lerp(pt, p.xo, p.getX()), y = net.minecraft.util.Mth.lerp(pt, p.yo, p.getY()),
                z = net.minecraft.util.Mth.lerp(pt, p.zo, p.getZ());
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(x - cam.x, y - cam.y, z - cam.z);
        pose.mulPose(Axis.YP.rotationDegrees(-p.getViewYRot(pt)));
        var buffers = mc.renderBuffers().bufferSource();
        // in der Ich-Sicht höher und größer, damit die Kappe über dem Kopf steht und nicht die Sicht verdeckt
        Parachute.render(pose, buffers, net.minecraft.client.renderer.LevelRenderer.getLightColor(p.level(), p.blockPosition().above(5)),
                5.4f, 5.2f, Blocks.GREEN_WOOL.defaultBlockState(), Blocks.BROWN_WOOL.defaultBlockState());
        buffers.endBatch();
        pose.popPose();
    }
}
