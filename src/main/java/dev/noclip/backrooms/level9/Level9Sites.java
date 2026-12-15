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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import org.jspecify.annotations.Nullable;

/**
 * The places along Level 9's streets that lead somewhere else or break monotony: the signpost highway's arrow signs
 * (→ 11), its airport (→ 36), highway concrete bridges, A.E.G. Site 9.3 markers, roadside hunter camps, power line
 * (→ 113), cracked asphalt (→ 60), wheat field (→ 10), snow hollow tree (→ 9.1), burnt-out cellar house (→ 84),
 * front-lot abandoned outposts, and all back-band / forest anomalies.
 */
final class Level9Sites {
	enum Kind {
		SIGN, AIRPORT, WIRE, CRACK, TRAIL, FIELD, SNOW, RUIN, PLACE,
		COCOON, CLUMP, SUNK, PLAYGROUND, GREENHOUSE, OLD,
		INTERLOCKED, WARPED_PUBLIC, ABANDONED_POST,
		HIGHWAY_BRIDGE, HIGHWAY_AEG_SIGN, HIGHWAY_CAMP
	}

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
	static final BlockState WALL = Blocks.ANDESITE.defaultBlockState(),
			TERMINAL_PANEL = Blocks.POLISHED_TUFF.defaultBlockState(),
			AIRPORT_FLOOR = Blocks.SMOOTH_STONE.defaultBlockState(),
			AIRPORT_GLASS = Blocks.STAINED_GLASS.gray().defaultBlockState(),
			AIRPORT_COUNTER = Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
			AIRPORT_COUNTER_TOP = Blocks.SMOOTH_STONE_SLAB.defaultBlockState(),
			AIRPORT_BENCH = Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.WEST),
			AIRPORT_AWNING = Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState(),
			DEPARTURE_BOARD = Blocks.ACACIA_TRAPDOOR.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST),
			RUNWAY_LIGHT = Blocks.BIRCH_TRAPDOOR.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH),
			RUIN_CHARRED = Blocks.BLACKSTONE.defaultBlockState(),
			RUIN_BASALT = Blocks.BASALT.defaultBlockState(),
			RUIN_ASH = Blocks.COARSE_DIRT.defaultBlockState(),
			RUIN_WALL = Blocks.COBBLED_DEEPSLATE.defaultBlockState(),
			ROOF = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState(),
			LIGHT = Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true);

	/** The crack (→ 60): on flat (full-block) road segments, a ring across the +side lane's middle. */
	static final double CRACK_CHANCE = 0.45;
	static final int CRACK_ALONG = Level9Layout.CELL / 2 + 30;
	/** The trail to the wheat field (→ 10): from the back of the lots through the trees behind. */
	static final double TRAIL_CHANCE = 0.1;
	static final int TRAIL_FROM = Level9Layout.BACK, FIELD_FROM = 54, FIELD_TO = 70, FIELD_HALF = 7, TRAIL_ALONG = Level9Layout.CELL / 2;
	/** The snow patch (→ 9.1): one 96-block square of forest in twenty-five has one. */
	static final int SNOW_BUCKET = 96, SNOW_R = 8, TRUNK = 8;
	static final double SNOW_CHANCE = 0.04;
	/** The ruin (→ 84): one lot in forty; abandoned colony post: ~1.5% of front lots. */
	static final double RUIN_CHANCE = 0.025, ABANDONED_CHANCE = 0.015;
	static final int CELLAR_U = 6, CELLAR_V = 12;

	private Level9Sites() {
	}

	/** The place a column belongs to, or null. */
	static @Nullable Site site(long seed, Column c) {
		if (c.trail()) return null;
		int[] onLot = c.band() == Band.LOTS ? Level9Houses.lotOf(c) : null;
		if (onLot != null && Level9Places.on(seed, c.street(), onLot[0])) {
			Level9Places.Place o = Level9Places.of(seed, c.street());
			return new Site(Kind.PLACE, (onLot[0] - Level9Places.FIRST_LOT) * Level9Layout.LOT_W + onLot[1], onLot[2], Level9Places.floor(seed, o), null);
		}
		Street s = c.street();
		Highway sign = Level9Highway.sign(seed, c);
		if (sign != null) return new Site(Kind.SIGN, 0, 0, c.ground(), sign);
		Highway aegSign = Level9Highway.aegSign(seed, c);
		if (aegSign != null) return new Site(Kind.HIGHWAY_AEG_SIGN, 0, 0, c.ground(), aegSign);
		int[] air = Level9Highway.airport(seed, c.x(), c.z());
		if (air != null) {
			Highway h = Level9Layout.highway(seed, (int) Math.floor((double) c.x() / Level9Layout.CELL) + 1, c.z());
			int lineX = h.line() * Level9Layout.CELL;
			int floor = Level9ChunkGenerator.column(seed, lineX - 1 - 6, Level9Highway.airportZ(seed, h), false).ground();
			return new Site(Kind.AIRPORT, air[0], air[1], floor, h);
		}
		int[] camp = Level9Highway.camp(seed, c.x(), c.z());
		if (camp != null) {
			int i = (int) Math.floor((double) c.x() / Level9Layout.CELL) + 1;
			Highway h = Level9Layout.highway(seed, i, c.z());
			int floor = Level9ChunkGenerator.column(seed, i * Level9Layout.CELL - 1 - 6, camp[2], false).ground();
			return new Site(Kind.HIGHWAY_CAMP, camp[0], camp[1], floor, h);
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
			if (lot != null && !Level9Layout.trailLot(seed, s, lot[0])) {
				if (ruinLot(seed, s, lot[0])) return new Site(Kind.RUIN, lot[1], lot[2], c.ground(), null);
				if (abandonedLot(seed, s, lot[0])) {
					return new Site(Kind.ABANDONED_POST, lot[1], lot[2], Level9Layout.lotFloor(seed, s, lot[0]), null);
				}
			}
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
			int y = (int) Math.round(y0 + (y1 - y0) * t - Math.sin(Math.PI * t) * 2.5);
			return new Site(Kind.WIRE, along, y, c.ground(), null);
		}
		if (Level9Highway.bridge(seed, c)) {
			return new Site(Kind.HIGHWAY_BRIDGE, c.offset(), 0, c.ground(), Level9Layout.highway(seed, s.line(), c.z()));
		}
		return null;
	}

	static int poleTop(long seed, int x, int z) {
		return (int) Math.floor(Level9Layout.baseGround(seed, x, z)) + Level9Highway.WIRE_UP;
	}

	static boolean crackOn(long seed, Street s) {
		if (s.side() <= 0) return false;
		for (int a = CRACK_ALONG - 1; a <= CRACK_ALONG + 1; a++) {
			int[] w = s.world(1, a);
			if (Math.floorMod(Level9Layout.roadHalves(seed, s, w[0], w[1]), 2) != 0) return false;
		}
		return Level9Layout.unit(seed, s.line() * 2 + (s.vertical() ? 1 : 0), s.seg(), 81) < CRACK_CHANCE;
	}

	static boolean trailOn(long seed, Street s) {
		return Level9Layout.mouth(seed, s.vertical(), s.line(), s.seg(), s.side()) == null
				&& Level9Layout.unit(seed, s.line() * 2 + (s.vertical() ? 1 : 0), s.seg() * 2 + (s.side() > 0 ? 1 : 0), 82) < TRAIL_CHANCE;
	}

	static boolean ruinLot(long seed, Street s, int lot) {
		return Level9Layout.unit(seed, s.line() * 2 + (s.vertical() ? 1 : 0), s.seg() * 16 + lot * 2 + (s.side() > 0 ? 1 : 0), 83) < RUIN_CHANCE;
	}

	static boolean abandonedLot(long seed, Street s, int lot) {
		if (Level9Places.on(seed, s, lot) || Level9Layout.trailLot(seed, s, lot) || ruinLot(seed, s, lot)) return false;
		return Level9Layout.unit(seed, s.line() * 2 + (s.vertical() ? 1 : 0), s.seg() * 16 + lot * 2 + (s.side() > 0 ? 1 : 0), 85) < ABANDONED_CHANCE;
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
			case HIGHWAY_AEG_SIGN -> {
				if (y == g + 1) yield Level9Streets.FOOT;
				if (y == g + 2) yield Level9Streets.POLE;
				if (y == g + 3) yield Level9Places.AEG_PANEL;
				yield null;
			}
			case HIGHWAY_BRIDGE -> {
				int off = site.a();
				if (off == 7) {
					if (y == g + 1) yield Level9Places.CONCRETE;
					yield y > g + 1 ? Level9ChunkGenerator.AIR : null;
				}
				if (y == g - 2) yield Level9ChunkGenerator.SILT;
				if (y == g - 1 || y == g) yield Level9ChunkGenerator.WATER;
				yield y > g ? Level9ChunkGenerator.AIR : null;
			}
			case HIGHWAY_CAMP -> highwayCamp(site, y);
			case AIRPORT -> airport(site, y);
			case WIRE -> {
				boolean pole = site.a() == Level9Layout.LOT_NEAR || site.a() % Level9Highway.POLE_EVERY == 0 && c.band() != Band.LOTS;
				if (pole && y > g && y <= site.b() + 1) yield POLE;
				if (y == site.b()) yield WIRE;
				yield null;
			}
			case CRACK -> y == g ? CRACKED : y == g + 1 ? Level9ChunkGenerator.AIR : null;
			case TRAIL -> y == g ? Level9ChunkGenerator.TRAIL : y > g && y <= g + 4 ? Level9ChunkGenerator.AIR : null;
			case FIELD -> y == g ? FARMLAND : y == g + 1 ? WHEAT : y > g ? Level9ChunkGenerator.AIR : null;
			case SNOW -> snow(site, g, y);
			case RUIN -> ruin(seed, c, site, g, y);
			case ABANDONED_POST -> abandonedPost(c, site, y);
			case COCOON, CLUMP, SUNK, PLAYGROUND, GREENHOUSE, OLD, INTERLOCKED, WARPED_PUBLIC -> Level9Back.block(seed, c, site, y - site.floor());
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
			if (dy == 0) return wall ? TERMINAL_PANEL : AIRPORT_FLOOR;
			if (dy == Level9Highway.TERMINAL_H) return ROOF;
			if (dy > Level9Highway.TERMINAL_H) return Level9ChunkGenerator.AIR;
			if (wall) {
				if (o == Level9Highway.TERMINAL_NEAR && Math.abs(al) <= 1 && dy <= 3) return Level9ChunkGenerator.AIR;
				return (dy == 2 || dy == 3) && Math.floorMod(al + o, 3) != 0 ? AIRPORT_GLASS : TERMINAL_PANEL;
			}
			if (dy == 1 && o == Level9Highway.TERMINAL_FAR - 4 && Math.abs(al) <= 8) return AIRPORT_COUNTER;
			if (dy == 2 && o == Level9Highway.TERMINAL_FAR - 4 && Math.abs(al) <= 8) return AIRPORT_COUNTER_TOP;
			if (dy == 4 && o == Level9Highway.TERMINAL_FAR - 3 && Math.abs(al) <= 2) return DEPARTURE_BOARD;
			if (dy == 1 && (o == 14 || o == 18 || o == 22) && Math.abs(al) > 2 && Math.abs(al) <= 14 && Math.floorMod(al, 4) != 0) {
				return AIRPORT_BENCH;
			}
			if (dy == Level9Highway.TERMINAL_H - 1 && Math.floorMod(o, 6) == 2 && Math.floorMod(al, 6) == 0) return LIGHT;
			return Level9ChunkGenerator.AIR;
		}
		if (a[0] == Level9Highway.TERMINAL_NEAR - 1 && Math.abs(a[1]) <= 3 && dy == 4) return AIRPORT_AWNING;
		if (dy == 0) {
			if (Level9Highway.runway(a) && a[0] == (Level9Highway.RUNWAY_NEAR + Level9Highway.RUNWAY_FAR) / 2 && Math.floorMod(a[1], 10) < 5) {
				return Level9Streets.PAINT;
			}
			return Level9ChunkGenerator.ASPHALT;
		}
		if (dy == 1 && Level9Highway.runway(a) && (a[0] == Level9Highway.RUNWAY_NEAR || a[0] == Level9Highway.RUNWAY_FAR - 1)
				&& Math.floorMod(a[1], 8) == 0) {
			return RUNWAY_LIGHT;
		}
		return Level9ChunkGenerator.AIR;
	}

	/** An abandoned former colony/M.E.G. forward post in the residential strip: collapsed sandbags, crates & dead radio. */
	private static @Nullable BlockState abandonedPost(Column c, Site site, int y) {
		int u = site.a(), v = site.b(), dy = y - site.floor();
		if (dy < 0 || dy > 10) return null;
		Direction away = c.street() == null ? Direction.SOUTH : Level9Houses.away(c.street());
		Direction toStreet = away.getOpposite();
		if (dy == 0) return v >= 6 && v <= 18 && u >= 1 && u <= 14 ? Level9Houses.FOUNDATION : null;
		if (dy == 1 && v == 4 && u >= 3 && u <= 12 && u != Level9Layout.DOOR_U && u != 8) {
			return Level9Places.SANDBAG.setValue(HorizontalDirectionalBlock.FACING, toStreet);
		}
		boolean house = u >= 2 && u <= 13 && v >= 6 && v <= 18;
		if (!house) return dy > 0 ? Level9ChunkGenerator.AIR : null;
		boolean edge = u == 2 || u == 13 || v == 6 || v == 18;
		if (dy == 5) return u >= 2 && u <= 13 && v >= 6 && v <= 18 ? Level9Houses.SHINGLES : Level9ChunkGenerator.AIR;
		if (dy > 5) return Level9ChunkGenerator.AIR;
		if (edge) {
			if (v == 6 && (u == Level9Layout.DOOR_U || u == Level9Layout.DOOR_U + 1) && dy <= 2) return Level9ChunkGenerator.AIR;
			if (dy >= 3 && Math.floorMod(u * 5 + v * 11 + dy, 4) == 0) return Level9ChunkGenerator.AIR;
			if ((u == 4 || u == 11) && v == 6 && dy == 2) return Level9ChunkGenerator.AIR;
			return Level9Houses.SIDING_GRAY;
		}
		if (dy == 1) {
			if (v == 16 && (u == 4 || u == 5)) return Level9Houses.BOXES;
			if (v == 16 && u == 11) return Level9Places.BARREL;
			if (v == 12 && u == 10) return Level9Places.RADIO.setValue(HorizontalDirectionalBlock.FACING, toStreet);
			if (v == 10 && u == 5) return Level9Places.SANDBAG.setValue(HorizontalDirectionalBlock.FACING, toStreet);
		}
		return Level9ChunkGenerator.AIR;
	}

	/** Roadside hunter temporary shelter beside the highway: sandbag berm, tarp lean-to, cold campfire embers & barrel. */
	private static @Nullable BlockState highwayCamp(Site site, int y) {
		int u = site.a(), v = site.b(), dy = y - site.floor();
		if (dy < 0 || dy > 5) return null;
		if (dy == 0) return Level9ChunkGenerator.GRAVEL;
		if (dy == 1) {
			if (u == 0 && v >= 1 && v <= 5) return Level9Places.SANDBAG.setValue(HorizontalDirectionalBlock.FACING, Direction.EAST);
			if (u == 3 && v == 3) return Blocks.CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false);
			if (u == 5 && v == 1) return Level9Places.BARREL;
			if (u == 5 && v == 5) return Level9Houses.PORCH_BUCKET.setValue(HorizontalDirectionalBlock.FACING, Direction.WEST);
			if (u == 6 && (v == 1 || v == 5)) return Level9Houses.POST;
		}
		if (dy == 2 && u == 6 && (v == 1 || v == 5)) return Level9Houses.POST;
		if (dy == 2 && u == 5 && v >= 1 && v <= 5) return Blocks.WOOL.gray().defaultBlockState();
		if (dy == 3 && u == 6 && v >= 1 && v <= 5) return Blocks.WOOL.gray().defaultBlockState();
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

	/** A house that burned down long ago: charred debris, blackened walls a few blocks high, the cellar door. */
	private static @Nullable BlockState ruin(long seed, Column c, Site site, int g, int y) {
		int u = site.a(), v = site.b();
		boolean in = u >= 1 && u <= 14 && v >= 6 && v <= 18;
		if (!in) return null;
		if (u == CELLAR_U && v == CELLAR_V) {
			if (y == g) return CELLAR;
			if (y == g - 1 || y == g - 2) return Level9ChunkGenerator.AIR;
		}
		if (y == g) {
			double r = Level9Layout.unit(seed, c.x(), c.z(), 86);
			return r < 0.35 ? RUIN_BASALT : r < 0.70 ? RUIN_ASH : RUIN_CHARRED;
		}
		boolean edge = u == 1 || u == 14 || v == 6 || v == 18;
		if (edge && y > g) {
			int high = (int) (Level9Layout.unit(seed, c.x(), c.z(), 85) * 4);
			if (y > g + high) return Level9ChunkGenerator.AIR;
			return Level9Layout.unit(seed, c.x(), c.z(), 87) < 0.2 ? Level9Forest.LOG : RUIN_WALL;
		}
		return y > g ? Level9ChunkGenerator.AIR : null;
	}
}
