package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * B06 lost-cave reshuffling (docs/5-樓層/015-Level8-洞穴系統.md 四.2): a cave nobody has been within {@value #NEAR} blocks
 * of for three minutes gets its next version (Level8Caves), so coming back it is another cave; its gravity, tunnels and
 * seams stay put.
 *
 * <p>Neither of the plan's two routes: chunks are generated and saved as usual, always at version 0, and a reshuffled
 * cave is rewritten block by block, right away in loaded chunks and as each of its other chunks loads. Route A (don't
 * save, regenerate) has no clean hook in Minecraft; route B (seamless teleport, Edge Shift) needs every cave twice.
 */
public final class Level8Shuffle {
	/** Three minutes away. */
	public static final int AWAY_TICKS = 3 * 60 * 20;
	/** How long a loaded chunk may take to be fully there before its rewrite is given up (it unloaded again). */
	static final int PENDING_TICKS = 200;
	static final int NEAR = 48;

	record CellPos(int cx, int cy, int cz) {
	}

	/**
	 * One level's caves. shortcut: kept in memory only; fine while Level 8 is a dynamic level deleted when everyone
	 * leaves (BackroomsDimensions), save it with the level if it ever becomes permanent.
	 */
	private static final class State {
		final long seed;
		final Map<CellPos, Integer> versions = new HashMap<>();
		/** Caves someone has been near, and when; only these can reshuffle (the rock is endless). */
		final Map<CellPos, Long> seen = new HashMap<>();
		/** The version each chunk of a cave was last written at (absent: 0, as generated). */
		final Map<CellPos, Map<Long, Integer>> built = new HashMap<>();
		/** Chunks that loaded, and the game time they did. */
		final Map<Long, Long> pendingChunks = new HashMap<>();
		long scanned = -1;

		State(long seed) {
			this.seed = seed;
		}
	}

	private static final Map<ResourceKey<Level>, State> STATES = ServerState.track(new HashMap<>());

	private Level8Shuffle() {
	}

	static void register() {
		PlayerTicks.register(Level8Shuffle::tick);
		// Rewriting inside the load event is unsafe (the chunk is not in the level yet): queue it for the next tick.
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
			State st = STATES.get(level.dimension());
			if (st != null && !st.versions.isEmpty()) st.pendingChunks.putIfAbsent(chunk.getPos().pack(), level.getGameTime());
		});
		ServerLevelEvents.UNLOAD.register((server, level) -> STATES.remove(level.dimension()));
	}

	private static State state(ServerLevel level) {
		return STATES.computeIfAbsent(level.dimension(), k -> new State(Level8ChunkGenerator.planSeed(level.getChunkSource().randomState())));
	}

	public static int version(ServerLevel level, int cx, int cy, int cz) {
		State st = STATES.get(level.dimension());
		return st == null ? 0 : st.versions.getOrDefault(new CellPos(cx, cy, cz), 0);
	}

	public static Level8Caves.Versions versions(ServerLevel level) {
		return (cx, cy, cz) -> version(level, cx, cy, cz);
	}

	static void tick(ServerPlayer player) {
		ServerLevel level = player.level();
		if (!Level8.is(level)) return;
		State st = state(level);
		if (!st.pendingChunks.isEmpty()) {
			// A chunk can announce its load before it is fully there: keep it pending until it is (it was dropped
			// before, and that slice of the cave stayed at version 0). One still not there after PENDING_TICKS is let go.
			for (var it = st.pendingChunks.entrySet().iterator(); it.hasNext(); ) {
				var e = it.next();
				LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(e.getKey()), ChunkPos.getZ(e.getKey()));
				if (chunk != null) {
					syncChunk(level, st, chunk);
					it.remove();
				} else if (level.getGameTime() - e.getValue() > PENDING_TICKS) {
					it.remove();
				}
			}
		}
		long now = level.getGameTime();
		if (now % 20 != 0) return;
		see(st, player.position(), now);
		heal(level, st, player.position());
		if (st.scanned == now) return;
		st.scanned = now;
		for (var it = st.seen.entrySet().iterator(); it.hasNext(); ) {
			var e = it.next();
			if (now - e.getValue() < AWAY_TICKS) continue;
			it.remove();
			bump(level, e.getKey().cx(), e.getKey().cy(), e.getKey().cz());
		}
	}

	/**
	 * Brings the loaded chunks of reshuffled caves near a player to their version, once a second. A chunk can miss both
	 * the bump (not reachable through getChunkNow at that moment) and a load event (it never unloaded); this catches it.
	 * Cheap: sync skips chunks already built at the cave's version.
	 */
	private static void heal(ServerLevel level, State st, Vec3 p) {
		double reach = NEAR + Level8Caves.CELL;
		for (CellPos cell : st.versions.keySet()) {
			double dx = (cell.cx() + 0.5) * Level8Caves.CELL - p.x, dy = (cell.cy() + 0.5) * Level8Caves.CELL - p.y,
					dz = (cell.cz() + 0.5) * Level8Caves.CELL - p.z;
			if (dx * dx + dy * dy + dz * dz > reach * reach) continue;
			int x0 = cell.cx() * Level8Caves.CELL, z0 = cell.cz() * Level8Caves.CELL;
			for (int chx = x0 >> 4; chx <= (x0 + Level8Caves.CELL - 1) >> 4; chx++) {
				for (int chz = z0 >> 4; chz <= (z0 + Level8Caves.CELL - 1) >> 4; chz++) {
					LevelChunk chunk = level.getChunkSource().getChunkNow(chx, chz);
					if (chunk != null) sync(level, st, chunk, cell);
				}
			}
		}
	}

	/** Tests: as if {@code ticks} had passed since every cave was last seen (three real minutes are too long to wait). */
	static void age(ServerLevel level, long ticks) {
		State st = STATES.get(level.dimension());
		if (st != null) st.seen.replaceAll((cell, t) -> t - ticks);
	}

	static boolean seen(ServerLevel level, int cx, int cy, int cz) {
		State st = STATES.get(level.dimension());
		return st != null && st.seen.containsKey(new CellPos(cx, cy, cz));
	}

	/** Marks every cave within NEAR blocks of a player as seen now. */
	private static void see(State st, Vec3 p, long now) {
		int r = NEAR / Level8Caves.CELL + 1;
		int pcx = Math.floorDiv((int) Math.floor(p.x), Level8Caves.CELL), pcy = Math.floorDiv((int) Math.floor(p.y), Level8Caves.CELL),
				pcz = Math.floorDiv((int) Math.floor(p.z), Level8Caves.CELL);
		for (int cx = pcx - r; cx <= pcx + r; cx++) {
			for (int cy = pcy - r; cy <= pcy + r; cy++) {
				for (int cz = pcz - r; cz <= pcz + r; cz++) {
					if (!Level8Caves.shuffles(st.seed, cx, cy, cz)) continue;
					double dx = Math.max(0, Math.max(cx * Level8Caves.CELL - p.x, p.x - (cx + 1) * Level8Caves.CELL));
					double dy = Math.max(0, Math.max(cy * Level8Caves.CELL - p.y, p.y - (cy + 1) * Level8Caves.CELL));
					double dz = Math.max(0, Math.max(cz * Level8Caves.CELL - p.z, p.z - (cz + 1) * Level8Caves.CELL));
					if (dx * dx + dy * dy + dz * dz <= NEAR * NEAR) st.seen.put(new CellPos(cx, cy, cz), now);
				}
			}
		}
	}

	/** The cave's next version: rewrites it in every loaded chunk now, the rest as they load. Public for tests. */
	public static void bump(ServerLevel level, int cx, int cy, int cz) {
		State st = state(level);
		if (!Level8Caves.shuffles(st.seed, cx, cy, cz)) return;
		CellPos cell = new CellPos(cx, cy, cz);
		st.versions.merge(cell, 1, Integer::sum);
		int x0 = cx * Level8Caves.CELL, z0 = cz * Level8Caves.CELL;
		for (int chx = x0 >> 4; chx <= (x0 + Level8Caves.CELL - 1) >> 4; chx++) {
			for (int chz = z0 >> 4; chz <= (z0 + Level8Caves.CELL - 1) >> 4; chz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(chx, chz);
				if (chunk != null) sync(level, st, chunk, cell);
			}
		}
	}

	private static void syncChunk(ServerLevel level, State st, LevelChunk chunk) {
		int cx = Math.floorDiv(chunk.getPos().getMinBlockX(), Level8Caves.CELL), cz = Math.floorDiv(chunk.getPos().getMinBlockZ(), Level8Caves.CELL);
		for (int cy = 0; cy < Level8Caves.LAYERS; cy++) {
			CellPos cell = new CellPos(cx, cy, cz);
			if (!st.versions.containsKey(cell)) continue;
			// A chunk that loads again may have come back as generated (version 0), whatever was built in it before.
			Map<Long, Integer> built = st.built.get(cell);
			if (built != null) built.remove(chunk.getPos().pack());
			sync(level, st, chunk, cell);
		}
	}

	/** Brings the part of a cave inside one chunk to the cave's current version. */
	private static void sync(ServerLevel level, State st, LevelChunk chunk, CellPos cell) {
		int version = st.versions.getOrDefault(cell, 0);
		Map<Long, Integer> built = st.built.computeIfAbsent(cell, k -> new HashMap<>());
		long packed = chunk.getPos().pack();
		if (built.getOrDefault(packed, 0) == version) return;
		built.put(packed, version);
		Level8Caves.Cell cave = Level8Caves.cell(st.seed, cell.cx(), cell.cy(), cell.cz(), version);
		int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ(), y0 = cell.cy() * Level8Caves.CELL;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = minX; x < minX + 16; x++) {
			for (int z = minZ; z < minZ + 16; z++) {
				for (int y = Math.max(y0, Level8Layout.MIN_Y + 1); y < Math.min(y0 + Level8Caves.CELL, Level8Layout.MAX_Y); y++) {
					BlockState want = Level8ChunkGenerator.placed(Level8ChunkGenerator.state(st.seed, Level8Caves.fill(st.seed, cave, x, y, z), x, y, z), y);
					if (chunk.getBlockState(pos.set(x, y, z)) != want) level.setBlock(pos, want, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				}
			}
		}
	}
}
