package net.limit.cubliminal.block.custom;

import com.mojang.serialization.MapCodec;
import net.limit.cubliminal.block.state.ComputerState;
import net.limit.cubliminal.init.CubliminalSounds;
import net.minecraft.block.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import org.jetbrains.annotations.Nullable;

public class ComputerBlock extends HorizontalFacingBlock {

    public static final MapCodec<ComputerBlock> CODEC = ComputerBlock.createCodec(ComputerBlock::new);
    public static final EnumProperty<ComputerState> COMPUTER_STATE = EnumProperty.of("computer_state", ComputerState.class);

    protected static final VoxelShape NORTH_SHAPE = VoxelShapes.union(
            VoxelShapes.cuboid(0, 0, 0, 1, 0.125, 0.375),
            VoxelShapes.cuboid(0, 0, 0.375, 1, 0.3125, 1),
            VoxelShapes.cuboid(0.1875, 0.3125, 0.375, 0.8125, 1, 1)
    );
    protected static final VoxelShape SOUTH_SHAPE = VoxelShapes.union(
            VoxelShapes.cuboid(0, 0, 0, 1, 0.3125, 0.625),
            VoxelShapes.cuboid(0, 0, 0.625, 1, 0.125, 1),
            VoxelShapes.cuboid(0.1875, 0.3125, 0, 0.8125, 1, 0.625)
    );
    protected static final VoxelShape EAST_SHAPE = VoxelShapes.union(
            VoxelShapes.cuboid(0.625, 0, 0, 1, 0.125, 1),
            VoxelShapes.cuboid(0, 0, 0, 0.625, 0.3125, 1),
            VoxelShapes.cuboid(0, 0.3125, 0.1875, 0.625, 1, 0.8125)
    );
    protected static final VoxelShape WEST_SHAPE = VoxelShapes.union(
            VoxelShapes.cuboid(0, 0, 0, 0.375, 0.125, 1),
            VoxelShapes.cuboid(0.375, 0, 0, 1, 0.3125, 1),
            VoxelShapes.cuboid(0.375, 0.3125, 0.1875, 1, 1, 0.8125)
    );

    public ComputerBlock(Settings settings) {
        super(settings);
        this.setDefaultState(this.getDefaultState()
                .with(FACING, Direction.NORTH)
                .with(COMPUTER_STATE, ComputerState.OFF)
        );
    }

    @Override
    protected MapCodec<? extends HorizontalFacingBlock> getCodec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        BlockState blockState = this.getDefaultState();
        WorldView worldView = ctx.getWorld();
        BlockPos blockPos = ctx.getBlockPos();
        Direction[] directions = ctx.getPlacementDirections();

        for (Direction direction : directions) {
            if (direction.getAxis().isHorizontal()) {
                blockState = blockState.with(FACING, direction.getOpposite());
                if (blockState.canPlaceAt(worldView, blockPos)) {
                    return blockState;
                }
            }
        }

        return null;
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return switch (state.get(FACING)) {
            case SOUTH -> SOUTH_SHAPE;
            case EAST -> EAST_SHAPE;
            case WEST -> WEST_SHAPE;
            default -> NORTH_SHAPE;
        };
    }

    public static int getLuminance(BlockState state) {
        return state.get(COMPUTER_STATE).isPowered() ? 3 : 0;
    }

    @Override
    protected void onBlockBreakStart(BlockState state, World world, BlockPos pos, PlayerEntity player) {
        super.onBlockBreakStart(state, world, pos, player);
        if (world instanceof ServerWorld serverWorld && player.canModifyAt(serverWorld, pos) && !player.isInCreativeMode()) {
            this.updateComputer(world, state, pos);
        }
    }

    @Override
    public void onLandedUpon(World world, BlockState state, BlockPos pos, Entity entity, float fallDistance) {
        super.onLandedUpon(world, state, pos, entity, fallDistance);
        if (entity instanceof ServerPlayerEntity && fallDistance > 1.0f) {
            this.updateComputer(world, state, pos);
        }
    }

    protected void updateComputer(World world, BlockState state, BlockPos pos) {
        ComputerState computerState = state.get(COMPUTER_STATE);
        if (computerState != ComputerState.DESTROYED && world.getRandom().nextFloat() < 0.15f) {
            world.setBlockState(pos, state.with(COMPUTER_STATE, computerState == ComputerState.DAMAGED
                    ? ComputerState.DESTROYED
                    : ComputerState.DAMAGED
            ));
            this.spawnBreakParticles(world, null, pos, state);
            world.playSound(null, pos, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS);
        }

        world.playSound(
                null,
                pos,
                CubliminalSounds.COMPUTER_CRACKING,
                SoundCategory.BLOCKS,
                1.0f,
                world.getRandom().nextFloat() * 0.6f + 0.7f
        );
    }

    @Override
    protected boolean hasRandomTicks(BlockState state) {
        ComputerState computerState = state.get(COMPUTER_STATE);
        return super.hasRandomTicks(state) && (computerState == ComputerState.ON || computerState == ComputerState.OFF);
    }

    @Override
    protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        ComputerState computerState = state.get(COMPUTER_STATE);
        boolean playerNearby = this.hasPlayerNearby(pos, world);
        if (computerState.isPowered() != playerNearby) {
            world.setBlockState(pos, state.with(COMPUTER_STATE, playerNearby ? ComputerState.ON : ComputerState.OFF));
            world.playSound(
                    null,
                    pos,
                    playerNearby ? SoundEvents.BLOCK_BEACON_ACTIVATE : SoundEvents.BLOCK_BEACON_DEACTIVATE,
                    SoundCategory.BLOCKS
            );
        }
    }

    private boolean hasPlayerNearby(BlockPos pos, ServerWorld world) {
        return !world.getPlayers(player -> player.squaredDistanceTo(pos.toCenterPos()) < 9).isEmpty();
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, COMPUTER_STATE);
    }
}
