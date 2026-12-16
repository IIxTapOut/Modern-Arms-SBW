package de.masbw.fob;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.registry.ModBlocks;
import de.masbw.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;

/**
 * The loudspeakers of the base: one goes up on every other floodlight mast (below the lamp) once the masts stand;
 * announcements of the day (reveille, falling in, meals, end of duty, lights out, the change of the watch, supplies
 * in) come over them with a chime and a line in the chat for whoever is in the base. The music itself is the
 * client's ({@code BaseRadioClient}).
 */
@EventBusSubscriber(modid = MaSbw.MODID)
public final class FobRadio extends SavedData {
    private static final String NAME = "masbw_base_radio";
    public final Set<String> speakers = new HashSet<>();
    /** Masten, deren Lautsprecher schon an der Seite hängt (seit 16.12.). */
    public final Set<String> moved = new HashSet<>();

    public static FobRadio get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FobRadio::load, FobRadio::new, NAME);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (e.getServer().getTickCount() % 200 != 51) return;
        ServerLevel level = e.getServer().overworld();
        FobManager.Data d = FobManager.data(level);
        if (!d.founded || !Config.BASE_RADIO.get()) return;
        putUp(level, d);
    }

    /**
     * A loudspeaker on every other mast that stands, under the lamp, hung on the side of the mast the lamp looks to
     * (once each: one taken down stays down). Früher ersetzte er ein Stück des Masts und schien zu schweben: solche
     * kommen einmal an die Seite, das Maststück wieder hin ({@link #moved}).
     */
    static void putUp(ServerLevel level, FobManager.Data d) {
        FobRadio r = get(level);
        FobPlan plan = FobPlan.get(level.getServer());
        for (int i = 0; i < plan.masts.size(); i += 2) {
            FobPlan.Mast m = plan.masts.get(i);
            if (r.moved.contains(m.id()) || !d.masts.contains(m.id())) continue;
            BlockPos foot = FobManager.world(level, m.x(), 0, m.z());
            BlockPos old = foot.above(FobLights.MAST - 1);
            Direction face = d.rot.rotate(Direction.byName(m.facing()));
            BlockPos side = old.below().relative(face);
            if (!level.isLoaded(old) || !level.isLoaded(side)) continue;
            boolean had = r.speakers.contains(m.id());
            boolean oldThere = level.getBlockState(old).is(ModBlocks.LOUDSPEAKER.get());
            if (oldThere) level.setBlock(old, Blocks.ANDESITE_WALL.defaultBlockState(), 3);
            if ((!had || oldThere) && level.getBlockState(old).is(Blocks.ANDESITE_WALL) && level.getBlockState(side).isAir())
                level.setBlock(side, ModBlocks.LOUDSPEAKER.get().defaultBlockState().setValue(LoudspeakerBlock.FACING, face), 3);
            r.speakers.add(m.id());
            r.moved.add(m.id());
            r.setDirty();
        }
    }

    /** The announcement that goes with the start of a part of the day. */
    public static void announcePhase(ServerLevel level, FobLife.Phase ph) {
        String key = switch (ph) {
            case WAKE -> "reveille";
            case MUSTER -> "muster";
            case DUTY -> "duty";
            case MEAL -> "meal";
            case FREE -> "off";
            case NIGHT -> "taps";
        };
        announce(level, key);
    }

    /** An announcement: the chime from the nearest loudspeaker, the words in the chat, for everyone in the base. */
    public static int announce(ServerLevel level, String key, Object... args) {
        if (!FobManager.data(level).founded) return 0;
        Component msg = Component.translatable("message.masbw.pa.prefix").withStyle(ChatFormatting.DARK_AQUA).append(" ")
                .append(Component.translatable("message.masbw.pa." + key, args).withStyle(ChatFormatting.AQUA));
        int n = 0;
        for (ServerPlayer p : level.players()) {
            if (!FobPeace.inBase(level, p.blockPosition())) continue;
            p.sendSystemMessage(msg);
            BlockPos sp = nearest(level, p.blockPosition());
            if (sp != null) p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.PA_CHIME.get()),
                    SoundSource.BLOCKS, sp.getX() + 0.5, sp.getY() + 0.5, sp.getZ() + 0.5, 3f, 1f, level.random.nextLong()));
            else p.playNotifySound(ModSounds.PA_CHIME.get(), SoundSource.BLOCKS, 0.6f, 1f);
            n++;
        }
        return n;
    }

    @Nullable
    static BlockPos nearest(ServerLevel level, BlockPos to) {
        BlockPos best = null;
        for (BlockPos b : LoudspeakerBlockEntity.SERVER) {
            if (b.distSqr(to) > 80 * 80 || !level.isLoaded(b) || !level.getBlockState(b).is(ModBlocks.LOUDSPEAKER.get())) continue;
            if (best == null || b.distSqr(to) < best.distSqr(to)) best = b;
        }
        return best;
    }

    private static FobRadio load(CompoundTag t) {
        FobRadio r = new FobRadio();
        for (Tag x : t.getList("speakers", Tag.TAG_STRING)) r.speakers.add(x.getAsString());
        for (Tag x : t.getList("moved", Tag.TAG_STRING)) r.moved.add(x.getAsString());
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        ListTag l = new ListTag();
        for (String s : speakers) l.add(StringTag.valueOf(s));
        t.put("speakers", l);
        ListTag mv = new ListTag();
        for (String s : moved) mv.add(StringTag.valueOf(s));
        t.put("moved", mv);
        return t;
    }
}
