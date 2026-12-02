package dev.noclip.backrooms.level6;

import java.util.EnumMap;
import java.util.Map;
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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Multi-block 3D prop for Level 6 (supports up to 2x2x3 = 12 cells).
 * For {@code facing=north}, {@code PART = (y * depth + z) * width + x}; breaking any part breaks the whole prop.
 */
public class Level6BigBlock extends Level6FacingBlock {
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, 11);
	public final int width;
	public final int depth;
	public final int height;
	private final int topPx;

	private static Map<Direction, VoxelShape> fullShapes() {
		Map<Direction, VoxelShape> map = new EnumMap<>(Direction.class);
		for (Direction d : Direction.Plane.HORIZONTAL) map.put(d, Shapes.block());
		return map;
	}

	public Level6BigBlock(Properties properties, int width, int depth, int topPx) {
		super(properties, fullShapes(), true);
		this.width = width;
		this.depth = depth;
		this.topPx = topPx;
		this.height = (topPx + 15) / 16;
		registerDefaultState(defaultBlockState().setValue(PART, 0));
	}

	public int parts() {
		return width * depth * height;
	}

	public BlockPos cell(BlockPos origin, Direction facing, int part) {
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
		super.createBlockStateDefinition(builder);
		builder.add(PART);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		int layer = state.getValue(PART) / (width * depth);
		int h = Math.clamp(topPx - 16 * layer, 1, 16);
		return Block.box(0, 0, 0, 16, h, 16);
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
		if (p >= parts()) return Blocks.AIR.defaultBlockState();
		Direction facing = state.getValue(FACING);
		BlockPos base = origin(pos, state);
		for (int i = 0; i < parts(); i++) {
			if (i == p) continue;
			BlockPos other = cell(base, facing, i);
			if (other.equals(neighborPos) && (!neighborState.is(this) || neighborState.getValue(PART) != i)) {
				return Blocks.AIR.defaultBlockState();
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
					level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_ALL);
				}
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}
}
