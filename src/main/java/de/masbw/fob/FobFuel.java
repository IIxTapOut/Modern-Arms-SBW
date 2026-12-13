package de.masbw.fob;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.fob.RefineryBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent;

/**
 * Der Strom der Basis (SBW-Energie), in MFE (Millionen FE) gezählt und im Energiespeicher der Basis gehalten. Jede
 * Basis startet mit etwas; die Raffinerie fördert Öl und macht in ihrem Kraftwerk daraus Strom, Tag und Nacht, mehr mit
 * Biomasse in den Beschickungskisten. Strom brauchen: die SBW-Ladestationen und Fahrzeugplätze ({@link FobPower},
 * {@link FobServices}), die Geschütze, das Flutlicht, die Munitionsfabrik, das Silo. An den Ladesäulen lädt man jedes
 * Gerät mit Energiespeicher (SBW-Akkus, Drohnen ...). In den Einstellungen abgeschaltet kostet nichts Strom.
 * (Intern heißt der Vorrat noch "diesel": die Basis aus Modern Arms lief mit Diesel.)
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class FobFuel {
    public static final int INTERVAL = 100;
    /** Strom (MFE), mit dem eine Basis startet; was ihr Speicher fasst, und der Speicher der Raffinerie dazu. */
    public static final double START = 200, TANKS = 600, REFINERY_TANKS = 2400;
    /** MFE, die die Raffinerie je Runde aus Öl macht (36 in der Minute); MFE je Einheit Biomasse; Einheiten je Runde. */
    public static final double CRUDE = 3, PER_BIOMASS = 0.4;
    public static final int FEED = 64;
    /** MFE, die ohne Raffinerie je Runde von zu Hause kommen (nur bis zur Startmenge). */
    public static final double TRICKLE = 0.8;

    private FobFuel() {}

    /** Whether the base needs diesel at all (the setting). */
    public static boolean needed() {
        return Config.BASE_DIESEL.get();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (e.getServer().getTickCount() % INTERVAL != 0) return;
        ServerLevel level = e.getServer().overworld();
        FobManager.Data d = FobManager.data(level);
        if (!d.founded) return;
        refine(level);
    }

    /** One round of the refinery: crude from the wells, biomass from the feed chests, the flare burning. Public for the tests. */
    public static double refine(ServerLevel level) {
        FobPlan plan = FobPlan.get(level.getServer());
        if (!refinery(level)) {
            double room = Math.min(START, capacity(level)) - stock(level);
            if (room > 0) put(level, Math.min(room, TRICKLE));
            return 0;
        }
        double room = capacity(level) - stock(level);
        double made = 0;
        if (room > 0) {
            made += Math.min(room, CRUDE);
            int units = 0;
            for (int[] f : plan.fuelFeeds) {
                BlockPos at = FobManager.world(level, f[0], f[1], f[2]);
                if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof Container c)) continue;
                for (int i = 0; i < c.getContainerSize() && units < FEED && made + units * PER_BIOMASS < room; i++) {
                    ItemStack st = c.getItem(i);
                    int v = RefineryBlockEntity.biomassValue(st);
                    if (v <= 0) continue;
                    int n = Math.min(st.getCount(), Math.max(1, (FEED - units) / v));
                    st.shrink(n);
                    units += n * v;
                    c.setChanged();
                }
            }
            made += units * PER_BIOMASS;
            put(level, made);
        }
        // the flare stack burns off what is left over; the columns steam
        for (int[] f : plan.fuelFlares) {
            BlockPos at = FobManager.world(level, f[0], f[1], f[2]);
            if (!level.isLoaded(at)) continue;
            level.sendParticles(ParticleTypes.FLAME, at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, 12, 0.25, 0.4, 0.25, 0.02);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, at.getX() + 0.5, at.getY() + 1.6, at.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.01);
            if (level.random.nextInt(3) == 0) level.playSound(null, at, SoundEvents.BLAZE_BURN, SoundSource.BLOCKS, 1.2f, 0.5f);
        }
        return made;
    }

    /** Whether the refinery stands. */
    public static boolean refinery(ServerLevel level) {
        return FobManager.stages(level).contains(FobPlan.get(level.getServer()).fuelStage);
    }

    /** Litres in the tank farm (a base from before diesel is filled up to the start amount first). */
    public static double stock(ServerLevel level) {
        FobManager.Data d = FobManager.data(level);
        if (d.diesel < 0) {
            d.diesel = START;
            d.setDirty();
        }
        return d.diesel;
    }

    /** What the tank farm holds. */
    public static double capacity(ServerLevel level) {
        return TANKS + (refinery(level) ? REFINERY_TANKS : 0);
    }

    /** Takes up to this many litres out; returns how many it got (all of them when diesel is not needed). */
    public static double take(ServerLevel level, double litres) {
        if (!needed()) return litres;
        FobManager.Data d = FobManager.data(level);
        double got = Math.max(0, Math.min(litres, stock(level)));
        if (got > 0) {
            d.diesel -= got;
            d.setDirty();
        }
        return got;
    }

    /** Puts up to this many litres in; returns how many went in. */
    public static double put(ServerLevel level, double litres) {
        FobManager.Data d = FobManager.data(level);
        double in = Math.max(0, Math.min(litres, capacity(level) - stock(level)));
        if (in > 0) {
            d.diesel += in;
            d.dryTold = false;
            d.setDirty();
        }
        return in;
    }

    /** For tests: sets the stock. */
    public static void set(ServerLevel level, double litres) {
        FobManager.Data d = FobManager.data(level);
        d.diesel = litres;
        d.setDirty();
    }

    /** Ein Wert in MFE für Texte: eine Nachkommastelle unter 100, sonst ganz. */
    public static String mfe(double v) {
        return v < 100 ? String.format(java.util.Locale.ROOT, "%.1f", v) : Long.toString(Math.round(v));
    }

    /**
     * Lädt ein Gerät mit Energiespeicher (SBW-Akku, -Drohne, -Energiewaffe ...) aus dem Strom der Basis. Gibt die
     * geladenen MFE zurück.
     */
    public static double chargeItem(ServerLevel level, ItemStack st) {
        var es = st.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY).orElse(null);
        if (es == null || !es.canReceive()) return -1;
        int room = es.getMaxEnergyStored() - es.getEnergyStored();
        if (room <= 0) return 0;
        double want = room / FobPower.FE_PER_UNIT;
        double got = needed() ? take(level, want) : want;
        int fe = (int) Math.min(room, Math.round(got * FobPower.FE_PER_UNIT));
        int in = es.receiveEnergy(fe, false);
        if (needed() && in < fe) put(level, (fe - in) / FobPower.FE_PER_UNIT);
        return in / FobPower.FE_PER_UNIT;
    }

    /** An einer Ladesäule: das Gerät in der Hand laden. */
    public static void charge(ServerLevel level, Player p, ItemStack st) {
        double got = chargeItem(level, st);
        if (got < 0) {
            report(level, p);
            return;
        }
        if (got <= 0) {
            p.displayClientMessage(Component.translatable(stock(level) <= 0 && needed() ? "message.masbw.fob.fuel.empty"
                    : "message.masbw.fob.power.item_full").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        level.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.6f, 1.6f);
        p.displayClientMessage(Component.translatable("message.masbw.fob.power.charged", mfe(got), mfe(stock(level)),
                mfe(capacity(level))).withStyle(ChatFormatting.GOLD), true);
    }

    /** What the tank farm holds now, and whether the refinery makes more. */
    public static void report(ServerLevel level, Player p) {
        if (!FobManager.data(level).founded) {
            p.displayClientMessage(Component.translatable("message.masbw.fob.fuel.no_base"), true);
            return;
        }
        if (!needed()) {
            p.displayClientMessage(Component.translatable("message.masbw.fob.fuel.off"), true);
            return;
        }
        p.displayClientMessage(Component.translatable(refinery(level) ? "message.masbw.fob.fuel.status_refinery"
                : "message.masbw.fob.fuel.status", mfe(stock(level)), mfe(capacity(level)))
                .withStyle(ChatFormatting.GOLD), true);
    }
}
