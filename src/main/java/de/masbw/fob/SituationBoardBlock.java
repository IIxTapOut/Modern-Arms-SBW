package de.masbw.fob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Eine Lagekarte an der Wand: eine dünne Platte vor dem Block dahinter. Rechtsklick öffnet die Militärkarte. */
public class SituationBoardBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape N = Block.box(0, 0, 15, 16, 16, 16), S = Block.box(0, 0, 0, 16, 16, 1),
            E = Block.box(0, 0, 0, 1, 16, 16), W = Block.box(15, 0, 0, 16, 16, 16);

    public SituationBoardBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    /** Rechtsklick: die Militärkarte, auch ohne Kartentasche. */
    @Override
    public net.minecraft.world.InteractionResult use(BlockState st, net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        if (level.isClientSide) de.masbw.client.map.MapClient.open();
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction d = ctx.getClickedFace().getAxis().isHorizontal() ? ctx.getClickedFace() : ctx.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, d);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (s.getValue(FACING)) {
            case SOUTH -> S;
            case EAST -> E;
            case WEST -> W;
            default -> N;
        };
    }
}
