package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.gravity.StillWaterBlock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Sudden floods (主企劃 四.4, Wikidot, B15): a low cave ({@link Level8Caves#floodProne}) with someone in it now and then
 * floods. Three seconds of warning (a low rumble, the dripping quickening), then the water rises from the cave's floor
 * {@value #HEIGHT} blocks in eight seconds; the cave's high ledges stay dry. The water stands a minute, then drains away.
 * It is the caves' still water (drawn down), so it never spills into the tunnels; under it you run out of breath
 * (Level8Events).
 * <p>shortcut: in memory; a flood caught by a server stop stays standing in its cave.
 */
final class Level8Floods {
	static final int WARN_TICKS = 3 * 20, RISE_TICKS = 8 * 20, HOLD_TICKS = 60 * 20, DRAIN_TICKS = 8 * 20;
	/** How high the water rises above the floor. */
	static final int HEIGHT = 6;
	/** Chance each second, with someone in a flood-prone cave, that it floods; and the quiet after one. */
	static final double CHANCE = 1.0 / 90;
	static final int QUIET_TICKS = 10 * 60 * 20;

	private static final class Flood {
		final int cx, cy, cz;
		final long start;
		int floor = Integer.MIN_VALUE, layers;
		final List<List<BlockPos>> placed = new ArrayList<>();

		Flood(int cx, int cy, int cz, long start) {
			this.cx = cx;
			this.cy = cy;
			this.cz = cz;
			this.start = start;
		}
	}

	private static final class State {
		final Map<Long, Flood> floods = new HashMap<>();
		final Map<Long, Long> quiet = new HashMap<>();
	}

	private static final Map<ServerLevel, State> STATES = ServerState.track(new WeakHashMap<>());

	private Level8Floods() {
	}

	static void register() {
		PlayerTicks.register(Level8Floods::tick);
	}

	private static State state(ServerLevel level) {
		return STATES.computeIfAbsent(level, l -> new State());
	}

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level8.is(level)) return;
		State s = state(level);
		long now = level.getGameTime();
		// Someone in a flood-prone cave: once a second, a roll.
		if (player.tickCount % 20 == 0 && !player.isSpectator()) {
			long seed = Level8ChunkGenerator.planSeed(level.getChunkSource().randomState());
			BlockPos at = player.blockPosition();
			int cx = Math.floorDiv(at.getX(), Level8Caves.CELL), cy = Math.floorDiv(at.getY(), Level8Caves.CELL), cz = Math.floorDiv(at.getZ(), Level8Caves.CELL);
			long key = Level8Caves.key(cx, cy, cz);
			if (Level8Caves.floodProne(seed, cx, cy, cz) && !s.floods.containsKey(key) && s.quiet.getOrDefault(key, 0L) <= now
					&& level.getRandom().nextDouble() < CHANCE) {
				s.floods.put(key, new Flood(cx, cy, cz, now));
			}
		}
		// The level's first player runs the floods.
		if (level.players().getFirst() != player) return;
		for (var it = s.floods.entrySet().iterator(); it.hasNext(); ) {
			var e = it.next();
			if (step(level, e.getValue(), now)) {
				it.remove();
				s.quiet.put(e.getKey(), now + QUIET_TICKS);
			}
		}
	}

	/** One tick of a flood; true once it has drained. */
	private static boolean step(ServerLevel level, Flood f, long now) {
		long t = now - f.start;
		int x0 = f.cx * Level8Caves.CELL, y0 = f.cy * Level8Caves.CELL, z0 = f.cz * Level8Caves.CELL;
		BlockPos middle = new BlockPos(x0 + Level8Caves.CELL / 2, y0 + Level8Caves.CELL / 2, z0 + Level8Caves.CELL / 2);
		if (!level.isLoaded(middle)) return false;
		if (t < WARN_TICKS) {
			if (t == 0) {
				for (ServerPlayer p : level.players()) {
					if (inside(f, p.blockPosition())) p.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_flood"));
				}
			}
			if (t % 10 == 0) {
				level.playSound(null, middle, SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 2.0F, 0.5F);
				level.sendParticles(ParticleTypes.DRIPPING_WATER, middle.getX(), y0 + Level8Caves.CELL - 2, middle.getZ(), 40, 10, 2, 10, 0);
			}
			return false;
		}
		if (f.floor == Integer.MIN_VALUE) f.floor = floor(level, f);
		if (t < WARN_TICKS + RISE_TICKS) {
			int want = (int) Math.min(HEIGHT, (t - WARN_TICKS) * HEIGHT / RISE_TICKS + 1);
			while (f.layers < want) layer(level, f, f.floor + f.layers++);
			if (t % 20 == 0) level.playSound(null, middle, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 2.0F, 0.6F);
			return false;
		}
		while (f.layers < HEIGHT) layer(level, f, f.floor + f.layers++);
		if (t < WARN_TICKS + RISE_TICKS + HOLD_TICKS) return false;
		// Draining, top layer first.
		long d = t - WARN_TICKS - RISE_TICKS - HOLD_TICKS;
		int keep = (int) Math.max(0, HEIGHT - (d * HEIGHT / DRAIN_TICKS) - 1);
		while (f.placed.size() > keep) {
			for (BlockPos pos : f.placed.removeLast()) {
				if (level.getBlockState(pos).is(Level8Blocks.STILL_WATER)) level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
			}
		}
		return f.placed.isEmpty() && d >= DRAIN_TICKS;
	}

	static boolean inside(Flood f, BlockPos at) {
		return Math.floorDiv(at.getX(), Level8Caves.CELL) == f.cx && Math.floorDiv(at.getY(), Level8Caves.CELL) == f.cy
				&& Math.floorDiv(at.getZ(), Level8Caves.CELL) == f.cz;
	}

	/** The cave's floor: the lowest height in the cell with any air. */
	private static int floor(ServerLevel level, Flood f) {
		int x0 = f.cx * Level8Caves.CELL, y0 = f.cy * Level8Caves.CELL, z0 = f.cz * Level8Caves.CELL;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int y = y0; y < y0 + Level8Caves.CELL; y++) {
			for (int x = x0; x < x0 + Level8Caves.CELL; x++) {
				for (int z = z0; z < z0 + Level8Caves.CELL; z++) {
					if (level.getBlockState(pos.set(x, y, z)).isAir()) return y;
				}
			}
		}
		return y0 + Level8Caves.CELL;
	}

	/** Water into every open block of one height of the cave. */
	private static void layer(ServerLevel level, Flood f, int y) {
		List<BlockPos> placed = new ArrayList<>();
		f.placed.add(placed);
		if (y >= (f.cy + 1) * Level8Caves.CELL) return;
		BlockState water = Level8Blocks.STILL_WATER.defaultBlockState().setValue(StillWaterBlock.PULL, Direction.DOWN);
		int x0 = f.cx * Level8Caves.CELL, z0 = f.cz * Level8Caves.CELL;
		for (int x = x0; x < x0 + Level8Caves.CELL; x++) {
			for (int z = z0; z < z0 + Level8Caves.CELL; z++) {
				BlockPos pos = new BlockPos(x, y, z);
				if (!level.getBlockState(pos).isAir()) continue;
				level.setBlock(pos, water, 2);
				placed.add(pos);
			}
		}
	}

	/** Tests: flood this cave now (the warning starts this tick), or skip to its draining. */
	static void startAt(ServerLevel level, int cx, int cy, int cz) {
		state(level).floods.put(Level8Caves.key(cx, cy, cz), new Flood(cx, cy, cz, level.getGameTime()));
	}

	static void drainNow(ServerLevel level) {
		long now = level.getGameTime();
		var floods = state(level).floods;
		floods.replaceAll((k, f) -> {
			Flood g = new Flood(f.cx, f.cy, f.cz, now - WARN_TICKS - RISE_TICKS - HOLD_TICKS);
			g.floor = f.floor;
			g.layers = f.layers;
			g.placed.addAll(f.placed);
			return g;
		});
	}

	static boolean flooding(ServerLevel level) {
		return !state(level).floods.isEmpty();
	}

	/** Tests: where the water stops (the floor plus {@link #HEIGHT}), or null before it rose. */
	static @Nullable Integer line(ServerLevel level) {
		for (Flood f : state(level).floods.values()) if (f.floor != Integer.MIN_VALUE) return f.floor + HEIGHT;
		return null;
	}
}
