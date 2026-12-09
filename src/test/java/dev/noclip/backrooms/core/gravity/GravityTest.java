package dev.noclip.backrooms.core.gravity;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The six gravity frames are one rotation each, used the same way by physics (Vec3) and camera/model (quaternion). */
class GravityTest {
	private static final Vec3[] PROBES = {new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1), new Vec3(0.3, -1.7, 2.5)};

	@Test
	void localDownIsTheGravityAndLocalUpIsUp() {
		for (Direction g : Direction.values()) {
			Vec3 down = Gravity.toWorld(g, new Vec3(0, -1, 0));
			close(new Vec3(g.getStepX(), g.getStepY(), g.getStepZ()), down, g + ": local down");
			close(Gravity.up(g), Gravity.toWorld(g, new Vec3(0, 1, 0)), g + ": local up");
		}
	}

	@Test
	void worldToLocalAndBackIsExact() {
		for (Direction g : Direction.values()) {
			for (Vec3 v : PROBES) {
				close(v, Gravity.toWorld(g, Gravity.toLocal(g, v)), g + " world->local->world");
				close(v, Gravity.toLocal(g, Gravity.toWorld(g, v)), g + " local->world->local");
			}
		}
	}

	@Test
	void rotationsAreProperAndMatchTheQuaternion() {
		for (Direction g : Direction.values()) {
			Vec3 x = Gravity.toWorld(g, new Vec3(1, 0, 0)), y = Gravity.toWorld(g, new Vec3(0, 1, 0)), z = Gravity.toWorld(g, new Vec3(0, 0, 1));
			close(z, x.cross(y), g + " is a mirror, not a rotation (strafing would invert)");
			for (Vec3 v : PROBES) {
				Vector3f q = Gravity.rotation(g).transform(new Vector3f((float) v.x, (float) v.y, (float) v.z));
				Vec3 m = Gravity.toWorld(g, v);
				assertEquals(m.x, q.x, 1e-5, g + " quaternion x");
				assertEquals(m.y, q.y, 1e-5, g + " quaternion y");
				assertEquals(m.z, q.z, 1e-5, g + " quaternion z");
			}
		}
	}

	@Test
	void boxStandsOnTheFloorAndReachesAlongUp() {
		Vec3 feet = new Vec3(10, 20, 30);
		for (Direction g : Direction.values()) {
			AABB box = Gravity.box(g, feet, 0.6, 1.8);
			assertEquals(0.6 * 0.6 * 1.8, box.getXsize() * box.getYsize() * box.getZsize(), 1e-9, g + " box volume");
			Vec3 top = feet.add(Gravity.up(g).scale(1.8));
			// The feet are in the middle of the floor face; the head end is 1.8 along up.
			assertTrue(box.inflate(1e-9).contains(feet) && box.inflate(1e-9).contains(top), g + " box " + box);
			assertEquals(1.8, Math.abs(Gravity.up(g).x) * box.getXsize() + Math.abs(Gravity.up(g).y) * box.getYsize()
					+ Math.abs(Gravity.up(g).z) * box.getZsize(), 1e-9, g + " height along up");
		}
	}

	/** Exact up to the sign of zero (the frames negate components). */
	private static void close(Vec3 expected, Vec3 actual, String message) {
		assertTrue(expected.distanceToSqr(actual) == 0.0, message + ": expected " + expected + " got " + actual);
	}
}
