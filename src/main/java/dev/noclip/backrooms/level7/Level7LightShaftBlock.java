package dev.noclip.backrooms.level7;

import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * B05 underwater light shaft: a waterlogged, see-through, untouchable cross of faint light that the generator stands in
 * columns under openings in the sea, so a player without shaders still sees light leaking down. The client tints it
 * fainter when a shader pack draws its own shafts (Level7Client).
 */
public final class Level7LightShaftBlock extends Block implements SimpleWaterloggedBlock {
	private static volatile BooleanSupplier hideShafts = () -> false;

	public Level7LightShaftBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.WATERLOGGED, true));
	}

	public static void hideWhen(BooleanSupplier predicate) {
		hideShafts = predicate != null ? predicate : () -> false;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return hideShafts.getAsBoolean() ? RenderShape.INVISIBLE : RenderShape.MODEL;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BlockStateProperties.WATERLOGGED);
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return state.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}
}
