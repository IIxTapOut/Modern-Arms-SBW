package de.masbw.fob;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.ShootParameters;
import com.atsuishio.superbwarfare.entity.vehicle.base.AutoAimableEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.MaSbw;
import de.masbw.combat.SbwGuns;
import de.masbw.entity.MercTeam;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Die festen Verteidigungsanlagen der Basis, am Lagetisch gebaut. Alles ohne Science-Fiction:
 * <ul>
 *     <li><b>MG-Stellungen</b>: je ein MG-Schütze der Basis im MG-Nest vor dem Zaun, im Torbunker oder auf einer
 *     Plattform (eigene Wache, zählt nicht zum Limit), schießt auf Söldner und Monster; ein Gefallener wird nach einer
 *     ruhigen Weile ersetzt.</li>
 *     <li><b>Nahbereichsschutz und Flugabwehr</b>: SBW-HPJ-11 (30-mm-Gatling mit Radar), zielt selbst (SBW-Turm-KI),
 *     holt Granaten und Raketen herunter, trifft Hubschrauber und Fahrzeuge.</li>
 *     <li><b>Panzerabwehr</b>: Kornet-Gestell (Vintage Vehicle Pack) auf dem Dach der Torbunker. Die Feuerleitung der
 *     Basis sucht Fahrzeuge mit Söldnerbesatzung (und große Monster) in Sichtlinie und schießt einen gelenkten
 *     Javelin-Flugkörper auf sie, alle {@link #AT_RELOAD} Ticks einen. Jeder Schuss kostet Munition und Strom
 *     (Diesel) der Basis. Setzt sich ein Spieler an das Gestell, schießt er selbst.</li>
 * </ul>
 * Strom kommt aus dem Diesel ({@link FobPower}). Die Geschütze der Basis schießen ohne Munitionsgrenze, solange sie
 * Strom haben ({@link #feedGuns}); die Flugkörper der Panzerabwehr kosten Munition aus dem Vorrat. Ein zerstörtes
 * Geschütz wird nach einer ruhigen Weile neu aufgestellt.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class FobDefense {
    public static final int CHECK = 100;
    /** Ticks Ruhe, bevor ein zerstörtes Geschütz neu aufgestellt oder ein gefallener MG-Schütze ersetzt wird. */
    public static final int REBUILD = 1200;
    /** Ticks, die ein Geschütz oder Schütze der Basis mindestens steht, bevor {@link #retire} es abräumen darf. */
    public static final int RETIRE_AGE = 600;
    /** Wachen der Basis (garrison-Nummer): nicht im Trupp, nicht im Limit, nicht per Funk zu befehligen. */
    public static final int BASE_CREW = -2;
    /** Panzerabwehr: Reichweite, kürzeste Entfernung, Ticks zwischen zwei Schüssen, Kosten je Schuss. */
    public static final double AT_RANGE = 160, AT_MIN = 18, AT_AMMO = 2, AT_DIESEL = 0.6;
    public static final int AT_RELOAD = 160, AT_LOOK = 10;
    /**
     * Tandem-Hohlladung: was ein Treffer der Panzerabwehr zusätzlich zur SBW-Wirkung von der Hülle nimmt (Anteil der
     * vollen Hülle; SBW rechnet Lenkflugkörper gegen Fahrzeuge sehr schwach). Ein Pickup ist nach zwei Treffern hin,
     * ein Kampfpanzer nach vier.
     */
    public static final float AT_WARHEAD = 0.3f;
    /**
     * Unbegrenzte Munition der Geschütze: alle {@link #FEED} Ticks liegt wieder so viel Schuss je Munitionssorte im
     * Laderaum (HPJ-11: 1200 Schuss in der Minute, also 3 Sekunden Dauerfeuer; nachgefüllt wird jede Viertelsekunde).
     */
    public static final int FEED = 5, FEED_ROUNDS = 64;
    /** Leben, ab dem ein Monster groß genug für die Panzerabwehr ist (Verwüster, Wärter). */
    public static final float BIG_MONSTER = 60f;

    /** Was auf welcher Art Stellung steht. */
    public enum Role {
        /** MG-Stellungen: ein MG-Schütze. */
        MG("defense_mg", null, 60),
        /** Nahbereichsschutz: HPJ-11. */
        CRAM("defense_cram", "hpj_11", 256),
        /** Flugabwehr: HPJ-11. */
        SAM("defense_sam", "hpj_11", 256),
        /** Panzerabwehr: Kornet-Gestell (Vintage Vehicle Pack) mit Feuerleitung der Basis. */
        AT("defense_at", "vvp:kornet", (int) AT_RANGE);

        public final String plan;
        @Nullable public final String sbw;
        public final int range;

        Role(String plan, @Nullable String sbw, int range) {
            this.plan = plan;
            this.sbw = sbw;
            this.range = range;
        }

        @Nullable
        public static Role of(String planType) {
            for (Role r : values()) if (r.plan.equals(planType)) return r;
            return null;
        }

        @Nullable
        public EntityType<?> type() {
            return sbw == null ? null : SbwVehicles.type(sbw);
        }
    }

    /** Zerstörte Geschütze und gefallene Schützen: seit wann, um sie nach einer Weile zu ersetzen. */
    private static final Map<String, Long> MISSING = new HashMap<>();
    /** Panzerabwehr: die Gestelle der Basis und wann jedes wieder schießen darf. */
    private static final Map<UUID, Long> AT_POSTS = new HashMap<>();
    private static final Map<UUID, ItemStack> LAUNCHERS = new HashMap<>();
    /** Die Geschütze der Basis (aufgestellt oder beim Nachsehen gefunden), für die Munition ohne Grenze. */
    private static final java.util.Set<UUID> GUNS = new java.util.HashSet<>();
    /** Flugkörper in der Luft: wen sie treffen sollen und wo sie zuletzt waren. */
    private record Flight(UUID target, Vec3[] last) {}
    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();
    /** Für die Tests: abgefeuerte Flugkörper. */
    public static int launched;

    private FobDefense() {}

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        ServerLevel level = e.getServer().overworld();
        int t = e.getServer().getTickCount();
        if (!FLIGHTS.isEmpty()) follow(level);
        if (t % FEED == 2 && !GUNS.isEmpty()) feedGuns(level);
        if (t % AT_LOOK == 5 && !AT_POSTS.isEmpty()) antiTank(level);
        if (t % CHECK != 0) return;
        if (!FobManager.data(level).founded()) return;
        place(level, false);
        tend(level);
    }

    static String crewId(FobPlan.Defense df) {
        return "base:" + df.id();
    }

    /**
     * Stellt die Geschütze und Schützen der gebauten Anlagen auf: neue sofort, ersetzt nach einer ruhigen Weile (now:
     * sofort). Gibt zurück, wie viele aufgestellt wurden. Öffentlich für die Tests.
     */
    public static int place(ServerLevel level, boolean now) {
        FobManager.Data d = FobManager.data(level);
        FobPlan plan = FobPlan.get(level.getServer());
        long time = level.getGameTime();
        int put = 0;
        for (FobPlan.Defense df : plan.defenses) {
            if (!d.stages.contains(df.stage())) continue;
            Role role = Role.of(df.type());
            if (role == null) continue;
            BlockPos at = FobManager.world(level, df.pos()[0], df.pos()[1], df.pos()[2]);
            if (!level.isLoaded(at) || !level.areEntitiesLoaded(ChunkPos.asLong(at))) continue;
            Entity up = role == Role.MG ? crew(level, at, crewId(df)) : standing(level, at, role);
            if (up == null && role != Role.MG && (up = lift(level, at, role)) != null) MISSING.remove(df.id());
            if (up != null && !(up instanceof VehicleEntity v && v.isWreck())) {
                MISSING.remove(df.id());
                if (role == Role.AT) AT_POSTS.putIfAbsent(up.getUUID(), 0L);
                continue;
            }
            if (d.defenses.contains(df.id()) && !now) {
                if (FobAlarm.on(level)) {
                    MISSING.put(df.id(), time);
                    continue;
                }
                long since = MISSING.computeIfAbsent(df.id(), k -> time);
                if (time - since < REBUILD) continue;
                tell(level, Component.translatable(role == Role.MG ? "message.masbw.defense.crew_replaced" : "message.masbw.defense.rebuilt",
                        role == Role.MG ? Component.translatable("entity.masbw.soldier") : role.type().getDescription())
                        .withStyle(ChatFormatting.GREEN));
            }
            if (up != null) up.discard();                       // das Wrack räumen
            Entity made = role == Role.MG ? spawnCrew(level, df, at) : spawn(level, df, role, at);
            if (made != null) {
                put++;
                MISSING.remove(df.id());
                if (d.defenses.add(df.id())) d.setDirty();
            }
        }
        return put;
    }

    /**
     * Räumt ab, was die Basis aufgestellt hat und zu keiner Stellung des Plans mehr gehört (nach einem Umbau der
     * Verteidigung: alte Plattformen, das TOW-Gestell): Geschütze ohne Stellung ihrer Art in der Nähe, Schützen ohne ihre
     * Stellung. Gibt zurück, wie viele. Öffentlich für die Tests.
     */
    public static int retire(ServerLevel level) {
        FobManager.Data d = FobManager.data(level);
        FobPlan plan = FobPlan.get(level.getServer());
        Map<String, BlockPos> crewAt = new HashMap<>();
        List<Object[]> gunsAt = new ArrayList<>();
        for (FobPlan.Defense df : plan.defenses) {
            Role role = Role.of(df.type());
            if (role == null || !d.stages.contains(df.stage())) continue;
            BlockPos at = FobManager.world(level, df.pos()[0], df.pos()[1], df.pos()[2]);
            if (role == Role.MG) crewAt.put(crewId(df), at);
            else gunsAt.add(new Object[]{role.type(), at});
        }
        int gone = 0;
        AABB area = FobManager.area(level).inflate(32, 0, 32);
        // nur, was schon eine Weile steht: Überbleibsel sind alt, frisch Aufgestelltes nicht
        for (VehicleEntity t : level.getEntitiesOfClass(VehicleEntity.class, area, x -> x.isAlive() && posted(x) && x.tickCount > RETIRE_AGE)) {
            boolean kept = false;
            for (Object[] g : gunsAt)
                if (g[0] == t.getType() && flat(t.position(), Vec3.atBottomCenterOf((BlockPos) g[1])) < 4 * 4
                        && Math.abs(t.getY() - ((BlockPos) g[1]).getY()) < 8) kept = true;      // auch unter einem Turm: lift holt es
            if (kept || t.isVehicle()) continue;               // ein Spieler sitzt daran: bleibt, bis er absteigt
            t.discard();
            gone++;
        }
        for (SoldierEntity s : level.getEntitiesOfClass(SoldierEntity.class, area, x -> x.isAlive() && x.garrison() == BASE_CREW
                && x.tickCount > RETIRE_AGE)) {
            String post = s.guardPost();
            BlockPos at = post == null ? null : crewAt.get(post);
            if (at != null && s.position().distanceToSqr(Vec3.atBottomCenterOf(at)) < 30 * 30) continue;
            s.discard();
            gone++;
        }
        return gone;
    }

    private static double flat(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return dx * dx + dz * dz;
    }

    /** Hält die Geschütze bereit: Besitzer und Bereitschaft, Reparatur und Munition (Strom: FobPower). */
    public static void tend(ServerLevel level) {
        retire(level);
        UUID owner = FobManager.owner(level);
        for (VehicleEntity t : level.getEntitiesOfClass(VehicleEntity.class, FobManager.area(level), x -> x.isAlive() && !x.isWreck() && posted(x))) {
            GUNS.add(t.getUUID());
            if (t instanceof AutoAimableEntity a) {
                if (owner != null && !owner.equals(a.getOwnerUUID())) a.setOwnerUUID(owner);
                if (!a.getActive()) a.setActive(true);
            } else if (t.getType() == Role.AT.type()) {
                AT_POSTS.putIfAbsent(t.getUUID(), 0L);
            }
            FobServices.service(t, FobAlarm.on(level) ? List.of("arm") : List.of("repair", "arm"));
        }
    }

    /**
     * Ein Geschütz der Basis, das noch auf der alten Höhe seiner Stellung steht (die HPJ-11 der kleinen Basis stehen seit
     * 0.28.2 auf einem Geschützturm, 4 Blöcke höher): hinauf auf die Stellung. Wer daran sitzt, bleibt, wo er ist.
     */
    @Nullable
    private static VehicleEntity lift(ServerLevel level, BlockPos at, Role role) {
        EntityType<?> type = role.type();
        if (type == null) return null;
        for (VehicleEntity v : level.getEntitiesOfClass(VehicleEntity.class, new AABB(at).inflate(3, 8, 3),
                x -> x.getType() == type && x.isAlive() && posted(x) && !x.isVehicle())) {
            v.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, v.getYRot(), v.getXRot());
            v.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            return v;
        }
        return null;
    }

    /** Ein Geschütz der Basis (von ihr aufgestellt), kein selbst hingestelltes. */
    public static boolean posted(Entity e) {
        return e.getPersistentData().getBoolean("masbw_post");
    }

    /** Das Geschütz auf seiner Stellung, wenn es steht (auch als Wrack). */
    @Nullable
    public static VehicleEntity standing(ServerLevel level, BlockPos at, Role role) {
        EntityType<?> type = role.type();
        if (type == null) return null;
        // auf der Höhe der Stellung (ein Geschütz unten am Fuß des Turms zählt nicht, siehe lift)
        List<VehicleEntity> l = level.getEntitiesOfClass(VehicleEntity.class, new AABB(at).inflate(2.5),
                v -> v.getType() == type && v.isAlive() && Math.abs(v.getY() - at.getY()) < 1.5);
        return l.isEmpty() ? null : l.get(0);
    }

    /** Der MG-Schütze einer Stellung (lebend, in der Nähe seines Postens). */
    @Nullable
    public static SoldierEntity crew(ServerLevel level, BlockPos at, String post) {
        List<SoldierEntity> l = level.getEntitiesOfClass(SoldierEntity.class, new AABB(at).inflate(24),
                s -> s.isAlive() && post.equals(s.guardPost()));
        return l.isEmpty() ? null : l.get(0);
    }

    /** Ein MG-Schütze für eine Stellung: steht auf der Plattform und bleibt dort. */
    public static SoldierEntity spawnCrew(ServerLevel level, @Nullable UUID owner, int garrison, String post, Vec3 at, float yaw) {
        SoldierEntity s = SoldierEntity.garrison(level, owner, garrison, SoldierRole.MACHINE_GUNNER, at, yaw);
        s.orderGuard(post, at);
        s.setPersistenceRequired();
        return s;
    }

    private static SoldierEntity spawnCrew(ServerLevel level, FobPlan.Defense df, BlockPos at) {
        float yaw = yaw(level, df);
        SoldierEntity s = spawnCrew(level, FobManager.owner(level), BASE_CREW, crewId(df), Vec3.atBottomCenterOf(at), yaw);
        // Feuersektor: der Schütze schießt nur nach vorn und zu den Seiten, nie in die eigene Basis
        if (df.arc() > 0) s.setSector(yaw, df.arc());
        return s;
    }

    private static float yaw(ServerLevel level, FobPlan.Defense df) {
        BlockPos o = FobManager.world(level, 0, 0, 0), dir = FobManager.world(level, df.out()[0], 0, df.out()[1]);
        return (float) Math.toDegrees(Math.atan2(-(dir.getX() - o.getX()), dir.getZ() - o.getZ()));
    }

    @Nullable
    private static VehicleEntity spawn(ServerLevel level, FobPlan.Defense df, Role role, BlockPos at) {
        EntityType<?> type = role.type();
        if (type == null || !(type.create(level) instanceof VehicleEntity t)) return null;
        t.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw(level, df), 0f);
        t.getPersistentData().putBoolean("masbw_post", true);
        if (t instanceof AutoAimableEntity a) {
            UUID owner = FobManager.owner(level);
            if (owner != null) a.setOwnerUUID(owner);
            a.setActive(true);
        }
        // ein neues Geschütz kommt voll geladen; danach füllt die Basis nach
        if (t.getMaxEnergy() > 0) t.setEnergy(t.getMaxEnergy());
        level.addFreshEntity(t);
        for (int i = 0; i < 3; i++) FobServices.service(t, List.of("arm"));
        if (role == Role.AT) AT_POSTS.put(t.getUUID(), 0L);
        else GUNS.add(t.getUUID());
        return t;
    }

    /**
     * Munition ohne Grenze für die Geschütze der Basis: Wer Strom hat (oder die Basis braucht keinen Diesel), bekommt
     * jede Munitionssorte im Laderaum auf {@link #FEED_ROUNDS} Schuss aufgefüllt, ohne den Munitionsvorrat anzurühren.
     * Ohne Strom bleibt es beim gewöhnlichen Nachladen aus dem Vorrat ({@link #tend}). Die Panzerabwehr schießt über die
     * Feuerleitung und ist hier nicht dabei.
     */
    public static void feedGuns(ServerLevel level) {
        for (var it = GUNS.iterator(); it.hasNext(); ) {
            Entity e = level.getEntity(it.next());
            if (e == null) continue;                            // nicht geladen
            if (!(e instanceof VehicleEntity t) || !t.isAlive() || t.isWreck()) {
                it.remove();
                continue;
            }
            feed(t);
        }
    }

    /** Füllt ein Geschütz auf, wenn es Strom hat. Gibt zurück, ob es Strom hatte. Öffentlich für die Tests. */
    public static boolean feed(VehicleEntity t) {
        if (FobFuel.needed() && t.getMaxEnergy() > 0 && t.getEnergy() <= 0) return false;
        for (var d : t.getGunDataMap().values()) {
            var consumers = d.get(com.atsuishio.superbwarfare.data.gun.GunProp.AMMO_CONSUMER);
            if (consumers == null) continue;
            for (var c : consumers) {
                ItemStack ammo = c.stack();
                int perItem = 1;
                if (c.getType() == com.atsuishio.superbwarfare.data.gun.AmmoConsumer.AmmoConsumeType.PLAYER_AMMO && c.getPlayerAmmoType() != null) {
                    var sup = c.getPlayerAmmoType().getItem();
                    ammo = new ItemStack(sup);
                    perItem = Math.max(1, sup.getAmmoToAdd());
                }
                if (ammo == null || ammo.isEmpty() || de.masbw.compat.Hidden.item(ammo.getItem())) continue;
                int have = perItem == 1 ? FobServices.count(t, ammo) : c.count(d, t);
                if (have >= FEED_ROUNDS) continue;
                int items = (FEED_ROUNDS - have + perItem - 1) / perItem;
                FobServices.insert(t, ammo.copyWithCount(items));
            }
        }
        return true;
    }

    /** Für die Tests: ein Geschütz der Basis bekannt machen (Munition ohne Grenze). */
    public static void post(VehicleEntity t) {
        t.getPersistentData().putBoolean("masbw_post", true);
        GUNS.add(t.getUUID());
    }

    // ------------------------------------------------------------------ Panzerabwehr: die Feuerleitung

    /** Ein Gegner für die Panzerabwehr: ein Fahrzeug mit feindlicher Besatzung oder ein großes Monster. */
    public static boolean armourTarget(Entity e, Entity post) {
        if (e instanceof VehicleEntity v) return v.isAlive() && !v.isWreck() && (MercTeam.crewed(v) || SoldierEntity.hostileCrew(v, post));
        return e instanceof LivingEntity l && e instanceof Enemy && l.isAlive() && l.getMaxHealth() >= BIG_MONSTER && !l.isPassenger();
    }

    /** Alle Gestelle: ein Ziel suchen und, wenn geladen und bezahlt, einen Flugkörper darauf schießen. */
    static void antiTank(ServerLevel level) {
        long now = level.getGameTime();
        for (var it = AT_POSTS.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Entity e = level.getEntity(en.getKey());
            if (e == null) continue;                            // nicht geladen: bleibt vorgemerkt
            if (!(e instanceof VehicleEntity t) || !t.isAlive() || t.isWreck()) {
                it.remove();
                LAUNCHERS.remove(en.getKey());
                continue;
            }
            if (now < en.getValue() || t.isVehicle()) continue;  // lädt nach, oder ein Spieler sitzt daran
            Entity target = pick(level, t);
            if (target == null) continue;
            if (fire(level, t, target)) en.setValue(now + AT_RELOAD);
        }
    }

    /** Das nächste Ziel in Reichweite und Sichtlinie. */
    @Nullable
    static Entity pick(ServerLevel level, VehicleEntity t) {
        Vec3 from = muzzle(t);
        Entity best = null;
        double bd = AT_RANGE * AT_RANGE;
        for (Entity e : level.getEntities(t, new AABB(from, from).inflate(AT_RANGE, 64, AT_RANGE), x -> armourTarget(x, t))) {
            Vec3 c = e.getBoundingBox().getCenter();
            double dd = c.distanceToSqr(from);
            if (dd > bd || dd < AT_MIN * AT_MIN) continue;
            if (!sees(level, t, from, e)) continue;
            best = e;
            bd = dd;
        }
        return best;
    }

    /** Sichtlinie zur Mitte oder zum oberen Teil des Ziels (ein halb verdecktes Fahrzeug trifft der Überkopfangriff). */
    static boolean sees(ServerLevel level, Entity post, Vec3 from, Entity target) {
        AABB b = target.getBoundingBox();
        Vec3 c = b.getCenter();
        for (Vec3 to : new Vec3[]{c, new Vec3(c.x, b.maxY - Math.min(0.4, b.getYsize() * 0.2), c.z)})
            if (level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, post)).getType() != HitResult.Type.BLOCK)
                return true;
        return false;
    }

    /** Für die Tests: was das Gestell sieht (Ziel, Abstand, Sichtlinie). */
    public static String pickForTest(ServerLevel level, VehicleEntity t) {
        Vec3 from = muzzle(t);
        StringBuilder sb = new StringBuilder("Ziel " + pick(level, t) + ", von " + from);
        for (Entity e : level.getEntities(t, new AABB(from, from).inflate(AT_RANGE, 64, AT_RANGE), x -> armourTarget(x, t))) {
            Vec3 c = e.getBoundingBox().getCenter();
            var hit = level.clip(new ClipContext(from, c, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t));
            sb.append("; ").append(e.getType().toShortString()).append(" bei ").append(c).append(" Abstand ")
                    .append(String.format(java.util.Locale.ROOT, "%.1f", Math.sqrt(c.distanceToSqr(from)))).append(" Sicht ")
                    .append(hit.getType()).append(" ").append(hit.getBlockPos()).append(" ").append(level.getBlockState(hit.getBlockPos()));
        }
        return sb.toString();
    }

    static Vec3 muzzle(VehicleEntity t) {
        return t.position().add(0, 1.3, 0);
    }

    /** Ein gelenkter Flugkörper auf das Ziel: kostet Munition und Strom der Basis. Gibt zurück, ob er flog. */
    public static boolean fire(ServerLevel level, VehicleEntity t, Entity target) {
        if (FobAmmo.needed() && !FobAmmo.take(level, AT_AMMO)) return false;
        if (FobFuel.needed() && FobFuel.take(level, AT_DIESEL) < AT_DIESEL * 0.99) return false;
        ItemStack launcher = LAUNCHERS.computeIfAbsent(t.getUUID(), k -> SbwGuns.create("javelin", 1f));
        if (launcher.isEmpty()) return false;
        GunData d = GunData.from(launcher);
        SbwGuns.topUp(d);
        Vec3 from = muzzle(t), c = target.getBoundingBox().getCenter();
        // ab 40 Blöcken Überkopfangriff: der Flugkörper steigt und stößt von oben auf das dünne Dach (SBW rechnet die
        // Panzerung nach dem Auftreffwinkel); näher dran im Direktflug, sonst schlägt er vor dem Ziel ein
        d.selectedFireMode.set(from.distanceTo(c) >= 40 ? 1 : 0);
        Vec3 dir = c.subtract(from).normalize();
        // die Startvorrichtung dreht sich zum Ziel (der SBW-Werfer startet in Blickrichtung des Schützen, hier des Gestells,
        // und hebt den Flugkörper dabei um 0,3 an: so viel tiefer gerichtet fliegt er im Direktflug gerade aufs Ziel)
        Vec3 look = new Vec3(dir.x, dir.y - 0.3, dir.z).normalize();
        t.setYRot((float) Math.toDegrees(Math.atan2(-look.x, look.z)));
        t.setXRot((float) -Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, look.y)))));
        if (!d.hasEnoughAmmoToShoot(t)) d.reloadAmmo(null);
        d.shoot(new ShootParameters(t, t, level, from.add(dir.scale(1.2)), dir, d, 0, true, target.getUUID(), c));
        d.save();
        // den eben gestarteten Flugkörper verfolgen (für den Gefechtskopf)
        var missileType = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(new net.minecraft.resources.ResourceLocation("superbwarfare:javelin_missile"));
        for (Entity m : level.getEntities((Entity) null, new AABB(from, from).inflate(4), x -> x.getType() == missileType && x.tickCount < 2
                && !FLIGHTS.containsKey(x.getUUID())))
            FLIGHTS.put(m.getUUID(), new Flight(target.getUUID(), new Vec3[]{m.position()}));
        if (Boolean.getBoolean("masbw.debugImpacts")) MaSbw.LOG.info("Panzerabwehr: Start von {} Richtung {}, Munition {}, Flugkörper verfolgt {}, Gestell Blick {}/{}",
                from, dir, d.ammo.get(), FLIGHTS.size(), t.getYRot(), t.getXRot());
        launched++;
        return true;
    }

    /** Jeden Tick: wo die Flugkörper sind; ist einer weg und lag zuletzt am Ziel, wirkt der Gefechtskopf. */
    private static void follow(ServerLevel level) {
        for (var it = FLIGHTS.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Entity m = level.getEntity(en.getKey());
            if (m != null && m.isAlive()) {
                en.getValue().last()[0] = m.position();
                continue;
            }
            it.remove();
            Entity target = level.getEntity(en.getValue().target());
            if (target == null || !target.isAlive()) continue;
            Vec3 at = en.getValue().last()[0];
            boolean near = target.getBoundingBox().inflate(7, 10, 7).contains(at);
            if (Boolean.getBoolean("masbw.debugImpacts")) MaSbw.LOG.info("Panzerabwehr: Flugkörper weg bei {}, Ziel {} ({})", at,
                    target.getBoundingBox(), near ? "getroffen" : "daneben");
            if (near) warhead(target);
        }
    }

    /** Die Wirkung der Hohlladung zusätzlich zum SBW-Treffer. */
    static void warhead(Entity target) {
        if (target instanceof VehicleEntity v && !v.isWreck()) v.setHealth(v.getHealth() - v.getMaxHealth() * AT_WARHEAD);
        else if (target instanceof LivingEntity l) l.hurt(l.damageSources().explosion(null, null), 60f);
    }

    // ------------------------------------------------------------------ Lagetisch

    /** Für den Lagetisch: stehende Geschütze und Schützen und geplante (der gebauten Anlagen). */
    public static int[] status(ServerLevel level) {
        FobManager.Data d = FobManager.data(level);
        int up = 0, all = 0;
        for (FobPlan.Defense df : FobPlan.get(level.getServer()).defenses) {
            if (!d.stages.contains(df.stage())) continue;
            Role role = Role.of(df.type());
            if (role == null) continue;
            all++;
            BlockPos at = FobManager.world(level, df.pos()[0], df.pos()[1], df.pos()[2]);
            if (!level.isLoaded(at)) {
                up++;
                continue;
            }
            Entity e = role == Role.MG ? crew(level, at, crewId(df)) : standing(level, at, role);
            if (e != null && !(e instanceof VehicleEntity v && v.isWreck())) up++;
        }
        return new int[]{up, all};
    }

    private static void tell(ServerLevel level, Component c) {
        for (var p : level.players()) if (FobPeace.inBase(level, p.blockPosition())) p.displayClientMessage(c, false);
    }

    /** Für die Tests: Zeitgeber und Gestelle vergessen. */
    public static void reset() {
        MISSING.clear();
        AT_POSTS.clear();
        LAUNCHERS.clear();
        FLIGHTS.clear();
        GUNS.clear();
    }

    /** Für die Tests: ein Gestell der Feuerleitung bekannt machen. */
    public static void watch(VehicleEntity t) {
        AT_POSTS.put(t.getUUID(), 0L);
    }

    /** Für die Tests: eine Runde der Feuerleitung. */
    public static void antiTankNow(ServerLevel level) {
        antiTank(level);
    }

    static List<UUID> atPosts() {
        return new ArrayList<>(AT_POSTS.keySet());
    }
}
