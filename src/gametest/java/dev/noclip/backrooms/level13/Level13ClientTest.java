package dev.noclip.backrooms.level13;

import dev.noclip.backrooms.AfterBeds;
import dev.noclip.backrooms.TestFilter;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.economy.Economy;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.headquarters.OutpostDoors;
import dev.noclip.backrooms.level13.Level13Plan.AptLayout;
import dev.noclip.backrooms.level13.Level13Plan.Band;
import dev.noclip.backrooms.level13.Level13Plan.Damage;
import dev.noclip.backrooms.level13.Level13Plan.LifeStage;
import dev.noclip.backrooms.level13.Level13Plan.PublicSpace;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;

/**
 * Level 13 client gametest (docs/5-樓層/019b-Level13-溫水煮青蛙.md):
 * verifies dual entry landings (290F from Level 12, 277F from other levels), world-vs-generator
 * parity, all three bands (290F, 277F, 283F, MID 140F, GROUND 1F), B06 7 reference scenes, and
 * automatic dynamic dimension cleanup after all players leave. Sections: {@code core}, {@code scenes}.
 */
public final class Level13ClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runOnServer(s -> {
				if (!LevelExits.isOpen("13")) throw new IllegalStateException("Exit key 13 is not open");
				player(s).setInvulnerable(true);
				player(s).setGameMode(GameType.CREATIVE);
			});

			// 1. Enter from Level 12 -> must land on 290F (story 15)
			go(context, game, "12", s -> dev.noclip.backrooms.core.BackroomsDimensions.is(player(s).level(), "12"));
			go(context, game, "13", s -> Level13.is(player(s).level()));
			server.runOnServer(s -> expectLanding(s, Band.HIGH, Level13Plan.STORIES - 1, "290F"));
			if (TestFilter.section("core")) shoot(context, game, "l13_b02_290f_arrival");

			// 2. Leave to Level 0 then re-enter 13 -> must land on 277F (story 2)
			go(context, game, "0", s -> dev.noclip.backrooms.core.BackroomsDimensions.is(player(s).level(), "0"));
			server.waitFor(s -> Level13.active(s) == null, 600);
			go(context, game, "13", s -> Level13.is(player(s).level()));
			server.runOnServer(s -> {
				int story277 = Level13Plan.storyForFloor(Band.HIGH, 277);
				expectLanding(s, Band.HIGH, story277, "277F");
				expectParity(s, 0, Level13Plan.floorY(story277), 0);
			});
			if (TestFilter.section("core")) {
				shoot(context, game, "l13_b02_277f_corridor");

				// 3. Visit 283F B.N.T.G. apartment interior, MID disaster band, and GROUND 1F
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel level = (ServerLevel) p.level();
					int y283 = Level13Plan.floorY(Level13Plan.storyForFloor(Band.HIGH, 283)) + 1;
					p.teleportTo(level, 15.5, y283, 6.5, Set.of(), -45.0F, 8.0F, true);
				});
				shoot(context, game, "l13_b02_283f_bntg");

				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel level = (ServerLevel) p.level();
					Level13Travel.teleportToStory(p, level, Band.MID, 4);
				});
				shoot(context, game, "l13_b02_mid_disaster");

				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel level = (ServerLevel) p.level();
					Level13Travel.teleportToStory(p, level, Band.GROUND, 0);
				});
				shoot(context, game, "l13_b02_1f_ground");
			}

			// 4. B06: shoot the 7 Wikidot reference recreation scenes (S00..S06)
			if (TestFilter.section("scenes")) scenes(context, game);

			// 5. B07–B09: apathy & fridge restock, elevator & exits, 283F B.N.T.G. outpost + 277F Michael room
			if (TestFilter.section("mechanics")) mechanics(context, game);

			// 6. B10: 6 photography landmarks & 10 micro-events
			if (TestFilter.section("events")) events(context, game);

			// 7. Upgrade Phase 1: liberated 15 props + doors + real bathroom & staple furniture in regular floors
			if (TestFilter.section("upgrade_p1")) upgradeP1(context, game);

			// 8. Upgrade Phase 2: 4 apartment layouts x 3 life stages & live parity + 1080p verification
			if (TestFilter.section("upgrade_p2")) upgradeP2(context, game);

			// 9. Upgrade Phase 3: corridor plaques/panels, 4 public spaces x 2 variants, clustered 2022 disaster layer
			if (TestFilter.section("upgrade_p3")) upgradeP3(context, game);

			// 10. Upgrade Phase 4: 283F outpost extensions, living residents, closed-door knock, high-apathy footnotes 3 & 4
			if (TestFilter.section("upgrade_p4")) upgradeP4(context, game);

			// 5. Leave Level 13 and verify dynamic dimension auto-cleanup
			server.runOnServer(s -> LevelExits.fallInto(player(s), "0"));
			server.waitFor(s -> Level13.active(s) == null, 600);
		}
	}

	private static void scenes(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runOnServer(Level13ClientTest::verifySceneOverrides);
		String only = System.getenv("NOCLIP_SCENE");
		server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
		context.runOnClient(c -> {
			if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
		});
		try {
			for (Level13Scenes.Scene scene : Level13Scenes.all()) {
				if (only != null && !only.isBlank()
						&& !java.util.Arrays.asList(only.toUpperCase(Locale.ROOT).split(",")).contains(scene.id())) {
					continue;
				}
				context.runOnClient(c -> {
					c.options.fov().set(Math.round(scene.fov()));
					c.options.broadcastOptions();
				});
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel level = (ServerLevel) p.level();
					p.teleportTo(level, scene.camX(), scene.camY() - p.getEyeHeight(), scene.camZ(),
							Set.of(), scene.yaw(), scene.pitch(), true);
				});
				int cx = ((int) Math.floor(scene.camX())) >> 4;
				int cz = ((int) Math.floor(scene.camZ())) >> 4;
				context.waitFor(c -> c.level != null && c.player != null
						&& !(c.level.getChunk(cx, cz) instanceof net.minecraft.world.level.chunk.EmptyLevelChunk)
						&& !(c.level.getChunk(cx, cz + 1) instanceof net.minecraft.world.level.chunk.EmptyLevelChunk), 400);
				game.getConnection().waitForChunksRender();
				context.waitTicks(20);
				context.takeScreenshot("l13_scene_" + scene.id().toLowerCase(Locale.ROOT) + "_play");
			}
		} finally {
			context.runOnClient(c -> {
				c.options.fov().set(70);
				c.options.broadcastOptions();
				if (c.gui.hud.isHidden()) c.gui.hud.toggle();
			});
			server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
		}
	}

	private static void mechanics(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();

		// B07: Open stocked S05 fridge -> extract snack + mark unstocked -> move away -> unobserved restock restores STOCKED
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			BlockPos fridgePos = new BlockPos(8, Level13Outpost.Y_283 + 1, 9);
			p.teleportTo(level, 9.5, Level13Outpost.Y_283 + 1.0, 10.5, Set.of(), 135.0F, 0.0F, true);
			level.getChunk(fridgePos);
			var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(fridgePos),
					net.minecraft.core.Direction.EAST, fridgePos, false);
			level.getBlockState(fridgePos).useWithoutItem(level, p, hit);
			if (level.getBlockState(fridgePos).getValue(Level13FridgeBlock.STOCKED)) {
				throw new IllegalStateException("S05 fridge did not mark unstocked after taking snack");
			}
			boolean hasSnack = p.getInventory().contains(st -> st.is(Level13Items.MICROWAVE_MEAL)
					|| st.is(Level13Items.RETRO_COLA) || st.is(Level13Items.MINI_ORANGE_JUICE));
			if (!hasSnack) {
				throw new IllegalStateException("Player did not receive a fridge snack");
			}
			// Walk >12 blocks away and verify unobserved restock restores STOCKED
			p.teleportTo(level, 25.5, Level13Outpost.Y_283 + 1.0, 1.5, Set.of(), 0.0F, 0.0F, true);
			Level13Apathy.scheduleFridgeRestock(level, fridgePos, level.getGameTime() - 1L);
			Level13Apathy.processRestocks(level);
			if (!level.getBlockState(fridgePos).getValue(Level13FridgeBlock.STOCKED)) {
				throw new IllegalStateException("Unobserved fridge failed to restock");
			}

			// Test non-lethal max apathy vanish penalty (-35 sanity, reset apathy=40, safe wake spot)
			PlayerRpg.set(p, PlayerRpg.get(p).addSanity(100.0F));
			float beforeSanity = PlayerRpg.get(p).sanity();
			Level13Apathy.set(p, 100.0);
			Level13Apathy.triggerVanish(p);
			float afterSanity = PlayerRpg.get(p).sanity();
			if (beforeSanity - afterSanity < 20.0F || Math.abs(Level13Apathy.get(p) - 40.0) > 0.1) {
				throw new IllegalStateException("Vanish penalty mismatch: sanity " + beforeSanity + " -> " + afterSanity
						+ ", apathy=" + Level13Apathy.get(p));
			}
			if (level.getBlockState(p.blockPosition()).blocksMotion() || level.getBlockState(p.blockPosition().above()).blocksMotion()) {
				throw new IllegalStateException("Vanish destination obstructed at " + p.blockPosition());
			}
		});

		// B08: Working elevator 277F -> 283F + closed exit refusal + open Level 11 express door
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			int y277 = Level13Outpost.Y_277;
			p.teleportTo(level, 9.5, y277 + 1.0, 2.5, Set.of(), 0.0F, 0.0F, true);
			Level13Elevator.use(p, level, new BlockPos(9, y277 + 1, 3));
			int arrivedFloor = Level13Plan.floorNumber(p.getBlockX(), p.getBlockY());
			if (arrivedFloor != 283) {
				throw new IllegalStateException("Expected 277F elevator to arrive at 283F, got " + arrivedFloor + "F");
			}
			// Natural chessboard at (-10, y277+1, 8) -> Level 157 (unimplemented -> refuses cleanly)
			LevelExits.use(p, "157");
			if (!Level13.is(p.level())) {
				throw new IllegalStateException("Unimplemented exit 157 unexpectedly left Level 13");
			}
		});

		// B09: 283F B.N.T.G. Outpost + HQ door + staff + rehab loan settlement + 1080p verification shots
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			p.teleportTo(level, 29.0, Level13Outpost.Y_283 + 1.0, 4.5, Set.of(), -28.0F, 8.0F, true);
			level.getChunk(Level13Outpost.HQ_DOOR_POS);
			if (!level.getBlockState(Level13Outpost.HQ_DOOR_POS).is(OutpostDoors.DOOR)) {
				throw new IllegalStateException("Expected B.N.T.G. OutpostDoorBlock at " + Level13Outpost.HQ_DOOR_POS
						+ ", got " + level.getBlockState(Level13Outpost.HQ_DOOR_POS));
			}
			Level13Residents.ensureOutpostPopulated(level);
			var staff = Level13Residents.outpostPeople(level);
			if (staff.size() < 4) {
				throw new IllegalStateException("Expected 4 B.N.T.G. outpost staff, found " + staff.size());
			}
			// Test rehab loan then repay with 3 coins
			Level13Apathy.set(p, 75.0);
			Level13Residents.handleRehab(level, p); // loan
			if (Math.abs(Level13Apathy.get(p) - 15.0) > 0.1) {
				throw new IllegalStateException("Expected loan rehab apathy=15, got " + Level13Apathy.get(p));
			}
			Economy.giveCoins(p, 3);
			Level13Residents.handleRehab(level, p); // repay loan
			if (Level13Apathy.get(p) > 0.1) {
				throw new IllegalStateException("Expected settled rehab apathy=0, got " + Level13Apathy.get(p));
			}
		});
		shoot(context, game, "l13_b09_bntg_outpost");

		// Visit 277F Michael Corvette interview room & shoot visual check
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			p.teleportTo(level, 4.5, Level13Outpost.Y_277 + 1.0, -13.5, Set.of(), -52.0F, 8.0F, true);
		});
		shoot(context, game, "l13_b09_michael_277f");

		// Finally test 283F Express Door -> Level 11 and return to Level 13
		go(context, game, "11", s -> dev.noclip.backrooms.core.BackroomsDimensions.is(player(s).level(), "11"));
		go(context, game, "13", s -> Level13.is(player(s).level()));
	}

	private static void events(ClientGameTestContext context, TestSingleplayerContext game) {
		game.getServer().runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			for (Level13Events.Landmark lm : Level13Events.LANDMARKS) {
				var eye = lm.pos().add(-2.5, 0.0, -2.5);
				var look = lm.pos().subtract(eye).normalize();
				var spot = Level13Events.sceneSpot(level, p, eye, look);
				if (spot == null || !spot.id().equals(lm.id()) || spot.value() <= 0) {
					throw new IllegalStateException("Landmark spot check failed for " + lm.id() + ": " + spot);
				}
			}
			for (Level13Events.MicroEvent ev : Level13Events.MicroEvent.values()) {
				Level13Events.triggerMicroEvent(p, level, ev);
			}
		});
	}

	private static void upgradeP1(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		int y277 = Level13Plan.floorY(Level13Plan.storyForFloor(Band.HIGH, 277));
		// Teleport into 277F Cell (1, 0) so its chunks load before parity & world block assertions
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			p.teleportTo(level, 38.0, y277 + 1.0, 11.5, Set.of(), 0.0F, 0.0F, true);
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(10);

		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			long seed = Level13ChunkGenerator.planSeed(level.getChunkSource().randomState());
			expectParity(s, 24, y277, 0);

			// Regular apartment doors in 277F Cell (1, 0) must be DOOR_WHITE and must NOT trigger exits
			int[][] regularDoors = {{27, 11}, {29, 16}, {33, 16}, {40, 3}, {39, 14}, {44, 14}};
			for (int[] d : regularDoors) {
				BlockPos dp = new BlockPos(d[0], y277 + 1, d[1]);
				if (!level.getBlockState(dp).is(Level13Blocks.DOOR_WHITE)) {
					throw new IllegalStateException("Expected DOOR_WHITE at regular doorway " + dp + ", got " + level.getBlockState(dp));
				}
				if (Level13Exits.doorExitKey(seed, dp.getX(), dp.getY(), dp.getZ()) != null) {
					throw new IllegalStateException("Regular apartment door misrouted to exit at " + dp);
				}
			}

			// Regular East Apartment in 277F Cell (1, 0) must contain liberated + Phase 1 blocks and zero bathroom kitchenette
			expectWorldBlock(level, 25, y277 + 3, 15, Level13Blocks.SMOKE_DETECTOR, "corridor smoke detector");
			expectWorldBlock(level, 33, y277 + 3, 2, Level13Blocks.EXIT_SIGN_RED, "elevator exit sign");
			expectWorldBlock(level, 26, y277 + 3, 9, Level13Blocks.CROWN_MOLDING, "corridor crown molding");
			expectWorldBlock(level, 39, y277 + 1, 6, Level13Blocks.TV, "east apt TV");
			expectWorldBlock(level, 44, y277 + 2, 4, Level13Blocks.WALL_CABINET_WHITE, "east apt upper cabinet");
			expectWorldBlock(level, 43, y277 + 1, 4, Level13Blocks.MICROWAVE, "east apt microwave");
			expectWorldBlock(level, 46, y277 + 1, 9, Level13Blocks.BOOKSHELF, "east apt bookshelf");
			expectWorldBlock(level, 46, y277 + 1, 11, Level13Blocks.RADIATOR, "east apt radiator");
			expectWorldBlock(level, 41, y277 + 1, 17, Level13Blocks.WARDROBE_LOWER, "east bedroom wardrobe lower");
			expectWorldBlock(level, 41, y277 + 2, 17, Level13Blocks.WARDROBE_UPPER, "east bedroom wardrobe upper");
			expectWorldBlock(level, 46, y277 + 1, 17, Level13Blocks.BATH_VANITY, "east bathroom vanity");
			expectWorldBlock(level, 46, y277 + 2, 18, Level13Blocks.TOWEL_RACK, "east bathroom towel rack");
			expectWorldBlock(level, 46, y277 + 1, 19, Level13Blocks.TOILET, "east bathroom toilet");
			expectWorldBlock(level, 46, y277 + 1, 22, Level13Blocks.BATHTUB, "east bathroom bathtub");
			for (int bx = 43; bx <= 46; bx++) {
				for (int bz = 15; bz <= 22; bz++) {
					if (level.getBlockState(new BlockPos(bx, y277 + 1, bz)).is(Level13Blocks.KITCHENETTE)) {
						throw new IllegalStateException("Kitchenette found in regular bathroom at (" + bx + "," + bz + ")");
					}
				}
			}
		});

		server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
		context.runOnClient(c -> {
			if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
		});
		try {
			shootView(context, game, 25.3, y277 + 2.25, 3.5, -18.0F, 5.0F, "l13_p1_corridor_doors");
			shootView(context, game, 37.5, y277 + 2.35, 11.5, -137.0F, 8.0F, "l13_p1_living_kitchen");
			shootView(context, game, 38.0, y277 + 2.30, 15.8, -28.0F, 8.0F, "l13_p1_bedroom");
			shootView(context, game, 43.3, y277 + 2.35, 16.0, -40.0F, 12.0F, "l13_p1_bathroom");
		} finally {
			context.runOnClient(c -> {
				if (c.gui.hud.isHidden()) c.gui.hud.toggle();
			});
			server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
		}
	}

	private static void expectWorldBlock(ServerLevel level, int x, int y, int z, Block want, String label) {
		var got = level.getBlockState(new BlockPos(x, y, z));
		if (!got.is(want)) {
			throw new IllegalStateException("Expected " + want + " for " + label + " at (" + x + "," + y + "," + z + "), got " + got);
		}
	}

	private static void shootView(ClientGameTestContext context, TestSingleplayerContext game,
			double x, double eyeY, double z, float yaw, float pitch, String name) {
		game.getServer().runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo((ServerLevel) p.level(), x, eyeY - p.getEyeHeight(), z, Set.of(), yaw, pitch, true);
		});
		int cx = ((int) Math.floor(x)) >> 4;
		int cz = ((int) Math.floor(z)) >> 4;
		context.waitFor(c -> c.level != null && c.player != null
				&& !(c.level.getChunk(cx, cz) instanceof net.minecraft.world.level.chunk.EmptyLevelChunk), 400);
		game.getConnection().waitForChunksRender();
		context.waitTicks(15);
		context.takeScreenshot(name);
	}

	private static void upgradeP2(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		int[] targetFoyer = new int[3];
		int[] targetStudio = new int[3];
		int[] targetWide = new int[3];
		int[] targetVanished = new int[3];

		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			long seed = Level13ChunkGenerator.planSeed(level.getChunkSource().randomState());
			boolean foundFoyer = false, foundStudio = false, foundWide = false, foundVanished = false;
			for (int story = 0; story <= 6; story++) {
				for (int cx = 1; cx <= 12; cx++) {
					for (int cz = 0; cz <= 8; cz++) {
						if (story == 2 && cx == 1 && cz == 0) continue; // skip P1 pinned cell
						if (Level13Plan.cellDamage(seed, cx, cz, story) != Damage.INTACT) continue;
						if (Level13Plan.publicSpace(seed, cx, cz, story, true) != PublicSpace.NONE) continue;
						AptLayout lay = Level13Plan.apartmentLayout(seed, cx, cz, story, true);
						LifeStage stg = Level13Plan.lifeStage(seed, cx, cz, story, true);
						if (!foundFoyer && lay == AptLayout.FOYER_CLOSET) {
							foundFoyer = true;
							targetFoyer[0] = cx;
							targetFoyer[1] = cz;
							targetFoyer[2] = story;
						}
						if (!foundStudio && lay == AptLayout.CRAMPED_STUDIO) {
							foundStudio = true;
							targetStudio[0] = cx;
							targetStudio[1] = cz;
							targetStudio[2] = story;
						}
						if (!foundWide && lay == AptLayout.WIDE_SUITE) {
							foundWide = true;
							targetWide[0] = cx;
							targetWide[1] = cz;
							targetWide[2] = story;
						}
						if (!foundVanished && stg == LifeStage.DECADE_VANISHED) {
							foundVanished = true;
							targetVanished[0] = cx;
							targetVanished[1] = cz;
							targetVanished[2] = story;
						}
					}
				}
			}
			if (!foundFoyer || !foundStudio || !foundWide || !foundVanished) {
				throw new IllegalStateException("Failed to locate all Phase 2 east apt sample cells: foyer=" + foundFoyer
						+ " studio=" + foundStudio + " wide=" + foundWide + " vanished=" + foundVanished);
			}
		});

		server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
		context.runOnClient(c -> {
			if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
		});
		try {
			verifyAndShootP2(context, game, targetFoyer, 14.2, 8.5, -52.0F, 12.0F, "l13_p2_foyer_closet");
			verifyAndShootP2(context, game, targetStudio, 14.0, 21.0, -148.0F, 8.0F, "l13_p2_cramped_studio");
			verifyAndShootP2(context, game, targetWide, 13.8, 17.5, 165.0F, 10.0F, "l13_p2_wide_suite");
			verifyAndShootP2(context, game, targetVanished, 17.5, 11.5, -135.0F, 10.0F, "l13_p2_decade_vanished");
		} finally {
			context.runOnClient(c -> {
				if (c.gui.hud.isHidden()) c.gui.hud.toggle();
			});
			server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
		}
	}

	private static void verifyAndShootP2(ClientGameTestContext context, TestSingleplayerContext game,
			int[] cell, double localX, double localZ, float yaw, float pitch, String shotName) {
		int x0 = cell[0] * Level13Plan.CELL;
		int z0 = cell[1] * Level13Plan.CELL;
		int baseY = Level13Plan.floorY(cell[2]);
		shootView(context, game, x0 + localX, baseY + 2.35, z0 + localZ, yaw, pitch, shotName);
		game.getServer().runOnServer(s -> expectParity(s, x0, baseY, z0));
	}

	private static void upgradeP3(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		int[] targetLaundry = new int[4];
		int[] targetIce = new int[4];
		int[] targetJanitor = new int[4];
		int[] targetMailbox = new int[4];
		int[] targetDisaster = new int[3];

		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			long seed = Level13ChunkGenerator.planSeed(level.getChunkSource().randomState());
			boolean foundL = false, foundI = false, foundJ = false, foundM = false, foundD = false;
			for (int story = 0; story <= 10; story++) {
				for (int cx = 1; cx <= 20; cx++) {
					for (int cz = 0; cz <= 10; cz++) {
						if (Level13Plan.cellDamage(seed, cx, cz, story) != Damage.INTACT) continue;
						PublicSpace pub = Level13Plan.publicSpace(seed, cx, cz, story, true);
						if (pub == PublicSpace.NONE) continue;
						int var = Level13Plan.publicVariant(seed, cx, cz, story, true);
						if (!foundL && pub == PublicSpace.LAUNDRY_ROOM) {
							foundL = true; targetLaundry[0] = cx; targetLaundry[1] = cz; targetLaundry[2] = story; targetLaundry[3] = var;
						}
						if (!foundI && pub == PublicSpace.ICE_VENDING_ALCOVE) {
							foundI = true; targetIce[0] = cx; targetIce[1] = cz; targetIce[2] = story; targetIce[3] = var;
						}
						if (!foundJ && pub == PublicSpace.JANITOR_CLOSET) {
							foundJ = true; targetJanitor[0] = cx; targetJanitor[1] = cz; targetJanitor[2] = story; targetJanitor[3] = var;
						}
						if (!foundM && pub == PublicSpace.MAILBOX_LOBBY) {
							foundM = true; targetMailbox[0] = cx; targetMailbox[1] = cz; targetMailbox[2] = story; targetMailbox[3] = var;
						}
					}
				}
			}
			int midAnchor = Band.MID.anchorX() / Level13Plan.CELL;
			for (int story = 2; story <= 8 && !foundD; story++) {
				for (int cx = midAnchor - 6; cx <= midAnchor + 6 && !foundD; cx++) {
					for (int cz = -5; cz <= 5 && !foundD; cz++) {
						if (Level13Plan.cellDamage(seed, cx, cz, story) == Damage.DESTROYED
								&& Level13Plan.publicSpace(seed, cx, cz, story, false) == PublicSpace.NONE) {
							foundD = true; targetDisaster[0] = cx; targetDisaster[1] = cz; targetDisaster[2] = story;
						}
					}
				}
			}
			if (!foundL || !foundI || !foundJ || !foundM || !foundD) {
				throw new IllegalStateException("Missing Phase 3 sample targets: L=" + foundL + " I=" + foundI
						+ " J=" + foundJ + " M=" + foundM + " D=" + foundD);
			}

			// Live functional checks on Vending Machine daily cap and Registry Ledger
			ServerPlayer sp = player(s);
			sp.getInventory().clearContent();
			BlockPos vendPos = new BlockPos(targetIce[0] * Level13Plan.CELL + (targetIce[3] == 0 ? 16 : 16),
					Level13Plan.floorY(targetIce[2]) + 1, targetIce[1] * Level13Plan.CELL + 8);
			for (int i = 0; i < Level13VendingBlock.DAILY_CAP; i++) {
				if (!Level13VendingBlock.interact(level, vendPos, sp)) {
					throw new IllegalStateException("Vending machine failed before daily cap at hit " + i);
				}
			}
			if (Level13VendingBlock.interact(level, vendPos, sp)) {
				throw new IllegalStateException("Vending machine exceeded DAILY_CAP!");
			}
			BlockPos ledgerPos = new BlockPos(targetJanitor[0] * Level13Plan.CELL + (targetJanitor[3] == 0 ? 18 : 14),
					Level13Plan.floorY(targetJanitor[2]) + 2, targetJanitor[1] * Level13Plan.CELL + (targetJanitor[3] == 0 ? 8 : 9));
			for (int i = 0; i <= Level13LedgerBlock.ENTRY_COUNT; i++) {
				int idx = Level13LedgerBlock.readNext(level, ledgerPos, sp);
				if (idx != (i % Level13LedgerBlock.ENTRY_COUNT)) {
					throw new IllegalStateException("Expected ledger index " + (i % Level13LedgerBlock.ENTRY_COUNT) + ", got " + idx);
				}
			}
		});

		server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
		context.runOnClient(c -> {
			if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
		});
		try {
			if (targetLaundry[3] == 0) {
				verifyAndShootP2(context, game, targetLaundry, 15.5, 13.0, -135.0F, 12.0F, "l13_p3_laundry_room");
			} else {
				verifyAndShootP2(context, game, targetLaundry, 17.0, 15.5, 0.0F, 12.0F, "l13_p3_laundry_room");
			}
			verifyAndShootP2(context, game, targetIce, 16.5, 1.5, 0.0F, 8.0F, "l13_p3_ice_vending");
			if (targetJanitor[3] == 0) {
				verifyAndShootP2(context, game, targetJanitor, 16.0, 5.5, -35.0F, 14.0F, "l13_p3_janitor_closet");
			} else {
				verifyAndShootP2(context, game, targetJanitor, 17.0, 7.0, 55.0F, 14.0F, "l13_p3_janitor_closet");
			}
			verifyAndShootP2(context, game, targetMailbox, 15.5, 12.5, -142.0F, 8.0F, "l13_p3_janitor_mailbox");
			verifyAndShootP2(context, game, targetDisaster, 1.2, 15.2, -152.0F, 6.0F, "l13_p3_disaster_clustered");
		} finally {
			context.runOnClient(c -> {
				if (c.gui.hud.isHidden()) c.gui.hud.toggle();
			});
			server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
		}
	}

	private static void upgradeP4(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		// 1. Teleport into 283F Outpost to load chunks & verify Phase 4 extensions + outpost staff
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			player(s).teleportTo(level, 31.5, Level13Outpost.Y_283 + 2.3, 6.2, Set.of(), 28.0F, 10.0F, true);
		});
		game.getConnection().waitForChunksRender();
		context.waitTicks(20);
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			Level13Residents.ensureOutpostPopulated(level);
			expectParity(s, 24, Level13Outpost.Y_283, 0);
			if (!level.getBlockState(new BlockPos(28, Level13Outpost.Y_283 + 1, 11)).is(Level13Blocks.MAILBOX_BANK)) {
				throw new IllegalStateException("Missing Phase 4 283F mailbox bank");
			}
			if (!level.getBlockState(new BlockPos(35, Level13Outpost.Y_283 + 2, 10)).is(Level13Blocks.REGISTRY_LEDGER)) {
				throw new IllegalStateException("Missing Phase 4 283F registry ledger");
			}
			if (!level.getBlockState(new BlockPos(45, Level13Outpost.Y_283 + 1, 8)).is(Level13Blocks.TIPPED_CUP)) {
				throw new IllegalStateException("Missing Phase 4 283F relief cup");
			}
			if (Level13Residents.outpostPeople(level).size() < 4) {
				throw new IllegalStateException("Expected >= 4 outpost staff in 283F");
			}
		});
		server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
		context.runOnClient(c -> {
			if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
		});
		try {
			shootView(context, game, 31.5, Level13Outpost.Y_283 + 2.3, 6.2, 28.0F, 10.0F, "l13_p4_outpost_living");
		} finally {
			context.runOnClient(c -> {
				if (c.gui.hud.isHidden()) c.gui.hud.toggle();
			});
			server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
		}

		// 2. Closed-door knock + apathy-tiered resident dialogue + Footnote 3 & 4 high-apathy test (reuses already-loaded Cell (1, 0))
		BlockPos scratchOrigin = new BlockPos(Level13Plan.CELL, Level13Outpost.Y_277, 0);
		BlockPos cupPos = scratchOrigin.offset(16, 1, 13);
		BlockPos tvPos = scratchOrigin.offset(16, 1, 8);
		BlockPos doorPos = scratchOrigin.offset(16, 1, 3);
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			ServerPlayer sp = player(s);
			sp.teleportTo(level, scratchOrigin.getX() + 16.5, scratchOrigin.getY() + 1, scratchOrigin.getZ() + 10.0,
					Set.of(), 180.0F, 5.0F, true);
			// Ensure closed regular door for knock check
			level.setBlock(doorPos, Level13Blocks.DOOR_WHITE.defaultBlockState()
					.setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.NORTH)
					.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)
					.setValue(net.minecraft.world.level.block.DoorBlock.OPEN, false), Block.UPDATE_ALL);
			if (!Level13Residents.tryKnockClosedDoor(level, sp, doorPos)) {
				throw new IllegalStateException("Knock on closed non-exit door failed");
			}
			if (level.getBlockState(doorPos).getValue(net.minecraft.world.level.block.DoorBlock.OPEN) || !Level13.is(sp.level())) {
				throw new IllegalStateException("Knock unexpectedly opened door or exited Level 13");
			}
			// Spawn test resident and place clutter behind player + off TV in front
			var resident = dev.noclip.backrooms.core.people.People.type(dev.noclip.backrooms.core.people.People.CIVILIANS.getFirst())
					.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
			if (resident == null) throw new IllegalStateException("Failed to create test resident");
			resident.snapTo(scratchOrigin.getX() + 15.0, scratchOrigin.getY() + 1, scratchOrigin.getZ() + 8.0, 0.0F, 0.0F);
			resident.setNoAi(true);
			resident.setInvulnerable(true);
			resident.setCustomName(net.minecraft.network.chat.Component.translatable("resident.noclip_backrooms.l13_resident_lethargic"));
			resident.setCustomNameVisible(true);
			resident.addTag(Level13Residents.ROLE + "resident_lethargic");
			level.addFreshEntity(resident);

			level.setBlock(cupPos, Level13Blocks.TIPPED_CUP.defaultBlockState(), Block.UPDATE_ALL);
			level.setBlock(tvPos, Level13Blocks.TV.defaultBlockState()
					.setValue(Level13TvBlock.FACING, net.minecraft.core.Direction.SOUTH)
					.setValue(Level13TvBlock.ON, false), Block.UPDATE_ALL);

			Level13Apathy.set(sp, 10.0);
			if (Level13Residents.interact(level, sp, resident) != net.minecraft.world.InteractionResult.SUCCESS) {
				throw new IllegalStateException("Low-apathy resident interaction failed");
			}
		});
		context.waitTicks(25);
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			ServerPlayer sp = player(s);
			var residents = level.getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, sp.getBoundingBox().inflate(10.0));
			if (residents.isEmpty()) throw new IllegalStateException("Lost test resident");
			Level13Apathy.set(sp, 75.0);
			if (Level13Residents.interact(level, sp, residents.getFirst()) != net.minecraft.world.InteractionResult.SUCCESS) {
				throw new IllegalStateException("High-apathy resident interaction failed");
			}
			// Trigger Footnote 3 & 4 twice (verifies rear prop shift & verbatim rerun repeat + switches TV ON)
			if (!Level13Events.triggerHighApathyAnomaly(level, sp, true)
					|| !Level13Events.triggerHighApathyAnomaly(level, sp, true)) {
				throw new IllegalStateException("High-apathy anomaly failed to trigger twice");
			}
			if (!level.getBlockState(tvPos).is(Level13Blocks.TV) || !level.getBlockState(tvPos).getValue(Level13TvBlock.ON)) {
				throw new IllegalStateException("Expected TV to switch ON during high-apathy anomaly");
			}
			if (level.getBlockState(cupPos).is(Level13Blocks.TIPPED_CUP)) {
				throw new IllegalStateException("Expected rear clutter prop behind gaze to shift at high apathy");
			}
		});

		server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
		context.runOnClient(c -> {
			if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
		});
		try {
			shootView(context, game, scratchOrigin.getX() + 18.2, scratchOrigin.getY() + 2.2, scratchOrigin.getZ() + 11.2,
					145.0F, 8.0F, "l13_p4_high_apathy");
		} finally {
			context.runOnClient(c -> {
				if (c.gui.hud.isHidden()) c.gui.hud.toggle();
			});
			server.runOnServer(s -> {
				ServerLevel level = (ServerLevel) player(s).level();
				long seed = Level13ChunkGenerator.planSeed(level.getChunkSource().randomState());
				level.setBlock(doorPos, Level13ChunkGenerator.stateAt(seed, doorPos.getX(), doorPos.getY(), doorPos.getZ()), Block.UPDATE_ALL);
				level.setBlock(cupPos, Level13ChunkGenerator.stateAt(seed, cupPos.getX(), cupPos.getY(), cupPos.getZ()), Block.UPDATE_ALL);
				level.setBlock(tvPos, Level13ChunkGenerator.stateAt(seed, tvPos.getX(), tvPos.getY(), tvPos.getZ()), Block.UPDATE_ALL);
				ServerPlayer sp = player(s);
				for (var p : level.getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class, sp.getBoundingBox().inflate(12.0),
						e -> Level13Residents.hasRole(e, "resident_lethargic"))) {
					p.discard();
				}
				Level13Apathy.set(sp, 0.0);
				sp.setGameMode(GameType.CREATIVE);
			});
		}
	}

	private static void verifySceneOverrides(MinecraftServer s) {
		ServerLevel level = (ServerLevel) player(s).level();
		long seed = Level13ChunkGenerator.planSeed(level.getChunkSource().randomState());
		for (Level13Scenes.Scene scene : Level13Scenes.all()) {
			int eyeX = (int) Math.floor(scene.camX());
			int eyeY = (int) Math.floor(scene.camY());
			int eyeZ = (int) Math.floor(scene.camZ());
			var eye = Level13ChunkGenerator.stateAt(seed, eyeX, eyeY, eyeZ);
			if (!eye.isAir() && eye.blocksMotion()) {
				throw new IllegalStateException(scene.id() + " camera eye blocked by " + eye);
			}
		}
		int y144 = Level13Plan.floorY(4);
		expectBlock(seed, Band.MID.anchorX() + 1, y144 + 4, 28, Level13Blocks.DOME_LIGHT, "S00 dome light");
		int y277 = Level13Plan.floorY(Level13Plan.storyForFloor(Band.HIGH, 277));
		expectBlock(seed, 1, y277 + 4, 9, Level13Blocks.BATTEN_LIGHT, "S01 batten light");
		expectBlock(seed, 1, y277 + 3, 5, Level13Blocks.SMOKE_DETECTOR, "S01 smoke detector");
		expectBlock(seed, 1, y277 + 3, 44, Level13Blocks.EXIT_SIGN_RED, "S01 red EXIT sign");
		expectBlock(seed, 16, y277 + 1, 9, Level13Blocks.DRAPED_SOFA, "S02 draped sofa");
		expectBlock(seed, 7, y277 + 1, 19, Level13Blocks.RESIDENT_BED, "S03 resident bed");
		expectBlock(seed, 7, y277 + 1, 18, Level13Blocks.SWING_LAMP, "S03 swing lamp");
		int y283 = Level13Plan.floorY(Level13Plan.storyForFloor(Band.HIGH, 283));
		expectBlock(seed, 18, y283 + 1, 4, Level13Blocks.BNTG_BED, "S04 bntg bed");
		expectBlock(seed, 22, y283 + 1, 5, Level13Blocks.FRIDGE, "S04 studio fridge");
		var s05 = Level13ChunkGenerator.stateAt(seed, 8, y283 + 2, 9);
		if (!s05.is(Level13Blocks.FRIDGE) || !s05.getValue(Level13FridgeBlock.OPEN) || !s05.getValue(Level13FridgeBlock.STOCKED)) {
			throw new IllegalStateException("S05 fridge invalid: " + s05);
		}
		expectBlock(seed, 5, y283 + 2, 10, Level13Blocks.REALLIANCE_POSTER, "S06 Re-Alliance poster");
	}

	private static void expectBlock(long seed, int x, int y, int z, net.minecraft.world.level.block.Block want, String label) {
		var got = Level13ChunkGenerator.stateAt(seed, x, y, z);
		if (!got.is(want)) {
			throw new IllegalStateException("Expected " + want + " for " + label + " at (" + x + "," + y + "," + z + "), got " + got);
		}
	}

	private static void expectLanding(MinecraftServer s, Band wantBand, int wantStory, String label) {
		ServerPlayer p = player(s);
		double wantX = wantBand.anchorX() + Level13Travel.ARRIVAL_X;
		double wantY = Level13Plan.floorY(wantStory) + 1;
		if (Math.abs(p.getX() - wantX) > 0.1 || Math.abs(p.getY() - wantY) > 0.1 || Math.abs(p.getZ() - Level13Travel.ARRIVAL_Z) > 0.1) {
			throw new IllegalStateException("Expected " + label + " at (" + wantX + "," + wantY + "," + Level13Travel.ARRIVAL_Z
					+ "), got " + p.position());
		}
		if (p.level().getBlockState(p.blockPosition().below()).isAir()
				|| !p.level().getBlockState(p.blockPosition()).isAir()
				|| !p.level().getBlockState(p.blockPosition().above()).isAir()) {
			throw new IllegalStateException("Unsafe arrival spot at " + p.blockPosition());
		}
	}

	private static void expectParity(MinecraftServer s, int bx, int by, int bz) {
		ServerLevel level = (ServerLevel) player(s).level();
		long seed = Level13ChunkGenerator.planSeed(level.getChunkSource().randomState());
		for (int x = bx; x < bx + Level13Plan.CELL; x++) {
			for (int z = bz; z < bz + Level13Plan.CELL; z++) {
				for (int y = by; y <= by + Level13Plan.FLOOR_H; y++) {
					var want = Level13ChunkGenerator.stateAt(seed, x, y, z);
					var got = level.getBlockState(new BlockPos(x, y, z));
					if (got != want && !AfterBeds.differs(want, got)
							&& !(want.getBlock() instanceof Level13LampBlock && got.is(want.getBlock())
									&& want.getValue(Level13LampBlock.MODE) == Level13LampBlock.Mode.FLICKER)) {
						throw new IllegalStateException("At " + x + "," + y + "," + z + " world has " + got + ", stateAt has " + want);
					}
				}
			}
		}
	}

	private static void go(ClientGameTestContext context, TestSingleplayerContext game, String key,
			java.util.function.Predicate<MinecraftServer> arrived) {
		game.getServer().runOnServer(s -> LevelExits.use(player(s), key));
		game.getServer().waitFor(arrived, 200);
		game.getConnection().waitForChunksRender();
		context.waitTicks(10);
	}

	private static void shoot(ClientGameTestContext context, TestSingleplayerContext game, String name) {
		context.waitFor(client -> client.level != null && client.player != null
				&& !client.level.getBlockState(client.player.blockPosition().below()).isAir()
				&& !client.level.getBlockState(client.player.blockPosition().below().south(16)).isAir(), 200);
		context.waitTicks(10);
		game.getConnection().waitForChunksRender();
		context.waitTicks(10);
		context.takeScreenshot(name);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
