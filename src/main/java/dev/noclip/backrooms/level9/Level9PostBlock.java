package dev.noclip.backrooms.level9;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A thin painted-metal post (street lamps, signposts); {@link #BASE}: the bottom piece, with a flared foot. */
public class Level9PostBlock extends Block {
	public static final MapCodec<Level9PostBlock> CODEC = simpleCodec(Level9PostBlock::new);
	public static final BooleanProperty BASE = BooleanProperty.create("base");
	private static final VoxelShape POLE = Block.box(6.5, 0, 6.5, 9.5, 16, 9.5);
	private static final VoxelShape FOOT = Block.box(5, 0, 5, 11, 16, 11);

	public Level9PostBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(BASE, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BASE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(BASE) ? FOOT : POLE;
	}
}
