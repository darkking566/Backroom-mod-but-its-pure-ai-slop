package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.level11.L11.Mat;
import dev.noclip.backrooms.level11.Level11Layout.Ring;
import dev.noclip.backrooms.props.BigPropBlock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 11's shifting streetscape (B21, 主檔第四節 2): when nobody is looking (every player is at least 24 blocks away
 * and looking elsewhere, or > 56 blocks away), parked cars swap sides or slots, billboards flip between Earth ads and
 * illegible glyphs, and roadworks appear or vanish on the curb. Never touches bases, the dead city, or anything a
 * player built.
 */
public final class Level11StreetShift {
	public enum ShiftKind {
		CAR, BILLBOARD, ROADWORK, CORNER_ERA
	}

	static final double MIN_DIST = 24.0, FAR_DIST = 56.0, MAX_LOOK_DOT = 0.25;
	private static final int MAX_TRACKED = 512;
	private static final Map<BlockPos, ShiftKind> SHIFTED = ServerState.track(Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<BlockPos, ShiftKind> eldest) {
			return size() > MAX_TRACKED;
		}
	}));

	private Level11StreetShift() {
	}

	static void register() {
		PlayerTicks.register(Level11StreetShift::tick);
	}

	// --- pure helpers (unit-testable) -------------------------------------------------------------------------------

	/** True when a viewer at (px,py,pz) looking along (lx,ly,lz) cannot see target (tx,ty,tz). */
	public static boolean isOutOfView(double px, double py, double pz, double lx, double ly, double lz,
			double tx, double ty, double tz) {
		double dx = tx - px, dy = ty - py, dz = tz - pz;
		double distSq = dx * dx + dy * dy + dz * dz;
		if (distSq < MIN_DIST * MIN_DIST) return false;
		if (distSq > FAR_DIST * FAR_DIST) return true;
		double d = Math.sqrt(distSq);
		double lLen = Math.sqrt(lx * lx + ly * ly + lz * lz);
		if (lLen < 1.0E-6) return false;
		double dot = (dx * lx + dy * ly + dz * lz) / (d * lLen);
		return dot < MAX_LOOK_DOT;
	}

	/** Bases never shift (原文「有人長住的地方保持原樣」); the dead city is frozen. */
	public static boolean canShiftAt(long seed, int x, int z) {
		return Level11Bases.around(x, z) == null && Level11Layout.ring(x, z) != Ring.DEAD;
	}

	/** Pure car-movement clearance check (unit-testable without loading Minecraft blocks). */
	public static boolean canMoveCarTo(Set<BlockPos> currentCells, List<BlockPos> destCells, Predicate<BlockPos> isFree,
			Predicate<BlockPos> hasFloor) {
		int minY = Integer.MAX_VALUE;
		for (BlockPos d : destCells) if (d.getY() < minY) minY = d.getY();
		for (BlockPos dest : destCells) {
			if (!currentCells.contains(dest) && !isFree.test(dest)) return false;
			if (dest.getY() == minY && !hasFloor.test(dest.below())) return false;
		}
		return true;
	}

	/** True only when EVERY player in the level is out of view of {@code pos}. */
	public static boolean nobodyLooking(ServerLevel level, BlockPos pos) {
		double tx = pos.getX() + 0.5, ty = pos.getY() + 0.5, tz = pos.getZ() + 0.5;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator()) continue;
			Vec3 eye = p.getEyePosition();
			Vec3 look = p.getLookAngle();
			if (!isOutOfView(eye.x, eye.y, eye.z, look.x, look.y, look.z, tx, ty, tz)) return false;
		}
		return true;
	}

	// --- runtime ----------------------------------------------------------------------------------------------------

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level11.is(level)) return;
		long now = level.getGameTime();
		if (now % 100 != 0 || level.players().getFirst() != player) return;
		if (level.getRandom().nextDouble() >= 0.25) return;
		tryShift(level, player, null);
	}

	/** Attempts one unseen streetscape shift near {@code anchor}. */
	public static boolean tryShift(ServerLevel level, ServerPlayer anchor, @Nullable ShiftKind forced) {
		long seed = Level11ExitWatch.seed(level);
		RandomSource rng = level.getRandom();
		ShiftKind kind = forced != null ? forced : ShiftKind.values()[rng.nextInt(ShiftKind.values().length)];
		return switch (kind) {
			case CAR -> shiftCar(level, anchor, seed, rng);
			case BILLBOARD -> shiftBillboard(level, anchor, seed, rng);
			case ROADWORK -> shiftRoadwork(level, anchor, seed, rng);
			case CORNER_ERA -> shiftCornerEra(level, seed);
		};
	}

	private static boolean shiftCornerEra(ServerLevel level, long seed) {
		Level11Scenes.Scene w07 = Level11Scenes.standard("W07");
		if (w07 == null) return false;
		BlockPos mid = new BlockPos(w07.i() * Level11Layout.P + 32, Level11Layout.GROUND + 4, w07.j() * Level11Layout.P + 32);
		if (!level.isLoaded(mid) || !nobodyLooking(level, mid)) return false;
		Level11Scenes.applyEra(level, seed, Level11Scenes.currentEra(level) + 1);
		return true;
	}

	private static boolean matchesPlan(long seed, ServerLevel level, BlockPos pos) {
		if (SHIFTED.containsKey(pos)) return true;
		int code = Level11Plan.column(seed, pos.getX(), pos.getZ()).at(pos.getY());
		BlockState got = level.getBlockState(pos);
		if (code == L11.AIR) return got.isAir();
		return got.getBlock() == Level11Blocks.state(code).getBlock();
	}

	private static boolean shiftCar(ServerLevel level, ServerPlayer anchor, long seed, RandomSource rng) {
		BlockPos base = anchor.blockPosition();
		for (int t = 0; t < 24; t++) {
			int dx = rng.nextInt(80) - 40, dz = rng.nextInt(80) - 40;
			if (dx * dx + dz * dz < 25 * 25) continue;
			BlockPos pos = new BlockPos(base.getX() + dx, Level11Layout.GROUND + 1, base.getZ() + dz);
			if (!level.isLoaded(pos) || !canShiftAt(seed, pos.getX(), pos.getZ()) || !nobodyLooking(level, pos)) continue;
			BlockState st = level.getBlockState(pos);
			if (!(st.getBlock() instanceof Level11CarBlock car) || st.getValue(BigPropBlock.PART) != 0) continue;
			if (!matchesPlan(seed, level, pos)) continue;
			Direction facing = st.getValue(BigPropBlock.FACING);
			int stepX = facing.getAxis() == Direction.Axis.X ? (rng.nextBoolean() ? 6 : -6) : (rng.nextBoolean() ? 5 : 0);
			int stepZ = facing.getAxis() == Direction.Axis.Z ? (rng.nextBoolean() ? 6 : -6) : (rng.nextBoolean() ? 5 : 0);
			if (stepX == 0 && stepZ == 0) stepZ = 6;
			BlockPos dest = pos.offset(stepX, 0, stepZ);
			if (!canShiftAt(seed, dest.getX(), dest.getZ()) || !nobodyLooking(level, dest)) continue;
			if (Level11CarBlock.tryShiftBy(level, car, pos, facing, stepX, stepZ)) {
				SHIFTED.put(dest.immutable(), ShiftKind.CAR);
				return true;
			}
		}
		return false;
	}

	private static boolean shiftBillboard(ServerLevel level, ServerPlayer anchor, long seed, RandomSource rng) {
		Block bb0 = Level11Blocks.block(Mat.BILLBOARD);
		Block bb1 = Level11Blocks.block(Mat.BILLBOARD_ALT);
		Block bb2 = Level11Blocks.block(Mat.BILLBOARD_GLITCH);
		BlockPos base = anchor.blockPosition();
		for (int t = 0; t < 36; t++) {
			int dx = rng.nextInt(84) - 42, dz = rng.nextInt(84) - 42;
			if (dx * dx + dz * dz < 25 * 25) continue;
			int dy = rng.nextInt(8) + 2;
			BlockPos pos = new BlockPos(base.getX() + dx, Level11Layout.GROUND + dy, base.getZ() + dz);
			if (!level.isLoaded(pos) || !canShiftAt(seed, pos.getX(), pos.getZ()) || !nobodyLooking(level, pos)) continue;
			BlockState st = level.getBlockState(pos);
			if (!st.is(bb0) && !st.is(bb1) && !st.is(bb2)) continue;
			if (!matchesPlan(seed, level, pos)) continue;
			Block next = st.is(bb0) ? bb1 : st.is(bb1) ? bb2 : bb0;
			level.setBlock(pos, next.defaultBlockState().setValue(Level11FacingBlock.FACING, st.getValue(Level11FacingBlock.FACING)),
					Block.UPDATE_CLIENTS);
			SHIFTED.put(pos.immutable(), ShiftKind.BILLBOARD);
			return true;
		}
		return false;
	}

	private static boolean shiftRoadwork(ServerLevel level, ServerPlayer anchor, long seed, RandomSource rng) {
		Block barrier = Level11Blocks.prop("construction_barrier");
		Block cone = Level11Blocks.prop("traffic_cone");
		BlockPos base = anchor.blockPosition();
		List<BlockPos> candidates = new ArrayList<>();
		for (int dx = -40; dx <= 40; dx++) {
			for (int dz = -40; dz <= 40; dz++) {
				if (dx * dx + dz * dz < 25 * 25) continue;
				int px = base.getX() + dx, pz = base.getZ() + dz;
				if (!canShiftAt(seed, px, pz)) continue;
				Level11Streets.Spot s = Level11Streets.spot(px, pz);
				if (!s.street() || s.canal() || (s.inX() && s.inZ())) continue;
				candidates.add(new BlockPos(px, Level11Layout.GROUND + 1, pz));
			}
		}
		if (candidates.isEmpty()) return false;
		int start = rng.nextInt(candidates.size());
		for (int k = 0; k < candidates.size(); k++) {
			BlockPos pos = candidates.get((start + k) % candidates.size());
			if (!level.isLoaded(pos) || !nobodyLooking(level, pos)) continue;
			if (!level.getBlockState(pos.below()).is(Level11Blocks.block(Mat.SIDEWALK))) continue;
			BlockState cur = level.getBlockState(pos);
			if (cur.is(barrier) && SHIFTED.get(pos) == ShiftKind.ROADWORK) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				if (level.getBlockState(pos.east()).is(cone)) level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				SHIFTED.remove(pos);
				return true;
			}
			if (cur.isAir() && matchesPlan(seed, level, pos) && level.getBlockState(pos.east()).isAir()) {
				Level11Streets.Spot s = Level11Streets.spot(pos.getX(), pos.getZ());
				Direction dir = s.inX() ? Direction.EAST : Direction.SOUTH;
				level.setBlock(pos, barrier.defaultBlockState().setValue(Level11PropBlock.FACING, dir), Block.UPDATE_CLIENTS);
				level.setBlock(pos.east(), cone.defaultBlockState().setValue(Level11PropBlock.FACING, dir), Block.UPDATE_CLIENTS);
				SHIFTED.put(pos.immutable(), ShiftKind.ROADWORK);
				return true;
			}
		}
		return false;
	}
}
