package de.masbw.world;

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

/**
 * Legt Stadtbeute ({@link CityLoot}) zur Beute einer Kiste dazu, nach Thema. Die Bedingungen in
 * data/masbw/loot_modifiers/city_*.json wählen die Beutetabellen der Map Mosslorn aus (Haus, Büro, Küche ...).
 */
public class CityLootModifier extends LootModifier {
    public static final Supplier<Codec<CityLootModifier>> CODEC = Suppliers.memoize(() ->
            RecordCodecBuilder.create(i -> codecStart(i).and(Codec.STRING.fieldOf("theme").forGetter(m -> m.theme))
                    .apply(i, CityLootModifier::new)));

    private final String theme;

    public CityLootModifier(LootItemCondition[] conditions, String theme) {
        super(conditions);
        this.theme = theme;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
        loot.addAll(CityLoot.roll(ctx.getRandom(), theme));
        return loot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC.get();
    }
}
