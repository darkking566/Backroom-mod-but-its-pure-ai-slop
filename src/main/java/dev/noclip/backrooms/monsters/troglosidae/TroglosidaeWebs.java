package dev.noclip.backrooms.monsters.troglosidae;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Cobweb spinning for Troglosidae (option 2A enhanced):
 * <ul>
 *   <li>Combat temporary webs: expire automatically after {@value #COMBAT_WEB_TICKS} ticks (12 s).</li>
 *   <li>Native-habitat nest weaving: in its home cave, weaves a sprawling multi-layer cobweb canopy along walls,
 *       egg sacs, and ceiling arches up to {@value #MAX_NEST_WEBS} spider-woven webs, always leaving the entrance doorway
 *       clear and never overwriting water puddles.</li>
 *   <li>Spawn-egg local nest weaving: outside the spider cave, weaves a smaller nest around its territory up to
 *       {@value #SPAWN_EGG_MAX_WEBS} webs.</li>
 * </ul>
 */
public final class TroglosidaeWebs {
	public static final int COMBAT_WEB_TICKS = 12 * 20;
	public static final int MAX_NEST_WEBS = 260;
	public static final int SPAWN_EGG_MAX_WEBS = 40;
	public static final double DOOR_CLEAR_RADIUS = 3.5;

	private static final Map<ResourceKey<Level>, Map<BlockPos, Long>> TEMP_WEBS = ServerState.track(new HashMap<>());
	private static final Map<ResourceKey<Level>, Set<BlockPos>> WOVEN_WEBS = ServerState.track(new HashMap<>());

	private TroglosidaeWebs() {
	}

	public static void register() {
		PlayerTicks.register(TroglosidaeWebs::tickCleanup);
	}

	public static boolean placeTemporaryWeb(ServerLevel level, BlockPos pos) {
		if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos)) return false;
		if (!level.getBlockState(pos).isAir() || isWaterLike(level.getBlockState(pos.below()))) return false;
		level.setBlock(pos, Blocks.COBWEB.defaultBlockState(), Block.UPDATE_ALL);
		TEMP_WEBS.computeIfAbsent(level.dimension(), k -> new HashMap<>())
				.put(pos.immutable(), level.getGameTime() + COMBAT_WEB_TICKS);
		return true;
	}

	/**
	 * Weaves up to {@code maxToPlace} persistent cobwebs anchored to walls/ceiling/webs around {@code anchor}
	 * inside {@code bounds}, preserving optional doorway clearance and water puddles.
	 */
	public static int weaveNestCluster(ServerLevel level, AABB bounds, @Nullable BlockPos doorPos, BlockPos anchor,
			int maxToPlace, RandomSource random) {
		return weaveNestCluster(level, bounds, doorPos, anchor, maxToPlace, MAX_NEST_WEBS, random);
	}

	public static int weaveNestCluster(ServerLevel level, AABB bounds, @Nullable BlockPos doorPos, BlockPos anchor,
			int maxToPlace, int cap, RandomSource random) {
		int existingWoven = wovenCountIn(level, bounds);
		int budget = remainingBudget(existingWoven, cap, maxToPlace);
		if (budget <= 0) return 0;

		Set<BlockPos> tracked = WOVEN_WEBS.computeIfAbsent(level.dimension(), k -> new HashSet<>());
		int placed = 0;
		for (int attempt = 0; attempt < budget * 10 && placed < budget; attempt++) {
			int dx = random.nextInt(9) - 4;
			int dy = random.nextInt(7) - 3;
			int dz = random.nextInt(9) - 4;
			BlockPos pos = anchor.offset(dx, dy, dz);
			if (!bounds.contains(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)) continue;
			if (!level.hasChunkAt(pos)) continue;

			boolean isAir = level.getBlockState(pos).isAir();
			boolean overWater = isWaterLike(level.getBlockState(pos.below()));
			boolean anchored = touchesAnchor(level, pos);
			if (!isAllowedNestWebPos(pos, doorPos, isAir, anchored, overWater)) continue;

			BlockPos immutable = pos.immutable();
			level.setBlock(immutable, Blocks.COBWEB.defaultBlockState(), Block.UPDATE_ALL);
			tracked.add(immutable);
			placed++;
		}
		return placed;
	}

	/** Pure predicate for unit tests: computes remaining cobweb weaving budget below {@code cap}. */
	public static int remainingBudget(int wovenInBounds, int cap, int maxToPlace) {
		return Math.max(0, Math.min(maxToPlace, cap - wovenInBounds));
	}

	/** Counts spider-woven persistent cobwebs inside {@code bounds}, pruning any cleared by players. */
	public static int wovenCountIn(ServerLevel level, AABB bounds) {
		Set<BlockPos> tracked = WOVEN_WEBS.get(level.dimension());
		if (tracked == null || tracked.isEmpty()) return 0;
		int count = 0;
		Iterator<BlockPos> it = tracked.iterator();
		while (it.hasNext()) {
			BlockPos pos = it.next();
			if (level.hasChunkAt(pos) && !level.getBlockState(pos).is(Blocks.COBWEB)) {
				it.remove();
				continue;
			}
			if (bounds.contains(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)) {
				count++;
			}
		}
		return count;
	}

	/** Pure predicate for unit tests: enforces air-only, anchor requirement, doorway clear zone, and no water. */
	public static boolean isAllowedNestWebPos(BlockPos candidate, @Nullable BlockPos doorPos, boolean isAir,
			boolean touchesAnchor, boolean overWater) {
		if (!isAir || overWater || !touchesAnchor) return false;
		if (doorPos == null) return true;
		double dx = (candidate.getX() + 0.5) - (doorPos.getX() + 0.5);
		double dz = (candidate.getZ() + 0.5) - (doorPos.getZ() + 0.5);
		return dx * dx + dz * dz >= DOOR_CLEAR_RADIUS * DOOR_CLEAR_RADIUS;
	}

	private static boolean touchesAnchor(ServerLevel level, BlockPos pos) {
		for (Direction dir : Direction.values()) {
			if (level.getBlockState(pos.relative(dir)).blocksMotion()) return true;
		}
		if (level.getBlockState(pos.above()).is(Blocks.COBWEB)) {
			return level.getBlockState(pos.above(2)).blocksMotion()
					|| level.getBlockState(pos.above(3)).blocksMotion();
		}
		return false;
	}

	private static boolean isWaterLike(BlockState state) {
		if (state.is(Blocks.WATER)) return true;
		String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
		return path.contains("still_water");
	}

	private static void tickCleanup(ServerPlayer player) {
		if (player.tickCount % 20 != 0 || !(player.level() instanceof ServerLevel level)) return;
		if (level.players().isEmpty() || level.players().getFirst() != player) return;
		Map<BlockPos, Long> map = TEMP_WEBS.get(level.dimension());
		if (map == null || map.isEmpty()) return;

		long now = level.getGameTime();
		Iterator<Map.Entry<BlockPos, Long>> it = map.entrySet().iterator();
		while (it.hasNext()) {
			var entry = it.next();
			if (now < entry.getValue()) continue;
			BlockPos pos = entry.getKey();
			if (level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.COBWEB)) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			}
			it.remove();
		}
	}
}
