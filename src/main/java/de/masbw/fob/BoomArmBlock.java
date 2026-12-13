package de.masbw.fob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Where the lowered arm of a drop-arm barrier lies across the road: it stops vehicles and whoever walks into it.
 * Not drawn itself (the post draws the swinging arm); put down and taken away by the post. FACING is the way the arm
 * points from its post. Its model is one segment of the striped arm, which the post's renderer draws.
 */
public class BoomArmBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape ALONG_X = Block.box(0, 0, 5, 16, 16, 11), ALONG_Z = Block.box(5, 0, 0, 11, 16, 16);
    private static final VoxelShape OUT_X = Block.box(0, 3, 6.5, 16, 7, 9.5), OUT_Z = Block.box(6.5, 3, 0, 9.5, 7, 16);

    public BoomArmBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.EAST));
    }

    @Override
    public void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X ? OUT_X : OUT_Z;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X ? ALONG_X : ALONG_Z;
    }

    @Override
    public boolean isPathfindable(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    /** Clicking the arm works the barrier like clicking its post. */
    @Override
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        Direction f = state.getValue(FACING);
        for (int k = 1; k <= BoomBarrierBlock.MAX_ARM; k++) {
            BlockPos q = pos.relative(f, -k);
            BlockState s = level.getBlockState(q);
            if (s.getBlock() instanceof BoomBarrierBlock) return s.use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit.withPosition(q));
            if (!(s.getBlock() instanceof BoomArmBlock)) break;
        }
        return InteractionResult.PASS;
    }
}
