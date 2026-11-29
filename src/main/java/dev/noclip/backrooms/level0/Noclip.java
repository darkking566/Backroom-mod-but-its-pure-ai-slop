package dev.noclip.backrooms.level0;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Suffocating in an Overworld block drops the player into Level 0, plays the pressed-against-wall stand-up animation
 * while locking movement until they finish standing, and deducts 5 sanity on entry.
 */
public final class Noclip {
	private static final Logger LOGGER = LoggerFactory.getLogger(BackroomsMod.MOD_ID);
	private static final int LANDING_ATTEMPTS = 64;
	/** Total ticks for the fall-against-wall -> slowly stand up sequence (~4.4 seconds). */
	public static final int FALL_ANIM_TICKS = 88;
	/** How long the client may hold the animation back while Level 0 is still loading. */
	private static final int FALL_LOAD_GRACE_TICKS = 200;
	/** Sanity deducted upon falling into the Backrooms from outside. */
	public static final float FALL_SANITY_SHOCK = 5.0F;
	private static final Direction[] HORIZONTALS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

	private record ActiveFall(Vec3 anchor, float expectedYaw, int unlockAtTick) {
	}

	private static final Map<UUID, ActiveFall> ACTIVE_FALLS = new HashMap<>();

	private Noclip() {
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(NoclipFallPayload.TYPE, NoclipFallPayload.STREAM_CODEC);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> ACTIVE_FALLS.clear());
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> ACTIVE_FALLS.clear());
		ServerTickEvents.END_SERVER_TICK.register(Noclip::tickFalls);

		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer player) || !source.is(DamageTypes.IN_WALL)) return true;
			if (player.level().dimension() != Level.OVERWORLD) return true;

			MinecraftServer server = player.level().getServer();
			ServerLevel level0 = server.getLevel(Level0.LEVEL_0);
			if (level0 == null) return true;

			// schedule, not execute: execute runs immediately here, and changing dimension mid-hurt is unsafe.
			server.schedule(new TickTask(server.getTickCount(), () -> enter(player, level0)));
			return false;
		});

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("backrooms")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("l0event")
								.then(Commands.literal("fall_anim").executes(ctx -> {
									ServerPlayer p = ctx.getSource().getPlayer();
									if (p == null || p.level().dimension() != Level0.LEVEL_0) return 0;
									beginFallAnimation(p, p.level(), p.position(), false);
									ctx.getSource().sendSuccess(() -> Component.literal("Triggered noclip fall-and-stand animation."), false);
									return 1;
								})))));
	}

	/** Called when a player falls into the Backrooms from outside (either via Noclip or LevelExits.fallInto). */
	public static void onFellFromOutside(ServerPlayer player) {
		PlayerRpg.applyFallSanityShock(player, FALL_SANITY_SHOCK);
		if (player.level() instanceof ServerLevel sl && sl.dimension() == Level0.LEVEL_0) {
			beginFallAnimation(player, sl, player.position(), true);
		}
	}

	private static void enter(ServerPlayer player, ServerLevel level0) {
		if (player.isRemoved() || player.hasDisconnected() || !player.isAlive()) return;
		// Several hits can be queued before the first teleport runs.
		if (player.level().dimension() != Level.OVERWORLD) return;

		// The team's stretch of Level 0 (core.trip.Expedition): whoever falls in while others are inside lands near them.
		int[] zone = dev.noclip.backrooms.core.trip.Expedition.zone(player.level().getServer(), "0");
		int cellX = Math.floorDiv(zone[0], Maze.CELL);
		int cellZ = Math.floorDiv(zone[1], Maze.CELL);

		for (int i = 0; i < LANDING_ATTEMPTS; i++) {
			int baseX = (cellX + i) * Maze.CELL;
			int baseZ = cellZ * Maze.CELL;
			Vec3 landing = findWallsideLanding(level0, player, baseX, baseZ);
			if (landing == null) {
				landing = findFallbackLanding(level0, player, baseX, baseZ);
			}
			if (landing == null) continue;

			player.stopRiding();
			player.teleportTo(level0, landing.x, landing.y, landing.z, Set.of(), player.getYRot(), 0, true);
			player.setDeltaMovement(Vec3.ZERO);
			player.resetFallDistance();
			onFellFromOutside(player);
			dev.noclip.backrooms.core.story.FirstTrip.fellIn(player);
			return;
		}
		LOGGER.warn("No free landing spot in Level 0 near cell {}, {}", cellX, cellZ);
	}

	/** Prefers a walkable carpet block right next to a solid yellow wall so the fall animation presses against it. */
	private static Vec3 findWallsideLanding(ServerLevel level0, ServerPlayer player, int baseX, int baseZ) {
		int y = Level0ChunkGenerator.FLOOR_Y + 1;
		for (int lx = 1; lx < Maze.CELL - 1; lx++) {
			for (int lz = 1; lz < Maze.CELL - 1; lz++) {
				int x = baseX + lx;
				int z = baseZ + lz;
				BlockPos feet = new BlockPos(x, y, z);
				level0.getChunk(feet);
				if (Level0Arrival.inRedRoom(level0, feet.below())) continue;
				if (!isWalkableSpot(level0, player, feet)) continue;
				if (findAdjacentWall(level0, feet) != null) {
					return new Vec3(x + 0.5, y, z + 0.5);
				}
			}
		}
		return null;
	}

	private static Vec3 findFallbackLanding(ServerLevel level0, ServerPlayer player, int baseX, int baseZ) {
		Vec3 centre = new Vec3(baseX + Maze.CENTER + 0.5, Level0ChunkGenerator.FLOOR_Y + 1, baseZ + Maze.CENTER + 0.5);
		BlockPos centreFeet = BlockPos.containing(centre);
		level0.getChunk(centreFeet);
		boolean centreHasFloor = !level0.getBlockState(centreFeet.below()).getCollisionShape(level0, centreFeet.below()).isEmpty();
		Vec3 landing = centreHasFloor ? centre
				: new Vec3(baseX + 1.5, Level0ChunkGenerator.FLOOR_Y + 1, baseZ + 1.5);
		BlockPos feet = BlockPos.containing(landing);
		if (Level0Arrival.inRedRoom(level0, feet.below())) return null;
		return isWalkableSpot(level0, player, feet) ? landing : null;
	}

	private static boolean isWalkableSpot(ServerLevel level0, ServerPlayer player, BlockPos feet) {
		if (level0.getBlockState(feet.below()).getCollisionShape(level0, feet.below()).isEmpty()) return false;
		Vec3 pos = new Vec3(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
		return level0.noCollision(player.getDimensions(player.getPose()).makeBoundingBox(pos));
	}

	private static Direction findAdjacentWall(ServerLevel level0, BlockPos feet) {
		for (Direction dir : HORIZONTALS) {
			BlockPos wallLow = feet.relative(dir);
			BlockPos wallHigh = wallLow.above();
			if (level0.getBlockState(wallLow).isSolidRender() && level0.getBlockState(wallHigh).isSolidRender()) {
				return dir;
			}
		}
		return null;
	}

	private static void beginFallAnimation(ServerPlayer player, ServerLevel level0, Vec3 anchor, boolean respectCreative) {
		if (respectCreative && (player.isCreative() || player.isSpectator())) return;
		BlockPos feet = BlockPos.containing(anchor);
		Direction wallDir = findAdjacentWall(level0, feet);

		float startYaw;
		float endYaw;
		float rollSign;
		float wallOffsetX;
		float wallOffsetZ;

		if (wallDir != null) {
			Direction alongA = wallDir.getClockWise();
			Direction alongB = wallDir.getCounterClockWise();
			boolean openA = level0.getBlockState(feet.relative(alongA)).getCollisionShape(level0, feet.relative(alongA)).isEmpty();
			Direction corridorDir = openA ? alongA : alongB;
			boolean clockwise = (corridorDir == alongA);

			// Start looking sharply toward/along the wall face; finish looking down the open corridor.
			float wallYaw = wallDir.toYRot();
			float corridorYaw = corridorDir.toYRot();
			startYaw = wallYaw + (clockwise ? 32.0F : -32.0F);
			endYaw = corridorYaw;
			rollSign = clockwise ? 1.0F : -1.0F;
			// Press camera closely against the wall surface without clipping its near plane into the block.
			wallOffsetX = wallDir.getStepX() * 0.24F;
			wallOffsetZ = wallDir.getStepZ() * 0.24F;
		} else {
			startYaw = player.getYRot();
			endYaw = startYaw + 25.0F;
			rollSign = 1.0F;
			wallOffsetX = 0.0F;
			wallOffsetZ = 0.0F;
		}

		player.setYRot(endYaw);
		player.setXRot(0.0F);
		player.setDeltaMovement(Vec3.ZERO);
		int now = level0.getServer().getTickCount();
		// The client holds the animation back while the level is still loading (the atlas black screen, chunks), so it
		// may end a few seconds after this; keep watching that long for a /tp that should cancel it.
		ACTIVE_FALLS.put(player.getUUID(), new ActiveFall(anchor, endYaw, now + FALL_ANIM_TICKS + FALL_LOAD_GRACE_TICKS));
		ServerPlayNetworking.send(player, new NoclipFallPayload(FALL_ANIM_TICKS, startYaw, endYaw, rollSign, wallOffsetX, wallOffsetZ));
	}

	private static void tickFalls(MinecraftServer server) {
		if (ACTIVE_FALLS.isEmpty()) return;
		int now = server.getTickCount();
		for (Iterator<Map.Entry<UUID, ActiveFall>> it = ACTIVE_FALLS.entrySet().iterator(); it.hasNext(); ) {
			var entry = it.next();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			ActiveFall fall = entry.getValue();
			if (player == null || player.isRemoved() || player.hasDisconnected() || !player.isAlive()
					|| player.level().dimension() != Level0.LEVEL_0) {
				it.remove();
				continue;
			}
			if (now >= fall.unlockAtTick()) {
				it.remove();
				continue;
			}
			// Teleported away (a /tp command): cancel the animation. Distance across Level 0's torus, since the Stage loop
			// may move the player by a whole Stage right after landing. The client locks movement and the camera during
			// the animation; the server no longer pins the player or watches the rotation (the client's first rotation
			// packets after the dimension change still carry the overworld's look and cancelled every fall).
			double dx = Level0Space.nearest(player.getX() - fall.anchor().x), dz = Level0Space.nearest(player.getZ() - fall.anchor().z);
			double dy = player.getY() - fall.anchor().y;
			if (dx * dx + dy * dy + dz * dz > 6.25) {
				ServerPlayNetworking.send(player, NoclipFallPayload.cancel());
				it.remove();
			}
		}
	}
}
