package dev.noclip.backrooms.level10;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.jspecify.annotations.Nullable;

/**
 * Level 10's buildings (四.2): small sheds, outhouses, barns with haylofts, stables, and now and then a farmhouse;
 * mostly empty, but stocked with lumber and nails (Wikidot: enough to build big). One barn in six was a M.E.G. work
 * site (四.6) and each super-cell has the barn the family lived in (四.7). Each kind is drawn once per facing and
 * variant into a template (local frame: u along the front wall, v inward from it, dy up from the floor) and cached.
 * The plan speaks vanilla stand-ins (unit tests cannot register blocks); Level10ChunkGenerator.placed swaps them.
 */
final class Level10Buildings {
	enum Kind {
		SHED(5, 6, 7), OUTHOUSE(3, 4, 6), BARN(13, 21, 14), STABLE(11, 17, 11), FARMHOUSE(11, 16, 17);

		final int w, d, h;

		Kind(int w, int d, int h) {
			this.w = w;
			this.d = d;
			this.h = h;
		}
	}

	enum Variant { PLAIN, MEG, STORY }

	/** How many furnishing rolls a kind has (lamp states, what lies about). */
	static final int ROLLS = 3;

	/**
	 * One building: what it is, which plot corner it sits in (bit 0: +x side, bit 1: +z side), the way its front door
	 * faces, the world place of its local origin, its pad (floor) height and its furnishing roll.
	 */
	record Building(Kind kind, Variant variant, int corner, Direction facing, int ox, int oz, int minX, int minZ, int maxX, int maxZ,
			int pad, int roll) {
		Direction right() {
			return facing.getCounterClockWise();
		}

		Direction in() {
			return facing.getOpposite();
		}

		boolean inside(int x, int z) {
			return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
		}

		boolean yard(int x, int z, int margin) {
			return x >= minX - margin && x <= maxX + margin && z >= minZ - margin && z <= maxZ + margin;
		}

		/** The local u, v of a world column. */
		int[] local(int x, int z) {
			int dx = x - ox, dz = z - oz;
			Direction r = right(), i = in();
			return new int[] {dx * r.getStepX() + dz * r.getStepZ(), dx * i.getStepX() + dz * i.getStepZ()};
		}

		/** The world x, z of a local u, v. */
		int[] world(int u, int v) {
			Direction r = right(), i = in();
			return new int[] {ox + u * r.getStepX() + v * i.getStepX(), oz + u * r.getStepZ() + v * i.getStepZ()};
		}
	}

	private Level10Buildings() {
	}

	/** Plots looked at lately (a chunk asks the same few plots for every column); bounded, keyed by seed and plot. */
	private record PlotKey(long seed, int pi, int pj) {
	}

	private static final int CACHE = 1024;
	private static final Map<PlotKey, java.util.Optional<Building>> PLOTS = java.util.Collections.synchronizedMap(
			new java.util.LinkedHashMap<>(64, 0.75F, true) {
				@Override
				protected boolean removeEldestEntry(Map.Entry<PlotKey, java.util.Optional<Building>> eldest) {
					return size() > CACHE;
				}
			});

	/** The building of plot (pi, pj), or null. */
	static @Nullable Building of(long seed, int pi, int pj) {
		PlotKey key = new PlotKey(seed, pi, pj);
		java.util.Optional<Building> known = PLOTS.get(key);
		if (known == null) {
			known = java.util.Optional.ofNullable(plan(seed, pi, pj));
			PLOTS.put(key, known);
		}
		return known.orElse(null);
	}

	private static @Nullable Building plan(long seed, int pi, int pj) {
		boolean story = Level10Layout.storyPlot(seed, pi, pj);
		if (!story && Level10Layout.buildRoll(seed, pi, pj, 0) >= 0.5) return null;
		Kind kind;
		Variant variant = Variant.PLAIN;
		if (story) {
			kind = Kind.BARN;
			variant = Variant.STORY;
		} else {
			double r = Level10Layout.buildRoll(seed, pi, pj, 1);
			kind = r < 0.30 ? Kind.SHED : r < 0.42 ? Kind.OUTHOUSE : r < 0.68 ? Kind.BARN : r < 0.80 ? Kind.STABLE : Kind.FARMHOUSE;
			if (kind == Kind.BARN && Level10Layout.variantRoll(seed, pi, pj, 6) == 0) variant = Variant.MEG;
		}
		int x0 = Level10Layout.baseX(seed, pi) + Level10Layout.INSET, x1 = Level10Layout.baseX(seed, pi + 1) - Level10Layout.INSET;
		int z0 = Level10Layout.baseZ(seed, pj) + Level10Layout.INSET, z1 = Level10Layout.baseZ(seed, pj + 1) - Level10Layout.INSET;
		boolean tx = Level10Layout.trackX(seed, pi, pj), tz = Level10Layout.trackZ(seed, pj, pi);
		double c = Level10Layout.buildRoll(seed, pi, pj, 2);
		int xSide = tx ? 0 : c < 0.5 ? 0 : 1, zSide = tz ? 0 : (c * 4) % 1 < 0.5 ? 0 : 1;
		// the door faces the track it was built by, else the near hedge
		Direction facing = tx && (!tz || c < 0.5) ? Direction.WEST : tz ? Direction.NORTH
				: c < 0.5 ? (xSide == 0 ? Direction.WEST : Direction.EAST) : (zSide == 0 ? Direction.NORTH : Direction.SOUTH);
		boolean acrossX = facing.getAxis() == Direction.Axis.X;
		int sx = acrossX ? kind.d : kind.w, sz = acrossX ? kind.w : kind.d;
		int minX = xSide == 0 ? x0 : x1 - sx + 1, minZ = zSide == 0 ? z0 : z1 - sz + 1;
		int maxX = minX + sx - 1, maxZ = minZ + sz - 1;
		int cx = (minX + maxX) / 2, cz = (minZ + maxZ) / 2;
		if (!story && Level10Layout.lakeness(seed, cx, cz, 99) > 0.42) return null;
		int ox = switch (facing) {
			case WEST, SOUTH -> minX;
			default -> maxX;
		};
		int oz = switch (facing) {
			case WEST, NORTH -> minZ;
			default -> maxZ;
		};
		int pad = Level10Layout.rolling(seed, cx, cz);
		return new Building(kind, variant, xSide | zSide << 1, facing, ox, oz, minX, minZ, maxX, maxZ, pad,
				Level10Layout.variantRoll(seed, pi, pj + 7, ROLLS));
	}

	// --- stand-ins (vanilla blocks the generator swaps for l10_ ones) -----------------------------------------------

	static final BlockState AIR = Blocks.AIR.defaultBlockState();
	static final BlockState SOIL = Blocks.DIRT.defaultBlockState();
	static final BlockState FIELDSTONE = Blocks.COBBLESTONE.defaultBlockState();
	static final BlockState BARN_PLANKS = Blocks.CRIMSON_PLANKS.defaultBlockState();
	static final BlockState SOOTY_PLANKS = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
	static final BlockState OLD_PLANKS = Blocks.SPRUCE_PLANKS.defaultBlockState();
	static final BlockState OLD_SLAB = Blocks.SPRUCE_SLAB.defaultBlockState();
	static final BlockState FLOORBOARDS = Blocks.OAK_PLANKS.defaultBlockState();
	static final BlockState SIDING = Blocks.BIRCH_PLANKS.defaultBlockState();
	static final BlockState WALLPAPER = Blocks.CUT_SANDSTONE.defaultBlockState();
	static final BlockState TIMBER = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
	static final Block SHINGLE_STAIRS = Blocks.DEEPSLATE_TILE_STAIRS, SHINGLE_SLAB = Blocks.DEEPSLATE_TILE_SLAB;
	static final BlockState SHINGLES = Blocks.DEEPSLATE_TILES.defaultBlockState();
	static final Block TIN_STAIRS = Blocks.PRISMARINE_BRICK_STAIRS, TIN_SLAB = Blocks.PRISMARINE_BRICK_SLAB;
	static final BlockState TIN = Blocks.PRISMARINE_BRICKS.defaultBlockState();
	static final BlockState HAY = Blocks.HAY_BLOCK.defaultBlockState();
	static final BlockState LOOSE_HAY = Blocks.CARPET.yellow().defaultBlockState();
	static final BlockState STAINED_STEP = Blocks.PACKED_MUD.defaultBlockState();
	static final BlockState LUMBER = Blocks.BAMBOO_BLOCK.defaultBlockState();
	static final BlockState NAIL_KEG = Blocks.BARREL.defaultBlockState();
	static final BlockState CART = Blocks.SMITHING_TABLE.defaultBlockState();
	static final BlockState MILK_CAN = Blocks.BREWING_STAND.defaultBlockState();
	static final BlockState FEED_SACK = Blocks.TARGET.defaultBlockState();
	static final BlockState WORKBENCH = Blocks.CRAFTING_TABLE.defaultBlockState();
	static final BlockState LAMP_LIT = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
	static final BlockState LAMP_DEAD = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
	static final BlockState LAMP_FALLEN = Blocks.CANDLE.defaultBlockState();
	static final BlockState WORK_LAMP = Blocks.REDSTONE_LAMP.defaultBlockState();
	static final BlockState BEDROLL = Blocks.CARPET.white().defaultBlockState();
	static final BlockState MEG_CRATE = Blocks.BEE_NEST.defaultBlockState();
	static final BlockState CUPBOARD = Blocks.ENDER_CHEST.defaultBlockState();
	static final BlockState BURNT_POT = Blocks.FLOWER_POT.defaultBlockState();
	static final BlockState DOG_BOWL = Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState();
	static final BlockState WHEAT_SHEAF = Blocks.DRIED_KELP_BLOCK.defaultBlockState();
	static final BlockState LADDER = Blocks.LADDER.defaultBlockState();
	static final BlockState RAIL_FENCE = Blocks.BIRCH_FENCE.defaultBlockState();
	static final BlockState RAIL_GATE = Blocks.BIRCH_FENCE_GATE.defaultBlockState();
	static final BlockState WINDOW = Blocks.GLASS_PANE.defaultBlockState();
	static final Block SHED_DOOR = Blocks.SPRUCE_DOOR, HOUSE_DOOR = Blocks.BIRCH_DOOR, QUIET_DOOR = Blocks.DARK_OAK_DOOR;
	/** Directional stand-ins: their FACING carries over. */
	static final Block TOOL_RACK = Blocks.CHISELED_BOOKSHELF, NOTICE = Blocks.FURNACE, STOVE = Blocks.BLAST_FURNACE, TROUGH = Blocks.LECTERN,
			CHAIR = Blocks.BEEHIVE;
	/** The old table (l10_table); the chair is core props' wooden chair (Level 9 maps the same stand-in). */
	static final BlockState TABLE = Blocks.STONECUTTER.defaultBlockState();

	// --- templates -------------------------------------------------------------------------------------------------

	private record Key(Kind kind, Variant variant, Direction facing, int roll) {
	}

	/** At most 5 kinds x 3 variants x 4 facings x 3 rolls templates, so the cache is bounded by construction. */
	private static final Map<Key, BlockState[][][]> TEMPLATES = new ConcurrentHashMap<>();

	/** What the building has at local u, v and height dy over its floor (dy 0 is the floor); null: nothing of its own. */
	static @Nullable BlockState at(Building b, int u, int v, int dy) {
		if (u < 0 || v < 0 || u >= b.kind().w || v >= b.kind().d || dy < 0 || dy >= b.kind().h) return null;
		BlockState[][][] t = TEMPLATES.computeIfAbsent(new Key(b.kind(), b.variant(), b.facing(), b.roll()), Level10Buildings::draw);
		return t[u][dy][v];
	}

	private static BlockState[][][] draw(Key key) {
		T t = new T(key);
		switch (key.kind()) {
			case SHED -> shed(t);
			case OUTHOUSE -> outhouse(t);
			case BARN -> barn(t);
			case STABLE -> stable(t);
			case FARMHOUSE -> farmhouse(t);
		}
		t.connect();
		return t.cells;
	}

	/** A template being drawn: local cells and the directions of the local axes in the world. */
	private static final class T {
		final Key key;
		final int w, h, d, roll;
		final BlockState[][][] cells;
		/** World directions: out of the front, into the building, to the right and left (seen from outside). */
		final Direction out, in, right, left;

		T(Key key) {
			this.key = key;
			w = key.kind().w;
			h = key.kind().h;
			d = key.kind().d;
			roll = key.roll();
			cells = new BlockState[w][h][d];
			out = key.facing();
			in = out.getOpposite();
			right = out.getCounterClockWise();
			left = right.getOpposite();
		}

		void set(int u, int dy, int v, BlockState s) {
			if (u >= 0 && u < w && dy >= 0 && dy < h && v >= 0 && v < d) cells[u][dy][v] = s;
		}

		@Nullable BlockState get(int u, int dy, int v) {
			return u >= 0 && u < w && dy >= 0 && dy < h && v >= 0 && v < d ? cells[u][dy][v] : null;
		}

		void fill(int u0, int dy0, int v0, int u1, int dy1, int v1, BlockState s) {
			for (int u = Math.min(u0, u1); u <= Math.max(u0, u1); u++)
				for (int dy = Math.min(dy0, dy1); dy <= Math.max(dy0, dy1); dy++)
					for (int v = Math.min(v0, v1); v <= Math.max(v0, v1); v++) set(u, dy, v, s);
		}

		/** A local direction (dx along u, dv along v) as a world direction. */
		Direction dir(int du, int dv) {
			return du > 0 ? right : du < 0 ? left : dv > 0 ? in : out;
		}

		BlockState stair(Block block, Direction facing) {
			return block.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, Half.BOTTOM);
		}

		BlockState slab(Block block, boolean top) {
			return block.defaultBlockState().setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
		}

		BlockState facing(Block block, Direction facing) {
			return block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing);
		}

		BlockState log(BlockState log, int du, int dy, int dv) {
			Direction.Axis axis = dy != 0 ? Direction.Axis.Y : dir(du, dv).getAxis();
			return log.setValue(RotatedPillarBlock.AXIS, axis);
		}

		void door(Block door, int u, int v, Direction facing, boolean open) {
			BlockState s = door.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.OPEN, open)
					.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
			set(u, 1, v, s.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
			set(u, 2, v, s.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		}

		void hangLamp(int u, int dy, int v, boolean lit) {
			set(u, dy, v, lit ? LAMP_LIT : LAMP_DEAD);
		}

		/**
		 * A gable roof whose ridge runs along v (slopes falling to u = 0 and u = w-1) starting at {@code eave}, with the
		 * gable ends at v = 0 and v = d-1 filled with {@code gable}.
		 */
		void gableAlongV(int eave, Block stairs, Block slab, BlockState gable, int v0, int v1) {
			int half = (w - 1) / 2;
			for (int k = 0; k <= half; k++) {
				int dy = eave + k;
				for (int v = v0; v <= v1; v++) {
					if (k == half && w % 2 == 1) {
						set(k, dy, v, slab(slab, false));
					} else {
						set(k, dy, v, stair(stairs, right));
						set(w - 1 - k, dy, v, stair(stairs, left));
					}
				}
				for (int u = k + 1; u < w - 1 - k; u++) {
					set(u, dy, v0, gable);
					set(u, dy, v1, gable);
				}
			}
		}

		/** A gable roof whose ridge runs along u (slopes falling to v = v0 and v = v1). */
		void gableAlongU(int eave, Block stairs, Block slab, BlockState gable, int v0, int v1) {
			int span = v1 - v0, half = span / 2;
			for (int k = 0; k <= half; k++) {
				int dy = eave + k;
				for (int u = 0; u < w; u++) {
					if (k == half && span % 2 == 0) {
						set(u, dy, v0 + k, slab(slab, false));
					} else {
						set(u, dy, v0 + k, stair(stairs, in));
						set(u, dy, v1 - k, stair(stairs, out));
					}
				}
				for (int v = v0 + k + 1; v < v1 - k; v++) {
					set(0, dy, v, gable);
					set(w - 1, dy, v, gable);
				}
			}
		}

		/** Fences and panes join their neighbours (world generation does not update shapes). */
		void connect() {
			for (int u = 0; u < w; u++) {
				for (int dy = 0; dy < h; dy++) {
					for (int v = 0; v < d; v++) {
						BlockState s = cells[u][dy][v];
						if (s == null || !(s.is(RAIL_FENCE.getBlock()) || s.is(WINDOW.getBlock()))) continue;
						boolean pane = s.is(WINDOW.getBlock());
						int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
						for (int[] st : steps) {
							BlockState n = get(u + st[0], dy, v + st[1]);
							boolean join = n != null && (n.is(s.getBlock()) || n.is(RAIL_GATE.getBlock()) && !pane
									|| n.isSolid() && !n.is(LUMBER.getBlock()));
							s = s.setValue(property(dir(st[0], st[1])), join);
						}
						cells[u][dy][v] = s;
					}
				}
			}
		}

		private static net.minecraft.world.level.block.state.properties.BooleanProperty property(Direction d) {
			return switch (d) {
				case NORTH -> CrossCollisionBlock.NORTH;
				case SOUTH -> CrossCollisionBlock.SOUTH;
				case EAST -> CrossCollisionBlock.EAST;
				default -> CrossCollisionBlock.WEST;
			};
		}
	}

	// --- the kinds -------------------------------------------------------------------------------------------------

	/** A tool shed: lumber, a nail keg and a rack of old tools (Wikidot: wood and nails kept in them). */
	private static void shed(T t) {
		t.fill(0, 0, 0, 4, 0, 5, OLD_PLANKS);
		t.fill(0, 1, 0, 4, 3, 0, OLD_PLANKS);
		t.fill(0, 1, 5, 4, 3, 5, OLD_PLANKS);
		t.fill(0, 1, 0, 0, 3, 5, OLD_PLANKS);
		t.fill(4, 1, 0, 4, 3, 5, OLD_PLANKS);
		for (int[] c : new int[][] {{0, 0}, {4, 0}, {0, 5}, {4, 5}}) t.fill(c[0], 1, c[1], c[0], 3, c[1], t.log(TIMBER, 0, 1, 0));
		t.door(SHED_DOOR, 2, 0, t.out, t.roll == 1);
		t.set(4, 2, 3, AIR); // a window hole on the right
		t.set(0, 2, 2, AIR); // and one on the left: with the door shut it is not black inside
		t.gableAlongV(4, TIN_STAIRS, TIN_SLAB, OLD_PLANKS, 0, 5);
		t.fill(1, 1, 1, 3, 3, 4, AIR);
		t.set(1, 1, 4, t.log(LUMBER, 0, 0, 1));
		t.set(1, 1, 3, t.log(LUMBER, 0, 0, 1));
		t.set(1, 2, 4, t.log(LUMBER, 0, 0, 1));
		t.set(3, 1, 4, NAIL_KEG);
		t.set(3, 2, 4, t.roll == 1 ? MILK_CAN : NAIL_KEG);
		t.set(3, 2, 2, t.facing(TOOL_RACK, t.left));
		t.set(2, 1, 3, LOOSE_HAY);
		if (t.roll != 2) t.set(3, 1, 1, FEED_SACK);
		if (t.roll == 0) t.hangLamp(2, 3, 3, false);
	}

	/** An outhouse: a plank box, a seat and a crescent in the door. */
	private static void outhouse(T t) {
		t.fill(0, 0, 0, 2, 0, 3, OLD_PLANKS);
		t.fill(0, 1, 0, 2, 3, 3, OLD_PLANKS);
		t.fill(1, 1, 1, 1, 3, 2, AIR);
		for (int[] c : new int[][] {{0, 0}, {2, 0}, {0, 3}, {2, 3}}) t.fill(c[0], 1, c[1], c[0], 3, c[1], t.log(TIMBER, 0, 1, 0));
		t.door(SHED_DOOR, 1, 0, t.out, false);
		t.set(1, 1, 2, OLD_SLAB);
		t.set(1, 3, 2, LAMP_DEAD); // a lantern on its hook, long out
		t.set(1, 3, 3, AIR); // the vent under the eaves
		t.set(1, 3, 0, AIR); // the gap over the door, where the crescent would be
		// a lean-to roof, higher at the front
		t.fill(0, 4, 0, 2, 4, 1, t.slab(TIN_SLAB, true));
		t.fill(0, 4, 2, 2, 4, 3, t.slab(TIN_SLAB, false));
	}

	/**
	 * A barn: a fieldstone course under red board walls on timber posts, the big front doorway, a hayloft over the back
	 * half reached by a ladder, a gable roof. Plain barns keep lumber, nails, tools, a cart and feed; a M.E.G. barn is
	 * their old work site (四.6); the story barn is where the family lived (四.7).
	 */
	private static void barn(T t) {
		int w = t.w, d = t.d;
		boolean story = t.key.variant() == Variant.STORY, meg = t.key.variant() == Variant.MEG;
		t.fill(0, 0, 0, w - 1, 0, d - 1, SOIL);
		t.fill(0, 1, 0, w - 1, 1, d - 1, FIELDSTONE);
		t.fill(0, 2, 0, w - 1, 6, d - 1, BARN_PLANKS);
		t.fill(1, 1, 1, w - 2, 6, d - 2, AIR);
		for (int v = 0; v < d; v += 4) {
			t.fill(0, 1, v, 0, 6, v, t.log(TIMBER, 0, 1, 0));
			t.fill(w - 1, 1, v, w - 1, 6, v, t.log(TIMBER, 0, 1, 0));
		}
		t.fill(0, 1, d - 1, 0, 6, d - 1, t.log(TIMBER, 0, 1, 0));
		t.fill(w - 1, 1, d - 1, w - 1, 6, d - 1, t.log(TIMBER, 0, 1, 0));
		// the big doorway, framed, and the small back door
		t.fill(4, 1, 0, 8, 5, 0, AIR);
		t.fill(3, 1, 0, 3, 6, 0, t.log(TIMBER, 0, 1, 0));
		t.fill(9, 1, 0, 9, 6, 0, t.log(TIMBER, 0, 1, 0));
		t.fill(4, 6, 0, 8, 6, 0, t.log(TIMBER, 1, 0, 0));
		t.fill(5, 1, d - 1, 7, 3, d - 1, AIR);
		if (story) t.fill(4, 0, 0, 8, 0, 0, STAINED_STEP);
		// windows down the sides
		for (int v = 2; v < d - 1; v += 4) {
			t.set(0, 4, v, AIR);
			t.set(w - 1, 4, v, AIR);
		}
		// tie beams across, the hayloft floor over the back half, its ladder
		int loft = 11;
		for (int v = 4; v < loft; v += 4) t.fill(1, 6, v, w - 2, 6, v, t.log(TIMBER, 1, 0, 0));
		t.fill(1, 5, loft, w - 2, 5, d - 2, FLOORBOARDS);
		for (int u = 2; u < w - 1; u++) t.set(u, 6, loft, RAIL_FENCE);
		t.fill(1, 1, loft - 1, 1, 6, loft - 1, t.facing(Blocks.LADDER, t.right));
		t.gableAlongV(7, SHINGLE_STAIRS, SHINGLE_SLAB, BARN_PLANKS, 0, d - 1);
		t.fill(5, 8, 0, 7, 9, 0, AIR); // the loft door in the front gable
		t.set(6, 10, 0, t.log(TIMBER, 1, 0, 0));
		// hay in the loft (and a few bales below)
		for (int u = 1; u < w - 1; u++) {
			for (int v = d - 5; v < d - 1; v++) {
				int stack = (u * 7 + v * 3 + t.roll) % 3;
				for (int k = 0; k < stack; k++) t.set(u, 6 + k, v, t.log(HAY, (u + v) % 2 == 0 ? 1 : 0, 0, (u + v) % 2));
				if (stack == 0) t.set(u, 6, v, LOOSE_HAY);
			}
		}
		for (int u = 3; u <= 8; u++) t.set(u, 6, loft + 2 + (u % 2), LOOSE_HAY);
		t.set(w - 2, 1, d - 3, t.log(HAY, 1, 0, 0));
		t.set(w - 3, 1, d - 2, t.log(HAY, 1, 0, 0));
		t.set(w - 2, 2, d - 2, t.log(HAY, 0, 0, 1));
		t.set(w - 2, 1, d - 2, t.log(HAY, 0, 0, 1));
		// straw on the floor
		for (int u = 2; u < w - 2; u++) for (int v = 2; v < d - 2; v++) if ((u * 13 + v * 7 + t.roll) % 9 == 0) t.set(u, 1, v, LOOSE_HAY);

		if (story) {
			storyBarn(t);
			return;
		}
		// stock: lumber along the left wall, kegs, the tool rack, a cart, feed, the workbench
		for (int v = 2; v <= 6; v++) {
			t.set(1, 1, v, t.log(LUMBER, 0, 0, 1));
			if (v % 2 == 0 || t.roll == 2) t.set(1, 2, v, t.log(LUMBER, 0, 0, 1));
		}
		t.set(w - 2, 1, 2, NAIL_KEG);
		t.set(w - 2, 1, 3, t.roll == 0 ? NAIL_KEG : MILK_CAN);
		t.set(w - 2, 2, 5, t.facing(TOOL_RACK, t.left));
		t.set(w - 2, 2, 7, t.facing(TOOL_RACK, t.left));
		t.set(w - 2, 1, 8, WORKBENCH);
		t.set(8, 1, 7, CART);
		t.set(2, 1, 8, FEED_SACK);
		t.set(2, 1, 9, FEED_SACK);
		t.set(2, 2, 9, FEED_SACK);
		boolean lit = meg;
		t.hangLamp(6, 5, 4, lit || t.roll == 1);
		t.hangLamp(6, 5, 8, lit);
		if (!meg) return;
		// M.E.G.'s old work site (四.6): the work light, folding tables, bedrolls, crates of supplies, sacks of grain
		// nobody came back for, and their notice by the door.
		t.set(6, 1, 9, WORK_LAMP);
		t.set(5, 1, 5, TABLE);
		t.set(7, 1, 5, TABLE);
		t.set(5, 1, 4, t.facing(CHAIR, t.in));
		t.set(7, 1, 6, t.facing(CHAIR, t.out));
		t.set(9, 1, 13, BEDROLL);
		t.set(9, 1, 15, BEDROLL);
		t.set(7, 1, 14, BEDROLL);
		t.set(4, 1, 13, MEG_CRATE);
		t.set(4, 1, 14, MEG_CRATE);
		t.set(4, 2, 13, MEG_CRATE);
		for (int v = 15; v <= 18; v++) {
			t.set(3, 1, v, FEED_SACK);
			t.set(4, 1, v, FEED_SACK);
			if (v % 2 == 1) t.set(3, 2, v, FEED_SACK);
		}
		t.set(w - 2, 3, 1, t.facing(NOTICE, t.in));
	}

	/** Where the family lived (四.7): the brown doorstep and the wheat on it, the burnt pot, the smoke, two bedrolls. */
	private static void storyBarn(T t) {
		int w = t.w;
		t.set(6, 1, 0, WHEAT_SHEAF);
		// the corner they lived in: the stove pushed over, the pot that burnt, the soot up the wall
		t.set(2, 1, 6, t.facing(STOVE, t.right).setValue(BlockStateProperties.LIT, true));
		t.set(3, 1, 6, BURNT_POT);
		t.fill(0, 2, 4, 0, 6, 8, SOOTY_PLANKS);
		t.set(4, 1, 7, LAMP_FALLEN);
		t.set(8, 1, 9, BEDROLL);
		t.set(9, 1, 9, BEDROLL);
		t.set(7, 1, 4, DOG_BOWL);
		t.set(2, 1, 9, FEED_SACK);
		t.set(w - 2, 1, 2, NAIL_KEG);
		for (int v = 2; v <= 3; v++) t.set(1, 1, v, t.log(LUMBER, 0, 0, 1));
		t.set(5, 1, 9, TABLE);
		t.set(5, 1, 10, t.facing(CHAIR, t.out));
		t.hangLamp(6, 5, 4, false);
	}

	/** A stable: stalls either side of an aisle, troughs, hay, all empty (Wikidot: empty inside). */
	private static void stable(T t) {
		int w = t.w, d = t.d;
		t.fill(0, 0, 0, w - 1, 0, d - 1, SOIL);
		t.fill(0, 1, 0, w - 1, 4, d - 1, OLD_PLANKS);
		t.fill(1, 1, 1, w - 2, 4, d - 2, AIR);
		for (int v = 0; v < d; v += 4) {
			t.fill(0, 1, v, 0, 4, v, t.log(TIMBER, 0, 1, 0));
			t.fill(w - 1, 1, v, w - 1, 4, v, t.log(TIMBER, 0, 1, 0));
		}
		t.fill(4, 1, 0, 6, 3, 0, AIR);
		t.set(5, 1, d - 1, AIR);
		t.set(5, 2, d - 1, AIR);
		for (int v = 2; v < d - 1; v += 4) {
			t.set(0, 3, v, AIR);
			t.set(w - 1, 3, v, AIR);
		}
		for (int v = 4; v < d - 1; v += 4) t.fill(1, 4, v, w - 2, 4, v, t.log(TIMBER, 1, 0, 0));
		// stalls: partitions every four, a rail with a gate onto the aisle, a trough and straw in each
		for (int v = 4; v < d - 1; v += 4) {
			t.fill(1, 1, v, 2, 1, v, RAIL_FENCE);
			t.fill(w - 3, 1, v, w - 2, 1, v, RAIL_FENCE);
		}
		for (int s = 0; s < 4; s++) {
			int v0 = 1 + s * 4;
			for (int side = 0; side < 2; side++) {
				int rail = side == 0 ? 3 : w - 4, wall = side == 0 ? 1 : w - 2;
				for (int v = v0; v < v0 + 3 && v < d - 1; v++) t.set(rail, 1, v, RAIL_FENCE);
				if (v0 + 1 < d - 1) t.set(rail, 1, v0 + 1, RAIL_GATE.setValue(FenceGateBlock.FACING, side == 0 ? t.right : t.left)
						.setValue(FenceGateBlock.OPEN, (s + side + t.roll) % 3 == 0));
				t.set(wall, 1, v0 + 1, t.facing(TROUGH, side == 0 ? t.right : t.left));
				t.set(wall + (side == 0 ? 1 : -1), 1, v0 + 2, LOOSE_HAY);
				if ((s + side + t.roll) % 2 == 0) t.set(wall + (side == 0 ? 1 : -1), 1, v0, LOOSE_HAY);
			}
		}
		t.set(5, 1, d - 3, t.log(HAY, 0, 0, 1));
		t.set(5, 2, d - 3, t.log(HAY, 1, 0, 0));
		t.set(4, 1, 2, MILK_CAN);
		t.gableAlongV(5, TIN_STAIRS, TIN_SLAB, OLD_PLANKS, 0, d - 1);
		t.hangLamp(5, 3, 4, false);
		t.hangLamp(5, 3, 12, t.roll == 0);
	}

	/**
	 * A farmhouse (rare, 四.2): a porch, white clapboard over a fieldstone foundation, two floors, old furniture, nobody
	 * home. A closed door inside the kitchen goes to Level 5's hotel (Level 5's page: a house in Level 10).
	 */
	private static void farmhouse(T t) {
		int w = t.w, d = t.d, front = 3;
		// porch
		t.fill(0, 0, 0, w - 1, 0, front - 1, FLOORBOARDS);
		for (int u : new int[] {0, 3, 7, w - 1}) t.fill(u, 1, 0, u, 3, 0, RAIL_FENCE);
		for (int u = 1; u < w - 1; u++) if (u < 4 || u > 6) t.set(u, 1, 0, RAIL_FENCE);
		t.fill(0, 4, 0, w - 1, 4, front - 1, t.slab(SHINGLE_SLAB, false));
		t.set(2, 1, 1, t.facing(CHAIR, t.out));
		t.set(8, 1, 2, MILK_CAN);
		// shell
		t.fill(0, 0, front, w - 1, 0, d - 1, FIELDSTONE);
		t.fill(1, 0, front + 1, w - 2, 0, d - 2, FLOORBOARDS);
		t.fill(0, 1, front, w - 1, 9, d - 1, SIDING);
		t.fill(1, 1, front + 1, w - 2, 4, d - 2, AIR);
		t.fill(1, 5, front + 1, w - 2, 5, d - 2, FLOORBOARDS);
		t.fill(1, 6, front + 1, w - 2, 9, d - 2, AIR);
		for (int[] c : new int[][] {{0, front}, {w - 1, front}, {0, d - 1}, {w - 1, d - 1}}) t.fill(c[0], 1, c[1], c[0], 9, c[1], t.log(TIMBER, 0, 1, 0));
		t.gableAlongU(10, SHINGLE_STAIRS, SHINGLE_SLAB, SIDING, front, d - 1);
		// windows, both floors
		for (int dy : new int[] {2, 7}) {
			for (int u : new int[] {2, 8}) {
				t.set(u, dy, front, WINDOW);
				t.set(u, dy + 1, front, WINDOW);
				t.set(u, dy, d - 1, WINDOW);
				t.set(u, dy + 1, d - 1, WINDOW);
			}
			for (int v = front + 3; v < d - 1; v += 5) {
				t.set(0, dy, v, WINDOW);
				t.set(w - 1, dy, v, WINDOW);
			}
		}
		t.door(HOUSE_DOOR, 5, front, t.out, false);
		// inside walls: a hall up the middle, the parlour left, the kitchen right, the back room behind it
		t.fill(3, 1, front + 1, 3, 4, d - 5, WALLPAPER);
		t.fill(7, 1, front + 1, 7, 4, d - 5, WALLPAPER);
		t.fill(3, 1, front + 2, 3, 2, front + 2, AIR);
		t.fill(7, 1, front + 2, 7, 2, front + 2, AIR);
		t.fill(8, 1, d - 5, w - 2, 4, d - 5, WALLPAPER);
		t.door(QUIET_DOOR, 9, d - 5, t.out, false);
		t.fill(1, 1, d - 5, 2, 4, d - 5, WALLPAPER);
		// stairs up along the back wall (to the left), a hole in the floor above them
		for (int k = 0; k < 5; k++) {
			t.set(1 + k, 1 + k, d - 2, t.stair(Blocks.OAK_STAIRS, t.right));
			if (k < 4) {
				t.set(1 + k, 5, d - 2, AIR);
				t.set(1 + k, 5, d - 3, AIR);
			}
		}
		// parlour: a table with a chair at each end, set for two who never came back to it
		t.set(2, 1, front + 2, t.facing(CHAIR, t.in));
		t.set(2, 1, front + 4, t.facing(CHAIR, t.out));
		t.set(2, 1, front + 3, TABLE);
		// kitchen: stove, cupboard, table and chairs
		t.set(w - 2, 1, front + 1, t.facing(STOVE, t.left));
		t.set(w - 2, 1, front + 2, CUPBOARD.setValue(HorizontalDirectionalBlock.FACING, t.left));
		t.set(w - 2, 1, front + 3, CUPBOARD.setValue(HorizontalDirectionalBlock.FACING, t.left));
		t.set(9, 1, front + 5, TABLE);
		t.set(8, 1, front + 5, t.facing(CHAIR, t.right));
		t.set(9, 1, front + 6, t.facing(CHAIR, t.out));
		t.hangLamp(5, 4, front + 3, false);
		t.hangLamp(9, 4, front + 4, t.roll == 2);
		// upstairs: two rooms, bedrolls where beds were, a trunk
		t.fill(5, 6, front + 1, 5, 9, d - 4, WALLPAPER);
		t.fill(5, 6, front + 4, 5, 7, front + 4, AIR);
		t.set(2, 6, front + 2, BEDROLL);
		t.set(8, 6, front + 2, BEDROLL);
		t.set(9, 6, front + 6, CUPBOARD.setValue(HorizontalDirectionalBlock.FACING, t.left));
		t.set(1, 6, front + 6, FEED_SACK);
		t.hangLamp(3, 9, front + 4, false);
	}

	// --- words the buildings carry (for Level10Exits' signs) -----------------------------------------------------

	/** Where a M.E.G. barn's notice hangs: local u, dy, v and which way it faces. */
	static final int[] NOTICE_AT = {11, 3, 1};
	/** Where the M.E.G. lab slip lies (on a table), and the family's diary (by the bedrolls). */
	static final int[] SLIP_AT = {5, 2, 5}, DIARY_AT = {8, 1, 10};
	/** The farmhouse's quiet door (to Level 5): local u, lower dy, v. */
	static final int[] QUIET_AT = {9, 1, Kind.FARMHOUSE.d - 5};
}
