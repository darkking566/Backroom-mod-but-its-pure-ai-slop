package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.level9.Level9ChunkGenerator.Column;
import dev.noclip.backrooms.level9.Level9Layout.Band;
import dev.noclip.backrooms.level9.Level9Layout.Street;
import dev.noclip.backrooms.level9.Level9Sites.Kind;
import dev.noclip.backrooms.level9.Level9Sites.Site;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import org.jspecify.annotations.Nullable;

/**
 * Behind the houses (二.1 後排怪屋, 四.3, 四.7): what stands out in the back band and the forest:
 * <ul>
 *   <li>the cocoon house (deathmoth): walls and roof eaten through, amber cocoons and corroded timber;</li>
 *   <li>the clump's nest: a shut house whose walls have grown veined flesh and protruding limbs;</li>
 *   <li>the sunk house (dullers): only its eaves above the ground, a ladder down through the roof;</li>
 *   <li>the playground: swings, a slide, and a crawl tube with glowing white porthole windows (→ 283, Wikidot);</li>
 *   <li>a greenhouse (→ 13, Fandom);</li>
 *   <li>two houses interlocked inside one another (Phase 3, Wikidot classic);</li>
 *   <li>warped non-residential structures (Phase 3, Fandom: mini-market, blank gallery, small town hall);</li>
 *   <li>and deep in the forest a 17th-century timber-and-daub cottage with moldy thatch.</li>
 * </ul>
 */
final class Level9Back {
	/** The slot: offsets ROW0 .. ROW0 + ROW0_D - 1, along FROM .. FROM + W - 1 (its far corner still nearer this street). */
	static final int ROW0 = 42, ROW0_D = 16, W = 18, FROM = Level9Layout.CELL / 2 - W / 2;
	/** How many slots have each (first 5 keep exact Phase 0 thresholds so landmark seeds stay locked). */
	static final double COCOON = 0.07, CLUMP = 0.06, SUNK = 0.06, PLAYGROUND = 0.05, GREENHOUSE = 0.06,
			INTERLOCKED = 0.05, WARPED_PUBLIC = 0.06;
	/** The cottage: one 128-block square of forest in thirty-three has one, ten by eight. */
	static final int OLD_BUCKET = 128, OLD_W = 10, OLD_D = 8;
	static final double OLD_CHANCE = 0.03;
	/** Shell height, how far down the sunk house is, the tube (u range at v = TUBE_V, its crawl space dy). */
	static final int CLEAR = 16, H = 4, SUNK_BY = 3, TUBE_U0 = 5, TUBE_U1 = 13, TUBE_V = 10, TUBE_DY = 3, DOOR_U = W / 2;

	static final BlockState COCOON_BLOCK = Blocks.HONEYCOMB_BLOCK.defaultBlockState(), SLIME = Blocks.HONEY_BLOCK.defaultBlockState(),
			SILK = Blocks.COBWEB.defaultBlockState(), HIVE_MUD = Blocks.MUD_BRICKS.defaultBlockState(),
			FLESH = Blocks.PACKED_MUD.defaultBlockState(), ARM = Blocks.BONE_BLOCK.defaultBlockState(),
			ROT_MEAT = Blocks.NETHERRACK.defaultBlockState(), SAND = Blocks.COARSE_DIRT.defaultBlockState(),
			TUBE = Blocks.QUARTZ_BLOCK.defaultBlockState(), TUBE_WINDOW = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(),
			SLIDE = Blocks.CONCRETE.yellow().defaultBlockState(), SLIDE_SLAB = Blocks.QUARTZ_SLAB.defaultBlockState(),
			CHAIN = Blocks.IRON_CHAIN.defaultBlockState(), PANE = Blocks.STAINED_GLASS.white().defaultBlockState(),
			BED = Blocks.COARSE_DIRT.defaultBlockState(), DEAD = Blocks.DEAD_BUSH.defaultBlockState(),
			BEAM = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState(), DAUB = Blocks.CALCITE.defaultBlockState(),
			THATCH = Blocks.DRIED_KELP_BLOCK.defaultBlockState(),
			RUSTIC_TABLE_POST = Blocks.DARK_OAK_FENCE.defaultBlockState(),
			RUSTIC_TABLE_TOP = Blocks.DARK_OAK_PRESSURE_PLATE.defaultBlockState();

	private Level9Back() {
	}

	static boolean is(Kind kind) {
		return kind == Kind.COCOON || kind == Kind.CLUMP || kind == Kind.SUNK || kind == Kind.PLAYGROUND || kind == Kind.GREENHOUSE
				|| kind == Kind.OLD || kind == Kind.INTERLOCKED || kind == Kind.WARPED_PUBLIC;
	}

	/** What stands in the slot behind a street side, or null (none where a cave mouth or the wheat-field trail is). */
	static @Nullable Kind slot(long seed, Street s) {
		if (Level9Layout.mouth(seed, s.vertical(), s.line(), s.seg(), s.side()) != null || Level9Sites.trailOn(seed, s)) return null;
		double r = Level9Layout.unit(seed, s.line() * 2 + (s.vertical() ? 1 : 0), s.seg() * 2 + (s.side() > 0 ? 1 : 0), 87);
		if (r < COCOON) return Kind.COCOON;
		if ((r -= COCOON) < CLUMP) return Kind.CLUMP;
		if ((r -= CLUMP) < SUNK) return Kind.SUNK;
		if ((r -= SUNK) < PLAYGROUND) return Kind.PLAYGROUND;
		if ((r -= PLAYGROUND) < GREENHOUSE) return Kind.GREENHOUSE;
		if ((r -= GREENHOUSE) < INTERLOCKED) return Kind.INTERLOCKED;
		if ((r -= INTERLOCKED) < WARPED_PUBLIC) return Kind.WARPED_PUBLIC;
		return null;
	}

	static int warpedVariant(long seed, Street s) {
		return (int) Math.floorMod(Level9Layout.hash(seed, s.line() * 2 + (s.vertical() ? 1 : 0),
				s.seg() * 2 + (s.side() > 0 ? 1 : 0), 89), 3L);
	}

	/** The back-band or forest place a column is in, or null. */
	static @Nullable Site site(long seed, Column c) {
		Street s = c.street();
		if (s != null && s.square() && c.band() == Band.BACK) {
			int u = c.along() - FROM, v = c.offset() - ROW0;
			if (u >= 0 && u < W && v >= 0 && v < ROW0_D) {
				Kind kind = slot(seed, s);
				if (kind != null) {
					int[] m = s.world(ROW0 + ROW0_D / 2, FROM + W / 2);
					return new Site(kind, u, v, Level9Layout.ground(seed, m[0], m[1], s), null);
				}
			}
		}
		if (c.band() == Band.FOREST) {
			int bx = Math.floorDiv(c.x(), OLD_BUCKET), bz = Math.floorDiv(c.z(), OLD_BUCKET);
			if (Level9Layout.unit(seed, bx, bz, 88) < OLD_CHANCE) {
				int cx = bx * OLD_BUCKET + OLD_BUCKET / 2, cz = bz * OLD_BUCKET + OLD_BUCKET / 2;
				int u = c.x() - cx + OLD_W / 2, v = c.z() - cz + OLD_D / 2;
				// Include 3 blocks in front of the cottage (v = -3..-1) so nightwood trees never block its doorway.
				if (u >= 0 && u < OLD_W && v >= -3 && v < OLD_D) {
					return new Site(Kind.OLD, u, v, Level9Layout.ground(seed, cx, cz, Level9Layout.street(seed, cx, cz)), null);
				}
			}
		}
		return null;
	}

	/** The block at height {@code dy} over the place's floor; null leaves the column as it is. */
	static @Nullable BlockState block(long seed, Column c, Site site, int dy) {
		int u = site.a(), v = site.b();
		Direction away = c.street() == null ? Direction.SOUTH : Level9Houses.away(c.street());
		Direction along = c.street() == null ? Direction.EAST : Level9Houses.along(c.street());
		BlockState b = switch (site.kind()) {
			case COCOON -> cocoon(away, u, v, dy);
			case CLUMP -> clump(away, u, v, dy);
			case SUNK -> sunk(away, u, v, dy);
			case PLAYGROUND -> playground(u, v, dy);
			case GREENHOUSE -> greenhouse(u, v, dy);
			case INTERLOCKED -> interlocked(away, along, u, v, dy);
			case WARPED_PUBLIC -> warpedPublic(c.street() == null ? 0 : warpedVariant(seed, c.street()), away, u, v, dy);
			case OLD -> old(u, v, dy);
			default -> null;
		};
		// no tree grows inside the slot (its canopy would float over the roof)
		return b == null && dy > 0 && dy <= CLEAR ? Level9Houses.AIR : b;
	}

	private static int hash(int u, int v, int dy) {
		int h = u * 73_856_093 ^ v * 19_349_663 ^ dy * 83_492_791;
		return (h ^ h >>> 13) & 0x7fffffff;
	}

	/** A gabled house shell in a sub-box (u0..u1, v0..v1), its door on v0; null outside it. */
	private static @Nullable BlockState shellBox(Direction away, BlockState siding, int u0, int u1, int v0, int v1,
			int base, int wallH, int u, int v, int dy) {
		if (u < u0 || u > u1 || v < v0 || v > v1) return null;
		int y = dy - base;
		if (y < 0) return null;
		if (y == 0) return Level9Houses.CARPET;
		if (y > wallH) {
			int k = y - (wallH + 1);
			int lo = v0 + k, hi = v1 - k;
			if (lo > hi || v < lo || v > hi) return null;
			if (lo == hi || hi - lo == 1) return Level9Houses.SHINGLES;
			if (v == lo) return Level9Houses.SHINGLE_STAIRS.setValue(StairBlock.FACING, away).setValue(StairBlock.HALF, Half.BOTTOM);
			if (v == hi) return Level9Houses.SHINGLE_STAIRS.setValue(StairBlock.FACING, away.getOpposite()).setValue(StairBlock.HALF, Half.BOTTOM);
			if (u == u0 || u == u1) return siding;
			return Level9Houses.AIR;
		}
		boolean wall = u == u0 || u == u1 || v == v0 || v == v1;
		if (!wall) return Level9Houses.AIR;
		int mid = (u0 + u1) / 2;
		if (v == v0 && (u == mid || u == mid + 1) && y <= 2) return Level9Houses.AIR;
		return siding;
	}

	/** Default whole-slot shell used by cocoon, clump & sunk. */
	private static @Nullable BlockState shell(Direction away, int u, int v, int dy, int base) {
		if (u < 0 || u >= W || v < 0 || v >= ROW0_D) return null;
		int y = dy - base;
		if (y < 0) return null;
		boolean inFootprint = u >= 1 && u <= W - 2 && v >= 1 && v <= ROW0_D - 2;
		if (y == 0) return inFootprint ? Level9Houses.CARPET : null;
		if (y > H) {
			int k = y - (H + 1);
			int lo = k, hi = ROW0_D - 1 - k;
			if (lo > hi || v < lo || v > hi) return y <= H + 8 ? Level9Houses.AIR : null;
			if (lo == hi || hi - lo == 1) return Level9Houses.SHINGLES;
			if (v == lo) {
				return Level9Houses.SHINGLE_STAIRS.setValue(StairBlock.FACING, away).setValue(StairBlock.HALF, Half.BOTTOM);
			}
			if (v == hi) {
				return Level9Houses.SHINGLE_STAIRS.setValue(StairBlock.FACING, away.getOpposite()).setValue(StairBlock.HALF, Half.BOTTOM);
			}
			if (u == 1 || u == W - 2) return Level9Houses.SIDING;
			return Level9Houses.AIR;
		}
		if (!inFootprint) return y > 0 ? Level9Houses.AIR : null;
		boolean wall = u == 1 || u == W - 2 || v == 1 || v == ROW0_D - 2;
		if (!wall) return Level9Houses.AIR;
		if (v == 1 && (u == DOOR_U || u == DOOR_U + 1) && y <= 2) return Level9Houses.AIR;
		return Level9Houses.SIDING;
	}

	/** Eaten through (holes & corroded timber), silk webs, and amber deathmoth cocoons inside. */
	private static @Nullable BlockState cocoon(Direction away, int u, int v, int dy) {
		BlockState b = shell(away, u, v, dy, 0);
		if (b == null || dy == 0) return b;
		int h = hash(u, v, dy);
		if ((b == Level9Houses.SIDING || b == Level9Houses.SHINGLES || b.getBlock() == Level9Houses.SHINGLE_STAIRS.getBlock()) && h % 6 == 0) {
			return Level9Houses.AIR;
		}
		if (b == Level9Houses.SIDING && h % 4 == 1) return HIVE_MUD;
		if (b == Level9Houses.AIR && u > 1 && u < W - 2 && v > 1 && v < ROW0_D - 2 && dy <= H) {
			boolean byWall = u == 2 || u == W - 3 || v == 2 || v == ROW0_D - 3;
			if ((byWall || dy == H) && h % 4 == 0) return SILK;
			if ((byWall || dy == 1) && h % 5 == 0) return h % 2 == 0 ? HIVE_MUD : COCOON_BLOCK;
			if (dy == 1 && h % 13 == 0) return SLIME;
		}
		return b;
	}

	/** Shut up tight, the walls inside grown over with veined flesh, web tendons, and protruding limbs. */
	private static @Nullable BlockState clump(Direction away, int u, int v, int dy) {
		BlockState b = shell(away, u, v, dy, 0);
		if (b == null || dy == 0 || b != Level9Houses.AIR || u <= 1 || u >= W - 2 || v <= 1 || v >= ROW0_D - 2 || dy > H) return b;
		boolean byWall = u == 2 || u == W - 3 || v == 2 || v == ROW0_D - 3;
		int h = hash(u, v, dy);
		if (byWall && h % 2 == 0) return h % 8 == 0 ? ROT_MEAT : FLESH;
		if (byWall && dy == 2 && h % 5 == 1) return ARM;
		if (dy == H && h % 4 == 0) return h % 8 == 0 ? SILK : FLESH;
		return b;
	}

	/** Sunk into the ground to the eaves: its pitched shingle roof rises out of the lawn, with a ladder hole down. */
	private static @Nullable BlockState sunk(Direction away, int u, int v, int dy) {
		if (u == DOOR_U && v == 3 && dy > -SUNK_BY - 1 && dy <= H - SUNK_BY + 4) {
			return dy <= H - SUNK_BY + 2 ? Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, away) : Level9Houses.AIR;
		}
		BlockState b = shell(away, u, v, dy, -SUNK_BY - 1);
		if (b == Level9Houses.AIR && v == 1 && dy <= 0 && u >= 1 && u <= W - 2) return Level9Houses.SIDING;
		return b;
	}

	/** Sand, a swing frame, a slide, and the crawl tube with its glowing white porthole windows. */
	private static @Nullable BlockState playground(int u, int v, int dy) {
		if (u < 1 || u > W - 2 || v < 1 || v > ROW0_D - 2) return dy > 0 && dy < 8 ? Level9Houses.AIR : null;
		if (dy == 0) return SAND;
		if (dy >= 8) return null;
		if (u >= TUBE_U0 && u <= TUBE_U1 && Math.abs(v - TUBE_V) <= 1 && dy >= TUBE_DY - 1 && dy <= TUBE_DY + 1) {
			if (v == TUBE_V && dy == TUBE_DY) return Level9Houses.AIR;
			if (v != TUBE_V && dy == TUBE_DY && u % 2 == 0) return TUBE_WINDOW;
			return TUBE;
		}
		if ((u == TUBE_U0 || u == TUBE_U1) && v == TUBE_V && dy < TUBE_DY - 1) return Level9Houses.POST;
		if ((u == TUBE_U0 - 1 || u == TUBE_U1 + 1) && v == TUBE_V && dy <= TUBE_DY - 1) return SLIDE;
		if (v == 4 && (u == 3 || u == 9) && dy <= 4) return Level9Houses.POST;
		if (v == 4 && u > 3 && u < 9 && dy == 4) return BEAM.setValue(BlockStateProperties.AXIS, Direction.Axis.X);
		if (v == 4 && (u == 5 || u == 7) && (dy == 2 || dy == 3)) return CHAIN;
		if (v == 4 && (u == 5 || u == 7) && dy == 1) return SLIDE_SLAB;
		if (u == 14 && v == 4 && dy <= 3) return SLIDE;
		if (v == 4 && u >= 11 && u <= 13 && dy == u - 10) return SLIDE_SLAB;
		return Level9Houses.AIR;
	}

	/** A glass house at the forest's edge, dead plants in its beds; misted glass. */
	private static @Nullable BlockState greenhouse(int u, int v, int dy) {
		if (u < 2 || u > W - 3 || v < 2 || v > ROW0_D - 3) return dy > 0 && dy < 9 ? Level9Houses.AIR : null;
		if (dy == 0) return BED;
		if (dy == H + 1) return PANE;
		if (dy > H + 1) return dy < 9 ? Level9Houses.AIR : null;
		boolean corner = (u == 2 || u == W - 3) && (v == 2 || v == ROW0_D - 3);
		boolean wall = u == 2 || u == W - 3 || v == 2 || v == ROW0_D - 3;
		if (corner) return Level9Houses.POST;
		if (wall) return v == 2 && (u == DOOR_U || u == DOOR_U + 1) && dy <= 2 ? Level9Houses.AIR : PANE;
		if (dy == 1 && (v == 4 || v == ROW0_D - 5) && u > 3 && u < W - 4) return DEAD;
		return Level9Houses.AIR;
	}

	/**
	 * Wikidot classic: two suburban houses grown and clipped directly into each other across u=7..10, v=6..9, with a
	 * staircase ramming into the overlapping wallpaper partition and a ceiling lantern half-buried in the seam wall.
	 */
	private static @Nullable BlockState interlocked(Direction away, Direction along, int u, int v, int dy) {
		if (dy < 0 || dy > 11) return null;
		BlockState a = shellBox(away, Level9Houses.SIDING, 1, 10, 1, 9, 0, 4, u, v, dy);
		BlockState b = shellBox(away, Level9Houses.SIDING_GRAY, 7, 16, 6, 14, 1, 4, u, v, dy);
		if (dy == 0) return b != null ? Level9Houses.CARPET : a;
		// Clip a staircase of House A straight into House B's front wall
		if (u == 9 && v >= 5 && v <= 7 && dy == v - 3) {
			return Level9Houses.STAIRS.setValue(StairBlock.FACING, away);
		}
		if (b != null) {
			if (u == 7 && v == 7 && dy == 2) return Level9Houses.WINDOW;
			if (u == 8 && v == 6 && dy == 4) return Level9Houses.CEILING_LIGHT;
			// Leave House A's front-overlap wall cutting right through House B's floor!
			if (a != null && a != Level9Houses.AIR && (v == 9 || u == 10)) return a;
			return b;
		}
		return a != null ? a : (dy > 0 ? Level9Houses.AIR : null);
	}

	/** Fandom deformed back-band public buildings: 0 abandoned mini-market, 1 blank gallery, 2 warped town hall. */
	private static @Nullable BlockState warpedPublic(int variant, Direction away, int u, int v, int dy) {
		Direction toStreet = away.getOpposite();
		int wallH = variant == 1 ? 6 : 4;
		if (dy < 0 || dy > wallH + 6) return null;
		boolean in = u >= 2 && u <= 15 && v >= 2 && v <= 13;
		if (!in) {
			// Town hall twin portico pillars at v=1
			if (variant == 2 && v == 1 && (u == 6 || u == 11) && dy >= 1 && dy <= 4) return Level9Houses.FOUNDATION;
			return dy > 0 && dy <= 10 ? Level9Houses.AIR : null;
		}
		if (dy == 0) {
			if (variant == 0) return ((u + v) & 1) == 0 ? Level9Houses.TILE : Level9Houses.CARPET;
			if (variant == 1) return Level9Places.CLINIC_TRIM;
			return Level9Houses.PLANKS;
		}
		boolean wall = u == 2 || u == 15 || v == 2 || v == 13;
		if (dy > wallH) {
			if (dy == wallH + 1) return Level9Houses.SHINGLE_SLAB;
			return dy <= wallH + 4 ? Level9Houses.AIR : null;
		}
		if (wall) {
			if (v == 2 && (u == 8 || u == 9) && dy <= 2) return Level9Houses.AIR;
			if (variant == 0) return v == 2 && dy >= 2 && dy <= 3 ? Level9Sites.AIRPORT_GLASS : Level9Sites.TERMINAL_PANEL;
			if (variant == 1) return Level9Places.CLINIC_TRIM;
			return Level9Houses.SIDING_SAGE;
		}
		if (dy == wallH && (u == 6 || u == 11) && (v == 5 || v == 10)) return Level9Houses.CEILING_LIGHT;
		// Variant 0: abandoned mini-market (dead checkout + aisle shelves)
		if (variant == 0) {
			if (dy != 1) return Level9Houses.AIR;
			if (v == 4 && u >= 4 && u <= 6) return Level9Places.DESK.setValue(HorizontalDirectionalBlock.FACING, toStreet);
			if ((v == 7 || v == 10) && (u == 5 || u == 6 || u == 11 || u == 12)) {
				return Level9Places.SHELF.setValue(HorizontalDirectionalBlock.FACING, u < 8 ? Direction.EAST : Direction.WEST);
			}
			if (v == 12 && u == 4) return Level9Houses.BOXES;
			return Level9Houses.AIR;
		}
		// Variant 1: blank liminal gallery (inner partitions covered in blank faded portrait frames)
		if (variant == 1) {
			if ((v == 6 || v == 9) && u >= 5 && u <= 12 && dy <= 3) return Level9Houses.WALLPAPER;
			if (dy == 2 && (v == 5 || v == 8) && u >= 5 && u <= 12 && (u % 2 == 0)) {
				return Level9Houses.OLD_PHOTO_FRAME.setValue(HorizontalDirectionalBlock.FACING, toStreet);
			}
			return Level9Houses.AIR;
		}
		// Variant 2: warped small town hall (rows of stairs council pews, podium desk, stopped clock)
		if (dy == 2 && v == 12 && (u == 8 || u == 9)) return Level9Houses.STOPPED_CLOCK.setValue(HorizontalDirectionalBlock.FACING, toStreet);
		if (dy == 1) {
			if (v == 11 && (u == 8 || u == 9)) return Level9Places.DESK.setValue(HorizontalDirectionalBlock.FACING, toStreet);
			if ((v == 6 || v == 8) && u >= 4 && u <= 13 && u != 8 && u != 9) {
				return Level9Houses.STAIRS.setValue(StairBlock.FACING, toStreet);
			}
		}
		return Level9Houses.AIR;
	}

	/** A timber-framed cottage of the 1600s: dark beams, white daub, moldy thatched roof; rustic table and chair. */
	private static @Nullable BlockState old(int u, int v, int dy) {
		if (v < 0) return dy > 0 && dy <= CLEAR ? Level9Houses.AIR : null;
		if (dy == 0) return Level9Houses.PLANKS;
		if (dy > H + 3) return null;
		int inU = Math.min(u, OLD_W - 1 - u);
		if (dy == H + 1) return THATCH;
		if (dy == H + 2) return inU >= 1 ? THATCH : Level9Houses.AIR;
		if (dy == H + 3) return inU >= 3 ? THATCH : Level9Houses.AIR;
		boolean corner = (u == 0 || u == OLD_W - 1) && (v == 0 || v == OLD_D - 1);
		boolean wall = u == 0 || u == OLD_W - 1 || v == 0 || v == OLD_D - 1;
		if (corner || wall && dy == H) return BEAM;
		if (wall) {
			if (v == 0 && u == OLD_W / 2 && dy <= 2) return Level9Houses.AIR;
			if ((u == 2 || u == OLD_W - 3) && dy == 2) return Level9Houses.AIR;
			return DAUB;
		}
		if (dy == 1 && u == 3 && v == 4) return RUSTIC_TABLE_POST;
		if (dy == 2 && u == 3 && v == 4) return RUSTIC_TABLE_TOP;
		if (dy == 1 && u == 3 && v == 5) return Level9Houses.CHAIR;
		return Level9Houses.AIR;
	}

	/** Nearest {@code kind} within {@code reach} blocks of x, z (scanning every third column). */
	static net.minecraft.core.@Nullable BlockPos find(long seed, int x, int z, Kind kind, int a, int b, int reach) {
		return findMatching(seed, x, z, kind, -1, a, b, reach);
	}

	static net.minecraft.core.@Nullable BlockPos findWarped(long seed, int x, int z, int variant, int a, int b, int reach) {
		return findMatching(seed, x, z, Kind.WARPED_PUBLIC, variant, a, b, reach);
	}

	private static net.minecraft.core.@Nullable BlockPos findMatching(long seed, int x, int z, Kind kind, int warpedVariant, int a, int b, int reach) {
		for (int r = 0; r <= reach; r += 3) {
			for (int dx = -r; dx <= r; dx += 3) {
				for (int dz = -r; dz <= r; dz += 3) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					Column c = Level9ChunkGenerator.column(seed, x + dx, z + dz, false);
					Site site = c.site();
					if (site == null || site.kind() != kind) continue;
					if (warpedVariant >= 0 && c.street() != null && warpedVariant(seed, c.street()) != warpedVariant) continue;
					if (kind == Kind.OLD) return new net.minecraft.core.BlockPos(c.x() - site.a() + a, site.floor(), c.z() - site.b() + b);
					int[] w = c.street().world(c.offset() - site.b() + b, c.along() - site.a() + a);
					return new net.minecraft.core.BlockPos(w[0], site.floor(), w[1]);
				}
			}
		}
		return null;
	}

	/** Whether a column and height are inside the playground's tube (→ 283) or the greenhouse (→ 13). */
	static boolean inTube(Site site, int dy) {
		return site.kind() == Kind.PLAYGROUND && site.b() == TUBE_V && site.a() > TUBE_U0 && site.a() < TUBE_U1 && dy == TUBE_DY;
	}

	static boolean inGreenhouse(Site site) {
		return site.kind() == Kind.GREENHOUSE && site.a() > 2 && site.a() < W - 3 && site.b() > 2 && site.b() < ROW0_D - 3;
	}
}
