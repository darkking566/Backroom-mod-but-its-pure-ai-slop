package dev.noclip.backrooms.core.gravity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class GravityZonesTest {
	@Test
	void laterZonesWinAndOutsideIsVanilla() {
		var cave = new GravityZones.Zone(1, new AABB(0, 0, 0, 10, 10, 10), Direction.EAST, 0.6F, false);
		var pocket = new GravityZones.Zone(2, new AABB(4, 4, 4, 6, 6, 6), Direction.UP, 1.4F, true);
		List<GravityZones.Zone> zones = List.of(cave, pocket);
		assertEquals(new GravityZones.Pull(Direction.EAST, 0.6F), GravityZones.at(zones, new Vec3(1, 1, 1)));
		assertEquals(new GravityZones.Pull(Direction.UP, 1.4F), GravityZones.at(zones, new Vec3(5, 5, 5)));
		assertTrue(GravityZones.at(zones, new Vec3(20, 5, 5)).normal());
		assertTrue(GravityZones.at(List.of(), new Vec3(5, 5, 5)).normal());
	}

	@Test
	void stillWaterSwimsTowardTheSwimmersOwnUp() {
		Vec3 sinking = new Vec3(0, -0.5, 0);
		Vec3 still = StillWaterBlock.nudge(sinking, new Vec3(0, 1, 0), 0.075, new Vec3(0, -1, 0), 0.0);
		Vec3 stroke = StillWaterBlock.nudge(sinking, new Vec3(0, 1, 0), 0.075, new Vec3(0, -1, 0), 0.04);
		assertTrue(still.y > sinking.y, "drag and lift slow a sinking body: " + still);
		assertTrue(stroke.y > still.y, "jump swims up: " + stroke);
		// An item in an east zone: up is west, so the lift pushes it west against its eastward fall.
		Vec3 item = StillWaterBlock.nudge(new Vec3(0.3, 0, 0), Gravity.up(Direction.EAST), 0.0375, new Vec3(1, 0, 0), 0.0);
		assertTrue(item.x < 0.3 && item.y == 0.0, "lift is against the zone's down: " + item);
	}
}
