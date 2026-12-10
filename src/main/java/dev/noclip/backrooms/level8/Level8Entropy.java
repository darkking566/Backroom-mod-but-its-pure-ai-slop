package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.FlashlightRules;
import dev.noclip.backrooms.core.PlacedBlocks;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * Darkness and entropy (docs/5-樓層/015-Level8-洞穴系統.md 四.1, B10): flashlights reach a third as far and drain three
 * times as fast, and what players put down off the Ninth Avenue (torches, signs, blocks to mark the way) crumbles away
 * once nobody has been within {@value #WATCH} blocks of it for {@value #DECAY_TICKS} ticks.
 * <p>shortcut: the marks are kept in memory, so ones placed before a restart never crumble; save them if that shows.
 * <p>shortcut: the echo (monsters hearing ×1.5, longer reverb) waits for the monster work and B21's soundscape.
 * <p>The avenue's own markers fading when the outpost's crew does not come back is B12's.
 */
public final class Level8Entropy {
	/** The beam: a third of the usual reach (the original's 100 lumens down to 12 would show nothing), dimmer light. */
	public static final double BEAM_SCALE = 0.35;
	static final double BEAM_RANGE = 18.0 * BEAM_SCALE;
	static final int BEAM_LIGHT = 11;
	public static final int DRAIN = 3;
	static final int WATCH = 32;
	/** Two minutes unwatched. */
	static final long DECAY_TICKS = 2 * 60 * 20;
	/** Marks by level: position to the last game time someone was near. */
	private static final Map<ResourceKey<Level>, Map<Long, Long>> MARKS = ServerState.track(new HashMap<>());

	private Level8Entropy() {
	}

	static void register() {
		FlashlightRules.register(Level8.KEY, (level, player, infinite) -> new FlashlightRules.BeamModifier(BEAM_RANGE, BEAM_LIGHT, false, (float) BEAM_SCALE));
		FlashlightRules.registerDrain(Level8.KEY, DRAIN);
		PlacedBlocks.register(Level8Entropy::placed);
		PlayerTicks.register(Level8Entropy::tick);
	}

	private static void placed(ServerLevel level, BlockPos pos, ServerPlayer player) {
		if (!Level8.is(level) || player.isCreative() || onAvenue(pos)) return;
		MARKS.computeIfAbsent(level.dimension(), k -> new HashMap<>()).put(pos.asLong(), level.getGameTime());
	}

	static boolean onAvenue(BlockPos pos) {
		return Level8Avenue.kind(Math.floorDiv(pos.getX(), Level8Caves.CELL), Math.floorDiv(pos.getY(), Level8Caves.CELL),
				Math.floorDiv(pos.getZ(), Level8Caves.CELL)) != null;
	}

	/** Tests: whether this position is a kept mark. */
	static boolean marked(ServerLevel level, BlockPos pos) {
		Map<Long, Long> marks = MARKS.get(level.dimension());
		return marks != null && marks.containsKey(pos.asLong());
	}

	/** Tests: as if {@code ticks} had passed since every mark was last watched. */
	static void age(ServerLevel level, long ticks) {
		Map<Long, Long> marks = MARKS.get(level.dimension());
		if (marks != null) marks.replaceAll((pos, t) -> t - ticks);
	}

	/** Whether a mark last watched at {@code seen} has crumbled by {@code now}. */
	static boolean crumbled(long seen, long now) {
		return now - seen > DECAY_TICKS;
	}

	private static void tick(ServerPlayer player) {
		ServerLevel level = player.level();
		// once a second per level: the level's first player does it for everyone
		if (!Level8.is(level) || level.getGameTime() % 20 != 0 || level.players().getFirst() != player) return;
		Map<Long, Long> marks = MARKS.get(level.dimension());
		if (marks == null || marks.isEmpty()) return;
		long now = level.getGameTime();
		for (var it = marks.entrySet().iterator(); it.hasNext(); ) {
			var e = it.next();
			BlockPos pos = BlockPos.of(e.getKey());
			if (level.players().stream().anyMatch(p -> pos.closerToCenterThan(p.position(), WATCH))) {
				e.setValue(now);
			} else if (crumbled(e.getValue(), now) && level.isLoaded(pos)) {
				if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
				it.remove();
			}
		}
	}
}
