package de.masbw.soldier;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import de.masbw.world.Viertel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Viertel säubern lassen: Auf der Militärkarte schickt der Kommandeur seinen Trupp ohne sich in ein Stadtviertel. Der
 * Trupp zieht ab (verschwindet aus der Welt, steht in der Personalakte als „im Einsatz“), marschiert hin, räumt auf und
 * kommt zurück: Das Viertel ist gesäubert, die Abschüsse gehen als Erfahrung an die Soldaten, und wer Pech hat, kommt
 * verwundet ins Lazarett. Gerechnet wird, nicht gekämpft: Draußen ist das Land nicht geladen.
 * <ul>
 *     <li>Marsch: {@link #SPEED} Blöcke je Sekunde hin und zurück (je höchstens {@link #MAX_MARCH} Sekunden).</li>
 *     <li>Kampf: die nötigen Abschüsse ({@link Config#DISTRICT_KILLS}), jeder Soldat schafft {@link #KILLS_PER_SECOND}
 *     je Sekunde, je Rang 15 % mehr.</li>
 *     <li>Verwundung: je Soldat {@link #WOUND_CHANCE}, je Rang 3 Punkte und je Rüstungspunkt 1 Punkt weniger, mindestens 3 %.</li>
 * </ul>
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class Einsatz extends SavedData {
    private static final String NAME = "masbw_einsatz";
    public static final double SPEED = 4.0;
    public static final int MAX_MARCH = 300;
    public static final double KILLS_PER_SECOND = 0.1;
    public static final double WOUND_CHANCE = 0.15;

    static final class Mission {
        UUID owner;
        int cx, cz;
        long start, march, cleared, back;
        double rate;
        /** Zurückgerufen: kein Viertel gesäubert, nur die Abschüsse bis dahin ({@link #kills}). */
        boolean done, recalled;
        int kills = -1;
        final List<CompoundTag> soldiers = new ArrayList<>();

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putUUID("Owner", owner);
            t.putInt("Cx", cx);
            t.putInt("Cz", cz);
            t.putLong("Cleared", cleared);
            t.putLong("Back", back);
            t.putBoolean("Done", done);
            t.putLong("Start", start);
            t.putLong("March", march);
            t.putDouble("Rate", rate);
            t.putBoolean("Recalled", recalled);
            t.putInt("Kills", kills);
            ListTag l = new ListTag();
            l.addAll(soldiers);
            t.put("Soldiers", l);
            return t;
        }

        static Mission load(CompoundTag t) {
            Mission m = new Mission();
            m.owner = t.getUUID("Owner");
            m.cx = t.getInt("Cx");
            m.cz = t.getInt("Cz");
            m.cleared = t.getLong("Cleared");
            m.back = t.getLong("Back");
            m.done = t.getBoolean("Done");
            m.start = t.getLong("Start");
            m.march = t.getLong("March");
            m.rate = t.getDouble("Rate");
            m.recalled = t.getBoolean("Recalled");
            m.kills = t.contains("Kills") ? t.getInt("Kills") : -1;
            for (Tag x : t.getList("Soldiers", Tag.TAG_COMPOUND)) m.soldiers.add((CompoundTag) x);
            return m;
        }

        boolean holds(UUID id) {
            for (CompoundTag s : soldiers) if (s.hasUUID("UUID") && s.getUUID("UUID").equals(id)) return true;
            return false;
        }
    }

    private final List<Mission> missions = new ArrayList<>();

    public static Einsatz get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Einsatz::load, Einsatz::new, NAME);
    }

    static Einsatz load(CompoundTag t) {
        Einsatz e = new Einsatz();
        for (Tag x : t.getList("Missions", Tag.TAG_COMPOUND)) e.missions.add(Mission.load((CompoundTag) x));
        return e;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        ListTag l = new ListTag();
        for (Mission m : missions) l.add(m.save());
        t.put("Missions", l);
        return t;
    }

    /** Ist dieser Soldat gerade im Einsatz (dann steht er nicht in der Welt)? */
    public static boolean holds(ServerLevel sl, UUID id) {
        for (Mission m : get(sl).missions) if (m.holds(id)) return true;
        return false;
    }

    /** Sekunden, bis der Trupp dieses Kommandeurs aus diesem Viertel zurück ist; -1: keiner dort. */
    public static int secondsLeft(ServerLevel sl, UUID owner, int cx, int cz) {
        for (Mission m : get(sl).missions)
            if (m.owner.equals(owner) && m.cx == cx && m.cz == cz) return (int) Math.max(0, (m.back - sl.getGameTime()) / 20);
        return -1;
    }

    /** Sekunden, bis dieser Soldat zurück ist; -1: nicht im Einsatz. */
    public static int secondsLeft(ServerLevel sl, UUID soldier) {
        for (Mission m : get(sl).missions) if (m.holds(soldier)) return (int) Math.max(0, (m.back - sl.getGameTime()) / 20);
        return -1;
    }

    /**
     * Schickt den Trupp des Spielers in das Viertel an x/z. Gibt den Grund zurück, warum nicht (Übersetzungsschlüssel),
     * oder null, wenn er unterwegs ist.
     */
    @Nullable
    public static String start(ServerPlayer p, int x, int z) {
        ServerLevel sl = p.serverLevel();
        if (!Config.DISTRICTS.get() || sl.dimension() != Level.OVERWORLD) return "message.masbw.einsatz.off";
        int cx = Viertel.cellX(x), cz = Viertel.cellZ(z);
        if (!Viertel.city(sl, cx, cz)) return "message.masbw.einsatz.no_city";
        if (secondsLeft(sl, p.getUUID(), cx, cz) >= 0) return recall(p, cx, cz);
        if (Viertel.state(sl, x, z) == Viertel.State.CLEARED) return "message.masbw.einsatz.cleared";
        List<SoldierEntity> trupp = SoldierEntity.trupp(p).stream().filter(s -> !s.onPost() && s.regular()).toList();
        if (trupp.isEmpty()) return "message.masbw.einsatz.no_trupp";
        Vec3 target = new Vec3(cx * Viertel.SIZE + Viertel.SIZE / 2.0, 0, cz * Viertel.SIZE + Viertel.SIZE / 2.0);
        Vec3 from = p.position();
        double march = Math.min(MAX_MARCH, Math.hypot(target.x - from.x, target.z - from.z) / SPEED);
        double rate = 0;
        for (SoldierEntity s : trupp) rate += KILLS_PER_SECOND * (1 + 0.15 * s.rank());
        double fight = Config.DISTRICT_KILLS.get() / rate;
        Mission m = new Mission();
        m.owner = p.getUUID();
        m.cx = cx;
        m.cz = cz;
        long now = sl.getGameTime();
        m.start = now;
        m.march = Math.round(march * 20);
        m.rate = rate;
        m.cleared = now + Math.round((march + fight) * 20);
        m.back = m.cleared + Math.round(march * 20);
        Einsatz e = get(sl);
        e.missions.add(m);
        for (SoldierEntity s : trupp) {
            if (s.isPassenger()) s.stopRiding();
            s.setWounded(false);
            s.setTarget(null);
            Personal.report(s, Personal.EINSATZ);
            CompoundTag nbt = new CompoundTag();
            if (!s.save(nbt)) continue;
            m.soldiers.add(nbt);
            s.discard();
        }
        e.setDirty();
        p.sendSystemMessage(Component.translatable("message.masbw.einsatz.start", m.soldiers.size(), Viertel.name(sl, cx, cz),
                (m.back - now + 1199) / 1200));
        return null;
    }

    /**
     * Zurückrufen: Der Trupp kehrt um (so lange zurück, wie er schon unterwegs ist, höchstens den ganzen Marsch). Das
     * Viertel bleibt, wie es ist; die Abschüsse bis dahin zählen als Erfahrung. Gibt den Grund zurück, warum nicht, oder
     * eine Bestätigung (beides als Übersetzungsschlüssel für die Meldung über der Leiste).
     */
    public static String recall(ServerPlayer p, int cx, int cz) {
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        for (Mission m : get(sl).missions) {
            if (!m.owner.equals(p.getUUID()) || m.cx != cx || m.cz != cz) continue;
            if (m.done || m.recalled) return "message.masbw.einsatz.on_way_back";
            long elapsed = now - m.start;
            m.recalled = true;
            m.kills = (int) Math.min(Config.DISTRICT_KILLS.get() - 1, Math.max(0, (elapsed - m.march) / 20.0 * m.rate));
            m.cleared = Long.MAX_VALUE;
            m.back = now + Math.min(elapsed, m.march);
            get(sl).setDirty();
            p.sendSystemMessage(Component.translatable("message.masbw.einsatz.recalled", Viertel.name(sl, cx, cz), (m.back - now + 1199) / 1200));
            return "message.masbw.einsatz.recall_ok";
        }
        return "message.masbw.einsatz.already";
    }

    /** Wird der Trupp in diesem Viertel gerade zurückgerufen (oder ist schon auf dem Rückweg)? */
    public static boolean returning(ServerLevel sl, UUID owner, int cx, int cz) {
        for (Mission m : get(sl).missions) if (m.owner.equals(owner) && m.cx == cx && m.cz == cz) return m.done || m.recalled;
        return false;
    }

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END || !(ev.level instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD
                || sl.getGameTime() % 20 != 7) return;
        update(sl);
    }

    /** Viertel säubern, wenn der Kampf vorbei ist; zurückholen, wenn der Marsch vorbei ist. Öffentlich für Tests. */
    public static void update(ServerLevel sl) {
        Einsatz e = get(sl);
        if (e.missions.isEmpty()) return;
        long now = sl.getGameTime();
        for (var it = e.missions.iterator(); it.hasNext(); ) {
            Mission m = it.next();
            ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(m.owner);
            if (!m.done && !m.recalled && now >= m.cleared) {
                m.done = true;
                Viertel.clear(sl, m.cx, m.cz);
                e.setDirty();
                if (owner != null) owner.sendSystemMessage(Component.translatable("message.masbw.einsatz.cleared_done",
                        Viertel.name(sl, m.cx, m.cz), Config.DISTRICT_DAYS.get()));
            }
            if (now < m.back) continue;
            Vec3 at = home(sl, m, owner);
            if (at == null || !sl.isLoaded(BlockPos.containing(at))) continue;
            if (comeBack(sl, m, at, owner)) {
                it.remove();
                e.setDirty();
            }
        }
    }

    /** Wohin der Trupp zurückkommt: Gefechtsstand, sonst zum Kommandeur, sonst bleibt er im Viertel. */
    @Nullable
    static Vec3 home(ServerLevel sl, Mission m, @Nullable ServerPlayer owner) {
        BlockPos hq = Lazarett.hq(sl);
        if (hq != null) return Lazarett.free(sl, hq);
        if (owner != null && owner.level() == sl) return Lazarett.free(sl, owner.blockPosition());
        int x = m.cx * Viertel.SIZE + Viertel.SIZE / 2, z = m.cz * Viertel.SIZE + Viertel.SIZE / 2;
        if (!sl.isLoaded(new BlockPos(x, 0, z))) return null;
        return Lazarett.free(sl, new BlockPos(x, sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z));
    }

    /** Alle zurück in die Welt: Erfahrung verteilen, wer Pech hat, ins Lazarett. */
    static boolean comeBack(ServerLevel sl, Mission m, Vec3 at, @Nullable ServerPlayer owner) {
        int n = m.soldiers.size(), kills = m.recalled ? Math.max(0, m.kills) : Config.DISTRICT_KILLS.get(), wounded = 0;
        // wer kaum gekämpft hat, wird kaum verwundet
        double fought = (double) kills / Config.DISTRICT_KILLS.get();
        RandomSource r = sl.getRandom();
        for (int i = 0; i < n; i++) {
            CompoundTag nbt = m.soldiers.get(i);
            Entity back = EntityType.loadEntityRecursive(nbt, sl, en -> {
                en.moveTo(at.x, at.y, at.z, en.getYRot(), 0f);
                return en;
            });
            if (!(back instanceof SoldierEntity s)) continue;
            if (sl.getEntity(s.getUUID()) != null) s.setUUID(UUID.randomUUID()); // sollte nie vorkommen
            s.setInTrupp(false);
            s.orderHold(at);
            sl.addFreshEntity(s);
            int share = kills / n + (i < kills % n ? 1 : 0);
            for (int k = 0; k < share; k++) s.addKill();
            s.gainXp(share);
            double chance = Math.max(0.03, WOUND_CHANCE - 0.03 * s.rank() - 0.01 * armor(s)) * fought;
            if (r.nextDouble() < chance && Lazarett.admit(s)) wounded++;
            else s.report();
        }
        if (owner != null) owner.sendSystemMessage(Component.translatable(m.recalled ? "message.masbw.einsatz.back_recalled"
                : wounded > 0 ? "message.masbw.einsatz.back_wounded" : "message.masbw.einsatz.back", n, Viertel.name(sl, m.cx, m.cz), kills, wounded));
        return true;
    }

    /** Rüstungspunkte aus dem, was er trägt (die Werte des Lebewesens stehen erst nach dem ersten Tick). */
    static int armor(SoldierEntity s) {
        int a = 0;
        for (var slot : net.minecraft.world.entity.EquipmentSlot.values())
            if (slot.getType() == net.minecraft.world.entity.EquipmentSlot.Type.ARMOR && s.getItemBySlot(slot).getItem() instanceof net.minecraft.world.item.ArmorItem ai)
                a += ai.getDefense();
        return a;
    }

    /** Für Tests: der Einsatz dieses Kommandeurs ist sofort vorbei. */
    public static void finishNow(ServerLevel sl, UUID owner) {
        for (Mission m : get(sl).missions)
            if (m.owner.equals(owner)) {
                m.cleared = sl.getGameTime();
                m.back = sl.getGameTime();
            }
    }
}
