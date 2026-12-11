package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.level9.Level9ChunkGenerator.Column;
import dev.noclip.backrooms.level9.Level9Layout.Band;
import dev.noclip.backrooms.level9.Level9Layout.Street;
import dev.noclip.backrooms.level9.Level9Sites.Kind;
import dev.noclip.backrooms.level9.Level9Sites.Site;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.Nullable;

/**
 * Behind the houses (二.1 後排怪屋, 四.3, 四.7): what stands out in the back band and the forest with no entity in it yet
 * (decision 9). One slot mid-block behind each street side's lots (only there is that street still the nearest one:
 * streets are a CELL apart both ways), some with something in it:
 * <ul>
 *   <li>the cocoon house (deathmoth): walls and roof eaten through, amber cocoons on every surface;</li>
 *   <li>the clump's nest: a shut house whose walls have grown flesh and arms, a warning sign out front;</li>
 *   <li>the sunk house (dullers): only its eaves above the ground, a ladder down through the roof;</li>
 *   <li>the playground: swings, a slide, and a crawl tube with white windows glowing in it (→ 283, Wikidot);</li>
 *   <li>a greenhouse (→ 13, Fandom);</li>
 *   <li>and deep in the forest now and then a 17th-century cottage (Fandom: older the further from the street).</li>
 * </ul>
 * shortcut: no two houses grown into each other, no supermarket-, gallery- or town-hall-like houses yet; the cocoons do
 * not eat the house down over time.
 */
final class Level9Back {
	/** The slot: offsets ROW0 .. ROW0 + ROW0_D - 1, along FROM .. FROM + W - 1 (its far corner still nearer this street). */
	static final int ROW0 = 42, ROW0_D = 16, W = 18, FROM = Level9Layout.CELL / 2 - W / 2;
	/** How many slots have each (about three in ten have something). */
	static final double COCOON = 0.07, CLUMP = 0.06, SUNK = 0.06, PLAYGROUND = 0.05, GREENHOUSE = 0.06;
	/** The cottage: one 128-block square of forest in thirty-three has one, ten by eight. */
	static final int OLD_BUCKET = 128, OLD_W = 10, OLD_D = 8;
	static final double OLD_CHANCE = 0.03;
	/** Shell height, how far down the sunk house is, the tube (u range at v = TUBE_V, its crawl space dy). */
	static final int CLEAR = 16, H = 4, SUNK_BY = 3, TUBE_U0 = 5, TUBE_U1 = 13, TUBE_V = 10, TUBE_DY = 3, DOOR_U = W / 2;

	static final BlockState COCOON_BLOCK = Blocks.HONEYCOMB_BLOCK.defaultBlockState(), SLIME = Blocks.HONEY_BLOCK.defaultBlockState(),
			FLESH = Blocks.PACKED_MUD.defaultBlockState(), ARM = Blocks.BONE_BLOCK.defaultBlockState(), SAND = Blocks.SAND.defaultBlockState(),
			TUBE = Blocks.QUARTZ_BLOCK.defaultBlockState(), TUBE_WINDOW = Blocks.SEA_LANTERN.defaultBlockState(),
			SLIDE = Blocks.CONCRETE.yellow().defaultBlockState(), SLIDE_SLAB = Blocks.QUARTZ_SLAB.defaultBlockState(),
			CHAIN = Blocks.IRON_CHAIN.defaultBlockState(), PANE = Blocks.STAINED_GLASS.white().defaultBlockState(),
			BED = Blocks.COARSE_DIRT.defaultBlockState(), DEAD = Blocks.DEAD_BUSH.defaultBlockState(),
			BEAM = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState(), DAUB = Blocks.CALCITE.defaultBlockState(),
			THATCH = Blocks.HAY_BLOCK.defaultBlockState();

	private Level9Back() {
	}

	static boolean is(Kind kind) {
		return kind == Kind.COCOON || kind == Kind.CLUMP || kind == Kind.SUNK || kind == Kind.PLAYGROUND || kind == Kind.GREENHOUSE
				|| kind == Kind.OLD;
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
		return null;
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
				if (u >= 0 && u < OLD_W && v >= 0 && v < OLD_D) {
					return new Site(Kind.OLD, u, v, Level9Layout.ground(seed, cx, cz, Level9Layout.street(seed, cx, cz)), null);
				}
			}
		}
		return null;
	}

	/** The block at height {@code dy} over the place's floor; null leaves the column as it is. */
	static @Nullable BlockState block(Column c, Site site, int dy) {
		int u = site.a(), v = site.b();
		Direction away = c.street() == null ? Direction.SOUTH : Level9Houses.away(c.street());
		BlockState b = switch (site.kind()) {
			case COCOON -> cocoon(u, v, dy);
			case CLUMP -> clump(u, v, dy);
			case SUNK -> sunk(away, u, v, dy);
			case PLAYGROUND -> playground(u, v, dy);
			case GREENHOUSE -> greenhouse(u, v, dy);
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

	/** A plain house's shell in the slot (u 1..W-2, v 1..ROW0_D-2), its door gap on the street side; null outside it. */
	private static @Nullable BlockState shell(int u, int v, int dy, int base) {
		if (u < 1 || u > W - 2 || v < 1 || v > ROW0_D - 2) return dy > Math.max(base, 0) && dy <= base + H + 6 ? Level9Houses.AIR : null;
		int y = dy - base;
		if (y < 0) return null;
		if (y == 0) return Level9Houses.CARPET;
		if (y == H + 1) return Level9Houses.SHINGLES;
		if (y > H + 1) return y <= H + 6 ? Level9Houses.AIR : null;
		boolean wall = u == 1 || u == W - 2 || v == 1 || v == ROW0_D - 2;
		if (!wall) return Level9Houses.AIR;
		if (v == 1 && (u == DOOR_U || u == DOOR_U + 1) && y <= 2) return Level9Houses.AIR;
		return Level9Houses.SIDING;
	}

	/** Eaten through (holes in walls and roof), cocoons on the walls, floor and ceiling, their slime pooled on the floor. */
	private static @Nullable BlockState cocoon(int u, int v, int dy) {
		BlockState b = shell(u, v, dy, 0);
		if (b == null || dy == 0) return b;
		int h = hash(u, v, dy);
		if ((b == Level9Houses.SIDING || b == Level9Houses.SHINGLES) && h % 6 == 0) return Level9Houses.AIR;
		if (b == Level9Houses.AIR && u > 1 && u < W - 2 && v > 1 && v < ROW0_D - 2 && dy <= H) {
			boolean byWall = u == 2 || u == W - 3 || v == 2 || v == ROW0_D - 3;
			if ((byWall || dy == H || dy == 1) && h % 3 == 0) return COCOON_BLOCK;
			if (dy == 1 && h % 11 == 0) return SLIME;
		}
		return b;
	}

	/** Shut up tight, the walls inside grown over with flesh and arms reaching out of it (the clump's nest). */
	private static @Nullable BlockState clump(int u, int v, int dy) {
		BlockState b = shell(u, v, dy, 0);
		if (b == null || dy == 0 || b != Level9Houses.AIR || u <= 1 || u >= W - 2 || v <= 1 || v >= ROW0_D - 2 || dy > H) return b;
		boolean byWall = u == 2 || u == W - 3 || v == 2 || v == ROW0_D - 3;
		int h = hash(u, v, dy);
		if (byWall && h % 2 == 0) return FLESH;
		if (byWall && dy == 2 && h % 5 == 1) return ARM;
		if (dy == H && h % 4 == 0) return FLESH;
		return b;
	}

	/** Sunk into the ground to the eaves: the roof just above the lawn, a hole and a ladder down by the street side. */
	private static @Nullable BlockState sunk(Direction away, int u, int v, int dy) {
		if (u == DOOR_U && v == 2 && dy > -SUNK_BY - 1 && dy <= H - SUNK_BY) {
			return Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, away);
		}
		BlockState b = shell(u, v, dy, -SUNK_BY - 1);
		// the door is under the ground: no gap there
		if (b == Level9Houses.AIR && v == 1 && dy <= 0 && u >= 1 && u <= W - 2) return Level9Houses.SIDING;
		return b;
	}

	/** Sand, a swing frame, a slide, and the crawl tube with its glowing white windows. */
	private static @Nullable BlockState playground(int u, int v, int dy) {
		if (u < 1 || u > W - 2 || v < 1 || v > ROW0_D - 2) return dy > 0 && dy < 8 ? Level9Houses.AIR : null;
		if (dy == 0) return SAND;
		if (dy >= 8) return null;
		// the tube on two posts: a crawl space one high, white windows glowing along both sides
		if (u >= TUBE_U0 && u <= TUBE_U1 && Math.abs(v - TUBE_V) <= 1 && dy >= TUBE_DY - 1 && dy <= TUBE_DY + 1) {
			if (v == TUBE_V && dy == TUBE_DY) return Level9Houses.AIR;
			if (v != TUBE_V && dy == TUBE_DY && u % 2 == 0) return TUBE_WINDOW;
			return TUBE;
		}
		if ((u == TUBE_U0 || u == TUBE_U1) && v == TUBE_V && dy < TUBE_DY - 1) return Level9Houses.POST;
		// a step up into the tube at each end
		if ((u == TUBE_U0 - 1 || u == TUBE_U1 + 1) && v == TUBE_V && dy <= TUBE_DY - 1) return SLIDE;
		// the swings: two posts and a beam, two seats hanging
		if (v == 4 && (u == 3 || u == 9) && dy <= 4) return Level9Houses.POST;
		if (v == 4 && u > 3 && u < 9 && dy == 4) return BEAM.setValue(BlockStateProperties.AXIS, Direction.Axis.X);
		if (v == 4 && (u == 5 || u == 7) && (dy == 2 || dy == 3)) return CHAIN;
		if (v == 4 && (u == 5 || u == 7) && dy == 1) return SLIDE_SLAB;
		// the slide: a ladder tower and a slope down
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

	/** A timber-framed cottage of the 1600s: dark beams, white daub, a thatched roof; a table and a chair inside. */
	private static @Nullable BlockState old(int u, int v, int dy) {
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
		if (dy == 1 && u == 3 && v == 4) return Level9Houses.TABLE;
		if (dy == 1 && u == 3 && v == 5) return Level9Houses.CHAIR;
		return Level9Houses.AIR;
	}

	/**
	 * The nearest {@code kind} within {@code reach} blocks of x, z (scanning every third column): the world spot of its
	 * local (a, b), y its floor; null if none.
	 */
	static net.minecraft.core.@Nullable BlockPos find(long seed, int x, int z, Kind kind, int a, int b, int reach) {
		for (int r = 0; r <= reach; r += 3) {
			for (int dx = -r; dx <= r; dx += 3) {
				for (int dz = -r; dz <= r; dz += 3) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					Column c = Level9ChunkGenerator.column(seed, x + dx, z + dz, false);
					Site site = c.site();
					if (site == null || site.kind() != kind) continue;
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
