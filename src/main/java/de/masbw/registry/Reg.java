package de.masbw.registry;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Function;

/** Kurzformen zum Registrieren von Blöcken und Gegenständen (wie in NeoForge). */
public final class Reg {
    private Reg() {}

    public static <T extends Block> RegistryObject<T> block(DeferredRegister<Block> r, String id, Function<BlockBehaviour.Properties, T> f,
                                                           BlockBehaviour.Properties p) {
        return r.register(id, () -> f.apply(p));
    }

    public static <T extends Item> RegistryObject<T> item(DeferredRegister<Item> r, String id, Function<Item.Properties, T> f, Item.Properties p) {
        return r.register(id, () -> f.apply(p));
    }

    public static RegistryObject<Block> simple(DeferredRegister<Block> r, String id, BlockBehaviour.Properties p) {
        return r.register(id, () -> new Block(p));
    }

    public static RegistryObject<BlockItem> blockItem(DeferredRegister<Item> r, RegistryObject<? extends Block> b) {
        return r.register(b.getId().getPath(), () -> new BlockItem(b.get(), new Item.Properties()));
    }
}
