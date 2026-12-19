package dev.noclip.backrooms.level13;

import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Wall-mounted elevator floor display panel above Level 13 elevator doors
 * ({@code normal} lit digit, {@code glitchy} scrambled amber digit, {@code off} taped out-of-order panel).
 */
public class Level13IndicatorBlock extends HorizontalDirectionalBlock {
	public enum Mode implements StringRepresentable {
		NORMAL, GLITCHY, OFF;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public static final MapCodec<Level13IndicatorBlock> CODEC = simpleCodec(Level13IndicatorBlock::new);
	public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);

	private static final VoxelShape SHAPE_N = Block.box(2, 4, 14, 14, 12, 16);
	private static final VoxelShape SHAPE_S = Block.box(2, 4, 0, 14, 12, 2);
	private static final VoxelShape SHAPE_W = Block.box(14, 4, 2, 16, 12, 14);
	private static final VoxelShape SHAPE_E = Block.box(0, 4, 2, 2, 12, 14);

	public Level13IndicatorBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MODE, Mode.NORMAL));
	}

	public static int light(BlockState state) {
		return switch (state.getValue(MODE)) {
			case NORMAL -> 6;
			case GLITCHY -> 4;
			case OFF -> 0;
		};
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, MODE);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(FACING)) {
			case EAST -> SHAPE_E;
			case SOUTH -> SHAPE_S;
			case WEST -> SHAPE_W;
			default -> SHAPE_N;
		};
	}
}
