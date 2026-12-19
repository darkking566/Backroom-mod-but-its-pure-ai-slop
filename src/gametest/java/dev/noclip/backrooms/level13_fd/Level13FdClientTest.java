package dev.noclip.backrooms.level13_fd;

import dev.noclip.backrooms.TestFilter;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.LandmarkKind;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.SpaceKind;
import dev.noclip.backrooms.monsters.phyllodoce.Phyllodoce;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/**
 * Full client gametest for Level 13_fd ("The Illusion Greenhouse",
 * docs/5-樓層/019c-Level13_fd-幻境溫室.md).
 * Sections: {@code core}, {@code mirage}, {@code mechanics}.
 */
public final class Level13FdClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runOnServer(s -> {
				if (!LevelExits.isOpen(Level13Fd.KEY)) throw new IllegalStateException("Exit key 13_fd is not open");
				ServerPlayer p = player(s);
				p.setInvulnerable(true);
				p.setGameMode(GameType.CREATIVE);
			});

			// Enter Level 13_fd and let the dimension title toast fade cleanly
			server.runOnServer(s -> LevelExits.fallInto(player(s), Level13Fd.KEY));
			server.waitFor(s -> Level13Fd.is(player(s).level()), 400);
			game.getConnection().waitForChunksRender();
			waitTicks(context, 70);

			if (TestFilter.section("core")) {
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					if (Math.abs(p.getY() - (Level13FdPlan.DECK_Y + 1.0)) > 0.5) {
						throw new IllegalStateException("Unexpected landing Y: " + p.getY());
					}
					// Confirm pillarless floating void below deck
					BlockPos under = new BlockPos(p.getBlockX(), Level13FdPlan.DECK_Y - 10, p.getBlockZ());
					if (!p.level().getBlockState(under).isAir()) {
						throw new IllegalStateException("Expected floating empty air below deck");
					}
					// Phase 1 live runtime checks across generated spaces
					ServerLevel sl = (ServerLevel) p.level();
					long seed = Level13FdChunkGenerator.planSeed(sl.getChunkSource().randomState());
					assertLiveCorridor(sl, seed);
					assertLiveShop(sl, seed);
					assertLiveGrateSpace(sl, seed, SpaceKind.GHOST_OUTPOST, 0);
					assertLiveGrateSpace(sl, seed, SpaceKind.MACHINE_WALL, 1);
				});
				shootSpace(context, game, SpaceKind.CORRIDOR, "l13fd_corridor", 0.0F, 0.0F);
				// Close-up diagonal view of 7-block planter bed, diverse flora, folding chair & overhead vines/basket/arch
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					p.teleportTo(sl, 16.5, Level13FdPlan.DECK_Y + 1.0, 21.5, Set.of(), -145.0F, -6.0F, true);
				});
				settleAndShoot(context, game, "l13fd_p1_flora_corridor");
				shootSpace(context, game, SpaceKind.BANQUET, "l13fd_banquet", 0.0F, 8.0F);
				shootSpace(context, game, SpaceKind.MACHINE_WALL, "l13fd_machine", 0.0F, 6.0F);
				shootSpace(context, game, SpaceKind.SKY_BRIDGE, "l13fd_bridge", 0.0F, 36.0F);
				shootSpace(context, game, SpaceKind.FLOWER_SHOP, "l13fd_shop", 0.0F, 6.0F);
				shootSpace(context, game, SpaceKind.GHOST_OUTPOST, "l13fd_outpost", 0.0F, 8.0F);
			}

			if (TestFilter.section("variants")) {
				shootVariant(context, game, SpaceKind.CORRIDOR, 1, "l13fd_corridor_v1", 0.0F, -6.0F);
				shootVariant(context, game, SpaceKind.CORRIDOR, 2, "l13fd_corridor_v2", 52.0F, 4.0F);
				shootVariant(context, game, SpaceKind.BANQUET, 0, "l13fd_banquet_v0", 0.0F, 6.0F);
				shootVariant(context, game, SpaceKind.BANQUET, 1, "l13fd_banquet_v1", 0.0F, 8.0F);
				shootVariant(context, game, SpaceKind.BANQUET, 2, "l13fd_banquet_v2", 0.0F, 8.0F);
				shootVariant(context, game, SpaceKind.MACHINE_WALL, 0, "l13fd_machine_v0", 0.0F, 6.0F);
				shootVariant(context, game, SpaceKind.MACHINE_WALL, 1, "l13fd_machine_v1", 0.0F, 4.0F);
				shootVariant(context, game, SpaceKind.MACHINE_WALL, 2, "l13fd_machine_v2", 0.0F, 8.0F);
				shootVariant(context, game, SpaceKind.SKY_BRIDGE, 1, "l13fd_bridge_v1", 0.0F, -6.0F);
				shootVariant(context, game, SpaceKind.FLOWER_SHOP, 1, "l13fd_shop_v1", 0.0F, 6.0F);
				shootVariant(context, game, SpaceKind.FLOWER_SHOP, 2, "l13fd_shop_v2", 0.0F, 4.0F);
				shootVariant(context, game, SpaceKind.GHOST_OUTPOST, 0, "l13fd_outpost_v0", 0.0F, 8.0F);
				shootVariant(context, game, SpaceKind.GHOST_OUTPOST, 1, "l13fd_outpost_v1", 0.0F, 8.0F);
				shootVariant(context, game, SpaceKind.GHOST_OUTPOST, 2, "l13fd_outpost_v2", 0.0F, 8.0F);
			}

			if (TestFilter.section("landmarks")) {
				// 1. Grand Conservatory Rotunda (ground vista + upper mezzanine gallery)
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					if (!Level13FdTravel.teleportToLandmark(p, sl, LandmarkKind.ROTUNDA)) {
						throw new IllegalStateException("No nearby ROTUNDA found");
					}
					var spot = Level13FdEvents.sceneSpot(sl, p, p.getEyePosition(), p.getLookAngle());
					if (spot == null || !"l13f_grand_rotunda".equals(spot.id())) {
						throw new IllegalStateException("Expected l13f_grand_rotunda spot, got " + spot);
					}
					p.teleportTo(sl, p.getX(), p.getY(), p.getZ(), Set.of(), 180.0F, -18.0F, true);
				});
				settleAndShoot(context, game, "l13fd_landmark_rotunda");

				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					long seed = Level13FdChunkGenerator.planSeed(sl.getChunkSource().randomState());
					var lm = Level13FdPlan.findNearestLandmark(seed, Level13FdPlan.cellOf(p.getBlockX()),
							Level13FdPlan.cellOf(p.getBlockZ()), LandmarkKind.ROTUNDA, 8);
					if (lm == null) throw new IllegalStateException("Missing ROTUNDA for upper shot");
					p.teleportTo(sl, lm.minBlockX() + 31.5, Level13FdPlan.DECK_Y + 8.0, lm.minBlockZ() + 52.5,
							Set.of(), 180.0F, -6.0F, true);
				});
				settleAndShoot(context, game, "l13fd_landmark_rotunda_upper");

				// 2. Suspended Fog Sky-Ring (wide vista + downward abyss oculus view)
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					if (!Level13FdTravel.teleportToLandmark(p, sl, LandmarkKind.SKY_RING)) {
						throw new IllegalStateException("No nearby SKY_RING found");
					}
					var spot = Level13FdEvents.sceneSpot(sl, p, p.getEyePosition(), p.getLookAngle());
					if (spot == null || !"l13f_fog_sky_ring".equals(spot.id())) {
						throw new IllegalStateException("Expected l13f_fog_sky_ring spot, got " + spot);
					}
					p.teleportTo(sl, p.getX(), p.getY(), p.getZ(), Set.of(), 180.0F, -12.0F, true);
				});
				settleAndShoot(context, game, "l13fd_landmark_sky_ring");

				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					long seed = Level13FdChunkGenerator.planSeed(sl.getChunkSource().randomState());
					var lm = Level13FdPlan.findNearestLandmark(seed, Level13FdPlan.cellOf(p.getBlockX()),
							Level13FdPlan.cellOf(p.getBlockZ()), LandmarkKind.SKY_RING, 8);
					if (lm == null) throw new IllegalStateException("Missing SKY_RING for abyss shot");
					// Stand looking NE across the jagged fog-rift breach, grates, sandbags & abyss below
					p.teleportTo(sl, lm.minBlockX() + 36.5, Level13FdPlan.DECK_Y + 1.0, lm.minBlockZ() + 29.5,
							Set.of(), -135.0F, 22.0F, true);
				});
				settleAndShoot(context, game, "l13fd_landmark_sky_ring_abyss");

				// 3. Two-Story Blank Florist Galleria (ground court + upper mezzanine gallery + mirage clearance)
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					Level13FdIllusion.forceTrigger(p, sl, Level13FdState.VISTA_BLOOMS);
					if (!Level13FdTravel.teleportToLandmark(p, sl, LandmarkKind.FLORIST_GALLERIA)) {
						throw new IllegalStateException("No nearby FLORIST_GALLERIA found");
					}
					var spot = Level13FdEvents.sceneSpot(sl, p, p.getEyePosition(), p.getLookAngle());
					if (spot == null) {
						throw new IllegalStateException("Expected Evidence spot inside FLORIST_GALLERIA");
					}
					p.teleportTo(sl, p.getX(), p.getY(), p.getZ(), Set.of(), 180.0F, -10.0F, true);
				});
				waitTicks(context, 40);
				server.runOnServer(s -> {
					if (Level13FdIllusion.isActive(player(s))) {
						throw new IllegalStateException("FLORIST_GALLERIA must clear active mirage like FLOWER_SHOP");
					}
				});
				settleAndShoot(context, game, "l13fd_landmark_galleria");

				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					long seed = Level13FdChunkGenerator.planSeed(sl.getChunkSource().randomState());
					var lm = Level13FdPlan.findNearestLandmark(seed, Level13FdPlan.cellOf(p.getBlockX()),
							Level13FdPlan.cellOf(p.getBlockZ()), LandmarkKind.FLORIST_GALLERIA, 8);
					if (lm == null) throw new IllegalStateException("Missing FLORIST_GALLERIA for upper shot");
					p.teleportTo(sl, lm.minBlockX() + 16.5, Level13FdPlan.DECK_Y + 7.5, lm.minBlockZ() + 46.5,
							Set.of(), -135.0F, 8.0F, true);
				});
				settleAndShoot(context, game, "l13fd_landmark_galleria_upper");
			}

			if (TestFilter.section("mirage")) {
				// Erratic orange dusk shot
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					Level13FdTravel.teleportToSpace(p, sl, SpaceKind.CORRIDOR);
					Level13FdWeather.setOverride(sl, 2);
					Level13FdState.setOrange(p, 1.0F);
				});
				settleAndShoot(context, game, "l13fd_orange_dusk");

				// Plan C Vista 0: Colossal Flower Sea (stand at open glass bay lz=26, between steel ribs 24 & 28)
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					Level13FdTravel.teleportToSpace(p, sl, SpaceKind.CORRIDOR);
					Level13FdWeather.setOverride(sl, 1);
					p.teleportTo(sl, p.getX(), p.getY(), p.getZ() + 10.0, Set.of(), -90.0F, -8.0F, true);
					Level13FdIllusion.forceTrigger(p, sl, Level13FdState.VISTA_BLOOMS);
					boolean suppressed = dev.noclip.backrooms.items.BackroomsConsumableItem.ALMOND_WATER_SUPPRESSORS
							.stream().anyMatch(pred -> pred.test(p));
					if (!suppressed) {
						throw new IllegalStateException("Expected almond water to be suppressed during active mirage");
					}
				});
				waitTicks(context, 50);
				settleAndShoot(context, game, "l13fd_mirage_blooms");

				// Plan C Vista 1: Colossal Mother Greenhouse Dome (look up through glass arch via teleportTo pitch!)
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					p.teleportTo(sl, p.getX(), p.getY(), p.getZ(), Set.of(), 0.0F, -38.0F, true);
					Level13FdIllusion.forceTrigger(p, sl, Level13FdState.VISTA_DOME);
				});
				waitTicks(context, 50);
				settleAndShoot(context, game, "l13fd_mirage_dome");

				// Plan C Vista 2: Parted-Fog Ocean/Desert Abyss from Sky Bridge (look straight down!)
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					Level13FdTravel.teleportToSpace(p, sl, SpaceKind.SKY_BRIDGE);
					p.teleportTo(sl, p.getX(), p.getY(), p.getZ(), Set.of(), 0.0F, 68.0F, true);
					Level13FdIllusion.forceTrigger(p, sl, Level13FdState.VISTA_ABYSS);
				});
				waitTicks(context, 50);
				settleAndShoot(context, game, "l13fd_mirage_abyss");

				// Verify entering FLOWER_SHOP clears illusion safely
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					Level13FdTravel.teleportToSpace(p, sl, SpaceKind.FLOWER_SHOP);
				});
				waitTicks(context, 50);
				server.runOnServer(s -> {
					if (Level13FdIllusion.isActive(player(s))) {
						throw new IllegalStateException("FLOWER_SHOP should suppress active illusion");
					}
					Level13FdWeather.setOverride((ServerLevel) player(s).level(), 0);
				});
			}

			if (TestFilter.section("mechanics")) {
				// Spawn and photograph Phyllodoce in intimidate/hunt view
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					Level13FdTravel.teleportToSpace(p, sl, SpaceKind.CORRIDOR);
					BlockPos spot = p.blockPosition().offset(0, 0, 4);
					Phyllodoce worm = Level13FdSpawns.spawnAt(sl, spot);
					worm.setState(Phyllodoce.State.INTIMIDATE);
					p.teleportTo(sl, p.getX(), p.getY(), p.getZ(), Set.of(), 0.0F, 12.0F, true);
				});
				waitTicks(context, 8);
				settleAndShoot(context, game, "l13fd_phyllodoce");

				// Verify safe bottle capture + delayed toxin + Evidence landmark
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					if (Level13FdEvents.sceneSpot(sl, p, p.getEyePosition(), p.getLookAngle()) == null) {
						throw new IllegalStateException("Expected corridor landmark spot");
					}
					Level13FdToxin.ingest(p);
					if (Level13FdToxin.stageFor(Level13FdState.toxinTicks(p)) != Level13FdToxin.Stage.LATENT) {
						throw new IllegalStateException("Expected silent latent toxin stage immediately after eating");
					}
					Level13FdToxin.cure(p);
					// Verify all 3 multi-page story books are delivered once (zero duplicates on repeat read)
					Level13FdStory.readLorePage(p, 0);
					Level13FdStory.readLorePage(p, 1);
					Level13FdStory.readLorePage(p, 2);
					Level13FdStory.readLorePage(p, 2);
					java.util.Set<String> foundTitles = new java.util.HashSet<>();
					int bookCount = 0;
					var inv = p.getInventory();
					for (int i = 0; i < inv.getContainerSize(); i++) {
						var c = inv.getItem(i).get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
						if (c != null && c.title().raw().startsWith("l13f_story_")) {
							foundTitles.add(c.title().raw());
							bookCount++;
						}
					}
					if (bookCount != 3 || foundTitles.size() != 3) {
						throw new IllegalStateException("Expected 3 unique story books, got count=" + bookCount + " titles=" + foundTitles);
					}
					Phyllodoce calm = Level13FdSpawns.spawnAt(sl, p.blockPosition().offset(1, 0, 2));
					p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
					calm.interact(p, InteractionHand.MAIN_HAND, net.minecraft.world.phys.Vec3.ZERO);
					if (!p.getInventory().contains(new ItemStack(Level13FdItems.BOTTLED_PHYLLODOCE))) {
						throw new IllegalStateException("Expected bottled Phyllodoce item after calm bottle capture");
					}
				});

				// Void drop safety recovery
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					p.teleportTo(sl, p.getX(), 70.0, p.getZ(), Set.of(), 0.0F, 0.0F, true);
				});
				waitTicks(context, 25);
				server.runOnServer(s -> {
					if (player(s).getY() < Level13FdPlan.DECK_Y) {
						throw new IllegalStateException("Void drop failed to recover player onto deck");
					}
				});

				// Verify crouching 3s on anomalous stone tile actually exits to Level 1
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					ServerLevel sl = (ServerLevel) p.level();
					int ax = 1 * Level13FdPlan.CELL + 16;
					int az = 1 * Level13FdPlan.CELL + 24;
					sl.setBlockAndUpdate(new BlockPos(ax, Level13FdPlan.DECK_Y, az),
							Level13FdBlocks.STONE_PATH_ANOMALY.defaultBlockState());
					p.teleportTo(sl, ax + 0.5, Level13FdPlan.DECK_Y + 1.0, az + 0.5, Set.of(), 0.0F, 0.0F, true);
					p.setShiftKeyDown(true);
				});
				server.waitFor(s -> dev.noclip.backrooms.core.BackroomsDimensions.is(player(s).level(), "1"), 200);
				server.runOnServer(s -> player(s).setShiftKeyDown(false));
				server.waitFor(s -> Level13Fd.active(s) == null, 600);
				return;
			}

			// Exit to Level 0 and verify automatic dynamic dimension deletion
			server.runOnServer(s -> LevelExits.fallInto(player(s), "0"));
			server.waitFor(s -> Level13Fd.active(s) == null, 600);
		}
	}

	private static void shootSpace(ClientGameTestContext context, TestSingleplayerContext game,
			SpaceKind kind, String name, float yaw, float pitch) {
		game.getServer().runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel sl = (ServerLevel) p.level();
			if (!Level13FdTravel.teleportToSpace(p, sl, kind)) {
				throw new IllegalStateException("Failed to find space " + kind);
			}
			p.teleportTo(sl, p.getX(), p.getY(), p.getZ(), Set.of(), yaw, pitch, true);
		});
		settleAndShoot(context, game, name);
	}

	private static void shootVariant(ClientGameTestContext context, TestSingleplayerContext game,
			SpaceKind kind, int variant, String name, float yaw, float pitch) {
		game.getServer().runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel sl = (ServerLevel) p.level();
			if (!Level13FdTravel.teleportToSpaceVariant(p, sl, kind, variant)) {
				throw new IllegalStateException("Failed to find space " + kind + " v" + variant);
			}
			p.teleportTo(sl, p.getX(), p.getY(), p.getZ(), Set.of(), yaw, pitch, true);
		});
		settleAndShoot(context, game, name);
	}

	private static void settleAndShoot(ClientGameTestContext context, TestSingleplayerContext game, String name) {
		// Double-wait chunk meshing so Iris + Sodium finish loading flanking sections before capture
		waitTicks(context, 12);
		game.getConnection().waitForChunksRender();
		waitTicks(context, 6);
		game.getConnection().waitForChunksRender();
		context.takeScreenshot(name);
	}

	private static void waitTicks(ClientGameTestContext context, int ticks) {
		context.waitTicks(ticks);
	}

	private static void assertLiveCorridor(ServerLevel sl, long seed) {
		boolean chair = false, rose = false, hydrangea = false, fern = false, curb = false, overhead = false;
		for (int lx = 0; lx < 32; lx++) {
			for (int lz = 0; lz < 32; lz++) {
				for (int dy = 0; dy <= 5; dy++) {
					var bs = Level13FdChunkGenerator.stateAt(seed, lx, Level13FdPlan.DECK_Y + dy, lz);
					if (bs.is(net.minecraft.world.level.block.Blocks.IRON_BARS)) {
						throw new IllegalStateException("Vanilla IRON_BARS leaked in CORRIDOR");
					}
					if (dy == 0 && bs.is(Level13FdBlocks.PLANTER_CURB)) curb = true;
					if (dy == 1 && bs.is(Level13FdBlocks.EVENT_CHAIR)) chair = true;
					if (dy == 1 && bs.is(Level13FdBlocks.ROSE_CLUSTER)) rose = true;
					if (dy == 1 && bs.is(Level13FdBlocks.HYDRANGEA_BUSH)) hydrangea = true;
					if (dy == 1 && bs.is(Level13FdBlocks.TALL_FERN)) fern = true;
					if ((dy == 4 || dy == 5) && (bs.is(Level13FdBlocks.HANGING_VINE)
							|| bs.is(Level13FdBlocks.HANGING_BASKET) || bs.is(Level13FdBlocks.FLOWER_ARCH))) {
						overhead = true;
					}
				}
			}
		}
		if (!curb || !chair || !rose || !hydrangea || !fern || !overhead) {
			throw new IllegalStateException("CORRIDOR missing Phase 1 blocks: curb=" + curb + " chair=" + chair
					+ " rose=" + rose + " hydrangea=" + hydrangea + " fern=" + fern + " overhead=" + overhead);
		}
	}

	private static void assertLiveShop(ServerLevel sl, long seed) {
		int[] cell = Level13FdPlan.findNearestSpaceVariant(seed, 0, 0, SpaceKind.FLOWER_SHOP, 0, 64);
		if (cell == null) throw new IllegalStateException("No FLOWER_SHOP v0 found");
		int bx = cell[0] * 32, bz = cell[1] * 32;
		boolean painting = false, counter = false, vase = false, can = false;
		for (int lx = 11; lx <= 21; lx++) {
			for (int lz = 11; lz <= 21; lz++) {
				for (int dy = 1; dy <= 5; dy++) {
					var bs = Level13FdChunkGenerator.stateAt(seed, bx + lx, Level13FdPlan.DECK_Y + dy, bz + lz);
					if (bs.is(Level13FdBlocks.GREENHOUSE_GLASS) || bs.is(Level13FdBlocks.BRIDGE_GLASS)) {
						throw new IllegalStateException("Glass leaked into FLOWER_SHOP");
					}
					if (bs.is(Level13FdBlocks.BLANK_PAINTING)) painting = true;
					if (bs.is(Level13FdBlocks.SHOP_COUNTER)) counter = true;
					if (bs.is(Level13FdBlocks.EMPTY_VASE)) vase = true;
					if (bs.is(Level13FdBlocks.WATERING_CAN)) can = true;
				}
			}
		}
		if (!painting || !counter || !vase || !can) {
			throw new IllegalStateException("FLOWER_SHOP missing Phase 1 blocks: painting=" + painting
					+ " counter=" + counter + " vase=" + vase + " can=" + can);
		}
	}

	private static void assertLiveGrateSpace(ServerLevel sl, long seed, SpaceKind kind, int variant) {
		int[] cell = Level13FdPlan.findNearestSpaceVariant(seed, 0, 0, kind, variant, 64);
		if (cell == null) throw new IllegalStateException("No " + kind + " v" + variant + " found");
		int bx = cell[0] * 32, bz = cell[1] * 32;
		boolean grate = false;
		for (int lx = 9; lx <= 23; lx++) {
			for (int lz = 9; lz <= 23; lz++) {
				for (int dy = 0; dy <= 5; dy++) {
					var bs = Level13FdChunkGenerator.stateAt(seed, bx + lx, Level13FdPlan.DECK_Y + dy, bz + lz);
					if (bs.is(net.minecraft.world.level.block.Blocks.IRON_BARS)) {
						throw new IllegalStateException("Vanilla IRON_BARS leaked in " + kind);
					}
					if (bs.is(Level13FdBlocks.STEEL_GRATE)) grate = true;
				}
			}
		}
		if (!grate) {
			throw new IllegalStateException("Expected l13f_steel_grate in " + kind);
		}
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
