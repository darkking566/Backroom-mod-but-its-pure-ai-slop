package dev.noclip.backrooms.props;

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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.mojang.serialization.MapCodec;

/**
 * A multi-block prop drawn by ordinary block models, one per cell (state {@code part}), so a chunk generator can lay
 * it out as plain block states: no block entity and no linking on load (unlike {@link MultiPartPropBlock}).
 * Up to 12 cells; for {@code facing=north}, {@code part = (y * depth + z) * width + x}. Placing the item sets every
 * cell, breaking any cell breaks the whole piece and drops once. Models come from the level's asset script
 * ({@code <id>_p<part>} per cell, rotated by facing).
 */
public class BigPropBlock extends HorizontalDirectionalBlock {
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, 11);
	public final int width;
	public final int depth;
	public final int height;
	/** Top of the piece in pixels above its base, for the outline and collision of the top layer. */
	protected final int topPx;

	public BigPropBlock(Properties properties, int width, int depth, int topPx) {
		super(properties);
		this.width = width;
		this.depth = depth;
		this.topPx = topPx;
		this.height = (topPx + 15) / 16;
		if (width * depth * height > 12) throw new IllegalArgumentException("BigPropBlock holds at most 12 cells");
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return simpleCodec(p -> new BigPropBlock(p, width, depth, topPx));
	}

	public int parts() {
		return width * depth * height;
	}

	/** Where cell {@code part} of a piece whose part 0 is at {@code origin} sits. */
	public BlockPos cell(BlockPos origin, Direction facing, int part) {
		return cell(width, depth, origin, facing, part);
	}

	/** {@link #cell} for a piece of the given footprint, without the block (generators and tests). */
	public static BlockPos cell(int width, int depth, BlockPos origin, Direction facing, int part) {
		int x = part % width;
		int z = (part / width) % depth;
		int y = part / (width * depth);
		return switch (facing) {
			case EAST -> origin.offset(-z, y, x);
			case SOUTH -> origin.offset(-x, y, -z);
			case WEST -> origin.offset(z, y, -x);
			default -> origin.offset(x, y, z);
		};
	}

	public BlockPos origin(BlockPos pos, BlockState state) {
		return pos.subtract(cell(BlockPos.ZERO, state.getValue(FACING), state.getValue(PART)));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		VoxelShape model = modelShape(state, false);
		if (model != null) return model;
		int layer = state.getValue(PART) / (width * depth);
		return Block.box(0, 0, 0, 16, Math.clamp(topPx - 16 * layer, 1, 16), 16);
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		VoxelShape model = modelShape(state, true);
		return model != null ? model : super.getCollisionShape(state, level, pos, context);
	}

	/** Model-derived shapes by part, facing and outline/collision (null: none); built once, as both are asked constantly. */
	private volatile VoxelShape[] modelShapes;

	private VoxelShape modelShape(BlockState state, boolean collision) {
		VoxelShape[] shapes = modelShapes;
		if (shapes == null) {
			// not registered yet: its model shapes cannot be looked up, so ask again next time
			if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getResourceKey(this).isEmpty()) return null;
			modelShapes = shapes = buildModelShapes();
		}
		return shapes[(state.getValue(PART) * 4 + state.getValue(FACING).get2DDataValue()) * 2 + (collision ? 1 : 0)];
	}

	private VoxelShape[] buildModelShapes() {
		VoxelShape[] shapes = new VoxelShape[12 * 4 * 2];
		for (int part = 0; part < 12; part++) {
			if (!BigPropShapes.hasShape(this, part)) continue;
			for (Direction facing : Direction.Plane.HORIZONTAL) {
				int i = (part * 4 + facing.get2DDataValue()) * 2;
				shapes[i] = BigPropShapes.outline(this, part, facing);
				shapes[i + 1] = BigPropShapes.collision(this, part, facing);
			}
		}
		return shapes;
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction facing = context.getHorizontalDirection().getOpposite();
		BlockPos origin = context.getClickedPos();
		Level level = context.getLevel();
		for (int p = 0; p < parts(); p++) {
			BlockPos at = cell(origin, facing, p);
			if (!level.isInWorldBounds(at) || !level.getBlockState(at).canBeReplaced(context)) return null;
		}
		return defaultBlockState().setValue(FACING, facing).setValue(PART, 0);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		if (level.isClientSide() || state.getValue(PART) != 0) return;
		Direction facing = state.getValue(FACING);
		for (int p = 1; p < parts(); p++) {
			level.setBlock(cell(pos, facing, p), state.setValue(PART, p), Block.UPDATE_ALL);
		}
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction dir, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		int p = state.getValue(PART);
		if (p >= parts()) return state.getFluidState().createLegacyBlock();
		Direction facing = state.getValue(FACING);
		BlockPos base = origin(pos, state);
		for (int i = 0; i < parts(); i++) {
			if (i == p) continue;
			if (cell(base, facing, i).equals(neighborPos) && (!neighborState.is(this) || neighborState.getValue(PART) != i)) {
				return state.getFluidState().createLegacyBlock(); // a sunken piece leaves its water
			}
		}
		return state;
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && state.getValue(PART) < parts()) {
			Direction facing = state.getValue(FACING);
			BlockPos base = origin(pos, state);
			for (int i = 0; i < parts(); i++) {
				BlockPos at = cell(base, facing, i);
				if (at.equals(pos)) continue;
				BlockState s = level.getBlockState(at);
				if (s.is(this) && s.getValue(PART) == i) {
					level.setBlock(at, s.getFluidState().createLegacyBlock(), Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_ALL);
				}
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}
}
