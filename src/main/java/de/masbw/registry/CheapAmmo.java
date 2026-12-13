package de.masbw.registry;

import com.mojang.serialization.MapCodec;
import de.masbw.Config;
import de.masbw.MaSbw;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Rezeptbedingung "masbw:cheap_ammo": die günstigen Rezepte für SBW-Munition (data/masbw/recipe/cheap_ammo/) gibt es
 * nur, wenn {@link Config#CHEAP_AMMO} an ist. SBW selbst macht Munition aus Stahl, Kupferplatten, Zündhütchen,
 * Wolfram und Gefechtsköpfen - im Überleben kaum zu bezahlen. Die günstigen Rezepte brauchen Eisen, Kupfer,
 * Schwarzpulver und für die großen Granaten TNT.
 */
public record CheapAmmo() implements ICondition {
    public static final CheapAmmo INSTANCE = new CheapAmmo();
    public static final MapCodec<CheapAmmo> CODEC = MapCodec.unit(INSTANCE);
    public static final DeferredRegister<MapCodec<? extends ICondition>> REGISTER =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, MaSbw.MODID);

    static {
        REGISTER.register("cheap_ammo", () -> CODEC);
    }

    @Override
    public boolean test(IContext context) {
        return Config.CHEAP_AMMO.get();
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }
}
