package de.masbw.skill;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.entity.MercenaryEntity;
import de.masbw.entity.SoldierEntity;
import de.masbw.net.ByteBufCodecs;
import de.masbw.net.CustomPacketPayload;
import de.masbw.net.Net;
import de.masbw.net.StreamCodec;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Das Skillsystem auf dem Server: Erfahrung (EP) aus Abschüssen und Aufträgen, Stufen, Punkte, gelernte Ränge und was
 * sie bewirken. Der Fortschritt liegt in den bleibenden Spielerdaten (übersteht den Tod) und kennt nur Skill-Namen; was
 * ein Skill tut, steht in den Datenpaketen ({@link SkillDefs}).
 *
 * <p>Werte ({@code stat}), die das Addon auswertet: {@code gun_damage}, {@code headshot}, {@code undead_damage},
 * {@code explosion_damage}, {@code kill_heal}, {@code heal}, {@code loot_chance}, {@code second_chance},
 * {@code squad_health}, {@code squad_damage}, {@code squad_size}, {@code squad_regen}, {@code mission_pay}. Dazu jedes
 * Minecraft-Attribut über {@code attribute}.
 */
@Mod.EventBusSubscriber(modid = MaSbw.MODID)
public final class Skills {
    private Skills() {}

    public static final String KEY = "masbw_skills";

    /** EP je Abschuss und Auftrag. */
    public static final int XP_DRAGON = 500, XP_WITHER = 300, XP_WARDEN = 150, XP_ELDER_GUARDIAN = 60;
    public static final int XP_ZOMBIE = 2, XP_MONSTER = 2, XP_BANDIT = 10, XP_OFFICER = 20, XP_NATION = 10, XP_MISSION = 50;
    /** Anteil des Spielers an den Abschüssen seiner Soldaten. */
    public static final double SQUAD_SHARE = 0.5;
    /** Zweite Chance: so lange Abklingzeit (Ticks), so viel Leben danach. */
    public static final int SECOND_CHANCE_COOLDOWN = 20 * 60 * 10;
    public static final float SECOND_CHANCE_HEALTH = 6f;

    // ------------------------------------------------------------------ Stufen

    /** EP, die von Stufe {@code level - 1} auf {@code level} fehlen: 30, 40, 50, ... */
    public static int stepCost(int level) {
        return 30 + 10 * (level - 1);
    }

    /** EP insgesamt bis zu dieser Stufe. */
    public static int totalFor(int level) {
        int t = 0;
        for (int l = 1; l <= level; l++) t += stepCost(l);
        return t;
    }

    public static int maxLevel() {
        return Config.SKILL_MAX_LEVEL.get();
    }

    public static int levelFor(int xp) {
        int l = 0, max = maxLevel();
        while (l < max && xp >= totalFor(l + 1)) l++;
        return l;
    }

    // ------------------------------------------------------------------ Fortschritt

    static CompoundTag data(Player p) {
        CompoundTag persisted = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!p.getPersistentData().contains(Player.PERSISTED_NBT_TAG)) p.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        if (!persisted.contains(KEY)) persisted.put(KEY, new CompoundTag());
        return persisted.getCompound(KEY);
    }

    public static int xp(Player p) {
        return data(p).getInt("xp");
    }

    public static int level(Player p) {
        return levelFor(xp(p));
    }

    public static int rank(Player p, String skill) {
        return data(p).getCompound("ranks").getInt(skill);
    }

    /** Ausgegebene Punkte: nur Skills, die es gibt (fällt einer weg, sind seine Punkte wieder frei). */
    public static int spent(Player p, SkillDefs.Book book) {
        int n = 0;
        CompoundTag r = data(p).getCompound("ranks");
        for (String id : r.getAllKeys()) {
            SkillDefs.Skill s = book.skills().get(id);
            if (s != null) n += Math.min(r.getInt(id), s.max()) * s.cost();
        }
        return n;
    }

    public static int points(Player p) {
        return level(p) * Config.SKILL_POINTS.get() - spent(p, SkillDefs.book());
    }

    /** Warum dieser Skill gerade nicht gelernt werden kann (null: er kann). */
    @Nullable
    public static String blocked(SkillDefs.Book book, SkillDefs.Skill s, Map<String, Integer> ranks, int level, int points) {
        if (ranks.getOrDefault(s.id(), 0) >= s.max()) return "max";
        if (level < s.level()) return "level";
        for (String r : s.requires()) if (ranks.getOrDefault(r, 0) < 1) return "requires";
        if (points < s.cost()) return "points";
        return null;
    }

    static Map<String, Integer> ranks(Player p) {
        Map<String, Integer> m = new HashMap<>();
        CompoundTag r = data(p).getCompound("ranks");
        for (String id : r.getAllKeys()) m.put(id, r.getInt(id));
        return m;
    }

    /** EP gutschreiben (mit {@link Config#SKILL_XP}); meldet Stufenaufstiege. */
    public static void addXp(ServerPlayer p, double amount) {
        if (!Config.SKILLS.get() || amount <= 0 || p.isCreative() && !testing) return;
        CompoundTag d = data(p);
        double carry = d.getDouble("carry") + amount * Config.SKILL_XP.get();
        int whole = (int) carry;
        d.putDouble("carry", carry - whole);
        if (whole == 0) return;
        int before = levelFor(d.getInt("xp"));
        long sum = (long) d.getInt("xp") + whole;
        d.putInt("xp", (int) Math.min(Integer.MAX_VALUE, sum));
        int after = levelFor(d.getInt("xp"));
        if (after > before) {
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.9f, 0.8f);
            p.displayClientMessage(Component.translatable("message.masbw.skill.level_up", after, points(p))
                    .withStyle(ChatFormatting.GOLD), false);
        }
        sync(p);
    }

    /** Einen Rang lernen. Gibt zurück, ob es geklappt hat. */
    public static boolean learn(ServerPlayer p, String id) {
        if (!Config.SKILLS.get()) return false;
        SkillDefs.Book book = SkillDefs.book();
        SkillDefs.Skill s = book.skills().get(id);
        if (s == null || blocked(book, s, ranks(p), level(p), points(p)) != null) return false;
        CompoundTag r = data(p).getCompound("ranks");
        r.putInt(id, r.getInt(id) + 1);
        data(p).put("ranks", r);
        refresh(p);
        return true;
    }

    /** Alle Punkte zurück. */
    public static void reset(ServerPlayer p) {
        data(p).put("ranks", new CompoundTag());
        refresh(p);
    }

    static boolean testing;

    /** Für Tests: EP und Ränge setzen. */
    public static void testSet(ServerPlayer p, int xp, Map<String, Integer> ranks) {
        testing = true;
        CompoundTag r = new CompoundTag();
        ranks.forEach(r::putInt);
        data(p).putInt("xp", xp);
        data(p).put("ranks", r);
        refresh(p);
    }

    // ------------------------------------------------------------------ Wirkung

    private static final Map<Player, Map<String, Double>> STATS = new WeakHashMap<>();

    /** Summe eines Werts aller gelernten Ränge (0, wenn das Skillsystem aus ist). */
    public static double stat(@Nullable Player p, String name) {
        if (p == null || !Config.SKILLS.get()) return 0;
        return STATS.computeIfAbsent(p, Skills::compute).getOrDefault(name, 0.0);
    }

    private static Map<String, Double> compute(Player p) {
        Map<String, Double> out = new HashMap<>();
        SkillDefs.Book book = SkillDefs.book();
        ranks(p).forEach((id, rank) -> {
            SkillDefs.Skill s = book.skills().get(id);
            if (s == null) return;
            int r = Math.min(rank, s.max());
            for (SkillDefs.Effect e : s.effects())
                if (!e.stat().isEmpty()) out.merge(e.stat(), e.at(r), Double::sum);
        });
        return out;
    }

    /** Werte neu rechnen, Attribute setzen, dem Spieler schicken. */
    public static void refresh(ServerPlayer p) {
        STATS.remove(p);
        applyAttributes(p);
        sync(p);
    }

    static UUID modifierId(String attribute, String op) {
        return UUID.nameUUIDFromBytes(("masbw_skill:" + attribute + ":" + op).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    static final String[] OPS = {"add", "multiply_base", "multiply_total"};

    static void applyAttributes(ServerPlayer p) {
        SkillDefs.Book book = SkillDefs.book();
        Map<String, Double> want = new HashMap<>();
        Set<String> attributes = new HashSet<>();
        for (SkillDefs.Skill s : book.skills().values())
            for (SkillDefs.Effect e : s.effects()) if (!e.attribute().isEmpty()) attributes.add(e.attribute());
        if (Config.SKILLS.get()) ranks(p).forEach((id, rank) -> {
            SkillDefs.Skill s = book.skills().get(id);
            if (s == null) return;
            for (SkillDefs.Effect e : s.effects())
                if (!e.attribute().isEmpty()) want.merge(e.attribute() + "|" + e.operation(), e.at(Math.min(rank, s.max())), Double::sum);
        });
        for (String a : attributes) {
            Attribute attr = BuiltInRegistries.ATTRIBUTE.get(ResourceLocation.tryParse(a));
            AttributeInstance inst = attr == null ? null : p.getAttribute(attr);
            if (inst == null) continue;
            for (int i = 0; i < OPS.length; i++) {
                UUID id = modifierId(a, OPS[i]);
                inst.removeModifier(id);
                double v = want.getOrDefault(a + "|" + OPS[i], 0.0);
                if (v != 0) inst.addTransientModifier(new AttributeModifier(id, "masbw skill", v, AttributeModifier.Operation.fromValue(i)));
            }
        }
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    /** Schadensfaktor für Schüsse des Spielers. */
    public static float gunFactor(Player p) {
        return (float) (1 + stat(p, "gun_damage"));
    }

    // ------------------------------------------------------------------ Ereignisse

    @SubscribeEvent
    public static void onReloadListeners(AddReloadListenerEvent e) {
        e.addListener(new SkillDefs());
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent e) {
        if (e.getPlayer() != null) refresh(e.getPlayer());
        else for (ServerPlayer p : e.getPlayerList().getPlayers()) refresh(p);
    }

    /** Nach neuen Datenpaketen (auch /reload): Werte neu rechnen. */
    static void afterReload() {
        STATS.clear();
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) refresh(p);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            refresh(p);
            p.setHealth(p.getMaxHealth());
        }
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) refresh(p);
    }

    /** Wer für einen Abschuss EP bekommt und wie viele. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent e) {
        if (e.isCanceled()) return;
        LivingEntity dead = e.getEntity();
        if (dead.level().isClientSide) return;
        Entity src = e.getSource().getEntity();
        ServerPlayer p = null;
        double share = 1;
        if (src instanceof ServerPlayer sp) p = sp;
        else if (src instanceof SoldierEntity s && s.owner() instanceof ServerPlayer owner) {
            p = owner;
            share = SQUAD_SHARE;
        }
        if (p == null || dead == p) return;
        int xp = xpFor(dead);
        if (xp > 0) addXp(p, xp * share);
        if (share == 1) {
            double heal = stat(p, "kill_heal");
            if (heal > 0 && xp > 0) p.heal((float) heal);
        }
    }

    /** EP für einen erlegten Gegner (0 für alles, was nicht feindlich ist). */
    public static int xpFor(LivingEntity dead) {
        if (dead instanceof MercenaryEntity m) {
            if (m.nation() != null) return XP_NATION;
            return m.role() == de.masbw.entity.MercenaryRole.OFFICER ? XP_OFFICER : XP_BANDIT;
        }
        // Bosse fest, sonst nach Stärke: ein Zehntel der Lebenspunkte, mindestens 2 (Zombie, Skelett, Creeper 2,
        // Enderman 4, Verwüster 10)
        if (dead instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) return XP_DRAGON;
        if (dead instanceof net.minecraft.world.entity.boss.wither.WitherBoss) return XP_WITHER;
        if (dead instanceof net.minecraft.world.entity.monster.warden.Warden) return XP_WARDEN;
        if (dead instanceof net.minecraft.world.entity.monster.ElderGuardian) return XP_ELDER_GUARDIAN;
        if (dead instanceof Zombie || dead instanceof Enemy) return Math.max(XP_MONSTER, Math.round(dead.getMaxHealth() / 10f));
        return 0;
    }

    /** Zweite Chance: einmal je zehn Minuten überlebt man einen tödlichen Treffer mit drei Herzen. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPlayerDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || stat(p, "second_chance") <= 0) return;
        if (e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        CompoundTag d = data(p);
        long now = p.level().getGameTime();
        if (now < d.getLong("secondChance")) return;
        d.putLong("secondChance", now + SECOND_CHANCE_COOLDOWN);
        e.setCanceled(true);
        p.setHealth(SECOND_CHANCE_HEALTH);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 2));
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
        p.level().playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.6f, 1.3f);
        p.displayClientMessage(Component.translatable("message.masbw.skill.second_chance").withStyle(ChatFormatting.GOLD), true);
    }

    @SubscribeEvent
    public static void onHeal(LivingHealEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            double h = stat(p, "heal");
            if (h > 0) e.setAmount((float) (e.getAmount() * (1 + h)));
        }
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        double f = 1;
        if (e.getEntity() instanceof Zombie) f += stat(p, "undead_damage");
        if (e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) f += stat(p, "explosion_damage");
        if (f != 1) e.setAmount((float) (e.getAmount() * f));
    }

    // ------------------------------------------------------------------ Trupp

    private static final UUID SQUAD_HEALTH = UUID.nameUUIDFromBytes("masbw_skill:squad_health".getBytes());

    /** Vom Soldaten jede Sekunde gerufen: Leben und Erholung nach den Skills seines Besitzers. */
    public static void squadTick(SoldierEntity s) {
        if (s.owner() instanceof ServerPlayer p) applySquad(s, p);
    }

    public static void applySquad(SoldierEntity s, Player p) {
        AttributeInstance hp = s.getAttribute(Attributes.MAX_HEALTH);
        double want = stat(p, "squad_health");
        if (hp != null) {
            AttributeModifier old = hp.getModifier(SQUAD_HEALTH);
            if (old == null ? want != 0 : old.getAmount() != want) {
                hp.removeModifier(SQUAD_HEALTH);
                if (want != 0) hp.addTransientModifier(new AttributeModifier(SQUAD_HEALTH, "masbw squad", want, AttributeModifier.Operation.MULTIPLY_BASE));
                if (s.getHealth() > s.getMaxHealth()) s.setHealth(s.getMaxHealth());
            }
        }
        double regen = stat(p, "squad_regen");
        if (regen > 0 && s.tickCount % 60 == 0 && s.getHealth() < s.getMaxHealth() && s.distanceToSqr(p) < 24 * 24)
            s.heal((float) regen);
    }

    /** Schadensfaktor der Soldaten eines Spielers. */
    public static float squadDamage(SoldierEntity s) {
        return s.owner() instanceof Player p ? (float) (1 + stat(p, "squad_damage")) : 1f;
    }

    /** Zusätzliche Soldaten für den Spieler (Truppführer). */
    public static int squadSize(@Nullable Player p) {
        return (int) Math.round(stat(p, "squad_size"));
    }

    // ------------------------------------------------------------------ Netz

    /** Server an Spieler: der ganze Satz und sein Fortschritt. */
    public record Sync(CompoundTag book, CompoundTag progress) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(MaSbw.id("skills_sync"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG, Sync::book,
                ByteBufCodecs.COMPOUND_TAG, Sync::progress, Sync::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Spieler an Server: diesen Skill lernen ("" und reset=true: alles zurücksetzen). */
    public record Action(String skill, boolean reset) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(MaSbw.id("skills_action"));
        public static final StreamCodec<ByteBuf, Action> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Action::skill,
                ByteBufCodecs.BOOL, Action::reset, Action::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static CompoundTag progress(Player p) {
        CompoundTag t = new CompoundTag();
        t.putInt("xp", xp(p));
        t.putInt("level", level(p));
        t.putInt("points", points(p));
        t.putInt("max", maxLevel());
        t.putBoolean("on", Config.SKILLS.get());
        t.putBoolean("freeReset", Config.SKILL_FREE_RESET.get());
        t.put("ranks", data(p).getCompound("ranks").copy());
        return t;
    }

    public static void sync(ServerPlayer p) {
        if (p.connection == null || p instanceof net.minecraftforge.common.util.FakePlayer) return;
        Net.sendToPlayer(p, new Sync(SkillDefs.book().save(), progress(p)));
    }

    public static void handle(ServerPlayer p, Action a) {
        if (a.reset()) {
            if (Config.SKILL_FREE_RESET.get()) reset(p);
            else sync(p);
        } else if (!learn(p, a.skill())) sync(p);
    }

}
