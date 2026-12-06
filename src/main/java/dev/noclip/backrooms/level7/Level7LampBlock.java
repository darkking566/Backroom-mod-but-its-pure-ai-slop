package dev.noclip.backrooms.level7;

import com.mojang.serialization.MapCodec;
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
 * The cool-white fluorescent tube hung from a ceiling (style rules: every lamp has lit, broken, flickering and dying
 * states). A flickering one really goes dark and back on a buzzing, uneven beat; the beat starts when it is placed,
 * on its first random tick, or when {@link #kick} finds it idle (the generator cannot schedule ticks).
 */
public final class Level7LampBlock extends Block {
	public enum Mode implements StringRepresentable {
		LIT, BROKEN, FLICKER, DYING;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);
	public static final BooleanProperty ON = BooleanProperty.create("on");
	public static final MapCodec<Level7LampBlock> CODEC = simpleCodec(Level7LampBlock::new);
	private static final VoxelShape SHAPE = Block.box(1, 13, 5, 15, 16, 11);

	public Level7LampBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(MODE, Mode.LIT).setValue(ON, true));
	}

	/** Light for a state: lit 8, dying 4 (dull yellow), flickering 8 or 0 by its beat, broken 0. */
	public static int light(BlockState state) {
		return switch (state.getValue(MODE)) {
			case LIT -> 8;
			case DYING -> 4;
			case FLICKER -> state.getValue(ON) ? 8 : 0;
			case BROKEN -> 0;
		};
	}

	/** Starts a flickering lamp's beat if it has none pending. */
	public static void kick(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof Level7LampBlock lamp && state.getValue(MODE) == Mode.FLICKER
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
		return SHAPE;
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
		if (on) level.playSound(null, pos, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.08F, 1.8F);
		// Mostly on with short dark stutters, now and then a long dark spell.
		int next = on ? 6 + random.nextInt(60) : (random.nextInt(8) == 0 ? 20 + random.nextInt(40) : 1 + random.nextInt(4));
		level.scheduleTick(pos, this, next);
	}
}
