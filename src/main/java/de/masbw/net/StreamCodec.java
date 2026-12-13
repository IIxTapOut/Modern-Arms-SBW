package de.masbw.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;

import java.util.function.BiConsumer;
import java.util.function.Function;

/** Liest und schreibt einen Wert (Nachbau der StreamCodecs von Minecraft 1.21 für Forge 1.20.1). */
public interface StreamCodec<B extends ByteBuf, T> {
    T decode(B buf);

    void encode(B buf, T value);

    static FriendlyByteBuf friendly(ByteBuf buf) {
        return buf instanceof FriendlyByteBuf f ? f : new FriendlyByteBuf(buf);
    }

    static <B extends ByteBuf, T> StreamCodec<B, T> of(BiConsumer<B, T> encoder, Function<B, T> decoder) {
        return new StreamCodec<>() {
            public T decode(B buf) {
                return decoder.apply(buf);
            }

            public void encode(B buf, T value) {
                encoder.accept(buf, value);
            }
        };
    }

    static <B extends ByteBuf, T> StreamCodec<B, T> unit(T value) {
        return of((b, v) -> {}, b -> value);
    }

    default <O> StreamCodec<B, O> map(Function<T, O> to, Function<O, T> from) {
        StreamCodec<B, T> self = this;
        return of((b, v) -> self.encode(b, from.apply(v)), b -> to.apply(self.decode(b)));
    }

    default <O> StreamCodec<B, O> apply(Function<StreamCodec<B, T>, StreamCodec<B, O>> f) {
        return f.apply(this);
    }

    interface F3<A, Bb, C, R> { R apply(A a, Bb b, C c); }

    interface F4<A, Bb, C, D, R> { R apply(A a, Bb b, C c, D d); }

    interface F5<A, Bb, C, D, E, R> { R apply(A a, Bb b, C c, D d, E e); }

    interface F6<A, Bb, C, D, E, G, R> { R apply(A a, Bb b, C c, D d, E e, G g); }

    static <B extends ByteBuf, T, A> StreamCodec<B, T> composite(StreamCodec<? super B, A> ca, Function<T, A> ga, Function<A, T> make) {
        return of((b, v) -> enc(ca, b, ga.apply(v)), b -> make.apply(dec(ca, b)));
    }

    static <B extends ByteBuf, T, A, C> StreamCodec<B, T> composite(StreamCodec<? super B, A> ca, Function<T, A> ga,
                                                                   StreamCodec<? super B, C> cb, Function<T, C> gb,
                                                                   java.util.function.BiFunction<A, C, T> make) {
        return of((b, v) -> {
            enc(ca, b, ga.apply(v));
            enc(cb, b, gb.apply(v));
        }, b -> {
            A a = dec(ca, b);
            return make.apply(a, dec(cb, b));
        });
    }

    static <B extends ByteBuf, T, A, C, D> StreamCodec<B, T> composite(StreamCodec<? super B, A> ca, Function<T, A> ga,
                                                                      StreamCodec<? super B, C> cb, Function<T, C> gb,
                                                                      StreamCodec<? super B, D> cc, Function<T, D> gc,
                                                                      F3<A, C, D, T> make) {
        return of((b, v) -> {
            enc(ca, b, ga.apply(v));
            enc(cb, b, gb.apply(v));
            enc(cc, b, gc.apply(v));
        }, b -> {
            A a = dec(ca, b);
            C c = dec(cb, b);
            return make.apply(a, c, dec(cc, b));
        });
    }

    static <B extends ByteBuf, T, A, C, D, E> StreamCodec<B, T> composite(StreamCodec<? super B, A> ca, Function<T, A> ga,
                                                                         StreamCodec<? super B, C> cb, Function<T, C> gb,
                                                                         StreamCodec<? super B, D> cc, Function<T, D> gc,
                                                                         StreamCodec<? super B, E> cd, Function<T, E> gd,
                                                                         F4<A, C, D, E, T> make) {
        return of((b, v) -> {
            enc(ca, b, ga.apply(v));
            enc(cb, b, gb.apply(v));
            enc(cc, b, gc.apply(v));
            enc(cd, b, gd.apply(v));
        }, b -> {
            A a = dec(ca, b);
            C c = dec(cb, b);
            D d = dec(cc, b);
            return make.apply(a, c, d, dec(cd, b));
        });
    }

    static <B extends ByteBuf, T, A, C, D, E, G> StreamCodec<B, T> composite(StreamCodec<? super B, A> ca, Function<T, A> ga,
                                                                            StreamCodec<? super B, C> cb, Function<T, C> gb,
                                                                            StreamCodec<? super B, D> cc, Function<T, D> gc,
                                                                            StreamCodec<? super B, E> cd, Function<T, E> gd,
                                                                            StreamCodec<? super B, G> ce, Function<T, G> ge,
                                                                            F5<A, C, D, E, G, T> make) {
        return of((b, v) -> {
            enc(ca, b, ga.apply(v));
            enc(cb, b, gb.apply(v));
            enc(cc, b, gc.apply(v));
            enc(cd, b, gd.apply(v));
            enc(ce, b, ge.apply(v));
        }, b -> {
            A a = dec(ca, b);
            C c = dec(cb, b);
            D d = dec(cc, b);
            E e = dec(cd, b);
            return make.apply(a, c, d, e, dec(ce, b));
        });
    }

    @SuppressWarnings("unchecked")
    private static <B extends ByteBuf, A> void enc(StreamCodec<? super B, A> c, B b, A v) {
        ((StreamCodec<B, A>) c).encode(b, v);
    }

    @SuppressWarnings("unchecked")
    private static <B extends ByteBuf, A> A dec(StreamCodec<? super B, A> c, B b) {
        return ((StreamCodec<B, A>) c).decode(b);
    }
}
