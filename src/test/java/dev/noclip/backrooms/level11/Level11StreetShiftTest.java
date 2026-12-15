package dev.noclip.backrooms.level11;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level11.Level11Bases.Base;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** B21: unseen streetscape shifting boundaries, view cone check, and car pushing clearance rules. */
class Level11StreetShiftTest {
	@Test
	void outOfViewCheckRespectsDistanceAndLookDirection() {
		// Too close (< 24 blocks): never shifts even if looking away
		assertFalse(Level11StreetShift.isOutOfView(0, 65, 0, 0, 0, -1, 0, 65, 20));
		// 30 blocks away, looking straight at target (+Z): cannot shift
		assertFalse(Level11StreetShift.isOutOfView(0, 65, 0, 0, 0, 1, 0, 65, 30));
		// 30 blocks away, looking away (-Z): safe to shift
		assertTrue(Level11StreetShift.isOutOfView(0, 65, 0, 0, 0, -1, 0, 65, 30));
		// > 56 blocks away: out of view regardless of look
		assertTrue(Level11StreetShift.isOutOfView(0, 65, 0, 0, 0, 1, 0, 65, 60));
	}

	@Test
	void basesAndDeadCityNeverShift() {
		long seed = Level11LayoutTest.SEEDS[0];
		for (Base base : Base.values()) {
			Level11Bases.Frame f = Level11Bases.frame(seed, base);
			assertFalse(Level11StreetShift.canShiftAt(seed, f.x(f.w() / 2, f.d() / 2), f.z(f.w() / 2, f.d() / 2)),
					"base " + base + " must never shift");
		}
		assertFalse(Level11StreetShift.canShiftAt(seed, 3500, 0), "dead city must not shift");
		assertTrue(Level11StreetShift.canShiftAt(seed, -8, 128), "hub streets can shift");
	}

	@Test
	void carCanMoveToRequiresOpenRoadAndFloor() {
		Set<BlockPos> cur = new HashSet<>(List.of(
				new BlockPos(0, 65, 0), new BlockPos(1, 65, 0),
				new BlockPos(0, 65, 1), new BlockPos(1, 65, 1),
				new BlockPos(0, 65, 2), new BlockPos(1, 65, 2),
				new BlockPos(0, 66, 0), new BlockPos(1, 66, 0),
				new BlockPos(0, 66, 1), new BlockPos(1, 66, 1),
				new BlockPos(0, 66, 2), new BlockPos(1, 66, 2)));
		List<BlockPos> forward = cur.stream().map(p -> p.offset(0, 0, 1)).toList();

		// Clear road ahead and full floor under z=0..3
		assertTrue(Level11StreetShift.canMoveCarTo(cur, forward, p -> true, p -> p.getY() == 64));
		// Wall at z=3 blocks movement
		assertFalse(Level11StreetShift.canMoveCarTo(cur, forward, p -> p.getZ() != 3, p -> p.getY() == 64));
		// Hole in road at (0, 64, 3) prevents pushing off a ledge
		assertFalse(Level11StreetShift.canMoveCarTo(cur, forward, p -> true, p -> !(p.getX() == 0 && p.getZ() == 3)));
	}
}
