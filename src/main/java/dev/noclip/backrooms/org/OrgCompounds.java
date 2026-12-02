package dev.noclip.backrooms.org;

import dev.noclip.backrooms.core.org.Orgs;
import dev.noclip.backrooms.headquarters.Headquarters;
import dev.noclip.backrooms.headquarters.ZonePlan;
import dev.noclip.backrooms.org.meg.MegBlocks;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The headquarters of every organization but M.E.G. (whose is the old institute, org.meg) and the Black Knights (nobody
 * knows where they stay): a first version, one shared plan with each organization's own materials and one feature taken
 * from its Wikidot page (docs/1-遊戲玩法/組織與總部維度.md, section five). In the middle of open, flat country that
 * players may build on, one hall: a counter with one of its people behind it (talk to them: join, shop, board, intel), a
 * transport pad to set out from, lights, windows, a door to the south and a path to where newcomers arrive. The hall,
 * its feature and the path are the organization's and cannot be broken; everything else is free ground.
 *
 * <p>Features: a neoclassical portico (I.M.B.H.), a row of garage-style vault doors (B.N.T.G.'s Trader's Vault), a
 * brutalist overhang (B.B.A.R.'s old bank), a watchtower (the Eyes of Argos), shelves of records (the Eternal Repository,
 * the Kalag Institute), a forge (the Iron Fist), a stage (the Masked Maidens' theatre), a wing left half done (the
 * Remodeling Co.), a camp of tents round a fire instead of a hall (the Lost, who camp wherever they arrive).
 */
public final class OrgCompounds {
	/** Height of the ground's top block. */
	public static final int GROUND = 64;
	/** How far the zone's ground reaches. */
	static final int RADIUS = 120;

	public enum Feature { NONE, PORTICO, VAULT_DOORS, OVERHANG, TOWER, RECORDS, FORGE, STAGE, UNFINISHED, CAMP, ALTAR }

	/**
	 * One organization's look.
	 *
	 * @param halfWidth half the hall's width (x), @param halfDepth half its depth (z), @param height its walls' height
	 */
	public record Style(Block wall, Block accent, Block floor, Block roof, Block window, Block light, Block path, int halfWidth, int halfDepth,
			int height, Feature feature) {
	}

	public static final Map<String, Style> STYLES = new LinkedHashMap<>();

	static {
		// The Trader's Keep: Level 1 garage concrete, yellow parking stripes, a row of roller doors (the Trader's Vault).
		STYLES.put("bntg", new Style(Blocks.CONCRETE.gray(), Blocks.CONCRETE.yellow(), Blocks.POLISHED_ANDESITE, Blocks.SMOOTH_STONE,
				Blocks.GLASS_PANE, Blocks.SEA_LANTERN, Blocks.CONCRETE_POWDER.gray(), 14, 10, 6, Feature.VAULT_DOORS));
		STYLES.put("uec", new Style(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CONCRETE.red(), Blocks.STONE_BRICKS, Blocks.POLISHED_BLACKSTONE,
				Blocks.IRON_BARS, Blocks.REDSTONE_LAMP, Blocks.GRAVEL, 12, 9, 6, Feature.TOWER));
		// A brutalist concrete building, once a bank, open to visitors.
		STYLES.put("bbar", new Style(Blocks.CONCRETE.lightGray(), Blocks.CONCRETE.gray(), Blocks.SMOOTH_STONE, Blocks.CONCRETE.lightGray(),
				Blocks.STAINED_GLASS_PANE.gray(), Blocks.SEA_LANTERN, Blocks.SMOOTH_STONE, 16, 11, 8, Feature.OVERHANG));
		// Blue-grey coats with red pauldrons; whatever they "improve" is never quite finished.
		STYLES.put("remodeling_co", new Style(Blocks.CONCRETE.white(), Blocks.CONCRETE.cyan(), Blocks.BIRCH_PLANKS, Blocks.CONCRETE.lightGray(),
				Blocks.GLASS_PANE, Blocks.GLOWSTONE, Blocks.DIRT_PATH, 12, 9, 6, Feature.UNFINISHED));
		STYLES.put("robotics", new Style(Blocks.CONCRETE.white(), Blocks.CONCRETE.lightBlue(), Blocks.SMOOTH_QUARTZ, Blocks.CONCRETE.white(),
				Blocks.STAINED_GLASS_PANE.lightBlue(), Blocks.SEA_LANTERN, Blocks.SMOOTH_STONE, 12, 10, 9, Feature.NONE));
		// Masks and veils, an ouroboros seal, records of everything.
		STYLES.put("eternal_repository", new Style(Blocks.DEEPSLATE_TILES, Blocks.PURPUR_PILLAR, Blocks.DARK_OAK_PLANKS, Blocks.DEEPSLATE_TILES,
				Blocks.TINTED_GLASS, Blocks.SHROOMLIGHT, Blocks.COBBLED_DEEPSLATE, 14, 11, 7, Feature.RECORDS));
		// Watchers keep a lookout.
		STYLES.put("eyes_of_argos", new Style(Blocks.STONE_BRICKS, Blocks.GOLD_BLOCK, Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS,
				Blocks.GLASS_PANE, Blocks.LANTERN, Blocks.GRAVEL, 11, 9, 6, Feature.TOWER));
		// Blue robes and feathers; an altar for Jerry.
		STYLES.put("followers_of_jerry", new Style(Blocks.CALCITE, Blocks.CONCRETE.blue(), Blocks.WOOL.lightBlue(), Blocks.CONCRETE.blue(),
				Blocks.STAINED_GLASS_PANE.blue(), Blocks.SEA_LANTERN, Blocks.DIRT_PATH, 10, 9, 7, Feature.ALTAR));
		// Neoclassical halls of travertine and dark walnut.
		STYLES.put("imbh", new Style(Blocks.SMOOTH_SANDSTONE, Blocks.QUARTZ_PILLAR, Blocks.DARK_OAK_PLANKS, Blocks.CUT_SANDSTONE,
				Blocks.GLASS_PANE, Blocks.SEA_LANTERN, Blocks.SMOOTH_SANDSTONE, 15, 10, 8, Feature.PORTICO));
		STYLES.put("iron_fist", new Style(Blocks.POLISHED_DEEPSLATE, Blocks.IRON_BLOCK, Blocks.STONE_BRICKS, Blocks.POLISHED_DEEPSLATE,
				Blocks.IRON_BARS, Blocks.LANTERN, Blocks.GRAVEL, 12, 9, 6, Feature.FORGE));
		STYLES.put("kalag_institute", new Style(Blocks.MUD_BRICKS, Blocks.DARK_OAK_LOG, Blocks.SPRUCE_PLANKS, Blocks.MUD_BRICKS,
				Blocks.GLASS_PANE, Blocks.LANTERN, Blocks.PACKED_MUD, 12, 10, 6, Feature.RECORDS));
		STYLES.put("the_lost", new Style(Blocks.WOOL.brown(), Blocks.SPRUCE_LOG, Blocks.COARSE_DIRT, Blocks.WOOL.brown(),
				Blocks.AIR, Blocks.LANTERN, Blocks.COARSE_DIRT, 14, 14, 4, Feature.CAMP));
		// Station 1, the Liminary Theatre.
		STYLES.put("masked_maidens", new Style(Blocks.RED_NETHER_BRICKS, Blocks.GOLD_BLOCK, Blocks.CARPET.red(), Blocks.NETHER_BRICKS,
				Blocks.STAINED_GLASS_PANE.red(), Blocks.SHROOMLIGHT, Blocks.SMOOTH_STONE, 12, 11, 8, Feature.STAGE));
	}

	/** Chunks (by zone) whose person may need spawning, once their entities are in. */
	private static final Map<String, Set<Long>> PENDING = new HashMap<>();

	private OrgCompounds() {
	}

	public static void register() {
		for (Map.Entry<String, Style> e : STYLES.entrySet()) Headquarters.registerZone(e.getKey(), new Compound(e.getValue()));
		ServerLifecycleEvents.SERVER_STARTED.register(server -> PENDING.clear());
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
			if (!Headquarters.is(level)) return;
			ChunkPos pos = chunk.getPos();
			for (String org : STYLES.keySet()) {
				BlockPos desk = deskOf(org);
				if (desk.getX() >> 4 == pos.getMinBlockX() >> 4 && desk.getZ() >> 4 == pos.getMinBlockZ() >> 4) {
					PENDING.computeIfAbsent(org, k -> new HashSet<>()).add(pos.pack());
				}
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(OrgCompounds::tick);
	}

	/** Where an organization's person stands, in the dimension's coordinates. */
	public static BlockPos deskOf(String org) {
		Style s = STYLES.get(org);
		BlockPos middle = Headquarters.zoneOf(org);
		BlockPos local = s.feature() == Feature.CAMP ? new BlockPos(2, GROUND + 1, 0) : new BlockPos(0, GROUND + 1, -s.halfDepth() + 2);
		return middle.offset(local);
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 9 || PENDING.isEmpty()) return;
		ServerLevel level = Headquarters.level(server);
		if (level == null) return;
		for (Iterator<Map.Entry<String, Set<Long>>> it = PENDING.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<String, Set<Long>> e = it.next();
			e.getValue().removeIf(packed -> {
				if (!level.areEntitiesLoaded(packed)) {
					ChunkPos at = ChunkPos.unpack(packed);
					return !level.hasChunk(at.getMinBlockX() >> 4, at.getMinBlockZ() >> 4);
				}
				ensurePerson(level, e.getKey());
				return true;
			});
			if (e.getValue().isEmpty()) it.remove();
		}
	}

	/** Puts the organization's person behind its counter, unless one is there already. */
	static void ensurePerson(ServerLevel level, String org) {
		BlockPos desk = deskOf(org);
		List<Entity> there = level.getEntities((Entity) null, new AABB(desk).inflate(8), e -> org.equals(Orgs.orgOf(e)));
		if (!there.isEmpty()) return;
		float yaw = STYLES.get(org).feature() == Feature.CAMP ? 90 : 0;
		Orgs.spawnPerson(level, desk.getX() + 0.5, desk.getY(), desk.getZ() + 0.5, yaw, org);
	}

	/** The plan of one compound, in the zone's own coordinates. */
	static final class Compound implements ZonePlan {
		private final Style s;
		private final int hw, hd, top;

		Compound(Style style) {
			this.s = style;
			this.hw = style.halfWidth();
			this.hd = style.halfDepth();
			this.top = GROUND + style.height() + 1;
		}

		@Override
		public int radius() {
			return RADIUS;
		}

		private boolean camp() {
			return s.feature() == Feature.CAMP;
		}

		/** Inside the hall's footprint, walls included. */
		private boolean inHall(int x, int z) {
			return !camp() && Math.abs(x) <= hw && Math.abs(z) <= hd;
		}

		/** Inside the feature that stands outside the hall (portico, tower, overhang), or the camp's tents. */
		private boolean inFeature(int x, int z) {
			return switch (s.feature()) {
				case PORTICO -> Math.abs(x) <= hw && z > hd && z <= hd + 4;
				case OVERHANG -> Math.abs(x) <= hw + 2 && z > hd && z <= hd + 3;
				case TOWER -> x >= hw + 1 && x <= hw + 5 && z >= -hd && z <= -hd + 4;
				case CAMP -> Math.abs(x) <= hw && Math.abs(z) <= hd;
				default -> false;
			};
		}

		private boolean onPath(int x, int z) {
			int from = camp() ? 0 : hd + 1;
			return Math.abs(x) <= 1 && z >= from && z <= hd + 12;
		}

		@Override
		public BlockState block(long seed, int x, int y, int z) {
			if (y == 0) return Blocks.BEDROCK.defaultBlockState();
			if (y < GROUND - 3) return Blocks.STONE.defaultBlockState();
			if (y < GROUND) return Blocks.DIRT.defaultBlockState();
			if (y == GROUND) {
				if (inHall(x, z)) return s.floor().defaultBlockState();
				if (onPath(x, z) || (inFeature(x, z) && s.feature() != Feature.CAMP)) return s.path().defaultBlockState();
				return Blocks.GRASS_BLOCK.defaultBlockState();
			}
			if (camp()) return camp(x, y, z);
			if (inHall(x, z)) return hall(x, y, z);
			return outside(x, y, z);
		}

		private static final BlockState AIR = Blocks.AIR.defaultBlockState();

		private BlockState hall(int x, int y, int z) {
			int h = y - GROUND;
			boolean edgeX = Math.abs(x) == hw, edgeZ = Math.abs(z) == hd;
			if (y == top) return s.roof().defaultBlockState();
			if (y > top) return AIR;
			if (edgeX || edgeZ) {
				// The door: three wide, three high, in the middle of the south wall.
				if (z == hd && Math.abs(x) <= 1 && h <= 3) return AIR;
				if (edgeX && edgeZ) return s.accent().defaultBlockState();
				if (h == s.height()) return s.accent().defaultBlockState();
				int along = edgeX ? z : x;
				if (s.feature() == Feature.VAULT_DOORS && edgeX && h <= 3 && Math.floorMod(along, 6) <= 2 && Math.abs(along) < hd - 1) {
					// The Trader's Vault: garage-style storage rooms behind roller doors.
					return h == 3 ? s.accent().defaultBlockState() : Blocks.IRON_BLOCK.defaultBlockState();
				}
				if (s.feature() == Feature.UNFINISHED && x == hw && h >= 3 && Math.floorMod(z * 7 + h * 3, 5) < 2) return AIR;
				if (s.window() != Blocks.AIR && (h == 2 || h == 3 || (s.height() >= 8 && (h == 5 || h == 6))) && Math.floorMod(along, 4) == 2
						&& Math.abs(along) < (edgeX ? hd : hw) - 1) {
					return paneFacing(s.window(), edgeX);
				}
				return s.wall().defaultBlockState();
			}
			// Inside: lights in the ceiling, the counter, the pad and the feature.
			if (h == s.height()) {
				return Math.floorMod(x, 4) == 0 && Math.floorMod(z, 4) == 0 ? s.light().defaultBlockState() : s.roof().defaultBlockState();
			}
			if (h == 1 && z == -hd + 3 && Math.abs(x) <= 3) return s.accent().defaultBlockState();
			if (h == 1 && x == 0 && z == 2) return MegBlocks.TRANSPORT_PAD.defaultBlockState();
			// Two beds inside the door, where one settles (core.trip.Trips.HOME_ORG, 2026-12-01).
			if (h == 1 && z == hd - 1 && (Math.abs(x) == 4 || Math.abs(x) == 5)) {
				return bed(x > 0 ? Direction.WEST : Direction.EAST, Math.abs(x) == 4);
			}
			return interior(x, h, z);
		}

		private BlockState interior(int x, int h, int z) {
			switch (s.feature()) {
				case RECORDS -> {
					// Shelves along both long walls and two free-standing rows.
					if (h <= 3 && (Math.abs(x) == hw - 1 || (Math.abs(x) == hw - 4 && z > -hd + 4 && z < hd - 3 && Math.floorMod(z, 6) != 0))) {
						return Blocks.BOOKSHELF.defaultBlockState();
					}
					if (h == 1 && x == 0 && z == -hd + 5) return Blocks.LECTERN.defaultBlockState();
				}
				case FORGE -> {
					if (x == -hw + 1 && h == 1) {
						int k = Math.floorMod(z, 4);
						if (k == 0) return Blocks.BLAST_FURNACE.defaultBlockState();
						if (k == 2) return Blocks.ANVIL.defaultBlockState();
					}
					if (x == -hw + 2 && z == 0 && h == 1) return Blocks.SMITHING_TABLE.defaultBlockState();
				}
				case STAGE -> {
					// The stage is the counter's end of the hall, a step up; seats face it.
					if (h == 1 && z <= -hd + 4 && z > -hd + 3) return Blocks.DARK_OAK_PLANKS.defaultBlockState();
					if (h == 1 && z >= -hd + 7 && z <= hd - 3 && Math.abs(x) >= 2 && Math.abs(x) <= hw - 2 && Math.floorMod(z, 2) == 0) {
						return Blocks.RED_NETHER_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
					}
				}
				case ALTAR -> {
					if (h == 1 && Math.abs(x) <= 1 && z == -hd + 1) return Blocks.LAPIS_BLOCK.defaultBlockState();
					if (h == 2 && x == 0 && z == -hd + 1) return Blocks.CANDLE.defaultBlockState();
				}
				default -> {
				}
			}
			return AIR;
		}

		private BlockState outside(int x, int y, int z) {
			int h = y - GROUND;
			switch (s.feature()) {
				case PORTICO -> {
					if (!inFeature(x, z)) return AIR;
					if (h == 1 && z <= hd + 2) return s.floor() == Blocks.DARK_OAK_PLANKS ? s.wall().defaultBlockState() : s.floor().defaultBlockState();
					boolean column = z == hd + 3 && Math.floorMod(x, 3) == 0 && Math.abs(x) >= 2 && h <= s.height();
					if (column) return s.accent().defaultBlockState();
					if (y == top || (y == top + 1 && Math.abs(x) <= hw - (z - hd) * 2)) return s.roof().defaultBlockState();
					return AIR;
				}
				case OVERHANG -> {
					if (!inFeature(x, z)) return AIR;
					if (y == top || y == top - 1) return s.accent().defaultBlockState();
					if (Math.abs(x) == hw + 2 && z == hd + 3 && h < s.height()) return s.accent().defaultBlockState();
					return AIR;
				}
				case TOWER -> {
					if (!inFeature(x, z)) return AIR;
					int tx = x - (hw + 3), tz = z - (-hd + 2);
					boolean edge = Math.abs(tx) == 2 || Math.abs(tz) == 2;
					int towerTop = top + 8;
					if (y > towerTop + 1) return AIR;
					if (y == towerTop + 1) return edge && Math.floorMod(tx + tz, 2) == 0 ? s.wall().defaultBlockState() : AIR;
					if (y == towerTop) return tx == 0 && tz == 0 ? s.light().defaultBlockState() : s.roof().defaultBlockState();
					if (!edge) return h <= 0 ? s.floor().defaultBlockState() : AIR;
					if (h >= s.height() + 3 && Math.abs(tx) + Math.abs(tz) == 2) return Blocks.IRON_BARS.defaultBlockState();
					return s.wall().defaultBlockState();
				}
				default -> {
					return AIR;
				}
			}
		}

		/** The Lost camp where they arrive: tents in a ring round a fire, a pad by it. */
		private BlockState camp(int x, int y, int z) {
			int h = y - GROUND;
			if (h == 1 && x == 0 && z == 0) return Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true);
			if (h == 1 && x == 0 && z == 3) return MegBlocks.TRANSPORT_PAD.defaultBlockState();
			if (h == 1 && Math.abs(x) == 9 && (z == 5 || z == 6)) return bed(Direction.NORTH, z == 5);
			for (int[] t : TENTS) {
				int dx = x - t[0], dz = z - t[1];
				int ax = Math.abs(dx), az = Math.abs(dz);
				if (ax > 2 || az > 2 || h < 1 || h > 3) continue;
				// A ridge tent: open at the end that faces the fire.
				int width = 3 - h; // 2 at the bottom, 0 at the ridge
				if (ax != width) return h == 3 && ax == 0 ? s.accent().defaultBlockState() : AIR;
				return s.wall().defaultBlockState();
			}
			if (h == 1 && Math.abs(x) == 3 && Math.abs(z) == 3) return Blocks.LANTERN.defaultBlockState();
			return AIR;
		}

		private static final int[][] TENTS = {{-8, -7}, {8, -7}, {-9, 6}, {9, 6}, {0, -11}};

		/** One half of a bed facing {@code facing} (from its foot to its head). */
		private static BlockState bed(Direction facing, boolean head) {
			return Blocks.BED.white().defaultBlockState().setValue(BedBlock.FACING, facing)
					.setValue(BedBlock.PART, head ? BedPart.HEAD : BedPart.FOOT);
		}

		private static BlockState paneFacing(Block window, boolean alongZ) {
			BlockState state = window.defaultBlockState();
			if (window instanceof net.minecraft.world.level.block.IronBarsBlock) {
				Direction a = alongZ ? Direction.NORTH : Direction.EAST, b = a.getOpposite();
				state = state.setValue(net.minecraft.world.level.block.CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(a), true)
						.setValue(net.minecraft.world.level.block.CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(b), true);
			}
			return state;
		}

		@Override
		public int top(int x, int z) {
			if (s.feature() == Feature.TOWER && inFeature(x, z)) return top + 10;
			if (inHall(x, z) || inFeature(x, z)) return top + 2;
			return GROUND;
		}

		@Override
		public int baseHeight(long seed, int x, int z, boolean withWater) {
			for (int y = top(x, z); y > GROUND; y--) {
				if (!block(seed, x, y, z).isAir()) return y + 1;
			}
			return GROUND + 1;
		}

		@Override
		public Vec3 arrival() {
			return new Vec3(0.5, GROUND + 1, hd + 9.5);
		}

		@Override
		public float arrivalYaw() {
			return 180;
		}

		@Override
		public boolean fixed(int x, int y, int z) {
			if (y <= GROUND && (inHall(x, z) || onPath(x, z) || inFeature(x, z))) return true;
			if (inHall(x, z)) return y <= top;
			if (inFeature(x, z)) return y <= top(x, z);
			return false;
		}

		@Override
		public boolean answersClicks(Block block) {
			return block == MegBlocks.TRANSPORT_PAD || block == Blocks.LECTERN || block == Blocks.ANVIL || block == Blocks.SMITHING_TABLE
					|| block == Blocks.BLAST_FURNACE || block instanceof BedBlock;
		}

		@Override
		public boolean decorate(int x0, int z0, int x1, int z1) {
			// Only where the whole area is clear of the hall, its feature, the path and the arrival.
			int reach = Math.max(hw, hd) + 16;
			return x0 > reach || x1 < -reach || z0 > reach || z1 < -reach;
		}

		@Override
		public boolean animals(int x, int z) {
			return Math.abs(x) > hw + 20 || Math.abs(z) > hd + 20;
		}
	}
}
