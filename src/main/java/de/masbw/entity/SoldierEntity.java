package de.masbw.entity;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.ShootParameters;
import com.atsuishio.superbwarfare.entity.projectile.MortarShellEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import de.masbw.Config;
import de.masbw.combat.ArmedMob;
import de.masbw.combat.GunFightGoal;
import de.masbw.combat.SbwGuns;
import de.masbw.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Ein in der Kaserne angeworbener Soldat. Gehört dem Spieler, der ihn bezahlt hat, folgt ihm oder hält eine Stellung,
 * kämpft mit seiner SBW-Waffe gegen Monster und Söldner (nie gegen die eigene Seite: Kugeln fliegen durch Freunde),
 * geht zum Nachladen in Deckung und hört aufs Funkgerät: folgen, halten, vorrücken, angreifen, aufsitzen, absitzen.
 */
public class SoldierEntity extends PathfinderMob implements ArmedMob, OwnableEntity {
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ORDER = SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    public enum Order { FOLLOW, HOLD }

    /** Wie weit hoch und runter Soldaten und Söldner nach Zielen schauen (ein Turm ist 6 hoch). */
    public static final double SEARCH_HEIGHT = 16;
    /** Javelin: Flugkörper dabei, Reichweite, Mindestabstand, alle so viele Ticks außerhalb eines Gefechts ein neuer. */
    public static final int MAX_ROCKETS = 3, ROCKET_RANGE = 80, ROCKET_MIN = 18, ROCKET_RESUPPLY = 600;
    public static final int ROCKET_AIM = 25, ROCKET_COOLDOWN = 80;
    /** Pionier: Suchradius für beschädigte Fahrzeuge, Ticks je Reparaturschritt, Anteil je Schritt. */
    public static final int REPAIR_RADIUS = 20, REPAIR_TICKS = 30;
    public static final float REPAIR_STEP = 0.08f;
    /** Funker: Feuerauftrag zwischen diesen Entfernungen, Granaten je Auftrag, Pause zwischen Aufträgen. */
    public static final int RADIO_MIN = 24, RADIO_RANGE = 120, STRIKE_SHELLS = 4, RADIO_COOLDOWN = 1200;
    public static final int STRIKE_DELAY = 60, STRIKE_INTERVAL = 8;
    public static final double DANGER_CLOSE = 12;
    public static final float WOUNDED_AT = 0.3f, RECOVERED_AT = 0.5f;
    public static final int SELF_AID = 400;
    public static final double RESCUE_RADIUS = 24, DRAG_DISTANCE = 10;

    @Nullable
    private UUID ownerId;
    /** Im Trupp des Kommandeurs: Funkbefehle gehen dann nur an den Trupp (in der ganzen Welt, nicht nur in Funkreichweite). */
    private boolean inTrupp;
    /** Feuerdisziplin "nur erwidern": sucht sich selbst keine Ziele über 8 Blöcke, schießt aber zurück. */
    private boolean holdFire;
    /** Wohin er in der Formation zuletzt wollte (für Tests und Fehlersuche). */
    @Nullable Vec3 formationSpot;

    @Nullable
    public Vec3 formationSpot() {
        return order() == Order.FOLLOW ? formationSpot : null;
    }
    @Nullable
    private Vec3 post;
    /** Wachposten der Basis (FobGuards), auf dem er steht; null: kein Wachdienst. */
    @Nullable
    private String guardPost;
    /** Feuersektor einer festen Stellung: Mitte (Gierwinkel) und halbe Breite in Grad; NaN = rundum. */
    private float sectorYaw = Float.NaN, sectorHalf;
    @Nullable
    private VehicleEntity boardTarget;
    private int grenades = 1, medicCooldown, rockets, rocketCooldown, radioCooldown;
    @Nullable
    private Vec3 strikeAt;
    private int strikeShells, strikeDelay;
    private boolean wounded;
    private int woundedQuiet;
    @Nullable
    SoldierEntity rescuer;

    public SoldierEntity(EntityType<? extends SoldierEntity> type, Level level) {
        super(type, level);
        setCanPickUpLoot(false);
        setPersistenceRequired();
        if (getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation g) g.setCanOpenDoors(true);
    }

    /** Wege auch durch Stahltüren: Soldaten machen sie selbst auf (ein Schalter neben jeder Tür der Basis). */
    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new SoldierNavigation(this, level);
    }

    static class SoldierNavigation extends net.minecraft.world.entity.ai.navigation.GroundPathNavigation {
        SoldierNavigation(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        protected net.minecraft.world.level.pathfinder.PathFinder createPathFinder(int maxNodes) {
            nodeEvaluator = new DoorWalker();
            nodeEvaluator.setCanPassDoors(true);
            return new net.minecraft.world.level.pathfinder.PathFinder(nodeEvaluator, maxNodes);
        }
    }

    /**
     * Eine geschlossene Stahltür gilt wie eine Holztür: begehbar für den, der Türen öffnen kann. Ebenso ein geschlossenes
     * Schiebetor der Basis (er fährt es auf, {@link #tickDoors}).
     */
    static class DoorWalker extends net.minecraft.world.level.pathfinder.WalkNodeEvaluator {
        @Override
        protected net.minecraft.world.level.pathfinder.BlockPathTypes evaluateBlockPathType(net.minecraft.world.level.BlockGetter level,
                BlockPos pos, net.minecraft.world.level.pathfinder.BlockPathTypes type) {
            if (type == net.minecraft.world.level.pathfinder.BlockPathTypes.DOOR_IRON_CLOSED && canOpenDoors() && canPassDoors())
                return net.minecraft.world.level.pathfinder.BlockPathTypes.WALKABLE_DOOR;
            return super.evaluateBlockPathType(level, pos, type);
        }

        /** Ein Flügel eines geschlossenen Schiebetors zählt wie eine geschlossene Holztür (hier, wo der Block bekannt ist). */
        @Override
        public net.minecraft.world.level.pathfinder.BlockPathTypes getBlockPathType(net.minecraft.world.level.BlockGetter level, int x, int y, int z) {
            if (level.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof de.masbw.fob.GateLeafBlock)
                return net.minecraft.world.level.pathfinder.BlockPathTypes.DOOR_WOOD_CLOSED;
            return super.getBlockPathType(level, x, y, z);
        }
    }

    /** Türen, die er auf seinem Weg geöffnet hat (untere Hälfte, Tick des Öffnens): zu, sobald er durch ist. */
    private final Map<BlockPos, Integer> openedDoors = new HashMap<>();

    /** Abstand (Blöcke), ab dem er eine Tür auf seinem Weg aufmacht. */
    public static final double DOOR_REACH = 2.0;
    /** Ein Schiebetor braucht einen Moment: Er fährt es schon aus diesem Abstand (Blöcke) auf. */
    public static final double GATE_REACH = 5.0;

    /** Schiebetore, die er aufgefahren hat: Antrieb -> {Torflügel, an dem er durchging (als long), Tick}. */
    private final Map<BlockPos, long[]> openedGates = new HashMap<>();

    /** Ein geschlossenes Schiebetor auf dem Weg: auffahren (nicht bei Alarm, dann bleibt es zu). */
    private void gateAhead(BlockPos leaf) {
        if (!(level() instanceof ServerLevel sl) || de.masbw.fob.FobAlarm.on(sl)) return;
        if (position().distanceToSqr(Vec3.atBottomCenterOf(leaf)) > GATE_REACH * GATE_REACH) return;
        BlockPos drive = de.masbw.fob.SlidingGateBlock.driveOf(sl, leaf);
        if (drive == null || de.masbw.fob.SlidingGateBlock.isOpen(sl, drive)) return;
        de.masbw.fob.SlidingGateBlock.setOpen(sl, drive, true);
        openedGates.put(drive.immutable(), new long[]{leaf.asLong(), tickCount});
    }

    /** Aufgefahrene Tore wieder zu, sobald er durch ist und niemand mehr davor steht. */
    private void closeGates() {
        if (openedGates.isEmpty()) return;
        openedGates.entrySet().removeIf(e -> {
            Vec3 at = Vec3.atBottomCenterOf(BlockPos.of(e.getValue()[0]));
            if (tickCount - e.getValue()[1] < 60) return false;
            if (position().distanceToSqr(at) < 4 * 4) return false;
            if (!level().getEntitiesOfClass(LivingEntity.class, new AABB(BlockPos.containing(at)).inflate(4, 2, 4),
                    l -> l.isAlive() && (l instanceof SoldierEntity || l instanceof Player)).isEmpty()) {
                return position().distanceToSqr(at) > 48 * 48;   // weit weg: dann eben offen lassen
            }
            if (level() instanceof ServerLevel sl && !de.masbw.fob.FobAlarm.on(sl))
                de.masbw.fob.SlidingGateBlock.setOpen(sl, e.getKey(), false);
            return true;
        });
    }

    private void tickDoors() {
        var path = getNavigation().getPath();
        if (path != null && !path.isDone()) {
            for (int i = path.getNextNodeIndex(); i < Math.min(path.getNodeCount(), path.getNextNodeIndex() + 4); i++) {
                BlockPos n = path.getNodePos(i);
                for (BlockPos q : new BlockPos[]{n, n.above()}) {
                    net.minecraft.world.level.block.state.BlockState st = level().getBlockState(q);
                    if (st.getBlock() instanceof de.masbw.fob.GateLeafBlock) gateAhead(q);
                    if (!(st.getBlock() instanceof net.minecraft.world.level.block.DoorBlock door)) continue;
                    BlockPos low = st.getValue(net.minecraft.world.level.block.DoorBlock.HALF)
                            == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER ? q.below() : q;
                    if (position().distanceToSqr(Vec3.atBottomCenterOf(low)) > DOOR_REACH * DOOR_REACH) continue;
                    if (!st.getValue(net.minecraft.world.level.block.DoorBlock.OPEN)) {
                        door.setOpen(this, level(), level().getBlockState(low), low, true);
                        openedDoors.put(low, tickCount);
                    } else openedDoors.computeIfPresent(low, (k, v) -> tickCount);
                }
            }
        }
        closeGates();
        if (openedDoors.isEmpty()) return;
        openedDoors.entrySet().removeIf(e -> {
            if (tickCount - e.getValue() < 20) return false;
            if (position().distanceToSqr(Vec3.atBottomCenterOf(e.getKey())) < 1.5 * 1.5) return false;
            net.minecraft.world.level.block.state.BlockState st = level().getBlockState(e.getKey());
            if (st.getBlock() instanceof net.minecraft.world.level.block.DoorBlock door && st.getValue(net.minecraft.world.level.block.DoorBlock.OPEN))
                door.setOpen(this, level(), st, e.getKey(), false);
            return true;
        });
    }

    /** Für die Tests: wie die Wegfindung eines Soldaten diese Stelle sieht. */
    public static String pathTypeAt(SoldierEntity s, BlockPos pos) {
        var nav = (SoldierNavigation) s.getNavigation();
        var ev = (DoorWalker) nav.getNodeEvaluator();
        var region = new net.minecraft.world.level.PathNavigationRegion(s.level(), pos.offset(-2, -2, -2), pos.offset(2, 2, 2));
        ev.prepare(region, s);
        String out = ev.getBlockPathType(region, pos.getX(), pos.getY(), pos.getZ(), s) + "/" + ev.getBlockPathType(region, pos.getX(), pos.getY(), pos.getZ());
        ev.done();
        return out;
    }

    /** Für die Tests: wie viele Türen er gerade offen hält. */
    public int doorsHeld() {
        return openedDoors.size();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.ARMOR, 4.0);
    }

    @Override
    public double getMyRidingOffset() {
        return -0.6;
    }

    @Override
    public void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ROLE, 0);
        this.entityData.define(ORDER, 0);
        this.entityData.define(OWNER, Optional.empty());
    }

    // ------------------------------------------------------------------ anwerben

    public static SoldierEntity recruit(ServerPlayer owner, SoldierRole role, Vec3 at) {
        SoldierEntity s = create(owner.serverLevel(), role, at, owner.getUUID());
        s.applyRank();
        s.setYRot(owner.getYRot() + 180f);
        s.report();
        return s;
    }

    /** Ein ausgerüsteter Soldat dieser Rolle für diese Seite (owner null: niemandes, z. B. in Tests). */
    public static SoldierEntity create(ServerLevel sl, SoldierRole role, Vec3 at, @Nullable UUID owner) {
        SoldierEntity s = new SoldierEntity(ModRegistry.SOLDIER.get(), sl);
        s.moveTo(at.x, at.y, at.z, 0f, 0f);
        if (owner != null) {
            s.ownerId = owner;
            s.entityData.set(OWNER, Optional.of(owner));
        }
        s.setRole(role);
        s.equip(sl.getRandom());
        s.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.MOB_SUMMONED, null, null);
        sl.addFreshEntity(s);
        return s;
    }

    /** Der Trupp dieses Spielers: Soldaten, die er mit dem Funkgerät aufgenommen hat. */
    public static List<SoldierEntity> trupp(ServerPlayer owner) {
        return squad(owner).stream().filter(s -> s.inTrupp).toList();
    }

    /**
     * Zum Kommandeur, der weit weggesprungen ist (Teleport, Wegpunkt der Minikarte): an eine freie Stelle neben ihm,
     * auch in eine andere Dimension. Gibt zurück, ob es geklappt hat.
     */
    public boolean bringTo(net.minecraft.server.level.ServerPlayer p) {
        if (isPassenger()) stopRiding();
        net.minecraft.server.level.ServerLevel to = p.serverLevel();
        for (int i = 0; i < 24; i++) {
            int dx = random.nextInt(7) - 3, dz = random.nextInt(7) - 3;
            if (Math.abs(dx) < 2 && Math.abs(dz) < 2) continue;
            BlockPos at = p.blockPosition().offset(dx, 0, dz);
            if (!to.getBlockState(at.below()).isSolid() || !to.noCollision(this, getBoundingBox().move(Vec3.atBottomCenterOf(at).subtract(position()))))
                continue;
            if (to == level()) {
                moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, getYRot(), getXRot());
                getNavigation().stop();
            } else {
                teleportTo(to, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), getYRot(), getXRot());
            }
            return true;
        }
        moveTo(p.getX(), p.getY(), p.getZ(), getYRot(), getXRot());
        return true;
    }

    public boolean inTrupp() {
        return inTrupp;
    }

    /** In den Trupp (folgt dann) oder hinaus (bleibt, wo er ist). */
    public void setInTrupp(boolean in) {
        inTrupp = in;
        if (in) orderFollow();
        else orderHold(position());
    }

    public boolean holdFire() {
        return holdFire;
    }

    public void setHoldFire(boolean hold) {
        holdFire = hold;
        // wer gerade auf etwas Fernes zielt, das ihn nicht angegriffen hat, lässt ab
        LivingEntity t = getTarget();
        if (hold && t != null && t != getLastHurtByMob() && distanceToSqr(t) > HOLD_FIRE_RANGE * HOLD_FIRE_RANGE) setTarget(null);
    }

    /** Unter "nur erwidern" nimmt er selbst nur Ziele so nah ins Visier. */
    public static final double HOLD_FIRE_RANGE = 8;

    /** Soldaten, die dieser Spieler führt (in geladenen Chunks dieser Dimension). */
    public static List<SoldierEntity> squad(ServerPlayer owner) {
        List<SoldierEntity> out = new ArrayList<>();
        for (Entity e : owner.serverLevel().getEntities(ModRegistry.SOLDIER.get(), s -> owner.getUUID().equals(s.ownerId) && s.isAlive()
                && s.garrison == 0))
            out.add((SoldierEntity) e);
        return out;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (OWNER.equals(key) && level().isClientSide) ownerId = entityData.get(OWNER).orElse(null);
    }

    public SoldierRole role() {
        return SoldierRole.byId(entityData.get(ROLE));
    }

    public void setRole(SoldierRole r) {
        entityData.set(ROLE, r.ordinal());
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(r.health);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(r.speed);
        getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(r == SoldierRole.MARKSMAN ? 96.0 : 48.0);
        setHealth(getMaxHealth());
    }

    private void equip(RandomSource rnd) {
        SoldierRole r = role();
        setItemSlot(EquipmentSlot.MAINHAND, de.masbw.combat.TaczGuns.pick(r.guns, rnd, Config.SOLDIER_DAMAGE.get().floatValue()));
        if (r != SoldierRole.MARKSMAN) setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        if (r == SoldierRole.RIFLEMAN || r == SoldierRole.MACHINE_GUNNER || r == SoldierRole.ANTI_TANK)
            setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE));
        rockets = r == SoldierRole.ANTI_TANK ? MAX_ROCKETS : 0;
        for (EquipmentSlot s : EquipmentSlot.values()) setDropChance(s, 0f);
    }

    // ------------------------------------------------------------------ Seite

    @Nullable
    @Override
    public UUID getOwnerUUID() {
        return ownerId;
    }

    public void setOwner(Player p) {
        ownerId = p.getUUID();
        entityData.set(OWNER, Optional.of(ownerId));
    }

    /** Die Seite, für die jemand kämpft: ein Spieler, oder der Spieler, der diesen Soldaten führt. */
    @Nullable
    public static UUID side(@Nullable Entity e) {
        if (e instanceof SoldierEntity s) return s.ownerId;
        if (e instanceof Player p) return p.getUUID();
        return null;
    }

    /** Gleiche Seite: ein Kommandeur und seine Soldaten. */
    public static boolean allied(@Nullable Entity a, @Nullable Entity b) {
        if (a == null || b == null || (!(a instanceof SoldierEntity) && !(b instanceof SoldierEntity))) return false;
        UUID sa = side(a);
        return sa != null && sa.equals(side(b));
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        return allied(this, other) || super.isAlliedTo(other);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !allied(this, target) && super.canAttack(target);
    }

    @Nullable
    public LivingEntity owner() {
        return ownerId == null ? null : level().getPlayerByUUID(ownerId);
    }

    // ------------------------------------------------------------------ Befehle

    public Order order() {
        return entityData.get(ORDER) == 1 ? Order.HOLD : Order.FOLLOW;
    }

    @Nullable
    public Vec3 holdPosition() {
        return post;
    }

    /** Kommandeur ist, wer ihn angeworben hat. */
    public boolean commandedBy(Player p) {
        return garrison() == 0 && p.getUUID().equals(ownerId);
    }

    /** Besatzung eines Außenpostens (seine Nummer); 0: gehört zum Trupp seines Kommandeurs. */
    private int garrison;

    public int garrison() {
        return garrison;
    }

    /** Ein Wachsoldat eines Außenpostens: zählt nicht zum Trupp und nicht zum Soldatenlimit. */
    public static SoldierEntity garrison(ServerLevel sl, @Nullable UUID owner, int outpost, SoldierRole role, Vec3 at, float yaw) {
        SoldierEntity s = new SoldierEntity(ModRegistry.SOLDIER.get(), sl);
        s.moveTo(at.x, at.y, at.z, yaw, 0f);
        if (owner != null) {
            s.ownerId = owner;
            s.entityData.set(OWNER, Optional.of(owner));
        }
        s.garrison = outpost;
        s.setRole(role);
        s.equip(sl.getRandom());
        s.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.MOB_SUMMONED, null, null);
        sl.addFreshEntity(s);
        return s;
    }

    public void orderFollow() {
        entityData.set(ORDER, Order.FOLLOW.ordinal());
        guardPost = null;
        post = null;
        boardTarget = null;
    }

    /** Auf Wache an einem Posten der Basis: hält genau dort und verlässt ihn auch im Gefecht nicht. */
    public void orderGuard(String id, Vec3 at) {
        orderHold(at);
        guardPost = id;
    }

    /** Nur noch Ziele innerhalb von half Grad links und rechts von yaw (für Eckbunker: nicht in die Basis). */
    public void setSector(float yaw, float half) {
        sectorYaw = yaw;
        sectorHalf = half;
    }

    /** Ob e im Feuersektor liegt (ohne Sektor immer). */
    public boolean inSector(Entity e) {
        if (Float.isNaN(sectorYaw)) return true;
        double yaw = Math.toDegrees(Math.atan2(-(e.getX() - getX()), e.getZ() - getZ()));
        return Math.abs(net.minecraft.util.Mth.wrapDegrees(yaw - sectorYaw)) <= sectorHalf;
    }

    @Nullable
    public String guardPost() {
        return order() == Order.HOLD ? guardPost : null;
    }

    /**
     * Fest auf einem Platz: Besatzung einer Stellung oder eines Außenpostens, oder eine Wache auf ihrem Posten. Folgt
     * weder per Rechtsklick noch per Funk; abziehen nur am Lagetisch.
     */
    public boolean onPost() {
        return garrison != 0 || guardPost() != null;
    }

    @Override
    public double postRadius() {
        return guardPost() != null ? 1.0 : GunFightGoal.POST_RADIUS;
    }

    public void orderHold(Vec3 at) {
        entityData.set(ORDER, Order.HOLD.ordinal());
        guardPost = null;
        post = at;
        boardTarget = null;
        if (!isPassenger() && position().distanceToSqr(at) > 1.5) getNavigation().moveTo(at.x, at.y, at.z, 1.15);
    }

    public void orderAttack(LivingEntity target) {
        if (allied(this, target)) return;
        setTarget(target);
    }

    public void orderBoard(VehicleEntity v) {
        if (getVehicle() == v) return;
        boardTarget = v;
    }

    public void orderDismount() {
        boardTarget = null;
        if (getVehicle() instanceof VehicleEntity v && !v.onGround() && v.getDeltaMovement().lengthSqr() > 0.05) return; // nicht aus dem fliegenden Hubschrauber
        if (isPassenger()) {
            stopRiding();
            if (order() == Order.HOLD) post = position();
        }
    }

    // ------------------------------------------------------------------ KI

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        var d = super.getDimensions(pose);
        if (pose == Pose.SWIMMING) return d.scale(1f, 0.3f); // verwundet am Boden
        return pose == Pose.CROUCHING ? d.scale(1f, 0.82f) : d;
    }

    @Override
    public void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(0, new WoundedGoal(this));
        goalSelector.addGoal(1, new RescueGoal(this));
        goalSelector.addGoal(1, new MedicGoal(this));
        goalSelector.addGoal(1, new RepairGoal(this));
        goalSelector.addGoal(2, new AntiTankGoal(this));
        goalSelector.addGoal(2, new BoardGoal(this));
        goalSelector.addGoal(3, new GunFightGoal(this));
        goalSelector.addGoal(5, new HoldGoal(this));
        goalSelector.addGoal(6, new FollowGoal(this));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10f));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new DefendOwnerGoal(this));
        targetSelector.addGoal(2, new HurtByTargetGoal(this, SoldierEntity.class));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, 5, true, false,
                e -> e instanceof Enemy && !(e instanceof SoldierEntity) && !(e instanceof MercenaryEntity m && m.neutral()) && inSector(e)
                        && (!holdFire || e.distanceToSqr(this) < HOLD_FIRE_RANGE * HOLD_FIRE_RANGE)) {
            @Override
            public AABB getTargetSearchArea(double r) {
                return mob.getBoundingBox().inflate(r, SEARCH_HEIGHT, r);
            }
        });
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (tickCount % 20 == 0) de.masbw.skill.Skills.squadTick(this);
        if (medicCooldown > 0) medicCooldown--;
        tickDoors();
        if (wounded) tickWounded();
        if (getTarget() == null && tickCount % 50 == 0 && getHealth() < getMaxHealth()) heal(1f);
        if (getTarget() != null && !inSector(getTarget())) setTarget(null);
        if (getTarget() != null && (!getTarget().isAlive() || allied(this, getTarget()))) setTarget(null);
        if (rocketCooldown > 0) rocketCooldown--;
        if (role() == SoldierRole.ANTI_TANK && rockets < maxRockets() && getTarget() == null && tickCount % ROCKET_RESUPPLY == 0) rockets++;
        if ((tickCount + getId()) % 40 == 0) updateLead();
        // Waffe aus einem Paket, das nicht mehr da ist (Warzone bis 0.28.1): gegen eine der Rolle tauschen
        if ((tickCount + getId()) % 100 == 0 && de.masbw.combat.TaczGuns.missing(getMainHandItem()))
            setItemSlot(EquipmentSlot.MAINHAND, de.masbw.combat.TaczGuns.pick(role().guns, random, Config.SOLDIER_DAMAGE.get().floatValue()));
        if ((tickCount + getId()) % de.masbw.soldier.Personal.REPORT == 0) report();
        if (role() == SoldierRole.RADIO) tickRadio();
        // im SBW-Fahrzeug: nicht auf dem Fahrersitz hocken, den soll der Spieler haben
        if (tickCount % 20 == 0 && getVehicle() instanceof VehicleEntity v && v.getSeatIndex(this) == 0) {
            for (int i = v.getMaxPassengers() - 1; i > 0; i--) if (v.changeSeat(this, i)) break;
        }
    }

    // ------------------------------------------------------------------ verwundet

    public boolean wounded() {
        return level().isClientSide ? getPose() == Pose.SWIMMING && !isInWaterOrBubble() : wounded;
    }

    public void setWounded(boolean on) {
        if (wounded == on) return;
        wounded = on;
        woundedQuiet = 0;
        setPose(on ? Pose.SWIMMING : Pose.STANDING);
        getNavigation().stop();
        if (!on) rescuer = null;
        else if (owner() instanceof ServerPlayer sp && sp.distanceToSqr(this) < 64 * 64)
            sp.displayClientMessage(Component.translatable("message.masbw.soldier.wounded", getDisplayName()), true);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide) {
            if (wounded) woundedQuiet = 0;
            else if (isAlive() && !isPassenger() && source.getEntity() != null && getHealth() < getMaxHealth() * WOUNDED_AT
                    && Config.WOUNDED_SOLDIERS.get())
                setWounded(true);
        }
        return hit;
    }

    private void tickWounded() {
        if (isPassenger() || getHealth() >= getMaxHealth() * RECOVERED_AT) {
            setWounded(false);
            return;
        }
        if (getPose() != Pose.SWIMMING) setPose(Pose.SWIMMING);
        if (rescuer != null && (!rescuer.isAlive() || rescuer.wounded)) rescuer = null;
        if (++woundedQuiet >= SELF_AID && rescuer == null) firstAid(this, this);
    }

    static void firstAid(SoldierEntity by, LivingEntity patient) {
        float want = patient.getMaxHealth() * (by.role() == SoldierRole.MEDIC ? (by.veteran() ? 1f : 0.8f) : RECOVERED_AT);
        if (patient.getHealth() < want) patient.setHealth(want);
        if (patient instanceof SoldierEntity w) w.setWounded(false);
        by.swing(InteractionHand.OFF_HAND);
        by.level().playSound(null, patient.getX(), patient.getY(), patient.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.NEUTRAL, 1f, 1.1f);
        if (by.level() instanceof ServerLevel sl)
            sl.sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + patient.getBbHeight() + 0.3, patient.getZ(), 3, 0.3, 0.2, 0.3, 0);
    }

    // ------------------------------------------------------------------ Panzerabwehr

    public int rockets() {
        return rockets;
    }

    public void addRocket() {
        rockets = Math.min(maxRockets(), rockets + 1);
    }

    /** Ein SBW-Fahrzeug mit feindlicher Besatzung. */
    public static boolean hostileCrew(VehicleEntity v, Entity of) {
        for (Entity p : v.getPassengers())
            if (p instanceof MercenaryEntity || p instanceof Enemy || (p instanceof Player pl && !pl.getUUID().equals(side(of))
                    && of instanceof SoldierEntity s && s.getTarget() == pl)) return true;
        return false;
    }

    /** Was eine Rakete verdient: ein Fahrzeug mit feindlicher Besatzung in Reichweite oder ein großes Monster. */
    @Nullable
    public Entity antiTankTarget() {
        LivingEntity t = getTarget();
        if (t != null && t.getVehicle() instanceof VehicleEntity v && rocketWorthy(v)) return v;
        if (t != null && t instanceof Enemy && t.getMaxHealth() >= 60 && inRocketRange(t) && clearShot(t)) return t;
        if (holdFire) return null;
        Entity best = null;
        double bd = Double.MAX_VALUE;
        for (VehicleEntity v : level().getEntitiesOfClass(VehicleEntity.class, getBoundingBox().inflate(ROCKET_RANGE), this::rocketWorthy)) {
            double d = distanceToSqr(v);
            if (d < bd) {
                bd = d;
                best = v;
            }
        }
        return best;
    }

    private boolean rocketWorthy(VehicleEntity v) {
        return v.isAlive() && hostileCrew(v, this) && inRocketRange(v) && clearShot(v);
    }

    private boolean inRocketRange(Entity e) {
        double d = distanceTo(e);
        return d >= ROCKET_MIN && d <= ROCKET_RANGE;
    }

    private boolean clearShot(Entity e) {
        Vec3 c = e.getBoundingBox().getCenter();
        HitResult hit = level().clip(new ClipContext(getEyePosition(), c, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return (hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceTo(c) < e.getBbWidth() * 0.6 + 1) && mayGrenade(c);
    }

    /**
     * Ein Javelin (SBW) auf das Ziel: der Flugkörper sucht es selbst; ab 40 Blöcken im Überkopfangriff auf das dünne Dach,
     * näher dran im Direktflug.
     */
    void fireRocket(Entity target, ItemStack tube) {
        if (!(level() instanceof ServerLevel sl) || rockets <= 0 || !SbwGuns.isGun(tube)) return;
        GunData d = GunData.from(tube);
        SbwGuns.topUp(d);
        if (!d.hasEnoughAmmoToShoot(this)) d.reloadAmmo(null);
        Vec3 eye = getEyePosition();
        Vec3 c = target.getBoundingBox().getCenter();
        d.selectedFireMode.set(c.distanceTo(eye) >= 40 ? 1 : 0);
        Vec3 dir = c.subtract(eye).normalize();
        // SBW hebt den Flugkörper beim Start um 0,3 an: so viel tiefer anlegen
        Vec3 look = new Vec3(dir.x, dir.y - 0.3, dir.z).normalize();
        lookAt(target, 360f, 360f);
        setYRot((float) Math.toDegrees(Math.atan2(-look.x, look.z)));
        setXRot((float) -Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, look.y)))));
        d.shoot(new ShootParameters(this, this, sl, eye, dir, d, 0, true, target.getUUID(), c));
        d.save();
        rockets--;
        rocketCooldown = ROCKET_COOLDOWN;
    }

    // ------------------------------------------------------------------ Pionier

    @Nullable
    public VehicleEntity repairJob() {
        VehicleEntity best = null;
        double bd = Double.MAX_VALUE;
        for (VehicleEntity v : level().getEntitiesOfClass(VehicleEntity.class, getBoundingBox().inflate(REPAIR_RADIUS),
                v -> v.isAlive() && v.getHealth() > 0 && v.getHealth() < v.getMaxHealth() * 0.85f && !hostileCrew(v, this))) {
            double d = distanceToSqr(v);
            if (d < bd) {
                bd = d;
                best = v;
            }
        }
        return best;
    }

    public static double gapTo(Entity s, Entity v) {
        var b = v.getBoundingBox();
        double dx = Math.max(Math.max(b.minX - s.getX(), 0), s.getX() - b.maxX);
        double dz = Math.max(Math.max(b.minZ - s.getZ(), 0), s.getZ() - b.maxZ);
        double dy = Math.max(Math.max(b.minY - s.getY() - s.getBbHeight(), 0), s.getY() - b.maxY);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    // ------------------------------------------------------------------ Funker

    public boolean clearOfFriends(Vec3 at, double r) {
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r)))
            if (e == this || allied(this, e)) return false;
        return true;
    }

    private void tickRadio() {
        if (radioCooldown > 0) radioCooldown--;
        if (strikeAt != null) {
            if (--strikeDelay > 0) return;
            Vec3 p = strikeAt.add(random.nextGaussian() * 3.5, 0, random.nextGaussian() * 3.5);
            if (clearOfFriends(p, DANGER_CLOSE - 3) && level() instanceof ServerLevel sl) {
                MortarShellEntity shell = new MortarShellEntity(this, sl, 40f, 40f, 5f);
                shell.setPos(p.x, p.y + 60, p.z);
                shell.setDeltaMovement(0, -2.0, 0);
                sl.addFreshEntity(shell);
            }
            strikeDelay = STRIKE_INTERVAL;
            if (--strikeShells <= 0) strikeAt = null;
            return;
        }
        LivingEntity t = getTarget();
        if (radioCooldown > 0 || t == null || !t.isAlive() || (tickCount + getId()) % 10 != 0) return;
        double d = distanceTo(t);
        if (d < RADIO_MIN || d > RADIO_RANGE || !hasLineOfSight(t) || !clearOfFriends(t.position(), DANGER_CLOSE)) return;
        callStrike(t.position());
    }

    public void callStrike(Vec3 at) {
        strikeAt = at;
        strikeShells = STRIKE_SHELLS;
        strikeDelay = STRIKE_DELAY;
        radioCooldown = veteran() ? VETERAN_RADIO_COOLDOWN : RADIO_COOLDOWN;
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.NEUTRAL, 1f, 0.6f);
        if (owner() instanceof ServerPlayer sp && sp.distanceToSqr(this) < 200 * 200)
            sp.displayClientMessage(Component.translatable("message.masbw.soldier.radio_strike", getDisplayName(),
                    (int) Math.round(Math.sqrt(distanceToSqr(at)))), true);
    }

    // ------------------------------------------------------------------ ArmedMob

    @Override
    public PathfinderMob self() {
        return this;
    }

    @Override
    public int grenades() {
        return grenades;
    }

    @Override
    public void setGrenades(int n) {
        grenades = n;
    }

    @Override
    public float spread(boolean moving) {
        // mit jedem Rang 8 % ruhiger (Feldwebel: 68 % der Streuung eines Rekruten)
        return (role().spread + (moving ? 0.8f : 0f)) * (1f - 0.08f * rank()) * (led ? LED_SPREAD : 1f);
    }

    // ------------------------------------------------------------------ Erfahrung und Rang

    /** Ab diesem Rang (Unteroffizier) hat jede Rolle ihren Vorteil, siehe {@link #veteran()}. */
    public static final int VETERAN_RANK = 3;
    /** So weit macht ein Feldwebel die Soldaten seines Kommandeurs ruhiger (Streuung × {@link #LED_SPREAD}). */
    public static final double LEAD_RANGE = 24;
    public static final float LED_SPREAD = 0.9f;
    /** Panzerabwehr: Flugkörper eines Veteranen. */
    public static final int VETERAN_ROCKETS = 4;
    /** Funker: Pause zwischen zwei Mörserschlägen eines Veteranen. */
    public static final int VETERAN_RADIO_COOLDOWN = 700;
    private boolean led;

    /**
     * Unteroffizier oder Feldwebel: Schützen feuern längere Stöße, MG-Schützen halten doppelt so stark nieder,
     * Scharfschützen treffen bis 90 statt 70 Blöcke, Sanitäter flicken schneller und ganz, Panzerabwehr trägt 4 Flugkörper,
     * Pioniere reparieren doppelt so schnell, Funker rufen fast doppelt so oft Mörserfeuer.
     */
    public boolean veteran() {
        return rank() >= VETERAN_RANK;
    }

    /** Ein Feldwebel desselben Kommandeurs in der Nähe (alle zwei Sekunden neu nachgesehen). */
    public boolean led() {
        return led;
    }

    public void updateLead() {
        led = false;
        if (ownerId == null) return;
        for (SoldierEntity o : level().getEntitiesOfClass(SoldierEntity.class, getBoundingBox().inflate(LEAD_RANGE),
                o -> o != this && o.isAlive() && ownerId.equals(o.ownerId) && o.rank() >= RANK_XP.length - 1)) {
            led = true;
            return;
        }
    }

    public int maxRockets() {
        return veteran() ? VETERAN_ROCKETS : MAX_ROCKETS;
    }

    /** Abschüsse bis zum Rang: Rekrut, Gefreiter, Obergefreiter, Unteroffizier, Feldwebel. */
    public static final int[] RANK_XP = {0, 10, 30, 75, 150};
    /** Mehr Leben je Rang. */
    public static final float HEALTH_PER_RANK = 4f;
    private static final UUID RANK_HEALTH = UUID.fromString("6f1c2d34-5b8e-4a7d-9c21-0e5f3a8b7d10");
    static final String[] SURNAMES = {"Müller", "Schmidt", "Schneider", "Fischer", "Weber", "Meyer", "Wagner", "Becker",
            "Schulz", "Hoffmann", "Koch", "Richter", "Klein", "Wolf", "Schröder", "Neumann", "Schwarz", "Braun", "Zimmermann",
            "Krüger", "Hartmann", "Lange", "Werner", "Krause", "Lehmann", "Köhler", "Maier", "Herrmann", "Walter", "König",
            "Huber", "Kaiser", "Fuchs", "Peters", "Lang", "Scholz", "Möller", "Weiß", "Jung", "Hahn", "Vogel", "Keller",
            "Günther", "Frank", "Berger", "Winkler", "Roth", "Beck", "Lorenz", "Baumann", "Franke", "Albrecht", "Ludwig",
            "Winter", "Simon", "Kraus", "Böhm", "Schuster", "Jäger", "Otto", "Sommer", "Brandt", "Haas", "Graf"};
    private int xp, kills;

    public int kills() {
        return kills;
    }

    /** Ein Abschuss für die Personalakte (die Erfahrung kommt über {@link #gainXp}). */
    public void addKill() {
        kills++;
    }

    /** Meldung an die Personalakte: Stand, Ort und Auftrag. */
    public void report() {
        int o = onPost() ? de.masbw.soldier.Personal.POST : inTrupp ? de.masbw.soldier.Personal.TRUPP
                : order() == Order.HOLD ? de.masbw.soldier.Personal.HOLD : de.masbw.soldier.Personal.FOLLOW;
        de.masbw.soldier.Personal.report(this, o);
    }

    /** Neuer Name vom Lagetisch; leer: wieder „Rang Nachname“. */
    public void rename(String name) {
        if (name.isEmpty()) {
            setCustomName(null);
            givenName = "";
            applyRank();
        } else setCustomName(Component.literal(name));
    }

    @Override
    public void remove(RemovalReason reason) {
        // endgültig gefallen oder entfernt (nicht ins Lazarett, nicht nur entladen): aus der Personalakte
        if (reason.shouldDestroy() && level() instanceof ServerLevel sl && ownerId != null
                && de.masbw.soldier.Lazarett.get(sl).patients.stream().noneMatch(pt -> getUUID().equals(pt.entity.hasUUID("UUID") ? pt.entity.getUUID("UUID") : null))
                && !de.masbw.soldier.Einsatz.holds(sl, getUUID()))
            de.masbw.soldier.Personal.strike(sl, getUUID());
        super.remove(reason);
    }
    private String surname = "";
    /** Der Name, den das Addon zuletzt vergeben hat; hat der Spieler umbenannt (Namensschild), bleibt sein Name. */
    private String givenName = "";

    public int xp() {
        return xp;
    }

    public int rank() {
        int r = 0;
        for (int i = 0; i < RANK_XP.length; i++) if (xp >= RANK_XP[i]) r = i;
        return r;
    }

    /** Fester Soldat (angeworben, keine Besatzung): bekommt Namen, Rang und Lazarett. */
    public boolean regular() {
        return ownerId != null && garrison == 0;
    }

    /** Ein Abschuss: Erfahrung (Söldner und Fahrzeuge zählen dreifach), bei neuem Rang Beförderung. */
    public void gainXp(int n) {
        int before = rank();
        xp += n;
        if (rank() > before) {
            applyRank();
            if (owner() instanceof ServerPlayer sp)
                sp.sendSystemMessage(Component.translatable("message.masbw.soldier.promoted", surname,
                        Component.translatable("rank.masbw." + rank())));
            if (owner() instanceof ServerPlayer sp && rank() == VETERAN_RANK)
                sp.sendSystemMessage(Component.translatable("message.masbw.soldier.veteran." + role().name().toLowerCase(java.util.Locale.ROOT), surname));
            if (owner() instanceof ServerPlayer sp && rank() == RANK_XP.length - 1)
                sp.sendSystemMessage(Component.translatable("message.masbw.soldier.veteran.leader", surname));
            playSound(SoundEvents.PLAYER_LEVELUP, 0.5f, 1.2f);
        }
    }

    /** Für Tests und Befehle: Erfahrung setzen. */
    public void setXp(int n) {
        xp = n;
        applyRank();
    }

    /** Name „Rang Nachname“ und das Leben des Rangs. */
    void applyRank() {
        if (!regular()) return;
        if (surname.isEmpty()) surname = SURNAMES[random.nextInt(SURNAMES.length)];
        String current = getCustomName() == null ? "" : getCustomName().getString();
        if (getCustomName() == null || current.equals(givenName)) {
            Component name = Component.translatable("rank.masbw." + rank()).append(" " + surname);
            setCustomName(name);
            givenName = name.getString();
        }
        var range = getAttribute(Attributes.FOLLOW_RANGE);
        if (range != null && role() == SoldierRole.MARKSMAN) range.setBaseValue(veteran() ? 112.0 : 96.0);
        var hp = getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            hp.removeModifier(RANK_HEALTH);
            if (rank() > 0)
                hp.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(RANK_HEALTH, "masbw rank",
                        HEALTH_PER_RANK * rank(), net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION));
        }
    }

    @Override
    public float[] band() {
        return switch (role()) {
            case MARKSMAN -> new float[]{20, veteran() ? 90 : 70};
            case MACHINE_GUNNER -> new float[]{10, 30};
            case MEDIC -> new float[]{6, 16};
            case ENGINEER -> new float[]{4, 12};
            default -> new float[]{8, 26};
        };
    }

    @Override
    public boolean sniper() {
        return role() == SoldierRole.MARKSMAN;
    }

    @Override
    public boolean holdsGround() {
        return role() == SoldierRole.MACHINE_GUNNER || role() == SoldierRole.MARKSMAN;
    }

    @Override
    public int burst(RandomSource rnd) {
        if (role() == SoldierRole.MACHINE_GUNNER) return 8 + rnd.nextInt(8);
        return role() == SoldierRole.RIFLEMAN && veteran() ? 5 + rnd.nextInt(4) : 3 + rnd.nextInt(3);
    }

    @Nullable
    @Override
    public Vec3 post() {
        return order() == Order.HOLD ? post : null;
    }

    @Override
    public boolean takesCover() {
        return true;
    }

    @Override
    public boolean mayGrenade(Vec3 at) {
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(6)))
            if (e == this || allied(this, e)) return false;
        return true;
    }

    @Override
    public SoundSource soundSource() {
        return SoundSource.NEUTRAL;
    }

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.NEUTRAL;
    }

    // ------------------------------------------------------------------ Interaktion

    /** Kommandeur: leere Hand = folgen/halten umschalten; mit einer TaCZ-Waffe in der Hand tauscht er seine dagegen. */
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!player.getUUID().equals(ownerId)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        boolean client = level().isClientSide;
        if (de.masbw.combat.TaczGuns.isGun(held)) {
            if (!client) {
                ItemStack mine = de.masbw.combat.TaczGuns.forDrop(getMainHandItem());
                ItemStack given = held.copy();
                de.masbw.combat.TaczGuns.topUp(given);
                setItemSlot(EquipmentSlot.MAINHAND, given);
                setDropChance(EquipmentSlot.MAINHAND, 0f);
                player.setItemInHand(hand, mine);
                player.displayClientMessage(Component.translatable("message.masbw.soldier.swap", getDisplayName(),
                        getMainHandItem().getHoverName()), true);
                playSound(SoundEvents.ARMOR_EQUIP_IRON, 1f, 1f);
            }
            return InteractionResult.sidedSuccess(client);
        }
        // Rüstung: anziehen (die alte bekommst du zurück); schleichend mit leerer Hand alles ausziehen
        EquipmentSlot armorSlot = held.isEmpty() ? null : Mob.getEquipmentSlotForItem(held);
        if (armorSlot != null && armorSlot.getType() == EquipmentSlot.Type.ARMOR) {
            if (!client) {
                ItemStack old = getItemBySlot(armorSlot);
                ItemStack given = held.split(1);
                setItemSlot(armorSlot, given);
                setDropChance(armorSlot, 0f);
                if (!old.isEmpty() && !player.getInventory().add(old)) player.drop(old, false);
                player.displayClientMessage(Component.translatable("message.masbw.soldier.armor", getDisplayName(), given.getHoverName()), true);
                playSound(SoundEvents.ARMOR_EQUIP_GENERIC, 1f, 1f);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.isEmpty() && player.isShiftKeyDown()) {
            if (!client) {
                int n = 0;
                for (EquipmentSlot sl : EquipmentSlot.values()) {
                    if (sl.getType() != EquipmentSlot.Type.ARMOR || getItemBySlot(sl).isEmpty()) continue;
                    ItemStack old = getItemBySlot(sl);
                    setItemSlot(sl, ItemStack.EMPTY);
                    if (!player.getInventory().add(old)) player.drop(old, false);
                    n++;
                }
                player.displayClientMessage(Component.translatable(n > 0 ? "message.masbw.soldier.armor_off" : "message.masbw.soldier.armor_none",
                        getDisplayName()), true);
                if (n > 0) playSound(SoundEvents.ARMOR_EQUIP_LEATHER, 1f, 1f);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.getItem() instanceof de.masbw.soldier.RadioItem && !onPost()) {
            if (!client && player instanceof ServerPlayer sp) {
                setInTrupp(!inTrupp);
                player.displayClientMessage(Component.translatable(inTrupp ? "message.masbw.trupp.joined" : "message.masbw.trupp.left",
                        getDisplayName(), trupp(sp).size()), true);
                playSound(SoundEvents.VILLAGER_YES, 0.6f, inTrupp ? 0.8f : 0.6f);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.isEmpty() && onPost()) {
            if (!client) player.displayClientMessage(Component.translatable("message.masbw.soldier.on_post", getDisplayName()), true);
            return InteractionResult.sidedSuccess(client);
        }
        if (held.isEmpty()) {
            if (!client) {
                if (order() == Order.FOLLOW) orderHold(position());
                else orderFollow();
                player.displayClientMessage(Component.translatable(order() == Order.HOLD
                        ? "message.masbw.soldier.hold" : "message.masbw.soldier.follow", getDisplayName()), true);
                playSound(SoundEvents.VILLAGER_YES, 0.6f, 0.7f);
            }
            return InteractionResult.sidedSuccess(client);
        }
        return InteractionResult.PASS;
    }

    @Override
    public void die(DamageSource cause) {
        // feste Soldaten fallen nicht: ab ins Lazarett
        if (!level().isClientSide && de.masbw.soldier.Lazarett.admit(this)) return;
        if (!level().isClientSide && owner() instanceof ServerPlayer sp)
            sp.sendSystemMessage(Component.translatable("message.masbw.soldier.fallen", getDisplayName(),
                    Component.translatable("soldier_role.masbw." + role().id())));
        super.die(cause);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    public SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerId != null) tag.putUUID("Owner", ownerId);
        if (wounded) tag.putBoolean("Wounded", true);
        tag.putString("Role", role().id());
        tag.putString("Order", order().name());
        if (guardPost != null) tag.putString("GuardPost", guardPost);
        if (garrison != 0) tag.putInt("Garrison", garrison);
        if (post != null) {
            tag.putDouble("PostX", post.x);
            tag.putDouble("PostY", post.y);
            tag.putDouble("PostZ", post.z);
        }
        tag.putInt("Grenades", grenades);
        tag.putInt("Xp", xp);
        tag.putInt("Kills", kills);
        tag.putString("Surname", surname);
        tag.putString("GivenName", givenName);
        tag.putInt("Rockets", rockets);
        tag.putInt("RadioCooldown", radioCooldown);
        if (inTrupp) tag.putBoolean("Trupp", true);
        if (holdFire) tag.putBoolean("HoldFire", true);
        if (!Float.isNaN(sectorYaw)) {
            tag.putFloat("SectorYaw", sectorYaw);
            tag.putFloat("SectorHalf", sectorHalf);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        ownerId = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        entityData.set(OWNER, Optional.ofNullable(ownerId));
        for (SoldierRole r : SoldierRole.values()) if (r.id().equals(tag.getString("Role"))) entityData.set(ROLE, r.ordinal());
        entityData.set(ORDER, "HOLD".equals(tag.getString("Order")) ? 1 : 0);
        post = tag.contains("PostX") ? new Vec3(tag.getDouble("PostX"), tag.getDouble("PostY"), tag.getDouble("PostZ")) : null;
        guardPost = tag.contains("GuardPost") ? tag.getString("GuardPost") : null;
        sectorYaw = tag.contains("SectorYaw") ? tag.getFloat("SectorYaw") : Float.NaN;
        sectorHalf = tag.getFloat("SectorHalf");
        garrison = tag.getInt("Garrison");
        grenades = tag.getInt("Grenades");
        xp = tag.getInt("Xp");
        kills = tag.getInt("Kills");
        surname = tag.getString("Surname");
        givenName = tag.getString("GivenName");
        // ältere feste Soldaten bekommen beim Laden Namen und Rang (ein selbst gegebener Name bleibt)
        if (regular() && (surname.isEmpty() || getCustomName() == null)) applyRank();
        rockets = tag.getInt("Rockets");
        radioCooldown = tag.getInt("RadioCooldown");
        inTrupp = tag.getBoolean("Trupp");
        holdFire = tag.getBoolean("HoldFire");
        if (tag.getBoolean("Wounded")) setWounded(true);
    }

    // ------------------------------------------------------------------ Ziele

    /**
     * Folgt dem Kommandeur in Formation: zwei schräg hinter ihm links und rechts, einer dahinter als Rückendeckung, weitere
     * in einer zweiten Reihe. Die Formation richtet sich nach seiner Laufrichtung, nicht nach dem Blick. Bleibt er stehen,
     * sichern alle nach außen (die Rückendeckung nach hinten); im Laufen schaut die Rückendeckung immer wieder zurück.
     * Drinnen oder wo der Platz nicht passt, gehen sie in Reihe hintereinander, jeder hinter seinem Vordermann, statt
     * sich im Flur zu stauen. Wer über 40 Blöcke zurückbleibt, holt per Teleport auf.
     */
    static class FollowGoal extends Goal {
        /** Plätze rechts (+) und hinten (+) vom Kommandeur aus, in Blöcken. */
        static final double[][] SLOTS = {{-2.5, 2.5}, {2.5, 2.5}, {0, 5}, {-4.5, 5}, {4.5, 5}, {-2.5, 7.5}, {2.5, 7.5}, {0, 9}};
        /** Wohin jeder Platz beim Sichern schaut (Grad, 0 = Laufrichtung, positiv = rechts). */
        static final double[] SECTOR = {-45, 45, 180, -100, 100, -150, 150, 0};
        /** Ab dieser Entfernung zum Kommandeur (Blöcke) holt ein festhängender Soldat per Teleport auf. */
        public static final double CATCH_UP_RANGE = 12;
        /** So lange (Ticks) muss er dafür festhängen: drei Sekunden. */
        public static final int CATCH_UP_TICKS = 60;

        private final SoldierEntity s;
        private LivingEntity owner;
        private int repath, slot, still;
        private double heading;
        private Vec3 lastOwner;
        /** Seit wann (Spielzeit) er weit weg ist und nicht vorankommt; seine Stelle dabei. */
        private long stuckSince = -1;
        @Nullable private Vec3 stuckAt;
        @Nullable private Entity leader;

        FollowGoal(SoldierEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (s.order() != Order.FOLLOW || s.isPassenger() || s.boardTarget != null) return false;
            owner = s.owner();
            return owner != null && !owner.isSpectator() && !(s.getTarget() != null && s.distanceToSqr(owner) < 14 * 14);
        }

        @Override
        public boolean canContinueToUse() {
            return s.order() == Order.FOLLOW && owner != null && owner.isAlive() && !s.isPassenger() && s.boardTarget == null
                    && !owner.isSpectator() && !(s.getTarget() != null && s.distanceToSqr(owner) < 14 * 14);
        }

        @Override
        public void start() {
            repath = 0;
            lastOwner = owner.position();
            heading = owner.getYRot();
        }

        @Override
        public void stop() {
            s.getNavigation().stop();
        }

        @Override
        public void tick() {
            // Laufrichtung des Kommandeurs (nur wenn er sich wirklich bewegt)
            Vec3 now = owner.position(), moved = now.subtract(lastOwner);
            if (moved.horizontalDistanceSqr() > 0.04) {
                heading = Mth.wrapDegrees((float) (Mth.atan2(moved.z, moved.x) * Mth.RAD_TO_DEG) - 90f);
                lastOwner = now;
                still = 0;
            } else still++;
            if (--repath > 0) {
                look();
                return;
            }
            repath = 10;
            if (s.distanceToSqr(owner) > 40 * 40 && !owner.isPassenger()) {
                teleportNear(owner);
                return;
            }
            if (stuck()) {
                teleportNear(owner);
                stuckSince = -1;
                return;
            }
            placeInFormation();
            Vec3 to = target();
            s.formationSpot = to;
            double d = s.position().distanceToSqr(to);
            if (d > 1.5 * 1.5) s.getNavigation().moveTo(to.x, to.y, to.z, d > 10 * 10 ? 1.3 : d > 4 * 4 ? 1.1 : 0.9);
            else s.getNavigation().stop();
            look();
        }

        /**
         * Hängt er fest? Mehr als {@link #CATCH_UP_RANGE} Blöcke vom Kommandeur weg und seit {@link #CATCH_UP_TICKS}
         * Ticks kaum einen Block vorangekommen (eine Wand, ein Zaun, eine Tür, die er nicht aufbekommt): dann holt er auf.
         */
        private boolean stuck() {
            long now = s.level().getGameTime();
            if (s.distanceToSqr(owner) <= CATCH_UP_RANGE * CATCH_UP_RANGE || owner.isPassenger() || s.getTarget() != null) {
                stuckSince = -1;
                return false;
            }
            if (stuckSince < 0 || stuckAt == null || s.position().distanceToSqr(stuckAt) > 1.0) {
                stuckSince = now;
                stuckAt = s.position();
                return false;
            }
            return now - stuckSince >= CATCH_UP_TICKS;
        }

        /** Welcher Platz: nach der Reihenfolge unter den folgenden Soldaten des Kommandeurs in der Nähe. */
        private void placeInFormation() {
            List<SoldierEntity> mates = s.level().getEntitiesOfClass(SoldierEntity.class, owner.getBoundingBox().inflate(48),
                    o -> o.isAlive() && o.garrison == 0 && o.order() == Order.FOLLOW && !o.isPassenger()
                            && java.util.Objects.equals(o.ownerId, s.ownerId));
            mates.sort(java.util.Comparator.comparing(o -> o.getUUID()));
            slot = Math.max(0, mates.indexOf(s));
            leader = slot == 0 ? owner : mates.get(slot - 1);
        }

        /** Der Platz in der Formation; drinnen oder wenn er nicht begehbar ist: hinter dem Vordermann. */
        private Vec3 target() {
            double[] off = SLOTS[Math.min(slot, SLOTS.length - 1)];
            double r = Math.toRadians(heading);
            // rechts = (-cos, -sin), hinten = (sin, -cos) bei Minecraft-Gierwinkel
            double x = owner.getX() - Math.cos(r) * off[0] + Math.sin(r) * off[1];
            double z = owner.getZ() - Math.sin(r) * off[0] - Math.cos(r) * off[1];
            BlockPos p = BlockPos.containing(x, owner.getY(), z);
            boolean indoors = !s.level().canSeeSky(owner.blockPosition().above());
            BlockPos ok = indoors ? null : standable(p);
            if (ok != null) return Vec3.atBottomCenterOf(ok);
            // in Reihe: 2 Blöcke hinter dem Vordermann
            Entity l = leader == null ? owner : leader;
            Vec3 back = s.position().subtract(l.position());
            back = back.horizontalDistanceSqr() < 1e-4 ? Vec3.ZERO : back.normalize().scale(2.0);
            return l.position().add(back);
        }

        @Nullable
        private BlockPos standable(BlockPos p) {
            for (int dy : new int[]{0, 1, -1}) {
                BlockPos q = p.above(dy);
                if (s.level().getBlockState(q.below()).isSolid() && s.level().getBlockState(q).getCollisionShape(s.level(), q).isEmpty()
                        && s.level().getBlockState(q.above()).getCollisionShape(s.level(), q.above()).isEmpty()
                        && s.level().getFluidState(q).isEmpty()) return q;
            }
            return null;
        }

        /** Sichern: steht der Kommandeur, schaut jeder in seinen Bereich; die Rückendeckung schaut auch im Laufen zurück. */
        private void look() {
            boolean rear = slot == 2;
            double sector;
            if (still > 30 && s.getNavigation().isDone()) sector = SECTOR[Math.min(slot, SECTOR.length - 1)];
            else if (rear && (s.tickCount / 40) % 2 == 1) sector = 180;
            else {
                s.getLookControl().setLookAt(owner, 10f, s.getMaxHeadXRot());
                return;
            }
            double r = Math.toRadians(heading + sector);
            s.getLookControl().setLookAt(s.getX() - Math.sin(r) * 10, s.getEyeY(), s.getZ() + Math.cos(r) * 10, 20f, s.getMaxHeadXRot());
        }

        /** Für Tests: der Platz in der Formation. */
        int slot() {
            return slot;
        }

        private void teleportNear(LivingEntity o) {
            for (int i = 0; i < 12; i++) {
                int dx = s.random.nextInt(7) - 3, dz = s.random.nextInt(7) - 3;
                if (Math.abs(dx) < 2 && Math.abs(dz) < 2) continue;
                BlockPos p = o.blockPosition().offset(dx, 0, dz);
                if (s.level().getBlockState(p.below()).isSolid()
                        && s.level().noCollision(s, s.getBoundingBox().move(Vec3.atBottomCenterOf(p).subtract(s.position())))) {
                    s.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, s.getYRot(), s.getXRot());
                    s.getNavigation().stop();
                    return;
                }
            }
        }
    }

    /** Zurück zum Posten, wenn er außerhalb eines Gefechts abgewandert ist. */
    static class HoldGoal extends Goal {
        private final SoldierEntity s;

        HoldGoal(SoldierEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return s.order() == Order.HOLD && s.post != null && !s.isPassenger() && s.boardTarget == null
                    && s.position().distanceToSqr(s.post) > 1.5 * 1.5;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() && !s.getNavigation().isDone();
        }

        @Override
        public void start() {
            s.getNavigation().moveTo(s.post.x, s.post.y, s.post.z, 1.1);
        }
    }

    /** Geht zum befohlenen SBW-Fahrzeug und steigt ein, wenn noch ein Platz frei ist. */
    static class BoardGoal extends Goal {
        private final SoldierEntity s;
        private int time;

        BoardGoal(SoldierEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return s.boardTarget != null && !s.isPassenger();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() && time < 600;
        }

        @Override
        public void start() {
            time = 0;
        }

        @Override
        public void stop() {
            s.boardTarget = null;
            s.getNavigation().stop();
        }

        @Override
        public void tick() {
            VehicleEntity v = s.boardTarget;
            if (v == null || v.isRemoved()) {
                s.boardTarget = null;
                return;
            }
            time++;
            s.getLookControl().setLookAt(v, 10f, 30f);
            double reach = Math.max(v.getBbWidth(), 2) / 2 + 2.0;
            if (s.distanceToSqr(v) < reach * reach || gapTo(s, v) < 1.5) {
                if (!s.startRiding(v) && s.owner() instanceof ServerPlayer sp)
                    sp.displayClientMessage(Component.translatable("message.masbw.soldier.no_seat", s.getDisplayName()), true);
                s.boardTarget = null;
                return;
            }
            if (time % 10 == 1) s.getNavigation().moveTo(v, 1.25);
        }
    }

    /** Sanitäter: läuft zu verletzten Kameraden oder zum Kommandeur und verbindet sie, auch unter Feuer. */
    static class MedicGoal extends Goal {
        private final SoldierEntity s;
        private LivingEntity patient;
        private int time, work;

        MedicGoal(SoldierEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (s.role() != SoldierRole.MEDIC || s.medicCooldown > 0 || s.isPassenger() || (s.tickCount + s.getId()) % 10 != 0) return false;
            patient = null;
            double best = Double.MAX_VALUE;
            for (LivingEntity e : s.level().getEntitiesOfClass(LivingEntity.class, s.getBoundingBox().inflate(16),
                    e -> e.isAlive() && (e == s || allied(s, e)) && !e.isPassenger() && !(e instanceof SoldierEntity w && w.wounded))) {
                if (e.getHealth() > e.getMaxHealth() * 0.6f) continue;
                double d = e.distanceToSqr(s);
                if (d < best) {
                    best = d;
                    patient = e;
                }
            }
            return patient != null;
        }

        @Override
        public boolean canContinueToUse() {
            return patient != null && patient.isAlive() && time < 200 && s.medicCooldown <= 0;
        }

        @Override
        public void start() {
            time = work = 0;
        }

        @Override
        public void stop() {
            patient = null;
            s.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (patient == null || !patient.isAlive()) return;
            time++;
            s.getLookControl().setLookAt(patient, 30f, 30f);
            if (patient != s && s.distanceToSqr(patient) > 2.5 * 2.5) {
                s.getNavigation().moveTo(patient, 1.3);
                work = 0;
                return;
            }
            s.getNavigation().stop();
            if (++work >= (s.veteran() ? 15 : 25)) {
                patient.heal(s.veteran() ? 12f : 8f);
                s.medicCooldown = s.veteran() ? 100 : 160;
                s.swing(InteractionHand.OFF_HAND);
                s.level().playSound(null, patient.getX(), patient.getY(), patient.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.NEUTRAL, 1f, 1.1f);
                if (s.level() instanceof ServerLevel sl)
                    sl.sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + patient.getBbHeight() + 0.3, patient.getZ(), 3, 0.3, 0.2, 0.3, 0);
                patient = null;
            }
        }
    }

    /** Verwundet am Boden: keine Bewegung, kein Kampf. */
    static class WoundedGoal extends Goal {
        private final SoldierEntity s;

        WoundedGoal(SoldierEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return s.wounded;
        }

        @Override
        public void start() {
            s.getNavigation().stop();
            s.setAggressive(false);
        }

        @Override
        public void tick() {
            s.getNavigation().stop();
        }
    }

    /** Ein Kamerad ist am Boden: der nächste läuft hin, zieht ihn aus der Schusslinie und flickt ihn zusammen. */
    static class RescueGoal extends Goal {
        private final SoldierEntity s;
        private SoldierEntity casualty;
        @Nullable
        private Vec3 safe;
        private boolean dragging;
        private int time, work;

        RescueGoal(SoldierEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (s.wounded || s.isPassenger() || (s.tickCount + s.getId()) % 10 != 0) return false;
            casualty = null;
            double best = RESCUE_RADIUS * RESCUE_RADIUS;
            for (SoldierEntity w : s.level().getEntitiesOfClass(SoldierEntity.class, s.getBoundingBox().inflate(RESCUE_RADIUS),
                    w -> w != s && w.wounded && w.isAlive() && w.rescuer == null && allied(s, w))) {
                double d = w.distanceToSqr(s);
                if (d < best) {
                    best = d;
                    casualty = w;
                }
            }
            return casualty != null;
        }

        @Override
        public boolean canContinueToUse() {
            return casualty != null && casualty.isAlive() && casualty.wounded && casualty.rescuer == s && !s.wounded && time < 600;
        }

        @Override
        public void start() {
            casualty.rescuer = s;
            safe = null;
            dragging = false;
            time = work = 0;
        }

        @Override
        public void stop() {
            if (casualty != null && casualty.rescuer == s) casualty.rescuer = null;
            casualty = null;
            s.getNavigation().stop();
            if (s.getPose() == Pose.CROUCHING) s.setPose(Pose.STANDING);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Nullable
        private LivingEntity threat() {
            LivingEntity t = casualty.getLastHurtByMob();
            if (t == null || !t.isAlive() || allied(s, t)) t = s.getTarget();
            return t != null && t.isAlive() && t.distanceToSqr(casualty) < 64 * 64 ? t : null;
        }

        @Override
        public void tick() {
            if (casualty == null || !casualty.isAlive()) return;
            time++;
            s.getLookControl().setLookAt(casualty, 30f, 30f);
            if (!dragging) {
                if (s.distanceToSqr(casualty) > 1.8 * 1.8) {
                    s.getNavigation().moveTo(casualty, 1.3);
                    return;
                }
                dragging = true;
                safe = safeSpot();
            }
            if (safe != null && s.position().distanceToSqr(safe) > 1.5 * 1.5 && time < 400) {
                if (s.getNavigation().isDone() && !s.getNavigation().moveTo(safe.x, safe.y, safe.z, 0.7)) safe = null;
                Vec3 back = casualty.position().subtract(s.position()).multiply(1, 0, 1);
                Vec3 at = s.position().add(back.lengthSqr() < 1e-4 ? Vec3.ZERO : back.normalize().scale(1.1));
                casualty.moveTo(at.x, s.getY(), at.z, casualty.getYRot(), 0f);
                casualty.setDeltaMovement(Vec3.ZERO);
                return;
            }
            s.getNavigation().stop();
            if (s.getPose() == Pose.STANDING) s.setPose(Pose.CROUCHING);
            if (++work >= (s.role() == SoldierRole.MEDIC ? (s.veteran() ? 18 : 30) : 50)) {
                firstAid(s, casualty);
                if (s.role() == SoldierRole.MEDIC) s.medicCooldown = s.veteran() ? 100 : 160;
                casualty = null;
            }
        }

        @Nullable
        private Vec3 safeSpot() {
            LivingEntity t = threat();
            if (t == null) return null;
            Vec3 eye = t.getEyePosition();
            Vec3 fallback = null;
            for (int i = 0; i < 16; i++) {
                Vec3 p = DefaultRandomPos.getPosAway(s, (int) DRAG_DISTANCE, 4, t.position());
                if (p == null) continue;
                if (fallback == null) fallback = p;
                var hit = s.level().clip(new ClipContext(eye, p.add(0, 1.0, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t));
                if (hit.getType() != HitResult.Type.MISS) return p;
            }
            return fallback;
        }
    }

    /** Panzerabwehr: bleibt stehen, schultert den Javelin (SBW), zielt und feuert auf ein Fahrzeug mit Feindbesatzung. */
    static class AntiTankGoal extends Goal {
        private final SoldierEntity s;
        private Entity aim;
        private int time;
        private ItemStack stowed = ItemStack.EMPTY, tube = ItemStack.EMPTY;

        AntiTankGoal(SoldierEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (s.role() != SoldierRole.ANTI_TANK || s.rockets <= 0 || s.rocketCooldown > 0 || s.isPassenger() || s.wounded
                    || (s.tickCount + s.getId()) % 10 != 0) return false;
            aim = s.antiTankTarget();
            return aim != null;
        }

        @Override
        public boolean canContinueToUse() {
            return aim != null && aim.isAlive() && time < ROCKET_AIM + 15 && !s.isPassenger();
        }

        @Override
        public void start() {
            time = 0;
            s.getNavigation().stop();
            stowed = s.getMainHandItem().copy();
            tube = SbwGuns.create("javelin", 1f);
            if (!tube.isEmpty()) s.setItemSlot(EquipmentSlot.MAINHAND, tube);
        }

        @Override
        public void stop() {
            if (!stowed.isEmpty()) s.setItemSlot(EquipmentSlot.MAINHAND, stowed);
            stowed = ItemStack.EMPTY;
            aim = null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (aim == null) return;
            time++;
            Vec3 c = aim.getBoundingBox().getCenter();
            s.getLookControl().setLookAt(c.x, c.y, c.z, 30f, 30f);
            if (time == ROCKET_AIM) {
                if (s.clearShot(aim)) s.fireRocket(aim, s.getMainHandItem());
                else s.rocketCooldown = 20;
            }
        }
    }

    /** Pionier: geht zu einem beschädigten SBW-Fahrzeug der eigenen Seite und flickt es Stück für Stück. */
    static class RepairGoal extends Goal {
        private final SoldierEntity s;
        private VehicleEntity v;
        private int time, work;

        RepairGoal(SoldierEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (s.role() != SoldierRole.ENGINEER || s.isPassenger() || s.getTarget() != null || (s.tickCount + s.getId()) % 10 != 0)
                return false;
            v = s.repairJob();
            return v != null;
        }

        @Override
        public boolean canContinueToUse() {
            return v != null && v.isAlive() && v.getHealth() > 0 && v.getHealth() < v.getMaxHealth() && time < 600 && !s.isPassenger();
        }

        @Override
        public void start() {
            time = work = 0;
        }

        @Override
        public void stop() {
            v = null;
            s.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (v == null) return;
            time++;
            Vec3 c = v.getBoundingBox().getCenter();
            s.getLookControl().setLookAt(c.x, Math.min(c.y, s.getEyeY()), c.z, 30f, 30f);
            if (gapTo(s, v) > 2.0) {
                if (time % 10 == 1) s.getNavigation().moveTo(c.x, v.getY(), c.z, 1.2);
                work = 0;
                return;
            }
            s.getNavigation().stop();
            if (time % 8 == 0) {
                s.swing(InteractionHand.MAIN_HAND);
                s.level().playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.35f, 1.5f);
            }
            if (++work >= (s.veteran() ? REPAIR_TICKS / 2 : REPAIR_TICKS)) {
                v.heal(v.getMaxHealth() * REPAIR_STEP);
                work = 0;
                if (s.level() instanceof ServerLevel sl)
                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, c.x, c.y + 0.5, c.z, 6, 0.8, 0.4, 0.8, 0);
            }
        }
    }

    /** Nimmt sich vor, was den Kommandeur angreift und was der Kommandeur angreift. */
    static class DefendOwnerGoal extends TargetGoal {
        private final SoldierEntity s;
        private LivingEntity found;
        private int lastHurtBy, lastHurt;

        DefendOwnerGoal(SoldierEntity s) {
            super(s, false);
            this.s = s;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (!((Object) s.owner() instanceof LivingEntity o)) return false;
            LivingEntity by = o.getLastHurtByMob();
            if (by != null && o.getLastHurtByMobTimestamp() != lastHurtBy && usable(by)) {
                found = by;
                lastHurtBy = o.getLastHurtByMobTimestamp();
                return true;
            }
            LivingEntity hit = o.getLastHurtMob();
            if (hit != null && o.getLastHurtMobTimestamp() != lastHurt && usable(hit)) {
                found = hit;
                lastHurt = o.getLastHurtMobTimestamp();
                return true;
            }
            return false;
        }

        private boolean usable(LivingEntity t) {
            return t.isAlive() && !allied(s, t) && !(t instanceof Player p && p.getUUID().equals(s.ownerId))
                    && canAttack(t, TargetingConditions.DEFAULT) && s.distanceToSqr(t) < 48 * 48;
        }

        @Override
        public void start() {
            s.setTarget(found);
            super.start();
        }
    }
}
