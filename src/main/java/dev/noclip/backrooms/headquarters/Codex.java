package dev.noclip.backrooms.headquarters;

import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.org.Organization;
import dev.noclip.backrooms.core.org.Orgs;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The codex (docs/1-遊戲玩法/組織與總部維度.md, "七、做的順序" 7; the user, 2026-12-01): a wall of frames, one for each
 * level, on which players hang a photo they took there. It is spread over the headquarters in the order players meet
 * the organisations: by the shallowest level each has an outpost in (M.E.G. first), M.E.G.'s wall holds Levels 0 to 20,
 * the next organisation's 21 to 40, the next 41 to 60, and so on. Only the levels the game has are framed; a new level
 * gets its frame on the wall it belongs to the next time that wall is looked after.
 */
public final class Codex {
	/** Levels on each wall after M.E.G.'s (whose also has Level 0). */
	public static final int SPAN = 20;
	/** How often the walls are looked after (frames put up where missing), in ticks. */
	private static final int CARE = 100;

	private Codex() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % CARE == 0) care(server);
		});
	}

	/**
	 * The organisations in the order players meet them: by the shallowest level of their outposts, ties in the
	 * headquarters' order (so M.E.G. before B.N.T.G.), the ones with no outpost yet at the end.
	 */
	public static List<String> order() {
		List<String> out = new ArrayList<>(Headquarters.ORGS);
		out.sort(Comparator.comparingDouble(Codex::firstOutpost).thenComparingInt(Headquarters.ORGS::indexOf));
		return out;
	}

	private static double firstOutpost(String org) {
		Organization o = Orgs.get(org);
		if (o == null) return Double.MAX_VALUE;
		return o.outposts().stream().mapToDouble(Codex::number).min().orElse(Double.MAX_VALUE);
	}

	/** A level's number for ordering: "0.1" is 0.1, "1.01" 1.01; a level not written as a number goes last. */
	public static double number(String level) {
		try {
			return Double.parseDouble(level);
		} catch (NumberFormatException e) {
			return Double.MAX_VALUE;
		}
	}

	/** The first and last level numbers on an organisation's wall: 0 to 20 for the first, then twenty each. */
	public static int[] range(String org) {
		return rangeAt(order().indexOf(org));
	}

	/** The first and last level numbers on the {@code k}-th wall (0 is M.E.G.'s); an empty range for none. */
	static int[] rangeAt(int k) {
		if (k < 0) return new int[] {-1, -2};
		return k == 0 ? new int[] {0, SPAN} : new int[] {SPAN * k + 1, SPAN * (k + 1)};
	}

	/** Whose wall a level's frame hangs on. */
	public static @Nullable String wallOf(String level) {
		double n = Math.floor(number(level));
		for (String org : order()) {
			int[] r = range(org);
			if (n >= r[0] && n <= r[1]) return org;
		}
		return null;
	}

	/** The levels the game has whose frames hang on an organisation's wall, in order. */
	public static List<String> levels(String org) {
		int[] r = range(org);
		List<String> out = new ArrayList<>();
		for (String level : BackroomsDimensions.registeredKeys()) {
			double n = Math.floor(number(level));
			if (n >= r[0] && n <= r[1]) out.add(level);
		}
		out.sort(Comparator.comparingDouble(Codex::number).thenComparing(Comparator.naturalOrder()));
		return out;
	}

	/** Puts up whatever frames, and the memorial, are missing in the loaded parts of the headquarters. */
	static void care(MinecraftServer server) {
		ServerLevel level = Headquarters.level(server);
		if (level == null || level.players().isEmpty()) return;
		for (String org : Headquarters.ORGS) {
			ZonePlan plan = Headquarters.plan(org);
			if (plan == null) continue;
			BlockPos middle = Headquarters.zoneOf(org);
			ZonePlan.CodexWall wall = plan.codexWall();
			if (wall != null) {
				List<String> levels = levels(org);
				for (int i = 0; i < Math.min(levels.size(), wall.slots()); i++) {
					BlockPos at = wall.slot(i).offset(middle.getX(), 0, middle.getZ());
					if (!level.isLoaded(at)) continue;
					BlockState state = level.getBlockState(at);
					if (state.is(CodexBlocks.FRAME) && level.getBlockEntity(at) instanceof CodexFrameBlockEntity frame
							&& levels.get(i).equals(frame.level())) continue;
					level.setBlock(at, CodexBlocks.FRAME.defaultBlockState().setValue(CodexFrameBlock.FACING, wall.facing()), Block.UPDATE_ALL);
					if (level.getBlockEntity(at) instanceof CodexFrameBlockEntity frame) frame.setLevel(levels.get(i));
				}
			}
			BlockPos memorial = plan.memorial();
			if (memorial != null) {
				BlockPos at = memorial.offset(middle.getX(), 0, middle.getZ());
				if (level.isLoaded(at) && !level.getBlockState(at).is(CodexBlocks.MEMORIAL)) {
					level.setBlock(at, CodexBlocks.MEMORIAL.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		}
	}
}
