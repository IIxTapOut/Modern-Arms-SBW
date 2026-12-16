package de.masbw.gear;

import de.masbw.MaSbw;
import de.masbw.net.ByteBufCodecs;
import de.masbw.net.CustomPacketPayload;
import de.masbw.net.StreamCodec;
import io.netty.buffer.ByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/**
 * Der Fallschirm: Wer einen im Inventar hat und frei fällt (mehr als 4 Blöcke, nicht im Fahrzeug, nicht mit Elytren),
 * öffnet ihn mit der Sprungtaste. Dann sinkt man mit gut 4 Blöcken je Sekunde und gleitet in Blickrichtung (etwa 6
 * Blöcke je Sekunde), lenkbar mit den Bewegungstasten; Fallschaden gibt es keinen. Am Boden oder im Wasser legt er
 * sich von selbst ab. Jede Öffnung kostet eine Nutzung (64).
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class Parachutes {
    private Parachutes() {}

    public static final String OPEN = "masbw_chute";
    /** Ab dieser Fallhöhe lässt er sich öffnen; Sinken und Gleiten (Blöcke je Tick). */
    public static final float MIN_FALL = 4f;
    public static final double SINK = 0.22, GLIDE = 0.3;

    /** Spieler an Server: öffnen. Server an alle in der Nähe: bei dieser Figur offen/zu. */
    public record Deploy() implements CustomPacketPayload {
        public static final Type<Deploy> TYPE = new Type<>(MaSbw.id("chute_deploy"));
        public static final StreamCodec<ByteBuf, Deploy> CODEC = StreamCodec.unit(new Deploy());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record State(int entity, boolean open) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(MaSbw.id("chute_state"));
        public static final StreamCodec<ByteBuf, State> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, State::entity, ByteBufCodecs.BOOL, State::open, State::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static boolean open(Player p) {
        return p.getPersistentData().getBoolean(OPEN);
    }

    /** Hat einen Fallschirm dabei (für die Tests öffentlich). */
    public static ItemStack find(Player p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack st = p.getInventory().getItem(i);
            if (st.is(de.masbw.registry.ModItems.PARACHUTE.get())) return st;
        }
        return ItemStack.EMPTY;
    }

    /** Öffnen, wenn es geht (für die Tests öffentlich). */
    public static boolean deploy(ServerPlayer p) {
        if (open(p) || p.onGround() || p.isPassenger() || p.isFallFlying() || p.getAbilities().flying || p.isInWater()
                || p.fallDistance < MIN_FALL && p.getDeltaMovement().y > -0.5) return false;
        ItemStack chute = find(p);
        if (chute.isEmpty()) return false;
        if (!p.isCreative()) chute.hurtAndBreak(1, p, x -> {});
        p.getPersistentData().putBoolean(OPEN, true);
        p.resetFallDistance();
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false, false));
        p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_ELYTRA,
                net.minecraft.sounds.SoundSource.PLAYERS, 1f, 0.7f);
        broadcast(p, true);
        return true;
    }

    static void close(ServerPlayer p) {
        p.getPersistentData().remove(OPEN);
        p.removeEffect(MobEffects.SLOW_FALLING);
        broadcast(p, false);
    }

    private static void broadcast(ServerPlayer p, boolean open) {
        State s = new State(p.getId(), open);
        for (ServerPlayer o : p.serverLevel().players())
            if (o == p || o.distanceToSqr(p) < 256 * 256) de.masbw.net.Net.sendToPlayer(o, s);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !open(p)) return;
        if (p.onGround() || p.isInWater() || p.isPassenger() || p.isFallFlying() || p.isDeadOrDying()) {
            close(p);
            return;
        }
        p.resetFallDistance();
        if (p.tickCount % 20 == 0) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false, false));
    }
}
