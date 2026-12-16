package de.masbw.net;

import de.masbw.MaSbw;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Der Netzwerkkanal des Addons auf Forge 1.20.1. Jede Nachricht reist in einem Umschlag (ihre Nummer, dann sie selbst);
 * registriert wird wie in NeoForge: {@code playToServer(TYPE, CODEC, (msg, ctx) -> ...)}.
 */
public final class Net {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(MaSbw.id("main"), () -> VERSION, VERSION::equals, VERSION::equals);

    /** Was ein Empfänger über die Nachricht weiß. */
    public interface Context {
        @Nullable
        Player player();

        void enqueueWork(Runnable r);
    }

    public interface Handler<T> {
        void handle(T msg, Context ctx);
    }

    private record Entry<T extends CustomPacketPayload>(CustomPacketPayload.Type<T> type, StreamCodec<? super FriendlyByteBuf, T> codec,
                                                         Handler<T> handler, boolean toServer) {}

    private static final List<Entry<?>> ENTRIES = new ArrayList<>();
    private static final Map<net.minecraft.resources.ResourceLocation, Integer> INDEX = new HashMap<>();

    /** Umschläge zum Server und zum Spieler. */
    private record ToServer(CustomPacketPayload payload) {}

    private record ToClient(CustomPacketPayload payload) {}

    private Net() {}

    public static <T extends CustomPacketPayload> void playToServer(CustomPacketPayload.Type<T> type, StreamCodec<? super FriendlyByteBuf, T> codec, Handler<T> h) {
        add(new Entry<>(type, codec, h, true));
    }

    public static <T extends CustomPacketPayload> void playToClient(CustomPacketPayload.Type<T> type, StreamCodec<? super FriendlyByteBuf, T> codec, Handler<T> h) {
        add(new Entry<>(type, codec, h, false));
    }

    private static void add(Entry<?> e) {
        INDEX.put(e.type().id(), ENTRIES.size());
        ENTRIES.add(e);
    }

    /** Nach dem Eintragen aller Nachrichten: die beiden Umschläge beim Forge-Kanal anmelden. */
    public static void register() {
        CHANNEL.registerMessage(0, ToServer.class, (m, b) -> write(m.payload(), b), b -> new ToServer(read(b)),
                (m, ctx) -> handle(m.payload(), ctx), Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, ToClient.class, (m, b) -> write(m.payload(), b), b -> new ToClient(read(b)),
                (m, ctx) -> handle(m.payload(), ctx), Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    @SuppressWarnings("unchecked")
    private static void write(CustomPacketPayload p, FriendlyByteBuf b) {
        int i = INDEX.get(p.type().id());
        b.writeVarInt(i);
        ((StreamCodec<FriendlyByteBuf, CustomPacketPayload>) ENTRIES.get(i).codec()).encode(b, p);
    }

    private static CustomPacketPayload read(FriendlyByteBuf b) {
        int i = b.readVarInt();
        return (CustomPacketPayload) ENTRIES.get(i).codec().decode(b);
    }

    @SuppressWarnings("unchecked")
    private static void handle(CustomPacketPayload p, Supplier<NetworkEvent.Context> sup) {
        NetworkEvent.Context c = sup.get();
        Entry<CustomPacketPayload> e = (Entry<CustomPacketPayload>) ENTRIES.get(INDEX.get(p.type().id()));
        Context ctx = new Context() {
            public Player player() {
                return c.getSender();
            }

            public void enqueueWork(Runnable r) {
                c.enqueueWork(r);
            }
        };
        e.handler().handle(p, ctx);
        c.setPacketHandled(true);
    }

    public static void sendToPlayer(ServerPlayer p, CustomPacketPayload msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new ToClient(msg));
    }

    public static void sendToServer(CustomPacketPayload msg) {
        // ohne Verbindung (Menü-Fotos im Hauptmenü) gibt es niemanden, dem man schreiben könnte
        if (net.minecraft.client.Minecraft.getInstance().getConnection() == null) return;
        CHANNEL.sendToServer(new ToServer(msg));
    }
}
