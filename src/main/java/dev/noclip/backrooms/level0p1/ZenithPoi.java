package dev.noclip.backrooms.level0p1;

import static dev.noclip.backrooms.level0p1.ZenithLayout.Kind.*;

import dev.noclip.backrooms.level0p1.ZenithLayout.Kind;

/**
 * The twenty points of interest of Level 0.1 (docs/5-樓層/002-Level0.1-天頂站（興趣點）.md): a plain single room whose
 * furniture is replaced by one small scene. Like the rest of the plan these are pure functions of the seed.
 * Every scene stays in the four 4x4 corners, so the cross lanes between the doors are always clear.
 */
enum ZenithPoi {
	// Common: furniture to take apart
	ABANDONED_MEAL(Tier.COMMON,
			p(0, 1, 1, 1, TABLE), p(0, 1, 1, 2, DISHES), p(0, 2, 1, 1, TABLE), p(0, 2, 1, 2, DISHES),
			p(0, 1, 2, 1, WOOD_CHAIR), p(0, 2, 2, 1, WOOD_CHAIR), p(1, 0, 0, 1, COUNTER), p(1, 0, 0, 2, MICROWAVE), p(1, 1, 0, 1, FRIDGE)),
	CHARGING_BAY(Tier.COMMON,
			p(0, 1, 0, 2, FUSE_BOX), p(0, 2, 0, 2, FUSE_BOX), p(0, 0, 0, 1, SERVER), p(0, 1, 1, 6, CABLES), p(0, 2, 1, 6, CABLES),
			p(0, 2, 1, 5, CABLES), p(1, 0, 0, 1, CRATE), p(1, 1, 0, 1, FAN)),
	SUPPLY_STACK(Tier.COMMON,
			p(0, 0, 0, 1, CRATE), p(0, 0, 0, 2, CRATE), p(0, 0, 0, 3, CRATE), p(0, 1, 0, 1, CRATE), p(0, 1, 0, 2, CRATE),
			p(0, 2, 0, 1, CRATE), p(0, 0, 1, 1, CRATE), p(0, 2, 2, 1, CRATE), p(3, 0, 0, 1, CRATE), p(3, 1, 0, 1, LOCKER)),
	FIRST_AID(Tier.COMMON,
			p(0, 1, 0, 2, FIRST_AID_KIT), p(0, 3, 0, 1, DISPENSER), p(0, 1, 1, 1, BENCH), p(1, 0, 0, 1, BED), p(1, 1, 0, 2, FIRST_AID_KIT)),
	DRY_GARDEN(Tier.COMMON,
			p(0, 0, 0, 1, PLANTER), p(0, 1, 0, 1, PLANTER), p(0, 2, 0, 1, PLANTER), p(0, 0, 1, 1, PLASTIC_PLANT),
			p(0, 0, 2, 1, PLASTIC_PLANT), p(0, 3, 0, 1, TANK), p(1, 0, 0, 1, PLASTIC_PLANT), p(1, 1, 1, 1, FAN)),
	LATE_SHIFT(Tier.COMMON,
			p(0, 1, 0, 1, COUNTER), p(0, 1, 0, 2, COMPUTER), p(0, 2, 0, 1, COUNTER), p(0, 2, 0, 2, PHONE), p(0, 1, 1, 1, OFFICE_CHAIR),
			p(0, 3, 0, 1, LOCKER), p(1, 1, 0, 1, DESK), p(1, 1, 0, 2, FRAME), p(1, 1, 1, 1, OFFICE_CHAIR)),

	// Uncommon: a supply crate among it
	BIVOUAC(Tier.UNCOMMON,
			p(0, 0, 0, 1, BED), p(0, 0, 2, 1, MATS), p(0, 2, 0, 1, SUPPLY_LOOT), p(0, 2, 2, 1, WOOD_CHAIR),
			p(1, 0, 0, 1, CRATE), p(1, 0, 0, 2, PHONE), p(3, 1, 0, 1, FAN)),
	ROBOT_SCRAPYARD(Tier.UNCOMMON,
			p(0, 0, 0, 1, BROKEN_CONSOLE), p(0, 1, 0, 1, BROKEN_CONSOLE), p(0, 0, 1, 1, CRATE), p(0, 0, 0, 2, COMPUTER_DAMAGED),
			p(0, 2, 1, 1, SLAG), p(0, 1, 2, 1, SLAG), p(0, 1, 1, 6, CABLES), p(1, 1, 0, 2, FUSE_BOX), p(1, 0, 0, 1, SUPPLY_LOOT)),
	BNTG_DROP(Tier.UNCOMMON,
			p(0, 0, 0, 1, CRATE), p(0, 0, 0, 2, CRATE), p(0, 1, 0, 1, SUPPLY_LOOT), p(0, 2, 0, 1, CRATE), p(0, 0, 2, 1, SUPPLY_LOOT),
			p(1, 0, 0, 1, LOCKER), p(1, 2, 0, 1, COUNTER), p(1, 2, 0, 2, PHONE)),
	BROADCAST_DESK(Tier.UNCOMMON,
			p(0, 0, 0, 1, CONSOLE), p(0, 1, 0, 1, CONSOLE), p(0, 2, 0, 1, CONSOLE), p(0, 0, 0, 2, CRT), p(0, 2, 0, 2, CRT),
			p(0, 1, 0, 3, SCREEN), p(0, 1, 1, 1, OFFICE_CHAIR), p(1, 0, 0, 1, SERVER), p(1, 0, 0, 2, SERVER), p(3, 0, 0, 1, SUPPLY_LOOT)),
	WILD_HYDROPONICS(Tier.UNCOMMON,
			p(0, 0, 0, 1, RACK), p(0, 0, 0, 2, RACK), p(0, 1, 0, 1, LEAVES), p(0, 1, 0, 2, LEAVES), p(0, 0, 1, 1, LEAVES),
			p(0, 2, 0, 1, CRYSTAL_NODE), p(0, 1, 1, 6, VINES), p(0, 1, 1, 5, VINES), p(0, 2, 2, 6, VINES),
			p(1, 0, 0, 1, TANK), p(1, 1, 0, 1, SUPPLY_LOOT)),
	BLACKOUT_SHELTER(Tier.UNCOMMON,
			p(0, 2, 0, 1, LOCKER), p(0, 2, 1, 1, LOCKER), p(0, 0, 0, 1, BENCH), p(0, 1, 0, 1, SUPPLY_LOOT), p(0, 0, 0, 3, FRAME),
			p(0, 1, 1, 6, ORB), p(1, 0, 0, 1, WARDROBE), p(1, 1, 0, 2, FIRST_AID_KIT)),

	// Rare: behind a lock (crowbar or lockpick)
	SECURITY_STORE(Tier.RARE,
			p(0, 0, 0, 1, LOCKER), p(0, 0, 0, 2, LOCKER), p(0, 1, 0, 1, ARMORY_LOOT), p(0, 2, 0, 1, LOCKER), p(0, 2, 0, 2, LOCKER),
			p(0, 0, 2, 1, WEIGHTS), p(1, 1, 0, 2, FIRST_AID_KIT), p(1, 0, 0, 1, CRATE), p(3, 0, 0, 1, CONSOLE)),
	MEG_SURVEY_POST(Tier.RARE,
			p(0, 0, 0, 1, COUNTER), p(0, 0, 0, 2, COMPUTER), p(0, 1, 0, 1, COUNTER), p(0, 1, 0, 2, PHONE), p(0, 0, 1, 1, OFFICE_CHAIR),
			p(0, 2, 0, 1, SCREEN), p(1, 0, 0, 1, ARMORY_LOOT), p(1, 2, 0, 1, SUPPLY_LOOT), p(2, 0, 0, 1, BED), p(3, 1, 1, 1, REMAINS)),
	QUARANTINE(Tier.RARE,
			p(0, 3, 0, 1, WINDOW), p(0, 3, 0, 2, WINDOW), p(0, 3, 1, 1, WINDOW), p(0, 3, 1, 2, WINDOW), p(0, 3, 2, 1, WINDOW),
			p(0, 3, 2, 2, WINDOW), p(0, 0, 0, 1, BED), p(0, 1, 1, 1, REMAINS), p(0, 0, 1, 2, FIRST_AID_KIT),
			p(1, 0, 0, 1, CONSOLE), p(1, 1, 0, 1, ARMORY_LOOT)),
	LAST_WATCH(Tier.RARE,
			p(0, 1, 1, 1, REMAINS), p(0, 0, 0, 1, DESK), p(0, 0, 0, 2, ITEMS), p(0, 1, 0, 2, COAT), p(0, 2, 0, 1, NOTES),
			p(1, 0, 0, 1, ARMORY_LOOT), p(2, 0, 0, 1, BUNK_BED), p(3, 0, 0, 1, SUPPLY_LOOT)),
	CRYSTAL_LEAK(Tier.RARE,
			p(0, 0, 0, 1, CRYSTAL_NODE), p(0, 1, 0, 1, CRYSTAL_NODE), p(0, 0, 1, 1, CRYSTAL_NODE), p(0, 0, 0, 2, CRYSTAL_NODE),
			p(0, 2, 1, 1, COMPUTER_DAMAGED), p(0, 1, 1, 6, CABLES), p(1, 0, 0, 1, ARMORY_LOOT), p(3, 0, 0, 1, CRYSTAL_NODE)),

	// Ultra rare: an anomaly vault (tier 2 keypad hacker)
	BRIDGE_REMNANT(Tier.ULTRA,
			p(0, 1, 1, 1, COIL), p(0, 1, 1, 2, COIL), p(0, 1, 1, 3, COIL), p(1, 1, 1, 1, COIL), p(1, 1, 1, 2, COIL), p(1, 1, 1, 3, COIL),
			p(2, 1, 1, 1, COIL), p(2, 1, 1, 2, COIL), p(3, 1, 1, 1, COIL), p(3, 1, 1, 2, COIL), p(0, 2, 0, 2, SCREEN), p(1, 2, 0, 2, SCREEN),
			p(0, 0, 0, 1, VAULT_LOOT), p(1, 0, 0, 1, NOTES)),
	RED_BLEED(Tier.ULTRA,
			p(0, 0, 0, 1, VAULT_LOOT), p(0, 1, 0, 1, RED_CLUSTER), p(0, 0, 1, 1, RED_CLUSTER), p(0, 2, 2, 1, RED_CLUSTER),
			p(0, 1, 1, 6, CABLES), p(1, 0, 0, 1, RED_CLUSTER), p(1, 1, 1, 1, REMAINS), p(2, 0, 0, 1, RED_CLUSTER), p(3, 1, 1, 1, RED_CLUSTER)),
	VALPRI_STUDY(Tier.ULTRA,
			p(0, 0, 0, 1, BED), p(0, 1, 0, 2, FRAME), p(0, 2, 0, 2, FRAME), p(0, 3, 0, 1, WARDROBE), p(0, 1, 1, 6, ORB),
			p(1, 0, 0, 1, DESK), p(1, 0, 0, 2, ITEMS), p(1, 1, 0, 2, COAT), p(1, 1, 1, 1, OFFICE_CHAIR), p(1, 2, 0, 1, NOTES),
			p(2, 0, 0, 1, VAULT_LOOT), p(3, 0, 0, 1, PLANTER), p(3, 1, 0, 1, TANK));

	/** Per mille of all points of interest that each one of a tier gets: 600 + 270 + 110 + 21, and the roll's last is the last one's. */
	enum Tier {
		COMMON(100), UNCOMMON(45), RARE(22), ULTRA(7);

		final int weight;

		Tier(int weight) {
			this.weight = weight;
		}
	}

	/** One block of a scene: which corner (0 the scene's main one), how far from the corner's two walls, how high. */
	private record Piece(int corner, int a, int b, int t, Kind kind) {
	}

	final Tier tier;
	private final Piece[] pieces;

	ZenithPoi(Tier tier, Piece... pieces) {
		this.tier = tier;
		this.pieces = pieces;
	}

	private static Piece p(int corner, int a, int b, int t, Kind kind) {
		return new Piece(corner, a, b, t, kind);
	}

	/** The point of interest for a roll of 0..999. */
	static ZenithPoi pick(int roll) {
		for (ZenithPoi poi : values()) {
			roll -= poi.tier.weight;
			if (roll < 0) return poi;
		}
		return VALPRI_STUDY;
	}

	/**
	 * What stands at (rx, rz, t) of the 12x12 room, walls included. {@code main} is the corner the scene starts in:
	 * bit 0 east, bit 1 south.
	 */
	int cell(int rx, int rz, int t, int main) {
		boolean west = rx < 6, north = rz < 6;
		// 0 against the wall, 3 next to the cross lane; 4 is the lane itself.
		int a = west ? rx - 1 : 10 - rx, b = north ? rz - 1 : 10 - rz;
		int corner = ((west ? 0 : 1) | (north ? 0 : 2)) ^ main;
		for (Piece piece : pieces) {
			if (piece.corner != corner || piece.a != a || piece.b != b || piece.t != t) continue;
			// Facing away from the wall it stands against; a chair turns round to face what is on that wall.
			int dir = a == 0 && b > 0 ? (west ? 1 : 3) : (north ? 2 : 0);
			if (piece.kind == OFFICE_CHAIR || piece.kind == WOOD_CHAIR) dir = (dir + 2) & 3;
			return ZenithLayout.of(piece.kind, dir);
		}
		return ZenithLayout.of(AIR);
	}
}
