package dev.noclip.backrooms.level10;

import dev.noclip.backrooms.core.ExitSigns;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.RoadWalk;
import dev.noclip.backrooms.core.RoadWalk.Walk;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.level10.Level10Layout.Column;
import dev.noclip.backrooms.level10.Level10Layout.Cover;
import dev.noclip.backrooms.level10.Level10Layout.Road;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 10's ways out (docs/5-樓層/017-Level10-豐裕麥田.md 五.2) and the words by them (core.ExitSigns, rewritten):
 * walking a long road the whole way (to 11), standing in a canola patch (to 184), lying on the bottom of a lake's deep
 * middle (to a water level), and the farmhouse's quiet door (to 5, Level10QuietDoorBlock). The buildings' papers
 * (M.E.G.'s notice and lab slip, the family's diary) are written the same way. Checked once a second; each exit is tried
 * at most every ten seconds, so a refusal is not said every step, and a refused road walk keeps its count.
 */
final class Level10Exits {
	/** Chalk-white, the way words are written on boards and stones here; reads against wood, earth and grass alike. */
	private static final int PAPER = 0xE6DFC8;
	/** Sideways and backward slack of a road walk (blocks), and the share of the road that must be walked. */
	static final double SLACK = 64, SHARE = 0.5;
	/** Seconds in the canola, and on the lake's bottom (五.2: 3 秒). */
	static final int CANOLA_SECONDS = 3, LAKE_SECONDS = 3;
	/** The lake's deep middle: this deep or more. */
	static final int LAKE_CORE = Level10Layout.DEEPEST - 1;
	/** 五.2 暫定: a random open water level; only Level 7 for now (37, 37.1 join when they are made). */
	static final List<String> WATER_LEVELS = List.of("7");
	static final int RETRY = 200;

	private static final Map<UUID, Walk> ROAD = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> CANOLA = ServerState.track(new HashMap<>()), LAKE = ServerState.track(new HashMap<>());
	private static final Map<UUID, Map<String, Long>> TRIED = ServerState.track(new HashMap<>());

	private Level10Exits() {
	}

	static void register() {
		ExitSigns.level(Level10::is, PAPER).wall("l10.quiet_door", Level10Blocks.QUIET_DOOR).extra(Level10Exits::planned).register();
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer player) leave(player);
		});
	}

	static void leave(ServerPlayer player) {
		ROAD.remove(player.getUUID());
		CANOLA.remove(player.getUUID());
		LAKE.remove(player.getUUID());
	}

	static @Nullable Walk roadWalk(ServerPlayer player) {
		return ROAD.get(player.getUUID());
	}

	/** Sets a player's road walk (the acceptance test starts one near the end instead of walking 3,000 blocks). */
	static void setRoadWalk(ServerPlayer player, Walk walk) {
		ROAD.put(player.getUUID(), walk);
	}

	/** The long road whose track is within {@link #SLACK} of x at z (the plot's own line or a neighbour's), or null. */
	static @Nullable Road roadNear(long seed, double x, int z) {
		int pi = Level10Layout.plotX(seed, (int) Math.floor(x), z);
		Road best = null;
		double bestSide = SLACK;
		for (int i = pi - 1; i <= pi + 1; i++) {
			Road r = Level10Layout.roadAt(seed, i, z);
			if (r == null) continue;
			double side = Math.abs(x - (Level10Layout.trackXAt(seed, i, z) + 0.5));
			if (side <= bestSide) {
				bestSide = side;
				best = r;
			}
		}
		return best;
	}

	/** The walk after one more second at x, z; null off every road. */
	static @Nullable Walk step(long seed, @Nullable Walk walk, double x, double z) {
		Road r = roadNear(seed, x, (int) Math.floor(z));
		if (r == null) return null;
		double side = Math.abs(x - (Level10Layout.trackXAt(seed, r.line(), (int) Math.floor(z)) + 0.5));
		return RoadWalk.next(walk, r.key(), r.progress(z), side, 1, SLACK);
	}

	/** Once a second in Level 10. */
	static void second(ServerPlayer player, ServerLevel level) {
		if (player.isSpectator()) return;
		long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState()), now = level.getGameTime();
		UUID id = player.getUUID();
		double x = player.getX(), z = player.getZ();

		Walk walk = step(seed, ROAD.get(id), x, z);
		if (walk == null) ROAD.remove(id);
		else {
			ROAD.put(id, walk);
			Road r = roadNear(seed, x, (int) Math.floor(z));
			if (r != null && r.key() == walk.key() && RoadWalk.arrived(walk, r.length(), SHARE)) tryExit(player, "11", now);
		}

		BlockPos feet = player.blockPosition();
		Column c = Level10ChunkGenerator.column(seed, feet.getX(), feet.getZ());
		count(CANOLA, id, c.cover() == Cover.CANOLA && feet.getY() <= c.ground() + 2, CANOLA_SECONDS, () -> tryExit(player, "184", now));
		boolean onBottom = player.isInWater() && c.water() != Level10Layout.NO_LAKE && c.water() - c.ground() >= LAKE_CORE
				&& feet.getY() <= c.ground() + 2;
		count(LAKE, id, onBottom, LAKE_SECONDS,
				() -> tryExit(player, WATER_LEVELS.get(level.getRandom().nextInt(WATER_LEVELS.size())), now));
	}

	private static void count(Map<UUID, Integer> seconds, UUID id, boolean in, int needed, Runnable then) {
		if (!in) {
			seconds.remove(id);
			return;
		}
		int s = seconds.getOrDefault(id, 0) + 1;
		if (s >= needed) {
			s = 0;
			then.run();
		}
		seconds.put(id, s);
	}

	private static boolean tryExit(ServerPlayer player, String key, long now) {
		Map<String, Long> tried = TRIED.computeIfAbsent(player.getUUID(), u -> new HashMap<>());
		Long last = tried.get(key);
		if (last != null && now - last < RETRY && now >= last) return false;
		tried.put(key, now);
		LevelExits.use(player, key);
		return true;
	}

	// --- the words -------------------------------------------------------------------------------------------------

	/** Words that belong to the plan, for one chunk: the long roads' mouths, canola posts, lake stones, the papers. */
	static List<ExitSigns.Hint> planned(ServerLevel level, ChunkPos chunk) {
		long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
		List<ExitSigns.Hint> out = new ArrayList<>();
		Set<Long> plots = new HashSet<>();
		int x0 = chunk.getMinBlockX(), z0 = chunk.getMinBlockZ();
		for (int x = x0; x < x0 + 16; x++) {
			for (int z = z0; z < z0 + 16; z++) {
				Column c = Level10ChunkGenerator.column(seed, x, z);
				plots.add((long) c.pi() << 32 ^ (c.pj() & 0xFFFFFFFFL));
				Road r = c.road();
				if (r != null && Math.round(r.progress(z)) == 7 && x == Level10Layout.trackXAt(seed, r.line(), z)) {
					// on the median, read by someone who just came out on the road (Level10Travel stands them at 4)
					out.add(ExitSigns.onFloor("l10.road_ruts", new BlockPos(x, c.ground() + 1, z), Direction.NORTH));
				}
				if (Level10Layout.lakeStone(seed, c)) out.add(ExitSigns.onFloor("l10.lake_deep", new BlockPos(x, c.ground() + 2, z), landward(seed, x, z)));
			}
		}
		for (long plot : plots) {
			int pi = (int) (plot >> 32), pj = (int) plot;
			int[] canola = Level10Layout.canola(seed, pi, pj);
			if (canola != null) {
				int[] cp = Level10Layout.canolaPost(canola);
				if (inChunk(chunk, cp[0], cp[1])) {
					Column c = Level10ChunkGenerator.column(seed, cp[0], cp[1]);
					if (c.cover() != Cover.CANOLA && c.building() == null) {
						// on the post itself, facing away from the patch, above the wheat
						Vec3 at = Vec3.atBottomCenterOf(new BlockPos(cp[0], c.ground() + 2, cp[1])).add(0.16, -0.05, 0);
						out.add(new ExitSigns.Hint("l10.canola_yellow", at, Direction.EAST, false, 40));
					}
				}
			}
			Level10Buildings.Building b = Level10Buildings.of(seed, pi, pj);
			if (b != null) papers(b, chunk, out);
		}
		return out;
	}

	/** M.E.G.'s notice and lab slip in their barns, the diary in the story barn. */
	static void papers(Level10Buildings.Building b, ChunkPos chunk, List<ExitSigns.Hint> out) {
		if (b.kind() != Level10Buildings.Kind.BARN) return;
		if (b.variant() == Level10Buildings.Variant.MEG) {
			int[] n = Level10Buildings.NOTICE_AT, w = b.world(n[0], n[2]);
			if (inChunk(chunk, w[0], w[1])) {
				// on the board's face (Level10Blocks.NOTICE_BOARD: 2 px thick against the wall behind it)
				Direction face = b.in();
				Vec3 at = Vec3.atBottomCenterOf(new BlockPos(w[0], b.pad() + n[1], w[1])).add(face.getStepX() * -0.36, -0.05, face.getStepZ() * -0.36);
				out.add(new ExitSigns.Hint("l10.meg_notice", at, face, false, 120));
			}
			int[] s = Level10Buildings.SLIP_AT, ws = b.world(s[0], s[2]);
			if (inChunk(chunk, ws[0], ws[1])) out.add(ExitSigns.onFloor("l10.lab_slip", new BlockPos(ws[0], b.pad() + s[1], ws[1]), b.facing()));
		} else if (b.variant() == Level10Buildings.Variant.STORY) {
			int[] d = Level10Buildings.DIARY_AT, wd = b.world(d[0], d[2]);
			if (inChunk(chunk, wd[0], wd[1])) out.add(ExitSigns.onFloor("l10.diary", new BlockPos(wd[0], b.pad() + d[1], wd[1]), b.facing()));
		}
	}

	private static boolean inChunk(ChunkPos chunk, int x, int z) {
		return x >= chunk.getMinBlockX() && x <= chunk.getMaxBlockX() && z >= chunk.getMinBlockZ() && z <= chunk.getMaxBlockZ();
	}

	/** The side of a lake stone away from the water, where its reader stands. */
	static Direction landward(long seed, int x, int z) {
		Direction best = Direction.NORTH;
		double low = Double.MAX_VALUE;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			double lake = Level10ChunkGenerator.column(seed, x + d.getStepX() * 3, z + d.getStepZ() * 3).lake();
			if (lake < low) {
				low = lake;
				best = d;
			}
		}
		return best;
	}
}
