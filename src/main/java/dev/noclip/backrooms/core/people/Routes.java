package dev.noclip.backrooms.core.people;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The shortest way over a flat floor, cell by cell. Vanilla's pathfinder takes anything short of a full cube (a locker,
 * a desk) for open ground, so people sent by it walk into the furniture.
 */
public final class Routes {
	private static final int REACH = 40;

	private Routes() {
	}

	/** The cells to walk from {@code from} to {@code to}, both included, or null. The first cell need not be open. */
	public static List<BlockPos> find(BlockPos from, BlockPos to, Predicate<BlockPos> open) {
		return find(from, to::equals, open);
	}

	/** The way to the nearest cell that is a goal, or null if none can be reached. */
	public static List<BlockPos> find(BlockPos from, Predicate<BlockPos> goal, Predicate<BlockPos> open) {
		Map<BlockPos, BlockPos> came = new HashMap<>();
		var queue = new ArrayDeque<BlockPos>();
		came.put(from, from);
		queue.add(from);
		while (!queue.isEmpty()) {
			BlockPos at = queue.poll();
			if (goal.test(at)) {
				var way = new LinkedList<BlockPos>();
				for (BlockPos step = at; !step.equals(from); step = came.get(step)) way.addFirst(step);
				way.addFirst(from);
				return way;
			}
			for (Direction side : Direction.Plane.HORIZONTAL) {
				BlockPos next = at.relative(side);
				if (came.containsKey(next) || Math.abs(next.getX() - from.getX()) > REACH || Math.abs(next.getZ() - from.getZ()) > REACH
						|| !open.test(next)) continue;
				came.put(next, at);
				queue.add(next);
			}
		}
		return null;
	}
}
