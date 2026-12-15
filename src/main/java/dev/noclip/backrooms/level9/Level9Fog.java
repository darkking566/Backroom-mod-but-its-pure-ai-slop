package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.mangled.TheMangled;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The black fog (四.4; Wikidot's crusher, Fandom's mutilator, which one is decision 10): now and then a far-off rumble,
 * the ground trembling, and then a wall of black fog rolls through a neighbourhood. Inside it you see nothing (blindness
 * and darkness) and your mind goes; when it has passed it leaves a crater with whatever stood there crushed in it. No
 * entity (decision 9): see it, run the other way.
 * <p>shortcut: one fog in the level at a time, in memory (a restart mid-fog ends it with no crater); the street lamps do
 * not go out one by one ahead of it; the fog is drawn as the effects, not as a visible wall.
 */
final class Level9Fog {
	/** The chance each minute that a fog starts for a player out on the streets (about once in forty minutes). */
	static final double CHANCE = 1.0 / 40;
	/** It starts this far off, warns for this long, then rolls this fast for this long; how wide it is; the crater it leaves. */
	static final int START = 160, WARN_TICKS = 20 * 20, PASS_TICKS = 60 * 20, RADIUS = 24, CRATER = 7, CRATER_DEEP = 4;
	static final double SPEED = 0.3;
	/** What being inside it costs your mind, each second. */
	static final float SANITY = 1.5F;

	private static final class Fog {
		Vec3 at;
		final Vec3 dir;
		final long start;
		Vec3 nearest;
		double nearestD = Double.MAX_VALUE;
		@Nullable UUID mangledId;

		Fog(Vec3 at, Vec3 dir, long start) {
			this.at = at;
			this.dir = dir;
			this.start = start;
			this.nearest = at;
		}
	}

	private static final Map<ServerLevel, Fog> FOGS = ServerState.track(new WeakHashMap<>());

	private Level9Fog() {
	}

	static void register() {
		PlayerTicks.register(Level9Fog::tick);
	}

	private static void tick(ServerPlayer player) {
		ServerLevel level = player.level();
		if (!Level9.is(level) || level.players().getFirst() != player) return;
		long now = level.getGameTime();
		Fog fog = FOGS.get(level);
		if (fog == null) {
			if (now % 1200 != 0) return;
			for (ServerPlayer p : level.players()) {
				if (!p.isSpectator() && level.canSeeSky(p.blockPosition()) && level.getRandom().nextDouble() < CHANCE) {
					start(level, p);
					return;
				}
			}
			return;
		}
		long t = now - fog.start;
		if (t < WARN_TICKS) {
			if (t % 80 == 0) {
				for (ServerPlayer p : level.players()) {
					if (p.position().distanceTo(fog.at) > START * 2) continue;
					level.playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, 2.0F, 0.5F);
				}
			}
			return;
		}
		if (t > WARN_TICKS + PASS_TICKS) {
			discardMangled(level, fog);
			crater(level, fog.nearest);
			FOGS.remove(level);
			return;
		}
		fog.at = fog.at.add(fog.dir.scale(SPEED));
		syncMangled(level, fog);
		if (now % 20 == 0) {
			Level9Watch.cascadeOut(level, fog.at.add(fog.dir.scale(14.0)), 18, 240, false);
		}
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator()) continue;
			double d = p.position().subtract(fog.at).horizontalDistance();
			if (d < fog.nearestD) {
				fog.nearestD = d;
				fog.nearest = fog.at;
			}
			if (d > RADIUS || p.isCreative()) continue;
			p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, true, false, false));
			p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, true, false, false));
			if (now % 20 == 0) PlayerRpg.drainSanity(p, SANITY);
		}
	}

	/** Current world position of an active black fog in {@code level}, or null. */
	static @Nullable Vec3 activePos(ServerLevel level) {
		Fog fog = FOGS.get(level);
		return fog == null ? null : fog.at;
	}

	/** Starts a fog off to one side of a player, rolling across past them. */
	static void start(ServerLevel level, ServerPlayer player) {
		double angle = level.getRandom().nextDouble() * Math.PI * 2;
		Vec3 from = player.position().add(Math.cos(angle) * START, 0, Math.sin(angle) * START);
		Vec3 dir = player.position().subtract(from).multiply(1, 0, 1).normalize();
		FOGS.put(level, new Fog(from, dir, level.getGameTime()));
		for (ServerPlayer p : level.players()) {
			if (p.position().distanceTo(from) <= START * 2) {
				p.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l9.fog.rumble").withStyle(ChatFormatting.GRAY));
			}
		}
	}

	/** For tests: puts the fog right on a spot now, past its warning; or ends it now (the crater where it passed). */
	static void onNow(ServerLevel level, Vec3 at) {
		Fog fog = new Fog(at, new Vec3(1, 0, 0), level.getGameTime() - WARN_TICKS);
		FOGS.put(level, fog);
		syncMangled(level, fog);
	}

	static @Nullable BlockPos endNow(ServerLevel level) {
		Fog fog = FOGS.remove(level);
		if (fog == null) return null;
		discardMangled(level, fog);
		return crater(level, fog.nearest);
	}

	private static void syncMangled(ServerLevel level, Fog fog) {
		if (fog.mangledId != null) {
			Entity existing = level.getEntity(fog.mangledId);
			if (existing instanceof TheMangled mangled && mangled.isAlive()) {
				mangled.setFogTarget(fog.at);
				return;
			}
			fog.mangledId = null;
		}
		Vec3 spawnPos = fog.at.add(fog.dir.scale(10.0));
		int sx = (int) Math.floor(spawnPos.x), sz = (int) Math.floor(spawnPos.z);
		BlockPos probe = new BlockPos(sx, 0, sz);
		if (!level.isLoaded(probe)) return;
		var col = Level9ChunkGenerator.column(Level9Events.seed(level), sx, sz, false);
		if (place(col)) return;
		TheMangled mangled = Monsters.THE_MANGLED.create(level, EntitySpawnReason.EVENT);
		if (mangled == null) return;
		mangled.snapTo(spawnPos.x, col.ground() + 1.0, spawnPos.z, 0.0F, 0.0F);
		mangled.setFogBound(true);
		mangled.setFogTarget(fog.at);
		level.addFreshEntity(mangled);
		mangled.addTag("noclip_backrooms_l9_fog_mangled");
		fog.mangledId = mangled.getUUID();
	}

	private static void discardMangled(ServerLevel level, @Nullable Fog fog) {
		if (fog == null || fog.mangledId == null) return;
		Entity existing = level.getEntity(fog.mangledId);
		if (existing != null) existing.discard();
		fog.mangledId = null;
	}

	/**
	 * Digs the crater: a bowl of air with loose earth at its bottom, dug from the planned ground (not a roof or a tree
	 * top), where the chunks are loaded. Settlements are spared: none if it is centred in one, and their columns kept.
	 */
	static BlockPos crater(ServerLevel level, Vec3 where) {
		long seed = Level9Events.seed(level);
		int cx = (int) Math.floor(where.x), cz = (int) Math.floor(where.z);
		var middle = Level9ChunkGenerator.column(seed, cx, cz, false);
		int top = middle.ground() + 1;
		if (!level.isLoaded(new BlockPos(cx, 0, cz)) || place(middle)) return new BlockPos(cx, top - 1, cz);
		for (int dx = -CRATER; dx <= CRATER; dx++) {
			for (int dz = -CRATER; dz <= CRATER; dz++) {
				double r = Math.sqrt(dx * dx + dz * dz) / CRATER;
				if (r > 1) continue;
				BlockPos column = new BlockPos(cx + dx, 0, cz + dz);
				if (!level.isLoaded(column) || place(Level9ChunkGenerator.column(seed, cx + dx, cz + dz, false))) continue;
				int bottom = top - 1 - (int) Math.round(CRATER_DEEP * Math.sqrt(1 - r * r));
				for (int y = top + 12; y > bottom; y--) level.setBlock(column.atY(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				level.setBlock(column.atY(bottom), Blocks.COARSE_DIRT.defaultBlockState(), Block.UPDATE_ALL);
			}
		}
		return new BlockPos(cx, top - 1 - CRATER_DEEP, cz);
	}

	private static boolean place(Level9ChunkGenerator.Column c) {
		return c.site() != null && c.site().kind() == Level9Sites.Kind.PLACE;
	}
}
