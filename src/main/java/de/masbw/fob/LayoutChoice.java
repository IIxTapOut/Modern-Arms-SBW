package de.masbw.fob;

import de.masbw.MaSbw;
import de.masbw.net.ByteBufCodecs;
import de.masbw.net.CustomPacketPayload;
import de.masbw.net.StreamCodec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Vor dem ersten Vermessen fragt der Basisplaner, welche Basis es werden soll: die große (mit Flugfeld, Silo,
 * Schießstand, Raffinerie und Fabrik) oder die kleine, kompakte. Die Wahl gilt, bis die Basis gegründet ist; Schleichen +
 * Rechtsklick bricht ab und fragt beim nächsten Mal wieder.
 */
public final class LayoutChoice {
    private LayoutChoice() {}

    /** Wer in dieser Sitzung schon gewählt hat (bis zum Abbrechen). */
    private static final Set<UUID> CHOSEN = new HashSet<>();

    /** Server an Spieler: die Auswahl öffnen (mit dem bisher gewählten Grundriss). */
    public record Open(String current) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(MaSbw.id("fob_layout_open"));
        public static final StreamCodec<ByteBuf, Open> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Open::current, Open::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Spieler an Server: diese Basis soll es werden. */
    public record Choose(String layout) implements CustomPacketPayload {
        public static final Type<Choose> TYPE = new Type<>(MaSbw.id("fob_layout_choose"));
        public static final StreamCodec<ByteBuf, Choose> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Choose::layout, Choose::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Ob der Spieler erst wählen muss (fragt dann gleich). */
    static boolean ask(ServerPlayer p) {
        if (CHOSEN.contains(p.getUUID())) return false;
        de.masbw.net.Net.sendToPlayer(p, new Open(FobManager.data(p.serverLevel()).layout));
        return true;
    }

    static void forget(ServerPlayer p) {
        CHOSEN.remove(p.getUUID());
    }

    public static void handle(ServerPlayer p, Choose c) {
        FobManager.Data d = FobManager.data(p.serverLevel());
        if (d.founded || d.job != null) return;
        String layout = FobPlan.KLEIN.equals(c.layout()) ? FobPlan.KLEIN : FobPlan.GROSS;
        if (!layout.equals(d.layout)) {
            FobManager.setLayout(p.serverLevel(), layout);
        }
        CHOSEN.add(p.getUUID());
        p.displayClientMessage(Component.translatable("message.masbw.fob.layout." + layout), false);
        FobManager.plannerUsed(p, false);
    }
}
