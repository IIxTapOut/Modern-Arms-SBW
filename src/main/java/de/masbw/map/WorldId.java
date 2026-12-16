package de.masbw.map;

import de.masbw.MaSbw;
import de.masbw.net.ByteBufCodecs;
import de.masbw.net.CustomPacketPayload;
import de.masbw.net.StreamCodec;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/**
 * Eine Kennung je Welt, einmal ausgewürfelt und im Spielstand gespeichert. Der Client legt seine Kartenkacheln unter
 * ihr ab: Zwei Welten mit demselben Ordnernamen (eine gelöschte und eine neue) teilen sich so keine Karte mehr.
 */
@Mod.EventBusSubscriber(modid = MaSbw.MODID)
public final class WorldId extends SavedData {
    private static final String NAME = "masbw_world_id";
    private String id = UUID.randomUUID().toString().substring(0, 8);

    public static String of(net.minecraft.server.MinecraftServer server) {
        WorldId w = server.overworld().getDataStorage().computeIfAbsent(WorldId::load, () -> {
            WorldId n = new WorldId();
            n.setDirty();
            return n;
        }, NAME);
        return w.id;
    }

    private static WorldId load(CompoundTag t) {
        WorldId w = new WorldId();
        if (!t.getString("id").isEmpty()) w.id = t.getString("id");
        return w;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putString("id", id);
        return t;
    }

    /** Server an Spieler: die Kennung dieser Welt. */
    public record Payload(String id) implements CustomPacketPayload {
        public static final Type<Payload> TYPE = new Type<>(MaSbw.id("world_id"));
        public static final StreamCodec<ByteBuf, Payload> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Payload::id, Payload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Vor allem anderen, was beim Anmelden Kartenkacheln schickt (Aufklärung, Stadtkarte). */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) de.masbw.net.Net.sendToPlayer(p, new Payload(of(p.server)));
    }
}
