package dev.noclip.backrooms.level10;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A barn's oil lamp (二.3, the four lamp states): hanging from a beam, lit (M.E.G.'s barns kept theirs going) or dead
 * (most of them), or fallen on the floor (the story barn). It gives no light once dead or fallen.
 */
public class Level10LampBlock extends Block {
	public static final MapCodec<Level10LampBlock> CODEC = simpleCodec(Level10LampBlock::new);

	public enum Mode implements StringRepresentable {
		LIT("lit"), DEAD("dead"), FALLEN("fallen");

		private final String name;

		Mode(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}
	}

	public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);
	private static final VoxelShape HANGING = Block.box(5, 2, 5, 11, 16, 11), FALLEN = Block.box(2, 0, 4, 14, 6, 12);

	public Level10LampBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(MODE, Mode.DEAD));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(MODE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(MODE) == Mode.FALLEN ? FALLEN : HANGING;
	}
}
