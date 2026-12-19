package dev.noclip.backrooms.level13_fd;

import static dev.noclip.backrooms.level13_fd.Level13FdChunkGenerator.*;

import dev.noclip.backrooms.level13_fd.Level13FdPlan.LandmarkKind;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.LandmarkPlacement;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Pure deterministic 64x64 (2x2-cell) floating landmark generators for Level 13_fd:
 * <ul>
 *   <li>{@link LandmarkKind#ROTUNDA}: Grand Conservatory Rotunda (dy = -2..34)</li>
 *   <li>{@link LandmarkKind#SKY_RING}: Suspended Fog Sky-Ring (dy = -2..24)</li>
 *   <li>{@link LandmarkKind#FLORIST_GALLERIA}: Two-Story Blank Florist Galleria (dy = -2..18, zero glass)</li>
 * </ul>
 * All three preserve a pillarless floating void below {@code DECK_Y - 2} and connect seamlessly to
 * all 8 perimeter 7-block corridor stubs.
 */
final class Level13FdLandmarks {
	private static final double CENTER = 31.5;

	private Level13FdLandmarks() {
	}

	static BlockState blockAt(long seed, LandmarkPlacement lm, int gx, int dy, int gz) {
		if (dy < -2 || dy > lm.kind().maxDy) return AIR;
		return switch (lm.kind()) {
			case ROTUNDA -> rotundaBlock(seed, lm, gx, dy, gz);
			case SKY_RING -> skyRingBlock(seed, lm, gx, dy, gz);
			case FLORIST_GALLERIA -> galleriaBlock(seed, lm, gx, dy, gz);
		};
	}

	private static BlockState edgeCorridor(long seed, LandmarkPlacement lm, int gx, int dy, int gz) {
		if (dy > 9) return AIR;
		int cx = lm.anchorCellX() + (gx >> 5);
		int cz = lm.anchorCellZ() + (gz >> 5);
		return Level13FdChunkGenerator.corridorBlock(seed, cx, cz, gx & 31, gz & 31, dy, 0);
	}

	private static boolean inPerimeterLane(int gx, int gz) {
		return (gx >= 13 && gx <= 19) || (gx >= 45 && gx <= 51)
				|| (gz >= 13 && gz <= 19) || (gz >= 45 && gz <= 51);
	}

	private static boolean isPortalCoord(int gx, int gz) {
		boolean laneX = (gx >= 14 && gx <= 18) || (gx >= 46 && gx <= 50);
		boolean laneZ = (gz >= 14 && gz <= 18) || (gz >= 46 && gz <= 50);
		return laneX || laneZ;
	}

	private static boolean isCenterWalkLane(int gx, int gz) {
		return (gx >= 15 && gx <= 17) || (gx >= 47 && gx <= 49)
				|| (gz >= 15 && gz <= 17) || (gz >= 47 && gz <= 49);
	}

	private static BlockState variedFlora(long seed, int gx, int gz) {
		int b = Level13FdPlan.hashBucket(seed, gx, 1, gz, 12);
		if (b <= 2) return PLANT_ROSE;
		if (b <= 5) return PLANT_HYDRANGEA;
		if (b == 6 || b == 7) return PLANT_TALL_FERN;
		if (b == 8) return PLANT_ALLIUM;
		if (b == 9) return PLANT_DAISY;
		return PLANT_FERN;
	}

	// =========================================================================
	// 1. GRAND CONSERVATORY ROTUNDA (64x64, dy = -2..34)
	// =========================================================================
	private static BlockState rotundaBlock(long seed, LandmarkPlacement lm, int gx, int dy, int gz) {
		double dx = gx - CENTER;
		double dz = gz - CENTER;
		double r = Math.hypot(dx, dz);
		double angle = Math.atan2(dz, dx); // -PI..PI

		// Delegate outer zone outside drum to seamless connecting corridors
		if (r > 25.8) {
			return edgeCorridor(seed, lm, gx, dy, gz);
		}

		// Floating saucer underdeck (dy = -2..-1), zero blocks below dy = -2
		if (dy == -2) {
			return r <= 23.0 && ((gx + gz) % 4 == 0 || r <= 12.0) ? SUB_STONE : AIR;
		}
		if (dy == -1) {
			return r <= 24.8 ? (r >= 22.8 ? FRAME_WHITE : SUB_STONE) : AIR;
		}

		// ---- Cupola lantern turret (dy = 30..34, r <= 4.6) ----
		if (dy >= 30) {
			if (r > 4.6) return AIR;
			if (dy == 34) return r <= 1.6 ? FRAME_WHITE : AIR;
			if (dy == 33) return r <= 3.1 ? (r <= 1.3 ? LAMP_SEA : FRAME_WHITE) : AIR;
			if (r >= 3.4 && r <= 4.5) {
				boolean rib = Math.abs(Math.abs(dx) - Math.abs(dz)) < 0.9 || Math.abs(dx) < 0.9 || Math.abs(dz) < 0.9;
				return rib ? FRAME_WHITE : GLASS;
			}
			return dy == 30 && r <= 1.2 ? FRAME_WHITE : AIR;
		}

		// ---- Hemispherical glass dome (dy = 14..29) ----
		if (dy >= 14) {
			double domeT = (dy - 14.0) / 16.0;
			double targetR = Math.sqrt(Math.max(0.0, 1.0 - domeT * domeT)) * 25.0;
			if (r >= targetR - 1.15 && r <= targetR + 0.65) {
				boolean meridian = isAngleNearMultiple(angle, Math.PI / 4.0, 0.085 + domeT * 0.05);
				boolean ring = dy == 14 || dy == 20 || dy == 26 || dy == 29;
				return (meridian || ring) ? FRAME_WHITE : GLASS;
			}
			// Suspended chandeliers & ceiling crown lights inside dome
			if (gx == 31 && gz == 31 && dy == 29) return FRAME_WHITE;
			if (gx == 31 && gz == 31 && dy >= 27 && dy <= 28) return dy == 27 ? CHANDELIER_STANDIN : FRAME_WHITE;
			if (dy == 17) {
				for (int i = 0; i < 8; i++) {
					double a = i * (Math.PI / 4.0) + Math.PI / 8.0;
					int cx = (int) Math.round(CENTER + Math.cos(a) * 14.5);
					int cz = (int) Math.round(CENTER + Math.sin(a) * 14.5);
					if (gx == cx && gz == cz) return CHANDELIER_STANDIN;
				}
			}
			// Vertical thin rods supporting outer chandeliers to dome shell
			if (dy > 17 && dy < 27) {
				for (int i = 0; i < 8; i++) {
					double a = i * (Math.PI / 4.0) + Math.PI / 8.0;
					int cx = (int) Math.round(CENTER + Math.cos(a) * 14.5);
					int cz = (int) Math.round(CENTER + Math.sin(a) * 14.5);
					double dR = Math.sqrt(Math.max(0.0, 1.0 - Math.pow((dy - 14.0) / 16.0, 2.0))) * 25.0;
					if (gx == cx && gz == cz && Math.hypot(cx - CENTER, cz - CENTER) < dR - 0.8) {
						return FRAME_WHITE;
					}
				}
			}
			// Colossal ancient specimen tree upper limbs & floral canopy
			if (r < targetR - 1.3) {
				return rotundaTreeUpper(seed, gx, dy, gz, dx, dz, r, angle);
			}
			return AIR;
		}

		// ---- Outer cylindrical glass drum (r in [24.2..25.8], dy = 0..13) ----
		if (r >= 24.1) {
			if (dy == 0) {
				if (isPortalCoord(gx, gz)) return FLOOR_DIORITE;
				return FRAME_WHITE;
			}
			boolean portalOpen = dy >= 1 && dy <= 4 && isCenterWalkLane(gx, gz);
			if (portalOpen) return AIR;
			boolean portalArch = dy == 5 && isPortalCoord(gx, gz);
			boolean rib = isAngleNearMultiple(angle, Math.PI / 8.0, 0.055);
			boolean band = dy == 7 || dy == 13;
			if (portalArch || rib || band) return FRAME_WHITE;
			return GLASS;
		}

		// ---- Ground floor (dy = 0) ----
		if (dy == 0) {
			// Central octagonal raised tree bed base
			if (r <= 8.5) return SOIL_PODZOL;
			if (r <= 9.6) return CURB_STANDIN;
			// Outer planter arc interrupted at the 8 portal approaches
			if (r >= 21.6 && r <= 24.0 && !inPerimeterLane(gx, gz)) {
				return (r < 22.4) ? CURB_STANDIN : SOIL_PODZOL;
			}
			// Concentric & radial ivory/stone promenade tile pattern
			boolean radial = Math.abs(dx) <= 1.6 || Math.abs(dz) <= 1.6
					|| Math.abs(Math.abs(dx) - Math.abs(dz)) <= 1.2;
			boolean ring = (r >= 12.2 && r <= 13.6) || (r >= 18.0 && r <= 19.0);
			if (radial || ring) return FLOOR_SMOOTH;
			return ((gx + gz) & 1) == 0 ? FLOOR_DIORITE : FLOOR_COBBLESTONE;
		}

		// ---- 2nd-floor circular mezzanine gallery (dy = 7..8) ----
		if (dy == 7 && r >= 18.5 && r < 24.1) {
			// Cut stairwell openings cleanly over the West & East grand stairs
			if (isRotundaStairVoid(gx, gz)) return AIR;
			return r < 19.4 ? FRAME_WHITE : FLOOR_DIORITE;
		}
		if (dy == 8 && r >= 18.5 && r < 19.5) {
			if (isRotundaStairVoid(gx, gz)) return AIR;
			return ((gx + gz) & 1) == 0 ? GLASS : FRAME_WHITE;
		}
		// Under-gallery pendant lights & hanging baskets
		if (dy == 5 && r >= 20.5 && r <= 21.5) {
			for (int i = 0; i < 8; i++) {
				double a = i * (Math.PI / 4.0) + Math.PI / 8.0;
				int cx = (int) Math.round(CENTER + Math.cos(a) * 21.0);
				int cz = (int) Math.round(CENTER + Math.sin(a) * 21.0);
				if (gx == cx && gz == cz) return CHANDELIER_STANDIN;
			}
		}
		if (dy == 6 && r >= 20.5 && r <= 21.5) {
			for (int i = 0; i < 8; i++) {
				double a = i * (Math.PI / 4.0) + Math.PI / 8.0;
				int cx = (int) Math.round(CENTER + Math.cos(a) * 21.0);
				int cz = (int) Math.round(CENTER + Math.sin(a) * 21.0);
				if (gx == cx && gz == cz) return FRAME_WHITE;
			}
		}

		// ---- Twin Grand Staircases (West x=11..12 & East x=50..51, rising South->North gz=35->29, dy=1..7) ----
		BlockState stair = rotundaStair(gx, dy, gz);
		if (stair != AIR) return stair;

		// ---- Colossal Central Tree Trunk & Beveled Octagonal Plinth (dy = 1..13) ----
		if (r <= 10.6 && dy == 1) {
			if (r > 9.3) {
				Direction f = faceTowardCenter(dx, dz);
				return grandStair(f, Half.BOTTOM);
			}
		}
		if (r <= 8.5 && dy == 1) {
			// Lush carpet of roses, hydrangeas, ferns & specimen roots
			BlockState root = rotundaTreeLower(dx, dz, r, dy);
			if (root != AIR) return root;
			return variedFlora(seed, gx, gz);
		}
		BlockState trunk = rotundaTreeLower(dx, dz, r, dy);
		if (trunk != AIR) return trunk;

		// ---- Outer Planter Ring Flora (dy = 1) ----
		if (dy == 1 && r >= 22.4 && r <= 24.0 && !inPerimeterLane(gx, gz)) {
			return variedFlora(seed, gx, gz);
		}

		// ---- Wedding Altar & Empty Banquet Seating (South promenade, gz = 39..45, centered gx = 31..32) ----
		if (gz >= 39 && gz <= 41 && gx >= 29 && gx <= 34) {
			if (dy == 1) return TABLE_CLOTH;
			if (dy == 2) {
				if ((gx == 30 || gx == 33) && gz == 40) return CENTERPIECE_STANDIN;
				if (gx == 31 && gz == 40) return CHAMPAGNE_STANDIN;
				if (gx == 32 && gz == 40) return PLATE_STANDIN;
				if (gx == 29 && gz == 40) return VASE_STANDIN;
			}
		}
		if (dy == 1 && (gz == 43 || gz == 45)) {
			if ((gx >= 24 && gx <= 29) || (gx >= 34 && gx <= 39)) {
				if ((gx % 2) == 0) return CHAIR_N;
			}
		}
		// Subtle floral welcome arches along North/South/East/West entry lanes
		if (dy == 4 && ((gx == 31 && (gz == 11 || gz == 52)) || (gz == 31 && (gx == 11 || gx == 52)))) {
			return HANGING_BASKET_STANDIN;
		}
		// Draped festive silk under the 2nd-floor ring edge
		if (dy == 6 && r >= 18.6 && r <= 19.6 && !isRotundaStairVoid(gx, gz)) {
			if ((gx + gz) % 4 == 0) return DRAPE_STANDIN;
		}
		// Mezzanine gallery decorative vases on inner side pillars
		if (dy == 8 && r >= 22.5 && r <= 23.6 && !inPerimeterLane(gx, gz) && ((gx + gz) % 6 == 0)) {
			return (gx % 4 == 0) ? PLANT_ROSE : PLANT_HYDRANGEA;
		}
		return AIR;
	}

	private static boolean isRotundaStairVoid(int gx, int gz) {
		return (gx >= 11 && gx <= 13 && gz >= 29 && gz <= 36)
				|| (gx >= 50 && gx <= 52 && gz >= 29 && gz <= 36);
	}

	private static BlockState rotundaStair(int gx, int dy, int gz) {
		boolean onRun = (gx == 11 || gx == 12) || (gx == 50 || gx == 51);
		if (!onRun) return AIR;
		if (gz >= 29 && gz <= 35) {
			int step = 36 - gz; // gz=35 -> dy=1, gz=29 -> dy=7
			if (dy == step) return grandStair(Direction.NORTH, Half.BOTTOM);
			if (dy < step && dy >= 1) return FLOOR_DIORITE; // solid stair carriage
		}
		// Top landing pad connecting smoothly onto mezzanine (r = 18.5..24.1)
		if (gz == 28 && dy == 7) return FLOOR_DIORITE;
		return AIR;
	}

	private static BlockState rotundaTreeLower(double dx, double dz, double r, int dy) {
		if (dy < 1 || dy > 13) return AIR;
		// Flaring roots (dy = 1..3) along 5 organic directions
		if (dy <= 3) {
			double rootWave = 1.6 * Math.sin(Math.atan2(dz, dx) * 5.0);
			double maxRootR = (4.2 - dy * 0.7) + rootWave * (1.0 - dy * 0.22);
			if (r <= maxRootR) return ANCIENT_BARK_STANDIN;
		}
		// Subtle organic helical trunk sway
		double sx = Math.sin(dy * 0.35) * 0.65;
		double sz = Math.cos(dy * 0.28) * 0.65;
		double tr = Math.hypot(dx - sx, dz - sz);
		double trunkR = 2.65 - Math.max(0, dy - 3) * 0.08;
		if (tr <= trunkR) return ANCIENT_BARK_STANDIN;
		return AIR;
	}

	private static BlockState rotundaTreeUpper(long seed, int gx, int dy, int gz,
			double dx, double dz, double r, double angle) {
		// Central trunk extends up to dy = 19, splitting smoothly into crown
		if (dy <= 19) {
			double sx = Math.sin(dy * 0.35) * 0.65;
			double sz = Math.cos(dy * 0.28) * 0.65;
			if (Math.hypot(dx - sx, dz - sz) <= Math.max(0.95, 2.0 - (dy - 13) * 0.16)) {
				return ANCIENT_BARK_STANDIN;
			}
		}
		// 8 sweeping arched limbs (dy = 14..22, reaching r = 13.5)
		for (int i = 0; i < 8; i++) {
			double a = i * (Math.PI / 4.0);
			double dirX = Math.cos(a);
			double dirZ = Math.sin(a);
			double proj = dx * dirX + dz * dirZ;
			double perp = Math.abs(-dx * dirZ + dz * dirX);
			if (proj >= 1.0 && proj <= 13.5 && perp <= 0.95) {
				double limbY = 14.0 + Math.sin((proj / 13.5) * Math.PI * 0.72) * 7.8 + ((i & 1) == 0 ? 0.5 : -0.6);
				if (Math.abs(dy - limbY) <= 0.9) return ANCIENT_BARK_STANDIN;
			}
		}
		// Lush layered floral crown shell (r <= 14.0, dy = 19..24) — strictly canopy/hanging blocks, never floating floor bushes!
		if (dy >= 19 && dy <= 24) {
			double wave = Math.sin(angle * 6.0) * 1.3 + Math.cos(gx * 0.6 + gz * 0.6) * 0.7;
			double maxR = 12.8 - Math.abs(dy - 21.5) * 1.6 + wave * 0.65;
			if (r <= maxR && r >= 2.0) {
				int b = Level13FdPlan.hashBucket(seed, gx, dy, gz, 10);
				if (dy >= 21 && b <= 4) return FLOWER_ARCH_STANDIN;
				if (dy == 20 && b <= 3) return FLOWER_ARCH_STANDIN;
				if (dy == 20 && b == 4) return DRAPE_STANDIN;
				if (dy == 20 && b == 5) return LAMP_LED;
				if (dy == 19 && b == 0) return HANGING_BASKET_STANDIN;
				if (dy == 19 && b == 1) return DRAPE_STANDIN;
				if (dy == 19 && b == 2) return LAMP_LED;
			}
		}
		// Cascading hanging vine waterfalls dropping off the crown (dy = 14..19)
		if (dy >= 14 && dy <= 19 && r >= 5.5 && r <= 12.5) {
			int colBucket = Level13FdPlan.hashBucket(seed ^ 0x41AE_7711L, gx, 0, gz, 14);
			if (colBucket == 0) {
				int len = 3 + Level13FdPlan.hashBucket(seed ^ 0x99F1L, gx, 1, gz, 3); // 3..5 blocks
				int top = 19;
				int bot = top - len + 1;
				if (dy >= bot && dy <= top) {
					return dy == bot ? HANGING_VINE_TIP_STANDIN : HANGING_VINE_UPPER_STANDIN;
				}
			}
		}
		return AIR;
	}

	// =========================================================================
	// 2. SUSPENDED FOG SKY-RING (64x64, dy = -2..24)
	// =========================================================================
	private static BlockState skyRingBlock(long seed, LandmarkPlacement lm, int gx, int dy, int gz) {
		double dx = gx - CENTER;
		double dz = gz - CENTER;
		double r = Math.hypot(dx, dz);
		double angle = Math.atan2(dz, dx); // -PI..PI

		if (r > 25.0) {
			return edgeCorridor(seed, lm, gx, dy, gz);
		}

		// Hollow abyss below! Pure air at dy = -2..-1 beneath glass floor and central oculus.
		// Only minimal steel perimeter truss at r in [23.4..25.0] supports the ring silhouette visually.
		if (dy < 0) {
			if (dy == -1 && r >= 23.6 && r <= 24.9) return FRAME_WHITE;
			return AIR;
		}

		// Northeast fog-rift breach (angle in [-65°..-25°], i.e. +X, -Z quadrant, r in [17.5..24.2])
		boolean inBreach = angle >= -1.14 && angle <= -0.44 && r >= 17.6 && r <= 24.3;
		boolean nearBreachBarrier = angle >= -1.20 && angle <= -0.38 && r >= 16.4 && r < 17.6;

		// ---- 4 sweeping parabolic sky-arches rising to dy = 24 ----
		if (dy >= 1) {
			boolean onDiagA = Math.abs(dx - dz) <= 1.25;
			boolean onDiagB = Math.abs(dx + dz) <= 1.25;
			if ((onDiagA || onDiagB) && r <= 24.4) {
				double archT = r / 24.0;
				double archY = 23.5 * (1.0 - archT * archT) + 0.5;
				if (Math.abs(dy - archY) <= 1.15) {
					return Math.abs(dy - archY) <= 0.55 ? FRAME_WHITE : GLASS;
				}
			}
			// Central overhead steel oculus ring at dy = 22..23 suspending chandelier at dy = 20
			if ((dy == 22 || dy == 23) && r >= 2.2 && r <= 3.8) return FRAME_WHITE;
			if (gx == 31 && gz == 31) {
				if (dy == 21 || dy == 22 || dy == 23) return FRAME_WHITE;
				if (dy == 20) return CHANDELIER_STANDIN;
			}
			if (dy == 23 && r < 2.2) return (gx == 31 && gz == 31) ? FRAME_WHITE : GLASS;
			// High steel ribs hanging subtle LED strings over the glass floor
			if ((onDiagA || onDiagB) && r >= 8.0 && r <= 20.0 && ((gx + gz) % 4 == 0)) {
				double archT = r / 24.0;
				double archY = 23.5 * (1.0 - archT * archT) + 0.5;
				if (Math.abs(dy - (archY - 2.0)) <= 0.55) return LAMP_LED;
			}
			// Short hanging vine accents under the outer arch feet
			if ((onDiagA || onDiagB) && r >= 16.0 && r <= 21.0) {
				double archT = r / 24.0;
				double archY = 23.5 * (1.0 - archT * archT) + 0.5;
				int hang = (int) Math.floor(archY - 1.5);
				if (dy == hang && ((gx + gz) % 3 == 0)) return HANGING_VINE_STANDIN;
			}
		}

		// ---- Floor deck (dy = 0) ----
		if (dy == 0) {
			if (inBreach) return AIR;
			// Central compass plinth with hollow glass viewing oculus
			if (r <= 1.9) return GLASS;
			if (r <= 3.8) {
				boolean cardinal = Math.abs(dx) <= 0.65 || Math.abs(dz) <= 0.65;
				return cardinal ? FRAME_WHITE : FLOOR_DIORITE;
			}
			if (r <= 4.9) return FLOOR_SMOOTH;
			// Outer structural rim
			if (r >= 23.6) return isPortalCoord(gx, gz) ? FLOOR_SMOOTH : FRAME_WHITE;
			// Concentric steel tension rings & thin cardinal spokes
			boolean steelRing = (r >= 12.1 && r <= 12.9);
			boolean spoke = Math.abs(dx) <= 0.6 || Math.abs(dz) <= 0.6;
			if (steelRing || spoke) return FRAME_WHITE;
			return GLASS;
		}

		// ---- Perimeter glass handrail (dy = 1..2) ----
		if (r >= 23.8 && r <= 24.8 && !inBreach) {
			if (isCenterWalkLane(gx, gz)) return AIR;
			if (dy == 1) return ((gx + gz) % 3 == 0) ? FRAME_WHITE : GLASS;
			if (dy == 2) return ((gx + gz) % 6 == 0) ? LAMP_LED : FRAME_WHITE;
		}

		// ---- Northeast fog-rift safety barrier & warning props ----
		if (nearBreachBarrier && dy == 1) {
			return ((gx + gz) & 1) == 0 ? BARS : SANDBAG;
		}
		if (nearBreachBarrier && dy == 2) {
			return ((gx + gz) % 5 == 0) ? LAMP_RED : AIR;
		}
		// Central compass rim beveled stairs & 4 diagonal planter urns
		if (dy == 1 && r > 4.0 && r <= 5.0 && Math.abs(dx) > 1.2 && Math.abs(dz) > 1.2) {
			Direction f = faceTowardCenter(dx, dz);
			return grandStair(f, Half.BOTTOM);
		}
		if (dy == 1) {
			for (int[] urn : new int[][] {{29, 29}, {34, 29}, {29, 34}, {34, 34}}) {
				if (gx == urn[0] && gz == urn[1]) return CURB_STANDIN;
			}
		}
		if (dy == 2) {
			for (int[] urn : new int[][] {{29, 29}, {34, 29}, {29, 34}, {34, 34}}) {
				if (gx == urn[0] && gz == urn[1]) return VASE_STANDIN;
			}
		}
		// Quiet lone benches overlooking the sky-ring abyss
		if (dy == 1 && ((gx == 22 && gz == 31) || (gx == 41 && gz == 31))) {
			return gx < 31 ? CHAIR_W : CHAIR_E;
		}
		return AIR;
	}

	// =========================================================================
	// 3. TWO-STORY BLANK FLORIST GALLERIA (64x64, dy = -2..18, ZERO GLASS!)
	// =========================================================================
	private static BlockState galleriaBlock(long seed, LandmarkPlacement lm, int gx, int dy, int gz) {
		// Delegate outside the enclosed warm-wood galleria footprint [8..55] x [8..55]
		if (gx < 8 || gx > 55 || gz < 8 || gz > 55) {
			return edgeCorridor(seed, lm, gx, dy, gz);
		}

		// Floating stone underdeck (dy = -2..-1)
		if (dy == -2) return ((gx + gz) % 4 == 0) ? SUB_STONE : AIR;
		if (dy == -1) return SUB_STONE;

		boolean onOuterWall = gx == 8 || gx == 55 || gz == 8 || gz == 55;
		boolean onInnerFace = (gx == 9 || gx == 54) && gz >= 9 && gz <= 54
				|| (gz == 9 || gz == 54) && gx >= 9 && gx <= 54;

		// ---- Roof slab & coffered warm-wood ceiling (dy = 16..18) ----
		if (dy == 18) {
			return (onOuterWall || gx % 8 == 0 || gz % 8 == 0) ? LOG_BIRCH : AIR;
		}
		if (dy == 17) return WALL_SPRUCE;
		if (dy == 16) {
			boolean beam = (gx % 6 == 0) || (gz % 6 == 0) || onOuterWall;
			if (beam) return LOG_BIRCH;
			// Central chandelier grid over double-height court
			if ((gx == 31 || gx == 32) && (gz == 31 || gz == 32)) return gx == 31 && gz == 31 ? LOG_BIRCH : AIR;
			return AIR;
		}

		// ---- Outer solid warm-wood wall (ZERO glass anywhere!) ----
		if (onOuterWall) {
			if (dy == 0) return FLOOR_SMOOTH;
			boolean doorway = dy >= 1 && dy <= 3 && isCenterWalkLane(gx, gz);
			if (doorway) return AIR;
			boolean pilaster = (gx == 8 || gx == 55) ? (gz % 6 == 0) : (gx % 6 == 0);
			return pilaster ? LOG_BIRCH : WALL_SPRUCE;
		}

		// ---- Ground floor checkerboard tile (dy = 0) ----
		if (dy == 0) {
			// Dry fountain stone basin inside [26..37] x [26..37]
			if (gx >= 27 && gx <= 36 && gz >= 27 && gz <= 36) return FLOOR_SMOOTH;
			return ((gx / 2 + gz / 2) & 1) == 0 ? FLOOR_DIORITE : FLOOR_OAK;
		}

		// ---- Hanging central chandeliers (thin steel rods) & glowing coffered ceiling lamps ----
		if (gx == 31 && gz == 31 && dy >= 10 && dy <= 15) {
			return dy == 10 ? CHANDELIER_STANDIN : FRAME_WHITE;
		}
		if (dy == 10) {
			for (int[] c : new int[][] {{21, 21}, {42, 21}, {21, 42}, {42, 42}}) {
				if (gx == c[0] && gz == c[1]) return CHANDELIER_STANDIN;
			}
		}
		if (dy >= 11 && dy <= 15) {
			for (int[] c : new int[][] {{21, 21}, {42, 21}, {21, 42}, {42, 42}}) {
				if (gx == c[0] && gz == c[1]) return FRAME_WHITE;
			}
		}
		// Recessed warm lighting grid across coffered ceiling bays (dy = 15, zero glass)
		if (dy == 15 && gx >= 11 && gx <= 52 && gz >= 11 && gz <= 52
				&& (gx % 6 == 3) && (gz % 6 == 3)) {
			return LAMP_SEA;
		}
		if (dy == 15 && gx >= 18 && gx <= 45 && gz >= 18 && gz <= 45 && ((gx % 4 == 2) && (gz % 4 == 2))) {
			return DRIED_BOUQUET_STANDIN;
		}

		// ---- 2nd-floor wrap-around wooden mezzanine (dy = 6, depth 6 blocks along walls) ----
		boolean inMezzanineBand = gx <= 15 || gx >= 48 || gz <= 15 || gz >= 48;
		boolean inStairOpening = galleriaStairVoid(gx, gz);
		if (dy == 6 && inMezzanineBand && !inStairOpening) {
			boolean innerEdge = gx == 15 || gx == 48 || gz == 15 || gz == 48;
			return innerEdge ? LOG_BIRCH : FLOOR_OAK;
		}
		// Mezzanine wooden balustrade (dy = 7) with warm corner/rail lamps (dy = 8)
		if (dy == 7 && !inStairOpening) {
			boolean rail = ((gx == 15 || gx == 48) && gz >= 15 && gz <= 48)
					|| ((gz == 15 || gz == 48) && gx >= 15 && gx <= 48);
			if (rail) {
				boolean post = (gx % 4 == 0) || (gz % 4 == 0);
				return post ? LOG_BIRCH : SHELF_SLAB;
			}
		}
		if (dy == 8 && !inStairOpening) {
			boolean railPost = ((gx == 15 || gx == 48) && gz >= 15 && gz <= 48 && gz % 8 == 7)
					|| ((gz == 15 || gz == 48) && gx >= 15 && gx <= 48 && gx % 8 == 7);
			if (railPost) return LAMP_SEA;
		}
		// Under-mezzanine warm lamps (dy = 5, every 4 blocks for bright warm ground gallery)
		if (dy == 5 && inMezzanineBand && !inStairOpening && ((gx % 4 == 2) && (gz % 4 == 2))) {
			return LAMP_SEA;
		}
		// 2nd-floor ceiling dried bouquets along gallery walk (dy = 15, offset from ceiling lamps)
		if (dy == 15 && inMezzanineBand && !inStairOpening && ((gx % 6 == 1) && (gz % 6 == 1))) {
			return DRIED_BOUQUET_STANDIN;
		}

		// ---- Twin Grand Staircases (West of center on North & South walls, clear of portal lanes) ----
		BlockState stair = galleriaStair(gx, dy, gz);
		if (stair != AIR) return stair;

		// ---- Central Dry Tiered Stone Fountain (gx in [26..37], gz in [26..37]) ----
		BlockState fountain = galleriaFountain(gx, dy, gz);
		if (fountain != AIR) return fountain;

		// ---- Wall-mounted blank paintings & blank signs (FLUSH on solid outer walls gx=8/55, gz=8/55) ----
		if (onInnerFace && !isCenterWalkLane(gx, gz)) {
			boolean skipCorner = (gx <= 10 || gx >= 53) && (gz <= 10 || gz >= 53);
			if (!skipCorner) {
				// Ground floor (dy = 2..3) & mezzanine (dy = 8..9)
				int coord = (gx == 9 || gx == 54) ? gz : gx;
				if (dy == 2 && coord % 6 == 3) return PAINTING_STANDIN;
				if (dy == 8 && coord % 6 == 3) return PAINTING_STANDIN;
				if (dy == 3 && coord % 12 == 5) return SUB_WHITE; // BLANK_SIGN mounted flush on wall
				if (dy == 9 && coord % 12 == 5) return SUB_WHITE; // BLANK_SIGN mounted flush on upper wall
				// Ground-floor wooden flower shelves flush against interior walls (away from doorways)
				if (dy == 1 && (coord % 6 == 1 || coord % 6 == 5)) return SHELF_SLAB;
				if (dy == 2 && (coord % 6 == 1)) return EMPTY_SHELF_STANDIN;
			}
		}

		// ---- 4 Quadrant Blank-Florist Counters & Props ----
		BlockState shopProp = galleriaQuadrantProps(gx, dy, gz);
		if (shopProp != AIR) return shopProp;

		// ---- 4 Sculptural Ancient Bark Indoor Planter Columns flanking central court ----
		for (int[] col : new int[][] {{20, 20}, {43, 20}, {20, 43}, {43, 43}}) {
			if (gx == col[0] && gz == col[1]) {
				if (dy >= 1 && dy <= 5) return ANCIENT_BARK_STANDIN;
				if (dy == 6) return LAMP_LANTERN;
			}
			if (dy == 1 && Math.abs(gx - col[0]) <= 1 && Math.abs(gz - col[1]) <= 1 && !(gx == col[0] && gz == col[1])) {
				return ((gx + gz) & 1) == 0 ? CURB_STANDIN : PLANT_TALL_FERN;
			}
		}

		return AIR;
	}

	private static boolean galleriaStairVoid(int gx, int gz) {
		return (gx >= 24 && gx <= 26 && gz >= 15 && gz <= 16)
				|| (gx >= 37 && gx <= 39 && gz >= 47 && gz <= 48);
	}

	private static BlockState galleriaStair(int gx, int dy, int gz) {
		// North staircase: gx = 24..25, gz = 21->16 rising North to dy = 6
		if (gx >= 24 && gx <= 25 && gz >= 16 && gz <= 21) {
			int step = 22 - gz; // gz=21 -> dy=1, gz=16 -> dy=6
			if (dy == step) return grandStair(Direction.NORTH, Half.BOTTOM);
			if (dy < step && dy >= 1) return FLOOR_SMOOTH;
		}
		// South staircase: gx = 38..39, gz = 42->47 rising South to dy = 6
		if (gx >= 38 && gx <= 39 && gz >= 42 && gz <= 47) {
			int step = gz - 41; // gz=42 -> dy=1, gz=47 -> dy=6
			if (dy == step) return grandStair(Direction.SOUTH, Half.BOTTOM);
			if (dy < step && dy >= 1) return FLOOR_SMOOTH;
		}
		return AIR;
	}

	private static BlockState galleriaFountain(int gx, int dy, int gz) {
		if (gx < 26 || gx > 37 || gz < 26 || gz > 37) return AIR;
		boolean rim = gx == 26 || gx == 37 || gz == 26 || gz == 37;
		if (dy == 1 && rim) {
			if ((gx == 26 || gx == 37) && (gz == 26 || gz == 37)) return LAMP_SEA;
			if (gx == 26) return grandStair(Direction.EAST, Half.BOTTOM);
			if (gx == 37) return grandStair(Direction.WEST, Half.BOTTOM);
			if (gz == 26) return grandStair(Direction.SOUTH, Half.BOTTOM);
			return grandStair(Direction.NORTH, Half.BOTTOM);
		}
		// Inner stepped pedestal & dry sculpture column (zero water!)
		if (gx >= 30 && gx <= 33 && gz >= 30 && gz <= 33) {
			if (dy == 1) return CURB_STANDIN;
			if (dy == 2 && gx >= 31 && gx <= 32 && gz >= 31 && gz <= 32) return FLOOR_SMOOTH;
		}
		if (gx == 31 && gz == 31) {
			if (dy >= 3 && dy <= 5) return ANCIENT_BARK_STANDIN;
			if (dy == 6) return VASE_STANDIN;
		}
		if (gx == 32 && gz == 32 && dy == 3) return WATERING_CAN_STANDIN;
		// Scattered empty vases sitting on the dry stone basin floor
		if (dy == 1 && ((gx == 28 && gz == 29) || (gx == 35 && gz == 34))) return VASE_STANDIN;
		if (dy == 1 && (gx == 29 && gz == 34)) return WATERING_CAN_STANDIN;
		return AIR;
	}

	private static BlockState galleriaQuadrantProps(int gx, int dy, int gz) {
		// Place 4 compact florist counter islands in the 4 inner quadrants (well clear of doorways & stairs)
		int[][] islands = {{18, 28}, {45, 28}, {18, 35}, {45, 35}};
		for (int[] isl : islands) {
			int ix = isl[0];
			int iz = isl[1];
			if (gx == ix && gz >= iz - 1 && gz <= iz + 1) {
				if (dy == 1) return COUNTER_STANDIN;
				if (dy == 2) {
					if (gz == iz - 1) return VASE_STANDIN;
					if (gz == iz) return SHEET_STACK_STANDIN;
					return WATERING_CAN_STANDIN;
				}
			}
		}
		// Mezzanine gallery empty shelves & folded chairs along the solid back corners
		if (dy == 7) {
			if ((gx == 11 && gz == 11) || (gx == 52 && gz == 11)
					|| (gx == 11 && gz == 52) || (gx == 52 && gz == 52)) {
				return EMPTY_SHELF_STANDIN;
			}
			if ((gx == 12 && gz == 11) || (gx == 51 && gz == 52)) return FOLDED_CHAIR_STANDIN;
		}
		return AIR;
	}

	private static boolean isAngleNearMultiple(double angle, double step, double tol) {
		double mod = Math.abs(Math.IEEEremainder(angle, step));
		return mod <= tol;
	}

	private static Direction faceTowardCenter(double dx, double dz) {
		if (Math.abs(dx) >= Math.abs(dz)) {
			return dx > 0 ? Direction.WEST : Direction.EAST;
		}
		return dz > 0 ? Direction.NORTH : Direction.SOUTH;
	}
}
