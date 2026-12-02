package dev.noclip.backrooms.level0;

import com.mojang.math.Transformation;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A few words written beside every way out of Level 0 that is not a plain door (docs/1-遊戲玩法/README.md, "出口與
 * 提示"; the user, 2026-11-30): something about where it leads, or a warning that makes you want to do the very thing
 * it warns against ("never tear down the poster"). Whether to listen is up to the player.
 *
 * <p>Written as text on the wall above the exit (on the floor beside it, for the ones in the floor) the first time
 * its chunk of the centre Stage loads; Level 0's copies are never reached, so they are not written there.
 */
public final class ExitHints {
	public static final String TAG = "noclip_exit_hint";
	/**
	 * Chunks of the centre Stage loaded but not yet written in, by level: a chunk's entities only load once a player
	 * comes near enough, often long after the chunk itself, and nothing can be checked for duplicates before that.
	 */
	private static final java.util.Map<ServerLevel, java.util.Set<Long>> PENDING = new java.util.WeakHashMap<>();

	private ExitHints() {
	}

	static void register() {
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
			if (!Level0.is(level)) return;
			ChunkPos pos = chunk.getPos();
			if (!Level0Space.original(pos.getMinBlockX()) && !Level0Space.original(pos.getMaxBlockX())) return;
			if (!Level0Space.original(pos.getMinBlockZ()) && !Level0Space.original(pos.getMaxBlockZ())) return;
			PENDING.computeIfAbsent(level, l -> new java.util.HashSet<>()).add(pos.pack());
		});
		ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
			var pending = PENDING.get(level);
			if (pending != null) pending.remove(chunk.getPos().pack());
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 7) return;
			for (var entry : PENDING.entrySet()) {
				ServerLevel level = entry.getKey();
				for (var it = entry.getValue().iterator(); it.hasNext(); ) {
					long packed = it.next();
					if (!level.areEntitiesLoaded(packed)) continue;
					it.remove();
					write(level, ChunkPos.unpack(packed));
				}
			}
		});
	}

	/** One hint: what it says (graffiti.noclip_backrooms.exit.<key>), where, and whether it lies on the floor. */
	record Hint(String key, double x, double y, double z, boolean floor) {
	}

	/** The hint for the exit in this cell, or null. */
	static Hint hintAt(long seed, int cx, int cz) {
		int c = Maze.CENTER, fy = Level0ChunkGenerator.FLOOR_Y;
		double midX = cx * Maze.CELL + c + 0.5;
		AnomalyExitPlan.Placement exit = AnomalyExitPlan.exitAtCell(seed, cx, cz);
		if (exit != null) {
			String key = exit.kind().name().toLowerCase(java.util.Locale.ROOT);
			return switch (exit.kind()) {
				// In the floor: written on the carpet just south of it.
				case STEAM_GRATE_2, CARPET_27 -> new Hint(key, midX, fy + 1.02, cz * Maze.CELL + c + 2.3, true);
				// High up, the door itself is above eye level: under it, then.
				case DOOR_FLOATING_193 -> new Hint(key, midX, fy + 2.1, cz * Maze.CELL + c + 0.02, false);
				// On the south face of the wall behind it, above.
				default -> new Hint(key, midX, fy + 3.35, cz * Maze.CELL + c + 0.02, false);
			};
		}
		ZonePoiPlan.MysteryExit mystery = ZonePoiPlan.mysteryExitAtCell(seed, cx, cz);
		if (mystery != null) {
			return new Hint("mystery_" + mystery.kind().name().toLowerCase(java.util.Locale.ROOT), midX, fy + 3.35,
					cz * Maze.CELL + c + 1.02, false);
		}
		return null;
	}

	/** Where the hint nearest {@code around} is written (in its centre Stage), within {@code cells} cells; null if none. */
	public static net.minecraft.world.phys.Vec3 nearest(ServerLevel level, BlockPos around, int cells) {
		long seed = Level0ChunkGenerator.mazeSeed(level.getChunkSource().randomState());
		int ocx = Math.floorDiv(around.getX(), Maze.CELL), ocz = Math.floorDiv(around.getZ(), Maze.CELL);
		net.minecraft.world.phys.Vec3 best = null;
		for (int dx = -cells; dx <= cells; dx++) {
			for (int dz = -cells; dz <= cells; dz++) {
				Hint hint = hintAt(seed, ocx + dx, ocz + dz);
				if (hint == null || !Level0Space.original((int) Math.floor(hint.x())) || !Level0Space.original((int) Math.floor(hint.z()))) continue;
				var at = new net.minecraft.world.phys.Vec3(hint.x(), hint.y(), hint.z());
				if (best == null || at.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(around)) < best.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(around))) best = at;
			}
		}
		return best;
	}

	private static void write(ServerLevel level, ChunkPos pos) {
		long seed = Level0ChunkGenerator.mazeSeed(level.getChunkSource().randomState());
		for (int cx = Math.floorDiv(pos.getMinBlockX(), Maze.CELL); cx <= Math.floorDiv(pos.getMaxBlockX(), Maze.CELL); cx++) {
			for (int cz = Math.floorDiv(pos.getMinBlockZ(), Maze.CELL); cz <= Math.floorDiv(pos.getMaxBlockZ(), Maze.CELL); cz++) {
				Hint hint = hintAt(seed, cx, cz);
				if (hint == null) continue;
				int bx = (int) Math.floor(hint.x()), bz = (int) Math.floor(hint.z());
				if (bx < pos.getMinBlockX() || bx > pos.getMaxBlockX() || bz < pos.getMinBlockZ() || bz > pos.getMaxBlockZ()) continue;
				if (!Level0Space.original(bx) || !Level0Space.original(bz)) continue;
				AABB around = new AABB(hint.x() - 1, hint.y() - 1, hint.z() - 1, hint.x() + 1, hint.y() + 1, hint.z() + 1);
				if (!level.getEntitiesOfClass(Display.TextDisplay.class, around, e -> e.entityTags().contains(TAG)).isEmpty()) continue;
				place(level, hint);
			}
		}
	}

	static void place(ServerLevel level, Hint hint) {
		Display.TextDisplay text = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level);
		text.setText(dev.noclip.backrooms.core.story.Scrawl.of(Component.translatable("graffiti.noclip_backrooms.exit." + hint.key())).withColor(0x2A1A12));
		text.setBackgroundColor(0);
		text.setLineWidth(110);
		text.setBillboardConstraints(Display.BillboardConstraints.FIXED);
		text.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.8F, 0.8F, 0.8F), new Quaternionf()));
		// Facing south, out from the wall; on the floor, lying face up, read standing south of it.
		text.snapTo(hint.x(), hint.y(), hint.z(), 0, hint.floor() ? -90 : 0);
		level.addFreshEntity(text);
		text.addTag(TAG);
	}
}
