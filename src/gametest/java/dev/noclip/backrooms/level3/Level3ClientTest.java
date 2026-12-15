package dev.noclip.backrooms.level3;

import dev.noclip.backrooms.TestFilter;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.trade.ShopRole;
import dev.noclip.backrooms.level3.Level3Layout.Kind;
import dev.noclip.backrooms.level3.Level3Layout.Profile;
import dev.noclip.backrooms.level3.Level3Layout.Tile;
import dev.noclip.backrooms.level3.Level3Plan.HallKind;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.faceling.Faceling;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Plays Level 3 in a real client: down from Level 2 through a door marked "3", a look at passages of every size and
 * at every kind of hall, a lock picked, the ways out, the hazards, the paranoia, and an angel scaring a hound off.
 */
public final class Level3ClientTest implements FabricClientGameTest {
	private static final int STAND = Level3ChunkGenerator.FLOOR_Y + 1;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runCommand("gamemode survival @a");
			server.runOnServer(s -> {
				Level3Events.holdOffHounds(s, 20 * 60 * 20);
				Level3Monsters.holdOff(s, 20 * 60 * 20);
			});

			enterFromLevel2(context, game);
			long seed = server.computeOnServer(s -> Level3ChunkGenerator.planSeed(level3(s).getChunkSource().randomState()));
			BlockPos arrival = server.computeOnServer(s -> player(s).blockPosition());
			server.runOnServer(s -> {
				Tile tile = Level3Layout.tile(seed, arrival.getX(), arrival.getZ());
				check(tile.kind() == Kind.FLOOR && tile.clearance() >= 3, "arrived somewhere cramped at " + arrival);
				check(!player(s).isInWall(), "arrived inside a wall");
				checkGenerated(level3(s), seed, arrival);
			});
			server.runCommand("gamemode spectator @a");
			for (int yaw = 0; yaw < 360; yaw += 90) {
				shoot(context, game, arrival.getX() + 0.5, STAND, arrival.getZ() + 0.5, yaw, 5, "level3_arrival_yaw_" + yaw);
			}
			if (TestFilter.section("passages")) passages(context, game, seed, arrival);
			if (TestFilter.section("halls")) halls(context, game, seed, arrival);
			if (TestFilter.section("gate")) gate(context, game, seed, arrival);
			if (TestFilter.section("exits")) exits(context, game, seed, arrival);
			if (TestFilter.section("hazards")) hazards(context, game, seed, arrival);
			if (TestFilter.section("paranoia")) paranoia(context, game, seed, arrival);
			if (TestFilter.section("angel")) angel(context, game, seed, arrival);
			if (TestFilter.section("hounds")) hounds(context, game, seed, arrival);
			if (TestFilter.section("monsters")) monsters(context, game, seed, arrival);
			if (TestFilter.section("bases")) bases(context, game, seed, arrival);
			if (TestFilter.section("gamma")) gamma(context, game, seed, arrival);
			if (TestFilter.section("blocks")) checkBlocks(game);
		}
	}

	/** Level 2's doors marked "3" lead here now: Level 3 has opened "3". */
	private static void enterFromLevel2(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runCommand("execute in noclip_backrooms:level_2 run tp @a 2.5 33 2.5");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		server.runOnServer(s -> check(LevelExits.isOpen("3"), "Level 3 did not open its way in"));
		server.runOnServer(s -> LevelExits.use(player(s), "3"));
		server.waitFor(s -> Level3.is(player(s).level()), 100);
		game.getConnection().waitForChunksDownload();
		context.waitTicks(30);
		game.getConnection().waitForChunksRender();
	}

	/** One of each kind of passage, looking along it, and a set of bars. */
	private static void passages(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		for (Profile profile : Profile.values()) {
			int[] at = nearest(seed, from, t -> t.kind() == Kind.FLOOR, (x, z) -> {
				Level3Plan plan = Level3Layout.plan(seed, x, z);
				int lx = Math.floorMod(x, Level3Plan.SIZE), lz = Math.floorMod(z, Level3Plan.SIZE);
				int cell = Level3Plan.cell(lx / Level3Plan.CELL, lz / Level3Plan.CELL);
				return lx % Level3Plan.CELL == 2 && lz % Level3Plan.CELL == 2 && plan.profile(lx / Level3Plan.CELL, lz / Level3Plan.CELL) == profile
						&& plan.straightAxis(cell) >= 0;
			});
			Level3Plan plan = Level3Layout.plan(seed, at[0], at[1]);
			int cell = Level3Plan.cell(Math.floorMod(at[0], Level3Plan.SIZE) / Level3Plan.CELL, Math.floorMod(at[1], Level3Plan.SIZE) / Level3Plan.CELL);
			float yaw = plan.straightAxis(cell) == 0 ? -90 : 0;
			double eye = profile == Profile.LOW ? STAND - 0.4 : STAND;
			shoot(context, game, at[0] + 0.5, eye, at[1] + 0.5, yaw, 5, "level3_passage_" + profile.name().toLowerCase(Locale.ROOT));
		}
		for (boolean warning : new boolean[] {false, true}) {
			int[] signed = nearest(seed, from, t -> t.kind() == Kind.FLOOR, (x, z) -> {
				Level3Layout.Sign sign = Level3Layout.sign(seed, x, z);
				return sign != null && sign.warning() == warning;
			});
			int facing = Level3Layout.sign(seed, signed[0], signed[1]).facing();
			shoot(context, game, signed[0] + 0.5 + Level3Plan.DX[facing] * 1.0, STAND, signed[1] + 0.5 + Level3Plan.DZ[facing] * 1.0,
					yaw(Level3Plan.opposite(facing)), 10, warning ? "level3_hotspot_warning" : "level3_base_gamma_sign");
		}
		int[] bars = nearest(seed, from, t -> t.kind() == Kind.BARS && t.clearance() >= 3, (x, z) -> true);
		Tile tile = Level3Layout.tile(seed, bars[0], bars[1]);
		int back = Level3Plan.opposite(tile.dir());
		shoot(context, game, bars[0] + 0.5 + Level3Plan.DX[back] * 2.5, STAND, bars[1] + 0.5 + Level3Plan.DZ[back] * 2.5, yaw(tile.dir()), 5, "level3_bars");
	}

	/** Every kind of hall, with sightline cameras and Phase 1 station interactions. */
	private static void halls(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		for (HallKind kind : HallKind.values()) {
			// Gamma is far bigger than a hall; it has its own section.
			if (kind == HallKind.GAMMA) continue;
			int[] at = nearest(seed, from, t -> t.kind() == Kind.HALL && t.hall().kind() == kind && t.hx() == 1 && t.hz() == 1, (x, z) -> true);
			Tile tile = Level3Layout.tile(seed, at[0], at[1]);
			int w = Level3Halls.width(tile.hall()), d = Level3Halls.depth(tile.hall());
			String shot = "level3_hall_" + kind.name().toLowerCase(Locale.ROOT);
			if (kind == HallKind.CONTROL_ROOM) {
				double[] cam = pickControlCamera(seed, tile.hall(), at[0] - 1, at[1] - 1, w, d);
				shoot(context, game, cam[0], STAND + 1.2, cam[1], (float) cam[2], 11, shot);
			} else if (kind == HallKind.TRANSFORMER_BAY) {
				double[] cam = pickTransformerCamera(seed, tile.hall(), at[0] - 1, at[1] - 1, w, d);
				shoot(context, game, cam[0], STAND + 1.4, cam[1], (float) cam[2], 12, shot);
			} else if (kind == HallKind.PUMP_ROOM) {
				double[] cam = pickPumpCamera(seed, tile.hall(), at[0] - 1, at[1] - 1, w, d);
				shoot(context, game, cam[0], STAND + 1.2, cam[1], (float) cam[2], 12, shot);
			} else if (kind == HallKind.WORKSHOP) {
				double[] cam = pickWorkshopCamera(seed, tile.hall(), at[0] - 1, at[1] - 1, w, d);
				shoot(context, game, cam[0], STAND + 1.2, cam[1], (float) cam[2], 12, shot);
			} else if (kind == HallKind.LOCKER_ROOM) {
				double[] cam = pickLockerCamera(seed, tile.hall(), at[0] - 1, at[1] - 1, w, d);
				shoot(context, game, cam[0], STAND + 1.2, cam[1], (float) cam[2], 11, shot);
			} else if (kind == HallKind.BATTERY_ROOM) {
				double[] cam = pickBatteryCamera(seed, tile.hall(), at[0] - 1, at[1] - 1, w, d);
				shoot(context, game, cam[0], STAND + 1.2, cam[1], (float) cam[2], 11, shot);
			} else {
				double cx = at[0] - 1 + w / 2.0, cz = at[1] - 1 + d / 2.0;
				float yaw = (float) Math.toDegrees(Math.atan2(-(cx - at[0]), cz - at[1]));
				shoot(context, game, at[0] + 0.5, STAND + 1.5, at[1] + 0.5, yaw, 15, shot);
			}
		}
		shootStationRoomSign(context, game, seed, from);
		shootCorridorDetails(context, game, seed, from);
		verifyStationInteractionsAndEvents(context, game, seed, from);
	}

	private static double[] pickControlCamera(long seed, Level3Plan.Hall hall, int x0, int z0, int w, int d) {
		return scoreStationCamera(seed, hall, x0, z0, w, d,
				EnumSet.of(Level3Halls.Thing.STATION_CONTROL_DESK, Level3Halls.Thing.STATION_GRID_BOARD),
				EnumSet.of(Level3Halls.Thing.STATION_MONITOR_WALL, Level3Halls.Thing.STATION_EMERGENCY_PHONE));
	}

	private static double[] pickTransformerCamera(long seed, Level3Plan.Hall hall, int x0, int z0, int w, int d) {
		return scoreStationCamera(seed, hall, x0, z0, w, d,
				EnumSet.of(Level3Halls.Thing.STATION_TRANSFORMER_CORE, Level3Halls.Thing.STATION_HV_BUSHING),
				EnumSet.of(Level3Halls.Thing.STATION_HV_FENCE, Level3Halls.Thing.STATION_COPPER_BUSBAR));
	}

	private static double[] pickPumpCamera(long seed, Level3Plan.Hall hall, int x0, int z0, int w, int d) {
		return scoreStationCamera(seed, hall, x0, z0, w, d,
				EnumSet.of(Level3Halls.Thing.STATION_CENTRIFUGAL_PUMP, Level3Halls.Thing.STATION_RED_VALVE),
				EnumSet.of(Level3Halls.Thing.STATION_PRESSURE_GAUGE));
	}

	private static double[] pickWorkshopCamera(long seed, Level3Plan.Hall hall, int x0, int z0, int w, int d) {
		return scoreStationCamera(seed, hall, x0, z0, w, d,
				EnumSet.of(Level3Halls.Thing.STATION_WORKBENCH, Level3Halls.Thing.STATION_PARTS_RACK),
				EnumSet.of(Level3Halls.Thing.STATION_PEGBOARD_WALL, Level3Halls.Thing.STATION_CABLE_SPOOL));
	}

	private static double[] pickLockerCamera(long seed, Level3Plan.Hall hall, int x0, int z0, int w, int d) {
		return scoreStationCamera(seed, hall, x0, z0, w, d,
				EnumSet.of(Level3Halls.Thing.STATION_LOCKER, Level3Halls.Thing.STATION_UTILITY_SINK),
				EnumSet.of(Level3Halls.Thing.STATION_TIMECLOCK, Level3Halls.Thing.STATION_SAFETY_BOARD));
	}

	private static double[] pickBatteryCamera(long seed, Level3Plan.Hall hall, int x0, int z0, int w, int d) {
		return scoreStationCamera(seed, hall, x0, z0, w, d,
				EnumSet.of(Level3Halls.Thing.STATION_BATTERY_RACK, Level3Halls.Thing.STATION_DC_PANEL),
				EnumSet.of(Level3Halls.Thing.STATION_EXHAUST_FAN, Level3Halls.Thing.STATION_COPPER_BUSBAR));
	}

	private static double[] scoreStationCamera(long seed, Level3Plan.Hall hall, int x0, int z0, int w, int d,
			Set<Level3Halls.Thing> primary, Set<Level3Halls.Thing> secondary) {
		double bestScore = -1.0;
		double bestX = x0 + 1.5, bestZ = z0 + 1.5, bestYaw = 0.0;
		for (int su = 1; su < w - 1; su++) {
			for (int sv = 1; sv < d - 1; sv++) {
				int sx = x0 + su, sz = z0 + sv;
				boolean gap = Level3Layout.nearGap(seed, hall, sx, sz);
				if (Level3Halls.at(seed, hall, su, sv, 1, sx, sz, gap).thing() != Level3Halls.Thing.AIR
						|| Level3Halls.at(seed, hall, su, sv, 2, sx, sz, gap).thing() != Level3Halls.Thing.AIR
						|| Level3Halls.at(seed, hall, su, sv, 3, sx, sz, gap).thing() != Level3Halls.Thing.AIR) {
					continue;
				}
				for (int yawDeg = 0; yawDeg < 360; yawDeg += 30) {
					double rad = Math.toRadians(yawDeg);
					double fx = -Math.sin(rad), fz = Math.cos(rad);
					double score = 0.0;
					for (int tu = 0; tu < w; tu++) {
						for (int tv = 0; tv < d; tv++) {
							double dx = tu - su, dz = tv - sv;
							double dist = Math.hypot(dx, dz);
							if (dist < 2.0 || dist > 11.0) continue;
							double dot = (dx * fx + dz * fz) / dist;
							if (dot < 0.62) continue;
							int tx = x0 + tu, tz = z0 + tv;
							boolean tGap = Level3Layout.nearGap(seed, hall, tx, tz);
							for (int h = 1; h <= Level3Halls.HEIGHT; h++) {
								var thing = Level3Halls.at(seed, hall, tu, tv, h, tx, tz, tGap).thing();
								if (primary.contains(thing)) score += 6.0 * dot;
								else if (secondary.contains(thing)) score += 3.0 * dot;
							}
						}
					}
					// Small bonus for open space right in front of the camera
					int fu = (int) Math.round(su + fx * 1.5), fv = (int) Math.round(sv + fz * 1.5);
					if (fu >= 0 && fu < w && fv >= 0 && fv < d
							&& Level3Halls.at(seed, hall, fu, fv, 2, x0 + fu, z0 + fv, false).thing() == Level3Halls.Thing.AIR) {
						score += 2.0;
					}
					if (score > bestScore) {
						bestScore = score;
						bestX = sx + 0.5;
						bestZ = sz + 0.5;
						bestYaw = yawDeg;
					}
				}
			}
		}
		return new double[] {bestX, bestZ, bestYaw};
	}

	private static void shootStationRoomSign(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		int[] signCol = nearest(seed, from, t -> t.kind() == Kind.FLOOR && t.clearance() >= 3, (x, z) -> {
			BlockState st = Level3ChunkGenerator.blockAt(seed, x, Level3ChunkGenerator.FLOOR_Y + 3, z);
			if (!st.is(Level3Blocks.STATION_ROOM_SIGN)) return false;
			var f = st.getValue(Level3StationBlocks.FACING);
			Tile step2 = Level3Layout.tile(seed, x + f.getStepX() * 2, z + f.getStepZ() * 2);
			return step2.kind() == Kind.FLOOR && step2.clearance() >= 3;
		});
		BlockState signState = Level3ChunkGenerator.blockAt(seed, signCol[0], Level3ChunkGenerator.FLOOR_Y + 3, signCol[1]);
		var facing = signState.getValue(Level3StationBlocks.FACING);
		// Verify solid lintel directly behind the sign
		BlockPos behindPos = new BlockPos(signCol[0] - facing.getStepX(), Level3ChunkGenerator.FLOOR_Y + 3, signCol[1] - facing.getStepZ());
		game.getServer().runOnServer(s -> check(!level3(s).getBlockState(behindPos).isAir(), "room sign floating with air behind at " + behindPos));
		// Shift slightly toward the second doorway column (along==3) if open so side brick does not clip the plaque
		int orthoX = facing.getAxis() == net.minecraft.core.Direction.Axis.Z ? 1 : 0;
		int orthoZ = facing.getAxis() == net.minecraft.core.Direction.Axis.X ? 1 : 0;
		boolean sideOpen = Level3Layout.tile(seed, signCol[0] + orthoX, signCol[1] + orthoZ).kind() == Kind.FLOOR;
		double camX = signCol[0] + 0.5 + facing.getStepX() * 2.3 + (sideOpen ? orthoX * 0.38 : 0.0);
		double camZ = signCol[1] + 0.5 + facing.getStepZ() * 2.3 + (sideOpen ? orthoZ * 0.38 : 0.0);
		double targetX = signCol[0] + 0.5 - facing.getStepX() * 0.45;
		double targetZ = signCol[1] + 0.5 - facing.getStepZ() * 0.45;
		float signYaw = (float) Math.toDegrees(Math.atan2(-(targetX - camX), targetZ - camZ));
		shoot(context, game, camX, STAND, camZ, signYaw, -16, "level3_station_room_sign");
	}

	private static void shootCorridorDetails(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		int[] propCol = nearest(seed, from, t -> t.kind() == Kind.FLOOR && t.clearance() >= 3, (x, z) -> {
			BlockState st = Level3ChunkGenerator.blockAt(seed, x, Level3ChunkGenerator.FLOOR_Y + 2, z);
			if (!st.is(Level3Blocks.STATION_BREAKER_CABINET) && !st.is(Level3Blocks.STATION_ESTOP_BUTTON)) return false;
			var f = st.getValue(Level3StationBlocks.FACING);
			Tile step2 = Level3Layout.tile(seed, x + f.getStepX() * 2, z + f.getStepZ() * 2);
			return step2.kind() == Kind.FLOOR && step2.clearance() >= 3;
		});
		BlockState propState = Level3ChunkGenerator.blockAt(seed, propCol[0], Level3ChunkGenerator.FLOOR_Y + 2, propCol[1]);
		var facing = propState.getValue(Level3StationBlocks.FACING);
		double camX = propCol[0] + 0.5 + facing.getStepX() * 2.1;
		double camZ = propCol[1] + 0.5 + facing.getStepZ() * 2.1;
		float propYaw = (float) Math.toDegrees(Math.atan2(-(propCol[0] + 0.5 - camX), propCol[1] + 0.5 - camZ));
		shoot(context, game, camX, STAND, camZ, propYaw, 4, "level3_corridor_details");

		// Verify no Phase 3 corridor props are ever generated in narrow/low passages (clearance < 3)
		for (int dx = -48; dx <= 48; dx++) {
			for (int dz = -48; dz <= 48; dz++) {
				int wx = from.getX() + dx, wz = from.getZ() + dz;
				Tile t = Level3Layout.tile(seed, wx, wz);
				if (t.kind() == Kind.FLOOR && t.clearance() < 3) {
					for (int h = 2; h <= 3; h++) {
						BlockState s = Level3ChunkGenerator.blockAt(seed, wx, Level3ChunkGenerator.FLOOR_Y + h, wz);
						check(!s.is(Level3Blocks.STATION_BREAKER_CABINET)
								&& !s.is(Level3Blocks.STATION_ESTOP_BUTTON)
								&& !s.is(Level3Blocks.STATION_EXTINGUISHER)
								&& !s.is(Level3Blocks.STATION_CONVEX_MIRROR)
								&& !s.is(Level3Blocks.STATION_WARNING_BEACON),
								"Phase 3 corridor prop spawned in clearance < 3 at (" + wx + "," + wz + ") h=" + h);
					}
				}
			}
		}

		// Test breaker cabinet toggle & e-stop interaction right at propCol
		var server = game.getServer();
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_3 run tp @s %.1f %d %.1f", camX, STAND, camZ));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(8);
		server.runOnServer(s -> {
			ServerLevel level = level3(s);
			BlockPos target = new BlockPos(propCol[0], Level3ChunkGenerator.FLOOR_Y + 2, propCol[1]);
			BlockState st = level.getBlockState(target);
			if (st.is(Level3Blocks.STATION_BREAKER_CABINET)) {
				boolean before = st.getValue(Level3StationBlocks.OPEN);
				st.useWithoutItem(level, player(s), new net.minecraft.world.phys.BlockHitResult(
						Vec3.atCenterOf(target), facing, target, false));
				check(level.getBlockState(target).getValue(Level3StationBlocks.OPEN) == !before,
						"station_breaker_cabinet did not toggle OPEN");
			} else {
				check(st.useWithoutItem(level, player(s), new net.minecraft.world.phys.BlockHitResult(
						Vec3.atCenterOf(target), facing, target, false)) == net.minecraft.world.InteractionResult.SUCCESS,
						"station_estop_button did not respond");
			}
		});
	}

	private static void verifyStationInteractionsAndEvents(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] ctrl = nearest(seed, from, t -> t.kind() == Kind.HALL && t.hall().kind() == HallKind.CONTROL_ROOM && t.hx() == 1 && t.hz() == 1, (x, z) -> true);
		int[] pump = nearest(seed, from, t -> t.kind() == Kind.HALL && t.hall().kind() == HallKind.PUMP_ROOM && t.hx() == 1 && t.hz() == 1, (x, z) -> true);
		int[] locker = nearest(seed, from, t -> t.kind() == Kind.HALL && t.hall().kind() == HallKind.LOCKER_ROOM && t.hx() == 1 && t.hz() == 1, (x, z) -> true);
		int[] battery = nearest(seed, from, t -> t.kind() == Kind.HALL && t.hall().kind() == HallKind.BATTERY_ROOM && t.hx() == 1 && t.hz() == 1, (x, z) -> true);

		// Phase 1 CONTROL_ROOM interactions + Phase 4 tryControlNeedleSpike
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_3 run tp @s %.1f %d %.1f", ctrl[0] + 2.5, STAND, ctrl[1] + 2.5));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
		server.runOnServer(s -> {
			ServerLevel level = level3(s);
			BlockPos ctrlCenter = new BlockPos(ctrl[0], STAND, ctrl[1]);
			boolean hasWireGlass = false, hasDesk = false, hasGrid = false, hasPhone = false;
			for (BlockPos p : BlockPos.betweenClosed(ctrlCenter.offset(-3, 0, -3), ctrlCenter.offset(18, 4, 12))) {
				BlockState st = level.getBlockState(p);
				if (st.is(Level3Blocks.STATION_WIRE_GLASS)) hasWireGlass = true;
				else if (!hasDesk && st.is(Level3Blocks.STATION_CONTROL_DESK)) {
					hasDesk = true;
					check(st.useWithoutItem(level, player(s), new net.minecraft.world.phys.BlockHitResult(
							Vec3.atCenterOf(p), net.minecraft.core.Direction.UP, p, false)) == net.minecraft.world.InteractionResult.SUCCESS,
							"control desk did not respond");
				} else if (!hasGrid && st.is(Level3Blocks.STATION_GRID_BOARD)) {
					hasGrid = true;
					check(st.useWithoutItem(level, player(s), new net.minecraft.world.phys.BlockHitResult(
							Vec3.atCenterOf(p), net.minecraft.core.Direction.UP, p, false)) == net.minecraft.world.InteractionResult.SUCCESS,
							"grid board did not respond");
				} else if (!hasPhone && st.is(Level3Blocks.STATION_EMERGENCY_PHONE)) {
					hasPhone = true;
					check(st.useWithoutItem(level, player(s), new net.minecraft.world.phys.BlockHitResult(
							Vec3.atCenterOf(p), net.minecraft.core.Direction.UP, p, false)) == net.minecraft.world.InteractionResult.SUCCESS,
							"emergency phone did not respond");
				}
			}
			check(hasWireGlass, "CONTROL_ROOM missing blast-proof wire glass in live world");
			check(hasDesk && hasGrid && hasPhone, "CONTROL_ROOM missing interactive props: desk=" + hasDesk + " grid=" + hasGrid + " phone=" + hasPhone);
			check(Level3StationEvents.tryControlNeedleSpike(level, player(s)) != null, "tryControlNeedleSpike did not trigger in CONTROL_ROOM");
		});

		// Phase 1 PUMP_ROOM red_valve toggle + Phase 4 tryPhantomValveRelease
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_3 run tp @s %.1f %d %.1f", pump[0] + 2.5, STAND, pump[1] + 2.5));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
		server.runOnServer(s -> {
			ServerLevel level = level3(s);
			BlockPos pumpCenter = new BlockPos(pump[0], STAND, pump[1]);
			BlockPos valvePos = null;
			for (BlockPos p : BlockPos.betweenClosed(pumpCenter.offset(-3, 0, -3), pumpCenter.offset(18, 4, 12))) {
				if (level.getBlockState(p).is(Level3Blocks.STATION_RED_VALVE)) {
					valvePos = p.immutable();
					break;
				}
			}
			check(valvePos != null, "PUMP_ROOM missing station_red_valve");
			boolean before = level.getBlockState(valvePos).getValue(Level3StationBlocks.OPEN);
			level.getBlockState(valvePos).useWithoutItem(level, player(s),
					new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(valvePos), net.minecraft.core.Direction.UP, valvePos, false));
			boolean after = level.getBlockState(valvePos).getValue(Level3StationBlocks.OPEN);
			check(after == !before, "station_red_valve did not toggle OPEN state");
			// Ensure closed valve exists near player for phantom valve test
			level.setBlock(valvePos, level.getBlockState(valvePos).setValue(Level3StationBlocks.OPEN, false), 3);
			player(s).teleportTo(valvePos.getX() + 0.5, STAND, valvePos.getZ() + 0.5);
			BlockPos anomalyValve = Level3StationEvents.tryPhantomValveRelease(level, player(s));
			check(anomalyValve != null && level.getBlockState(anomalyValve).getValue(Level3StationBlocks.OPEN),
					"tryPhantomValveRelease did not open closed red valve");
		});

		// Phase 2 LOCKER_ROOM (linked lockers, utility sink, safety board, timeclock) + Phase 4 phantom locker & timeclock
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_3 run tp @s %.1f %d %.1f", locker[0] + 3.5, STAND, locker[1] + 3.5));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
		server.runOnServer(s -> {
			ServerLevel level = level3(s);
			BlockPos center = new BlockPos(locker[0], STAND, locker[1]);
			BlockPos lockerLower = null, sinkPos = null, clockPos = null, boardPos = null;
			for (BlockPos p : BlockPos.betweenClosed(center.offset(-3, 0, -3), center.offset(12, 4, 12))) {
				BlockState st = level.getBlockState(p);
				if (lockerLower == null && st.is(Level3Blocks.STATION_LOCKER) && !st.getValue(Level3StationBlocks.UPPER)) {
					lockerLower = p.immutable();
				} else if (sinkPos == null && st.is(Level3Blocks.STATION_UTILITY_SINK)) {
					sinkPos = p.immutable();
				} else if (clockPos == null && st.is(Level3Blocks.STATION_TIMECLOCK)) {
					clockPos = p.immutable();
				} else if (boardPos == null && st.is(Level3Blocks.STATION_SAFETY_BOARD)) {
					boardPos = p.immutable();
				}
			}
			check(lockerLower != null && sinkPos != null && clockPos != null && boardPos != null,
					"LOCKER_ROOM missing fixtures: locker=" + lockerLower + " sink=" + sinkPos + " clock=" + clockPos + " board=" + boardPos);
			boolean lockerBefore = level.getBlockState(lockerLower).getValue(Level3StationBlocks.OPEN);
			level.getBlockState(lockerLower).useWithoutItem(level, player(s),
					new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(lockerLower), net.minecraft.core.Direction.UP, lockerLower, false));
			check(level.getBlockState(lockerLower).getValue(Level3StationBlocks.OPEN) == !lockerBefore
					&& level.getBlockState(lockerLower.above()).getValue(Level3StationBlocks.OPEN) == !lockerBefore,
					"station_locker upper & lower halves did not toggle together");
			// Ensure closed for tryPhantomLockerDoor
			level.setBlock(lockerLower, level.getBlockState(lockerLower).setValue(Level3StationBlocks.OPEN, false), 3);
			level.setBlock(lockerLower.above(), level.getBlockState(lockerLower.above()).setValue(Level3StationBlocks.OPEN, false), 3);
			BlockPos openedLocker = Level3StationEvents.tryPhantomLockerDoor(level, player(s));
			check(openedLocker != null
					&& level.getBlockState(openedLocker).getValue(Level3StationBlocks.OPEN)
					&& level.getBlockState(openedLocker.above()).getValue(Level3StationBlocks.OPEN),
					"tryPhantomLockerDoor did not open both halves");

			boolean sinkBefore = level.getBlockState(sinkPos).getValue(Level3StationBlocks.RUNNING);
			level.getBlockState(sinkPos).useWithoutItem(level, player(s),
					new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(sinkPos), net.minecraft.core.Direction.UP, sinkPos, false));
			check(level.getBlockState(sinkPos).getValue(Level3StationBlocks.RUNNING) == !sinkBefore,
					"station_utility_sink did not toggle RUNNING");

			check(level.getBlockState(boardPos).useWithoutItem(level, player(s),
					new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(boardPos), net.minecraft.core.Direction.UP, boardPos, false)) == net.minecraft.world.InteractionResult.SUCCESS,
					"station_safety_board did not respond");
			for (int tap = 0; tap < 2; tap++) {
				check(level.getBlockState(clockPos).useWithoutItem(level, player(s),
						new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(clockPos), net.minecraft.core.Direction.UP, clockPos, false)) == net.minecraft.world.InteractionResult.SUCCESS,
						"station_timeclock tap " + (tap + 1) + " did not respond");
			}
			player(s).teleportTo(clockPos.getX() + 0.5, STAND, clockPos.getZ() + 0.5);
			check(Level3StationEvents.tryTimeclockPunch(level, player(s)) != null, "tryTimeclockPunch did not trigger in LOCKER_ROOM");
		});

		// Phase 2 BATTERY_ROOM dc_panel & battery_rack
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_3 run tp @s %.1f %d %.1f", battery[0] + 3.5, STAND, battery[1] + 3.5));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
		server.runOnServer(s -> {
			ServerLevel level = level3(s);
			BlockPos center = new BlockPos(battery[0], STAND, battery[1]);
			boolean hasRack = false, hasDc = false;
			for (BlockPos p : BlockPos.betweenClosed(center.offset(-3, 0, -3), center.offset(12, 4, 12))) {
				BlockState st = level.getBlockState(p);
				if (!hasRack && st.is(Level3Blocks.STATION_BATTERY_RACK)) {
					hasRack = true;
					check(st.useWithoutItem(level, player(s), new net.minecraft.world.phys.BlockHitResult(
							Vec3.atCenterOf(p), net.minecraft.core.Direction.UP, p, false)) == net.minecraft.world.InteractionResult.SUCCESS,
							"battery rack did not respond");
				} else if (!hasDc && st.is(Level3Blocks.STATION_DC_PANEL)) {
					hasDc = true;
					check(st.useWithoutItem(level, player(s), new net.minecraft.world.phys.BlockHitResult(
							Vec3.atCenterOf(p), net.minecraft.core.Direction.UP, p, false)) == net.minecraft.world.InteractionResult.SUCCESS,
							"dc panel did not respond");
				}
			}
			check(hasRack && hasDc, "BATTERY_ROOM missing props: rack=" + hasRack + " dc=" + hasDc);
		});
	}

	/** A gate in the bars: keep picking at the lock and it gives. */
	private static void gate(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] gate = nearest(seed, from, t -> t.kind() == Kind.GATE && t.clearance() >= 2, (x, z) -> true);
		int side = Level3Layout.tile(seed, gate[0], gate[1]).dir();
		// Stand inside the cell the gate's side belongs to, facing out through it.
		int back = Level3Plan.opposite(side);
		float yaw = yaw(side);
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_3 run tp @s %.2f %d %.2f %.1f 25",
				gate[0] + 0.5 + Level3Plan.DX[back] * 1.4, STAND, gate[1] + 0.5 + Level3Plan.DZ[back] * 1.4, yaw));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(15);
		context.takeScreenshot("level3_gate_locked");
		BlockPos bottom = new BlockPos(gate[0], STAND, gate[1]);
		for (int tries = 0; tries < 40; tries++) {
			context.getInput().lookAt(yaw, 25);
			context.getInput().pressMouse(1);
			context.waitTicks(4);
			if (server.computeOnServer(s -> level3(s).getBlockState(bottom).getValue(Level3GateBlock.OPEN))) break;
		}
		server.runOnServer(s -> check(level3(s).getBlockState(bottom).getValue(Level3GateBlock.OPEN), "the gate never opened"));
		context.waitTicks(10);
		context.takeScreenshot("level3_gate_open");
		server.runCommand("gamemode spectator @a");
	}

	/** The ways out: an elevator (Level 4 open, Level 5 still closed), Base Gamma's door (11) and a car (69). */
	private static void exits(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] elevator = nearest(seed, from, t -> t.kind() == Kind.EXIT && t.exit() == Level3Exit.ELEVATOR, (x, z) -> true);
		int elevOut = Level3Layout.tile(seed, elevator[0], elevator[1]).dir();
		shoot(context, game, elevator[0] + 0.5 + Level3Plan.DX[elevOut] * 2.2, STAND, elevator[1] + 0.5 + Level3Plan.DZ[elevOut] * 2.2,
				yaw(Level3Plan.opposite(elevOut)), 10, "level3_exit_elevator");
		context.waitTicks(45);
		int elevRefused = LevelExits.refusals();
		useBlockFrom(context, game, elevator, elevOut, 1.5);
		boolean wentTo4 = server.computeOnServer(s -> dev.noclip.backrooms.level4.Level4.is(player(s).level()));
		if (wentTo4) {
			server.runOnServer(s -> LevelExits.use(player(s), "3"));
			server.waitFor(s -> Level3.is(player(s).level()), 100);
		} else {
			server.runOnServer(s -> {
				check(LevelExits.refusals() > elevRefused, "level3_exit_elevator neither went to Level 4 nor refused for Level 5");
				check(Level3.is(player(s).level()), "level3_exit_elevator sent the player somewhere unexpected");
			});
		}
		server.runCommand("gamemode spectator @a");

		int[] door = nearest(seed, from, t -> t.kind() == Kind.EXIT && t.exit() == Level3Exit.BASE_GAMMA_DOOR, (x, z) -> true);
		int doorOut = Level3Layout.tile(seed, door[0], door[1]).dir();
		shoot(context, game, door[0] + 0.5 + Level3Plan.DX[doorOut] * 2.2, STAND, door[1] + 0.5 + Level3Plan.DZ[doorOut] * 2.2,
				yaw(Level3Plan.opposite(doorOut)), 10, "level3_exit_base_gamma");
		context.waitTicks(45); // exits only say "not open yet" every two seconds
		int doorRefused = LevelExits.refusals();
		useBlockFrom(context, game, door, doorOut, 1.5);
		server.runOnServer(s -> {
			check(LevelExits.refusals() > doorRefused, "level3_exit_base_gamma did not refuse");
			check(Level3.is(player(s).level()), "level3_exit_base_gamma let the player through");
		});
		server.runCommand("gamemode spectator @a");
		int[] car = nearest(seed, from, t -> t.kind() == Kind.HALL && t.hall().kind() == HallKind.CAR, (x, z) -> true);
		BlockPos carBlock = server.computeOnServer(s -> {
			ServerLevel level = level3(s);
			for (int dx = -6; dx <= 6; dx++) {
				for (int dz = -6; dz <= 6; dz++) {
					BlockPos pos = new BlockPos(car[0] + dx, STAND, car[1] + dz);
					if (level.getBlockState(pos).is(Level3Blocks.CAR)) return pos;
				}
			}
			return null;
		});
		check(carBlock != null, "no car in the car room");
		shoot(context, game, carBlock.getX() + 2.5, STAND + 1, carBlock.getZ() + 2.5, 135, 20, "level3_exit_car");
		context.waitTicks(45);
		int refused = LevelExits.refusals();
		server.runOnServer(s -> level3(s).getBlockState(carBlock).useWithoutItem(level3(s), player(s),
				new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(carBlock), net.minecraft.core.Direction.UP, carBlock, false)));
		context.waitTicks(5);
		server.runOnServer(s -> check(LevelExits.refusals() > refused, "the car did not refuse"));
	}

	/** Live wires shock, sludge burns and sickens, flickering lights shatter, generators overload and blow. */
	private static void hazards(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] wire = nearest(seed, from, t -> t.kind() == Kind.FLOOR, (x, z) -> Level3Layout.hazard(seed, x, z, Level3Layout.tile(seed, x, z)) == Level3Layout.Hazard.WIRE);
		shoot(context, game, wire[0] + 0.5, STAND + 1, wire[1] + 2.5, 180, 45, "level3_live_wire");
		standOn(context, game, wire);
		server.waitFor(s -> player(s).getHealth() < player(s).getMaxHealth(), 60);
		heal(game);
		int[] sludge = nearest(seed, from, t -> t.kind() == Kind.FLOOR, (x, z) -> Level3Layout.hazard(seed, x, z, Level3Layout.tile(seed, x, z)) == Level3Layout.Hazard.SLUDGE);
		standOn(context, game, sludge);
		server.waitFor(s -> player(s).getHealth() < player(s).getMaxHealth() && player(s).hasEffect(MobEffects.NAUSEA), 60);
		heal(game);
		// A flickering light right over a player shatters.
		boolean shattered = server.computeOnServer(s -> {
			ServerPlayer player = player(s);
			BlockPos over = player.blockPosition().above(2);
			level3(s).setBlock(over, Level3Blocks.FLICKERING_STATION_LIGHT.defaultBlockState(), 3);
			// Another flickering light close by may go first.
			for (int i = 0; i < 4 && !level3(s).getBlockState(over).is(Level3Blocks.BROKEN_STATION_LIGHT); i++) Level3Events.shatterOver(level3(s), player);
			return level3(s).getBlockState(over).is(Level3Blocks.BROKEN_STATION_LIGHT);
		});
		check(shattered, "a flickering light over the player did not shatter");
		heal(game);
		// A generator near a player overloads, then blows.
		int[] generator = nearest(seed, from, t -> t.kind() == Kind.HALL && t.hall().kind() == HallKind.GENERATOR && t.hx() == 1 && t.hz() == 1, (x, z) -> true);
		standOn(context, game, generator);
		boolean overloading = server.computeOnServer(s -> Level3Events.overloadNear(level3(s), seed, player(s), s.getTickCount()));
		check(overloading, "the generator did not overload");
		server.waitFor(s -> !Level3Events.overloading(), 120);
		context.takeScreenshot("level3_after_overload");
		heal(game);
		server.runCommand("gamemode spectator @a");
	}

	/** Stand in a dark narrow stretch and you start to feel watched. */
	private static void paranoia(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] spot = nearest(seed, from, t -> t.kind() == Kind.FLOOR && t.clearance() == 2, (x, z) -> Level3Layout.hotspot(seed, x, z));
		standOn(context, game, spot);
		server.waitFor(s -> Level3Events.watched(player(s)), 60);
		context.takeScreenshot("level3_hotspot");
		server.runCommand("gamemode spectator @a");
	}

	/** A hound in sight of a sanctum's angel is afraid, and leaves. */
	private static void angel(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] corner = nearest(seed, from, t -> t.kind() == Kind.HALL && t.hall().kind() == HallKind.SANCTUM && t.hx() == 1 && t.hz() == 1, (x, z) -> true);
		Vec3 angel = server.computeOnServer(s -> {
			for (Level3Events.Placed placed : Level3Events.hallsNear(seed, corner[0], corner[1], 2)) {
				if (placed.hall().kind() == HallKind.SANCTUM) return placed.angel();
			}
			return null;
		});
		check(angel != null, "no angel in the sanctum");
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_3 run tp @s %.1f %d %.1f", angel.x + 3, STAND, angel.z + 3));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
		shoot(context, game, angel.x + 3.5, STAND + 1, angel.z + 3.5, 135, 5, "level3_angel");
		server.runOnServer(s -> {
			var hound = Monsters.HOUND.create(level3(s), EntitySpawnReason.COMMAND);
			hound.snapTo(angel.x + 4, STAND, angel.z + 1, 0, 0);
			level3(s).addFreshEntity(hound);
			var moth = Monsters.DEATHMOTH.create(level3(s), EntitySpawnReason.COMMAND);
			moth.snapTo(angel.x - 4, STAND, angel.z + 1, 0, 0);
			level3(s).addFreshEntity(moth);
			var faceling = Monsters.FACELING.create(level3(s), EntitySpawnReason.COMMAND);
			faceling.snapTo(angel.x + 1, STAND, angel.z - 4, 0, 0);
			faceling.setHostile(true);
			level3(s).addFreshEntity(faceling);
		});
		server.waitFor(s -> level3(s).getEntities(Monsters.HOUND, h -> h.position().distanceTo(angel) < 20).isEmpty()
				&& level3(s).getEntities(Monsters.DEATHMOTH, m -> m.position().distanceTo(angel) < 20).isEmpty()
				&& level3(s).getEntities(Monsters.FACELING, f -> f.position().distanceTo(angel) < 20).isEmpty(), 80);
	}

	private static void hounds(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] spot = nearest(seed, from, t -> t.kind() == Kind.FLOOR && t.clearance() >= 3,
				(x, z) -> Level3Events.hallsNear(seed, x, z, 52).stream()
						.noneMatch(p -> p.hall().kind() == HallKind.SANCTUM || p.hall().kind() == HallKind.BASE));
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_3 run tp @s %.1f %d %.1f", spot[0] + 0.5, STAND, spot[1] + 0.5));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		int came = server.computeOnServer(s -> Level3Events.spawnPack(player(s)));
		check(came >= 2, "a pack of " + came + " hounds");
		server.runCommand("kill @e[tag=" + Level3Events.HOUND_TAG + "]");
		server.runCommand("gamemode spectator @a");
	}

	private static void monsters(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] spot = nearest(seed, from, t -> t.kind() == Kind.FLOOR && t.clearance() >= 3,
				(x, z) -> Level3Events.hallsNear(seed, x, z, 52).stream()
						.noneMatch(p -> p.hall().kind() == HallKind.SANCTUM || p.hall().kind() == HallKind.BASE));
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_3 run tp @s %.1f %d %.1f", spot[0] + 0.5, STAND, spot[1] + 0.5));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		server.runOnServer(s -> {
			for (Level3Monsters.Entry entry : Level3Monsters.POOL) {
				var mob = Level3Monsters.spawnOne(player(s), entry.type());
				check(mob != null, "failed to spawn " + entry.type().getDescriptionId());
				if (mob instanceof Faceling faceling) {
					check(faceling.isHostile(), "Level 3 faceling is not hostile");
					check(!faceling.getMainHandItem().isEmpty(), "Level 3 faceling is unarmed");
				}
			}
		});
		server.runCommand("kill @e[tag=" + Level3Monsters.TAG + "]");
		server.runCommand("gamemode spectator @a");
	}

	private static void bases(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		for (HallKind kind : new HallKind[] {HallKind.BASE, HallKind.BNTG_STORAGE, HallKind.SCYLLA_COLONY}) {
			int[] at = nearest(seed, from, t -> t.kind() == Kind.HALL && t.hall().kind() == kind && t.hx() == 2 && t.hz() == 2, (x, z) -> true);
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_3 run tp @s %.1f %d %.1f", at[0] + 0.5, STAND, at[1] + 0.5));
			server.runCommand("gamemode survival @a");
			game.getConnection().waitForChunksDownload();
			context.waitTicks(15);
			server.runOnServer(s -> {
				ServerLevel level = level3(s);
				Level3Bases.populateNear(level, seed, player(s));
				AABB box = new AABB(player(s).blockPosition()).inflate(24);
				if (kind == HallKind.BASE) {
					var staff = level.getEntitiesOfClass(Person.class, box, p -> p.entityTags().contains(Level3Bases.STAFF_TAG));
					check(staff.size() >= 2, "Base Gamma missing staff");
					check(staff.stream().anyMatch(p -> ShopRole.of(p) == ShopRole.QUARTERMASTER), "Base Gamma missing Quartermaster");
					// No beds at an outpost (2026-12-01): one settles at an organisation's headquarters.
					for (BlockPos p : BlockPos.betweenClosed(player(s).blockPosition().offset(-24, -2, -24), player(s).blockPosition().offset(24, 2, 24))) {
						check(!level.getBlockState(p).is(Level3Blocks.COT), "a cot in Base Gamma, at " + p);
					}
				} else if (kind == HallKind.BNTG_STORAGE) {
					var staff = level.getEntitiesOfClass(Person.class, box, p -> p.entityTags().contains(Level3Bases.STAFF_TAG));
					check(staff.stream().anyMatch(p -> ShopRole.of(p) == ShopRole.BUYER), "B.N.T.G. Storage missing Buyer");
				} else {
					var ops = level.getEntitiesOfClass(Pillager.class, box, p -> p.entityTags().contains(Level3Bases.UEC_TAG));
					check(ops.size() >= 2, "Scylla Colony missing U.E.C. operatives");
				}
			});
			server.runCommand("gamemode spectator @a");
		}
		server.runCommand("kill @e[tag=" + Level3Bases.UEC_TAG + "]");
	}

	/**
	 * Base Gamma: up to the gate from the maze, turned back at the checkpoint while armed and let through without
	 * weapons, settling in a room, everyone at their place, the hot spring, and a look round every part.
	 */
	private static void gamma(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] gate = GammaPlan.nearestGate(seed, from.getX(), from.getZ());
		check(gate != null, "no Base Gamma within reach of " + from);
		int x0 = gate[0] - GammaLayout.GATE_U, z0 = gate[1];
		int gx = gate[0];
		shoot(context, game, gx + 1.0, STAND, z0 - 4.5, 0, 5, "level3_gamma_gate");
		server.runOnServer(s -> {
			ServerLevel level = level3(s);
			for (int x = x0 - 2; x < x0 + GammaLayout.W + 2; x += 3) {
				for (int z = z0 - 2; z < z0 + 14; z++) {
					for (int y = 1; y < Level3ChunkGenerator.HEIGHT - 1; y += 2) {
						BlockPos pos = new BlockPos(x, y, z);
						if (!level.isLoaded(pos)) continue;
						var expected = Level3ChunkGenerator.blockAt(seed, x, y, z);
						check(dev.noclip.backrooms.AfterBeds.differs(expected, level.getBlockState(pos)) || level.getBlockState(pos).is(expected.getBlock()), "Gamma differs from its template at " + pos);
					}
				}
			}
		});

		// The checkpoint: an iron sword sets the detector off; without it, the guards let you in.
		BlockPos detector = new BlockPos(gx, GammaLayout.RESIDENTIAL + 1, z0 + 9);
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_3 run tp @s %.1f %d %.1f 0 0", gx + 0.5, GammaLayout.RESIDENTIAL + 1, z0 + 7.5));
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("give @a minecraft:iron_sword");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
		server.runOnServer(s -> {
			ServerLevel level = level3(s);
			check(level.getBlockState(detector).is(Level3Blocks.CHECKPOINT_DOOR), "no metal detector at " + detector);
			use(level, player(s), detector);
			check(player(s).getZ() < z0 + 9, "let through with a sword");
		});
		// Nor hidden in a bundle, or in a bundle in a shulker box.
		for (String hidden : new String[] {
				"minecraft:bundle[minecraft:bundle_contents=[{id:'minecraft:iron_sword'}]]",
				"minecraft:shulker_box[minecraft:container=[{slot:0,item:{id:'minecraft:bundle',components:{'minecraft:bundle_contents':[{id:'minecraft:iron_sword'}]}}}]]"}) {
			server.runCommand("clear @a");
			server.runCommand("give @a " + hidden);
			server.runOnServer(s -> {
				check(!player(s).getInventory().isEmpty(), "nothing given: " + hidden);
				use(level3(s), player(s), detector);
				check(player(s).getZ() < z0 + 9, "let through with " + hidden);
			});
		}
		server.runCommand("clear @a");
		server.runOnServer(s -> {
			use(level3(s), player(s), detector);
			check(player(s).getZ() > z0 + 10, "not let through without weapons: " + player(s).position());
			use(level3(s), player(s), detector.above());
			check(player(s).getZ() < z0 + 9, "not let back out");
			use(level3(s), player(s), detector);
			// No digging round the detector, nor through the outer wall.
			for (BlockPos wall : new BlockPos[] {detector.west(), new BlockPos(x0, GammaLayout.RESIDENTIAL + 1, z0 + 5)}) {
				var before = level3(s).getBlockState(wall);
				check(!before.isAir(), "no wall at " + wall);
				player(s).gameMode.destroyBlock(wall);
				check(level3(s).getBlockState(wall) == before, "dug through Gamma at " + wall);
			}
		});
		server.runCommand("gamemode spectator @a");
		shoot(context, game, gx + 1.0, GammaLayout.RESIDENTIAL + 1.6, z0 + 3.5, 0, 10, "level3_gamma_checkpoint");

		// Everyone at their place, once only however often it is asked.
		shoot(context, game, x0 + 27.5, GammaLayout.RESIDENTIAL + 1, z0 + 12.5, 0, 5, "level3_gamma_street");
		server.runOnServer(s -> {
			ServerLevel level = level3(s);
			Level3Bases.populateNear(level, seed, player(s));
			// Someone pushed away from their place is still the one there: no second one comes.
			AABB all = new AABB(x0, 0, z0, x0 + GammaLayout.W, Level3ChunkGenerator.HEIGHT, z0 + GammaLayout.D);
			Person moved = level.getEntitiesOfClass(Person.class, all, p -> p.entityTags().contains("noclip_backrooms_gamma_resident_north")).getFirst();
			moved.teleportTo(moved.getX() + 5, moved.getY(), moved.getZ());
			Level3Bases.populateNear(level, seed, player(s));
			AABB box = new AABB(x0, 0, z0, x0 + GammaLayout.W, Level3ChunkGenerator.HEIGHT, z0 + GammaLayout.D);
			for (GammaLayout.Spot spot : GammaLayout.PEOPLE) {
				String tag = "noclip_backrooms_gamma_" + spot.id();
				int count = level.getEntitiesOfClass(Person.class, box, p -> p.entityTags().contains(tag)).size();
				check(count == 1, spot.id() + ": " + count + " people");
			}
			check(level.getEntitiesOfClass(Person.class, box, p -> ShopRole.of(p) == ShopRole.MASON).size() == 1, "no Mason");
		});

		// The sniper: swing at anyone of Gamma and you are shot (resistance, or the shot would kill the test player).
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:resistance 10 3");
		context.waitTicks(10);
		server.runOnServer(s -> {
			ServerLevel level = level3(s);
			AABB box = new AABB(x0, 0, z0, x0 + GammaLayout.W, Level3ChunkGenerator.HEIGHT, z0 + GammaLayout.D);
			Person person = level.getEntitiesOfClass(Person.class, box,
					p -> p.entityTags().stream().anyMatch(tag -> tag.startsWith("noclip_backrooms_gamma_"))).getFirst();
			float health = player(s).getHealth();
			var result = net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.invoker()
					.interact(player(s), level, net.minecraft.world.InteractionHand.MAIN_HAND, person, null);
			check(result == net.minecraft.world.InteractionResult.FAIL, "the attack went through");
			check(player(s).getHealth() < health, "no sniper shot");
		});
		server.runCommand("effect clear @a");

		// No cots in Gamma's rooms (2026-12-01): one settles in a bed at an organisation's headquarters.
		for (int y = 0; y < GammaLayout.Y; y++) {
			for (int v = 0; v < GammaLayout.D; v++) {
				for (int u = 0; u < GammaLayout.W; u++) check(GammaLayout.at(u, y, v).thing() != GammaLayout.Thing.COT, "a cot in Gamma");
			}
		}
		server.runCommand("gamemode survival @a");

		// The hot spring settles the mind.
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_3 run tp @s %.1f %d %.1f",
				x0 + GammaLayout.SPRING_U0 + 2.5, GammaLayout.MALL_1, z0 + GammaLayout.SPRING_V0 + 2.5));
		game.getConnection().waitForChunksDownload();
		server.runOnServer(s -> dev.noclip.backrooms.core.rpg.PlayerRpg.drainSanity(player(s), 1000));
		float low = server.computeOnServer(s -> dev.noclip.backrooms.core.rpg.PlayerRpg.get(player(s)).sanity());
		context.waitTicks(80);
		server.runOnServer(s -> check(player(s).isInWater(), "not in the hot spring"));
		float after = server.computeOnServer(s -> dev.noclip.backrooms.core.rpg.PlayerRpg.get(player(s)).sanity());
		check(after > low + 2, "the hot spring did nothing: " + low + " -> " + after);

		// The way out to Level 11 and the elevator are there.
		int[] exit = find(GammaLayout.Thing.EXIT_DOOR), lift = find(GammaLayout.Thing.ELEVATOR);
		server.runOnServer(s -> {
			check(level3(s).getBlockState(new BlockPos(x0 + exit[0], exit[1], z0 + exit[2])).is(Level3Blocks.BASE_GAMMA_DOOR), "no door to Level 11");
			check(level3(s).getBlockState(new BlockPos(x0 + lift[0], lift[1], z0 + lift[2])).is(Level3Blocks.ELEVATOR), "no elevator");
		});

		server.runCommand("gamemode spectator @a");
		shoot(context, game, x0 + 12.5, GammaLayout.MALL_3 + 2.6, z0 + 24.5, -90, 30, "level3_gamma_atrium");
		shoot(context, game, x0 + 8.5, GammaLayout.MALL_1 + 2.6, z0 + 10.5, -60, 10, "level3_gamma_mall");
		shoot(context, game, x0 + 23.5, GammaLayout.MALL_1 + 1.6, z0 + 16.5, 0, -70, "level3_gamma_daylight");
		shoot(context, game, x0 + 24.5, GammaLayout.MALL_1 + 3.6, z0 + 28.5, 180, 25, "level3_gamma_spring");
		shoot(context, game, x0 + 9.5, GammaLayout.MALL_2 + 1.6, z0 + 15.5, 180, 5, "level3_gamma_old_quarter");
		shoot(context, game, x0 + 53.5, GammaLayout.MALL_1 + 1.6, z0 + 14.5, 180, 5, "level3_gamma_storage");
		shoot(context, game, x0 + 17.5, GammaLayout.TUNNEL + 1.6, z0 + 40.5, 90, 5, "level3_gamma_tunnel");
		shoot(context, game, x0 + 40.5, GammaLayout.ADMIN + 1.6, z0 + 43.5, 90, 5, "level3_gamma_admin_door");
		shoot(context, game, x0 + 18.5, GammaLayout.RESIDENTIAL + 1.6, z0 + 16.5, 90, 5, "level3_gamma_room");
	}

	/** The first block of something in Gamma's template, as {u, y, v}. */
	private static int[] find(GammaLayout.Thing thing) {
		for (int y = 0; y < GammaLayout.Y; y++) {
			for (int v = 0; v < GammaLayout.D; v++) {
				for (int u = 0; u < GammaLayout.W; u++) {
					GammaLayout.Bit bit = GammaLayout.at(u, y, v);
					if (bit.thing() == thing && bit.part() == 0) return new int[] {u, y, v};
				}
			}
		}
		throw new AssertionError("no " + thing + " in Gamma");
	}

	private static void use(ServerLevel level, ServerPlayer player, BlockPos pos) {
		level.getBlockState(pos).useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false));
	}

	private static void checkBlocks(TestSingleplayerContext game) {
		game.getServer().runOnServer(s -> {
			ServerLevel level = level3(s);
			for (Block block : Level3Blocks.ALL) {
				check(Language.getInstance().has(block.getDescriptionId()), "no name for " + block);
				if (block.getLootTable().isEmpty()) continue;
				var drops = Block.getDrops(block.defaultBlockState(), level, new BlockPos(3, 3, 3), null);
				check(dev.noclip.backrooms.core.LevelBlocks.dropsRight(block, drops), block + " drops itself although a level block, or not although furniture (core.LevelBlocks)");
			}
		});
	}

	private static void checkGenerated(ServerLevel level, long seed, BlockPos around) {
		for (int x = around.getX() - 24; x < around.getX() + 24; x++) {
			for (int z = around.getZ() - 24; z < around.getZ() + 24; z++) {
				for (int y : new int[] {0, Level3ChunkGenerator.FLOOR_Y, STAND, STAND + 1, STAND + 2, STAND + 4, Level3ChunkGenerator.ROOF_Y}) {
					BlockState expected = Level3ChunkGenerator.blockAt(seed, x, y, z);
					check(dev.noclip.backrooms.AfterBeds.differs(expected, level.getBlockState(new BlockPos(x, y, z))) || level.getBlockState(new BlockPos(x, y, z)).is(expected.getBlock()), "world differs from generator at " + x + ", " + y + ", " + z);
				}
			}
		}
	}

	private static void standOn(ClientGameTestContext context, TestSingleplayerContext game, int[] at) {
		var server = game.getServer();
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_3 run tp @s %.1f %d %.1f", at[0] + 0.5, STAND, at[1] + 0.5));
		server.runCommand("gamemode survival @a");
		heal(game);
		game.getConnection().waitForChunksDownload();
		context.waitTicks(5);
	}

	private static void heal(TestSingleplayerContext game) {
		game.getServer().runOnServer(s -> {
			player(s).setHealth(player(s).getMaxHealth());
			player(s).removeAllEffects();
		});
	}

	private static void useBlockFrom(ClientGameTestContext context, TestSingleplayerContext game, int[] at, int out, double distance) {
		var server = game.getServer();
		float yaw = yaw(Level3Plan.opposite(out));
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_3 run tp @s %.2f %d %.2f %.1f 20",
				at[0] + 0.5 + Level3Plan.DX[out] * distance, STAND, at[1] + 0.5 + Level3Plan.DZ[out] * distance, yaw));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
		context.getInput().lookAt(yaw, 20);
		context.waitTicks(3);
		context.getInput().pressMouse(1);
		context.waitTicks(10);
	}

	private interface Where {
		boolean test(int x, int z);
	}

	private static int[] nearest(long seed, BlockPos from, Predicate<Tile> wanted, Where where) {
		int x0 = from.getX(), z0 = from.getZ();
		for (int ring = 0; ring < 900; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					int x = x0 + dx, z = z0 + dz;
					if (wanted.test(Level3Layout.tile(seed, x, z)) && where.test(x, z)) return new int[] {x, z};
				}
			}
		}
		throw new AssertionError("nothing like that within 900 blocks");
	}

	private static float yaw(int dir) {
		return (float) Math.toDegrees(Math.atan2(-Level3Plan.DX[dir], Level3Plan.DZ[dir]));
	}

	private static void shoot(ClientGameTestContext context, TestSingleplayerContext game, double x, double y, double z, float yaw, float pitch, String name) {
		game.getServer().runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_3 run tp @s %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(25);
		game.getConnection().waitForChunksRender();
		context.runOnClient(client -> client.gui.toastManager().clear());
		context.waitTick();
		context.takeScreenshot(name);
	}

	private static ServerLevel level3(MinecraftServer server) {
		return Level3.open(server);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
