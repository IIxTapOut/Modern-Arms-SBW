package de.masbw.entity;

import de.masbw.Config;
import de.masbw.combat.ArmedMob;
import de.masbw.combat.GunFightGoal;
import de.masbw.combat.SbwGuns;
import de.masbw.combat.TaczGuns;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;

import java.util.EnumSet;
import java.util.List;

/**
 * Bewaffneter Söldner mit einer SBW-Waffe. Kämpft wie ein Soldat (Abstand, Ausweichen, Deckung, Flanke, Granaten),
 * zielt aber schlechter, und seine Waffe macht weniger Schaden (einstellbar) – gefährlich, aber schlagbar.
 */
public class MercenaryEntity extends Monster implements ArmedMob, net.minecraft.world.item.trading.Merchant {
    private static final List<String> PISTOLS = de.masbw.combat.Warzone.with(List.of("glock_17", "m1911", "cz75", "m9a4"), de.masbw.combat.Warzone.PISTOLS);
    private static final List<String> SMGS = de.masbw.combat.Warzone.with(List.of("uzi", "ump45", "hk_mp5a5", "tec_9"), de.masbw.combat.Warzone.SMGS_EAST);
    private static final List<String> RIFLES = de.masbw.combat.Warzone.with(List.of("ak47", "ak74m", "sks_tactical", "type_81", "qbz_95"), de.masbw.combat.Warzone.RIFLES_EAST);
    private static final List<String> SHOTGUNS = de.masbw.combat.Warzone.with(List.of("m870", "db_short", "m1897"), de.masbw.combat.Warzone.SHOTGUNS);
    /** Söldner-Schrotflinten: zusätzlicher Schadensfaktor zum Söldnerschaden (Spielgefühl casual). */
    public static final float SHOTGUN_DAMAGE = 0.25f;

    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(MercenaryEntity.class, EntityDataSerializers.INT);
    /** Plünderer: einfache Waffen, wenig Leben, eigenes Aussehen (siehe {@link #makeLooter}). */
    private static final EntityDataAccessor<Boolean> LOOTER = SynchedEntityData.defineId(MercenaryEntity.class, EntityDataSerializers.BOOLEAN);
    /** Die Nation (Ordinalzahl), -1: ein Bandit ohne Nation. */
    private static final EntityDataAccessor<Integer> NATION = SynchedEntityData.defineId(MercenaryEntity.class, EntityDataSerializers.INT);
    /** Von dir oder deinen Soldaten angegriffen: wehrt sich, auch wenn seine Nation neutral ist. */
    private boolean provoked;
    private int lastRepHit = -1000;
    /** Für welche Rufstufe die Angebote des Quartiermeisters einer Nation gemacht sind (-1: noch keine). */
    private int offersTier = -1;
    /** Waffen der Plünderer: Pistolen, billige MPs, alte Gewehre, keine Schrotflinten. */
    public static final List<String> LOOTER_GUNS = de.masbw.combat.Warzone.with(List.of("glock_17", "m1911", "cz75", "uzi", "tec_9",
            "sks_tactical", "kar98"), de.masbw.combat.Warzone.PISTOLS);
    /** Schaden der Plünderer gegenüber Söldnern, und ihr Leben. */
    public static final float LOOTER_DAMAGE = 0.75f, LOOTER_HEALTH = 18f;
    private boolean roleFixed;
    private int bandages, grenades;
    /** Ziel eines Überfalls (Dorf, Basis): ohne Gegner drängt er dorthin. */
    @org.jetbrains.annotations.Nullable
    private net.minecraft.core.BlockPos raidCenter;
    /** Mitte eines Rings, auf dem er patrouilliert (Mörsertrupp, Fahrzeugbesatzung), mit Radius; null: keine Patrouille. */
    @org.jetbrains.annotations.Nullable
    private net.minecraft.world.phys.Vec3 patrolCenter;
    private double patrolRadius;
    /** Zu welchem Söldnerposten er gehört (0: keinem). Ein friedlicher Posten greift niemanden an. */
    private int post;
    /** Der Händler eines Handelspostens. */
    private boolean trader;
    @org.jetbrains.annotations.Nullable
    private net.minecraft.world.item.trading.MerchantOffers offers;
    @org.jetbrains.annotations.Nullable
    private Player tradingPlayer;
    private long restocked;

    public int postId() {
        return post;
    }

    public void setPost(int id) {
        post = id;
        setPersistenceRequired();
    }

    /**
     * Friedlich: greift weder dich noch deine Soldaten an. Ein Bandit nur, wenn er zu einem friedlichen Posten gehört
     * (alte Welten); ein Soldat einer Nation, solange ihr Ruf nicht feindlich ist, er nicht angegriffen wurde und sein
     * Stützpunkt (wenn er einen hat) friedlich ist.
     */
    public boolean neutral() {
        if (!(level() instanceof ServerLevel sl)) return nation() != null && !provoked;
        de.masbw.nation.Nation n = nation();
        if (n != null) return !provoked && (post == 0 || de.masbw.fob.MercPosts.neutral(sl, post))
                && de.masbw.nation.NationData.get(sl).standing(n) != de.masbw.nation.NationData.Standing.HOSTILE;
        return post != 0 && de.masbw.fob.MercPosts.neutral(sl, post);
    }

    @org.jetbrains.annotations.Nullable
    public de.masbw.nation.Nation nation() {
        return de.masbw.nation.Nation.byOrdinal(entityData.get(NATION));
    }

    public boolean provoked() {
        return provoked;
    }

    public void provoke() {
        provoked = true;
        stopTrading();
    }

    /** Sein Stützpunkt hat sich beruhigt: wieder friedlich. */
    public void calmDown() {
        provoked = false;
        setTarget(null);
        setLastHurtByMob(null);
    }

    public int lastRepHit() {
        return lastRepHit;
    }

    public void markRepHit() {
        lastRepHit = tickCount;
    }

    /**
     * Macht ihn zum Soldaten einer Nation (nach finalizeSpawn): ihre Waffe für seine Rolle, Helm und Uniform zeigt das
     * Aussehen (kein Eisenhelm), Name „Soldat der Westallianz“.
     */
    public void makeNation(de.masbw.nation.Nation n, RandomSource rnd) {
        entityData.set(NATION, n.ordinal());
        setItemSlot(EquipmentSlot.MAINHAND, TaczGuns.pick(n.guns(role()), rnd, Config.MERCENARY_DAMAGE.get().floatValue()));
        setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        // kein Kettenhemd über der Uniform: der Schutz steckt in der Ausrüstung (MG-Schützen etwas mehr)
        setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        getAttribute(Attributes.ARMOR).setBaseValue(role() == MercenaryRole.HEAVY ? 7.0 : 4.0);
    }

    /** Auf derselben Seite: Banditen unter sich, Soldaten derselben Nation oder befreundeter Nationen. */
    public static boolean sameSide(MercenaryEntity a, MercenaryEntity b) {
        de.masbw.nation.Nation na = a.nation(), nb = b.nation();
        if (na == null || nb == null) return na == nb;
        return !na.enemyOf(nb);
    }

    @Override
    protected net.minecraft.network.chat.Component getTypeName() {
        de.masbw.nation.Nation n = nation();
        return n == null ? super.getTypeName() : net.minecraft.network.chat.Component.translatable("entity.masbw.nation_soldier." + n.id());
    }

    public boolean trader() {
        return trader;
    }

    public void makeTrader(RandomSource rnd) {
        trader = true;
        offers = MercTrades.offers(rnd);
        restocked = level().getGameTime();
        de.masbw.nation.Nation n = nation();
        setCustomName(n == null ? net.minecraft.network.chat.Component.translatable("entity.masbw.trader")
                : net.minecraft.network.chat.Component.translatable("entity.masbw.nation_trader." + n.id()));
        setCustomNameVisible(true);
        setPersistenceRequired();
    }

    public void stopTrading() {
        if (tradingPlayer != null) {
            tradingPlayer.closeContainer();
            tradingPlayer = null;
        }
    }

    // ------------------------------------------------------------------ Handel (wie ein Dorfbewohner)

    @Override
    public void setTradingPlayer(@org.jetbrains.annotations.Nullable Player p) {
        tradingPlayer = p;
    }

    @Override
    @org.jetbrains.annotations.Nullable
    public Player getTradingPlayer() {
        return tradingPlayer;
    }

    @Override
    public net.minecraft.world.item.trading.MerchantOffers getOffers() {
        if (offers == null) offers = new net.minecraft.world.item.trading.MerchantOffers();
        return offers;
    }

    @Override
    public void overrideOffers(net.minecraft.world.item.trading.MerchantOffers o) {
        offers = o;
    }

    @Override
    public void notifyTrade(net.minecraft.world.item.trading.MerchantOffer offer) {
        if (nation() != null && level() instanceof ServerLevel sl) de.masbw.nation.Nations.traded(sl, nation());
        offer.increaseUses();
        playSound(SoundEvents.VILLAGER_YES, 0.6f, 0.7f);
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
    }

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_YES;
    }

    @Override
    public boolean isClientSide() {
        return level().isClientSide;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // Waffe aus einem Paket, das nicht mehr da ist (Warzone bis 0.28.1): gegen eine vorhandene tauschen
        if (!level().isClientSide && (tickCount + getId()) % 100 == 0 && TaczGuns.missing(getMainHandItem()))
            setItemSlot(EquipmentSlot.MAINHAND, TaczGuns.pick(randomPool(random), random, Config.MERCENARY_DAMAGE.get().floatValue()));
        // Handel endet, wenn der Kunde weggeht, stirbt oder der Posten feindlich wird
        if (tradingPlayer != null && !level().isClientSide
                && (!tradingPlayer.isAlive() || tradingPlayer.distanceToSqr(this) > 8 * 8 || !neutral())) stopTrading();
    }

    /** Rechtsklick auf den Händler eines friedlichen Postens: Handel. */
    @Override
    public net.minecraft.world.InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!trader || !isAlive()) return super.mobInteract(player, hand);
        if (level().isClientSide) return net.minecraft.world.InteractionResult.SUCCESS;
        if (!neutral() || getTarget() != null || tradingPlayer != null) return net.minecraft.world.InteractionResult.PASS;
        if (level().getGameTime() - restocked > 24000) {
            for (var o : getOffers()) o.resetUses();
            restocked = level().getGameTime();
        }
        // Quartiermeister einer Nation: das Angebot richtet sich nach dem Ruf (neu, sobald er eine Stufe wechselt)
        de.masbw.nation.Nation n = nation();
        if (n != null && level() instanceof ServerLevel sl) {
            var st = de.masbw.nation.NationData.get(sl).standing(n);
            if (offersTier != st.ordinal()) {
                offers = NationTrades.offers(n, st, getRandom());
                offersTier = st.ordinal();
            }
        }
        setTradingPlayer(player);
        getLookControl().setLookAt(player);
        openTradingScreen(player, getDisplayName(), 1);
        return net.minecraft.world.InteractionResult.CONSUME;
    }

    @org.jetbrains.annotations.Nullable
    public net.minecraft.core.BlockPos raidCenter() {
        return raidCenter;
    }

    public void setRaidCenter(@org.jetbrains.annotations.Nullable net.minecraft.core.BlockPos center) {
        raidCenter = center;
        if (center != null) setPersistenceRequired();
    }

    public void setPatrol(@org.jetbrains.annotations.Nullable net.minecraft.world.phys.Vec3 center, double radius) {
        patrolCenter = center;
        patrolRadius = radius;
        if (center != null) setPersistenceRequired();
    }

    public boolean patrolling() {
        return patrolCenter != null;
    }

    @Override
    public net.minecraft.world.phys.Vec3 post() {
        return patrolCenter;
    }

    @Override
    public double postRadius() {
        return patrolCenter != null ? Math.max(3, patrolRadius) : GunFightGoal.POST_RADIUS;
    }

    public MercenaryEntity(EntityType<? extends MercenaryEntity> type, Level level) {
        super(type, level);
        this.xpReward = 8;
        setCanPickUpLoot(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.ARMOR, 2.0);
    }

    @Override
    public double getMyRidingOffset() {
        return -0.6;
    }

    @Override
    public void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ROLE, 0);
        this.entityData.define(LOOTER, false);
        this.entityData.define(NATION, -1);
    }

    public MercenaryRole role() {
        return MercenaryRole.byId(entityData.get(ROLE));
    }

    /** Im Söldner-Team (und sein Fahrzeug mit ihm), damit die SBW-Geschütze der Basis ihn als Gegner sehen. */
    @Override
    public void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % 20 == 3) {
            // ein friedlicher Soldat einer Nation gehört nicht ins Team der Gegner (sonst schießen die Geschütze der Basis)
            if (nation() != null && neutral()) {
                MercTeam.leave(this);
                return;
            }
            MercTeam.join(this);
            if (getVehicle() instanceof com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity v) MercTeam.join(v);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy()) MercTeam.leave(this);
        super.remove(reason);
    }

    public void setRole(MercenaryRole role) {
        entityData.set(ROLE, role.ordinal());
        roleFixed = true;
        applyRoleAttributes();
    }

    private void applyRoleAttributes() {
        MercenaryRole r = role();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(r.health);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(r.speed);
        getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(r == MercenaryRole.SNIPER ? 72.0 : 40.0);
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(r == MercenaryRole.HEAVY ? 0.4 : 0.0);
        if (getHealth() > getMaxHealth() || tickCount == 0) setHealth(getMaxHealth());
    }

    /** Offizier: funkt das Ziel an alle Söldner in Hörweite. */
    void alertSquad(LivingEntity target) {
        if (!(level() instanceof ServerLevel sl)) return;
        int n = 0;
        for (MercenaryEntity m : sl.getEntitiesOfClass(MercenaryEntity.class, getBoundingBox().inflate(32))) {
            if (m != this && m.getTarget() == null) {
                m.setTarget(target);
                n++;
            }
        }
        if (n > 0) level().playSound(null, getX(), getY(), getZ(), SoundEvents.PILLAGER_CELEBRATE, SoundSource.HOSTILE, 1f, 0.8f);
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        if (other instanceof MercenaryEntity m) return sameSide(this, m);
        return super.isAlliedTo(other);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        var d = super.getDimensions(pose);
        return pose == Pose.CROUCHING ? d.scale(1f, 0.82f) : d;
    }

    @Override
    public void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MedicGoal(this));
        goalSelector.addGoal(2, new GunFightGoal(this));
        goalSelector.addGoal(4, new RaidMoveGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, MercenaryEntity.class) {
            // nur die eigene Seite kommt zu Hilfe, nicht jeder Söldner in der Nähe
            @Override
            protected void alertOther(net.minecraft.world.entity.Mob other, LivingEntity target) {
                if (other instanceof MercenaryEntity m && sameSide(MercenaryEntity.this, m)) super.alertOther(other, target);
            }
        }.setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, e -> !neutral()) {
            @Override
            public AABB getTargetSearchArea(double r) {
                return mob.getBoundingBox().inflate(r, SoldierEntity.SEARCH_HEIGHT, r);
            }
        });
        // im Angriff (Überfall, Angriff auf die Basis, Mörsertrupp) gehen sie auch auf die Soldaten des Spielers los
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, SoldierEntity.class, 10, true, false,
                e -> (raidCenter != null || patrolCenter != null || looter()) && !neutral()) {
            @Override
            public AABB getTargetSearchArea(double r) {
                return mob.getBoundingBox().inflate(r, SoldierEntity.SEARCH_HEIGHT, r);
            }
        });
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
        // Nationen gegen ihre Feinde und gegen Banditen, Banditen gegen Nationen (Plünderer bleiben in der Stadt)
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, MercenaryEntity.class, 10, true, false,
                e -> e instanceof MercenaryEntity m && !sameSide(this, m) && (nation() != null || m.nation() != null) && !looter() && !m.looter()));
        // Zombies: ein Söldner wehrt sich und hält sein Lager frei (wenn eingeschaltet)
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, net.minecraft.world.entity.monster.Zombie.class, 10, true, false,
                z -> de.masbw.Config.ZOMBIES_VS_ALL.get()));
        targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, net.minecraft.world.entity.npc.AbstractVillager.class, 10, true, false,
                e -> raidCenter != null));
    }

    // ------------------------------------------------------------------ Ausrüstung

    public boolean looter() {
        return entityData.get(LOOTER);
    }

    /**
     * Macht ihn zum Plünderer (nach finalizeSpawn): Pistole, billige MP oder altes Gewehr mit 75 % des Söldnerschadens,
     * 18 Leben, keine Rüstung, keine Granaten. Greift Spieler, Soldaten und Zombies an.
     */
    public void makeLooter(RandomSource rnd) {
        entityData.set(LOOTER, true);
        setItemSlot(EquipmentSlot.MAINHAND, TaczGuns.pick(LOOTER_GUNS, rnd, Config.MERCENARY_DAMAGE.get().floatValue() * LOOTER_DAMAGE));
        for (EquipmentSlot sl : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
            setItemSlot(sl, ItemStack.EMPTY);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(LOOTER_HEALTH);
        setHealth(LOOTER_HEALTH);
        grenades = 0;
        bandages = 0;
        setCustomName(net.minecraft.network.chat.Component.translatable("entity.masbw.looter"));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @javax.annotation.Nullable SpawnGroupData data, @javax.annotation.Nullable net.minecraft.nbt.CompoundTag masbwTag) {
        SpawnGroupData r = super.finalizeSpawn(level, difficulty, reason, data, masbwTag);
        if (reason == MobSpawnType.STRUCTURE) setPersistenceRequired();
        RandomSource rnd = level.getRandom();
        if (!roleFixed) entityData.set(ROLE, (reason == MobSpawnType.STRUCTURE || reason == MobSpawnType.EVENT ? MercenaryRole.random(rnd)
                : rnd.nextFloat() < 0.7f ? MercenaryRole.RIFLEMAN : MercenaryRole.random(rnd)).ordinal());
        applyRoleAttributes();
        MercenaryRole role = role();
        float dmg = Config.MERCENARY_DAMAGE.get().floatValue();
        if (getMainHandItem().isEmpty()) {
            ItemStack gun = TaczGuns.pick(role.guns == null ? randomPool(rnd) : role.guns, rnd, dmg);
            // Schrotflinten auf kurze Distanz noch schwächer: ein Doppelschuss soll keinen Soldaten auf einmal umwerfen
            if ("shotgun".equals(TaczGuns.type(gun))) gun.getOrCreateTag().putFloat(TaczGuns.DAMAGE_TAG, dmg * SHOTGUN_DAMAGE);
            setItemSlot(EquipmentSlot.MAINHAND, gun);
        }
        if (role == MercenaryRole.MEDIC) bandages = 3;
        setDropChance(EquipmentSlot.MAINHAND, 0f); // die Waffe fällt über dropCustomDeathLoot (ohne Söldner-Abschwächung)
        float hard = difficulty.getSpecialMultiplier();
        if (role == MercenaryRole.HEAVY || rnd.nextFloat() < 0.25f + 0.15f * hard) {
            setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            setDropChance(EquipmentSlot.HEAD, 0.05f);
        }
        if (role == MercenaryRole.SNIPER || role == MercenaryRole.OFFICER) setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        if (role == MercenaryRole.HEAVY || rnd.nextFloat() < 0.08f + 0.12f * hard) {
            setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE));
            setDropChance(EquipmentSlot.CHEST, 0.04f);
        }
        grenades = rnd.nextFloat() < 0.45f ? 1 + (rnd.nextFloat() < 0.3f ? 1 : 0) : 0;
        return r;
    }

    private static List<String> randomPool(RandomSource rnd) {
        int roll = rnd.nextInt(100);
        return roll < 25 ? PISTOLS : roll < 50 ? SMGS : roll < 85 ? RIFLES : SHOTGUNS;
    }

    @Override
    public int grenades() {
        return grenades;
    }

    @Override
    public void setGrenades(int n) {
        grenades = n;
    }

    // ------------------------------------------------------------------ ArmedMob

    @Override
    public PathfinderMob self() {
        return this;
    }

    @Override
    public float spread(boolean moving) {
        return role().spread + (moving ? 1.0f : 0f);
    }

    @Override
    public float[] band() {
        return switch (TaczGuns.type(getMainHandItem())) {
            case "pistol" -> new float[]{6, 14};
            case "smg" -> new float[]{5, 13};
            case "shotgun" -> new float[]{3, 7};
            default -> switch (role()) {
                case SNIPER -> new float[]{22, 55};
                case HEAVY -> new float[]{9, 24};
                default -> new float[]{10, 24};
            };
        };
    }

    @Override
    public boolean sniper() {
        return role() == MercenaryRole.SNIPER;
    }

    @Override
    public int burst(RandomSource rnd) {
        return role() == MercenaryRole.HEAVY ? 7 + rnd.nextInt(8) : 3 + rnd.nextInt(4);
    }

    @Override
    public void engaged(LivingEntity target) {
        if (role() == MercenaryRole.OFFICER) alertSquad(target);
    }

    // ------------------------------------------------------------------ Beute

    private static ItemStack sbw(String id, int n) {
        Item it = BuiltInRegistries.ITEM.get(new ResourceLocation(SbwGuns.SBW, id));
        return it == Items.AIR ? ItemStack.EMPTY : new ItemStack(it, n);
    }

    @Override
    public void dropCustomDeathLoot(DamageSource source, int masbwLooting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, masbwLooting, recentlyHit);
        RandomSource rnd = getRandom();
        ItemStack gun = getMainHandItem();
        if (TaczGuns.isGun(gun)) {
            // Patronen für seine Waffe: etwa ein halbes Magazin
            int mag = TaczGuns.magazine(gun);
            if (rnd.nextFloat() < 0.7f) spawnAtLocation(TaczGuns.ammo(gun, Math.max(2, mag / 3 + rnd.nextInt(Math.max(1, mag / 2)))));
            // die Waffe selbst: selten, und nur vom Spieler erlegt
            if (recentlyHit && rnd.nextFloat() < (role() == MercenaryRole.OFFICER ? 0.15f : 0.06f)) spawnAtLocation(TaczGuns.forDrop(gun));
        }
        if (grenades > 0 && rnd.nextFloat() < 0.5f) spawnAtLocation(sbw("hand_grenade", 1));
        if (role() == MercenaryRole.MEDIC && rnd.nextFloat() < 0.25f) spawnAtLocation(sbw("medical_kit", 1));
        if (role() == MercenaryRole.OFFICER && rnd.nextFloat() < 0.5f) spawnAtLocation(new ItemStack(Items.EMERALD, 1 + rnd.nextInt(3)));
        else if (rnd.nextFloat() < 0.12f) spawnAtLocation(new ItemStack(Items.EMERALD));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Grenades", grenades);
        tag.putString("Role", role().id());
        tag.putInt("Bandages", bandages);
        if (raidCenter != null) tag.putLong("RaidCenter", raidCenter.asLong());
        if (post != 0) tag.putInt("Post", post);
        if (looter()) tag.putBoolean("Looter", true);
        if (nation() != null) tag.putString("Nation", nation().id());
        if (provoked) tag.putBoolean("Provoked", true);
        if (offersTier >= 0) tag.putInt("OffersTier", offersTier);
        if (trader) {
            tag.putBoolean("Trader", true);
            tag.put("Offers", getOffers().createTag());
            tag.putLong("Restocked", restocked);
        }
        if (patrolCenter != null) {
            tag.putDouble("PatrolX", patrolCenter.x);
            tag.putDouble("PatrolY", patrolCenter.y);
            tag.putDouble("PatrolZ", patrolCenter.z);
            tag.putDouble("PatrolRadius", patrolRadius);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        grenades = tag.getInt("Grenades");
        bandages = tag.getInt("Bandages");
        raidCenter = tag.contains("RaidCenter") ? net.minecraft.core.BlockPos.of(tag.getLong("RaidCenter")) : null;
        post = tag.getInt("Post");
        entityData.set(LOOTER, tag.getBoolean("Looter"));
        de.masbw.nation.Nation n = de.masbw.nation.Nation.byId(tag.getString("Nation"));
        entityData.set(NATION, n == null ? -1 : n.ordinal());
        provoked = tag.getBoolean("Provoked");
        offersTier = tag.contains("OffersTier") ? tag.getInt("OffersTier") : -1;
        trader = tag.getBoolean("Trader");
        if (trader) {
            offers = new net.minecraft.world.item.trading.MerchantOffers(tag.getCompound("Offers"));
            restocked = tag.getLong("Restocked");
        }
        if (tag.contains("PatrolRadius"))
            setPatrol(new net.minecraft.world.phys.Vec3(tag.getDouble("PatrolX"), tag.getDouble("PatrolY"), tag.getDouble("PatrolZ")), tag.getDouble("PatrolRadius"));
        for (MercenaryRole r : MercenaryRole.values()) {
            if (r.id().equals(tag.getString("Role"))) {
                entityData.set(ROLE, r.ordinal());
                roleFixed = true;
            }
        }
    }

    @Override
    public SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    public SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PILLAGER_HURT;
    }

    @Override
    public SoundEvent getDeathSound() {
        return SoundEvents.PILLAGER_DEATH;
    }

    /** Wer überfällt und keinen Gegner hat, drängt zum Ziel des Überfalls; wer patrouilliert, kehrt auf seinen Ring zurück. */
    static class RaidMoveGoal extends Goal {
        private final MercenaryEntity mob;

        RaidMoveGoal(MercenaryEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (mob.getTarget() != null) return false;
            if (mob.patrolCenter != null) return mob.position().distanceTo(mob.patrolCenter) > mob.patrolRadius + 2;
            return mob.raidCenter != null && !mob.raidCenter.closerToCenterThan(mob.position(), 6);
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() && !mob.getNavigation().isDone();
        }

        @Override
        public void start() {
            net.minecraft.world.phys.Vec3 to = mob.patrolCenter != null ? mob.patrolCenter : net.minecraft.world.phys.Vec3.atBottomCenterOf(mob.raidCenter);
            var p = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosTowards(mob, 16, 7, to, Math.PI / 2);
            if (p == null || mob.patrolCenter != null) p = to;
            mob.getNavigation().moveTo(p.x, p.y, p.z, 1.0);
        }
    }

    /** Sanitäter: läuft zu einem schwer getroffenen Kameraden (oder sich selbst) und verbindet ihn, auch im Gefecht. */
    static class MedicGoal extends Goal {
        private final MercenaryEntity mob;
        private MercenaryEntity patient;
        private int time, work;

        MedicGoal(MercenaryEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (mob.role() != MercenaryRole.MEDIC || mob.bandages <= 0 || (mob.tickCount + mob.getId()) % 10 != 0) return false;
            patient = null;
            double best = Double.MAX_VALUE;
            for (MercenaryEntity m : mob.level().getEntitiesOfClass(MercenaryEntity.class, mob.getBoundingBox().inflate(16))) {
                if (!m.isAlive() || m.getHealth() > m.getMaxHealth() * 0.6f) continue;
                double d = m.distanceToSqr(mob);
                if (d < best) {
                    best = d;
                    patient = m;
                }
            }
            return patient != null;
        }

        @Override
        public boolean canContinueToUse() {
            return patient != null && patient.isAlive() && mob.bandages > 0 && time < 200 && patient.getHealth() < patient.getMaxHealth() * 0.95f;
        }

        @Override
        public void start() {
            time = work = 0;
        }

        @Override
        public void stop() {
            patient = null;
            mob.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (patient == null || !patient.isAlive()) return;
            time++;
            mob.getLookControl().setLookAt(patient, 30f, 30f);
            if (patient != mob && mob.distanceToSqr(patient) > 2.5 * 2.5) {
                mob.getNavigation().moveTo(patient, 1.25);
                work = 0;
                return;
            }
            mob.getNavigation().stop();
            if (patient != mob) patient.getNavigation().stop();
            if (++work >= 25) {
                patient.heal(10f);
                mob.bandages--;
                work = 0;
                mob.swing(InteractionHand.OFF_HAND);
                mob.level().playSound(null, patient.getX(), patient.getY(), patient.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.HOSTILE, 1f, 1.1f);
                if (mob.level() instanceof ServerLevel sl)
                    sl.sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + patient.getBbHeight() + 0.3, patient.getZ(), 3, 0.3, 0.2, 0.3, 0);
            }
        }
    }
}
