package dev.noclip.backrooms.level12;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.core.ExitSigns;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Where Level 12's writing goes (docs/5-樓層/019-Level12-矩陣.md 四.5), the pure part. */
final class Level12CluesTest {
	@Test
	void fivePiecesOfWritingEachWhereItBelongs() {
		for (long seed = 1; seed <= 100; seed++) {
			List<ExitSigns.Hint> hints = Level12Clues.hints(seed);
			assertEquals(5, hints.size());
			for (int i = 0; i < hints.size(); i++) {
				for (int j = i + 1; j < hints.size(); j++) {
					assertTrue(hints.get(i).at().distanceTo(hints.get(j).at()) > 1.6, "two would be taken for one: " + hints.get(i).key() + ", " + hints.get(j).key());
				}
			}
			BlockPos pack = Level12Clues.backpack(seed);
			double r = Math.hypot(pack.getX(), pack.getZ());
			assertTrue(r >= 59 && r <= 101, "backpack " + r + " out");
			Level12Plan.Door door = Level12Plan.door(seed);
			Vec3 doorAt = new Vec3(door.x() + 0.5, Level12ChunkGenerator.FLOOR + 1, door.z() + 0.5);
			for (ExitSigns.Hint h : hints) {
				switch (h.key()) {
					case "l12.pencil" -> assertTrue(Level12ChunkGenerator.inRoom((int) Math.floor(h.at().x), (int) Math.floor(h.at().z - 0.5)), "pencil inside the room");
					case "l12.chalk_arrow" -> assertTrue(h.at().x >= 2 && h.at().z <= -1, "arrow at the open corner");
					case "l12.backpack_note" -> assertTrue(h.at().distanceTo(Vec3.atBottomCenterOf(pack)) < 2.5, "note beside the backpack");
					case "l12.door_carving", "l12.door_chalk" -> assertTrue(h.at().distanceTo(doorAt) < 3, h.key() + " by the door");
					default -> fail(h.key());
				}
			}
		}
	}
}
