package dev.noclip.backrooms.level1;

import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.trade.ShopRole;
import dev.noclip.backrooms.level1.Level1Layout.Base;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The people of the settlements: Alpha Base's patrol, the colonists, the traders, Hippocrates-1's medics, Tom and his
 * partner, the Speednoclippers' recruiters, and the self-styled justice seekers of Cornucopia (who do not like visitors).
 * They appear when a wanderer comes within sight of a settlement that has none yet, and stay put, harmless but for the last.
 */
final class Residents {
	static final String TAG = "noclip_backrooms_resident";
	private static final int NEAR = 64;
	private static final Map<UUID, State> STATES = new HashMap<>();
	/** When each settlement last had people moved in; Cornucopia's raiders wander off or die, so they come back slowly. */
	private static final Map<Long, Integer> MOVED_IN = new HashMap<>();
	private static final int RETURN_TICKS = 6000;
	private static int heldOffUntil;
	/** How long until someone comes to take a dead camp member's place. */
	private static final int NEWCOMER_TICKS = 12000;

	/** The level is kept so that one emptied and settled afresh (a new object) forgets who was awaited. */
	private record Newcomer(ServerLevel level, int dx, int dz, String who, int due) {
	}

	private static final List<Newcomer> NEWCOMERS = new ArrayList<>();

	/** For tests: whoever is awaited sets out now. */
	static void hurryNewcomers() {
		NEWCOMERS.replaceAll(n -> new Newcomer(n.level(), n.dx(), n.dz(), n.who(), 0));
	}

	private Residents() {
	}

	/** No one moves in for a while, for tests. */
	static void holdOff(MinecraftServer server, int ticks) {
		heldOffUntil = server.getTickCount() + ticks;
	}

	static void register() {
		CampLife.register();
		ServerTickEvents.END_SERVER_TICK.register(Residents::tick);
		ServerTickEvents.END_SERVER_TICK.register(Residents::walk);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			MOVED_IN.clear();
			CampLife.clear();
			NEWCOMERS.clear();
		});
		// Of the settlements' people only the Trader's Keep's own can die so far; they leave something behind, and in time
		// another takes their place.
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity instanceof Person person) || !person.entityTags().contains(TAG)
					|| !(person.level() instanceof ServerLevel level) || !CampLife.inCamp(level, person.blockPosition())) return;
			person.spawnAtLocation(level, CampLife.died(person));
			String who = BuiltInRegistries.ENTITY_TYPE.getKey(person.getType()).getPath().substring("person_".length());
			NEWCOMERS.add(new Newcomer(level, Math.floorDiv(person.getBlockX(), Level1Layout.DISTRICT),
					Math.floorDiv(person.getBlockZ(), Level1Layout.DISTRICT), who, level.getServer().getTickCount() + NEWCOMER_TICKS));
		});
		// For playtesting: there is no other way to find a Trader's Keep.
		CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> dispatcher.register(
				Commands.literal("backrooms").then(Commands.literal("l1keep").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(ctx -> toKeep(ctx.getSource())))));
	}

	/** Takes the player to the north way into the Trader's Keep nearest Level 1's origin. */
	private static int toKeep(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		ServerLevel level = Level1.open(source.getServer());
		long seed = Level1ChunkGenerator.planSeed(level.getChunkSource().randomState());
		for (int ring = 0; ring < 40; ring++) { // some maps have none in 16 rings
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring || Level1Layout.base(seed, dx, dz) != Base.TRADERS_KEEP) continue;
					player.teleportTo(level, dx * Level1Layout.DISTRICT + 31.5, Level1ChunkGenerator.FLOOR_Y + 1,
							dz * Level1Layout.DISTRICT + 11.5, Set.of(), 0, 0, true);
					return 1;
				}
			}
		}
		source.sendFailure(Component.literal("No Trader's Keep near the origin"));
		return 0;
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		if (now % 100 != 0 || now < heldOffUntil) return;
		ServerLevel level = Level1.active(server);
		if (level == null) return;
		long seed = Level1ChunkGenerator.planSeed(level.getChunkSource().randomState());
		NEWCOMERS.removeIf(newcomer -> newcomer.level() != level || now >= newcomer.due() && arrive(level, newcomer));
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) continue;
			int dx0 = Math.floorDiv(player.getBlockX(), Level1Layout.DISTRICT), dz0 = Math.floorDiv(player.getBlockZ(), Level1Layout.DISTRICT);
			for (int dx = dx0 - 1; dx <= dx0 + 1; dx++) {
				for (int dz = dz0 - 1; dz <= dz0 + 1; dz++) {
					if (Level1Layout.base(seed, dx, dz) == Base.NONE) continue;
					double cx = dx * Level1Layout.DISTRICT + 32, cz = dz * Level1Layout.DISTRICT + 32;
					if (Math.hypot(player.getX() - cx, player.getZ() - cz) <= NEAR) populate(level, dx, dz);
				}
			}
		}
	}

	private static final class State {
		Vec3 goal;
		int waitUntil, giveUp;
	}

	/** Strolls the people about their settlement: a few blocks at a time, a pause between, and a turn to face anyone close. */
	private static void walk(MinecraftServer server) {
		ServerLevel level = Level1.active(server);
		if (level == null || level.players().isEmpty()) return;
		int now = server.getTickCount();
		Set<UUID> seen = new HashSet<>();
		for (ServerPlayer player : level.players()) {
			for (Person person : level.getEntitiesOfClass(Person.class, player.getBoundingBox().inflate(48), p -> p.entityTags().contains(TAG))) {
				if (seen.add(person.getUUID())) stroll(level, person, now);
			}
		}
		if (now % 200 == 0) STATES.keySet().removeIf(id -> !seen.contains(id));
	}

	private static void stroll(ServerLevel level, Person person, int now) {
		State state = STATES.computeIfAbsent(person.getUUID(), id -> new State());
		// The camps' own people have days of their own (CampLife); the Keep's black market and the rest keep to the old stroll.
		if (CampLife.lives(level, person)) {
			CampLife.tick(level, person, now);
			return;
		}
		ServerPlayer near = null;
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator() && player.distanceTo(person) < 4) near = player;
		}
		if (near != null) {
			Walkers.face(person, near.position());
			return;
		}
		if (now < state.waitUntil) return;
		RandomSource random = level.getRandom();
		if (state.goal == null || now > state.giveUp) {
			state.goal = pickGoal(level, person, random);
			state.giveUp = now + 400;
			if (state.goal == null) state.waitUntil = now + 100;
			return;
		}
		if (Walkers.step(person, state.goal, 0.035) < 0.5) {
			state.goal = null;
			state.waitUntil = now + 60 + random.nextInt(140);
		}
	}

	private static Base base(ServerLevel level, Person person) {
		return base(level, person.blockPosition());
	}

	static Base base(ServerLevel level, BlockPos at) {
		long seed = Level1ChunkGenerator.planSeed(level.getChunkSource().randomState());
		return Level1Layout.base(seed, Math.floorDiv(at.getX(), Level1Layout.DISTRICT), Math.floorDiv(at.getZ(), Level1Layout.DISTRICT));
	}

	static boolean inKeep(ServerLevel level, BlockPos at) {
		return Level1.is(level) && base(level, at) == Base.TRADERS_KEEP;
	}

	/** A free spot a few blocks off, kept inside the settlement's open middle. */
	private static Vec3 pickGoal(ServerLevel level, Person person, RandomSource random) {
		int x0 = Math.floorDiv(person.getBlockX(), Level1Layout.DISTRICT) * Level1Layout.DISTRICT;
		int z0 = Math.floorDiv(person.getBlockZ(), Level1Layout.DISTRICT) * Level1Layout.DISTRICT;
		for (int attempt = 0; attempt < 20; attempt++) {
			int x = person.getBlockX() + random.nextInt(13) - 6, z = person.getBlockZ() + random.nextInt(13) - 6;
			if (x < x0 + 20 || x > x0 + 44 || z < z0 + 18 || z > z0 + 44) continue;
			BlockPos at = new BlockPos(x, Level1ChunkGenerator.FLOOR_Y + 1, z);
			if (level.isLoaded(at) && free(level, at)) return new Vec3(x + 0.5, at.getY(), z + 0.5);
		}
		return null;
	}

	/** For tests: where the first resident near this point is, or null. */
	static Vec3 residentNear(ServerLevel level, BlockPos around) {
		var found = level.getEntitiesOfClass(Person.class, new AABB(around).inflate(24), p -> p.entityTags().contains(TAG));
		return found.stream().min(java.util.Comparator.comparing(Person::getUUID)).map(Person::position).orElse(null);
	}

	/** Moves the people into the settlement of district (dx, dz) unless some are already there; returns how many came. */
	static int populate(ServerLevel level, int dx, int dz) {
		long seed = Level1ChunkGenerator.planSeed(level.getChunkSource().randomState());
		Base base = Level1Layout.base(seed, dx, dz);
		List<String> people = people(base);
		if (people.isEmpty()) return 0;
		// A camp that lost people waits for those sent to replace them; it does not start again from scratch.
		if (NEWCOMERS.stream().anyMatch(n -> n.level() == level && n.dx() == dx && n.dz() == dz)) return 0;
		int x0 = dx * Level1Layout.DISTRICT, z0 = dz * Level1Layout.DISTRICT;
		AABB area = new AABB(x0 + BasePlan.MIN_X, Level1ChunkGenerator.FLOOR_Y, z0 + BasePlan.MIN_Z,
				x0 + BasePlan.MAX_X + 1, Level1ChunkGenerator.FLOOR_Y + 4, z0 + BasePlan.MAX_Z + 1);
		if (!level.getEntitiesOfClass(Mob.class, area, mob -> mob.entityTags().contains(TAG)).isEmpty()) return 0;
		int now = level.getServer().getTickCount();
		Integer last = MOVED_IN.get(((long) dx << 32) ^ (dz & 0xffffffffL));
		if (last != null && now >= last && now - last < RETURN_TICKS) return 0;
		RandomSource random = level.getRandom();
		int came = 0;
		for (String who : people) {
			for (int attempt = 0; attempt < 60; attempt++) {
				BlockPos at = new BlockPos(x0 + 26 + random.nextInt(13), Level1ChunkGenerator.FLOOR_Y + 1, z0 + 24 + random.nextInt(14));
				if (!level.isLoaded(at) || !free(level, at)) continue;
				if (spawn(level, who, at)) came++;
				break;
			}
		}
		if (came > 0) MOVED_IN.put(((long) dx << 32) ^ (dz & 0xffffffffL), now);
		return came;
	}

	/** Brings someone in by the north way once a player is about; true when there is nothing more to wait for. */
	private static boolean arrive(ServerLevel level, Newcomer newcomer) {
		int x0 = newcomer.dx() * Level1Layout.DISTRICT, z0 = newcomer.dz() * Level1Layout.DISTRICT;
		if (level.players().stream().noneMatch(p -> !p.isSpectator()
				&& Math.hypot(p.getX() - x0 - 32, p.getZ() - z0 - 32) <= NEAR)) return false;
		// The level may have been emptied and settled afresh meanwhile: never one too many.
		long present = level.getEntitiesOfClass(Person.class, new AABB(x0, Level1ChunkGenerator.FLOOR_Y, z0,
				x0 + Level1Layout.DISTRICT, Level1ChunkGenerator.FLOOR_Y + 4, z0 + Level1Layout.DISTRICT),
				p -> p.isAlive() && p.entityTags().contains(TAG) && p.getType() == People.type(newcomer.who())).size();
		Base base = Level1Layout.base(Level1ChunkGenerator.planSeed(level.getChunkSource().randomState()), newcomer.dx(), newcomer.dz());
		if (present >= people(base).stream().filter(newcomer.who()::equals).count()) return true;
		for (int lz = BasePlan.MIN_Z; lz < BasePlan.MIN_Z + 8; lz++) {
			for (int lx = 31; lx <= 33; lx++) {
				BlockPos at = new BlockPos(x0 + lx, Level1ChunkGenerator.FLOOR_Y + 1, z0 + lz);
				if (level.isLoaded(at) && free(level, at)) return spawn(level, newcomer.who(), at);
			}
		}
		return false;
	}

	private static boolean spawn(ServerLevel level, String who, BlockPos at) {
		boolean hostile = who.equals("justice");
		boolean blackMarket = who.equals("black_market");
		EntityType<? extends Mob> type = hostile ? EntityTypes.PILLAGER
				: People.type(blackMarket ? ShopRole.BLACK_MARKET.look() : who);
		Mob mob = type.create(level, EntitySpawnReason.EVENT);
		if (mob == null) return false;
		float yaw = level.getRandom().nextFloat() * 360;
		mob.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
		mob.setYBodyRot(yaw);
		mob.setYHeadRot(yaw);
		if (hostile) {
			mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.EVENT, null);
		} else {
			mob.setNoAi(true);
			// The Keep's own people lose this once their days begin (CampLife).
			mob.setInvulnerable(true);
		}
		// The Keep's medic is the camp's own, not one of Hippocrates-1's.
		String name = who.equals("medic") && inKeep(level, at) ? "keep_medic" : who;
		mob.setCustomName(blackMarket ? ShopRole.BLACK_MARKET.title() : Component.translatable("resident.noclip_backrooms." + name));
		mob.setCustomNameVisible(true);
		mob.setPersistenceRequired();
		level.addFreshEntity(mob);
		mob.addTag(TAG);
		if (blackMarket) mob.addTag(ShopRole.BLACK_MARKET.tag());
		return true;
	}

	private static List<String> people(Base base) {
		return switch (base) {
			case FIRST_LIGHT -> List.of("meg_patrol", "meg_patrol");
			case BLINK -> List.of("colonist", "wanderer");
			case TRADERS_KEEP -> List.of("trader", "trader", "black_market", "mechanic", "clerk", "medic");
			case HIPPOCRATES -> List.of("medic", "medic");
			case TOMS -> List.of("tom", "aiko");
			case SIGNUP -> List.of("speednoclipper", "speednoclipper", "black_market");
			case CORNUCOPIA -> List.of("justice", "justice", "justice");
			case NONE -> List.of();
		};
	}

	private static boolean free(ServerLevel level, BlockPos at) {
		return level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir()
				&& !level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty();
	}
}
