package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.gravity.Gravity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Phase 3 runtime hazards & micro-landmark interactions:
 * <ul>
 *   <li>Sprinting across {@code l8_rubble} can briefly slip (no damage, minor slowness + gravel slide sound);</li>
 *   <li>Standing on {@code l8_old_plank_bridge} anywhere in Level 8 splinters it ({@code CRACKED=true}) then snaps;</li>
 *   <li>Scattered mini cold pools pull swimmers inward and crack thin ice underfoot;</li>
 *   <li>Scattered mini tar pits bubble dark smoke and warn on contact.</li>
 * </ul>
 */
final class Level8ScatteredEvents {
	static final int BRIDGE_CRACK_TICKS = 12, BRIDGE_SNAP_TICKS = 26, ICE_CRACK_TICKS = 20, SLIP_COOLDOWN = 40;

	private static final class State {
		final Map<UUID, Integer> onBridge = new HashMap<>();
		final Map<UUID, BlockPos> bridgePos = new HashMap<>();
		final Map<UUID, Integer> onIce = new HashMap<>();
		final Map<UUID, Long> lastSlip = new HashMap<>();
		final Set<UUID> tarWarned = new HashSet<>();
	}

	private static final Map<ServerLevel, State> STATES = ServerState.track(new WeakHashMap<>());

	private Level8ScatteredEvents() {
	}

	static void register() {
		PlayerTicks.register(Level8ScatteredEvents::tick);
	}

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level8.is(level) || player.isSpectator()) return;
		State s = STATES.computeIfAbsent(level, l -> new State());
		long now = level.getGameTime();
		Direction g = Gravity.of(player);
		BlockPos at = player.blockPosition();
		BlockPos under = at.relative(g);
		BlockState underState = level.getBlockState(under);

		tickBridge(level, s, player, under, underState);
		tickRubbleSlip(level, s, player, underState, now);

		int cx = Math.floorDiv(at.getX(), Level8Caves.CELL);
		int cy = Math.floorDiv(at.getY(), Level8Caves.CELL);
		int cz = Math.floorDiv(at.getZ(), Level8Caves.CELL);
		long seed = Level8ChunkGenerator.planSeed(level.getChunkSource().randomState());
		int version = Level8Shuffle.version(level, cx, cy, cz);
		Level8Caves.Cell cell = Level8Caves.cell(seed, cx, cy, cz, version);
		Level8Scattered.Kind kind = Level8Scattered.kind(seed, cell);

		if (kind == Level8Scattered.Kind.MINI_COLD_POOL) {
			tickMiniPool(level, s, player, cell, at, under, underState);
		} else {
			s.onIce.remove(player.getUUID());
		}
		if (kind == Level8Scattered.Kind.MINI_TAR_PIT && underState.is(Level8Blocks.TAR_SURFACE)) {
			tickMiniTar(level, s, player, now);
		}
	}

	private static void tickBridge(ServerLevel level, State s, ServerPlayer player, BlockPos under, BlockState underState) {
		if (!underState.is(Level8Blocks.OLD_PLANK_BRIDGE)) {
			s.onBridge.remove(player.getUUID());
			s.bridgePos.remove(player.getUUID());
			return;
		}
		BlockPos prev = s.bridgePos.put(player.getUUID(), under.immutable());
		int held = under.equals(prev) ? s.onBridge.merge(player.getUUID(), 1, Integer::sum) : 1;
		if (!under.equals(prev)) s.onBridge.put(player.getUUID(), 1);
		if (held == BRIDGE_CRACK_TICKS && !underState.getValue(Level8OldPlankBridgeBlock.CRACKED)) {
			level.setBlock(under, underState.setValue(Level8OldPlankBridgeBlock.CRACKED, true), Block.UPDATE_ALL);
			level.playSound(null, under, SoundEvents.WOOD_STEP, SoundSource.BLOCKS, 0.7F, 0.6F);
		} else if (held >= BRIDGE_SNAP_TICKS) {
			s.onBridge.remove(player.getUUID());
			s.bridgePos.remove(player.getUUID());
			Level8Ancient.snap(level, player, under);
		}
	}

	private static void tickRubbleSlip(ServerLevel level, State s, ServerPlayer player, BlockState underState, long now) {
		if (player.tickCount % 4 != 0 || player.isCreative() || !player.isSprinting() || !player.onGround()) return;
		if (!underState.is(Level8Blocks.RUBBLE)) return;
		long prev = s.lastSlip.getOrDefault(player.getUUID(), -1000L);
		if (now - prev < SLIP_COOLDOWN || level.getRandom().nextFloat() >= 0.14F) return;
		s.lastSlip.put(player.getUUID(), now);
		player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20, 0, true, false, true));
		level.playSound(null, player.blockPosition(), SoundEvents.GRAVEL_STEP, SoundSource.BLOCKS, 0.75F, 0.85F);
		Vec3 p = player.position();
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, underState), p.x, p.y + 0.1, p.z, 8, 0.3, 0.1, 0.3, 0.05);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_rubble_slip"));
	}

	private static void tickMiniPool(ServerLevel level, State s, ServerPlayer player, Level8Caves.Cell cell,
			BlockPos at, BlockPos under, BlockState underState) {
		if (player.isInWater()) {
			Vec3 mid = cell.center();
			Vec3 pull = new Vec3(mid.x - player.getX(), 0, mid.z - player.getZ());
			if (pull.length() > 0.6) {
				player.push(pull.normalize().scale(0.025));
				player.hurtMarked = true;
			}
		}
		if (!underState.is(Blocks.ICE)) {
			s.onIce.remove(player.getUUID());
			return;
		}
		int held = s.onIce.merge(player.getUUID(), 1, Integer::sum);
		if (held >= ICE_CRACK_TICKS) {
			s.onIce.remove(player.getUUID());
			level.destroyBlock(under, false);
			level.playSound(null, under, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.7F, 1.3F);
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_mini_ice_crack"));
		}
	}

	private static void tickMiniTar(ServerLevel level, State s, ServerPlayer player, long now) {
		if (now % 10 == 0) {
			Vec3 p = player.position();
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.x, p.y + 0.1, p.z, 2, 0.4, 0.15, 0.4, 0.01);
		}
		if (s.tarWarned.add(player.getUUID())) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_mini_tar_hint"));
		}
	}
}
