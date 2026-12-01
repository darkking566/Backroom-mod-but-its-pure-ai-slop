package dev.noclip.backrooms.org.meg;

/**
 * What stands round M.E.G.'s headquarters outside the building, as plain numbers: a forecourt with the M.E.G. emblem
 * and flagpoles under the entrance canopy, the front's relief and lettering, and an avenue with sodium lamps down to
 * the welded-shut gate in the wall. The research grounds of the Frontrooms (power plant, cooling towers, water tower,
 * silos, radio mast, car park, guard towers) went with them on 2026-12-01 (docs/1-遊戲玩法/組織與總部維度.md): that
 * ground is left free for people to build on. Nothing here touches Minecraft's blocks; MegZone picks them.
 */
public final class MegForecourt {
	/** What a block of the grounds is. */
	public enum Part {
		NONE, AIR, ASPHALT, LINE, SIDEWALK, PRECAST, RIBBON, STEEL, SIGN, BAND, CONCRETE, WATER, LIGHT, SODIUM, FLOODLIGHT,
		RED_LIGHT, BARS, POLE,
		LETTER, FLAG, FLAG_HOIST, FLAG_STRIPE, FLAG_STRIPE_HOIST
	}

	private static final int G = MegGrounds.GROUND;
	private MegForecourt() {
	}

	/** The highest block the grounds put in a column (the ground's own height when there is nothing). */
	public static int top(int x, int z) {
		if (gate(x, z)) return G + 22;
		if (z > InstituteLayout.MAX_Z && z <= 43 && x >= -48 && x <= 47) return InstituteLayout.ROOF + 3;
		return G + 14;
	}

	/** Whether something of the grounds (not only paving) stands in or near a block area: no trees grow there. */
	public static boolean busy(int x0, int z0, int x1, int z1) {
		int pad = 6;
		if (overlaps(x0, z0, x1, z1, -48, 36, 47, 37, pad)) return true;                 // the front's relief
		if (overlaps(x0, z0, x1, z1, -30, 36, 29, 60, pad)) return true;                 // forecourt
		if (overlaps(x0, z0, x1, z1, -9, 57, 8, MegGrounds.WALL_IN, pad)) return true;  // avenue
		return false;
	}

	private static boolean overlaps(int x0, int z0, int x1, int z1, int ax0, int az0, int ax1, int az1, int pad) {
		return x1 >= ax0 - pad && x0 <= ax1 + pad && z1 >= az0 - pad && z0 <= az1 + pad;
	}

	/** Whether a block is part of something built on the grounds (which nobody may break): not the paving's soil. */
	public static boolean structure(int x, int y, int z) {
		Part part = part(x, y, z);
		return part != Part.NONE && part != Part.AIR && part != Part.WATER;
	}

	/** The south gate: the stretch of the quarantine wall the avenue runs into, welded shut. */
	private static boolean gate(int x, int z) {
		return Math.abs(x) <= 9 && z > 0 && MegGrounds.wall(x, z);
	}

	/** What the grounds put at a block, or {@link Part#NONE} where it is up to the terrain (or the wall, or the building). */
	public static Part part(int x, int y, int z) {
		if (y < G) return Part.NONE;
		if (gate(x, z)) return gateBlock(x, y);
		Part part;
		if ((part = front(x, y, z)) != null) return part;
		if ((part = canopy(x, y, z)) != null) return part;
		if ((part = forecourt(x, y, z)) != null) return part;
		if ((part = avenue(x, y, z)) != null) return part;
		return Part.NONE;
	}

	/** The gate: steel leaves with hazard bands, as tall as two floors, a floodlight on each side. */
	private static Part gateBlock(int x, int y) {
		int h = y - G;
		if (h == 0) return Part.ASPHALT;
		if (h > 20) return Part.NONE;
		if (Math.abs(x) == 9) return h == 20 ? Part.FLOODLIGHT : Part.CONCRETE;
		if (x == 0 || x == -1) return Part.STEEL;
		return h % 5 == 0 ? Part.BAND : Part.STEEL;
	}

	/** "M.E.G." in half-block dots, twice as fine as the wall: two columns and two rows to a block. */
	private static final String[] LETTERS = {
			"##......##......########........######............",
			"###....###......########......##########..........",
			"####..####......##...........###.....###..........",
			"##.####.##......##...........##...................",
			"##..##..##......#######......##...................",
			"##......##......#######......##....#####..........",
			"##......##......##...........##....#####..........",
			"##......##......##...........###......##..........",
			"##......##..##..########..##..##########..##......",
			"##......##..##..########..##....######....##......",
	};
	private static final int LETTER_X = -11, LETTER_TOP = 77;

	/** Which quarters of a block of the lettering are filled: 1 top left, 2 top right, 4 bottom left, 8 bottom right. */
	static int letterBits(int x, int y) {
		int col = (x - LETTER_X) * 2, row = (LETTER_TOP - y) * 2, bits = 0;
		if (col < 0 || row < 0 || col >= LETTERS[0].length() || row >= LETTERS.length) return 0;
		for (int i = 0; i < 4; i++) if (LETTERS[row + i / 2].charAt(col + i % 2) == '#') bits |= 1 << i;
		return bits;
	}

	/**
	 * What stands out from the south front, so it is not one flat wall: a portal two blocks deep round the entrance and
	 * the raised lettering, fins on the pilasters, a ledge over each row of windows, a plinth.
	 */
	private static Part front(int x, int y, int z) {
		int face = InstituteLayout.MAX_Z + 1, top = InstituteLayout.ROOF + 3, h = y - G;
		if ((z != face && z != face + 1) || x < InstituteLayout.MIN_X || x > InstituteLayout.MAX_X || h < 1 || y > top) return null;
		if (x >= -16 && x <= 15) {
			if (x <= -15 || x >= 14 || y > InstituteLayout.ROOF) return y == top ? Part.STEEL : Part.PRECAST;
			return z == face && letterBits(x, y) != 0 ? Part.LETTER : null;
		}
		// The forecourt's two lamps stand here.
		if (z != face || x == -26 || x == 25 || y > InstituteLayout.ROOF + 2) return null;
		if (Math.floorMod(x, 8) == 0 || x == InstituteLayout.MAX_X) return Part.PRECAST;
		if (h == 1) return Part.CONCRETE;
		return h % 6 == 4 && y < InstituteLayout.ROOF ? Part.STEEL : null;
	}

	/** The entrance canopy: a deep precast slab with a dark fascia on two steel columns, lit underneath. */
	private static Part canopy(int x, int y, int z) {
		if (x < -12 || x > 11 || z < 36 || z > 43) return null;
		if (y == InstituteLayout.CEILING) return Math.floorMod(x, 4) == 1 && (z == 38 || z == 41) ? Part.LIGHT : Part.PRECAST;
		if (y == InstituteLayout.CEILING + 1 && z == 43) return Part.STEEL;
		if ((x == -12 || x == 11) && z == 43 && y > G && y < InstituteLayout.CEILING) return Part.STEEL;
		if (y == G && z <= 39) return Part.SIDEWALK;
		return null;
	}

	/** The forecourt: paving slabs, the emblem set into them, flagpoles at the far edge, lamps at the corners. */
	private static Part forecourt(int x, int y, int z) {
		if (x < -26 || x > 25 || z < 36 || z > 56) return null;
		int h = y - G;
		double r = Math.hypot(x + 0.5, z - 46.5);
		if (h == 0) {
			if (r <= 6.2) return r >= 4.6 ? Part.STEEL : r >= 1.6 && r <= 2.6 ? Part.PRECAST : Part.SIGN;
			return Part.SIDEWALK;
		}
		for (int pole : new int[] {-20, -16, 15, 19}) {
			if (x == pole && z == 54) return h <= 12 ? Part.POLE : null;
			if (z == 54 && x > pole && x <= pole + 3 && h >= 10 && h <= 12) {
				if (x == pole + 1) return h == 11 ? Part.FLAG_STRIPE_HOIST : Part.FLAG_HOIST;
				return h == 11 ? Part.FLAG_STRIPE : Part.FLAG;
			}
		}
		for (int[] lamp : new int[][] {{-26, 36}, {25, 36}, {-26, 56}, {25, 56}}) {
			if (x == lamp[0] && z == lamp[1]) return h <= 6 ? Part.POLE : h == 7 ? Part.SODIUM : null;
		}
		return null;
	}

	/** The avenue: two lanes and a dashed line, kerbs, sodium lamps every sixteen blocks. */
	private static Part avenue(int x, int y, int z) {
		if (z < 57 || x < -8 || x > 7 || !MegGrounds.grounds(x, z)) return null;
		int h = y - G;
		if (h == 0) {
			if (x <= -6 || x >= 5) return Part.SIDEWALK;
			if ((x == -1 || x == 0) && Math.floorMod(z, 8) < 4) return Part.LINE;
			return Part.ASPHALT;
		}
		if ((x == -8 || x == 7) && Math.floorMod(z, 16) == 0) return h <= 6 ? Part.POLE : h == 7 ? Part.SODIUM : null;
		return null;
	}
}
