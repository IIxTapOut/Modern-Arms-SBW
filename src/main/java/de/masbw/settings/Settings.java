package de.masbw.settings;

import de.masbw.Config;
import de.masbw.MaSbw;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import de.masbw.net.ByteBufCodecs;
import de.masbw.net.StreamCodec;
import de.masbw.net.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * The difficulty and settings menu: which game settings it shows on which page, and how the values travel between the
 * menu and the server (as a tag: setting name to value). Only operators - or the owner of a single player world - may
 * change them; everyone else sees them read-only.
 */
public final class Settings {
    private Settings() {}

    /** The pages of the menu. */
    public enum Tab { COMBAT, ZOMBIES, ENEMIES, BASE, MAP, RESOURCES, SKILLS }

    /** One setting on one page; key is its name in the config file. */
    public record Entry(Tab tab, ForgeConfigSpec.ConfigValue<?> value) {
        public String key() {
            List<String> path = value.getPath();
            return path.get(path.size() - 1);
        }

        public boolean preset() {
            return Config.inPreset(value);
        }
    }

    public static final List<Entry> ENTRIES = new ArrayList<>();

    private static void add(Tab t, ForgeConfigSpec.ConfigValue<?>... values) {
        for (var v : values) ENTRIES.add(new Entry(t, v));
    }

    static {
        add(Tab.COMBAT, Config.MERCENARY_DAMAGE, Config.SOLDIER_DAMAGE, Config.AIM_ERROR, Config.FLANKING, Config.NO_FRIENDLY_FIRE,
                Config.WOUNDED_SOLDIERS, Config.SOLDIERS_SURVIVE, Config.SOLDIER_LIMIT);
        add(Tab.ZOMBIES, Config.CITY_ZOMBIES, Config.WILD_ZOMBIES, Config.CITY_ONLY_ZOMBIES, Config.BABY_ZOMBIES, Config.ZOMBIES_VS_ALL,
                Config.SHOT_ALERT, Config.DISTRICTS, Config.DISTRICT_KILLS, Config.DISTRICT_DAYS, Config.HORDES, Config.HORDE_NIGHTS, Config.SUPPLY_DROPS, Config.SUPPLY_DROP_MINUTES);
        add(Tab.ENEMIES, Config.MERCENARY_SPAWNS, Config.MERCENARY_RAIDS, Config.RAID_CHANCE, Config.LOOTERS, Config.MERC_POSTS,
                Config.BASE_ATTACKS, Config.BASE_ATTACK_DAYS, Config.BASE_ATTACK_STRENGTH, Config.NATIONS, Config.NATION_PATROLS,
                Config.NATION_PATROL_RATE, Config.NATION_REP_LOSS);
        add(Tab.BASE, Config.BASE_NO_MONSTERS, Config.BASE_BLAST_PROOF, Config.BASE_REPAIR, Config.BASE_LIFE, Config.BASE_RADIO, Config.RADIO_CALLS,
                Config.BASE_DIESEL, Config.BASE_AMMO, Config.OUTPOSTS, Config.OUTPOST_DEFENSE, Config.OUTPOST_SUPPLY,
                Config.PARKED_VEHICLES, Config.VEHICLE_ONCE);
        add(Tab.MAP, Config.CITY_MAP, Config.MAP_DISCOVERY, Config.RECON, Config.XAERO_WAYPOINTS);
        add(Tab.RESOURCES, Config.BUILD_COST, Config.MISSION_REWARD, Config.UNIFIED_GUNS, Config.CHEAP_AMMO, Config.CITY_LOOT, Config.CITY_LOOT_CHANCE,
                Config.ZOMBIE_LOOT, Config.ZOMBIE_LOOT_CHANCE);
        add(Tab.SKILLS, Config.SKILLS, Config.SKILL_XP, Config.SKILL_MAX_LEVEL, Config.SKILL_POINTS, Config.SKILL_FREE_RESET);
    }

    public static Entry entry(String key) {
        for (Entry e : ENTRIES) if (e.key().equals(key)) return e;
        return null;
    }

    public static final String PRESET = "difficultyPreset";

    // ------------------------------------------------------------------ values in a tag

    /** Every setting of the menu as it is now, and the preset. */
    public static CompoundTag snapshot() {
        CompoundTag t = new CompoundTag();
        t.putString(PRESET, Config.PRESET.get().name());
        for (Entry e : ENTRIES) put(t, e.key(), e.value().get());
        return t;
    }

    public static void put(CompoundTag t, String key, Object v) {
        if (v instanceof Boolean b) t.putBoolean(key, b);
        else if (v instanceof Integer i) t.putInt(key, i);
        else if (v instanceof Double d) t.putDouble(key, d);
        else if (v instanceof Enum<?> en) t.putString(key, en.name());
    }

    /** The value of an entry in a tag, of the type the setting has; its default if the tag lacks it or it is wrong. */
    public static Object get(CompoundTag t, ForgeConfigSpec.ConfigValue<?> v, String key) {
        Object def = v.getDefault();
        if (!t.contains(key)) return def;
        if (def instanceof Boolean) return t.getBoolean(key);
        if (def instanceof Integer) return t.getInt(key);
        if (def instanceof Double) return t.getDouble(key);
        if (def instanceof Enum<?> en) {
            for (Object c : en.getDeclaringClass().getEnumConstants())
                if (((Enum<?>) c).name().equals(t.getString(key))) return c;
        }
        return def;
    }

    public static Config.Preset preset(CompoundTag t) {
        for (Config.Preset p : Config.Preset.values()) if (p.name().equals(t.getString(PRESET))) return p;
        return Config.Preset.CUSTOM;
    }

    /** Die Beschreibung eines Konfigwerts (Bereich, Kommentar, Prüfung). */
    public static ForgeConfigSpec.ValueSpec spec(ForgeConfigSpec.ConfigValue<?> v) {
        return Config.SPEC.getRaw(v.getPath());
    }

    /**
     * Puts the values of the tag in (corrected into their range), then the preset, and saves the file. Returns how
     * many settings changed.
     */
    /**
     * Forge liest die Konfigurationsdatei nach jedem Speichern auf einem eigenen Faden neu ein. Folgen zwei Speichervorgänge
     * dicht aufeinander, kann das Einlesen des ersten die Werte des zweiten überschreiben. Deshalb merkt sich das Menü,
     * was es zuletzt gesetzt hat, und stellt es nach einem solchen Einlesen wieder her (siehe {@link #afterReload()}).
     */
    private static volatile CompoundTag lastApplied;
    private static volatile long appliedAt;
    private static final long GUARD_MS = 15_000;

    /** Nach dem Einlesen der Datei durch Forge: kurz nach dem eigenen Speichern gilt, was das Menü gesetzt hat. */
    public static synchronized void afterReload() {
        CompoundTag want = lastApplied;
        if (want == null || System.currentTimeMillis() - appliedAt > GUARD_MS) return;
        if (snapshot().equals(want)) return;
        set(want);
        Config.SPEC.save();
    }

    @SuppressWarnings("unchecked")
    public static synchronized int apply(CompoundTag t) {
        int changed = set(t);
        Config.applyPreset();
        if (changed > 0) Config.SPEC.save();
        lastApplied = snapshot();
        appliedAt = System.currentTimeMillis();
        return changed;
    }

    /** Setzt die Werte (in ihren Bereich gebracht) und die Schwierigkeit, ohne zu speichern. */
    @SuppressWarnings("unchecked")
    private static int set(CompoundTag t) {
        int changed = 0;
        for (Entry e : ENTRIES) {
            if (!t.contains(e.key())) continue;
            var v = (ForgeConfigSpec.ConfigValue<Object>) e.value();
            Object to = get(t, v, e.key());
            var spec = spec(v);
            if (spec != null && !spec.test(to)) to = spec.correct(to);
            if (java.util.Objects.equals(v.get(), to)) continue;
            v.set(to);
            changed++;
        }
        if (t.contains(PRESET) && Config.PRESET.get() != preset(t)) {
            Config.PRESET.set(preset(t));
            changed++;
        }
        return changed;
    }

    /** Whether this player may change the settings: an operator, or the owner of a single player world. */
    public static boolean mayEdit(ServerPlayer p) {
        return p.hasPermissions(2) || p.server.isSingleplayerOwner(p.getGameProfile());
    }

    // ------------------------------------------------------------------ payloads

    /** Client to server: send me the settings. */
    public record Request() implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(MaSbw.id("settings_request"));
        public static final StreamCodec<ByteBuf, Request> CODEC = StreamCodec.unit(new Request());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to client: the settings, and whether this player may change them. */
    public record View(CompoundTag values, boolean editable) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(MaSbw.id("settings_view"));
        public static final StreamCodec<ByteBuf, View> CODEC = StreamCodec.composite(
                ByteBufCodecs.COMPOUND_TAG, View::values, ByteBufCodecs.BOOL, View::editable, View::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: put these settings in. */
    public record Save(CompoundTag values) implements CustomPacketPayload {
        public static final Type<Save> TYPE = new Type<>(MaSbw.id("settings_save"));
        public static final StreamCodec<ByteBuf, Save> CODEC = StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG, Save::values, Save::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void requested(ServerPlayer p) {
        de.masbw.net.Net.sendToPlayer(p, new View(snapshot(), mayEdit(p)));
    }

    public static void saved(ServerPlayer p, CompoundTag values) {
        if (!mayEdit(p)) {
            p.displayClientMessage(Component.translatable("message.masbw.settings.no_permission").withStyle(ChatFormatting.RED), false);
            return;
        }
        int n = apply(values);
        MaSbw.LOG.info("{} changed {} game settings (preset {})", p.getGameProfile().getName(), n, Config.PRESET.get());
        p.displayClientMessage(Component.translatable("message.masbw.settings.saved", n).withStyle(ChatFormatting.GREEN), false);
    }
}
