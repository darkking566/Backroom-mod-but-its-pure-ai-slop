package dev.noclip.backrooms.level2;

import dev.noclip.backrooms.core.LevelExits;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * The two ways out of Level 2 that are not doors (Wikidot Level 2, Entrances and Exits):
 * <ul>
 * <li>Level 38: walking the tunnels, wanderers "suddenly and seamlessly" find themselves there. Here, one stretch of
 * tunnel in about a third of regions is folded into it (Level2Plan.foldCell): the air shimmers there, and walking
 * through its middle takes you.</li>
 * <li>Level 158: "traversing the halls for a long time". After about ten minutes of walking (2400 blocks in Level 2
 * without leaving) a train is heard far off; some way further on, it pulls in.</li>
 * </ul>
 * The words written beside them are in Level2ExitSigns.
 */
final class Level2Wanders {
	/** Blocks walked before the train is heard, and before it comes. */
	static final double TRAIN_HEARD = 1900, TRAIN_COMES = 2400;
	/** A jump bigger than this in a second is a teleport, not walking. */
	private static final double STEP_LIMIT = 12;
	private static final int FOLD_COOLDOWN = 10;
	private static final Map<UUID, Double> WALKED = new HashMap<>();
	private static final Map<UUID, Vec3> LAST = new HashMap<>();
	private static final Map<UUID, Integer> HEARD = new HashMap<>();
	private static final Map<UUID, Integer> FOLD_WAIT = new HashMap<>();

	private Level2Wanders() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Level2Wanders::tick);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			WALKED.clear();
			LAST.clear();
			HEARD.clear();
			FOLD_WAIT.clear();
		});
	}

	/** How far this player has walked in Level 2 since they came in, for tests. */
	static double walked(ServerPlayer player) {
		return WALKED.getOrDefault(player.getUUID(), 0.0);
	}

	/** For tests: as if the player had already walked this far. */
	static void setWalked(ServerPlayer player, double blocks) {
		WALKED.put(player.getUUID(), blocks);
	}

	private static void tick(MinecraftServer server) {
		int tick = server.getTickCount();
		// Anyone not in Level 2 any more starts again next time.
		WALKED.keySet().removeIf(id -> {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			boolean gone = player == null || !Level2.is(player.level());
			if (gone) {
				LAST.remove(id);
				HEARD.remove(id);
				FOLD_WAIT.remove(id);
			}
			return gone;
		});
		for (ServerLevel level : Level2.activeLevels(server)) {
			long seed = Level2ChunkGenerator.planSeed(level.getChunkSource().randomState());
			if (tick % 10 == 0) shimmer(level, seed);
			if (tick % 20 != 0) continue;
			for (ServerPlayer player : level.players()) {
				if (player.isSpectator() || player.isCreative()) continue;
				fold(level, seed, player);
				walk(level, player);
			}
		}
	}

	/** The fold's centre column, in world coordinates, for the region holding (x, z); null if it has none. */
	static int[] foldAt(long seed, int x, int z) {
		Level2Plan plan = Level2Layout.plan(seed, x, z);
		if (plan.foldCell < 0) return null;
		int rx = Math.floorDiv(x, Level2Plan.SIZE) * Level2Plan.SIZE, rz = Math.floorDiv(z, Level2Plan.SIZE) * Level2Plan.SIZE;
		return new int[] {rx + plan.foldCell % Level2Plan.N * Level2Plan.CELL + 2, rz + plan.foldCell / Level2Plan.N * Level2Plan.CELL + 2};
	}

	/** Whether (x, z) is in the middle of a fold: the cell's centre three blocks across the tunnel. */
	static boolean inFold(long seed, int x, int z) {
		int[] fold = foldAt(seed, x, z);
		if (fold == null) return false;
		Level2Plan plan = Level2Layout.plan(seed, x, z);
		int axis = plan.straightAxis(plan.foldCell);
		// Along the tunnel only the centre column; across it, the whole width.
		return axis == 0 ? x == fold[0] && Math.abs(z - fold[1]) <= 1 : z == fold[1] && Math.abs(x - fold[0]) <= 1;
	}

	private static void fold(ServerLevel level, long seed, ServerPlayer player) {
		UUID id = player.getUUID();
		int wait = FOLD_WAIT.getOrDefault(id, 0);
		if (wait > 0) {
			FOLD_WAIT.put(id, wait - 1);
			return;
		}
		if (!inFold(seed, player.getBlockX(), player.getBlockZ())) return;
		FOLD_WAIT.put(id, FOLD_COOLDOWN);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PORTAL_TRAVEL, SoundSource.AMBIENT, 0.15F, 1.6F);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.fold"));
		LevelExits.use(player, "38");
	}

	/** Near a fold the air ripples a little, for anyone close enough to see. */
	private static void shimmer(ServerLevel level, long seed) {
		for (ServerPlayer player : level.players()) {
			int[] fold = foldAt(seed, player.getBlockX(), player.getBlockZ());
			if (fold == null) continue;
			double dx = fold[0] + 0.5 - player.getX(), dz = fold[1] + 0.5 - player.getZ();
			if (dx * dx + dz * dz > 20 * 20) continue;
			level.sendParticles(player, ParticleTypes.REVERSE_PORTAL, false, false, fold[0] + 0.5, Level2ChunkGenerator.FLOOR_Y + 2.2,
					fold[1] + 0.5, 3, 0.6, 1.0, 0.6, 0.0);
		}
	}

	private static void walk(ServerLevel level, ServerPlayer player) {
		UUID id = player.getUUID();
		Vec3 now = player.position();
		Vec3 last = LAST.put(id, now);
		if (last == null) {
			WALKED.putIfAbsent(id, 0.0);
			return;
		}
		double step = Math.hypot(now.x - last.x, now.z - last.z);
		if (step > STEP_LIMIT) return;
		double walked = WALKED.merge(id, step, Double::sum);
		if (walked < TRAIN_HEARD) return;
		// Now and then, far off: a train on rails somewhere under the tunnels.
		int heard = HEARD.merge(id, 1, Integer::sum);
		if (heard == 1) player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.train_far"));
		if (heard % 25 == 1) {
			level.playSound(null, player.getX(), player.getY() - 6, player.getZ(), SoundEvents.MINECART_RIDING, SoundSource.AMBIENT, 0.5F, 0.5F);
		}
		if (walked < TRAIN_COMES) return;
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.train_arrive"));
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.MINECART_RIDING, SoundSource.AMBIENT, 0.9F, 0.7F);
		// If the way is not open yet, it comes round again after a while longer.
		WALKED.put(id, TRAIN_HEARD);
		HEARD.remove(id);
		LevelExits.use(player, "158");
	}
}
