package dev.noclip.backrooms.level9;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import dev.noclip.backrooms.TestFilter;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.level7.Level7;
import dev.noclip.backrooms.level8.Level8;
import dev.noclip.backrooms.level9.Level9Layout.Band;
import dev.noclip.backrooms.level9.Level9Layout.Landing;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * Level 9 B02: the three exits already leading to "9" each land somewhere of their own (Level 7's ring door on a porch,
 * Level 8's crack on a street, Level 8's road end at a cave mouth in the woods); leaving deletes the empty level.
 */
public final class Level9ClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runOnServer(s -> {
				if (!LevelExits.isOpen("9")) throw new IllegalStateException("Exit key 9 is not open");
				player(s).setInvulnerable(true);
				player(s).setGameMode(GameType.CREATIVE);
			});

			// Level 7's ring door -> a porch.
			go(context, game, "7", s -> Level7.is(player(s).level()));
			go(context, game, "9", s -> Level9.is(player(s).level()));
			server.runOnServer(s -> expect(s, Landing.PORCH, Band.LOTS));
			shoot(context, game, "l9_b02_porch");

			String only = System.getenv("NOCLIP_ONLY");
			boolean all = only == null || only.isBlank();
			if (!all) {
				if (TestFilter.section("upgrade_p1")) {
					b07(context, game);
					upgradeP1(context, game);
				}
				if (TestFilter.section("upgrade_p2")) {
					upgradeP2(context, game);
					b12(context, game);
					b15b(context, game);
				}
				if (TestFilter.section("upgrade_p3")) {
					upgradeP3(context, game);
				}
				if (TestFilter.section("upgrade_p4")) {
					upgradeP4(context, game);
				}
				server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
				go(context, game, "8", s -> Level8.is(player(s).level()));
				server.waitFor(s -> Level9.active(s) == null, 400);
				return;
			}

			// Level 8's crack: stood on its suspicious gravel -> a street.
			go(context, game, "8", s -> Level8.is(player(s).level()));
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.level().setBlockAndUpdate(p.blockPosition().below(), Blocks.SUSPICIOUS_GRAVEL.defaultBlockState());
			});
			go(context, game, "9", s -> Level9.is(player(s).level()));
			server.runOnServer(s -> expect(s, Landing.STREET, Band.ROAD));
			shoot(context, game, "l9_b02_street");
			lamps(context, game);
			b05(context, game);
			b07(context, game);
			b08(context, game);
			b09(context, game);
			b11(context, game);
			b12(context, game);
			b13(context, game);
			b14(context, game);
			if (TestFilter.section("upgrade_p1")) upgradeP1(context, game);
			if (TestFilter.section("upgrade_p2")) upgradeP2(context, game);
			if (TestFilter.section("upgrade_p3")) upgradeP3(context, game);
			if (TestFilter.section("upgrade_p4")) upgradeP4(context, game);
			b15(context, game);
			b15b(context, game);
			b16(context, game);
			b17(context, game);
			b10(context, game);

			// Level 8's road end (plain cave floor) -> a cave mouth in the forest.
			go(context, game, "8", s -> Level8.is(player(s).level()));
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.level().setBlockAndUpdate(p.blockPosition().below(), Blocks.STONE.defaultBlockState());
			});
			go(context, game, "9", s -> Level9.is(player(s).level()));
			server.runOnServer(s -> expect(s, Landing.CAVE, Band.FOREST));
			shoot(context, game, "l9_b02_cave");

			// Back out; the empty Level 9 is deleted after its idle time.
			server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
			go(context, game, "8", s -> Level8.is(player(s).level()));
			server.waitFor(s -> Level9.active(s) == null, 400);
		}
	}

	/**
	 * B03/B04: the nearest steady lamp up the street is a lit sodium lamp throwing light on the road; the zone reaches the
	 * client; a minute outside in survival chills.
	 */
	private static void lamps(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		BlockPos[] head = new BlockPos[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
			for (int r = 0; r < 200 && head[0] == null; r++) {
				for (int dx = -r; dx <= r && head[0] == null; dx++) {
					for (int dz = -r; dz <= r && head[0] == null; dz++) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
						var c = Level9ChunkGenerator.column(seed, p.getBlockX() + dx, p.getBlockZ() + dz);
						if (Level9Streets.lampAt(c) && Level9Streets.mode(seed, c.x(), c.z()) == Level9Streets.LampMode.STEADY) {
							head[0] = new BlockPos(c.x(), c.ground() + Level9Streets.POST + 1, c.z());
						}
					}
				}
			}
			if (head[0] == null) throw new IllegalStateException("No steady lamp near " + p.position());
			level.getChunk(head[0]);
			var state = level.getBlockState(head[0]);
			if (!state.is(Level9Blocks.SODIUM_LAMP) || !state.getValue(Level9LampBlock.LIT)) {
				throw new IllegalStateException("Expected a lit sodium lamp at " + head[0] + ", found " + state);
			}
			var facing = state.getValue(Level9LampBlock.FACING);
			BlockPos road = head[0].relative(facing, 2).below(Level9Streets.POST);
			p.teleportTo(level, road.getX() + 0.5 + facing.getStepX() * 6, road.getY(), road.getZ() + 0.5 + facing.getStepZ() * 6,
					java.util.Set.of(), facing.getOpposite().toYRot(), -10, true);
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(40);
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			BlockPos below = head[0].below(Level9Streets.POST);
			int light = level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, below.relative(level.getBlockState(head[0]).getValue(Level9LampBlock.FACING)));
			if (light < 8) throw new IllegalStateException("The lamp at " + head[0] + " lights the ground under it only to " + light);
		});
		shoot(context, game, "l9_b03_lamp");
		int zone = context.computeOnClient(c -> c.player.getAttachedOrElse(Level9Events.ZONE, -1));
		if (zone != 0) throw new IllegalStateException("The street's zone did not reach the client: " + zone);
		server.runOnServer(s -> {
			player(s).setGameMode(GameType.SURVIVAL);
			dev.noclip.backrooms.core.Cold.set(player(s), 0);
		});
		context.waitTicks(100);
		server.runOnServer(s -> {
			double cold = dev.noclip.backrooms.core.Cold.get(player(s));
			player(s).setGameMode(GameType.CREATIVE);
			if (cold <= 0.1) throw new IllegalStateException("Five seconds outside did not chill: " + cold);
		});
	}

	/** B05: a roundabout seen from its ring road, then the forest's edge from the back band. */
	private static void b05(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		net.minecraft.world.phys.Vec3[] home = new net.minecraft.world.phys.Vec3[1];
		server.runOnServer(s -> home[0] = player(s).position());
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
			int i0 = Math.round(p.getBlockX() / (float) Level9Layout.CELL), j0 = Math.round(p.getBlockZ() / (float) Level9Layout.CELL);
			for (int r = 0; r < 30; r++) {
				for (int di = -r; di <= r; di++) {
					for (int dj = -r; dj <= r; dj++) {
						if (Math.max(Math.abs(di), Math.abs(dj)) != r) continue;
						int i = i0 + di, j = j0 + dj;
						if (Level9Streets.crossing(seed, i, j) != Level9Streets.Crossing.ROUNDABOUT || !Level9Streets.fountain(seed, i, j)) continue;
						int x = i * Level9Layout.CELL + 14, z = j * Level9Layout.CELL + 3;
						p.teleportTo(level, x + 0.5, Level9Layout.standOn(seed, x, z) + 1, z + 0.5, java.util.Set.of(), 70, 15, true);
						return;
					}
				}
			}
			throw new IllegalStateException("No fountain roundabout near " + p.position());
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(40);
		shoot(context, game, "l9_b05_roundabout");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
			int[] at = null;
			for (int r = 0; r < 4000 && at == null; r += 16) {
				for (int k = 0; k < 16 && at == null; k++) {
					double ang = k * Math.PI / 8;
					int x = p.getBlockX() + (int) (r * Math.cos(ang)), z = p.getBlockZ() + (int) (r * Math.sin(ang));
					var c = Level9ChunkGenerator.column(seed, x, z);
					if (c.band() == Band.FOREST && c.water() == Level9Layout.NO_LAKE && c.street() != null && c.street().d() > 160) at = new int[] {x, z};
				}
			}
			if (at == null) throw new IllegalStateException("No forest near " + p.position());
			int trees = 0, land = 0;
			for (int dx = -12; dx <= 12; dx++) {
				for (int dz = -12; dz <= 12; dz++) {
					var c = Level9ChunkGenerator.column(seed, at[0] + dx, at[1] + dz);
					// lakes have no trees: the density is over dry ground
					if (c.water() == Level9Layout.NO_LAKE) land++;
					for (var t : c.trees()) if (t.x() == c.x() && t.z() == c.z() && !t.dead()) trees++;
				}
			}
			if (trees < 8.0 * land / 625 - 0.5) throw new IllegalStateException("A thin forest at " + at[0] + "," + at[1] + ": " + trees
					+ " trees on " + land + " dry columns of 25x25");
			level.getChunk(at[0] >> 4, at[1] >> 4);
			p.teleportTo(level, at[0] + 0.5, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at[0], at[1]) + 0.1,
					at[1] + 0.5, java.util.Set.of(), 30, 0, true);
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(40);
		shoot(context, game, "l9_b05_forest");
		server.runOnServer(s -> player(s).teleportTo((ServerLevel) player(s).level(), home[0].x, home[0].y, home[0].z, java.util.Set.of(), 0, 0, true));
		game.getConnection().waitForChunksRender();
	}

	/** B07: a furnished house — its porch from the walk, the lock picked by holding use, the living room inside. */
	private static void b07(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		net.minecraft.world.phys.Vec3[] home = new net.minecraft.world.phys.Vec3[1];
		BlockPos[] door = new BlockPos[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			home[0] = p.position();
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
			for (int k = 0; k < 400 && door[0] == null; k++) {
				int[] seg = Level9Layout.nearestSegment(seed, p.getBlockX() + (k % 20) * 160 - 1600, p.getBlockZ() + (k / 20) * 160 - 1600);
				for (int side = -1; side <= 1 && door[0] == null; side += 2) {
					var street = new Level9Layout.Street(seg[0] == 1, seg[1], seg[2], 0, side, 0, true);
					for (int lot = 0; lot < Level9Layout.LOTS && door[0] == null; lot++) {
						var h = Level9Houses.house(seed, street, lot);
						if (h == null || h.kind() != Level9Houses.Kind.FULL || !h.locked()) continue;
						int[] at = street.world(Level9Layout.LOT_NEAR + Level9Houses.V0, Level9Layout.LOT_FROM + lot * Level9Layout.LOT_W + Level9Layout.DOOR_U);
						door[0] = new BlockPos(at[0], h.floor() + 2, at[1]);
						int[] walk = street.world(Level9Layout.LOT_NEAR - 1, Level9Layout.LOT_FROM + lot * Level9Layout.LOT_W + Level9Layout.DOOR_U);
						level.getChunk(walk[0] >> 4, walk[1] >> 4);
						Direction in = Level9Houses.away(street);
						p.teleportTo(level, walk[0] + 0.5, Level9Layout.standOn(seed, walk[0], walk[1]) + 0.1, walk[1] + 0.5, java.util.Set.of(),
								in.toYRot(), -12, true);
					}
				}
			}
			if (door[0] == null) throw new IllegalStateException("No locked furnished house near " + p.position());
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(40);
		shoot(context, game, "l9_b07_house");
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			var state = level.getBlockState(door[0]);
			if (!state.is(Level9Blocks.FRONT_DOOR) || !state.getValue(Level9DoorBlock.LOCKED)) {
				throw new IllegalStateException("Expected a locked front door at " + door[0] + ", found " + state);
			}
			// stand on the porch facing the door
			Direction out = state.getValue(net.minecraft.world.level.block.DoorBlock.FACING);
			BlockPos stand = door[0].relative(out);
			player(s).teleportTo(level, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, java.util.Set.of(), out.getOpposite().toYRot(), 0, true);
		});
		// hold use: one use every 4 ticks for a little over the pick time
		for (int t = 0; t < Level9DoorBlock.PICK_TICKS + 12; t += 4) {
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(door[0]), Direction.UP, door[0], false);
				p.level().getBlockState(door[0]).useWithoutItem(p.level(), p, hit);
			});
			context.waitTicks(4);
		}
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			if (level.getBlockState(door[0]).getValue(Level9DoorBlock.LOCKED) || level.getBlockState(door[0].above()).getValue(Level9DoorBlock.LOCKED)) {
				throw new IllegalStateException("Holding use did not pick the lock at " + door[0]);
			}
			// inside: two steps past the door, looking across the living room
			Direction out = level.getBlockState(door[0]).getValue(net.minecraft.world.level.block.DoorBlock.FACING);
			BlockPos in = door[0].relative(out.getOpposite(), 3);
			player(s).teleportTo(level, in.getX() + 0.5, in.getY(), in.getZ() + 0.5, java.util.Set.of(), out.getOpposite().getClockWise().toYRot() + 30, 10, true);
			// the furniture drew: some prop in the house has its block entity
			int props = 0;
			for (BlockPos q : BlockPos.betweenClosed(door[0].offset(-14, -1, -14), door[0].offset(14, 3, 14))) {
				if (level.getBlockEntity(q) instanceof dev.noclip.backrooms.props.PropBlockEntity) props++;
			}
			if (props < 4) throw new IllegalStateException("Only " + props + " furniture block entities in the house at " + door[0]);
		});
		context.waitTicks(20);
		shoot(context, game, "l9_b07_inside");
		server.runOnServer(s -> player(s).teleportTo((ServerLevel) player(s).level(), home[0].x, home[0].y, home[0].z, java.util.Set.of(), 0, 0, true));
		game.getConnection().waitForChunksRender();
	}

	/** B08: the watch from 0 to 100 on the street — porch lights, lamps out, the last notice, the dark and the escort. */
	private static void b08(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		int[] litBefore = new int[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
			BlockPos best = null;
			for (int dx = -200; dx <= 200 && best == null; dx++) {
				for (int dz = -200; dz <= 200 && best == null; dz++) {
					var c = Level9ChunkGenerator.column(seed, p.getBlockX() + dx, p.getBlockZ() + dz);
					if (Level9Streets.lampAt(c) && Level9Streets.mode(seed, c.x(), c.z()) == Level9Streets.LampMode.STEADY) {
						best = new BlockPos(c.x(), c.ground() + 1, c.z());
					}
				}
			}
			if (best == null) throw new IllegalStateException("No steady lamp near " + p.position());
			level.getChunk(best);
			p.teleportTo(level, best.getX() + 2.5, best.getY() + 0.2, best.getZ() + 0.5, java.util.Set.of(), 90, 0, true);
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(20);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.setAttached(Level9Watch.Data.ATTENTION, 0.0);
			litBefore[0] = Level9Watch.find((ServerLevel) p.level(), p.blockPosition(), 40, 10,
					st -> st.is(Level9Blocks.SODIUM_LAMP) && st.getValue(Level9LampBlock.LIT)).size();
			if (litBefore[0] == 0) throw new IllegalStateException("No lit lamp near " + p.blockPosition() + " to watch go out");
			Level9Watch.noise(p, 65);
		});
		context.waitTicks(200);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			int lit = Level9Watch.find((ServerLevel) p.level(), p.blockPosition(), 40, 10,
					st -> st.is(Level9Blocks.SODIUM_LAMP) && st.getValue(Level9LampBlock.LIT)).size();
			if (lit > litBefore[0] / 2) throw new IllegalStateException("At 60 the lamps stayed lit: " + lit + " of " + litBefore[0]);
			Level9Watch.noise(p, 25);
		});
		context.waitTicks(40);
		shoot(context, game, "l9_b08_watched");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			var notices = p.level().getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, p.getBoundingBox().inflate(32),
					e -> e.entityTags().contains("l9_watch_notice"));
			if (notices.isEmpty()) throw new IllegalStateException("At 80 no last reminder went up near " + p.blockPosition());
			Level9Watch.noise(p, 30);
		});
		context.waitTicks(60);
		long snow = context.computeOnClient(c -> c.player.getAttachedOrElse(Level9Watch.Data.SNOW, 0L) - c.level.getGameTime());
		if (snow <= 0) {
			String told = game.getServer().computeOnServer(s -> "server: attention "
					+ Level9Watch.get(player(s)) + ", snow until " + player(s).getAttachedOrElse(Level9Watch.Data.SNOW, 0L) + " at "
					+ player(s).level().getGameTime() + ", mode " + player(s).gameMode());
			throw new IllegalStateException("At 100 the screen did not go to snow (client " + snow + "; " + told + ")");
		}
		shoot(context, game, "l9_b08_dark");
		context.waitTicks(Level9Watch.DARK_TICKS);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			double v = Level9Watch.get(p);
			p.setGameMode(GameType.CREATIVE);
			if (v > Level9Watch.AFTER + 1) throw new IllegalStateException("After the dark the attention is still " + v);
			var lamps = Level9Watch.find((ServerLevel) p.level(), p.blockPosition(), 3, Level9Streets.POST + 3, st -> st.is(Level9Blocks.SODIUM_LAMP));
			if (lamps.isEmpty()) throw new IllegalStateException("After the dark the player is not under a lamp: " + p.blockPosition());
		});
	}

	/** Exits tried while the test runs (LevelExits.onUse), newest last. */
	private static final java.util.List<String> USED = new java.util.concurrent.CopyOnWriteArrayList<>();
	private static boolean listening;

	/** Puts the player at a spot, waits for the world round it, and expects the given exit to be tried there. */
	private static void expectExit(ClientGameTestContext context, TestSingleplayerContext game, String exit, int[] at, int y,
			@org.jspecify.annotations.Nullable String shot, Runnable whileThere) {
		var server = game.getServer();
		USED.clear();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			level.getChunk(at[0] >> 4, at[1] >> 4);
			p.teleportTo(level, at[0] + 0.5, y, at[1] + 0.5, java.util.Set.of(), p.getYRot(), 10, true);
		});
		game.getConnection().waitForChunksRender();
		whileThere.run();
		context.waitTicks(50);
		if (shot != null) shoot(context, game, shot);
		if (!USED.contains(exit)) {
			String state = server.computeOnServer(s -> "walk " + Level9Exits.highwayWalk(player(s)) + ", at " + player(s).position() + ", mode "
					+ player(s).gameMode() + ", alive " + player(s).isAlive() + ", highway " + Level9Highway.at(Level9Events.seed((ServerLevel) player(s).level()),
					player(s).getX(), player(s).getZ()));
			throw new IllegalStateException("Exit " + exit + " was not tried at " + at[0] + "," + y + "," + at[1] + "; tried " + USED + "; " + state);
		}
		// an exit to a level that is made (10 since 2026-12-12) really goes there: come back for the next one
		if (server.computeOnServer(s -> !Level9.is(player(s).level()))) {
			server.runOnServer(s -> dev.noclip.backrooms.core.LevelExits.use(player(s), "9"));
			server.waitFor(s -> Level9.is(player(s).level()), 400);
			game.getConnection().waitForChunksRender();
		}
	}

	/** B09: each way out is tried where it should be — the city at the highway's end, the airport, the field, the snow, the crack, the cellar. */
	private static void b09(ClientGameTestContext context, TestSingleplayerContext game) {
		if (!listening) {
			listening = true;
			dev.noclip.backrooms.core.LevelExits.onUse((player, level) -> USED.add(level));
		}
		var server = game.getServer();
		long seed = server.computeOnServer(s -> Level9ChunkGenerator.planSeed(((ServerLevel) player(s).level()).getChunkSource().randomState()));
		int px = server.computeOnServer(s -> player(s).getBlockX()), pz = server.computeOnServer(s -> player(s).getBlockZ());
		server.runOnServer(s -> player(s).setGameMode(GameType.SURVIVAL));

		// the highway's end: a walk already most of the way, the last steps taken on foot
		Level9Layout.Highway h = null;
		for (int i = Math.floorDiv(px, Level9Layout.CELL) - 60; h == null; i++) {
			if (Level9Layout.highwayLine(seed, i)) h = Level9Layout.section(seed, i, Math.floorDiv(pz, 40_000));
		}
		Level9Layout.Highway road = h;
		int lineX = road.line() * Level9Layout.CELL + 2;
		int nearEnd = road.start() + road.dir() * (road.length() - 6), past = road.start() + road.dir() * road.length();
		expectExit(context, game, "11", new int[] {lineX, past}, (int) Math.ceil(Level9Layout.standOn(seed, lineX, past)), null, () -> {
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				ServerLevel level = (ServerLevel) p.level();
				level.getChunk(lineX >> 4, nearEnd >> 4);
				p.teleportTo(level, lineX + 0.5, Level9Layout.standOn(seed, lineX, nearEnd) + 0.1, nearEnd + 0.5, java.util.Set.of(), 0, 0, true);
				Level9Exits.setHighwayWalk(p, new dev.noclip.backrooms.core.RoadWalk.Walk(Level9Highway.key(road), road.length() * 0.4, road.length() - 6, 0));
			});
			context.waitTicks(30);
			server.runOnServer(s -> player(s).teleportTo((ServerLevel) player(s).level(), lineX + 0.5,
					Level9Layout.standOn(seed, lineX, past) + 0.1, road.start() + road.dir() * (road.length() - 0.5), java.util.Set.of(), 0, 0, true));
		});

		// the airport's terminal
		int az = Level9Highway.airportZ(seed, road), ax = road.line() * Level9Layout.CELL - 1 - 16;
		int floor = server.computeOnServer(s -> Level9ChunkGenerator.column(seed, ax, az, false).site().floor());
		int doorX = road.line() * Level9Layout.CELL - 1 - 2;
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			((ServerLevel) p.level()).getChunk(doorX >> 4, az >> 4);
			p.teleportTo((ServerLevel) p.level(), doorX + 0.5, floor + 1, az + 0.5, java.util.Set.of(), 90, 0, true);
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(20);
		shoot(context, game, "l9_b09_airport");
		expectExit(context, game, "36", new int[] {ax, az}, floor + 1, null, () -> { });

		// the trail's wheat field, the crack, the burnt-out house: found street by street round the player
		int[] field = null, crack = null, cellar = null;
		for (int k = 0; k < 900 && (field == null || crack == null || cellar == null); k++) {
			int[] seg = Level9Layout.nearestSegment(seed, px + (k % 30) * 160 - 2400, pz + (k / 30) * 160 - 2400);
			for (int side = -1; side <= 1; side += 2) {
				var st = new Level9Layout.Street(seg[0] == 1, seg[1], seg[2], 0, side, 0, true);
				if (field == null && Level9Sites.trailOn(seed, st)) {
					int[] f = st.world(Level9Sites.FIELD_FROM + 10, Level9Sites.TRAIL_ALONG);
					var c = Level9ChunkGenerator.column(seed, f[0], f[1], false);
					if (c.site() != null && c.site().kind() == Level9Sites.Kind.FIELD) field = f;
				}
				if (crack == null && Level9Sites.crackOn(seed, st)) {
					int[] f = st.world(1, Level9Sites.CRACK_ALONG);
					var c = Level9ChunkGenerator.column(seed, f[0], f[1], false);
					if (c.site() != null && c.site().kind() == Level9Sites.Kind.CRACK) crack = f;
				}
				for (int lot = 0; cellar == null && lot < Level9Layout.LOTS; lot++) {
					if (!Level9Sites.ruinLot(seed, st, lot)) continue;
					int[] f = st.world(Level9Layout.LOT_NEAR + Level9Sites.CELLAR_V, Level9Layout.LOT_FROM + lot * Level9Layout.LOT_W + Level9Sites.CELLAR_U);
					var c = Level9ChunkGenerator.column(seed, f[0], f[1], false);
					if (c.site() != null && c.site().kind() == Level9Sites.Kind.RUIN) cellar = f;
				}
			}
		}
		if (field == null || crack == null || cellar == null) throw new IllegalStateException("Missing a way out near the player: field "
				+ java.util.Arrays.toString(field) + ", crack " + java.util.Arrays.toString(crack) + ", cellar " + java.util.Arrays.toString(cellar));
		int[] fieldAt = field, crackAt = crack, cellarAt = cellar;
		expectExit(context, game, "10", fieldAt, Level9ChunkGenerator.column(seed, fieldAt[0], fieldAt[1], false).ground() + 1, "l9_b09_field", () -> { });
		int crackG = Level9ChunkGenerator.column(seed, crackAt[0], crackAt[1], false).ground();
		expectExit(context, game, "60", crackAt, crackG + 1, null, () -> {
			context.getInput().holdKey(options -> options.keyShift);
			context.waitTicks(20 * (Level9Exits.CRACK_SECONDS + 2));
			context.getInput().releaseKey(options -> options.keyShift);
		});
		int cellarG = Level9ChunkGenerator.column(seed, cellarAt[0], cellarAt[1], false).ground();
		BlockPos cellarDoor = new BlockPos(cellarAt[0], cellarG, cellarAt[1]);
		expectExit(context, game, "84", new int[] {cellarAt[0] + 1, cellarAt[1] + 1}, cellarG + 1, "l9_b09_ruin", () -> server.runOnServer(s -> {
			ServerPlayer p = player(s);
			var state = p.level().getBlockState(cellarDoor);
			if (!state.is(Level9Blocks.CELLAR_DOOR)) throw new IllegalStateException("No cellar door at " + cellarDoor + ": " + state);
			state.useWithoutItem(p.level(), p, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(cellarDoor),
					Direction.UP, cellarDoor, false));
		}));

		// the snow round a hollow tree, deep in a forest
		int[] snow = null;
		for (int bx = Math.floorDiv(px, Level9Sites.SNOW_BUCKET) - 40; snow == null && bx < Math.floorDiv(px, Level9Sites.SNOW_BUCKET) + 40; bx++) {
			for (int bz = Math.floorDiv(pz, Level9Sites.SNOW_BUCKET) - 40; snow == null && bz < Math.floorDiv(pz, Level9Sites.SNOW_BUCKET) + 40; bz++) {
				if (Level9Layout.unit(seed, bx, bz, 84) >= Level9Sites.SNOW_CHANCE) continue;
				int cx = bx * Level9Sites.SNOW_BUCKET + Level9Sites.SNOW_BUCKET / 2, cz = bz * Level9Sites.SNOW_BUCKET + Level9Sites.SNOW_BUCKET / 2;
				var c = Level9ChunkGenerator.column(seed, cx, cz, false);
				if (c.site() != null && c.site().kind() == Level9Sites.Kind.SNOW && c.site().a() == 0 && c.site().b() == 0) snow = new int[] {cx, cz};
			}
		}
		if (snow == null) throw new IllegalStateException("No snow patch near the player");
		int[] snowAt = snow;
		int snowG = Level9ChunkGenerator.column(seed, snowAt[0], snowAt[1], false).ground();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			((ServerLevel) p.level()).getChunk(snowAt[0] >> 4, snowAt[1] >> 4);
			p.teleportTo((ServerLevel) p.level(), snowAt[0] + 0.5, snowG + 1, snowAt[1] - 4.5, java.util.Set.of(), 0, 5, true);
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(20);
		shoot(context, game, "l9_b09_snow");
		expectExit(context, game, "9.1", snowAt, snowG + 1, null, () -> { });
		server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
	}

	/** B11: expired almond water carries the Mandela virus; good almond water by hot water rinses the itch away. */
	private static void b11(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		String mandela = dev.noclip.backrooms.core.sickness.Diseases.MANDELA;
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			new net.minecraft.world.item.ItemStack(Level9Items.EXPIRED_ALMOND_WATER).finishUsingItem(p.level(), p);
			if (dev.noclip.backrooms.core.sickness.Sickness.stage(p, mandela) != 0) throw new IllegalStateException("Expired almond water did not infect");
			// dry, even where the walk ended by a puddle or marsh water (a waterlogged campfire is out)
			BlockPos firePos = p.blockPosition().east(2);
			for (BlockPos q : BlockPos.betweenClosed(firePos.offset(-1, 0, -1), firePos.offset(1, 1, 1))) {
				if (!p.level().getFluidState(q).isEmpty()) p.level().setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
			}
			p.level().setBlockAndUpdate(firePos, Blocks.CAMPFIRE.defaultBlockState()
					.setValue(net.minecraft.world.level.block.CampfireBlock.WATERLOGGED, false)
					.setValue(net.minecraft.world.level.block.CampfireBlock.LIT, true));
		});
		context.waitTicks(25);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			var almond = BuiltInRegistries.ITEM.getValue(dev.noclip.backrooms.BackroomsMod.id("almond_water"));
			new net.minecraft.world.item.ItemStack(almond).finishUsingItem(p.level(), p);
		});
		context.waitTicks(45);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (!dev.noclip.backrooms.core.sickness.Diseases.nearHotWater(p)) throw new IllegalStateException("No lit fire near " + p.blockPosition()
					+ ": " + p.level().getBlockState(p.blockPosition().east(2)));
			p.level().setBlockAndUpdate(p.blockPosition().east(2), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			p.setGameMode(GameType.CREATIVE);
			if (dev.noclip.backrooms.core.sickness.Sickness.stage(p, mandela) >= 0) {
				var almond = BuiltInRegistries.ITEM.getValue(dev.noclip.backrooms.BackroomsMod.id("almond_water"));
				throw new IllegalStateException("Rinsing by the fire did not stop the itch: drunk " + p.getStats().getValue(
						net.minecraft.stats.Stats.ITEM_USED.get(almond)) + ", almond " + almond + ", stage " + dev.noclip.backrooms.core.sickness.Sickness.stage(p, mandela));
			}
		});
	}

	/** B12: the Ninth Medical Center - its people, each sickness treated once (the end of Mandela refused), a sick NPC brought in. */
	private static void b12(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		Level9Places.Place o = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
			Level9Places.Place near = Level9Places.nearest(seed, p.getBlockX(), p.getBlockZ(), Level9Places.Kind.CLINIC);
			if (near == null) throw new IllegalStateException("No medical center near " + p.position());
			BlockPos yard = Level9Camp.pos(level, near, Level9Places.DOORWAY, 5);
			level.getChunk(yard);
			p.setGameMode(GameType.CREATIVE);
			p.teleportTo(level, yard.getX() + 0.5, yard.getY(), yard.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
			return near;
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(60);
		int people = server.computeOnServer(s -> Level9Camp.people((ServerLevel) player(s).level(), o).size());
		int want = Level9Camp.PLANS.get(Level9Places.Kind.CLINIC).roster().size();
		if (people != want) throw new IllegalStateException(people + " of " + want + " at the medical center");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			BlockPos desk = Level9Camp.pos(level, o, 20, 12);
			p.teleportTo(level, desk.getX() + 0.5, desk.getY(), desk.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(Level9Camp.pos(level, o, 20, 14)).add(0, 0.6, 0));
			dev.noclip.backrooms.core.economy.Economy.giveCoins(p, 40);
			String[][] cases = {{dev.noclip.backrooms.core.sickness.Diseases.HYDROLYSIS, "2"}, {dev.noclip.backrooms.core.sickness.Diseases.MANDELA, "1"},
					{dev.noclip.backrooms.core.sickness.Diseases.CANINE, "1"}};
			for (String[] c : cases) {
				dev.noclip.backrooms.core.sickness.Sickness.set(p, c[0], new dev.noclip.backrooms.core.sickness.Sickness.Case(Integer.parseInt(c[1]), 6000));
				if (!dev.noclip.backrooms.core.sickness.Clinic.treat(p, c[0])) throw new IllegalStateException("Not treated: " + c[0]);
			}
			if (dev.noclip.backrooms.core.sickness.Sickness.stage(p, cases[0][0]) >= 0 || dev.noclip.backrooms.core.sickness.Sickness.stage(p, cases[1][0]) >= 0) {
				throw new IllegalStateException("Hydrolysis or Mandela still there after treatment");
			}
			var canine = dev.noclip.backrooms.core.sickness.Sickness.cases(p).get(cases[2][0]);
			if (canine == null || canine.ticks() != 0) throw new IllegalStateException("Painkillers should hold canine syndrome back, not cure it: " + canine);
			dev.noclip.backrooms.core.sickness.Sickness.set(p, cases[1][0], new dev.noclip.backrooms.core.sickness.Sickness.Case(2, 0));
			if (dev.noclip.backrooms.core.sickness.Clinic.treat(p, cases[1][0])) throw new IllegalStateException("The end of Mandela was treated");
			dev.noclip.backrooms.core.sickness.Sickness.cure(p, cases[1][0]);
			dev.noclip.backrooms.core.sickness.Sickness.cure(p, cases[2][0]);
			// someone sick sent from an outpost
			var sickOne = dev.noclip.backrooms.core.people.People.type("drifter").create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
			sickOne.snapTo(p.getX(), p.getY(), p.getZ(), 0, 0);
			level.addFreshEntity(sickOne);
			Level9Camp.sendToClinic(level, sickOne);
		});
		context.waitTicks(10);
		shoot(context, game, "l9_b12_clinician");
		context.waitTicks(40);
		int patients = server.computeOnServer(s -> Level9Camp.patients((ServerLevel) player(s).level(), o).size());
		if (patients != 1) throw new IllegalStateException(patients + " patients in the sickbeds after one was sent");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			BlockPos look = Level9Camp.pos(level, o, Level9Places.BU0 + 4, Level9Places.SICKBEDS[0]);
			p.teleportTo(level, look.getX() + 0.5, look.getY(), look.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(Level9Camp.patients(level, o).getFirst().blockPosition()));
		});
		context.waitTicks(10);
		shoot(context, game, "l9_b12_patient");
	}

	/** Goes to the nearest settlement of a kind, waits for its people, returns it. */
	private static Level9Places.Place visit(ClientGameTestContext context, TestSingleplayerContext game, Level9Places.Kind kind, int u, int v, int dy) {
		var server = game.getServer();
		Level9Places.Place o = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
			Level9Places.Place near = Level9Places.nearest(seed, p.getBlockX(), p.getBlockZ(), kind);
			if (near == null) throw new IllegalStateException("No " + kind + " near " + p.position());
			BlockPos at = Level9Camp.pos(level, near, u, v).above(dy);
			level.getChunk(at);
			p.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
			return near;
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(60);
		int people = server.computeOnServer(s -> Level9Camp.people((ServerLevel) player(s).level(), o).size());
		int want = Level9Camp.PLANS.get(kind).roster().size();
		if (people != want) throw new IllegalStateException(people + " of " + want + " at the " + kind);
		return o;
	}

	/** B13: the village shop's stalls dearer while a carrier's goods are short; nobody hurt in the tree house. */
	private static void b13(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		Level9Places.Place shop = visit(context, game, Level9Places.Kind.SHOP, 22, 11, 1);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(Level9Camp.pos(level, shop, 22, 14)).add(0, 1.6, 0));
			var role = dev.noclip.backrooms.core.trade.ShopRole.L9_SUPPLIES;
			int usual = dev.noclip.backrooms.core.trade.Shops.offersFor(p, role).getFirst().price();
			Level9Camp.shortNow(level, shop, "supply_vendor");
			int dear = dev.noclip.backrooms.core.trade.Shops.offersFor(p, role).getFirst().price();
			if (dear * 100 < usual * Level9Camp.SHORT_MARKUP - 100) throw new IllegalStateException("Short supplies cost " + dear + ", usually " + usual);
			Level9Camp.shortNow(level, shop, null);
		});
		context.waitTicks(10);
		shoot(context, game, "l9_b13_shop");
		Level9Places.Place tree = visit(context, game, Level9Places.Kind.TREEHOUSE, 12, 11, Level9Places.UP + 1);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			p.setGameMode(GameType.SURVIVAL);
			p.setInvulnerable(false);
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(Level9Camp.pos(level, tree, 12, 16)).add(0, Level9Places.UP + 1, 0));
			float before = p.getHealth();
			p.hurtServer(level, level.damageSources().generic(), 4);
			if (p.getHealth() < before) throw new IllegalStateException("Hurt inside the tree house");
			// and the same blow does land outside its fence (so the rule above is what kept it off)
			BlockPos out = Level9Camp.pos(level, tree, Level9Places.DOORWAY, -4);
			p.teleportTo(level, out.getX() + 0.5, out.getY(), out.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
			p.hurtServer(level, level.damageSources().generic(), 4);
			if (p.getHealth() >= before) throw new IllegalStateException("Not hurt outside the tree house either");
			p.setHealth(p.getMaxHealth());
			BlockPos back = Level9Camp.pos(level, tree, 12, 11).above(Level9Places.UP);
			p.teleportTo(level, back.getX() + 0.5, back.getY(), back.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
			p.setGameMode(GameType.CREATIVE);
		});
		context.waitTicks(10);
		shoot(context, game, "l9_b13_treehouse");
	}

	/** B14: the A.E.G. outpost (a day's lights, the patrol out and back), a noisy player told off, idle talk, the hunters. */
	private static void b14(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		Level9Places.Place o = visit(context, game, Level9Places.Kind.AEG, 20, 11, 1);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(Level9Camp.pos(level, o, 20, 14)).add(0, 1.6, 0));
			java.util.function.IntSupplier sticks = () -> p.getInventory().countItem(dev.noclip.backrooms.core.field.FieldKit.GLOW_STICK);
			int had = sticks.getAsInt();
			Level9Camp.issue(p);
			if (sticks.getAsInt() != had + 4) throw new IllegalStateException("No lights from the A.E.G.: " + (sticks.getAsInt() - had));
			Level9Camp.issue(p);
			if (sticks.getAsInt() != had + 4) throw new IllegalStateException("A second kit the same day");
			Level9Camp.talkNow(level, o);
		});
		context.waitTicks(30);
		if (!server.computeOnServer(s -> Level9Camp.talked((ServerLevel) player(s).level(), o))) throw new IllegalStateException("Nobody talked at the A.E.G. outpost");
		shoot(context, game, "l9_b14_aeg");
		// the patrol goes out along the street and comes back
		server.runOnServer(s -> Level9Camp.startNow((ServerLevel) player(s).level(), o));
		for (int t = 0; t < 60 * 20 && server.computeOnServer(s -> Level9Camp.awayNow((ServerLevel) player(s).level(), o)) < 2; t += 20) context.waitTicks(20);
		if (server.computeOnServer(s -> Level9Camp.awayNow((ServerLevel) player(s).level(), o)) < 2) throw new IllegalStateException("The patrol did not go out");
		server.runOnServer(s -> Level9Camp.endTripNow((ServerLevel) player(s).level(), o, false));
		context.waitTicks(40);
		long patrol = server.computeOnServer(s -> Level9Camp.people((ServerLevel) player(s).level(), o).stream().filter(p -> Level9Camp.is(p, "patrol")).count());
		if (patrol != 2) throw new IllegalStateException(patrol + " of the patrol back");
		// running out in the yard gets you told off
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			BlockPos yard = Level9Camp.pos(level, o, Level9Places.DOORWAY, 5);
			p.teleportTo(level, yard.getX() + 0.5, yard.getY(), yard.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
			p.setGameMode(GameType.SURVIVAL);
			p.setSprinting(true);
		});
		for (int t = 0; t < 60 && !server.computeOnServer(s -> Level9Camp.reminded(player(s))); t += 5) {
			server.runOnServer(s -> player(s).setSprinting(true));
			context.waitTicks(5);
		}
		if (!server.computeOnServer(s -> Level9Camp.reminded(player(s)))) throw new IllegalStateException("Nobody told the running player off");
		// the hunters come down the street, speak in passing, and go
		boolean started = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			p.setSprinting(false);
			p.setGameMode(GameType.CREATIVE);
			long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
			var street = Level9Layout.street(seed, p.getBlockX(), p.getBlockZ());
			int[] walk = street.world(6, (int) street.along() + 60);
			level.getChunk(new BlockPos(walk[0], 0, walk[1]));
			int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, walk[0], walk[1]);
			p.teleportTo(level, walk[0] + 0.5, y, walk[1] + 0.5, java.util.Set.of(), 0, 0, true);
			return Level9Hunters.start(level, p);
		});
		if (!started) throw new IllegalStateException("No hunters could come down the street");
		for (int t = 0; t < 40 * 20 && !server.computeOnServer(s -> Level9Hunters.spoke((ServerLevel) player(s).level())); t += 20) context.waitTicks(20);
		if (!server.computeOnServer(s -> Level9Hunters.spoke((ServerLevel) player(s).level()))) throw new IllegalStateException("The hunters passed without a word: " + server.computeOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			var who = Level9Hunters.squad(level);
			return "player " + player(s).position() + ", squad " + (who == null ? "gone" : who.stream().map(id -> String.valueOf(level.getEntity(id) == null ? null : level.getEntity(id).position())).toList());
		}));
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			var who = Level9Hunters.squad(level);
			if (who != null && level.getEntity(who.getFirst()) != null) {
				p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, level.getEntity(who.getFirst()).getEyePosition());
			}
		});
		context.waitTicks(5);
		shoot(context, game, "l9_b14_hunters");
	}

	/** Looks at a spot of a settlement (lot coordinates and height above its floor). */
	/** B16: behind the houses - the cocoon house, the clump's nest, the sunk house, the playground; its tube (→ 283), the greenhouse (→ 13); the black fog. */
	private static void b16(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		long seed = server.computeOnServer(s -> Level9ChunkGenerator.planSeed(((ServerLevel) player(s).level()).getChunkSource().randomState()));
		int[] from = server.computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockZ()});
		for (Level9Sites.Kind kind : new Level9Sites.Kind[] {Level9Sites.Kind.COCOON, Level9Sites.Kind.CLUMP, Level9Sites.Kind.SUNK, Level9Sites.Kind.PLAYGROUND}) {
			BlockPos eye = Level9Back.find(seed, from[0], from[1], kind, Level9Back.DOOR_U, 0, 1500);
			BlockPos at = Level9Back.find(seed, from[0], from[1], kind, Level9Back.DOOR_U, Level9Back.ROW0_D - 4, 1500);
			if (eye == null || at == null) throw new IllegalStateException("No " + kind + " near " + from[0] + "," + from[1]);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				ServerLevel level = (ServerLevel) p.level();
				level.getChunk(at);
				p.teleportTo(level, eye.getX() + 0.5, eye.getY() + 2, eye.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
				p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(at.above(1)));
			});
			game.getConnection().waitForChunksRender();
			context.waitTicks(40);
			shoot(context, game, "l9_b16_" + kind.name().toLowerCase(java.util.Locale.ROOT));
		}
		BlockPos tube = Level9Back.find(seed, from[0], from[1], Level9Sites.Kind.PLAYGROUND, Level9Back.TUBE_U0 + 3, Level9Back.TUBE_V, 1500);
		BlockPos glass = Level9Back.find(seed, from[0], from[1], Level9Sites.Kind.GREENHOUSE, Level9Back.DOOR_U, 5, 1500);
		if (glass == null) throw new IllegalStateException("No greenhouse near " + from[0] + "," + from[1]);
		server.runOnServer(s -> player(s).setGameMode(GameType.SURVIVAL));
		expectExit(context, game, "283", new int[] {tube.getX(), tube.getZ()}, tube.getY() + Level9Back.TUBE_DY, "l9_b16_tube", () -> { });
		expectExit(context, game, "13", new int[] {glass.getX(), glass.getZ()}, glass.getY() + 1, "l9_b16_greenhouse", () -> { });
		// the black fog rolls over: blind, the mind going; when it is gone a crater where it passed
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setInvulnerable(false);
			Level9Fog.onNow((ServerLevel) p.level(), p.position());
		});
		context.waitTicks(30);
		shoot(context, game, "l9_b16_fog");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (!p.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)) throw new IllegalStateException("Not blind in the black fog");
			ServerLevel level = (ServerLevel) p.level();
			BlockPos crater = Level9Fog.endNow(level);
			if (crater == null || !level.getBlockState(crater.above(2)).isAir()) throw new IllegalStateException("No crater: " + crater);
			int planned = Level9ChunkGenerator.column(seed, crater.getX(), crater.getZ(), false).ground();
			if (!level.getBlockState(crater).is(net.minecraft.world.level.block.Blocks.COARSE_DIRT) || crater.getY() > planned) {
				throw new IllegalStateException("The crater's floor is " + level.getBlockState(crater) + " at " + crater + ", the ground is at " + planned);
			}
			// a fog passing over a settlement leaves it standing
			Level9Places.Place home = Level9Places.nearest(seed, p.getBlockX(), p.getBlockZ(), Level9Places.Kind.S93);
			BlockPos yard = Level9Camp.pos(level, home, Level9Places.DOORWAY, 2).below();
			level.getChunk(yard);
			var before = level.getBlockState(yard);
			Level9Fog.crater(level, Vec3.atCenterOf(yard));
			if (level.getBlockState(yard) != before) throw new IllegalStateException("The fog cratered Site 9.3's yard");
			p.removeAllEffects();
			p.setGameMode(GameType.CREATIVE);
		});
	}

	/** B17: the small happenings - on the street the wings round a lamp, a porch light or a lit window; the eyes, the call, the snow. */
	private static void b17(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		Level9Places.Place shop = visit(context, game, Level9Places.Kind.SHOP, Level9Places.DOORWAY, -5, 1);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			if (!Level9Micro.happen(level, p, Level9Micro.Kind.WINGS)) throw new IllegalStateException("No lamp for the wings near " + p.position());
			if (Level9Micro.showing(p) != Level9Micro.Kind.WINGS) throw new IllegalStateException("The wings did not start");
			boolean porch = Level9Micro.happen(level, p, Level9Micro.Kind.PORCH), window = Level9Micro.happen(level, p, Level9Micro.Kind.WINDOW);
			if (!porch && !window) throw new IllegalStateException("Neither a porch light nor a window near " + p.position());
			if (!Level9Micro.happen(level, p, Level9Micro.Kind.CALL)) throw new IllegalStateException("No call");
			if (!Level9Micro.happen(level, p, Level9Micro.Kind.SNOW) || !p.hasAttached(Level9Watch.Data.SNOW)) throw new IllegalStateException("No snow");
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(Level9Camp.pos(level, shop, Level9Places.DOORWAY, -12)));
			if (!Level9Micro.happen(level, p, Level9Micro.Kind.EYES) || Level9Micro.showing(p) != Level9Micro.Kind.EYES) throw new IllegalStateException("No eyes");
		});
		context.waitTicks(60);
		shoot(context, game, "l9_b17_eyes");
		// turning away puts them out
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, p.getEyePosition().subtract(p.getLookAngle().scale(10)));
		});
		context.waitTicks(10);
		server.runOnServer(s -> {
			if (Level9Micro.showing(player(s)) != null) throw new IllegalStateException("The eyes stayed when looked away from");
		});
	}

	private static void look(TestSingleplayerContext game, Level9Places.Place o, int u, int v, int dy) {
		game.getServer().runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(Level9Camp.pos(level, o, u, v).above(dy)));
		});
	}

	private static final net.minecraft.world.Difficulty[] DIFFICULTY_BEFORE = {net.minecraft.world.Difficulty.PEACEFUL};

	/** B15a: Site 9.4's offices and the lab under them; Site 9.5's guards turn you away; Demon's Dawn strikes trespassers. */
	private static void b15(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		Level9Places.Place ruin = visit(context, game, Level9Places.Kind.S94, Level9Places.DOORWAY, 3, 1);
		look(game, ruin, Level9Places.DOORWAY, Level9Places.BV0, 3);
		context.waitTicks(5);
		shoot(context, game, "l9_b15_s94");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			BlockPos at = Level9Camp.pos(level, ruin, 15, 18).below(Level9Places.LAB_DEPTH);
			p.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
			BlockPos cabinet = Level9Camp.pos(level, ruin, 15, Level9Places.BV0 + 1).below(Level9Places.LAB_DEPTH);
			if (!level.getBlockState(cabinet).is(Level9Blocks.CUPBOARD)) throw new IllegalStateException("No sample cabinet at " + cabinet + ": " + level.getBlockState(cabinet));
			if (!Level9CupboardBlock.sampleStore(level, cabinet)) throw new IllegalStateException("The lab's cabinet is not Site 9.4's sample store");
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(cabinet));
		});
		context.waitTicks(10);
		shoot(context, game, "l9_b15_s94_lab");
		Level9Places.Place fort = visit(context, game, Level9Places.Kind.MEGCN, Level9Places.DOORWAY, -3, 1);
		server.runOnServer(s -> Level9Camp.forgetReminded(player(s)));
		context.waitTicks(30);
		if (!server.computeOnServer(s -> Level9Camp.reminded(player(s)))) throw new IllegalStateException("Site 9.5's guards said nothing");
		look(game, fort, Level9Places.DOORWAY, 2, 4);
		context.waitTicks(5);
		shoot(context, game, "l9_b15_megcn");
		Level9Places.Place dawn = visit(context, game, Level9Places.Kind.DAWN, Level9Places.DOORWAY, -3, 1);
		look(game, dawn, Level9Places.DOORWAY, 2, 5);
		context.waitTicks(5);
		shoot(context, game, "l9_b15_dawn");
		float before = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			DIFFICULTY_BEFORE[0] = s.getWorldData().getDifficulty();
			BlockPos lot = Level9Camp.pos(level, dawn, 8, 1);
			p.teleportTo(level, lot.getX() + 0.5, lot.getY(), lot.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
			p.setGameMode(GameType.SURVIVAL);
			// other levels' tests may leave the player invulnerable; this check needs the blows to land
			p.setInvulnerable(false);
			p.setHealth(p.getMaxHealth());
			// a guard's blow scales with difficulty, so nothing on peaceful (the test world's)
			s.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
			return p.getHealth();
		});
		context.waitTicks(45);
		float after = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			float h = p.getHealth();
			p.setGameMode(GameType.CREATIVE);
			p.setHealth(p.getMaxHealth());
			s.setDifficulty(DIFFICULTY_BEFORE[0], true);
			return h;
		});
		if (after >= before) throw new IllegalStateException("Demon's Dawn let someone stand on its lot: health " + before + " -> " + after);
	}

	/** B15b: the cannibals' fake shelter: free food, the kitchen gives them away, doors shut and they close in; killed, it stays empty. */
	private static void b15b(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		Level9Places.Place o = visit(context, game, Level9Places.Kind.CANNIBAL, 15, 11, 1);
		look(game, o, 15, 14, 1);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			int had = p.getInventory().countItem(net.minecraft.world.item.Items.COOKED_PORKCHOP);
			Level9Camp.feed(p);
			if (p.getInventory().countItem(net.minecraft.world.item.Items.COOKED_PORKCHOP) != had + 2) throw new IllegalStateException("The host gave no food");
		});
		context.waitTicks(5);
		shoot(context, game, "l9_b15b_host");
		float before = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			DIFFICULTY_BEFORE[0] = s.getWorldData().getDifficulty();
			s.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
			p.setGameMode(GameType.SURVIVAL);
			p.setInvulnerable(false);
			p.setHealth(p.getMaxHealth());
			BlockPos kitchen = Level9Camp.pos(level, o, Level9Places.FREEZER_U - 1, Level9Places.FREEZER_V - 1);
			p.teleportTo(level, kitchen.getX() + 0.5, kitchen.getY(), kitchen.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(Level9Camp.pos(level, o, Level9Places.JARS_U, Level9Places.FREEZER_V)));
			return p.getHealth();
		});
		context.waitTicks(30);
		if (server.computeOnServer(s -> Level9Camp.siege((ServerLevel) player(s).level(), o)) == null) throw new IllegalStateException("The kitchen gave nothing away");
		boolean shut = server.computeOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			BlockPos door = Level9Camp.pos(level, o, Level9Places.DOORWAY, Level9Places.BV0);
			return !level.getBlockState(door).getValue(net.minecraft.world.level.block.DoorBlock.OPEN) && Level9Camp.sealed(level, door);
		});
		if (!shut) throw new IllegalStateException("The doors were not shut");
		shoot(context, game, "l9_b15b_tell");
		// they are deadly all together: wait only until the first blows land
		for (int t = 0; t < 200 && server.computeOnServer(s -> player(s).getHealth()) >= before; t += 5) context.waitTicks(5);
		float after = server.computeOnServer(s -> player(s).getHealth());
		if (after >= before) throw new IllegalStateException("They closed in and did nothing: " + before + " -> " + after);
		if (after <= 0) throw new IllegalStateException("Killed before the check");
		// fight them off: once they are all dead it is over, and nobody moves in again
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			p.setHealth(p.getMaxHealth());
			for (var them : Level9Camp.people(level, o)) them.kill(level);
		});
		context.waitTicks(25);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			if (Level9Camp.siege(level, o) != null || !Level9Camp.dispersed(level, o)) throw new IllegalStateException("Still besieged, or not dispersed");
			dev.noclip.backrooms.core.people.Newcomers.hurry(level);
			p.setGameMode(GameType.CREATIVE);
			p.setHealth(p.getMaxHealth());
			s.setDifficulty(DIFFICULTY_BEFORE[0], true);
		});
		context.waitTicks(40);
		int back = server.computeOnServer(s -> Level9Camp.people((ServerLevel) player(s).level(), o).size());
		if (back != 0) throw new IllegalStateException(back + " moved back into a dispersed cannibals' place");
	}

	/** Phase 1 QA screenshots: two-story houses, new sidings/layouts/bath/kitchen/collection props, yard & street fixtures, roundabout cottages. */
	private static void upgradeP1(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		long seed = server.computeOnServer(s -> Level9ChunkGenerator.planSeed(((ServerLevel) player(s).level()).getChunkSource().randomState()));
		int[] origin = server.computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockZ()});
		int px = origin[0], pz = origin[1];

		Level9Layout.Street twoSt = null, framesSt = null, jarsSt = null, clocksSt = null, statueSt = null;
		int twoLot = -1, twoFloor = 0, twoW = 13;
		int framesLot = -1, framesFloor = 0, jarsLot = -1, jarsFloor = 0, clocksLot = -1, clocksFloor = 0;
		int statueLot = -1, statueFloor = 0, statueSu = 0, statueSv = 0;
		for (int k = 0; k < 600 && (twoSt == null || framesSt == null || jarsSt == null || clocksSt == null || statueSt == null); k++) {
			int[] seg = Level9Layout.nearestSegment(seed, px + (k % 24) * 160 - 1800, pz + (k / 24) * 160 - 1800);
			for (int side = -1; side <= 1; side += 2) {
				var st = new Level9Layout.Street(seg[0] == 1, seg[1], seg[2], 0, side, 0, true);
				for (int lot = 0; lot < Level9Layout.LOTS; lot++) {
					var h = Level9Houses.house(seed, st, lot);
					if (h == null) continue;
					if (twoSt == null && h.kind() == Level9Houses.Kind.FULL && h.twoStory()) {
						twoSt = st;
						twoLot = lot;
						twoFloor = h.floor();
						twoW = h.garage() ? 11 : 13;
					}
					if (statueSt == null) {
						for (int u = 1; u < Level9Houses.W - 1 && statueSt == null; u++) {
							for (int v : new int[] {1, Level9Houses.V0 + Level9Houses.DEPTH + 2}) {
								BlockState b = h.at(u, v, 1);
								if (b != null && b.getBlock() == Level9Houses.LAWN_STATUE.getBlock()) {
									statueSt = st;
									statueLot = lot;
									statueFloor = h.floor();
									statueSu = u;
									statueSv = v;
								}
							}
						}
					}
					if (h.kind() == Level9Houses.Kind.COLLECTION) {
						for (int i = 0; i < h.cells().length; i++) {
							BlockState b = h.cells()[i];
							if (b == null) continue;
							if (framesSt == null && b.getBlock() == Level9Houses.OLD_PHOTO_FRAME.getBlock()) {
								framesSt = st;
								framesLot = lot;
								framesFloor = h.floor();
								break;
							}
							if (jarsSt == null && b.getBlock() == Level9Houses.SPECIMEN_JAR.getBlock()) {
								jarsSt = st;
								jarsLot = lot;
								jarsFloor = h.floor();
								break;
							}
							if (clocksSt == null && b.getBlock() == Level9Houses.STOPPED_CLOCK.getBlock()) {
								clocksSt = st;
								clocksLot = lot;
								clocksFloor = h.floor();
								break;
							}
						}
					}
				}
			}
		}

		if (twoSt != null) {
			int lotAlong = Level9Layout.LOT_FROM + twoLot * Level9Layout.LOT_W;
			int du = Level9Layout.DOOR_U, pv = Level9Houses.V0 + 6;
			// Street overview with mixed heights, siding colors, mailboxes & buckets
			int[] sc = twoSt.world(-2, lotAlong + 1);
			int[] stgt = twoSt.world(Level9Layout.LOT_NEAR + Level9Houses.V0 + 2, lotAlong + 7);
			snapP1(context, game, "l9_p1_street_twostory", new BlockPos(sc[0], twoFloor + 4, sc[1]),
					new Vec3(stgt[0] + 0.5, twoFloor + 6.5, stgt[1] + 0.5), true);
			// Interior 1F staircase
			int[] lc = twoSt.world(Level9Layout.LOT_NEAR + Level9Houses.V0 + 3, lotAlong + du);
			int[] lt = twoSt.world(Level9Layout.LOT_NEAR + Level9Houses.V0 + 5, lotAlong + 1 + twoW - 3);
			snapP1(context, game, "l9_p1_two_story_stairs", new BlockPos(lc[0], twoFloor + 2, lc[1]),
					new Vec3(lt[0] + 0.5, twoFloor + 4.0, lt[1] + 0.5), false);
			// Interior 1F kitchen from living->kitchen doorway looking diagonally across fridge, stove, counter, table
			int[] kc = twoSt.world(Level9Layout.LOT_NEAR + pv, lotAlong + 4);
			int[] kt = twoSt.world(Level9Layout.LOT_NEAR + pv + 4, lotAlong + 3);
			snapP1(context, game, "l9_p1_kitchen", new BlockPos(kc[0], twoFloor + 2, kc[1]),
					new Vec3(kt[0] + 0.5, twoFloor + 2.6, kt[1] + 0.5), false);
			// Interior 2F bathroom from master_bedroom->upstairs_bath doorway (y0 = 5 => floor + 6)
			int[] bc = twoSt.world(Level9Layout.LOT_NEAR + pv - 1, lotAlong + 4);
			int[] bt = twoSt.world(Level9Layout.LOT_NEAR + pv + 3, lotAlong + 4);
			snapP1(context, game, "l9_p1_upstairs_bath", new BlockPos(bc[0], twoFloor + 6, bc[1]),
					new Vec3(bt[0] + 0.5, twoFloor + 6.8, bt[1] + 0.5), false);
			// Backyard with kettle grill
			int[] yc = twoSt.world(Level9Layout.LOT_NEAR + Level9Houses.D + 2, lotAlong + 6);
			int[] yt = twoSt.world(Level9Layout.LOT_NEAR + Level9Houses.V0 + Level9Houses.DEPTH + 2, lotAlong + 5);
			snapP1(context, game, "l9_p1_yard_grill", new BlockPos(yc[0], twoFloor + 3, yc[1]),
					new Vec3(yt[0] + 0.5, twoFloor + 1.5, yt[1] + 0.5), true);
		}
		if (statueSt != null) {
			int lotAlong = Level9Layout.LOT_FROM + statueLot * Level9Layout.LOT_W;
			int[] tgt = statueSt.world(Level9Layout.LOT_NEAR + statueSv, lotAlong + statueSu);
			int[] cam = statueSt.world(Math.max(1, Level9Layout.LOT_NEAR + statueSv - 3), lotAlong + statueSu + 2);
			snapP1(context, game, "l9_p1_lawn_statue", new BlockPos(cam[0], statueFloor + 2, cam[1]),
					new Vec3(tgt[0] + 0.5, statueFloor + 1.8, tgt[1] + 0.5), false);
		}
		snapCollection(context, game, framesSt, framesLot, framesFloor, "l9_p1_collection_frames");
		snapCollection(context, game, jarsSt, jarsLot, jarsFloor, "l9_p1_collection_jars");
		snapCollection(context, game, clocksSt, clocksLot, clocksFloor, "l9_p1_collection_clocks");

		// Street hydrant & wrong road sign
		BlockPos hydrantCam = null, signCam = null;
		Vec3 hydrantTgt = null, signTgt = null;
		for (int k = 0; k < 200 && (hydrantCam == null || signCam == null); k++) {
			int[] seg = Level9Layout.nearestSegment(seed, px + (k % 15) * 160 - 1100, pz + (k / 15) * 160 - 1100);
			var st = new Level9Layout.Street(seg[0] == 1, seg[1], seg[2], 0, 1, 0, true);
			for (int along = 25; along < Level9Layout.CELL - 25 && (hydrantCam == null || signCam == null); along++) {
				if (hydrantCam == null) {
					int[] hw = st.world(5, along);
					var col = Level9ChunkGenerator.column(seed, hw[0], hw[1], false);
					var stBlock = Level9ChunkGenerator.blockAt(seed, col, col.ground() + 1);
					if (stBlock.getBlock() == Level9Streets.FIRE_HYDRANT.getBlock()) {
						int[] cw = st.world(2, along + 2);
						hydrantCam = new BlockPos(cw[0], col.ground() + 1, cw[1]);
						hydrantTgt = new Vec3(hw[0] + 0.5, col.ground() + 1.6, hw[1] + 0.5);
					}
				}
				if (signCam == null) {
					int[] sw = st.world(6, along);
					var col = Level9ChunkGenerator.column(seed, sw[0], sw[1], false);
					var stBlock = Level9ChunkGenerator.blockAt(seed, col, col.ground() + 1);
					if (stBlock.getBlock() == Level9Streets.WRONG_ROAD_SIGN.getBlock()) {
						int[] cw = st.world(3, along + 2);
						signCam = new BlockPos(cw[0], col.ground() + 1, cw[1]);
						signTgt = new Vec3(sw[0] + 0.5, col.ground() + 1.9, sw[1] + 0.5);
					}
				}
			}
		}
		if (hydrantCam != null) snapP1(context, game, "l9_p1_hydrant", hydrantCam, hydrantTgt, false);
		if (signCam != null) snapP1(context, game, "l9_p1_wrong_sign", signCam, signTgt, false);

		// Roundabout INWARD_HOUSES island
		int ci = Math.floorDiv(px, Level9Layout.CELL), cj = Math.floorDiv(pz, Level9Layout.CELL);
		for (int r = 0; r <= 12; r++) {
			boolean found = false;
			for (int di = -r; di <= r && !found; di++) {
				for (int dj = -r; dj <= r && !found; dj++) {
					if (Math.max(Math.abs(di), Math.abs(dj)) != r) continue;
					if (Level9Streets.crossing(seed, ci + di, cj + dj) == Level9Streets.Crossing.ROUNDABOUT
							&& Level9Streets.islandKind(seed, ci + di, cj + dj) == Level9Streets.IslandKind.INWARD_HOUSES) {
						int cx = (ci + di) * Level9Layout.CELL, cz = (cj + dj) * Level9Layout.CELL;
						int cg = Level9ChunkGenerator.column(seed, cx, cz, false).ground();
						snapP1(context, game, "l9_p1_roundabout_houses", new BlockPos(cx - 10, cg + 8, cz - 10),
								new Vec3(cx + 0.5, cg + 2.5, cz + 0.5), true);
						found = true;
					}
				}
			}
			if (found) break;
		}
	}

	private static void snapCollection(ClientGameTestContext context, TestSingleplayerContext game,
			Level9Layout.Street st, int lot, int floor, String name) {
		if (st == null) return;
		int lotAlong = Level9Layout.LOT_FROM + lot * Level9Layout.LOT_W;
		int[] cam = st.world(Level9Layout.LOT_NEAR + Level9Houses.V0 + 2, lotAlong + Level9Layout.DOOR_U);
		int[] tgt = st.world(Level9Layout.LOT_NEAR + Level9Houses.V0 + 5, lotAlong + 8);
		snapP1(context, game, name, new BlockPos(cam[0], floor + 2, cam[1]),
				new Vec3(tgt[0] + 0.5, floor + 3.0, tgt[1] + 0.5), false);
	}

	private static void snapP1(ClientGameTestContext context, TestSingleplayerContext game, String name,
			BlockPos cam, Vec3 lookAt, boolean fly) {
		game.getServer().runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			level.getChunk(cam);
			p.setGameMode(GameType.CREATIVE);
			p.getAbilities().mayfly = true;
			p.getAbilities().flying = fly;
			p.onUpdateAbilities();
			p.teleportTo(level, cam.getX() + 0.5, cam.getY(), cam.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, lookAt);
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(20);
		shoot(context, game, name);
	}

	/** Phase 2 QA screenshots: upgraded architecture & interiors for all 9 settlements + treehouse bar. */
	private static void upgradeP2(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		snapPlace(context, game, Level9Places.Kind.S93, Level9Places.DOORWAY, -4, 3, Level9Places.DOORWAY, Level9Places.BV0, 3, "l9_p2_s93_ext", false);
		snapPlace(context, game, Level9Places.Kind.S93, 15, 11, 1, 15, 18, 2, "l9_p2_s93_int", false);
		snapPlace(context, game, Level9Places.Kind.CLINIC, Level9Places.DOORWAY, -5, 4, Level9Places.DOORWAY, Level9Places.BV0, 4, "l9_p2_clinic_ext", true);
		snapPlace(context, game, Level9Places.Kind.CLINIC, 15, 14, 1, Level9Places.BU1 - 2, Level9Places.BV0 + 1, 1, "l9_p2_clinic_int", false);
		snapPlace(context, game, Level9Places.Kind.SHOP, 15, 11, 1, 15, 15, 2, "l9_p2_shop_int", false);
		snapPlace(context, game, Level9Places.Kind.AEG, Level9Places.DOORWAY, -5, 4, Level9Places.DOORWAY, Level9Places.BV0, 3, "l9_p2_aeg_ext", true);
		snapPlace(context, game, Level9Places.Kind.S94, 15, 15, -Level9Places.LAB_DEPTH + 1, 18, 16, -Level9Places.LAB_DEPTH + 2, "l9_p2_s94_lab", false);
		snapPlace(context, game, Level9Places.Kind.CANNIBAL, Level9Places.FREEZER_U - 2, Level9Places.FREEZER_V - 3, 1,
				Level9Places.FREEZER_U - 1, Level9Places.FREEZER_V, 2, "l9_p2_cannibal_kitchen", false);
		snapPlace(context, game, Level9Places.Kind.TREEHOUSE, 12, 12, Level9Places.UP + 1, 12, 16, Level9Places.UP + 2, "l9_p2_treehouse_bar", false);
		snapPlace(context, game, Level9Places.Kind.MEGCN, Level9Places.DOORWAY, -5, 6, Level9Places.DOORWAY, 4, 5, "l9_p2_megcn", true);
		snapPlace(context, game, Level9Places.Kind.DAWN, Level9Places.DOORWAY, -5, 6, Level9Places.DOORWAY, 4, 6, "l9_p2_dawn", true);
		server.runOnServer(s -> player(s).getAbilities().flying = false);
	}

	/** Phase 3 QA screenshots: back-band horrors, warped public halls, forest cottage, abandoned post, airport & highway landmarks. */
	private static void upgradeP3(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		long seed = server.computeOnServer(s -> Level9ChunkGenerator.planSeed(((ServerLevel) player(s).level()).getChunkSource().randomState()));
		int[] from = server.computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockZ()});
		int px = from[0], pz = from[1];

		// 1. Back-band horrors (cocoon, clump, playground) + interlocked + 3 warped public variants
		snapBackSite(context, game, seed, px, pz, Level9Sites.Kind.COCOON, Level9Back.DOOR_U, -4, 3, Level9Back.DOOR_U, Level9Back.ROW0_D / 2, 2, "l9_p3_cocoon", true);
		snapBackSite(context, game, seed, px, pz, Level9Sites.Kind.CLUMP, Level9Back.DOOR_U, -4, 3, Level9Back.DOOR_U, Level9Back.ROW0_D / 2, 2, "l9_p3_clump", true);
		snapBackSite(context, game, seed, px, pz, Level9Sites.Kind.PLAYGROUND, Level9Back.DOOR_U, -4, 3, Level9Back.TUBE_U0 + 4, Level9Back.TUBE_V, Level9Back.TUBE_DY, "l9_p3_playground", true);
		snapBackSite(context, game, seed, px, pz, Level9Sites.Kind.INTERLOCKED, Level9Back.DOOR_U, -4, 3, Level9Back.DOOR_U, Level9Back.ROW0_D / 2, 3, "l9_p3_interlocked", true);
		snapWarped(context, game, seed, px, pz, 0, "l9_p3_warped_market");
		snapWarped(context, game, seed, px, pz, 1, "l9_p3_warped_gallery");
		snapWarped(context, game, seed, px, pz, 2, "l9_p3_warped_hall");

		// 2. Old 1600s forest cottage
		BlockPos oldCam = Level9Back.find(seed, px, pz, Level9Sites.Kind.OLD, Level9Back.OLD_W / 2, -5, 3600);
		if (oldCam != null) {
			BlockPos oldTgt = Level9Back.find(seed, px, pz, Level9Sites.Kind.OLD, Level9Back.OLD_W / 2, Level9Back.OLD_D / 2, 3600);
			snapP1(context, game, "l9_p3_old_cottage", oldCam.above(3), Vec3.atCenterOf(oldTgt.above(2)), true);
		}

		// 3. Abandoned forward post on residential lot
		BlockPos postCam = null, postTgt = null;
		for (int k = 0; k < 1600 && postCam == null; k++) {
			int[] seg = Level9Layout.nearestSegment(seed, px + (k % 40) * 160 - 3200, pz + (k / 40) * 160 - 3200);
			for (int side = -1; side <= 1 && postCam == null; side += 2) {
				var st = new Level9Layout.Street(seg[0] == 1, seg[1], seg[2], 0, side, 0, true);
				for (int lot = 0; lot < Level9Layout.LOTS && postCam == null; lot++) {
					if (!Level9Sites.abandonedLot(seed, st, lot)) continue;
					int along = Level9Layout.LOT_FROM + lot * Level9Layout.LOT_W + Level9Layout.DOOR_U;
					int[] wTgt = st.world(Level9Layout.LOT_NEAR + 11, along);
					var cTgt = Level9ChunkGenerator.column(seed, wTgt[0], wTgt[1], false);
					if (cTgt.site() != null && cTgt.site().kind() == Level9Sites.Kind.ABANDONED_POST) {
						int[] wCam = st.world(Level9Layout.LOT_NEAR + 1, along + 2);
						postCam = new BlockPos(wCam[0], cTgt.site().floor() + 2, wCam[1]);
						postTgt = new BlockPos(wTgt[0], cTgt.site().floor() + 2, wTgt[1]);
					}
				}
			}
		}
		if (postCam != null) snapP1(context, game, "l9_p3_abandoned_post", postCam, Vec3.atCenterOf(postTgt), false);

		// 4. Upgraded Airport + Highway Bridge + Highway Camp (and verify exits 283 / 36 when running solo section)
		Level9Layout.Highway road = null;
		for (int i = Math.floorDiv(px, Level9Layout.CELL) - 60; road == null; i++) {
			if (Level9Layout.highwayLine(seed, i)) road = Level9Layout.section(seed, i, Math.floorDiv(pz, 40_000));
		}
		if (road != null) {
			int az = Level9Highway.airportZ(seed, road);
			int doorX = road.line() * Level9Layout.CELL - 1 - 12;
			int lookX = road.line() * Level9Layout.CELL - 1 - (Level9Highway.TERMINAL_FAR - 3);
			int airFloor = server.computeOnServer(s -> Level9ChunkGenerator.column(seed, doorX, az, false).site().floor());
			snapP1(context, game, "l9_p3_airport", new BlockPos(doorX, airFloor + 2, az),
					new Vec3(lookX + 0.5, airFloor + 3.0, az + 0.5), false);

			int bx = road.line() * Level9Layout.CELL + 10;
			BlockPos bridgeCam = null;
			for (int p = 80; p < road.length() - 80 && bridgeCam == null; p += 16) {
				int bz = road.start() + road.dir() * p;
				var col = Level9ChunkGenerator.column(seed, bx, bz, false);
				if (Level9Highway.bridge(seed, col)) {
					bridgeCam = new BlockPos(bx + 2, col.ground() + 5, bz - road.dir() * 8);
					snapP1(context, game, "l9_p3_highway_bridge", bridgeCam, new Vec3(bx - 5.0, col.ground() + 1.0, bz + 0.5), true);
				}
			}

			int campX = road.line() * Level9Layout.CELL - 1 - 10;
			for (int bucket = 0; bucket < 6; bucket++) {
				int cz = road.start() + road.dir() * (bucket * Level9Highway.HUNTER_CAMP_EVERY + Level9Highway.HUNTER_CAMP_EVERY / 2);
				int[] info = Level9Highway.camp(seed, campX, cz);
				if (info != null) {
					var col = Level9ChunkGenerator.column(seed, campX, cz, false);
					if (col.site() != null && col.site().kind() == Level9Sites.Kind.HIGHWAY_CAMP) {
						snapP1(context, game, "l9_p3_highway_camp", new BlockPos(campX + 5, col.site().floor() + 3, cz + 4),
								new Vec3(campX - 1.0, col.site().floor() + 1.5, cz + 0.5), false);
						break;
					}
				}
			}

			if (!TestFilter.section("b09")) {
				if (!listening) {
					listening = true;
					dev.noclip.backrooms.core.LevelExits.onUse((player, level) -> USED.add(level));
				}
				int ax = road.line() * Level9Layout.CELL - 1 - 16;
				BlockPos tube = Level9Back.find(seed, px, pz, Level9Sites.Kind.PLAYGROUND, Level9Back.TUBE_U0 + 3, Level9Back.TUBE_V, 2000);
				server.runOnServer(s -> player(s).setGameMode(GameType.SURVIVAL));
				if (tube != null) {
					expectExit(context, game, "283", new int[] {tube.getX(), tube.getZ()}, tube.getY() + Level9Back.TUBE_DY, null, () -> { });
				}
				expectExit(context, game, "36", new int[] {ax, az}, airFloor + 1, null, () -> { });
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.setGameMode(GameType.CREATIVE);
					p.getAbilities().flying = false;
					p.onUpdateAbilities();
				});
			}
		}
		server.runOnServer(s -> player(s).getAbilities().flying = false);
	}

	private static void snapBackSite(ClientGameTestContext context, TestSingleplayerContext game, long seed, int px, int pz,
			Level9Sites.Kind kind, int cu, int cv, int cdy, int tu, int tv, int tdy, String name, boolean fly) {
		BlockPos cam = Level9Back.find(seed, px, pz, kind, cu, cv, 3000);
		BlockPos tgt = Level9Back.find(seed, px, pz, kind, tu, tv, 3000);
		if (cam != null && tgt != null) {
			snapP1(context, game, name, cam.above(cdy), Vec3.atCenterOf(tgt.above(tdy)), fly);
		}
	}

	private static void snapWarped(ClientGameTestContext context, TestSingleplayerContext game, long seed, int px, int pz,
			int variant, String name) {
		BlockPos cam = Level9Back.findWarped(seed, px, pz, variant, Level9Back.DOOR_U, 3, 4800);
		BlockPos tgt = Level9Back.findWarped(seed, px, pz, variant, 8, 11, 4800);
		if (cam != null && tgt != null) {
			snapP1(context, game, name, cam.above(1), Vec3.atCenterOf(tgt.above(2)), false);
		}
	}

	/** Phase 4 QA: wave streetlight blackout, Site 9.3 short-handed notice & Chief/Recruiter, Shop Manager order, Any E. radar. */
	private static void upgradeP4(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		// 1. Cascading wave streetlight blackout
		int[] waveStats = new int[2];
		BlockPos[] lampTarget = new BlockPos[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
			BlockPos streetLamp = null;
			for (int dx = -200; dx <= 200 && streetLamp == null; dx++) {
				for (int dz = -200; dz <= 200 && streetLamp == null; dz++) {
					var c = Level9ChunkGenerator.column(seed, p.getBlockX() + dx, p.getBlockZ() + dz);
					if (Level9Streets.lampAt(c) && Level9Streets.mode(seed, c.x(), c.z()) == Level9Streets.LampMode.STEADY) {
						streetLamp = new BlockPos(c.x(), c.ground() + 1, c.z());
					}
				}
			}
			if (streetLamp == null) throw new IllegalStateException("No steady lamp near player for wave blackout");
			level.getChunk(streetLamp);
			lampTarget[0] = streetLamp;
			p.setGameMode(GameType.CREATIVE);
			p.teleportTo(level, streetLamp.getX() + 3.0, streetLamp.getY() + 1.5, streetLamp.getZ() + 3.0, java.util.Set.of(), 135, 10, true);
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(20);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			waveStats[0] = Level9Watch.find(level, p.blockPosition(), 40, 10,
					st -> st.is(Level9Blocks.SODIUM_LAMP) && st.getValue(Level9LampBlock.LIT)).size();
			waveStats[1] = Level9Watch.cascadeOut(level, p.position(), 40, 400, true);
			if (waveStats[0] <= 0 || waveStats[1] <= 0) {
				throw new IllegalStateException("Expected lit lamps near " + lampTarget[0] + ", got before=" + waveStats[0] + " queued=" + waveStats[1]);
			}
		});
		context.waitTicks(80);
		shoot(context, game, "l9_p4_wave_blackout");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			int litAfter = Level9Watch.find((ServerLevel) p.level(), p.blockPosition(), 40, 10,
					st -> st.is(Level9Blocks.SODIUM_LAMP) && st.getValue(Level9LampBlock.LIT)).size();
			if (litAfter >= waveStats[0]) {
				throw new IllegalStateException("Cascade wave did not turn off lamps (" + litAfter + " of " + waveStats[0] + ")");
			}
		});

		// 2. Site 9.3 short-handed notice, Chief scavenge supply trade & Recruiter briefing
		Level9Places.Place s93 = visit(context, game, Level9Places.Kind.S93, Level9Places.DOORWAY, -3, 1);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			Level9Camp.setShortHandedNow(level, s93, true);
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
					Vec3.atCenterOf(Level9Camp.pos(level, s93, Level9Places.DOORWAY - 2, 2).above(1)));
			var notices = level.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, Level9Camp.area(level, s93),
					e -> e.entityTags().contains("l9_s93_short_notice"));
			if (notices.isEmpty()) throw new IllegalStateException("Site 9.3 short-handed notice missing");
		});
		context.waitTicks(8);
		shoot(context, game, "l9_p4_s93_short");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			var people = Level9Camp.people(level, s93);
			var chief = people.stream().filter(n -> Level9Camp.is(n, "chief")).findFirst().orElseThrow();
			p.setGameMode(GameType.SURVIVAL);
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 2));
			dev.noclip.backrooms.core.rpg.PlayerRpg.set(p, dev.noclip.backrooms.core.rpg.PlayerRpg.get(p).addSanity(-30.0F));
			float sanityBefore = dev.noclip.backrooms.core.rpg.PlayerRpg.get(p).sanity();
			Level9Camp.interact(p, level, chief, net.minecraft.world.InteractionHand.MAIN_HAND);
			if (dev.noclip.backrooms.core.rpg.PlayerRpg.get(p).sanity() <= sanityBefore) {
				throw new IllegalStateException("Chief supply rest did not restore sanity");
			}
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
			Level9Camp.setShortHandedNow(level, s93, false);
		});
		context.waitTicks(12);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			var recruiter = Level9Camp.people(level, s93).stream().filter(n -> Level9Camp.is(n, "recruiter")).findFirst().orElseThrow();
			Level9Camp.interact(p, level, recruiter, net.minecraft.world.InteractionHand.MAIN_HAND);
			p.setGameMode(GameType.CREATIVE);
		});

		// 3. Village Shop manager rare supply pre-order & collection
		Level9Places.Place shop = visit(context, game, Level9Places.Kind.SHOP, 15, 16, 1);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			var manager = Level9Camp.people(level, shop).stream().filter(n -> Level9Camp.is(n, "manager")).findFirst().orElseThrow();
			dev.noclip.backrooms.core.economy.Economy.giveCoins(p, Level9Camp.ORDER_COINS);
			Level9Camp.interact(p, level, manager, net.minecraft.world.InteractionHand.MAIN_HAND);
			Level9Camp.readyOrderNow(p);
		});
		context.waitTicks(12);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			var manager = Level9Camp.people(level, shop).stream().filter(n -> Level9Camp.is(n, "manager")).findFirst().orElseThrow();
			Level9Camp.interact(p, level, manager, net.minecraft.world.InteractionHand.MAIN_HAND);
			boolean gotApple = p.getInventory().contains(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE));
			if (!gotApple) throw new IllegalStateException("Manager pre-order did not deliver golden apple");
		});

		// 4. Treehouse Any E. live threat radar dialogue
		Level9Places.Place tree = visit(context, game, Level9Places.Kind.TREEHOUSE, 12, 13, Level9Places.UP + 1);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			var anyE = Level9Camp.people(level, tree).stream().filter(n -> Level9Camp.is(n, "any_e")).findFirst().orElseThrow();
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, anyE.getEyePosition());
			Level9Camp.interact(p, level, anyE, net.minecraft.world.InteractionHand.MAIN_HAND);
		});
		context.waitTicks(10);
		shoot(context, game, "l9_p4_any_e");
	}

	private static void snapPlace(ClientGameTestContext context, TestSingleplayerContext game, Level9Places.Kind kind,
			int cu, int cv, int cdy, int tu, int tv, int tdy, String name, boolean fly) {
		Level9Places.Place o = visit(context, game, kind, cu, cv, cdy);
		var server = game.getServer();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.getAbilities().mayfly = true;
			p.getAbilities().flying = fly;
			p.onUpdateAbilities();
			BlockPos cam = Level9Camp.pos((ServerLevel) p.level(), o, cu, cv).above(cdy);
			p.teleportTo((ServerLevel) p.level(), cam.getX() + 0.5, cam.getY(), cam.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
			Vec3 tgt = Vec3.atCenterOf(Level9Camp.pos((ServerLevel) p.level(), o, tu, tv)).add(0, tdy, 0);
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, tgt);
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(12);
		shoot(context, game, name);
	}

	/** B10: Site 9.3 - its people fill in, the scavengers go out and come back (or not, and are replaced), its door leads to M.E.G. */
	private static void b10(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		Level9Places.Place o = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
			Level9Places.Place near = Level9Places.nearest(seed, p.getBlockX(), p.getBlockZ(), Level9Places.Kind.S93);
			if (near == null) throw new IllegalStateException("No outpost near " + p.position());
			BlockPos yard = Level9Camp.pos(level, near, Level9Places.DOORWAY, 5);
			level.getChunk(yard);
			p.setGameMode(GameType.CREATIVE);
			p.teleportTo(level, yard.getX() + 0.5, yard.getY(), yard.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
			return near;
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(60);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(Level9Camp.middle((ServerLevel) p.level(), o)));
		});
		context.waitTicks(5);
		shoot(context, game, "l9_b10_outpost");
		int people = server.computeOnServer(s -> Level9Camp.people((ServerLevel) player(s).level(), o).size());
		if (people != Level9Camp.PLANS.get(Level9Places.Kind.S93).roster().size()) throw new IllegalStateException(people + " of " + Level9Camp.PLANS.get(Level9Places.Kind.S93).roster().size() + " at Site 9.3");
		// the scavengers set off and walk out of sight
		server.runOnServer(s -> Level9Camp.startNow((ServerLevel) player(s).level(), o));
		for (int t = 0; t < 60 * 20 && server.computeOnServer(s -> Level9Camp.awayNow((ServerLevel) player(s).level(), o)) < 2; t += 20) context.waitTicks(20);
		if (server.computeOnServer(s -> Level9Camp.awayNow((ServerLevel) player(s).level(), o)) < 2) {
			throw new IllegalStateException("The scavengers did not get out: " + server.computeOnServer(s -> Level9Camp.leavingOrAway((ServerLevel) player(s).level(), o)));
		}
		// all lost: a lodger takes one place, the other is filled by a newcomer once hurried
		server.runOnServer(s -> Level9Camp.endTripNow((ServerLevel) player(s).level(), o, true));
		context.waitTicks(40);
		long scavengers = server.computeOnServer(s -> Level9Camp.people((ServerLevel) player(s).level(), o).stream()
				.filter(p -> Level9Camp.is(p, "scavenger")).count());
		if (scavengers != 1) throw new IllegalStateException(scavengers + " scavengers after both were lost (a lodger should step up)");
		server.runOnServer(s -> dev.noclip.backrooms.core.people.Newcomers.hurry((ServerLevel) player(s).level()));
		context.waitTicks(60);
		int after = server.computeOnServer(s -> Level9Camp.people((ServerLevel) player(s).level(), o).size());
		if (after != Level9Camp.PLANS.get(Level9Places.Kind.S93).roster().size()) throw new IllegalStateException(after + " at Site 9.3 after the newcomers came");
		// the door: M.E.G.'s, and through it to the headquarters, remembering Level 9
		BlockPos door = server.computeOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			BlockPos d = Level9Camp.pos(level, o, Level9Places.HQ_U, Level9Places.BV1);
			BlockState st = level.getBlockState(d);
			if (!st.is(dev.noclip.backrooms.headquarters.OutpostDoors.DOOR) || !dev.noclip.backrooms.headquarters.OutpostDoorBlock.org(st).equals("meg")) {
				throw new IllegalStateException("Not M.E.G.'s door at " + d + ": " + st);
			}
			return d;
		});
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos front = Level9Camp.pos((ServerLevel) p.level(), o, Level9Places.HQ_U, Level9Places.BV1 - 1);
			p.teleportTo((ServerLevel) p.level(), front.getX() + 0.5, front.getY(), front.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(door));
		});
		context.waitTicks(10);
		shoot(context, game, "l9_b10_hq_door");
		server.runOnServer(s -> player(s).level().getBlockState(door).useWithoutItem(player(s).level(), player(s),
				new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(door), net.minecraft.core.Direction.UP, door, false)));
		context.waitTicks(60);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (!dev.noclip.backrooms.headquarters.Headquarters.is(p.level())) throw new IllegalStateException("Not at the headquarters: " + p.level().dimension());
			if (!Level9.KEY.equals(p.getAttached(dev.noclip.backrooms.headquarters.Headquarters.CAME_FROM))) {
				throw new IllegalStateException("Came from " + p.getAttached(dev.noclip.backrooms.headquarters.Headquarters.CAME_FROM));
			}
		});
	}

	private static void go(ClientGameTestContext context, TestSingleplayerContext game, String key,
			java.util.function.Predicate<MinecraftServer> arrived) {
		game.getServer().runOnServer(s -> LevelExits.use(player(s), key));
		game.getServer().waitFor(arrived, 200);
		game.getConnection().waitForChunksRender();
		context.waitTicks(10);
	}

	private static void expect(MinecraftServer s, Landing kind, Band band) {
		ServerPlayer p = player(s);
		ServerLevel level = (ServerLevel) p.level();
		if (Level9Travel.last(p) != kind) throw new IllegalStateException("Expected a " + kind + " landing, got " + Level9Travel.last(p));
		long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
		Band at = Level9Layout.band(Level9Layout.street(seed, p.getBlockX(), p.getBlockZ()));
		if (at != band) throw new IllegalStateException(kind + " landing in " + at + " at " + p.position());
		if (!level.noCollision(p) || level.noCollision(p, p.getBoundingBox().move(0, -0.2, 0))) {
			throw new IllegalStateException(kind + " landing not standing on ground at " + p.position());
		}
	}

	private static void shoot(ClientGameTestContext context, TestSingleplayerContext game, String name) {
		game.getConnection().waitForChunksRender();
		context.waitTicks(6);
		game.getServer().runCommand("effect give @a minecraft:night_vision 10 0 true");
		context.waitTicks(6);
		context.takeScreenshot(name + "_lit_audit");
		game.getServer().runCommand("effect clear @a minecraft:night_vision");
		context.waitTicks(6);
		context.takeScreenshot(name + "_play");
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
