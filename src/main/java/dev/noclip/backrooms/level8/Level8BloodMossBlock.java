package dev.noclip.backrooms.level8;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Dimly glowing crimson blood-moss around the Arm Woodland pillars, solid on the floor or thin tendrils on top (Phase 2). */
public class Level8BloodMossBlock extends Block {
	public static final MapCodec<Level8BloodMossBlock> CODEC = simpleCodec(Level8BloodMossBlock::new);
	public static final BooleanProperty FLAT = BooleanProperty.create("flat");
	private static final VoxelShape FLAT_SHAPE = Block.box(0, 0, 0, 16, 2, 16);

	public Level8BloodMossBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FLAT, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FLAT);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(FLAT) ? FLAT_SHAPE : Shapes.block();
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(FLAT) ? Shapes.empty() : Shapes.block();
	}
}
