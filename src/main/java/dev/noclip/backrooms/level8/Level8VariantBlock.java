package dev.noclip.backrooms.level8;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Two-variant natural crust or cocoon block for Neo Moville and the Hive (Phase 2). */
public class Level8VariantBlock extends Block {
	public static final MapCodec<Level8VariantBlock> CODEC = simpleCodec(Level8VariantBlock::new);
	public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 1);

	public Level8VariantBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(VARIANT, 0));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(VARIANT);
	}
}
