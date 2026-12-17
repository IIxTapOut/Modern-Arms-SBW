package de.masbw.soldier;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import de.masbw.net.ByteBufCodecs;
import de.masbw.net.CustomPacketPayload;
import de.masbw.net.StreamCodec;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.Comparator;
import java.util.List;

/**
 * Das Truppenmenü (Taste H): alle Soldaten des Trupps (sonst alle eigenen in 128 Blöcken) mit Rang, Leben, Waffe und
 * Erfahrung; Befehle an alle oder an einen: folgen, hier halten, zu mir, Feuer frei / Feuer halten, in mein Fahrzeug,
 * aussteigen, und einzeln in den Trupp holen oder entlassen.
 */
public final class TruppMenu {
    private TruppMenu() {}

    public enum Cmd { FOLLOW, HOLD, COME, FIRE_FREE, HOLD_FIRE, MOUNT, DISMOUNT, TRUPP }

    /** Spieler an Server: Menü anfordern (cmd -1) oder Befehl (an alle, wenn soldier leer ist). */
    public record Action(int cmd, String soldier) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(MaSbw.id("trupp_action"));
        public static final StreamCodec<ByteBuf, Action> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Action::cmd, ByteBufCodecs.STRING_UTF8, Action::soldier, Action::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server an Spieler: was das Menü zeigt. */
    public record Open(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(MaSbw.id("trupp_open"));
        public static final StreamCodec<ByteBuf, Open> CODEC = StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG, Open::data, Open::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Wen das Menü zeigt: den Trupp (wo er auch ist) und alle eigenen Soldaten in Funkreichweite, ohne Wachen; Trupp zuerst. */
    public static List<SoldierEntity> members(ServerPlayer p) {
        return SoldierEntity.squad(p).stream()
                .filter(s -> !s.onPost() && (s.inTrupp() || s.distanceToSqr(p) < RadioItem.RANGE * RadioItem.RANGE))
                .sorted(Comparator.comparing((SoldierEntity s) -> !s.inTrupp()).thenComparingInt(s -> -s.rank())
                        .thenComparingDouble(s -> s.distanceToSqr(p))).toList();
    }

    /** An wen „Alle“ geht: der Trupp, sonst alle gezeigten. */
    public static List<SoldierEntity> everyone(ServerPlayer p) {
        List<SoldierEntity> m = members(p);
        List<SoldierEntity> trupp = m.stream().filter(SoldierEntity::inTrupp).toList();
        return trupp.isEmpty() ? m : trupp;
    }

    public static CompoundTag data(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        boolean trupp = !SoldierEntity.trupp(p).isEmpty();
        t.putBoolean("trupp", trupp);
        t.putBoolean("inVehicle", p.getVehicle() instanceof VehicleEntity);
        ListTag l = new ListTag();
        for (SoldierEntity s : members(p)) {
            CompoundTag e = new CompoundTag();
            e.putString("id", s.getUUID().toString());
            e.putString("name", Component.Serializer.toJson(s.getDisplayName()));
            e.putInt("rank", s.rank());
            e.putInt("role", s.role().ordinal());
            e.putInt("xp", s.xp());
            int r = s.rank();
            e.putInt("xpFrom", SoldierEntity.RANK_XP[r]);
            e.putInt("xpTo", r + 1 < SoldierEntity.RANK_XP.length ? SoldierEntity.RANK_XP[r + 1] : -1);
            e.putInt("kills", s.kills());
            e.putFloat("health", s.getHealth());
            e.putFloat("max", s.getMaxHealth());
            e.putInt("armor", s.getArmorValue());
            e.put("weapon", s.getMainHandItem().save(new CompoundTag()));
            e.putString("order", s.isPassenger() ? "RIDE" : s.order().name());
            if (s.getVehicle() != null) e.putString("vehicle", Component.Serializer.toJson(s.getVehicle().getName()));
            e.putBoolean("holdFire", s.holdFire());
            e.putBoolean("inTrupp", s.inTrupp());
            e.putBoolean("wounded", s.wounded());
            e.putInt("dist", (int) Math.round(s.distanceTo(p)));
            l.add(e);
        }
        t.put("soldiers", l);
        return t;
    }

    public static void open(ServerPlayer p) {
        de.masbw.net.Net.sendToPlayer(p, new Open(data(p)));
    }

    /** Befehlsnummer: Hubschrauber-Taxi rufen. */
    public static final int TAXI = 100;

    public static void handle(ServerPlayer p, Action a) {
        if (a.cmd() == TAXI) {
            String r = de.masbw.fob.HeliTaxi.call(p);
            p.displayClientMessage(Component.translatable("message.masbw.taxi." + r, (int) de.masbw.fob.HeliTaxi.COST)
                    .withStyle(r.equals("called") ? net.minecraft.ChatFormatting.GOLD : net.minecraft.ChatFormatting.RED), false);
            open(p);
            return;
        }
        if (a.cmd() < 0 || a.cmd() >= Cmd.values().length) {
            open(p);
            return;
        }
        Cmd c = Cmd.values()[a.cmd()];
        List<SoldierEntity> to = a.soldier().isEmpty() ? everyone(p)
                : members(p).stream().filter(s -> s.getUUID().toString().equals(a.soldier())).toList();
        if (to.isEmpty()) {
            p.displayClientMessage(Component.translatable("message.masbw.radio.nobody"), true);
            open(p);
            return;
        }
        int n = command(p, to, c);
        if (n > 0) {
            p.displayClientMessage(Component.translatable("message.masbw.trupp.order", Component.translatable("screen.masbw.trupp.cmd."
                    + c.name().toLowerCase(java.util.Locale.ROOT)), n), true);
            SoldierEntity first = to.get(0);
            p.level().playSound(null, first.getX(), first.getEyeY(), first.getZ(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.7f, 0.65f);
        }
        open(p);
    }

    /** Führt den Befehl aus; gibt zurück, wie viele ihn bekommen haben. Öffentlich für die Tests. */
    public static int command(ServerPlayer p, List<SoldierEntity> to, Cmd c) {
        switch (c) {
            case FOLLOW -> to.forEach(SoldierEntity::orderFollow);
            case HOLD -> to.forEach(s -> s.orderHold(s.position()));
            case COME -> to.forEach(s -> {
                if (s.distanceToSqr(p) > 9 || s.level() != p.level()) s.bringTo(p);
                s.orderFollow();
            });
            case FIRE_FREE -> to.forEach(s -> s.setHoldFire(false));
            case HOLD_FIRE -> to.forEach(s -> s.setHoldFire(true));
            case MOUNT -> {
                VehicleEntity v = p.getVehicle() instanceof VehicleEntity own ? own : RadioItem.lookEntity(p, VehicleEntity.class, 32);
                if (v == null) {
                    p.displayClientMessage(Component.translatable("message.masbw.radio.no_vehicle"), true);
                    return 0;
                }
                int seats = v.getMaxPassengers() - v.getPassengers().size(), sent = 0;
                for (SoldierEntity s : to) {
                    if (s.getVehicle() == v || sent >= seats) continue;
                    if (s.isPassenger()) s.orderDismount();
                    s.orderBoard(v);
                    sent++;
                }
                if (sent == 0) p.displayClientMessage(Component.translatable("message.masbw.trupp.no_seat"), true);
                return sent;
            }
            case DISMOUNT -> to.forEach(SoldierEntity::orderDismount);
            case TRUPP -> to.forEach(s -> s.setInTrupp(!s.inTrupp()));
        }
        return to.size();
    }
}
