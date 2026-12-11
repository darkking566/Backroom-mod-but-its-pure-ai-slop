package dev.noclip.backrooms.skybreak;

/**
 * Pure geometry for the Skybreak meadow scene: flat shadowed grassland, the glowing golden sunlit strip where the
 * diagonal rainbow god rays strike the plain, and five receding high-voltage power pylons on the right horizon.
 */
public final class SkybreakLayout {
	public static final int GROUND_Y = 64;
	public static final int MIN_Y = 0;
	public static final int HEIGHT = 384;

	/** Spawn on a sweeping foreground meadow rise looking due North (-Z) toward the vast sunlit valley & colossal sky rift. */
	public static final double SPAWN_X = 0.5;
	public static final double SPAWN_Y = 70.0;
	public static final double SPAWN_Z = 42.5;
	public static final float SPAWN_YAW = 180.0F;
	public static final float SPAWN_PITCH = -16.0F;

	/** Center of the vast golden sunlit meadow strip on the horizon. */
	public static final double SUN_CENTER_X = -18.0;
	public static final double SUN_CENTER_Z = -84.0;

	/** Initial anchor position for the 3D sky canopy & volumetric god-ray phenomenon entity (tracks player chunk). */
	public static final double ANCHOR_X = 0.5;
	public static final double ANCHOR_Y = GROUND_Y + 1.0;
	public static final double ANCHOR_Z = -20.0;

	public record PylonSpec(int x, int z, int height) {
	}

	/** Five colossal 62-block-tall 500kV steel lattice transmission towers receding into the blue mist on the right horizon. */
	public static final PylonSpec[] PYLONS = {
			new PylonSpec(78, -42, 62),
			new PylonSpec(70, -88, 62),
			new PylonSpec(64, -138, 62),
			new PylonSpec(59, -192, 62),
			new PylonSpec(55, -250, 62)
	};

	/** Gentle sweeping meadow rise near spawn (y=69) sloping smoothly down over 48 blocks to the flat vista plain (y=64). */
	public static int groundY(int x, int z) {
		if (z <= -8) return GROUND_Y;
		if (z >= 40) return GROUND_Y + 5;
		double t = (z + 8.0) / 48.0;
		double smooth = t * t * (3.0 - 2.0 * t);
		return GROUND_Y + (int) Math.round(smooth * 5.0);
	}

	public enum TurfZone {
		SHADOW,
		EDGE,
		SUNLIT
	}

	public enum PylonPart {
		NONE,
		LATTICE,
		CROSSARM
	}

	private SkybreakLayout() {
	}

	/** Determines whether a meadow coordinate lies in the deep cloud shadow, penumbra edge, or vast glowing golden beam. */
	public static TurfZone turfZone(int x, int z) {
		// Vast horizontal sunlit meadow strip (~156 blocks wide, ~46 blocks deep)
		double dx = x - SUN_CENTER_X;
		double dz = z - SUN_CENTER_Z;
		double rx = dx * 0.996 + dz * 0.087;
		double rz = -dx * 0.087 + dz * 0.996;
		double dMain = Math.hypot(rx / 78.0, rz / 23.0);

		// Secondary sunlit sliver on the far-left horizon (matching bottom-left of reference image)
		double dLeft = Math.hypot((x + 114.0) / 30.0, (z + 74.0) / 8.5);

		double d = Math.min(dMain, dLeft);
		if (d < 0.78) return TurfZone.SUNLIT;
		if (d < 1.04) return TurfZone.EDGE;
		return TurfZone.SHADOW;
	}

	/** Deterministic grass density hash so the shadowed foreground feels lush and wind-swept without cluttering pylon feet. */
	public static int grassKind(int x, int z) {
		if (nearPylonBase(x, z)) return 0;
		long h = (x * 341873128712L) ^ (z * 132897987541L) ^ 0x5B13A9L;
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		int r = (int) ((h ^ (h >>> 31)) & 0xFF);
		if (r < 42) return 0;
		if (r < 178) return 1;
		return 2;
	}

	private static boolean nearPylonBase(int x, int z) {
		for (PylonSpec p : PYLONS) {
			if (Math.abs(x - p.x) <= 6 && Math.abs(z - p.z) <= 6) return true;
		}
		return false;
	}

	/** Returns the colossal 500kV steel pylon lattice/crossarm block at world (x, y, z), or NONE. */
	public static PylonPart pylonPartAt(int x, int y, int z) {
		int dy = y - (GROUND_Y + 1);
		if (dy < 0 || dy > 72) return PylonPart.NONE;
		for (PylonSpec p : PYLONS) {
			int dx = x - p.x;
			int dz = z - p.z;
			if (Math.abs(dx) > 18 || Math.abs(dz) > 6) continue;
			PylonPart part = singlePylon(dx, dy, dz, p.height);
			if (part != PylonPart.NONE) return part;
		}
		return PylonPart.NONE;
	}

	private static PylonPart singlePylon(int dx, int dy, int dz, int h) {
		if (dy >= h) return PylonPart.NONE;
		int adx = Math.abs(dx);
		int adz = Math.abs(dz);

		// 1. Wide splayed 4-leg truss base tapering smoothly up to the tower waist (dy = 0..41)
		if (dy < 42) {
			int r = dy < 8 ? 5 : dy < 16 ? 4 : dy < 24 ? 3 : dy < 32 ? 2 : 1;
			// Four massive corner steel legs
			if (adx == r && adz == r) return PylonPart.LATTICE;
			// Horizontal steel tie-ring & perimeter X-bracing at each tier transition
			if ((dy == 8 || dy == 16 || dy == 24 || dy == 32) && ((adx == r && adz <= r) || (adz == r && adx <= r))) {
				return PylonPart.LATTICE;
			}
			// Internal cross-bracing struts halfway between tiers
			if ((dy == 4 || dy == 12 || dy == 20 || dy == 28) && ((adx == r && adz == r - 1) || (adz == r && adx == r - 1))) {
				return PylonPart.LATTICE;
			}
		}

		// 2. Towering upper lattice mast (dy = 42..h-1)
		if (dy >= 42) {
			if (dy < h - 6) {
				if (adx <= 1 && adz <= 1 && (adx == 1 || adz == 1 || (dy & 3) == 0)) return PylonPart.LATTICE;
			} else {
				// Slender tapered lightning-arrestor peak
				if (dx == 0 && dz == 0) return PylonPart.LATTICE;
			}
		}

		// 3. Three colossal cantilevered steel cross-arms (27 / 33 / 23 blocks wide) with upper support chords
		if (adz == 0) {
			// Lower cross-arm (dy = 35, span -13..+13)
			if (dy == 35 && adx <= 13) return PylonPart.CROSSARM;
			if (dy == 36 && adx <= 8) return PylonPart.CROSSARM;
			// Middle cross-arm — widest (dy = 45, span -16..+16)
			if (dy == 45 && adx <= 16) return PylonPart.CROSSARM;
			if (dy == 46 && adx <= 10) return PylonPart.CROSSARM;
			// Upper cross-arm (dy = 54, span -11..+11)
			if (dy == 54 && adx <= 11) return PylonPart.CROSSARM;
			if (dy == 55 && adx <= 6) return PylonPart.CROSSARM;
		}
		return PylonPart.NONE;
	}
}
