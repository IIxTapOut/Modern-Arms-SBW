package de.masbw.soldier;

import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import de.masbw.net.ByteBufCodecs;
import de.masbw.net.CustomPacketPayload;
import de.masbw.net.StreamCodec;
import io.netty.buffer.ByteBuf;
import de.masbw.fob.FobManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Die Personalakte: was über jeden festen Soldaten bekannt ist, auch wenn er gerade weit weg in nicht geladenem Land
 * steht. Jeder Soldat meldet sich alle fünf Sekunden (Name, Rolle, Erfahrung, Abschüsse, Leben, Rüstung, Ort, Auftrag);
 * wer endgültig fällt, wird gestrichen. Im Lazarett steht er mit der Zeit, bis er wieder fit ist. Der Lagetisch zeigt
 * die Akte im Reiter „Personal“; dort lässt er sich umbenennen und in den Trupp holen oder entlassen.
 */
public final class Personal extends SavedData {
    private static final String NAME = "masbw_personal";
    /** Alle so viele Ticks meldet ein Soldat seinen Stand. */
    public static final int REPORT = 100;

    /** Auftrag eines Soldaten in der Akte. */
    public static final int FOLLOW = 0, HOLD = 1, POST = 2, TRUPP = 3, LAZARETT = 4, AWAY = 5, EINSATZ = 6;

    private final Map<UUID, CompoundTag> entries = new HashMap<>();

    public static Personal get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Personal::load, Personal::new, NAME);
    }

    static Personal load(CompoundTag t) {
        Personal p = new Personal();
        for (Tag x : t.getList("Soldiers", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            p.entries.put(c.getUUID("Id"), c);
        }
        return p;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        ListTag l = new ListTag();
        l.addAll(entries.values());
        t.put("Soldiers", l);
        return t;
    }

    /** Ein Soldat meldet sich (beim Anwerben, alle fünf Sekunden und beim Gang ins Lazarett). */
    public static void report(SoldierEntity s, int order) {
        if (!(s.level() instanceof ServerLevel sl) || s.getOwnerUUID() == null || !s.regular()) return;
        // ein Name, der vergeben wurde, während er weg war
        CompoundTag before = get(sl).entries.get(s.getUUID());
        if (before != null && before.contains("Rename")) s.rename(before.getString("Rename"));
        CompoundTag c = new CompoundTag();
        c.putUUID("Id", s.getUUID());
        c.putUUID("Owner", s.getOwnerUUID());
        // als Text-Komponente, damit Ränge in der Sprache des Spielers erscheinen
        c.putString("Name", Component.Serializer.toJson(s.getDisplayName()));
        c.putInt("Role", s.role().ordinal());
        c.putInt("Xp", s.xp());
        c.putInt("Kills", s.kills());
        c.putFloat("Health", s.getHealth());
        c.putFloat("Max", s.getMaxHealth());
        c.putInt("Armor", s.getArmorValue());
        c.putInt("Order", order);
        c.putLong("Pos", s.blockPosition().asLong());
        c.putString("Dim", sl.dimension().location().toString());
        c.putLong("Seen", sl.getGameTime());
        Personal p = get(sl);
        p.entries.put(s.getUUID(), c);
        p.setDirty();
    }

    /**
     * Wie viele feste Soldaten dieser Kommandeur hat: die geladenen, die im Lazarett und im Einsatz, und die aus der Akte,
     * die gerade in nicht geladenem Land stehen (die zählen sonst nicht und man könnte über das Limit anwerben).
     */
    public static int count(ServerPlayer owner) {
        ServerLevel sl = owner.serverLevel();
        java.util.Set<UUID> ids = new java.util.HashSet<>();
        for (SoldierEntity s : SoldierEntity.squad(owner)) ids.add(s.getUUID());
        for (CompoundTag c : get(sl).entries.values()) if (c.getUUID("Owner").equals(owner.getUUID())) ids.add(c.getUUID("Id"));
        int extra = 0;
        for (Lazarett.Patient pt : Lazarett.get(sl).patients)
            if (pt.owner.equals(owner.getUUID()) && !(pt.entity.hasUUID("UUID") && ids.contains(pt.entity.getUUID("UUID")))) extra++;
        return ids.size() + extra;
    }

    /** Endgültig gefallen oder entlassen: aus der Akte. */
    public static void strike(ServerLevel sl, UUID id) {
        Personal p = get(sl);
        if (p.entries.remove(id) != null) p.setDirty();
    }

    /** Für den Lagetisch: die Soldaten dieses Kommandeurs, mit Lazarett-Restzeit und ob sie gerade da (geladen) sind. */
    public static ListTag menu(ServerPlayer owner) {
        BlockPos table = owner.blockPosition();
        ServerLevel sl = owner.serverLevel();
        long now = sl.getGameTime();
        Map<UUID, Long> hospital = new HashMap<>();
        for (Lazarett.Patient pt : Lazarett.get(sl).patients)
            if (pt.owner.equals(owner.getUUID()) && pt.entity.hasUUID("UUID")) hospital.put(pt.entity.getUUID("UUID"), pt.ready);
        ListTag out = new ListTag();
        for (CompoundTag c : get(sl).entries.values()) {
            if (!c.getUUID("Owner").equals(owner.getUUID())) continue;
            CompoundTag r = c.copy();
            UUID id = c.getUUID("Id");
            Entity e = sl.getEntity(id);
            r.putBoolean("Here", e instanceof SoldierEntity se && se.isAlive());
            if (hospital.containsKey(id)) {
                r.putInt("Order", LAZARETT);
                r.putInt("Left", (int) Math.max(0, (hospital.get(id) - now) / 20));
            } else {
                int away = Einsatz.secondsLeft(sl, id);
                if (away >= 0) {
                    r.putInt("Order", EINSATZ);
                    r.putInt("Left", away);
                }
            }
            BlockPos at = BlockPos.of(c.getLong("Pos"));
            r.putInt("Dist", (int) Math.sqrt(at.distSqr(table)));
            r.putBoolean("Base", de.masbw.fob.FobPeace.inBase(sl, at));
            out.add(r);
        }
        return out;
    }

    /** Vom Lagetisch: umbenennen (action 0, mit Text) oder in den Trupp holen / entlassen (action 1). */
    public record Action(BlockPos table, UUID id, int action, String text) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(MaSbw.id("personal_action"));
        public static final StreamCodec<ByteBuf, Action> CODEC = StreamCodec.composite(
                ByteBufCodecs.BLOCK_POS, Action::table, ByteBufCodecs.STRING_UTF8, a -> a.id.toString(), ByteBufCodecs.VAR_INT, Action::action,
                ByteBufCodecs.STRING_UTF8, Action::text, (tb, id, a, t) -> new Action(tb, UUID.fromString(id), a, t));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void handle(ServerPlayer p, Action a) {
        ServerLevel sl = p.serverLevel();
        if (p.distanceToSqr(a.table().getCenter()) > 8 * 8) return;
        act(p, a);
        FobManager.openMenu(p, a.table());
    }

    /** Die Handlung selbst (ohne Lagetisch; für Tests öffentlich). */
    public static void act(ServerPlayer p, Action a) {
        ServerLevel sl = p.serverLevel();
        if (!(sl.getEntity(a.id()) instanceof SoldierEntity s) || !p.getUUID().equals(s.getOwnerUUID())) {
            CompoundTag c = get(sl).entries.get(a.id());
            if (a.action() == 0 && c != null && c.getUUID("Owner").equals(p.getUUID())) {
                // nicht da: den Namen merken, er gilt bei seiner nächsten Meldung
                String name = a.text().strip();
                if (name.length() > 32) name = name.substring(0, 32);
                c.putString("Rename", name);
                if (!name.isEmpty()) c.putString("Name", Component.Serializer.toJson(Component.literal(name)));
                get(sl).setDirty();
                p.displayClientMessage(Component.translatable("message.masbw.personal.rename_later"), true);
                return;
            }
            p.displayClientMessage(Component.translatable("message.masbw.personal.away"), true);
            return;
        }
        CompoundTag pending = get(sl).entries.get(s.getUUID());
        if (pending != null) pending.remove("Rename");                  // was jetzt kommt, gilt
        if (a.action() == 0) {
            String name = a.text().strip();
            if (name.length() > 32) name = name.substring(0, 32);
            s.rename(name);
        } else if (a.action() == 1 && !s.onPost()) {
            s.setInTrupp(!s.inTrupp());
            p.displayClientMessage(Component.translatable(s.inTrupp() ? "message.masbw.trupp.joined" : "message.masbw.trupp.left",
                    s.getDisplayName(), SoldierEntity.trupp(p).size()), true);
        }
        s.report();
    }
}
