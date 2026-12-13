package de.masbw.registry;

import com.google.gson.JsonObject;
import de.masbw.Config;
import de.masbw.MaSbw;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.minecraftforge.common.crafting.conditions.IConditionSerializer;

/**
 * Rezeptbedingung "masbw:cheap_ammo": die günstigen Rezepte für SBW-Munition (data/masbw/recipes/cheap_ammo/) gibt es
 * nur, wenn {@link Config#CHEAP_AMMO} an ist. SBW selbst macht Munition aus Stahl, Kupferplatten, Zündhütchen,
 * Wolfram und Gefechtsköpfen - im Überleben kaum zu bezahlen. Die günstigen Rezepte brauchen Eisen, Kupfer,
 * Schwarzpulver und für die großen Granaten TNT.
 */
public final class CheapAmmo implements ICondition {
    public static final ResourceLocation ID = MaSbw.id("cheap_ammo");
    public static final CheapAmmo INSTANCE = new CheapAmmo();

    public static final IConditionSerializer<CheapAmmo> SERIALIZER = new IConditionSerializer<>() {
        @Override
        public void write(JsonObject json, CheapAmmo value) {}

        @Override
        public CheapAmmo read(JsonObject json) {
            return INSTANCE;
        }

        @Override
        public ResourceLocation getID() {
            return ID;
        }
    };

    @Override
    public ResourceLocation getID() {
        return ID;
    }

    @Override
    public boolean test(IContext context) {
        return Config.CHEAP_AMMO.get();
    }
}
