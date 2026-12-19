package dev.noclip.backrooms.level13;

import static dev.noclip.backrooms.level13.Level13ChunkGenerator.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level13.Level13Plan.AptLayout;
import dev.noclip.backrooms.level13.Level13Plan.Damage;
import dev.noclip.backrooms.level13.Level13Plan.LifeStage;
import dev.noclip.backrooms.level13.Level13Plan.PublicSpace;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Exhaustive Phase 2 test: verifies all 4 apartment layouts x 3 life stages (12 combinations)
 * generate cleanly, preserve bathroom/kitchen/bedroom zones, bed foot clearance, door clearance,
 * and stage-specific narrative props.
 */
final class Level13ApartmentsTest {
	@BeforeAll
	static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void allFourLayoutsByThreeLifeStagesGenerateAndPassAudit() {
		long seed = 20261218L;
		Set<String> combos = new java.util.HashSet<>();
		Set<AptLayout> westLayouts = EnumSet.noneOf(AptLayout.class);
		Set<AptLayout> eastLayouts = EnumSet.noneOf(AptLayout.class);
		boolean sawMirrored = false;

		for (int cx = -6; cx <= 6 && combos.size() < 12; cx++) {
			for (int cz = -4; cz <= 4 && combos.size() < 12; cz++) {
				for (int story = 0; story < Level13Plan.STORIES; story++) {
					int base = Level13Plan.floorY(story);
					int x0 = cx * Level13Plan.CELL;
					int z0 = cz * Level13Plan.CELL;
					Damage dmg = Level13Plan.cellDamage(seed, cx, cz, story);

					for (boolean east : new boolean[] {false, true}) {
						if (dmg == Damage.DESTROYED || Level13Plan.publicSpace(seed, cx, cz, story, east) != PublicSpace.NONE) {
							continue;
						}
						AptLayout layout = Level13Plan.apartmentLayout(seed, cx, cz, story, east);
						LifeStage stage = Level13Plan.lifeStage(seed, cx, cz, story, east);
						boolean mir = Level13Plan.apartmentMirrored(seed, cx, cz, story, east);
						if (east) eastLayouts.add(layout);
						else westLayouts.add(layout);
						if (mir) sawMirrored = true;

						String key = layout.name() + "|" + stage.name();
						if (!combos.add(key)) continue;

						if (east) {
							Level13RichnessGuardTest.auditEast(seed, cx, cz, story, dmg, base, x0, z0);
							assertLifeStagePropsPresent(seed, x0 + 13, z0 + 4, x0 + 22, z0 + 22, base, stage, dmg, key);
						} else {
							Level13RichnessGuardTest.auditWest(seed, cx, cz, story, dmg, base, x0, z0);
							assertLifeStagePropsPresent(seed, x0 + 4, z0 + 9, x0 + 10, z0 + 22, base, stage, dmg, key);
						}
					}
				}
			}
		}

		assertEquals(EnumSet.allOf(AptLayout.class), eastLayouts, "east apartments must realize all 4 layouts");
		assertEquals(EnumSet.of(AptLayout.STANDARD, AptLayout.FOYER_CLOSET, AptLayout.CRAMPED_STUDIO),
				westLayouts, "west apartments must realize STANDARD, FOYER_CLOSET, CRAMPED_STUDIO");
		assertTrue(sawMirrored, "STANDARD mirrored layout must appear");
		assertEquals(12, combos.size(), "all 4 layouts x 3 life stages must be realized");
	}

	private static void assertLifeStagePropsPresent(long seed, int minX, int minZ, int maxX, int maxZ,
			int baseY, LifeStage stage, Damage dmg, String label) {
		Set<Block> interior = new java.util.HashSet<>();
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				for (int dy = 1; dy <= 2; dy++) {
					interior.add(blockAt(seed, x, baseY + dy, z).getBlock());
				}
			}
		}
		if (stage == LifeStage.LANGUISHING) {
			assertTrue(interior.contains(MEAL_STANDIN.getBlock()), label + " missing LANGUISHING meal clutter");
			assertTrue(interior.contains(CALENDAR_STANDIN.getBlock()), label + " missing LANGUISHING calendar");
		} else if (stage == LifeStage.DECADE_VANISHED) {
			assertTrue(interior.contains(CUP_STANDIN.getBlock()), label + " missing DECADE_VANISHED tipped cup");
			assertTrue(interior.contains(CALENDAR_STANDIN.getBlock()), label + " missing DECADE_VANISHED calendar");
		}
	}
}
