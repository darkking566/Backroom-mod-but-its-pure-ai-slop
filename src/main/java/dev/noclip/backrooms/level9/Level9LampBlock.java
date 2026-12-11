package dev.noclip.backrooms.level9;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A sodium street lamp's head, on top of its post, reaching out over the road toward {@link #FACING} (二.3: half burn
 * steady, a fifth flicker, the rest are dead; Wikidot: "a few flicker, now and then one comes on"). A flickering lamp
 * goes through bursts of on and off once in a while; a dead one, very rarely, lights for a moment. {@link #LIT} is what
 * gives the light, so the watch's warnings (四.2) and the black fog can put lamps out and on.
 */
public class Level9LampBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level9LampBlock> CODEC = simpleCodec(Level9LampBlock::new);
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);
	/** A flicker burst: how many toggles, and how long between them. */
	private static final int BURST = 12;
	private static final VoxelShape SHAPE = Block.box(6, 0, 6, 10, 6, 10);

	public enum Mode implements StringRepresentable {
		STEADY, FLICKER, DEAD;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public Level9LampBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, true).setValue(MODE, Mode.STEADY));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LIT, MODE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return state.getValue(MODE) != Mode.STEADY;
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (out.containsKey(pos.asLong())) return;
		Mode mode = state.getValue(MODE);
		// Dead lamps come on for a moment about one random tick in forty; flickering ones start a burst every other.
		if (mode == Mode.DEAD && random.nextInt(40) != 0) return;
		if (mode == Mode.FLICKER && random.nextBoolean()) return;
		level.scheduleTick(pos, this, 2 + random.nextInt(6));
		level.setBlock(pos, state.setValue(LIT, mode == Mode.DEAD), Block.UPDATE_CLIENTS);
		burst.put(pos.asLong(), mode == Mode.DEAD ? 3 : BURST);
	}

	/** Toggles left in a lamp's burst; lamps forget theirs when the server stops, and simply settle where they are. */
	private final java.util.Map<Long, Integer> burst = dev.noclip.backrooms.core.ServerState.track(new java.util.concurrent.ConcurrentHashMap<>());

	/** Lamps the watch has put out (四.2): until when (game time) each stays dark. */
	private final java.util.Map<Long, Long> out = dev.noclip.backrooms.core.ServerState.track(new java.util.concurrent.ConcurrentHashMap<>());

	/** The watch puts a lamp out after {@code delay} ticks, for {@code ticks}; it comes back as it was. */
	static void watchOut(ServerLevel level, BlockPos pos, int delay, int ticks) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof Level9LampBlock lamp)) return;
		lamp.burst.remove(pos.asLong());
		lamp.out.put(pos.asLong(), level.getGameTime() + delay + ticks);
		level.scheduleTick(pos, lamp, Math.max(1, delay));
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		Long until = out.get(pos.asLong());
		if (until != null) {
			if (level.getGameTime() < until) {
				if (state.getValue(LIT)) {
					level.setBlock(pos, state.setValue(LIT, false), Block.UPDATE_CLIENTS);
					level.playSound(null, pos, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.3F, 0.8F);
				}
				level.scheduleTick(pos, this, (int) Math.max(1, until - level.getGameTime()));
				return;
			}
			out.remove(pos.asLong());
		}
		Integer left = burst.get(pos.asLong());
		// the end of a burst or a dousing: back to what the lamp is
		boolean steadyOn = state.getValue(MODE) != Mode.DEAD;
		if (left == null || left <= 0) {
			burst.remove(pos.asLong());
			// A flickering lamp ends lit; a dead one goes back out.
			level.setBlock(pos, state.setValue(LIT, steadyOn), Block.UPDATE_CLIENTS);
			return;
		}
		burst.put(pos.asLong(), left - 1);
		boolean lit = !state.getValue(LIT);
		level.setBlock(pos, state.setValue(LIT, lit), Block.UPDATE_CLIENTS);
		if (lit && random.nextInt(3) == 0) {
			level.playSound(null, pos, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.15F, 1.6F + random.nextFloat() * 0.3F);
		}
		level.scheduleTick(pos, this, 1 + random.nextInt(lit ? 8 : 4));
	}
}
