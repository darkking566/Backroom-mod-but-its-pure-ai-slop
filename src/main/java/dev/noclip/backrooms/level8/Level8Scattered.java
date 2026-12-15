package dev.noclip.backrooms.level8;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrappedChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.jspecify.annotations.Nullable;

/**
 * Deterministic scattered micro-landmarks inside lost (shuffling, down-gravity, non-avenue) caves (Phase 3):
 * <ul>
 *   <li>3 old-camp / broken plank bridge variants ({@link Kind#OLD_CAMP_BRIDGE}, {@link Kind#OLD_CAMP_SURVEYOR},
 *       {@link Kind#OLD_CAMP_CACHE});</li>
 *   <li>2 bottom-band mini cold pools ({@link Kind#MINI_COLD_POOL});</li>
 *   <li>2 sub-settlement mini tar pits ({@link Kind#MINI_TAR_PIT});</li>
 *   <li>2 minor off-avenue spider nests ({@link Kind#MINOR_SPIDER_NEST}) with photographable glowing glyphs;</li>
 *   <li>3 lost explorer traces ({@link Kind#LOST_TRACE}), also placed in SQUEEZE side pockets.</li>
 * </ul>
 * <p>Uses vanilla stand-ins so pure JUnit tests run without block registries; swapped to {@code l8_} blocks in
 * {@link Level8ChunkGenerator#placed}. Never touches anything within {@link Level8Caves#SEAM} or open tunnels.
 */
final class Level8Scattered {
	enum Kind {
		NONE, OLD_CAMP_BRIDGE, OLD_CAMP_SURVEYOR, OLD_CAMP_CACHE,
		MINI_COLD_POOL, MINI_TAR_PIT, MINOR_SPIDER_NEST, LOST_TRACE
	}

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState STONE = Blocks.STONE.defaultBlockState();
	private static final BlockState GRAVEL = Blocks.GRAVEL.defaultBlockState();
	private static final BlockState WATER = Blocks.WATER.defaultBlockState();

	private Level8Scattered() {
	}

	static Kind kind(long seed, Level8Caves.Cell c) {
		if (!Level8Caves.shuffles(seed, c.cx(), c.cy(), c.cz())
				|| Level8Caves.besideFirst(c.cx(), c.cy(), c.cz())
				|| Level8Caves.flooded(seed, c.cx(), c.cy(), c.cz())
				|| c.gravity() != Direction.DOWN
				|| Level8Avenue.kind(c.cx(), c.cy(), c.cz()) != null
				|| c.type() == Level8Caves.Type.ROCK
				|| c.type() == Level8Caves.Type.VADOSE) {
			return Kind.NONE;
		}
		double r = Level8Caves.unit(seed, c.cx(), c.cy(), c.cz(), 140 + c.version() * 11);
		if (c.type() == Level8Caves.Type.SQUEEZE) {
			return r < 0.35 ? Kind.LOST_TRACE : Kind.NONE;
		}
		if (r >= 0.34) return Kind.NONE;
		int bandY = c.cy() * Level8Caves.CELL;
		List<Kind> pool = new ArrayList<>();
		if (bandY < Level8Layout.UPPER_MIN_Y) {
			pool.add(Kind.OLD_CAMP_BRIDGE);
			pool.add(Kind.OLD_CAMP_SURVEYOR);
			pool.add(Kind.OLD_CAMP_CACHE);
		}
		if (bandY < Level8Layout.ANCIENT_MIN_Y) pool.add(Kind.MINI_COLD_POOL);
		if (bandY < Level8Layout.SETTLEMENT_MIN_Y) pool.add(Kind.MINI_TAR_PIT);
		pool.add(Kind.MINOR_SPIDER_NEST);
		pool.add(Kind.LOST_TRACE);
		double sel = Level8Caves.unit(seed, c.cx(), c.cy(), c.cz(), 141 + c.version() * 11);
		return pool.get(Math.min(pool.size() - 1, (int) (sel * pool.size())));
	}

	static int subVariant(long seed, Level8Caves.Cell c) {
		Kind k = kind(seed, c);
		int mod = switch (k) {
			case MINI_COLD_POOL, MINI_TAR_PIT, MINOR_SPIDER_NEST -> 2;
			case LOST_TRACE -> 3;
			default -> 1;
		};
		return (int) (Level8Caves.unit(seed, c.cx(), c.cy(), c.cz(), 142 + c.version() * 11) * mod);
	}

	/** 9x10x9 audit box for old-camp room checks (floor stone at y=-11, chasm bottom at y=-10, camp deck at y=-7, tarp at y=-3). */
	static int[] roomBox(Level8Caves.Cell c) {
		int mx = c.cx() * Level8Caves.CELL + Level8Caves.HALF;
		int my = c.cy() * Level8Caves.CELL + Level8Caves.HALF;
		int mz = c.cz() * Level8Caves.CELL + Level8Caves.HALF;
		return new int[] {mx - 4, mx + 4, my - 11, my - 2, mz - 4, mz + 4};
	}

	/**
	 * Plan block override inside a scattered cell, or {@code null} to fall back to the underlying cave fill.
	 * Guaranteed never to write outside {@code |lx|, |lz| <= 10, ly in [-11..9]} or inside open tunnels.
	 */
	static @Nullable BlockState at(long seed, Level8Caves.Cell c, int x, int y, int z) {
		Kind k = kind(seed, c);
		if (k == Kind.NONE) return null;
		int lx = x - (c.cx() * Level8Caves.CELL + Level8Caves.HALF);
		int ly = y - (c.cy() * Level8Caves.CELL + Level8Caves.HALF);
		int lz = z - (c.cz() * Level8Caves.CELL + Level8Caves.HALF);
		if (Math.abs(lx) > 10 || Math.abs(lz) > 10 || ly < -11 || ly > 9) return null;
		if (Level8Caves.inTunnel(seed, c, x, y, z)) return null;

		int sub = subVariant(seed, c);
		return switch (k) {
			case OLD_CAMP_BRIDGE -> oldCampBridge(lx, ly, lz);
			case OLD_CAMP_SURVEYOR -> oldCampSurveyor(lx, ly, lz);
			case OLD_CAMP_CACHE -> oldCampCache(lx, ly, lz);
			case MINI_COLD_POOL -> miniColdPool(lx, ly, lz, sub);
			case MINI_TAR_PIT -> miniTarPit(lx, ly, lz, sub);
			case MINOR_SPIDER_NEST -> minorSpiderNest(lx, ly, lz, sub);
			case LOST_TRACE -> lostTrace(seed, c, lx, ly, lz, sub);
			case NONE -> null;
		};
	}

	private static @Nullable BlockState oldCampBase(int lx, int ly, int lz, boolean hasChasm) {
		if (Math.abs(lx) > 4 || Math.abs(lz) > 4) return null;
		if (ly == -11) return STONE;
		if (ly == -10) return GRAVEL;
		boolean chasm = hasChasm && lx <= -3 && lx >= -4 && lz <= -2 && lz >= -4;
		if (ly == -9 || ly == -8) {
			return chasm ? AIR : STONE;
		}
		if (ly >= -7 && ly <= -3) {
			return AIR;
		}
		if (ly == -2) return STONE;
		return null;
	}

	private static @Nullable BlockState oldCampBridge(int lx, int ly, int lz) {
		if (ly == -7 && lz == -3 && lx >= -4 && lx <= -2) {
			return Blocks.BIRCH_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
		}
		if (lx == -3 && lz == 3 && ly >= -7 && ly <= -4) return Blocks.DARK_OAK_FENCE.defaultBlockState();
		if (lx == 3 && lz == 3 && ly >= -7 && ly <= -4) return Blocks.DARK_OAK_FENCE.defaultBlockState();
		if (ly == -3 && lx >= -3 && lx <= 3 && lz >= 2 && lz <= 3) return Blocks.WOOL.brown().defaultBlockState();
		if (lx == -2 && ly == -7 && lz == 3) return Blocks.BARREL.defaultBlockState();
		if (lx == -2 && ly == -6 && lz == 3) return Blocks.OAK_PRESSURE_PLATE.defaultBlockState();
		if (lx == 2 && ly == -7 && lz == 3) return Blocks.TRAPPED_CHEST.defaultBlockState().setValue(TrappedChestBlock.FACING, Direction.NORTH);
		return oldCampBase(lx, ly, lz, true);
	}

	private static @Nullable BlockState oldCampSurveyor(int lx, int ly, int lz) {
		if (lx == -3 && lz == 3 && ly >= -7 && ly <= -4) return Blocks.DARK_OAK_FENCE.defaultBlockState();
		if (lx == 3 && lz == 3 && ly >= -7 && ly <= -4) return Blocks.DARK_OAK_FENCE.defaultBlockState();
		if (lx == 3 && lz == -3 && ly >= -7 && ly <= -5) return Blocks.DARK_OAK_FENCE.defaultBlockState();
		if (ly == -3 && lx >= -3 && lx <= -1 && lz >= 2 && lz <= 3) return Blocks.WOOL.brown().defaultBlockState();
		if (lx == -3 && ly == -7 && lz == -3) return Blocks.BARREL.defaultBlockState();
		if (lx == -3 && ly == -6 && lz == -3) return Blocks.BIRCH_PRESSURE_PLATE.defaultBlockState();
		if (lx == 3 && ly == -7 && lz == -2) return Blocks.LANTERN.defaultBlockState();
		if (lx == -2 && ly == -7 && lz == 3) return Blocks.CARPET.brown().defaultBlockState();
		if (lx == 2 && ly == -7 && lz == -3) return GRAVEL;
		if (lx == 3 && ly == -7 && lz == 2) return Blocks.TRAPPED_CHEST.defaultBlockState().setValue(TrappedChestBlock.FACING, Direction.WEST);
		return oldCampBase(lx, ly, lz, false);
	}

	private static @Nullable BlockState oldCampCache(int lx, int ly, int lz) {
		if (lx == -3 && lz == 2 && ly >= -7 && ly <= -4) return Blocks.DARK_OAK_FENCE.defaultBlockState();
		if (lx == 1 && lz == 3 && ly >= -7 && ly <= -4) return Blocks.DARK_OAK_FENCE.defaultBlockState();
		if (ly == -3 && lx >= -3 && lx <= 1 && lz >= 1 && lz <= 3) return Blocks.WOOL.brown().defaultBlockState();
		if (lx == -2 && ly == -7 && lz == 3) return Blocks.BARREL.defaultBlockState();
		if (lx == -2 && ly == -6 && lz == 3) return Blocks.BARREL.defaultBlockState();
		if (lx == -1 && ly == -7 && lz == 2) return Blocks.TRAPPED_CHEST.defaultBlockState().setValue(TrappedChestBlock.FACING, Direction.SOUTH);
		if (lx == 0 && ly == -7 && lz == -2) return Blocks.SPRUCE_PRESSURE_PLATE.defaultBlockState();
		if (lx == 2 && lz == 2 && (ly == -7 || ly == -6)) return GRAVEL;
		if (lx == 3 && lz == 1 && ly == -7) return GRAVEL;
		if (lx == -3 && lz == -2 && (ly == -7 || ly == -6)) return Blocks.IRON_BARS.defaultBlockState();
		return oldCampBase(lx, ly, lz, false);
	}

	private static @Nullable BlockState miniColdPool(int lx, int ly, int lz, int sub) {
		int cx0 = sub == 0 ? 4 : -4, cz0 = sub == 0 ? 3 : -3;
		double d = Math.hypot(lx - cx0, lz - cz0);
		if (d > 4.2) return null;
		if (ly >= -7 && ly <= -4 && d <= 3.3) return AIR;
		if (d <= 2.4) {
			if (ly == -10) return STONE;
			if (ly == -9) return WATER;
			if (ly == -8) return (Math.abs(lx - cx0) + Math.abs(lz - cz0) == 2) ? Blocks.ICE.defaultBlockState() : AIR;
			return null;
		}
		if (ly == -8 && d <= 3.5) return Blocks.BLUE_ICE.defaultBlockState();
		return null;
	}

	private static @Nullable BlockState miniTarPit(int lx, int ly, int lz, int sub) {
		int cx0 = sub == 0 ? -4 : 4, cz0 = sub == 0 ? 4 : -4;
		double d = Math.hypot(lx - cx0, lz - cz0);
		if (d > 3.6) return null;
		if (ly >= -7 && ly <= -4 && d <= 2.8) return AIR;
		if (d <= 2.4 && (ly == -8 || ly == -9)) return Blocks.CONCRETE.black().defaultBlockState();
		if (sub == 1 && lx == cx0 + 2 && lz == cz0 && ly == -7) return Blocks.OAK_PRESSURE_PLATE.defaultBlockState();
		return null;
	}

	private static @Nullable BlockState minorSpiderNest(int lx, int ly, int lz, int sub) {
		int cx0 = sub == 0 ? 5 : -5, cz0 = sub == 0 ? -5 : 5;
		int wallDir = sub == 0 ? 1 : -1;
		int dx = lx - cx0, dz = lz - cz0;
		if (Math.abs(dx) > 4 || Math.abs(dz) > 4) return null;
		// Solid rock pillar backing for the glowing spider glyph at (cx0 + wallDir*3, -6, cz0)
		int pillarX = cx0 + wallDir * 3;
		if (lx == pillarX && Math.abs(dz) <= 1 && ly >= -8 && ly <= -4) return STONE;
		int glyphX = cx0 + wallDir * 2;
		if (lx == glyphX && lz == cz0 && ly == -6) {
			Direction face = wallDir > 0 ? Direction.WEST : Direction.EAST;
			return Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, face);
		}
		if (ly >= -7 && ly <= -4 && Math.abs(dx) <= 2 && Math.abs(dz) <= 2) {
			if (ly == -7 && Math.abs(dx) == 2 && Math.abs(dz) == 1) return Blocks.WOOL.white().defaultBlockState();
			if (ly == -4 && (Math.abs(dx) + Math.abs(dz)) >= 2) return Blocks.COBWEB.defaultBlockState();
			return AIR;
		}
		return null;
	}

	private static @Nullable BlockState lostTrace(long seed, Level8Caves.Cell c, int lx, int ly, int lz, int sub) {
		if (c.type() == Level8Caves.Type.SQUEEZE) {
			Level8Caves.Shape sh = new Level8Caves.Shape(seed, c);
			double amp = (1.8 + 1.1 * sh.size) * (Math.sin(sh.ph) >= 0 ? 1.0 : -1.0);
			int bt = -4;
			int bu = Mth.floor(amp * Math.sin(bt * 0.34)) + 4;
			int px = sh.alongX ? bt : bu;
			int pz = sh.alongX ? bu : bt;
			if (lx == px && lz == pz && ly == -7) {
				return Blocks.TRAPPED_CHEST.defaultBlockState().setValue(TrappedChestBlock.FACING, sh.alongX ? Direction.WEST : Direction.NORTH);
			}
			if (lx == px - (sh.alongX ? 0 : 1) && lz == pz - (sh.alongX ? 1 : 0) && ly == -7) {
				return Blocks.SPRUCE_PRESSURE_PLATE.defaultBlockState();
			}
			return null;
		}
		return switch (sub) {
			case 0 -> {
				if (lx == 3 && lz == 3 && ly == -7) yield Blocks.LANTERN.defaultBlockState();
				if (lx >= 2 && lx <= 4 && lz >= 2 && lz <= 4 && ly == -8) yield GRAVEL;
				yield null;
			}
			case 1 -> {
				if (lx == -4 && lz == 3 && ly >= -8 && ly <= -5) yield STONE;
				if (lx == -3 && lz == 3 && ly == -6) yield Blocks.REDSTONE_WALL_TORCH.defaultBlockState()
						.setValue(RedstoneWallTorchBlock.FACING, Direction.EAST).setValue(RedstoneWallTorchBlock.LIT, true);
				if (lx == -3 && lz == 3 && ly == -7) yield AIR;
				if (lx >= -3 && lx <= -2 && lz >= 2 && lz <= 4 && ly == -8) yield GRAVEL;
				yield null;
			}
			default -> {
				if (lx == -3 && lz == -3 && ly == -7) yield Blocks.TRAPPED_CHEST.defaultBlockState().setValue(TrappedChestBlock.FACING, Direction.EAST);
				if (lx == -2 && lz == -3 && ly == -7) yield Blocks.SPRUCE_PRESSURE_PLATE.defaultBlockState();
				if (lx == -3 && lz == -4 && ly == -7) yield Blocks.CARPET.brown().defaultBlockState();
				yield null;
			}
		};
	}
}
