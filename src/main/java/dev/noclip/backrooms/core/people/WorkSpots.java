package dev.noclip.backrooms.core.people;

import dev.noclip.backrooms.BackroomsMod;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Something for a {@link Person} to be busy at: a free floor cell beside a wanted block (work: the tag {@code npc_work_spots}).
 * This only chooses the place; whoever walks the person gets them there with its own walker.
 */
public final class WorkSpots {
	public static final TagKey<Block> BLOCKS = TagKey.create(Registries.BLOCK, BackroomsMod.id("npc_work_spots"));
	// The Trader's Keep has its lockers 22 blocks from its counters.
	private static final int RADIUS = 24;

	/** Where to stand (the middle of the cell) and the middle of the thing worked at. */
	public record Spot(Vec3 stand, Vec3 target) {
	}

	private WorkSpots() {
	}

	/**
	 * A random spot around {@code centre} (the camp's middle: the mob may be far out), away from where the mob stands now
	 * and from other people; null if there is none.
	 */
	public static Spot pick(ServerLevel level, Mob mob, BlockPos centre, Predicate<BlockPos> wanted) {
		Map<Block, List<Spot>> found = new LinkedHashMap<>();
		for (BlockPos at : BlockPos.betweenClosed(centre.offset(-RADIUS, 0, -RADIUS), centre.offset(RADIUS, 0, RADIUS))) {
			if (!level.isLoaded(at) || !wanted.test(at.immutable())) continue;
			for (Direction side : Direction.Plane.HORIZONTAL) {
				BlockPos stand = at.relative(side);
				Vec3 feet = Vec3.atBottomCenterOf(stand);
				if (feet.distanceToSqr(mob.position()) < 4 || !free(level, stand)) continue;
				if (!level.getEntitiesOfClass(Person.class, new AABB(stand).inflate(0.5), p -> p != mob).isEmpty()) continue;
				found.computeIfAbsent(level.getBlockState(at).getBlock(), b -> new ArrayList<>()).add(new Spot(feet, Vec3.atBottomCenterOf(at)));
			}
		}
		if (found.isEmpty()) return null;
		// The kind of thing first, so a row of six lockers is not six times as likely as the one desk.
		List<List<Spot>> kinds = List.copyOf(found.values());
		List<Spot> spots = kinds.get(level.getRandom().nextInt(kinds.size()));
		return spots.get(level.getRandom().nextInt(spots.size()));
	}

	private static boolean free(ServerLevel level, BlockPos at) {
		return level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir()
				&& !level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty();
	}
}
