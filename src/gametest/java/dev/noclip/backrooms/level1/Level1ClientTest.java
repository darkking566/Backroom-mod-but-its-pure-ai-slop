package dev.noclip.backrooms.level1;

import dev.noclip.backrooms.core.people.Stock;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.level0.Level0;
import dev.noclip.backrooms.level1.Level1Layout.Kind;
import dev.noclip.backrooms.level1.Level1Layout.Tile;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Plays Level 1 in a real client: through a flickering wall, around the halls and corridors, a blackout, a crate, and out. */
public final class Level1ClientTest implements FabricClientGameTest {
	private static final int STAND = Level1ChunkGenerator.FLOOR_Y + 1;
	/** NOCLIP_ONLY=people,secrets runs just those sections (the full run takes a quarter of an hour); see TestFilter. */
	private static boolean only(String section) {
		return dev.noclip.backrooms.TestFilter.section(section);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!dev.noclip.backrooms.TestFilter.level("level1")) return;
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			// Not a newcomer: the first trip's cable (core.story.FirstTrip) belongs to the story test.
			server.runOnServer(s -> s.getPlayerList().getPlayers().forEach(p -> { p.setAttached(dev.noclip.backrooms.core.story.FirstTrip.DONE, true); p.setAttached(dev.noclip.backrooms.core.story.Wanderer.LED, true); }));
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			// Level 0 reshaping itself is tested on its own; here it would only move the flickering wall away.
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runCommand("gamemode survival @a");
			server.runCommand("clear @a");

			enterThroughFlickeringWall(context, game);

			server.runOnServer(s -> {
				Blackouts.holdOff(20 * 60 * 10);
				// Marauders are tested on their own below; until then none turn up by chance.
				Marauders.holdOff(s, 20 * 60 * 10);
				// Same for hounds, which come out in blackouts.
				Hounds.holdOff(s, 20 * 60 * 10);
				// And nobody moves into the settlements, or is carried off along the halls, until their own tests.
				Residents.holdOff(s, 20 * 60 * 10);
				Warps.holdOff(s, 20 * 60 * 10);
				Patrols.holdOff(s, 20 * 60 * 10);
				Workers.holdOff(s, 20 * 60 * 10);
			});
			server.runCommand("gamemode spectator @a");
			BlockPos arrival = server.computeOnServer(s -> player(s).blockPosition());
			for (int yaw = 0; yaw < 360; yaw += 90) {
				shoot(context, game, arrival.getX() + 0.5, STAND, arrival.getZ() + 0.5, yaw, 5, "level1_arrival_yaw_" + yaw);
			}
			shoot(context, game, arrival.getX() + 0.5, STAND, arrival.getZ() + 0.5, 90, -50, "level1_ceiling");
			if (only("landingNotes")) landingNotes(context, game, seed(server), arrival);

			if (only("blackout")) blackout(context, game);
			if (only("crate")) crate(context, game);
			if (only("marker")) marker(context, game);
			if (only("views")) views(context, game, seed(server));
			if (only("sectors")) sectors(context, game, seed(server));
			if (only("sectorFit")) sectorFit();
			if (only("pipeFit")) pipeFit();
			if (only("elevationPois")) elevationPois(context, game, seed(server));
			if (only("sectorPois")) sectorPois(context, game, seed(server));
			if (only("vignettes")) vignettes(context, game, seed(server));
			if (only("easterEggs")) easterEggs(context, game, seed(server));
			if (only("exits")) exits(context, game, seed(server));
			if (only("events")) events(context, game, seed(server));
			if (only("settlements")) settlements(context, game, seed(server));
			if (only("wikiSettlements")) wikiSettlements(context, game, seed(server));
			if (only("secrets")) secrets(context, game, seed(server));
			if (only("items")) items(context, game, seed(server));
			if (only("monsters")) monsters(context, game, seed(server));
			if (only("people")) people(context, game, seed(server));
			if (only("rooms")) rooms(context, game, seed(server));
			if (only("hounds")) hounds(context, game, seed(server));
			if (only("shepherdSnake")) shepherdSnake(context, game, seed(server));
			if (only("placeFacing")) placeFacing(context, game);
			if (only("bigProps")) bigProps(context, game);
			if (only("gardenPlants")) gardenPlants(context, game);
			if (only("checkBlocks")) checkBlocks(context, game);
			if (only("leaveThroughDoor")) leaveThroughDoor(context, game, seed(server));
		}
	}

	/**
	 * A bite can kill (10 health): then press Respawn, as a player would. Until then the server ignores every click on a
	 * block (ServerGamePacketListenerImpl.hasClientLoaded), which left later sections unable to place anything.
	 */
	private static void respawnIfDead(ClientGameTestContext context, TestSingleplayerContext game) {
		if (!game.getServer().computeOnServer(s -> player(s).isDeadOrDying())) return;
		context.runOnClient(mc -> {
			mc.player.respawn();
			mc.gui.setScreen(null);
		});
		game.getServer().waitFor(s -> !player(s).isDeadOrDying() && player(s).connection.hasClientLoaded(), 200);
		game.getConnection().waitForChunksDownload();
	}

	private static String wallDiag(ServerPlayer player) {
		ServerLevel level = player.level();
		var walls = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, Level1.id("level_0_walls"));
		int ring = 0, loaded = 0, tagged = 0;
		var kinds = new java.util.TreeMap<String, Integer>();
		BlockPos feet = player.blockPosition();
		for (int dx = -40; dx <= 40; dx++) {
			for (int dz = -40; dz <= 40; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d < 16 || d > 40) continue;
				ring++;
				BlockPos at = feet.offset(dx, 0, dz);
				if (!level.isLoaded(at)) continue;
				loaded++;
				BlockState lower = level.getBlockState(at);
				if (lower.is(walls) && level.getBlockState(at.above()).is(walls)) tagged++;
				kinds.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lower.getBlock()).getPath(), 1, Integer::sum);
			}
		}
		return "ring " + ring + " loaded " + loaded + " walls " + tagged + " led " + dev.noclip.backrooms.core.story.Wanderer.led(player) + " kinds " + kinds;
	}

	/** Spends a moment in Level 0, makes a wall flicker, looks at it, and walks into it. */
	private static void enterThroughFlickeringWall(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		// Well inside Stage (0,0): Level 0 repeats it past its edges, and walls only open in the Stage itself.
		// The map is random: a start in an open zone has no wall in reach, and one over a pit or chasm falls (to its death
		// once), so try standing spots on the floor, far apart; in creative a fall cannot end the test.
		// the game itself retries every ten seconds, and walls 16 to 40 blocks out only count once their chunks have loaded
		BlockPos opened = null;
		String where = "";
		server.runCommand("gamemode creative @a");
		int[] grid = {45, 105, 165, 225};
		for (int k = 0; k < grid.length * grid.length && opened == null; k++) {
			int sx = grid[k % grid.length], sz = grid[k / grid.length];
			boolean floor = server.computeOnServer(s -> {
				ServerLevel level0 = dev.noclip.backrooms.level0.Level0.open(s);
				BlockPos under = new BlockPos(sx, 32, sz); // concrete at 31, a carpet block at 32, people stand at 33
				return !level0.getBlockState(under).getCollisionShape(level0, under).isEmpty()
						&& level0.getBlockState(under.above()).getCollisionShape(level0, under.above()).isEmpty()
						&& level0.getBlockState(under.above(2)).getCollisionShape(level0, under.above(2)).isEmpty();
			});
			if (!floor) {
				where += " [" + sx + "," + sz + " no floor: " + server.computeOnServer(s -> {
					ServerLevel level0 = dev.noclip.backrooms.level0.Level0.open(s);
					return level0.getBlockState(new BlockPos(sx, 32, sz)) + "/" + level0.getBlockState(new BlockPos(sx, 33, sz)) + "/" + level0.getBlockState(new BlockPos(sx, 34, sz));
				}) + "]";
				continue;
			}
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0 run tp @s %d.5 33 %d.5 0 0", sx, sz));
			game.getConnection().waitForChunksDownload();
			context.waitTicks(40);
			game.getConnection().waitForChunksRender();
			for (int round = 0; round < 3 && opened == null; round++) {
				opened = server.computeOnServer(s -> {
					for (int tries = 0; tries < 20; tries++) {
						BlockPos found = FlickeringWalls.open(player(s));
						if (found != null) return found;
					}
					return null;
				});
				if (opened == null) context.waitTicks(20);
			}
			if (opened == null) where += server.computeOnServer(s -> " [" + player(s).position() + " ground " + player(s).onGround() + " in " + player(s).level().dimension().identifier() + " " + wallDiag(player(s)) + "]");
		}
		check(opened != null, "no flickering wall opened:" + where);
		server.runCommand("gamemode survival @a");
		final BlockPos wall = opened;
		Direction open = server.computeOnServer(s -> {
			ServerLevel level = player(s).level();
			check(level.getBlockState(wall).is(Level1Blocks.FLICKERING_WALLPAPER), "wall did not change");
			check(level.getBlockState(wall.above()).is(Level1Blocks.FLICKERING_WALLPAPER), "upper wall did not change");
			for (Direction side : Direction.Plane.HORIZONTAL) {
				boolean clear = true;
				for (int step = 1; step <= 2; step++) {
					BlockPos at = wall.relative(side, step);
					clear &= level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir()
							&& !level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty();
				}
				if (clear) return side;
			}
			return null;
		});
		check(open != null, "flickering wall faces no open floor");

		// Stand two blocks out, facing it.
		BlockPos front = wall.relative(open, 2);
		float yaw = open.getOpposite().toYRot();
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0 run tp @s %.1f %d %.1f %.1f 0",
				front.getX() + 0.5, front.getY(), front.getZ() + 0.5, yaw));
		context.waitTicks(30);
		game.getConnection().waitForChunksRender();
		context.runOnClient(client -> client.gui.toastManager().clear());
		context.takeScreenshot("level1_flickering_wall");
		check(server.computeOnServer(s -> Level0.is(player(s).level())), "left Level 0 too early");

		context.getInput().holdKeyFor(options -> options.keyUp, 40);
		for (int waited = 0; waited < 200 && !server.computeOnServer(s -> Level1.is(player(s).level())); waited += 10) {
			context.waitTicks(10);
		}
		server.runOnServer(s -> check(Level1.is(player(s).level()), "did not fall through the flickering wall at "
				+ wall + " (" + player(s).level().getBlockState(wall) + "), player at " + player(s).position() + " in " + player(s).level().dimension()));
		context.waitTicks(40);
		game.getConnection().waitForChunksRender();
		server.runOnServer(s -> {
			ServerPlayer player = player(s);
			check(Math.abs(player.getY() - STAND) < 0.01, "landed at y=" + player.getY());
			check(!player.isInWall(), "landed inside a wall");
			check(player.getHealth() == player.getMaxHealth(), "hurt on the way in");
			long seed = Level1ChunkGenerator.planSeed(player.level().getChunkSource().randomState());
			check(Level1Layout.kindAt(seed, player.getBlockX(), player.getBlockZ()) == Kind.PARKING, "did not land in a parking hall");
			BlockState left = Level0.open(s).getBlockState(wall);
			check(!left.is(Level1Blocks.FLICKERING_WALLPAPER), "flickering wall stayed open after use");
			checkGenerated(player.level(), seed, player.blockPosition());
			for (var entity : player.level().getAllEntities()) check(!(entity instanceof Mob) || entity.entityTags().contains(Residents.TAG), "a mob spawned: " + entity); // settlers move in on their own
		});
	}

	private static void blackout(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runOnServer(s -> check(litNear(s) > 0, "no working lights near the player"));
		server.runOnServer(s -> Blackouts.startNow());
		server.waitFor(s -> Blackouts.phase() == Blackouts.Phase.DARK, 200);
		context.waitTicks(15);
		game.getConnection().waitForChunksRender();
		server.runOnServer(s -> check(litNear(s) == 0, "lights still on in a blackout"));
		context.takeScreenshot("level1_blackout");
		server.runOnServer(s -> Blackouts.endNow());
		server.waitFor(s -> Blackouts.phase() == Blackouts.Phase.NORMAL, 100);
		context.waitTicks(15);
		server.runOnServer(s -> {
			check(litNear(s) > 0, "lights did not come back");
			Blackouts.holdOff(20 * 60 * 10);
		});
	}

	/** A crate turns up behind the player; looking at it and right-clicking spills its contents. */
	private static void crate(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runCommand("gamemode survival @a");
		context.waitTicks(10);
		BlockPos crate = server.computeOnServer(s -> Crates.spawnBehind(player(s)));
		check(crate != null, "no crate appeared");
		server.runOnServer(s -> {
			ServerPlayer player = player(s);
			Vec3 toCrate = Vec3.atCenterOf(crate).subtract(player.position());
			check(toCrate.horizontalDistance() >= 4, "crate appeared too close");
			check(player.getLookAngle().dot(toCrate.normalize()) < 0, "crate appeared in front of the player");
		});

		// Step up beside it and look down at it.
		Direction side = server.computeOnServer(s -> {
			ServerLevel level = level1(s);
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				BlockPos next = crate.relative(direction);
				if (level.getBlockState(next).isAir() && level.getBlockState(next.above()).isAir()
						&& !level.getBlockState(next.below()).getCollisionShape(level, next.below()).isEmpty()) return direction;
			}
			return null;
		});
		check(side != null, "nowhere to stand by the crate");
		BlockPos stand = crate.relative(side);
		float yaw = side.getOpposite().toYRot();
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f %.1f 48",
				stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, yaw));
		context.waitTicks(10);
		context.getInput().lookAt(yaw, 48);
		context.waitTicks(5);
		context.takeScreenshot("level1_crate");
		context.getInput().pressMouse(1);
		context.waitTicks(10);
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			check(!level.getBlockState(crate).is(Level1Blocks.SUPPLY_CRATE), "crate did not open");
			// Whatever spilled lands at the player's feet and may already be picked up.
			boolean spilled = !level.getEntitiesOfClass(ItemEntity.class, new AABB(crate).inflate(3)).isEmpty();
			check(spilled || !player(s).getInventory().isEmpty(), "crate was empty");
		});
		server.runCommand("gamemode spectator @a");
	}

	/** The Trader's Keep sells for alloy, Hippocrates-1 mends for free; a picture of each other settlement too. */
	private static void wikiSettlements(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		server.runCommand("gamemode spectator @a");
		for (Level1Layout.Base base : new Level1Layout.Base[] {Level1Layout.Base.TOMS, Level1Layout.Base.SIGNUP, Level1Layout.Base.CORNUCOPIA}) {
			int[] at = nearestBase(seed, base);
			shoot(context, game, at[0] * 64 + 31.5, STAND, at[1] * 64 + 11.5, 0, 0, "level1_" + base.name().toLowerCase());
		}
		int[] keep = nearestBase(seed, Level1Layout.Base.TRADERS_KEEP);
		shoot(context, game, keep[0] * 64 + 31.5, STAND, keep[1] * 64 + 11.5, 0, 0, "level1_traders_keep");
		server.runOnServer(s -> player(s).getInventory().clearContent());
		server.runCommand("give @a noclip_backrooms:alloy 1");
		standAndUse(context, game, keep[0] * 64 + 24.5, keep[1] * 64 + 26.5, 180, 35);
		server.runOnServer(s -> {
			check(player(s).getInventory().countItem(Level1Items.ALLOY) == 0, "the counter took no alloy");
			boolean got = !level1(s).getEntitiesOfClass(ItemEntity.class, new AABB(player(s).blockPosition()).inflate(5)).isEmpty()
					|| !player(s).getInventory().isEmpty();
			check(got, "the counter gave nothing");
		});
		int[] clinic = nearestBase(seed, Level1Layout.Base.HIPPOCRATES);
		shoot(context, game, clinic[0] * 64 + 31.5, STAND, clinic[1] * 64 + 11.5, 0, 0, "level1_hippocrates");
		server.runOnServer(s -> player(s).setHealth(4.0F));
		standAndUse(context, game, clinic[0] * 64 + 24.5, clinic[1] * 64 + 25.5, 180, 22);
		server.runOnServer(s -> check(player(s).getHealth() >= player(s).getMaxHealth() - 0.1F, "the clinic bed did not mend the player"));

		// The people move in, once.
		server.runCommand("gamemode spectator @a");
		int came = server.computeOnServer(s -> Residents.populate(level1(s), clinic[0], clinic[1]));
		check(came == 2, "the medics did not move into Hippocrates-1: " + came);
		check(server.computeOnServer(s -> Residents.populate(level1(s), clinic[0], clinic[1])) == 0, "the medics moved in twice");
		shoot(context, game, clinic[0] * 64 + 31.5, STAND, clinic[1] * 64 + 11.5, 0, 0, "level1_hippocrates_people");
		int[] fort = nearestBase(seed, Level1Layout.Base.CORNUCOPIA);
		// The district has to be loaded for anyone to move in.
		shoot(context, game, fort[0] * 64 + 31.5, STAND, fort[1] * 64 + 11.5, 0, 0, "level1_cornucopia");
		check(server.computeOnServer(s -> Residents.populate(level1(s), fort[0], fort[1])) > 0, "no one is at Cornucopia");
		shoot(context, game, fort[0] * 64 + 31.5, STAND, fort[1] * 64 + 11.5, 0, 0, "level1_cornucopia_people");

		// Where the copper pipes crowd in, the way to Level 2 (open now that Level 2 exists).
		BlockPos pipes = null;
		for (int rx = -6; rx <= 6 && pipes == null; rx++) {
			for (int rz = -6; rz <= 6 && pipes == null; rz++) {
				int cx = rx * 256 + 128, cz = rz * 256 + 128;
				for (int dx = -8; dx <= 8 && pipes == null; dx++) {
					for (int dz = -8; dz <= 8 && pipes == null; dz++) {
						double zone = Level1Layout.pipeZone(seed, cx + dx, cz + dz);
						if (zone >= 0 && zone <= 0.06 && Level1Layout.tile(seed, cx + dx, cz + dz) == Tile.FLOOR
								&& Level1Layout.kindAt(seed, cx + dx, cz + dz) != Kind.CORRIDORS) pipes = new BlockPos(cx + dx, STAND, cz + dz);
					}
				}
			}
		}
		check(pipes != null, "no pipe zone near the origin");
		shoot(context, game, pipes.getX() + 0.5, STAND, pipes.getZ() + 0.5, 90, 5, "level1_pipe_zone");
		server.runCommand("gamemode survival @a");
		server.waitFor(s -> dev.noclip.backrooms.level2.Level2.is(player(s).level()), 80);
		server.runCommand("gamemode spectator @a");
		// Gauges on the pillars and thicker pipes overhead, toward the middle of the pipe zone.
		long pipeSeed = seed;
		BlockPos gauge = null;
		for (int dx = -30; dx <= 30 && gauge == null; dx++) {
			for (int dz = -30; dz <= 30 && gauge == null; dz++) {
				if (Level1ChunkGenerator.blockAt(pipeSeed, pipes.getX() + dx, Level1ChunkGenerator.FLOOR_Y + 2, pipes.getZ() + dz).is(Level1Blocks.PIPE_GAUGE)) {
					gauge = new BlockPos(pipes.getX() + dx, Level1ChunkGenerator.FLOOR_Y + 2, pipes.getZ() + dz);
				}
			}
		}
		check(gauge != null, "no pipe gauge in the pipe zone");
		Direction away = Level1ChunkGenerator.blockAt(pipeSeed, gauge.getX(), gauge.getY(), gauge.getZ()).getValue(PhosphorMarkBlock.FACING);
		server.runCommand("gamemode spectator @a");
		shoot(context, game, gauge.getX() + 0.5 + away.getStepX() * 3, STAND, gauge.getZ() + 0.5 + away.getStepZ() * 3, away.getOpposite().toYRot(), 0, "level1_pipe_gauge");
		server.runCommand("gamemode spectator @a");

		// The zone is not Euclidean: carried a bay or two along the hall, heading kept.
		// not every hall can carry someone (a corridor zone, a settlement, a pit on the far side): try the first few landings
		boolean warped = false;
		for (int k = 0; k < 8 && !warped; k++) {
			// landings a few districts apart: nearby points all round to the same aisle spot
			int[] spot = Level1Layout.landing(seed, k * 300, -k * 230);
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f 0 0", spot[0] + 0.5, STAND, spot[1] + 0.5));
			server.runCommand("gamemode survival @a");
			context.waitTicks(20);
			warped = server.computeOnServer(s -> {
				for (int jumps = 1; jumps <= 2; jumps++) {
					for (int sign = 1; sign >= -1; sign -= 2) {
						if (Warps.warp(level1(s), player(s), new Vec3(1, 0, 0), sign, jumps)) return true;
					}
				}
				return false;
			});
		}
		check(warped, "the hall carried no one anywhere");
		server.runCommand("gamemode spectator @a");
		server.runCommand("gamemode spectator @a");
	}

	private static boolean nearSettlementAround(long seed, int[] spot) {
		for (int dx = -28; dx <= 28; dx += 4) {
			for (int dz = -28; dz <= 28; dz += 4) {
				if (Marauders.nearSettlement(seed, spot[0] + dx, spot[1] + dz)) return true;
			}
		}
		return false;
	}

	private static boolean nearThreshold(long seed, int[] spot) {
		for (int dx = -6; dx <= 6; dx += 3) {
			for (int dz = -6; dz <= 6; dz += 3) {
				double pipes = Level1Layout.pipeZone(seed, spot[0] + dx, spot[1] + dz), glitch = Level1Layout.glitchZone(seed, spot[0] + dx, spot[1] + dz);
				if (pipes >= 0 && pipes <= 0.2 || glitch >= 0 && glitch <= 0.3) return true;
			}
		}
		return false;
	}

	/** The patrol, the workers, the lock, the smoke, the secret route to the Hub and the glitch trail. */
	private static void secrets(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		server.runCommand("gamemode spectator @a");

		// Every settlement with its people, seen from inside.
		for (Level1Layout.Base base : Level1Layout.Base.values()) {
			if (base == Level1Layout.Base.NONE) continue;
			int[] at = nearestBase(seed, base);
			shoot(context, game, at[0] * 64 + 31.5, STAND, at[1] * 64 + 11.5, 0, 0, "level1_tour_" + base.name().toLowerCase() + "_outside");
			server.runOnServer(s -> Residents.populate(level1(s), at[0], at[1]));
			shoot(context, game, at[0] * 64 + 31.5, STAND, at[1] * 64 + 40.5, 180, 10, "level1_tour_" + base.name().toLowerCase());
		}

		// M.E.G. patrols are disabled in Level1.register(); verify none are active.
		check(Patrols.active() == 0, "patrols should remain inactive while disabled");

		// A natural lock in a doorway shuts the whole room for good.
		int[] corridor = null;
		for (int ring = 0; ring < 10 && corridor == null; ring++) {
			for (int dx = -ring; dx <= ring && corridor == null; dx++) {
				for (int dz = -ring; dz <= ring && corridor == null; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) == ring && !Level1Layout.doorways(seed, dx, dz).isEmpty()) corridor = new int[] {dx, dz};
				}
			}
		}
		check(corridor != null, "no room with a doorway near the origin");
		int[] room = corridor;
		CorridorPlan.Doorway doorway = Level1Layout.doorways(seed, room[0], room[1]).getFirst();
		BlockPos lock = new BlockPos(room[0] * 64 + doorway.lockX(), Level1ChunkGenerator.LOW_CEILING_Y - 1, room[1] * 64 + doorway.lockZ());
		shoot(context, game, lock.getX() + 0.5, STAND, lock.getZ() + 0.5, 0, 0, "level1_lock_place");
		server.runOnServer(s -> level1(s).setBlock(lock, Level1Blocks.NATURAL_LOCK.defaultBlockState(), 3));
		server.runCommand("gamemode survival @a");
		context.waitTicks(10);
		shoot(context, game, lock.getX() + 0.5, STAND, lock.getZ() + 0.5, 0, 0, "level1_lock");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			level.getBlockState(lock).useWithoutItem(level, player(s), new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(lock), Direction.NORTH, lock, false));
			for (int[] tile : doorway.tiles()) {
				BlockPos at = new BlockPos(room[0] * 64 + tile[0], STAND, room[1] * 64 + tile[1]);
				check(level.getBlockState(at).is(Level1Blocks.SEALED_DOOR), "a doorway of the room was not sealed at " + at);
			}
		});
		context.waitTicks(10);
		server.runCommand("gamemode spectator @a");
		// The sealed doorway, seen from either side along the passage.
		boolean throughX = doorway.tiles()[0][0] == doorway.tiles()[1][0];
		for (int side = -3; side <= 3; side += 6) {
			int cx = lock.getX() + (throughX ? side : 0), cz = lock.getZ() + (throughX ? 0 : side);
			if (!Level1Layout.tile(seed, cx, cz).walkable()) continue;
			float yaw = throughX ? (side < 0 ? -90 : 90) : (side < 0 ? 0 : 180);
			shoot(context, game, cx + 0.5, STAND, cz + 0.5, yaw, 0, "level1_sealed_door");
			break;
		}

		// Smoke chokes a camp in the corridors.
		BlockPos camp = find(seed, room[0] * 64 + 22, room[1] * 64 + 22, Tile.CORRIDOR);
		shoot(context, game, camp.getX() + 0.5, STAND, camp.getZ() + 0.5, 0, 0, "level1_smoke_place");
		server.runOnServer(s -> {
			level1(s).setBlock(camp.east(), net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState(), 3);
			player(s).setHealth(player(s).getMaxHealth());
		});
		server.runCommand("gamemode survival @a");
		context.waitTicks(70);
		server.runOnServer(s -> check(player(s).getHealth() < player(s).getMaxHealth(), "the campfire smoke did not choke the player"));
		server.runCommand("gamemode spectator @a");

		// Shadows at work in the Tailchase Sector.
		BlockPos tail = null;
		for (int rx = -6; rx <= 6 && tail == null; rx++) {
			for (int rz = -6; rz <= 6 && tail == null; rz++) {
				int x = rx * 256 + 128, z = rz * 256 + 128;
				if (Level1Layout.sector(seed, x, z) != Level1Layout.Sector.TAILCHASE) continue;
				for (int dx = 0; dx < 128 && tail == null; dx += 9) {
					if (Level1Layout.tile(seed, x + dx, z) == Tile.FLOOR && Level1Layout.kindAt(seed, x + dx, z) != Kind.CORRIDORS) tail = new BlockPos(x + dx, STAND, z);
				}
			}
		}
		check(tail != null, "no Tailchase sector near the origin");
		shoot(context, game, tail.getX() + 0.5, STAND, tail.getZ() + 0.5, 0, 5, "level1_tailchase_place");
		check(server.computeOnServer(s -> Workers.spawnNear(level1(s), player(s), seed, level1(s).getRandom())), "no worker could be placed");
		Vec3 worker = server.computeOnServer(s -> level1(s).getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(player(s).blockPosition()).inflate(40),
				m -> m.entityTags().contains(Workers.TAG)).getFirst().position());
		// From five blocks off along a line of clear floor, so no pillar is in the way.
		for (Direction side : Direction.Plane.HORIZONTAL) {
			boolean clear = true;
			for (int i = 1; i <= 5; i++) {
				Tile along = Level1Layout.tile(seed, (int) Math.floor(worker.x) + side.getStepX() * i, (int) Math.floor(worker.z) + side.getStepZ() * i);
				clear &= along == Tile.FLOOR || along == Tile.LINE || along == Tile.DAMP;
			}
			if (clear) {
				shoot(context, game, worker.x + side.getStepX() * 5, STAND, worker.z + side.getStepZ() * 5, side.getOpposite().toYRot(), 8, "level1_worker");
				break;
			}
		}

		// The secret order of doors leads to the Hub.
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			LevelExits.use(player(s), "22");
			LevelExits.use(player(s), "1.2");
			LevelExits.use(player(s), "19");
		});
		check(HubRoute.completions() == 1, "the route to the Hub did not complete");
		server.runCommand("gamemode spectator @a");

		// The glitch trail grows more broken toward Level 38.
		BlockPos trail = null;
		for (int ring = 0; ring < 14 && trail == null; ring++) {
			for (int dx = -ring; dx <= ring && trail == null; dx++) {
				for (int dz = -ring; dz <= ring && trail == null; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					for (int ox = -3; ox <= 3 && trail == null; ox++) {
						for (int oz = -3; oz <= 3 && trail == null; oz++) {
							int x = dx * 64 + 32 + ox, z = dz * 64 + 32 + oz;
							double zone = Level1Layout.glitchZone(seed, x, z);
							if (zone >= 0 && zone <= 0.1 && Level1Layout.tile(seed, x, z) == Tile.CORRIDOR) trail = new BlockPos(x, STAND, z);
						}
					}
				}
			}
		}
		check(trail != null, "no glitch trail near the origin");
		context.waitTicks(60);
		int refused = LevelExits.refusals();
		shoot(context, game, trail.getX() + 0.5, STAND, trail.getZ() + 0.5, 0, 0, "level1_glitch_trail");
		server.runCommand("gamemode survival @a");
		context.waitTicks(30);
		check(LevelExits.refusals() > refused, "the glitch trail led nowhere");
		server.runCommand("gamemode spectator @a");
	}

	/** One picture of every sector, found by scanning the regions around the origin for a hall floor in each. */
	private static void sectors(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		for (Level1Layout.Sector sector : Level1Layout.Sector.values()) {
			BlockPos spot = null;
			for (int rx = -4; rx <= 4 && spot == null; rx++) {
				for (int rz = -4; rz <= 4 && spot == null; rz++) {
					int x = rx * 256 + 128, z = rz * 256 + 128;
					if (Level1Layout.sector(seed, x, z) != sector) continue;
					for (int dx = 0; dx < 128 && spot == null; dx += 9) {
						Tile tile = Level1Layout.tile(seed, x + dx, z);
						if (tile == Tile.FLOOR && Level1Layout.kindAt(seed, x + dx, z) != Kind.CORRIDORS) spot = new BlockPos(x + dx, STAND, z);
					}
				}
			}
			check(spot != null, "no " + sector + " sector near the origin");
			shoot(context, game, spot.getX() + 0.5, STAND, spot.getZ() + 0.5, 90, 5, "level1_sector_" + sector.name().toLowerCase());
		}
	}

	/** A settlement marker is hung on a pillar nearby; right-clicking takes its supplies once and leaves the bare cloth. */
	private static void marker(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		BlockPos marker = server.computeOnServer(s -> Markers.hangOnPillar(level1(s), player(s)));
		check(marker != null, "no marker was hung");
		Direction out = server.computeOnServer(s -> level1(s).getBlockState(marker).getValue(SettlementMarkerBlock.FACING));
		BlockPos stand = marker.relative(out, 2);
		server.runOnServer(s -> check(level1(s).getBlockState(new BlockPos(stand.getX(), STAND, stand.getZ())).isAir(), "nowhere to stand by the marker"));
		server.runOnServer(s -> player(s).getInventory().clearContent());
		standAndUse(context, game, stand.getX() + 0.5, stand.getZ() + 0.5, out.getOpposite().toYRot(), 0);
		context.takeScreenshot("level1_marker");
		server.runOnServer(s -> {
			check(level1(s).getBlockState(marker).getValue(SettlementMarkerBlock.TAKEN), "the marker's supplies were not taken");
			boolean spilled = !level1(s).getEntitiesOfClass(ItemEntity.class, new AABB(marker).inflate(4)).isEmpty();
			check(spilled || !player(s).getInventory().isEmpty(), "the marker gave nothing");
		});
		server.runCommand("gamemode spectator @a");
	}

	/** Pictures of each part of the level, found from the floor plan. */
	private static void views(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		int[] warehouse = nearestDistrict(seed, Kind.WAREHOUSE);
		int[] aisle = Level1Layout.aisleSpot(warehouse[0], warehouse[1], warehouse[0] * 64 + 32, warehouse[1] * 64 + 32);
		shoot(context, game, aisle[0] + 0.5, STAND, aisle[1] + 0.5, 90, 5, "level1_warehouse");

		// A green sign over a doorway, seen from the hall.
		BlockPos sign = findNear(seed, Tile.OPENING_SIGN);
		Direction away = Math.floorMod(sign.getX(), 64) == 0 ? Direction.WEST : Direction.NORTH;
		if (Level1Layout.kindAt(seed, sign.getX() + away.getStepX(), sign.getZ() + away.getStepZ()) == Kind.CORRIDORS) away = away.getOpposite();
		// some seeds put the sign where that side is wall: take the first side with open floor
		for (Direction d : Direction.Plane.HORIZONTAL) {
			if (Level1Layout.tile(seed, sign.getX() + away.getStepX(), sign.getZ() + away.getStepZ()).walkable()) break;
			away = d;
		}
		lookBack(context, game, seed, sign, away, "level1_corridor_entrance", -8);

		// Inside the corridors, looking down a passage.
		int[] corridors = nearestDistrict(seed, Kind.CORRIDORS);
		BlockPos inside = find(seed, corridors[0] * 64 + 22, corridors[1] * 64 + 22, Tile.CORRIDOR);
		Direction along = longestView(seed, inside);
		shoot(context, game, inside.getX() + 0.5, STAND, inside.getZ() + 0.5, along.toYRot(), 5, "level1_corridor");

		BlockPos desk = findNear(seed, Tile.DESK);
		shoot(context, game, desk.getX() + 0.5, STAND, desk.getZ() + 2.5, 180, 25, "level1_office");
		BlockPos bed = findNear(seed, Tile.BED);
		shoot(context, game, bed.getX() + 0.5, STAND, bed.getZ() + 2.5, 180, 25, "level1_infirmary");
		BlockPos gallery = findNear(seed, Tile.GALLERY);
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (Level1Layout.tile(seed, gallery.getX() + side.getStepX(), gallery.getZ() + side.getStepZ()).walkable()) {
				lookBack(context, game, seed, gallery, side, "level1_gallery", 5);
				break;
			}
		}
		BlockPos brick = findNear(seed, Tile.BRICK);
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (Level1Layout.tile(seed, brick.getX() + side.getStepX(), brick.getZ() + side.getStepZ()).walkable()) {
				lookBack(context, game, seed, brick, side, "level1_brick", 5);
				break;
			}
		}
	}

	/**
	 * Every kind of exit to another level, as generated: a picture of each, a shut one refusing,
	 * the lone door frame passed back and forth, and the stairs up into Level 0.
	 */
	private static void exits(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		server.runCommand("gamemode spectator @a");
		for (Level1Exit exit : Level1Exit.values()) {
			HallPlan.Placed placed = nearestExit(seed, exit);
			int[] spot = placed.spot();
			double x = spot[0] + 0.5, z = spot[1] + 0.5;
			String name = "level1_exit_" + exit.level.replace('.', '_');
			switch (exit.shape) {
				case CORE_DOOR, CORE_PAINTING, CORE_OUTLETS -> {
					int[] out = HallPlan.FACES[placed.face()];
					float yaw = facing(out);
					shoot(context, game, x + out[0] * 3, STAND, z + out[1] * 3, yaw, exit.shape == Level1Exit.Shape.CORE_OUTLETS ? 25 : 5, name);
				}
				case PILLAR -> shoot(context, game, x - 3, STAND, z, -90, 5, name);
				case HATCH -> shoot(context, game, x, STAND, z + 2.5, 180, 50, name);
				case FRAME -> shoot(context, game, x, STAND, z + 4, 180, 5, name);
				case STAIRS_DOWN -> shoot(context, game, x + 0.5, STAND, z - 2.5, 0, 40, name);
				case STAIRS_UP -> shoot(context, game, x + 0.5, STAND, z - 3, 0, -25, name);
			}
		}

		// A door to a level that does not exist yet stays shut and says so.
		HallPlan.Placed shop = nearestExit(seed, Level1Exit.AUTOMATIC_DOOR);
		int[] door = shop.spot();
		int[] out = HallPlan.FACES[shop.face()];
		float yaw = facing(out);
		int refused = dev.noclip.backrooms.core.LevelExits.refusals();
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f %.1f 20",
				door[0] + 0.5 + out[0] * 1.5, STAND, door[1] + 0.5 + out[1] * 1.5, yaw));
		server.runCommand("gamemode survival @a");
		context.waitTicks(10);
		context.getInput().lookAt(yaw, 20);
		context.waitTicks(3);
		context.getInput().pressMouse(1);
		context.waitTicks(10);
		context.takeScreenshot("level1_exit_closed");
		server.runOnServer(s -> {
			check(dev.noclip.backrooms.core.LevelExits.refusals() > refused, "the door to Level 197 did not refuse");
			check(Level1.is(player(s).level()), "a closed door let the player through");
		});

		// Back and forth through the lone frame: the fourth pass tries to go to 1.1, which is not open either.
		HallPlan.Placed frame = nearestExit(seed, Level1Exit.DOOR_FRAME);
		int[] at = frame.spot();
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f 180 0",
				at[0] + 0.5, STAND, at[1] + 3.0));
		context.waitTicks(20);
		int before = dev.noclip.backrooms.core.LevelExits.refusals();
		for (int pass = 0; pass < DoorFrameBlock.PASSES; pass++) {
			boolean forward = pass % 2 == 0;
			context.getInput().holdKeyFor(options -> forward ? options.keyUp : options.keyDown, 22);
			context.waitTicks(6);
		}
		context.waitTicks(10);
		server.runOnServer(s -> check(dev.noclip.backrooms.core.LevelExits.refusals() > before, "going back and forth through the frame did nothing"));

		// The stairs up, rarest of all, climb back into Level 0.
		HallPlan.Placed stairs = nearestExit(seed, Level1Exit.STAIRS_UP);
		int[] bottom = stairs.spot();
		float healthBefore = server.computeOnServer(s -> player(s).getHealth()); // regrowth in the Backrooms is slow: earlier sections may have left a scratch
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f 0 0",
				bottom[0] + 1.0, STAND, bottom[1] - 0.5));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		// short steps: once up in Level 0, keep still, or the key held on walks the player into one of its pits
		for (int steps = 0; steps < 12 && !server.computeOnServer(s -> Level0.is(player(s).level())); steps++) {
			context.getInput().holdKeyFor(options -> options.keyUp, 10);
		}
		server.waitFor(s -> Level0.is(player(s).level()), 200);
		context.waitTicks(30);
		game.getConnection().waitForChunksRender();
		context.takeScreenshot("level1_stairs_into_level0");
		server.runOnServer(s -> {
			ServerPlayer player = player(s);
			check(!player.isInWall(), "came up inside a Level 0 wall");
			check(player.getHealth() >= healthBefore, "hurt on the stairs: " + player.getHealth() + "/" + player.getMaxHealth() + " last " + player.getLastDamageSource() + " at " + player.blockPosition() + " in " + player.level().dimension());
		});
		// Back to Level 1 for the rest of the test.
		server.runCommand("gamemode spectator @a");
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f",
				bottom[0] + 1.0, STAND, bottom[1] - 1.5));
		context.waitTicks(20);
	}

	/** The yaw that looks back at an exit from the side it faces. */
	private static float facing(int[] out) {
		return (float) Math.toDegrees(Math.atan2(out[0], -out[1]));
	}

	/** The toll booth's drawer, the generator in a blackout, the crate with eyes, and a stray by a crate. */
	private static void events(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		server.runCommand("gamemode spectator @a");
		server.runCommand("clear @a");

		HallPlan.PlacedProp booth = nearestProp(seed, HallPlan.Prop.TOLL_BOOTH);
		shoot(context, game, booth.x0() + 3.5, STAND, booth.z0() + 12.5, 180, 0, "level1_toll_booth");
		standAndUse(context, game, booth.x0() + 3.5, booth.z0() + 8.5, 180, 45);
		server.runOnServer(s -> {
			BlockPos drawer = new BlockPos(booth.x0() + 3, STAND, booth.z0() + 7);
			if (!level1(s).getBlockState(drawer).is(Level1Blocks.BOOTH_DRAWER)) {
				long planSeed = Level1ChunkGenerator.planSeed(level1(s).getChunkSource().randomState());
				check(false, "booth drawer missing at " + drawer + ": now " + level1(s).getBlockState(drawer) + " loaded " + level1(s).isLoaded(drawer)
						+ " generator says " + Level1ChunkGenerator.blockAt(planSeed, drawer.getX(), drawer.getY(), drawer.getZ())
						+ " booth " + booth + " player " + player(s).blockPosition() + " mode " + player(s).gameMode());
			}
			check(level1(s).getBlockState(drawer).getValue(BoothDrawerBlock.EMPTY), "drawer not emptied");
			check(level1(s).getBlockState(drawer).getValue(BoothDrawerBlock.FACING) == Direction.SOUTH, "drawer front does not face into the booth");
			boolean flashlight = false;
			for (int i = 0; i < 36; i++) {
				flashlight |= BuiltInRegistries.ITEM.getKey(player(s).getInventory().getItem(i).getItem()).getPath().equals("flashlight");
			}
			check(flashlight, "no flashlight from the drawer");
		});
		context.takeScreenshot("level1_booth_drawer");
		// From outside the front window: the drawer's back is the booth's panel, not another drawer.
		shoot(context, game, booth.x0() + 3.5, STAND + 0.6, booth.z0() + 5.2, 0, 35, "level1_booth_drawer_back");

		HallPlan.PlacedProp room = nearestProp(seed, HallPlan.Prop.GENERATOR_ROOM);
		int[] door = room.door();
		int[] out = HallPlan.FACES[room.face()];
		float inward = facing(out);
		server.runCommand("gamemode spectator @a");
		shoot(context, game, door[0] + 0.5 + out[0] * 4, STAND, door[1] + 0.5 + out[1] * 4, inward, 0, "level1_generator_room");
		server.runOnServer(s -> Blackouts.startNow());
		server.waitFor(s -> Blackouts.phase() == Blackouts.Phase.DARK, 200);
		standAndUse(context, game, door[0] + 0.5 - out[0], door[1] + 0.5 - out[1], inward, 40);
		context.takeScreenshot("level1_generator_in_blackout");
		server.waitFor(s -> Blackouts.phase() == Blackouts.Phase.NORMAL, 60);
		server.runOnServer(s -> Blackouts.holdOff(20 * 60 * 10));

		HallPlan.PlacedProp crate = nearestProp(seed, HallPlan.Prop.EYED_CRATE);
		int[] at = crate.spot();
		server.runCommand("gamemode spectator @a");
		shoot(context, game, at[0] - 1.5, STAND, at[1] + 0.5, -90, 25, "level1_eyed_crate");
		server.runCommand("clear @a");
		standAndUse(context, game, at[0] - 1.5, at[1] + 0.5, -90, 30);
		server.runOnServer(s -> {
			check(level1(s).getBlockState(new BlockPos(at[0], STAND, at[1])).is(Level1Blocks.SHUT_EYED_CRATE), "the eyes did not close");
			boolean spilled = !level1(s).getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(at[0], STAND, at[1])).inflate(3)).isEmpty();
			check(spilled || !player(s).getInventory().isEmpty(), "the crate with eyes was empty");
		});

		// A stray turns up by a crate, and bolts once someone comes close.
		server.runCommand("gamemode spectator @a");
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f",
				at[0] + 0.5, STAND, at[1] + 14.5));
		context.waitTicks(5);
		BlockPos crateAt = new BlockPos(at[0], STAND, at[1]);
		check(server.computeOnServer(s -> Strays.beside(level1(s), crateAt) != null), "no room for a stray by the crate");
		server.runOnServer(s -> check(!level1(s).getEntitiesOfClass(net.minecraft.world.entity.animal.feline.Cat.class,
				new AABB(crateAt).inflate(2)).isEmpty(), "no stray appeared"));
		context.takeScreenshot("level1_stray");
		standAndUse(context, game, at[0] - 1.5, at[1] + 0.5, -90, 0);
		context.waitTicks(20);
		server.runOnServer(s -> check(level1(s).getEntitiesOfClass(net.minecraft.world.entity.animal.feline.Cat.class,
				new AABB(crateAt).inflate(6)).isEmpty(), "the stray did not run off"));
	}

	/** Both settlements: a look in through the way in, no beds at the outpost (2026-12-01), and a share from a locker. */
	private static void settlements(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		int[] outpost = nearestBase(seed, Level1Layout.Base.FIRST_LIGHT);
		int x0 = outpost[0] * 64, z0 = outpost[1] * 64;
		server.runCommand("gamemode spectator @a");
		shoot(context, game, x0 + 31.5, STAND, z0 + 11.5, 0, 0, "level1_first_light");
		shoot(context, game, x0 + 22.5, STAND, z0 + 30.5, 180, 10, "level1_first_light_cots");

		server.runCommand("clear @a");
		// One settles at an organisation's headquarters now, never at an outpost (2026-12-01).
		server.runOnServer(s -> {
			for (BlockPos p : BlockPos.betweenClosed(new BlockPos(x0, STAND, z0), new BlockPos(x0 + 63, STAND, z0 + 63))) {
				check(!level1(s).getBlockState(p).is(Level1Blocks.COT), "a cot at First Light, at " + p);
			}
		});
		standAndUse(context, game, x0 + 34.5, z0 + 42.5, 0, 30);
		server.runOnServer(s -> {
			boolean spilled = !level1(s).getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(x0 + 34, STAND, z0 + 44)).inflate(3)).isEmpty();
			check(spilled || !player(s).getInventory().isEmpty(), "the locker gave nothing");
		});
		// Empty now; a piece of alloy buys another share.
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.0 with noclip_backrooms:alloy 2");
		standAndUse(context, game, x0 + 34.5, z0 + 42.5, 0, 30);
		server.runOnServer(s -> check(player(s).getInventory().countItem(Level1Items.ALLOY) == 1, "the locker did not take alloy"));
		// Settling is undone by sleeping elsewhere; for the rest of the test, home is the Overworld again.
		server.runCommand("execute in minecraft:overworld run spawnpoint @a 0 -60 0");

		int[] camp = nearestBase(seed, Level1Layout.Base.BLINK);
		int cx = camp[0] * 64, cz = camp[1] * 64;
		server.runCommand("gamemode spectator @a");
		shoot(context, game, cx + 31.5, STAND, cz + 11.5, 0, 0, "level1_blink");
		shoot(context, game, cx + 24.5, STAND, cz + 31.5, 180, 10, "level1_blink_fire");
	}

	/** Almond water clears a Red Room's effects and leaves the bottle; phosphor powder leaves a mark that glows in a blackout. */
	private static void items(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		int[] spot = Level1Layout.landing(seed, 0, 0);
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f 0 0",
				spot[0] + 0.5, STAND, spot[1] + 0.5));
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.0 with noclip_backrooms:almond_water");
		server.runCommand("effect give @a minecraft:nausea 30");
		server.runCommand("effect give @a minecraft:darkness 30");
		context.waitTicks(10);
		context.getInput().holdMouse(1);
		context.waitTicks(45);
		context.getInput().releaseMouse(1);
		context.waitTicks(5);
		server.runOnServer(s -> {
			ServerPlayer player = player(s);
			check(!player.hasEffect(net.minecraft.world.effect.MobEffects.NAUSEA), "almond water left the nausea");
			check(!player.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS), "almond water left the darkness");
			check(player.getInventory().getItem(0).is(net.minecraft.world.item.Items.GLASS_BOTTLE), "no empty bottle after drinking");
		});

		server.runCommand("item replace entity @a hotbar.0 with noclip_backrooms:phosphor_powder 4");
		context.waitTicks(5);
		context.getInput().lookAt(0, 60);
		context.waitTicks(3);
		context.getInput().pressMouse(1);
		context.waitTicks(5);
		server.runOnServer(s -> {
			ServerPlayer player = player(s);
			int marks = 0;
			for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-3, -1, -3), player.blockPosition().offset(3, 1, 3))) {
				if (player.level().getBlockState(pos).is(Level1Blocks.PHOSPHOR_MARK)) marks++;
			}
			check(marks == 1, "phosphor left " + marks + " marks");
			check(player.getInventory().getItem(0).getCount() == 3, "phosphor powder not used up");
		});
		server.runOnServer(s -> Blackouts.startNow());
		server.waitFor(s -> Blackouts.phase() == Blackouts.Phase.DARK, 200);
		context.waitTicks(10);
		context.takeScreenshot("level1_phosphor_in_blackout");
		server.runOnServer(s -> Blackouts.endNow());
		server.waitFor(s -> Blackouts.phase() == Blackouts.Phase.NORMAL, 60);
		server.runOnServer(s -> Blackouts.holdOff(20 * 60 * 10));
	}

	/** A band of marauders behind the player, who drop alloy; and in a blackout, a smiler drawn in by a torch. */
	private static void monsters(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		// Out in the halls, well away from any settlement (raiders and smilers keep clear of them) and the thresholds.
		int[] spot = Level1Layout.landing(seed, 0, 0);
		for (int k = 1; k < 30 && (nearSettlementAround(seed, spot) || nearThreshold(seed, spot)); k++) {
			spot = Level1Layout.landing(seed, k * 300, -k * 230);
		}
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f 180 0",
				spot[0] + 0.5, STAND, spot[1] + 0.5));
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);

		int came = server.computeOnServer(s -> Marauders.spawnBand(player(s)));
		check(came >= 2, "only " + came + " marauders came");
		Vec3 band = server.computeOnServer(s -> {
			var marauders = level1(s).getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(player(s).blockPosition()).inflate(64),
					mob -> mob.entityTags().contains(Marauders.TAG));
			check(marauders.size() == came, "marauders missing");
			for (var mob : marauders) {
				check(mob instanceof net.minecraft.world.entity.monster.illager.AbstractIllager, "a marauder is not one of the raiders: " + mob);
				check(mob.getCustomName() != null, "a marauder has no name");
			}
			return marauders.getFirst().position();
		});
		server.runCommand("gamemode spectator @a");
		Vec3 toBand = band.subtract(spot[0] + 0.5, STAND, spot[1] + 0.5).normalize();
		shoot(context, game, band.x - toBand.x * 6, STAND, band.z - toBand.z * 6, (float) Math.toDegrees(Math.atan2(-toBand.x, toBand.z)), 5, "level1_marauders");
		server.runCommand("kill @e[tag=" + Marauders.TAG + "]");
		context.waitTicks(10);
		server.runOnServer(s -> {
			var alloy = level1(s).getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(band)).inflate(6),
					item -> item.getItem().is(Level1Items.ALLOY));
			check(!alloy.isEmpty(), "marauders dropped no alloy");
		});

		// Smilers: in the dark they stalk, closing to a ring 7 to 11 blocks out and circling there without coming in
		// to bite; a torch in hand brings them on.
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f 180 0",
				spot[0] + 0.5, STAND, spot[1] + 0.5));
		server.runCommand("gamemode survival @a");
		// other creatures of the dark (a crawler killed the player here once) must not end this test
		server.runCommand("effect give @a minecraft:resistance 600 5 true");
		context.waitTicks(10);
		server.runOnServer(s -> Blackouts.startNow());
		server.waitFor(s -> Blackouts.phase() == Blackouts.Phase.DARK, 200);
		context.waitTicks(10);
		check(server.computeOnServer(s -> Smilers.count()) >= 1, "no smiler in the dark");
		double still = Double.MAX_VALUE;
		for (int i = 0; i < 6; i++) {
			context.waitTicks(10);
			double now = server.computeOnServer(Level1ClientTest::nearestSmiler);
			check(now > 5.5, "a smiler rushed a player standing still in the dark (" + now + " blocks)");
			if (now == Double.MAX_VALUE) System.out.println("[smilerdiag] i=" + i + " " + server.computeOnServer(Level1ClientTest::smilerDiag));
			check(!server.computeOnServer(s -> nearestSmilerEnraged(s)), "a smiler raged at a player standing still in the dark: " + server.computeOnServer(Level1ClientTest::rageDiag));
			still = now;
		}
		server.runCommand("item replace entity @a hotbar.0 with minecraft:torch");
		context.waitTicks(30);
		double drawn = server.computeOnServer(Level1ClientTest::nearestSmiler);
		check(still - drawn > 2.5, "a torch did not draw the smiler (" + still + " -> " + drawn + ") " + server.computeOnServer(Level1ClientTest::smilerDiag));
		float[] view = server.computeOnServer(s -> {
			var face = level1(s).getEntitiesOfClass(dev.noclip.backrooms.monsters.smiler.Smiler.class,
					new AABB(player(s).blockPosition()).inflate(32), d -> d.entityTags().contains(Smilers.TAG)).getFirst();
			Vec3 look = face.getEyePosition().subtract(player(s).getEyePosition());
			return new float[] {(float) Math.toDegrees(Math.atan2(-look.x, look.z)),
					(float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()))};
		});
		context.getInput().lookAt(view[0], view[1]);
		context.waitTicks(3);
		context.takeScreenshot("level1_smiler");
		// Face to face, for a good look: drop the torch so it holds still, then bring it right in front.
		server.runCommand("clear @a");
		context.getInput().lookAt(180, 0);
		context.waitTicks(3);
		server.runOnServer(s -> {
			var face = level1(s).getEntitiesOfClass(dev.noclip.backrooms.monsters.smiler.Smiler.class,
					new AABB(player(s).blockPosition()).inflate(40), d -> d.entityTags().contains(Smilers.TAG)).getFirst();
			face.snapTo(player(s).getX(), player(s).getY(), player(s).getZ() - 3, 0, 0);
		});
		context.waitTicks(5);
		context.takeScreenshot("level1_smiler_close");
		server.runCommand("clear @a");
		server.runOnServer(s -> Blackouts.endNow());
		server.waitFor(s -> Blackouts.phase() == Blackouts.Phase.NORMAL, 60);
		context.waitTicks(5);
		check(server.computeOnServer(s -> Smilers.count()) == 0, "smilers stayed after the lights came back");
		server.runCommand("effect clear @a");
		server.runOnServer(s -> Blackouts.holdOff(20 * 60 * 10));
	}

	/** The Hound: how it looks standing and mid-lunge, its eyes in a blackout, a real bite, and leaving when the lights come back. */
	/** Every look of the people, standing in a row in a hall, from afar and close up. */
	private static void people(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		int[] spot = Level1Layout.landing(seed, 0, 0);
		server.runCommand("gamemode spectator @a");
		var looks = dev.noclip.backrooms.core.people.People.LOOKS;
		// Seven at a time: that is what fits across the hall.
		for (int from = 0; from < looks.size(); from += 7) {
			var row = looks.subList(from, Math.min(from + 7, looks.size()));
			server.runOnServer(s -> {
				for (int i = 0; i < row.size(); i++) {
					var mob = dev.noclip.backrooms.core.people.People.type(row.get(i)).create(level1(s), net.minecraft.world.entity.EntitySpawnReason.EVENT);
					mob.snapTo(spot[0] + 0.5 + (3 - i) * 1.1, STAND, spot[1] + 4.5, 180, 0);
					mob.setYBodyRot(180);
					mob.setYHeadRot(180);
					mob.setNoAi(true);
					mob.setInvulnerable(true);
					level1(s).addFreshEntity(mob);
					mob.addTag("test_person");
				}
			});
			String name = "level1_people_" + from / 7;
			shoot(context, game, spot[0] + 0.5, STAND + 0.4, spot[1] - 0.5, 0, 8, name + "_row");
			shoot(context, game, spot[0] + 2.7, STAND + 0.9, spot[1] + 2.0, 0, 8, name + "_left");
			shoot(context, game, spot[0] + 0.5, STAND + 0.9, spot[1] + 2.0, 0, 8, name + "_mid");
			shoot(context, game, spot[0] - 1.7, STAND + 0.9, spot[1] + 2.0, 0, 8, name + "_right");
			server.runOnServer(s -> level1(s).getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, new AABB(player(s).blockPosition()).inflate(16))
					.forEach(net.minecraft.world.entity.Entity::discard));
			context.waitTicks(5);
		}
		// Each activity seen from the side, part way through.
		for (var activity : dev.noclip.backrooms.core.people.Activity.values()) {
			if (activity == dev.noclip.backrooms.core.people.Activity.NONE) continue;
			String name = activity.name().toLowerCase(java.util.Locale.ROOT);
			for (int ticks : activity == dev.noclip.backrooms.core.people.Activity.LOCKER ? new int[] {16, 34, 68} : new int[] {24}) {
				server.runOnServer(s -> {
					var person = dev.noclip.backrooms.core.people.People.type("trader").create(level1(s), net.minecraft.world.entity.EntitySpawnReason.EVENT);
					person.snapTo(spot[0] + 0.5, STAND, spot[1] + 4.5, 180, 0);
					person.setYBodyRot(180);
					person.setYHeadRot(180);
					person.setNoAi(true);
					person.addTag("test_person");
					level1(s).addFreshEntity(person);
				});
				shoot(context, game, spot[0] + 2.1, STAND, spot[1] + 3.2, 52, 12, "level1_activity_ready");
				server.runOnServer(s -> level1(s).getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, new AABB(player(s).blockPosition()).inflate(6))
						.forEach(p -> p.startActivity(activity)));
				context.waitTicks(ticks);
				context.takeScreenshot("level1_activity_" + name + "_" + ticks);
				if (ticks == 68) {
					server.runOnServer(s -> level1(s).getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, new AABB(player(s).blockPosition()).inflate(6))
							.forEach(p -> p.stopActivity()));
					shoot(context, game, spot[0] + 0.5, STAND, spot[1] + 2.6, 0, 10, "level1_drink_ready");
					server.runOnServer(s -> level1(s).getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, new AABB(player(s).blockPosition()).inflate(6))
							.forEach(p -> p.startActivity(activity)));
					context.waitTicks(68);
					context.takeScreenshot("level1_drink_front");
				}
				server.runCommand("kill @e[tag=test_person]");
				context.waitTicks(60);
			}
		}
		// Residents stroll about rather than stand still.
		int[] home = nearestBase(seed, Level1Layout.Base.TOMS);
		shoot(context, game, home[0] * 64 + 31.5, STAND, home[1] * 64 + 11.5, 0, 0, "level1_resident_walk_place");
		server.runOnServer(s -> Residents.populate(level1(s), home[0], home[1]));
		BlockPos hub = new BlockPos(home[0] * 64 + 32, STAND, home[1] * 64 + 30);
		Vec3 first = server.computeOnServer(s -> Residents.residentNear(level1(s), hub));
		check(first != null, "no resident moved in");
		double farthest = 0;
		for (int i = 0; i < 30; i++) {
			context.waitTicks(20);
			Vec3 now = server.computeOnServer(s -> Residents.residentNear(level1(s), hub));
			if (now != null) farthest = Math.max(farthest, now.distanceTo(first));
		}
		check(farthest > 1.5, "the residents stood still (moved " + farthest + ")");

		// At the Trader's Keep they go and work at the furniture, and the arm swing really plays.
		int[] keep = nearestBase(seed, Level1Layout.Base.TRADERS_KEEP);
		server.runCommand("execute as @a run backrooms l1keep");
		server.runOnServer(s -> check(player(s).level() == level1(s) && player(s).position().distanceTo(
				new Vec3(keep[0] * 64 + 31.5, STAND, keep[1] * 64 + 11.5)) < 2, "l1keep did not take the player to the Trader's Keep"));
		shoot(context, game, keep[0] * 64 + 31.5, STAND, keep[1] * 64 + 11.5, 0, 10, "level1_keep_work_place");
		// Each activity against its own furniture, from the side: local block x, z and the side the person stands on.
		server.runCommand("kill @e[tag=test_person]");
		context.waitTicks(60);
		int[][] furniture = {{34, 44, -1}, {22, 24, 1}, {40, 23, 1}, {38, 23, 1}, {42, 23, 1}};
		String[] names = {"locker", "counter", "desk", "computer", "relay"};
		for (int i = 0; i < furniture.length; i++) {
			double x = keep[0] * 64 + furniture[i][0] + 0.5;
			double z = keep[1] * 64 + furniture[i][1] + 0.5 + furniture[i][2] * 0.78;
			BlockPos block = new BlockPos(keep[0] * 64 + furniture[i][0], STAND, keep[1] * 64 + furniture[i][1]);
			float yaw = furniture[i][2] > 0 ? 180 : 0;
			shoot(context, game, x + 1.8, STAND, (z + block.getZ() + 0.5) / 2, 90, 22, "level1_use_ready");
			server.runOnServer(s -> {
				var person = dev.noclip.backrooms.core.people.People.type("trader").create(level1(s), net.minecraft.world.entity.EntitySpawnReason.EVENT);
				person.snapTo(x, STAND, z, yaw, 0);
				person.setYBodyRot(yaw);
				person.setYHeadRot(yaw);
				person.setNoAi(true);
				person.addTag("test_person");
				level1(s).addFreshEntity(person);
			});
			context.waitTicks(30);
			server.runOnServer(s -> level1(s).getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, new AABB(block).inflate(3))
					.forEach(p -> p.startActivity(dev.noclip.backrooms.core.people.Activity.at(level1(s), block))));
			context.waitTicks(i == 0 ? 13 : 24);
			context.takeScreenshot("level1_use_" + names[i]);
			server.runCommand("kill @e[tag=test_person]");
			context.waitTicks(60);
		}
		server.runOnServer(s -> Residents.populate(level1(s), keep[0], keep[1]));
		AABB compound = new AABB(keep[0] * 64 + 14, STAND - 1, keep[1] * 64 + 16, keep[0] * 64 + 50, STAND + 3, keep[1] * 64 + 48);
		server.runOnServer(s -> {
			CampLife.stock(compound(compound)).set(Stock.Good.WATER, Stock.FULL);
			CampLife.stock(compound(compound)).set(Stock.Good.FOOD, Stock.FULL);
		});
		// Thirsty, they walk to a locker; someone comes to hold almond water, and the player's side sees it in their hand.
		server.runOnServer(s -> keepPeople(level1(s), compound).forEach(p -> CampLife.setNeeds(p, 90, 0, 0)));
		var water = dev.noclip.backrooms.level1.Level1Items.ALMOND_WATER;
		boolean seen = false;
		for (int i = 0; i < 1200 && !seen; i++) {
			context.waitTicks(4);
			seen = context.computeOnClient(c -> c.level.getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, compound).stream()
					.anyMatch(p -> p.getMainHandItem().is(water) && p.activity() == dev.noclip.backrooms.core.people.Activity.LOCKER));
		}
		check(seen, "no one at the Trader's Keep took almond water from a locker");
		// From the side of whoever it is, to see the hand meets the locker.
		double[] at = server.computeOnServer(s -> level1(s).getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, compound).stream()
				.filter(p -> p.activity() == dev.noclip.backrooms.core.people.Activity.LOCKER).findFirst()
				.map(p -> new double[] {p.getX(), p.getZ(), p.getYRot()}).orElseThrow());
		double side = Math.toRadians(at[2] + 70);
		shoot(context, game, at[0] - Math.sin(side) * 2.2, STAND, at[1] + Math.cos(side) * 2.2, (float) at[2] - 110, 18, "level1_keep_work");
		server.waitFor(s -> keepPeople(level1(s), compound).stream().anyMatch(p -> CampLife.needs(p).thirst < 5), 1200);

		// Hungry, they eat; then worn out, they lie down on the bedrolls and get up rested.
		server.runOnServer(s -> keepPeople(level1(s), compound).forEach(p -> CampLife.setNeeds(p, 0, 90, 0)));
		server.waitFor(s -> keepPeople(level1(s), compound).stream().anyMatch(p -> p.activity() == dev.noclip.backrooms.core.people.Activity.EAT), 1200);
		server.waitFor(s -> keepPeople(level1(s), compound).stream().allMatch(p -> CampLife.needs(p).hunger < 50), 2400);
		server.runOnServer(s -> keepPeople(level1(s), compound).forEach(p -> CampLife.setNeeds(p, 0, 0, 90)));
		server.waitFor(s -> keepPeople(level1(s), compound).stream().anyMatch(p -> p.getPose() == net.minecraft.world.entity.Pose.SLEEPING), 1500);
		// follow the first to lie down; the rest are rested, so they do not queue for the beds in turn
		java.util.UUID sleeper = server.computeOnServer(s -> keepPeople(level1(s), compound).stream()
				.filter(p -> p.getPose() == net.minecraft.world.entity.Pose.SLEEPING).findFirst().orElseThrow().getUUID());
		server.runOnServer(s -> keepPeople(level1(s), compound).stream().filter(p -> !p.getUUID().equals(sleeper)).forEach(p -> CampLife.setNeeds(p, 0, 0, 0)));
		double[] bed = server.computeOnServer(s -> keepPeople(level1(s), compound).stream()
				.filter(p -> p.getUUID().equals(sleeper) && p.getPose() == net.minecraft.world.entity.Pose.SLEEPING).findFirst()
				.map(p -> new double[] {p.getX(), p.getZ()}).orElseThrow());
		check(server.computeOnServer(s -> Residents.inKeep(level1(s), BlockPos.containing(bed[0], STAND, bed[1]))),
				"the Keep's bedrolls should not be the player's to settle on");
		shoot(context, game, bed[0] + 2.5, STAND + 0.8, bed[1], 90, 35, "level1_keep_sleep_side");
		shoot(context, game, bed[0], STAND + 0.8, bed[1] + 2.8, 180, 35, "level1_keep_sleep_end");
		server.waitFor(s -> level1(s).getEntity(sleeper) instanceof dev.noclip.backrooms.core.people.Person p && p.getPose() != net.minecraft.world.entity.Pose.SLEEPING, 1500);

		// Out of water, nobody can drink: one of the hands goes out past the barriers and brings some home.
		server.runOnServer(s -> {
			keepPeople(level1(s), compound).forEach(p -> CampLife.setNeeds(p, 0, 0, 0));
			CampLife.stock(compound(compound)).set(Stock.Good.WATER, 0);
		});
		server.waitFor(s -> level1(s).getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, compound.inflate(24),
				p -> p.entityTags().contains(Residents.TAG)).stream().anyMatch(p -> !compound.contains(p.position())), 2400);
		server.waitFor(s -> level1(s).getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, compound.inflate(24)).stream()
				.anyMatch(p -> p.activity() == dev.noclip.backrooms.core.people.Activity.SEARCH), 2400);
		double[] out = server.computeOnServer(s -> level1(s).getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, compound.inflate(24))
				.stream().filter(p -> p.activity() == dev.noclip.backrooms.core.people.Activity.SEARCH).findFirst()
				.map(p -> new double[] {p.getX(), p.getZ(), p.getYRot()}).orElseThrow());
		double from = Math.toRadians(out[2] + 70);
		shoot(context, game, out[0] - Math.sin(from) * 2.2, STAND, out[1] + Math.cos(from) * 2.2, (float) out[2] - 110, 18, "level1_keep_search");
		// Back to the middle: a hand far from every player stands still.
		shoot(context, game, compound.getCenter().x, STAND, compound.getCenter().z, 0, 20, "level1_keep_return");
		server.waitFor(s -> CampLife.stock(compound(compound)).count(Stock.Good.WATER) > 0, 2400);

		// Watch from the middle of the compound: people far from every player stand still.
		shoot(context, game, compound.getCenter().x, STAND, compound.getCenter().z, 0, 20, "level1_keep_errand");
		// A hand lost on an errand does not stop the other from going out.
		server.runOnServer(s -> CampLife.stock(compound(compound)).set(Stock.Good.WATER, 0));
		server.waitFor(s -> level1(s).getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, compound.inflate(24)).stream()
				.anyMatch(p -> p.activity() == dev.noclip.backrooms.core.people.Activity.SEARCH), 2400);
		server.runOnServer(s -> level1(s).getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, compound.inflate(24),
				p -> p.activity() == dev.noclip.backrooms.core.people.Activity.SEARCH).forEach(p -> p.discard()));
		server.waitFor(s -> level1(s).getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, compound.inflate(24),
				p -> p.entityTags().contains(Residents.TAG)).stream().anyMatch(p -> !compound.contains(p.position())), 2400);

		// A real right-click, held: one almond water goes into the stock and none is drunk.
		var mode = server.computeOnServer(s -> player(s).gameMode.getGameModeForPlayer());
		double cx = compound.getCenter().x, cz = compound.getCenter().z;
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			var people = keepPeople(level1(s), compound.inflate(30));
			people.forEach(p -> CampLife.setNeeds(p, 0, 0, 0));
			var helped = people.stream().filter(p -> p.getType() == dev.noclip.backrooms.core.people.People.type("trader")).findFirst().orElseThrow();
			helped.stopActivity();
			helped.setPose(net.minecraft.world.entity.Pose.STANDING);
			helped.snapTo(cx, STAND, cz, 180, 0);
			Stock stock = CampLife.stock(compound(compound));
			stock.set(Stock.Good.WATER, Stock.LOW);
			stock.set(Stock.Good.FOOD, Stock.FULL);
			player(s).getInventory().clearContent();
			player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Level1Items.ALMOND_WATER, 2));
		});
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.2f %d %.2f 0 20", cx, STAND, cz - 2));
		context.waitTicks(20);
		context.takeScreenshot("level1_keep_give");
		context.getInput().holdKeyFor(options -> options.keyUse, 40);
		context.waitTicks(10);
		server.runOnServer(s -> {
			int stocked = CampLife.stock(compound(compound)).count(Stock.Good.WATER);
			int left = player(s).getMainHandItem().getCount();
			check(stocked == Stock.LOW + 1 && left == 1, "one held click should give one water and drink none: stock " + stocked + ", left " + left);
			player(s).getInventory().clearContent();
		});
		hurtAndKilled(context, game, compound);
		otherCamps(context, game, seed);
		server.runOnServer(s -> player(s).setGameMode(mode));
	}

	/** The compound of the settlement of this kind nearest the origin. */
	private static AABB campOf(long seed, Level1Layout.Base base) {
		int[] at = nearestBase(seed, base);
		return new AABB(at[0] * 64 + 14, STAND - 1, at[1] * 64 + 16, at[0] * 64 + 50, STAND + 3, at[1] * 64 + 48);
	}

	/** Blink, Hippocrates-1 and Tom's Restaurant: their people have days too, and a camp that loses everyone is not refilled at once. */
	private static void otherCamps(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		var activity = dev.noclip.backrooms.core.people.Activity.class;
		server.runCommand("gamemode spectator @a");

		// Blink: thirsty, one goes to a locker of the stash; tired, one lies down on a bedroll, which is then theirs.
		AABB blink = campOf(seed, Level1Layout.Base.BLINK);
		int[] bAt = nearestBase(seed, Level1Layout.Base.BLINK);
		shoot(context, game, blink.getCenter().x, STAND, blink.getCenter().z, 0, 20, "level1_blink_life");
		server.waitFor(s -> level1(s).isLoaded(new BlockPos(bAt[0] * 64 + 32, STAND, bAt[1] * 64 + 30)), 400);
		server.runOnServer(s -> Residents.populate(level1(s), bAt[0], bAt[1]));
		context.waitTicks(20);
		server.runOnServer(s -> {
			check(keepPeople(level1(s), blink).size() == 2, "Blink should have its two people");
			Stock stock = CampLife.stock(compound(blink));
			stock.set(Stock.Good.WATER, Stock.FULL);
			stock.set(Stock.Good.FOOD, Stock.FULL);
			keepPeople(level1(s), blink).forEach(p -> CampLife.setNeeds(p, 90, 0, 0));
		});
		server.waitFor(s -> keepPeople(level1(s), blink).stream().anyMatch(p -> p.activity() == dev.noclip.backrooms.core.people.Activity.LOCKER), 1500);
		server.runOnServer(s -> keepPeople(level1(s), blink).forEach(p -> CampLife.setNeeds(p, 0, 0, 90)));
		server.waitFor(s -> keepPeople(level1(s), blink).stream().anyMatch(p -> p.getPose() == net.minecraft.world.entity.Pose.SLEEPING), 1500);
		server.runOnServer(s -> {
			var lying = keepPeople(level1(s), blink).stream().filter(p -> p.getPose() == net.minecraft.world.entity.Pose.SLEEPING).findFirst().orElseThrow();
			BlockPos bed = lying.blockPosition();
			check(CampLife.reserved(level1(s), bed, level1(s).getBlockState(bed)), "the bedroll someone lies on should be theirs");
			boolean freeOne = false;
			for (BlockPos at : BlockPos.betweenClosed(bed.offset(-12, 0, -12), bed.offset(12, 0, 12))) {
				var state = level1(s).getBlockState(at);
				if (state.is(Level1Blocks.BEDROLL) && !CampLife.reserved(level1(s), at.immutable(), state)) freeOne = true;
			}
			check(freeOne, "a bedroll nobody is on should still be the player's");
		});
		server.waitFor(s -> keepPeople(level1(s), blink).stream().noneMatch(p -> p.getPose() == net.minecraft.world.entity.Pose.SLEEPING), 1500);

		// Everyone killed: nobody turns up by themselves at once; the two sent to replace them arrive one at a time.
		server.runCommand("gamemode creative @a");
		server.runOnServer(s -> keepPeople(level1(s), blink).forEach(p -> p.hurtServer(level1(s), level1(s).damageSources().genericKill(), Float.MAX_VALUE)));
		server.runOnServer(s -> Residents.holdOff(s, 0));
		context.waitTicks(300);
		server.runOnServer(s -> check(keepPeople(level1(s), blink).isEmpty(), "Blink was refilled at once: " + keepPeople(level1(s), blink).size()));
		server.runOnServer(s -> Residents.hurryNewcomers());
		server.waitFor(s -> keepPeople(level1(s), blink).size() == 2, 600);
		context.waitTicks(200);
		server.runOnServer(s -> {
			check(keepPeople(level1(s), blink).size() == 2, "two dead, two newcomers: " + keepPeople(level1(s), blink).size());
			Residents.holdOff(s, 20 * 60 * 10);
		});
		server.runCommand("gamemode spectator @a");

		// Hippocrates-1: a hurt medic is tended by the other.
		AABB clinic = campOf(seed, Level1Layout.Base.HIPPOCRATES);
		int[] hAt = nearestBase(seed, Level1Layout.Base.HIPPOCRATES);
		shoot(context, game, clinic.getCenter().x, STAND, clinic.getCenter().z, 0, 20, "level1_clinic_life");
		server.waitFor(s -> level1(s).isLoaded(new BlockPos(hAt[0] * 64 + 32, STAND, hAt[1] * 64 + 30)), 400);
		server.runOnServer(s -> Residents.populate(level1(s), hAt[0], hAt[1]));
		context.waitTicks(20);
		var hurt = server.computeOnServer(s -> {
			var medics = keepPeople(level1(s), clinic);
			check(medics.size() == 2, "the clinic should have its two medics");
			medics.forEach(p -> CampLife.setNeeds(p, 0, 0, 0));
			medics.get(0).setHealth(6);
			return medics.get(0).getUUID();
		});
		server.waitFor(s -> keepPeople(level1(s), clinic).stream().anyMatch(p -> !p.getUUID().equals(hurt)
				&& p.getMainHandItem().is(Level1Items.BANDAGE)), 2400);
		server.waitFor(s -> keepPeople(level1(s), clinic).stream().filter(p -> p.getUUID().equals(hurt)).allMatch(p -> p.getHealth() == 20), 1200);

		// Tom's Restaurant: no beds, so nobody is ever tired; the thirsty one goes to the counter.
		AABB diner = campOf(seed, Level1Layout.Base.TOMS);
		int[] tAt = nearestBase(seed, Level1Layout.Base.TOMS);
		shoot(context, game, diner.getCenter().x, STAND, diner.getCenter().z, 0, 20, "level1_diner_life");
		server.waitFor(s -> level1(s).isLoaded(new BlockPos(tAt[0] * 64 + 32, STAND, tAt[1] * 64 + 30)), 400);
		server.runOnServer(s -> Residents.populate(level1(s), tAt[0], tAt[1]));
		context.waitTicks(20);
		server.runOnServer(s -> {
			check(keepPeople(level1(s), diner).size() == 2, "Tom's should have its two people");
			Stock stock = CampLife.stock(compound(diner));
			stock.set(Stock.Good.WATER, Stock.FULL);
			stock.set(Stock.Good.FOOD, Stock.FULL);
			keepPeople(level1(s), diner).forEach(p -> CampLife.setNeeds(p, 90, 0, 100));
		});
		server.waitFor(s -> keepPeople(level1(s), diner).stream().anyMatch(p -> p.activity() == dev.noclip.backrooms.core.people.Activity.LOCKER), 1500);
		context.takeScreenshot("level1_diner_drink");
		server.runOnServer(s -> check(keepPeople(level1(s), diner).stream().allMatch(p -> CampLife.needs(p).tired == 0),
				"without a bed no one should be tired"));
	}

	/** Wounds and who dresses them, running from a monster and from a player who struck, death and the one who comes after. */
	private static void hurtAndKilled(ClientGameTestContext context, TestSingleplayerContext game, AABB compound) {
		var server = game.getServer();
		double cx = compound.getCenter().x, cz = compound.getCenter().z;
		AABB around = compound.inflate(24);
		var medicType = dev.noclip.backrooms.core.people.People.type("medic");
		var traderType = dev.noclip.backrooms.core.people.People.type("trader");
		var clerkType = dev.noclip.backrooms.core.people.People.type("clerk");
		var mechanicType = dev.noclip.backrooms.core.people.People.type("mechanic");
		server.runCommand("gamemode spectator @a");
		server.runOnServer(s -> {
			keepPeople(level1(s), around).forEach(p -> CampLife.setNeeds(p, 0, 0, 0));
			Stock stock = CampLife.stock(compound(compound));
			for (Stock.Good good : Stock.Good.values()) stock.set(good, Stock.FULL);
		});
		shoot(context, game, cx, STAND, cz, 0, 20, "level1_keep_hurt");

		// A wounded trader goes to the medic and is mended.
		var hurt = server.computeOnServer(s -> {
			var trader = keepPeople(level1(s), around).stream().filter(p -> p.getType() == traderType).findFirst().orElseThrow();
			trader.setHealth(6);
			return trader.getUUID();
		});
		server.waitFor(s -> keepPeople(level1(s), around).stream()
				.anyMatch(p -> p.getType() == medicType && p.getMainHandItem().is(Level1Items.BANDAGE)), 2400);
		double[] tending = server.computeOnServer(s -> keepPeople(level1(s), around).stream().filter(p -> p.getType() == medicType)
				.map(p -> new double[] {p.getX(), p.getZ(), p.getYRot()}).findFirst().orElseThrow());
		double side = Math.toRadians(tending[2] + 70);
		shoot(context, game, tending[0] - Math.sin(side) * 2.4, STAND, tending[1] + Math.cos(side) * 2.4, (float) tending[2] - 110, 18,
				"level1_keep_tend");
		shoot(context, game, cx, STAND, cz, 0, 20, "level1_keep_mended");
		server.waitFor(s -> ((net.minecraft.world.entity.LivingEntity) level1(s).getEntity(hurt)).getHealth() == 20, 1200);
		check(server.computeOnServer(s -> CampLife.stock(compound(compound)).count(Stock.Good.MEDICINE)) == Stock.FULL - 1,
				"mending should use one bandage");

		// With no medic they dress it themselves, which mends less.
		server.runOnServer(s -> {
			keepPeople(level1(s), around).stream().filter(p -> p.getType() == medicType).forEach(p -> p.discard());
			((net.minecraft.world.entity.LivingEntity) level1(s).getEntity(hurt)).setHealth(6);
		});
		server.waitFor(s -> ((net.minecraft.world.entity.LivingEntity) level1(s).getEntity(hurt)).getHealth() == 14, 1200);
		check(server.computeOnServer(s -> CampLife.stock(compound(compound)).count(Stock.Good.MEDICINE)) == Stock.FULL - 2,
				"dressing one's own should use one bandage");

		// A hound: they run, and it goes for them. (The compound's very middle is on a pillar line.)
		double ax = cx - 0.5, az = cz - 4.5;
		var hound = server.computeOnServer(s -> {
			var trader = (dev.noclip.backrooms.core.people.Person) level1(s).getEntity(hurt);
			trader.stopActivity();
			trader.setPose(net.minecraft.world.entity.Pose.STANDING);
			trader.setHealth(20);
			trader.snapTo(ax, STAND, az, 180, 0);
			var beast = dev.noclip.backrooms.monsters.Monsters.HOUND.create(level1(s), net.minecraft.world.entity.EntitySpawnReason.EVENT);
			beast.snapTo(ax, STAND, az - 3, 0, 0);
			beast.setNoAi(true);
			level1(s).addFreshEntity(beast);
			return beast.getUUID();
		});
		context.waitTicks(40);
		server.runOnServer(s -> {
			var trader = (dev.noclip.backrooms.core.people.Person) level1(s).getEntity(hurt);
			var beast = (net.minecraft.world.entity.Mob) level1(s).getEntity(hound);
			check(trader.distanceTo(beast) > 4.5, "nobody ran from the hound: " + trader.distanceTo(beast));
			check(beast.getTarget() != null, "the hound had no mind for them");
			beast.setNoAi(false);
		});
		context.takeScreenshot("level1_keep_flee");
		server.waitFor(s -> keepPeople(level1(s), around.inflate(12)).stream().anyMatch(p -> p.getHealth() < p.getMaxHealth()), 1200);
		server.runOnServer(s -> {
			level1(s).getEntity(hound).discard();
			for (var p : keepPeople(level1(s), around.inflate(12))) p.setHealth(20);
		});
		context.waitTicks(120);

		// Struck by the player, the camp runs from them and takes nothing from them.
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			var trader = (dev.noclip.backrooms.core.people.Person) level1(s).getEntity(hurt);
			trader.snapTo(ax, STAND, az, 180, 0);
			player(s).getInventory().clearContent();
		});
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.2f %d %.2f 0 20", ax, STAND, az - 2));
		server.runOnServer(s -> ((dev.noclip.backrooms.core.people.Person) level1(s).getEntity(hurt)).snapTo(ax, STAND, az, 180, 0));
		context.waitTicks(10);
		context.getInput().holdKeyFor(options -> options.keyAttack, 2);
		context.waitTicks(40);
		server.runOnServer(s -> {
			var trader = (dev.noclip.backrooms.core.people.Person) level1(s).getEntity(hurt);
			check(trader.getHealth() < 20, "the blow did not land");
			check(trader.distanceTo(player(s)) > 3, "they did not run from who struck them: " + trader.distanceTo(player(s)) + ", activity " + trader.activity() + ", pose " + trader.getPose() + ", at " + trader.blockPosition() + ", player at " + player(s).blockPosition() + ", sees player " + trader.hasLineOfSight(player(s)));
			trader.setHealth(20);
			Stock stock = CampLife.stock(compound(compound));
			stock.set(Stock.Good.WATER, Stock.LOW);
			player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Level1Items.ALMOND_WATER, 2));
			trader.snapTo(ax, STAND, az, 180, 0);
		});
		context.waitTicks(3);
		context.getInput().holdKeyFor(options -> options.keyUse, 2);
		context.waitTicks(10);
		server.runOnServer(s -> {
			check(CampLife.stock(compound(compound)).count(Stock.Good.WATER) == Stock.LOW && player(s).getMainHandItem().getCount() == 2,
					"an angry camp should take nothing");
			player(s).getInventory().clearContent();
		});

		// Killed, one leaves something behind, and in time another comes.
		// (Whichever hand is still about: the other was taken away above.)
		server.runCommand("gamemode creative @a");
		// What drops is what they were carrying home, or else a thing of their own: either way, something where they fell.
		var spot = new java.util.concurrent.atomic.AtomicReference<AABB>();
		var dead = server.computeOnServer(s -> {
			var hand = keepPeople(level1(s), around.inflate(12)).stream()
					.filter(p -> p.getType() == clerkType || p.getType() == mechanicType).findFirst().orElseThrow();
			var type = hand.getType();
			spot.set(hand.getBoundingBox().inflate(3));
			check(level1(s).getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, spot.get()).isEmpty(), "something lay there already");
			hand.hurtServer(level1(s), level1(s).damageSources().genericKill(), Float.MAX_VALUE);
			return type;
		});
		server.waitFor(s -> !level1(s).getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, spot.get()).isEmpty(), 100);
		context.waitTicks(40);
		server.runOnServer(s -> {
			check(keepPeople(level1(s), around.inflate(12)).stream().noneMatch(p -> p.getType() == dead), "the dead hand is still about");
			Residents.holdOff(s, 0);
			Residents.hurryNewcomers();
		});
		server.waitFor(s -> keepPeople(level1(s), around.inflate(12)).stream().filter(p -> p.getType() == dead).count() == 1, 400);
		context.waitTicks(200);
		server.runOnServer(s -> {
			check(keepPeople(level1(s), around.inflate(12)).stream().filter(p -> p.getType() == dead).count() == 1,
					"one dead, one newcomer: no more");
			Residents.holdOff(s, 20 * 60 * 10);
		});
	}

	/** A position in the compound, to name its camp by. */
	private static BlockPos compound(AABB compound) {
		return BlockPos.containing(compound.getCenter());
	}

	/** The Keep's people with days of their own (not its black market). */
	private static java.util.List<dev.noclip.backrooms.core.people.Person> keepPeople(ServerLevel level, AABB compound) {
		return level.getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, compound,
				p -> p.entityTags().contains(Residents.TAG) && dev.noclip.backrooms.core.trade.ShopRole.of(p) == null);
	}

	/** One picture of each kind of room in the corridors, from a corner of its free ring. */
	private static void rooms(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		game.getServer().runCommand("gamemode spectator @a");
		for (CorridorPlan.Room type : CorridorPlan.Room.values()) {
			int[] at = null;
			for (int ring = 0; ring < 20 && at == null; ring++) {
				for (int dx = -ring; dx <= ring && at == null; dx++) {
					for (int dz = -ring; dz <= ring && at == null; dz++) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) != ring || Level1Layout.kindAt(seed, dx * 64 + 32, dz * 64 + 32) != Kind.CORRIDORS) continue;
						CorridorPlan plan = CorridorPlan.of(seed, dx, dz);
						for (int ci = 1; ci < Level1Layout.CELLS && at == null; ci++) {
							for (int cj = 1; cj < Level1Layout.CELLS && at == null; cj++) {
								int lx = ci * Level1Layout.CELL, lz = cj * Level1Layout.CELL;
								// The top-left cell of a room, so its free ring starts one block in from the corner.
								if (plan.roomAt(lx, lz) == type && plan.roomAt(lx - 1, lz) != type && plan.roomAt(lx, lz - 1) != type) at = new int[] {dx * 64 + lx + 1, dz * 64 + lz + 1};
							}
						}
					}
				}
			}
			if (at == null) {
				System.out.println("no " + type + " room near the origin");
				continue;
			}
			shoot(context, game, at[0] + 0.5, STAND, at[1] + 0.5, -45, 12, "level1_room_" + type.name().toLowerCase());
		}
		BlockPos bin = findNear(seed, Tile.BIN);
		shoot(context, game, bin.getX() + 0.5, STAND - 0.3, bin.getZ() + 2.0, 180, 40, "level1_wastebasket");
	}

	private static void hounds(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		int[] spot = Level1Layout.landing(seed, 0, 0);
		// A straight run of open floor from the landing spot to put it on.
		int[] way = server.computeOnServer(s -> {
			ServerLevel level = level1(s);
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				boolean open = true;
				for (int k = 1; k <= 6 && open; k++) {
					BlockPos at = new BlockPos(spot[0] + direction.getStepX() * k, STAND, spot[1] + direction.getStepZ() * k);
					open = level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir()
							&& !level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty();
				}
				if (open) return new int[] {direction.getStepX(), direction.getStepZ()};
			}
			return null;
		});
		check(way != null, "no open floor next to the landing spot");
		float yaw = (float) Math.toDegrees(Math.atan2(-way[0], way[1]));
		double hx = spot[0] + 0.5 + way[0] * 4, hz = spot[1] + 0.5 + way[1] * 4;
		server.runCommand("gamemode spectator @a");
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f %.1f 0", spot[0] + 0.5, STAND, spot[1] + 0.5, yaw));
		game.getConnection().waitForChunksDownload();
		server.waitFor(s -> level1(s).isPositionEntityTicking(BlockPos.containing(hx, STAND, hz)), 100);
		server.runCommand(String.format(Locale.ROOT,
				"execute in noclip_backrooms:level_1 run summon noclip_backrooms:hound %.1f %d %.1f {NoAI:1b,Tags:[\"test_hound\"]}", hx, STAND, hz));
		server.waitFor(s -> !level1(s).getEntitiesOfClass(dev.noclip.backrooms.monsters.hound.Hound.class,
				new AABB(player(s).blockPosition()).inflate(16), h -> h.entityTags().contains("test_hound")).isEmpty(), 100);
		server.runOnServer(s -> {
			var hound = testHound(s);
			float facing = yaw + 180 + 35; // turned a little, to see its side
			hound.setYRot(facing);
			hound.setYBodyRot(facing);
			hound.setYHeadRot(facing);
		});
		shoot(context, game, spot[0] + 0.5, STAND, spot[1] + 0.5, yaw, 15, "level1_hound");
		shoot(context, game, spot[0] + 0.5 + way[0] * 1.8, STAND - 0.6, spot[1] + 0.5 + way[1] * 1.8, yaw, 15, "level1_hound_close");
		server.runOnServer(s -> testHound(s).lunge(player(s)));
		context.waitTicks(17);
		context.takeScreenshot("level1_hound_lunge");
		context.waitTicks(40);
		server.runOnServer(s -> Blackouts.startNow());
		server.waitFor(s -> Blackouts.phase() == Blackouts.Phase.DARK, 200);
		context.waitTicks(10);
		context.takeScreenshot("level1_hound_in_the_dark");
		server.runOnServer(s -> Blackouts.endNow());
		server.waitFor(s -> Blackouts.phase() == Blackouts.Phase.NORMAL, 60);
		server.runOnServer(s -> Blackouts.holdOff(20 * 60 * 10));
		server.runCommand("kill @e[type=noclip_backrooms:hound]");
		context.waitTicks(25); // the body takes a second to go

		// A real one: it comes for a player in survival and its lunge lands.
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f %.1f 0",
				spot[0] + 0.5, STAND, spot[1] + 0.5, yaw));
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		server.runCommand(String.format(Locale.ROOT,
				"execute in noclip_backrooms:level_1 run summon noclip_backrooms:hound %.1f %d %.1f {Tags:[\"test_hound\"]}", hx, STAND, hz));
		context.waitTicks(8);
		context.takeScreenshot("level1_hound_coming");
		server.waitFor(s -> player(s).getHealth() < player(s).getMaxHealth(), 200);
		respawnIfDead(context, game);
		server.runCommand("kill @e[type=noclip_backrooms:hound]");
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		context.waitTicks(25);

		// Out in the halls, and gone again once the lights are back with nobody near it.
		Vec3 out = server.computeOnServer(s -> {
			var hound = Hounds.spawnNear(player(s));
			return hound == null ? null : hound.position();
		});
		check(out != null, "no hound came out of the halls");
		check(out.distanceTo(new Vec3(spot[0] + 0.5, STAND, spot[1] + 0.5)) > 16, "a hound came out right next to the player");
		int gone = server.computeOnServer(s -> Hounds.slinkOff(level1(s)));
		check(gone == 1, "a far-off hound did not leave when the lights came back (" + gone + ")");
		server.runCommand("gamemode spectator @a");
	}

	/** Verifies the Shepherd Snake stoops cleanly under a 3-block ceiling without suffocating, and stands tall in 5-block Level 1 halls. */
	private static void shepherdSnake(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		server.runCommand("gamemode spectator @a");
		server.runCommand("execute as @a in noclip_backrooms:level_0 run tp @s 3.5 34.0 1.2 0 10");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		game.getConnection().waitForChunksRender();

		server.runOnServer(s -> {
			ServerLevel level0 = dev.noclip.backrooms.level0.Level0.open(s);
			// Level 0 now has a 5-block ceiling; place a 3-block test ceiling at y=36 to test crouching clearance.
			for (int cx = 1; cx <= 5; cx++) {
				for (int cz = 2; cz <= 6; cz++) {
					level0.setBlock(new BlockPos(cx, 36, cz), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
				}
			}
			var snake = dev.noclip.backrooms.monsters.Monsters.SHEPHERD_SNAKE.create(level0, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			check(snake != null, "could not create shepherd snake");
			snake.setPos(3.5, 33.0, 4.5);
			snake.setYRot(180.0F);
			snake.yBodyRot = 180.0F;
			snake.yHeadRot = 180.0F;
			snake.addTag("test_snake");
			level0.addFreshEntity(snake);
		});
		for (int step : new int[] {1, 4, 40}) {
			context.waitTicks(step);
			server.runOnServer(s -> {
				ServerLevel level0 = dev.noclip.backrooms.level0.Level0.open(s);
				var snakes = level0.getEntitiesOfClass(dev.noclip.backrooms.monsters.shepherdsnake.ShepherdSnake.class,
						new AABB(3, 32, 4, 4, 36, 5).inflate(16), e -> e.entityTags().contains("test_snake"));
				check(!snakes.isEmpty(), "test shepherd snake missing in level 0");
				var snake = snakes.getFirst();
				var src = snake.getLastDamageSource();
				check(snake.getHealth() == snake.getMaxHealth(),
						"shepherd snake took damage in level 0 at tick " + snake.tickCount + ": "
								+ snake.getHealth() + "/" + snake.getMaxHealth()
								+ " pose=" + snake.getPose() + " stoop=" + snake.stoopAmount()
								+ " pos=" + snake.position() + " src=" + (src == null ? "none" : src.getMsgId())
								+ " inWall=" + snake.isInWall() + " eyeY=" + snake.getEyeY());
			});
		}
		context.takeScreenshot("level0_shepherd_snake_stoop");
		server.runOnServer(s -> {
			ServerLevel level0 = dev.noclip.backrooms.level0.Level0.open(s);
			var snakes = level0.getEntitiesOfClass(dev.noclip.backrooms.monsters.shepherdsnake.ShepherdSnake.class,
					new AABB(3, 32, 4, 4, 36, 5).inflate(16), e -> e.entityTags().contains("test_snake"));
			check(!snakes.isEmpty(), "test shepherd snake missing in level 0");
			var snake = snakes.getFirst();
			check(snake.getPose() == net.minecraft.world.entity.Pose.CROUCHING,
					"shepherd snake did not crouch in level 0: " + snake.getPose());
			check(snake.stoopAmount() >= 0.99F,
					"shepherd snake stoop too low in level 0: " + snake.stoopAmount());
			check(!snake.isInWall(), "shepherd snake stuck in wall in level 0");
		});
		server.runCommand("kill @e[tag=test_snake]");
		server.runOnServer(s -> {
			ServerLevel level0 = dev.noclip.backrooms.level0.Level0.open(s);
			for (int cx = 1; cx <= 5; cx++) {
				for (int cz = 2; cz <= 6; cz++) {
					level0.setBlock(new BlockPos(cx, 36, cz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
				}
			}
		});

		// Also verify it stands tall in a 5-block Level 1 hall.
		// after the stay in Level 0 above, Level 1 may have come back as a new map: read its seed again
		int[] spot = Level1Layout.landing(seed(server), 0, 0);
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f 180 0",
				spot[0] + 0.5, STAND + 1, spot[1] + 0.5));
		game.getConnection().waitForChunksDownload();
		// a hall's full height (ceiling at y 38) with nothing hanging in it: random lamps, pipes or cars overhead made it stoop
		server.runCommand(String.format(Locale.ROOT, "execute in noclip_backrooms:level_1 run fill %d %d %d %d %d %d minecraft:air",
				spot[0] - 6, STAND, spot[1] - 6, spot[0] + 6, STAND + 4, spot[1] + 6));
		server.runCommand(String.format(Locale.ROOT, "execute in noclip_backrooms:level_1 run fill %d %d %d %d %d %d noclip_backrooms:garage_floor",
				spot[0] - 6, STAND - 1, spot[1] - 6, spot[0] + 6, STAND - 1, spot[1] + 6));
		context.waitTicks(15);
		server.runOnServer(s -> {
			var snake = dev.noclip.backrooms.monsters.Monsters.SHEPHERD_SNAKE.create(level1(s), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			check(snake != null, "could not create shepherd snake in level 1");
			snake.setPos(spot[0] + 0.5, STAND, spot[1] + 0.5);
			snake.addTag("test_snake");
			level1(s).addFreshEntity(snake);
		});
		context.waitTicks(20);
		server.runOnServer(s -> {
			var snakes = level1(s).getEntitiesOfClass(dev.noclip.backrooms.monsters.shepherdsnake.ShepherdSnake.class,
					new AABB(spot[0], STAND, spot[1], spot[0] + 1, STAND + 4, spot[1] + 1).inflate(16),
					e -> e.entityTags().contains("test_snake"));
			check(!snakes.isEmpty(), "test shepherd snake missing in level 1");
			var snake = snakes.getFirst();
			check(snake.getPose() == net.minecraft.world.entity.Pose.STANDING,
					"shepherd snake crouched in tall level 1 hall: " + snake.getPose() + " at " + snake.position() + " spawned " + spot[0] + "," + spot[1]
							+ " box " + snake.getBoundingBox() + " standing " + snake.getDimensions(net.minecraft.world.entity.Pose.STANDING) + " column "
							+ java.util.stream.IntStream.rangeClosed(0, 6).mapToObj(dy -> level1(s).getBlockState(snake.blockPosition().above(dy)).getBlock().toString()).toList());
			check(snake.stoopAmount() < 0.05F,
					"shepherd snake stooped in tall level 1 hall: " + snake.stoopAmount());
		});
		server.runCommand("kill @e[tag=test_snake]");
	}

	private static dev.noclip.backrooms.monsters.hound.Hound testHound(MinecraftServer server) {
		return level1(server).getEntitiesOfClass(dev.noclip.backrooms.monsters.hound.Hound.class,
				new AABB(player(server).blockPosition()).inflate(16), hound -> hound.entityTags().contains("test_hound")).getFirst();
	}

	private static boolean nearestSmilerEnraged(MinecraftServer server) {
		ServerPlayer player = player(server);
		return level1(server).getEntitiesOfClass(dev.noclip.backrooms.monsters.smiler.Smiler.class, new AABB(player.blockPosition()).inflate(40),
				d -> d.entityTags().contains(Smilers.TAG)).stream().anyMatch(dev.noclip.backrooms.monsters.smiler.Smiler::isEnraged);
	}

	private static String rageDiag(MinecraftServer server) {
		ServerPlayer player = player(server);
		StringBuilder out = new StringBuilder("player " + player.blockPosition() + " sprinting " + player.isSprinting() + " ground " + player.onGround()
				+ " dy " + player.getDeltaMovement().y + " hands " + player.getMainHandItem() + "/" + player.getOffhandItem() + ":");
		for (var d : level1(server).getEntitiesOfClass(dev.noclip.backrooms.monsters.smiler.Smiler.class, new AABB(player.blockPosition()).inflate(40), d -> d.isEnraged())) {
			out.append(" [").append(d.blockPosition()).append(" target ").append(d.getTarget()).append(" hurt by ").append(d.getLastHurtByMob())
					.append(" health ").append(d.getHealth()).append("]");
		}
		return out.toString();
	}

	private static String smilerDiag(MinecraftServer server) {
		var all = level1(server).getEntitiesOfClass(dev.noclip.backrooms.monsters.smiler.Smiler.class, new AABB(player(server).blockPosition()).inflate(400), d -> true);
		StringBuilder out = new StringBuilder("phase " + Blackouts.phase() + " active " + Smilers.count() + " player " + player(server).blockPosition() + " smilers:");
		for (var d : all) out.append(" [").append(d.blockPosition()).append(d.entityTags().contains(Smilers.TAG) ? " tagged" : " untagged").append(d.isAlive() ? "" : " dead").append("]");
		return out.toString();
	}

	private static double nearestSmiler(MinecraftServer server) {
		ServerPlayer player = player(server);
		double best = Double.MAX_VALUE;
		// Smilers are creatures now (monsters/smiler), no longer floating faces.
		for (var face : level1(server).getEntitiesOfClass(dev.noclip.backrooms.monsters.smiler.Smiler.class,
				new AABB(player.blockPosition()).inflate(40), d -> d.entityTags().contains(Smilers.TAG))) {
			best = Math.min(best, face.getEyePosition().distanceTo(player.getEyePosition()));
		}
		return best;
	}

	private static int[] nearestBase(long seed, Level1Layout.Base base) {
		// a Cornucopia stands only in Legend sectors (one in ten), on 7% of their districts: 16 rings can hold none
		for (int ring = 0; ring < 40; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) == ring && Level1Layout.base(seed, dx, dz) == base) return new int[] {dx, dz};
				}
			}
		}
		throw new AssertionError("no " + base + " near the origin");
	}

	/** Teleports there in survival, looks that way and right-clicks. */
	private static void standAndUse(ClientGameTestContext context, TestSingleplayerContext game, double x, double z, float yaw, float pitch) {
		var server = game.getServer();
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.2f %d %.2f %.1f %.1f",
				x, STAND, z, yaw, pitch));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(15);
		context.getInput().lookAt(yaw, pitch);
		context.waitTicks(3);
		context.getInput().pressMouse(1);
		context.waitTicks(10);
	}

	private static HallPlan.PlacedProp nearestProp(long seed, HallPlan.Prop prop) {
		for (int ring = 0; ring < 12; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					for (HallPlan.PlacedProp placed : Level1Layout.props(seed, dx, dz)) {
						if (placed.prop() == prop) return placed;
					}
				}
			}
		}
		throw new AssertionError("no " + prop + " near the origin");
	}

	private static HallPlan.Placed nearestExit(long seed, Level1Exit exit) {
		for (int ring = 0; ring < 12; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					for (HallPlan.Placed placed : Level1Layout.exits(seed, dx, dz)) {
						if (placed.exit() == exit) return placed;
					}
				}
			}
		}
		throw new AssertionError("no " + exit + " near the origin");
	}

	/** A picture of pos, backing away from it in a straight line through open floor, up to seven blocks. */
	private static void lookBack(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos pos, Direction away, String name, float pitch) {
		int distance = 0;
		while (distance < 7 && Level1Layout.tile(seed, pos.getX() + away.getStepX() * (distance + 1), pos.getZ() + away.getStepZ() * (distance + 1)).walkable()) {
			distance++;
		}
		check(distance > 0, "no place to look at " + pos + " from");
		shoot(context, game, pos.getX() + 0.5 + away.getStepX() * distance, STAND, pos.getZ() + 0.5 + away.getStepZ() * distance,
				away.getOpposite().toYRot(), pitch, name);
	}

	/** The direction with the longest straight run of open floor from pos. */
	private static Direction longestView(long seed, BlockPos pos) {
		Direction best = Direction.NORTH;
		int bestRun = -1;
		for (Direction side : Direction.Plane.HORIZONTAL) {
			int run = 0;
			while (run < 16 && Level1Layout.tile(seed, pos.getX() + side.getStepX() * (run + 1), pos.getZ() + side.getStepZ() * (run + 1)).walkable()) {
				run++;
			}
			if (run > bestRun) {
				bestRun = run;
				best = side;
			}
		}
		return best;
	}

	/** The nearest block of a tile type, searching district by district out from the origin. */
	private static BlockPos findNear(long seed, Tile tile) {
		for (int ring = 0; ring < 8; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					BlockPos found = find(seed, dx * 64, dz * 64, tile);
					if (found != null) return found;
				}
			}
		}
		throw new AssertionError("no " + tile + " near the origin");
	}

	/** Racks, arches and pits keep to the main floor of decked, sunken and tunnelled halls; parked props stand on something. */
	private static void sectorFit() {
		int D = Level1Layout.DISTRICT, FLOOR = Level1ChunkGenerator.FLOOR_Y;
		java.util.Set<net.minecraft.world.level.block.Block> props = java.util.Set.of(Level1Blocks.ABANDONED_CAR, Level1Blocks.ABANDONED_VAN,
				Level1Blocks.VENDING_MACHINE, Level1Blocks.PALLET_STACK);
		int districts = 0, changed = 0, propsSeen = 0;
		for (long seed = 0; seed < 2; seed++) {
			for (int dx = -7; dx <= 7; dx++) {
				for (int dz = -7; dz <= 7; dz++) {
					if (Level1SectorArchitecture.variant(seed, dx, dz) == Level1SectorArchitecture.Variant.NONE) continue;
					Level1Elevation.Profile profile = Level1Elevation.profile(seed, dx, dz);
					boolean standard = profile == Level1Elevation.Profile.STANDARD;
					districts++;
					int top = Level1Elevation.ceilingY(seed, dx, dz);
					for (int lx = 0; lx < D; lx += standard ? 6 : 2) {
						for (int lz = 0; lz < D; lz += standard ? 6 : 2) {
							int x = dx * D + lx, z = dz * D + lz;
							Level1Layout.Tile tile = Level1Layout.tile(seed, x, z);
							BlockState floor = Level1ChunkGenerator.baseAt(seed, x, FLOOR, z);
							boolean deckAbove = false;
							int blockedAt = Integer.MAX_VALUE;
							for (int y = FLOOR - 9; y < top; y++) {
								BlockState base = Level1ChunkGenerator.baseAt(seed, x, y, z);
								if (y >= FLOOR + 3 && !base.isAir()) deckAbove = true;
								BlockState out = Level1SectorArchitecture.apply(seed, tile, base, x, y, z);
								if (props.contains(out.getBlock())) {
									propsSeen++;
									if (!solidShape(Level1ChunkGenerator.blockAt(seed, x, y - 1, z))) {
										throw new AssertionError("prop over nothing at " + x + "," + y + "," + z + " seed " + seed);
									}
								}
								BlockState wanted = Level1SectorArchitecture.apply(seed, tile, base, x, y, z, false);
								if (y > FLOOR && wanted != base) {
									// Fitting may only trim a piece from the top, never leave its upper part hanging.
									if (out == base) blockedAt = Math.min(blockedAt, y);
									else if (y > blockedAt) throw new AssertionError("piece hangs over a removed block at " + x + "," + blockedAt + ".." + y + "," + z
											+ " seed " + seed + " " + profile + ": " + out);
								}
								if (out == base) continue;
								changed++;
								String at = profile + " seed " + seed + " " + x + "," + y + "," + z + " " + base + " -> " + out;
								if (y <= FLOOR) {
									if (!standard && profile != Level1Elevation.Profile.VAULTED) throw new AssertionError("carved below a " + at);
								} else {
									if (!solidShape(floor)) throw new AssertionError("built over no floor " + at);
									if (deckAbove && y != top - 1) throw new AssertionError("built through a deck " + at);
								}
							}
						}
					}
				}
			}
		}
		spanFit();
		if (districts < 10 || changed < 1000) throw new AssertionError("sector fit check barely ran: " + districts + " districts, " + changed + " blocks");
		System.out.println("[sectorFit] districts " + districts + ", changed blocks " + changed + ", props " + propsSeen);
	}

	/** Bridges, unfinished beams and ceiling pipe rows go in whole or not at all: no one-block holes. */
	private static void spanFit() {
		int D = Level1Layout.DISTRICT, FLOOR = Level1ChunkGenerator.FLOOR_Y;
		java.util.Map<String, int[]> tally = new java.util.TreeMap<>();
		for (long seed = 0; seed < 2; seed++) {
			for (int dx = -12; dx <= 12; dx++) {
				for (int dz = -12; dz <= 12; dz++) {
					Level1SectorArchitecture.Variant v = Level1SectorArchitecture.variant(seed, dx, dz);
					int top = Level1Elevation.ceilingY(seed, dx, dz);
					java.util.List<int[]> spans = new java.util.ArrayList<>();
					switch (v) {
						case LEGEND_LANTERN_BRIDGES -> {
							if (top >= FLOOR + 9) spans.add(new int[] {5, D - 6, 28, 36, FLOOR + 5, FLOOR + 6});
						}
						case TAILCHASE_UNFINISHED_BEAMS -> {
							for (int lz : new int[] {22, 42}) {
								for (int a = 0; a < D; a += 9) {
									if (Math.min(D - 6, a + 5) >= Math.max(5, a)) spans.add(new int[] {Math.max(5, a), Math.min(D - 6, a + 5), lz, lz, FLOOR + 2, FLOOR + 4});
								}
							}
						}
						case TALON_PIPE_GANTRY -> {
							for (int lz = 12; lz <= D - 6; lz += 12) spans.add(new int[] {5, D - 6, lz, lz, top - 1, top - 1});
						}
						default -> {}
					}
					for (int[] sp : spans) {
						int placed = 0, missing = 0;
						for (int lx = sp[0]; lx <= sp[1]; lx++) {
							for (int lz = sp[2]; lz <= sp[3]; lz++) {
								int x = dx * D + lx, z = dz * D + lz;
								Level1Layout.Tile tile = Level1Layout.tile(seed, x, z);
								for (int y = sp[4]; y <= sp[5]; y++) {
									BlockState base = Level1ChunkGenerator.baseAt(seed, x, y, z);
									if (!base.isAir()) continue;
									BlockState wanted = Level1SectorArchitecture.apply(seed, tile, base, x, y, z, false);
									if (wanted == base || wanted.isAir()) continue;
									if (Level1SectorArchitecture.apply(seed, tile, base, x, y, z) != base) placed++;
									else missing++;
								}
							}
						}
						if (placed > 0 && missing > 0) {
							throw new AssertionError(v + " seed " + seed + " district " + dx + "," + dz + " span " + java.util.Arrays.toString(sp)
									+ " has " + missing + " holes among " + placed + " placed blocks");
						}
						if (placed + missing > 0) tally.computeIfAbsent(v.name(), k -> new int[2])[placed > 0 ? 0 : 1]++;
					}
				}
			}
		}
		System.out.println("[spanFit] whole/dropped " + tally.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()[0] + "/" + e.getValue()[1]).toList());
		for (var e : tally.entrySet()) {
			if (e.getValue()[0] == 0) throw new AssertionError(e.getKey() + ": every span was dropped");
		}
	}

	/** In the pipe area (the way to Level 2), every ceiling pipe hangs from a real ceiling and every gauge sits on a real pillar. */
	private static void pipeFit() {
		int D = Level1Layout.DISTRICT, FLOOR = Level1ChunkGenerator.FLOOR_Y;
		int size = D * 4;  // Level1Layout's sector region: 4 districts
		int zones = 0, pipes = 0, gauges = 0;
		java.util.List<String> bad = new java.util.ArrayList<>();
		for (long seed = 0; seed < 2; seed++) {
			for (int rx = -4; rx <= 4; rx++) {
				for (int rz = -4; rz <= 4; rz++) {
					int cx = rx * size + size / 2, cz = rz * size + size / 2;
					if (Level1Layout.pipeZone(seed, cx, cz) < 0) continue;
					zones++;
					for (int x = cx - 100; x <= cx + 100; x++) {
						for (int z = cz - 100; z <= cz + 100; z++) {
							if (Level1Layout.pipeZone(seed, x, z) < 0) continue;
							int top = Level1Elevation.ceilingY(seed, Math.floorDiv(x, D), Math.floorDiv(z, D));
							for (int y = FLOOR + 1; y < top; y++) {
								if (!Level1ChunkGenerator.blockAt(seed, x, y, z).is(Level1Blocks.CEILING_PIPE)) continue;
								pipes++;
								if (!solidShape(Level1ChunkGenerator.blockAt(seed, x, y + 1, z))) {
									bad.add("pipe " + x + "," + y + "," + z + " s" + seed + " " + Level1Elevation.profile(seed, Math.floorDiv(x, D), Math.floorDiv(z, D))
											+ " above " + Level1ChunkGenerator.blockAt(seed, x, y + 1, z).getBlock());
								}
							}
							BlockState g = Level1ChunkGenerator.blockAt(seed, x, FLOOR + 2, z);
							if (g.is(Level1Blocks.PIPE_GAUGE)) {
								gauges++;
								net.minecraft.core.Direction back = g.getValue(PhosphorMarkBlock.FACING).getOpposite();
								BlockState behind = Level1ChunkGenerator.blockAt(seed, x + back.getStepX(), FLOOR + 2, z + back.getStepZ());
								if (!solidShape(behind)) {
									bad.add("gauge " + x + "," + (FLOOR + 2) + "," + z + " s" + seed + " " + Level1Elevation.profile(seed, Math.floorDiv(x, D), Math.floorDiv(z, D))
											+ " behind " + behind.getBlock());
								}
							}
						}
					}
				}
			}
		}
		System.out.println("[pipeFit] zones " + zones + ", pipes " + pipes + ", gauges " + gauges + ", floating " + bad.size() + " " + bad.subList(0, Math.min(12, bad.size())));
		if (!bad.isEmpty()) throw new AssertionError(bad.size() + " floating pipes or gauges, first " + bad.get(0));
		if (zones == 0 || pipes < 100 || gauges < 20) throw new AssertionError("pipe check barely ran: " + zones + " zones, " + pipes + " pipes, " + gauges + " gauges");
	}

	private static boolean solidShape(BlockState s) {
		return !s.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO).isEmpty();
	}

	/** All 4 vertical-space elevation POIs (and Sub2 deep sump variant) render cleanly and trigger Level 1 fuse box events. */
	private static void elevationPois(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		server.runCommand("gamemode spectator @a");

		// 1. VAULTED: Skywalk Watchpost + fuse box restoring nearby broken garage light
		Level1ElevationPois.Poi skywalk = findElevationPoi(seed, Level1ElevationPois.Kind.SKYWALK_WATCHPOST, null);
		int sx0 = skywalk.dx() * 64 + skywalk.minLx(), sz0 = skywalk.dz() * 64 + skywalk.minLz();
		shoot(context, game, sx0 + 3.0, 41.0, sz0 + 9.5, 180, 8, "level1_poi_skywalk_watchpost");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			BlockPos fusePos = new BlockPos(skywalk.fuseX(), skywalk.fuseY(), skywalk.fuseZ());
			BlockPos lampPos = new BlockPos(skywalk.lampX(), skywalk.lampY(), skywalk.lampZ());
			BlockPos chestPos = new BlockPos(skywalk.chestX(), skywalk.chestY(), skywalk.chestZ());
			check(level.getBlockState(fusePos).is(dev.noclip.backrooms.props.BackroomsProps.INDUSTRIAL_FUSE_BOX), "skywalk fuse box missing");
			check(level.getBlockState(lampPos).is(Level1Blocks.BROKEN_GARAGE_LIGHT), "skywalk broken light missing");
			check(level.getBlockState(chestPos).is(dev.noclip.backrooms.props.BackroomsProps.LOCKED_ARMORY_CRATE), "skywalk armory crate missing");
			check(level.getBlockState(new BlockPos(sx0 + 1, 44, sz0 + 3)).is(Level1Blocks.CAGED_LAMP), "skywalk caged lamp 1 missing");
			check(level.getBlockState(new BlockPos(sx0 + 4, 44, sz0 + 3)).is(Level1Blocks.CAGED_LAMP), "skywalk caged lamp 2 missing");
			check(level.getBlockState(new BlockPos(sx0 + 5, 41, sz0 + 4)).is(dev.noclip.backrooms.props.BackroomsProps.WANDERER_REMAINS), "skywalk remains missing");
			check(level.getBlockState(new BlockPos(sx0 + 2, 41, sz0 + 1)).is(dev.noclip.backrooms.props.BackroomsProps.PROP_OFFICE_CHAIR), "skywalk office chair missing");
			check(level.getBlockState(new BlockPos(sx0 + 2, 42, sz0 + 0)).is(Level1Blocks.OLD_COMPUTER), "skywalk old computer missing");
			check(Level1PoiEvents.trigger(level, player(s), fusePos, true), "skywalk fuse box failed to trigger");
			BlockState restored = level.getBlockState(lampPos);
			check(restored.is(Level1Blocks.GARAGE_LIGHT) && restored.getValue(Level1LampBlock.LIT), "skywalk lamp did not restore lit");
			check(Level1PoiEvents.isOnCooldown(level, fusePos), "skywalk fuse box did not enter cooldown");
		});

		// 2. MULTI_DECK: B1 Garage Checkpoint + fuse box clearing active blackout
		Level1ElevationPois.Poi b1 = findElevationPoi(seed, Level1ElevationPois.Kind.B1_GARAGE_CHECKPOINT, null);
		int bx0 = b1.dx() * 64 + b1.minLx(), bz0 = b1.dz() * 64 + b1.minLz();
		shoot(context, game, bx0 + 4.8, 25.0, bz0 + 9.5, 175, 6, "level1_poi_b1_checkpoint");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			BlockPos fusePos = new BlockPos(b1.fuseX(), b1.fuseY(), b1.fuseZ());
			BlockPos lampPos = new BlockPos(b1.lampX(), b1.lampY(), b1.lampZ());
			BlockPos chestPos = new BlockPos(b1.chestX(), b1.chestY(), b1.chestZ());
			check(level.getBlockState(fusePos).is(dev.noclip.backrooms.props.BackroomsProps.INDUSTRIAL_FUSE_BOX), "b1 fuse box missing");
			check(level.getBlockState(lampPos).is(Level1Blocks.BROKEN_GARAGE_LIGHT), "b1 broken light missing");
			check(level.getBlockState(chestPos).is(dev.noclip.backrooms.props.BackroomsProps.LOCKED_ARMORY_CRATE), "b1 armory crate missing");
			check(level.getBlockState(new BlockPos(bx0 + 2, 25, bz0 + 4)).is(Level1Blocks.ABANDONED_VAN), "b1 abandoned van missing");
			check(level.getBlockState(new BlockPos(bx0 + 8, 25, bz0 + 5)).is(dev.noclip.backrooms.props.BackroomsProps.SALVAGE_BENCH), "b1 salvage bench missing");
			check(level.getBlockState(new BlockPos(bx0 + 2, 25, bz0 + 7)).is(dev.noclip.backrooms.props.BackroomsProps.WANDERER_REMAINS), "b1 remains missing");
			check(level.getBlockState(new BlockPos(bx0 + 3, 30, bz0 + 4)).is(Level1Blocks.CAGED_LAMP), "b1 caged lamp missing");
			Blackouts.startNow();
		});
		server.waitFor(s -> Blackouts.phase() == Blackouts.Phase.DARK, 200);
		server.runOnServer(s -> {
			BlockPos fusePos = new BlockPos(b1.fuseX(), b1.fuseY(), b1.fuseZ());
			check(Level1PoiEvents.trigger(level1(s), player(s), fusePos, null), "b1 fuse box failed during blackout");
		});
		server.waitFor(s -> Blackouts.phase() == Blackouts.Phase.NORMAL, 80);
		server.runOnServer(s -> Blackouts.holdOff(20 * 60 * 10));

		// 3. SUNKEN_BASIN: Deep Basin Pump Station + shallow LOCKED_ARMORY_CRATE verification
		Level1ElevationPois.Poi basinDeep = findElevationPoi(seed, Level1ElevationPois.Kind.BASIN_PUMP_STATION, true);
		Level1ElevationPois.Poi basinShallow = findElevationPoi(seed, Level1ElevationPois.Kind.BASIN_PUMP_STATION, false);
		int px0 = basinDeep.dx() * 64 + basinDeep.minLx(), pz0 = basinDeep.dz() * 64 + basinDeep.minLz();
		int platY = basinDeep.floorY();
		boolean westSide = basinDeep.minLx() == 17;
		double camX = westSide ? px0 + 10.5 : px0 - 2.5;
		float camYaw = westSide ? 90.0F : -90.0F;
		shoot(context, game, camX, platY, pz0 + 4.5, camYaw, 2, "level1_poi_basin_pump");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			BlockPos fusePos = new BlockPos(basinDeep.fuseX(), basinDeep.fuseY(), basinDeep.fuseZ());
			BlockPos lampPos = new BlockPos(basinDeep.lampX(), basinDeep.lampY(), basinDeep.lampZ());
			BlockPos chestPos = new BlockPos(basinDeep.chestX(), basinDeep.chestY(), basinDeep.chestZ());
			check(level.getBlockState(fusePos).is(dev.noclip.backrooms.props.BackroomsProps.INDUSTRIAL_FUSE_BOX), "basin fuse box missing");
			check(level.getBlockState(lampPos).is(Level1Blocks.BROKEN_GARAGE_LIGHT), "basin broken light missing");
			check(level.getBlockState(chestPos).is(dev.noclip.backrooms.props.BackroomsProps.ANOMALY_VAULT_CHEST), "deep basin anomaly vault chest missing");
			check(level.getBlockState(new BlockPos(px0 + 2, platY + 1, pz0 + 7)).is(dev.noclip.backrooms.props.BackroomsProps.ALMOND_DISTILLER), "basin almond distiller missing");
			check(level.getBlockState(new BlockPos(px0 + 3, platY + 1, pz0 + 7)).is(dev.noclip.backrooms.props.BackroomsProps.PROP_CRT_TV), "basin CRT TV missing");
			check(level.getBlockState(new BlockPos(px0 + 5, platY + 1, pz0 + 7)).is(dev.noclip.backrooms.props.BackroomsProps.WANDERER_REMAINS), "basin remains missing");
			check(level.getBlockState(new BlockPos(px0 + 2, platY + 1, pz0 + 1)).is(Level1Blocks.ELECTRICAL_CABINET), "basin electrical cabinet missing");
			check(level.getBlockState(new BlockPos(px0 + 4, platY + 4, pz0 + 2)).is(Level1Blocks.CEILING_PIPE), "basin ceiling pipe missing");
			BlockState shallowChest = Level1ChunkGenerator.blockAt(seed, basinShallow.chestX(), basinShallow.chestY(), basinShallow.chestZ());
			check(shallowChest.is(dev.noclip.backrooms.props.BackroomsProps.LOCKED_ARMORY_CRATE), "shallow basin armory crate missing");
		});

		// 4. SUBLEVEL_TUNNELS (deep == false): Sub1 Maintenance Alcove
		Level1ElevationPois.Poi sub1 = findElevationPoi(seed, Level1ElevationPois.Kind.TUNNEL_SERVICE_CACHE, false);
		int t1x0 = sub1.dx() * 64 + sub1.minLx(), t1z0 = sub1.dz() * 64 + sub1.minLz();
		shoot(context, game, t1x0 + 3.5, 23.0, t1z0 + 8.5, 180, 6, "level1_poi_tunnel_cache");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			BlockPos fusePos = new BlockPos(sub1.fuseX(), sub1.fuseY(), sub1.fuseZ());
			BlockPos lampPos = new BlockPos(sub1.lampX(), sub1.lampY(), sub1.lampZ());
			BlockPos chestPos = new BlockPos(sub1.chestX(), sub1.chestY(), sub1.chestZ());
			check(level.getBlockState(fusePos).is(dev.noclip.backrooms.props.BackroomsProps.INDUSTRIAL_FUSE_BOX), "sub1 fuse box missing");
			check(level.getBlockState(lampPos).is(Level1Blocks.BROKEN_GARAGE_LIGHT), "sub1 broken light missing");
			check(level.getBlockState(chestPos).is(dev.noclip.backrooms.props.BackroomsProps.LOCKED_ARMORY_CRATE), "sub1 armory crate missing");
			check(level.getBlockState(new BlockPos(t1x0 + 2, 23, t1z0 + 2)).is(dev.noclip.backrooms.props.BackroomsProps.PROP_OFFICE_CHAIR), "sub1 chair missing");
			check(level.getBlockState(new BlockPos(t1x0 + 2, 24, t1z0 + 1)).is(Level1Blocks.OLD_COMPUTER), "sub1 computer missing");
			check(level.getBlockState(new BlockPos(t1x0 + 5, 23, t1z0 + 5)).is(dev.noclip.backrooms.props.BackroomsProps.WANDERER_REMAINS), "sub1 remains missing");
			check(level.getBlockState(new BlockPos(t1x0 + 5, 23, t1z0 + 1)).is(Level1Blocks.ELECTRICAL_CABINET), "sub1 cabinet missing");
		});

		// 5. SUBLEVEL_TUNNELS (deep == true): Sub2 Deep Sump Vault
		Level1ElevationPois.Poi sub2 = findElevationPoi(seed, Level1ElevationPois.Kind.TUNNEL_SERVICE_CACHE, true);
		int t2x0 = sub2.dx() * 64 + sub2.minLx(), t2z0 = sub2.dz() * 64 + sub2.minLz();
		shoot(context, game, t2x0 + 8.5, 15.0, t2z0 + 3.5, 90, 6, "level1_poi_deep_sump_vault");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			BlockPos fusePos = new BlockPos(sub2.fuseX(), sub2.fuseY(), sub2.fuseZ());
			BlockPos lampPos = new BlockPos(sub2.lampX(), sub2.lampY(), sub2.lampZ());
			BlockPos chestPos = new BlockPos(sub2.chestX(), sub2.chestY(), sub2.chestZ());
			check(level.getBlockState(fusePos).is(dev.noclip.backrooms.props.BackroomsProps.INDUSTRIAL_FUSE_BOX), "sub2 fuse box missing");
			check(level.getBlockState(lampPos).is(Level1Blocks.BROKEN_GARAGE_LIGHT), "sub2 broken light missing");
			check(level.getBlockState(chestPos).is(dev.noclip.backrooms.props.BackroomsProps.ANOMALY_VAULT_CHEST), "sub2 anomaly vault chest missing");
			check(level.getBlockState(new BlockPos(t2x0 + 1, 15, t2z0 + 1)).is(dev.noclip.backrooms.props.BackroomsProps.WORKSHOP_BENCH), "sub2 workshop bench missing");
			check(level.getBlockState(new BlockPos(t2x0 + 1, 15, t2z0 + 5)).is(Level1Blocks.GENERATOR), "sub2 generator missing");
			check(level.getBlockState(new BlockPos(t2x0 + 5, 15, t2z0 + 5)).is(dev.noclip.backrooms.props.BackroomsProps.WANDERER_REMAINS), "sub2 remains missing");
			check(level.getBlockState(new BlockPos(t2x0 + 2, 18, t2z0 + 2)).is(Level1Blocks.CAGED_LAMP), "sub2 caged lamp missing");
		});
	}

	private static Level1ElevationPois.Poi findElevationPoi(long seed, Level1ElevationPois.Kind kind, Boolean deepFilter) {
		for (int ring = 1; ring <= 24; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					Level1ElevationPois.Poi poi = Level1ElevationPois.poi(seed, dx, dz);
					if (poi != null && poi.kind() == kind && (deepFilter == null || poi.deep() == deepFilter)) {
						return poi;
					}
				}
			}
		}
		throw new AssertionError("no elevation POI " + kind + " (deep=" + deepFilter + ") within ring 24");
	}

	/** All 6 sector-exclusive micro-POIs render cleanly on the main floor without colliding with sector architecture. */
	private static void sectorPois(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		server.runCommand("gamemode spectator @a");

		// 1. TALON_CRASH_SITE
		Level1SectorPois.Poi talon = findSectorPoi(seed, Level1SectorPois.Kind.TALON_CRASH_SITE);
		int tx0 = talon.dx() * 64 + talon.minLx(), tz0 = talon.dz() * 64 + talon.minLz();
		shoot(context, game, tx0 + 3.5, STAND, tz0 - 2.2, 0, 8, "level1_poi_sector_talon");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			check(level.getBlockState(new BlockPos(tx0 + 2, STAND, tz0 + 3)).is(Level1Blocks.ABANDONED_CAR), "talon car missing");
			check(level.getBlockState(new BlockPos(talon.lootX(), talon.lootY(), talon.lootZ())).is(dev.noclip.backrooms.props.BackroomsProps.LOCKED_ARMORY_CRATE), "talon crate missing");
			check(level.getBlockState(new BlockPos(talon.fuseX(), talon.fuseY(), talon.fuseZ())).is(dev.noclip.backrooms.props.BackroomsProps.INDUSTRIAL_FUSE_BOX), "talon fuse missing");
			check(level.getBlockState(new BlockPos(tx0 + 1, STAND, tz0 + 5)).is(dev.noclip.backrooms.props.BackroomsProps.WANDERER_REMAINS), "talon remains missing");
		});

		// 2. GILD_TRADE_STALL
		Level1SectorPois.Poi gild = findSectorPoi(seed, Level1SectorPois.Kind.GILD_TRADE_STALL);
		int gx0 = gild.dx() * 64 + gild.minLx(), gz0 = gild.dz() * 64 + gild.minLz();
		shoot(context, game, gx0 + 3.5, STAND, gz0 - 2.2, 0, 8, "level1_poi_sector_gild");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			check(level.getBlockState(new BlockPos(gx0 + 1, STAND, gz0 + 3)).is(Level1Blocks.VENDING_MACHINE), "gild vending missing");
			check(level.getBlockState(new BlockPos(gx0 + 5, STAND, gz0 + 2)).is(dev.noclip.backrooms.props.BackroomsProps.SALVAGE_BENCH), "gild salvage bench missing");
			check(level.getBlockState(new BlockPos(gild.lootX(), gild.lootY(), gild.lootZ())).is(dev.noclip.backrooms.props.BackroomsProps.LOCKED_ARMORY_CRATE), "gild crate missing");
			check(level.getBlockState(new BlockPos(gx0 + 4, STAND, gz0 + 2)).is(dev.noclip.backrooms.props.BackroomsProps.WANDERER_REMAINS), "gild remains missing");
		});

		// 3. GOTHIC_RELIQUARY_SHRINE
		Level1SectorPois.Poi gothic = findSectorPoi(seed, Level1SectorPois.Kind.GOTHIC_RELIQUARY_SHRINE);
		int rx0 = gothic.dx() * 64 + gothic.minLx(), rz0 = gothic.dz() * 64 + gothic.minLz();
		shoot(context, game, rx0 + 3.5, STAND, rz0 - 2.2, 0, 8, "level1_poi_sector_gothic");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			check(level.getBlockState(new BlockPos(rx0 + 3, STAND + 2, rz0 + 3)).is(dev.noclip.backrooms.props.BackroomsProps.VINTAGE_CHANDELIER), "gothic chandelier missing");
			check(level.getBlockState(new BlockPos(rx0 + 2, STAND, rz0 + 4)).is(dev.noclip.backrooms.props.BackroomsProps.ALMOND_DISTILLER), "gothic distiller missing");
			check(level.getBlockState(new BlockPos(gothic.lootX(), gothic.lootY(), gothic.lootZ())).is(dev.noclip.backrooms.props.BackroomsProps.ANOMALY_VAULT_CHEST), "gothic anomaly chest missing");
			check(level.getBlockState(new BlockPos(rx0 + 1, STAND, rz0 + 3)).is(dev.noclip.backrooms.props.BackroomsProps.WANDERER_REMAINS), "gothic remains missing");
		});

		// 4. GARDEN_OVERGROWN_CAMP
		Level1SectorPois.Poi garden = findSectorPoi(seed, Level1SectorPois.Kind.GARDEN_OVERGROWN_CAMP);
		int fx0 = garden.dx() * 64 + garden.minLx(), fz0 = garden.dz() * 64 + garden.minLz();
		shoot(context, game, fx0 + 3.5, STAND, fz0 - 2.2, 0, 8, "level1_poi_sector_garden");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			check(level.getBlockState(new BlockPos(fx0 + 2, STAND, fz0 + 3)).is(Level1Blocks.ABANDONED_CAR), "garden car missing");
			check(level.getBlockState(new BlockPos(fx0 + 4, STAND, fz0 + 3)).is(Level1Blocks.BARREL_FIRE), "garden barrel fire missing");
			check(level.getBlockState(new BlockPos(fx0 + 1, STAND, fz0 + 4)).is(dev.noclip.backrooms.props.BackroomsProps.PROP_POTTED_PLANT_PLASTIC), "garden potted plant missing");
			check(level.getBlockState(new BlockPos(garden.lootX(), garden.lootY(), garden.lootZ())).is(dev.noclip.backrooms.props.BackroomsProps.LOCKED_ARMORY_CRATE), "garden crate missing");
			check(level.getBlockState(new BlockPos(fx0 + 4, STAND, fz0 + 5)).is(dev.noclip.backrooms.props.BackroomsProps.WANDERER_REMAINS), "garden remains missing");
		});

		// 5. LEGEND_NEON_ARCADE
		Level1SectorPois.Poi legend = findSectorPoi(seed, Level1SectorPois.Kind.LEGEND_NEON_ARCADE);
		int lx0 = legend.dx() * 64 + legend.minLx(), lz0 = legend.dz() * 64 + legend.minLz();
		shoot(context, game, lx0 + 3.5, STAND, lz0 - 2.2, 0, 8, "level1_poi_sector_legend");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			check(level.getBlockState(new BlockPos(lx0 + 1, 36, lz0 + 3)).is(Level1Blocks.NEON_CYAN), "legend neon cyan missing");
			check(level.getBlockState(new BlockPos(lx0 + 1, STAND + 1, lz0 + 3)).is(dev.noclip.backrooms.props.BackroomsProps.PROP_CRT_TV), "legend CRT TV missing");
			check(level.getBlockState(new BlockPos(lx0 + 2, STAND, lz0 + 4)).is(Level1Blocks.VENDING_MACHINE), "legend vending missing");
			check(level.getBlockState(new BlockPos(legend.lootX(), legend.lootY(), legend.lootZ())).is(dev.noclip.backrooms.props.BackroomsProps.ANOMALY_VAULT_CHEST), "legend anomaly chest missing");
			check(level.getBlockState(new BlockPos(legend.fuseX(), legend.fuseY(), legend.fuseZ())).is(dev.noclip.backrooms.props.BackroomsProps.INDUSTRIAL_FUSE_BOX), "legend fuse missing");
			check(level.getBlockState(new BlockPos(lx0 + 4, STAND, lz0 + 2)).is(dev.noclip.backrooms.props.BackroomsProps.WANDERER_REMAINS), "legend remains missing");
		});

		// 6. TAILCHASE_WORKSITE_SHACK + live fuse box restore test
		Level1SectorPois.Poi tail = findSectorPoi(seed, Level1SectorPois.Kind.TAILCHASE_WORKSITE_SHACK);
		int wx0 = tail.dx() * 64 + tail.minLx(), wz0 = tail.dz() * 64 + tail.minLz();
		shoot(context, game, wx0 + 3.5, STAND, wz0 - 2.2, 0, 8, "level1_poi_sector_tailchase");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			BlockPos fusePos = new BlockPos(tail.fuseX(), tail.fuseY(), tail.fuseZ());
			BlockPos lampPos = new BlockPos(wx0 + 3, 35, wz0 + 2);
			check(level.getBlockState(new BlockPos(wx0 + 1, STAND, wz0 + 4)).is(dev.noclip.backrooms.props.BackroomsProps.WORKSHOP_BENCH), "tailchase workshop bench missing");
			check(level.getBlockState(new BlockPos(wx0 + 1, STAND, wz0 + 2)).is(Level1Blocks.SITE_MACHINE), "tailchase site machine missing");
			check(level.getBlockState(tail.lootX() == 0 ? lampPos : new BlockPos(tail.lootX(), tail.lootY(), tail.lootZ())).is(dev.noclip.backrooms.props.BackroomsProps.LOCKED_ARMORY_CRATE), "tailchase crate missing");
			check(level.getBlockState(fusePos).is(dev.noclip.backrooms.props.BackroomsProps.INDUSTRIAL_FUSE_BOX), "tailchase fuse missing");
			check(level.getBlockState(new BlockPos(wx0 + 3, STAND, wz0 + 4)).is(dev.noclip.backrooms.props.BackroomsProps.WANDERER_REMAINS), "tailchase remains missing");
			// a fuse box restored earlier in this test (the skywalk, B1) relights every broken lamp within its reach
			BlockState lamp = level.getBlockState(lampPos);
			boolean relit = lamp.is(Level1Blocks.GARAGE_LIGHT) && restoredNear(level, lampPos, fusePos);
			check(lamp.is(Level1Blocks.BROKEN_GARAGE_LIGHT) || relit, "tailchase broken light missing: " + lamp);
			if (relit) level.setBlockAndUpdate(lampPos, Level1Blocks.BROKEN_GARAGE_LIGHT.defaultBlockState().setValue(AxisPlacedBlock.AXIS, lamp.getValue(AxisPlacedBlock.AXIS)));
			check(Level1PoiEvents.trigger(level, player(s), fusePos, true), "tailchase fuse box failed to trigger");
			BlockState restored = level.getBlockState(lampPos);
			check(restored.is(Level1Blocks.GARAGE_LIGHT) && restored.getValue(Level1LampBlock.LIT), "tailchase overhead light did not restore lit");
		});
	}

	/** Whether a fuse box other than {@code own} stands close enough to have relit {@code lamp} (its cooldown may be over by now). */
	private static boolean restoredNear(ServerLevel level, BlockPos lamp, BlockPos own) {
		// Level1PoiEvents restores 24 out, 8 below and 18 above the fuse box
		for (BlockPos at : BlockPos.betweenClosed(lamp.offset(-24, -18, -24), lamp.offset(24, 8, 24))) {
			if (!at.equals(own) && level.getBlockState(at).is(dev.noclip.backrooms.props.BackroomsProps.INDUSTRIAL_FUSE_BOX)) return true;
		}
		return false;
	}

	private static Level1SectorPois.Poi findSectorPoi(long seed, Level1SectorPois.Kind kind) {
		for (int ring = 1; ring <= 28; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					Level1SectorPois.Poi poi = Level1SectorPois.poi(seed, dx, dz);
					if (poi != null && poi.kind() == kind) {
						return poi;
					}
				}
			}
		}
		throw new AssertionError("no sector POI " + kind + " within ring 28");
	}

	/** All 5 corridor/hall micro-vignettes render cleanly and verify fuse box, vehicle scavenging, and vending alloy trade. */
	private static void vignettes(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		server.runCommand("gamemode spectator @a");

		// 1. CORRIDOR_SECURITY_NOOK + fuse box restores BROKEN_BARE_BULB -> BARE_BULB[lit=true]
		Level1Vignettes.Vignette sec = findVignette(seed, Level1Vignettes.Kind.CORRIDOR_SECURITY_NOOK);
		shootCorridorVignette(context, game, sec, "level1_poi_corridor_security");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			BlockPos bulbPos = new BlockPos(sec.dx() * 64 + sec.minLx() + 1, 35, sec.dz() * 64 + sec.minLz() + 1);
			BlockPos fusePos = new BlockPos(sec.keyX(), sec.keyY(), sec.keyZ());
			check(level.getBlockState(fusePos).is(dev.noclip.backrooms.props.BackroomsProps.INDUSTRIAL_FUSE_BOX), "corridor security fuse missing");
			check(level.getBlockState(bulbPos).is(Level1Blocks.BROKEN_BARE_BULB), "corridor security broken bulb missing");
			check(Level1PoiEvents.trigger(level, player(s), fusePos, true), "corridor fuse box failed to trigger");
			BlockState litBulb = level.getBlockState(bulbPos);
			check(litBulb.is(Level1Blocks.BARE_BULB) && litBulb.getValue(Level1LampBlock.LIT), "corridor bare bulb did not restore lit");
		});

		// 2. CORRIDOR_SHELTER_CACHE
		Level1Vignettes.Vignette shelter = findVignette(seed, Level1Vignettes.Kind.CORRIDOR_SHELTER_CACHE);
		shootCorridorVignette(context, game, shelter, "level1_poi_corridor_shelter");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			BlockPos cratePos = new BlockPos(shelter.keyX(), shelter.keyY(), shelter.keyZ());
			check(level.getBlockState(cratePos).is(dev.noclip.backrooms.props.BackroomsProps.LOCKED_ARMORY_CRATE), "corridor shelter crate missing");
		});

		// 3. CORRIDOR_VENDING_ALCOVE + 1 Alloy -> Almond Water
		Level1Vignettes.Vignette vend = findVignette(seed, Level1Vignettes.Kind.CORRIDOR_VENDING_ALCOVE);
		shootCorridorVignette(context, game, vend, "level1_poi_corridor_vending");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			ServerPlayer player = player(s);
			BlockPos vendingPos = new BlockPos(vend.keyX(), vend.keyY(), vend.keyZ());
			check(level.getBlockState(vendingPos).is(Level1Blocks.VENDING_MACHINE), "corridor vending machine missing");
			player.getInventory().clearContent();
			player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Level1Items.ALLOY));
			check(Level1PoiEvents.useVendingMachine(level, player, vendingPos), "vending machine refused alloy");
			check(player.getInventory().countItem(Level1Items.ALLOY) == 0, "vending machine did not consume alloy");
			check(player.getInventory().countItem(Level1Items.ALMOND_WATER) >= 1, "vending machine did not dispense almond water");
		});
		server.runCommand("gamemode spectator @a");

		// 4. HALL_BREAKDOWN_SPOT + vehicle scavenging (once only)
		Level1Vignettes.Vignette breakdown = findVignette(seed, Level1Vignettes.Kind.HALL_BREAKDOWN_SPOT);
		int bx0 = breakdown.dx() * 64 + breakdown.minLx(), bz0 = breakdown.dz() * 64 + breakdown.minLz();
		shoot(context, game, bx0 + 2.5, STAND, bz0 + 5.6, 180, 8, "level1_poi_hall_breakdown");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			ServerPlayer player = player(s);
			BlockPos carPos = new BlockPos(breakdown.keyX(), breakdown.keyY(), breakdown.keyZ());
			BlockState car = level.getBlockState(carPos);
			check(car.is(Level1Blocks.ABANDONED_CAR) || car.is(Level1Blocks.ABANDONED_VAN), "hall breakdown vehicle missing");
			player.getInventory().clearContent();
			check(Level1PoiEvents.scavengeVehicle(level, player, carPos, false), "vehicle scavenge failed");
			check(Level1PoiEvents.isVehicleScavenged(level, carPos), "vehicle not marked scavenged");
			check(!player.getInventory().isEmpty(), "vehicle scavenge gave no loot");
			check(!Level1PoiEvents.scavengeVehicle(level, player, carPos, false), "vehicle allowed second scavenge");
		});
		server.runCommand("gamemode spectator @a");

		// 5. HALL_VENDING_BREAK_CORNER
		Level1Vignettes.Vignette hallVend = findVignette(seed, Level1Vignettes.Kind.HALL_VENDING_BREAK_CORNER);
		int hx0 = hallVend.dx() * 64 + hallVend.minLx(), hz0 = hallVend.dz() * 64 + hallVend.minLz();
		shoot(context, game, hx0 + 2.5, STAND, hz0 + 5.6, 180, 8, "level1_poi_hall_vending");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			BlockPos vendingPos = new BlockPos(hallVend.keyX(), hallVend.keyY(), hallVend.keyZ());
			check(level.getBlockState(vendingPos).is(Level1Blocks.VENDING_MACHINE), "hall vending machine missing");
			check(level.getBlockState(new BlockPos(hx0 + 4, STAND, hz0 + 2)).is(dev.noclip.backrooms.props.BackroomsProps.INDUSTRIAL_FUSE_BOX), "hall vending fuse missing");
			check(level.getBlockState(new BlockPos(hx0 + 1, STAND + 1, hz0 + 3)).is(dev.noclip.backrooms.props.BackroomsProps.PROP_CRT_TV), "hall vending CRT TV missing");
		});
	}

	private static void shootCorridorVignette(ClientGameTestContext context, TestSingleplayerContext game, Level1Vignettes.Vignette v, String name) {
		int cx = v.dx() * 64 + v.minLx() + 1;
		int cz = v.dz() * 64 + v.minLz() + 1;
		Direction open = v.openDir();
		shoot(context, game, cx + 0.5 + open.getStepX() * 2.5, STAND, cz + 0.5 + open.getStepZ() * 2.5,
				open.getOpposite().toYRot(), 8, name);
	}

	private static Level1Vignettes.Vignette findVignette(long seed, Level1Vignettes.Kind kind) {
		for (int ring = 1; ring <= 24; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					Level1Vignettes.Vignette v = Level1Vignettes.vignette(seed, dx, dz);
					if (v != null && v.kind() == kind) {
						return v;
					}
				}
			}
		}
		throw new AssertionError("no vignette " + kind + " within ring 24");
	}

	/** Rare region-scoped foreshadowing & easter-egg POIs (Batch 4) and foreshadowing door refusal check. */
	private static void easterEggs(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		server.runCommand("gamemode spectator @a");

		// 1) Partygoer / Level Fun foreshadowing door
		Level1EasterEggs.Egg party = findEasterEgg(seed, Level1EasterEggs.Kind.PARTYGOER_DOOR_EGG);
		int px = party.dx() * 64 + party.minLx(), pz = party.dz() * 64 + party.minLz();
		shoot(context, game, px + 3.5, STAND + 1.1, pz - 0.8, 0, 14, "level1_poi_egg_party");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			BlockState door = level.getBlockState(new BlockPos(party.focalX(), party.focalY(), party.focalZ()));
			check(BuiltInRegistries.BLOCK.getKey(door.getBlock()).getPath().equals("fun_door"), "fun_door missing");
			check(door.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS) == Direction.Axis.Z,
					"fun_door axis wrong: " + door);
			BlockState top = level.getBlockState(new BlockPos(party.focalX(), party.focalY() + 1, party.focalZ()));
			check(BuiltInRegistries.BLOCK.getKey(top.getBlock()).getPath().equals("fun_door_top"), "fun_door_top missing");
			check(level.getBlockState(new BlockPos(party.lootX(), party.lootY(), party.lootZ()))
					.is(dev.noclip.backrooms.props.BackroomsProps.ANOMALY_VAULT_CHEST), "party vault chest missing");
			check(level.getBlockState(new BlockPos(px + 5, STAND, pz + 3))
					.is(dev.noclip.backrooms.props.BackroomsProps.WANDERER_REMAINS), "party wanderer remains missing");
		});
		// Right-clicking the foreshadowing door triggers LevelExits refusal
		int refusalsBefore = server.computeOnServer(s -> LevelExits.refusals());
		server.runCommand("gamemode survival @a");
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f 0 15",
				px + 3.5, STAND, pz + 4.5));
		context.waitTicks(5);
		context.getInput().lookAt(0, 15);
		context.waitTicks(2);
		context.getInput().pressMouse(1);
		context.waitTicks(5);
		int refusalsAfter = server.computeOnServer(s -> LevelExits.refusals());
		check(refusalsAfter > refusalsBefore, "fun_door right-click did not increment LevelExits.refusals() (" + refusalsBefore + " -> " + refusalsAfter + ")");
		server.runCommand("gamemode spectator @a");

		// 2) Anomaly Rift Archive
		Level1EasterEggs.Egg rift = findEasterEgg(seed, Level1EasterEggs.Kind.ANOMALY_RIFT_ARCHIVE);
		int rx = rift.dx() * 64 + rift.minLx(), rz = rift.dz() * 64 + rift.minLz();
		shoot(context, game, rx + 3.5, STAND + 1.1, rz - 0.8, 0, 14, "level1_poi_egg_rift");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			check(level.getBlockState(new BlockPos(rift.focalX(), rift.focalY(), rift.focalZ()))
					.is(dev.noclip.backrooms.props.BackroomsProps.ANOMALY_ALTAR), "rift altar missing");
			check(level.getBlockState(new BlockPos(rx + 3, STAND, rz + 5))
					.is(dev.noclip.backrooms.props.BackroomsProps.CRYSTAL_VEIN_NODE), "rift crystal vein missing");
			check(level.getBlockState(new BlockPos(rift.lootX(), rift.lootY(), rift.lootZ()))
					.is(dev.noclip.backrooms.props.BackroomsProps.ANOMALY_VAULT_CHEST), "rift vault chest missing");
			check(level.getBlockState(new BlockPos(rx + 5, STAND, rz + 3))
					.is(dev.noclip.backrooms.props.BackroomsProps.INDUSTRIAL_FUSE_BOX), "rift fuse box missing");
		});

		// 3) Void Relay Post
		Level1EasterEggs.Egg relay = findEasterEgg(seed, Level1EasterEggs.Kind.VOID_RELAY_POST);
		int vx = relay.dx() * 64 + relay.minLx(), vz = relay.dz() * 64 + relay.minLz();
		shoot(context, game, vx + 3.5, STAND + 1.1, vz - 0.8, 0, 14, "level1_poi_egg_relay");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			BlockState door = level.getBlockState(new BlockPos(relay.focalX(), relay.focalY(), relay.focalZ()));
			check(BuiltInRegistries.BLOCK.getKey(door.getBlock()).getPath().equals("hub_door"), "hub_door missing");
			check(door.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS) == Direction.Axis.Z,
					"hub_door axis wrong: " + door);
			BlockState top = level.getBlockState(new BlockPos(relay.focalX(), relay.focalY() + 1, relay.focalZ()));
			check(BuiltInRegistries.BLOCK.getKey(top.getBlock()).getPath().equals("hub_door_top"), "hub_door_top missing");
			check(level.getBlockState(new BlockPos(relay.lootX(), relay.lootY(), relay.lootZ()))
					.is(dev.noclip.backrooms.props.BackroomsProps.LOCKED_ARMORY_CRATE), "relay armory crate missing");
			check(level.getBlockState(new BlockPos(vx + 1, STAND, vz + 5))
					.is(dev.noclip.backrooms.props.BackroomsProps.RELAY_DROPOFF_BOX), "relay dropoff box missing");
			check(level.getBlockState(new BlockPos(vx + 1, STAND, vz + 3))
					.is(dev.noclip.backrooms.props.BackroomsProps.RED_ANOMALY_CLUSTER), "relay red anomaly cluster missing");
		});
	}

	private static Level1EasterEggs.Egg findEasterEgg(long seed, Level1EasterEggs.Kind kind) {
		for (int ring = 1; ring <= 32; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					Level1EasterEggs.Egg e = Level1EasterEggs.egg(seed, dx, dz);
					if (e != null && e.kind() == kind) {
						return e;
					}
				}
			}
		}
		throw new AssertionError("no easter egg " + kind + " within ring 32");
	}

	/**
	 * Notes on the floor round the landing (LandingNotes): one way-on note and one rumour, each saying something with a
	 * name the game knows; a second arrival on the same spot lays no more. Photographed from above.
	 */
	private static void landingNotes(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos arrival) {
		var server = game.getServer();
		java.util.List<BlockPos> notes = server.computeOnServer(s -> {
			ServerLevel level = level1(s);
			java.util.List<BlockPos> found = new java.util.ArrayList<>();
			for (BlockPos pos : BlockPos.betweenClosed(arrival.offset(-10, -1, -10), arrival.offset(10, 1, 10))) {
				if (level.getBlockState(pos).is(Level1Blocks.LANDING_NOTE)) found.add(pos.immutable());
			}
			return found;
		});
		check(notes.size() == 2, "expected two notes round the landing, found " + notes);
		java.util.List<String> keys = server.computeOnServer(s -> {
			ServerLevel level = level1(s);
			java.util.Set<LandingNoteBlock.Kind> kinds = java.util.EnumSet.noneOf(LandingNoteBlock.Kind.class);
			java.util.List<String> out = new java.util.ArrayList<>();
			for (BlockPos pos : notes) {
				BlockState state = level.getBlockState(pos);
				kinds.add(state.getValue(LandingNoteBlock.KIND));
				var text = LandingNotes.text(seed, pos.getX(), pos.getZ(), state.getValue(LandingNoteBlock.KIND), state.getValue(LandingNoteBlock.VARIANT));
				out.add(((net.minecraft.network.chat.contents.TranslatableContents) text.getContents()).getKey());
				LandingNotes.read(level, player(s), pos, state);
			}
			check(kinds.size() == 2, "both notes are of one kind: " + kinds);
			// Coming out on the same spot again lays nothing new.
			LandingNotes.lay(level, arrival);
			int again = 0;
			for (BlockPos pos : BlockPos.betweenClosed(arrival.offset(-10, -1, -10), arrival.offset(10, 1, 10))) {
				if (level.getBlockState(pos).is(Level1Blocks.LANDING_NOTE)) again++;
			}
			check(again == 2, "a second arrival laid more notes: " + again);
			return out;
		});
		System.out.println("[level1] landing notes say " + keys);
		context.runOnClient(client -> {
			for (String key : keys) check(Language.getInstance().has(key), "no text for " + key);
			check(Language.getInstance().has(Level1Blocks.LANDING_NOTE.getDescriptionId()), "no name for the landing note");
		});
		BlockPos first = notes.getFirst();
		shoot(context, game, first.getX() + 0.5, STAND + 1.2, first.getZ() + 2.5, 180, 55, "level1_landing_note");
	}

	private static void checkBlocks(ClientGameTestContext context, TestSingleplayerContext game) {
		game.getServer().runOnServer(s -> {
			ServerLevel level = level1(s);
			for (Block block : Level1Blocks.ALL) {
				if (block.getLootTable().isEmpty() || block == Level1Blocks.SUPPLY_CRATE || block == Level1Blocks.DEBRIS_PILE || block == Level1Blocks.EYED_CRATE
						|| block == Level1Blocks.SUPPLY_LOCKER || block == Level1Blocks.TRADE_COUNTER || block == Level1Blocks.TOM_COUNTER) continue; // these hand out their contents instead
				var drops = Block.getDrops(block.defaultBlockState(), level, new BlockPos(3, 3, 3), null);
				check(dev.noclip.backrooms.core.LevelBlocks.dropsRight(block, drops), block + " drops itself although a level block, or not although furniture (core.LevelBlocks)");
			}
			check(Level1Blocks.METAL_EXIT_DOOR.defaultBlockState().getDestroySpeed(level, BlockPos.ZERO) < 0, "exit can be broken");
		});
		context.runOnClient(client -> {
			for (Block block : Level1Blocks.ALL) {
				check(Language.getInstance().has(block.getDescriptionId()), "no name for " + block);
			}
		});
	}

	/**
	 * A desk a player puts down faces them; a bed runs along the way they look with its pillow at the far end (a bedroll
	 * the same). Placed with a real right-click from each of the four sides, then the four bed turns photographed.
	 */
	private static void placeFacing(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		BlockPos at = server.computeOnServer(s -> player(s).blockPosition());
		int x0 = at.getX(), z0 = at.getZ();
		String clear = String.format(Locale.ROOT, "execute in noclip_backrooms:level_1 run fill %d %d %d %d %d %d minecraft:air", x0 - 6, STAND, z0 - 6, x0 + 6, STAND + 3, z0 + 6);
		server.runCommand(String.format(Locale.ROOT, "execute in noclip_backrooms:level_1 run fill %d %d %d %d %d %d noclip_backrooms:garage_floor",
				x0 - 6, STAND - 1, z0 - 6, x0 + 6, STAND - 1, z0 + 6));
		server.runCommand("gamemode creative @a");
		Object[][] cases = {{Level1Blocks.OFFICE_DESK, 2}, {Level1Blocks.HOSPITAL_BED, 1}, {Level1Blocks.CLINIC_BED, 1}, {Level1Blocks.COT, 1}, {Level1Blocks.BEDROLL, 0}};
		for (Object[] c : cases) {
			Block block = (Block) c[0];
			int turns = (Integer) c[1];
			String id = BuiltInRegistries.BLOCK.getKey(block).toString();
			for (int yaw = 0; yaw < 360; yaw += 90) {
				server.runCommand(clear);
				// settlers from earlier sections may wander in and stand where the block should go
				server.runCommand(String.format(Locale.ROOT, "execute in noclip_backrooms:level_1 positioned %d %d %d run kill @e[type=!minecraft:player,distance=..8]", x0, STAND, z0));
				server.runCommand("item replace entity @a weapon.mainhand with " + id);
				server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f %d 60", x0 + 0.5, STAND, z0 + 0.5, yaw));
				context.waitTicks(10);
				// the first click came right after a long teleport and hit nothing the client had drawn yet
				game.getConnection().waitForChunksRender();
				context.getInput().lookAt(yaw, 60);
				context.waitTicks(5);
				context.getInput().pressMouse(1);
				context.waitTicks(10);
				final int look = yaw;
				final String screen = context.computeOnClient(mc -> mc.gui.screen() + " client " + mc.gameMode.getPlayerMode() + " at " + mc.player.position() + " rot " + mc.player.getYRot() + "/" + mc.player.getXRot() + " hit " + (mc.hitResult == null ? null : mc.hitResult.getType() + " " + mc.hitResult.getLocation()) + " sleeping " + mc.player.isSleeping() + " vehicle " + mc.player.getVehicle() + " using " + mc.player.isUsingItem() + " level " + mc.level.dimension().identifier() + (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult b ? " client block " + mc.level.getBlockState(b.getBlockPos()) + " at " + b.getBlockPos() + " client next to it " + mc.level.getBlockState(b.getBlockPos().relative(b.getDirection())) : "") + " useKey " + mc.options.keyUse.isDown() + " focused " + mc.isWindowActive() + " grabbed " + mc.mouseHandler.isMouseGrabbed());
				server.runOnServer(s -> {
					ServerLevel level = level1(s);
					Direction expected = Direction.fromYRot(look);
					for (int i = 0; i < turns; i++) expected = expected.getClockWise();
					BlockState placed = null;
					for (BlockPos pos : BlockPos.betweenClosed(x0 - 4, STAND, z0 - 4, x0 + 4, STAND + 1, z0 + 4)) {
						if (level.getBlockState(pos).is(block)) placed = level.getBlockState(pos);
					}
					check(placed != null, id + " was not placed looking " + Direction.fromYRot(look) + ": screen " + screen + ", near " + level1(s).getEntities((net.minecraft.world.entity.Entity) null, new AABB(new BlockPos(x0, STAND, z0)).inflate(4), e -> !(e instanceof ServerPlayer)) + ", ahead on server " + level1(s).getBlockState(new BlockPos(x0, STAND, z0).relative(Direction.fromYRot(look))) + ", hand " + player(s).getMainHandItem() + ", loaded " + player(s).connection.hasClientLoaded() + ", mode " + player(s).gameMode() + ", at " + player(s).blockPosition() + " in " + player(s).level().dimension());
					check(placed.getValue(OldComputerBlock.FACING) == expected,
							id + " placed looking " + Direction.fromYRot(look) + " faces " + placed.getValue(OldComputerBlock.FACING) + ", not " + expected);
				});
			}
		}
		// Long fixtures: across the view like a wall in front of the player, except ceiling lights, which run along it.
		Object[][] axes = {{Level1Blocks.TRADE_COUNTER, false}, {Level1Blocks.TOM_COUNTER, false}, {Level1Blocks.DOOR_FRAME, false},
				{Level1Blocks.DOOR_FRAME_TOP, false}, {Level1Blocks.METAL_EXIT_DOOR, false}, {Level1Blocks.METAL_EXIT_DOOR_TOP, false},
				{Level1Blocks.BARRIER_ARM, false}, {Level1Blocks.GARAGE_LIGHT, true}, {Level1Blocks.BROKEN_GARAGE_LIGHT, true}};
		for (Object[] c : axes) {
			Block block = (Block) c[0];
			boolean along = (Boolean) c[1];
			String id = BuiltInRegistries.BLOCK.getKey(block).toString();
			for (int yaw = 0; yaw < 180; yaw += 90) {
				server.runCommand(clear);
				// settlers from earlier sections may wander in and stand where the block should go
				server.runCommand(String.format(Locale.ROOT, "execute in noclip_backrooms:level_1 positioned %d %d %d run kill @e[type=!minecraft:player,distance=..8]", x0, STAND, z0));
				server.runCommand("item replace entity @a weapon.mainhand with " + id);
				server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f %d 60", x0 + 0.5, STAND, z0 + 0.5, yaw));
				context.waitTicks(10);
				// the first click came right after a long teleport and hit nothing the client had drawn yet
				game.getConnection().waitForChunksRender();
				context.getInput().lookAt(yaw, 60);
				context.waitTicks(5);
				context.getInput().pressMouse(1);
				context.waitTicks(10);
				final int look = yaw;
				final String screen = context.computeOnClient(mc -> mc.gui.screen() + " client " + mc.gameMode.getPlayerMode() + " at " + mc.player.position() + " rot " + mc.player.getYRot() + "/" + mc.player.getXRot() + " hit " + (mc.hitResult == null ? null : mc.hitResult.getType() + " " + mc.hitResult.getLocation()) + " sleeping " + mc.player.isSleeping() + " vehicle " + mc.player.getVehicle() + " using " + mc.player.isUsingItem() + " level " + mc.level.dimension().identifier() + (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult b ? " client block " + mc.level.getBlockState(b.getBlockPos()) + " at " + b.getBlockPos() + " client next to it " + mc.level.getBlockState(b.getBlockPos().relative(b.getDirection())) : "") + " useKey " + mc.options.keyUse.isDown() + " focused " + mc.isWindowActive() + " grabbed " + mc.mouseHandler.isMouseGrabbed());
				server.runOnServer(s -> {
					ServerLevel level = level1(s);
					Direction.Axis looking = Direction.fromYRot(look).getAxis();
					Direction.Axis expected = along ? looking : (looking == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
					BlockState placed = null;
					for (BlockPos pos : BlockPos.betweenClosed(x0 - 4, STAND, z0 - 4, x0 + 4, STAND + 1, z0 + 4)) {
						if (level.getBlockState(pos).is(block)) placed = level.getBlockState(pos);
					}
					check(placed != null, id + " was not placed looking " + Direction.fromYRot(look) + ": screen " + screen + ", near " + level1(s).getEntities((net.minecraft.world.entity.Entity) null, new AABB(new BlockPos(x0, STAND, z0)).inflate(4), e -> !(e instanceof ServerPlayer)) + ", ahead on server " + level1(s).getBlockState(new BlockPos(x0, STAND, z0).relative(Direction.fromYRot(look))) + ", hand " + player(s).getMainHandItem() + ", loaded " + player(s).connection.hasClientLoaded() + ", mode " + player(s).gameMode() + ", at " + player(s).blockPosition() + " in " + player(s).level().dimension());
					check(placed.getValue(AxisPlacedBlock.AXIS) == expected,
							id + " placed looking " + Direction.fromYRot(look) + " lies along " + placed.getValue(AxisPlacedBlock.AXIS) + ", not " + expected);
				});
			}
		}
		server.runCommand(clear);
		server.runCommand("gamemode spectator @a");
		// Four hospital beds and four bedrolls, as placed looking north, east, south and west.
		String[] facings = {"east", "south", "west", "north"};
		for (int i = 0; i < 4; i++) {
			server.runCommand(String.format(Locale.ROOT, "execute in noclip_backrooms:level_1 run setblock %d %d %d noclip_backrooms:hospital_bed[facing=%s]", x0 - 3 + 2 * i, STAND, z0, facings[i]));
			server.runCommand(String.format(Locale.ROOT, "execute in noclip_backrooms:level_1 run setblock %d %d %d noclip_backrooms:bedroll[facing=%s]", x0 - 3 + 2 * i, STAND, z0 + 2,
					new String[] {"north", "east", "south", "west"}[i]));
		}
		server.runCommand(String.format(Locale.ROOT, "execute in noclip_backrooms:level_1 run setblock %d %d %d minecraft:sea_lantern", x0, STAND + 3, z0 + 1));
		shoot(context, game, x0 + 0.5, STAND + 2.6, z0 - 2.5, 0, 55, "level1_place_facing");
		server.runCommand(clear);
	}

	/** Cars, vans and the other big props collide as far as their models reach, also in the neighbouring blocks and above. */
	private static void bigProps(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		BlockPos at = server.computeOnServer(s -> player(s).blockPosition());
		int x0 = at.getX(), z0 = at.getZ();
		server.runCommand(String.format(Locale.ROOT, "execute in noclip_backrooms:level_1 run fill %d %d %d %d %d %d minecraft:air", x0 - 4, STAND, z0 - 4, x0 + 7, STAND + 3, z0 + 4));
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			BlockPos pos = new BlockPos(x0, STAND, z0);
			Block[] props = {Level1Blocks.VENDING_MACHINE, Level1Blocks.ELECTRICAL_CABINET,
					Level1Blocks.FLOODLIGHT, Level1Blocks.SITE_MACHINE};
			int probes = 0;
			for (Block block : props) {
				for (Direction facing : Direction.Plane.HORIZONTAL) {
					BlockState state = block.defaultBlockState();
					if (state.hasProperty(OldComputerBlock.FACING)) state = state.setValue(OldComputerBlock.FACING, facing);
					level.setBlock(pos, state, Block.UPDATE_CLIENTS);
					net.minecraft.world.phys.AABB b = state.getCollisionShape(level, pos).bounds();
					// Probe just inside each side of the outline that sticks out of the block, low down where every prop is solid.
					java.util.List<net.minecraft.world.phys.AABB> inside = new java.util.ArrayList<>();
					double cx = (b.minX + b.maxX) / 2, cz = (b.minZ + b.maxZ) / 2, low = Math.min(0.4, b.maxY / 2);
					if (b.maxZ > 1.05) inside.add(new net.minecraft.world.phys.AABB(cx - 0.05, low, b.maxZ - 0.1, cx + 0.05, low + 0.1, b.maxZ - 0.05));
					if (b.minZ < -0.05) inside.add(new net.minecraft.world.phys.AABB(cx - 0.05, low, b.minZ + 0.05, cx + 0.05, low + 0.1, b.minZ + 0.1));
					if (b.maxX > 1.05) inside.add(new net.minecraft.world.phys.AABB(b.maxX - 0.1, low, cz - 0.05, b.maxX - 0.05, low + 0.1, cz + 0.05));
					if (b.minX < -0.05) inside.add(new net.minecraft.world.phys.AABB(b.minX + 0.05, low, cz - 0.05, b.minX + 0.1, low + 0.1, cz + 0.05));
					if (b.maxY > 1.05) inside.add(new net.minecraft.world.phys.AABB(cx - 0.05, b.maxY - 0.1, cz - 0.05, cx + 0.05, b.maxY - 0.05, cz + 0.05));
					check(!inside.isEmpty(), block + " facing " + facing + " does not reach past its block: " + b);
					for (net.minecraft.world.phys.AABB probe : inside) {
						net.minecraft.world.phys.AABB world = probe.move(pos);
						probes++;
						check(level.getBlockCollisions(null, world).iterator().hasNext(),
								block + " facing " + facing + " lets you through at " + world + " (outline " + b + ")");
					}
				}
			}
			level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			System.out.println("[bigProps] probes " + probes);

			// Full-scale multi-block Level 1 vehicles (2x2x4 sedan & 2x2x5 van) populate solid VEHICLE_PART cells and scavenge from any part.
			for (Block vehicle : new Block[]{Level1Blocks.ABANDONED_CAR, Level1Blocks.ABANDONED_VAN}) {
				BlockPos vPos = (vehicle == Level1Blocks.ABANDONED_VAN) ? pos.east(4) : pos;
				Level1VehicleBlock vb = (Level1VehicleBlock) vehicle;
				BlockState mState = vb.defaultBlockState().setValue(Level1VehicleBlock.FACING, Direction.NORTH);
				level.setBlock(vPos, mState, Block.UPDATE_ALL);
				vb.ensureParts(level, vPos, mState);
				int[] rear = Level1VehicleBlock.rotatedOffset(Direction.NORTH, 1, vb.kind().maxZ);
				BlockPos rearPart = vPos.offset(rear[0], 0, rear[1]);
				check(level.getBlockState(rearPart).is(Level1Blocks.VEHICLE_PART), vehicle + " missing rear passenger VEHICLE_PART at " + rearPart);
				check(Level1VehiclePartBlock.masterPos(rearPart, level.getBlockState(rearPart)).equals(vPos), "VEHICLE_PART masterPos mismatch");
				check(level.getBlockCollisions(null, new AABB(rearPart)).iterator().hasNext(), vehicle + " part has no collision");
				check(Level1PoiEvents.scavengeVehicle(level, player(s), vPos, false), vehicle + " scavenge failed");
				check(Level1PoiEvents.isVehicleScavenged(level, vPos), vehicle + " did not mark scavenged");
				vb.breakWholeStructure(level, vPos, mState, null, vPos);
				check(level.getBlockState(rearPart).isAir(), vehicle + " parts were not cleaned up");
			}
		});
		// Spawn both full-scale vehicles side-by-side and screenshot them.
		server.runCommand(String.format(Locale.ROOT, "execute in noclip_backrooms:level_1 run fill %d %d %d %d %d %d minecraft:air", x0 - 6, STAND, z0 - 6, x0 + 8, STAND + 3, z0 + 6));
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			BlockPos carPos = new BlockPos(x0 - 2, STAND, z0);
			BlockState car = Level1Blocks.ABANDONED_CAR.defaultBlockState().setValue(Level1VehicleBlock.FACING, Direction.NORTH);
			level.setBlock(carPos, car, Block.UPDATE_ALL);
			((Level1VehicleBlock) Level1Blocks.ABANDONED_CAR).ensureParts(level, carPos, car);
			BlockPos vanPos = new BlockPos(x0 + 2, STAND, z0);
			BlockState van = Level1Blocks.ABANDONED_VAN.defaultBlockState().setValue(Level1VehicleBlock.FACING, Direction.NORTH);
			level.setBlock(vanPos, van, Block.UPDATE_ALL);
			((Level1VehicleBlock) Level1Blocks.ABANDONED_VAN).ensureParts(level, vanPos, van);
		});
		shoot(context, game, x0 + 0.5, STAND + 2.0, z0 - 4.8, 0, 18, "level1_fullscale_vehicles");
		server.runCommand(String.format(Locale.ROOT, "execute in noclip_backrooms:level_1 run fill %d %d %d %d %d %d minecraft:air", x0 - 6, STAND, z0 - 6, x0 + 8, STAND + 3, z0 + 6));
	}

	/** The Garden's grass, fern and three flowers in a row on moss under a lamp, close up. */
	private static void gardenPlants(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runCommand("gamemode spectator @a");
		BlockPos at = server.computeOnServer(s -> player(s).blockPosition());
		int x0 = at.getX(), z0 = at.getZ();
		String in = "execute in noclip_backrooms:level_1 run ";
		server.runCommand(in + String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:air", x0 - 4, STAND, z0 - 4, x0 + 4, STAND + 3, z0 + 4));
		server.runCommand(in + String.format(Locale.ROOT, "fill %d %d %d %d %d %d noclip_backrooms:garden_moss", x0 - 4, STAND - 1, z0 - 1, x0 + 4, STAND - 1, z0 + 3));
		String[] plants = {"garden_grass", "garden_fern", "garden_flower_blue", "garden_flower_red", "garden_flower_yellow"};
		for (int i = 0; i < plants.length; i++) {
			server.runCommand(in + String.format(Locale.ROOT, "setblock %d %d %d noclip_backrooms:%s", x0 - 2 + i, STAND, z0 + 1, plants[i]));
		}
		server.runCommand(in + String.format(Locale.ROOT, "setblock %d %d %d minecraft:sea_lantern", x0, STAND + 3, z0 - 1));
		shoot(context, game, x0 + 0.5, STAND + 0.3, z0 - 2.2, 0, 12, "level1_garden_plants");
	}

	/** The nearest exit door, from both of its sides, then out with a right-click. */
	private static void leaveThroughDoor(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		int[] district = nearestDistrict(seed, Kind.CORRIDORS);
		Level1Layout.Door door = Level1Layout.door(seed, district[0], district[1]);
		shoot(context, game, door.x() + 3.5, STAND, door.z() + 0.5, 90, 0, "level1_exit_door");
		server.runOnServer(s -> {
			ServerLevel level = level1(s);
			BlockPos bottom = new BlockPos(door.x(), STAND, door.z());
			check(level.getBlockState(bottom).is(Level1Blocks.METAL_EXIT_DOOR), "no door at " + door);
			check(level.getBlockState(bottom.above()).is(Level1Blocks.METAL_EXIT_DOOR_TOP), "no door top at " + door);
			check(BuiltInRegistries.BLOCK.getKey(level.getBlockState(bottom.above(2)).getBlock()).getPath().equals("exit_sign"), "no sign over " + door);
		});

		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.1f %d %.1f 90 0",
				door.x() + 1.5, STAND, door.z() + 0.5));
		server.runCommand("gamemode survival @a");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:cobblestone 5");
		context.waitTicks(10);
		context.getInput().lookAt(90, 20);
		context.waitTicks(3);
		context.getInput().pressMouse(1);
		// A pickup point (core.trip.Extraction): the pickup comes at once here and takes the player to the institute.
		server.waitFor(s -> dev.noclip.backrooms.core.trip.Extraction.running(player(s)), 40);
		server.runCommand("execute as @a run backrooms extract now");
		server.waitFor(s -> player(s).level().dimension() == dev.noclip.backrooms.core.Home.FRONTROOMS, 200);
		context.waitTicks(40);
		context.runOnClient(client -> client.gui.setScreen(null));
		server.runOnServer(s -> {
			ServerPlayer player = player(s);
			check(player.level().dimension() == dev.noclip.backrooms.core.Home.FRONTROOMS, "bounced back");
			check(!player.isInWall(), "arrived inside a block");
			check(player.getInventory().getItem(0).getCount() == 5, "held item used or lost");
		});
	}

	private static int litNear(MinecraftServer server) {
		ServerPlayer player = player(server);
		ServerLevel level = player.level();
		int lit = 0;
		for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-24, 0, -24), player.blockPosition().offset(24, 5, 24))) {
			BlockState state = level.getBlockState(pos);
			if (state.getBlock() instanceof Level1LampBlock && state.getValue(Level1LampBlock.LIT)) lit++;
		}
		return lit;
	}

	private static int[] nearestDistrict(long seed, Kind kind) {
		for (int ring = 0; ring < 10; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) == ring && Level1Layout.kind(seed, dx, dz) == kind) return new int[] {dx, dz};
				}
			}
		}
		throw new AssertionError("no " + kind + " district near the origin");
	}

	/** The first block of a tile type in a district, scanning from (x, z). */
	private static BlockPos find(long seed, int x, int z, Tile tile) {
		int x0 = Math.floorDiv(x, 64) * 64, z0 = Math.floorDiv(z, 64) * 64;
		for (int i = 0; i < 64 * 64; i++) {
			int bx = x0 + Math.floorMod(x - x0 + i % 64, 64), bz = z0 + Math.floorMod(z - z0 + i / 64, 64);
			if (Level1Layout.tile(seed, bx, bz) == tile) return new BlockPos(bx, STAND, bz);
		}
		return null;
	}

	private static void checkGenerated(ServerLevel level, long seed, BlockPos around) {
		int[] ys = {0, 31, 32, 33, 35, 36, 37, 38, 39};
		for (int x = around.getX() - 24; x < around.getX() + 24; x++) {
			for (int z = around.getZ() - 24; z < around.getZ() + 24; z++) {
				for (int y : ys) {
					BlockPos pos = new BlockPos(x, y, z);
					BlockState actual = level.getBlockState(pos);
					BlockState expected = Level1ChunkGenerator.blockAt(seed, x, y, z);
					if (actual.is(Level1Blocks.VEHICLE_PART) && expected.isAir()) continue;
					// The notes laid by the landing (LandingNotes) come after generation, on open floor.
					if (actual.is(Level1Blocks.LANDING_NOTE) && expected.isAir()) continue;
					check(dev.noclip.backrooms.AfterBeds.differs(expected, actual) || actual.is(expected.getBlock()), "world differs from generator at " + x + ", " + y + ", " + z);
				}
			}
		}
	}

	private static void shoot(ClientGameTestContext context, TestSingleplayerContext game, double x, double y, double z, float yaw, float pitch, String name) {
		game.getServer().runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_1 run tp @s %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(25);
		game.getConnection().waitForChunksRender();
		context.runOnClient(client -> client.gui.toastManager().clear());
		context.waitTick();
		context.takeScreenshot(name);
	}

	private static ServerLevel level1(MinecraftServer server) {
		return Level1.open(server);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	/** The plan seed of the Level 1 open now: left empty for a few seconds (the stairs to Level 0), it comes back as a new one. */
	private static long seed(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server) {
		return server.computeOnServer(s -> Level1ChunkGenerator.planSeed(level1(s).getChunkSource().randomState()));
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
