package de.masbw.entity;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.MaSbw;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Team;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent;

import java.util.ArrayList;
import java.util.UUID;

/**
 * Die Söldner und die Fahrzeuge, in denen sie sitzen, stehen in einem eigenen Scoreboard-Team. So erkennt SBW sie als
 * Gegner: Die Geschütze der Basis (Laser- und Wellenturm, HPJ-11) schießen auf alles, was nicht im Team ihres Besitzers
 * ist und ein Team hat, und fangen die Geschosse solcher Gegner ab. Ein Fahrzeug, aus dem der letzte Söldner
 * ausgestiegen ist, verlässt das Team wieder (sonst würde die Basis auf ein erbeutetes Fahrzeug schießen).
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class MercTeam {
    public static final String NAME = "masbw_soeldner";

    private MercTeam() {}

    public static PlayerTeam team(Scoreboard sb) {
        PlayerTeam t = sb.getPlayerTeam(NAME);
        if (t == null) {
            t = sb.addPlayerTeam(NAME);
            t.setColor(ChatFormatting.DARK_RED);
            t.setAllowFriendlyFire(false);
            t.setNameTagVisibility(Team.Visibility.HIDE_FOR_OTHER_TEAMS);
        }
        return t;
    }

    /** Nimmt einen Söldner oder sein Fahrzeug ins Team auf. */
    public static void join(Entity e) {
        if (!(e.level() instanceof ServerLevel sl)) return;
        Scoreboard sb = sl.getScoreboard();
        PlayerTeam t = team(sb);
        if (sb.getPlayersTeam(e.getScoreboardName()) != t) sb.addPlayerToTeam(e.getScoreboardName(), t);
    }

    public static void leave(Entity e) {
        if (!(e.level() instanceof ServerLevel sl)) return;
        Scoreboard sb = sl.getScoreboard();
        PlayerTeam t = sb.getPlayerTeam(NAME);
        if (t != null && sb.getPlayersTeam(e.getScoreboardName()) == t) sb.removePlayerFromTeam(e.getScoreboardName(), t);
    }

    /** Ein Fahrzeug mit Söldnerbesatzung. */
    public static boolean crewed(VehicleEntity v) {
        for (Entity p : v.getPassengers()) if (p instanceof MercenaryEntity m && m.isAlive()) return true;
        return false;
    }

    /** Alle zwei Sekunden: Fahrzeuge ohne Söldner und Einträge, die es nicht mehr gibt, raus aus dem Team. */
    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (e.getServer().getTickCount() % 40 != 13) return;
        Scoreboard sb = e.getServer().getScoreboard();
        PlayerTeam t = sb.getPlayerTeam(NAME);
        if (t == null) return;
        for (String name : new ArrayList<>(t.getPlayers())) {
            Entity found = null;
            try {
                UUID id = UUID.fromString(name);
                for (ServerLevel l : e.getServer().getAllLevels()) {
                    found = l.getEntity(id);
                    if (found != null) break;
                }
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            boolean keep = found == null ? false : found instanceof MercenaryEntity m ? m.isAlive()
                    : found instanceof VehicleEntity v && crewed(v);
            // nicht geladen: der Eintrag bleibt, solange das Land nicht da ist (kommt mit ihm zurück)
            if (found == null) continue;
            if (!keep) sb.removePlayerFromTeam(name, t);
        }
    }
}
