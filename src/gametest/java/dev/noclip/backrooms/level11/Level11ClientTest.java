package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.TestFilter;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.level11.Level11Layout.Building;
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
 * Level 11 (docs/5-樓層/018-Level11-無盡城市.md): arriving on the capital's boulevard; the world matches the plan;
 * the city from the street, a lobby, an office floor, a flat, the roof by day and by night, a canal. Sections: city,
 * interiors, night.
 */
public final class Level11ClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runOnServer(s -> {
				if (!LevelExits.isOpen("11")) throw new IllegalStateException("Exit key 11 is not open");
				player(s).setInvulnerable(true);
				player(s).setGameMode(GameType.CREATIVE);
			});
			go(context, game, "11", s -> Level11.is(player(s).level()));
			server.runCommand("time set 6000");
			server.runCommand("gamerule advance_time false");
			server.runOnServer(Level11ClientTest::expectBoulevard);
			shoot(context, game, "l11_b02_arrival");
			if (TestFilter.section("city")) city(context, game);
			if (TestFilter.section("interiors")) interiors(context, game);
			if (TestFilter.section("night")) night(context, game);
			if (TestFilter.section("perf")) perf(context, game);
			if (TestFilter.section("monsters")) monsters(context, game);
			if (TestFilter.section("streetshift")) streetshift(context, game);
			if (TestFilter.section("deadcity")) deadcity(context, game);
			if (TestFilter.section("exits")) exits(context, game);
			if (TestFilter.section("scenes")) scenes(context, game);
			if (TestFilter.section("micro")) micro(context, game);
			// last: it ends at M.E.G.'s headquarters
			if (TestFilter.section("bases")) bases(context, game);

			server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
			server.runOnServer(s -> LevelExits.fallInto(player(s), "0"));
			server.waitFor(s -> Level11.active(s) == null, 600);
		}
	}

	static long seed(ServerLevel level) {
		return Level11ChunkGenerator.planSeed(level.getChunkSource().randomState());
	}

	/** B02: the arrival stands on the sidewalk on solid ground, the world as planned around it. */
	private static void expectBoulevard(MinecraftServer s) {
		ServerPlayer p = player(s);
		ServerLevel level = (ServerLevel) p.level();
		if (!level.noCollision(p) || level.noCollision(p, p.getBoundingBox().move(0, -0.2, 0))) {
			throw new IllegalStateException("Arrival not standing on ground at " + p.position());
		}
		if (!Level11Streets.spot(p.getBlockX(), p.getBlockZ()).street()) throw new IllegalStateException("Arrived off the street at " + p.position());
		matchesPlan(level, seed(level), p.blockPosition(), 40, Level11Layout.GROUND - 2, Level11Layout.GROUND + 40);
	}

	/** Every block of a box around a point is what the plan placed (nothing has touched it yet). */
	static void matchesPlan(ServerLevel level, long seed, BlockPos at, int half, int y0, int y1) {
		for (int x = at.getX() - half; x <= at.getX() + half; x += 3) {
			for (int z = at.getZ() - half; z <= at.getZ() + half; z += 3) {
				Level11Plan.ColumnSink c = Level11Plan.column(seed, x, z);
				for (int y = y0; y <= y1; y++) {
					int code = c.at(y);
					BlockState got = level.getBlockState(new BlockPos(x, y, z));
					// beds, props with block entities and doors' other halves may be completed on load; compare blocks only
					if (code == L11.AIR) {
						if (!got.isAir() && !(got.getBlock() instanceof net.minecraft.world.level.block.DoorBlock)
								&& !dev.noclip.backrooms.AfterBeds.differs(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), got)) {
							throw new IllegalStateException("At " + x + "," + y + "," + z + " the world has " + got + ", the plan air");
						}
						continue;
					}
					BlockState want = Level11Blocks.state(code);
					if (got.getBlock() != want.getBlock() && !dev.noclip.backrooms.AfterBeds.differs(want, got)) {
						throw new IllegalStateException("At " + x + "," + y + "," + z + " the world has " + got + ", the plan " + want);
					}
				}
			}
		}
	}

	/** The nearest building of an arch within a few cells, else any tower. */
	static Building tower(long seed, int x, int z, int minFloors) {
		Building best = null;
		double bestD = Double.MAX_VALUE;
		int ci = Level11Layout.cellOf(x), cj = Level11Layout.cellOf(z);
		for (int i = ci - 4; i <= ci + 4; i++) {
			for (int j = cj - 4; j <= cj + 4; j++) {
				for (Building b : Level11Layout.cell(seed, i, j).buildings()) {
					if (!b.arch().tower || b.floors() < minFloors || b.shell()) continue;
					double d = Math.hypot(b.x0() - x, b.z0() - z);
					if (d < bestD) {
						bestD = d;
						best = b;
					}
				}
			}
		}
		if (best == null) throw new IllegalStateException("No tower of " + minFloors + "+ floors near " + x + "," + z);
		return best;
	}

	static Building near(long seed, int x, int z, Level11Layout.Arch arch) {
		int ci = Level11Layout.cellOf(x), cj = Level11Layout.cellOf(z);
		for (int r = 0; r < 12; r++) {
			for (int i = ci - r; i <= ci + r; i++) {
				for (int j = cj - r; j <= cj + r; j++) {
					if (Math.max(Math.abs(i - ci), Math.abs(j - cj)) != r) continue;
					for (Building b : Level11Layout.cell(seed, i, j).buildings()) if (b.arch() == arch && !b.shell() && b.floors() > 4) return b;
				}
			}
		}
		throw new IllegalStateException("No " + arch + " near " + x + "," + z);
	}

	/** Puts the player at x,y,z looking yaw/pitch, the chunk loaded. */
	static void put(MinecraftServer s, double x, double y, double z, float yaw, float pitch) {
		ServerPlayer p = player(s);
		ServerLevel level = (ServerLevel) p.level();
		level.getChunk(BlockPos.containing(x, y, z));
		p.getAbilities().flying = true;
		p.onUpdateAbilities();
		p.teleportTo(level, x, y, z, Set.of(), yaw, pitch, true);
	}

	/** B05–B07: down the boulevard; up at the towers; a crossing; a canal; over the roofs. */
	private static void city(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runOnServer(s -> put(s, -8.5, Level11Layout.GROUND + 2.6, 40.5, 180, -18));
		shoot(context, game, "l11_b05_boulevard_up");
		server.runOnServer(s -> put(s, 0.5, Level11Layout.GROUND + 1.6, 6.5, 0, 0));
		shoot(context, game, "l11_b05_crossing");
		server.runOnServer(s -> {
			// a canal: the nearest x line with one, from the bridge rail looking along it
			int line = Level11Layout.CANAL_AT;
			put(s, line * Level11Layout.P + 0.5, Level11Layout.GROUND + 2.6, 12.5, 0, 12);
		});
		far(context);
		shoot(context, game, "l11_b05_canal");
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			Building b = tower(seed(level), 0, 0, 24);
			int x = b.x0() + 1, z = b.z0() + 1;
			level.getChunk(new BlockPos(x, 0, z));
			int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z);
			put(s, x + 0.5, y + 0.2, z + 0.5, -45, 20);
		});
		far(context);
		shoot(context, game, "l11_b07_rooftops");
		server.runOnServer(s -> put(s, 0.5, Level11Layout.GROUND + 70, 0.5, -30, 22));
		far(context);
		shoot(context, game, "l11_b07_overview");
		// step 3 (silhouettes): the nearest Art Deco or spire tower with a crown, from beside it looking up at its top
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			long seed = seed(level);
			Building best = null;
			for (int r = 0; r <= 12 && best == null; r++) {
				for (int i = -r; i <= r && best == null; i++) {
					for (int j = -r; j <= r && best == null; j++) {
						if (Math.max(Math.abs(i), Math.abs(j)) != r) continue;
						Level11Layout.Cell c = Level11Layout.cell(seed, i, j);
						if (c.site() != null) continue;
						for (Building b : c.buildings()) {
							if ((b.arch() == Level11Layout.Arch.DECO || b.arch() == Level11Layout.Arch.SPIRE) && b.floors() >= 12 && !b.shell()) best = b;
						}
					}
				}
			}
			if (best == null) throw new IllegalStateException("no crowned tower within 12 cells");
			double cx = (best.x0() + best.x1()) / 2.0, cz = (best.z0() + best.z1()) / 2.0;
			put(s, best.x0() - 18.5, best.roofY() - 6, best.z0() - 18.5, -45, -22);
			level.getChunk(BlockPos.containing(cx, 0, cz));
		});
		far(context);
		shoot(context, game, "l11_b07_crown");
	}

	/** Gives the client time to receive and draw what is around a far teleport. */
	static void far(ClientGameTestContext context) {
		context.waitTicks(80);
	}

	/** Stands in a corner of the floor's biggest room of a kind (any if none), looking across it. */
	static String room(MinecraftServer s, Building b, int floor) {
		ServerLevel level = (ServerLevel) player(s).level();
		Level11Floors.Plan plan = Level11Floors.plan(seed(level), b, floor);
		Level11Floors.Room best = null;
		for (Level11Floors.Room r : plan.rooms()) {
			if (r.kind() == Level11Floors.Kind.CORRIDOR) continue;
			if (best == null || r.w() * r.d() > best.w() * best.d()) best = r;
		}
		if (best == null) throw new IllegalStateException("No rooms on floor " + floor + " of " + b);
		double x = b.x0() + best.x0() + 1.5, z = b.z0() + best.z0() + 1.5;
		double tx = b.x0() + best.x1() + 0.5, tz = b.z0() + best.z1() + 0.5;
		float yaw = (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
		put(s, x, b.floorY(floor) + 1, z, yaw, 18);
		return best.kind().name().toLowerCase();
	}
	/** B08–B12: a lobby, an office floor, a flat, the stairwell. */
	private static void interiors(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		Building[] t = new Building[1];
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			t[0] = tower(seed(level), 0, 0, 16);
			Building b = t[0];
			int[] core = Level11Floors.coreBox(b);
			// the lobby, from just inside the entrance
			put(s, b.x0() + b.w() / 2.0, b.floorY(0) + 1, b.z0() + 2.5, 0, 8);
			matchesPlan(level, seed(level), player(s).blockPosition(), 9, b.floorY(0), b.floorY(3));
		});
		shoot(context, game, "l11_b08_lobby");
		for (int floor : new int[] {3, 7, 12}) {
			String kind = server.computeOnServer(s -> room(s, t[0], floor));
			String use = server.computeOnServer(s -> Level11Floors.use(seed((ServerLevel) player(s).level()), t[0], floor)).name().toLowerCase();
			shoot(context, game, "l11_b09_floor" + floor + "_" + use + "_" + kind);
		}
		// a flat and a hotel room, from the nearest buildings that have them
		for (Level11Layout.Arch arch : new Level11Layout.Arch[] {Level11Layout.Arch.RESI_WEST, Level11Layout.Arch.HOTEL}) {
			String kind = server.computeOnServer(s -> {
				ServerLevel level = (ServerLevel) player(s).level();
				Building b = near(seed(level), 0, 0, arch);
				return room(s, b, 4);
			});
			far(context);
			shoot(context, game, "l11_b10_" + arch.name().toLowerCase() + "_" + kind);
		}
		// B10: a hotel bed close up, from beside its foot: the headboard against the wall, both halves there
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			Building b = near(seed(level), 0, 0, Level11Layout.Arch.HOTEL);
			Level11Floors.Plan p = Level11Floors.plan(seed(level), b, 4);
			for (int z = 0; z < p.d(); z++) {
				for (int x = 0; x < p.w(); x++) {
					int c = p.at(1, x, z);
					if (c == L11.AIR || L11.isProp(c) || L11.mat(c).shape != L11.Shape.BED || L11.isTop(c)) continue;
					int foot = L11.opposite(L11.facing(c));
					// two cells past the foot, a little to the side, looking back at the head
					double ex = b.x0() + x + L11.dx(foot) * 3 + 0.5 + L11.dz(foot) * 0.8, ez = b.z0() + z + L11.dz(foot) * 3 + 0.5 + L11.dx(foot) * 0.8;
					float yaw = (float) Math.toDegrees(Math.atan2(-(b.x0() + x + 0.5 - ex), b.z0() + z + 0.5 - ez));
					BlockPos head = new BlockPos(b.x0() + x, b.floorY(4) + 1, b.z0() + z);
					if (!(level.getBlockState(head).getBlock() instanceof dev.noclip.backrooms.core.LongBedBlock)) level.getChunk(head);
					put(s, ex, b.floorY(4) + 1, ez, yaw, 35);
					BlockState got = level.getBlockState(head), tail = level.getBlockState(head.offset(L11.dx(foot), 0, L11.dz(foot)));
					if (!(got.getBlock() instanceof dev.noclip.backrooms.core.LongBedBlock) || tail.getBlock() != got.getBlock()
							|| tail.getValue(dev.noclip.backrooms.core.LongBedBlock.PART) != net.minecraft.world.level.block.state.properties.BedPart.FOOT) {
						throw new IllegalStateException("The hotel bed at " + head + " is " + got + " / " + tail);
					}
					return;
				}
			}
			throw new IllegalStateException("No bed on floor 4 of " + b);
		});
		shoot(context, game, "l11_b10_bed_close");
		server.runOnServer(s -> {
			Building b = t[0];
			int[] core = Level11Floors.coreBox(b);
			put(s, b.x0() + core[0] + 1.5, b.floorY(5) + 1, b.z0() + core[1] + 1.5, 0, -5);
		});
		shoot(context, game, "l11_b08_stairwell");
	}

	/** The city at night (決策 2): lit windows, street lamps. */
	private static void night(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			var clock = level.dimensionType().defaultClock()
					.orElseThrow(() -> new IllegalStateException("Level 11 has no clock: no day and night"));
			s.clockManager().setTotalTicks(clock, 18000);
		});
		context.waitTicks(20);
		// the sky follows the overworld's clock (Fantasy's own clock would stay at dawn)
		float sky = context.computeOnClient(c -> c.level.environmentAttributes()
				.getValue(net.minecraft.world.attribute.EnvironmentAttributes.SKY_LIGHT_FACTOR, c.player.position()));
		if (sky > 0.5F) throw new IllegalStateException("Midnight in Level 11 but the sky is still light: " + sky);
		server.runOnServer(s -> put(s, -8.5, Level11Layout.GROUND + 2.6, 40.5, 180, -12));
		shoot(context, game, "l11_b03_night_street");
		server.runOnServer(s -> put(s, 0.5, Level11Layout.GROUND + 70, 0.5, -30, 22));
		far(context);
		shoot(context, game, "l11_b03_night_overview");
		server.runCommand("time set 6000");
	}

	/**
	 * B04 (附件〈高樓內裝〉第三節): generating fresh towers on the server (full chunks, lit), what the client draws, block
	 * entities, memory. Written to build/level11_perf.txt.
	 */
	private static void perf(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		StringBuilder out = new StringBuilder();
		// three fresh 9x9 areas of the hub's towers, each generated in full one by one; wall-clock time on this machine swings
		// about 2x from run to run (the client renders alongside), so the median area is the number (Level 11's own plan is
		// about 0.5 ms of each chunk: the rest is Minecraft writing and lighting it)
		String gen = server.computeOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			Runtime rt = Runtime.getRuntime();
			System.gc();
			long before = rt.totalMemory() - rt.freeMemory();
			// warm up on other towers first (class loading, the JIT)
			for (int cx = -60; cx < -54; cx++) for (int cz = 60; cz < 66; cz++) level.getChunk(cx, cz);
			int[][] areas = {{40, -40}, {-30, -50}, {50, 20}};
			double[][] stats = new double[areas.length][];
			int entities = 0, chunks = 0;
			for (int a = 0; a < areas.length; a++) {
				java.util.List<Double> ms = new java.util.ArrayList<>();
				for (int cx = areas[a][0]; cx < areas[a][0] + 9; cx++) {
					for (int cz = areas[a][1]; cz < areas[a][1] + 9; cz++) {
						long t = System.nanoTime();
						var chunk = level.getChunk(cx, cz);
						ms.add((System.nanoTime() - t) / 1e6);
						entities += chunk.getBlockEntitiesPos().size();
						chunks++;
					}
				}
				java.util.Collections.sort(ms);
				stats[a] = new double[] {ms.stream().mapToDouble(Double::doubleValue).average().orElse(0), ms.get(ms.size() * 95 / 100)};
			}
			java.util.Arrays.sort(stats, java.util.Comparator.comparingDouble(st -> st[0]));
			System.gc();
			long after = rt.totalMemory() - rt.freeMemory();
			StringBuilder each = new StringBuilder();
			for (double[] st : stats) each.append(String.format(" %.1f/%.1f", st[0], st[1]));
			return String.format("server: 3x81 fresh tower chunks, median area %.1f ms average, %.1f ms p95 (full status, lit; areas avg/p95:%s);"
					+ " %.1f block entities per chunk; heap %+d MB", stats[1][0], stats[1][1], each, entities / (double) chunks, (after - before) >> 20);
		});
		out.append(gen).append('\n');
		// the client in the middle of them: frames over five seconds
		server.runOnServer(s -> put(s, 40 * 16 + 72, Level11Layout.GROUND + 1.6, -40 * 16 + 72, 30, -5));
		far(context);
		game.getConnection().waitForChunksRender();
		int[] fps = new int[5];
		for (int k = 0; k < fps.length; k++) {
			context.waitTicks(20);
			fps[k] = context.computeOnClient(c -> c.getFps());
		}
		String client = context.computeOnClient(c -> "client: view distance " + c.options.getEffectiveRenderDistance() + " chunks, "
				+ "fps " + java.util.Arrays.toString(fps) + " (frame limit " + c.options.framerateLimit().get() + ")");
		out.append(client).append('\n');
		System.out.println("[level11 perf] " + out.toString().replace('\n', ' '));
		try {
			java.nio.file.Files.writeString(java.nio.file.Path.of("level11_perf.txt"), out.toString());
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
		shoot(context, game, "l11_b04_perf");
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
		shootNow(context, game, name);
	}

	/** {@link #shoot} without waiting for every chunk in view to be drawn (the caller has waited). */
	static void shootNow(ClientGameTestContext context, TestSingleplayerContext game, String name) {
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

	/**
	 * B14–B17: each base filled with its people the first time someone comes (主檔第三節 5: four or more), seen from
	 * outside its gate; U.E.C. walks an M.E.G. member back out; through Beta base's door to M.E.G.'s headquarters.
	 */
	private static void bases(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		for (Level11Bases.Base base : Level11Bases.Base.values()) {
			server.runOnServer(s -> {
				ServerLevel level = (ServerLevel) player(s).level();
				Level11Bases.Frame f = Level11Bases.frame(seed(level), base);
				int u = f.w() / 2, v = -6;
				// outside the gate, up a little, looking in
				put(s, f.x(u, v) + 0.5, Level11Layout.GROUND + 4, f.z(u, v) + 0.5, Level11Places.yaw(f.in()), 14);
			});
			int roster = server.computeOnServer(s -> Level11Bases.spots(seed((ServerLevel) player(s).level()), base).size());
			server.waitFor(s -> Level11Camp.people((ServerLevel) player(s).level(), seed((ServerLevel) player(s).level()), base).size() >= roster, 400);
			int n = server.computeOnServer(s -> Level11Camp.people((ServerLevel) player(s).level(), seed((ServerLevel) player(s).level()), base).size());
			if (n < 4 || n != roster) throw new IllegalStateException(base + " has " + n + " people of " + roster);
			shoot(context, game, "l11_b14_base_" + base.name().toLowerCase());
		}
		// B15: on the walkway between Beta base and Amber Camp, looking along it toward the school
		server.runOnServer(s -> {
			int[] w = Level11Bases.walkway(seed((ServerLevel) player(s).level()));
			put(s, w[0] + 0.5, w[3] + 1, w[2] - 2.5, 180, 10);
		});
		far(context);
		shoot(context, game, "l11_b15_walkway");
		// the capital's rations: once a day, with the handbook the first time
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.getInventory().clearContent();
			Level11Camp.ration(p);
			int bread = p.getInventory().countItem(net.minecraft.world.item.Items.BREAD);
			boolean book = p.getInventory().contains(st -> st.is(net.minecraft.world.item.Items.WRITTEN_BOOK));
			Level11Camp.ration(p);
			int again = p.getInventory().countItem(net.minecraft.world.item.Items.BREAD);
			if (bread != 4 || !book || again != 4) throw new IllegalStateException("Rations: " + bread + " bread, handbook " + book + ", then " + again);
		});
		// U.E.C.'s gate: an M.E.G. member stepping inside is walked back out
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			dev.noclip.backrooms.core.org.Orgs.update(p, st -> st.join(dev.noclip.backrooms.core.org.Orgs.book(), "meg"));
			p.setGameMode(GameType.SURVIVAL);
			p.getAbilities().flying = false;
			Level11Bases.Frame f = Level11Bases.frame(seed(level), Level11Bases.Base.UEC);
			p.teleportTo(level, f.x(f.w() / 2, 6) + 0.5, Level11Layout.GROUND + 1, f.z(f.w() / 2, 6) + 0.5, Set.of(), 0, 0, true);
		});
		context.waitTicks(30);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			Level11Bases.Frame f = Level11Bases.frame(seed(level), Level11Bases.Base.UEC);
			int[] local = f.local(p.getBlockX(), p.getBlockZ());
			if (local[1] >= 0) throw new IllegalStateException("An M.E.G. member is still inside Thebes at " + p.blockPosition());
			p.setGameMode(GameType.CREATIVE);
		});
		// Beta base's door: M.E.G.'s, and through it to the headquarters, remembering Level 11
		BlockPos door = server.computeOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			long seed = seed(level);
			Level11Bases.Frame f = Level11Bases.frame(seed, Level11Bases.Base.BETA);
			for (int u = 0; u < f.w(); u++) {
				for (int v = 0; v < f.d(); v++) {
					BlockPos at = new BlockPos(f.x(u, v), Level11Layout.GROUND + 1, f.z(u, v));
					level.getChunk(at);
					BlockState st = level.getBlockState(at);
					if (st.is(dev.noclip.backrooms.headquarters.OutpostDoors.DOOR)) {
						if (!dev.noclip.backrooms.headquarters.OutpostDoorBlock.org(st).equals("meg")) throw new IllegalStateException("Not M.E.G.'s door: " + st);
						return at;
					}
				}
			}
			throw new IllegalStateException("No headquarters door in Beta base");
		});
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			Level11Bases.Frame f = Level11Bases.frame(seed(level), Level11Bases.Base.BETA);
			int[] local = f.local(door.getX(), door.getZ());
			put(s, f.x(local[0], local[1] - 3) + 0.5, door.getY(), f.z(local[0], local[1] - 3) + 0.5, Level11Places.yaw(f.in()), 5);
		});
		far(context);
		shoot(context, game, "l11_b15_hq_door");
		server.runOnServer(s -> player(s).level().getBlockState(door).useWithoutItem(player(s).level(), player(s),
				new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(door), net.minecraft.core.Direction.UP, door, false)));
		context.waitTicks(60);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (!dev.noclip.backrooms.headquarters.Headquarters.is(p.level())) throw new IllegalStateException("Not at the headquarters: " + p.level().dimension());
			if (!Level11.KEY.equals(p.getAttached(dev.noclip.backrooms.headquarters.Headquarters.CAME_FROM))) {
				throw new IllegalStateException("Came from " + p.getAttached(dev.noclip.backrooms.headquarters.Headquarters.CAME_FROM));
			}
		});
	}

	private static final java.util.Set<String> USED = java.util.concurrent.ConcurrentHashMap.newKeySet();
	private static boolean listening;

	private static void expectUsed(MinecraftServer s, String key) {
		if (!USED.contains(key)) throw new IllegalStateException("Level " + key + " was not tried; tried " + USED);
	}

	private static void survival(MinecraftServer s) {
		ServerPlayer p = player(s);
		p.setGameMode(GameType.SURVIVAL);
		p.getAbilities().flying = false;
		p.onUpdateAbilities();
	}

	/** Back to Level 11 and creative, after a way out really led somewhere. */
	private static void back(ClientGameTestContext context, TestSingleplayerContext game) {
		game.getServer().runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
		go(context, game, "11", s -> Level11.is(player(s).level()));
		game.getServer().runCommand("time set 6000");
	}

	/**
	 * B19–B20: the exit street (barricades, memorial, words), a shop door on it, Beta base's Level 115 sign, a park's
	 * thicket, a passive exit's warning called off by stepping away and then taking you, none in a base; and the two
	 * ways out that lead somewhere built: the dead city's manhole to Level 2, the trail to Level 10.
	 */
	private static void exits(ClientGameTestContext context, TestSingleplayerContext game) {
		if (!listening) {
			listening = true;
			LevelExits.onUse((player, level) -> USED.add(level));
		}
		var server = game.getServer();
		// the exit street, from outside its north barricade
		server.runOnServer(s -> {
			int[] b = Level11Exits.streetBox();
			put(s, Level11Exits.STREET_LINE * Level11Layout.P + 0.5, Level11Layout.GROUND + 3, b[1] - 8.5, 0, 12);
		});
		far(context);
		context.waitTicks(40);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			var hints = p.level().getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, p.getBoundingBox().inflate(16),
					e -> e.entityTags().contains(dev.noclip.backrooms.core.ExitSigns.TAG));
			if (hints.size() < 2) throw new IllegalStateException("Only " + hints.size() + " words by the exit street at " + p.position());
		});
		shoot(context, game, "l11_b19_exit_street");

		// a shop door on it
		USED.clear();
		String shop = server.computeOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			long seed = seed(level);
			for (var b : Level11Layout.cell(seed, Level11Exits.STREET_LINE, Level11Exits.STREET_J0 + 1).buildings()) {
				String key = Level11Exits.doorKey(seed, b);
				if (key == null) continue;
				int[] door = Level11Places.door(b);
				int x = door[0] - L11.dx(b.front()) * 5, z = door[1] - L11.dz(b.front()) * 5;
				if (!Level11Exits.inDoorway(b, x, Level11Layout.GROUND + 1, z)) throw new IllegalStateException("Not a doorway: " + x + "," + z + " of " + b);
				put(s, x + 0.5, Level11Layout.GROUND + 1, z + 0.5, Level11Places.yaw(b.front()), 0);
				survival(s);
				return key;
			}
			throw new IllegalStateException("No exit shop on the exit street");
		});
		context.waitTicks(50);
		server.runOnServer(s -> expectUsed(s, shop));

		// Beta base's sign to Level 115
		USED.clear();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			Level11Bases.Frame f = Level11Bases.frame(seed(level), Level11Bases.Base.BETA);
			for (int u = 0; u < f.w(); u++) {
				BlockPos at = new BlockPos(f.x(u, 1), Level11Layout.GROUND + 1, f.z(u, 1));
				level.getChunk(at);
				BlockState st = level.getBlockState(at);
				if (st.getBlock() instanceof Level11ExitBlock) {
					put(s, f.x(u - 3, -4) + 0.5, Level11Layout.GROUND + 4, f.z(u - 3, -4) + 0.5, Level11Places.yaw(f.in()) + 25, 30);
					st.useWithoutItem(level, p, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false));
					return;
				}
			}
			throw new IllegalStateException("No exit sign in Beta base");
		});
		server.runOnServer(s -> expectUsed(s, "115"));
		shoot(context, game, "l11_b19_sign_115");

		// a park's thicket
		USED.clear();
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			long seed = seed(level);
			for (int i = -12; i <= 12; i++) {
				for (int j = -12; j <= 12; j++) {
					int[] t = Level11Exits.thicket(seed, Level11Layout.cell(seed, i, j));
					if (t == null) continue;
					put(s, t[0] + 0.5, Level11Layout.GROUND + 1, t[1] + 0.5, 0, 0);
					survival(s);
					return;
				}
			}
			throw new IllegalStateException("No thicket");
		});
		context.waitTicks(20 * (Level11ExitWatch.ZONE_SECONDS + 2));
		server.runOnServer(s -> expectUsed(s, "63"));

		// passive (決策 4): indoors, a warning; stepping out calls it off; staying, it takes you; never in a base
		USED.clear();
		Level11ExitWatch.passiveScale = 1e7;
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			Level11Bases.Frame f = Level11Bases.frame(seed(level), Level11Bases.Base.BETA);
			int u = f.w() / 2, v = f.d() - 6;
			put(s, f.x(u, v) + 0.5, Level11Layout.GROUND + 1, f.z(u, v) + 0.5, 0, 0);
			survival(s);
		});
		context.waitTicks(60);
		server.runOnServer(s -> {
			if (Level11ExitWatch.pending(player(s)) != null || !USED.isEmpty()) throw new IllegalStateException("A passive exit inside Beta base: " + USED);
		});
		int[] lobby = server.computeOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			long seed = seed(level);
			for (int i = -6; i <= 6; i++) {
				for (var b : Level11Layout.cell(seed, i, -2).buildings()) {
					if (b.shell() || Level11Exits.doorKey(seed, b) != null) continue;
					int[] door = Level11Places.door(b);
					int x = door[0] - L11.dx(b.front()) * 7, z = door[1] - L11.dz(b.front()) * 7;
					if (!b.contains(x, z) || !Level11Exits.passiveAllowed(x, z)) continue;
					return new int[] {x, z, door[0] + L11.dx(b.front()) * 4, door[1] + L11.dz(b.front()) * 4};
				}
			}
			throw new IllegalStateException("No lobby to wait in");
		});
		server.runOnServer(s -> put(s, lobby[0] + 0.5, Level11Layout.GROUND + 1, lobby[1] + 0.5, 0, 0));
		server.runOnServer(Level11ClientTest::survival);
		server.waitFor(s -> Level11ExitWatch.pending(player(s)) != null, 100);
		// out of the building before the warning runs out: nothing happens
		server.runOnServer(s -> put(s, lobby[2] + 0.5, Level11Layout.GROUND + 1, lobby[3] + 0.5, 0, 0));
		server.runOnServer(Level11ClientTest::survival);
		context.waitTicks(20 * (Level11Exits.WARNING_SECONDS + 2));
		server.runOnServer(s -> {
			if (USED.contains("178")) throw new IllegalStateException("Taken after stepping out: " + USED);
		});
		// back in, and staying
		server.runOnServer(s -> put(s, lobby[0] + 0.5, Level11Layout.GROUND + 1, lobby[1] + 0.5, 0, 0));
		server.runOnServer(Level11ClientTest::survival);
		server.waitFor(s -> USED.contains("178"), 20 * (Level11Exits.WARNING_SECONDS + 6));
		Level11ExitWatch.passiveScale = 1;
		server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));

		// the dead city's open manhole, down to Level 2
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			long seed = seed(level);
			for (int line = 0; line <= 70; line++) {
				for (int k = 48; k <= 90; k++) {
					int x = line * Level11Layout.P, z = k * Level11Layout.P + Level11Layout.P / 2;
					if (!"2".equals(Level11Exits.manhole(seed, x, z))) continue;
					put(s, x + 3.5, Level11Layout.GROUND + 2, z + 0.5, 90, 40);
					return;
				}
			}
			throw new IllegalStateException("No manhole to Level 2");
		});
		far(context);
		shoot(context, game, "l11_b19_manhole");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo((ServerLevel) p.level(), p.getX() - 3, Level11Layout.GROUND - 3, p.getZ(), Set.of(), 0, 0, true);
			survival(s);
		});
		server.waitFor(s -> dev.noclip.backrooms.core.BackroomsDimensions.is(player(s).level(), "2"), 200);
		back(context, game);

		// the trail to Level 10: most of it walked, the last steps on foot
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			Level11Exits.Trail t = Level11Exits.trailTo10(seed(level));
			put(s, t.line() * Level11Layout.P + 0.5, Level11Layout.GROUND + 2, t.z0() + 20.5, 0, 10);
		});
		far(context);
		shoot(context, game, "l11_b19_trail_mouth");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Level11Exits.Trail t = Level11Exits.trailTo10(seed((ServerLevel) p.level()));
			Level11ExitWatch.setWalk(p, "10", new dev.noclip.backrooms.core.RoadWalk.Walk("10".hashCode(), t.length() * 0.3, t.length() - 3, 0));
			put(s, t.line() * Level11Layout.P + 0.5, Level11Layout.GROUND + 1, t.z1() - 0.5, 0, 0);
			survival(s);
		});
		server.waitFor(s -> dev.noclip.backrooms.core.BackroomsDimensions.is(player(s).level(), "10"), 200);
		back(context, game);
	}

	/** B18: Level 11 effect (calm until hurt; only that mob attacks) and U.E.C. guards shooting entities near Thebes. */
	private static void monsters(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		var diffBefore = new net.minecraft.world.Difficulty[1];
		var h1 = new dev.noclip.backrooms.monsters.hound.Hound[1];
		var h2 = new dev.noclip.backrooms.monsters.hound.Hound[1];
		server.runOnServer(s -> {
			diffBefore[0] = s.getWorldData().getDifficulty();
			s.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
			ServerLevel level = (ServerLevel) player(s).level();
			put(s, -8.5, Level11Layout.GROUND + 1, 80.5, 0, 0);
			survival(s);
			player(s).setInvulnerable(false);
			h1[0] = dev.noclip.backrooms.monsters.Monsters.HOUND.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
			h2[0] = dev.noclip.backrooms.monsters.Monsters.HOUND.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
			h1[0].snapTo(-8.5, Level11Layout.GROUND + 1, 86.5, 180, 0);
			h2[0].snapTo(-6.5, Level11Layout.GROUND + 1, 86.5, 180, 0);
			level.addFreshEntity(h1[0]);
			level.addFreshEntity(h2[0]);
			h1[0].addTag(Level11Monsters.TAG);
			h2[0].addTag(Level11Monsters.TAG);
		});
		context.waitTicks(35);
		server.runOnServer(s -> {
			if (!h1[0].isAlive() || !h2[0].isAlive()) throw new IllegalStateException("Hounds missing before provoke");
			if (h1[0].getTarget() != null || h2[0].getTarget() != null) {
				throw new IllegalStateException("Unprovoked hound targeted player: " + h1[0].getTarget() + " / " + h2[0].getTarget());
			}
			// Provoking h1 makes only h1 attack; h2 keeps its own calm
			h1[0].hurtServer((ServerLevel) h1[0].level(), player(s).damageSources().playerAttack(player(s)), 1.0F);
		});
		context.waitTicks(20);
		server.runOnServer(s -> {
			if (h1[0].getTarget() != player(s)) throw new IllegalStateException("Provoked hound did not target player: " + h1[0].getTarget());
			if (h2[0].getTarget() != null) throw new IllegalStateException("Calm second hound joined the grudge");
			h1[0].discard();
			h2[0].discard();
			player(s).setInvulnerable(true);
		});
		// U.E.C. guards shoot a hound spawned outside Thebes's wall
		var uecHound = new dev.noclip.backrooms.monsters.hound.Hound[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			Level11Bases.Frame f = Level11Bases.frame(seed((ServerLevel) p.level()), Level11Bases.Base.UEC);
			int u = f.w() / 2;
			put(s, f.x(u, -4) + 0.5, Level11Layout.GROUND + 4, f.z(u, -4) + 0.5, Level11Places.yaw(f.in()), 12);
		});
		far(context);
		server.waitFor(s -> !Level11Camp.people((ServerLevel) player(s).level(), seed((ServerLevel) player(s).level()), Level11Bases.Base.UEC).isEmpty(), 400);
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			Level11Bases.Frame f = Level11Bases.frame(seed(level), Level11Bases.Base.UEC);
			int u = f.w() / 2;
			uecHound[0] = dev.noclip.backrooms.monsters.Monsters.HOUND.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
			uecHound[0].snapTo(f.x(u, -2) + 0.5, Level11Layout.GROUND + 1, f.z(u, -2) + 0.5, 0, 0);
			level.addFreshEntity(uecHound[0]);
			uecHound[0].addTag(Level11Monsters.TAG);
		});
		server.waitFor(s -> !uecHound[0].isAlive(), 200);
		server.runOnServer(s -> s.setDifficulty(diffBefore[0], true));
	}

	/** B21: pushing a 12-part car moves all 12 parts one block; streetscape shifts only when nobody looks. */
	private static void streetshift(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		BlockPos origin = new BlockPos(-4, Level11Layout.GROUND + 1, 90);
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			put(s, -3.5, Level11Layout.GROUND + 1, 88.5, 0, 0);
			Level11CarBlock car = (Level11CarBlock) Level11Blocks.block(L11.Mat.CAR_SEDAN);
			for (int p = 0; p < car.parts(); p++) {
				BlockPos at = car.cell(origin, net.minecraft.core.Direction.NORTH, p);
				level.setBlock(at, car.defaultBlockState().setValue(Level11CarBlock.FACING, net.minecraft.core.Direction.NORTH)
						.setValue(Level11CarBlock.PART, p), net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
			}
			// Sneak + push south (+Z)
			if (!Level11CarBlock.tryPush(level, car, origin, net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.SOUTH)) {
				throw new IllegalStateException("Car failed to push forward at " + origin);
			}
			for (int p = 0; p < car.parts(); p++) {
				BlockPos moved = car.cell(origin.south(), net.minecraft.core.Direction.NORTH, p);
				BlockState got = level.getBlockState(moved);
				if (!got.is(car) || got.getValue(Level11CarBlock.PART) != p) {
					throw new IllegalStateException("Car part " + p + " missing at " + moved + ": " + got);
				}
			}
			if (!level.getBlockState(origin).isAir()) throw new IllegalStateException("Old car origin not cleared");
		});
		// Unseen shift: looking at a spot 30 blocks away refuses; turning away allows shifting
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			for (int cx = -3; cx <= 3; cx++) for (int cz = -3; cz <= 3; cz++) level.getChunk((-8 >> 4) + cx, (120 >> 4) + cz);
			put(s, -8.5, Level11Layout.GROUND + 1.6, 120.5, 0, 0);
			BlockPos target = new BlockPos(-8, Level11Layout.GROUND + 1, 150);
			if (Level11StreetShift.nobodyLooking(level, target)) {
				throw new IllegalStateException("Expected player to be looking at " + target);
			}
			put(s, -8.5, Level11Layout.GROUND + 1.6, 120.5, 180, 0);
			if (!Level11StreetShift.nobodyLooking(level, target)) {
				throw new IllegalStateException("Expected target behind player to be out of view");
			}
			if (!Level11StreetShift.tryShift(level, player(s), Level11StreetShift.ShiftKind.ROADWORK)) {
				throw new IllegalStateException("Unseen roadwork shift failed near " + player(s).blockPosition());
			}
		});
	}

	/** B22: Dead City gravity zone, beacon jamming, plant withering, pollution sanity drain, and narrow-gap exit 12. */
	private static void deadcity(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		if (!listening) {
			listening = true;
			LevelExits.onUse((player, level) -> USED.add(level));
		}
		int prevWither = Level11DeadCity.witherTicks;
		int prevPollute = Level11DeadCity.pollutionSeconds;
		Level11DeadCity.witherTicks = 20;
		Level11DeadCity.pollutionSeconds = 2;
		try {
			// 1. Deep dead city (> 3800 blocks): beacon jammed, plant withers, pollution drains sanity
			BlockPos[] plantPos = new BlockPos[1];
			float[] sanityBefore = new float[1];
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				ServerLevel level = (ServerLevel) p.level();
				long seed = seed(level);
				int sx = 61 * Level11Layout.P;
				for (int ci = 61; ci < 75; ci++) {
					int tx = ci * Level11Layout.P;
					if (Level11DeadCity.gravityAt(seed, tx, Level11Layout.GROUND + 1, 0) == null) {
						sx = tx;
						break;
					}
				}
				put(s, sx + 0.5, Level11Layout.GROUND + 1, 0.5, 0, 0);
				survival(s);
				sanityBefore[0] = dev.noclip.backrooms.core.rpg.PlayerRpg.get(p).sanity();
				// Plant a dandelion on dirt right next to player on the open intersection
				BlockPos ground = new BlockPos(sx + 1, Level11Layout.GROUND, 2);
				level.getChunk(ground);
				level.setBlock(ground, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 3);
				plantPos[0] = ground.above();
				level.setBlock(plantPos[0].above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
				level.setBlock(plantPos[0], net.minecraft.world.level.block.Blocks.DANDELION.defaultBlockState(), 3);
				// Try placing mapping beacon: must be blocked in deep dead city
				p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(dev.noclip.backrooms.core.field.FieldKit.BEACON));
				net.minecraft.world.InteractionResult res = p.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(
						p, net.minecraft.world.InteractionHand.MAIN_HAND,
						new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(ground), net.minecraft.core.Direction.UP, ground, false)));
				if (res != net.minecraft.world.InteractionResult.FAIL) {
					throw new IllegalStateException("Beacon should be jammed in deep dead city, got " + res);
				}
				p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
			});
			far(context);
			server.waitFor(s -> player(s).level().getBlockState(plantPos[0]).is(Level11Blocks.block(L11.Mat.DRY_SHRUB)), 200);
			context.waitTicks(120);
			server.runOnServer(s -> {
				float after = dev.noclip.backrooms.core.rpg.PlayerRpg.get(player(s)).sanity();
				if (after >= sanityBefore[0]) {
					throw new IllegalStateException("Dead city pollution did not drain sanity: " + sanityBefore[0] + " -> " + after);
				}
			});
			// 2. Gravity anomaly zone check + narrow gap exit 12
			USED.clear();
			server.runOnServer(s -> {
				ServerLevel level = (ServerLevel) player(s).level();
				long seed = seed(level);
				dev.noclip.backrooms.core.gravity.GravityZones.Zone gz = null;
				for (int i = 55; i < 85 && gz == null; i++) {
					for (int j = 0; j < 25 && gz == null; j++) {
						gz = Level11DeadCity.gravityAt(seed, i * Level11Layout.P + 32, Level11Layout.GROUND + 1, j * Level11Layout.P + 32);
					}
				}
				if (gz == null) throw new IllegalStateException("No gravity zone in dead city");
				var pull = dev.noclip.backrooms.core.gravity.GravityZones.at(level, gz.box().getCenter());
				if (pull.normal()) throw new IllegalStateException("Expected non-normal gravity in " + gz);
				// Narrow gap exit 12: preload chunk while creative, verify standable, then test trigger
				for (int x = 3200; x < 3500; x++) {
					for (int z = 0; z < 200; z++) {
						if (Level11DeadCity.isNarrowGap(seed, x, Level11Layout.GROUND + 1, z)) {
							BlockPos gp = new BlockPos(x, Level11Layout.GROUND + 1, z);
							level.getChunk(gp);
							if (!level.getBlockState(gp.below()).blocksMotion() || !level.getBlockState(gp).isAir()) continue;
							put(s, x + 0.5, Level11Layout.GROUND + 1.05, z + 0.5, 0, 0);
							survival(s);
							return;
						}
					}
				}
				throw new IllegalStateException("No narrow gap in dead city");
			});
			far(context);
			server.waitFor(s -> USED.contains("12"), 240);
			server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
		} finally {
			Level11DeadCity.witherTicks = prevWither;
			Level11DeadCity.pollutionSeconds = prevPollute;
		}
	}

	/** B23–B25: shoots every selected reference scene (or -Pscene=W01) and checks no shot is all black or all sky. */
	private static void scenes(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		String only = System.getenv("NOCLIP_SCENE");
		int view = context.computeOnClient(c -> c.options.renderDistance().get());
		for (Level11Scenes.Scene scene : Level11Scenes.all()) {
			if (only != null && !only.isBlank() && !java.util.Arrays.asList(only.toUpperCase(java.util.Locale.ROOT).split(",")).contains(scene.id())) continue;
			context.runOnClient(c -> {
				c.options.fov().set(Math.round(scene.fov()));
				c.options.renderDistance().set(scene.view());
				// the server sends as far as the client asks for (its client information), not just its own distance
				c.options.broadcastOptions();
			});
			server.runOnServer(s -> {
				s.getPlayerList().setViewDistance(scene.view());
				((ServerLevel) player(s).level()).getChunkSource().setViewDistance(scene.view());
			});
			if (scene.id().equals("W07")) {
				String[] names = {"w07_1921", "w07_1966", "w07_2011"};
				for (int era = 0; era < 3; era++) {
					int e = era;
					server.runOnServer(s -> {
						ServerLevel level = (ServerLevel) player(s).level();
						long seed = seed(level);
						double[] cam = scene.camera(seed);
						put(s, cam[0], cam[1], cam[2], scene.yaw(), scene.pitch());
						Level11Scenes.applyEra(level, seed, e);
						level.dimensionType().defaultClock().ifPresent(c -> s.clockManager().setTotalTicks(c, scene.time()));
					});
					far(context);
					context.waitTicks(60);
					shootScene(context, game, "l11_scene_" + names[era], false);
				}
				continue;
			}
			server.runOnServer(s -> {
				ServerLevel level = (ServerLevel) player(s).level();
				long seed = seed(level);
				double[] cam = scene.camera(seed);
				put(s, cam[0], cam[1], cam[2], scene.yaw(), scene.pitch());
				level.dimensionType().defaultClock().ifPresent(c -> s.clockManager().setTotalTicks(c, scene.time()));
			});
			far(context);
			// waitForChunksRender never settles once the view distance has been changed (the ring at the edge keeps
			// loading): wait for the chunks under the scene's buildings instead, then a fixed while to draw them
			{
				// every building of the scene has reached the client, then a while to draw them
				java.util.List<long[]> spots = new java.util.ArrayList<>();
				server.runOnServer(s -> {
					long seed = seed((ServerLevel) player(s).level());
					for (int i = scene.i(); i <= scene.i() + scene.spanI(); i++) {
						for (int j = scene.j(); j <= scene.j() + scene.spanJ(); j++) {
							for (Building b : Level11Layout.cell(seed, i, j).buildings()) {
								for (int x = b.x0(); x <= b.x1() + 15; x += 16) {
									for (int z = b.z0(); z <= b.z1() + 15; z += 16) spots.add(new long[] {Math.min(x, b.x1()) >> 4, Math.min(z, b.z1()) >> 4});
								}
							}
						}
					}
				});
				// only what the round view reaches
				context.waitFor(c -> c.level != null && spots.stream().filter(p -> Math.hypot(p[0] - (c.player.getBlockX() >> 4), p[1] - (c.player.getBlockZ() >> 4))
						< scene.view() - 1).allMatch(p -> c.level.getChunkSource().getChunk((int) p[0], (int) p[1],
						net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false) instanceof net.minecraft.world.level.chunk.LevelChunk lc
						&& !(lc instanceof net.minecraft.world.level.chunk.EmptyLevelChunk)), 6000);
				context.waitTicks(scene.view() > 24 ? 400 : scene.view() > 12 ? 200 : 60);  // far scenes keep meshing after their chunks load
			}
			shootScene(context, game, "l11_scene_" + scene.id().toLowerCase(java.util.Locale.ROOT), false);
		}
		int view0 = view;
		context.runOnClient(c -> {
			c.options.fov().set(70);
			c.options.renderDistance().set(view0);
			c.options.broadcastOptions();
		});
		server.runOnServer(s -> s.getPlayerList().setViewDistance(view0));
		server.runCommand("time set 6000");
	}

	/** B26: capital board + bed + Amber tips + outpost receipt + stamped coin + scene spot + 8 micro-events. */
	private static void micro(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		// 1) Capital: bed restores sanity without touching respawn; notice board opens l11_capital + missing list
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			BlockPos mid = Level11Camp.middle(seed(level), Level11Bases.Base.CAPITAL);
			put(s, mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5, 0, 0);
			var beforeRespawn = p.getRespawnConfig();
			dev.noclip.backrooms.core.rpg.PlayerRpg.drainSanity(p, 25.0F);
			float drained = dev.noclip.backrooms.core.rpg.PlayerRpg.get(p).sanity();
			if (!Level11Camp.restCapitalBed(level, p)) throw new IllegalStateException("Capital bed rest failed");
			float restored = dev.noclip.backrooms.core.rpg.PlayerRpg.get(p).sanity();
			if (restored <= drained) throw new IllegalStateException("Sanity did not rise: " + drained + " -> " + restored);
			if (Level11Camp.restCapitalBed(level, p)) throw new IllegalStateException("Capital bed cooldown ignored");
			var afterRespawn = p.getRespawnConfig();
			if (!java.util.Objects.equals(beforeRespawn, afterRespawn)) throw new IllegalStateException("Capital bed changed respawn!");

			Level11Camp.openNoticeBoard(level, p, p.blockPosition());
		});
		context.waitTicks(20);
		context.runOnClient(client -> {
			var screen = client.gui.screen();
			if (!(screen instanceof dev.noclip.backrooms.core.org.OrgScreen os) || !"l11_capital".equals(os.org())) {
				throw new IllegalStateException("Expected l11_capital OrgScreen, got " + screen);
			}
			screen.onClose();
		});
		// 2) Amber Camp & Beta/BNTG: wait for people, talk to teacher, get outpost receipt + BNTG coin, check favor stays 0
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.getInventory().clearContent();
			BlockPos amberMid = Level11Camp.middle(seed((ServerLevel) p.level()), Level11Bases.Base.AMBER);
			put(s, amberMid.getX() + 0.5, amberMid.getY(), amberMid.getZ() + 0.5, 0, 0);
		});
		server.waitFor(s -> Level11Camp.people((ServerLevel) player(s).level(), seed((ServerLevel) player(s).level()), Level11Bases.Base.AMBER).size() >= 4, 400);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			var teacher = Level11Camp.people(level, seed(level), Level11Bases.Base.AMBER).stream()
					.filter(npc -> Level11Camp.is(npc, "l11_amber_teacher")).findFirst()
					.orElseThrow(() -> new IllegalStateException("No Amber teacher found"));
			if (Level11Camp.interactPerson(level, p, teacher) != net.minecraft.world.InteractionResult.SUCCESS) {
				throw new IllegalStateException("Amber teacher did not answer tip");
			}
			BlockPos bntgMid = Level11Camp.middle(seed(level), Level11Bases.Base.BNTG);
			put(s, bntgMid.getX() + 0.5, bntgMid.getY(), bntgMid.getZ() + 0.5, 0, 0);
		});
		server.waitFor(s -> Level11Camp.people((ServerLevel) player(s).level(), seed((ServerLevel) player(s).level()), Level11Bases.Base.BNTG).size() >= 5, 400);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			var npc = Level11Camp.people(level, seed(level), Level11Bases.Base.BNTG).getFirst();
			Level11Camp.interactPerson(level, p, npc);
			if (!p.getInventory().contains(st -> st.is(Level11Blocks.OUTPOST_RECEIPT))) {
				throw new IllegalStateException("Outpost NPC did not hand out outpost receipt");
			}
			if (!p.getInventory().contains(st -> st.is(Level11Blocks.STAMPED_COIN))) {
				throw new IllegalStateException("BNTG NPC did not hand out stamped coin");
			}
			var cap = dev.noclip.backrooms.core.org.Orgs.get("l11_capital");
			var before = dev.noclip.backrooms.core.org.Orgs.standing(p);
			if (before.jobState(cap, cap.job("deliver_outpost"), level.getGameTime()) != dev.noclip.backrooms.core.org.OrgStanding.JobState.OPEN) {
				throw new IllegalStateException("Capital deliver_outpost should be OPEN to outsiders");
			}
			var after = before.complete(dev.noclip.backrooms.core.org.Orgs.book(), cap, cap.job("deliver_outpost"), level.getGameTime());
			if (after.favor("l11_capital") != 0) throw new IllegalStateException("Capital favor must stay 0");
		});
		// 3) Exit street scene spot for Polaroid camera + micro-events (missing list & 120-tick blackout restore)
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			int[] sb = Level11Exits.streetBox();
			int midX = Level11Exits.STREET_LINE * Level11Layout.P;
			put(s, midX + 0.5, Level11Layout.GROUND + 1, sb[1] + 1.5, 0, 40);
			level.getChunk(BlockPos.containing(midX, Level11Layout.GROUND + 1, sb[1] + 3));
		});
		context.waitTicks(20);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			int[] sb = Level11Exits.streetBox();
			int midX = Level11Exits.STREET_LINE * Level11Layout.P;
			var target = new net.minecraft.world.phys.Vec3(midX + 0.5, Level11Layout.GROUND + 0.5, sb[1] + 3.5);
			var eye = p.getEyePosition();
			var spot = Level11Micro.sceneSpot(level, p, eye, target.subtract(eye));
			if (spot == null || !"l11_exit".equals(spot.id())) {
				throw new IllegalStateException("Expected l11_exit photo spot on exit street, got " + spot);
			}
			// Move back onto a bright hub boulevard so street lamps & panels are nearby for blackout test
			int[] arr = Level11Places.street(0, 0, L11.NORTH);
			put(s, arr[0] + 0.5, Level11Layout.GROUND + 1, arr[1] + 0.5, arr[2], 0);
			level.getChunk(BlockPos.containing(arr[0], Level11Layout.GROUND + 1, arr[1]));
		});
		context.waitTicks(20);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			int beforeMissing = Level11Micro.missingList(level).size();
			if (!Level11Micro.trigger(level, p, Level11Micro.Kind.DISAPPEARANCE)) {
				throw new IllegalStateException("DISAPPEARANCE failed");
			}
			if (Level11Micro.missingList(level).size() <= beforeMissing) {
				throw new IllegalStateException("Missing list did not grow");
			}
			if (!Level11Micro.trigger(level, p, Level11Micro.Kind.MALTOSE_AIRDROP)) {
				throw new IllegalStateException("MALTOSE_AIRDROP failed");
			}
			if (!Level11Micro.trigger(level, p, Level11Micro.Kind.SUBWAY_RUMBLE)) {
				throw new IllegalStateException("SUBWAY_RUMBLE failed");
			}
			if (!Level11Micro.trigger(level, p, Level11Micro.Kind.FOLLOWED_FACELING)) {
				throw new IllegalStateException("FOLLOWED_FACELING failed");
			}
			if (!Level11Micro.trigger(level, p, Level11Micro.Kind.STREET_BLACKOUT) || Level11Micro.activeBlackoutCount() == 0) {
				throw new IllegalStateException("STREET_BLACKOUT did not extinguish any lights");
			}
		});
		context.waitTicks(Level11Micro.BLACKOUT_TICKS + 15);
		server.runOnServer(s -> {
			if (Level11Micro.activeBlackoutCount() != 0) {
				throw new IllegalStateException("STREET_BLACKOUT lights still dark after timeout: " + Level11Micro.activeBlackoutCount());
			}
		});
	}

	private static void shootScene(ClientGameTestContext context, TestSingleplayerContext game, String name) {
		shootScene(context, game, name, true);
	}

	private static void shootScene(ClientGameTestContext context, TestSingleplayerContext game, String name, boolean waitChunks) {
		// as F1: no hand or hotbar in a shot that is set beside a photo
		context.runOnClient(c -> {
			if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
		});
		try {
			if (waitChunks) shoot(context, game, name);
			else shootNow(context, game, name);
		} finally {
			context.runOnClient(c -> {
				if (c.gui.hud.isHidden()) c.gui.hud.toggle();
			});
		}
		try {
			// the night-vision copy: a dark room can be meant (shaders darken), a shot of nothing cannot
			var dir = java.nio.file.Path.of("screenshots");
			java.nio.file.Path shot = null;
			try (var stream = java.nio.file.Files.list(dir)) {
				shot = stream.filter(p -> p.getFileName().toString().endsWith(name + "_lit_audit.png"))
						.max(java.util.Comparator.comparingLong(p -> p.toFile().lastModified())).orElse(null);
			}
			if (shot == null) return;
			var img = javax.imageio.ImageIO.read(shot.toFile());
			if (img == null) return;
			double sum = 0;
			int sky = 0, total = 0;
			for (int y = 0; y < img.getHeight(); y += 8) {
				for (int x = 0; x < img.getWidth(); x += 8) {
					int rgb = img.getRGB(x, y);
					int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
					sum += 0.299 * r + 0.587 * g + 0.114 * b;
					if (b > r + 15 && b > 140) sky++;
					total++;
				}
			}
			double mean = sum / Math.max(1, total);
			if (mean < 6.0) throw new IllegalStateException(name + " screenshot is near-black (mean=" + mean + ")");
			if (sky > total * 0.96) throw new IllegalStateException(name + " screenshot is all sky (" + sky + "/" + total + ")");
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
