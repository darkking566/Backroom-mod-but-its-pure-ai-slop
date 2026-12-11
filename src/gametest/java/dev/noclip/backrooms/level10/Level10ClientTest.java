package dev.noclip.backrooms.level10;

import dev.noclip.backrooms.TestFilter;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.level10.Level10Layout.Column;
import net.minecraft.core.Direction;
import dev.noclip.backrooms.level10.Level10Layout.Cover;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Level 10 (docs/5-樓層/017-Level10-豐裕麥田.md): arriving on a long road; what the field, a lake, a barn and the
 * family's barn look like; the world matches the plan; the worms under the field; each way out; the small events and
 * the weather. Sections: field, barns, worms, exits, events.
 */
public final class Level10ClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runOnServer(s -> {
				if (!LevelExits.isOpen("10")) throw new IllegalStateException("Exit key 10 is not open");
				player(s).setInvulnerable(true);
				player(s).setGameMode(GameType.CREATIVE);
			});
			go(context, game, "10", s -> Level10.is(player(s).level()));
			server.runOnServer(Level10ClientTest::expectRoad);
			shoot(context, game, "l10_b02_arrival");
			if (TestFilter.section("field")) field(context, game);
			if (TestFilter.section("barns")) barns(context, game);
			if (TestFilter.section("worms")) worms(context, game);
			if (TestFilter.section("exits")) exits(context, game);
			if (TestFilter.section("events")) events(context, game);

			server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
			server.runOnServer(s -> LevelExits.fallInto(player(s), "0"));
			server.waitFor(s -> Level10.active(s) == null, 600);
		}
	}

	/** B02: the arrival stands on a long road's grass strip, facing along it, on solid ground, the world as planned. */
	private static void expectRoad(MinecraftServer s) {
		ServerPlayer p = player(s);
		ServerLevel level = (ServerLevel) p.level();
		long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
		Column c = Level10Layout.column(seed, p.getBlockX(), p.getBlockZ());
		if (c.cover() != Cover.MEDIAN || c.road() == null) throw new IllegalStateException("Arrived off a long road: " + c);
		if (!level.noCollision(p) || level.noCollision(p, p.getBoundingBox().move(0, -0.2, 0))) {
			throw new IllegalStateException("Arrival not standing on ground at " + p.position());
		}
		matchesPlan(level, seed, p.blockPosition(), 24);
	}

	/** Every block of a square around a point is what the plan placed (nothing has touched it yet). */
	static void matchesPlan(ServerLevel level, long seed, BlockPos at, int half) {
		for (int x = at.getX() - half; x <= at.getX() + half; x += 3) {
			for (int z = at.getZ() - half; z <= at.getZ() + half; z += 3) {
				Column c = Level10Layout.column(seed, x, z);
				for (int y = c.ground() - 3; y <= c.ground() + 8; y++) {
					BlockState want = Level10ChunkGenerator.placed(Level10ChunkGenerator.blockAt(seed, c, y));
					BlockState got = level.getBlockState(new BlockPos(x, y, z));
					if (got.getBlock() != want.getBlock()) {
						throw new IllegalStateException("At " + x + "," + y + "," + z + " the world has " + got + ", the plan " + want);
					}
				}
			}
		}
	}

	/** B04: views over the field: the wheat, a hedgerow, a lake, canola. */
	private static void field(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo((ServerLevel) p.level(), p.getX(), p.getY() + 6, p.getZ() - 10, Set.of(), 0, 12, true);
		});
		shoot(context, game, "l10_b04_field");
		for (Cover want : new Cover[] {Cover.WATER, Cover.CANOLA, Cover.HEDGE}) {
			int[] at = new int[3];
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				ServerLevel level = (ServerLevel) p.level();
				long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
				int[] f = find(seed, p.getBlockX(), p.getBlockZ(), want);
				if (f == null) throw new IllegalStateException("No " + want + " within reach of " + p.position());
				// stand back from it on dry ground, looking at it (a hedge may run along the first way looked)
				float yaw = 0;
				search:
				for (Direction back : new Direction[] {Direction.NORTH, Direction.WEST, Direction.SOUTH, Direction.EAST}) {
					for (int r = 10; r < 40; r++) {
						int x = f[0] + back.getStepX() * r, z = f[1] + back.getStepZ() * r;
						Column c = Level10Layout.column(seed, x, z);
						if (c.water() == Level10Layout.NO_LAKE && c.cover() != Cover.HEDGE && c.cover() != Cover.BUILDING) {
							at[0] = x;
							at[1] = c.ground() + 3;
							at[2] = z;
							yaw = back.getOpposite().toYRot();
							break search;
						}
					}
				}
				if (at[1] == 0) throw new IllegalStateException("No dry ground to look at the " + want + " at " + f[0] + "," + f[1] + " from");
				level.getChunk(new BlockPos(at[0], at[1], at[2]));
				p.teleportTo(level, at[0] + 0.5, at[1], at[2] + 0.5, Set.of(), yaw, 15, true);
			});
			shoot(context, game, "l10_b04_" + want.name().toLowerCase());
		}
	}

	/** B06: a barn from outside and from in; an M.E.G. barn; the family's barn. */
	private static void barns(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		for (Level10Buildings.Variant variant : Level10Buildings.Variant.values()) {
			for (Level10Buildings.Kind kind : variant == Level10Buildings.Variant.PLAIN ? Level10Buildings.Kind.values()
					: new Level10Buildings.Kind[] {Level10Buildings.Kind.BARN}) {
				Level10Buildings.Building[] found = new Level10Buildings.Building[1];
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel level = (ServerLevel) p.level();
					long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
					found[0] = building(seed, p.getBlockX(), p.getBlockZ(), kind, variant);
					if (found[0] == null) throw new IllegalStateException("No " + variant + " " + kind + " near " + p.position());
					Level10Buildings.Building b = found[0];
					int[] out = b.world(b.kind().w / 2, -12);
					level.getChunk(new BlockPos(out[0], b.pad(), out[1]));
					p.teleportTo(level, out[0] + 0.5, b.pad() + 4, out[1] + 0.5, Set.of(), b.in().toYRot(), 10, true);
				});
				String name = "l10_b06_" + variant.name().toLowerCase() + "_" + kind.name().toLowerCase();
				shoot(context, game, name + "_outside");
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel level = (ServerLevel) p.level();
					Level10Buildings.Building b = found[0];
					int[] in = b.world(b.kind().w / 2, 2);
					p.teleportTo(level, in[0] + 0.5, b.pad() + 1, in[1] + 0.5, Set.of(), b.in().toYRot(), 5, true);
					long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
					matchesPlan(level, seed, p.blockPosition(), 9);
				});
				shoot(context, game, name + "_inside");
				if (variant != Level10Buildings.Variant.PLAIN) papers(context, game, found[0]);
			}
		}
	}

	/** B10: the papers in a M.E.G. barn (the notice, the lab slip) or the family's (the diary) are written, and read. */
	private static void papers(ClientGameTestContext context, TestSingleplayerContext game, Level10Buildings.Building b) {
		var server = game.getServer();
		boolean meg = b.variant() == Level10Buildings.Variant.MEG;
		context.waitTicks(40);
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			var words = level.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class,
					new net.minecraft.world.phys.AABB(b.minX(), b.pad(), b.minZ(), b.maxX() + 1, b.pad() + 8, b.maxZ() + 1),
					e -> e.entityTags().contains(dev.noclip.backrooms.core.ExitSigns.TAG));
			if (words.size() < (meg ? 2 : 1)) throw new IllegalStateException(words.size() + " papers in the " + b.variant() + " barn at " + b.minX() + "," + b.minZ());
			int[] stand = meg ? b.world(Level10Buildings.NOTICE_AT[0], Level10Buildings.NOTICE_AT[2] + 3)
					: b.world(Level10Buildings.DIARY_AT[0], Level10Buildings.DIARY_AT[2] - 2);
			player(s).teleportTo(level, stand[0] + 0.5, b.pad() + 1, stand[1] + 0.5, Set.of(), meg ? b.facing().toYRot() : b.in().toYRot(),
					meg ? -15 : 55, true);
		});
		shoot(context, game, meg ? "l10_b10_meg_notice" : "l10_b10_diary");
	}

	/** B08: digging two under the field wakes nothing, the third does; the worms bite; ten seconds on the hole is filled. */
	private static void worms(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		int[] hole = new int[3];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			p.setGameMode(GameType.SURVIVAL);
			long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
			int[] f = find(seed, p.getBlockX() + 12, p.getBlockZ() + 12, Cover.WHEAT);
			Column c = Level10Layout.column(seed, f[0], f[1]);
			hole[0] = f[0];
			hole[1] = c.ground();
			hole[2] = f[1];
			level.getChunk(new BlockPos(f[0], c.ground(), f[1]));
			p.teleportTo(level, f[0] + 3.5, c.ground() + 1, f[1] + 0.5, Set.of(), 90, 35, true);
			for (int dy = 0; dy <= 1; dy++) {
				p.gameMode.destroyBlock(new BlockPos(f[0], c.ground() + 1 - dy, f[1]));
				p.gameMode.destroyBlock(new BlockPos(f[0], c.ground() - dy, f[1]));
			}
			if (!worms(level, f).isEmpty()) throw new IllegalStateException("Worms came out of a hole only two deep at " + f[0] + "," + f[1]);
			p.gameMode.destroyBlock(new BlockPos(f[0], c.ground() - Level10Worms.DEEP, f[1]));
			int n = worms(level, f).size();
			if (n < Level10Worms.MIN || n > Level10Worms.MAX) throw new IllegalStateException(n + " worms came out of a deep hole");
		});
		context.waitTicks(30);
		shoot(context, game, "l10_b08_worms");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo((ServerLevel) p.level(), hole[0] + 0.5, hole[1] + 1, hole[2] + 0.5, Set.of(), 90, 35, true);
		});
		context.waitTicks(60);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo((ServerLevel) p.level(), hole[0] + 8.5, hole[1] + 1, hole[2] + 0.5, Set.of(), 90, 35, true);
		});
		server.waitFor(s -> worms((ServerLevel) player(s).level(), new int[] {hole[0], hole[2]}).isEmpty(), Level10Worms.REFILL + 100);
		server.waitFor(s -> ((ServerLevel) player(s).level()).getBlockState(new BlockPos(hole[0], hole[1] - Level10Worms.DEEP, hole[2]))
				.is(Level10Blocks.WORM_SOIL), 200);
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			if (!level.getBlockState(new BlockPos(hole[0], hole[1], hole[2])).is(Level10Blocks.SOIL)) {
				throw new IllegalStateException("The worms' hole was not filled to the top at " + hole[0] + "," + hole[1] + "," + hole[2]);
			}
			player(s).setGameMode(GameType.CREATIVE);
		});
	}

	private static java.util.List<dev.noclip.backrooms.monsters.fieldworm.FieldWorm> worms(ServerLevel level, int[] at) {
		return level.getEntitiesOfClass(dev.noclip.backrooms.monsters.fieldworm.FieldWorm.class,
				new net.minecraft.world.phys.AABB(at[0] - 8, 0, at[at.length - 1] - 8, at[0] + 9, 160, at[at.length - 1] + 9));
	}

	private static final java.util.Set<String> USED = java.util.concurrent.ConcurrentHashMap.newKeySet();
	private static boolean listening;

	/** B09: the long road's end (11), the canola (184), the lake's bottom (a water level), the quiet door (5), the words. */
	private static void exits(ClientGameTestContext context, TestSingleplayerContext game) {
		if (!listening) {
			listening = true;
			LevelExits.onUse((player, level) -> USED.add(level));
		}
		var server = game.getServer();
		// the words by the road's mouth, where the arrival stands
		server.runOnServer(s -> LevelExits.use(player(s), "10"));
		game.getConnection().waitForChunksRender();
		context.waitTicks(40);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			var hints = p.level().getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, p.getBoundingBox().inflate(12),
					e -> e.entityTags().contains(dev.noclip.backrooms.core.ExitSigns.TAG));
			if (hints.isEmpty()) throw new IllegalStateException("No words by the long road's mouth at " + p.position());
			p.setGameMode(GameType.SURVIVAL);
		});
		shoot(context, game, "l10_b09_road_mouth");

		// the road's end: a walk already most of the way, the last steps taken on foot
		USED.clear();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
			Level10Layout.Road road = Level10Exits.roadNear(seed, p.getX(), p.getBlockZ());
			if (road == null) throw new IllegalStateException("The arrival is not by a long road");
			int z = road.start() + road.length(), x = Level10Layout.trackXAt(seed, road.line(), z);
			Level10Exits.setRoadWalk(p, new dev.noclip.backrooms.core.RoadWalk.Walk(road.key(), road.length() * 0.4, road.length() - 6, 0));
			level.getChunk(new BlockPos(x, 64, z));
			p.teleportTo(level, x + 0.5, Level10ChunkGenerator.groundAt(seed, x, z) + 1, z + 0.5, Set.of(), 0, 10, true);
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(40);
		shoot(context, game, "l10_b09_road_end");
		context.waitTicks(50);
		expectUsed(server, "11");

		// standing in the canola
		USED.clear();
		server.runOnServer(s -> standIn(s, Cover.CANOLA));
		context.waitTicks(20 * (Level10Exits.CANOLA_SECONDS + 2));
		expectUsed(server, "184");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
			int pi = Level10Layout.plotX(seed, p.getBlockX(), p.getBlockZ()), pj = Level10Layout.plotZ(seed, p.getBlockX(), p.getBlockZ());
			int[] post = Level10Layout.canolaPost(Level10Layout.canola(seed, pi, pj));
			p.teleportTo(level, post[0] + 4.5, Level10ChunkGenerator.groundAt(seed, post[0] + 4, post[1]) + 1, post[1] + 0.5, Set.of(), 90, 20, true);
		});
		shoot(context, game, "l10_b09_canola_post");

		// the bottom of a lake's deep middle
		USED.clear();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
			int[] deep = null;
			for (int r = 0; r < 900 && deep == null; r += 3) {
				for (int k = 0; k < 24 && deep == null; k++) {
					int x = p.getBlockX() + (int) (Math.cos(k * Math.PI / 12) * r), z = p.getBlockZ() + (int) (Math.sin(k * Math.PI / 12) * r);
					Column c = Level10Layout.column(seed, x, z);
					if (c.water() != Level10Layout.NO_LAKE && c.water() - c.ground() >= Level10Exits.LAKE_CORE) deep = new int[] {x, c.ground(), z};
				}
			}
			if (deep == null) throw new IllegalStateException("No deep lake near " + p.position());
			level.getChunk(new BlockPos(deep[0], deep[1], deep[2]));
			p.teleportTo(level, deep[0] + 0.5, deep[1] + 1, deep[2] + 0.5, Set.of(), 0, 10, true);
		});
		context.waitTicks(20 * (Level10Exits.LAKE_SECONDS + 2));
		expectUsed(server, Level10Exits.WATER_LEVELS.getFirst());
		if (!server.computeOnServer(s -> Level10.is(player(s).level()))) go(context, game, "10", s -> Level10.is(player(s).level()));

		// the farmhouse's quiet door
		USED.clear();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
			Level10Buildings.Building b = building(seed, p.getBlockX(), p.getBlockZ(), Level10Buildings.Kind.FARMHOUSE, Level10Buildings.Variant.PLAIN);
			if (b == null) throw new IllegalStateException("No farmhouse near " + p.position());
			int[] q = Level10Buildings.QUIET_AT, w = b.world(q[0], q[2]);
			BlockPos door = new BlockPos(w[0], b.pad() + q[1], w[1]);
			level.getChunk(door);
			BlockState state = level.getBlockState(door);
			if (!state.is(Level10Blocks.QUIET_DOOR)) throw new IllegalStateException("No quiet door at " + door + ": " + state);
			int[] front = b.world(q[0], q[2] - 3);
			p.teleportTo(level, front[0] + 0.5, b.pad() + 1, front[1] + 0.5, Set.of(), b.in().toYRot(), -18, true);
		});
		context.waitTicks(40);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			var words = p.level().getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, p.getBoundingBox().inflate(5),
					e -> e.entityTags().contains(dev.noclip.backrooms.core.ExitSigns.TAG));
			if (words.isEmpty()) throw new IllegalStateException("No words by the quiet door near " + p.position());
		});
		shoot(context, game, "l10_b09_quiet_door");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
			Level10Buildings.Building b = building(seed, p.getBlockX(), p.getBlockZ(), Level10Buildings.Kind.FARMHOUSE, Level10Buildings.Variant.PLAIN);
			int[] q = Level10Buildings.QUIET_AT, w = b.world(q[0], q[2]);
			BlockPos door = new BlockPos(w[0], b.pad() + q[1], w[1]);
			level.getBlockState(door).useWithoutItem(level, p, new net.minecraft.world.phys.BlockHitResult(
					net.minecraft.world.phys.Vec3.atCenterOf(door), b.facing(), door, false));
		});
		context.waitTicks(10);
		expectUsed(server, "5");
		if (!server.computeOnServer(s -> Level10.is(player(s).level()))) go(context, game, "10", s -> Level10.is(player(s).level()));
		server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
	}

	private static void standIn(MinecraftServer s, Cover cover) {
		ServerPlayer p = player(s);
		ServerLevel level = (ServerLevel) p.level();
		long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
		int[] f = find(seed, p.getBlockX(), p.getBlockZ(), cover);
		if (f == null) throw new IllegalStateException("No " + cover + " near " + p.position());
		level.getChunk(new BlockPos(f[0], 64, f[1]));
		p.teleportTo(level, f[0] + 0.5, Level10ChunkGenerator.groundAt(seed, f[0], f[1]) + 1, f[1] + 0.5, Set.of(), 0, 10, true);
	}

	private static void expectUsed(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, String exit) {
		if (!USED.contains(exit)) {
			throw new IllegalStateException("Exit " + exit + " was not tried; tried " + USED + "; at "
					+ server.computeOnServer(s -> player(s).position() + " in " + player(s).level().dimension().identifier()));
		}
	}

	/** B11: every small happening fits where it should and leaves its trace; the rain and the fog seen. */
	private static void events(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runOnServer(s -> {
			// back on the arrival road, looking along it: the fresh ruts behind
			LevelExits.use(player(s), "10");
		});
		server.waitFor(s -> Level10.is(player(s).level()), 200);
		game.getConnection().waitForChunksRender();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			// where the arrival lands depends on where the player came from; stand on the track itself, looking along it
			long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
			Level10Layout.Road road = Level10Layout.nearestRoad(seed, p.getBlockX(), p.getBlockZ());
			int z = road.start() + 40, x = Level10Layout.trackXAt(seed, road.line(), z);
			level.getChunk(new BlockPos(x, 0, z));
			int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			p.teleportTo(level, x + 0.5, y, z + 0.5, Set.of(), 0, 10, true);
			for (Level10Micro.Kind kind : new Level10Micro.Kind[] {Level10Micro.Kind.RUTS, Level10Micro.Kind.WIND, Level10Micro.Kind.TRACTOR,
					Level10Micro.Kind.BARK, Level10Micro.Kind.RAIN, Level10Micro.Kind.FOG}) {
				if (!Level10Micro.happen(level, p, kind)) throw new IllegalStateException("Happening " + kind + " did not fit at " + p.position());
			}
			if (Level10Micro.sky(level) != (Level10Micro.RAIN | Level10Micro.FOG)) throw new IllegalStateException("No rain and fog after starting them");
			p.setYRot(180);
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(100);
		if (!context.computeOnClient(c -> Level10Client.weatherShowing())) throw new IllegalStateException("The client shows no rain or fog");
		context.takeScreenshot("l10_b11_rain_fog_ruts");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
			Level10Buildings.Building b = building(seed, p.getBlockX(), p.getBlockZ(), Level10Buildings.Kind.BARN, Level10Buildings.Variant.PLAIN);
			int[] stand = b.world(Level10Buildings.Kind.BARN.w / 2, -20);
			level.getChunk(new BlockPos(stand[0], b.pad(), stand[1]));
			int[] door = b.world(Level10Buildings.Kind.BARN.w / 2, -1);
			BlockPos step = new BlockPos(door[0], b.pad() + 1, door[1]);
			level.getChunk(step);
			p.teleportTo(level, stand[0] + 0.5, b.pad() + 2, stand[1] + 0.5, Set.of(), b.in().toYRot(), 15, true);
			if (!Level10Micro.happen(level, p, Level10Micro.Kind.DOORSTEP)) throw new IllegalStateException("No doorstep wheat by the barn at "
					+ p.position() + ": step " + step + " is " + level.getBlockState(step) + ", above " + level.getBlockState(step.above())
					+ ", " + Math.sqrt(step.distToCenterSqr(p.position())) + " away");
		});
		shoot(context, game, "l10_b11_doorstep");
	}

	static Level10Buildings.@org.jspecify.annotations.Nullable Building building(long seed, int x, int z, Level10Buildings.Kind kind,
			Level10Buildings.Variant variant) {
		int pi0 = Level10Layout.plotX(seed, x, z), pj0 = Level10Layout.plotZ(seed, x, z);
		Level10Buildings.Building best = null;
		double bestD = Double.MAX_VALUE;
		for (int pi = pi0 - 30; pi <= pi0 + 30; pi++) {
			for (int pj = pj0 - 30; pj <= pj0 + 30; pj++) {
				Level10Buildings.Building b = Level10Buildings.of(seed, pi, pj);
				if (b == null || b.kind() != kind || b.variant() != variant) continue;
				double d = Math.hypot(b.minX() - x, b.minZ() - z);
				if (d < bestD) {
					bestD = d;
					best = b;
				}
			}
		}
		return best;
	}

	static int @org.jspecify.annotations.Nullable [] find(long seed, int x0, int z0, Cover want) {
		for (int r = 0; r < 700; r += 2) {
			for (int dx = -r; dx <= r; dx += 2) {
				for (int dz = -r; dz <= r; dz += 2) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					if (Level10Layout.column(seed, x0 + dx, z0 + dz).cover() == want) return new int[] {x0 + dx, z0 + dz};
				}
			}
		}
		return null;
	}

	static void go(ClientGameTestContext context, TestSingleplayerContext game, String key,
			java.util.function.Predicate<MinecraftServer> arrived) {
		game.getServer().runOnServer(s -> LevelExits.use(player(s), key));
		game.getServer().waitFor(arrived, 200);
		game.getConnection().waitForChunksRender();
		context.waitTicks(10);
	}

	static void shoot(ClientGameTestContext context, TestSingleplayerContext game, String name) {
		game.getConnection().waitForChunksRender();
		context.waitTicks(6);
		game.getServer().runCommand("effect give @a minecraft:night_vision 10 0 true");
		context.waitTicks(6);
		context.takeScreenshot(name + "_lit_audit");
		game.getServer().runCommand("effect clear @a minecraft:night_vision");
		context.waitTicks(6);
		context.takeScreenshot(name + "_play");
	}

	static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
