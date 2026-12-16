package de.masbw.fob;

import de.masbw.MaSbw;
import de.masbw.net.ByteBufCodecs;
import de.masbw.net.CustomPacketPayload;
import de.masbw.net.StreamCodec;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Schnellreise: vom Lagetisch der Basis oder vom Funkgerät eines Außenpostens direkt zur Basis oder zu einem anderen
 * arbeitenden Außenposten. Kostet {@link #COST} MFE Strom der Basis (ohne Stromzählung umsonst); der Trupp kommt mit.
 * In einem Fahrzeug geht es nicht.
 */
public final class FastTravel {
    private FastTravel() {}

    public static final double COST = 40;
    /** So nah am Außenposten zählt man als dort. */
    public static final double AT_OUTPOST = 48;
    /** Ziel „Basis“. */
    public static final int BASE = -1;

    /** Spieler an Server: Ziele anfordern (dest = 0) oder reisen. */
    public record Go(int dest) implements CustomPacketPayload {
        public static final Type<Go> TYPE = new Type<>(MaSbw.id("travel_go"));
        public static final StreamCodec<ByteBuf, Go> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Go::dest, Go::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Open(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(MaSbw.id("travel_open"));
        public static final StreamCodec<ByteBuf, Open> CODEC = StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG, Open::data, Open::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Wo der Spieler gerade ist: an der Basis (BASE), an einem Außenposten (dessen Nummer) oder nirgends (0). */
    public static int where(ServerPlayer p) {
        ServerLevel ow = p.server.overworld();
        if (p.level() != ow) return 0;
        if (FobManager.data(ow).founded && FobPeace.inBase(ow, p.blockPosition())) return BASE;
        for (Outposts.Outpost o : Outposts.all(ow))
            if (o.works() && Vec3.atCenterOf(o.centre()).distanceTo(p.position()) < AT_OUTPOST) return o.id;
        return 0;
    }

    /** Wo man an der Basis ankommt: vor dem Gefechtsstand (auf dem Weg vor seiner Tür). */
    @Nullable
    public static Vec3 baseArrival(ServerLevel ow) {
        if (!FobManager.data(ow).founded) return null;
        FobPlan plan = FobPlan.get(ow.getServer());
        int[] hq = plan.plots.get("hq");
        if (hq == null) return null;
        BlockPos at = FobManager.world(ow, hq[0] - 3, 0, (hq[1] + hq[3]) / 2);
        at = ow.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
        return Vec3.atBottomCenterOf(at);
    }

    public static CompoundTag data(ServerPlayer p) {
        ServerLevel ow = p.server.overworld();
        CompoundTag t = new CompoundTag();
        int here = where(p);
        t.putInt("here", here);
        t.putInt("cost", FobFuel.needed() ? (int) COST : 0);
        t.putInt("stock", (int) FobFuel.stock(ow));
        ListTag l = new ListTag();
        Vec3 arrive = baseArrival(ow);
        if (arrive != null) {
            CompoundTag e = new CompoundTag();
            e.putInt("id", BASE);
            e.putString("name", "base");
            e.putInt("dist", (int) arrive.distanceTo(p.position()));
            l.add(e);
        }
        for (Outposts.Outpost o : Outposts.all(ow)) {
            if (!o.works()) continue;
            CompoundTag e = new CompoundTag();
            e.putInt("id", o.id);
            e.putString("name", o.label());
            e.putInt("dist", (int) OutpostPayloads.spawnAt(o).distanceTo(p.position()));
            l.add(e);
        }
        t.put("dests", l);
        return t;
    }

    public static void handle(ServerPlayer p, Go g) {
        if (g.dest() == 0) {
            if (where(p) == 0) {
                p.displayClientMessage(Component.translatable("message.masbw.travel.not_here").withStyle(ChatFormatting.RED), true);
                return;
            }
            de.masbw.net.Net.sendToPlayer(p, new Open(data(p)));
            return;
        }
        String r = travel(p, g.dest());
        p.displayClientMessage(Component.translatable("message.masbw.travel." + r).withStyle(r.equals("done") ? ChatFormatting.GREEN : ChatFormatting.RED), true);
    }

    /** Reist zum Ziel; gibt das Ergebnis zurück: done, not_here, same, gone, vehicle, no_power. Für die Tests öffentlich. */
    public static String travel(ServerPlayer p, int dest) {
        int here = where(p);
        if (here == 0) return "not_here";
        if (here == dest) return "same";
        if (p.isPassenger()) return "vehicle";
        ServerLevel ow = p.server.overworld();
        Vec3 to;
        float yaw = p.getYRot();
        if (dest == BASE) to = baseArrival(ow);
        else {
            Outposts.Outpost o = Outposts.byId(ow, dest);
            to = o != null && o.works() ? OutpostPayloads.spawnAt(o) : null;
            if (o != null) yaw = o.yaw(1, 0);
        }
        if (to == null) return "gone";
        if (FobFuel.needed()) {
            if (FobFuel.stock(ow) < COST) return "no_power";
            FobFuel.take(ow, COST);
        }
        ow.getChunk(BlockPos.containing(to));
        if (p.level() == ow) {
            p.teleportTo(to.x, to.y, to.z);
            p.setYRot(yaw);
            // Testspieler haben keine echte Verbindung, die den Sprung ausführt
            if (p instanceof net.minecraftforge.common.util.FakePlayer) p.moveTo(to.x, to.y, to.z, yaw, 0f);
        } else p.teleportTo(ow, to.x, to.y, to.z, yaw, 0f);
        p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.4f, 1.4f);
        return "done";
    }
}
