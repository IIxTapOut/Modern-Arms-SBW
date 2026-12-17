package de.masbw.fob;

import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * What the buildings of the base do for what stands in them, every two seconds: the bays of the motor pool repair,
 * the fuel point fills tanks, the ammunition point re-arms, the helipads and the airfield do all three for the
 * aircraft on them (a forward arming and refuelling point), the aid station heals players and soldiers inside.
 * Free: the buildings are paid for. A vehicle must stand still to be served.
 *
 * <p>SBW-Fahrzeuge fahren mit Energie (FE): die Tankstellen laden sie aus dem Diesel der Basis
 * ({@link #LITRES_PER_CHARGE} MFE Strom für eine Kampfpanzer-Ladung). Aufmunitionieren legt die Munition jeder Fahrzeugwaffe in
 * den Laderaum des Fahrzeugs.
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class FobServices {
    public static final int INTERVAL = 40;
    /** Per visit (two seconds): a share of the hull, of the tank, of each weapon's load. */
    public static final float REPAIR = 0.1f, FUEL = 0.25f, ARM = 0.35f;
    /** Diesel aus dem Tanklager für eine volle Energieladung eines SBW-Fahrzeugs. */
    public static final double LITRES_PER_CHARGE = 1e7 / FobPower.FE_PER_UNIT;
    /** Punkte aus dem Munitionsvorrat für eine volle Ladung einer Fahrzeugwaffe (eine Munitionssorte). */
    public static final double POINTS_PER_LOAD = 3;
    /** Mindestens so viele Magazine je Waffe im Laderaum (Raketenwerfer, Bomben: ein Vielfaches ihres Magazins). */
    public static final int ARM_MAGS = 16;
    /**
     * Wie viel Schuss je Munitionssorte im Laderaum liegen sollen, nach Kaliber (0.26.4, viermal so viel wie in 0.26.3,
     * damit es auf Erkundung lange hält): MG 7,62 mm 3200, MG 12,7 mm 1600, Maschinenkanone (20-40 mm) 800 je Sorte,
     * Kanone 160 auf alle Sorten verteilt (mindestens 48 je Sorte), Lenkflugkörper 48, Raketen und Bomben 16 Magazine.
     * Der Laderaum begrenzt: passt es nicht, bekommt jede Sorte gleichmäßig weniger.
     */
    public static final int RIFLE = 3200, HEAVY = 1600, AUTOCANNON = 800, SHELLS = 160, SHELLS_MIN = 48, MISSILES = 48;

    private FobServices() {}

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (e.getServer().getTickCount() % INTERVAL != 0) return;
        for (ServerLevel level : e.getServer().getAllLevels()) {
            if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) continue;
            if (!FobManager.data(level).founded) continue;
            serve(level);
        }
    }

    /** One round of service: public for the tests. */
    public static void serve(ServerLevel level) {
        FobPlan plan = FobPlan.get(level.getServer());
        var built = FobManager.stages(level);
        for (FobPlan.Service s : plan.services) {
            if (!built.contains(s.stage())) continue;
            for (int i = 0; i + 3 < s.area().length; i += 4) {
                AABB box = box(level, s.area()[i], s.area()[i + 1], s.area()[i + 2], s.area()[i + 3]);
                if (s.does().contains("heal")) heal(level, box);
                for (VehicleEntity v : level.getEntitiesOfClass(VehicleEntity.class, box, x -> x.isAlive() && !SoldierEntity.hostileCrew(x, x)))
                    service(v, s.does());
            }
        }
    }

    private static AABB box(ServerLevel level, int x0, int z0, int x1, int z1) {
        BlockPos a = FobManager.world(level, x0, -1, z0), b = FobManager.world(level, x1, 10, z1);
        return new AABB(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()) + 1, b.getY(), Math.max(a.getZ(), b.getZ()) + 1);
    }

    private static void heal(ServerLevel level, AABB box) {
        heal(level, box, 1);
    }

    /** Players and soldiers in the box who are hurt get regeneration of this strength (0: the slower aid corner). */
    public static void heal(ServerLevel level, AABB box, int strength) {
        List<LivingEntity> in = new ArrayList<>(level.getEntitiesOfClass(Player.class, box, p -> !p.isSpectator()));
        in.addAll(level.getEntitiesOfClass(SoldierEntity.class, box));
        for (LivingEntity l : in) {
            if (l.getHealth() >= l.getMaxHealth()) continue;
            l.addEffect(new MobEffectInstance(MobEffects.REGENERATION, INTERVAL + 20, strength, true, false, true));
            if (l instanceof Player p)
                p.displayClientMessage(Component.translatable("message.masbw.fob.service.heal").withStyle(ChatFormatting.GREEN), true);
        }
    }

    /** Serves a vehicle standing in a place: repair, fuel, arms - whichever the place does and it needs. */
    public static void service(VehicleEntity v, List<String> does) {
        if (v.getDeltaMovement().horizontalDistanceSqr() > 0.05 * 0.05) return;
        List<String> done = new ArrayList<>();
        float max = v.getMaxHealth();
        if (does.contains("repair") && v.getHealth() < max) {
            v.heal(max * REPAIR);
            done.add("repair");
            if (v.level() instanceof ServerLevel sl) {
                var c = v.getBoundingBox().getCenter();
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 6, v.getBbWidth() * 0.3, 0.3, v.getBbWidth() * 0.3, 0.1);
                sl.playSound(null, v.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.3f, 1.4f);
            }
        }
        boolean dry = false, noAmmo = false;
        int maxE = v.getMaxEnergy();
        if (does.contains("fuel") && maxE > 0 && v.getEnergyStorage() != null && v.getEnergy() < maxE) {
            // aus dem Tanklager der Basis: Diesel wird zu Energie
            int want = Math.min((int) Math.ceil(maxE * FUEL), maxE - v.getEnergy());
            double litres = want / FobPower.FE_PER_UNIT;
            double got = v.level() instanceof ServerLevel sl && FobFuel.needed() ? FobFuel.take(sl, litres) : litres;
            if (got > 0) {
                v.setEnergy(Math.min(maxE, v.getEnergy() + (int) Math.round(got * FobPower.FE_PER_UNIT)));
                done.add("fuel");
                v.level().playSound(null, v.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.3f, 1.6f);
            } else {
                dry = true;
            }
        }
        if (does.contains("arm")) {
            boolean armed = false;
            ServerLevel sl = v.level() instanceof ServerLevel s ? s : null;
            List<Load> loads = loads(v);
            for (Load l : loads) {
                int have = l.perItem == 1 ? count(v, l.ammo) : l.consumer.count(l.gun, v);
                if (have >= l.want) continue;
                int add = Math.min(l.want - have, Math.max(1, Math.round(l.want * ARM)));
                if (sl != null && FobAmmo.needed() && !FobAmmo.take(sl, add / (double) l.want * POINTS_PER_LOAD)) {
                    noAmmo = true;
                    continue;
                }
                int items = (add + l.perItem - 1) / l.perItem;
                if (insert(v, l.ammo.copyWithCount(items)) < items) armed = true;
            }
            if (armed) {
                done.add("arm");
                v.level().playSound(null, v.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.BLOCKS, 0.5f, 0.9f);
            }
        }
        if (done.isEmpty()) {
            if (dry || noAmmo) for (var pass : v.getPassengers())
                if (pass instanceof Player p) p.displayClientMessage(Component.translatable(dry ? "message.masbw.fob.fuel.empty"
                        : "message.masbw.fob.ammo.empty").withStyle(ChatFormatting.RED), true);
            return;
        }
        // tell whoever sits in it how far along it is
        Component what = Component.translatable("message.masbw.fob.service." + String.join("_", done),
                Math.round(100 * v.getHealth() / max), maxE > 0 ? Math.round(100f * v.getEnergy() / maxE) : 100);
        for (var pass : v.getPassengers())
            if (pass instanceof Player p) p.displayClientMessage(what.copy().withStyle(ChatFormatting.AQUA), true);
    }

    /** Eine Munitionssorte einer Fahrzeugwaffe: was in den Laderaum kommt, wie viel Schuss ein Stück sind, wie viel Schuss sollen. */
    public record Load(com.atsuishio.superbwarfare.data.gun.GunData gun, com.atsuishio.superbwarfare.data.gun.AmmoConsumer consumer,
                       net.minecraft.world.item.ItemStack ammo, int perItem, int want) {}

    /**
     * Was ein Fahrzeug voll aufmunitioniert im Laderaum haben soll: jede Munitionssorte jeder Waffe (nicht nur die
     * gewählte), die Menge nach Kaliber. Passt das nicht in den Laderaum, wird alles gleichmäßig gekürzt, so dass jede
     * Sorte ihren Teil bekommt. Öffentlich für die Tests.
     */
    public static List<Load> loads(VehicleEntity v) {
        List<Load> out = new ArrayList<>();
        java.util.Set<net.minecraft.world.item.Item> seen = new java.util.HashSet<>();
        for (var d : v.getGunDataMap().values()) {
            int mag = Math.max(1, d.get(com.atsuishio.superbwarfare.data.gun.GunProp.MAGAZINE));
            var consumers = d.get(com.atsuishio.superbwarfare.data.gun.GunProp.AMMO_CONSUMER);
            if (consumers == null) continue;
            int types = 0;
            for (var c : consumers) if (c.stack() != null && !c.stack().isEmpty()) types++;
            for (var c : consumers) {
                var ammo = c.stack();
                // MGs mit "@RifleAmmo"/"@HeavyAmmo": SBW zieht die Patronen aus Gewehr- oder schwerer Munition im
                // Laderaum (ein Stück sind mehrere Schuss)
                int perItem = 1;
                if (c.getType() == com.atsuishio.superbwarfare.data.gun.AmmoConsumer.AmmoConsumeType.PLAYER_AMMO
                        && c.getPlayerAmmoType() != null) {
                    var sup = c.getPlayerAmmoType().getItem();
                    ammo = new net.minecraft.world.item.ItemStack(sup);
                    perItem = Math.max(1, sup.getAmmoToAdd());
                }
                if (ammo == null || ammo.isEmpty()) continue;   // Energiewaffen, oder ohne Munition
                if (de.masbw.compat.Hidden.item(ammo.getItem())) continue;   // ausgeblendet (Atombombe)
                if (!seen.add(ammo.getItem())) continue;        // zwei Waffen mit derselben Munition: einmal
                String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(ammo.getItem()).toString();
                out.add(new Load(d, c, ammo, perItem, Math.max(mag * ARM_MAGS, rounds(id, Math.max(1, types)))));
            }
        }
        // in den Laderaum passen: was schon anderes drin liegt, bleibt; der Rest wird geteilt
        int slots = 0;
        for (int i = 0; i < v.getContainerSize(); i++) {
            var it = v.getItem(i);
            if (it.isEmpty()) continue;
            boolean ours = false;
            for (Load l : out) ours |= net.minecraft.world.item.ItemStack.isSameItem(it, l.ammo);
            if (!ours) slots++;
        }
        int free = Math.max(0, v.getContainerSize() - slots), need = 0;
        for (Load l : out) need += stacks(l, l.want);
        if (need > free && need > 0) {
            double f = free / (double) need;
            List<Load> cut = new ArrayList<>();
            for (Load l : out) {
                int max = (int) Math.floor(stacks(l, l.want) * f) * l.perItem * Math.max(1, l.ammo.getMaxStackSize());
                cut.add(new Load(l.gun, l.consumer, l.ammo, l.perItem, Math.max(Math.min(l.want, l.perItem), Math.min(l.want, max))));
            }
            out = cut;
        }
        return out;
    }

    private static int stacks(Load l, int rounds) {
        int items = (rounds + l.perItem - 1) / l.perItem;
        return (items + Math.max(1, l.ammo.getMaxStackSize()) - 1) / Math.max(1, l.ammo.getMaxStackSize());
    }

    /** Schuss einer Munitionssorte nach Kaliber (types = Munitionssorten derselben Waffe). */
    static int rounds(String id, int types) {
        String n = id.substring(id.indexOf(':') + 1);
        if (n.contains("missile") || n.equals("agm") || n.startsWith("gmlrs")) return MISSILES;
        if (n.equals("rifle_ammo") || n.contains("7_62") || n.contains("5_56")) return RIFLE;
        if (n.equals("heavy_ammo") || n.contains("12_7") || n.contains("14_5")) return HEAVY;
        if (n.startsWith("small_shell") || n.contains("30mm") || n.contains("40_mm") || n.contains("25mm") || n.contains("20mm"))
            return AUTOCANNON;
        if (n.contains("shell")) return Math.max(SHELLS_MIN, SHELLS / types);
        return 0;                                           // Raketen, Bomben, Drohnen: nach Magazin
    }

    /** Wie viel von diesem Gegenstand im Laderaum des Fahrzeugs liegt. */
    public static int count(VehicleEntity v, net.minecraft.world.item.ItemStack like) {
        int n = 0;
        for (int i = 0; i < v.getContainerSize(); i++) if (net.minecraft.world.item.ItemStack.isSameItem(v.getItem(i), like)) n += v.getItem(i).getCount();
        return n;
    }

    /** Legt den Stapel in den Laderaum; gibt zurück, was nicht mehr hineinpasste. */
    public static int insert(VehicleEntity v, net.minecraft.world.item.ItemStack st) {
        for (int i = 0; i < v.getContainerSize() && !st.isEmpty(); i++) {
            var in = v.getItem(i);
            if (in.isEmpty()) {
                v.setItem(i, st.copy());
                st.setCount(0);
            } else if (net.minecraft.world.item.ItemStack.isSameItemSameTags(in, st)) {
                int move = Math.min(st.getCount(), in.getMaxStackSize() - in.getCount());
                in.grow(move);
                st.shrink(move);
                v.setItem(i, in);
            }
        }
        return st.getCount();
    }
}
