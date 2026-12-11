package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The hunters (四.8): a squad of two or three from the anti-entity groups passing along a main street. Now and then one
 * comes along the road's edge toward a player out on a street, says where the danger is (or where a roof is), walks on and is
 * gone; fewer come than used to (Fandom), so it is rare.
 * <p>shortcut: one squad in the level at a time, in memory; no following them anywhere, no hiring (Growth Track).
 */
final class Level9Hunters {
	static final String TAG = "noclip_backrooms_l9_hunter";
	/** The chance each minute that a squad comes down the street a player is out on (about once in a quarter hour). */
	static final double CHANCE = 1.0 / 15;
	/** They come from this far behind along the street and go as far past; and give up after three minutes. */
	static final int SPAN = 40, LIFE = 3 * 60 * 20;
	/** They keep to the road's edge: the sidewalk's outer row has the lamp posts in it (Level9Streets.LAMP_ROW). */
	static final int ROW = 3;
	private static final String[] LOOKS = {"uec", "argos", "speednoclipper"};

	private static final class Squad {
		final List<UUID> who = new ArrayList<>();
		Vec3 to;
		long until;
		boolean spoke;
	}

	private static final Map<ServerLevel, Squad> SQUADS = ServerState.track(new WeakHashMap<>());

	private Level9Hunters() {
	}

	static void register() {
		PlayerTicks.register(Level9Hunters::tick);
	}

	private static void tick(ServerPlayer player) {
		ServerLevel level = player.level();
		if (!Level9.is(level) || level.players().getFirst() != player) return;
		Squad squad = SQUADS.get(level);
		if (squad != null) {
			walk(level, squad);
			return;
		}
		if (level.getGameTime() % 1200 != 0) return;
		for (ServerPlayer p : level.players()) {
			if (!p.isSpectator() && level.getRandom().nextDouble() < CHANCE && start(level, p)) return;
		}
	}

	/** Sends a squad along the road's edge toward a player out on a street; false where there is no street to come down. */
	static boolean start(ServerLevel level, ServerPlayer player) {
		long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
		var s = Level9Layout.street(seed, player.getBlockX(), player.getBlockZ());
		if (s == null || Level9Layout.band(s) != Level9Layout.Band.ROAD && Level9Layout.band(s) != Level9Layout.Band.SIDEWALK
				|| Level9Camp.place(level, player.blockPosition()) != null) return false;
		int dir = level.getRandom().nextBoolean() ? 1 : -1, along = (int) s.along();
		int[] to = s.world(ROW, along + dir * SPAN);
		Squad squad = new Squad();
		squad.to = new Vec3(to[0] + 0.5, 0, to[1] + 0.5);
		squad.until = level.getGameTime() + LIFE;
		int n = 2 + level.getRandom().nextInt(2);
		for (int k = 0; k < n; k++) {
			int[] at = s.world(ROW, along - dir * (SPAN + 2 * k));
			level.getChunk(new BlockPos(at[0], 0, at[1]));
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at[0], at[1]);
			Person p = People.type(LOOKS[k]).create(level, EntitySpawnReason.EVENT);
			if (p == null) continue;
			p.snapTo(at[0] + 0.5, y, at[1] + 0.5, 0, 0);
			p.setNoAi(true);
			p.setCustomName(Component.translatable("resident.noclip_backrooms.l9_hunter"));
			level.addFreshEntity(p);
			p.addTag(TAG);
			squad.who.add(p.getUUID());
		}
		if (squad.who.isEmpty()) return false;
		SQUADS.put(level, squad);
		return true;
	}

	private static void walk(ServerLevel level, Squad squad) {
		Person lead = null;
		boolean going = false;
		for (UUID id : squad.who) {
			if (!(level.getEntity(id) instanceof Person p) || !p.isAlive()) continue;
			if (lead == null) lead = p;
			Vec3 gap = new Vec3(squad.to.x - p.getX(), 0, squad.to.z - p.getZ());
			if (gap.horizontalDistance() < 0.5) continue;
			going = true;
			Camps.face(p, squad.to.add(0, p.getEyeY(), 0));
			Vec3 step = gap.normalize().scale(0.1);
			p.move(MoverType.SELF, new Vec3(step.x, -0.1, step.z));
			// a kerb, a fountain's basin, a parked thing: they climb over rather than stand against it
			if (p.horizontalCollision) p.setPos(p.getX(), p.getY() + 0.6, p.getZ());
		}
		ServerPlayer near = lead == null ? null : level.getNearestPlayer(lead, 96) instanceof ServerPlayer p ? p : null;
		if (lead == null || !going || near == null || level.getGameTime() > squad.until) {
			for (UUID id : squad.who) if (level.getEntity(id) instanceof Person p) p.discard();
			SQUADS.remove(level);
			return;
		}
		if (!squad.spoke && near.distanceTo(lead) < 8) {
			squad.spoke = true;
			Component line = Component.translatable("message.noclip_backrooms.l9.said", lead.getDisplayName(),
					hint(level, lead.blockPosition())).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
			for (ServerPlayer p : level.players()) if (p.distanceTo(lead) < 16) p.sendSystemMessage(line);
		}
	}

	/** What a hunter tells you in passing: keep out of the trees, keep to the lights, or which way Site 9.3 is. */
	private static Component hint(ServerLevel level, BlockPos at) {
		int pick = level.getRandom().nextInt(3);
		if (pick < 2) return Component.translatable("message.noclip_backrooms.l9.hunter." + pick);
		long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
		var site = Level9Places.nearest(seed, at.getX(), at.getZ(), Level9Places.Kind.S93);
		if (site == null) return Component.translatable("message.noclip_backrooms.l9.hunter.0");
		BlockPos there = Level9Camp.middle(level, site);
		double angle = Math.toDegrees(Math.atan2(there.getX() - at.getX(), at.getZ() - there.getZ()));
		String[] ways = {"north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"};
		String way = ways[(int) Math.floorMod(Math.round(angle / 45), 8)];
		return Component.translatable("message.noclip_backrooms.l9.hunter.site", Component.translatable("message.noclip_backrooms.l9.way." + way));
	}

	/** The squad in the level now, for tests: who, and whether they have spoken. */
	static @Nullable List<UUID> squad(ServerLevel level) {
		Squad s = SQUADS.get(level);
		return s == null ? null : s.who;
	}

	static boolean spoke(ServerLevel level) {
		Squad s = SQUADS.get(level);
		return s != null && s.spoke;
	}
}
