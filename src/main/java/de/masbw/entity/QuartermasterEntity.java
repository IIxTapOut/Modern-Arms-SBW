package de.masbw.entity;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Der Quartiermeister im Lager der Basis: steht an seinem Platz, handelt gegen Smaragde zu festen Preisen
 * ({@link QuartermasterTrades}) und geht nie leer aus. Unverwundbar, verschwindet nicht; die Basis stellt einen neuen
 * hin, wenn er fehlt ({@link de.masbw.fob.Quartermaster}).
 */
public class QuartermasterEntity extends PathfinderMob implements Merchant {
    @Nullable private Player tradingPlayer;
    @Nullable private MerchantOffers offers;

    public QuartermasterEntity(EntityType<? extends QuartermasterEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    /** Nur Befehle (/kill) und Spieler im Kreativmodus können ihm etwas. */
    @Override
    public boolean isInvulnerableTo(DamageSource src) {
        return !src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                && !(src.getEntity() instanceof Player p && p.getAbilities().instabuild);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public void setTradingPlayer(@Nullable Player p) {
        tradingPlayer = p;
    }

    @Nullable
    @Override
    public Player getTradingPlayer() {
        return tradingPlayer;
    }

    @Override
    public MerchantOffers getOffers() {
        if (offers == null) offers = QuartermasterTrades.quartermaster();
        return offers;
    }

    @Override
    public void overrideOffers(MerchantOffers o) {
        offers = o;
    }

    /** Nie ausverkauft. */
    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.resetUses();
        ambientSoundTime = -getAmbientSoundInterval();
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {}

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {}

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
        if (tradingPlayer != null && !level().isClientSide && (!tradingPlayer.isAlive() || tradingPlayer.distanceToSqr(this) > 8 * 8)) {
            tradingPlayer.closeContainer();
            tradingPlayer = null;
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive() || tradingPlayer != null) return InteractionResult.PASS;
        // Schleichen + Rechtsklick mit einer Waffe oder einem Aufsatz: verwerten
        ItemStack held = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && !held.isEmpty()) {
            ItemStack got = QuartermasterTrades.salvage(held);
            if (got.isEmpty()) return InteractionResult.PASS;
            if (level().isClientSide) return InteractionResult.SUCCESS;
            net.minecraft.network.chat.Component what = held.getHoverName();
            held.shrink(1);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.masbw.quartermaster.salvaged",
                    what, got.getCount(), got.getHoverName()), true);
            if (!player.getInventory().add(got)) player.drop(got, false);
            playSound(SoundEvents.ANVIL_USE, 0.6f, 1.2f);
            return InteractionResult.CONSUME;
        }
        if (level().isClientSide) return InteractionResult.SUCCESS;
        // das Angebot steht fest: bei jedem Gespräch frisch (so wirken auch Preisänderungen nach einem Update)
        offers = QuartermasterTrades.quartermaster();
        setTradingPlayer(player);
        openTradingScreen(player, getDisplayName(), 1);
        return InteractionResult.CONSUME;
    }
}
