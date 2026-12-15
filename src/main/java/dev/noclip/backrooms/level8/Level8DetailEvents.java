package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.gravity.Gravity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Phase 4 detail: unstable floating boulders inside {@link Level8Caves.Type#BREAKDOWN} chambers
 * ("別碰飄著的石頭"): shed warning dust, shudder for 1.5s if stepped on or struck, then crash along local gravity.
 */
final class Level8DetailEvents {
	static final int QUAKE_TICKS = 30;
	private static final int MAX_BOULDER_BLOCKS = 24;

	private record Quake(BlockPos anchor, Direction gravity, long seed, Level8Caves.Cell cell, long explodeTick) {
	}

	private static final class State {
		final List<Quake> quakes = new ArrayList<>();
		final Set<Long> triggered = new HashSet<>();
	}

	private static final Map<ServerLevel, State> STATES = ServerState.track(new WeakHashMap<>());

	private Level8DetailEvents() {
	}

	static void register() {
		PlayerTicks.register(Level8DetailEvents::tick);
		AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
			if (!world.isClientSide() && world instanceof ServerLevel level && Level8.is(level)
					&& player instanceof ServerPlayer sp && !sp.isSpectator()) {
				triggerIfUnstable(level, pos, sp);
			}
			return InteractionResult.PASS;
		});
	}

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level8.is(level)) return;
		State s = STATES.computeIfAbsent(level, l -> new State());
		long now = level.getGameTime();
		if (level.players().getFirst() == player) {
			tickQuakes(level, s, now);
		}
		if (player.isSpectator()) return;

		Direction g = Gravity.of(player);
		if (player.tickCount % 2 == 0) {
			BlockPos under = player.blockPosition().relative(g);
			triggerIfUnstable(level, under, player);
		}
		if (player.tickCount % 12 == 0) {
			emitBoulderDust(level, player);
		}
	}

	/** Triggers a 1.5s crumble countdown if {@code pos} belongs to an unstable floating boulder. */
	static boolean triggerIfUnstable(ServerLevel level, BlockPos pos, @Nullable ServerPlayer by) {
		BlockState st = level.getBlockState(pos);
		if (!isRockLike(st)) return false;
		int cx = Math.floorDiv(pos.getX(), Level8Caves.CELL);
		int cy = Math.floorDiv(pos.getY(), Level8Caves.CELL);
		int cz = Math.floorDiv(pos.getZ(), Level8Caves.CELL);
		long seed = Level8ChunkGenerator.planSeed(level.getChunkSource().randomState());
		Level8Caves.Cell cell = Level8Caves.cell(seed, cx, cy, cz, Level8Shuffle.version(level, cx, cy, cz));
		if (!Level8Caves.isUnstableBoulder(seed, cell, pos.getX(), pos.getY(), pos.getZ())) return false;
		State s = STATES.computeIfAbsent(level, l -> new State());
		long packed = pos.asLong();
		if (!s.triggered.add(packed)) return true;
		// Also mark nearby connected boulder blocks so one boulder queues once.
		for (BlockPos p : collectBoulder(level, seed, cell, pos)) s.triggered.add(p.asLong());
		long now = level.getGameTime();
		s.quakes.add(new Quake(pos.immutable(), cell.gravity(), seed, cell, now + QUAKE_TICKS));
		level.playSound(null, pos, Level8Sounds.SNAKE_RUMBLE, SoundSource.BLOCKS, 0.5F, 1.35F);
		if (by != null) by.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_boulder_quake"));
		return true;
	}

	private static void emitBoulderDust(ServerLevel level, ServerPlayer player) {
		BlockPos at = player.blockPosition();
		int cx = Math.floorDiv(at.getX(), Level8Caves.CELL);
		int cy = Math.floorDiv(at.getY(), Level8Caves.CELL);
		int cz = Math.floorDiv(at.getZ(), Level8Caves.CELL);
		long seed = Level8ChunkGenerator.planSeed(level.getChunkSource().randomState());
		Level8Caves.Cell cell = Level8Caves.cell(seed, cx, cy, cz, Level8Shuffle.version(level, cx, cy, cz));
		for (Vec3 c : Level8Caves.unstableBoulderCenters(seed, cell)) {
			if (c.distanceToSqr(player.position()) > 400.0) continue;
			BlockPos bp = BlockPos.containing(c).relative(cell.gravity(), 2);
			if (level.getBlockState(bp).isAir()) {
				level.sendParticles(ParticleTypes.WHITE_ASH, c.x, c.y, c.z, 3, 0.7, 0.5, 0.7, 0.01);
			}
		}
	}

	private static void tickQuakes(ServerLevel level, State s, long now) {
		var rubbleParticle = new BlockParticleOption(ParticleTypes.BLOCK, Level8Blocks.RUBBLE.defaultBlockState());
		for (Iterator<Quake> it = s.quakes.iterator(); it.hasNext(); ) {
			Quake q = it.next();
			if (now < q.explodeTick()) {
				if (now % 5 == 0) {
					level.sendParticles(rubbleParticle, q.anchor().getX() + 0.5, q.anchor().getY() + 0.2,
							q.anchor().getZ() + 0.5, 6, 0.9, 0.6, 0.9, 0.04);
				}
				continue;
			}
			it.remove();
			collapseBoulder(level, q, rubbleParticle);
		}
	}

	private static void collapseBoulder(ServerLevel level, Quake q, BlockParticleOption particle) {
		List<BlockPos> blocks = collectBoulder(level, q.seed(), q.cell(), q.anchor());
		if (blocks.isEmpty()) return;
		Direction dir = q.gravity();
		int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
		for (BlockPos p : blocks) {
			level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
		for (BlockPos p : blocks) {
			BlockPos fall = p;
			for (int step = 0; step < 18; step++) {
				BlockPos next = fall.relative(dir);
				if (level.getBlockState(next).blocksMotion()) break;
				fall = next;
			}
			if (level.getBlockState(fall).isAir()) {
				level.setBlock(fall, Level8Blocks.RUBBLE.defaultBlockState(), Block.UPDATE_ALL);
			}
			minX = Math.min(minX, Math.min(p.getX(), fall.getX()));
			minY = Math.min(minY, Math.min(p.getY(), fall.getY()));
			minZ = Math.min(minZ, Math.min(p.getZ(), fall.getZ()));
			maxX = Math.max(maxX, Math.max(p.getX(), fall.getX()));
			maxY = Math.max(maxY, Math.max(p.getY(), fall.getY()));
			maxZ = Math.max(maxZ, Math.max(p.getZ(), fall.getZ()));
		}
		level.playSound(null, q.anchor(), SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1.2F, 0.65F);
		level.sendParticles(particle, q.anchor().getX() + 0.5, q.anchor().getY() + 0.5, q.anchor().getZ() + 0.5,
				18, 1.2, 1.0, 1.2, 0.08);
		AABB zone = new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1);
		for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, zone, p -> !p.isSpectator() && !p.isCreative())) {
			sp.hurtServer(level, level.damageSources().fallingBlock(sp), 3.0F);
		}
	}

	private static List<BlockPos> collectBoulder(ServerLevel level, long seed, Level8Caves.Cell cell, BlockPos start) {
		List<BlockPos> out = new ArrayList<>();
		Set<Long> seen = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		queue.add(start);
		seen.add(start.asLong());
		while (!queue.isEmpty() && out.size() < MAX_BOULDER_BLOCKS) {
			BlockPos cur = queue.poll();
			if (!isRockLike(level.getBlockState(cur))) continue;
			if (!Level8Caves.isUnstableBoulder(seed, cell, cur.getX(), cur.getY(), cur.getZ())) continue;
			out.add(cur.immutable());
			for (Direction d : Direction.values()) {
				BlockPos nb = cur.relative(d);
				if (seen.add(nb.asLong())) queue.add(nb);
			}
		}
		return out;
	}

	private static boolean isRockLike(BlockState state) {
		return state.is(Level8Blocks.LIMESTONE) || state.is(Level8Blocks.MUDSTONE)
				|| state.is(Level8Blocks.FROST_ROCK) || state.is(Level8Blocks.CAVE_BASALT)
				|| state.is(Blocks.STONE);
	}
}
