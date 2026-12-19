package dev.noclip.backrooms.level13;

import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Flush 4-state ceiling fixture for Level 13 (docs/6-畫面規範/風格規範.md: lit, broken, flicker, dying).
 * Shares the ceiling slab at {@code dy == 4} so headroom underneath stays 3 full blocks.
 */
public class Level13LampBlock extends Block {
	public enum Mode implements StringRepresentable {
		LIT, BROKEN, FLICKER, DYING;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);
	public static final BooleanProperty ON = BooleanProperty.create("on");
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	public static final MapCodec<Level13LampBlock> CODEC = simpleCodec(Level13LampBlock::new);

	public Level13LampBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(MODE, Mode.LIT).setValue(ON, true));
	}

	public static int light(BlockState state) {
		return switch (state.getValue(MODE)) {
			case LIT -> 15;
			case DYING -> 8;
			case FLICKER -> state.getValue(ON) ? 12 : 0;
			case BROKEN -> 0;
		};
	}

	public static void kick(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof Level13LampBlock lamp && state.getValue(MODE) == Mode.FLICKER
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
		if (on) level.playSound(null, pos, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.06F, 1.7F);
		int next = on ? 10 + random.nextInt(70) : (random.nextInt(6) == 0 ? 18 + random.nextInt(30) : 2 + random.nextInt(5));
		level.scheduleTick(pos, this, next);
	}

	/** Batten ceiling lamp aligned along X or Z. */
	public static final class Axial extends Level13LampBlock {
		public static final MapCodec<Axial> AXIAL_CODEC = simpleCodec(Axial::new);

		public Axial(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(MODE, Mode.LIT).setValue(ON, true).setValue(AXIS, Direction.Axis.Z));
		}

		@Override
		protected MapCodec<? extends Block> codec() {
			return AXIAL_CODEC;
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(MODE, ON, AXIS);
		}
	}
}
