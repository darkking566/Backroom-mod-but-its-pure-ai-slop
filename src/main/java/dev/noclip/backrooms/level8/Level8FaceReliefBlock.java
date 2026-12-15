package dev.noclip.backrooms.level8;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Carved facial limestone relief tile for Landmark #10, the Face Rock Room (part 0..8, Phase 2). */
public class Level8FaceReliefBlock extends Block {
	public static final MapCodec<Level8FaceReliefBlock> CODEC = simpleCodec(Level8FaceReliefBlock::new);
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, 8);

	public Level8FaceReliefBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(PART, 0));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PART);
	}
}
