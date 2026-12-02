package dev.noclip.backrooms.level5;

import dev.noclip.backrooms.level5.Level5Layout.Tile;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Pure block-less geometry classifier and block mapper for Level 5's ultra-rare full-region
 * 5-tier Victorian-Deco megastructure: "Grand Atrium 382" (382 號無盡中庭).
 *
 * Spans y = 8..114 inside lx, lz in 14..98 (centered at 56, cheb <= 42):
 * - Stepped octagonal glass & gold skylight dome (y=92..108) with a 3-tier colossal chandelier
 * - Arched perimeter colonnades + 4 colossal red-marble corner columns
 * - B1 (y=14): Sunken Boiler Pool, lagged pipes, iron-grate bridges, locker & maintenance vault
 * - 1F (y=32): Marble Main Atrium, Central Reception Rotunda, 1F Plaque, phonograph & service bell
 * - 2F (y=38): Beverly Mezzanine Gallery seamlessly linked to Level 5's 2nd-floor corridors
 * - 3F (y=54): Suspended Midnight Banquet Sky-Bridges & floating dining dais with carts and chairs
 * - 4F (y=74): Observation Deck, 4F Plaque, twin safes, Level 3 exit elevator
 * - 4 explorable frozen brass elevator cages linked by narrow iron-grate catwalks at B1, 2F, 3F, 4F
 */
final class Level5Atrium382 {
	static final int CENTER = 56;
	static final int BED_Y = 8;
	static final int WATER_Y = 11;
	static final int B1_Y = 14;
	static final int F1_Y = Level5Layout.FLOOR_Y;
	static final int F2_Y = Level5ChunkGenerator.UPPER_FLOOR_Y;
	static final int F3_Y = 54;
	static final int F4_Y = 74;
	static final int DOME_START_Y = 92;
	static final int DOME_Y = 108;
	static final int MIN_Y = Level5ChunkGenerator.MIN_Y;
	static final int MAX_Y = Level5ChunkGenerator.MAX_Y;

	/**
	 * Four frozen vintage brass elevator cages aligned with B1, 2F, 3F, and 4F so wanderers can
	 * cross narrow iron-grate maintenance catwalks from the perimeter galleries and loot them.
	 * bridgeDir: which side of the cage opens toward the perimeter gallery catwalk.
	 */
	record CageSpec(int id, int cx, int cy, int cz, Direction bridgeDir) {
	}

	static final CageSpec[] CAGES = {
			new CageSpec(0, 34, B1_Y, 34, Direction.WEST),
			new CageSpec(1, 78, F2_Y, 34, Direction.EAST),
			new CageSpec(2, 34, F3_Y, 78, Direction.WEST),
			new CageSpec(3, 78, F4_Y, 78, Direction.EAST)
	};

	enum Part {
		AIR,
		BEDROCK,
		WATER,
		BOILER_BRICK,
		BOILER_CONCRETE,
		BOILER_GRATE,
		BOILER_PIPE_Y,
		BOILER_LOCKER,
		MARBLE_WHITE,
		MARBLE_RED,
		CARPET_SCARLET,
		WALNUT_FLOOR,
		WOOD_PANEL,
		WAINSCOT,
		DAMASK_RED,
		GILDED_MOLDING,
		COFFER,
		BEVERLY_GOLD,
		BEVERLY_SKYLIGHT,
		ARCHED_GLASS,
		BRASS_GATE,
		CHANDELIER_LIT,
		CHANDELIER_DIM,
		STAIR_SOUTH,
		STAIR_NORTH,
		STAIR_EAST,
		LADDER_SOUTH,
		LADDER_NORTH,
		DINING_TABLE,
		BANKER_LAMP,
		ROTARY_PHONE,
		SERVICE_BELL,
		CHAIR_NORTH,
		CHAIR_SOUTH,
		CHAIR_EAST,
		CHAIR_WEST,
		POTTED_PALM,
		PHONOGRAPH,
		GRANDFATHER_CLOCK,
		BOOKCASE,
		BREAKFAST_CART,
		SUITCASE_CAGE,
		PLAQUE_1F,
		PLAQUE_4F,
		PLAQUE_CAGE,
		SAFE_B1,
		SAFE_4F,
		SAFE_CAGE,
		ELEVATOR_3
	}

	private Level5Atrium382() {
	}

	static boolean inAtriumFootprint(int lx, int lz) {
		return Math.max(Math.abs(lx - CENTER), Math.abs(lz - CENTER)) <= 42;
	}

	static BlockState blockAt(long seed, int x, int y, int z, Tile tile) {
		int lx = Math.floorMod(x, Level5Plan.SIZE);
		int lz = Math.floorMod(z, Level5Plan.SIZE);
		return toBlockState(partAt(lx, y, lz));
	}

	static Part partAt(int lx, int y, int lz) {
		if (y <= MIN_Y || y >= MAX_Y) return Part.BEDROCK;
		if (y == Level5ChunkGenerator.ZONE_MARKER_Y) return Part.WOOD_PANEL;
		if (y <= BED_Y) return Part.BOILER_CONCRETE;

		int ax = Math.abs(lx - CENTER);
		int az = Math.abs(lz - CENTER);
		int cheb = Math.max(ax, az);

		if (cheb == 42) {
			return exteriorShell(lx, y, lz, ax, az);
		}
		if (y > DOME_Y) {
			return Part.WOOD_PANEL;
		}

		// Stepped octagonal skylight dome curving inward from y=92 up to y=108
		if (y >= DOME_START_Y) {
			Part dome = domePart(lx, y, lz, ax, az, cheb);
			if (dome != null) return dome;
		}

		// Four colossal red-marble corner columns rising from B1 bed to the dome
		if ((ax == 34 && az == 34) || (ax == 33 && az == 34) || (ax == 34 && az == 33)) {
			if (y == F1_Y + 2 || y == F2_Y + 2 || y == F3_Y + 2 || y == F4_Y + 2 || y == DOME_START_Y) {
				return Part.GILDED_MOLDING;
			}
			return Part.MARBLE_RED;
		}

		// Four explorable frozen vintage brass elevator cages + maintenance catwalks
		Part cage = suspendedCagePart(lx, y, lz);
		if (cage != null) return cage;

		// Perimeter galleries (cheb 34..41) + colonnades + staircases/ladders + gallery furniture
		if (cheb >= 34) {
			return galleryRingPart(lx, y, lz, ax, az, cheb);
		}

		// Central open void, sky-bridges, rotundas, 3-tier chandelier, and sunken boiler pool
		return centralVoidPart(lx, y, lz, ax, az, cheb);
	}

	private static Part domePart(int lx, int y, int lz, int ax, int az, int cheb) {
		if (y == DOME_Y) {
			if (cheb <= 26 && ((ax % 4 != 0 && az % 4 != 0) || cheb <= 12)) {
				return Part.BEVERLY_SKYLIGHT;
			}
			return (ax % 6 == 0 || az % 6 == 0) ? Part.GILDED_MOLDING : Part.BEVERLY_GOLD;
		}
		// Octagonal metric approximates a smooth curved dome shell
		int oct = Math.max(cheb, (ax + az) * 7 / 10);
		int progress = y - DOME_START_Y; // 0..15
		int innerR = 41 - (progress * 15) / 16; // curves smoothly from 41 down to 27
		if (oct > innerR + 1) {
			return Part.WOOD_PANEL;
		}
		if (oct == innerR || oct == innerR + 1) {
			boolean rib = ax == 0 || az == 0 || Math.abs(ax - az) <= 1 || progress % 4 == 0;
			if (rib) return (progress % 4 == 0) ? Part.GILDED_MOLDING : Part.BEVERLY_GOLD;
			return Part.BEVERLY_SKYLIGHT;
		}
		return null;
	}

	private static Part exteriorShell(int lx, int y, int lz, int ax, int az) {
		if (y > DOME_Y) return Part.WOOD_PANEL;
		// Cardinal grand archways linking 1F and 2F surrounding corridors into Atrium 382
		boolean cardinal = (ax <= 1 && az == 42) || (az <= 1 && ax == 42);
		if (cardinal) {
			if (y == F1_Y || y == F2_Y) return Part.CARPET_SCARLET;
			if ((y >= F1_Y + 1 && y <= F1_Y + 3) || (y >= F2_Y + 1 && y <= F2_Y + 3)) return Part.AIR;
			if (y == F1_Y + 4 || y == F2_Y + 4) return Part.GILDED_MOLDING;
		}
		if (y < F1_Y) return Part.BOILER_BRICK;
		if (y == F1_Y + 1 || y == F2_Y + 1 || y == F3_Y + 1 || y == F4_Y + 1) return Part.WAINSCOT;
		if (y == F1_Y + 4 || y == F2_Y + 4 || y == F3_Y + 4 || y == F4_Y + 4) return Part.GILDED_MOLDING;
		if ((lx + lz) % 6 == 0 && (y == F3_Y + 2 || y == F3_Y + 3 || y == F4_Y + 2 || y == F4_Y + 3)) {
			return Part.ARCHED_GLASS;
		}
		return Part.DAMASK_RED;
	}

	private static Part galleryRingPart(int lx, int y, int lz, int ax, int az, int cheb) {
		// 1. Iron ladders connecting B1 (y=14) <-> 1F (y=32) at south-west (lx=17, lz=95) and north-east (lx=95, lz=17)
		if (lx == 17 && lz == 95 && y >= B1_Y + 1 && y <= F1_Y) return Part.LADDER_NORTH;
		if (lx == 95 && lz == 17 && y >= B1_Y + 1 && y <= F1_Y) return Part.LADDER_SOUTH;

		// 2. Grand stairs 1F (y=32) -> 2F (y=38) along West gallery (lx=16..18, lz=45..50 rising south)
		if (lx >= 16 && lx <= 18 && lz >= 45 && lz <= 50) {
			int stepY = F1_Y + 1 + (lz - 45);
			if (y == stepY) return Part.STAIR_SOUTH;
			if (y > F1_Y && y < stepY) return Part.WOOD_PANEL;
			if (y > stepY && y <= F2_Y + 3) return Part.AIR;
		}

		// 3. Grand stairs 2F (y=38) -> 3F (y=54) along East gallery (lx=94..96, lz=48..63 rising north)
		if (lx >= 94 && lx <= 96 && lz >= 48 && lz <= 63) {
			int stepY = F2_Y + 1 + (63 - lz);
			if (y == stepY) return Part.STAIR_NORTH;
			if (y > F2_Y && y < stepY) return Part.WOOD_PANEL;
			if (y > stepY && y <= F3_Y + 3) return Part.AIR;
		}

		// 4. Grand stairs 3F (y=54) -> 4F (y=74) along North gallery (lz=16..18, lx=46..65 rising east)
		if (lz >= 16 && lz <= 18 && lx >= 46 && lx <= 65) {
			int stepY = F3_Y + 1 + (lx - 46);
			if (y == stepY) return Part.STAIR_EAST;
			if (y > F3_Y && y < stepY) return Part.WOOD_PANEL;
			if (y > stepY && y <= F4_Y + 3) return Part.AIR;
		}

		// Gallery decks at B1, 1F, 2F, 3F, 4F
		if (y == B1_Y) return Part.BOILER_GRATE;
		if (y == F1_Y) {
			return ((lx + lz) & 1) == 0 ? Part.MARBLE_WHITE : Part.MARBLE_RED;
		}
		if (y == F2_Y) {
			return cheb == 37 || cheb == 38 ? Part.CARPET_SCARLET : Part.WALNUT_FLOOR;
		}
		if (y == F3_Y) {
			return cheb == 37 || cheb == 38 ? Part.CARPET_SCARLET : Part.WALNUT_FLOOR;
		}
		if (y == F4_Y) {
			return cheb == 37 || cheb == 38 ? Part.CARPET_SCARLET : Part.MARBLE_WHITE;
		}

		// Inner colonnade pillars & brass railings along cheb == 34 (leave bridge & cage-catwalk openings clear)
		boolean bridgeOpening = ax <= 2 || az <= 2;
		boolean cageOpening = isCageCatwalkOpening(lx, y, lz);
		if (cheb == 34 && !bridgeOpening && !cageOpening) {
			// Arched colonnade pillars every 10 blocks on 1F..4F
			boolean pillarPos = (ax == 34 && az % 10 == 0 && az >= 10 && az <= 30)
					|| (az == 34 && ax % 10 == 0 && ax >= 10 && ax <= 30);
			if (pillarPos && ((y >= F1_Y + 1 && y <= F1_Y + 4) || (y >= F2_Y + 1 && y <= F2_Y + 4)
					|| (y >= F3_Y + 1 && y <= F3_Y + 4) || (y >= F4_Y + 1 && y <= F4_Y + 4))) {
				boolean capital = y == F1_Y + 4 || y == F2_Y + 4 || y == F3_Y + 4 || y == F4_Y + 4;
				return capital ? Part.GILDED_MOLDING : Part.MARBLE_RED;
			}
			// Upper frieze beam connecting colonnade pillars
			if (y == F1_Y + 4 || y == F2_Y + 4 || y == F3_Y + 4 || y == F4_Y + 4) {
				if ((ax + az) % 2 == 0) return Part.GILDED_MOLDING;
			}
			if (y == B1_Y + 1 || y == F1_Y + 1 || y == F2_Y + 1 || y == F3_Y + 1 || y == F4_Y + 1) {
				return Part.BRASS_GATE;
			}
		}

		// Warm perimeter chandeliers every 10 blocks along each tier
		if (cheb == 38 && (ax % 10 == 0 || az % 10 == 0)) {
			if (y == F1_Y + 4 || y == F2_Y + 5 || y == F3_Y + 5 || y == F4_Y + 6) {
				return Part.CHANDELIER_LIT;
			}
		}

		// Perimeter gallery furniture along outer wall (cheb == 41, never blocking stairs, ladders, or cardinal doors)
		if (cheb == 41 && ax > 4 && az > 4 && Math.min(ax, az) < 35) {
			Part decor = galleryFurniture(lx, y, lz, ax, az);
			if (decor != null) return decor;
		}

		if (y <= WATER_Y) return Part.WATER;
		return Part.AIR;
	}

	private static boolean isCageCatwalkOpening(int lx, int y, int lz) {
		for (CageSpec c : CAGES) {
			if (y < c.cy() || y > c.cy() + 3) continue;
			if (c.bridgeDir() == Direction.WEST && lx == CENTER - 34 && Math.abs(lz - c.cz()) <= 1) return true;
			if (c.bridgeDir() == Direction.EAST && lx == CENTER + 34 && Math.abs(lz - c.cz()) <= 1) return true;
		}
		return false;
	}

	private static Part galleryFurniture(int lx, int y, int lz, int ax, int az) {
		int along = ax == 41 ? az : ax;
		// Keep stair/ladder corridors spacious
		if (along % 12 == 6) {
			if (y == F1_Y + 1 || y == F2_Y + 1 || y == F3_Y + 1 || y == F4_Y + 1) return Part.BOOKCASE;
			if (y == F1_Y + 2 || y == F2_Y + 2 || y == F3_Y + 2 || y == F4_Y + 2) return Part.BOOKCASE;
		}
		if (along % 12 == 8) {
			if (y == F1_Y + 1 || y == F3_Y + 1) return Part.DINING_TABLE;
			if (y == F1_Y + 2) return Part.BANKER_LAMP;
			if (y == F2_Y + 1) return Part.DINING_TABLE;
			if (y == F2_Y + 2) return Part.ROTARY_PHONE;
			if (y == F4_Y + 1) return Part.POTTED_PALM;
		}
		if (along % 12 == 10) {
			if (y == F1_Y + 1 || y == F4_Y + 1) return Part.GRANDFATHER_CLOCK;
			if (y == F2_Y + 1) return Part.PHONOGRAPH;
			if (y == F3_Y + 1) return Part.BREAKFAST_CART;
			if (y == B1_Y + 1) return Part.BOILER_LOCKER;
		}
		return null;
	}

	private static Part centralVoidPart(int lx, int y, int lz, int ax, int az, int cheb) {
		// Sunken water pool at the bottom of the atrium
		if (y <= WATER_Y) return Part.WATER;

		boolean onBridge = ax <= 2 || az <= 2;

		// B1 (y=14): iron grate bridges + submerged boiler rotunda (cheb <= 7)
		if (y == B1_Y && (onBridge || cheb <= 7)) {
			return cheb <= 5 ? Part.BOILER_CONCRETE : Part.BOILER_GRATE;
		}
		if (y == B1_Y + 1 && cheb <= 7) {
			if (lx == CENTER && lz == CENTER) return Part.SAFE_B1;
			if (ax == 4 && az == 4) return Part.BOILER_BRICK;
			if (lx == CENTER - 4 && lz == CENTER) return Part.BOILER_LOCKER;
			if (lx == CENTER + 4 && lz == CENTER) return Part.BOILER_LOCKER;
		}
		if (cheb <= 7 && ax == 4 && az == 4 && y >= B1_Y + 2 && y <= B1_Y + 6) {
			return Part.BOILER_PIPE_Y;
		}
		if (y == B1_Y + 1 && onBridge && (ax == 2 || az == 2) && cheb > 7) return Part.BRASS_GATE;

		// 1F (y=32): grand marble sky-bridges + octagonal Central Reception Rotunda (cheb <= 8, ax+az <= 13)
		boolean onF1Rotunda = cheb <= 8 && (ax + az) <= 13;
		if (y == F1_Y && (onBridge || onF1Rotunda)) {
			if (onF1Rotunda) return ((lx + lz) & 1) == 0 ? Part.MARBLE_WHITE : Part.MARBLE_RED;
			return (ax == 0 || az == 0) ? Part.CARPET_SCARLET : Part.MARBLE_WHITE;
		}
		if (y == F1_Y + 1) {
			if (lx == CENTER && lz == CENTER) return Part.DINING_TABLE;
			if (lx == CENTER && lz == CENTER + 3) return Part.PLAQUE_1F;
			if (lx == CENTER - 3 && lz == CENTER) return Part.PHONOGRAPH;
			if (lx == CENTER + 3 && lz == CENTER) return Part.DINING_TABLE;
			if (ax == 5 && az == 5) return Part.POTTED_PALM;
			if (lx == CENTER - 2 && lz == CENTER - 2) return Part.CHAIR_SOUTH;
			if (lx == CENTER + 2 && lz == CENTER - 2) return Part.CHAIR_WEST;
			if (onBridge && (ax == 2 || az == 2) && !onF1Rotunda) return Part.BRASS_GATE;
			if (onF1Rotunda && !onBridge && (cheb == 8 || ax + az == 13)) return Part.BRASS_GATE;
		}
		if (y == F1_Y + 2) {
			if (lx == CENTER && lz == CENTER) return Part.BANKER_LAMP;
			if (lx == CENTER + 3 && lz == CENTER) return Part.SERVICE_BELL;
		}

		// 3F (y=54): four suspended banquet sky-bridges + floating midnight-banquet dais (cheb <= 7, ax+az <= 11)
		boolean onF3Dais = cheb <= 7 && (ax + az) <= 11;
		if (y == F3_Y && (onBridge || onF3Dais)) {
			return (ax == 0 || az == 0 || cheb <= 4) ? Part.CARPET_SCARLET : Part.WALNUT_FLOOR;
		}
		if (y == F3_Y + 1) {
			if (lx == CENTER && lz == CENTER) return Part.DINING_TABLE;
			if (lx == CENTER - 2 && lz == CENTER) return Part.CHAIR_EAST;
			if (lx == CENTER + 2 && lz == CENTER) return Part.CHAIR_WEST;
			if (lx == CENTER && lz == CENTER - 2) return Part.CHAIR_SOUTH;
			if (lx == CENTER && lz == CENTER + 2) return Part.CHAIR_NORTH;
			if (lx == CENTER - 4 && lz == CENTER - 2) return Part.BREAKFAST_CART;
			if (lx == CENTER + 4 && lz == CENTER + 2) return Part.BREAKFAST_CART;
			if (lx == CENTER + 4 && lz == CENTER - 2) return Part.PHONOGRAPH;
			if (ax == 4 && az == 4) return Part.POTTED_PALM;
			if (onBridge && (ax == 2 || az == 2) && !onF3Dais) return Part.BRASS_GATE;
			if (onF3Dais && !onBridge && (cheb == 7 || ax + az == 11)) return Part.BRASS_GATE;
		}
		if (y == F3_Y + 2 && lx == CENTER && lz == CENTER) return Part.BANKER_LAMP;

		// 4F (y=74): Observation Deck sky-bridges + octagonal central viewing platform (cheb <= 8, ax+az <= 13)
		boolean onF4Deck = cheb <= 8 && (ax + az) <= 13;
		if (y == F4_Y && (onBridge || onF4Deck)) {
			if (onF4Deck) return ((lx + lz) & 1) == 0 ? Part.MARBLE_WHITE : Part.WALNUT_FLOOR;
			return (ax == 0 || az == 0) ? Part.CARPET_SCARLET : Part.MARBLE_WHITE;
		}
		if (y == F4_Y + 1) {
			if (lx == CENTER && lz == CENTER + 3) return Part.PLAQUE_4F;
			if ((lx == CENTER - 3 || lx == CENTER + 3) && lz == CENTER) return Part.SAFE_4F;
			if (lx == CENTER && lz == CENTER - 5) return Part.ELEVATOR_3;
			if (ax == 5 && az == 5) return Part.POTTED_PALM;
			if (lx == CENTER - 3 && lz == CENTER + 3) return Part.DINING_TABLE;
			if (lx == CENTER + 3 && lz == CENTER + 3) return Part.GRANDFATHER_CLOCK;
			if (onBridge && (ax == 2 || az == 2) && !onF4Deck) return Part.BRASS_GATE;
			if (onF4Deck && !onBridge && (cheb == 8 || ax + az == 13)) return Part.BRASS_GATE;
		}
		if (y == F4_Y + 2) {
			if (lx == CENTER && lz == CENTER - 5) return Part.ELEVATOR_3;
			if (lx == CENTER - 3 && lz == CENTER + 3) return Part.ROTARY_PHONE;
		}

		// Colossal 3-tier central chandelier dropping from skylight dome (y=107 down to y=84)
		if (ax == 0 && az == 0 && y >= 84 && y < DOME_Y) {
			return y == 84 ? Part.CHANDELIER_LIT : Part.BRASS_GATE;
		}
		if (y == 94 && cheb == 4 && (ax == 0 || az == 0 || ax == az)) return Part.CHANDELIER_LIT;
		if (y == 90 && cheb == 3 && (ax == 0 || az == 0 || ax == az)) return Part.CHANDELIER_LIT;
		if (y == 86 && cheb == 2 && (ax == 0 || az == 0)) return Part.CHANDELIER_LIT;

		return Part.AIR;
	}

	private static Part suspendedCagePart(int lx, int y, int lz) {
		for (CageSpec c : CAGES) {
			int dx = lx - c.cx();
			int dz = lz - c.cz();
			int adx = Math.abs(dx);
			int adz = Math.abs(dz);

			// Brass hoist cable rising straight up to the skylight dome
			if (adx == 0 && adz == 0 && y > c.cy() + 4 && y < DOME_Y) {
				return Part.BRASS_GATE;
			}

			// Narrow iron-grate maintenance catwalk from perimeter gallery (cheb=34) to the cage door
			boolean onWestBridge = c.bridgeDir() == Direction.WEST && lx >= CENTER - 34 && lx < c.cx() - 2 && adz <= 1;
			boolean onEastBridge = c.bridgeDir() == Direction.EAST && lx <= CENTER + 34 && lx > c.cx() + 2 && adz <= 1;
			if (onWestBridge || onEastBridge) {
				if (y == c.cy()) return Part.BOILER_GRATE;
				if (y == c.cy() + 1 && adz == 1) return Part.BRASS_GATE;
				if (y >= c.cy() + 1 && y <= c.cy() + 3) return Part.AIR;
			}

			// Inside the 5x5x5 vintage brass elevator cage
			if (adx <= 2 && adz <= 2 && y >= c.cy() && y <= c.cy() + 4) {
				if (y == c.cy()) return Part.WALNUT_FLOOR;
				if (y == c.cy() + 4) return Part.COFFER;
				if (y == c.cy() + 3 && adx == 0 && adz == 0) return Part.CHANDELIER_DIM;
				// Interior loot & storytelling props inside each cage
				if (y == c.cy() + 1 && adx == 0 && adz == 0) {
					return switch (c.id()) {
						case 0 -> Part.SUITCASE_CAGE;
						case 1 -> Part.PHONOGRAPH;
						case 2 -> Part.SAFE_CAGE;
						default -> Part.PLAQUE_CAGE;
					};
				}
				if (y == c.cy() + 1 && c.id() == 1 && dx == -1 && dz == 1) return Part.SUITCASE_CAGE;
				if (y == c.cy() + 1 && c.id() == 3 && dx == 1 && dz == -1) return Part.SUITCASE_CAGE;

				// Leave an open doorway on the side facing the maintenance catwalk
				boolean doorFace = (c.bridgeDir() == Direction.WEST && dx == -2 && adz == 0)
						|| (c.bridgeDir() == Direction.EAST && dx == 2 && adz == 0);
				if (doorFace && y >= c.cy() + 1 && y <= c.cy() + 2) {
					return Part.AIR;
				}
				if (adx == 2 || adz == 2) {
					return (adx == 2 && adz == 2) ? Part.WOOD_PANEL : Part.BRASS_GATE;
				}
				return Part.AIR;
			}
		}
		return null;
	}

	private static BlockState toBlockState(Part part) {
		return switch (part) {
			case AIR -> Blocks.AIR.defaultBlockState();
			case BEDROCK -> Blocks.BEDROCK.defaultBlockState();
			case WATER -> Blocks.WATER.defaultBlockState();
			case BOILER_BRICK -> Level5Blocks.BOILER_BRICK.defaultBlockState();
			case BOILER_CONCRETE -> Level5Blocks.BOILER_CONCRETE.defaultBlockState();
			case BOILER_GRATE -> Level5Blocks.BOILER_FLOOR_GRATE.defaultBlockState();
			case BOILER_PIPE_Y -> Level5Blocks.BOILER_PIPE_LAGGED.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
			case BOILER_LOCKER -> Level5Blocks.BOILER_LOCKER.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			case MARBLE_WHITE -> Level5Blocks.HOTEL_MARBLE_WHITE.defaultBlockState();
			case MARBLE_RED -> Level5Blocks.HOTEL_MARBLE_RED.defaultBlockState();
			case CARPET_SCARLET -> Level5Blocks.HOTEL_CARPET_SCARLET.defaultBlockState();
			case WALNUT_FLOOR -> Level5Blocks.HOTEL_WALNUT_FLOOR.defaultBlockState();
			case WOOD_PANEL -> Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
			case WAINSCOT -> Level5Blocks.HOTEL_WAINSCOT.defaultBlockState();
			case DAMASK_RED -> Level5Blocks.HOTEL_DAMASK_RED.defaultBlockState();
			case GILDED_MOLDING -> Level5Blocks.HOTEL_GILDED_MOLDING.defaultBlockState();
			case COFFER -> Level5Blocks.HOTEL_COFFER.defaultBlockState();
			case BEVERLY_GOLD -> Level5Blocks.BEVERLY_CEILING_GOLD.defaultBlockState();
			case BEVERLY_SKYLIGHT -> Level5Blocks.BEVERLY_SKYLIGHT.defaultBlockState();
			case ARCHED_GLASS -> Level5Blocks.HOTEL_ARCHED_GLASS.defaultBlockState();
			case BRASS_GATE -> Level5Blocks.HOTEL_BRASS_GATE.defaultBlockState();
			case CHANDELIER_LIT -> Level5Blocks.HOTEL_CHANDELIER_IRON_LIT.defaultBlockState();
			case CHANDELIER_DIM -> Level5Blocks.HOTEL_CHANDELIER_IRON_DIM.defaultBlockState();
			case STAIR_SOUTH -> Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
			case STAIR_NORTH -> Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
			case STAIR_EAST -> Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
			case LADDER_SOUTH -> Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
			case LADDER_NORTH -> Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
			case DINING_TABLE -> Level5Blocks.HOTEL_PEDESTAL_TABLE.defaultBlockState();
			case BANKER_LAMP -> Level5Blocks.HOTEL_BANKER_LAMP.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			case ROTARY_PHONE -> Level5Blocks.HOTEL_ROTARY_PHONE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			case SERVICE_BELL -> Level5Blocks.HOTEL_SERVICE_BELL.defaultBlockState();
			case CHAIR_NORTH -> Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.NORTH);
			case CHAIR_SOUTH -> Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			case CHAIR_EAST -> Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
			case CHAIR_WEST -> Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
			case POTTED_PALM -> Level5Blocks.HOTEL_POTTED_PALM.defaultBlockState();
			case PHONOGRAPH -> Level5Blocks.HOTEL_PHONOGRAPH.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			case GRANDFATHER_CLOCK -> Level5Blocks.HOTEL_GRANDFATHER_CLOCK.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			case BOOKCASE -> Level5Blocks.HOTEL_BOOKCASE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			case BREAKFAST_CART -> Level5Blocks.HOTEL_BREAKFAST_CART.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			case SUITCASE_CAGE -> Level5Blocks.HOTEL_SUITCASE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			case PLAQUE_1F, PLAQUE_4F, PLAQUE_CAGE -> Level5Blocks.BEVERLY_SILVER_PLAQUE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			case SAFE_B1, SAFE_4F, SAFE_CAGE -> Level5Blocks.HOTEL_ROOM_SAFE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			case ELEVATOR_3 -> Level5Blocks.HOTEL_ELEVATOR_3.defaultBlockState();
		};
	}
}
