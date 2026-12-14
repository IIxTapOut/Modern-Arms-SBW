package de.masbw.soldier;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import de.masbw.fob.FobManager;
import de.masbw.fob.FobPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Feste Soldaten sterben nicht. Ein angeworbener Soldat (nicht die Besatzung von Außenposten, Stellungen oder Aufträgen),
 * der tödlich getroffen wird, kommt ins Lazarett: Er verschwindet mit allem, was er hat (Name, Rolle, Ausrüstung,
 * Erfahrung), und ist nach einer Weile wieder einsatzbereit.
 * <ul>
 *     <li>Mit Sanitätsstation: nach 3 Minuten in der Sanitätsstation.</li>
 *     <li>Mit Basis ohne Sanitätsstation: nach 10 Minuten im Gefechtsstand.</li>
 *     <li>Ohne Basis: nach 10 Minuten bei seinem Kommandeur (sobald der in der Welt ist).</li>
 * </ul>
 * Er wartet dort mit vollem Leben auf Befehle (nicht mehr im Trupp). Solange er im Lazarett liegt, zählt er weiter zum
 * Soldatenlimit. Abschaltbar ({@link Config#SOLDIERS_SURVIVE}): dann fallen Soldaten wie bisher.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class Lazarett extends SavedData {
    private static final String NAME = "masbw_lazarett";
    public static final int WITH_STATION = 3 * 60 * 20, WITHOUT = 10 * 60 * 20;

    /** Ein Verwundeter: wem er gehört, wann er wieder fit ist, er selbst (gespeichert). */
    public static final class Patient {
        public UUID owner;
        public long ready;
        public CompoundTag entity;
        public String name = "";

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putUUID("Owner", owner);
            t.putLong("Ready", ready);
            t.put("Entity", entity);
            t.putString("Name", name);
            return t;
        }

        static Patient load(CompoundTag t) {
            Patient p = new Patient();
            p.owner = t.getUUID("Owner");
            p.ready = t.getLong("Ready");
            p.entity = t.getCompound("Entity");
            p.name = t.getString("Name");
            return p;
        }
    }

    public final List<Patient> patients = new ArrayList<>();

    public static Lazarett get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Lazarett::load, Lazarett::new, NAME);
    }

    static Lazarett load(CompoundTag t) {
        Lazarett l = new Lazarett();
        for (Tag e : t.getList("Patients", Tag.TAG_COMPOUND)) l.patients.add(Patient.load((CompoundTag) e));
        return l;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        ListTag l = new ListTag();
        for (Patient p : patients) l.add(p.save());
        t.put("Patients", l);
        return t;
    }

    /** Wie viele Soldaten dieses Spielers gerade im Lazarett liegen (zählt zum Soldatenlimit). */
    public static int count(ServerLevel level, UUID owner) {
        int n = 0;
        for (Patient p : get(level).patients) if (p.owner.equals(owner)) n++;
        return n;
    }

    /** Gilt die Regel für diesen Soldaten? Nur angeworbene (mit Kommandeur, keine Besatzung). */
    public static boolean applies(SoldierEntity s) {
        return Config.SOLDIERS_SURVIVE.get() && s.getOwnerUUID() != null && s.garrison() == 0;
    }

    /**
     * Statt zu fallen: ins Lazarett. Gibt true zurück, wenn der Soldat übernommen wurde (dann ist er schon aus der Welt).
     */
    public static boolean admit(SoldierEntity s) {
        if (!(s.level() instanceof ServerLevel sl) || !applies(s)) return false;
        s.setHealth(s.getMaxHealth());
        s.setWounded(false);
        s.setTarget(null);
        if (s.isPassenger()) s.stopRiding();
        CompoundTag nbt = new CompoundTag();
        if (!s.save(nbt)) return false; // speichert mit Typ-Id
        Patient p = new Patient();
        p.owner = s.getOwnerUUID();
        p.entity = nbt;
        p.name = s.getDisplayName().getString();
        p.ready = sl.getGameTime() + (station(sl) != null ? WITH_STATION : WITHOUT);
        Lazarett l = get(sl);
        l.patients.add(p);
        Personal.report(s, Personal.LAZARETT);
        l.setDirty();
        ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(p.owner);
        if (owner != null)
            owner.sendSystemMessage(Component.translatable(station(sl) != null ? "message.masbw.lazarett.admitted_station"
                    : FobManager.data(sl).founded ? "message.masbw.lazarett.admitted_hq" : "message.masbw.lazarett.admitted",
                    s.getDisplayName(), (p.ready - sl.getGameTime()) / 1200));
        s.discard();
        return true;
    }

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) return;
        if (sl.getGameTime() % 20 != 3) return;
        release(sl);
    }

    /** Wer fit ist und dessen Ziel geladen ist, kommt zurück in die Welt. */
    public static void release(ServerLevel sl) {
        Lazarett l = get(sl);
        if (l.patients.isEmpty()) return;
        for (var it = l.patients.iterator(); it.hasNext(); ) {
            Patient p = it.next();
            if (sl.getGameTime() < p.ready) continue;
            Vec3 at = where(sl, p);
            if (at == null || !sl.isLoaded(BlockPos.containing(at))) continue;
            Entity back = EntityType.loadEntityRecursive(p.entity, sl, en -> {
                en.moveTo(at.x, at.y, at.z, en.getYRot(), 0f);
                return en;
            });
            it.remove();
            l.setDirty();
            if (!(back instanceof SoldierEntity s)) continue;
            s.setHealth(s.getMaxHealth());
            s.setInTrupp(false);
            s.orderHold(at);
            if (sl.getEntity(s.getUUID()) != null) s.setUUID(UUID.randomUUID()); // sollte nie vorkommen
            sl.addFreshEntity(s);
            ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(p.owner);
            if (owner != null)
                owner.sendSystemMessage(Component.translatable(station(sl) != null ? "message.masbw.lazarett.back_station"
                        : FobManager.data(sl).founded ? "message.masbw.lazarett.back_hq" : "message.masbw.lazarett.back", s.getDisplayName()));
        }
    }

    /** Die Sanitätsstation (Mitte ihres Krankensaals), falls gebaut. */
    @Nullable
    static BlockPos station(ServerLevel sl) {
        if (!FobManager.data(sl).founded || !FobManager.stages(sl).contains("medical_1")) return null;
        int[] r = FobPlan.get(sl.getServer()).plots.get("medical");
        return r == null ? null : FobManager.world(sl, (r[0] + r[2]) / 2, 0, (r[1] + r[3]) / 2);
    }

    /** Der Gefechtsstand (Mitte des Gebäudes). */
    @Nullable
    static BlockPos hq(ServerLevel sl) {
        if (!FobManager.data(sl).founded) return null;
        int[] r = FobPlan.get(sl.getServer()).plots.get("hq");
        return r == null ? null : FobManager.world(sl, (r[0] + r[2]) / 2, 0, (r[1] + r[3]) / 2);
    }

    /** Wo er wieder auftaucht: Sanitätsstation, sonst Gefechtsstand, sonst beim Kommandeur; null: noch nicht möglich. */
    @Nullable
    static Vec3 where(ServerLevel sl, Patient p) {
        BlockPos b = station(sl);
        if (b == null) b = hq(sl);
        if (b != null) return free(sl, b);
        ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(p.owner);
        if (owner == null || owner.level() != sl) return null;
        return free(sl, owner.blockPosition());
    }

    /** Ein freier Platz (zwei Blöcke Luft über festem Boden) nahe b, sonst b selbst. */
    static Vec3 free(ServerLevel sl, BlockPos b) {
        for (int r = 0; r <= 6; r++)
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    for (int dy = -2; dy <= 3; dy++) {
                        BlockPos c = b.offset(dx, dy, dz);
                        if (sl.getBlockState(c).isAir() && sl.getBlockState(c.above()).isAir()
                                && sl.getBlockState(c.below()).isFaceSturdy(sl, c.below(), net.minecraft.core.Direction.UP))
                            return Vec3.atBottomCenterOf(c);
                    }
                }
        return Vec3.atBottomCenterOf(b);
    }
}
