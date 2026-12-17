package dev.noclip.backrooms.level12;

import static dev.noclip.backrooms.core.PlanNoise.below;
import static dev.noclip.backrooms.core.PlanNoise.unit;

import dev.noclip.backrooms.level12.Level12FurnitureBlock.Pose;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

/**
 * Where Level 12's things stand (docs/5-樓層/019-Level12-矩陣.md 二.1): the room's desk and chair, the door out in the
 * white (one per opening of the level, 120-200 blocks out in a direction of its own), and the old furniture, sparse and
 * whole near the room, dense, broken, fallen and sunk far from it; every sunk chair turned toward that door. Pure: the
 * same seed always gives the same white.
 */
final class Level12Plan {
	/** One piece of furniture per cell at most. */
	static final int CELL = 6;
	/** The bands (二.1): out to NEAR blocks sparse and whole, to FAR broken and falling, beyond that sunk. */
	static final int NEAR = 40, FAR = 120;
	static final int DOOR_MIN = 120, DOOR_SPAN = 80;
	/** Nothing this close to the room's middle (the room and its open corner) or to the door. */
	static final int CLEAR_ROOM = 12, CLEAR_DOOR = 4;

	record Piece(Level12Kind kind, Direction facing, Pose pose, boolean worn) {
	}

	/** The door out in the white: its lower half's x, z and the way it faces (toward the room). */
	record Door(int x, int z, Direction facing) {
	}

	private Level12Plan() {
	}

	static Door door(long seed) {
		double angle = unit(seed, 0, 0, 1201) * Math.PI * 2;
		double d = DOOR_MIN + unit(seed, 0, 0, 1202) * DOOR_SPAN;
		int x = (int) Math.round(Math.cos(angle) * d), z = (int) Math.round(Math.sin(angle) * d);
		return new Door(x, z, toward(x, z, 0, 0));
	}

	/** The way from (x, z) toward (tx, tz), along whichever axis is longer. */
	static Direction toward(int x, int z, int tx, int tz) {
		int dx = tx - x, dz = tz - z;
		if (Math.abs(dx) >= Math.abs(dz)) return dx >= 0 ? Direction.EAST : Direction.WEST;
		return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
	}

	/** The room's own: the desk over the hole and the chair at it, facing the door across the desk. */
	static @Nullable Piece room(int x, int z) {
		if (x == Level12ChunkGenerator.DESK_X && z == Level12ChunkGenerator.DESK_Z) return new Piece(Level12Kind.DESK, Direction.NORTH, Pose.UPRIGHT, false);
		if (x == Level12ChunkGenerator.CHAIR_X && z == Level12ChunkGenerator.CHAIR_Z) return new Piece(Level12Kind.ROOM_CHAIR, Direction.SOUTH, Pose.UPRIGHT, false);
		return null;
	}

	/** The piece of furniture standing on the floor at (x, z), or null. */
	static @Nullable Piece piece(long seed, int x, int z) {
		if (Level12ChunkGenerator.inRoom(x, z)) return room(x, z);
		int cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL);
		if (x != cx * CELL + 1 + below(seed, cx, cz, 1210, CELL - 2) || z != cz * CELL + 1 + below(seed, cx, cz, 1211, CELL - 2)) return null;
		double r = Math.hypot(x, z);
		if (r < CLEAR_ROOM) return null;
		Door door = door(seed);
		if (Math.abs(x - door.x()) <= CLEAR_DOOR && Math.abs(z - door.z()) <= CLEAR_DOOR) return null;
		int band = r < NEAR ? 0 : r < FAR ? 1 : 2;
		if (unit(seed, cx, cz, 1212) >= (band == 0 ? 0.06 : band == 1 ? 0.2 : 0.45)) return null;
		Level12Kind kind = Level12Kind.LOOSE[below(seed, cx, cz, 1213, Level12Kind.LOOSE.length)];
		double w = unit(seed, cx, cz, 1214), p = unit(seed, cx, cz, 1215);
		boolean worn = band == 1 ? w < 0.5 : band == 2 && w < 0.85;
		Pose pose = band == 0 ? Pose.UPRIGHT
				: band == 1 ? (p < 0.6 ? Pose.UPRIGHT : p < 0.85 ? Pose.FALLEN : Pose.SUNK)
				: (p < 0.25 ? Pose.UPRIGHT : p < 0.5 ? Pose.FALLEN : Pose.SUNK);
		Direction facing = kind.chair() && pose == Pose.SUNK ? toward(x, z, door.x(), door.z())
				: Direction.from2DDataValue(below(seed, cx, cz, 1216, 4));
		return new Piece(kind, facing, pose, worn);
	}

	/** Sanity lost a second this far from the room (二.1's table). */
	static float drain(double distance) {
		return distance < NEAR ? 0 : distance < FAR ? 0.1F : distance < 300 ? 0.3F : 0.5F;
	}

	/** The room's hum (1 at the room, gone by 60 blocks) and the ringing that takes its place (from 40, to 0.35). */
	static float hum(double distance) {
		return (float) Math.max(0, 1 - distance / 60);
	}

	static float ring(double distance) {
		return (float) Math.min(0.35, Math.max(0, (distance - 40) / 300));
	}

	/** Whether anyone looking from {@code eye} along {@code look} would see {@code at}. */
	static boolean seen(net.minecraft.world.phys.Vec3 eye, net.minecraft.world.phys.Vec3 look, net.minecraft.world.phys.Vec3 at) {
		net.minecraft.world.phys.Vec3 to = at.subtract(eye);
		double d = to.length();
		return d < 80 && to.dot(look) / Math.max(d, 1e-6) > 0.35;
	}
}
