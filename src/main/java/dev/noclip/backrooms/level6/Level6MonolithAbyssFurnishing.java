package dev.noclip.backrooms.level6;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * M03 Five-Tier Interior &amp; Landmark Furnishing for {@link Level6MonolithAbyss}
 * (The Anechoic Monolith Chasm / 零號無響碑淵).
 * <p>
 * Places all 5 bespoke M02 multi-block 3D props (3 acoustic thumpers A/B/C, cable anchor winches,
 * and the hovering Sanctum Resonance Core) plus M.E.G. survey camp, mapper's outpost, severed
 * corridor reliefs, and Sanctum relics on strictly verified solid floor cells.
 */
public final class Level6MonolithAbyssFurnishing {
	/** Local coordinates of the 3 acoustic resonator organs (A: Upper Rim, B: Middle Pod, C: Lower Tip). */
	public static final BlockPos ORGAN_A_ORIGIN = new BlockPos(75, Level6MonolithAbyss.UPPER_RIM_Y + 1, 32);
	public static final BlockPos ORGAN_B_ORIGIN = new BlockPos(125, Level6MonolithAbyss.MID_RING_Y + 1, 79);
	public static final BlockPos ORGAN_C_ORIGIN = new BlockPos(80, Level6MonolithAbyss.LOWER_NET_Y + 1, 66);

	/** Local origin of the hovering Sanctum Resonance Core inside the monolith chamber. */
	public static final BlockPos SANCTUM_CORE_ORIGIN = new BlockPos(79, Level6MonolithAbyss.MID_RING_Y + 1, 79);

	enum PropKind {
		THUMPER_WIND_BELL,
		THUMPER_TUNING_FORK,
		THUMPER_SUB_HAMMER,
		CABLE_ANCHOR_WINCH,
		SANCTUM_RESONANCE_CORE,
		TARP_TENT,
		SURVEY_TRIPOD,
		EXPEDITION_PACK,
		CRYSTAL_PILLAR,
		MAPPER_NOTES,
		REEL_TAPE_RACK,
		SUPPLY_CART,
		WALL_BREAKER,
		TAR_DRUMS,
		FROZEN_CRATES,
		GIANT_MOLD,
		PITON_HELMET
	}

	record PropCell(PropKind kind, Direction facing, int partIdx) {
	}

	private static final Map<BlockPos, PropCell> PROPS = buildProps();

	private Level6MonolithAbyssFurnishing() {
	}

	private static Map<BlockPos, PropCell> buildProps() {
		Map<BlockPos, PropCell> map = new HashMap<>();

		// --- Tier 1: Upper Ice-Crown Rim (y = 78, props at y = 79) & Monolith Crown (y = 98, props at y = 99) ---
		// Organ A: Zenith Wind-Chime Resonator Bell (2x2x3) on North-West ice cliff facing South toward monolith
		putBig(map, PropKind.THUMPER_WIND_BELL, 2, 2, 3,
				ORGAN_A_ORIGIN.getX(), ORGAN_A_ORIGIN.getY(), ORGAN_A_ORIGIN.getZ(), Direction.SOUTH);
		// Heavy cable anchor winch (2x3x2) anchoring the North snow cable bridge
		putBig(map, PropKind.CABLE_ANCHOR_WINCH, 2, 3, 2, 79, 79, 31, Direction.SOUTH);
		// M.E.G. snow-drifted acoustic survey camp on North-East rim
		putBig(map, PropKind.SURVEY_TRIPOD, 2, 2, 2, 83, 79, 32, Direction.NORTH);
		putBig(map, PropKind.TARP_TENT, 3, 2, 2, 86, 79, 31, Direction.SOUTH);
		putBig(map, PropKind.EXPEDITION_PACK, 1, 2, 1, 90, 79, 32, Direction.WEST);
		// Monolith Crown Terrace (y = 98 -> y = 99): 4 corner broken crystal pillars
		putBig(map, PropKind.CRYSTAL_PILLAR, 2, 2, 3, 75, 99, 75, Direction.NORTH);
		putBig(map, PropKind.CRYSTAL_PILLAR, 2, 2, 3, 83, 99, 75, Direction.EAST);
		putBig(map, PropKind.CRYSTAL_PILLAR, 2, 2, 3, 75, 99, 83, Direction.WEST);
		putBig(map, PropKind.CRYSTAL_PILLAR, 2, 2, 3, 83, 99, 83, Direction.SOUTH);

		// --- Tier 2: Diagonal Cable Anchor Ring (y = 58, props at y = 59) ---
		putBig(map, PropKind.CABLE_ANCHOR_WINCH, 2, 3, 2, 79, 59, 32, Direction.SOUTH);
		putBig(map, PropKind.CABLE_ANCHOR_WINCH, 2, 3, 2, 79, 59, 126, Direction.NORTH);
		putBig(map, PropKind.CABLE_ANCHOR_WINCH, 2, 3, 2, 32, 59, 79, Direction.EAST);
		putBig(map, PropKind.CABLE_ANCHOR_WINCH, 2, 3, 2, 126, 59, 79, Direction.WEST);

		// --- Tier 3: Middle Anechoic Observation Ring (y = 42, props at y = 43) ---
		// Organ B: Anechoic Giant Tuning-Fork Console (2x2x3) on East ring pod facing West toward monolith
		putBig(map, PropKind.THUMPER_TUNING_FORK, 2, 2, 3,
				ORGAN_B_ORIGIN.getX(), ORGAN_B_ORIGIN.getY(), ORGAN_B_ORIGIN.getZ(), Direction.WEST);
		// North Entry Ring flanking props (keeps landing spot (80, 43, 31) completely clear!)
		putBig(map, PropKind.WALL_BREAKER, 1, 2, 2, 75, 43, 31, Direction.EAST);
		putBig(map, PropKind.TAR_DRUMS, 2, 1, 1, 84, 43, 31, Direction.SOUTH);
		// West Ring Mapper's Last Outpost (Wikidot "this isn't supposed to be a dead end" tribute)
		putBig(map, PropKind.MAPPER_NOTES, 1, 1, 1, 33, 43, 76, Direction.EAST);
		putBig(map, PropKind.REEL_TAPE_RACK, 1, 1, 2, 32, 43, 83, Direction.EAST);
		putBig(map, PropKind.SUPPLY_CART, 1, 2, 1, 34, 43, 85, Direction.NORTH);

		// --- Tier 4: Lower Monolith-Tip Suspended Mesh Platform (y = 22, props at y = 23) ---
		// Organ C: Abyssal Infrasound Drop-Hammer (2x2x3) aimed upward beneath the floating monolith tip
		putBig(map, PropKind.THUMPER_SUB_HAMMER, 2, 2, 3,
				ORGAN_C_ORIGIN.getX(), ORGAN_C_ORIGIN.getY(), ORGAN_C_ORIGIN.getZ(), Direction.SOUTH);
		putBig(map, PropKind.PITON_HELMET, 2, 1, 1, 77, 23, 66, Direction.NORTH);
		// Beside the East/West spokes (z = 79..81), not on them
		putBig(map, PropKind.GIANT_MOLD, 2, 2, 2, 68, 23, 76, Direction.EAST);
		putBig(map, PropKind.GIANT_MOLD, 2, 2, 2, 91, 23, 76, Direction.WEST);

		// --- Inside Monolith: The Monolith Sanctum (lx, lz in [75..85], y = 42..51, props at y = 43) ---
		putBig(map, PropKind.SANCTUM_RESONANCE_CORE, 2, 2, 3,
				SANCTUM_CORE_ORIGIN.getX(), SANCTUM_CORE_ORIGIN.getY(), SANCTUM_CORE_ORIGIN.getZ(), Direction.NORTH);
		putBig(map, PropKind.REEL_TAPE_RACK, 1, 1, 2, 76, 43, 84, Direction.NORTH);
		putBig(map, PropKind.FROZEN_CRATES, 2, 2, 2, 83, 43, 83, Direction.WEST);
		putBig(map, PropKind.SURVEY_TRIPOD, 2, 2, 2, 76, 43, 76, Direction.NORTH);
		putBig(map, PropKind.EXPEDITION_PACK, 1, 2, 1, 84, 43, 76, Direction.WEST);

		return map;
	}

	private static void putBig(Map<BlockPos, PropCell> map, PropKind kind, int w, int d, int h,
			int minX, int minY, int minZ, Direction facing) {
		int ox, oz;
		switch (facing) {
			case EAST -> { ox = minX + d - 1; oz = minZ; }
			case SOUTH -> { ox = minX + w - 1; oz = minZ + d - 1; }
			case WEST -> { ox = minX; oz = minZ + w - 1; }
			default -> { ox = minX; oz = minZ; }
		}
		int total = w * d * h;
		for (int p = 0; p < total; p++) {
			int x = p % w;
			int z = (p / w) % d;
			int y = p / (w * d);
			int wx, wz;
			switch (facing) {
				case EAST -> { wx = ox - z; wz = oz + x; }
				case SOUTH -> { wx = ox - x; wz = oz - z; }
				case WEST -> { wx = ox + z; wz = oz - x; }
				default -> { wx = ox + x; wz = oz + z; }
			}
			map.put(new BlockPos(wx, minY + y, wz), new PropCell(kind, facing, p));
		}
	}

	/** Pure registry-free lookup used by both worldgen and headless M03 richness/zero-floating tests. */
	static PropCell propAtLocal(int lx, int y, int lz) {
		return PROPS.get(new BlockPos(lx, y, lz));
	}

	/** Returns all registered prop positions for automated zero-floating &amp; support-floor verification. */
	static Map<BlockPos, PropCell> allProps() {
		return PROPS;
	}

	/** Converts a registered prop cell into its actual {@link BlockState} for worldgen. */
	static BlockState blockStateAtLocal(int lx, int y, int lz) {
		PropCell cell = PROPS.get(new BlockPos(lx, y, lz));
		if (cell == null) return null;
		if (cell.kind() == PropKind.MAPPER_NOTES) {
			return Level6Blocks.L6_MAPPER_STOOL_NOTES.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, cell.facing());
		}
		Level6BigBlock block = switch (cell.kind()) {
			case THUMPER_WIND_BELL -> (Level6BigBlock) Level6Blocks.L6_THUMPER_WIND_BELL;
			case THUMPER_TUNING_FORK -> (Level6BigBlock) Level6Blocks.L6_THUMPER_TUNING_FORK;
			case THUMPER_SUB_HAMMER -> (Level6BigBlock) Level6Blocks.L6_THUMPER_SUB_HAMMER;
			case CABLE_ANCHOR_WINCH -> (Level6BigBlock) Level6Blocks.L6_CABLE_ANCHOR_WINCH;
			case SANCTUM_RESONANCE_CORE -> (Level6BigBlock) Level6Blocks.L6_SANCTUM_RESONANCE_CORE;
			case TARP_TENT -> (Level6BigBlock) Level6Blocks.L6_COLLAPSED_TARP_TENT;
			case SURVEY_TRIPOD -> (Level6BigBlock) Level6Blocks.L6_SURVEY_TRIPOD_DEAD;
			case EXPEDITION_PACK -> (Level6BigBlock) Level6Blocks.L6_EXPEDITION_PACK;
			case CRYSTAL_PILLAR -> (Level6BigBlock) Level6Blocks.L6_CRYSTAL_PILLAR_BROKEN;
			case REEL_TAPE_RACK -> (Level6BigBlock) Level6Blocks.L6_REEL_TAPE_RACK;
			case SUPPLY_CART -> (Level6BigBlock) Level6Blocks.L6_OVERTURNED_SUPPLY_CART;
			case WALL_BREAKER -> (Level6BigBlock) Level6Blocks.L6_BURNT_BREAKER_CABINET;
			case TAR_DRUMS -> (Level6BigBlock) Level6Blocks.L6_TAR_DRUMS;
			case FROZEN_CRATES -> (Level6BigBlock) Level6Blocks.L6_FROZEN_SUPPLY_CRATES;
			case GIANT_MOLD -> (Level6BigBlock) Level6Blocks.L6_GIANT_MOLD_CLUSTER;
			case PITON_HELMET -> (Level6BigBlock) Level6Blocks.L6_PITON_HELMET_RELIC;
			default -> throw new IllegalStateException("Unexpected prop kind: " + cell.kind());
		};
		return block.defaultBlockState()
				.setValue(Level6FacingBlock.FACING, cell.facing())
				.setValue(Level6BigBlock.PART, cell.partIdx());
	}
}
