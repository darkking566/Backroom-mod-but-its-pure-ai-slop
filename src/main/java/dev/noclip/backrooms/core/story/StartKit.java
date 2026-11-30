package dev.noclip.backrooms.core.story;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What lies on the floor near where newcomers wake up in Level 0 (docs/1-遊戲玩法/README.md, "Level 0 的開場"): a
 * flashlight and a walkie-talkie, picked up with either mouse button (StoryBlocks.FloorPickup). There is one of each
 * for every three players in the stretch, on purpose never one each (the user, 2026-11-30): the others follow whoever
 * has the light and listen to whoever has the radio. More come from crafting or the wandering trader.
 */
public final class StartKit {
	/** One flashlight and one walkie-talkie for every this many players. */
	public static final int PLAYERS_PER_KIT = 3;
	/** How far from the landing they may lie, in blocks. */
	private static final int NEAR = 2, FAR = 7;
	/** How many kits each stretch of Level 0 has been given (by dimension path) since the server started. */
	private static final Map<String, Integer> GIVEN = new HashMap<>();

	private StartKit() {
	}

	static void register() {
		FirstTrip.onNewcomer(StartKit::place);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> GIVEN.clear());
	}

	/** Kits a stretch with this many players gets: one per three, at least one. */
	public static int kits(int players) {
		return Math.max(1, (players + PLAYERS_PER_KIT - 1) / PLAYERS_PER_KIT);
	}

	/** A newcomer landed: lay what their stretch is still owed beside them. */
	static void place(ServerPlayer player) {
		ServerLevel level = player.level();
		String stretch = level.dimension().identifier().getPath();
		int players = (int) level.players().stream().filter(p -> !p.isSpectator()).count();
		int owed = kits(players) - GIVEN.getOrDefault(stretch, 0);
		if (owed <= 0) return;
		List<BlockPos> spots = spots(level, player.blockPosition(), owed * 2, level.getRandom());
		int laid = 0;
		for (int i = 0; i < spots.size(); i++) {
			StoryBlocks.Kind kind = laid % 2 == 0 ? StoryBlocks.Kind.FLASHLIGHT : StoryBlocks.Kind.WALKIE_TALKIE;
			BlockState state = StoryBlocks.FLOOR_PICKUP.defaultBlockState()
					.setValue(StoryBlocks.FloorPickup.KIND, kind)
					.setValue(StoryBlocks.FloorPickup.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(level.getRandom()));
			level.setBlock(spots.get(i), state, Block.UPDATE_ALL);
			laid++;
		}
		GIVEN.merge(stretch, (laid + 1) / 2, Integer::sum);
	}

	/** Up to {@code count} free floor spots round {@code landing}, at least two blocks apart, nearest rings first. */
	static List<BlockPos> spots(ServerLevel level, BlockPos landing, int count, RandomSource random) {
		List<BlockPos> out = new ArrayList<>();
		for (int r = NEAR; r <= FAR && out.size() < count; r++) {
			List<BlockPos> ring = new ArrayList<>();
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					for (int dy = -1; dy <= 1; dy++) {
						BlockPos at = landing.offset(dx, dy, dz);
						if (free(level, at)) {
							ring.add(at);
							break;
						}
					}
				}
			}
			java.util.Collections.shuffle(ring, new java.util.Random(random.nextLong()));
			for (BlockPos at : ring) {
				if (out.size() >= count) break;
				if (out.stream().anyMatch(o -> o.distManhattan(at) < 2)) continue;
				out.add(at);
			}
		}
		return out;
	}

	/** Open air with headroom over a full floor, and nothing of the cable's there. */
	private static boolean free(ServerLevel level, BlockPos at) {
		if (!level.isLoaded(at)) return false;
		BlockState here = level.getBlockState(at);
		if (!here.isAir() || !level.getBlockState(at.above()).isAir()) return false;
		BlockPos below = at.below();
		return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
	}
}
