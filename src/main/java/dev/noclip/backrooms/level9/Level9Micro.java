package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.level9.Level9Layout.Band;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.lumen.LumenOfDarkness;
import dev.noclip.backrooms.props.BackroomsProps;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 9's small happenings (六, the twelve): every few minutes something small for each player, chosen by where they
 * are. On the street: a porch light across the way comes on (#1), wings circling a far lamp (#5), a warm light and a
 * shadow in a boarded window that goes out as you come near (#6). Behind the houses and in the forest: someone calling
 * for help, or your name, from the trees (#2), eyes in the dark that grow in number while you look and are gone when you
 * turn away (#8). Inside a house: someone sitting on the sofa, gone in a blink (#7). With your mind low: the screen goes to
 * snow for a moment (#3). Looking up into the open sky: a few stars, fewer each time (#9, the sky drawn plain: the
 * whisper is the fallback 四.4 allows). The others are elsewhere: the house numbers (#4, Level9Exits), the black fog
 * (#10, Level9Fog), the notes (#11, #12, Level9Exits).
 * <p>shortcut: the shows are particles and sounds, no entity (decision 9); the call and the snow use vanilla sounds
 * (a voice and TV static would need new downloads, which need the user's word).
 */
final class Level9Micro {
	/** Between two happenings for one player, in ticks. */
	static final int GAP_MIN = 90 * 20, GAP_MAX = 240 * 20;
	/** How long the wings, the window and the eyes last. */
	static final int SHOW_TICKS = 8 * 20;
	/** Sanity under which the snow can come; looking up steeper than this sees the stars. */
	static final float LOW = 40;
	static final float UP = -55;

	enum Kind { PORCH, WINGS, WINDOW, CALL, EYES, SOFA, SNOW }

	private record Show(Kind kind, Vec3 at, long until) {
	}

	private static final Map<UUID, Long> NEXT = ServerState.track(new HashMap<>());
	private static final Map<UUID, Show> SHOWS = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> STARS = ServerState.track(new HashMap<>());

	private Level9Micro() {
	}

	/** The chat's whispers in the watch notices' voice (六, after the table): whisper.noclip_backrooms.level9.0..WHISPERS-1. */
	static final int WHISPERS = 6;

	static void register() {
		PlayerTicks.register(Level9Micro::tick);
		dev.noclip.backrooms.core.story.Whispers.ownLines("9", WHISPERS);
	}

	private static void tick(ServerPlayer player) {
		ServerLevel level = player.level();
		if (!Level9.is(level) || player.isSpectator()) return;
		long now = level.getGameTime();
		UUID id = player.getUUID();
		Show show = SHOWS.get(id);
		if (show != null) {
			if (now > show.until() || !play(level, player, show, now)) SHOWS.remove(id);
			return;
		}
		if (now % 20 != 0) return;
		if (now % 160 == 0) soundscape(level, player);
		if (level.canSeeSky(player.blockPosition()) && player.getXRot() < UP && level.getRandom().nextInt(30) == 0) stars(player);
		Long next = NEXT.get(id);
		if (next == null) {
			NEXT.put(id, now + GAP_MIN + level.getRandom().nextInt(GAP_MAX - GAP_MIN));
			return;
		}
		if (now < next) return;
		NEXT.put(id, now + GAP_MIN + level.getRandom().nextInt(GAP_MAX - GAP_MIN));
		happen(level, player, null);
	}

	/** Starts something fitting where the player is ({@code kind} null: chosen at random); false if nothing fits there. */
	static boolean happen(ServerLevel level, ServerPlayer player, @Nullable Kind kind) {
		RandomSource random = level.getRandom();
		BlockPos at = player.blockPosition();
		Band band = Level9ChunkGenerator.column(Level9Events.seed(level), at.getX(), at.getZ(), false).band();
		boolean open = level.canSeeSky(at);
		if (kind == null) {
			List<Kind> fit = new java.util.ArrayList<>();
			if (PlayerRpg.get(player).sanity() < LOW) fit.add(Kind.SNOW);
			if (!open) fit.add(Kind.SOFA);
			else if (band == Band.BACK || band == Band.FOREST) {
				fit.add(Kind.CALL);
				fit.add(Kind.EYES);
			} else {
				fit.add(Kind.PORCH);
				fit.add(Kind.WINGS);
				fit.add(Kind.WINDOW);
			}
			kind = fit.get(random.nextInt(fit.size()));
		}
		long now = level.getGameTime();
		switch (kind) {
			case PORCH -> {
				List<BlockPos> lights = Level9Watch.find(level, at, 32, 6, st -> st.is(Level9Blocks.PORCH_LIGHT) && !st.getValue(Level9PorchLightBlock.LIT));
				lights.removeIf(p -> p.distSqr(at) < 12 * 12);
				if (lights.isEmpty()) return false;
				Level9PorchLightBlock.wake(level, lights.get(random.nextInt(lights.size())), 1);
			}
			case WINGS -> {
				List<BlockPos> lamps = Level9Watch.find(level, at, 48, 8, st -> st.is(Level9Blocks.SODIUM_LAMP));
				lamps.removeIf(p -> p.distSqr(at) < 20 * 20);
				if (lamps.isEmpty()) return false;
				SHOWS.put(player.getUUID(), new Show(kind, Vec3.atCenterOf(lamps.get(random.nextInt(lamps.size()))), now + SHOW_TICKS));
			}
			case WINDOW -> {
				List<BlockPos> windows = Level9Watch.find(level, at, 24, 6, st -> st.is(Level9Blocks.WINDOW));
				windows.removeIf(p -> p.distSqr(at) < 10 * 10);
				if (windows.isEmpty()) return false;
				SHOWS.put(player.getUUID(), new Show(kind, Vec3.atCenterOf(windows.get(random.nextInt(windows.size()))), now + SHOW_TICKS * 3));
			}
			case CALL -> {
				Vec3 from = player.position().add(new Vec3(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5).normalize().scale(28));
				level.playSound(null, BlockPos.containing(from), Level9Sounds.FOREST_CALL, SoundSource.AMBIENT, 1.4F, 0.85F);
				String line = random.nextBoolean() ? "message.noclip_backrooms.l9.micro.help" : "message.noclip_backrooms.l9.micro.name";
				player.sendSystemMessage(Component.translatable(line, player.getName()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
			}
			case EYES -> {
				Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize();
				if (look.lengthSqr() < 0.5) look = new Vec3(1, 0, 0);
				Vec3 spot = player.position().add(look.scale(12)).add(0, 1.4, 0);
				SHOWS.put(player.getUUID(), new Show(kind, spot, now + SHOW_TICKS * 2));
				BlockPos eyePos = BlockPos.containing(spot);
				Level9Places.Place camp = Level9Camp.place(level, eyePos);
				boolean inSafeCamp = camp != null && Level9Camp.safe(camp.kind()) && camp.inside(eyePos.getX(), eyePos.getZ());
				if (!inSafeCamp && level.isLoaded(eyePos)
						&& level.getEntitiesOfClass(LumenOfDarkness.class, new net.minecraft.world.phys.AABB(eyePos).inflate(24.0)).isEmpty()) {
					int gy = Level9ChunkGenerator.column(Level9Events.seed(level), eyePos.getX(), eyePos.getZ(), false).ground() + 1;
					LumenOfDarkness lumen = Monsters.LUMEN_OF_DARKNESS.create(level, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
					if (lumen != null) {
						lumen.snapTo(eyePos.getX() + 0.5, gy, eyePos.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
						level.addFreshEntity(lumen);
						lumen.addTag(Level9Monsters.TAG);
					}
				}
			}
			case SOFA -> {
				List<BlockPos> sofas = Level9Watch.find(level, at, 10, 3, st -> st.is(BackroomsProps.PROP_SOFA));
				if (sofas.isEmpty()) return false;
				Vec3 seat = Vec3.atBottomCenterOf(sofas.get(random.nextInt(sofas.size()))).add(0, 0.6, 0);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, seat.x, seat.y + 0.6, seat.z, 30, 0.2, 0.5, 0.2, 0.0);
				level.playSound(null, BlockPos.containing(seat), SoundEvents.WOOL_STEP, SoundSource.AMBIENT, 0.6F, 0.6F);
			}
			case SNOW -> {
				player.setAttached(Level9Watch.Data.SNOW, now + 6);
				level.playSound(null, at, Level9Sounds.TV_STATIC, SoundSource.AMBIENT, 0.55F, 0.9F);
			}
		}
		return true;
	}

	/** One beat of a running show; false when it ends early (the window's light goes out as you come near, the eyes when you turn). */
	private static boolean play(ServerLevel level, ServerPlayer player, Show show, long now) {
		Vec3 at = show.at();
		switch (show.kind()) {
			case WINGS -> {
				// a big shadow going round the lamp, wings beating
				double a = now * 0.25;
				if (now % 2 == 0) level.sendParticles(player, ParticleTypes.SQUID_INK, true, false, at.x + Math.cos(a) * 2.2, at.y + 0.5, at.z + Math.sin(a) * 2.2, 3, 0.2, 0.1, 0.2, 0.0);
				if (now % 16 == 0) level.playSound(null, BlockPos.containing(at), MOTH_WINGS, SoundSource.AMBIENT, 1.2F, 0.7F);
			}
			case WINDOW -> {
				if (player.position().distanceTo(at) < 8) return false;
				if (now % 4 == 0) level.sendParticles(player, ParticleTypes.GLOW, true, false, at.x, at.y, at.z, 2, 0.25, 0.3, 0.25, 0.0);
			}
			case EYES -> {
				Vec3 to = at.subtract(player.getEyePosition()).normalize();
				if (player.getLookAngle().dot(to) < 0.3) return false;
				// more of them the longer you look
				int pairs = 1 + (int) ((SHOW_TICKS * 2 - (show.until() - now)) / 40);
				if (now % 3 == 0) {
					RandomSource r = RandomSource.create(at.hashCode());
					Vec3 side = new Vec3(-to.z, 0, to.x).normalize();
					for (int i = 0; i < Math.min(pairs, 10); i++) {
						Vec3 eye = at.add(side.scale((r.nextDouble() - 0.5) * 12)).add(0, (r.nextDouble() - 0.5) * 4, 0);
						for (int e = -1; e <= 1; e += 2) {
							Vec3 one = eye.add(side.scale(e * 0.18));
							level.sendParticles(player, EYE, true, true, one.x, one.y, one.z, 1, 0, 0, 0, 0.0);
						}
					}
				}
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	/**
	 * The street's sounds, so the forest's quiet is felt (五.5): the nearest sodium lamp's hum while out among the houses,
	 * nothing behind them; near Demon's Dawn, the party inside, muffled by its walls (B15's leftover).
	 */
	private static void soundscape(ServerLevel level, ServerPlayer player) {
		BlockPos at = player.blockPosition();
		long seed = Level9Events.seed(level);
		Band band = Level9ChunkGenerator.column(seed, at.getX(), at.getZ(), false).band();
		if (band == Band.ROAD || band == Band.SIDEWALK || band == Band.LOTS) {
			Level9Watch.find(level, at, 12, 8, st -> st.is(Level9Blocks.SODIUM_LAMP)).stream().min(java.util.Comparator.comparingDouble(p -> p.distSqr(at)))
					.ifPresent(p -> level.playSound(null, p, LAMP_HUM, SoundSource.AMBIENT, 0.35F, 0.95F));
			if (band == Band.LOTS && !level.canSeeSky(at)) {
				level.playSound(null, at, HOUSE_CREAK, SoundSource.AMBIENT, 0.45F, 0.95F);
			} else {
				level.playSound(null, at, SUBURB_WIND, SoundSource.AMBIENT, 0.32F, 1.0F);
			}
		}
		Level9Places.Place dawn = Level9Places.nearest(seed, at.getX(), at.getZ(), Level9Places.Kind.DAWN);
		if (dawn != null) {
			int[] m = dawn.world(Level9Places.W / 2, Level9Places.D / 2);
			if (Math.hypot(m[0] - at.getX(), m[1] - at.getZ()) < PARTY_HEARD) {
				level.playSound(null, new BlockPos(m[0], at.getY(), m[1]), PARTY, SoundSource.AMBIENT, 0.85F, 0.95F);
			}
		}
	}

	/** Level 9 bespoke CC0 ambient sounds (with moth wings round distant lamps). */
	static final net.minecraft.sounds.SoundEvent LAMP_HUM = Level9Sounds.SODIUM_HUM,
			PARTY = Level9Sounds.DAWN_PARTY_MUFFLED,
			SUBURB_WIND = Level9Sounds.SUBURB_WIND,
			HOUSE_CREAK = Level9Sounds.HOUSE_CREAK,
			MOTH_WINGS = sound("level5.moth_wings");
	static final int PARTY_HEARD = 48;
	/** An eye: a glint that lights itself (dust takes the world's light and goes grey in the dark). */
	static final net.minecraft.core.particles.SimpleParticleType EYE = ParticleTypes.GLOW;

	private static net.minecraft.sounds.SoundEvent sound(String id) {
		return net.minecraft.sounds.SoundEvent.createVariableRangeEvent(net.minecraft.resources.Identifier.fromNamespaceAndPath("noclip_backrooms", id));
	}

	/** Looking up: a few stars, fewer each time; it takes a little of your mind. */
	private static void stars(ServerPlayer player) {
		int seen = STARS.merge(player.getUUID(), 1, Integer::sum);
		String line = seen <= 1 ? "message.noclip_backrooms.l9.micro.stars" : seen <= 3 ? "message.noclip_backrooms.l9.micro.stars_fewer"
				: "message.noclip_backrooms.l9.micro.stars_gone";
		player.sendSystemMessage(Component.translatable(line).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		PlayerRpg.drainSanity(player, 1.0F);
	}

	/** For tests: whether a show is running for the player. */
	static @Nullable Kind showing(ServerPlayer player) {
		Show show = SHOWS.get(player.getUUID());
		return show == null ? null : show.kind();
	}
}
