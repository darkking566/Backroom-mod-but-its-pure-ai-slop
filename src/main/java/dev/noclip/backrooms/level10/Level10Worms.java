package dev.noclip.backrooms.level10;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.monsters.fieldworm.FieldWorm;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The worms under the field (docs/5-樓層/017-Level10-豐裕麥田.md 四.3, decision 2): dig out earth two blocks or more
 * under the planned ground and 6–12 worms pour out of the hole; they bite, they trip you up; about ten seconds on they
 * go back in and the hole fills itself with wormed earth, so nobody digs deep here.
 */
final class Level10Worms {
	static final int MIN = 6, MAX = 12;
	/** Dug this far under the planned ground (or deeper), the worms come. */
	static final int DEEP = 2;
	/** Ticks after they come out that the hole closes. */
	static final int REFILL = FieldWorm.OUT + FieldWorm.LINGER + 20;
	/** Worms underfoot: this many slow you; each second a chance to trip. */
	static final int UNDERFOOT = 2;
	static final float TRIP = 0.18F;

	record Hole(ResourceKey<Level> level, BlockPos pos, int ground, long due) {
	}

	private static final List<Hole> HOLES = ServerState.track(new ArrayList<>());

	private Level10Worms() {
	}

	static void register() {
		FieldWorm.registerAll();
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (level instanceof ServerLevel sl && Level10.is(level) && player instanceof ServerPlayer sp && !sp.isSpectator()) dug(sl, sp, pos, state);
		});
	}

	static boolean earth(BlockState state) {
		return state.is(Level10Blocks.WORM_SOIL) || state.is(Level10Blocks.SOIL) || state.is(Level10Blocks.FIELD_SOIL)
				|| state.is(Level10Blocks.MEADOW) || state.is(Level10Blocks.RUT) || state.is(Level10Blocks.LAKE_MUD);
	}

	/** Whether digging out this block wakes the worms: earth, two or more under the ground the field was planned with. */
	static boolean wakes(long seed, BlockPos pos, BlockState state) {
		return earth(state) && pos.getY() <= Level10ChunkGenerator.groundAt(seed, pos.getX(), pos.getZ()) - DEEP;
	}

	static void dug(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
		long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
		if (!wakes(seed, pos, state)) return;
		int ground = Level10ChunkGenerator.groundAt(seed, pos.getX(), pos.getZ());
		// a hole already crawling: it only grows deeper, no second swarm
		for (Hole h : HOLES) {
			if (h.level() == level.dimension() && h.pos().distManhattan(pos) <= 3) return;
		}
		HOLES.add(new Hole(level.dimension(), pos.immutable(), ground, level.getGameTime() + REFILL));
		int n = MIN + level.getRandom().nextInt(MAX - MIN + 1);
		for (int i = 0; i < n; i++) {
			FieldWorm worm = FieldWorm.TYPE.create(level, EntitySpawnReason.EVENT);
			if (worm == null) continue;
			// half come up the hole, half spill over its rim
			boolean rim = i % 2 == 1;
			double a = level.getRandom().nextDouble() * Math.PI * 2, r = rim ? 1.1 + level.getRandom().nextDouble() * 0.8 : 0.2;
			double y = rim ? ground + 1 : pos.getY();
			worm.snapTo(pos.getX() + 0.5 + Math.cos(a) * r, y, pos.getZ() + 0.5 + Math.sin(a) * r, (float) Math.toDegrees(a), 0);
			level.addFreshEntity(worm);
			worm.emerge(pos, FieldWorm.OUT + level.getRandom().nextInt(FieldWorm.LINGER));
			worm.setDeltaMovement(Math.cos(a) * 0.08, 0.25 + level.getRandom().nextDouble() * 0.15, Math.sin(a) * 0.08);
		}
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Level10Blocks.WORM_SOIL.defaultBlockState()),
				pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 30, 0.4, 0.3, 0.4, 0.1);
		level.playSound(null, pos, SoundEvents.SILVERFISH_AMBIENT, SoundSource.HOSTILE, 1.0F, 0.6F);
		level.playSound(null, pos, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.BLOCKS, 1.0F, 0.6F);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level10.worms"));
	}

	/** Per player each tick (Level10Events): worms underfoot, and the holes near them closing. */
	static void tick(ServerPlayer player, ServerLevel level) {
		if (player.tickCount % 20 == 0 && !player.isSpectator() && !player.isCreative()) {
			List<FieldWorm> under = level.getEntitiesOfClass(FieldWorm.class, player.getBoundingBox().inflate(0.4, 0.2, 0.4));
			if (under.size() >= UNDERFOOT) {
				player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1, false, false));
				if (player.onGround() && player.getRandom().nextFloat() < TRIP) trip(player);
			}
		}
		if (player.tickCount % 10 == 0) refill(level);
	}

	/** Slipping on them: a jolt, a lurch forward (into the hole, if it is there). */
	static void trip(ServerPlayer player) {
		Vec3 look = player.getLookAngle();
		player.setDeltaMovement(player.getDeltaMovement().add(look.x * 0.35, 0.05, look.z * 0.35));
		player.hurtMarked = true;
		player.connection.send(new ClientboundHurtAnimationPacket(player));
		player.level().playSound(null, player.blockPosition(), SoundEvents.MUD_STEP, SoundSource.PLAYERS, 1.0F, 0.7F);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level10.slip"));
	}

	static void refill(ServerLevel level) {
		long now = level.getGameTime();
		Iterator<Hole> it = HOLES.iterator();
		while (it.hasNext()) {
			Hole h = it.next();
			if (h.level() != level.dimension() || now < h.due()) continue;
			if (fill(level, h)) it.remove();
		}
	}

	/** The hole fills back in: wormed earth to a block under the ground, earth on top. False when someone stands in it. */
	static boolean fill(ServerLevel level, Hole h) {
		BlockPos top = new BlockPos(h.pos().getX(), h.ground(), h.pos().getZ());
		AABB column = new AABB(h.pos().getX() - 1, h.pos().getY(), h.pos().getZ() - 1, h.pos().getX() + 2, h.ground() + 1, h.pos().getZ() + 2);
		if (!level.getEntitiesOfClass(ServerPlayer.class, column).isEmpty()) return false;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				for (int y = h.pos().getY() - 4; y <= top.getY(); y++) {
					BlockPos p = new BlockPos(h.pos().getX() + dx, y, h.pos().getZ() + dz);
					if (!level.getBlockState(p).canBeReplaced()) continue;
					Block fill = y == top.getY() ? Level10Blocks.SOIL : Level10Blocks.WORM_SOIL;
					level.setBlockAndUpdate(p, fill.defaultBlockState());
				}
			}
		}
		level.playSound(null, top, SoundEvents.ROOTED_DIRT_PLACE, SoundSource.BLOCKS, 0.8F, 0.6F);
		return true;
	}
}
