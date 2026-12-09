package dev.noclip.backrooms.core.gravity;

import dev.noclip.backrooms.core.ServerState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Where gravity points (docs/5-樓層/015-Level8-洞穴系統.md 四.3): boxes of one direction and strength, put by the level
 * (B06: one per cave), known to the server and copied to every client in that level, so items and arrows fall the same
 * way on both sides. A level without zones keeps vanilla gravity everywhere (and leaves the debug command alone).
 *
 * <p>A flippable zone (a lost area off the road) can suddenly turn: three seconds of warning (rubble rolling one way,
 * dust drifting, a low rumble), then its direction changes and everyone inside falls onto the new floor.
 */
public final class GravityZones {
	/** One box of gravity; later zones in a level win where they overlap. */
	public record Zone(int id, AABB box, Direction direction, float strength, boolean flippable) {
		Zone turned(Direction to) {
			return new Zone(id, box, to, strength, flippable);
		}
	}

	/** Direction and strength (1 = vanilla) at a point. */
	public record Pull(Direction direction, float strength) {
		public static final Pull NORMAL = new Pull(Direction.DOWN, 1.0F);

		public boolean normal() {
			return this.equals(NORMAL);
		}
	}

	private record Flip(Direction to, long at) {
	}

	public static final int WARNING_TICKS = 60;
	/** Chance per tick, per player standing in a flippable zone, that it starts to turn (about once in two minutes). */
	static final int FLIP_ONE_IN = 2400;

	private static final Map<ResourceKey<Level>, List<Zone>> ZONES = ServerState.track(new HashMap<>());
	private static final Map<ResourceKey<Level>, Integer> VERSIONS = ServerState.track(new HashMap<>());
	private static final Map<ResourceKey<Level>, Map<Integer, Flip>> FLIPS = ServerState.track(new HashMap<>());
	/** What each player's client was last sent: level and version. */
	private static final Map<UUID, String> SENT = ServerState.track(new HashMap<>());
	/** The client's copy for the level it is in (set by GravityClient; null when that level has none). */
	private static volatile @Nullable List<Zone> clientZones;

	private GravityZones() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(GravityZonesPayload.TYPE, GravityZonesPayload.STREAM_CODEC);
		ServerLevelEvents.UNLOAD.register((server, level) -> clear(level));
	}

	/** Direction and strength at a point, on either side. */
	public static Pull at(Level level, Vec3 point) {
		List<Zone> zones = level.isClientSide() ? clientZones : ZONES.get(level.dimension());
		return zones == null ? Pull.NORMAL : at(zones, point);
	}

	static Pull at(List<Zone> zones, Vec3 point) {
		// shortcut: a linear scan, fine for dozens of zones; index by chunk when B06 puts hundreds in one level.
		for (int i = zones.size() - 1; i >= 0; i--) {
			Zone z = zones.get(i);
			if (z.box().contains(point)) return new Pull(z.direction(), z.strength());
		}
		return Pull.NORMAL;
	}

	/** Whether this level decides gravity by zones at all. */
	public static boolean zoned(Level level) {
		return level.isClientSide() ? clientZones != null : ZONES.containsKey(level.dimension());
	}

	/** Adds or replaces (same id) a zone. */
	public static void put(ServerLevel level, Zone zone) {
		List<Zone> zones = ZONES.computeIfAbsent(level.dimension(), k -> new ArrayList<>());
		zones.removeIf(z -> z.id() == zone.id());
		zones.add(zone);
		changed(level);
	}

	public static void clear(ServerLevel level) {
		if (ZONES.remove(level.dimension()) != null) changed(level);
		FLIPS.remove(level.dimension());
	}

	public static List<Zone> zones(Level level) {
		return List.copyOf(ZONES.getOrDefault(level.dimension(), List.of()));
	}

	/** Starts the three-second warning; the zone turns when it runs out. */
	public static void flip(ServerLevel level, int id, Direction to) {
		FLIPS.computeIfAbsent(level.dimension(), k -> new HashMap<>()).put(id, new Flip(to, level.getGameTime() + WARNING_TICKS));
		Zone zone = find(level, id);
		if (zone != null) {
			Vec3 c = zone.box().getCenter();
			level.playSound(null, c.x, c.y, c.z, SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 4.0F, 0.5F);
		}
	}

	public static boolean flipping(ServerLevel level, int id) {
		Map<Integer, Flip> flips = FLIPS.get(level.dimension());
		return flips != null && flips.containsKey(id);
	}

	private static @Nullable Zone find(ServerLevel level, int id) {
		for (Zone z : ZONES.getOrDefault(level.dimension(), List.of())) if (z.id() == id) return z;
		return null;
	}

	private static @Nullable Zone zoneAt(ServerLevel level, Vec3 point) {
		List<Zone> zones = ZONES.getOrDefault(level.dimension(), List.of());
		for (int i = zones.size() - 1; i >= 0; i--) if (zones.get(i).box().contains(point)) return zones.get(i);
		return null;
	}

	private static void changed(ServerLevel level) {
		VERSIONS.merge(level.dimension(), 1, Integer::sum);
	}

	/** Once per player tick (ServerPlayerGravityTick): send the zones, run flips and warnings, maybe start a flip. */
	static void tick(ServerPlayer player) {
		ServerLevel level = player.level();
		String key = level.dimension().identifier() + "#" + VERSIONS.getOrDefault(level.dimension(), 0);
		if (!key.equals(SENT.get(player.getUUID()))) {
			SENT.put(player.getUUID(), key);
			List<Zone> zones = ZONES.get(level.dimension());
			ServerPlayNetworking.send(player, new GravityZonesPayload(zones != null, zones == null ? List.of() : List.copyOf(zones)));
		}
		Map<Integer, Flip> flips = FLIPS.get(level.dimension());
		if (flips != null && !flips.isEmpty()) {
			long now = level.getGameTime();
			for (var it = flips.entrySet().iterator(); it.hasNext(); ) {
				var e = it.next();
				Zone zone = find(level, e.getKey());
				if (zone == null) {
					it.remove();
				} else if (now >= e.getValue().at()) {
					it.remove();
					put(level, zone.turned(e.getValue().to()));
				} else if (zone.box().contains(player.position()) && now % 4 == 0) {
					warn(level, player, e.getValue().to());
				}
			}
		}
		Zone here = zoneAt(level, player.getBoundingBox().getCenter());
		if (here != null && here.flippable() && !flipping(level, here.id()) && player.getRandom().nextInt(FLIP_ONE_IN) == 0) {
			Direction to;
			do {
				to = Direction.getRandom(player.getRandom());
			} while (to == here.direction());
			flip(level, here.id(), to);
		}
	}

	/** Rubble rolls and dust drifts the way the new floor will be. */
	private static void warn(ServerLevel level, ServerPlayer player, Direction to) {
		Vec3 p = player.position();
		var rubble = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GRAVEL.defaultBlockState());
		for (int i = 0; i < 6; i++) {
			double x = p.x + (player.getRandom().nextDouble() - 0.5) * 6, y = p.y + player.getRandom().nextDouble() * 3,
					z = p.z + (player.getRandom().nextDouble() - 0.5) * 6;
			// count 0: the offsets are the particle's speed
			level.sendParticles(player, rubble, true, false, x, y, z, 0, to.getStepX(), to.getStepY(), to.getStepZ(), 0.6);
			level.sendParticles(player, ParticleTypes.WHITE_ASH, true, false, x, y, z, 0, to.getStepX(), to.getStepY(), to.getStepZ(), 0.3);
		}
	}

	static void forget(ServerPlayer player) {
		SENT.remove(player.getUUID());
	}

	/** Client side: the zones of the level the client is in. */
	public static void receive(GravityZonesPayload payload) {
		clientZones = payload.zoned() ? List.copyOf(payload.zones()) : null;
	}

	public static void clientLeft() {
		clientZones = null;
	}
}
