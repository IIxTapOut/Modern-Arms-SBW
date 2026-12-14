package de.masbw.soldier;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.entity.SoldierEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Funkgerät: Befehle an den eigenen Trupp. Schleichen + Benutzen wählt den Befehl, Benutzen gibt ihn. Folgen, Halten,
 * Vorrücken (zum anvisierten Punkt), Angreifen (was man anvisiert), Aufsitzen (ins anvisierte oder eigene SBW-Fahrzeug),
 * Absitzen, Feuer frei, Nur erwidern. Rechtsklick mit dem Funkgerät auf einen eigenen Soldaten nimmt ihn in den Trupp
 * auf oder entlässt ihn. Gibt es einen Trupp, gehen Befehle nur an ihn (wo auch immer er ist); sonst an alle eigenen
 * Soldaten in 128 Blöcken.
 */
public class RadioItem extends Item {
    public enum Command { FOLLOW, HOLD, ADVANCE, ATTACK, MOUNT, DISMOUNT, FIRE_FREE, HOLD_FIRE;
        public String key() {
            return "radio.masbw.order." + name().toLowerCase(Locale.ROOT);
        }
    }

    public static final double RANGE = 128;
    public static final double POINT_RANGE = 160;

    public RadioItem(Properties p) {
        super(p);
    }

    public static Command command(ItemStack st) {
        CompoundTag d = st.getTag();
        int i = d == null ? 0 : d.getInt("Order");
        Command[] all = Command.values();
        return all[Math.floorMod(i, all.length)];
    }

    public static void setCommand(ItemStack st, Command c) {
        CompoundTag t = st.getOrCreateTag();
        t.putInt("Order", c.ordinal());
        st.setTag(t);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack st = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(st);
        if (player.isSecondaryUseActive()) {
            Command next = Command.values()[(command(st).ordinal() + 1) % Command.values().length];
            setCommand(st, next);
            sp.displayClientMessage(Component.translatable("message.masbw.radio.mode", Component.translatable(next.key())), true);
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.4f, 1.6f);
        } else {
            give(sp, command(st));
            player.getCooldowns().addCooldown(this, 8);
        }
        return InteractionResultHolder.sidedSuccess(st, level.isClientSide);
    }

    public static int give(ServerPlayer sp, Command c) {
        List<SoldierEntity> trupp = SoldierEntity.trupp(sp);
        // Wachen auf ihrem Posten hören nicht auf den Funk: sie verteidigen ihren Platz
        List<SoldierEntity> squad = (trupp.isEmpty() ? SoldierEntity.squad(sp).stream().filter(s -> s.distanceToSqr(sp) < RANGE * RANGE)
                : trupp.stream()).filter(s -> !s.onPost()).sorted(Comparator.comparingDouble(s -> s.distanceToSqr(sp))).toList();
        if (squad.isEmpty()) {
            sp.displayClientMessage(Component.translatable("message.masbw.radio.nobody"), true);
            return 0;
        }
        Component extra = Component.empty();
        switch (c) {
            case FOLLOW -> squad.forEach(SoldierEntity::orderFollow);
            case HOLD -> squad.forEach(s -> s.orderHold(s.position()));
            case ADVANCE -> {
                Vec3 at = lookPoint(sp);
                if (at == null) {
                    sp.displayClientMessage(Component.translatable("message.masbw.radio.no_point"), true);
                    return 0;
                }
                for (int i = 0; i < squad.size(); i++) {
                    double a = i * 2.4, r = i == 0 ? 0 : 1.6 + i * 0.25;
                    squad.get(i).orderHold(at.add(Math.cos(a) * r, 0, Math.sin(a) * r));
                }
                sp.serverLevel().sendParticles(sp, ParticleTypes.HAPPY_VILLAGER, true, at.x, at.y + 0.3, at.z, 12, 0.6, 0.2, 0.6, 0);
                extra = Component.literal(" · " + Math.round(at.distanceTo(sp.position())) + " m");
            }
            case ATTACK -> {
                LivingEntity t = lookEntity(sp, LivingEntity.class, POINT_RANGE);
                if (t == null || SoldierEntity.allied(squad.get(0), t)) {
                    sp.displayClientMessage(Component.translatable("message.masbw.radio.no_target"), true);
                    return 0;
                }
                squad.forEach(s -> s.orderAttack(t));
                t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false, false));
                extra = Component.literal(" · ").append(t.getDisplayName());
            }
            case MOUNT -> {
                VehicleEntity v = sp.getVehicle() instanceof VehicleEntity own ? own : lookEntity(sp, VehicleEntity.class, 32);
                if (v == null) {
                    sp.displayClientMessage(Component.translatable("message.masbw.radio.no_vehicle"), true);
                    return 0;
                }
                int seats = v.getMaxPassengers() - v.getPassengers().size();
                int sent = 0;
                for (SoldierEntity s : squad) {
                    if (s.getVehicle() == v || sent >= seats) continue;
                    if (s.isPassenger()) s.orderDismount();
                    s.orderBoard(v);
                    sent++;
                }
                extra = Component.literal(" · ").append(v.getName());
            }
            case DISMOUNT -> squad.forEach(SoldierEntity::orderDismount);
            case FIRE_FREE -> squad.forEach(s -> s.setHoldFire(false));
            case HOLD_FIRE -> squad.forEach(s -> s.setHoldFire(true));
        }
        sp.displayClientMessage(Component.translatable("message.masbw.radio.sent", Component.translatable(c.key()), squad.size()).append(extra), true);
        sp.level().playSound(null, sp.getX(), sp.getEyeY(), sp.getZ(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5f, 0.6f);
        SoldierEntity first = squad.get(0);
        sp.level().playSound(null, first.getX(), first.getEyeY(), first.getZ(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.7f, 0.65f);
        return squad.size();
    }

    @Nullable
    public static Vec3 lookPoint(Player p) {
        Vec3 eye = p.getEyePosition();
        var hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(POINT_RANGE)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
    }

    /** Das nächste Objekt dieser Art unter dem Fadenkreuz. */
    @Nullable
    public static <T extends Entity> T lookEntity(Player p, Class<T> kind, double range) {
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(range));
        var block = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (block.getType() != HitResult.Type.MISS) end = block.getLocation();
        T best = null;
        double bestD = Double.MAX_VALUE;
        for (Entity e : p.level().getEntities(p, new AABB(eye, end).inflate(2.0), e -> e.isAlive() && e.getRootVehicle() != p.getRootVehicle())) {
            if (!kind.isInstance(e)) continue;
            Optional<Vec3> hit = e.getBoundingBox().inflate(0.4).clip(eye, end);
            if (hit.isEmpty()) continue;
            double d = eye.distanceToSqr(hit.get());
            if (d < bestD) {
                bestD = d;
                best = kind.cast(e);
            }
        }
        return best;
    }

    @Override
    public void appendHoverText(ItemStack st, @javax.annotation.Nullable net.minecraft.world.level.Level ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.masbw.radio.order", Component.translatable(command(st).key())).withStyle(ChatFormatting.GOLD));
        tip.add(Component.translatable("tooltip.masbw.radio.help").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.masbw.radio.trupp").withStyle(ChatFormatting.GRAY));
    }
}
