package de.masbw.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Die Grundbausteine für {@link StreamCodec} (Nachbau von Minecraft 1.21). */
public final class ByteBufCodecs {
    private ByteBufCodecs() {}

    public static final StreamCodec<ByteBuf, Integer> VAR_INT = StreamCodec.of((b, v) -> StreamCodec.friendly(b).writeVarInt(v),
            b -> StreamCodec.friendly(b).readVarInt());
    public static final StreamCodec<ByteBuf, Integer> INT = StreamCodec.of(ByteBuf::writeInt, ByteBuf::readInt);
    public static final StreamCodec<ByteBuf, Long> LONG = StreamCodec.of(ByteBuf::writeLong, ByteBuf::readLong);
    public static final StreamCodec<ByteBuf, Float> FLOAT = StreamCodec.of(ByteBuf::writeFloat, ByteBuf::readFloat);
    public static final StreamCodec<ByteBuf, Double> DOUBLE = StreamCodec.of(ByteBuf::writeDouble, ByteBuf::readDouble);
    public static final StreamCodec<ByteBuf, Boolean> BOOL = StreamCodec.of(ByteBuf::writeBoolean, ByteBuf::readBoolean);
    public static final StreamCodec<ByteBuf, String> STRING_UTF8 = StreamCodec.of((b, v) -> StreamCodec.friendly(b).writeUtf(v),
            b -> StreamCodec.friendly(b).readUtf());
    public static final StreamCodec<ByteBuf, CompoundTag> COMPOUND_TAG = StreamCodec.of((b, v) -> StreamCodec.friendly(b).writeNbt(v),
            b -> {
                CompoundTag t = StreamCodec.friendly(b).readNbt();
                return t == null ? new CompoundTag() : t;
            });
    public static final StreamCodec<ByteBuf, BlockPos> BLOCK_POS = StreamCodec.of((b, v) -> b.writeLong(v.asLong()),
            b -> BlockPos.of(b.readLong()));

    public static StreamCodec<ByteBuf, byte[]> byteArray(int max) {
        return StreamCodec.of((b, v) -> StreamCodec.friendly(b).writeByteArray(v), b -> StreamCodec.friendly(b).readByteArray(max));
    }

    public static <B extends ByteBuf, T> Function<StreamCodec<B, T>, StreamCodec<B, List<T>>> list(int max) {
        return c -> StreamCodec.of((b, l) -> {
            StreamCodec.friendly(b).writeVarInt(l.size());
            for (T t : l) c.encode(b, t);
        }, b -> {
            int n = Math.min(max, StreamCodec.friendly(b).readVarInt());
            List<T> l = new ArrayList<>(n);
            for (int i = 0; i < n; i++) l.add(c.decode(b));
            return l;
        });
    }
}
