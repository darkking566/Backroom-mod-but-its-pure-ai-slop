package dev.noclip.backrooms.level5;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The 2 wide x 3 long brass bed: six cells of one block, each drawing its own slice of the model.
 * For facing=north the foot is at -Z and PART = z * 2 + x; PART 0 holds the loot. Breaks as a whole, like a vanilla bed.
 */
final class Level5BedBlock extends Level5FacingBlock {
	static final int WIDTH = 2, LENGTH = 3;
	static final IntegerProperty PART = IntegerProperty.create("part", 0, WIDTH * LENGTH - 1);
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 9, 16);

	Level5BedBlock(Properties properties) {
		super(properties, full());
		registerDefaultState(defaultBlockState().setValue(PART, 0));
	}

	/** World position of a part, given where part 0 stands. */
	static BlockPos cell(BlockPos origin, Direction facing, int part) {
		int x = part % WIDTH, z = part / WIDTH;
		return switch (facing) {
			case EAST -> origin.offset(-z, 0, x);
			case SOUTH -> origin.offset(-x, 0, -z);
			case WEST -> origin.offset(z, 0, -x);
			default -> origin.offset(x, 0, z);
		};
	}

	private static BlockPos origin(BlockPos pos, BlockState state) {
		BlockPos offset = cell(BlockPos.ZERO, state.getValue(FACING), state.getValue(PART));
		return pos.offset(-offset.getX(), 0, -offset.getZ());
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(PART);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = super.getStateForPlacement(context);
		for (int part = 0; part < WIDTH * LENGTH; part++) {
			BlockPos pos = cell(context.getClickedPos(), state.getValue(FACING), part);
			if (!context.getLevel().isInWorldBounds(pos) || !context.getLevel().getBlockState(pos).canBeReplaced(context)) return null;
		}
		return state;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		if (level.isClientSide()) return;
		for (int part = 1; part < WIDTH * LENGTH; part++) {
			level.setBlock(cell(pos, state.getValue(FACING), part), state.setValue(PART, part), Block.UPDATE_ALL);
		}
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction dir, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		BlockPos origin = origin(pos, state);
		for (int part = 0; part < WIDTH * LENGTH; part++) {
			if (cell(origin, state.getValue(FACING), part).equals(neighborPos)
					&& !(neighborState.is(this) && neighborState.getValue(PART) == part
							&& neighborState.getValue(FACING) == state.getValue(FACING))) {
				return Blocks.AIR.defaultBlockState();
			}
		}
		return state;
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		// Creative: remove the loot part first without drops, otherwise the chain reaction drops a bed.
		if (!level.isClientSide() && player.isCreative() && state.getValue(PART) != 0) {
			BlockPos origin = origin(pos, state);
			if (level.getBlockState(origin).is(this)) {
				level.setBlock(origin, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}
}
