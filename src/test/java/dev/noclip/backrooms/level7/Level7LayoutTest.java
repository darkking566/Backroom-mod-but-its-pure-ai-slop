package dev.noclip.backrooms.level7;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import dev.noclip.backrooms.props.BigPropBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** B02 skeleton of Level 7: dynamic dimension resources, height bands, start shelf and drop, entrance house. */
class Level7LayoutTest {
	private static final long[] SEEDS = {0L, 1L, -7L, 0x5EEDL, Long.MAX_VALUE};

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void dynamicDimensionResourcesAre192High() throws Exception {
		assertFalse(Files.exists(Path.of("src/main/resources/data/noclip_backrooms/dimension/level_7.json")),
				"Level 7 is a dynamic dimension; a static dimension/level_7.json is forbidden");
		JsonObject type = JsonParser.parseString(Files.readString(
				Path.of("src/main/resources/data/noclip_backrooms/dimension_type/level_7.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		assertEquals(Level7Layout.MIN_Y, type.get("min_y").getAsInt());
		assertEquals(Level7Layout.HEIGHT, type.get("height").getAsInt());
		assertEquals(Level7Layout.HEIGHT, type.get("logical_height").getAsInt());
		assertTrue(Files.exists(Path.of("src/main/resources/data/noclip_backrooms/worldgen/biome/level_7.json")));
	}

	@Test
	void bandsMatchThePlan() {
		assertEquals(Level7Layout.Band.SKY, Level7Layout.bandAt(128));
		assertEquals(Level7Layout.Band.DAYLIGHT, Level7Layout.bandAt(127));
		assertEquals(Level7Layout.Band.DAYLIGHT, Level7Layout.bandAt(96));
		assertEquals(Level7Layout.Band.TWILIGHT, Level7Layout.bandAt(95));
		assertEquals(Level7Layout.Band.TWILIGHT, Level7Layout.bandAt(-72));
		assertEquals(Level7Layout.Band.MIDNIGHT, Level7Layout.bandAt(-73));
		assertEquals(Level7Layout.Band.MIDNIGHT, Level7Layout.bandAt(-200));
		assertEquals(Level7Layout.Band.ABYSS, Level7Layout.bandAt(-201));
	}

	@Test
	void doorThresholdIsFiveAboveTheSea() {
		assertEquals(133, Level7Layout.SLAB_Y);
		assertEquals(5, Level7Layout.SLAB_Y - Level7Layout.SURFACE_Y);
	}

	@Test
	void startShelfIsShallowThenDropsNearVertically() {
		for (long seed : SEEDS) {
			int c = Level7Layout.HOUSE_CENTER;
			int shelf = Level7Layout.seabedY(seed, c, c);
			assertTrue(shelf >= 120 && shelf <= Level7Layout.SEA_TOP - 1, "shelf a few blocks deep, got " + shelf);
			// Along every compass direction the floor goes from the shelf to the deep within a handful of blocks.
			for (int[] dir : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int lastShelf = -1, firstDeep = -1;
				for (int r = 0; r < 70; r++) {
					int y = Level7Layout.seabedY(seed, c + dir[0] * r, c + dir[1] * r);
					if (y >= 118) lastShelf = r;
					// below the talus the apron falls on for 300 more blocks; the cliff itself is what must be sheer
					if (firstDeep < 0 && y < Level7Layout.TALUS_TOP + 18) firstDeep = r;
				}
				assertTrue(firstDeep > 0, "the deep must be reached");
				assertTrue(firstDeep - lastShelf <= Level7Layout.CLIFF_WIDTH + 1,
						"drop must be near-vertical: shelf ends at " + lastShelf + ", deep at " + firstDeep);
			}
		}
	}

	@Test
	void entranceHouseHasAFloorAWayOutAndAWayBack() {
		long seed = 42L;
		int c = Level7Layout.HOUSE_CENTER;
		int y = Level7Layout.SLAB_Y;
		assertFalse(Level7ChunkGenerator.blockAt(standIn(), seed, c, y, c).isAir(), "house floor");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, c, y + 1, c).isAir(), "standing room inside");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, c, y + 2, c).isAir());
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.DOOR_X, y + 1, Level7Layout.DOOR_Z).is(Blocks.BAMBOO_DOOR), "door, lower half");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.DOOR_X, y + 2, Level7Layout.DOOR_Z).is(Blocks.BAMBOO_DOOR), "door, upper half");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.DOOR_X - 1, y, Level7Layout.PORCH_MIN_Z).isAir(), "porch hole");
		var below = Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.DOOR_X - 1, Level7Layout.SEA_TOP, Level7Layout.PORCH_MIN_Z);
		assertTrue(below.is(Blocks.WATER) || below.equals(standIn().shaft()), "sea (or a waterlogged light shaft) right below the porch");
		for (int ly = Level7Layout.seabedY(seed, Level7Layout.LADDER_X, Level7Layout.LADDER_Z) + 1; ly <= y; ly++) {
			assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.LADDER_X, ly, Level7Layout.LADDER_Z).is(Blocks.LADDER),
					"rope ladder back up at y=" + ly);
		}
		// nothing hangs under the house but the rope ladder: the walls stop at its floor
		for (int ly = Level7Layout.SURFACE_Y; ly < y; ly++) {
			assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.HOUSE_MIN, ly, c).isAir(), "under the west wall at y=" + ly);
		}
		// it hangs from the threshold beside the door, and the column straight out of the door is open down to the sea
		assertFalse(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.LADDER_X, y, Level7Layout.DOOR_Z).isAir(), "rope tied to the floor");
		for (int ly = Level7Layout.SURFACE_Y; ly <= y; ly++) {
			assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.DOOR_X, ly, Level7Layout.PORCH_MIN_Z).isAir(), "plunge column at y=" + ly);
		}
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, c, Level7Layout.HOUSE_ROOF_Y - 1, c).is(Blocks.SEA_LANTERN), "tube hanging from the ceiling");
	}

	@Test
	void outsideTheStartRegionThereIsNothingAboveTheSea() {
		for (int y = Level7Layout.SURFACE_Y; y <= Level7Layout.MAX_Y; y += 7) {
			assertTrue(Level7ChunkGenerator.blockAt(standIn(), 9L, 500, y, 500).isAir());
		}
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), 9L, 500, Level7Layout.SEA_TOP, 500).is(Blocks.WATER));
	}

	/** Distinct vanilla stand-ins for the l7_ materials: unit tests cannot register blocks. */
	static Level7ChunkGenerator.Palette standIn() {
		return new Level7ChunkGenerator.Palette(Blocks.BASALT.defaultBlockState(), Blocks.TUFF.defaultBlockState(),
				Blocks.BLACKSTONE.defaultBlockState(), Blocks.MOSS_BLOCK.defaultBlockState(), Blocks.SMOOTH_STONE.defaultBlockState(),
				Blocks.HAY_BLOCK.defaultBlockState(), Blocks.SPONGE.defaultBlockState(), Blocks.POLISHED_ANDESITE.defaultBlockState(),
				Blocks.STONE.defaultBlockState(), Blocks.STRIPPED_OAK_LOG.defaultBlockState(), Blocks.GLASS.defaultBlockState(),
				Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, net.minecraft.core.Direction.SOUTH),
				(piece, facing, part, water) -> switch (piece) {
					case HOUSE_BOOKCASE -> Blocks.BOOKSHELF.defaultBlockState();
					case COFFEE_TABLE -> Blocks.OAK_SLAB.defaultBlockState();
					case HOUSE_CHAIR -> Blocks.OAK_STAIRS.defaultBlockState();
					case FLUORESCENT_LAMP -> Blocks.SEA_LANTERN.defaultBlockState();
					case HULL_PLATE -> Blocks.IRON_BLOCK.defaultBlockState();
					case RIVET_WALL -> Blocks.DEEPSLATE_TILES.defaultBlockState();
					case HULL_GRATE -> Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
					case METAL_BUNK_BED -> Blocks.DRIED_KELP_BLOCK.defaultBlockState();
					case FOLDING_CHAIR -> Blocks.ACACIA_STAIRS.defaultBlockState();
					case CABIN_BOOKSHELF -> Blocks.CHISELED_BOOKSHELF.defaultBlockState();
					case RICKETY_STAIRS -> Blocks.STONE_STAIRS.defaultBlockState();
					case HULL_HATCH -> Blocks.IRON_TRAPDOOR.defaultBlockState();
					case BROKEN_LAMP -> Blocks.REDSTONE_LAMP.defaultBlockState();
					case DRIFTWOOD_PILE -> Blocks.OAK_LOG.defaultBlockState();
					case SCRAP_PILE -> Blocks.ANVIL.defaultBlockState();
					case CAMPFIRE_ASH -> Blocks.CAMPFIRE.defaultBlockState();
					case STACKED_WARDROBE -> Blocks.BARREL.defaultBlockState();
					case TAR_BEDFRAME -> Blocks.SPRUCE_SLAB.defaultBlockState();
					case SIDEWAYS_BOAT -> Blocks.BIRCH_PLANKS.defaultBlockState();
					case GRAVITY_WATER -> Blocks.TINTED_GLASS.defaultBlockState();
					case GLITCH_SHARD -> Blocks.AMETHYST_CLUSTER.defaultBlockState();
					case BROKEN_SKIFF -> Blocks.JUNGLE_PLANKS.defaultBlockState();
					case WRECK_CRATE -> Blocks.COMPOSTER.defaultBlockState();
					case JAWED_SKULL -> Blocks.SKELETON_SKULL.defaultBlockState();
					case GIANT_RIBCAGE -> Blocks.BONE_BLOCK.defaultBlockState();
					case FINNED_LEG -> Blocks.BIRCH_FENCE.defaultBlockState();
					case FISH_SKULL -> Blocks.CALCITE.defaultBlockState();
					case FISH_SPINE -> Blocks.DIORITE.defaultBlockState();
					case FISH_TAIL -> Blocks.SMOOTH_QUARTZ.defaultBlockState();
					case TWISTED_I_BEAM -> Blocks.IRON_BARS.defaultBlockState();
					case ELECTRICAL_BOX -> Blocks.LODESTONE.defaultBlockState();
					case BONE_FRAGMENTS -> Blocks.SNOW.defaultBlockState();
					case CARPET_FIBER -> Blocks.MOSS_CARPET.defaultBlockState();
					case BUBBLE_VENT -> Blocks.MAGMA_BLOCK.defaultBlockState();
					case BURIED_TABLE -> Blocks.CRAFTING_TABLE.defaultBlockState();
					case BURIED_CHAIR -> Blocks.BIRCH_STAIRS.defaultBlockState();
					case RUSTED_CAR -> Blocks.RAW_IRON_BLOCK.defaultBlockState();
					case WARNING_BUOY -> Blocks.TARGET.defaultBlockState();
					case L8_CREVICE -> Blocks.CRYING_OBSIDIAN.defaultBlockState();
					case NOT_AN_EXIT_DOOR -> Blocks.OAK_DOOR.defaultBlockState();
					case RING_DOOR -> Blocks.SPRUCE_DOOR.defaultBlockState();
					case HOSPITAL_DOOR -> Blocks.IRON_DOOR.defaultBlockState();
					case MODERN_DOOR -> Blocks.BIRCH_DOOR.defaultBlockState();
					case FALSE_FLOOR -> Blocks.GILDED_BLACKSTONE.defaultBlockState();
					case ORANGE_HAZE -> Blocks.STRUCTURE_VOID.defaultBlockState();
					case FOG_CORE -> Blocks.BARRIER.defaultBlockState();
					case ARCH_GATE -> Blocks.LIGHT.defaultBlockState();
					case CAPTAIN_SAFE -> Blocks.GOLD_BLOCK.defaultBlockState();
					case DRAIN_VALVE -> Blocks.EMERALD_BLOCK.defaultBlockState();
					case HELM_WHEEL -> Blocks.LECTERN.defaultBlockState();
					case ENGINE_TELEGRAPH -> Blocks.BELL.defaultBlockState();
					case LIFEBOAT_DAVIT -> Blocks.IRON_CHAIN.defaultBlockState();
					case CRYSTAL_CHANDELIER -> Blocks.GLOWSTONE.defaultBlockState();
					case VELVET_CHAIR -> Blocks.CONCRETE.red().defaultBlockState();
					case SHIP_PIPE -> Blocks.CONCRETE.cyan().defaultBlockState();
					case SHIPPING_CONTAINER -> Blocks.CONCRETE.blue().defaultBlockState();
					case WRECKED_BUNK -> Blocks.CONCRETE.gray().defaultBlockState();
					case SHIP_CRATE -> Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.OPEN, true);
					case EMERGENCY_LIGHT -> Blocks.VERDANT_FROGLIGHT.defaultBlockState();
					case SHIP_LOG -> Blocks.CARPET.white().defaultBlockState();
					case HOLD_CAR -> Blocks.REDSTONE_BLOCK.defaultBlockState();
					case OFFICE_CABINET -> Blocks.FLETCHING_TABLE.defaultBlockState();
					case HOUSE_CHEST -> Blocks.TRAPPED_CHEST.defaultBlockState();
					case TOWER_LOCKER -> Blocks.SMITHING_TABLE.defaultBlockState();
					case REEF_CACHE -> Blocks.JUKEBOX.defaultBlockState();
					case SHIP_GLASS -> Blocks.ICE.defaultBlockState();
					case MODERN_GLASS -> Blocks.FROSTED_ICE.defaultBlockState();
					case MODERN_STUCCO -> Blocks.QUARTZ_BRICKS.defaultBlockState();
					case PINK_ARCH_STONE -> Blocks.CONCRETE.pink().defaultBlockState();
					case HOSPITAL_TILE -> Blocks.PRISMARINE.defaultBlockState();
					case VERDIGRIS_BRONZE -> Blocks.WARPED_PLANKS.defaultBlockState();
					case ENGINE_BLOCK -> Blocks.NETHERITE_BLOCK.defaultBlockState();
					case ENGINE_PISTON -> Blocks.BLAST_FURNACE.defaultBlockState();
					case SHIP_PHONOGRAPH -> Blocks.NOTE_BLOCK.defaultBlockState();
					case HULL_PORTHOLE -> Blocks.OBSERVER.defaultBlockState();
					case BIOLUM_BARNACLE -> Blocks.GLOW_LICHEN.defaultBlockState();
					case SHIP_STAIR -> Blocks.SPRUCE_STAIRS.defaultBlockState();
					case RUSTED_GIRDER -> Blocks.SCAFFOLDING.defaultBlockState();
					case BRONZE_STAIR -> Blocks.WARPED_STAIRS.defaultBlockState();
					case PINK_ARCH_STAIR -> Blocks.CHERRY_STAIRS.defaultBlockState();
					case HOUSE_SHINGLES -> Blocks.DEEPSLATE_BRICKS.defaultBlockState();
					case HOUSE_SHINGLE_STAIR -> Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState();
					case HOUSE_TRIM -> Blocks.PALE_OAK_PLANKS.defaultBlockState();
					case HOUSE_WINDOW -> Blocks.STAINED_GLASS.white().defaultBlockState();
					case HOUSE_DOOR -> Blocks.BAMBOO_DOOR.defaultBlockState();
				});
	}

	@Test
	void shelfIsLitteredAndDriftWreckageIsRare() {
		int tar = 0, carpet = 0, boulders = 0, wrecks = 0, regions = 0;
		var driftVariants = new java.util.HashSet<Integer>();
		var m = standIn();
		for (long seed : SEEDS) {
			for (int x = Level7Layout.HOUSE_CENTER - 25; x <= Level7Layout.HOUSE_CENTER + 25; x++) {
				for (int z = Level7Layout.HOUSE_CENTER - 25; z <= Level7Layout.HOUSE_CENTER + 25; z++) {
					int bed = Level7Layout.seabedY(seed, x, z);
					var top = Level7ChunkGenerator.blockAt(m, seed, x, bed, z);
					if (top.equals(m.tarRock())) tar++;
					if (top.equals(m.carpetScrap())) carpet++;
					if (Level7ChunkGenerator.blockAt(m, seed, x, bed + 1, z).equals(m.basalt())) boulders++;
				}
			}
			for (int rx = -4; rx <= 4; rx++) {
				for (int rz = -4; rz <= 4; rz++) {
					regions++;
					var w = Level7Layout.driftWreckage(seed, rx, rz);
					if (w == null) continue;
					wrecks++;
					driftVariants.add(Level7Layout.driftVariant(seed, rx, rz));
					for (var p : w) {
						var b = Level7ChunkGenerator.blockAt(m, seed, rx * Level7Layout.REGION_SIZE + p.x(), p.y(), rz * Level7Layout.REGION_SIZE + p.z());
						assertFalse(b.isAir() || b.is(Blocks.WATER), p.piece() + " missing in the wreckage");
					}
				}
			}
		}
		assertTrue(tar > 50 && carpet > 30 && boulders > 20, "shelf litter: tar " + tar + ", carpet " + carpet + ", boulders " + boulders);
		assertTrue(wrecks > 0 && wrecks < regions / 5, "wreckage only in a few regions: " + wrecks + " of " + regions);
		assertEquals(java.util.Set.of(0, 1, 2), driftVariants, "drift wreckage has all 3 variants");
	}

	@Test
	void twilightLedgesCarryBonesOnRock() {
		var m = standIn();
		int fish = 0, skeletons = 0, midnight = 0;
		var ledgeVariants = new java.util.EnumMap<Level7Layout.LedgeKind, java.util.Set<Integer>>(Level7Layout.LedgeKind.class);
		for (var k : Level7Layout.LedgeKind.values()) ledgeVariants.put(k, new java.util.HashSet<>());
		for (long seed : SEEDS) {
			var start = Level7Layout.boneLedge(seed, 0, 0);
			assertEquals(Level7Layout.LedgeKind.SKELETONS, start.kind(), "a skeleton ledge always lies south of the house");
			for (int rx = -4; rx <= 4; rx++) {
				for (int rz = -4; rz <= 4; rz++) {
					var l = Level7Layout.boneLedge(seed, rx, rz);
					if (l == null) continue;
					ledgeVariants.get(l.kind()).add(l.variant());
					if (l.kind() == Level7Layout.LedgeKind.FISH) fish++;
					if (l.kind() == Level7Layout.LedgeKind.SKELETONS) skeletons++;
					if (l.kind() == Level7Layout.LedgeKind.MIDNIGHT) midnight++;
					int ox = rx * Level7Layout.REGION_SIZE, oz = rz * Level7Layout.REGION_SIZE;
					boolean deep = l.kind() == Level7Layout.LedgeKind.MIDNIGHT;
					assertEquals(deep ? Level7Layout.Band.MIDNIGHT : Level7Layout.Band.TWILIGHT, Level7Layout.bandAt(l.top() + 1), "ledge top band");
					if (!deep) {
						assertTrue(Level7Layout.ledgeTop(seed, ox + l.x() + Level7Layout.LEDGE_FLAT + 8, oz + l.z()) < l.top() - 25, "steep flanks");
					}
					for (var p : Level7Layout.ledgeProps(l)) {
						for (int part = 0; part < p.piece().cells(); part++) {
							var c = BigPropBlock.cell(p.piece().width, p.piece().depth, new BlockPos(p.x(), p.y(), p.z()), p.facing(), part);
							var b = Level7ChunkGenerator.blockAt(m, seed, ox + c.getX(), c.getY(), oz + c.getZ());
							assertEquals(m.pieces().at(p.piece(), p.facing(), part), b, p.piece() + " cell " + part + " on the ledge");
							if (c.getY() == l.top() + 1) {
								assertEquals(m.tarRock(), Level7ChunkGenerator.blockAt(m, seed, ox + c.getX(), l.top(), oz + c.getZ()), p.piece() + " rests on rock");
							}
						}
					}
				}
			}
		}
		assertTrue(fish > 0 && midnight > 0 && skeletons > SEEDS.length, "all kinds: fish " + fish + ", skeletons " + skeletons + ", midnight " + midnight);
		for (var k : Level7Layout.LedgeKind.values()) {
			assertEquals(java.util.Set.of(0, 1, 2), ledgeVariants.get(k), k + " ledge has all 3 variants");
		}
	}

	@Test
	void everyExitHasItsCarrier() {
		var m = standIn();
		var kinds = java.util.EnumSet.noneOf(Level7Layout.ExitKind.class);
		var exitVariants = new java.util.EnumMap<Level7Layout.ExitKind, java.util.Set<Integer>>(Level7Layout.ExitKind.class);
		for (var k : Level7Layout.ExitKind.values()) exitVariants.put(k, new java.util.HashSet<>());
		for (long seed : SEEDS) {
			int c = Level7Layout.HOUSE_CENTER;
			assertTrue(Level7ChunkGenerator.blockAt(m, seed, Level7Layout.CHAMBER_MIN_X, Level7Layout.CAVE_WATERLINE + 1, c).is(Blocks.CRYING_OBSIDIAN),
					"the crevice on to Level 8 in the dry chamber");
			assertTrue(Level7ChunkGenerator.blockAt(m, seed, Level7Layout.CHAMBER_MIN_X + 1, Level7Layout.CAVE_WATERLINE + 1, c).isAir(),
					"room to stand in front of it");
			int rx = -Level7Layout.REGION_SIZE + Level7Layout.RING_X, rz = Level7Layout.RING_Z;
			assertEquals(Level7Layout.RING_FLOOR, Level7Layout.ringFloor(rx, rz));
			assertTrue(Level7ChunkGenerator.blockAt(m, seed, rx, Level7Layout.RING_FLOOR + 3, rz).is(Blocks.SPRUCE_DOOR), "the door on the ring's platform");
			assertTrue(c - rx >= 140 && c - rx <= 160, "the ring lies about 150 west of the house");
			for (int x = -12; x <= 12; x++) {
				for (int z = -12; z <= 12; z++) {
					var site = Level7Layout.exitSite(seed, x, z);
					if (site == null) continue;
					kinds.add(site.kind());
					exitVariants.get(site.kind()).add(site.variant());
					int wx = x * Level7Layout.REGION_SIZE + site.x(), wz = z * Level7Layout.REGION_SIZE + site.z();
					var at = switch (site.kind()) {
						case NOT_AN_EXIT_DOOR -> Level7ChunkGenerator.blockAt(m, seed, wx, site.y(), wz);
						case RUSTED_CAR -> Level7ChunkGenerator.blockAt(m, seed, wx - 1, site.y(), wz);
						case HOSPITAL -> Level7ChunkGenerator.blockAt(m, seed, wx, site.y() + 1, wz + 7);
						case MODERN_HOUSE -> Level7ChunkGenerator.blockAt(m, seed, wx, Level7Layout.SEA_TOP + 2, wz + 4);
						case PINK_ARCH -> Level7ChunkGenerator.blockAt(m, seed, wx, Level7Layout.SURFACE_Y, wz);
						case ORANGE_FOG -> Level7ChunkGenerator.blockAt(m, seed, wx, Level7Layout.SURFACE_Y, wz);
						case FALSE_FLOOR -> Level7ChunkGenerator.blockAt(m, seed, wx, Level7Layout.seabedY(seed, wx, wz), wz);
					};
					var want = switch (site.kind()) {
						case NOT_AN_EXIT_DOOR -> Blocks.OAK_DOOR;
						case RUSTED_CAR -> Blocks.RAW_IRON_BLOCK;
						case HOSPITAL -> Blocks.IRON_DOOR;
						case MODERN_HOUSE -> Blocks.BIRCH_DOOR;
						case PINK_ARCH -> Blocks.LIGHT;
						case ORANGE_FOG -> Blocks.BARRIER;
						case FALSE_FLOOR -> Blocks.GILDED_BLACKSTONE;
					};
					assertTrue(at.is(want), site.kind() + " at " + wx + "," + wz + " has " + at);
				}
			}
		}
		assertEquals(java.util.EnumSet.allOf(Level7Layout.ExitKind.class), kinds, "every far-sea exit appears somewhere");
		for (var k : Level7Layout.ExitKind.values()) {
			assertEquals(java.util.Set.of(0, 1, 2), exitVariants.get(k), k + " exit has all 3 variants");
		}
	}

	@Test
	void seamountApronLevel8CaveAndAbyssFloor() {
		var m = standIn();
		int heaps = 0, vents = 0, bones = 0;
		var abyssVariants = new java.util.HashSet<Integer>();
		for (long seed : SEEDS) {
			// the apron flares from the cliff foot in the midnight band to the deep floor
			int c = Level7Layout.HOUSE_CENTER;
			boolean midnightApron = false;
			for (int r = 30; r < 80; r++) {
				int y = Level7Layout.seabedY(seed, c, c - r);
				if (Level7Layout.bandAt(y) == Level7Layout.Band.MIDNIGHT) midnightApron = true;
			}
			assertTrue(midnightApron, "the mountain's apron lies in the midnight band");
			// the cave: a water-filled tunnel, a chamber with dry air and dripstone over its pool
			int pool = 0, air = 0, spikes = 0, mouthTar = 0;
			for (int lx = Level7Layout.CHAMBER_MIN_X; lx <= Level7Layout.TUNNEL_END_X; lx++) {
				for (int lz = c - 7; lz <= c + 7; lz++) {
					for (int y = 22; y <= Level7Layout.CHAMBER_MAX_Y; y++) {
						var b = Level7ChunkGenerator.blockAt(m, seed, lx, y, lz);
						if (!Level7Layout.inLevel8Cave(lx, y, lz)) {
							if (Level7Layout.inCaveMouth(lx) && Level7Layout.inLevel8Cave(lx, y + 1, lz) && b.equals(m.carpetScrap())) mouthTar++;
							continue;
						}
						if (y <= Level7Layout.CAVE_WATERLINE) {
							assertTrue(b.is(Blocks.WATER), "cave below the waterline is water: " + b);
							pool++;
						} else if (b.isAir()) air++;
						else if (b.is(Blocks.POINTED_DRIPSTONE)) spikes++;
					}
				}
			}
			assertTrue(pool > 400 && air > 150 && spikes > 10 && mouthTar > 3,
					"cave: pool " + pool + ", air " + air + ", dripstone " + spikes + ", carpet at the mouth " + mouthTar);
			for (int x = 160; x < 640; x += 2) {
				for (int z = 160; z < 640; z += 2) {
					if (Level7Layout.abyssHeap(seed, x, z) > 5) heaps++;
					int bed = Level7Layout.seabedY(seed, x, z);
					if (Level7ChunkGenerator.blockAt(m, seed, x, bed, z).is(Blocks.MAGMA_BLOCK)) vents++;
				}
			}
			for (int rx = 1; rx < 5; rx++) {
				for (int rz = 1; rz < 5; rz++) {
					var list = Level7Layout.abyssBones(seed, rx, rz);
					if (!list.isEmpty()) abyssVariants.add(Level7Layout.abyssBonesVariant(seed, rx, rz));
					for (var p : list) {
						bones++;
						var b = Level7ChunkGenerator.blockAt(m, seed, rx * Level7Layout.REGION_SIZE + p.x(), p.y(), rz * Level7Layout.REGION_SIZE + p.z());
						assertEquals(m.pieces().at(p.piece(), p.facing(), 0), b, p.piece() + " half-sunk in the abyss");
					}
				}
			}
		}
		assertTrue(heaps > 100 && vents > 20 && bones > 0, "abyss: heaps " + heaps + ", vents " + vents + ", bones " + bones);
		assertEquals(java.util.Set.of(0, 1, 2), abyssVariants, "abyss bones has all 3 variants");
	}

	@Test
	void gravityZonesStandAWallHangAMirrorSeaAndHideASeam() {
		int zones = 0;
		var gravityVariants = new java.util.HashSet<Integer>();
		for (long seed : SEEDS) {
			for (int rx = -6; rx <= 6; rx++) {
				for (int rz = -6; rz <= 6; rz++) {
					var g = Level7Layout.gravityZone(seed, rx, rz);
					if (g == null) continue;
					zones++;
					gravityVariants.add(g.variant());
					assertTrue(Math.abs(rx) + Math.abs(rz) >= 2, "far out at sea");
					assertNull(Level7Layout.island(seed, rx, rz), "no island under an anomaly");
					assertTrue(g.width() >= 30 && g.width() <= 60 && g.height() >= 24 && g.height() <= 40 && g.mirrorSpan() >= 40 && g.mirrorSpan() <= 80);
					int ox = rx * Level7Layout.REGION_SIZE, oz = rz * Level7Layout.REGION_SIZE;
					int wx = ox + g.wallX(), wz = oz + g.wallZ();
					var wall = Level7ChunkGenerator.blockAt(standIn(), seed, wx, Level7Layout.SURFACE_Y + 10, wz);
					assertTrue(wall.is(Blocks.TINTED_GLASS), "standing water wall: " + wall);
					assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, wx, Level7Layout.MIRROR_Y, wz).is(Blocks.TINTED_GLASS), "mirrored sea overhead");
					assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, wx, Level7Layout.MIRROR_Y - 1, wz).isAir(), "open air under the mirror");
					assertEquals(Direction.UP, Level7Layout.gravityPull(seed, wx, Level7Layout.MIRROR_Y, wz), "the mirror sea falls upward");
					var pull = Level7Layout.gravityPull(seed, wx, Level7Layout.SURFACE_Y + 3, wz);
					assertTrue(pull != null && pull.getAxis().isHorizontal(), "the wall falls sideways into itself");
					int shards = 0, voids = 0;
					for (int x = -12; x <= 12; x++) {
						for (int z = -12; z <= 12; z++) {
							for (int y = Level7Layout.SEAM_MIN_Y; y <= Level7Layout.SEA_TOP; y += 3) {
								int px = ox + g.seamX() + x, pz = oz + g.seamZ() + z;
								if (y <= Level7Layout.seabedY(seed, px, pz)) continue;
								var b = Level7ChunkGenerator.blockAt(standIn(), seed, px, y, pz);
								if (b.is(Blocks.AMETHYST_CLUSTER)) shards++;
								if (b.isAir()) voids++;
							}
						}
					}
					assertTrue(shards > 20 && voids == 0, "seam: a sheet of shards and no dry pockets: " + shards + " shards, " + voids + " voids");
					var streams = Level7Layout.risingStreams(g);
					assertTrue(streams.size() >= 2, "water falling upward into the mirror");
					for (int[] st : streams) {
						for (int y : new int[] {Level7Layout.SURFACE_Y, (Level7Layout.SURFACE_Y + Level7Layout.MIRROR_Y) / 2, Level7Layout.MIRROR_Y - 1}) {
							assertEquals(Direction.UP, Level7Layout.gravityPull(seed, ox + st[0] + 1, y, oz + st[1]), "rising stream at y=" + y);
						}
					}
					for (var boat : Level7Layout.sidewaysBoats(g)) {
						assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, ox + boat.x(), boat.y(), oz + boat.z()).is(Blocks.BIRCH_PLANKS), "sideways boat");
					}
				}
			}
		}
		assertTrue(zones >= SEEDS.length * 20, "about one far region in five: " + zones);
		assertEquals(java.util.Set.of(0, 1, 2), gravityVariants, "gravity zone has all 3 variants");
		var v = Level7GravityWaterBlock.nudge(new net.minecraft.world.phys.Vec3(0, -0.5, 0), Direction.NORTH);
		assertTrue(v.y > -0.5 && v.z < 0, "drag, lift and the pull: " + v);
	}

	@Test
	void islandsAreFewOfFourKindsAndEverythingOnThemStands() {
		var m = standIn();
		var caches = java.util.Map.of(Level7Layout.IslandKind.REEF, Level7Layout.Piece.REEF_CACHE,
				Level7Layout.IslandKind.CEILING, Level7Layout.Piece.OFFICE_CABINET,
				Level7Layout.IslandKind.SUNKEN_HOUSE, Level7Layout.Piece.HOUSE_CHEST,
				Level7Layout.IslandKind.RUST_TOWER, Level7Layout.Piece.TOWER_LOCKER);
		var kinds = java.util.EnumSet.noneOf(Level7Layout.IslandKind.class);
		var kindVariants = new java.util.EnumMap<Level7Layout.IslandKind, java.util.Set<Integer>>(Level7Layout.IslandKind.class);
		for (var k : Level7Layout.IslandKind.values()) kindVariants.put(k, new java.util.HashSet<>());
		int islands = 0, regions = 0;
		for (long seed : SEEDS) {
			for (int rx = -6; rx <= 6; rx++) {
				for (int rz = -6; rz <= 6; rz++) {
					regions++;
					var is = Level7Layout.island(seed, rx, rz);
					if (is == null) continue;
					islands++;
					kinds.add(is.kind());
					kindVariants.get(is.kind()).add(Level7Islands.variant(is));
					int x0 = rx * Level7Layout.REGION_SIZE, z0 = rz * Level7Layout.REGION_SIZE;
					var pieces = Level7Layout.islandPieces(seed, is);
					assertEquals(1, pieces.stream().filter(p -> p.piece() == caches.get(is.kind())).count(), is.kind() + " has its own cache");
					assertTrue(pieces.size() >= 3, is.kind() + " has furniture or litter round its cache");
					for (var p : pieces) {
						for (int part = 0; part < p.piece().cells(); part++) {
							var c = BigPropBlock.cell(p.piece().width, p.piece().depth, new BlockPos(p.x(), p.y(), p.z()), p.facing(), part);
							var at = Level7ChunkGenerator.blockAt(m, seed, x0 + c.getX(), c.getY(), z0 + c.getZ());
							assertEquals(m.pieces().at(p.piece(), p.facing(), part), at, is.kind() + " " + p.piece() + " part " + part + " at " + c);
						}
						var under = Level7ChunkGenerator.blockAt(m, seed, x0 + p.x(), p.y() - 1, z0 + p.z());
						assertFalse(under.isAir() || under.is(Blocks.WATER), is.kind() + " " + p.piece() + " floats over " + under);
					}
					int[] lamp = Level7Islands.lamp(is);
					if (lamp != null) {
						var at = Level7ChunkGenerator.blockAt(m, seed, x0 + lamp[0], lamp[1], z0 + lamp[2]);
						assertEquals(m.pieces().at(Level7Layout.Piece.EMERGENCY_LIGHT, net.minecraft.core.Direction.from2DDataValue(lamp[3]), lamp[4]), at,
								is.kind() + " lamp");
						var wall = net.minecraft.core.Direction.from2DDataValue(lamp[3]).getOpposite();
						var behind = Level7ChunkGenerator.blockAt(m, seed, x0 + lamp[0] + wall.getStepX(), lamp[1], z0 + lamp[2] + wall.getStepZ());
						assertFalse(behind.isAir() || behind.is(Blocks.WATER), is.kind() + " lamp hangs on nothing");
					}
					if (is.kind() == Level7Layout.IslandKind.REEF) {
						var cache = pieces.get(0);
						assertTrue(Level7ChunkGenerator.blockAt(m, seed, x0 + cache.x(), cache.y() + 1, z0 + cache.z()).isAir(), "the grotto has headroom");
					}
				}
			}
		}
		assertEquals(java.util.EnumSet.allOf(Level7Layout.IslandKind.class), kinds, "all four kinds turn up");
		for (var k : Level7Layout.IslandKind.values()) {
			assertEquals(java.util.Set.of(0, 1, 2), kindVariants.get(k), k + " has all 3 variants");
		}
		assertTrue(islands > regions * 0.08 && islands < regions * 0.25, "about one region in seven: " + islands + " of " + regions);
	}

	@Test
	void metalCabinFloatsWithAColdPoolAndAHatch() {
		long seed = 7L;
		int fy = Level7Layout.CABIN_FLOOR_Y;
		int cx = Level7Layout.CABIN_MIN_X + 3;
		int cz = Level7Layout.HOUSE_CENTER;
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, cx, fy, cz).is(Blocks.CHISELED_STONE_BRICKS), "grate floor at the sea top");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, cx, fy + 1, cz).is(Blocks.WATER), "knee-deep pool");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, cx, fy + 2, cz).isAir(), "headroom above the pool");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.CABIN_MIN_X, fy - 1, cz).is(Blocks.IRON_BLOCK), "hull skirt in the sea");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.HATCH_X, Level7Layout.CABIN_ROOF_Y, Level7Layout.HATCH_Z)
				.is(Blocks.IRON_TRAPDOOR), "roof hatch");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.HATCH_X, fy + 2, Level7Layout.HATCH_Z).is(Blocks.STONE_STAIRS),
				"top stair right under the hatch");
		double[] a = Level7Layout.cabinArrival();
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, (int) Math.floor(a[0]), (int) a[1], (int) Math.floor(a[2])).isAir(),
				"arrivals stand on the top stair");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, cx, Level7Layout.CABIN_ROOF_Y + 1, cz).isAir(), "open sky over the roof");
		assertTrue(Level7HatchBlock.quiet(Level7HatchBlock.QUIET_STRENGTH) && !Level7HatchBlock.quiet(0));
		// a swimmer can climb out: a ladder from below the waterline to the roof edge
		for (int y = Level7Layout.SEA_TOP - 1; y <= Level7Layout.CABIN_ROOF_Y; y++) {
			assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.CABIN_LADDER_X, y, Level7Layout.CABIN_LADDER_Z).is(Blocks.LADDER),
					"cabin ladder at y=" + y);
		}
	}

	@Test
	void bookcaseReadingDependsOnMindAndSanity() {
		assertEquals(2, Level7BookcaseBlock.reading(10, 0.1F, 1), "a failing mind reads the repeating word");
		assertEquals(1, Level7BookcaseBlock.reading(Level7BookcaseBlock.SHARP_MIND, 0.9F, 1), "a sharp one finds the notes");
		assertEquals(0, Level7BookcaseBlock.reading(0, 0.9F, 1), "otherwise solid paper");
		assertEquals(1, Level7BookcaseBlock.reading(0, 0.9F, 4), "now and then anyone finds them");
	}

	@Test
	void houseIsFurnishedAndTheWalkToTheDoorIsClear() {
		long seed = 0x5EEDL;
		int y = Level7Layout.SLAB_Y + 1;
		int c = Level7Layout.HOUSE_CENTER;
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.HOUSE_MIN + 1, y + 1, c).is(Blocks.BOOKSHELF),
				"bookcase two high on the west (left) wall");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, c + 2, y, c).is(Blocks.OAK_SLAB), "coffee table, two wide");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, c + 1, y, c + 1).is(Blocks.OAK_STAIRS), "chair at the table");
		for (int z = c; z < Level7Layout.DOOR_Z; z++) {
			assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.DOOR_X, y, z).isAir(), "walk to the door at z=" + z);
		}
		int cells = 0;
		for (var p : Level7Layout.HOUSE_PIECES) cells += p.piece().cells();
		assertEquals(4 + 2 + 1 + 1, cells);
	}

	@Test
	void terrainAndHouseUseTheLevel7Materials() {
		var m = standIn();
		var palette = java.util.List.of(m.basalt(), m.tideRock(), m.tarRock(), m.carpetScrap(), m.slab(), m.carpet(), m.puddle(),
				m.wall(), m.roof(), m.beam());
		java.util.Set<net.minecraft.world.level.block.state.BlockState> seen = new java.util.HashSet<>();
		for (long seed : SEEDS) {
			for (int x = -40; x < 200; x += 3) {
				for (int z = -40; z < 200; z += 5) {
					int top = Level7Layout.seabedY(seed, x, z);
					for (int y = 1; y <= top; y++) {
						var state = Level7ChunkGenerator.blockAt(m, seed, x, y, z);
						if (state.is(Blocks.LADDER)) continue; // the rope ladder's stand-in
						// B14 the Level 8 cave's water, air and dripstone, the abyss vents and half-sunk bones
						if (state.is(Blocks.WATER) || state.isAir() || state.is(Blocks.POINTED_DRIPSTONE) || state.is(Blocks.DRIPSTONE_BLOCK)
								|| state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.BONE_BLOCK) || state.is(Blocks.BIRCH_FENCE)
								|| state.is(Blocks.SKELETON_SKULL) || state.is(Blocks.CRYING_OBSIDIAN) || state.is(Blocks.GILDED_BLACKSTONE)) continue;
						assertTrue(palette.contains(state), "not an l7_ material: " + state + " at " + x + "," + y + "," + z);
						seen.add(state);
					}
				}
			}
		}
		for (var b : java.util.List.of(m.basalt(), m.tideRock(), m.tarRock(), m.carpetScrap())) {
			assertTrue(seen.contains(b), "terrain never uses " + b);
		}
		int c = Level7Layout.HOUSE_CENTER;
		assertEquals(m.carpet(), Level7ChunkGenerator.blockAt(m, 0L, c + 1, Level7Layout.SLAB_Y, c + 1), "house floor");
		assertEquals(m.puddle(), Level7ChunkGenerator.blockAt(m, 0L, Level7Layout.DOOR_X, Level7Layout.SLAB_Y, Level7Layout.DOOR_Z - 1), "puddle by the door");
		assertEquals(m.wall(), Level7ChunkGenerator.blockAt(m, 0L, Level7Layout.HOUSE_MIN, Level7Layout.SLAB_Y + 1, c));
		assertEquals(m.roof(), Level7ChunkGenerator.blockAt(m, 0L, c + 1, Level7Layout.HOUSE_ROOF_Y, c + 2));
		assertEquals(m.beam(), Level7ChunkGenerator.blockAt(m, 0L, c + 1, Level7Layout.HOUSE_ROOF_Y, c));
		// 2026-12-08 the shell: a gable roof over the ceiling, a board sill round the floor, windows, the door
		assertTrue(Level7ChunkGenerator.blockAt(m, 0L, c, Level7Layout.HOUSE_RIDGE_Y, c).is(Blocks.DEEPSLATE_BRICKS), "ridge");
		assertTrue(Level7ChunkGenerator.blockAt(m, 0L, c - 5, Level7Layout.HOUSE_ROOF_Y, c + 5).is(Blocks.DEEPSLATE_BRICK_STAIRS), "eave corner");
		assertTrue(Level7ChunkGenerator.blockAt(m, 0L, c + 3, Level7Layout.HOUSE_RIDGE_Y - 2, c - 2).is(Blocks.DEEPSLATE_BRICK_STAIRS), "north slope");
		assertTrue(Level7ChunkGenerator.blockAt(m, 0L, c + 3, Level7Layout.HOUSE_RIDGE_Y - 1, c - 2).isAir(), "nothing on the slope");
		assertTrue(Level7ChunkGenerator.blockAt(m, 0L, c - 4, Level7Layout.HOUSE_RIDGE_Y - 1, c).is(Blocks.PALE_OAK_PLANKS), "gable end");
		assertTrue(Level7ChunkGenerator.blockAt(m, 0L, c, Level7Layout.HOUSE_RIDGE_Y - 1, c).isAir(), "attic");
		assertTrue(Level7ChunkGenerator.blockAt(m, 0L, c - 6, Level7Layout.HOUSE_ROOF_Y, c).isAir(), "no roof past the eaves");
		assertTrue(Level7ChunkGenerator.blockAt(m, 0L, c + 4, Level7Layout.SLAB_Y, c).is(Blocks.PALE_OAK_PLANKS), "sill");
		assertEquals(m.wall(), Level7ChunkGenerator.blockAt(m, 0L, c + 4, Level7Layout.HOUSE_ROOF_Y, c), "wall top");
		int panes = 0;
		for (int x = Level7Layout.HOUSE_MIN; x <= Level7Layout.HOUSE_MAX; x++) {
			for (int z = Level7Layout.HOUSE_MIN; z <= Level7Layout.HOUSE_MAX; z++) {
				if (Level7ChunkGenerator.blockAt(m, 0L, x, Level7Layout.SLAB_Y + 2, z).is(Blocks.STAINED_GLASS.white())) panes++;
			}
		}
		assertEquals(12, panes, "window panes");
		for (int x = Level7Layout.HOUSE_MIN - 3; x <= Level7Layout.HOUSE_MAX + 3; x++) { // the house floats alone, no fragment round it
			for (int z = Level7Layout.HOUSE_MIN - 3; z <= Level7Layout.HOUSE_MAX + 3; z++) {
				if (x == Level7Layout.LADDER_X && z == Level7Layout.LADDER_Z) continue;
				boolean house = x >= Level7Layout.HOUSE_MIN && x <= Level7Layout.HOUSE_MAX && z >= Level7Layout.HOUSE_MIN && z <= Level7Layout.HOUSE_MAX;
				assertEquals(!house, Level7ChunkGenerator.blockAt(m, 0L, x, Level7Layout.SLAB_Y, z).isAir(), "floor at " + x + "," + z);
				assertTrue(Level7ChunkGenerator.blockAt(m, 0L, x, Level7Layout.SLAB_Y - 1, z).isAir(), "nothing under the floor at " + x + "," + z);
			}
		}
	}

	@Test
	void lightShaftsFallThroughThePorchHoleAndAroundTheHouse() {
		var m = standIn();
		assertEquals(m.shaft(), Level7ChunkGenerator.blockAt(m, 0L, Level7Layout.DOOR_X - 1, Level7Layout.SEA_TOP - 1, Level7Layout.PORCH_MIN_Z));
		assertEquals(Blocks.WATER.defaultBlockState(), Level7ChunkGenerator.blockAt(m, 0L, Level7Layout.DOOR_X - 1, Level7Layout.SEA_TOP, Level7Layout.PORCH_MIN_Z),
				"the surface water block stays over a shaft");
		int rim = 0, open = 0;
		for (long seed : SEEDS) {
			for (int x = 40; x < 120; x++) {
				for (int z = 40; z < 120; z++) {
					if (Level7ChunkGenerator.blockAt(m, seed, x, Level7Layout.SEA_TOP - 2, z).equals(m.shaft())) rim++;
				}
			}
			for (int x = 300; x < 700; x++) {
				for (int z = 300; z < 700; z++) {
					if (Level7ChunkGenerator.blockAt(m, seed, x, Level7Layout.SEA_TOP - 1, z).equals(m.shaft())) open++;
				}
			}
		}
		assertTrue(rim >= SEEDS.length * 12, "house rim shafts: " + rim);
		assertEquals(0, open, "no lone shafts in the open sea: they read as stray lines from above");
	}

	@Test
	void waterFogTightensBandByBand() {
		int tw = (Level7Layout.DAYLIGHT_MIN_Y + Level7Layout.TWILIGHT_MIN_Y) / 2, mid = (Level7Layout.TWILIGHT_MIN_Y + Level7Layout.MIDNIGHT_MIN_Y) / 2;
		int deep = Level7Layout.MIDNIGHT_MIN_Y - 30;
		float[] day = Level7Visuals.waterFog(110), twilight = Level7Visuals.waterFog(tw), midnight = Level7Visuals.waterFog(mid),
				abyss = Level7Visuals.waterFog(deep);
		assertTrue(day[1] >= 22 && day[1] <= 30, "daylight " + day[1]);
		assertTrue(twilight[1] >= 10 && twilight[1] <= 14, "twilight " + twilight[1]);
		assertTrue(midnight[1] >= 5 && midnight[1] <= 8, "midnight " + midnight[1]);
		assertTrue(abyss[1] >= 3 && abyss[1] <= 5, "abyss " + abyss[1]);
		float[] floor = Level7Visuals.waterFog(Level7Layout.FLOOR_MEAN);
		assertTrue(floor[2] + floor[3] + floor[4] < 0.01F, "abyss floor is black");
		assertTrue(Level7Visuals.brightness(120) > Level7Visuals.brightness(tw), "daylight brighter than twilight");
		assertTrue(Level7Visuals.brightness(tw) > Level7Visuals.brightness(mid) && Level7Visuals.brightness(mid) > Level7Visuals.brightness(deep));
		// a clear step at each band line, not a blur
		assertTrue(Level7Visuals.waterFog(96)[1] - Level7Visuals.waterFog(95)[1] >= 6);
		assertTrue(Level7Visuals.waterFog(Level7Layout.TWILIGHT_MIN_Y)[1] - Level7Visuals.waterFog(Level7Layout.TWILIGHT_MIN_Y - 1)[1] >= 2);
	}

	@Test
	void waterloggingMatchesDryAndWetPlacements() {
		var wet = Blocks.CONCRETE.blue().defaultBlockState();
		var dry = Blocks.CONCRETE.orange().defaultBlockState();
		var m = new Level7ChunkGenerator.Palette(Blocks.BASALT.defaultBlockState(), Blocks.TUFF.defaultBlockState(),
				Blocks.BLACKSTONE.defaultBlockState(), Blocks.MOSS_BLOCK.defaultBlockState(), Blocks.SMOOTH_STONE.defaultBlockState(),
				Blocks.HAY_BLOCK.defaultBlockState(), Blocks.SPONGE.defaultBlockState(), Blocks.POLISHED_ANDESITE.defaultBlockState(),
				Blocks.STONE.defaultBlockState(), Blocks.STRIPPED_OAK_LOG.defaultBlockState(), Blocks.GLASS.defaultBlockState(),
				Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.SOUTH),
				(piece, facing, part, water) -> water ? wet : dry);
		long seed = 7L;
		int c = Level7Layout.HOUSE_CENTER;
		assertEquals(dry, Level7ChunkGenerator.blockAt(m, seed, Level7Layout.HOUSE_MIN + 1, Level7Layout.SLAB_Y + 1, c), "house bookcase is dry");
		assertEquals(dry, Level7ChunkGenerator.blockAt(m, seed, c + 2, Level7Layout.SLAB_Y + 1, c), "house coffee table is dry");
		assertEquals(wet, Level7ChunkGenerator.blockAt(m, seed, Level7Layout.CABIN_MIN_X + 2, Level7Layout.CABIN_FLOOR_Y + 1, Level7Layout.CABIN_MAX_Z - 1),
				"cabin folding chair in pool is wet");
		assertEquals(wet, Level7ChunkGenerator.blockAt(m, seed, Level7Layout.CABIN_MIN_X + 1, Level7Layout.CABIN_FLOOR_Y + 1, Level7Layout.CABIN_MIN_Z + 1),
				"cabin bunk bed in pool is wet");
		assertEquals(wet, Level7ChunkGenerator.blockAt(m, seed, Level7Layout.CABIN_MAX_X - 1, Level7Layout.CABIN_FLOOR_Y + 1, Level7Layout.CABIN_MIN_Z + 2),
				"cabin bookshelf lower layer is wet");
		assertEquals(dry, Level7ChunkGenerator.blockAt(m, seed, Level7Layout.CABIN_MAX_X - 1, Level7Layout.CABIN_FLOOR_Y + 2, Level7Layout.CABIN_MIN_Z + 2),
				"cabin bookshelf upper layer is dry");

		var l = Level7Layout.boneLedge(seed, 0, 0);
		assertEquals(wet, Level7ChunkGenerator.blockAt(m, seed, l.x() - 8, l.top() + 1, l.z() - 5), "skeleton skull underwater is wet");

		int[] ship = Level7Shipwreck.nearest(seed);
		int sx = ship[0] * Level7Layout.REGION_SIZE, sz = ship[1] * Level7Layout.REGION_SIZE;
		assertEquals(dry, Level7ChunkGenerator.blockAt(m, seed, sx + 26, 129, sz + 80), "bridge helm above sea is dry");
		assertEquals(dry, Level7ChunkGenerator.blockAt(m, seed, sx + 41, 121, sz + 79), "banquet chandelier in air pocket is dry");
		assertEquals(wet, Level7ChunkGenerator.blockAt(m, seed, sx + 38, 113, sz + 72), "banquet velvet chair underwater is wet");
		assertEquals(dry, Level7ChunkGenerator.blockAt(m, seed, sx + 128, 16, sz + 80), "captain safe in dry cabin is dry");

		boolean checkedReef = false, checkedHouse = false, checkedFog = false;
		for (int rx = -24; rx <= 24 && !(checkedReef && checkedHouse && checkedFog); rx++) {
			for (int rz = -24; rz <= 24 && !(checkedReef && checkedHouse && checkedFog); rz++) {
				int ox = rx * Level7Layout.REGION_SIZE, oz = rz * Level7Layout.REGION_SIZE;
				var is = Level7Layout.island(seed, rx, rz);
				if (is != null && is.kind() == Level7Layout.IslandKind.REEF && Level7Islands.variant(is) == 2 && !checkedReef) {
					var skiff = Level7Layout.islandPieces(seed, is).stream().filter(p -> p.piece() == Level7Layout.Piece.BROKEN_SKIFF).findFirst().orElseThrow();
					assertEquals(dry, Level7ChunkGenerator.blockAt(m, seed, ox + skiff.x(), skiff.y(), oz + skiff.z()), "grounded reef skiff is dry");
					checkedReef = true;
				}
				if (is != null && is.kind() == Level7Layout.IslandKind.SUNKEN_HOUSE && !checkedHouse) {
					var chest = Level7Layout.islandPieces(seed, is).stream().filter(p -> p.piece() == Level7Layout.Piece.HOUSE_CHEST).findFirst().orElseThrow();
					var upper = Level7Layout.islandPieces(seed, is).stream().filter(p -> p.piece() == Level7Layout.Piece.COFFEE_TABLE).findFirst().orElseThrow();
					assertEquals(wet, Level7ChunkGenerator.blockAt(m, seed, ox + chest.x(), chest.y(), oz + chest.z()), "sunken house ground chest is wet");
					assertEquals(dry, Level7ChunkGenerator.blockAt(m, seed, ox + upper.x(), upper.y(), oz + upper.z()), "sunken house upper table is dry");
					checkedHouse = true;
				}
				var site = Level7Layout.exitSite(seed, rx, rz);
				if (site != null && site.kind() == Level7Layout.ExitKind.ORANGE_FOG && !checkedFog) {
					int bx = ox + site.x(), bz = oz + site.z() + 26;
					assertEquals(wet, Level7ChunkGenerator.blockAt(m, seed, bx, Level7Layout.SEA_TOP, bz), "buoy float in sea is wet");
					assertEquals(dry, Level7ChunkGenerator.blockAt(m, seed, bx, Level7Layout.SURFACE_Y, bz), "buoy mast above sea is dry");
					checkedFog = true;
				}
			}
		}
		assertTrue(checkedReef && checkedHouse && checkedFog, "checked reef=" + checkedReef + " house=" + checkedHouse + " fog=" + checkedFog);
	}

	@Test
	void bookcaseNotesMatchCurrentBands() throws Exception {
		for (String lang : java.util.List.of("zh_tw.json", "en_us.json")) {
			JsonObject root = JsonParser.parseString(Files.readString(
					Path.of("src/main/resources/assets/noclip_backrooms/lang", lang), StandardCharsets.UTF_8)).getAsJsonObject();
			String notes = root.get("message.noclip_backrooms.l7_bookcase.notes").getAsString();
			assertTrue(notes.contains("96") && notes.contains("-72") && notes.contains("-200"), lang + " notes missing current bands: " + notes);
			assertFalse(notes.contains("56"), lang + " notes still carry stale depth 56: " + notes);
		}
	}

	@Test
	void shipwreckAndLandmarksAvoidRawVanillaPlaceholders() {
		var m = standIn();
		long seed = 7L;
		int[] ship = Level7Shipwreck.nearest(seed);
		int sx = ship[0] * Level7Layout.REGION_SIZE, sz = ship[1] * Level7Layout.REGION_SIZE;
		var forbidden = java.util.Set.of(Blocks.PISTON, Blocks.GLASS, Blocks.DARK_OAK_STAIRS, Blocks.SEA_PICKLE, Blocks.JUKEBOX,
				Blocks.DYED_TERRACOTTA.blue(), Blocks.DYED_TERRACOTTA.red(), Blocks.DYED_TERRACOTTA.pink(), Blocks.SMOOTH_QUARTZ);
		for (var room : Level7Shipwreck.ROOMS) {
			for (int x = room.minX(); x <= room.maxX(); x++) {
				for (int y = room.minY(); y <= room.maxY(); y++) {
					for (int z = room.minZ(); z <= room.maxZ(); z++) {
						var b = Level7ChunkGenerator.blockAt(m, seed, sx + x, y, sz + z).getBlock();
						assertFalse(forbidden.contains(b), "Shipwreck room " + room.scene() + " still uses vanilla " + b + " at " + x + "," + y + "," + z);
					}
				}
			}
		}
		assertEquals(m.pieces().at(Level7Layout.Piece.HULL_PORTHOLE, Direction.WEST, 0),
				Level7ChunkGenerator.blockAt(m, seed, Level7Layout.CABIN_MIN_X, Level7Layout.CABIN_FLOOR_Y + 2, Level7Layout.HOUSE_CENTER),
				"Metal cabin west wall has brass porthole");
		boolean checkedArch = false, checkedModern = false;
		for (int rx = -24; rx <= 24 && !(checkedArch && checkedModern); rx++) {
			for (int rz = -24; rz <= 24 && !(checkedArch && checkedModern); rz++) {
				var site = Level7Layout.exitSite(seed, rx, rz);
				if (site == null) continue;
				int ox = rx * Level7Layout.REGION_SIZE + site.x(), oz = rz * Level7Layout.REGION_SIZE + site.z();
				if (site.kind() == Level7Layout.ExitKind.PINK_ARCH && !checkedArch) {
					for (int dx = -6; dx <= 6; dx++) {
						for (int y = Level7Layout.SEA_TOP - 1; y <= Level7Layout.SURFACE_Y + 6; y++) {
							var b = Level7ChunkGenerator.blockAt(m, seed, ox + dx, y, oz).getBlock();
							assertFalse(forbidden.contains(b), "Pink arch still uses vanilla " + b);
						}
					}
					checkedArch = true;
				}
				if (site.kind() == Level7Layout.ExitKind.MODERN_HOUSE && !checkedModern) {
					for (int dx = -6; dx <= 5; dx++) {
						for (int dz = -4; dz <= 4; dz++) {
							for (int y = Level7Layout.SEA_TOP + 2; y <= Level7Layout.SEA_TOP + 6; y++) {
								var b = Level7ChunkGenerator.blockAt(m, seed, ox + dx, y, oz + dz).getBlock();
								assertFalse(forbidden.contains(b), "Modern house still uses vanilla " + b);
							}
						}
					}
					checkedModern = true;
				}
			}
		}
		assertTrue(checkedArch && checkedModern, "checked arch=" + checkedArch + " modern=" + checkedModern);
	}

	@Test
	void rustTowerUsesRustedGirderAndPropellerUsesBronzeStairs() {
		var m = standIn();
		long seed = 7L;
		int girderCount = 0;
		for (int rx = -8; rx <= 8 && girderCount == 0; rx++) {
			for (int rz = -8; rz <= 8 && girderCount == 0; rz++) {
				var is = Level7Layout.island(seed, rx, rz);
				if (is == null || is.kind() != Level7Layout.IslandKind.RUST_TOWER) continue;
				int x0 = rx * Level7Layout.REGION_SIZE + is.cx(), z0 = rz * Level7Layout.REGION_SIZE + is.cz();
				for (int dx = -4; dx <= 4; dx++) {
					for (int dz = -4; dz <= 4; dz++) {
						for (int y = Level7Layout.SEA_TOP; y <= Level7Layout.SEA_TOP + 42; y++) {
							var b = Level7ChunkGenerator.blockAt(m, seed, x0 + dx, y, z0 + dz).getBlock();
							assertNotEquals(Blocks.IRON_BARS, b, "Rust tower still uses vanilla IRON_BARS");
							if (b == Blocks.SCAFFOLDING) girderCount++;
						}
					}
				}
			}
		}
		assertTrue(girderCount > 0, "Rust tower should place rusted girder blocks");

		int[] ship = Level7Shipwreck.nearest(seed);
		int sx = ship[0] * Level7Layout.REGION_SIZE, sz = ship[1] * Level7Layout.REGION_SIZE;
		int bronzeStairs = 0;
		for (int lx = Level7Shipwreck.PROP_X - 8; lx <= Level7Shipwreck.PROP_X + 8; lx++) {
			for (int lz = Level7Layout.HOUSE_CENTER - 2; lz <= Level7Layout.HOUSE_CENTER + 2; lz++) {
				for (int y = 8; y <= 40; y++) {
					if (Level7ChunkGenerator.blockAt(m, seed, sx + lx, y, sz + lz).is(Blocks.WARPED_STAIRS)) {
						bronzeStairs++;
					}
				}
			}
		}
		assertTrue(bronzeStairs > 0, "Propeller should place bronze stair bevels");
	}
}
