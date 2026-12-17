package de.masbw.fob;

import de.masbw.Config;

import com.atsuishio.superbwarfare.data.vehicle.VehicleData;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.recipe.vehicle.VehicleAssemblingRecipe;
import de.masbw.MaSbw;
import de.masbw.registry.ModBlocks;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import de.masbw.net.ByteBufCodecs;
import de.masbw.net.StreamCodec;
import de.masbw.net.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Die Fahrzeug-Terminals der Basis, für SBW-Fahrzeuge. Wo ein Terminal steht, entscheidet, was es baut: in der
 * Fahrzeughalle und der Fahrbereitschaft Bodenfahrzeuge (Kampfpanzer erst mit der ausgebauten Halle), an den
 * Landeplätzen Hubschrauber, im Tower Flugzeuge. Gebaut wird nach den Bauplänen des SBW-Montagetischs, mit denselben
 * Teilen (aus dem Inventar, was fehlt aus dem Nachschublager). Das Fahrzeug steht sofort auf dem ersten freien Platz,
 * auf den es passt – gerechnet mit den echten SBW-Maßen samt Rohr, Rotor und Spannweite. Was nirgends hinpasst, gibt
 * das Terminal verladen als SBW-Container heraus: aufstellen, wo Platz ist. Boote und Geschütze baut es nicht.
 * Im Reiter „Aufrüsten“ kommen Bausätze ({@link SbwKits}) in die Fahrzeuge auf den Plätzen.
 */
public final class VehicleWorkshop {
    private static final double REACH = 8.0;

    private VehicleWorkshop() {}

    /** Eine Zeile der Stückliste: irgendein Gegenstand der Zutat, n Stück. */
    public record Cost(Ingredient ingredient, int n) {}

    // ------------------------------------------------------------------ Pakete

    /** Server an Client: Terminal öffnen (oder auffrischen). */
    public record Open(BlockPos pos, CompoundTag data) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(MaSbw.id("workshop_open"));
        public static final StreamCodec<ByteBuf, Open> CODEC = StreamCodec.composite(
                de.masbw.net.ByteBufCodecs.BLOCK_POS, Open::pos, ByteBufCodecs.COMPOUND_TAG, Open::data, Open::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client an Server: 0 = Fahrzeug {@code id} bauen; 1 = Bausatz {@code id} in Fahrzeug {@code entity} einbauen. */
    public record Action(BlockPos pos, int action, String id, int entity) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(MaSbw.id("workshop_action"));
        public static final StreamCodec<ByteBuf, Action> CODEC = StreamCodec.composite(
                de.masbw.net.ByteBufCodecs.BLOCK_POS, Action::pos, ByteBufCodecs.VAR_INT, Action::action, ByteBufCodecs.STRING_UTF8, Action::id,
                ByteBufCodecs.VAR_INT, Action::entity, Action::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // ------------------------------------------------------------------ Regeln

    /** Die Anlage, für die ein Terminal an dieser Stelle arbeitet (Fahrzeughalle, Landeplätze, Flugfeld), oder null. */
    @Nullable
    public static FobPlan.Facility facilityAt(ServerLevel level, BlockPos pos) {
        int[] pp = FobManager.toPlan(level, pos);
        for (FobPlan.Facility f : FobPlan.get(level.getServer()).facilities.values())
            if (f.contains(pp[0], pp[1])) return f;
        return null;
    }

    @Nullable
    public static FobPlan.Facility facility(ServerLevel level, String id) {
        return FobPlan.get(level.getServer()).facilities.get(id);
    }

    /** 0: nicht gebaut; sonst die Ausbaustufe (1, 2 ...). */
    public static int levelOf(ServerLevel level, @Nullable FobPlan.Facility f) {
        if (f == null) return 0;
        var st = FobManager.stages(level);
        for (int i = f.stages().size() - 1; i >= 0; i--) if (st.contains(f.stages().get(i))) return i + 1;
        return 0;
    }

    /**
     * Nicht im Terminal (Wunsch des Besitzers): die Pautina und der LAV-150 („sieht zu windschief aus“). Am
     * SBW-Montagetisch gehen sie weiter.
     */
    public static final java.util.Set<String> NOT_BUILT = java.util.Set.of("vvp:pautina", "superbwarfare:lav_150");

    /**
     * Ob eine Anlage dieser Art das Fahrzeug baut: Bodenfahrzeuge, Hubschrauber, Flugzeuge. Boote, Schiffsgeschütze und
     * Geschütztürme (SBW-Arten WATER und DEFENSE) baut die Basis nicht: Das HPJ-11 steht als Basisverteidigung bereit.
     */
    public static boolean builds(String kind, VehicleAssemblingRecipe r) {
        EntityType<?> t = SbwVehicles.resultType(r);
        if (t == null || NOT_BUILT.contains(BuiltInRegistries.ENTITY_TYPE.getKey(t).toString())) return false;
        return switch (kind) {
            case "ground" -> switch (r.category) {
                case LAND, CIVILIAN -> !SbwVehicles.helicopter(t) && !SbwVehicles.fixedWing(t);
                default -> false;
            };
            case "rotor" -> SbwVehicles.helicopter(t);
            case "fixed" -> SbwVehicles.fixedWing(t);
            default -> false;
        };
    }

    /** Boote und Geschütze kommen immer verladen heraus (die Basis muss nicht am Wasser liegen). */
    public static boolean crated(VehicleAssemblingRecipe r) {
        return r.category == VehicleAssemblingRecipe.Category.WATER || r.category == VehicleAssemblingRecipe.Category.DEFENSE;
    }

    /** Hallenstufe, die ein Fahrzeug braucht: Kampfpanzer und Panzerhaubitzen die ausgebaute Halle mit dem Kran. */
    public static int levelFor(EntityType<?> t) {
        return SbwVehicles.heavy(t) ? 2 : 1;
    }

    /** Die Stückliste eines Bauplans: Zutaten mal Baukosten-Faktor. */
    public static List<Cost> costOf(VehicleAssemblingRecipe r) {
        List<Cost> out = new ArrayList<>();
        double f = de.masbw.Config.BUILD_COST.get();
        for (var in : r.inputs) {
            int n = FobManager.scaled(in.count, f);
            if (n > 0) out.add(new Cost(in.getIngredient(), n));
        }
        return out;
    }

    private static int count(ServerPlayer p, Ingredient ing) {
        int n = 0;
        for (ItemStack st : p.getInventory().items) if (ing.test(st)) n += st.getCount();
        return n;
    }

    private static int inDepot(ServerLevel level, Ingredient ing) {
        int n = 0;
        for (Container c : FobRepair.depot(level))
            for (int i = 0; i < c.getContainerSize(); i++) if (ing.test(c.getItem(i))) n += c.getItem(i).getCount();
        return n;
    }

    /** Bezahlt aus dem Inventar und, was fehlt, aus dem Nachschublager (im Kreativmodus nichts). */
    static boolean pay(ServerPlayer p, List<Cost> cost) {
        if (p.getAbilities().instabuild) return true;
        ServerLevel level = p.serverLevel();
        for (Cost c : cost) if (count(p, c.ingredient()) + inDepot(level, c.ingredient()) < c.n()) return false;
        int fromStore = 0;
        for (Cost c : cost) {
            int n = c.n();
            for (ItemStack st : p.getInventory().items) {
                if (n <= 0) break;
                if (!c.ingredient().test(st)) continue;
                int k = Math.min(n, st.getCount());
                st.shrink(k);
                n -= k;
            }
            for (Container box : FobRepair.depot(level)) {
                for (int i = 0; i < box.getContainerSize() && n > 0; i++) {
                    ItemStack st = box.getItem(i);
                    if (!c.ingredient().test(st)) continue;
                    int k = Math.min(n, st.getCount());
                    st.shrink(k);
                    box.setChanged();
                    n -= k;
                    fromStore += k;
                }
            }
        }
        if (fromStore > 0)
            p.displayClientMessage(Component.translatable("message.masbw.fob.from_depot", fromStore).withStyle(ChatFormatting.GRAY), false);
        return true;
    }

    // ------------------------------------------------------------------ die Plätze in der Welt

    /**
     * Ein Platz, auf den ein Terminal Fahrzeuge stellt: Fläche in der Welt, Blickrichtung (Nase), Raum. Arten:
     * 0 Abstellplatz, 1 Hallenplatz, 2 Landeplatz, 3 Hangar, 4 große Abstellfläche, 5 Stellplatz im Fahrzeugpark.
     */
    public record Spot(AABB box, float yaw, Vec3 nose, double along, double across, double maxHeight, int kind, int number) {
        /**
         * Ob ein Fahrzeug passt, Nase in Richtung des Platzes. Unter einem Dach zählt alles samt Rotor; im Freien darf
         * es einen Block überstehen und ein Rotor auf jeder Seite vier (er dreht über Gras, Wege und niedrige Dinge;
         * Masten und Lampen der Landeplätze stehen weiter weg).
         */
        public boolean fits(SbwVehicles.Size s) {
            if (maxHeight > 0) return s.reach() <= along - 0.1 && s.span() <= across - 0.1 && s.height() <= maxHeight;
            return s.length() <= along + 1 && s.width() <= across + 1 && s.rotor() <= Math.max(along, across) + 8;
        }

        public boolean holds(VehicleEntity v) {
            return box.contains(v.position().add(0, 0.5, 0));
        }
    }

    /** Die Plätze einer Anlage, wie sie gebaut ist, in der Welt, in der Reihenfolge, in der sie belegt werden. */
    public static List<Spot> spots(ServerLevel level, @Nullable FobPlan.Facility f) {
        int lv = levelOf(level, f);
        List<Spot> out = new ArrayList<>();
        if (lv == 0) return out;
        int[] counts = new int[8];
        FobPlan plan = FobPlan.get(level.getServer());
        var built = FobManager.stages(level);
        List<int[]> all = new ArrayList<>(plan.spots.getOrDefault(f.stages().get(lv - 1), List.of()));
        for (String extra : f.extras()) if (built.contains(extra)) all.addAll(plan.spots.getOrDefault(extra, List.of()));
        for (int[] s : all) {
            BlockPos a = FobManager.world(level, s[0], 0, s[1]), c = FobManager.world(level, s[2], 0, s[3]);
            double h = s[6] > 0 ? s[6] / 10.0 : 0;
            AABB box = new AABB(Math.min(a.getX(), c.getX()), a.getY(), Math.min(a.getZ(), c.getZ()),
                    Math.max(a.getX(), c.getX()) + 1, a.getY() + (h > 0 ? 7 : 16), Math.max(a.getZ(), c.getZ()) + 1);
            // die Nase, in die Welt gedreht wie der Plan
            BlockPos o = FobManager.world(level, 0, 0, 0), d = FobManager.world(level, s[4], 0, s[5]);
            Vec3 nose = new Vec3(d.getX() - o.getX(), 0, d.getZ() - o.getZ()).normalize();
            float yaw = (float) Math.toDegrees(Math.atan2(-nose.x, nose.z));
            int sx = s[2] - s[0] + 1, sz = s[3] - s[1] + 1;
            double along = s[5] != 0 ? sz : sx, across = s[5] != 0 ? sx : sz;
            int kind = Math.max(0, Math.min(7, s[7]));
            out.add(new Spot(box, yaw, nose, along, across, h, kind, ++counts[kind]));
        }
        return out;
    }

    /** Die Plätze einer Ausbaustufe nur aus dem Plan (ohne Welt), Nase nach Süden: für Prüfungen und Tests. */
    public static List<Spot> planSpots(FobPlan plan, String stage) {
        List<Spot> out = new ArrayList<>();
        int[] counts = new int[8];
        for (int[] s : plan.spots.getOrDefault(stage, List.of())) {
            int sx = s[2] - s[0] + 1, sz = s[3] - s[1] + 1;
            double along = s[5] != 0 ? sz : sx, across = s[5] != 0 ? sx : sz;
            int kind = Math.max(0, Math.min(7, s[7]));
            out.add(new Spot(new AABB(0, 0, 0, 1, 1, 1), 0f, new Vec3(0, 0, 1), along, across, s[6] > 0 ? s[6] / 10.0 : 0, kind, ++counts[kind]));
        }
        return out;
    }

    /** Die Fahrzeuge auf den Plätzen einer Anlage, Platz für Platz. */
    public static List<VehicleEntity> vehiclesAt(ServerLevel level, @Nullable FobPlan.Facility f) {
        List<VehicleEntity> out = new ArrayList<>();
        for (Spot s : spots(level, f))
            for (VehicleEntity v : level.getEntitiesOfClass(VehicleEntity.class, s.box()))
                if (s.holds(v) && !out.contains(v)) out.add(v);
        return out;
    }

    @Nullable
    private static Spot spotOf(List<Spot> spots, VehicleEntity v) {
        for (Spot s : spots) if (s.holds(v)) return s;
        return null;
    }

    private static boolean free(ServerLevel level, Spot s) {
        return level.getEntitiesOfClass(VehicleEntity.class, s.box()).isEmpty();
    }

    /**
     * Der Platz, zu dem ein Terminal gehört: der, in dem oder höchstens zwei Blöcke neben dem es steht (Hangar-Terminals,
     * Terminals am Rand der großen Abstellflächen). null: das Terminal arbeitet für die ganze Anlage (Tower, Halle).
     */
    @Nullable
    public static Spot homeSpot(ServerLevel level, @Nullable FobPlan.Facility f, BlockPos terminal) {
        Vec3 c = Vec3.atBottomCenterOf(terminal).add(0, 0.5, 0);
        for (Spot s : spots(level, f)) if (s.box().inflate(2, 0, 2).contains(c)) return s;
        return null;
    }

    /**
     * Ob ein Terminal an diesem Platz das Fahrzeug anbietet: am Hangar, was in einen Hangar passt; am Rand einer großen
     * Fläche nur, was dort passt und in keinen Hangar. Ohne eigenen Platz alles.
     */
    public static boolean offersAt(ServerLevel level, @Nullable FobPlan.Facility f, @Nullable Spot home, EntityType<?> type) {
        if (home == null) return true;
        SbwVehicles.Size size = SbwVehicles.size(level, type);
        if (!home.fits(size)) return false;
        if (home.kind() != 4) return true;
        for (Spot s : spots(level, f)) if (s.kind() == 3 && s.fits(size)) return false;
        return true;
    }

    /** Ob auf einem Platz dieser Art einer frei ist, auf den das Fahrzeug passt. */
    public static boolean roomAt(ServerLevel level, @Nullable FobPlan.Facility f, EntityType<?> type, int kind) {
        SbwVehicles.Size size = SbwVehicles.size(level, type);
        for (Spot s : spots(level, f)) if (s.kind() == kind && s.fits(size) && free(level, s)) return true;
        return false;
    }

    public static boolean roomFor(ServerLevel level, @Nullable FobPlan.Facility f, EntityType<?> type) {
        SbwVehicles.Size size = SbwVehicles.size(level, type);
        for (Spot s : spots(level, f)) if (s.fits(size) && free(level, s)) return true;
        return false;
    }

    public static boolean everFits(ServerLevel level, @Nullable FobPlan.Facility f, EntityType<?> type) {
        SbwVehicles.Size size = SbwVehicles.size(level, type);
        for (Spot s : spots(level, f)) if (s.fits(size)) return true;
        return false;
    }

    /** Wo die Mitte des Fahrzeugs auf diesem Platz hin muss, damit die Hülle mittig steht (Rohr vorn, Heck hinten). */
    public static Vec3 placeOn(Spot s, SbwVehicles.Size size) {
        AABB bb = s.box();
        Vec3 c = new Vec3(bb.getCenter().x, bb.minY, bb.getCenter().z);
        return c.add(s.nose().scale((size.back() - size.front()) / 2));
    }

    /** Was das Fahrzeug auf diesem Platz an Raum braucht (für die Prüfung auf Blöcke im Weg). Öffentlich für die Tests. */
    public static AABB room(Spot s, Vec3 at, SbwVehicles.Size size) {
        // vom Heck (back hinter dem Drehpunkt) bis zur Rohrmündung (front davor), nicht mittig um den Drehpunkt: sonst
        // stieß das Heck langer Panzer (Challenger, M1A2) an die Rückwand der Halle, obwohl sie hineinpassen
        Vec3 n = s.nose();
        double hw = size.width() / 2;
        double back = size.back() > 0 || size.front() > 0 ? size.back() : size.length() / 2;
        double front = size.back() > 0 || size.front() > 0 ? size.front() : size.length() / 2;
        Vec3 a = at.subtract(n.scale(back)), b = at.add(n.scale(front));
        boolean alongX = Math.abs(n.x) > 0.5;
        double x0 = Math.min(a.x, b.x), x1 = Math.max(a.x, b.x), z0 = Math.min(a.z, b.z), z1 = Math.max(a.z, b.z);
        if (alongX) {
            z0 = at.z - hw;
            z1 = at.z + hw;
        } else {
            x0 = at.x - hw;
            x1 = at.x + hw;
        }
        return new AABB(x0, at.y + 0.05, z0, x1, at.y + Math.max(1, size.height()), z1).deflate(0.15);
    }

    /** Stellt ein neues Fahrzeug auf den ersten freien Platz, auf den es passt, Nase in Richtung des Platzes; sonst null. */
    @Nullable
    public static VehicleEntity rollOut(ServerLevel level, @Nullable FobPlan.Facility f, EntityType<?> type) {
        return rollOut(level, f, type, null);
    }

    /** Wie oben, der Platz des Terminals zuerst, dann die anderen Plätze derselben Art (home null: alle Plätze). */
    @Nullable
    public static VehicleEntity rollOut(ServerLevel level, @Nullable FobPlan.Facility f, EntityType<?> type, @Nullable Spot home) {
        Spot s = freeSpot(level, f, type, home);
        if (s == null || !(type.create(level) instanceof VehicleEntity v)) return null;
        Vec3 at = placeOn(s, SbwVehicles.size(level, type));
        v.moveTo(at.x, at.y, at.z, s.yaw(), 0f);
        v.setYHeadRot(s.yaw());
        level.addFreshEntity(v);
        return v;
    }

    /** Der erste freie Platz, auf den das Fahrzeug passt (der Platz des Terminals zuerst); null: keiner. */
    @Nullable
    public static Spot freeSpot(ServerLevel level, @Nullable FobPlan.Facility f, EntityType<?> type, @Nullable Spot home) {
        SbwVehicles.Size size = SbwVehicles.size(level, type);
        List<Spot> order = new ArrayList<>();
        if (home != null) {
            for (Spot s : spots(level, f)) if (s.kind() == home.kind() && s.number() == home.number()) order.add(s);
            for (Spot s : spots(level, f)) if (s.kind() == home.kind() && s.number() != home.number()) order.add(s);
        } else order.addAll(spots(level, f));
        for (Spot s : order) {
            if (!s.fits(size) || !free(level, s)) continue;
            Vec3 at = placeOn(s, size);
            if (level.getBlockCollisions(null, room(s, at, size)).iterator().hasNext()) continue;
            return s;
        }
        return null;
    }

    /** Holt ein eingelagertes Fahrzeug auf einen freien Platz dieser Anlage; null, wenn keiner frei ist. */
    @Nullable
    public static VehicleEntity rollOutStored(ServerLevel level, @Nullable FobPlan.Facility f, int index, @Nullable Spot home) {
        var list = VehicleDepot.stored(level);
        if (index < 0 || index >= list.size()) return null;
        EntityType<?> type = typeOf(list.get(index).getString("type"));
        if (type == null) return null;
        Spot s = freeSpot(level, f, type, home);
        if (s == null) return null;
        return VehicleDepot.restore(level, index, placeOn(s, SbwVehicles.size(level, type)), s.yaw());
    }

    @Nullable
    static EntityType<?> typeOf(String id) {
        var rl = net.minecraft.resources.ResourceLocation.tryParse(id);
        return rl == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(rl).orElse(null);
    }

    /**
     * Nach dem Bau eines Gebäudes: Fahrzeuge auf seiner Fläche, die jetzt in Blöcken stecken, fahren auf einen freien
     * Platz ihrer Anlage (Halle, Landeplatz, Hangar; dieselbe Wahl wie beim Bauen am Terminal), und wo keiner frei ist,
     * auf freien Boden gleich neben der Fläche. Gibt zurück, wie viele versetzt wurden.
     */
    public static int rehouse(ServerLevel level, AABB area) {
        int moved = 0;
        for (VehicleEntity v : level.getEntitiesOfClass(VehicleEntity.class, area, x -> x.isAlive() && !x.isPassenger())) {
            if (!stuck(level, v)) continue;
            if (toSpot(level, v) || toGround(level, v, area)) moved++;
        }
        return moved;
    }

    /** Ob das Fahrzeug in Blöcken steckt. */
    public static boolean stuck(ServerLevel level, VehicleEntity v) {
        return level.getBlockCollisions(null, v.getBoundingBox().deflate(0.2).move(0, 0.1, 0)).iterator().hasNext();
    }

    private static String kindOf(EntityType<?> t) {
        return SbwVehicles.helicopter(t) ? "rotor" : SbwVehicles.fixedWing(t) ? "fixed" : "ground";
    }

    /** Auf den ersten freien Platz einer gebauten Anlage seiner Art. */
    private static boolean toSpot(ServerLevel level, VehicleEntity v) {
        EntityType<?> type = v.getType();
        SbwVehicles.Size size = SbwVehicles.size(level, type);
        String kind = kindOf(type);
        for (FobPlan.Facility f : FobPlan.get(level.getServer()).facilities.values()) {
            if (!f.kind().equals(kind)) continue;
            for (Spot s : spots(level, f)) {
                if (!s.fits(size)) continue;
                if (!level.getEntitiesOfClass(VehicleEntity.class, s.box(), x -> x != v).isEmpty()) continue;
                Vec3 at = placeOn(s, size);
                if (level.getBlockCollisions(null, room(s, at, size)).iterator().hasNext()) continue;
                put(v, at, s.yaw());
                return true;
            }
        }
        return false;
    }

    /** Auf freien, festen Boden neben der Fläche, in Ringen nach außen. */
    private static boolean toGround(ServerLevel level, VehicleEntity v, AABB area) {
        SbwVehicles.Size size = SbwVehicles.size(level, v.getType());
        double half = Math.max(size.length(), size.width()) / 2 + 0.5;
        Vec3 c = v.position();
        for (int r = 4; r <= 64; r += 3) {
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12;
                double x = c.x + Math.cos(a) * r, z = c.z + Math.sin(a) * r;
                int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
                AABB room = new AABB(x - half, y + 0.05, z - half, x + half, y + Math.max(1, size.height()), z + half);
                if (room.intersects(area)) continue;
                if (!level.getBlockState(BlockPos.containing(x, y - 1, z)).isSolid()) continue;    // kein Wasser, kein Laub
                if (level.getBlockCollisions(null, room).iterator().hasNext()) continue;
                if (!level.getEntitiesOfClass(VehicleEntity.class, room, o -> o != v).isEmpty()) continue;
                put(v, new Vec3(x, y, z), v.getYRot());
                return true;
            }
        }
        return false;
    }

    private static void put(VehicleEntity v, Vec3 at, float yaw) {
        v.setDeltaMovement(Vec3.ZERO);
        v.moveTo(at.x, at.y, at.z, yaw, 0f);
        v.setYHeadRot(yaw);
    }

    @Nullable
    public static VehicleEntity rollOut(ServerLevel level, EntityType<?> type) {
        return rollOut(level, facility(level, "motor"), type);
    }

    // ------------------------------------------------------------------ Menü

    private static boolean atTerminal(ServerPlayer p, BlockPos pos) {
        return p.serverLevel().getBlockState(pos).is(ModBlocks.VEHICLE_TERMINAL.get())
                && p.position().distanceToSqr(Vec3.atCenterOf(pos)) <= REACH * REACH;
    }

    private static ListTag costTag(List<Cost> cost) {
        ListTag l = new ListTag();
        for (Cost c : cost) {
            CompoundTag t = new CompoundTag();
            ListTag items = new ListTag();
            for (ItemStack s : c.ingredient().getItems()) items.add(StringTag.valueOf(BuiltInRegistries.ITEM.getKey(s.getItem()).toString()));
            t.put("items", items);
            t.putInt("n", c.n());
            l.add(t);
        }
        return l;
    }

    private static ListTag stackCost(List<ItemStack> cost) {
        ListTag l = new ListTag();
        for (ItemStack s : cost) {
            if (s.isEmpty()) continue;
            CompoundTag t = new CompoundTag();
            ListTag items = new ListTag();
            items.add(StringTag.valueOf(BuiltInRegistries.ITEM.getKey(s.getItem()).toString()));
            t.put("items", items);
            t.putInt("n", FobManager.scaled(s.getCount(), de.masbw.Config.BUILD_COST.get()));
            l.add(t);
        }
        return l;
    }

    private static List<Cost> kitCost(SbwKits.Kit k) {
        List<Cost> out = new ArrayList<>();
        for (ItemStack s : k.cost()) {
            if (s.isEmpty()) continue;
            int n = FobManager.scaled(s.getCount(), de.masbw.Config.BUILD_COST.get());
            if (n > 0) out.add(new Cost(Ingredient.of(s.getItem()), n));
        }
        return out;
    }

    public static void open(ServerPlayer p, BlockPos pos) {
        CompoundTag t = menuTag(p, pos);
        if (t != null) de.masbw.net.Net.sendToPlayer(p, new Open(pos, t));
    }

    /** Was das Terminal bei pos diesem Spieler zeigt (auch für die Bildschirmfotos der Tests); null ohne Anlage. */
    @Nullable
    public static CompoundTag menuTag(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.serverLevel();
        FobPlan.Facility f = facilityAt(level, pos);
        int lv = levelOf(level, f);
        if (f == null || lv == 0) {
            p.displayClientMessage(Component.translatable("message.masbw.workshop.no_hall").withStyle(ChatFormatting.YELLOW), true);
            return null;
        }
        CompoundTag t = new CompoundTag();
        t.putString("fac", f.id());
        t.putInt("level", lv);
        Spot home = homeSpot(level, f, pos);
        ListTag build = new ListTag();
        for (VehicleAssemblingRecipe r : SbwVehicles.recipes(level)) {
            if (!builds(f.kind(), r)) continue;
            EntityType<?> type = SbwVehicles.resultType(r);
            if (!offersAt(level, f, home, type)) continue;
            List<Cost> cost = costOf(r);
            SbwVehicles.Size size = SbwVehicles.size(level, type);
            CompoundTag e = new CompoundTag();
            e.putString("type", BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
            e.putString("vt", SbwVehicles.kindOf(type).name());
            e.putInt("need", f.kind().equals("ground") ? levelFor(type) : 1);
            boolean fits = everFits(level, f, type);
            e.putBoolean("fits", fits);
            e.putBoolean("crate", crated(r) || !fits);
            // schon da? (draußen oder im Depot; mit „Jedes Fahrzeug nur einmal“ dann nicht baubar)
            e.putString("have", Config.VEHICLE_ONCE.get() ? VehicleDepot.state(level, type).name() : "NONE");
            e.put("cost", costTag(cost));
            e.putFloat("len", (float) size.length());
            e.putFloat("wid", (float) size.width());
            e.putFloat("hgt", (float) size.height());
            e.putFloat("rotor", (float) size.rotor());
            try {
                var d = VehicleData.getDefault(type);
                e.putFloat("hull", d.getMaxHealth());
                e.putInt("energy", d.getMaxEnergy());
                e.putInt("seats", d.seats().size());
            } catch (Exception ignored) {
            }
            build.add(e);
        }
        t.put("build", build);
        if (home != null && home.kind() == 4 && build.isEmpty())
            p.displayClientMessage(Component.translatable("message.masbw.workshop.no_big_aircraft").withStyle(ChatFormatting.YELLOW), false);
        ListTag veh = new ListTag();
        FobPlan runwayPlan = FobPlan.get(level.getServer());
        List<Spot> spots = spots(level, f);
        List<VehicleEntity> onSpots = vehiclesAt(level, f);
        for (VehicleEntity v : inBase(level, f)) {
            CompoundTag e = new CompoundTag();
            e.putString("where", onSpots.contains(v) ? "spot" : "base");
            e.putInt("eid", v.getId());
            e.putString("type", BuiltInRegistries.ENTITY_TYPE.getKey(v.getType()).toString());
            Spot at = spotOf(spots, v);
            e.putInt("bay", at == null ? 0 : at.number());
            e.putInt("kind", at == null ? 0 : at.kind());
            e.putFloat("health", v.getHealth());
            e.put("stats", SbwKits.stats(v));
            ListTag kits = new ListTag();
            for (SbwKits.Kit k : SbwKits.Kit.values()) {
                if (!k.fits(v.getType())) continue;
                CompoundTag kt = new CompoundTag();
                kt.putString("id", k.id());
                kt.putBoolean("has", SbwKits.has(v, k));
                kt.put("cost", stackCost(k.cost()));
                kits.add(kt);
            }
            e.put("kits", kits);
            e.putBoolean("busy", v.isVehicle());
            e.putBoolean("runway", f.kind().equals("fixed") && runwayPlan != null && runwayPlan.runway != null
                    && FobManager.stages(level).contains(runwayPlan.runwayStage));
            veh.add(e);
        }
        // die eigenen Fahrzeuge dieser Art außerhalb der Basis: zurückrufen
        Vec3 here = Vec3.atCenterOf(pos);
        for (var en : VehicleDepot.outside(level).entrySet()) {
            EntityType<?> type = typeOf(en.getKey());
            CompoundTag c = en.getValue();
            if (type == null || !kindOf(type).equals(f.kind()) || !everFits(level, f, type)) continue;
            if (c.getBoolean("loaded") && level.getEntity(c.getUUID("uuid")) instanceof VehicleEntity v && veh.stream()
                    .anyMatch(x -> ((CompoundTag) x).getInt("eid") == v.getId())) continue;
            CompoundTag e = new CompoundTag();
            e.putString("where", "away");
            e.putInt("eid", -1);
            e.putString("type", en.getKey());
            boolean sameDim = level.dimension().location().toString().equals(c.getString("dim"));
            e.putInt("dist", sameDim && c.contains("x") ? (int) Math.round(Math.hypot(c.getDouble("x") - here.x, c.getDouble("z") - here.z)) : -1);
            e.putBoolean("loaded", c.getBoolean("loaded"));
            if (c.contains("health")) {
                e.putFloat("health", c.getFloat("health"));
                e.putFloat("max", c.getFloat("max"));
            }
            e.putBoolean("busy", c.getBoolean("busy"));
            veh.add(e);
        }
        t.put("veh", veh);
        t.putInt("recallCost", FobFuel.needed() ? (int) VehicleDepot.RECALL_COST : 0);
        // das Depot: was hier ausrollen kann (gleiche Art, passt an diesen Platz)
        ListTag dep = new ListTag();
        var stored = VehicleDepot.stored(level);
        for (int i = 0; i < stored.size(); i++) {
            CompoundTag s = stored.get(i);
            EntityType<?> type = typeOf(s.getString("type"));
            if (type == null || !kindOf(type).equals(f.kind()) || !offersAt(level, f, home, type) || !everFits(level, f, type)) continue;
            CompoundTag e = s.copy();
            e.remove("nbt");
            e.putInt("idx", i);
            SbwVehicles.Size size = SbwVehicles.size(level, type);
            e.putFloat("len", (float) size.length());
            e.putFloat("wid", (float) size.width());
            e.putFloat("hgt", (float) size.height());
            e.putFloat("rotor", (float) size.rotor());
            // die Bausätze: an einer Kopie des Fahrzeugs nachsehen (nicht in der Welt)
            ListTag kits = new ListTag();
            if (type.create(level) instanceof VehicleEntity copy) {
                copy.load(s.getCompound("nbt"));
                for (SbwKits.Kit k : SbwKits.Kit.values())
                    if (k.fits(type) && SbwKits.has(copy, k)) kits.add(net.minecraft.nbt.StringTag.valueOf(k.id()));
                copy.discard();
            }
            e.put("kits", kits);
            dep.add(e);
        }
        t.put("depot", dep);
        t.putBoolean("once", Config.VEHICLE_ONCE.get());
        return t;
    }

    public static void handle(ServerPlayer p, Action a) {
        if (!atTerminal(p, a.pos())) return;
        ServerLevel level = p.serverLevel();
        FobPlan.Facility f = facilityAt(level, a.pos());
        int lv = levelOf(level, f);
        if (f == null || lv == 0) return;
        if (a.action() == 0) {
            VehicleAssemblingRecipe r = null;
            for (VehicleAssemblingRecipe x : SbwVehicles.recipes(level)) {
                EntityType<?> tt = SbwVehicles.resultType(x);
                if (tt != null && BuiltInRegistries.ENTITY_TYPE.getKey(tt).toString().equals(a.id()) && builds(f.kind(), x)) r = x;
            }
            if (r == null) return;
            EntityType<?> type = SbwVehicles.resultType(r);
            Spot home = homeSpot(level, f, a.pos());
            if (!offersAt(level, f, home, type)) return;
            Component name = type.getDescription();
            if (!VehicleDepot.mayBuild(level, type)) {
                p.displayClientMessage(Component.translatable("message.masbw.depot.exists." + VehicleDepot.state(level, type).name().toLowerCase(java.util.Locale.ROOT), name)
                        .withStyle(ChatFormatting.YELLOW), true);
                return;
            }
            if (f.kind().equals("ground") && lv < levelFor(type) && !crated(r)) {
                p.displayClientMessage(Component.translatable("message.masbw.workshop.needs_level").withStyle(ChatFormatting.RED), true);
                return;
            }
            List<Cost> cost = costOf(r);
            if (crated(r) || !everFits(level, f, type)) {
                // verladen: der SBW-Container mit dem Fahrzeug, zum Aufstellen, wo Platz ist
                if (!pay(p, cost)) {
                    p.displayClientMessage(Component.translatable("message.masbw.fob.too_poor").withStyle(ChatFormatting.RED), true);
                    return;
                }
                ItemStack crate = r.result.getResult().copy();
                if (!p.getInventory().add(crate)) p.drop(crate, false);
                VehicleDepot.built(level, type, null);
                level.playSound(null, a.pos(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8f, 0.7f);
                p.displayClientMessage(Component.translatable("message.masbw.workshop.crated", name).withStyle(ChatFormatting.GREEN), true);
                open(p, a.pos());
                return;
            }
            if (!roomFor(level, f, type) || (home != null && !roomAt(level, f, type, home.kind()))) {
                p.displayClientMessage(Component.translatable("message.masbw.workshop.full").withStyle(ChatFormatting.RED), true);
                return;
            }
            if (!pay(p, cost)) {
                p.displayClientMessage(Component.translatable("message.masbw.fob.too_poor").withStyle(ChatFormatting.RED), true);
                return;
            }
            VehicleEntity v = rollOut(level, f, type, home);
            if (v == null) {
                // nichts verloren: dann eben verladen
                ItemStack crate = r.result.getResult().copy();
                if (!p.getInventory().add(crate)) p.drop(crate, false);
                VehicleDepot.built(level, type, null);
                p.displayClientMessage(Component.translatable("message.masbw.workshop.blocked", name).withStyle(ChatFormatting.GOLD), true);
                open(p, a.pos());
                return;
            }
            VehicleDepot.built(level, type, v);
            level.playSound(null, v.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8f, 0.7f);
            Spot at = spotOf(spots(level, f), v);
            p.displayClientMessage(Component.translatable("message.masbw.workshop.built", name,
                    Component.translatable("screen.masbw.workshop.spot" + (at == null ? 0 : at.kind()), at == null ? 0 : at.number()))
                    .withStyle(ChatFormatting.GREEN), true);
        } else if (a.action() == 1) {
            SbwKits.Kit k = null;
            for (SbwKits.Kit x : SbwKits.Kit.values()) if (x.id().equals(a.id())) k = x;
            VehicleEntity v = null;
            for (VehicleEntity x : vehiclesAt(level, f)) if (x.getId() == a.entity()) v = x;
            if (k == null || v == null || !k.fits(v.getType()) || SbwKits.has(v, k)) return;
            if (!pay(p, kitCost(k))) {
                p.displayClientMessage(Component.translatable("message.masbw.fob.too_poor").withStyle(ChatFormatting.RED), true);
                return;
            }
            SbwKits.fit(v, k);
            level.playSound(null, v.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8f, 1.1f);
            p.displayClientMessage(Component.translatable("message.masbw.workshop.kit_fitted",
                    Component.translatable("kit.masbw." + k.id()), v.getType().getDescription()).withStyle(ChatFormatting.GREEN), true);
        } else if (a.action() == 2) {
            // einlagern: ein Fahrzeug auf einem Platz dieser Anlage, in dem niemand sitzt
            VehicleEntity v = null;
            for (VehicleEntity x : inBase(level, f)) if (x.getId() == a.entity()) v = x;
            if (v == null) return;
            if (v.isVehicle()) {
                p.displayClientMessage(Component.translatable("message.masbw.depot.occupied").withStyle(ChatFormatting.RED), true);
                open(p, a.pos());
                return;
            }
            Component name = v.getType().getDescription();
            level.playSound(null, v.blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.8f, 0.8f);
            VehicleDepot.store(level, v);
            p.displayClientMessage(Component.translatable("message.masbw.depot.stored", name).withStyle(ChatFormatting.GREEN), true);
        } else if (a.action() == 3) {
            // ausrollen: Nummer im Depot steht in entity
            var stored = VehicleDepot.stored(level);
            if (a.entity() < 0 || a.entity() >= stored.size()) return;
            EntityType<?> type = typeOf(stored.get(a.entity()).getString("type"));
            if (type == null || !kindOf(type).equals(f.kind())) return;
            Spot home = homeSpot(level, f, a.pos());
            if (!offersAt(level, f, home, type)) return;
            VehicleEntity v = rollOutStored(level, f, a.entity(), home);
            if (v == null) {
                p.displayClientMessage(Component.translatable("message.masbw.workshop.full").withStyle(ChatFormatting.RED), true);
                open(p, a.pos());
                return;
            }
            level.playSound(null, v.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.8f, 0.8f);
            Spot at = spotOf(spots(level, f), v);
            p.displayClientMessage(Component.translatable("message.masbw.depot.out", type.getDescription(),
                    Component.translatable("screen.masbw.workshop.spot" + (at == null ? 0 : at.kind()), at == null ? 0 : at.number()))
                    .withStyle(ChatFormatting.GREEN), true);
        } else if (a.action() == 4) {
            // zurückrufen: das eigene Exemplar dieses Typs, wo immer es steht
            EntityType<?> type = typeOf(a.id());
            if (type == null || !kindOf(type).equals(f.kind())) return;
            VehicleDepot.Recall r = VehicleDepot.recall(p, f, a.pos(), a.id());
            p.displayClientMessage(VehicleDepot.message(r, a.id()), false);
        } else if (a.action() == 5) {
            // auf die Startbahn: ein Flugzeug der Basis an den Anfang der Bahn, Nase zur Bahn, der Spieler ins Cockpit
            VehicleEntity v = null;
            for (VehicleEntity x : inBase(level, f)) if (x.getId() == a.entity()) v = x;
            if (v == null || !"fixed".equals(kindOf(v.getType()))) return;
            String r = toRunway(level, v, p);
            p.displayClientMessage(Component.translatable("message.masbw.runway." + r, v.getType().getDescription())
                    .withStyle(r.equals("ok") ? ChatFormatting.GREEN : ChatFormatting.RED), true);
            if (r.equals("ok")) {
                p.closeContainer();
                return;
            }
        }
        open(p, a.pos());
    }

    /** Wie weit vom Ende der Startbahn das Flugzeug hingestellt wird (Blöcke). */
    public static final int RUNWAY_START = 16;

    /**
     * Stellt ein Flugzeug an den Anfang der Startbahn, an das Ende, das ihm näher ist, mit der Nase die ganze Bahn
     * entlang; der Spieler (wenn einer mitgegeben ist) steigt auf den Pilotensitz. Gibt einen Schlüssel zurück: ok,
     * none (keine Startbahn), busy (jemand sitzt drin), blocked (auf der Bahn steht schon ein Fahrzeug).
     */
    public static String toRunway(ServerLevel level, VehicleEntity v, @Nullable ServerPlayer p) {
        FobPlan plan = FobPlan.get(level.getServer());
        if (plan.runway == null || !FobManager.stages(level).contains(plan.runwayStage)) return "none";
        if (v.getPassengers().stream().anyMatch(x -> x != p)) return "busy";
        int[] r = plan.runway;
        boolean alongX = r[2] - r[0] >= r[3] - r[1];
        int cx = (r[0] + r[2]) / 2, cz = (r[1] + r[3]) / 2;
        int[] a = alongX ? new int[]{r[0] + RUNWAY_START, cz, 1, 0} : new int[]{cx, r[1] + RUNWAY_START, 0, 1};
        int[] b = alongX ? new int[]{r[2] - RUNWAY_START, cz, -1, 0} : new int[]{cx, r[3] - RUNWAY_START, 0, -1};
        BlockPos wa = FobManager.world(level, a[0], 0, a[1]), wb = FobManager.world(level, b[0], 0, b[1]);
        int[] end = v.position().distanceToSqr(Vec3.atBottomCenterOf(wa)) <= v.position().distanceToSqr(Vec3.atBottomCenterOf(wb)) ? a : b;
        BlockPos at = FobManager.world(level, end[0], 0, end[1]), ahead = FobManager.world(level, end[0] + end[2], 0, end[1] + end[3]);
        Vec3 nose = new Vec3(ahead.getX() - at.getX(), 0, ahead.getZ() - at.getZ()).normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-nose.x, nose.z));
        Vec3 pos = Vec3.atBottomCenterOf(at);
        AABB box = new AABB(pos, pos).inflate(10, 4, 10);
        for (VehicleEntity o : level.getEntitiesOfClass(VehicleEntity.class, box, x -> x != v && x.isAlive() && !x.isPassenger()))
            return "blocked";
        v.setDeltaMovement(Vec3.ZERO);
        v.moveTo(pos.x, pos.y, pos.z, yaw, 0f);
        v.setYHeadRot(yaw);
        v.yRotO = yaw;
        level.playSound(null, at, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.8f, 0.8f);
        if (p != null && p.getVehicle() != v) {
            p.stopRiding();
            p.teleportTo(level, pos.x, pos.y + 1, pos.z, yaw, 0f);
            p.startRiding(v, true);
        }
        return "ok";
    }

    /** Die Fahrzeuge dieser Art in der Basis (auf den Plätzen und sonst auf dem Gelände), ohne die Geschütze der Basis. */
    public static List<VehicleEntity> inBase(ServerLevel level, @Nullable FobPlan.Facility f) {
        List<VehicleEntity> out = new ArrayList<>(vehiclesAt(level, f));
        if (f == null) return out;
        FobPlan plan = FobPlan.get(level.getServer());
        for (int[] z : plan.zones.values()) {
            BlockPos a = FobManager.world(level, z[0] - 8, 0, z[1] - 8), b = FobManager.world(level, z[2] + 8, 0, z[3] + 8);
            int y = FobManager.data(level).baseY;
            AABB box = new AABB(Math.min(a.getX(), b.getX()), y - 8, Math.min(a.getZ(), b.getZ()),
                    Math.max(a.getX(), b.getX()) + 1, y + 64, Math.max(a.getZ(), b.getZ()) + 1);
            for (VehicleEntity v : level.getEntitiesOfClass(VehicleEntity.class, box, x -> x.isAlive() && !x.isPassenger()
                    && !(x instanceof com.atsuishio.superbwarfare.entity.vehicle.base.AutoAimableEntity)
                    && !x.getPersistentData().getBoolean("masbw_post") && kindOf(x.getType()).equals(f.kind())))
                if (!out.contains(v) && FobPeace.inBase(level, v.blockPosition())) out.add(v);
        }
        return out;
    }
}
