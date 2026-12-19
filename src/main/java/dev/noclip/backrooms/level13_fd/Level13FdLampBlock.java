package dev.noclip.backrooms.level13_fd;

import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Four-state lighting fixture for Level 13_fd (lit, broken, flicker, dying) per 風格規範.
 */
public class Level13FdLampBlock extends Block {
	public enum Mode implements StringRepresentable {
		LIT, BROKEN, FLICKER, DYING;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);
	public static final BooleanProperty ON = BooleanProperty.create("on");
	public static final MapCodec<Level13FdLampBlock> CODEC = simpleCodec(Level13FdLampBlock::new);
	private static final VoxelShape PENDANT_SHAPE = Block.box(4, 5, 4, 12, 16, 12);
	private static final VoxelShape STRING_SHAPE = Block.box(0, 8, 0, 16, 16, 16);

	public Level13FdLampBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(MODE, Mode.LIT).setValue(ON, true));
	}

	public static int light(BlockState state) {
		return switch (state.getValue(MODE)) {
			case LIT -> 14;
			case DYING -> 7;
			case FLICKER -> state.getValue(ON) ? 11 : 0;
			case BROKEN -> 0;
		};
	}

	public static void kick(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof Level13FdLampBlock lamp && state.getValue(MODE) == Mode.FLICKER
				&& !level.getBlockTicks().hasScheduledTick(pos, lamp)) {
			level.scheduleTick(pos, lamp, 2);
		}
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(MODE, ON);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return PENDANT_SHAPE;
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return state.getValue(MODE) == Mode.FLICKER;
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		kick(level, pos);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
		if (!old.is(this) && level instanceof ServerLevel server) kick(server, pos);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(MODE) != Mode.FLICKER) return;
		boolean on = !state.getValue(ON);
		level.setBlock(pos, state.setValue(ON, on), Block.UPDATE_CLIENTS);
		if (on) level.playSound(null, pos, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.05F, 1.8F);
		int next = on ? 14 + random.nextInt(80) : (random.nextInt(6) == 0 ? 16 + random.nextInt(28) : 2 + random.nextInt(5));
		level.scheduleTick(pos, this, next);
	}

	/** Hanging pastel LED string light without solid collision. */
	public static final class LedString extends Level13FdLampBlock {
		public static final MapCodec<LedString> STRING_CODEC = simpleCodec(LedString::new);

		public LedString(Properties properties) {
			super(properties);
		}

		@Override
		protected MapCodec<? extends Block> codec() {
			return STRING_CODEC;
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return STRING_SHAPE;
		}
	}
}
