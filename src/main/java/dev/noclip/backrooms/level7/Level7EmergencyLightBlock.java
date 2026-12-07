package dev.noclip.backrooms.level7;

import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The wreck's emergency lamps (B22 doc: dim green and red): a caged lamp on a wall, facing away from it, with the
 * fluorescent tube's four states and its flicker. Dim on purpose: a few pools of light in the dark hull, not a safe
 * lit path (Tiny hears farther in the dark). Complementary will not tint mod light, so the colour is only the lens.
 */
public final class Level7EmergencyLightBlock extends Level7LampBlock implements SimpleWaterloggedBlock {
	public enum Colour implements StringRepresentable {
		GREEN, RED;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public static final EnumProperty<Colour> COLOR = EnumProperty.create("color", Colour.class);
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	private static final VoxelShape NORTH_WALL = Block.box(4, 4, 0, 12, 12, 5);
	private static final VoxelShape SOUTH_WALL = Block.box(4, 4, 11, 12, 12, 16);
	private static final VoxelShape WEST_WALL = Block.box(0, 4, 4, 5, 12, 12);
	private static final VoxelShape EAST_WALL = Block.box(11, 4, 4, 16, 12, 12);

	public Level7EmergencyLightBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(COLOR, Colour.GREEN).setValue(FACING, Direction.SOUTH)
				.setValue(BlockStateProperties.WATERLOGGED, false));
	}

	/** Light for a state: lit 6, dying 3, flickering 6 or 0, broken 0. */
	public static int light(BlockState state) {
		return switch (state.getValue(MODE)) {
			case LIT -> 6;
			case DYING -> 3;
			case FLICKER -> state.getValue(ON) ? 6 : 0;
			case BROKEN -> 0;
		};
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return simpleCodec(Level7EmergencyLightBlock::new);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(COLOR, FACING, BlockStateProperties.WATERLOGGED);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(FACING)) {
			case NORTH -> SOUTH_WALL;
			case EAST -> WEST_WALL;
			case WEST -> EAST_WALL;
			default -> NORTH_WALL;
		};
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction face = context.getClickedFace().getAxis().isHorizontal() ? context.getClickedFace() : context.getHorizontalDirection().getOpposite();
		return defaultBlockState().setValue(FACING, face)
				.setValue(BlockStateProperties.WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER));
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return state.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction dir, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		if (state.getValue(BlockStateProperties.WATERLOGGED)) ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		return super.updateShape(state, level, ticks, pos, dir, neighborPos, neighborState, random);
	}
}
