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
 * Furniture bigger than one cell: W x D x H cells of one block, each drawing its own slice of the model.
 * For facing=north the front is at -Z and PART = (y * D + z) * W + x; PART 0 holds the loot. Breaks as a whole, like a vanilla bed.
 */
final class Level5BigBlock extends Level5FacingBlock {
	/** One range for every size (the largest is the bed): the state definition is built before our fields are set. */
	static final IntegerProperty PART = IntegerProperty.create("part", 0, 5);
	final int width, depth, height;
	private final int top;

	/** top: height of the whole piece in model pixels, for the outline and collision of each layer. */
	Level5BigBlock(Properties properties, int width, int depth, int top) {
		super(properties, full());
		this.width = width;
		this.depth = depth;
		this.top = top;
		this.height = (top + 15) / 16;
		registerDefaultState(defaultBlockState().setValue(PART, 0));
	}

	int parts() {
		return width * depth * height;
	}

	/** World position of a part, given where part 0 stands. */
	BlockPos cell(BlockPos origin, Direction facing, int part) {
		int x = part % width, z = part / width % depth, y = part / (width * depth);
		return switch (facing) {
			case EAST -> origin.offset(-z, y, x);
			case SOUTH -> origin.offset(-x, y, -z);
			case WEST -> origin.offset(z, y, -x);
			default -> origin.offset(x, y, z);
		};
	}

	BlockPos origin(BlockPos pos, BlockState state) {
		BlockPos offset = cell(BlockPos.ZERO, state.getValue(FACING), state.getValue(PART));
		return pos.subtract(offset);
	}

	/** Where per-piece data (loot already taken, ...) lives: part 0 of a big piece, otherwise the position itself. */
	static BlockPos anchor(BlockPos pos, BlockState state) {
		return state.getBlock() instanceof Level5BigBlock big && state.getValue(PART) < big.parts() ? big.origin(pos, state) : pos;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(PART);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		int layer = state.getValue(PART) / (width * depth);
		return Block.box(0, 0, 0, 16, Math.clamp(top - 16 * layer, 1, 16), 16);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = super.getStateForPlacement(context);
		for (int part = 0; part < parts(); part++) {
			BlockPos pos = cell(context.getClickedPos(), state.getValue(FACING), part);
			if (!context.getLevel().isInWorldBounds(pos) || !context.getLevel().getBlockState(pos).canBeReplaced(context)) return null;
		}
		return state;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		if (level.isClientSide()) return;
		for (int part = 1; part < parts(); part++) {
			level.setBlock(cell(pos, state.getValue(FACING), part), state.setValue(PART, part), Block.UPDATE_ALL);
		}
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction dir, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		BlockPos origin = origin(pos, state);
		for (int part = 0; part < parts(); part++) {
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
