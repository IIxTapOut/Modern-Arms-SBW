package de.masbw.compat;

import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;

import java.util.function.Supplier;

/** Nimmt ausgeblendete SBW-Dinge ({@link Hidden}) aus jeder Beute; steht in der Liste hinter den Modifikatoren von SBW. */
public class HideLoot extends LootModifier {
    public static final Supplier<Codec<HideLoot>> CODEC = Suppliers.memoize(() ->
            RecordCodecBuilder.create(i -> codecStart(i).apply(i, HideLoot::new)));

    public HideLoot(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
        loot.removeIf(Hidden::stack);
        return loot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC.get();
    }
}
