package de.masbw.soldier;

import de.masbw.Config;
import de.masbw.MaSbw;
import de.masbw.entity.SoldierEntity;
import de.masbw.entity.SoldierRole;
import de.masbw.registry.ModRegistry;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Ein Spieler an der Kaserne wirbt einen Soldaten der gewählten Rolle an. */
public record RecruitPayload(BlockPos pos, int role) implements CustomPacketPayload {
    public static final Type<RecruitPayload> TYPE = new Type<>(MaSbw.id("recruit"));
    public static final StreamCodec<ByteBuf, RecruitPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, RecruitPayload::pos,
            ByteBufCodecs.VAR_INT, RecruitPayload::role,
            RecruitPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ServerPlayer sp, RecruitPayload p) {
        if (p.role() < 0 || p.role() >= SoldierRole.values().length) return;
        recruit(sp, p.pos(), SoldierRole.values()[p.role()]);
    }

    public static int emeralds(ServerPlayer sp) {
        int n = 0;
        for (ItemStack st : sp.getInventory().items) if (st.is(Items.EMERALD)) n += st.getCount();
        return n;
    }

    /** Bezahlt und wirbt an; null (mit Meldung), wenn das nicht geht. */
    public static SoldierEntity recruit(ServerPlayer sp, BlockPos pos, SoldierRole role) {
        BlockState state = sp.serverLevel().getBlockState(pos);
        if (!state.is(ModRegistry.BARRACKS.get()) || sp.position().distanceToSqr(Vec3.atCenterOf(pos)) > BarracksBlock.REACH * BarracksBlock.REACH)
            return null;
        int limit = Config.SOLDIER_LIMIT.get();
        if (SoldierEntity.squad(sp).size() >= limit) {
            sp.displayClientMessage(Component.translatable("message.masbw.soldier.limit", limit), true);
            return null;
        }
        boolean free = sp.getAbilities().instabuild;
        if (!free && emeralds(sp) < role.cost) {
            sp.displayClientMessage(Component.translatable("message.masbw.soldier.too_poor", role.cost), true);
            return null;
        }
        if (!free) {
            int left = role.cost;
            for (ItemStack st : sp.getInventory().items) {
                if (left <= 0) break;
                if (!st.is(Items.EMERALD)) continue;
                int take = Math.min(left, st.getCount());
                st.shrink(take);
                left -= take;
            }
        }
        Direction front = state.getValue(HorizontalDirectionalBlock.FACING);
        Vec3 at = Vec3.atBottomCenterOf(pos.relative(front));
        SoldierEntity s = SoldierEntity.recruit(sp, role, at);
        s.setYRot(front.toYRot());
        s.setYHeadRot(front.toYRot());
        sp.serverLevel().playSound(null, pos, SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1f, 0.75f);
        sp.serverLevel().playSound(null, pos, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 1f, 0.9f);
        sp.displayClientMessage(Component.translatable("message.masbw.soldier.recruited",
                Component.translatable("soldier_role.masbw." + role.id())), true);
        return s;
    }
}
