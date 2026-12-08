package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.level7.Level7Layout.Island;
import dev.noclip.backrooms.level7.Level7Layout.Piece;
import dev.noclip.backrooms.level7.Level7Layout.Placed;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The four island kinds (2026-12-07, user: fewer islands, none alike, each worth landing on), each with its own cache:
 * <ul>
 *   <li>REEF: black sea stacks round a shallow lagoon; the biggest stack is hollow at the waterline, a stash and an old
 *       fire inside (the only island fire, so the only island that warms).</li>
 *   <li>CEILING: a slab of Backrooms ceiling floating carpet-up, one edge sinking, the corner of a room still standing
 *       on it with its furniture, a filing cabinet and a green emergency lamp.</li>
 *   <li>SUNKEN_HOUSE: a two-storey house drowned to its upper floor; swim in through a ground-floor window for the chest.</li>
 *   <li>RUST_TOWER: a rusted lattice tower on a rock knoll, a ladder up its spine to a lamp platform with a toolbox.</li>
 * </ul>
 * Rock comes from {@link #rockTop} (the generator fills it up from the seabed, like every island stack); everything else
 * from {@link #block}. All x / z here are region-local.
 */
final class Level7Islands {
	private static final int SEA = Level7Layout.SEA_TOP;
	static final int VARIANT_COUNT = 3;

	private Level7Islands() {
	}

	/** Which of the 3 structural/furnishing variants (0, 1, 2) this island uses, independent of kind and turn. */
	static int variant(Island is) {
		return (int) Math.floorMod(Level7Layout.regionHash(is.hash() ^ 0x7A17L, is.cx(), is.cz()), VARIANT_COUNT);
	}

	// ------------------------------------------------------------------ shapes

	/** Reef stack i: {x, z, radius x 10, height above the sea}. Stack 0 is the hollow one, nearest the lagoon. */
	static int[] stack(Island is, int i) {
		long h = is.hash();
		int v = variant(is);
		int n = stacks(is);
		double a = i * Math.PI * 2 / n + (h >>> (8 + i * 4) & 15) / 15.0 * (v == 1 ? 0.35 : 0.8);
		double dist = is.radius() * (i == 0 ? 0.55 : (v == 1 && i == 1 ? 0.55 : 0.62 + (h >>> (20 + i * 3) & 7) / 7.0 * 0.35));
		if (v == 1 && i == 1) a = (h >>> 8 & 15) / 15.0 * 0.35 + Math.PI; // twin stack opposite stack 0 for the sea arch
		int r10 = i == 0 ? 38 : (v == 1 && i == 1 ? 34 : 20 + (int) (h >>> (30 + i * 2) & 3) * 5);
		int basePeak = v == 2 ? Math.max(10, is.peak() - 4) : is.peak();
		int height = i == 0 ? basePeak
				: (v == 1 && i == 1 ? Math.max(10, basePeak - 2) : 5 + (int) Math.floorMod(h >>> (40 + i * 3), (long) Math.max(3, basePeak - 6)));
		return new int[] {is.cx() + (int) Math.round(Math.cos(a) * dist), is.cz() + (int) Math.round(Math.sin(a) * dist), r10, height};
	}

	static int stacks(Island is) {
		int v = variant(is);
		if (v == 1) return 3 + (int) Math.floorMod(is.hash() >>> 4, 2L);
		if (v == 2) return 5 + (int) Math.floorMod(is.hash() >>> 4, 3L);
		return 4 + (int) Math.floorMod(is.hash() >>> 4, 3L);
	}

	/** The tower's foot (the flattened top of its knoll) and its height above that. */
	static int towerBase(Island is) {
		return SEA + 3;
	}

	static int towerHeight(Island is) {
		int v = variant(is);
		int h = 26 + (int) Math.floorMod(is.hash() >>> 44, 11L);
		if (v == 1) return h - 4; // sturdier lighthouse-frame watchtower
		if (v == 2) return h - 8; // snapped-top heavy signal tower
		return h;
	}

	/** Ceiling slab: the room is built in a frame turned by a quarter turn per this; the slab dips away from the room. */
	private static int turn(Island is) {
		return (int) (is.hash() >>> 60 & 3);
	}

	/** Frame (u, v) to region-local offset (dx, dz) for the island's turn: u is east, v is south before turning. */
	private static int[] rot(Island is, int u, int v) {
		return switch (turn(is)) {
			case 1 -> new int[] {-v, u};
			case 2 -> new int[] {-u, -v};
			case 3 -> new int[] {v, -u};
			default -> new int[] {u, v};
		};
	}

	private static Direction rot(Island is, Direction d) {
		for (int i = 0; i < turn(is); i++) d = d.getClockWise();
		return d;
	}

	private static boolean onSlab(Island is, int dx, int dz) {
		int v = variant(is);
		int[] f = unrot(is, dx, dz);
		int fu = f[0], fv = f[1];
		if (v == 1) {
			// Variant 1: broken corridor strip elongated along u
			if (Math.abs(fu) > is.radius() + 2 || Math.abs(fv) > 5) return false;
			if (Math.abs(fu) <= 5 && Math.abs(fv) <= 3) return true; // keep core corridor floor solid under furniture
			return dip(is, dx, dz) == 0 || Math.floorMod(Level7Layout.regionHash(is.hash(), dx, dz), 7) != 0;
		}
		if (v == 2) {
			// Variant 2: broad cruciform partition slab
			double a = Math.atan2(dz, dx);
			double ph = (is.hash() >>> 12 & 0xFFFF) / 65535.0 * Math.PI * 2;
			double r = (is.radius() + 1) * (1 + 0.10 * Math.cos(4 * a + ph));
			if (Math.hypot(dx, dz) > r) return false;
			if (Math.abs(fu) <= 4 && Math.abs(fv) <= 4) return true; // keep partition core solid under furniture
			return dip(is, dx, dz) == 0 || Math.floorMod(Level7Layout.regionHash(is.hash(), dx, dz), 8) != 0;
		}
		double a = Math.atan2(dz, dx);
		double ph = (is.hash() >>> 12 & 0xFFFF) / 65535.0 * Math.PI * 2;
		double r = is.radius() * (1 + 0.15 * Math.sin(4 * a + ph) + 0.08 * Math.cos(7 * a - ph));
		if (Math.hypot(dx, dz) > r) return false;
		if (Math.abs(fu) <= 3 && Math.abs(fv) <= 3) return true;
		return dip(is, dx, dz) == 0 || Math.floorMod(Level7Layout.regionHash(is.hash(), dx, dz), 9) != 0; // holes where it sinks
	}

	/** How far the slab has sunk at (dx, dz): 0 by the room, 1 or 2 toward the far edge. */
	private static int dip(Island is, int dx, int dz) {
		int[] far = rot(is, 1, 1);
		double proj = (dx * far[0] + dz * far[1]) / Math.sqrt(2) / is.radius();
		return proj > 0.7 ? 2 : proj > 0.4 ? 1 : 0;
	}

	/** The slab's carpet layer at (dx, dz) (its concrete is the block under it). */
	static int carpetY(Island is, int dx, int dz) {
		return Level7Layout.SURFACE_Y + 1 - dip(is, dx, dz);
	}

	// ------------------------------------------------------------------ rock

	/** Top rock at region-local (x, z); local, so the generator and {@link #pieces} always agree. */
	static int rockTop(Island is, int x, int z) {
		int dx = x - is.cx(), dz = z - is.cz();
		if (Math.abs(dx) > is.radius() + 12 || Math.abs(dz) > is.radius() + 12) return Integer.MIN_VALUE;
		return switch (is.kind()) {
			case REEF -> reefTop(is, x, z, dx, dz);
			case CEILING -> Integer.MIN_VALUE; // it floats
			case SUNKEN_HOUSE -> {
				// the house stands on a rock stack whose top is seven under the sea
				double d = Math.max(Math.abs(dx), Math.abs(dz)) + 0.8 * Math.sin(Math.atan2(dz, dx) * 3 + (is.hash() & 7));
				if (d <= 6) yield SEA - 7;
				yield d > 8.5 ? Integer.MIN_VALUE : SEA - 7 - (int) Math.round((d - 6) * 30);
			}
			case RUST_TOWER -> {
				if (Math.max(Math.abs(dx), Math.abs(dz)) <= 3) yield towerBase(is);
				double a = Math.atan2(dz, dx);
				double ph = (is.hash() >>> 12 & 0xFFFF) / 65535.0 * Math.PI * 2;
				double r = 7 * (1 + 0.2 * Math.sin(3 * a + ph) + 0.1 * Math.cos(5 * a - ph));
				double d = Math.hypot(dx, dz) / r;
				if (d > 1.3) yield Integer.MIN_VALUE;
				if (d > 1) yield SEA - (int) Math.round((d - 1) * 40);
				double needle = Math.max(0, Math.sin(x * 1.31 + z * 0.77 + ph) * Math.sin(z * 1.17 - x * 0.59)) * 2.5;
				// broken rock heaped round the levelled foot, higher than it in places
				yield Math.min(towerBase(is) + 3, SEA + 1 + (int) Math.round(7 * (1 - d) + needle * (1 - d) * 1.5));
			}
		};
	}

	private static int reefTop(Island is, int x, int z, int dx, int dz) {
		double a = Math.atan2(dz, dx);
		double ph = (is.hash() >>> 12 & 0xFFFF) / 65535.0 * Math.PI * 2;
		double dr = Math.hypot(dx, dz) / (is.radius() * (1 + 0.12 * Math.sin(3 * a + ph)));
		int v = variant(is);
		int top;
		if (dr < 0.72) {
			top = SEA - 3 + (Level7Layout.valueNoise(is.hash() ^ 0x1A6L, x, z, 5) > 0.3 ? 1 : 0); // the lagoon, wading deep
		} else if (dr <= 1.0) {
			double n = Level7Layout.valueNoise(is.hash() ^ 0x8EEFL, x, z, 4);
			top = SEA - 1 + (n > 0.1 ? 1 : 0) + (n > 0.5 ? 1 : 0); // the reef ring, breaking the surface in places
		} else if (dr <= 1.35) {
			top = SEA - 2 - (int) Math.round((dr - 1) * is.radius() * 8);
		} else {
			top = Integer.MIN_VALUE;
		}
		if (v == 2) {
			// Variant 2: a small flat tidal shelf at the reef's south-east edge holding a grounded skiff
			int[] shelf = groundedShelf(is);
			if (Math.abs(x - shelf[0]) <= 2 && Math.abs(z - shelf[1]) <= 1) {
				top = Math.max(top, SEA + 1);
			}
		}
		for (int i = 0; i < stacks(is); i++) {
			int[] s = stack(is, i);
			double r = s[2] / 10.0;
			double d = Math.hypot(is.cx() + dx - s[0], is.cz() + dz - s[1]);
			if (d <= r) {
				double jag = Math.sin(x * 1.7 + z * 0.9 + i) * Math.cos(z * 1.3 - x * 0.6) * 1.5;
				top = Math.max(top, SEA + (int) Math.round(s[3] * (1 - 0.3 * (d / r) * (d / r)) + jag));
			} else if (d <= r + 2.5) {
				top = Math.max(top, SEA - 1 - (int) Math.round((d - r) * 1.5));
			}
		}
		return top;
	}

	/** Center of the small flat basalt shelf where Reef variant 2 grounds a broken skiff (opposite stack 0). */
	private static int[] groundedShelf(Island is) {
		int[] s0 = stack(is, 0);
		double ux = is.cx() - s0[0], uz = is.cz() - s0[1], ul = Math.max(1e-6, Math.hypot(ux, uz));
		int sx = is.cx() + (int) Math.round(ux / ul * is.radius() * 0.72);
		int sz = is.cz() + (int) Math.round(uz / ul * is.radius() * 0.72);
		return new int[] {sx, sz};
	}

	/** Highest block an island column can hold, for the generator's loop. */
	static int columnTop(Island is, int lx, int lz) {
		if (Math.abs(lx - is.cx()) > is.radius() + 12 || Math.abs(lz - is.cz()) > is.radius() + 12) return Integer.MIN_VALUE;
		return switch (is.kind()) {
			case REEF -> SEA + is.peak() + 4;
			case CEILING -> SEA + 8;
			case SUNKEN_HOUSE -> SEA + 12;
			case RUST_TOWER -> towerBase(is) + towerHeight(is) + 5;
		};
	}

	// ------------------------------------------------------------------ built parts

	/** Everything on the island that is not plain rock, or null (rock, sea and air then follow as usual). */
	static @Nullable BlockState block(Level7ChunkGenerator.Palette m, Island is, int x, int y, int z, int lx, int lz, int rockTop,
			List<Placed> pieces) {
		int dx = lx - is.cx(), dz = lz - is.cz();
		if (Math.abs(dx) > is.radius() + 12 || Math.abs(dz) > is.radius() + 12 || y < SEA - 8) return null;
		boolean water = y <= SEA;
		BlockState piece = Level7ChunkGenerator.piece(m, pieces, lx, y, lz, water);
		if (piece != null) return piece;
		int[] lamp = lamp(is);
		if (lamp != null && lamp[0] == lx && lamp[1] == y && lamp[2] == lz) {
			return m.pieces().at(Piece.EMERGENCY_LIGHT, Direction.from2DDataValue(lamp[3]), lamp[4], water);
		}
		return switch (is.kind()) {
			case REEF -> grotto(m, is, y, lx, lz);
			case CEILING -> ceiling(m, is, x, y, z, dx, dz);
			case SUNKEN_HOUSE -> house(m, is, y, dx, dz);
			case RUST_TOWER -> tower(m, is, y, dx, dz);
		};
	}

	/** The hollow in the biggest stack: a dry room at the waterline, open toward the lagoon; variant 1 adds a sea arch. */
	private static @Nullable BlockState grotto(Level7ChunkGenerator.Palette m, Island is, int y, int lx, int lz) {
		if (variant(is) == 1 && y >= SEA + 6 && y <= SEA + 10) {
			// Variant 1: natural basalt arch bridging stack 0 and stack 1 across the lagoon
			int[] a = stack(is, 0), b = stack(is, 1);
			double vx = b[0] - a[0], vz = b[1] - a[1], len2 = vx * vx + vz * vz;
			if (len2 > 16) {
				double t = ((lx - a[0]) * vx + (lz - a[1]) * vz) / len2;
				if (t >= 0.15 && t <= 0.85) {
					double px = a[0] + t * vx, pz = a[1] + t * vz;
					double dist = Math.hypot(lx - px, lz - pz);
					int archY = SEA + 7 + (int) Math.round(2.5 * Math.sin(t * Math.PI));
					if (dist <= 1.6 && (y == archY || y == archY - 1)) return m.basalt();
				}
			}
		}
		if (y < SEA + 1 || y > SEA + 3) return null;
		int[] s = stack(is, 0);
		double r = s[2] / 10.0;
		double ox = lx - s[0], oz = lz - s[1];
		double d = Math.hypot(ox, oz);
		if (d < r - 0.9) return Blocks.AIR.defaultBlockState();
		double ux = is.cx() - s[0], uz = is.cz() - s[1], ul = Math.max(1e-6, Math.hypot(ux, uz));
		if (y <= SEA + 2 && d <= r + 0.6 && d > 0 && (ox * ux + oz * uz) / (d * ul) > 0.55) return Blocks.AIR.defaultBlockState();
		return null;
	}

	private static @Nullable BlockState ceiling(Level7ChunkGenerator.Palette m, Island is, int x, int y, int z, int dx, int dz) {
		if (!onSlab(is, dx, dz)) return null;
		int v = variant(is);
		int carpet = carpetY(is, dx, dz);
		if (y == carpet) {
			return Math.floorMod(Level7ChunkGenerator.columnHash(is.hash() ^ 0x9D1L, x, z), v == 1 ? 4 : 6) == 0 ? m.puddle() : m.carpet();
		}
		if (y == carpet - 1) return m.slab();
		// ceiling beams under it, hanging into the water
		if (y == carpet - 2 && Math.floorMod(dx + dz, v == 2 ? 3 : 5) == 0) return m.beam();
		int[] f = unrot(is, dx, dz);
		int u = f[0], fv = f[1];
		if (v == 1) {
			// Variant 1: broken office corridor with two parallel walls
			boolean northWall = fv == -3 && u >= -5 && u <= 5;
			boolean southWall = fv == 3 && u >= -5 && u <= 5;
			if ((northWall || southWall) && y > carpet) {
				if (southWall && u == 0 && y <= carpet + 2) return null; // side doorway
				int height = 2 + (int) Math.floorMod(Level7Layout.regionHash(is.hash() ^ 0xA11L, u, fv), 3L);
				if (y <= carpet + height) return m.wall();
			}
			return null;
		}
		if (v == 2) {
			// Variant 2: cruciform partition walls splitting the slab into four open cubicles
			boolean spineX = fv == 0 && u >= -4 && u <= 4;
			boolean spineZ = u == 0 && fv >= -4 && fv <= 4;
			if ((spineX || spineZ) && y > carpet) {
				if ((spineX && u == -2 || spineZ && fv == 2) && y <= carpet + 2) return null; // pass-through gaps
				int height = 2 + (int) Math.floorMod(Level7Layout.regionHash(is.hash() ^ 0xA11L, u, fv), 3L);
				if (y <= carpet + height) return m.wall();
			}
			return null;
		}
		boolean wallA = fv == -3 && u >= -3 && u <= 2, wallB = u == -3 && fv >= -3 && fv <= 2;
		boolean stray = fv == 4 && u >= -1 && u <= 2; // a lone stretch of wall further out
		if ((wallA || wallB || stray) && y > carpet) {
			int height = 2 + (int) Math.floorMod(Level7Layout.regionHash(is.hash() ^ 0xA11L, u, fv), 3L);
			if (wallA && u == 0 && y <= carpet + 2) return null; // the doorway
			if (y <= carpet + height) return m.wall();
		}
		return null;
	}

	private static int[] unrot(Island is, int dx, int dz) {
		return switch (turn(is)) {
			case 1 -> new int[] {dz, -dx};
			case 2 -> new int[] {-dx, -dz};
			case 3 -> new int[] {-dz, dx};
			default -> new int[] {dx, dz};
		};
	}

	/** House storeys: carpet at {@code SEA - 6} under a flooded ground floor; the upper floor at the waterline; a gable roof. */
	static final int HOUSE_FLOOR = SEA - 6, HOUSE_UPPER = SEA, HOUSE_EAVES = SEA + 5;

	private static @Nullable BlockState house(Level7ChunkGenerator.Palette m, Island is, int y, int dx, int dz) {
		int v = variant(is);
		int ax = Math.abs(dx), az = Math.abs(dz);
		if (ax > 5 || az > 5 || y < HOUSE_FLOOR) return null;
		if (v == 1) {
			// Variant 1: flat-roofed townhouse with a broken parapet and corner verandah pillars
			if (ax == 5 && az == 5 && y >= HOUSE_UPPER && y <= HOUSE_EAVES) return m.beam();
			if (ax > 4 || az > 4 || y > HOUSE_EAVES + 1) return null;
			boolean inside = ax < 4 && az < 4;
			boolean wall = !inside;
			if (y == HOUSE_EAVES) {
				if (dx >= -1 && dx <= 1 && dz >= -1 && dz <= 1) return null; // collapsed skylight
				return m.slab();
			}
			if (y == HOUSE_EAVES + 1) {
				return wall && (dx + dz) % 3 != 0 ? m.wall() : null; // broken parapet
			}
			if (wall) {
				int along = ax == 4 ? dz : dx;
				boolean window = (Math.abs(along) == 1 || Math.abs(along) == 2)
						&& (y == HOUSE_FLOOR + 2 || y == HOUSE_FLOOR + 3 || y == HOUSE_UPPER + 2 || y == HOUSE_UPPER + 3);
				boolean door = dz == 4 && Math.abs(dx) <= 1 && (y == HOUSE_UPPER + 1 || y == HOUSE_UPPER + 2);
				if (window || door) return null;
				return m.wall();
			}
			if (dx == -3 && dz == -3 && y > HOUSE_FLOOR && y <= HOUSE_UPPER + 1) return m.ladder().setValue(
					net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, y <= SEA);
			if (y == HOUSE_FLOOR) return m.carpet();
			if (y == HOUSE_UPPER) return Math.floorMod(dx * 5 + dz * 7, 4) == 0 ? m.puddle() : m.carpet();
			return null;
		}
		if (v == 2) {
			// Variant 2: cross-gabled house (ridge along z) with its upper east wall and half-roof collapsed into the sea
			int roof = HOUSE_EAVES + 4 - ax;
			boolean inside = ax < 4 && az < 4;
			boolean wall = ax <= 4 && az <= 4 && !inside;
			if (y >= HOUSE_EAVES && ax <= 5 && az <= 5 && y == roof) {
				if (dx >= 1) return dz == -3 || dz == 0 || dz == 3 ? m.beam() : null; // exposed rafters on the collapsed side
				return ax == 0 ? m.beam() : m.roof();
			}
			if (y > HOUSE_EAVES + 4 || ax > 4 || az > 4) return null;
			if (wall) {
				if (y >= HOUSE_EAVES && y > roof - 1) return null;
				if (dx == 4 && y > HOUSE_UPPER && Math.abs(dz) <= 2) return null; // upper east wall sheared away
				int along = ax == 4 ? dz : dx;
				boolean window = (Math.abs(along) == 1 || Math.abs(along) == 2)
						&& (y == HOUSE_FLOOR + 2 || y == HOUSE_FLOOR + 3 || y == HOUSE_UPPER + 2 || y == HOUSE_UPPER + 3);
				boolean door = dz == 4 && dx == 0 && (y == HOUSE_UPPER + 1 || y == HOUSE_UPPER + 2);
				if (window || door) return null;
				return m.wall();
			}
			if (dx == 3 && dz == -3 && y > HOUSE_FLOOR && y <= HOUSE_UPPER + 1) return m.ladder().setValue(
					net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, y <= SEA);
			if (y == HOUSE_FLOOR) return m.carpet();
			if (y == HOUSE_UPPER) return Math.floorMod(dx * 7 + dz * 3, 5) == 0 ? m.puddle() : m.carpet();
			return null;
		}
		int roof = HOUSE_EAVES + 4 - az; // gable: ridge along x over the middle
		boolean inside = ax < 4 && az < 4;
		boolean wall = ax <= 4 && az <= 4 && !inside;
		if (y >= HOUSE_EAVES && ax <= 5 && az <= 5 && y == roof) {
			if (dx >= 1 && dx <= 2 && dz >= -1 && dz <= 0) return null; // fallen in
			return az == 0 ? m.beam() : m.roof();
		}
		if (y > HOUSE_EAVES + 4 || ax > 4 || az > 4) return null;
		if (wall) {
			if (y >= HOUSE_EAVES && y > roof - 1) return null; // gable ends follow the roof
			int along = ax == 4 ? dz : dx;
			boolean window = (Math.abs(along) == 1 || Math.abs(along) == 2)
					&& (y == HOUSE_FLOOR + 2 || y == HOUSE_FLOOR + 3 || y == HOUSE_UPPER + 2 || y == HOUSE_UPPER + 3);
			boolean door = dz == 4 && dx == 0 && (y == HOUSE_UPPER + 1 || y == HOUSE_UPPER + 2);
			if (window || door) return null;
			return m.wall();
		}
		// inside
		if (dx == 3 && dz == -3 && y > HOUSE_FLOOR && y <= HOUSE_UPPER + 1) return m.ladder().setValue(
				net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, y <= SEA);
		if (y == HOUSE_FLOOR) return m.carpet();
		if (y == HOUSE_UPPER) return Math.floorMod(dx * 7 + dz * 3, 5) == 0 ? m.puddle() : m.carpet();
		if (y >= HOUSE_EAVES && y < roof) return null;
		return null;
	}

	private static @Nullable BlockState tower(Level7ChunkGenerator.Palette m, Island is, int y, int dx, int dz) {
		int v = variant(is);
		int base = towerBase(is), height = towerHeight(is);
		int t = y - base;
		if (t < 1 || t > height + 3 || Math.abs(dx) > 3 || Math.abs(dz) > 3) return null;
		int mid = (int) Math.round(height * 0.45);
		BlockState plate = m.pieces().at(Piece.HULL_PLATE, Direction.NORTH, 0);
		BlockState grate = m.pieces().at(Piece.HULL_GRATE, Direction.NORTH, 0);
		BlockState girder = m.pieces().at(Piece.RUSTED_GIRDER, Direction.NORTH, 0);
		int edge = Math.max(Math.abs(dx), Math.abs(dz));
		// the spine and the ladder up its south face
		if (dx == 0 && dz == 0) return t <= height + 2 ? plate : null;
		if (dx == 0 && dz == 1 && t <= height + 1) return m.ladder().setValue(
				net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, false);
		if (v == 1) {
			// Variant 1: straight lighthouse-frame watchtower with a half-intact roof canopy over the top deck
			if (t == height + 3 && edge <= 2 && !(dx == 2 && dz == 2)) return plate;
			if (t > height && t <= height + 2 && Math.abs(dx) == 2 && Math.abs(dz) == 2) return plate;
			if ((t == mid || t == height) && edge <= 2) return grate;
			if ((t == mid + 1 || t == height + 1) && edge == 2) {
				return Math.floorMod(Level7Layout.regionHash(is.hash() ^ 0x8A1L, dx, dz * 31 + t), 6) == 0 ? null : girder;
			}
			if (t > height) return null;
			int w = 2;
			if (Math.abs(dx) == w && Math.abs(dz) == w) return plate;
			if (edge != w) return null;
			int k = t % 4;
			if (k == 0) return plate;
			int along = Math.abs(dx) == w ? dz : dx;
			int rise = (int) Math.round(-w + k * (2.0 * w) / 4);
			if ((along == rise || along == -rise) && Math.floorMod(Level7Layout.regionHash(is.hash() ^ 0xB4CEL, dx * 13 + dz, t), 7) != 0) return girder;
			return null;
		}
		if (v == 2) {
			// Variant 2: heavy squat signal tower with a rusted-out top corner and a jutting antenna boom
			if (t == height + 2 && dz == 0 && dx >= 1 && dx <= 3) return plate;
			if (t > height + 2) return null;
			if (t == mid && edge <= 2) return grate;
			if (t == height && edge <= 2 && !(dx == -2 && dz == 2)) return grate;
			if ((t == mid + 1 || t == height + 1) && edge == 2 && !(t == height + 1 && dx == -2 && dz == 2)) {
				return Math.floorMod(Level7Layout.regionHash(is.hash() ^ 0x8A1L, dx, dz * 31 + t), 5) == 0 ? null : girder;
			}
			if (t > height) return null;
			int w = t < (int) Math.round(height * 0.65) ? 3 : 2;
			if (Math.abs(dx) == w && Math.abs(dz) == w) return plate;
			if (edge != w) return null;
			int k = t % 5;
			if (k == 0) return plate;
			int along = Math.abs(dx) == w ? dz : dx;
			int rise = (int) Math.round(-w + k * (2.0 * w) / 5);
			if ((along == rise || along == -rise) && Math.floorMod(Level7Layout.regionHash(is.hash() ^ 0xB4CEL, dx * 13 + dz, t), 6) != 0) return girder;
			return null;
		}
		if (t > height + 2) return null;
		// platforms: half-way (where the legs step in) and the lamp deck, both with a railing on top
		if ((t == mid || t == height) && edge <= 2) return grate;
		if ((t == mid + 1 || t == height + 1) && edge == 2) {
			return Math.floorMod(Level7Layout.regionHash(is.hash() ^ 0x8A1L, dx, dz * 31 + t), 6) == 0 ? null : girder; // rusted gaps
		}
		if (t > height) return null;
		int w = t < mid ? 3 : t < (int) Math.round(height * 0.8) ? 2 : 1;
		if (Math.abs(dx) == w && Math.abs(dz) == w) return plate; // the legs
		if (edge != w) return null;
		int k = t % 5;
		if (k == 0) return plate; // girder rings
		// cross braces on each face between the rings, some rusted through
		int along = Math.abs(dx) == w ? dz : dx;
		int rise = (int) Math.round(-w + k * (2.0 * w) / 5);
		if ((along == rise || along == -rise) && Math.floorMod(Level7Layout.regionHash(is.hash() ^ 0xB4CEL, dx * 13 + dz, t), 7) != 0) return girder;
		return null;
	}

	// ------------------------------------------------------------------ pieces

	/** The cache, furniture and litter of an island, region-local x / z, world y. */
	static List<Placed> pieces(Island is) {
		var out = new ArrayList<Placed>();
		int v = variant(is);
		switch (is.kind()) {
			case REEF -> {
				int[] s = stack(is, 0);
				double ux = is.cx() - s[0], uz = is.cz() - s[1], ul = Math.max(1e-6, Math.hypot(ux, uz));
				int bx = s[0] - (int) Math.round(ux / ul * 1.4), bz = s[1] - (int) Math.round(uz / ul * 1.4);
				out.add(new Placed(Piece.REEF_CACHE, bx, SEA + 1, bz, Direction.NORTH));
				out.add(new Placed(Piece.CAMPFIRE_ASH, s[0] + (bx == s[0] && bz == s[1] ? 1 : 0), SEA + 1, s[1], Direction.NORTH));
				if (v == 2) {
					int[] shelf = groundedShelf(is);
					out.add(new Placed(Piece.BROKEN_SKIFF, shelf[0] - 1, SEA + 2, shelf[1], Direction.SOUTH));
				}
				// litter on the ring where the rock breaks the surface
				Piece[] kinds = switch (v) {
					case 1 -> new Piece[] {Piece.SCRAP_PILE, Piece.DRIFTWOOD_PILE, Piece.BONE_FRAGMENTS, Piece.STACKED_WARDROBE, Piece.SCRAP_PILE};
					case 2 -> new Piece[] {Piece.SCRAP_PILE, Piece.DRIFTWOOD_PILE, Piece.ELECTRICAL_BOX, Piece.BONE_FRAGMENTS};
					default -> new Piece[] {Piece.DRIFTWOOD_PILE, Piece.BONE_FRAGMENTS, Piece.DRIFTWOOD_PILE, Piece.SCRAP_PILE, Piece.BONE_FRAGMENTS};
				};
				int[] shelf = v == 2 ? groundedShelf(is) : null;
				int placed = 0;
				var used = new java.util.HashSet<Integer>();
				for (int k = 0; k < 96 && placed < kinds.length; k++) {
					double a = k * 2.399 + (is.hash() & 0xFF) / 40.0, rr = is.radius() * (0.76 + (k % 3) * 0.09);
					int lx = is.cx() + (int) Math.round(Math.cos(a) * rr);
					int lz = is.cz() + (int) Math.round(Math.sin(a) * rr);
					if (shelf != null && Math.abs(lx - shelf[0]) <= 3 && Math.abs(lz - shelf[1]) <= 2) continue;
					int top = rockTop(is, lx, lz);
					if (top < SEA || top > SEA + 2 || nearStack(is, lx, lz) || !used.add(lx * 1024 + lz)) continue; // dry rock, free
					out.add(new Placed(kinds[placed++], lx, top + 1, lz, Direction.from2DDataValue(k & 3)));
				}
			}
			case CEILING -> {
				if (v == 1) {
					place(out, is, Piece.OFFICE_CABINET, -3, -2, Direction.SOUTH);
					place(out, is, Piece.HOUSE_BOOKCASE, 2, -2, Direction.SOUTH);
					place(out, is, Piece.COFFEE_TABLE, -1, 0, Direction.NORTH);
					place(out, is, Piece.FOLDING_CHAIR, 1, 1, Direction.WEST);
					place(out, is, Piece.HOUSE_CHAIR, -3, 1, Direction.EAST);
				} else if (v == 2) {
					place(out, is, Piece.OFFICE_CABINET, -3, -2, Direction.EAST);
					place(out, is, Piece.HOUSE_BOOKCASE, 2, -3, Direction.SOUTH);
					place(out, is, Piece.HOUSE_BOOKCASE, -3, 2, Direction.NORTH);
					place(out, is, Piece.COFFEE_TABLE, 2, 2, Direction.NORTH);
					place(out, is, Piece.HOUSE_CHAIR, 3, 1, Direction.WEST);
				} else {
					// the room's corner: cabinet by the doorway wall, bookcase on the side wall, table and chairs, the lamp
					place(out, is, Piece.OFFICE_CABINET, -2, -2, Direction.SOUTH);
					place(out, is, Piece.HOUSE_BOOKCASE, -2, 1, Direction.EAST);
					place(out, is, Piece.COFFEE_TABLE, 0, 0, Direction.NORTH);
					place(out, is, Piece.HOUSE_CHAIR, 1, -1, Direction.WEST);
					place(out, is, Piece.HOUSE_CHAIR, 0, 2, Direction.NORTH);
				}
			}
			case SUNKEN_HOUSE -> {
				int x = is.cx(), z = is.cz();
				if (v == 1) {
					out.add(new Placed(Piece.HOUSE_CHEST, x + 3, HOUSE_FLOOR + 1, z + 3, Direction.WEST));
					out.add(new Placed(Piece.BURIED_TABLE, x - 2, HOUSE_FLOOR + 1, z - 1, Direction.NORTH));
					out.add(new Placed(Piece.FOLDING_CHAIR, x, HOUSE_FLOOR + 1, z - 1, Direction.WEST));
					out.add(new Placed(Piece.HOUSE_BOOKCASE, x - 2, HOUSE_UPPER + 1, z - 3, Direction.SOUTH));
					out.add(new Placed(Piece.CABIN_BOOKSHELF, x + 1, HOUSE_UPPER + 1, z - 3, Direction.SOUTH));
					out.add(new Placed(Piece.COFFEE_TABLE, x - 1, HOUSE_UPPER + 1, z + 1, Direction.NORTH));
				} else if (v == 2) {
					out.add(new Placed(Piece.HOUSE_CHEST, x - 3, HOUSE_FLOOR + 1, z - 3, Direction.EAST));
					out.add(new Placed(Piece.TAR_BEDFRAME, x, HOUSE_FLOOR + 1, z + 1, Direction.NORTH));
					out.add(new Placed(Piece.BURIED_CHAIR, x - 1, HOUSE_FLOOR + 1, z + 2, Direction.NORTH));
					out.add(new Placed(Piece.HOUSE_BOOKCASE, x - 3, HOUSE_UPPER + 1, z - 1, Direction.EAST));
					out.add(new Placed(Piece.COFFEE_TABLE, x - 1, HOUSE_UPPER + 1, z + 1, Direction.NORTH));
					out.add(new Placed(Piece.HOUSE_CHAIR, x - 1, HOUSE_UPPER + 1, z - 1, Direction.SOUTH));
				} else {
					out.add(new Placed(Piece.HOUSE_CHEST, x - 3, HOUSE_FLOOR + 1, z + 3, Direction.NORTH));
					out.add(new Placed(Piece.BURIED_TABLE, x - 1, HOUSE_FLOOR + 1, z, Direction.NORTH));
					out.add(new Placed(Piece.BURIED_CHAIR, x + 1, HOUSE_FLOOR + 1, z + 1, Direction.WEST));
					out.add(new Placed(Piece.HOUSE_BOOKCASE, x - 2, HOUSE_UPPER + 1, z - 3, Direction.SOUTH));
					out.add(new Placed(Piece.COFFEE_TABLE, x - 1, HOUSE_UPPER + 1, z + 1, Direction.NORTH));
					out.add(new Placed(Piece.HOUSE_CHAIR, x + 1, HOUSE_UPPER + 1, z + 1, Direction.WEST));
				}
			}
			case RUST_TOWER -> {
				int x = is.cx(), z = is.cz(), base = towerBase(is), top = base + towerHeight(is);
				int mid = base + (int) Math.round(towerHeight(is) * 0.45);
				out.add(new Placed(Piece.TOWER_LOCKER, x + 1, top + 1, z - 1, Direction.SOUTH));
				if (v == 1) {
					out.add(new Placed(Piece.SCRAP_PILE, x - 1, mid + 1, z - 1, Direction.NORTH));
					out.add(new Placed(Piece.FOLDING_CHAIR, x + 1, mid + 1, z - 1, Direction.WEST));
					out.add(new Placed(Piece.DRIFTWOOD_PILE, x + 2, base + 1, z + 2, Direction.EAST));
				} else if (v == 2) {
					out.add(new Placed(Piece.ELECTRICAL_BOX, x - 1, mid + 1, z - 1, Direction.NORTH));
					out.add(new Placed(Piece.SCRAP_PILE, x - 2, base + 1, z + 2, Direction.EAST));
					out.add(new Placed(Piece.DRIFTWOOD_PILE, x + 2, base + 1, z + 2, Direction.SOUTH));
				} else {
					out.add(new Placed(Piece.SCRAP_PILE, x - 1, mid + 1, z - 1, Direction.NORTH));
					out.add(new Placed(Piece.DRIFTWOOD_PILE, x + 2, base + 1, z + 2, Direction.EAST));
				}
			}
		}
		return out;
	}

	/**
	 * The island's emergency lamp, {x, y, z, facing, data} (data as the generator encodes it: mode << 1 | red), or null:
	 * a green one lit on the ceiling room's wall, a green one dying underwater in the house, a red one flickering on top
	 * of the tower.
	 */
	static int @Nullable [] lamp(Island is) {
		int v = variant(is);
		return switch (is.kind()) {
			case CEILING -> {
				if (v == 1) {
					int[] d = rot(is, 0, -2);
					yield new int[] {is.cx() + d[0], carpetY(is, d[0], d[1]) + 2, is.cz() + d[1], rot(is, Direction.SOUTH).get2DDataValue(),
							Level7LampBlock.Mode.FLICKER.ordinal() << 1 | 1};
				}
				if (v == 2) {
					int[] d = rot(is, 1, -1);
					yield new int[] {is.cx() + d[0], carpetY(is, d[0], d[1]) + 2, is.cz() + d[1], rot(is, Direction.EAST).get2DDataValue(),
							Level7LampBlock.Mode.DYING.ordinal() << 1};
				}
				int[] d = rot(is, 1, -2);
				yield new int[] {is.cx() + d[0], carpetY(is, d[0], d[1]) + 2, is.cz() + d[1], rot(is, Direction.SOUTH).get2DDataValue(),
						Level7LampBlock.Mode.LIT.ordinal() << 1};
			}
			case SUNKEN_HOUSE -> {
				if (v == 1) {
					yield new int[] {is.cx() + 3, HOUSE_FLOOR + 4, is.cz() + 1, Direction.WEST.get2DDataValue(),
							Level7LampBlock.Mode.FLICKER.ordinal() << 1};
				}
				if (v == 2) {
					yield new int[] {is.cx() - 3, HOUSE_FLOOR + 4, is.cz() + 1, Direction.EAST.get2DDataValue(),
							Level7LampBlock.Mode.DYING.ordinal() << 1 | 1};
				}
				yield new int[] {is.cx() - 3, HOUSE_FLOOR + 4, is.cz() - 1, Direction.EAST.get2DDataValue(),
						Level7LampBlock.Mode.DYING.ordinal() << 1};
			}
			case RUST_TOWER -> {
				int data = v == 1 ? Level7LampBlock.Mode.LIT.ordinal() << 1
						: v == 2 ? Level7LampBlock.Mode.DYING.ordinal() << 1 | 1
						: Level7LampBlock.Mode.FLICKER.ordinal() << 1 | 1;
				yield new int[] {is.cx() - 1, towerBase(is) + towerHeight(is) + 2, is.cz(), Direction.WEST.get2DDataValue(), data};
			}
			case REEF -> null;
		};
	}

	private static boolean nearStack(Island is, int lx, int lz) {
		for (int i = 0; i < stacks(is); i++) {
			int[] s = stack(is, i);
			if (Math.hypot(lx - s[0], lz - s[1]) <= s[2] / 10.0 + 1.5) return true;
		}
		return false;
	}

	private static void place(List<Placed> out, Island is, Piece piece, int u, int v, Direction facing) {
		int[] d = rot(is, u, v);
		out.add(new Placed(piece, is.cx() + d[0], carpetY(is, d[0], d[1]) + 1, is.cz() + d[1], rot(is, facing)));
	}
}
