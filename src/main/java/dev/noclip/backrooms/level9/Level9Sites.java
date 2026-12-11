package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.level9.Level9ChunkGenerator.Column;
import dev.noclip.backrooms.level9.Level9Layout.Band;
import dev.noclip.backrooms.level9.Level9Layout.Highway;
import dev.noclip.backrooms.level9.Level9Layout.Street;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.GlazedTerracottaBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import org.jspecify.annotations.Nullable;

/**
 * The places along Level 9's streets that lead somewhere else (五.2), as the generator draws them: the signpost
 * highway's arrow signs (→ 11), its airport (→ 36), the power line into the forest (→ 113), a ring of cracked asphalt
 * (→ 60), a trail through the forest to a wheat field (→ 10), a patch of snow round a hollow tree (→ 9.1) and a
 * burnt-out house with a cellar door (→ 84). The greenhouse (13) and the playground (283) come with B16's scenery.
 * Each column has at most one; {@link #site} finds it once per column.
 */
final class Level9Sites {
	enum Kind { SIGN, AIRPORT, WIRE, CRACK, TRAIL, FIELD, SNOW, RUIN, PLACE, COCOON, CLUMP, SUNK, PLAYGROUND, GREENHOUSE, OLD }

	/**
	 * A column's place: what it is, two numbers that place the column in it (the airport: offset and along; the wire:
	 * along and wire height; the trail and field: offset and along from the trail's middle; snow: dx, dz from the hollow
	 * tree; ruin: u, v in the lot), the floor it stands on, and the highway it belongs to (signs and airport).
	 */
	record Site(Kind kind, int a, int b, int floor, @Nullable Highway highway) {
	}

	// stand-ins (Level9ChunkGenerator.placed swaps in Level 9's blocks)
	static final BlockState ARROW = Blocks.GLAZED_TERRACOTTA.green().defaultBlockState();
	static final BlockState CRACKED = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
	static final BlockState CELLAR = Blocks.DARK_OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP);
	static final BlockState WIRE = Blocks.IRON_CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.X);
	static final BlockState POLE = Blocks.DARK_OAK_LOG.defaultBlockState();
	static final BlockState HOLLOW = Blocks.PALE_OAK_LOG.defaultBlockState();
	static final BlockState SNOW = Blocks.SNOW_BLOCK.defaultBlockState();
	static final BlockState SNOW_LAYER = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 2);
	static final BlockState FARMLAND = Blocks.FARMLAND.defaultBlockState();
	static final BlockState WHEAT = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7);
	static final BlockState WALL = Blocks.ANDESITE.defaultBlockState();
	static final BlockState TILE = Blocks.POLISHED_DIORITE.defaultBlockState();
	static final BlockState GLASS = Blocks.GLASS.defaultBlockState();
	static final BlockState ROOF = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
	static final BlockState CHAIR = Blocks.BEEHIVE.defaultBlockState();
	static final BlockState LIGHT = Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true);

	/** The crack (→ 60): on a fifth of the road segments, a ring two blocks across in the +side lane's middle. */
	static final double CRACK_CHANCE = 0.2;
	/** Off the segment's middle, where street arrivals land (Level9Layout.landing). */
	static final int CRACK_ALONG = Level9Layout.CELL / 2 + 30;
	/** The trail to the wheat field (→ 10): from the back of the lots through the trees behind. */
	static final double TRAIL_CHANCE = 0.1;
	// mid-block, so the trail's own street stays the nearest one all the way (a cross street is 73+ blocks off)
	static final int TRAIL_FROM = Level9Layout.BACK, FIELD_FROM = 54, FIELD_TO = 70, FIELD_HALF = 7, TRAIL_ALONG = Level9Layout.CELL / 2;
	/** The snow patch (→ 9.1): one 96-block square of forest in twenty-five has one. */
	static final int SNOW_BUCKET = 96, SNOW_R = 8, TRUNK = 8;
	static final double SNOW_CHANCE = 0.04;
	/** The ruin (→ 84): one lot in forty. */
	static final double RUIN_CHANCE = 0.025;
	static final int CELLAR_U = 6, CELLAR_V = 12;

	private Level9Sites() {
	}

	/** The place a column belongs to, or null. */
	static @Nullable Site site(long seed, Column c) {
		if (c.trail()) return null; // the cave trail down from Level 8 always gets through
		int[] onLot = c.band() == Band.LOTS ? Level9Houses.lotOf(c) : null;
		if (onLot != null && Level9Places.on(seed, c.street(), onLot[0])) {
			Level9Places.Place o = Level9Places.of(seed, c.street());
			return new Site(Kind.PLACE, (onLot[0] - Level9Places.FIRST_LOT) * Level9Layout.LOT_W + onLot[1], onLot[2], Level9Places.floor(seed, o), null);
		}
		Street s = c.street();
		Highway sign = Level9Highway.sign(seed, c);
		if (sign != null) return new Site(Kind.SIGN, 0, 0, c.ground(), sign);
		int[] air = Level9Highway.airport(seed, c.x(), c.z());
		if (air != null) {
			Highway h = Level9Layout.highway(seed, (int) Math.floor((double) c.x() / Level9Layout.CELL) + 1, c.z());
			int lineX = h.line() * Level9Layout.CELL;
			int floor = Level9ChunkGenerator.column(seed, lineX - 1 - 6, Level9Highway.airportZ(seed, h), false).ground();
			return new Site(Kind.AIRPORT, air[0], air[1], floor, h);
		}
		if (s != null && c.band() == Band.ROAD && !c.crossing() && crackOn(seed, s)) {
			int[] mid = s.world(1, CRACK_ALONG);
			if (Math.abs(c.x() - mid[0]) <= 1 && Math.abs(c.z() - mid[1]) <= 1) return new Site(Kind.CRACK, c.x() - mid[0], c.z() - mid[1], c.ground(), null);
		}
		if (s != null && s.square() && trailOn(seed, s) && c.offset() >= TRAIL_FROM && c.offset() <= FIELD_TO) {
			int a = c.along() - TRAIL_ALONG;
			if (c.offset() >= FIELD_FROM && Math.abs(a) <= FIELD_HALF) return new Site(Kind.FIELD, c.offset(), a, c.ground(), null);
			if (Math.abs(a) <= 1 && c.offset() < FIELD_FROM) return new Site(Kind.TRAIL, c.offset(), a, c.ground(), null);
		}
		if (s != null && c.band() == Band.LOTS) {
			int[] lot = Level9Houses.lotOf(c);
			if (lot != null && ruinLot(seed, s, lot[0]) && !Level9Layout.trailLot(seed, s, lot[0])) return new Site(Kind.RUIN, lot[1], lot[2], c.ground(), null);
		}
		if (c.band() == Band.FOREST) {
			int bx = Math.floorDiv(c.x(), SNOW_BUCKET), bz = Math.floorDiv(c.z(), SNOW_BUCKET);
			if (Level9Layout.unit(seed, bx, bz, 84) < SNOW_CHANCE) {
				int dx = c.x() - (bx * SNOW_BUCKET + SNOW_BUCKET / 2), dz = c.z() - (bz * SNOW_BUCKET + SNOW_BUCKET / 2);
				if (dx * dx + dz * dz <= SNOW_R * SNOW_R) return new Site(Kind.SNOW, dx, dz, c.ground(), null);
			}
		}
		Site back = Level9Back.site(seed, c);
		if (back != null) return back;
		int[] wire = Level9Highway.wire(seed, c.x(), c.z(), 0);
		if (wire != null) {
			int along = wire[1], p0 = Math.floorDiv(along, Level9Highway.POLE_EVERY) * Level9Highway.POLE_EVERY;
			int lineX = wire[2] * Level9Layout.CELL;
			double t = (along - p0) / (double) Level9Highway.POLE_EVERY;
			int y0 = poleTop(seed, lineX - 1 - p0, wire[0]), y1 = poleTop(seed, lineX - 1 - p0 - Level9Highway.POLE_EVERY, wire[0]);
			// the wire sags between poles
			int y = (int) Math.round(y0 + (y1 - y0) * t - Math.sin(Math.PI * t) * 2.5);
			return new Site(Kind.WIRE, along, y, c.ground(), null);
		}
		return null;
	}

	static int poleTop(long seed, int x, int z) {
		return (int) Math.floor(Level9Layout.baseGround(seed, x, z)) + Level9Highway.WIRE_UP;
	}

	static boolean crackOn(long seed, Street s) {
		return s.side() > 0 && Level9Layout.unit(seed, s.line() * 2 + (s.vertical() ? 1 : 0), s.seg(), 81) < CRACK_CHANCE;
	}

	static boolean trailOn(long seed, Street s) {
		return Level9Layout.mouth(seed, s.vertical(), s.line(), s.seg(), s.side()) == null
				&& Level9Layout.unit(seed, s.line() * 2 + (s.vertical() ? 1 : 0), s.seg() * 2 + (s.side() > 0 ? 1 : 0), 82) < TRAIL_CHANCE;
	}

	static boolean ruinLot(long seed, Street s, int lot) {
		return Level9Layout.unit(seed, s.line() * 2 + (s.vertical() ? 1 : 0), s.seg() * 16 + lot * 2 + (s.side() > 0 ? 1 : 0), 83) < RUIN_CHANCE;
	}

	/** What the place puts at height {@code y} of its column; null leaves the column as it would be anyway. */
	static @Nullable BlockState at(long seed, Column c, int y) {
		Site site = c.site();
		int g = c.ground();
		return switch (site.kind()) {
			case SIGN -> {
				if (y == g + 1) yield Level9Streets.FOOT;
				if (y > g + 1 && y < g + Level9Highway.SIGN_HEIGHT) yield Level9Streets.POLE;
				if (y == g + Level9Highway.SIGN_HEIGHT) yield ARROW.setValue(GlazedTerracottaBlock.FACING, site.highway().dir() > 0 ? Direction.SOUTH : Direction.NORTH);
				yield null;
			}
			case AIRPORT -> airport(site, y);
			case WIRE -> {
				boolean pole = site.a() == Level9Layout.LOT_NEAR || site.a() % Level9Highway.POLE_EVERY == 0 && c.band() != Band.LOTS;
				if (y == site.b()) yield WIRE;
				if (pole && y > g && y < site.b()) yield POLE;
				if (pole && y == site.b() + 1) yield POLE;
				yield null;
			}
			case CRACK -> y == g ? CRACKED : y == g + 1 ? Level9ChunkGenerator.AIR : null;
			case TRAIL -> y == g ? Level9ChunkGenerator.TRAIL : y > g && y <= g + 4 ? Level9ChunkGenerator.AIR : null;
			case FIELD -> y == g ? FARMLAND : y == g + 1 ? WHEAT : y > g ? Level9ChunkGenerator.AIR : null;
			case SNOW -> snow(site, g, y);
			case RUIN -> ruin(seed, c, site, g, y);
			case COCOON, CLUMP, SUNK, PLAYGROUND, GREENHOUSE, OLD -> Level9Back.block(c, site, y - site.floor());
			case PLACE -> Level9Places.at(Level9Places.of(seed, c.street()).kind(), c.street(), site.a(), site.b(), y - site.floor());
		};
	}

	private static @Nullable BlockState airport(Site site, int y) {
		int[] a = {site.a(), site.b()};
		int dy = y - site.floor();
		if (dy < 0) return null;
		if (Level9Highway.terminal(a)) {
			int o = a[0], al = a[1];
			boolean wall = o == Level9Highway.TERMINAL_NEAR || o == Level9Highway.TERMINAL_FAR - 1 || Math.abs(al) == Level9Highway.TERMINAL_HALF;
			if (dy == 0) return wall ? WALL : TILE;
			if (dy == Level9Highway.TERMINAL_H) return ROOF;
			if (dy > Level9Highway.TERMINAL_H) return Level9ChunkGenerator.AIR;
			if (wall) {
				if (o == Level9Highway.TERMINAL_NEAR && Math.abs(al) <= 1 && dy <= 3) return Level9ChunkGenerator.AIR; // the doors, long gone
				return (dy == 2 || dy == 3) && Math.floorMod(al + o, 3) != 0 ? GLASS : WALL;
			}
			if (dy == 1 && o == Level9Highway.TERMINAL_FAR - 4 && Math.abs(al) <= 8) return WALL; // the check-in counter
			if (dy == 1 && (o == 14 || o == 18 || o == 22) && Math.abs(al) > 2 && Math.abs(al) <= 14 && Math.floorMod(al, 4) != 0) {
				return CHAIR.setValue(net.minecraft.world.level.block.BeehiveBlock.FACING, Direction.EAST);
			}
			if (dy == Level9Highway.TERMINAL_H - 1 && Math.floorMod(o, 6) == 2 && Math.floorMod(al, 6) == 0) return LIGHT;
			return Level9ChunkGenerator.AIR;
		}
		if (dy == 0) {
			if (Level9Highway.runway(a) && a[0] == (Level9Highway.RUNWAY_NEAR + Level9Highway.RUNWAY_FAR) / 2 && Math.floorMod(a[1], 10) < 5) {
				return Level9Streets.PAINT;
			}
			return Level9ChunkGenerator.ASPHALT;
		}
		return Level9ChunkGenerator.AIR;
	}

	private static @Nullable BlockState snow(Site site, int g, int y) {
		int dx = site.a(), dz = site.b();
		boolean trunk = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
		if (trunk) {
			if (y <= g) return null;
			if (y > g + TRUNK) return null;
			boolean hollow = dx == 0 && dz >= 0 && dz <= 0 && y <= g + 2;
			boolean opening = dx == 0 && dz == -1 && y <= g + 2;
			return hollow || opening ? Level9ChunkGenerator.AIR : HOLLOW;
		}
		if (y == g) return SNOW;
		if (y == g + 1) return SNOW_LAYER;
		return null;
	}

	/** A house that burned down long ago: a slab of foundation, broken walls a few blocks high, the cellar door. */
	private static @Nullable BlockState ruin(long seed, Column c, Site site, int g, int y) {
		int u = site.a(), v = site.b();
		boolean in = u >= 1 && u <= 14 && v >= 6 && v <= 18;
		if (!in) return null;
		if (u == CELLAR_U && v == CELLAR_V) {
			if (y == g) return CELLAR;
			if (y == g - 1 || y == g - 2) return Level9ChunkGenerator.AIR;
		}
		if (y == g) return TILE;
		boolean edge = u == 1 || u == 14 || v == 6 || v == 18;
		if (edge && y > g) {
			int high = (int) (Level9Layout.unit(seed, c.x(), c.z(), 85) * 4);
			return y <= g + high ? WALL : Level9ChunkGenerator.AIR;
		}
		return y > g ? Level9ChunkGenerator.AIR : null;
	}
}
