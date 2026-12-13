package de.masbw.silo;

import de.masbw.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The launch console in the silo's control room: right-click opens the fire control (a map to pick the target, the
 * state of the silo, the launch); with a cruise missile in hand it loads that missile onto the stand.
 */
public class LaunchConsoleBlock extends HorizontalDirectionalBlock {

    public LaunchConsoleBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

        private InteractionResult masbwUseItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.CRUISE_MISSILE.get())) return null;
        if (player instanceof ServerPlayer sp) {
            SiloBlockEntity silo = SiloBlockEntity.near(level, pos);
            if (silo == null) {
                sp.displayClientMessage(Component.translatable("message.masbw.silo.none").withStyle(ChatFormatting.RED), true);
            } else if (!silo.load()) {
                sp.displayClientMessage(Component.translatable("message.masbw.silo.full").withStyle(ChatFormatting.YELLOW), true);
            } else {
                if (!sp.getAbilities().instabuild) stack.shrink(1);
                sp.displayClientMessage(Component.translatable("message.masbw.silo.loaded").withStyle(ChatFormatting.GREEN), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        InteractionResult masbwItem = masbwUseItemOn(player.getItemInHand(hand), state, level, pos, player, hand, hit);
        if (masbwItem != null) return masbwItem;
        if (player instanceof ServerPlayer sp) SiloPayloads.open(sp, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
