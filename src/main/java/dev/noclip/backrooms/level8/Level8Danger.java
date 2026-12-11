package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.level8.Level8SideCaves.Side;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Who lives in the danger band's places and what they do (Level8SideCaves; B18).
 * <ul>
 *   <li>Barrens: three exiles who pick your pockets if you stand close, and the old man who suddenly strangles.</li>
 *   <li>U.E.C. cordon: two guards behind the wire; step up to it and they warn you once, step closer and they shoot.</li>
 *   <li>Tar pits: tar holds your feet; stay in the deepest pool and it takes you down, elsewhere (41 or 91).</li>
 * </ul>
 * Neo Moville's sulfur air is Level8Caves.air (Level8Events hurts after three minutes).
 * No hostile mobs: the mine's hateful exiles and the nests' cave spiders are left out (user, 2026-12-11; first version spawns no monsters).
 * <p>shortcut: the sorrow-corpses' infection, the tar hands and the death moths are not creatures yet; people stand
 * where they are put (no needs); state is in memory.
 */
final class Level8Danger {
	static final String TAG = "noclip_backrooms_l8_danger", ROLE = "noclip_backrooms_l8_danger_role.";
	static final double STEAL_CHANCE = 0.12, STRANGLE_CHANCE = 0.15, NEAR = 48;
	static final int WARN_TICKS = 5 * 60 * 20, SINK_TICKS = 3 * 20;

	private static final class State {
		final Map<String, UUID> people = new HashMap<>();
		int shots;
		final Map<UUID, Long> warned = new HashMap<>();
		final Map<UUID, Integer> sinking = new HashMap<>();
	}

	private static final Map<ServerLevel, State> STATES = ServerState.track(new WeakHashMap<>());

	private Level8Danger() {
	}

	static void register() {
		PlayerTicks.register(Level8Danger::tick);
	}

	private static State state(ServerLevel level) {
		return STATES.computeIfAbsent(level, l -> new State());
	}

	/** Who stands where: role, look, spot. */
	record Post(String role, String look, Side side, double dx, double dz) {
		/** dx across the walkway, dz out from the cave's middle (the cordon: from the walkway's edge). */
		Vec3 at() {
			if (side == Level8SideCaves.CORDON) return side.worldVec(dx, 2 + dz, side.feet());
			int[] w = side.world((int) dx, Level8Caves.CELL / 2 * (1 + side.depth()) + (int) dz);
			return new Vec3(w[0] + 0.5, side.ground(w[0], w[1]) + 1, w[1] + 0.5);
		}
	}

	static final List<Post> POSTS = List.of(
			new Post("exile", "drifter", Level8SideCaves.BARRENS, -2, -6), new Post("exile", "wanderer", Level8SideCaves.BARRENS, 2, 1),
			new Post("exile", "colonist", Level8SideCaves.BARRENS, -2, 8), new Post("old_man", "elder", Level8SideCaves.BARRENS, 1, 10),
			new Post("uec_guard", "meg_patrol", Level8SideCaves.CORDON, -2, 7), new Post("uec_guard", "meg_patrol", Level8SideCaves.CORDON, 2, 7));

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level8.is(level) || player.isSpectator()) return;
		State s = state(level);
		long now = level.getGameTime();
		BlockPos at = player.blockPosition();
		Side side = Level8SideCaves.at(at);
		if (side == Level8SideCaves.CORDON) cordon(level, s, player, now);
		if (side == Level8SideCaves.TAR) tar(level, s, player, now);
		else s.sinking.remove(player.getUUID());
		if (now % 20 != 0) return;
		if (side == Level8SideCaves.BARRENS) barrens(level, player);
		if (level.players().getFirst() == player) gather(level, s);
	}

	/** Each second (first player): people at their posts where someone is near. */
	private static void gather(ServerLevel level, State s) {
		for (int i = 0; i < POSTS.size(); i++) {
			Post post = POSTS.get(i);
			Vec3 at = post.at();
			if (!near(level, at)) continue;
			String key = post.role() + i;
			if (s.people.get(key) != null && level.getEntity(s.people.get(key)) instanceof Person) continue;
			Person p = People.type(post.look()).create(level, EntitySpawnReason.EVENT);
			if (p == null) continue;
			p.snapTo(at.x, at.y, at.z, 0, 0);
			p.setNoAi(true);
			p.setCustomName(Component.translatable("resident.noclip_backrooms.l8_" + post.role()));
			p.setCustomNameVisible(true);
			p.setInvulnerable(post.role().equals("uec_guard"));
			level.addFreshEntity(p);
			p.addTag(TAG);
			p.addTag(ROLE + post.role());
			Camps.face(p, post.side().door());
			s.people.put(key, p.getUUID());
		}
	}

	private static boolean near(ServerLevel level, Vec3 at) {
		return level.isLoaded(BlockPos.containing(at)) && level.players().stream().anyMatch(p -> p.position().distanceTo(at) < NEAR);
	}

	private static @Nullable Person person(ServerLevel level, ServerPlayer player, String role, double reach) {
		var near = level.getEntitiesOfClass(Person.class, player.getBoundingBox().inflate(reach), p -> p.entityTags().contains(ROLE + role));
		return near.isEmpty() ? null : near.getFirst();
	}

	/** Barrens: a hand in your pack; the old man's hands round your throat. */
	private static void barrens(ServerLevel level, ServerPlayer player) {
		if (player.isCreative()) return;
		if (person(level, player, "exile", 1.8) != null && level.getRandom().nextDouble() < STEAL_CHANCE) steal(level, player);
		if (person(level, player, "old_man", 2.0) != null && level.getRandom().nextDouble() < STRANGLE_CHANCE) {
			player.hurtServer(level, level.damageSources().generic(), 2.0F);
			player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2, true, false, true));
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_old_man"));
		}
	}

	/** Takes one thing out of the pack (not the hotbar, not what you wear); true if something went. */
	static boolean steal(ServerLevel level, ServerPlayer player) {
		var inv = player.getInventory();
		List<Integer> full = new ArrayList<>();
		for (int i = 9; i < 36; i++) if (!inv.getItem(i).isEmpty()) full.add(i);
		if (full.isEmpty()) return false;
		int slot = full.get(level.getRandom().nextInt(full.size()));
		ItemStack gone = inv.removeItemNoUpdate(slot);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l8_exile_steal", gone.getHoverName()));
		return true;
	}

	/** The cordon: up to the wire, a warning; past the first steps after it, gunfire. */
	private static void cordon(ServerLevel level, State s, ServerPlayer player, long now) {
		int lz = Level8SideCaves.CORDON.outward(player.getBlockX(), player.getBlockZ()) - 2;
		if (lz < 1 || player.isCreative()) return;
		Long warned = s.warned.get(player.getUUID());
		if (warned == null || now - warned > WARN_TICKS) {
			s.warned.put(player.getUUID(), now);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l8_uec_warn"));
			return;
		}
		if (lz >= 2 && now - warned > 40 && now % 20 == 0) {
			s.shots++;
			level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.6F, 2.0F);
			player.hurtServer(level, level.damageSources().generic(), 4.0F);
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_uec_shot"));
		}
	}

	/** Tar: it holds your feet; the deepest pool, given a few seconds, takes you down and out of the level. */
	private static void tar(ServerLevel level, State s, ServerPlayer player, long now) {
		Side side = Level8SideCaves.TAR;
		BlockPos at = player.blockPosition();
		int pit = Level8SideCaves.pit(side, at.getX(), at.getZ());
		if (now % 10 == 0) {
			for (int[] p : Level8SideCaves.pits(side)) {
				level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p[0] + 0.5, side.ground(p[0], p[1]) + 1.1, p[1] + 0.5, 1, p[2] * 0.4, 0, p[2] * 0.4, 0.01);
			}
		}
		if (pit < 0 || !level.getBlockState(at.below()).is(Blocks.CONCRETE.black()) && !level.getBlockState(at).is(Blocks.CONCRETE.black())) {
			s.sinking.remove(player.getUUID());
			return;
		}
		player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 3, true, false, true));
		if (pit != Level8SideCaves.pits(side).length - 1) return;
		int held = s.sinking.merge(player.getUUID(), 1, Integer::sum);
		if (held == 1) player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_tar_pull"));
		if (held >= SINK_TICKS) {
			s.sinking.remove(player.getUUID());
			LevelExits.use(player, level.getRandom().nextBoolean() ? "41" : "91");
		}
	}

	/** Tests. */
	static int shots(ServerLevel level) {
		return state(level).shots;
	}

	static int people(ServerLevel level, Side side) {
		Vec3 m = side == Level8SideCaves.CORDON ? side.door() : side.middle();
		return level.getEntitiesOfClass(Person.class, new AABB(m, m).inflate(32), p -> p.entityTags().contains(TAG)).size();
	}
}
