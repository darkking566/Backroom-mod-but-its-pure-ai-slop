package dev.noclip.backrooms.core.people;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class RoutesTest {
	@Test
	void goesRoundARowOfLockersNotThroughIt() {
		// Lockers every other cell along z = 0; stand in one gap, head for another.
		var way = Routes.find(new BlockPos(1, 0, 0), new BlockPos(5, 0, 0), p -> p.getZ() != 0 || p.getX() % 2 != 0);
		assertEquals(7, way.size());
		assertEquals(0, way.stream().filter(p -> p.getZ() == 0 && p.getX() % 2 == 0).count());
		assertNull(Routes.find(new BlockPos(0, 0, 0), new BlockPos(3, 0, 0), p -> false));
	}
}
