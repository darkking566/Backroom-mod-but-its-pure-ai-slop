package dev.noclip.backrooms.level10;

import com.mojang.serialization.Codec;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.level10.Level10Layout.Column;
import dev.noclip.backrooms.level10.Level10Layout.Cover;
import dev.noclip.backrooms.monsters.fieldworm.FieldWorm;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 10's small happenings (docs/5-樓層/017-Level10-豐裕麥田.md 六, the eight): every few minutes something small for
 * each player. The wind rolling over the wheat (#1, the one thing here that moves), a tractor nobody sees (#2), fresh
 * tyre ruts behind you on the track (#3), a bundle of wheat on a barn's doorstep with a worm at it (#4), a light rain
 * (#5) and a fog off the lakes (#6) for the whole level, a dog barking from the lake's way (#7), and the stopped clock
 * (#8: hold one here long enough and you are asked how long you have been here).
 * <p>shortcut: the wheat does not really sway (a swaying block model is a growth track, 七); the wind is chaff and sound.
 * The clock's hands are vanilla's (they wobble in a fixed-time sky); only the question is ours.
 */
final class Level10Micro {
	/** Between two happenings for one player, in ticks. */
	static final int GAP_MIN = 90 * 20, GAP_MAX = 240 * 20;
	static final int WIND_TICKS = 12 * 20, TRACTOR_TICKS = 24 * 20;
	/** Rain lasts 1–3 minutes (二.2), the fog 2–4. */
	static final int RAIN_MIN = 60 * 20, RAIN_MAX = 180 * 20, FOG_MIN = 120 * 20, FOG_MAX = 240 * 20;
	/** Holding a clock this long in the level brings the question (#8). */
	static final int CLOCK_TICKS = 10 * 60 * 20;
	static final int WHISPERS = 8;

	/** The weather over the player's level (bit 0 rain, bit 1 fog), synced to them for Level10Client. */
	public static final AttachmentType<Integer> WEATHER = AttachmentRegistry.create(Level10.id("l10_weather"),
			builder -> builder.initializer(() -> 0).persistent(Codec.INT).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));
	public static final int RAIN = 1, FOG = 2;

	enum Kind { WIND, TRACTOR, RUTS, DOORSTEP, RAIN, FOG, BARK }

	/** A moving show: the wind front or the tractor, from {@code from} along {@code dir} at {@code speed} blocks a tick. */
	private record Show(Kind kind, Vec3 from, Vec3 dir, double speed, long start, long until) {
		Vec3 at(long now) {
			return from.add(dir.scale(speed * (now - start)));
		}
	}

	private static final Map<UUID, Long> NEXT = ServerState.track(new HashMap<>());
	private static final Map<UUID, Show> SHOWS = ServerState.track(new HashMap<>());
	/** Ticks each player has held a clock in Level 10 this visit (#8); the question is asked once. */
	private static final Map<UUID, Integer> CLOCK = ServerState.track(new HashMap<>());
	/** Per level: until when it rains, until when the fog lies. */
	private static final Map<ResourceKey<Level>, long[]> SKY = ServerState.track(new HashMap<>());

	private Level10Micro() {
	}

	static void register() {
		dev.noclip.backrooms.core.story.Whispers.ownLines("10", WHISPERS);
	}

	/** Each tick, for a player in Level 10 (Level10Events). */
	static void tick(ServerPlayer player, ServerLevel level) {
		if (player.isSpectator()) return;
		long now = level.getGameTime();
		UUID id = player.getUUID();
		clock(player, id);
		Show show = SHOWS.get(id);
		if (show != null && (now > show.until() || !play(level, player, show, now))) SHOWS.remove(id);
		if (now % 20 != 0) return;
		weather(level, player, now);
		if (show != null) return;
		Long next = NEXT.get(id);
		if (next == null || next > now + GAP_MAX) {
			NEXT.put(id, now + GAP_MIN + level.getRandom().nextInt(GAP_MAX - GAP_MIN));
			return;
		}
		if (now < next) return;
		NEXT.put(id, now + GAP_MIN + level.getRandom().nextInt(GAP_MAX - GAP_MIN));
		for (int tries = 0; tries < 3 && !happen(level, player, null); tries++) {
			// what did not fit here gives way to another
		}
	}

	/** Leaving the level: the clock starts over, a show in progress stops. */
	static void leave(ServerPlayer player) {
		CLOCK.remove(player.getUUID());
		SHOWS.remove(player.getUUID());
		if (player.hasAttached(WEATHER)) player.removeAttached(WEATHER);
	}

	/** Starts one happening ({@code kind} null: at random); false if it does not fit where the player is. */
	static boolean happen(ServerLevel level, ServerPlayer player, @Nullable Kind kind) {
		RandomSource random = level.getRandom();
		if (kind == null) kind = Kind.values()[random.nextInt(Kind.values().length)];
		long now = level.getGameTime(), seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
		UUID id = player.getUUID();
		switch (kind) {
			case WIND -> {
				double a = random.nextDouble() * Math.PI * 2;
				Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
				SHOWS.put(id, new Show(kind, player.position().subtract(dir.scale(48)), dir, 0.45, now, now + WIND_TICKS));
				level.playSound(null, BlockPos.containing(player.position().subtract(dir.scale(24))), Level10Sounds.WIND, SoundSource.AMBIENT, 1.0F,
						0.9F + random.nextFloat() * 0.2F);
			}
			case TRACTOR -> {
				double a = random.nextDouble() * Math.PI * 2;
				Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a)), across = new Vec3(-out.z, 0, out.x);
				Vec3 from = player.position().add(out.scale(70)).subtract(across.scale(48));
				SHOWS.put(id, new Show(kind, from, across, 96.0 / TRACTOR_TICKS, now, now + TRACTOR_TICKS));
			}
			case RUTS -> {
				return freshRuts(level, player, seed);
			}
			case DOORSTEP -> {
				return doorstep(level, player, seed);
			}
			case RAIN, FOG -> {
				long[] sky = SKY.computeIfAbsent(level.dimension(), k -> new long[2]);
				int i = kind == Kind.RAIN ? 0 : 1;
				if (sky[i] > now) return false;
				sky[i] = now + (i == 0 ? RAIN_MIN + random.nextInt(RAIN_MAX - RAIN_MIN) : FOG_MIN + random.nextInt(FOG_MAX - FOG_MIN));
			}
			case BARK -> {
				Vec3 dir = towardLake(seed, player.getX(), player.getZ(), random);
				level.playSound(null, BlockPos.containing(player.position().add(dir.scale(56))), Level10Sounds.BARK, SoundSource.AMBIENT, 1.0F,
						0.95F + random.nextFloat() * 0.1F);
			}
		}
		return true;
	}

	/** Plays one tick of a moving show; false once it is over. */
	private static boolean play(ServerLevel level, ServerPlayer player, Show show, long now) {
		Vec3 at = show.at(now);
		long age = now - show.start();
		if (show.kind() == Kind.WIND) {
			if (age % 4 != 0) return true;
			// chaff lifted along the front, blown downwind; thickest near the player, where the wheat is
			Vec3 side = new Vec3(-show.dir().z, 0, show.dir().x);
			BlockParticleOption chaff = new BlockParticleOption(ParticleTypes.BLOCK, Level10Blocks.WHEAT.defaultBlockState());
			for (int k = -6; k <= 6; k++) {
				Vec3 p = at.add(side.scale(k * 4 + level.getRandom().nextDouble() * 3));
				if (p.distanceToSqr(player.position()) > 40 * 40) continue;
				int g = Level10ChunkGenerator.groundAt(Level10ChunkGenerator.planSeed(level.getChunkSource().randomState()), Mth.floor(p.x), Mth.floor(p.z));
				level.sendParticles(player, chaff, false, false, p.x, g + 1.2, p.z, 0, show.dir().x, 0.25, show.dir().z, 0.6);
				level.sendParticles(player, ParticleTypes.WHITE_ASH, false, false, p.x, g + 1.5, p.z, 3, 1.2, 0.4, 1.2, 0.02);
			}
			Vec3 toPlayer = player.position().subtract(at);
			if (Math.abs(toPlayer.dot(show.dir())) < show.speed() * 4 && age > 20) {
				// the front passing over you
				hear(player, SoundEvents.CROP_BREAK, SoundSource.AMBIENT, 0.25F, 0.6F);
			}
			return true;
		}
		// the tractor: its sound kept going from where it is now, never seen
		if (age % 120 == 0) level.playSound(null, BlockPos.containing(at), Level10Sounds.TRACTOR, SoundSource.AMBIENT, 1.0F, 1.0F);
		return true;
	}

	/** #3: a fresh tyre print pressed into the ruts behind you (wet earth where it was packed dry), out of your sight. */
	static boolean freshRuts(ServerLevel level, ServerPlayer player, long seed) {
		Level10Layout.Road road = Level10Exits.roadNear(seed, player.getX(), player.getBlockZ());
		Vec3 look = player.getLookAngle();
		if (road == null || Math.abs(look.z) < 0.5) return false;
		int track = Level10Layout.trackXAt(seed, road.line(), player.getBlockZ());
		if (Math.abs(player.getX() - track) > 6) return false;
		int back = look.z > 0 ? -1 : 1, changed = 0;
		for (int s = 8; s <= 28; s++) {
			int z = player.getBlockZ() + back * s;
			for (int x = track - 3; x <= track + 3; x++) {
				Column c = Level10ChunkGenerator.column(seed, x, z);
				BlockPos top = new BlockPos(x, c.ground(), z);
				if (c.cover() == Cover.RUT && level.getBlockState(top).is(Level10Blocks.RUT)) {
					level.setBlockAndUpdate(top, Level10Blocks.LAKE_MUD.defaultBlockState());
					changed++;
				}
			}
		}
		return changed > 0;
	}

	/** #4: a bundle of wheat on a nearby barn's doorstep, and a worm come up to it. */
	static boolean doorstep(ServerLevel level, ServerPlayer player, long seed) {
		int pi = Level10Layout.plotX(seed, player.getBlockX(), player.getBlockZ()), pj = Level10Layout.plotZ(seed, player.getBlockX(), player.getBlockZ());
		List<Level10Buildings.Building> barns = new ArrayList<>();
		for (int di = -1; di <= 1; di++) {
			for (int dj = -1; dj <= 1; dj++) {
				Level10Buildings.Building b = Level10Buildings.of(seed, pi + di, pj + dj);
				if (b != null && b.kind() == Level10Buildings.Kind.BARN) barns.add(b);
			}
		}
		for (Level10Buildings.Building b : barns) {
			int[] w = b.world(Level10Buildings.Kind.BARN.w / 2, -1);
			BlockPos step = new BlockPos(w[0], b.pad() + 1, w[1]);
			double d = step.distToCenterSqr(player.position());
			if (d < 14 * 14 || d > 64 * 64 || !level.isLoaded(step)) continue;
			// the doorstep may be grown over (meadow grass) or a block or two up where the ground rises
			while (!level.getBlockState(step).canBeReplaced() && step.getY() < b.pad() + 3) step = step.above();
			if (!level.getBlockState(step).canBeReplaced()) continue;
			if (!level.getBlockState(step).isAir()) level.destroyBlock(step, false);
			ItemEntity bundle = new ItemEntity(level, step.getX() + 0.5, step.getY() + 0.05, step.getZ() + 0.5, new ItemStack(Level10Items.WHEAT_BUNDLE));
			bundle.setDeltaMovement(Vec3.ZERO);
			level.addFreshEntity(bundle);
			FieldWorm worm = FieldWorm.TYPE.create(level, EntitySpawnReason.EVENT);
			if (worm != null) {
				Direction out = b.facing();
				worm.snapTo(step.getX() + 0.5 + out.getStepX() * 0.6, step.getY(), step.getZ() + 0.5 + out.getStepZ() * 0.6, out.toYRot() + 180, 0);
				level.addFreshEntity(worm);
				worm.emerge(step, FieldWorm.OUT * 3);
			}
			return true;
		}
		return false;
	}

	/** The way to the nearest lake (#7), looked for in rings out to ~100 blocks; a random way if none is near. */
	static Vec3 towardLake(long seed, double x, double z, RandomSource random) {
		for (int r = 24; r <= 104; r += 16) {
			for (int k = 0; k < 16; k++) {
				double a = k * Math.PI / 8;
				int cx = Mth.floor(x + Math.cos(a) * r), cz = Mth.floor(z + Math.sin(a) * r);
				if (Level10ChunkGenerator.column(seed, cx, cz).water() != Level10Layout.NO_LAKE) return new Vec3(Math.cos(a), 0, Math.sin(a));
			}
		}
		double a = random.nextDouble() * Math.PI * 2;
		return new Vec3(Math.cos(a), 0, Math.sin(a));
	}

	/** Once a second: the level's rain and fog, told to the player; the rain heard. */
	private static void weather(ServerLevel level, ServerPlayer player, long now) {
		long[] sky = SKY.get(level.dimension());
		int bits = sky == null ? 0 : (sky[0] > now ? RAIN : 0) | (sky[1] > now ? FOG : 0);
		if (player.getAttachedOrElse(WEATHER, 0) != bits) player.setAttached(WEATHER, bits);
		if ((bits & RAIN) != 0 && now % 40 == 0) hear(player, SoundEvents.WEATHER_RAIN, SoundSource.WEATHER, 0.35F, 1.0F);
	}

	/** A sound only this player hears, where they stand. */
	private static void hear(ServerPlayer player, net.minecraft.sounds.SoundEvent sound, SoundSource source, float volume, float pitch) {
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
				net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), source, player.getX(), player.getEyeY(), player.getZ(),
				volume, pitch, player.getRandom().nextLong()));
	}

	/** #8: the question, once a visit, when a clock has been held here long enough. */
	private static void clock(ServerPlayer player, UUID id) {
		boolean holding = player.getMainHandItem().is(Items.CLOCK) || player.getOffhandItem().is(Items.CLOCK);
		if (!holding) return;
		int held = CLOCK.getOrDefault(id, 0);
		if (held < 0) return;
		if (++held >= CLOCK_TICKS) {
			player.sendSystemMessage(Component.translatable("whisper.noclip_backrooms.level10.3").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
			held = -1;
		}
		CLOCK.put(id, held);
	}

	/** The rain and fog over a level now (for tests): bits as in {@link #WEATHER}. */
	static int sky(ServerLevel level) {
		long[] sky = SKY.get(level.dimension());
		long now = level.getGameTime();
		return sky == null ? 0 : (sky[0] > now ? RAIN : 0) | (sky[1] > now ? FOG : 0);
	}
}
