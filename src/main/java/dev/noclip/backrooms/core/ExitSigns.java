package dev.noclip.backrooms.core;

import com.mojang.math.Transformation;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A few words written beside every way out of a level (docs/1-遊戲玩法/README.md, "出口與提示"; the user, 2026-11-30):
 * about where it leads, or a warning that makes you want to do the very thing it warns against. Whether to listen is
 * up to the player. Level 0 has its own (level0.ExitHints, which works from its template); every other level says
 * which of its blocks are ways out, and the words are written the first time a player comes near enough to load them:
 * above a door on the wall it is set in, else on the wall beside it, else on the floor in front; a hatch in the floor
 * gets them on the floor beside it. A level may also add words that belong to no block (a stretch of tunnel that folds
 * into another level), worked out from its plan.
 *
 * <p>The words are text displays tagged {@link #TAG}, saved with the chunk; before writing, any already there is
 * looked for, so a chunk loaded again is not written twice.
 */
public final class ExitSigns {
	/** Shared with level0.ExitHints, so anything that clears or counts exit hints finds both. */
	public static final String TAG = "noclip_exit_hint";
	/** Two hints closer than this are the same one (two columns of one wide door, say). */
	private static final double SAME = 1.6;

	/**
	 * Words to write: graffiti.noclip_backrooms.exit.&lt;key&gt;, where, which way they face, flat on the floor or not;
	 * {@code color} -1 writes them in the level's colour; {@code args} fill the translation's %s (a marker's number).
	 */
	public record Hint(String key, Vec3 at, Direction facing, boolean floor, int width, int color, List<Object> args) {
		public Hint(String key, Vec3 at, Direction facing, boolean floor, int width, int color) {
			this(key, at, facing, floor, width, color, List.of());
		}

		public Hint(String key, Vec3 at, Direction facing, boolean floor, int width) {
			this(key, at, facing, floor, width, -1);
		}

		/** The same words in another colour (written by something else: tar, blood). */
		public Hint inColor(int rgb) {
			return new Hint(key, at, facing, floor, width, rgb, args);
		}
	}

	/** One way out: what is written beside it, and every block it is made of (a door's lower and upper half). */
	public record Exit(String key, Set<Block> blocks) {
		public boolean has(BlockState state) {
			return blocks.contains(state.getBlock());
		}
	}

	/** Where to write about the exit whose lowest block is at {@code pos}, or null to write nothing there. */
	public interface Placer {
		Hint at(ServerLevel level, BlockPos pos, BlockState state, Exit exit);
	}

	/** Words a level adds by plan for one chunk (not tied to a block). */
	public interface Extra {
		List<Hint> in(ServerLevel level, ChunkPos chunk);
	}

	private record Entry(Exit exit, Placer placer) {
		String key() {
			return exit.key();
		}
	}

	private record Rules(Predicate<ServerLevel> level, Map<Block, Entry> blocks, int color, List<Extra> extras) {
	}

	private static final List<Rules> RULES = new ArrayList<>();
	/** Chunks loaded but not yet looked at, by level: their entities load later than they do. */
	private static final Map<ServerLevel, Set<Long>> PENDING = new WeakHashMap<>();
	/** Hints that fall in a chunk whose entities were not loaded yet when their exit was found. */
	private static final Map<ServerLevel, Map<Long, List<Hint>>> WAITING = new WeakHashMap<>();
	private static boolean registered;

	private ExitSigns() {
	}

	/** Starts the rules for one level; {@code color} is the colour the words are written in. */
	public static Builder level(Predicate<ServerLevel> level, int color) {
		return new Builder(level, color);
	}

	public static final class Builder {
		private final Predicate<ServerLevel> level;
		private final int color;
		private final Map<Block, Entry> blocks = new HashMap<>();
		private final List<Extra> extras = new ArrayList<>();

		private Builder(Predicate<ServerLevel> level, int color) {
			this.level = level;
			this.color = color;
		}

		/** A door or opening set in a wall (all its blocks: a door's lower and upper half are the same exit). */
		public Builder wall(String key, Block... exit) {
			return custom(key, ExitSigns::wall, exit);
		}

		/** A hatch flush with the floor. */
		public Builder floor(String key, Block... exit) {
			return custom(key, ExitSigns::floor, exit);
		}

		public Builder custom(String key, Placer placer, Block... exit) {
			Entry entry = new Entry(new Exit(key, Set.of(exit)), placer);
			for (Block block : exit) blocks.put(block, entry);
			return this;
		}

		public Builder extra(Extra extra) {
			extras.add(extra);
			return this;
		}

		public void register() {
			synchronized (RULES) {
				RULES.add(new Rules(level, Map.copyOf(blocks), color, List.copyOf(extras)));
			}
			listen();
		}
	}

	private static synchronized void listen() {
		if (registered) return;
		registered = true;
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
			if (rules(level).isEmpty()) return;
			PENDING.computeIfAbsent(level, l -> new HashSet<>()).add(chunk.getPos().pack());
		});
		ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
			Set<Long> pending = PENDING.get(level);
			if (pending != null) pending.remove(chunk.getPos().pack());
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 11) return;
			for (var entry : new ArrayList<>(PENDING.entrySet())) {
				ServerLevel level = entry.getKey();
				// Writing can load more chunks (and add to the set), so the ready ones are taken out first.
				List<Long> ready = new ArrayList<>();
				for (long packed : entry.getValue()) if (level.areEntitiesLoaded(packed)) ready.add(packed);
				entry.getValue().removeAll(ready);
				for (long packed : ready) {
					LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.unpack(packed).x(), ChunkPos.unpack(packed).z());
					if (chunk != null) look(level, chunk);
					Map<Long, List<Hint>> waiting = WAITING.get(level);
					List<Hint> held = waiting == null ? null : waiting.remove(packed);
					if (held != null) for (Hint hint : held) write(level, hint, colorFor(level, hint));
				}
			}
		});
	}

	private static List<Rules> rules(ServerLevel level) {
		List<Rules> out = new ArrayList<>();
		synchronized (RULES) {
			for (Rules rules : RULES) if (rules.level().test(level)) out.add(rules);
		}
		return out;
	}

	private static int colorFor(ServerLevel level, Hint hint) {
		List<Rules> rules = rules(level);
		return rules.isEmpty() ? 0x2A1A12 : rules.getFirst().color();
	}

	/** Finds the exits in a chunk and writes beside each, and the level's planned words that fall in it. */
	private static void look(ServerLevel level, LevelChunk chunk) {
		for (Rules rules : rules(level)) {
			LevelChunkSection[] sections = chunk.getSections();
			int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
			for (int i = 0; i < sections.length; i++) {
				LevelChunkSection section = sections[i];
				if (section == null || section.hasOnlyAir() || !section.maybeHas(s -> rules.blocks().containsKey(s.getBlock()))) continue;
				int y0 = level.getSectionYFromSectionIndex(i) << 4;
				for (int y = 0; y < 16; y++) {
					for (int z = 0; z < 16; z++) {
						for (int x = 0; x < 16; x++) {
							BlockState state = section.getBlockState(x, y, z);
							Entry entry = rules.blocks().get(state.getBlock());
							if (entry == null) continue;
							BlockPos pos = new BlockPos(x0 + x, y0 + y, z0 + z);
							// Only from the bottom of a column of the same exit.
							Entry below = rules.blocks().get(level.getBlockState(pos.below()).getBlock());
							if (below != null && below.key().equals(entry.key())) continue;
							Hint hint = entry.placer().at(level, pos, state, entry.exit());
							if (hint != null) place(level, hint, rules.color());
						}
					}
				}
			}
			for (Extra extra : rules.extras()) {
				for (Hint hint : extra.in(level, chunk.getPos())) place(level, hint, rules.color());
			}
		}
	}

	/** Writes now if the chunk the words fall in has its entities, else when it gets them. */
	private static void place(ServerLevel level, Hint hint, int color) {
		long packed = ChunkPos.pack(BlockPos.containing(hint.at()));
		if (level.areEntitiesLoaded(packed)) {
			write(level, hint, color);
		} else {
			WAITING.computeIfAbsent(level, l -> new HashMap<>()).computeIfAbsent(packed, p -> new ArrayList<>()).add(hint);
		}
	}

	private static void write(ServerLevel level, Hint hint, int levelColor) {
		int color = hint.color() >= 0 ? hint.color() : levelColor;
		Vec3 at = hint.at();
		AABB around = new AABB(at.x - SAME, at.y - SAME, at.z - SAME, at.x + SAME, at.y + SAME, at.z + SAME);
		if (!level.getEntitiesOfClass(Display.TextDisplay.class, around, e -> e.entityTags().contains(TAG)).isEmpty()) return;
		Display.TextDisplay text = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level);
		text.setText(dev.noclip.backrooms.core.story.Scrawl.of(Component.translatable("graffiti.noclip_backrooms.exit." + hint.key(), hint.args().toArray())).withColor(color));
		text.setBackgroundColor(0);
		text.setLineWidth(hint.width());
		text.setBillboardConstraints(Display.BillboardConstraints.FIXED);
		text.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.7F, 0.7F, 0.7F), new Quaternionf()));
		// Facing out from the wall; on the floor, face up, read by someone standing on the facing side.
		text.snapTo(at.x, at.y, at.z, hint.facing().toYRot(), hint.floor() ? -90 : 0);
		level.addFreshEntity(text);
		text.addTag(TAG);
	}

	// Placing

	/** Nothing to bump into: air, or something that lets you walk through. Not loaded counts as not open. */
	public static boolean open(ServerLevel level, BlockPos pos) {
		return loaded(level, pos) && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
	}

	/** A flat face to write on (in a loaded chunk: looking never loads one). */
	public static boolean face(ServerLevel level, BlockPos pos, Direction side) {
		return loaded(level, pos) && level.getBlockState(pos).isFaceSturdy(level, pos, side);
	}

	private static boolean loaded(ServerLevel level, BlockPos pos) {
		return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
	}

	/** Words on the face of the block at {@code wall} that looks {@code facing}, a little above its middle. */
	public static Hint onWall(String key, BlockPos wall, Direction facing, int width) {
		Vec3 at = Vec3.atBottomCenterOf(wall).add(facing.getStepX() * 0.52, 0.22, facing.getStepZ() * 0.52);
		return new Hint(key, at, facing, false, width);
	}

	/** Words lying on top of the block under {@code air}, read by someone standing beyond it on the {@code facing} side. */
	public static Hint onFloor(String key, BlockPos air, Direction facing) {
		Vec3 at = Vec3.atBottomCenterOf(air).add(facing.getStepX() * 0.35, 0.02, facing.getStepZ() * 0.35);
		return new Hint(key, at, facing, true, 90);
	}

	/** The side of an exit at {@code bottom} people stand on: its own facing if it has one and that side is open. */
	public static Direction front(ServerLevel level, BlockPos bottom, BlockState state) {
		for (var property : List.of(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.FACING)) {
			if (state.hasProperty(property)) {
				Direction facing = state.getValue(property);
				if (facing.getAxis().isHorizontal() && open(level, bottom.relative(facing))) return facing;
			}
		}
		Direction half = null;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			if (!open(level, bottom.relative(d))) continue;
			if (open(level, bottom.relative(d).above())) return d;
			if (half == null) half = d;
		}
		return half;
	}

	/** A door or opening in a wall: above it, else beside it, else on the floor in front. */
	public static Hint wall(ServerLevel level, BlockPos bottom, BlockState state, Exit exit) {
		Direction facing = front(level, bottom, state);
		if (facing == null) return null;
		String key = exit.key();
		BlockPos top = bottom;
		while (top.getY() - bottom.getY() < 8 && exit.has(level.getBlockState(top.above()))) top = top.above();
		BlockPos above = top.above();
		if (face(level, above, facing) && open(level, above.relative(facing))) return onWall(key, above, facing, 110);
		BlockPos eye = top.equals(bottom) ? bottom : bottom.above();
		for (Direction side : new Direction[] {facing.getCounterClockWise(), facing.getClockWise()}) {
			BlockPos beside = eye.relative(side);
			if (face(level, beside, facing) && !exit.has(level.getBlockState(beside)) && open(level, beside.relative(facing))) {
				return onWall(key, beside, facing, 60);
			}
		}
		return inFront(level, bottom, facing, key);
	}

	/** On the floor in front of something standing at {@code bottom}, or null if there is no floor there. */
	public static Hint inFront(ServerLevel level, BlockPos bottom, Direction facing, String key) {
		for (int out = 1; out <= 2; out++) {
			BlockPos air = bottom.relative(facing, out);
			if (open(level, air) && face(level, air.below(), Direction.UP)) return onFloor(key, air, facing);
		}
		return null;
	}

	/** A hatch in the floor: on the floor beside it. */
	public static Hint floor(ServerLevel level, BlockPos hatch, BlockState state, Exit exit) {
		String key = exit.key();
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos beside = hatch.relative(d);
			if (!loaded(level, beside) || exit.has(level.getBlockState(beside))) continue;
			BlockPos air = beside.above();
			if (open(level, air) && face(level, beside, Direction.UP)) return onFloor(key, air, d);
		}
		// A hatch sunk one lower than the floor round it.
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos air = hatch.above().relative(d);
			if (open(level, air.above()) && face(level, air, Direction.UP)) return onFloor(key, air.above(), d);
		}
		return null;
	}
}
