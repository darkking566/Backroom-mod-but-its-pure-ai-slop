package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.core.ExitSigns;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.RoadWalk;
import dev.noclip.backrooms.core.RoadWalk.Walk;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.level11.Level11Exits.Trail;
import dev.noclip.backrooms.level11.Level11Layout.Arch;
import dev.noclip.backrooms.level11.Level11Layout.Building;
import dev.noclip.backrooms.level11.Level11Layout.Cell;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.DoorBlock;
import org.jspecify.annotations.Nullable;

import static dev.noclip.backrooms.level11.Level11Layout.GROUND;
import static dev.noclip.backrooms.level11.Level11Layout.P;

/**
 * Level 11's ways out as the player meets them (Level11Exits has where they are), checked once a second: walking in
 * at an exit building's door, dropping down an open manhole, standing in a thicket or on unrendered ground, staying
 * long in a hospital or by the old boilers, walking a trail to its end, and the passive ones (決策 4: a warning first,
 * then, a few seconds later and only if you are still there, gone). Each exit is tried at most every ten seconds, so
 * a refusal is not said every step. Also the words by each (core.ExitSigns).
 */
public final class Level11ExitWatch {
	/** Spray-can white. */
	private static final int SPRAY = 0xE8E4D8;
	static final int RETRY = 200;
	/** Seconds in a thicket or on unrendered ground before it takes you. */
	static final int ZONE_SECONDS = 2;
	/** Sideways slack on a trail (its street's width and a little). */
	static final double SLACK = 14, SHARE = 0.5;
	/** Tests turn the passive exits' chances up (1 = as planned). */
	static double passiveScale = 1;

	private record Pending(String key, long at) {
	}

	private static final Map<UUID, Map<String, Long>> TRIED = ServerState.track(new HashMap<>());
	private static final Map<UUID, Map<String, Integer>> COUNTS = ServerState.track(new HashMap<>());
	private static final Map<UUID, Map<String, Walk>> WALKS = ServerState.track(new HashMap<>());
	private static final Map<UUID, Pending> PENDING = ServerState.track(new HashMap<>());

	private Level11ExitWatch() {
	}

	static void register() {
		ExitSigns.Builder signs = ExitSigns.level(Level11::is, SPRAY);
		for (L11.Mat m : L11.Mat.values()) {
			if (m.shape == L11.Shape.EXIT) signs = signs.wall("l11." + Level11Exits.clickKey(m), Level11Blocks.block(m));
		}
		signs.extra(Level11ExitWatch::planned).register();
		PlayerTicks.register(player -> {
			if (player.level() instanceof ServerLevel level && Level11.is(level) && level.getGameTime() % 20 == 0) second(player, level);
		});
	}

	static long seed(ServerLevel level) {
		return Level11ChunkGenerator.planSeed(level.getChunkSource().randomState());
	}

	/** Once a second in Level 11. */
	static void second(ServerPlayer player, ServerLevel level) {
		if (player.isSpectator()) return;
		long seed = seed(level), now = level.getGameTime();
		UUID id = player.getUUID();
		int x = player.getBlockX(), y = player.getBlockY(), z = player.getBlockZ();
		Building b = Level11Layout.buildingAt(seed, x, z);
		boolean indoors = b != null && y >= GROUND + 1 && y < b.roofY();

		// a door
		if (b != null) {
			String key = Level11Exits.doorKey(seed, b);
			if (key != null && Level11Exits.inDoorway(b, x, y, z)) tryExit(player, key, now);
		}
		// a manhole
		String hole = Level11Exits.manhole(seed, x, z);
		if (hole != null && y <= GROUND - 2) tryExit(player, hole, now);
		// zones
		Cell cell = Level11Layout.cellAt(seed, x, z);
		int[] thicket = Level11Exits.thicket(seed, cell);
		count(player, "63", thicket != null && Level11Exits.inThicket(thicket, x, z) && y <= GROUND + 2, ZONE_SECONDS, now);
		count(player, "75", Level11Exits.unrendered(seed, cell) && b == null && y <= GROUND + 3 && y >= GROUND, ZONE_SECONDS, now);
		count(player, "12", Level11DeadCity.isNarrowGap(seed, x, y, z), ZONE_SECONDS + 1, now);
		// staying
		int floor = b == null ? -1 : Math.floorDiv(y - GROUND, Level11Layout.FLOOR_H);
		count(player, "511", indoors && b.arch() == Arch.HOSPITAL && floor >= 1, Level11Exits.staySeconds("511"), now);
		count(player, "141", indoors && floor >= 0 && floor < b.floors() && Level11Floors.use(seed, b, floor) == Level11Floors.Use.MECH,
				Level11Exits.staySeconds("141"), now);
		// trails
		Map<String, Walk> walks = WALKS.computeIfAbsent(id, k -> new HashMap<>());
		for (Trail t : Level11Exits.trails(seed)) {
			double side = Math.abs(player.getX() - t.line() * P);
			Walk w = t.covers(z) ? RoadWalk.next(walks.get(t.key()), t.key().hashCode(), t.progress(player.getZ()), side, 1, SLACK) : null;
			if (w == null) walks.remove(t.key());
			else {
				walks.put(t.key(), w);
				if (RoadWalk.arrived(w, t.length(), SHARE)) {
					walks.remove(t.key());
					tryExit(player, t.key(), now);
				}
			}
		}
		// passive (決策 4)
		passive(player, level, seed, b, indoors, x, y, z, now);
	}

	private static void passive(ServerPlayer player, ServerLevel level, long seed, @Nullable Building b, boolean indoors, int x, int y, int z, long now) {
		UUID id = player.getUUID();
		int inside = counts(player).merge("indoors", indoors ? 1 : 0, (old, one) -> one == 0 ? 0 : old + 1);
		List<String> now2 = new ArrayList<>();
		if (Level11Exits.passiveAllowed(x, z)) {
			if (!indoors && nearGiant(seed, x, z)) now2.add("164");
			if (indoors) now2.add("178");
			if (indoors) now2.add("470");
			if (level.getBlockState(player.blockPosition()).getBlock() instanceof DoorBlock) now2.add("402");
		}
		Pending p = PENDING.get(id);
		if (p != null) {
			if (!now2.contains(p.key())) PENDING.remove(id);
			else if (now >= p.at()) {
				PENDING.remove(id);
				tryExit(player, p.key(), now);
			}
			return;
		}
		for (String key : now2) {
			if (level.getRandom().nextDouble() < Level11Exits.passiveChance(key, inside) * passiveScale) {
				PENDING.put(id, new Pending(key, now + Level11Exits.WARNING_SECONDS * 20L));
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l11.omen." + key).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
				level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.AMBIENT, 0.6F, 0.5F);
				return;
			}
		}
	}

	/** Tests: as if the player had already walked part of a trail. */
	static void setWalk(ServerPlayer player, String key, Walk walk) {
		WALKS.computeIfAbsent(player.getUUID(), k -> new HashMap<>()).put(key, walk);
	}

	/** A passive exit waiting on this player (tests). */
	static @Nullable String pending(ServerPlayer player) {
		Pending p = PENDING.get(player.getUUID());
		return p == null ? null : p.key();
	}

	static boolean nearGiant(long seed, int x, int z) {
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				for (Building g : Level11Layout.cellAt(seed, x + i * P, z + j * P).buildings()) {
					if (Level11Exits.plainGiant(g) && x >= g.x0() - 8 && x <= g.x1() + 8 && z >= g.z0() - 8 && z <= g.z1() + 8) return true;
				}
			}
		}
		return false;
	}

	private static Map<String, Integer> counts(ServerPlayer player) {
		return COUNTS.computeIfAbsent(player.getUUID(), k -> new HashMap<>());
	}

	private static void count(ServerPlayer player, String key, boolean in, int needed, long now) {
		Map<String, Integer> c = counts(player);
		if (!in) {
			c.remove(key);
			return;
		}
		int s = c.getOrDefault(key, 0) + 1;
		if (s >= needed) {
			s = 0;
			tryExit(player, key, now);
		}
		c.put(key, s);
	}

	static boolean tryExit(ServerPlayer player, String key, long now) {
		Map<String, Long> tried = TRIED.computeIfAbsent(player.getUUID(), u -> new HashMap<>());
		Long last = tried.get(key);
		if (last != null && now - last < RETRY && now >= last) return false;
		tried.put(key, now);
		LevelExits.use(player, key);
		return true;
	}

	// --- the words -------------------------------------------------------------------------------------------------

	/** Words that belong to the plan, for one chunk: exit buildings' doors, manholes, thickets, unrendered plazas, trails, the exit street. */
	static List<ExitSigns.Hint> planned(ServerLevel level, ChunkPos chunk) {
		long seed = seed(level);
		List<ExitSigns.Hint> out = new ArrayList<>();
		int x0 = chunk.getMinBlockX(), z0 = chunk.getMinBlockZ(), x1 = x0 + 15, z1 = z0 + 15;
		Cell cell = Level11Layout.cellAt(seed, x0, z0);
		for (Building b : cell.buildings()) {
			String key = Level11Exits.doorKey(seed, b);
			if (key == null) continue;
			int[] door = Level11Places.door(b);
			// above the door, on the facade
			int dir = b.front(), fx = door[0] - L11.dx(dir) * 3, fz = door[1] - L11.dz(dir) * 3;
			if (in(fx, fz, x0, z0, x1, z1)) out.add(ExitSigns.onWall("l11." + key, new BlockPos(fx, GROUND + 3, fz), face(dir), 70));
		}
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				String hole = Level11Exits.manhole(seed, x, z);
				if (hole != null) out.add(ExitSigns.onFloor("l11." + hole, new BlockPos(x + 1, GROUND + 1, z), Direction.EAST));
			}
		}
		int[] thicket = Level11Exits.thicket(seed, cell);
		if (thicket != null && in(thicket[0] - 3, thicket[1], x0, z0, x1, z1)) {
			out.add(ExitSigns.onFloor("l11.63", new BlockPos(thicket[0] - 3, GROUND + 1, thicket[1]), Direction.WEST));
		}
		if (Level11Exits.unrendered(seed, cell) && in(cell.x0(), cell.z0(), x0, z0, x1, z1)) {
			out.add(ExitSigns.onFloor("l11.75", new BlockPos(cell.x0(), GROUND + 1, cell.z0()), Direction.NORTH));
		}
		for (Trail t : Level11Exits.trails(seed)) {
			int tx = t.line() * P;
			if (in(tx, t.z0(), x0, z0, x1, z1)) out.add(ExitSigns.onFloor("l11." + t.key(), new BlockPos(tx, GROUND + 1, t.z0()), Direction.NORTH));
		}
		int[] street = Level11Exits.streetBox();
		int mid = Level11Exits.STREET_LINE * P;
		for (int z : new int[] {street[1], street[3]}) {
			int zz = z == street[1] ? z - 1 : z + 1;
			if (in(mid, zz, x0, z0, x1, z1)) out.add(ExitSigns.onFloor("l11.exit_street", new BlockPos(mid, GROUND + 1, zz), z == street[1] ? Direction.NORTH : Direction.SOUTH));
		}
		if (in(street[0] + 1, street[1] - 4, x0, z0, x1, z1)) {
			out.add(ExitSigns.onFloor("l11.memorial", new BlockPos(street[0] + 1, GROUND + 1, street[1] - 4), Direction.NORTH));
		}
		return out;
	}

	private static boolean in(int x, int z, int x0, int z0, int x1, int z1) {
		return x >= x0 && x <= x1 && z >= z0 && z <= z1;
	}

	private static Direction face(int facing) {
		return switch (facing) {
			case L11.NORTH -> Direction.NORTH;
			case L11.EAST -> Direction.EAST;
			case L11.SOUTH -> Direction.SOUTH;
			default -> Direction.WEST;
		};
	}
}
