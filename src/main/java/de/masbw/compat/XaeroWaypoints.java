package de.masbw.compat;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;

/**
 * Wegpunkte für Xaero's Minimap, ohne in Xaero einzugreifen: ein anklickbarer Link im Chat, wie ihn Xaero selbst beim
 * Teilen von Wegpunkten benutzt. Ein Klick öffnet Xaeros eigenes Fenster „Wegpunkt hinzufügen“, schon ausgefüllt; der
 * Spieler bestätigt dort (oder nicht). Angeboten für die Basis, Außenposten, entdeckte Stützpunkte und Lager und das
 * Ziel eines angenommenen Auftrags. Ohne Xaero's Minimap passiert nichts.
 */
public final class XaeroWaypoints {
    private XaeroWaypoints() {}

    /** Xaeros Farbnummern (wie die Chat-Farben). */
    public static final int BLUE = 9, GREEN = 10, RED = 12, GOLD = 6, YELLOW = 14, AQUA = 11, GRAY = 7, DARK_RED = 4;

    public static boolean present() {
        return ModList.get().isLoaded("xaerominimap");
    }

    /** Der Befehl, den Xaero beim Klick abfängt (Name ohne Doppelpunkte, Kürzel bis 2 Zeichen). */
    public static String command(String name, String initials, int x, int y, int z, int color) {
        String n = name.replace(':', ' ').trim();
        String i = initials.replace(':', ' ').trim();
        if (i.length() > 2) i = i.substring(0, 2);
        return "/xaero_waypoint_add:" + n + ":" + i + ":" + x + ":" + y + ":" + z + ":" + color + ":false:0:Internal-overworld-waypoints";
    }

    /** Bietet dem Spieler im Chat einen Wegpunkt an: „[Wegpunkt in Xaero]“ hinter dem Namen. */
    public static void offer(ServerPlayer p, Component what, BlockPos at, String initials, int color) {
        if (!present() || !de.masbw.Config.XAERO_WAYPOINTS.get()) return;
        String cmd = command(what.getString(), initials, at.getX(), at.getY(), at.getZ(), color);
        Component link = Component.translatable("message.masbw.xaero.link").withStyle(s -> s.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("message.masbw.xaero.hover"))));
        p.sendSystemMessage(Component.translatable("message.masbw.xaero.offer", what.copy().withStyle(ChatFormatting.GRAY), link)
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
