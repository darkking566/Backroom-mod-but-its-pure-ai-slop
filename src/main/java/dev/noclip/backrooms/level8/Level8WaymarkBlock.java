package dev.noclip.backrooms.level8;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Ninth Avenue marker (四.5): the M.E.G. falcon and an arrow painted on the rock in faintly glowing paint, facing
 * into the tunnel. {@link #LEFT}: the arrow points left as you look at it. The number beside it is a text display
 * (core.ExitSigns, written by Level8Waymarks). Generated only: no item, nothing to pick up. Fading paint glows less.
 */
public class Level8WaymarkBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level8WaymarkBlock> CODEC = simpleCodec(Level8WaymarkBlock::new);
	public static final BooleanProperty LEFT = BooleanProperty.create("left");
	/** How worn the paint is: 0 fresh .. 3 barely there (not repainted by the Empty Nest's crew, Level8Upkeep). */
	public static final IntegerProperty FADE = IntegerProperty.create("fade", 0, 3);
	private static final VoxelShape NORTH = Block.box(1, 2, 15, 15, 14, 16);
	private static final VoxelShape SOUTH = Block.box(1, 2, 0, 15, 14, 1);
	private static final VoxelShape WEST = Block.box(15, 2, 1, 16, 14, 15);
	private static final VoxelShape EAST = Block.box(0, 2, 1, 1, 14, 15);

	public Level8WaymarkBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LEFT, false).setValue(FADE, 0));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LEFT, FADE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(FACING)) {
			case SOUTH -> SOUTH;
			case WEST -> WEST;
			case EAST -> EAST;
			default -> NORTH;
		};
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}
}
