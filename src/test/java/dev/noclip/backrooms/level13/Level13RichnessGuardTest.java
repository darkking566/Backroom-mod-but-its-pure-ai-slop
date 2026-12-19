package dev.noclip.backrooms.level13;

import static dev.noclip.backrooms.level13.Level13ChunkGenerator.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level13.Level13Plan.AptLayout;
import dev.noclip.backrooms.level13.Level13Plan.Band;
import dev.noclip.backrooms.level13.Level13Plan.Damage;
import dev.noclip.backrooms.level13.Level13Plan.PublicSpace;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Richness guard for Level 13 (docs/5-樓層/019b-Level13-溫水煮青蛙.md 三 & 擴充指南 Phases 1–2):
 * audits all layouts dynamically so every apartment has valid doors, unblocked LongBedBlock foot space,
 * true bathroom (toilet/vanity/single bathtub, ZERO kitchen counter), >= 6 block types, no floating props,
 * and zero regular doors misrouted to exits.
 */
final class Level13RichnessGuardTest {
	@BeforeAll
	static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void apartmentsHaveThreeZonesRealBathroomSixBlockTypesAndGroundedProps() {
		long[] seeds = {1L, 777L, -4242L};
		int[][] cells = {{0, 0}, {1, 0}, {0, 1}, {2, 1}, {3, 2}, {667, 0}, {-667, 0}};
		int[] stories = {0, 2, 8, 15};

		for (long seed : seeds) {
			for (int[] cell : cells) {
				int cx = cell[0], cz = cell[1];
				for (int story : stories) {
					int base = Level13Plan.floorY(story);
					int x0 = cx * Level13Plan.CELL;
					int z0 = cz * Level13Plan.CELL;
					Damage dmg = Level13Plan.cellDamage(seed, cx, cz, story);

					auditWest(seed, cx, cz, story, dmg, base, x0, z0);
					auditEast(seed, cx, cz, story, dmg, base, x0, z0);
				}
			}
		}
	}

	static void auditWest(long seed, int cx, int cz, int story, Damage dmg, int base, int x0, int z0) {
		PublicSpace pub = Level13Plan.publicSpace(seed, cx, cz, story, false);
		if (pub != PublicSpace.NONE) {
			auditPublicSpace(seed, cx, cz, story, pub, dmg, base, x0 + 4, z0 + 9, x0 + 10, z0 + 22, x0 + 3, z0 + 11, false);
			return;
		}
		AptLayout layout = Level13Plan.apartmentLayout(seed, cx, cz, story, false);
		boolean mirrored = Level13Plan.apartmentMirrored(seed, cx, cz, story, false);
		assertDoorValid(seed, x0 + 3, base, z0 + 11, dmg);
		if (layout == AptLayout.CRAMPED_STUDIO) {
			assertDoorValid(seed, x0 + 9, base, z0 + 16, dmg);
		} else {
			assertDoorValid(seed, x0 + 5, base, z0 + 16, dmg);
			assertDoorValid(seed, x0 + 9, base, z0 + 16, dmg);
		}
		int bathMinX = mirrored ? x0 + 4 : x0 + 9;
		int bathMaxX = mirrored ? x0 + 5 : x0 + 10;
		auditApartment(seed, x0 + 4, z0 + 9, x0 + 10, z0 + 22,
				bathMinX, z0 + 17, bathMaxX, z0 + 22,
				base, "west(" + layout + ",mir=" + mirrored + ") cell (" + cx + "," + cz + ") s=" + story);
	}

	static void auditEast(long seed, int cx, int cz, int story, Damage dmg, int base, int x0, int z0) {
		PublicSpace pub = Level13Plan.publicSpace(seed, cx, cz, story, true);
		if (pub != PublicSpace.NONE) {
			auditPublicSpace(seed, cx, cz, story, pub, dmg, base, x0 + 13, z0 + 4, x0 + 22, z0 + 22, x0 + 16, z0 + 3, true);
			return;
		}
		AptLayout layout = Level13Plan.apartmentLayout(seed, cx, cz, story, true);
		boolean mirrored = Level13Plan.apartmentMirrored(seed, cx, cz, story, true);
		assertDoorValid(seed, x0 + 16, base, z0 + 3, dmg);
		if (layout == AptLayout.CRAMPED_STUDIO) {
			assertDoorValid(seed, x0 + 20, base, z0 + 15, dmg);
		} else {
			assertDoorValid(seed, x0 + 15, base, z0 + 14, dmg);
			assertDoorValid(seed, x0 + 20, base, z0 + 14, dmg);
			if (layout == AptLayout.WIDE_SUITE) {
				assertDoorValid(seed, x0 + 15, base, z0 + 18, dmg);
			}
		}
		int bathMinX = mirrored ? x0 + 13 : x0 + 19;
		int bathMaxX = mirrored ? x0 + 16 : x0 + 22;
		int bathMinZ = layout == AptLayout.CRAMPED_STUDIO ? z0 + 16 : z0 + 15;
		auditApartment(seed, x0 + 13, z0 + 4, x0 + 22, z0 + 22,
				bathMinX, bathMinZ, bathMaxX, z0 + 22,
				base, "east(" + layout + ",mir=" + mirrored + ") cell (" + cx + "," + cz + ") s=" + story);
	}

	@Test
	void normalApartmentDoorsNeverTriggerExits() {
		long[] seeds = {1L, 777L, -4242L};
		int[] stories = {0, 2, 8, 15};

		for (long seed : seeds) {
			int y283 = Level13Plan.floorY(Level13Plan.storyForFloor(Band.HIGH, 283));
			int y277 = Level13Plan.floorY(Level13Plan.storyForFloor(Band.HIGH, 277));
			assertEquals("11", Level13Exits.doorExitKey(seed, 39, y283 + 1, 3));
			assertEquals("0", Level13Exits.doorExitKey(seed, -21, y277 + 1, 11));
			assertEquals("235", Level13Exits.doorExitKey(seed, -8, y277 + 1, 3));
			assertEquals("275", Level13Exits.doorExitKey(seed, -8, y283 + 1, 3));

			for (Band band : Band.values()) {
				for (int lcx = -2; lcx <= 2; lcx++) {
					int x0 = band.anchorX() + lcx * Level13Plan.CELL;
					for (int cz = -2; cz <= 2; cz++) {
						int z0 = cz * Level13Plan.CELL;
						for (int story : stories) {
							int base = Level13Plan.floorY(story);
							for (int dy = 1; dy <= 2; dy++) {
								assertNull(Level13Exits.doorExitKey(seed, x0 + 5, base + dy, z0 + 16));
								assertNull(Level13Exits.doorExitKey(seed, x0 + 9, base + dy, z0 + 16));
								assertNull(Level13Exits.doorExitKey(seed, x0 + 15, base + dy, z0 + 14));
								assertNull(Level13Exits.doorExitKey(seed, x0 + 20, base + dy, z0 + 14));
								assertNull(Level13Exits.doorExitKey(seed, x0 + 20, base + dy, z0 + 15));
								assertNull(Level13Exits.doorExitKey(seed, x0 + 15, base + dy, z0 + 18));

								if (!(band == Band.HIGH && story == Level13Plan.storyForFloor(Band.HIGH, 277) && lcx == -1 && cz == 0)) {
									assertNull(Level13Exits.doorExitKey(seed, x0 + 3, base + dy, z0 + 11));
								}
								if (Math.abs(lcx) < 2 && Math.abs(cz) < 2) {
									boolean showcase277 = band == Band.HIGH && story == Level13Plan.storyForFloor(Band.HIGH, 277) && lcx == -1 && cz == 0;
									boolean showcase283 = band == Band.HIGH && story == Level13Plan.storyForFloor(Band.HIGH, 283) && lcx == -1 && cz == 0;
									if (!showcase277 && !showcase283) {
										assertNull(Level13Exits.doorExitKey(seed, x0 + 16, base + dy, z0 + 3));
									}
								}
							}
						}
					}
				}
			}
		}
	}

	@Test
	void phase1AndPhase2PropsAppearInRegularFloors() {
		Set<Block> seen = new HashSet<>();
		long seed = 42L;
		for (int story : new int[] {0, 2, 8, 15}) {
			int base = Level13Plan.floorY(story);
			for (int x = 0; x < 96; x++) {
				for (int z = 0; z < 48; z++) {
					for (int dy = 0; dy <= 3; dy++) {
						seen.add(blockAt(seed, x, base + dy, z).getBlock());
					}
				}
			}
		}
		Block[] required = {
				DOOR_APT.getBlock(), CROWN_TRIM.getBlock(), SMOKE_DET.getBlock(), EXIT_SIGN.getBlock(),
				WALL_CABINET.getBlock(), TV_STANDIN.getBlock(), OUTLET_STANDIN.getBlock(), CURTAIN_STANDIN.getBlock(),
				LAMP_SWING.getBlock(), LAMP_WICKER.getBlock(), LAUNDRY_STANDIN.getBlock(), SATCHEL_STANDIN.getBlock(),
				SHOES_STANDIN.getBlock(), FLOOR_LINOLEUM.getBlock(),
				TOILET_STANDIN.getBlock(), VANITY_STANDIN.getBlock(), TOWEL_STANDIN.getBlock(),
				WARDROBE_LOW.getBlock(), WARDROBE_HIGH.getBlock(), BOOKSHELF_STANDIN.getBlock(),
				MICROWAVE_STANDIN.getBlock(), RADIATOR_STANDIN.getBlock(), DINETTE_STANDIN.getBlock(),
				MEAL_STANDIN.getBlock(), CUP_STANDIN.getBlock(), BOOKS_STACK_STANDIN.getBlock(), CALENDAR_STANDIN.getBlock()
		};
		for (Block b : required) {
			assertTrue(seen.contains(b), "Missing upgraded stand-in block in regular generation: " + b);
		}
	}

	@Test
	void phase3PublicSpacesCorridorAndClusteredDisasterWork() {
		long seed = 4242L;
		Set<String> publicCombos = new HashSet<>();
		Set<Block> seen = new HashSet<>();

		for (Band band : Band.values()) {
			int baseCx = band.anchorX() / Level13Plan.CELL;
			for (int cx = baseCx - 3; cx <= baseCx + 3; cx++) {
				for (int cz = -3; cz <= 3; cz++) {
					for (int story : new int[] {0, 2, 4, 8, 12}) {
						int base = Level13Plan.floorY(story);
						int x0 = cx * Level13Plan.CELL;
						int z0 = cz * Level13Plan.CELL;
						Damage dmg = Level13Plan.cellDamage(seed, cx, cz, story);
						for (boolean east : new boolean[] {false, true}) {
							PublicSpace pub = Level13Plan.publicSpace(seed, cx, cz, story, east);
							if (pub != PublicSpace.NONE) {
								int var = Level13Plan.publicVariant(seed, cx, cz, story, east);
								publicCombos.add(pub.name() + "|" + var);
								if (east) auditEast(seed, cx, cz, story, dmg, base, x0, z0);
								else auditWest(seed, cx, cz, story, dmg, base, x0, z0);
							}
						}
						if (Math.abs(cx - baseCx) <= 2 && Math.abs(cz) <= 2 && (story == 0 || story == 4 || story == 8)) {
							for (int lx = 0; lx < Level13Plan.CELL; lx++) {
								for (int lz = 0; lz < Level13Plan.CELL; lz++) {
									for (int dy = 1; dy <= 3; dy++) {
										seen.add(blockAt(seed, x0 + lx, base + dy, z0 + lz).getBlock());
									}
								}
							}
						}
					}
				}
			}
		}

		assertEquals(8, publicCombos.size(), "All 4 public spaces x 2 variants must appear, got: " + publicCombos);
		Block[] phase3Blocks = {
				APT_PLATE_STANDIN.getBlock(), INDICATOR_STANDIN.getBlock(),
				FIRE_HOSE_STANDIN.getBlock(), TRASH_CHUTE_STANDIN.getBlock(), BREAKER_STANDIN.getBlock(),
				WASHER_STANDIN.getBlock(), ICE_MACHINE_STANDIN.getBlock(), VENDING_STANDIN.getBlock(),
				MOP_BUCKET_STANDIN.getBlock(), LEDGER_STANDIN.getBlock(), MAILBOX_STANDIN.getBlock(),
				REBAR_STANDIN.getBlock(), RESCUE_MARK_STANDIN.getBlock(), CAUTION_TAPE_STANDIN.getBlock()
		};
		for (Block b : phase3Blocks) {
			assertTrue(seen.contains(b), "Missing Phase 3 stand-in block in generated world: " + b);
		}
	}

	static void auditPublicSpace(long seed, int cx, int cz, int story, PublicSpace pub, Damage dmg,
			int baseY, int minX, int minZ, int maxX, int maxZ, int doorX, int doorZ, boolean east) {
		if (pub == PublicSpace.ICE_VENDING_ALCOVE) {
			assertTrue(blockAt(seed, doorX, baseY + 1, doorZ).isAir(), "Alcove archway blocked at " + doorX + "," + doorZ);
		} else {
			assertDoorValid(seed, doorX, baseY, doorZ, dmg);
		}
		Set<Block> blocks = new HashSet<>();
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				BlockState floor = blockAt(seed, x, baseY, z);
				blocks.add(floor.getBlock());
				BlockState b1 = blockAt(seed, x, baseY + 1, z);
				BlockState b2 = blockAt(seed, x, baseY + 2, z);
				if (!b1.isAir()) {
					blocks.add(b1.getBlock());
					assertFalse(floor.isAir(), pub + " floating b1 at " + x + "," + z);
				}
				if (!b2.isAir()) {
					blocks.add(b2.getBlock());
					if (b1.isAir()) {
						assertTrue(isWallMountedSupport(seed, x, baseY + 2, z, b2),
								pub + " floating b2 at " + x + "," + z + ": " + b2);
					}
				}
			}
		}
		String label = pub + "(" + cx + "," + cz + ",east=" + east + ",s=" + story + ")";
		switch (pub) {
			case LAUNDRY_ROOM -> assertTrue(blocks.contains(WASHER_STANDIN.getBlock()), label + " missing washers");
			case ICE_VENDING_ALCOVE -> {
				assertTrue(blocks.contains(ICE_MACHINE_STANDIN.getBlock()), label + " missing ice machine");
				assertTrue(blocks.contains(VENDING_STANDIN.getBlock()), label + " missing vending machine");
			}
			case JANITOR_CLOSET -> {
				assertTrue(blocks.contains(MOP_BUCKET_STANDIN.getBlock()), label + " missing mop bucket");
				assertTrue(blocks.contains(LEDGER_STANDIN.getBlock()), label + " missing ledger");
			}
			case MAILBOX_LOBBY -> assertTrue(blocks.contains(MAILBOX_STANDIN.getBlock()), label + " missing mailboxes");
			default -> {}
		}
		assertTrue(blocks.size() >= 5, label + " has only " + blocks.size() + " block types");
	}

	@Test
	void guardRejectsEmptyBoxAndFloatingProp() {
		assertThrows(AssertionError.class, () -> verifyRichness(Set.of(FLOOR_CARPET_BROWN.getBlock(), WALL_DRYWALL.getBlock()), false, "empty"));
		assertThrows(AssertionError.class, () -> verifyRichness(
				Set.of(FLOOR_CARPET_BROWN.getBlock(), WALL_DRYWALL.getBlock(), COUNTER.getBlock(),
						FRIDGE.getBlock(), BED_RESIDENT.getBlock(), BATH_TUB.getBlock()),
				true, "floating"));
	}

	static void assertDoorValid(long seed, int x, int baseY, int z, Damage dmg) {
		BlockState lower = blockAt(seed, x, baseY + 1, z);
		BlockState upper = blockAt(seed, x, baseY + 2, z);
		if (dmg == Damage.DESTROYED && lower.isAir() && upper.isAir()) {
			return;
		}
		assertTrue(lower.getBlock() instanceof DoorBlock && lower.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER,
				"expected lower DoorBlock at " + x + "," + z + ", got " + lower);
		assertTrue(upper.getBlock() instanceof DoorBlock && upper.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER,
				"expected upper DoorBlock at " + x + "," + z + ", got " + upper);
		assertEquals(lower.getValue(DoorBlock.FACING), upper.getValue(DoorBlock.FACING));
		assertEquals(lower.getValue(DoorBlock.OPEN), upper.getValue(DoorBlock.OPEN));
	}

	static void auditApartment(long seed, int minX, int minZ, int maxX, int maxZ,
			int bathMinX, int bathMinZ, int bathMaxX, int bathMaxZ, int baseY, String label) {
		Set<Block> blocks = new HashSet<>();
		boolean hasFloating = false;
		boolean hasKitchen = false, hasBedroom = false, hasBathroom = false;
		boolean hasToilet = false, hasVanity = false, bathHasKitchenette = false;
		int bathTubCount = 0;

		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				boolean inBath = x >= bathMinX && x <= bathMaxX && z >= bathMinZ && z <= bathMaxZ;
				BlockState floor = blockAt(seed, x, baseY, z);
				blocks.add(floor.getBlock());
				if (floor == FLOOR_TILE || floor == FLOOR_LINOLEUM) hasBathroom = true;

				BlockState b1 = blockAt(seed, x, baseY + 1, z);
				BlockState b2 = blockAt(seed, x, baseY + 2, z);
				BlockState b3 = blockAt(seed, x, baseY + 3, z);
				if (!b1.isAir()) {
					blocks.add(b1.getBlock());
					if (b1 == FRIDGE || b1 == COUNTER) hasKitchen = true;
					if (b1 == BED_RESIDENT || b1 == BED_BNTG) {
						hasBedroom = true;
						assertTrue(blockAt(seed, x, baseY + 1, z + 1).isAir(),
								label + " bed foot blocked at " + x + "," + (z + 1));
					}
					if (inBath) {
						if (b1 == TOILET_STANDIN) hasToilet = true;
						if (b1 == VANITY_STANDIN) hasVanity = true;
						if (b1 == BATH_TUB) bathTubCount++;
						if (b1 == COUNTER) bathHasKitchenette = true;
					}
					if (floor.isAir()) hasFloating = true;
				}
				if (!b2.isAir()) {
					blocks.add(b2.getBlock());
					if (b1.isAir() && !isWallMountedSupport(seed, x, baseY + 2, z, b2)) {
						hasFloating = true;
					}
				}
				if (!b3.isAir()) blocks.add(b3.getBlock());
			}
		}
		assertTrue(hasKitchen && hasBedroom && hasBathroom,
				label + " missing zone (k=" + hasKitchen + ", b=" + hasBedroom + ", bath=" + hasBathroom + ")");
		assertFalse(bathHasKitchenette, label + " bathroom contains kitchen counter!");
		assertTrue(hasToilet && hasVanity && bathTubCount == 1,
				label + " invalid bathroom fixtures (toilet=" + hasToilet + ", vanity=" + hasVanity + ", tubs=" + bathTubCount + ")");
		verifyRichness(blocks, hasFloating, label);
	}

	private static boolean isWallMountedSupport(long seed, int x, int y, int z, BlockState state) {
		Block b = state.getBlock();
		if (b != WALL_CABINET.getBlock() && b != CURTAIN_STANDIN.getBlock()
				&& b != TOWEL_STANDIN.getBlock() && b != CALENDAR_STANDIN.getBlock()
				&& b != BREAKER_STANDIN.getBlock() && b != POSTER_STANDIN.getBlock()
				&& b != RESCUE_MARK_STANDIN.getBlock() && b != MAILBOX_STANDIN.getBlock()) {
			return false;
		}
		return !blockAt(seed, x + 1, y, z).isAir()
				|| !blockAt(seed, x - 1, y, z).isAir()
				|| !blockAt(seed, x, y, z + 1).isAir()
				|| !blockAt(seed, x, y, z - 1).isAir();
	}

	private static void verifyRichness(Set<Block> distinctBlocks, boolean hasFloating, String label) {
		assertTrue(distinctBlocks.size() >= 6, label + " has only " + distinctBlocks.size() + " block types (min 6)");
		assertFalse(hasFloating, label + " contains floating interior block");
	}
}
