package dev.noclip.backrooms.level11;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** A Level 11 surface in one of sixteen paints (carpet, drywall, wallpaper, awnings): one texture, coloured by TINT. */
public class Level11TintedBlock extends Block {
	public static final IntegerProperty TINT = IntegerProperty.create("tint", 0, 15);
	public static final MapCodec<Level11TintedBlock> CODEC = simpleCodec(Level11TintedBlock::new);

	public Level11TintedBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(TINT, 0));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(TINT);
	}
}
