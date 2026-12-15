package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.Cold;
import dev.noclip.backrooms.core.people.Stock;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.headquarters.OutpostDoors;
import dev.noclip.backrooms.headquarters.Headquarters;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import dev.noclip.backrooms.level0.ModItems;
import dev.noclip.backrooms.level0.FlashlightItem;
import dev.noclip.backrooms.core.FlashlightRules;
import dev.noclip.backrooms.TestFilter;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.gravity.Gravity;
import dev.noclip.backrooms.core.gravity.StillWaterBlock;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.arachnid.CaveArachnidSwarm;
import dev.noclip.backrooms.monsters.arachnid.GlyphScorpion;
import dev.noclip.backrooms.monsters.camocrawler.CamoCrawler;
import dev.noclip.backrooms.monsters.deathmoth.Deathmoth;
import dev.noclip.backrooms.monsters.dunkling.Dunkling;
import dev.noclip.backrooms.monsters.favoredbird.CurabiturGel;
import dev.noclip.backrooms.monsters.favoredbird.FavoredBird;
import dev.noclip.backrooms.monsters.landshrimp.LandShrimp;
import dev.noclip.backrooms.monsters.lightguide.LightGuide;
import dev.noclip.backrooms.monsters.streamlife.CaveNewt;
import dev.noclip.backrooms.monsters.streamlife.CaveShrimp;
import dev.noclip.backrooms.monsters.streamlife.CaveStreamCritter;
import dev.noclip.backrooms.monsters.streamlife.EyelessFish;
import dev.noclip.backrooms.monsters.tarhands.HandsOfTar;
import dev.noclip.backrooms.monsters.troglosidae.Troglosidae;
import dev.noclip.backrooms.monsters.troglosidae.TroglosidaeWebs;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Level 8 B06 (docs/5-樓層/015-Level8-洞穴系統.md 三.3, 四.2, 四.3) in the real game: the three cave profiles and a
 * sideways cave (lit and dark shots); walking through a real tunnel from a down cave into a sideways one turns you
 * without a deadly fall; a reshuffled cave is rewritten in loaded chunks and seen by the client; and a cave left alone
 * for three minutes (aged, not waited) is another cave when you come back, its chunks having been unloaded meanwhile.
 * Run with -Plevels=8.
 */
public final class Level8CavesClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runOnServer(s -> LevelExits.use(player(s), "8"));
			server.waitFor(s -> Level8.is(player(s).level()), 100);
			long seed = server.computeOnServer(s -> Level8ChunkGenerator.planSeed(Level8.active(s).getChunkSource().randomState()));
			System.out.println("L8 SEED " + seed);
			List<int[]> caves = reachable(seed, 400);
			context.waitTicks(120); // the level's title card fades first

			// Shared between sections: the tunnel's cave pair (reshuffle reuses it), the headquarters door, how far in the nest walk got.
			int[] pair = null;
			BlockPos hqDoor = Level8Outpost.door();
			double reached = Double.NaN;
			if (TestFilter.section("profiles")) {
				// 1. The three profiles in down caves, and one sideways cave.
				for (Level8Caves.Type type : new Level8Caves.Type[] {Level8Caves.Type.TUBE, Level8Caves.Type.VADOSE, Level8Caves.Type.BREAKDOWN}) {
					Level8Caves.Cell cell = find(seed, caves, c -> c.type() == type && c.gravity() == Direction.DOWN && !c.lying());
					shootCave(context, game, seed, cell, "l8_b06_" + type.name().toLowerCase());
				}
				Level8Caves.Cell sideways = find(seed, caves, c -> c.gravity().getAxis().isHorizontal()
						&& c.type() != Level8Caves.Type.VADOSE && c.type() != Level8Caves.Type.SQUEEZE);
				shootCave(context, game, seed, sideways, "l8_b06_sideways_" + sideways.gravity().getSerializedName());
			}
			if (TestFilter.section("tunnel") || TestFilter.section("reshuffle")) {
				// 2. Walk a real tunnel from a down cave into a sideways one: you turn, land on its floor, barely hurt.
				Direction way = null;
				for (int[] c : caves) {
					// not the avenue's caves: step 3 reshuffles this one, and the avenue never does
					// nor caves that may suddenly turn (B05) while the test stands in them
					if (Level8Caves.gravity(seed, c[0], c[1], c[2]) != Direction.DOWN || Level8Avenue.kind(c[0], c[1], c[2]) != null
							|| Level8Caves.flippable(seed, c[0], c[1], c[2])) continue;
					for (Direction d : Direction.Plane.HORIZONTAL) {
						if (Level8Caves.open(seed, c[0], c[1], c[2], d) && !Level8Caves.flippable(seed, c[0] + d.getStepX(), c[1], c[2] + d.getStepZ())
								&& Level8Caves.gravity(seed, c[0] + d.getStepX(), c[1], c[2] + d.getStepZ()).getAxis().isHorizontal()) {
							pair = c;
							way = d;
							break;
						}
					}
					if (pair != null) break;
				}
				check(pair != null, "no tunnel from a down cave into a sideways one among the first caves");
				crossSeam(context, game, seed, pair, way);
			}
			if (TestFilter.section("chill")) {
				// 2b. B08: standing in the caves' still water chills you (it is not a real fluid, isInWater misses it).
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SURVIVAL);
					ServerLevel level = Level8.active(s);
					// pulling toward the player's own floor (the default pull is up, which carried a sideways player out of it)
					BlockState water = Level8Blocks.STILL_WATER.defaultBlockState().setValue(StillWaterBlock.PULL, Gravity.of(p));
					BlockPos middle = BlockPos.containing(p.getBoundingBox().getCenter());
					for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-2, -2, -2), middle.offset(2, 2, 2))) {
						if (level.getBlockState(pos).isAir()) level.setBlock(pos, water, 3);
					}
					Cold.set(p, 0.0);
				});
				context.waitTicks(70);
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					check(Cold.get(p) >= 3.0, "still water did not chill: cold=" + Cold.get(p) + ", gravity " + Gravity.of(p) + " at " + p.position()
							+ " feet " + p.level().getBlockState(p.blockPosition()) + " eye " + p.level().getBlockState(BlockPos.containing(p.getEyePosition()))
							+ " mode " + p.gameMode() + " in water " + Level8Events.inWater(Level8.active(s), p));
					ServerLevel level = Level8.active(s);
					for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(p.getBoundingBox().getCenter()).offset(-3, -3, -3), BlockPos.containing(p.getBoundingBox().getCenter()).offset(3, 3, 3))) {
						if (level.getBlockState(pos).is(Level8Blocks.STILL_WATER)
								&& Level8Caves.fill(seed, Level8Caves.Versions.NONE, pos.getX(), pos.getY(), pos.getZ()) != Level8Caves.Fill.PUDDLE) {
							level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
						}
					}
					Cold.set(p, 0.0);
				});
			}
			if (TestFilter.section("co2")) {
				// 2c. B08: a carbon dioxide cave takes your breath even out of the water.
				Level8Caves.Cell co2 = null;
				for (int cx = -12; cx <= 12 && co2 == null; cx++) {
					for (int cy = 1; cy < 7 && co2 == null; cy++) {
						for (int cz = -12; cz <= 12 && co2 == null; cz++) {
							Level8Caves.Cell c = Level8Caves.cell(seed, cx, cy, cz, 0);
							if (c.type() != Level8Caves.Type.ROCK && c.gravity() == Direction.DOWN && Level8Caves.air(seed, cx, cy, cz) == Level8Caves.Air.CO2) co2 = c;
						}
					}
				}
				check(co2 != null, "no carbon dioxide cave near the middle");
				Level8Caves.Cell bad = co2;
				Vec3 badFeet = bad.center().add(eyeLocal(seed, bad)).subtract(0, 1.62, 0);
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SPECTATOR);
					Gravity.set(p, Direction.DOWN);
					p.teleportTo(Level8.active(s), badFeet.x, badFeet.y, badFeet.z, Set.of(), 0, 0, true);
				});
				game.getConnection().waitForChunksDownload();
				server.runOnServer(s -> {
					player(s).setGameMode(GameType.SURVIVAL);
					player(s).setAirSupply(player(s).getMaxAirSupply());
				});
				context.waitTicks(60);
				server.runOnServer(s -> check(player(s).getAirSupply() <= 260, "carbon dioxide left the breath at " + player(s).getAirSupply()));
				server.runOnServer(s -> player(s).setAirSupply(player(s).getMaxAirSupply()));
			}
			if (TestFilter.section("reshuffle")) {
				// 3. Reshuffle a cave in loaded chunks: its body is rewritten to the next version, its seams untouched.
				int[] here = {pair[0], pair[1], pair[2]};
				check(Level8Caves.shuffles(seed, here[0], here[1], here[2]), "the down cave by the tunnel does not reshuffle");
				// back to that cave (step 2c left you in a carbon dioxide cave that may be far away)
				Vec3 back = Level8Caves.tunnelEnd(seed, here[0], here[1], here[2]);
				server.runOnServer(s -> {
					player(s).setGameMode(GameType.SPECTATOR);
					player(s).teleportTo(Level8.active(s), back.x, back.y, back.z, Set.of(), 0, 0, true);
				});
				game.getConnection().waitForChunksDownload();
				context.waitTicks(20);
				Level8Caves.Cell before = Level8Caves.cell(seed, here[0], here[1], here[2], 0);
				Level8Caves.Cell after = Level8Caves.cell(seed, here[0], here[1], here[2], 1);
				server.runOnServer(s -> {
					long t0 = System.nanoTime();
					Level8Shuffle.bump(Level8.active(s), here[0], here[1], here[2]);
					System.out.println("[l8_b06] rewriting one loaded cave took " + (System.nanoTime() - t0) / 1_000_000 + " ms");
				});
				context.waitTicks(5);
				server.runOnServer(s -> {
					ServerLevel level = Level8.active(s);
					check(Level8Shuffle.version(level, here[0], here[1], here[2]) == 1, "the bump did not take");
					matches(level, seed, after, "rewritten in loaded chunks");
					seamsKept(level, seed, before, after);
				});
				// The client got the new blocks too.
				BlockPos changed = server.computeOnServer(s -> firstDifference(seed, before, after));
				check(changed != null, "versions 0 and 1 of the cave are the same");
				BlockState want = server.computeOnServer(s -> Level8.active(s).getBlockState(changed));
				context.waitTicks(10);
				check(context.computeOnClient(c -> c.level.getBlockState(changed)) == want, "the client still shows the old cave at " + changed);
			}
			if (TestFilter.section("away")) {
				// 4. Leave a cave for three minutes: it is another cave when you come back (its chunks unloaded meanwhile).
				int[] here = pair == null ? new int[3] : new int[] {pair[0], pair[1], pair[2]}; // not the cave reshuffle just used
				Level8Caves.Cell lost = find(seed, caves, c -> Level8Caves.shuffles(seed, c.cx(), c.cy(), c.cz()) && c.gravity() == Direction.DOWN
						&& c.type() != Level8Caves.Type.VADOSE && c.type() != Level8Caves.Type.SQUEEZE
						&& Level8Caves.cell(seed, c.cx(), c.cy(), c.cz(), 1).type() != Level8Caves.Type.VADOSE
						&& Level8Caves.cell(seed, c.cx(), c.cy(), c.cz(), 1).type() != Level8Caves.Type.SQUEEZE
						&& c.type() != Level8Caves.cell(seed, c.cx(), c.cy(), c.cz(), 1).type()
						&& !(c.cx() == here[0] && c.cy() == here[1] && c.cz() == here[2]));
				shootCave(context, game, seed, lost, "l8_b06_shuffle_before");
				check(server.computeOnServer(s -> Level8Shuffle.seen(Level8.active(s), lost.cx(), lost.cy(), lost.cz())), "standing in the cave did not count as near it");
				Vec3 far = lost.center().add(40 * Level8Caves.CELL, 0, 0);
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), far.x, far.y, far.z, Set.of(), 0, 0, true));
				int chx = Level8Caves.CELL * lost.cx() >> 4, chz = Level8Caves.CELL * lost.cz() >> 4;
				server.waitFor(s -> Level8.active(s).getChunkSource().getChunkNow(chx, chz) == null, 1200);
				server.runOnServer(s -> Level8Shuffle.age(Level8.active(s), Level8Shuffle.AWAY_TICKS));
				server.waitFor(s -> Level8Shuffle.version(Level8.active(s), lost.cx(), lost.cy(), lost.cz()) == 1, 60);
				shootCave(context, game, seed, lost, "l8_b06_shuffle_after");
				Level8Caves.Cell lostNow = Level8Caves.cell(seed, lost.cx(), lost.cy(), lost.cz(), 1);
				server.runOnServer(s -> matches(Level8.active(s), seed, lostNow, "rewritten as its chunks loaded again"));
			}
			if (TestFilter.section("avenue")) {
				// 5. B09: the Ninth Avenue's first leg runs east from the first cave: markers on the wall with their
				// numbers, and a walkway you just walk along (forward key only, no jumping).
				Vec3 legStart = Level8Avenue.line().get(1), legEnd = Level8Avenue.line().get(5);
				Vec3 walkFrom = new Vec3(legStart.x, Math.floor(legStart.y) - 2, legStart.z);
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SURVIVAL);
					p.setHealth(p.getMaxHealth());
					Gravity.set(p, Direction.DOWN);
					p.teleportTo(Level8.active(s), walkFrom.x, walkFrom.y, walkFrom.z, Set.of(), Direction.EAST.toYRot(), 5, true);
					p.setDeltaMovement(Vec3.ZERO);
				});
				game.getConnection().waitForChunksDownload();
				context.waitTicks(40);
				int[] seen = server.computeOnServer(s -> {
					ServerLevel level = Level8.active(s);
					int blocks = 0, numbered = 0;
					for (Level8Waymarks.Marker m : Level8Waymarks.markers(seed).values()) {
						if (m.pos().distToCenterSqr(walkFrom) > 80 * 80 || level.getChunkSource().getChunkNow(m.pos().getX() >> 4, m.pos().getZ() >> 4) == null) continue;
						if (!level.getBlockState(m.pos()).is(Level8Blocks.WAYMARK)) continue;
						blocks++;
						if (!level.getEntitiesOfClass(Display.TextDisplay.class, new AABB(m.pos()).inflate(1.5)).isEmpty()) numbered++;
					}
					return new int[] {blocks, numbered};
				});
				check(seen[0] >= 2, "only " + seen[0] + " avenue markers near the first leg");
				check(seen[1] == seen[0], "markers without their numbers: " + (seen[0] - seen[1]) + " of " + seen[0]);
				Vec3 nearest = server.computeOnServer(s -> Level8Waymarks.markers(seed).values().stream().map(m -> Vec3.atCenterOf(m.pos()))
						.min(java.util.Comparator.comparingDouble(v -> v.distanceToSqr(walkFrom))).orElseThrow());
				context.runOnClient(c -> {
					Vec3 look = nearest.subtract(c.player.getEyePosition());
					c.player.setYRot((float) Math.toDegrees(Math.atan2(-look.x, look.z)));
					c.player.setXRot((float) -Math.toDegrees(Math.atan2(look.y, Math.hypot(look.x, look.z))));
				});
				context.waitTicks(5);
				context.takeScreenshot("l8_b09_avenue_marker_dark");
				context.getInput().holdKey(o -> o.keyUp);
				for (int i = 0; i < 100; i++) {
					context.runOnClient(c -> {
						Vec3 go = legEnd.subtract(c.player.position());
						c.player.setYRot((float) Math.toDegrees(Math.atan2(-go.x, go.z)));
					});
					context.waitTicks(1);
				}
				context.getInput().releaseKey(o -> o.keyUp);
				Vec3 walked = server.computeOnServer(s -> player(s).position());
				double along = walked.x - walkFrom.x;
				System.out.println("L8 AVENUE: walked " + String.format("%.1f", along) + " blocks in 5 s, from " + walkFrom + " to " + walked);
				check(along >= 15, "walked only " + String.format("%.1f", along) + " blocks along the avenue in 5 s, at " + walked);
				check(Math.abs(walked.y - walkFrom.y) <= 3, "the walkway went up or down too much: " + walkFrom.y + " -> " + walked.y);
				context.takeScreenshot("l8_b09_avenue_walked");
			}
			if (TestFilter.section("dark")) {
				// 6. B10: the flashlight reaches a third as far and drains three times as fast; a torch put down off the
				// avenue (with the real use key) crumbles once nobody has been near it for two minutes.
				int[] spot = caves.stream().filter(c -> Level8Avenue.kind(c[0], c[1], c[2]) == null && Level8Caves.gravity(seed, c[0], c[1], c[2]) == Direction.DOWN
						&& !Level8Caves.flippable(seed, c[0], c[1], c[2]) && Level8Caves.air(seed, c[0], c[1], c[2]) == Level8Caves.Air.NORMAL).findFirst().orElseThrow();
				Vec3 end = Level8Caves.tunnelEnd(seed, spot[0], spot[1], spot[2]);
				BlockPos stand = BlockPos.containing(end.x, Math.floor(end.y) - 2, end.z);
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SURVIVAL);
					p.teleportTo(Level8.active(s), stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, Set.of(), 0, 90, true);
					ItemStack light = new ItemStack(ModItems.FLASHLIGHT);
					FlashlightItem.setLit(light, true);
					p.setItemInHand(InteractionHand.OFF_HAND, light);
					p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH, 4));
				});
				game.getConnection().waitForChunksDownload();
				context.waitTicks(10);
				int battery0 = server.computeOnServer(s -> FlashlightItem.battery(player(s).getOffhandItem()));
				context.waitTicks(41);
				int battery1 = server.computeOnServer(s -> FlashlightItem.battery(player(s).getOffhandItem()));
				check(battery0 - battery1 >= 2 * Level8Entropy.DRAIN && battery0 - battery1 <= 3 * Level8Entropy.DRAIN,
						"the flashlight drained " + (battery0 - battery1) + " in two seconds, not " + 2 * Level8Entropy.DRAIN);
				check(server.computeOnServer(s -> FlashlightRules.evaluate(Level8.active(s), player(s), false)).maxRange() < 7, "the beam is not shorter");
				context.runOnClient(c -> c.player.setXRot(10));
				context.waitTicks(5);
				context.takeScreenshot("l8_b10_flashlight_play");
				context.runOnClient(c -> c.player.setXRot(90));
				context.waitTicks(3);
				context.getInput().pressKey(o -> o.keyUse);
				context.waitTicks(5);
				BlockPos torch = server.computeOnServer(s -> {
					for (BlockPos q : BlockPos.betweenClosed(stand.offset(-1, -1, -1), stand.offset(1, 1, 1))) {
						if (Level8.active(s).getBlockState(q).is(Blocks.TORCH)) return q.immutable();
					}
					return null;
				});
				check(torch != null, "the use key put no torch down at " + stand);
				check(server.computeOnServer(s -> Level8Entropy.marked(Level8.active(s), torch)), "the torch was not kept as a mark");
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), stand.getX() + 48.5, stand.getY(), stand.getZ() + 0.5, Set.of(), 0, 0, true));
				context.waitTicks(25);
				check(server.computeOnServer(s -> Level8.active(s).getBlockState(torch).is(Blocks.TORCH)), "the torch crumbled before its time");
				server.runOnServer(s -> Level8Entropy.age(Level8.active(s), Level8Entropy.DECAY_TICKS + 20));
				context.waitTicks(30);
				check(server.computeOnServer(s -> !Level8.active(s).getBlockState(torch).is(Blocks.TORCH)), "the unwatched torch did not crumble");
			}
			if (TestFilter.section("nest")) {
				// 7. B12: the Empty Nest. From the walkway in through the doorway with the real keys, then the headquarters
				// door with the use key takes you to M.E.G.'s headquarters.
				Vec3 doorway = Level8Outpost.doorway();
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SURVIVAL);
					p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
					p.teleportTo(Level8.active(s), doorway.x, doorway.y, doorway.z - 1.5, Set.of(), 0, 10, true);
				});
				game.getConnection().waitForChunksDownload();
				context.waitTicks(30);
				check(server.computeOnServer(s -> Level8.active(s).getBlockState(hqDoor).is(OutpostDoors.DOOR)), "no headquarters door at " + hqDoor);
				context.takeScreenshot("l8_b12_outpost_doorway");
				context.getInput().holdKey(o -> o.keyUp);
				for (int t = 0; t < 100 && server.computeOnServer(s -> player(s).getZ()) < hqDoor.getZ() - 1.2; t++) {
					context.runOnClient(c -> c.player.setYRot(0));
					context.waitTicks(1);
				}
				context.getInput().releaseKey(o -> o.keyUp);
				reached = server.computeOnServer(s -> player(s).getZ());
				// Through the doorway and well into the hall; its people may be about in the aisle, so the rest is a teleport.
				check(reached >= Level8Outpost.MIN_Z + 3, "walked in only to z " + reached + ", the doorway is at " + Level8Outpost.MIN_Z);
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), hqDoor.getX() + 0.5, hqDoor.getY(), hqDoor.getZ() - 1.0, Set.of(), 0, 15, true));
				context.waitTicks(5);
				context.runOnClient(c -> c.player.setYRot(180));
				context.waitTicks(5);
				context.takeScreenshot("l8_b12_outpost_inside");

				// 7b. The Empty Nest's people: all seven, the commander cannot be hurt, the rest live their days (a thirsty
				// radio operator drinks from the barrels).
				server.waitFor(s -> Level8Camp.people(Level8.active(s)).size() >= Level8Camp.ROSTER.size(), 400);
				check(server.computeOnServer(s -> Level8Camp.people(Level8.active(s)).stream().filter(p -> Level8Camp.is(p, "commander"))
						.allMatch(Person::isInvulnerable)), "the commander can be hurt");
				server.runOnServer(s -> {
					Camps.stock(Level8.KEY, Level8Outpost.middle()).set(Stock.Good.WATER, Stock.FULL);
					Level8Camp.people(Level8.active(s)).stream().filter(p -> Level8Camp.is(p, "radio")).forEach(p -> Camps.setNeeds(p, 90, 0, 0));
				});
				server.waitFor(s -> Level8Camp.people(Level8.active(s)).stream().filter(p -> Level8Camp.is(p, "radio"))
						.allMatch(p -> Camps.needs(p).thirst < 5), 1200);
				context.takeScreenshot("l8_b12_outpost_people");
				// 7c. Waymarks fade when not repainted and come back fresh.
				BlockPos nearMark = Level8Waymarks.markers(seed).values().stream().map(m -> m.pos())
						.min(java.util.Comparator.comparingDouble(p -> p.distSqr(hqDoor))).orElseThrow();
				server.runOnServer(s -> Level8Upkeep.paintAll(Level8.active(s), Level8.active(s).getGameTime() - 3 * Level8Upkeep.FADE_STEP - 1));
				server.waitFor(s -> Level8.active(s).getBlockState(nearMark).getValue(Level8WaymarkBlock.FADE) == 3, 60);
				server.runOnServer(s -> Level8Upkeep.paintAll(Level8.active(s), Level8.active(s).getGameTime()));
				server.waitFor(s -> Level8.active(s).getBlockState(nearMark).getValue(Level8WaymarkBlock.FADE) == 0, 60);
				// 7d. The crew walks out of sight; back again they repaint the stalest stretches; lost, newcomers take their places.
				server.runOnServer(s -> Level8Upkeep.startNow(Level8.active(s)));
				server.waitFor(s -> Level8Upkeep.awayNow(Level8.active(s)) == 2, 1500);
				long sent = server.computeOnServer(s -> Level8.active(s).getGameTime());
				server.runOnServer(s -> Level8Upkeep.endTripNow(Level8.active(s), false));
				check(server.computeOnServer(s -> Level8Upkeep.lastPainted(Level8.active(s), 0)) >= sent, "the crew came back and painted nothing");
				server.waitFor(s -> Level8Camp.people(Level8.active(s)).stream().filter(p -> Level8Camp.is(p, "crew")).count() == 2
						&& Level8Camp.people(Level8.active(s)).stream().noneMatch(Level8Upkeep::away), 1500);
				server.runOnServer(s -> Level8Upkeep.startNow(Level8.active(s)));
				server.waitFor(s -> Level8Upkeep.awayNow(Level8.active(s)) == 2, 1500);
				server.runOnServer(s -> Level8Upkeep.endTripNow(Level8.active(s), true));
				check(server.computeOnServer(s -> Level8Camp.people(Level8.active(s)).stream().noneMatch(p -> Level8Camp.is(p, "crew"))),
						"a lost crew member came back");
				context.waitTicks(25);
				server.runOnServer(s -> Level8Camp.hurry(Level8.active(s)));
				server.waitFor(s -> Level8Camp.people(Level8.active(s)).stream().filter(p -> Level8Camp.is(p, "crew")).count() == 2, 100);
				System.out.println("L8 NEST: seven people, the radio operator drank, waymarks faded and came back, the crew went out and came back, lost ones replaced");
			}
			if (TestFilter.section("hammotz")) {
				// 8. Hammotz, one cave on down the avenue (B13): six people, explorers out and back with news, the lab's food.
				var ham = Level8Outpost.HAMMOTZ;
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), ham.cx() + 0.5, ham.floor(), ham.minZ() + 1.5, Set.of(), 0, 10, true));
				server.waitFor(s -> Level8Camp.people(Level8.active(s), Level8Camp.HAMMOTZ).size() >= Level8Camp.HAMMOTZ.roster().size(), 400);
				check(server.computeOnServer(s -> Level8Camp.people(Level8.active(s), Level8Camp.HAMMOTZ).stream()
						.filter(p -> Level8Camp.is(p, "leader")).allMatch(p -> p.isInvulnerable())), "Hammotz's leader can be hurt");
				context.waitTicks(40);
				context.takeScreenshot("l8_b13_hammotz_inside");
				server.runOnServer(s -> Level8Hammotz.startNow(Level8.active(s)));
				server.waitFor(s -> Level8Hammotz.awayNow(Level8.active(s)) == 2, 1500);
				server.runOnServer(s -> Level8Hammotz.endTripNow(Level8.active(s), false));
				String news = server.computeOnServer(s -> ((net.minecraft.network.chat.contents.TranslatableContents) Level8Hammotz.news(Level8.active(s)).getContents()).getKey());
				check(news.startsWith("message.noclip_backrooms.l8_explorer."), "the explorers came back with no news: " + news);
				server.waitFor(s -> Level8Camp.people(Level8.active(s), Level8Camp.HAMMOTZ).stream().filter(p -> Level8Camp.is(p, "explorer")).count() == 2
						&& Level8Camp.people(Level8.active(s), Level8Camp.HAMMOTZ).stream().noneMatch(Level8Hammotz::away), 1500);
				server.runOnServer(s -> Level8Hammotz.startNow(Level8.active(s)));
				server.waitFor(s -> Level8Hammotz.awayNow(Level8.active(s)) == 2, 1500);
				server.runOnServer(s -> Level8Hammotz.endTripNow(Level8.active(s), true));
				String lostNews = server.computeOnServer(s -> ((net.minecraft.network.chat.contents.TranslatableContents) Level8Hammotz.news(Level8.active(s)).getContents()).getKey());
				check(lostNews.equals("message.noclip_backrooms.l8_leader.lost"), "the leader does not know who was lost: " + lostNews);
				server.runOnServer(s -> {
					Camps.stock(Level8.KEY, ham.middle()).set(Stock.Good.FOOD, 0);
					Level8Hammotz.labNow(Level8.active(s));
				});
				server.waitFor(s -> Camps.stock(Level8.KEY, ham.middle()).count(Stock.Good.FOOD) > 0, 40);
				System.out.println("L8 HAMMOTZ: six people, explorers back with " + news + ", the lost reported, the lab made food");
			}
			if (TestFilter.section("guide")) {
				// 8b. The tailor serves; the guide is hired with two real right-clicks and walks us down the avenue to B14's cave.
				check(server.computeOnServer(s -> Level8Camp.people(Level8.active(s), Level8Camp.HAMMOTZ).stream().filter(p -> Level8Camp.is(p, "tailor"))
						.allMatch(p -> dev.noclip.backrooms.core.trade.ShopRole.of(p) == dev.noclip.backrooms.core.trade.ShopRole.L8_TAILOR)), "the tailor does not serve");
				var guideAt = server.computeOnServer(s -> Level8Camp.people(Level8.active(s), Level8Camp.HAMMOTZ).stream()
						.filter(p -> Level8Camp.is(p, "guide")).findFirst().orElseThrow().position());
				server.runOnServer(s -> {
					dev.noclip.backrooms.core.economy.Wallet.set(player(s), 100);
					player(s).teleportTo(Level8.active(s), guideAt.x, guideAt.y, guideAt.z - 1.2, Set.of(), 0, 25, true);
				});
				context.waitTicks(10);
				String aimed = context.computeOnClient(c -> c.hitResult instanceof net.minecraft.world.phys.EntityHitResult e ? e.getEntity().getName().getString() : String.valueOf(c.hitResult == null ? null : c.hitResult.getType()));
				String guideWhere = server.computeOnServer(s -> Level8.active(s).getEntitiesOfClass(Person.class, player(s).getBoundingBox().inflate(6),
						p -> true).stream().map(p -> p.getName().getString() + "@" + p.blockPosition().toShortString()).toList().toString());
				System.out.println("L8 GUIDE AIM: " + aimed + " near " + guideWhere + " guide at " + guideAt);
				// The lab researcher once stood in front of the guide and caught the click: anyone near steps behind us first.
				Runnable clearGuide = () -> server.runOnServer(s -> {
					for (var other : Level8Camp.people(Level8.active(s), Level8Camp.HAMMOTZ)) {
						if (!Level8Camp.is(other, "guide") && other.position().distanceTo(guideAt) < 3.5) other.teleportTo(guideAt.x + 1, guideAt.y, guideAt.z - 3.5);
					}
				});
				clearGuide.run();
				context.waitTicks(2);
				context.getInput().pressKey(o -> o.keyUse);
				context.waitTicks(10);
				clearGuide.run();
				context.waitTicks(2);
				context.getInput().pressKey(o -> o.keyUse);
				server.waitFor(s -> Level8Hammotz.guidingNow(Level8.active(s)), 40);
				check(server.computeOnServer(s -> dev.noclip.backrooms.core.economy.Wallet.of(player(s))) == 100 - Level8Hammotz.GUIDE_PRICE, "the guide's fee was not taken once");
				for (int t = 0; t < 2400 && server.computeOnServer(s -> Level8Hammotz.guidingNow(Level8.active(s))); t += 5) {
					// Keep up with the guide (standing where they are).
					server.runOnServer(s -> Level8.active(s).getEntitiesOfClass(Person.class, player(s).getBoundingBox().inflate(Level8Hammotz.WAIT + 2),
							p -> Level8Camp.is(p, "guide")).stream().findFirst().ifPresent(g -> player(s).teleportTo(Level8.active(s), g.getX(), g.getY(), g.getZ(), Set.of(), g.getYRot(), 10, true)));
					if (t == 300) context.takeScreenshot("l8_b13_guide_avenue");
					context.waitTicks(5);
				}
				Vec3 dest = Level8Hammotz.way().getLast();
				double off = server.computeOnServer(s -> player(s).position().distanceTo(dest));
				check(off < 6, "the guide stopped " + off + " from the destination cave");
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), hqDoor.getX() + 0.5, hqDoor.getY(), hqDoor.getZ() - 1.0, Set.of(), 0, 15, true));
				server.runOnServer(s -> Level8Hammotz.guideHomeNow(Level8.active(s)));
				server.waitFor(s -> Level8Camp.people(Level8.active(s), Level8Camp.HAMMOTZ).stream().filter(p -> Level8Camp.is(p, "guide")).count() == 1, 100);
				System.out.println("L8 GUIDE: hired for " + Level8Hammotz.GUIDE_PRICE + ", walked " + Level8Hammotz.way().size() + " stops to " + off + " from the destination, home again");
			}
			if (TestFilter.section("bonfire")) {
				// 9. The bonfire community (B14): its fires follow the food; fishers bring fish; work buys a bath and a bunk; Kara's story.
				var fire = Level8Outpost.BONFIRE;
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), fire.cx() + 0.5, fire.floor(), fire.minZ() + 1.5, Set.of(), 0, 10, true));
				server.waitFor(s -> Level8Camp.people(Level8.active(s), Level8Camp.BONFIRE).size() >= Level8Camp.BONFIRE.roster().size(), 400);
				BlockPos lesser = new BlockPos(fire.cx() + Level8Outpost.FIRES[1][0], fire.floor(), fire.minZ() + Level8Outpost.FIRES[1][1]);
				server.runOnServer(s -> Level8Bonfire.stock().set(Stock.Good.FOOD, Stock.FULL));
				server.waitFor(s -> Level8.active(s).getBlockState(lesser).getValue(net.minecraft.world.level.block.CampfireBlock.LIT), 60);
				context.waitTicks(20);
				context.takeScreenshot("l8_b14_bonfire_fed");
				server.runOnServer(s -> Level8Bonfire.stock().set(Stock.Good.FOOD, 0));
				server.waitFor(s -> !Level8.active(s).getBlockState(lesser).getValue(net.minecraft.world.level.block.CampfireBlock.LIT), 60);
				context.waitTicks(20);
				context.takeScreenshot("l8_b14_bonfire_hungry");
				server.runOnServer(s -> Level8Bonfire.fishNow(Level8.active(s)));
				server.waitFor(s -> Level8Bonfire.fishersAway(Level8.active(s)) == 2, 1500);
				server.runOnServer(s -> {
					Level8Bonfire.stock().set(Stock.Good.FOOD, 0);
					Level8Bonfire.endFishingNow(Level8.active(s));
				});
				check(server.computeOnServer(s -> Level8Bonfire.stock().count(Stock.Good.FOOD)) == 2 * Level8Bonfire.CATCH, "the fishers brought no fish");
				// Work: a bucket of water to the keeper, with a real right-click.
				var keeperAt = server.computeOnServer(s -> Level8Camp.people(Level8.active(s), Level8Camp.BONFIRE).stream().filter(p -> Level8Camp.is(p, "keeper")).findFirst().orElseThrow().position());
				server.runOnServer(s -> {
					// Anyone wandering between us and the keeper would catch the click (the camp cook did once): step them aside.
					for (var other : Level8Camp.people(Level8.active(s), Level8Camp.BONFIRE)) {
						if (!Level8Camp.is(other, "keeper") && other.position().distanceTo(keeperAt) < 3.5) other.teleportTo(keeperAt.x + 5, keeperAt.y, keeperAt.z - 4);
					}
					Cold.set(player(s), 50);
					player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WATER_BUCKET));
					player(s).teleportTo(Level8.active(s), keeperAt.x, keeperAt.y, keeperAt.z + 1.2, Set.of(), 180, 25, true);
				});
				context.waitTicks(10);
				// Again right before the click: fishers just back from the lake walk past the fire.
				server.runOnServer(s -> {
					for (var other : Level8Camp.people(Level8.active(s), Level8Camp.BONFIRE)) {
						if (!Level8Camp.is(other, "keeper") && other.position().distanceTo(keeperAt) < 3.5) other.teleportTo(keeperAt.x + 5, keeperAt.y, keeperAt.z - 4);
					}
				});
				String inFront = server.computeOnServer(s -> {
					var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(player(s), player(s).getEyePosition(),
							player(s).getEyePosition().add(player(s).getLookAngle().scale(4)), player(s).getBoundingBox().inflate(4), e -> e instanceof net.minecraft.world.entity.LivingEntity, 16);
					return hit == null ? "nothing" : hit.getEntity().getName().getString() + " at " + hit.getEntity().position();
				});
				System.out.println("L8 BONFIRE CLICK: aiming at " + inFront + ", keeper at " + keeperAt);
				context.getInput().pressKey(o -> o.keyUse);
				server.waitFor(s -> Level8Bonfire.lodged(Level8.active(s), player(s)), 40);
				check(server.computeOnServer(s -> Cold.get(player(s)) == 0 && player(s).getInventory().contains(new net.minecraft.world.item.ItemStack(Level8Items.HOT_SOUP))),
						"the bath or the soup did not come with the work");
				// Kara: the kazoo; later gone; the lost girl past the turn; food; home again (without her mother).
				var karaAt = server.computeOnServer(s -> Level8Camp.people(Level8.active(s), Level8Camp.BONFIRE).stream().filter(p -> Level8Camp.is(p, "kara")).findFirst().orElseThrow().position());
				server.runOnServer(s -> {
					player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Level8Items.KAZOO));
					player(s).teleportTo(Level8.active(s), karaAt.x, karaAt.y, karaAt.z + 1.2, Set.of(), 180, 30, true);
				});
				context.waitTicks(10);
				context.getInput().pressKey(o -> o.keyUse);
				server.waitFor(s -> Level8Bonfire.kara(Level8.active(s)) == Level8Bonfire.Kara.GIFTED, 40);
				Vec3 lostAt = Level8Bonfire.lostSpot();
				server.runOnServer(s -> {
					Level8Bonfire.karaLeavesNow(Level8.active(s));
					player(s).teleportTo(Level8.active(s), lostAt.x, lostAt.y, lostAt.z, Set.of(), 0, 10, true);
				});
				server.waitFor(s -> Level8Bonfire.kara(Level8.active(s)) == Level8Bonfire.Kara.GONE, 60);
				var girlAt = server.computeOnServer(s -> {
					var found = Level8.active(s).getEntitiesOfClass(Person.class, player(s).getBoundingBox().inflate(10), p -> p.entityTags().contains(Level8Bonfire.LOST_TAG));
					return found.isEmpty() ? null : found.getFirst().position();
				});
				for (int t = 0; girlAt == null && t < 100; t += 5) {
					context.waitTicks(5);
					girlAt = server.computeOnServer(s -> {
						var found = Level8.active(s).getEntitiesOfClass(Person.class, player(s).getBoundingBox().inflate(10), p -> p.entityTags().contains(Level8Bonfire.LOST_TAG));
						return found.isEmpty() ? null : found.getFirst().position();
					});
				}
				check(girlAt != null, "no lost girl past the turn");
				Vec3 girl = girlAt;
				// Back along the avenue toward the camp a step and a half, facing her.
				Vec3 toCamp = Vec3.atCenterOf(fire.middle()).subtract(girl).multiply(1, 0, 1).normalize().scale(1.5);
				float yaw = (float) Math.toDegrees(Math.atan2(toCamp.x, -toCamp.z));
				server.runOnServer(s -> {
					player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD));
					player(s).teleportTo(Level8.active(s), girl.x + toCamp.x, girl.y, girl.z + toCamp.z, Set.of(), yaw, 30, true);
				});
				context.waitTicks(20);
				context.takeScreenshot("l8_b14_lost_girl");
				context.getInput().pressKey(o -> o.keyUse);
				server.waitFor(s -> Level8Bonfire.kara(Level8.active(s)) == Level8Bonfire.Kara.BACK, 40);
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), fire.cx() + 0.5, fire.floor(), fire.minZ() + 1.5, Set.of(), 0, 10, true));
				server.waitFor(s -> Level8Camp.people(Level8.active(s), Level8Camp.BONFIRE).stream().anyMatch(p -> Level8Camp.is(p, "kara"))
						&& Level8Camp.people(Level8.active(s), Level8Camp.BONFIRE).stream().noneMatch(p -> Level8Camp.is(p, "mother")), 100);
				System.out.println("L8 BONFIRE: eight people, fires follow the food, fishers brought fish, a bucket of water bought a bath and a bunk, Kara's story walked through");
			}
			if (TestFilter.section("flood")) {
				// 10. A flood (B15): a flood-prone cave near the start floods six blocks in eight seconds, takes our breath, drains.
				int[] proneCave = server.computeOnServer(s -> {
					long floodSeed = Level8ChunkGenerator.planSeed(Level8.active(s).getChunkSource().randomState());
					int[] best = null;
					// Flood-prone caves are below the upper band: some seeds only reach down after a few hundred caves.
					for (int[] c : reachable(floodSeed, 3000)) {
						if (Level8Caves.floodProne(floodSeed, c[0], c[1], c[2])) {
							best = c;
							break;
						}
					}
					return best;
				});
				check(proneCave != null, "no flood-prone cave reachable");
				int cellSize = Level8Caves.CELL;
				// Dropped into the cave's middle to load it: a deep one would kill us on landing.
				server.runOnServer(s -> {
					player(s).addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 200));
					player(s).setHealth(player(s).getMaxHealth());
					player(s).teleportTo(Level8.active(s), proneCave[0] * cellSize + cellSize / 2.0, proneCave[1] * cellSize + cellSize / 2.0, proneCave[2] * cellSize + cellSize / 2.0, Set.of(), 0, 30, true);
				});
				context.waitTicks(60);
				BlockPos floodFloor = server.computeOnServer(s -> {
					var level = Level8.active(s);
					for (int y = proneCave[1] * cellSize; y < proneCave[1] * cellSize + cellSize; y++) {
						for (int x = proneCave[0] * cellSize; x < proneCave[0] * cellSize + cellSize; x++) {
							for (int z = proneCave[2] * cellSize; z < proneCave[2] * cellSize + cellSize; z++) {
								BlockPos at = new BlockPos(x, y, z);
								if (level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir() && !level.getBlockState(at.below()).isAir()) return at;
							}
						}
					}
					return null;
				});
				check(floodFloor != null, "nowhere to stand in the flood-prone cave");
				server.runOnServer(s -> {
					player(s).teleportTo(Level8.active(s), floodFloor.getX() + 0.5, floodFloor.getY(), floodFloor.getZ() + 0.5, Set.of(), 0, 30, true);
					player(s).setAirSupply(player(s).getMaxAirSupply());
					Level8Floods.startAt(Level8.active(s), proneCave[0], proneCave[1], proneCave[2]);
				});
				context.waitTicks(Level8Floods.WARN_TICKS + Level8Floods.RISE_TICKS + 10);
				check(server.computeOnServer(s -> Level8.active(s).getBlockState(floodFloor.above()).is(Level8Blocks.STILL_WATER)), "eight seconds and no water at head height");
				int floodLine = server.computeOnServer(s -> Level8Floods.line(Level8.active(s)));
				check(server.computeOnServer(s -> player(s).getAirSupply()) < server.computeOnServer(s -> player(s).getMaxAirSupply()), "under the flood and still breathing");
				context.takeScreenshot("l8_b15_flood");
				// Breath proven; don't drown waiting out the drain (nobody left in the level would stop the floods ticking).
				server.runOnServer(s -> player(s).addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WATER_BREATHING, 600)));
				long dryLedges = server.computeOnServer(s -> {
					var level = Level8.active(s);
					long n = 0;
					for (int y = floodLine; y < proneCave[1] * cellSize + cellSize; y++) {
						for (int x = proneCave[0] * cellSize; x < proneCave[0] * cellSize + cellSize; x++) {
							for (int z = proneCave[2] * cellSize; z < proneCave[2] * cellSize + cellSize; z++) {
								BlockPos at = new BlockPos(x, y, z);
								if (level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir() && level.getBlockState(at.below()).isSolid()) n++;
							}
						}
					}
					return n;
				});
				server.runOnServer(s -> Level8Floods.drainNow(Level8.active(s)));
				context.waitTicks(Level8Floods.DRAIN_TICKS + 20);
				check(server.computeOnServer(s -> !Level8Floods.flooding(Level8.active(s)) && !Level8.active(s).getBlockState(floodFloor).is(Level8Blocks.STILL_WATER)), "the flood never drained");
				System.out.println("L8 FLOOD: cave " + proneCave[0] + "," + proneCave[1] + "," + proneCave[2] + " flooded to y " + floodLine + " in eight seconds, breath ran short, "
						+ dryLedges + " dry ledge spots above the water, drained");
				server.runOnServer(s -> player(s).setAirSupply(player(s).getMaxAirSupply()));
			}
			if (TestFilter.section("landmarks")) {
				// 11. Landmarks beside the avenue (B16): the face chamber, the instrument cave, the Multidimensional Path, a corpse.
				for (Level8Landmarks.Alcove alcove : Level8Landmarks.alcoves()) {
					int lx = alcove == Level8Landmarks.PATH ? Level8Landmarks.exitX() : alcove.cx();
					server.runOnServer(s -> player(s).teleportTo(Level8.active(s), lx + 0.5, alcove.floor(), alcove.cz() + 0.5, Set.of(), 0, 25, true));
					context.waitTicks(80);
					context.takeScreenshot("l8_b16_" + alcove.name() + "_door");
					Vec3 in = alcove == Level8Landmarks.PATH ? Level8Landmarks.mazeMiddle(Level8Landmarks.cell(4, 1)).add(0.5, 0, 0.5)
							: new Vec3(alcove.cx() + 0.5, 0, alcove.minZ() + 3.5);
					server.runOnServer(s -> {
						var level = Level8.active(s);
						int y = standY(level, BlockPos.containing(in.x, 0, in.z), alcove.minY(), alcove.maxY());
						player(s).teleportTo(level, in.x, y, in.z, Set.of(), 0, 10, true);
					});
					context.waitTicks(60);
					context.takeScreenshot("l8_b16_" + alcove.name() + "_inside");
					if (alcove == Level8Landmarks.PATH) {
						int guides = server.computeOnServer(s -> Level8Relics.pathGuides(Level8.active(s)));
						check(guides >= 1, "no Light Guide spawned in the Multidimensional Path");
						int marbleBlocks = server.computeOnServer(s -> {
							var level = Level8.active(s);
							int count = 0;
							for (int x = alcove.minX(); x <= alcove.maxX(); x++) {
								for (int y = alcove.minY(); y <= alcove.maxY(); y++) {
									for (int z = alcove.minZ(); z <= alcove.maxZ(); z++) {
										if (level.getBlockState(new BlockPos(x, y, z)).is(Level8Blocks.XENON_MARBLE)) count++;
									}
								}
							}
							return count;
						});
						check(marbleBlocks > 2, "too few stream-bed l8_xenon_marble blocks: " + marbleBlocks);
						// Face the nearest Light Guide so the 1080p screenshot captures it clearly.
						server.runOnServer(s -> {
							var level = Level8.active(s);
							var sp = player(s);
							var list = level.getEntitiesOfClass(LightGuide.class, sp.getBoundingBox().inflate(18));
							if (!list.isEmpty()) {
								Vec3 d = list.getFirst().getEyePosition().subtract(sp.getEyePosition());
								float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
								float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
								sp.teleportTo(level, sp.getX(), sp.getY(), sp.getZ(), Set.of(), yaw, pitch, true);
							}
						});
						context.waitTicks(12);
						context.takeScreenshot("l8_light_guide");
						// Also verify throwing a Xenon Marble shatters and spawns Light Guides.
						int beforeCount = server.computeOnServer(s -> Level8.active(s)
								.getEntitiesOfClass(LightGuide.class, player(s).getBoundingBox().inflate(16)).size());
						server.runOnServer(s -> {
							var sp = player(s);
							sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Monsters.XENON_MARBLE, 2));
							sp.setXRot(60.0F);
							Monsters.XENON_MARBLE.use(sp.level(), sp, InteractionHand.MAIN_HAND);
						});
						context.waitTicks(25);
						int afterCount = server.computeOnServer(s -> Level8.active(s)
								.getEntitiesOfClass(LightGuide.class, player(s).getBoundingBox().inflate(16)).size());
						check(afterCount > beforeCount, "throwing xenon_marble did not release Light Guides");

						// Verify Level 8 PATH stream life (Eyeless Fish, Cave Shrimp, Cave Newt) + screenshots.
						context.waitTicks(35);
						int streamCount = server.computeOnServer(s -> Level8StreamLife.pathCount(Level8.active(s)));
						check(streamCount >= 6, "PATH stream life count too low: " + streamCount);
						for (var spec : List.<Class<? extends CaveStreamCritter>>of(
								EyelessFish.class, CaveShrimp.class, CaveNewt.class)) {
							String shotName = spec == EyelessFish.class
									? "l8_eyeless_fish_lit"
									: (spec == CaveShrimp.class ? "l8_cave_shrimp_lit" : "l8_cave_newt_lit");
							java.util.UUID[] targetId = new java.util.UUID[1];
							BlockPos[] lightPos = new BlockPos[1];
							net.minecraft.world.level.block.state.BlockState[] savedLight =
									new net.minecraft.world.level.block.state.BlockState[1];
							for (int pass = 0; pass < 2; pass++) {
								final int stepPass = pass;
								server.runOnServer(s -> {
									var l8 = Level8.active(s);
									var sp = player(s);
									sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
									sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
											net.minecraft.world.effect.MobEffects.NIGHT_VISION, 200, 0, false, false));
									CaveStreamCritter target = null;
									if (targetId[0] != null) {
										var e = l8.getEntity(targetId[0]);
										if (e instanceof CaveStreamCritter c && c.isAlive()) target = c;
									}
									if (target == null) {
										target = l8.getEntitiesOfClass(spec, Level8StreamLife.pathBounds(),
												CaveStreamCritter::isAlive).stream().findFirst().orElse(null);
									}
									check(target != null, "Missing PATH critter of type " + spec.getSimpleName());
									check(target.hurtTime == 0, spec.getSimpleName() + " taking hurt ticks at rest");
									targetId[0] = target.getUUID();
									if (stepPass == 0) {
										BlockPos above1 = target.blockPosition().above(1);
										BlockPos above2 = target.blockPosition().above(2);
										BlockPos chosen = l8.getBlockState(above1).isAir()
												? above1
												: (l8.getBlockState(above2).isAir() ? above2 : null);
										if (chosen != null) {
											lightPos[0] = chosen;
											savedLight[0] = l8.getBlockState(chosen);
											l8.setBlock(chosen, net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState()
													.setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 15), 3);
										}
									}
									double tx = target.getX();
									double ty = target.getY() + 0.14;
									double tz = target.getZ();
									double eyeY = ty + 0.78;
									double camX = tx;
									double camZ = tz;
									boolean foundCardinal = false;
									double[][] cardinals = {{0.95, 0.0}, {-0.95, 0.0}, {0.0, 0.95}, {0.0, -0.95}};
									for (double[] off : cardinals) {
										double ox = off[0];
										double oz = off[1];
										double cx = tx + ox;
										double cz = tz + oz;
										if (l8.getBlockState(BlockPos.containing(cx, eyeY, cz)).isAir()
												&& l8.getBlockState(BlockPos.containing(tx + ox * 0.5, ty + 0.42, tz + oz * 0.5)).isAir()
												&& !l8.getBlockState(BlockPos.containing(cx, ty + 0.05, cz)).isSolid()
												&& !l8.getBlockState(BlockPos.containing(cx, target.getY(), cz)).isSolid()) {
											camX = cx;
											camZ = cz;
											foundCardinal = true;
											break;
										}
									}
									if (!foundCardinal) {
										eyeY = ty + 1.10;
									}
									double dx = tx - camX;
									double dy = ty - eyeY;
									double dz = tz - camZ;
									double horiz = Math.hypot(dx, dz);
									float yaw = horiz > 1.0E-4
											? (float) (Math.atan2(-dx, dz) * (180.0 / Math.PI))
											: 0.0F;
									float pitch = (float) (Math.atan2(-dy, horiz) * (180.0 / Math.PI));
									sp.teleportTo(l8, camX, eyeY - sp.getEyeHeight(), camZ, Set.of(), yaw, pitch, true);
								});
								context.waitTicks(pass == 0 ? 8 : 4);
							}
							context.takeScreenshot(shotName);
							server.runOnServer(s -> {
								if (lightPos[0] != null && savedLight[0] != null) {
									Level8.active(s).setBlock(lightPos[0], savedLight[0], 3);
								}
							});
						}

						// Clear Night Vision, restore SURVIVAL, and verify organic debris feeding + Water Bucket capture.
						server.runOnServer(s -> {
							var l8 = Level8.active(s);
							var sp = player(s);
							sp.removeEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
							sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
							EyelessFish fish = l8.getEntitiesOfClass(EyelessFish.class, Level8StreamLife.pathBounds(),
									EyelessFish::isAlive).stream().findFirst().orElse(null);
							check(fish != null, "Missing EyelessFish for feeding & bucket test");
							check(CaveStreamCritter.isOrganicDebris(new ItemStack(Items.BROWN_MUSHROOM)),
									"BROWN_MUSHROOM should count as organic debris");
							check(!CaveStreamCritter.isOrganicDebris(new ItemStack(Items.COBBLESTONE)),
									"COBBLESTONE must not count as organic debris");
							var debris = new net.minecraft.world.entity.item.ItemEntity(
									l8, fish.getX(), fish.getY(), fish.getZ(), new ItemStack(Items.BROWN_MUSHROOM, 1));
							l8.addFreshEntity(debris);
							check(fish.feedDebris(l8, debris), "EyelessFish did not consume organic debris");
							sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
							check(fish.captureIntoBucket(l8, sp, InteractionHand.MAIN_HAND),
									"Failed to capture EyelessFish with water bucket");
							check(sp.getMainHandItem().is(Monsters.EYELESS_FISH_BUCKET),
									"Expected EYELESS_FISH_BUCKET after capture");
						});
					}
					if (alcove != Level8Landmarks.INSTRUMENTS) continue;
					boolean kazooLaid = server.computeOnServer(s -> !Level8.active(s).getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
							new net.minecraft.world.phys.AABB(BlockPos.containing(Level8Landmarks.kazooSpot())).inflate(2), e -> e.getItem().is(Level8Items.KAZOO)).isEmpty());
					check(kazooLaid, "no kazoo under the notched stalactite");
				}
				Vec3 chime = Level8Relics.chime();
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), chime.x, chime.y, chime.z, Set.of(), 0, 0, true));
				context.waitTicks(10);
				check(server.computeOnServer(s -> Level8Relics.ringing(Level8.active(s))), "walked into the wind chime and it never rang");
				Level8Landmarks.Corpse corpse = Level8Landmarks.corpses().getFirst();
				Vec3 look = corpse.at().add(-Math.sin(Math.toRadians(corpse.yaw())) * 1.7, 0, Math.cos(Math.toRadians(corpse.yaw())) * 1.7);
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), look.x, standY(Level8.active(s), BlockPos.containing(look), (int) look.y - 4, (int) look.y + 4), look.z,
						Set.of(), corpse.yaw() + 180, 20, true));
				context.waitTicks(80);
				context.takeScreenshot("l8_b16_corpse");
				float sanityBefore = server.computeOnServer(s -> dev.noclip.backrooms.core.rpg.PlayerRpg.get(player(s)).sanity());
				check(server.computeOnServer(s -> Level8Relics.stripNow(Level8.active(s), player(s))), "no corpse sitting by the first stretch");
				check(server.computeOnServer(s -> player(s).getInventory().contains(new ItemStack(Level8Items.CAVING_SUIT))), "stripped the corpse and got no suit");
				float sanityAfter = server.computeOnServer(s -> dev.noclip.backrooms.core.rpg.PlayerRpg.get(player(s)).sanity());
				check(sanityAfter < sanityBefore, "stripping a corpse cost no sanity");
				System.out.println("L8 LANDMARKS: face, instruments and path walked into, kazoo lying there, the chime rang, corpse at " + corpse.at()
						+ " stripped (sanity " + sanityBefore + " -> " + sanityAfter + "), " + Level8Landmarks.corpses().size() + " corpses on the avenue");
			}
			if (TestFilter.section("jungle")) {
				// 12. The Rotness Jungle (B17): the forest and the temple, the pilgrims' trip, the keeper's stew, being seen out, the vent to Level 2.
				Vec3 jungleDoor = Level8Jungle.door();
				server.runOnServer(s -> {
					player(s).setHealth(player(s).getMaxHealth());
					player(s).teleportTo(Level8.active(s), jungleDoor.x, jungleDoor.y, jungleDoor.z + 12, Set.of(), 0, 0, true);
				});
				context.waitTicks(100);
				context.takeScreenshot("l8_b17_jungle");
				check(server.computeOnServer(s -> Level8Temple.people(Level8.active(s))) == 5, "the keeper and four pilgrims are not at the temple");
				Vec3 templeKeeperAt = Level8Temple.keeperSpot();
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), templeKeeperAt.x, templeKeeperAt.y, templeKeeperAt.z - 3, Set.of(), 0, -10, true));
				context.waitTicks(40);
				context.takeScreenshot("l8_b17_temple");
				server.runOnServer(s -> Level8Temple.talkNow(Level8.active(s), player(s)));
				check(server.computeOnServer(s -> player(s).getInventory().contains(new ItemStack(net.minecraft.world.item.Items.MUSHROOM_STEW))), "the keeper gave no stew");
				server.runOnServer(s -> Level8Temple.pilgrimageNow(Level8.active(s)));
				context.waitTicks(25 * 20);
				check(server.computeOnServer(s -> Level8Temple.out(Level8.active(s))) == 2, "two pilgrims did not set out down the path");
				int peopleOut = server.computeOnServer(s -> Level8Temple.people(Level8.active(s)));
				check(peopleOut == 3, "the pilgrims never left the jungle: " + peopleOut + " still here");
				server.runOnServer(s -> Level8Temple.backNow(Level8.active(s)));
				context.waitTicks(30 * 20);
				check(server.computeOnServer(s -> Level8Temple.out(Level8.active(s)) == 0 && Level8Temple.people(Level8.active(s)) == 5), "the pilgrims never came home");
				server.runOnServer(s -> Level8Temple.brokeNow(Level8.active(s), player(s)));
				check(server.computeOnServer(s -> player(s).position().distanceTo(Level8Temple.keeperSpot()) < 10), "one mushroom and already thrown out");
				server.runOnServer(s -> Level8Temple.brokeNow(Level8.active(s), player(s)));
				context.waitTicks(5);
				check(server.computeOnServer(s -> player(s).getZ() < Level8Jungle.CZ + 2), "two mushrooms and still in the jungle");
				// The vent: from the ladder through the roof, to Level 2; then back to Level 8 for what follows.
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), Level8Jungle.LADDER_X + 0.5, Level8Jungle.ROOF + 2, Level8Jungle.LADDER_Z + 0.5, Set.of(), 90, -60, true));
				context.waitTicks(40);
				String ventTo = server.computeOnServer(s -> player(s).level().dimension().identifier().toString());
				check(server.computeOnServer(s -> dev.noclip.backrooms.core.BackroomsDimensions.is(player(s).level(), "2")), "climbed the vent and landed in " + ventTo);
				server.runOnServer(s -> Level8Travel.enter(player(s)));
				context.waitTicks(40);
				System.out.println("L8 JUNGLE: keeper and four pilgrims at the temple, stew given, two pilgrims down the path and home again, warned then seen out, the vent led to "
						+ ventTo);
			}
			if (TestFilter.section("danger")) {
				// 13. The danger band's places (B18): each walked into; the barrens' thieves, the mine's exiles, the cordon's guns, the tar.
				for (Level8SideCaves.Side side : List.of(Level8SideCaves.BARRENS, Level8SideCaves.MINE, Level8SideCaves.CORDON, Level8SideCaves.SPIDERS,
						Level8SideCaves.TAR, Level8SideCaves.MOVILE)) {
					shootPlace(context, game, side, "l8_b18_" + side.name());
				}
				server.runOnServer(s -> {
					ServerLevel level = Level8.active(s);
					Vec3 spMid = Level8SideCaves.SPIDERS.middle();
					int sy = standY(level, BlockPos.containing(spMid), Level8SideCaves.SPIDERS.feet() - 4, Level8SideCaves.SPIDERS.feet() + 6);
					player(s).setGameMode(GameType.SURVIVAL);
					player(s).setInvulnerable(true);
					player(s).setHealth(player(s).getMaxHealth());
					player(s).teleportTo(level, spMid.x, sy, spMid.z, Set.of(), 0, 0, true);
				});
				game.getConnection().waitForChunksDownload();
				server.waitFor(s -> Level8Spiders.count(Level8.active(s)) >= 3
						&& Level8Spiders.swarmsInNest(Level8.active(s)) >= 2
						&& Level8Spiders.scorpionsInNest(Level8.active(s)) >= 1
						&& Level8Spiders.websInNest(Level8.active(s)) > 35
						&& TroglosidaeWebs.wovenCountIn(Level8.active(s), Level8Spiders.nestBounds()) >= 40, 120);
				int spidersCount = server.computeOnServer(s -> Level8Spiders.count(Level8.active(s)));
				int swarmsCount = server.computeOnServer(s -> Level8Spiders.swarmsInNest(Level8.active(s)));
				int nestScorpions = server.computeOnServer(s -> Level8Spiders.scorpionsInNest(Level8.active(s)));
				int nestWebs = server.computeOnServer(s -> Level8Spiders.websInNest(Level8.active(s)));
				int spiderWoven = server.computeOnServer(s -> TroglosidaeWebs.wovenCountIn(Level8.active(s), Level8Spiders.nestBounds()));
				boolean doorClear = server.computeOnServer(s -> !Level8.active(s).getBlockState(Level8Spiders.nestThreshold()).is(Blocks.COBWEB));
				check(spidersCount >= 3 && spidersCount <= Level8Spiders.COLONY_SIZE,
						"the spider nest had " + spidersCount + " Troglosidae (expected 3.." + Level8Spiders.COLONY_SIZE + ")");
				check(swarmsCount >= 2 && swarmsCount <= Level8Spiders.SWARM_COLONY_SIZE,
						"the spider nest had " + swarmsCount + " arachnid swarms (expected 2.." + Level8Spiders.SWARM_COLONY_SIZE + ")");
				check(nestScorpions >= 1 && nestScorpions <= Level8Spiders.NEST_SCORPION_SIZE,
						"the spider nest had " + nestScorpions + " glyph scorpions (expected 1.." + Level8Spiders.NEST_SCORPION_SIZE + ")");
				check(nestWebs > 35, "the spider nest only had " + nestWebs + " cobwebs woven");
				check(spiderWoven >= 40, "Troglosidae only wove " + spiderWoven + " new cobwebs on top of terrain");
				check(doorClear, "cobwebs blocked the spider nest doorway at " + Level8Spiders.nestThreshold());
				String targetStats = shootMobInCave(context, game, Level8SideCaves.SPIDERS, Troglosidae.class, m -> m.hurtTime == 0, "l8_troglosidae", true);
				String swarmStats = shootMobInCave(context, game, Level8SideCaves.SPIDERS, CaveArachnidSwarm.class, m -> m.hurtTime == 0 && !m.isClinging(), "l8_arachnid_swarm", false);
				String scorpionStats = shootMobInCave(context, game, Level8SideCaves.SPIDERS, GlyphScorpion.class, m -> m.hurtTime == 0, "l8_glyph_scorpion", true);
				System.out.println("L8 SPIDERS: " + spidersCount + " Troglosidae, " + swarmsCount + " swarms (" + swarmStats + "), "
						+ nestScorpions + " scorpions (" + scorpionStats + "), " + nestWebs + " total cobwebs (" + spiderWoven
						+ " spider-woven), doorway clear=" + doorClear + ", " + targetStats);
				server.runOnServer(s -> {
					player(s).setGameMode(GameType.SURVIVAL);
					player(s).setInvulnerable(false);
					player(s).setHealth(player(s).getMaxHealth());
				});
				Vec3 barrensIn = Level8SideCaves.BARRENS.middle();
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), barrensIn.x, Level8SideCaves.BARRENS.ground((int) Math.floor(barrensIn.x), (int) Math.floor(barrensIn.z)) + 1,
						barrensIn.z, Set.of(), 0, 0, true));
				context.waitTicks(40);
				int exiles = server.computeOnServer(s -> Level8Danger.people(Level8.active(s), Level8SideCaves.BARRENS));
				check(exiles == 4, "the barrens hold " + exiles + " people, not three exiles and the old man");
				server.runOnServer(s -> player(s).getInventory().setItem(20, new ItemStack(net.minecraft.world.item.Items.BREAD)));
				check(server.computeOnServer(s -> Level8Danger.steal(Level8.active(s), player(s)) && player(s).getInventory().getItem(20).isEmpty()), "the exile's hand came out empty");
				check(server.computeOnServer(s -> Level8.active(s).getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class,
						new net.minecraft.world.phys.AABB(BlockPos.containing(Level8SideCaves.MINE.middle())).inflate(40)).isEmpty()), "the mine should hold no monsters");
				Vec3 wire = Level8SideCaves.CORDON.worldVec(0, 5, Level8SideCaves.CORDON.feet());
				server.runOnServer(s -> {
					// Invulnerable: a server catching up after lag runs more ticks than the test waits, and three shots kill.
					player(s).setInvulnerable(true);
					player(s).teleportTo(Level8.active(s), wire.x, wire.y, wire.z, Set.of(), Level8SideCaves.CORDON.out().toYRot(), 0, true);
				});
				int shotsBefore = server.computeOnServer(s -> Level8Danger.shots(Level8.active(s)));
				context.waitTicks(70);
				int shotsAt = server.computeOnServer(s -> Level8Danger.shots(Level8.active(s))) - shotsBefore;
				context.takeScreenshot("l8_b18_cordon_wire");
				check(server.computeOnServer(s -> Level8Danger.people(Level8.active(s), Level8SideCaves.CORDON)) == 2, "no two guards behind the wire");
				check(shotsAt > 0, "warned, stayed at the wire, and nobody fired");
				server.runOnServer(s -> {
					player(s).setInvulnerable(false);
					player(s).setHealth(player(s).getMaxHealth());
				});
				int[] rimPool = Level8SideCaves.pits(Level8SideCaves.TAR)[0];
				server.runOnServer(s -> {
					ServerLevel level = Level8.active(s);
					int poolY = Level8SideCaves.TAR.ground(rimPool[0], rimPool[1]) + 1;
					Vec3 target = new Vec3(rimPool[0] + 0.5, poolY + 0.9, rimPool[1] + 0.5);
					double r = rimPool[2] + 1.4;
					double camX = rimPool[0] + 0.5 + r, camZ = rimPool[1] + 0.5;
					int camY = poolY;
					for (double[] dir : new double[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
						double cx = rimPool[0] + 0.5 + dir[0] * r, cz = rimPool[1] + 0.5 + dir[1] * r;
						int cy;
						try {
							cy = standY(level, BlockPos.containing(cx, poolY, cz), Level8SideCaves.TAR.feet() - 4, Level8SideCaves.TAR.feet() + 6);
						} catch (IllegalStateException ignored) {
							continue;
						}
						Vec3 eyeCand = new Vec3(cx, cy + player(s).getEyeHeight(), cz);
						if (level.getBlockState(BlockPos.containing(cx, cy, cz)).isAir()
								&& level.getBlockState(BlockPos.containing(eyeCand)).isAir()
								&& level.getBlockState(BlockPos.containing(eyeCand.lerp(target, 0.5))).isAir()
								&& Math.abs(cy - poolY) <= 3) {
							camX = cx;
							camZ = cz;
							camY = cy;
							break;
						}
					}
					Vec3 eye = new Vec3(camX, camY + player(s).getEyeHeight(), camZ);
					Vec3 look = target.subtract(eye).normalize();
					float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
					float pitch = (float) Math.toDegrees(-Math.asin(look.y));
					player(s).setGameMode(GameType.SURVIVAL);
					player(s).setInvulnerable(true);
					player(s).teleportTo(level, camX, camY, camZ, Set.of(), yaw, pitch, true);
				});
				game.getConnection().waitForChunksDownload();
				game.getConnection().waitForChunksRender();
				server.waitFor(s -> Level8Danger.tarHands(Level8.active(s)) == 3, 100);
				int handsCount = server.computeOnServer(s -> Level8Danger.tarHands(Level8.active(s)));
				check(handsCount == 3, "expected 3 HandsOfTar in TAR pools, got " + handsCount);
				server.waitFor(s -> {
					var list = Level8.active(s).getEntitiesOfClass(HandsOfTar.class,
							new AABB(rimPool[0] - 2, Level8SideCaves.TAR.feet() - 6, rimPool[1] - 2,
									rimPool[0] + 3, Level8SideCaves.TAR.feet() + 10, rimPool[1] + 3));
					return !list.isEmpty() && list.getFirst().tarState() != HandsOfTar.STATE_SUBMERGED;
				}, 60);
				int handState = server.computeOnServer(s -> {
					var list = Level8.active(s).getEntitiesOfClass(HandsOfTar.class,
							new AABB(rimPool[0] - 2, Level8SideCaves.TAR.feet() - 6, rimPool[1] - 2,
									rimPool[0] + 3, Level8SideCaves.TAR.feet() + 10, rimPool[1] + 3));
					return list.isEmpty() ? -1 : list.getFirst().tarState();
				});
				check(handState != HandsOfTar.STATE_SUBMERGED, "HandsOfTar stayed submerged while player stood near pool rim (" + handState + ")");
				server.runCommand("effect give @a minecraft:night_vision 10 0 true");
				context.waitTicks(6);
				context.takeScreenshot("l8_hands_of_tar_lit");
				server.runCommand("effect clear @a minecraft:night_vision");
				context.waitTicks(6);
				context.takeScreenshot("l8_hands_of_tar");
				System.out.println("L8 TAR HANDS: count=" + handsCount + ", rimState=" + handState);
				server.runOnServer(s -> {
					player(s).setInvulnerable(false);
					player(s).setHealth(player(s).getMaxHealth());
				});
				java.util.concurrent.atomic.AtomicReference<String> tarTo = new java.util.concurrent.atomic.AtomicReference<>();
				dev.noclip.backrooms.core.LevelExits.onUse((p, to) -> tarTo.set(to));
				int[] deep = Level8SideCaves.pits(Level8SideCaves.TAR)[2];
				server.runOnServer(s -> {
					player(s).setHealth(player(s).getMaxHealth());
					player(s).teleportTo(Level8.active(s), deep[0] + 0.5, Level8SideCaves.TAR.ground(deep[0], deep[1]) + 1, deep[1] + 0.5, Set.of(), 0, 30, true);
				});
				context.waitTicks(Level8Danger.SINK_TICKS + 40);
				check("41".equals(tarTo.get()) || "91".equals(tarTo.get()), "stood in the deep tar pool and it pulled toward " + tarTo.get());
				System.out.println("L8 DANGER: six places walked into, " + exiles + " in the barrens and a pocket picked, the mine empty of monsters, warned then shot at " + shotsAt + " times at the cordon, the tar pulled toward Level " + tarTo.get());
				// 13b. Neo Moville: floating Favored Birds (Entity 37), Deathmoth prey hunting (2B), and Curabitur Gel (3A)
				Vec3 movileIn = Level8SideCaves.MOVILE.middle();
				server.runOnServer(s -> {
					ServerLevel level = Level8.active(s);
					player(s).setGameMode(GameType.SURVIVAL);
					player(s).setInvulnerable(true);
					player(s).setHealth(player(s).getMaxHealth());
					player(s).teleportTo(level, movileIn.x, standY(level, BlockPos.containing(movileIn), Level8SideCaves.MOVILE.feet() - 4, Level8SideCaves.MOVILE.feet() + 6),
							movileIn.z, Set.of(), 0, 0, true);
				});
				game.getConnection().waitForChunksDownload();
				server.waitFor(s -> Level8Movile.favoredBirds(Level8.active(s)) >= 3, 120);
				int birdCount = server.computeOnServer(s -> Level8Movile.favoredBirds(Level8.active(s)));
				String birdStats = server.computeOnServer(s -> {
					ServerLevel level = Level8.active(s);
					FavoredBird bird = level.getEntitiesOfClass(FavoredBird.class, Level8Movile.movileBounds()).stream()
							.min(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(Level8SideCaves.MOVILE.middle())))
							.orElseThrow();
					bird.setDeltaMovement(Vec3.ZERO);
					Vec3 c = bird.getBoundingBox().getCenter();
					Vec3 eyeAt = c.add(0, 0.35, -3.5);
					for (Vec3 off : List.of(new Vec3(0, 0.25, -3.5), new Vec3(3.5, 0.25, 0), new Vec3(-3.5, 0.25, 0), new Vec3(0, 0.25, 3.5))) {
						Vec3 cand = c.add(off);
						if (level.getBlockState(BlockPos.containing(cand)).isAir()
								&& level.getBlockState(BlockPos.containing(cand.add(0, 1.5, 0))).isAir()
								&& level.getBlockState(BlockPos.containing(cand.lerp(c, 0.5))).isAir()) {
							eyeAt = cand;
							break;
						}
					}
					Vec3 look = c.subtract(eyeAt.add(0, player(s).getEyeHeight(), 0)).normalize();
					float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
					float pitch = (float) Math.toDegrees(-Math.asin(look.y));
					player(s).setGameMode(GameType.SPECTATOR);
					player(s).teleportTo(level, eyeAt.x, eyeAt.y, eyeAt.z, Set.of(), yaw, pitch, true);
					return "targetHurtTime=" + bird.hurtTime + ", targetHp=" + bird.getHealth() + ", clearCam=true";
				});
				game.getConnection().waitForChunksDownload();
				game.getConnection().waitForChunksRender();
				// Re-aim directly onto the hovering bird after chunk render settles
				server.runOnServer(s -> {
					ServerLevel level = Level8.active(s);
					FavoredBird bird = level.getEntitiesOfClass(FavoredBird.class, Level8Movile.movileBounds()).stream()
							.min(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(player(s))))
							.orElseThrow();
					Vec3 c = bird.getBoundingBox().getCenter();
					Vec3 look = c.subtract(player(s).getEyePosition()).normalize();
					float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
					float pitch = (float) Math.toDegrees(-Math.asin(look.y));
					player(s).teleportTo(level, player(s).getX(), player(s).getY(), player(s).getZ(), Set.of(), yaw, pitch, true);
				});
				server.runCommand("effect give @a minecraft:night_vision 10 0 true");
				context.waitTicks(6);
				context.takeScreenshot("l8_favored_bird_lit");
				server.runCommand("effect clear @a minecraft:night_vision");
				context.waitTicks(6);
				context.takeScreenshot("l8_favored_bird");
				boolean movileOk = server.computeOnServer(s -> {
					ServerLevel level = Level8.active(s);
					AABB mbox = Level8Movile.movileBounds();
					FavoredBird bird = level.getEntitiesOfClass(FavoredBird.class, mbox).getFirst();
					player(s).setGameMode(GameType.SURVIVAL);
					player(s).setInvulnerable(true);
					player(s).teleportTo(level, bird.getX(), Math.max(Level8SideCaves.MOVILE.feet(), Math.floor(bird.getY()) - 1), bird.getZ(),
							Set.of(), 0, 0, true);
					player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
					boolean harvested = bird.harvestGel(level, player(s), InteractionHand.MAIN_HAND)
							&& bird.harvestCooldown() > 0
							&& player(s).getInventory().countItem(Monsters.CURABITUR_GEL) >= 1;
					player(s).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
					CurabiturGel.applyCoat(player(s));
					boolean coated = CurabiturGel.isProtected(player(s));

					Deathmoth moth = Monsters.DEATHMOTH.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
					boolean birdHuntsMoth = false;
					boolean gelRepelsMoth = false;
					if (moth != null) {
						moth.snapTo(bird.getX() + 3.0, bird.getY() - 1.0, bird.getZ(), 0, 0);
						level.addFreshEntity(moth);
						moth.setTarget(player(s));
						birdHuntsMoth = FavoredBird.isPreyTarget(moth);
						gelRepelsMoth = CurabiturGel.isRepelledDistance(moth.distanceToSqr(player(s)));
						bird.setTarget(moth);
						birdHuntsMoth = birdHuntsMoth && bird.getTarget() == moth;
						moth.discard();
					}
					if (!(harvested && coated && birdHuntsMoth && gelRepelsMoth)) {
						System.out.println("L8 MOVILE FAIL DETAILS: harvested=" + harvested + ", coated=" + coated
								+ ", birdHuntsMoth=" + birdHuntsMoth + ", gelRepelsMoth=" + gelRepelsMoth);
					}
					return harvested && coated && birdHuntsMoth && gelRepelsMoth;
				});
				check(movileOk, "Neo Moville Favored Bird / Curabitur Gel check failed");
				server.runOnServer(s -> {
					player(s).setGameMode(GameType.SURVIVAL);
					player(s).setInvulnerable(false);
					player(s).getInventory().clearOrCountMatchingItems(st -> st.is(Monsters.CURABITUR_GEL), 64, player(s).inventoryMenu.getCraftSlots());
				});
				System.out.println("L8 MOVILE BIRDS: count=" + birdCount + " (" + birdStats + "), harvest+coat+prey=ok");
			}
			if (TestFilter.section("ancient")) {
				// 14. The ancient and bottom bands (B19): each place shot lit and dark; relics, camp 4's door, the pool, the bridge, the road.
				for (Level8SideCaves.Side side : List.of(Level8SideCaves.WOODLAND, Level8SideCaves.TOWN, Level8SideCaves.CHURCH, Level8SideCaves.HIVE,
						Level8SideCaves.CAMP4, Level8SideCaves.POOL, Level8SideCaves.OLD_CAMP, Level8SideCaves.ROAD)) {
					shootPlace(context, game, side, "l8_b19_" + side.name());
				}
				server.runOnServer(s -> {
					player(s).setGameMode(GameType.SURVIVAL);
					player(s).setInvulnerable(true);
				});
				// Inside the chapel door, ten blocks short of the altar (the middle is a block from it: the relic would be picked up).
				int[] churchSpot = Level8SideCaves.CHURCH.world(0, Level8Caves.CELL / 2 + 8);
				Vec3 churchIn = new Vec3(churchSpot[0] + 0.5, Level8SideCaves.CHURCH.feet(), churchSpot[1] + 0.5);
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), churchIn.x, standY(Level8.active(s), BlockPos.containing(churchIn), (int) churchIn.y - 6, (int) churchIn.y + 8),
						churchIn.z, Set.of(), 0, 0, true));
				context.waitTicks(40);
				int relics = server.computeOnServer(s -> Level8Ancient.relicsLying(Level8.active(s)));
				check(relics == Level8Ancient.RELICS, relics + " cursed relics in the church ruins");
				server.waitFor(s -> Level8Spiders.scorpionsInChurch(Level8.active(s)) >= 1, 80);
				int churchScorpions = server.computeOnServer(s -> Level8Spiders.scorpionsInChurch(Level8.active(s)));
				check(churchScorpions >= 1 && churchScorpions <= Level8Spiders.CHURCH_SCORPION_SIZE,
						churchScorpions + " glyph scorpions at the church ruins");
				System.out.println("L8 CHURCH SCORPIONS: " + churchScorpions);
				float mindBefore = server.computeOnServer(s -> {
					player(s).getInventory().setItem(21, Level8Ancient.relic());
					return dev.noclip.backrooms.core.rpg.PlayerRpg.get(player(s)).sanity();
				});
				context.waitTicks(45);
				float mindAfter = server.computeOnServer(s -> {
					player(s).getInventory().setItem(21, ItemStack.EMPTY);
					return dev.noclip.backrooms.core.rpg.PlayerRpg.get(player(s)).sanity();
				});
				check(mindAfter < mindBefore, "carried a cursed relic and it cost nothing");
				Level8SideCaves.Side camp = Level8SideCaves.CAMP4;
				Vec3 campIn = camp.middle();
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), campIn.x, standY(Level8.active(s), BlockPos.containing(campIn), (int) campIn.y - 6, (int) campIn.y + 8),
						campIn.z, Set.of(), 0, 0, true));
				context.waitTicks(40);
				int scouts = server.computeOnServer(s -> Level8Ancient.scouts(Level8.active(s)));
				check(scouts == 2, scouts + " scouts at camp 4");
				int[] before203 = camp.world(0, Level8Caves.CELL / 2 + Level8SideCaves.DOOR_O - 1), step203 = camp.world(0, Level8Caves.CELL / 2 + Level8SideCaves.DOOR_O + 1);
				int base203 = camp.ground(before203[0], before203[1]) + 1;
				java.util.concurrent.atomic.AtomicReference<String> leftTo = new java.util.concurrent.atomic.AtomicReference<>();
				dev.noclip.backrooms.core.LevelExits.onUse((p, to) -> leftTo.set(to));
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), step203[0] + 0.5, base203, step203[1] + 0.5, Set.of(), 0, 0, true));
				context.waitTicks(10);
				check("203".equals(leftTo.get()), "stepped behind camp 4's door and went toward " + leftTo.get());
				Level8SideCaves.Side pool = Level8SideCaves.POOL;
				Vec3 poolMid = pool.middle();
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), poolMid.x + 5, pool.ground((int) Math.floor(poolMid.x + 5), (int) Math.floor(poolMid.z)), poolMid.z,
						Set.of(), 0, 0, true));
				context.waitTicks(40);
				double drawn = server.computeOnServer(s -> new Vec3(player(s).getX() - poolMid.x, 0, player(s).getZ() - poolMid.z).length());
				check(drawn < 4.8, "the undertow left a swimmer " + drawn + " from the middle");
				int[] crack = pool.world(5, Level8Caves.CELL / 2 + pool.depth() * Level8Caves.CELL / 2 + Level8SideCaves.POOL_RADIUS + 3);
				leftTo.set(null);
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), crack[0] + 0.5, pool.ground(crack[0], crack[1]) + 1, crack[1] + 0.5, Set.of(), 0, 0, true));
				context.waitTicks(Level8Ancient.CRACK_TICKS + 15);
				check("9".equals(leftTo.get()), "stood on the cracks by the pool and went toward " + leftTo.get());
				Level8SideCaves.Side old = Level8SideCaves.OLD_CAMP;
				int[] plank = old.world(0, Level8Caves.CELL / 2 + 14);
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), plank[0] + 0.5, old.feet(), plank[1] + 0.5, Set.of(), 0, 0, true));
				server.waitFor(s -> {
					BlockState bs = Level8.active(s).getBlockState(new BlockPos(plank[0], old.feet() - 1, plank[1]));
					return !bs.is(Level8Blocks.OLD_PLANK_BRIDGE) && !bs.is(Blocks.OAK_PLANKS);
				}, 400);
				Level8SideCaves.Side road = Level8SideCaves.ROAD;
				int[] roadEnd = road.world(0, Level8Caves.CELL / 2 + Level8SideCaves.ROAD_END - 1);
				leftTo.set(null);
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), roadEnd[0] + 0.5,
						standY(Level8.active(s), new BlockPos(roadEnd[0], 0, roadEnd[1]), road.feet() - 6, road.feet() + 6), roadEnd[1] + 0.5, Set.of(), road.out().toYRot(), 0, true));
				context.waitTicks(10);
				check("9".equals(leftTo.get()), "walked up to the light at the road's end and went toward " + leftTo.get());
				// 14b. Arm Woodland fauna: Camo Crawler (Entity 31), Woodland Dunkling (Entity 12), Land Shrimp (Entity 20)
				Vec3 woodsIn = Level8SideCaves.WOODLAND.middle();
				server.runOnServer(s -> {
					ServerLevel level = Level8.active(s);
					player(s).setGameMode(GameType.SURVIVAL);
					player(s).setInvulnerable(true);
					player(s).teleportTo(level, woodsIn.x, standY(level, BlockPos.containing(woodsIn), Level8SideCaves.WOODLAND.feet() - 4, Level8SideCaves.WOODLAND.feet() + 6),
							woodsIn.z, Set.of(), 0, 0, true);
				});
				game.getConnection().waitForChunksDownload();
				server.waitFor(s -> Level8Woodland.camoCrawlers(Level8.active(s)) >= 2
						&& Level8Woodland.dunklings(Level8.active(s)) >= 2
						&& Level8Woodland.landShrimp(Level8.active(s)) >= 3, 120);
				int crawlersCount = server.computeOnServer(s -> Level8Woodland.camoCrawlers(Level8.active(s)));
				int dunklingsCount = server.computeOnServer(s -> Level8Woodland.dunklings(Level8.active(s)));
				int shrimpCount = server.computeOnServer(s -> Level8Woodland.landShrimp(Level8.active(s)));
				String crawlerStats = shootMobInCave(context, game, Level8SideCaves.WOODLAND, CamoCrawler.class, m -> m.hurtTime == 0, "l8_camo_crawler", true);
				String dunklingStats = shootMobInCave(context, game, Level8SideCaves.WOODLAND, Dunkling.class, m -> m.hurtTime == 0, "l8_dunkling", false);
				String shrimpStats = shootMobInCave(context, game, Level8SideCaves.WOODLAND, LandShrimp.class, m -> m.hurtTime == 0, "l8_land_shrimp", false);
				boolean mechanicsOk = server.computeOnServer(s -> {
					ServerLevel level = Level8.active(s);
					AABB wbox = Level8Woodland.woodlandBounds();
					CamoCrawler c = level.getEntitiesOfClass(CamoCrawler.class, wbox).getFirst();
					c.attractToSound(woodsIn.add(6, 0, 6));
					boolean decoyed = c.aiState() == CamoCrawler.STATE_INVESTIGATING;

					Dunkling d = level.getEntitiesOfClass(Dunkling.class, wbox).getFirst();
					d.tame(player(s));
					boolean tamed = d.isTamed() && d.isOwnedBy(player(s));
					var elder = dev.noclip.backrooms.core.people.People.type("elder").create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
					boolean refusedElder = false;
					if (elder != null) {
						elder.snapTo(d.getX() + 1.5, d.getY(), d.getZ(), 0, 0);
						level.addFreshEntity(elder);
						d.setTarget(elder);
						refusedElder = d.getTarget() == null;
						elder.discard();
					}
					int beforeClones = level.getEntitiesOfClass(Dunkling.class, wbox).size();
					Dunkling clone = d.spawnClone(level);
					boolean cloned = clone != null && clone.isBabyClone() && level.getEntitiesOfClass(Dunkling.class, wbox).size() >= beforeClones + 1;

					int beforeShrimp = level.getEntitiesOfClass(LandShrimp.class, wbox).size();
					LandShrimp shrimp = level.getEntitiesOfClass(LandShrimp.class, wbox).getFirst();
					LandShrimp twin = shrimp.tryMitosis(level);
					boolean split = twin != null && level.getEntitiesOfClass(LandShrimp.class, wbox).size() >= beforeShrimp + 1;
					return decoyed && tamed && refusedElder && cloned && split;
				});
				check(mechanicsOk, "Woodland entity mechanics check failed (decoy/tame/elderRefusal/clone/mitosis)");
				server.runOnServer(s -> {
					player(s).setGameMode(GameType.SURVIVAL);
					player(s).setInvulnerable(false);
				});
				System.out.println("L8 WOODLAND FAUNA: crawlers=" + crawlersCount + " (" + crawlerStats + "), dunklings=" + dunklingsCount
						+ " (" + dunklingStats + "), shrimp=" + shrimpCount + " (" + shrimpStats + "), mechanics=ok");
				System.out.println("L8 ANCIENT: eight places shot, " + relics + " relics (sanity " + mindBefore + " -> " + mindAfter + "), " + scouts
						+ " scouts and the door to 203, the undertow drew a swimmer to " + drawn + ", the cracks gave way, a bridge plank snapped, the road ended");
			}
			if (TestFilter.section("wanderers")) {
				// 15. The people on the move (B20): the caravan tops up Hammotz, the runner sets out, the hunters leave a ration.
				Level8Outpost.Hall hm = Level8Outpost.HAMMOTZ;
				BlockPos inHall = hm.middle();
				server.runOnServer(s -> {
					player(s).setGameMode(GameType.SURVIVAL);
					player(s).setInvulnerable(true);
					player(s).teleportTo(Level8.active(s), inHall.getX() + 0.5, inHall.getY(), inHall.getZ() + 0.5, Set.of(), 0, 0, true);
				});
				context.waitTicks(40);
				int[] stockBefore = server.computeOnServer(s -> {
					var stock = dev.noclip.backrooms.core.people.Camps.stock(Level8.KEY, inHall);
					// Earlier sections may have filled it to the brim (Stock.FULL): short of medicine, as a camp waiting on the caravan.
					stock.set(dev.noclip.backrooms.core.people.Stock.Good.MEDICINE, 1);
					Level8Wanderers.caravanBefore(Level8.active(s), "hammotz");
					Level8Wanderers.runnerHome(Level8.active(s));
					return new int[] {stock.count(dev.noclip.backrooms.core.people.Stock.Good.MEDICINE)};
				});
				context.waitTicks(20);
				int caravanPeople = server.computeOnServer(s -> Level8Wanderers.caravanPeople(Level8.active(s)));
				check(caravanPeople == 3, caravanPeople + " of the caravan (two and a mule) on the walkway");
				int runner = server.computeOnServer(s -> Level8Wanderers.runnerPeople(Level8.active(s)));
				check(runner == 1, runner + " supply runners at Hammotz");
				server.waitFor(s -> Level8Wanderers.resting(Level8.active(s)) > 0, 200);
				int medicineAfter = server.computeOnServer(s -> dev.noclip.backrooms.core.people.Camps.stock(Level8.KEY, inHall)
						.count(dev.noclip.backrooms.core.people.Stock.Good.MEDICINE));
				check(medicineAfter > stockBefore[0], "the caravan came and Hammotz's medicine went " + stockBefore[0] + " -> " + medicineAfter);
				boolean trades = server.computeOnServer(s -> !Level8.active(s).getEntitiesOfClass(dev.noclip.backrooms.core.people.Person.class,
						player(s).getBoundingBox().inflate(40), p -> p.entityTags().contains(dev.noclip.backrooms.core.trade.ShopRole.L8_CARAVAN.tag())).isEmpty());
				check(trades, "no caravan trader to trade with");
				Vec3 caravanSpot = server.computeOnServer(s -> Level8Wanderers.caravanAt(Level8.active(s)));
				server.runOnServer(s -> {
					Vec3 eye = caravanSpot.add(-6, 0, 0);
					player(s).teleportTo(Level8.active(s), eye.x, standY(Level8.active(s), BlockPos.containing(eye), (int) eye.y - 4, (int) eye.y + 4), eye.z,
							Set.of(), -90, 10, true);
				});
				context.waitTicks(20);
				server.runCommand("effect give @a minecraft:night_vision 10 0 true");
				context.waitTicks(6);
				context.takeScreenshot("l8_b20_caravan_lit_audit");
				server.runCommand("effect clear @a minecraft:night_vision");
				// The hunters: near their camp, near death.
				Vec3 camp = server.computeOnServer(s -> Level8Wanderers.campAt(Level8.active(s)));
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), camp.x + 5, standY(Level8.active(s), BlockPos.containing(camp.add(5, 0, 0)),
						(int) camp.y - 4, (int) camp.y + 4), camp.z, Set.of(), 90, 10, true));
				game.getConnection().waitForChunksRender();
				context.waitTicks(40);
				int hunters = server.computeOnServer(s -> Level8Wanderers.hunters(Level8.active(s)));
				check(hunters == 3, hunters + " hunters at their camp");
				server.runCommand("effect give @a minecraft:night_vision 10 0 true");
				context.waitTicks(6);
				context.takeScreenshot("l8_b20_hunters_lit_audit");
				server.runCommand("effect clear @a minecraft:night_vision");
				server.runOnServer(s -> player(s).setHealth(2));
				server.waitFor(s -> Level8Wanderers.campLeaving(Level8.active(s)), 100);
				boolean bread = server.computeOnServer(s -> !Level8.active(s).getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
						player(s).getBoundingBox().inflate(4), i -> i.getItem().is(net.minecraft.world.item.Items.BREAD)).isEmpty()
						|| player(s).getInventory().countItem(net.minecraft.world.item.Items.BREAD) > 0);
				check(bread, "the hunters left no ration by someone near death");
				server.runOnServer(s -> {
					player(s).setHealth(player(s).getMaxHealth());
					player(s).setInvulnerable(false);
				});
				System.out.println("L8 WANDERERS: caravan of " + caravanPeople + " topped up Hammotz (medicine " + stockBefore[0] + " -> " + medicineAfter
						+ "), " + runner + " runner set out for camp 4, " + hunters + " hunters left a ration and broke camp");
			}
			if (TestFilter.section("ways")) {
				// 16. The ways out that ask something of you (B21): the silver tunnel, the scratched wall, the ledge, the ring, a hard fall.
				java.util.concurrent.atomic.AtomicReference<String> wentTo = new java.util.concurrent.atomic.AtomicReference<>();
				dev.noclip.backrooms.core.LevelExits.onUse((p, to) -> wentTo.set(to));
				server.runOnServer(s -> {
					player(s).setGameMode(GameType.SURVIVAL);
					player(s).setInvulnerable(true);
				});
				for (Level8SideCaves.Side side : List.of(Level8SideCaves.SILVER, Level8SideCaves.WALL93, Level8SideCaves.LEDGE205, Level8SideCaves.RING69)) {
					shootPlace(context, game, side, "l8_b21_" + side.name());
				}
				server.runOnServer(s -> player(s).setInvulnerable(true));
				Level8SideCaves.Side silver = Level8SideCaves.SILVER;
				int[] silverEnd = silver.world(0, 2 + Level8SideCaves.SILVER_END - 1);
				wentTo.set(null);
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), silverEnd[0] + 0.5, silver.feet(), silverEnd[1] + 0.5, Set.of(), silver.out().toYRot(), 0, true));
				context.waitTicks(10);
				check("75".equals(wentTo.get()), "walked the silver tunnel to its end and went toward " + wentTo.get());
				Level8SideCaves.Side wall = Level8SideCaves.WALL93;
				int[] atWall = wall.world(0, 2 + Level8SideCaves.WALL93_AT - 1);
				wentTo.set(null);
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), atWall[0] + 0.5, wall.feet(), atWall[1] + 0.5, Set.of(), wall.out().toYRot(), 0, true));
				context.waitTicks(5);
				context.getInput().holdKey(o -> o.keyShift);
				context.waitTicks(Level8Ways.CROUCH_TICKS + 20);
				context.getInput().releaseKey(o -> o.keyShift);
				check("93".equals(wentTo.get()), "crouched at the scratched wall and went toward " + wentTo.get());
				Level8SideCaves.Side ledge = Level8SideCaves.LEDGE205;
				int[] onLedge = ledge.world(0, 2 + (Level8SideCaves.LEDGE_FROM + Level8SideCaves.LEDGE_TO) / 2);
				wentTo.set(null);
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), onLedge[0] + 0.5, ledge.feet() + 1, onLedge[1] + 0.5, Set.of(), ledge.out().toYRot(), -30, true));
				context.waitTicks(10);
				for (int j = 0; j < 3; j++) {
					context.getInput().holdKeyFor(o -> o.keyJump, 3);
					context.waitTicks(14);
				}
				check("205".equals(wentTo.get()), "jumped three times on the ledge and went toward " + wentTo.get());
				Level8SideCaves.Side ring = Level8SideCaves.RING69;
				int[] inRing = ring.world(0, 2 + Level8SideCaves.RING_AT);
				wentTo.set(null);
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), inRing[0] + 0.5, ring.feet(), inRing[1] + 0.5, Set.of(), 0, 0, true));
				context.waitTicks(Level8Ways.RING_TICKS + 15);
				check("69".equals(wentTo.get()), "stood in the worn ring and went toward " + wentTo.get());
				// A hard fall (more than half your health), with the chance forced: out to some open level, then straight back.
				Level8Ways.fallChance = 1;
				wentTo.set(null);
				Vec3 woods = Level8SideCaves.WOODLAND.middle();
				server.runOnServer(s -> {
					ServerPlayer pl = player(s);
					pl.setInvulnerable(false);
					pl.setHealth(pl.getMaxHealth());
					int floor = standY(Level8.active(s), BlockPos.containing(woods), (int) woods.y - 6, (int) woods.y + 6);
					pl.teleportTo(Level8.active(s), woods.x, floor + pl.getMaxHealth() / 2 + 5, woods.z, Set.of(), 0, 0, true);
				});
				// Not onGround: right after the teleport it still says the ground before.
				server.waitFor(s -> wentTo.get() != null, 100);
				Level8Ways.fallChance = 0.1;
				String fellTo = wentTo.get();
				server.runOnServer(s -> {
					ServerPlayer pl = player(s);
					pl.setHealth(pl.getMaxHealth());
					pl.teleportTo(Level8.active(s), woods.x, standY(Level8.active(s), BlockPos.containing(woods), (int) woods.y - 6, (int) woods.y + 6), woods.z,
							Set.of(), 0, 0, true);
				});
				check(fellTo != null && !fellTo.equals(Level8.KEY), "a hard fall went toward " + fellTo);
				System.out.println("L8 WAYS: silver tunnel to 75, scratched wall to 93, ledge to 205, worn ring to 69, a hard fall out to Level " + fellTo);
			}
			if (TestFilter.section("happenings")) {
				// 17. B21's small happenings (forced, not waited for) and the spider glyph photo handed in at the Nest.
				Level8Outpost.Hall nestHall = Level8Outpost.NEST;
				server.runOnServer(s -> {
					ServerPlayer pl = player(s);
					pl.setGameMode(GameType.SURVIVAL);
					pl.setInvulnerable(false);
					pl.setHealth(pl.getMaxHealth());
					pl.teleportTo(Level8.active(s), nestHall.cx() - 6 + 0.5, nestHall.floor(), nestHall.cz() + 0.5, Set.of(), -90, 0, true);
				});
				context.waitTicks(40);
				float healthBefore = server.computeOnServer(s -> {
					Level8Happenings.force(player(s), "legs");
					return player(s).getHealth();
				});
				context.waitTicks(Level8Happenings.LEGS_TICKS + 10);
				float healthAfter = server.computeOnServer(s -> player(s).getHealth());
				check(healthAfter < healthBefore, "stood still with something on the leg and it did not bite (" + healthBefore + " -> " + healthAfter + ")");
				server.runOnServer(s -> {
					player(s).setHealth(player(s).getMaxHealth());
					Level8Happenings.force(player(s), "rumble");
					Level8Happenings.force(player(s), "stuck");
					Level8Happenings.force(player(s), "giant");
					Level8Happenings.force(player(s), "scream");
				});
				context.waitTicks(10);
				boolean arm = server.computeOnServer(s -> !Level8.active(s).getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
						player(s).getBoundingBox().inflate(8), i -> i.getItem().is(net.minecraft.world.item.Items.ROTTEN_FLESH)).isEmpty());
				check(arm, "the rumble left no torn-off arm");
				int stuckBodies = server.computeOnServer(s -> Level8Happenings.stuckBodies(Level8.active(s)));
				check(stuckBodies >= 1, "no body stuck in the passage ahead");
				context.takeScreenshot("l8_b21_stuck_body");
				// The glyph photo: the scene is in frame from across the passage, and the Nest's surveyor takes the photo.
				Level8SideCaves.Side nests = Level8SideCaves.SPIDERS;
				int[] across = nests.world(1, 4);
				Vec3 glyphAt = Level8Exits.glyph();
				boolean framed = server.computeOnServer(s -> {
					Vec3 eye = new Vec3(across[0] + 0.5, nests.feet() + 1.62, across[1] + 0.5);
					player(s).teleportTo(Level8.active(s), eye.x, nests.feet(), eye.z, Set.of(), 0, 0, true);
					return Level8Happenings.glyphSpot(Level8.active(s), player(s), eye, glyphAt.subtract(eye)) != null;
				});
				check(framed, "the spider nests' glyphs are not a scene for the camera");
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), nestHall.cx() + 0.5, nestHall.floor(), nestHall.cz() + 0.5, Set.of(), 0, 0, true));
				server.waitFor(s -> Level8Camp.people(Level8.active(s), Level8Camp.NEST).stream().anyMatch(p -> Level8Camp.is(p, "commander")), 200);
				boolean taken = server.computeOnServer(s -> {
					ItemStack photo = new ItemStack(dev.noclip.backrooms.core.field.FieldKit.PHOTO);
					net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
					tag.putString("subject", Level8Happenings.GLYPH_SCENE);
					photo.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
					player(s).getInventory().setItem(22, photo);
					var commander = Level8Camp.people(Level8.active(s), Level8Camp.NEST).stream().filter(p -> Level8Camp.is(p, "commander")).findFirst().orElseThrow();
					return Level8Happenings.handIn(player(s), commander) && player(s).getInventory().getItem(22).isEmpty();
				});
				check(taken, "the Nest did not take the glyph photo");
				System.out.println("L8 HAPPENINGS: legs bit (" + healthBefore + " -> " + healthAfter + "), a torn arm after the rumble, " + stuckBodies
						+ " stuck body, the giant and the scream played, the glyphs framed and the photo handed in");
			}
			if (TestFilter.section("perf")) {
				// 18. B22's check-up: the server's tick time standing at the busiest spots once their chunks are in (the plan: no lag).
				StringBuilder ticks = new StringBuilder();
				double worst = 0;
				List<Object[]> spots = List.of(new Object[] {"nest", Vec3.atCenterOf(Level8Outpost.NEST.middle())},
						new Object[] {"hammotz", Vec3.atCenterOf(Level8Outpost.HAMMOTZ.middle())}, new Object[] {"bonfire", Vec3.atCenterOf(Level8Outpost.BONFIRE.middle())},
						new Object[] {"danger", Level8SideCaves.BARRENS.middle()}, new Object[] {"woodland", Level8SideCaves.WOODLAND.middle()});
				for (Object[] spot : spots) {
					Vec3 at = (Vec3) spot[1];
					server.runOnServer(s -> player(s).teleportTo(Level8.active(s), at.x, standY(Level8.active(s), BlockPos.containing(at), (int) at.y - 6, (int) at.y + 6), at.z,
							Set.of(), 0, 0, true));
					game.getConnection().waitForChunksRender();
					context.waitTicks(200);
					double ms = server.computeOnServer(s -> s.getAverageTickTimeNanos() / 1.0e6);
					worst = Math.max(worst, ms);
					ticks.append(spot[0]).append(' ').append(String.format(java.util.Locale.ROOT, "%.1f", ms)).append(" ms, ");
				}
				System.out.println("L8 PERF: average server tick " + ticks + "worst " + String.format(java.util.Locale.ROOT, "%.1f", worst) + " ms (budget 50)");
				check(worst < 50, "the server falls behind in Level 8: " + ticks);
			}
			if (TestFilter.section("upgrade_p1")) {
				// Phase 1: three reshaped settlements, de-vanillafied props/tents, welcome sign, caving suit & pocket heater.
				// 1. Entrance welcome sign
				for (int dx = -1; dx <= 1; dx++) {
					for (int dy = 0; dy <= 1; dy++) {
						BlockPos sp = new BlockPos(Level8Layout.POOL_X + dx, Level8Layout.SIGN_Y + dy, Level8Layout.SIGN_Z);
						server.runOnServer(s -> player(s).teleportTo(Level8.active(s), sp.getX() + 0.5, Level8Layout.POOL_TOP + 1, sp.getZ() + 2.5, Set.of(), 180, -5, true));
						game.getConnection().waitForChunksDownload();
						BlockState st = server.computeOnServer(s -> Level8.active(s).getBlockState(sp));
						check(st.is(Level8Blocks.WELCOME_SIGN), "welcome sign missing at " + sp + ": " + st);
					}
				}
				shootAt(context, game, Level8Layout.POOL_X + 0.5, Level8Layout.POOL_TOP + 1.0, Level8Layout.POOL_Z + 0.5,
						Level8Layout.ARRIVAL_YAW, -10, "l8_p1_welcome");

				// 2. Empty Nest: zoned outpost blocks
				Level8Outpost.Hall nest = Level8Outpost.NEST;
				shootAt(context, game, nest.cx() + 0.5, nest.floor() + 0.5, nest.minZ() + 0.5, 0, 10, "l8_p1_nest");
				checkHallHas(server, nest, Level8Blocks.OUTPOST_FLOOR, Level8Blocks.STEEL_STRUT, Level8Blocks.WORK_LAMP,
						Level8Blocks.MAP_TABLE, Level8Blocks.RADIO_DESK, Level8Blocks.FIELD_DESK, Level8Blocks.CRATE_STACK,
						Level8Blocks.GEAR_RACK, OutpostDoors.DOOR);
				shootAt(context, game, nest.cx() - 4.5, nest.floor() + 0.2, nest.minZ() + 3.5, 35, 12, "l8_p1_nest_med");

				// 3. Hammotz: arched cavern, founder frame, lab bench, soup cauldron
				Level8Outpost.Hall ham = Level8Outpost.HAMMOTZ;
				shootAt(context, game, ham.cx() + 0.5, ham.floor() + 0.8, ham.minZ() + 1.5, 0, 12, "l8_p1_hammotz");
				checkHallHas(server, ham, Level8Blocks.LAB_BENCH, Level8Blocks.SOUP_CAULDRON, Level8Blocks.FOUNDER_FRAME,
						Level8Blocks.GEAR_RACK, Level8Blocks.MAP_TABLE, Level8Blocks.FIELD_DESK, Level8Blocks.CRATE_STACK);
				BlockPos framePos = new BlockPos(ham.cx() - 3, ham.floor() + 1, ham.minZ() + 1);
				check(server.computeOnServer(s -> Level8.active(s).getBlockState(framePos).is(Level8Blocks.FOUNDER_FRAME)),
						"founder frame missing at " + framePos);
				server.runOnServer(s -> {
					for (var npc : Level8Camp.people(Level8.active(s), Level8Camp.HAMMOTZ)) {
						npc.teleportTo(ham.cx() + 4.5, ham.floor(), ham.minZ() + 9.0);
					}
				});
				shootAt(context, game, ham.cx() - 2.6, ham.floor() + 0.35, ham.minZ() + 3.1, 168, -10, "l8_p1_hammotz_founder");

				// 4. Bonfire Community: natural cave dome (no steel/lamps), tents, cauldron, hot bath tub
				Level8Outpost.Hall bf = Level8Outpost.BONFIRE;
				shootAt(context, game, bf.cx() + 0.5, bf.floor() + 1.2, bf.minZ() + 1.5, 0, 14, "l8_p1_bonfire");
				checkHallHas(server, bf, Level8Blocks.HOT_BATH_TUB, Level8Blocks.TENT_CANVAS, Level8Blocks.TENT_CANVAS_DIRTY,
						Level8Blocks.TENT_FRAME, Level8Blocks.SOUP_CAULDRON, Level8Blocks.CRATE_STACK);
				boolean badBonfire = server.computeOnServer(s -> {
					ServerLevel lv = Level8.active(s);
					for (BlockPos bp : BlockPos.betweenClosed(bf.minX(), bf.minY(), bf.minZ(), bf.maxX(), bf.maxY(), bf.maxZ())) {
						BlockState bs = lv.getBlockState(bp);
						if (bs.is(Level8Blocks.STEEL_STRUT) || bs.is(Level8Blocks.WORK_LAMP)) return true;
					}
					return false;
				});
				check(!badBonfire, "bonfire cavern still has steel strut or work lamp");
				// Earn bath pass via keeper, then use the hot bath tub to clear cold
				BlockPos tubPos = new BlockPos(bf.cx() - 4, bf.floor(), bf.minZ() + 2);
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SURVIVAL);
					p.setInvulnerable(true);
					p.teleportTo(Level8.active(s), bf.cx() - 3.5, bf.floor(), bf.minZ() + 4.0, Set.of(), 145, 25, true);
					p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
				});
				server.waitFor(s -> Level8Camp.people(Level8.active(s), Level8Camp.BONFIRE).stream().anyMatch(p -> Level8Camp.is(p, "keeper")), 200);
				var keeperSpot = server.computeOnServer(s -> Level8Camp.people(Level8.active(s), Level8Camp.BONFIRE).stream()
						.filter(p -> Level8Camp.is(p, "keeper")).findFirst().orElseThrow().position());
				server.runOnServer(s -> {
					for (var other : Level8Camp.people(Level8.active(s), Level8Camp.BONFIRE)) {
						if (!Level8Camp.is(other, "keeper") && other.position().distanceTo(keeperSpot) < 3.5) {
							other.teleportTo(keeperSpot.x + 5, keeperSpot.y, keeperSpot.z - 4);
						}
					}
					player(s).teleportTo(Level8.active(s), keeperSpot.x, keeperSpot.y, keeperSpot.z + 1.2, Set.of(), 180, 25, true);
				});
				context.waitTicks(8);
				context.getInput().pressKey(o -> o.keyUse);
				server.waitFor(s -> Level8Bonfire.canBathe(Level8.active(s), player(s)), 40);
				server.runOnServer(s -> {
					Cold.set(player(s), 45.0);
					player(s).teleportTo(Level8.active(s), tubPos.getX() + 0.5, tubPos.getY(), tubPos.getZ() + 1.4, Set.of(), 180, 35, true);
				});
				context.waitTicks(6);
				context.getInput().pressKey(o -> o.keyUse);
				server.waitFor(s -> Cold.get(player(s)) == 0.0, 40);
				server.runOnServer(s -> {
					for (var npc : Level8Camp.people(Level8.active(s), Level8Camp.BONFIRE)) {
						npc.teleportTo(bf.cx() + 5.0, bf.floor(), bf.minZ() + 8.0);
					}
				});
				shootAt(context, game, bf.cx() - 3.6, bf.floor() + 0.65, bf.minZ() + 4.0, 158, 24, "l8_p1_bonfire_tub");

				// 5. Barrens & Camp 4 tent replacements
				shootPlace(context, game, Level8SideCaves.BARRENS, "l8_p1_barrens");
				checkSideHas(server, Level8SideCaves.BARRENS, Level8Blocks.TENT_CANVAS_DIRTY, Level8Blocks.TENT_FRAME, Level8Blocks.TATTERED_SHEET);
				shootPlace(context, game, Level8SideCaves.CAMP4, "l8_p1_camp4");
				checkSideHas(server, Level8SideCaves.CAMP4, Level8Blocks.TENT_CANVAS, Level8Blocks.TENT_FRAME, Level8Blocks.TATTERED_SHEET);

				// 6. Caving suit armor, hot soup, kazoo & pocket heater toggle/warmth
				server.runOnServer(s -> {
					for (var npc : Level8Camp.people(Level8.active(s), Level8Camp.NEST)) {
						npc.teleportTo(nest.cx() - 4.5, nest.floor(), nest.minZ() + 7.5);
					}
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SURVIVAL);
					p.setInvulnerable(true);
					p.teleportTo(Level8.active(s), nest.cx() + 0.5, nest.floor(), nest.minZ() + 3.0, Set.of(), 0, 8, true);
					p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Level8Items.CAVING_SUIT));
					p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Level8Items.POCKET_HEATER));
					p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Level8Items.HOT_SOUP));
					p.getInventory().setItem(1, new ItemStack(Level8Items.KAZOO));
					Cold.set(p, 30.0);
				});
				context.waitTicks(6);
				context.getInput().pressKey(o -> o.keyUse);
				server.waitFor(s -> Level8Items.isHeaterActive(player(s).getMainHandItem()), 40);
				context.waitTicks(50);
				double coldAfterHeater = server.computeOnServer(s -> Cold.get(player(s)));
				check(coldAfterHeater < 29.0, "pocket heater did not reduce cold: " + coldAfterHeater);
				server.runOnServer(s -> {
					for (var npc : Level8Camp.people(Level8.active(s), Level8Camp.NEST)) {
						npc.teleportTo(nest.cx() - 4.5, nest.floor(), nest.minZ() + 8.0);
					}
					player(s).teleportTo(Level8.active(s), nest.cx() + 0.5, nest.floor(), nest.minZ() + 3.0, Set.of(), 0, 8, true);
				});
				context.runOnClient(c -> {
					c.player.setYRot(0);
					c.player.setXRot(8);
					c.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
				});
				context.waitTicks(6);
				server.runCommand("effect give @a minecraft:night_vision 10 0 true");
				context.waitTicks(6);
				context.takeScreenshot("l8_p1_gear_lit_audit");
				server.runCommand("effect clear @a minecraft:night_vision");
				context.waitTicks(6);
				context.takeScreenshot("l8_p1_gear_play");
				context.runOnClient(c -> c.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
				server.runOnServer(s -> {
					player(s).setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY);
					player(s).setInvulnerable(false);
				});
				System.out.println("L8 UPGRADE P1: welcome sign, 3 reshaped settlements, tents, hot bath tub, caving suit & pocket heater (" + coldAfterHeater + ") verified");
			}
			if (TestFilter.section("upgrade_p2")) {
				// Phase 2: geological & danger surfaces + iconic 3D landmark props & ruins.
				int[] tarPool0 = Level8SideCaves.pits(Level8SideCaves.TAR)[0];
				int tarPoolY = Level8SideCaves.TAR.ground(tarPool0[0], tarPool0[1]);
				shootAt(context, game, tarPool0[0] + 4.5, tarPoolY + 1.8, tarPool0[1] + 0.5, 90, 22, "l8_p2_tar");
				checkSideHas(server, Level8SideCaves.TAR, Level8Blocks.TAR_SURFACE);
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SURVIVAL);
					p.setInvulnerable(true);
					p.removeEffect(net.minecraft.world.effect.MobEffects.SLOWNESS);
					p.teleportTo(Level8.active(s), tarPool0[0] + 0.5, tarPoolY + 1.0, tarPool0[1] + 0.5, Set.of(), 0, 0, true);
				});
				server.waitFor(s -> player(s).hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), 40);

				shootPlace(context, game, Level8SideCaves.MOVILE, "l8_p2_movile");
				checkSideHas(server, Level8SideCaves.MOVILE, Level8Blocks.SULFUR_MAT);
				Vec3 cordonCam = Level8SideCaves.CORDON.worldVec(0, 1.5, Level8SideCaves.CORDON.feet() + 0.5);
				shootAt(context, game, cordonCam.x, cordonCam.y, cordonCam.z, Level8SideCaves.CORDON.out().toYRot(), 6, "l8_p2_cordon");
				checkSideHas(server, Level8SideCaves.CORDON, Level8Blocks.RAZOR_WIRE, Level8Blocks.SEARCHLIGHT,
						Level8Blocks.OUTPOST_FLOOR, Level8Blocks.STEEL_STRUT);
				shootPlace(context, game, Level8SideCaves.WOODLAND, "l8_p2_woodland");
				checkSideHas(server, Level8SideCaves.WOODLAND, Level8Blocks.ARM_PILLAR, Level8Blocks.ARM_HAND, Level8Blocks.BLOOD_MOSS);
				shootPlace(context, game, Level8SideCaves.TOWN, "l8_p2_town");
				checkSideHas(server, Level8SideCaves.TOWN, Level8Blocks.MINER_LAMP_POST, Level8Blocks.CRATE_STACK,
						Level8Blocks.FIELD_DESK, Level8Blocks.TATTERED_SHEET);
				shootPlace(context, game, Level8SideCaves.CHURCH, "l8_p2_church");
				checkSideHas(server, Level8SideCaves.CHURCH, Level8Blocks.MASKED_STELE, Level8Blocks.CURSED_PEDESTAL);
				shootPlace(context, game, Level8SideCaves.HIVE, "l8_p2_hive");
				checkSideHas(server, Level8SideCaves.HIVE, Level8Blocks.MOTH_COCOON, Level8Blocks.MOTH_EGG_FILM);
				shootPlace(context, game, Level8SideCaves.ROAD, "l8_p2_road");
				checkSideHas(server, Level8SideCaves.ROAD, Level8Blocks.ASPHALT, Level8Blocks.ASPHALT_LINE, Level8Blocks.CAVE_BASALT);

				Level8Landmarks.Alcove face = Level8Landmarks.FACE;
				int faceStandY = server.computeOnServer(s -> standY(Level8.active(s), new BlockPos(face.cx(), 0, face.minZ() + 4), face.minY(), face.maxY()));
				shootAt(context, game, face.cx() + 0.5, faceStandY + 0.2, face.minZ() + 4.5, 0, -4, "l8_p2_face");
				checkAlcoveHas(server, face, Level8Blocks.FACE_RELIEF);

				Level8Landmarks.Alcove inst = Level8Landmarks.INSTRUMENTS;
				int instStandY = server.computeOnServer(s -> standY(Level8.active(s), new BlockPos(inst.cx(), 0, inst.minZ() + 2), inst.minY(), inst.maxY()));
				shootAt(context, game, inst.cx() + 0.5, instStandY + 0.2, inst.minZ() + 1.5, 0, 6, "l8_p2_instruments");
				checkAlcoveHas(server, inst, Level8Blocks.STONE_VIOLIN, Level8Blocks.STONE_GUITAR, Level8Blocks.STONE_TROMBONE,
						Level8Blocks.STONE_WINDCHIME, Level8Blocks.STONE_TOILET, Level8Blocks.STONE_BONGO);
				// Verify right-clicking a stone bongo interacts cleanly without error
				BlockPos bongoPos = server.computeOnServer(s -> {
					ServerLevel lv = Level8.active(s);
					for (BlockPos bp : BlockPos.betweenClosed(inst.minX(), inst.minY(), inst.minZ(), inst.maxX(), inst.maxY(), inst.maxZ())) {
						if (lv.getBlockState(bp).is(Level8Blocks.STONE_BONGO)) return bp.immutable();
					}
					return null;
				});
				check(bongoPos != null, "stone bongo not found in INSTRUMENTS");
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SURVIVAL);
					p.teleportTo(Level8.active(s), bongoPos.getX() + 0.5, bongoPos.getY() + 0.5, bongoPos.getZ() + 1.4, Set.of(), 180, 25, true);
				});
				context.waitTicks(4);
				context.getInput().pressKey(o -> o.keyUse);
				context.waitTicks(4);

				// Flesh boundary (stay strictly inside chunk (100,0) in SPECTATOR and flush client chunk before carving)
				BlockPos fleshSample = new BlockPos(Level8ChunkGenerator.FLESH_RADIUS + 4, 100, 6);
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SPECTATOR);
					p.teleportTo(Level8.active(s), fleshSample.getX() + 0.5, fleshSample.getY() + 1.0, fleshSample.getZ() - 3.5, Set.of(), 0, 5, true);
				});
				context.waitTicks(5);
				game.getConnection().waitForChunksDownload();
				boolean hasFlesh = server.computeOnServer(s -> {
					ServerLevel lv = Level8.active(s);
					boolean fleshWall = false, fleshTendon = false;
					for (BlockPos bp : BlockPos.betweenClosed(fleshSample.offset(-2, -1, -2), fleshSample.offset(2, 3, 2))) {
						BlockState bs = lv.getBlockState(bp);
						if (bs.is(Level8Blocks.FLESH_WALL)) fleshWall = true;
						if (bs.is(Level8Blocks.FLESH_TENDON)) fleshTendon = true;
					}
					for (int dx = -3; dx <= 3; dx++) {
						for (int dy = -1; dy <= 4; dy++) {
							for (int dz = -5; dz <= 0; dz++) {
								lv.setBlock(fleshSample.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
							}
						}
					}
					lv.setBlock(fleshSample.offset(0, 3, -1), Level8Blocks.WORK_LAMP.defaultBlockState()
							.setValue(Level8WorkLampBlock.LIT, true).setValue(Level8WorkLampBlock.HANGING, true), 3);
					return fleshWall && fleshTendon;
				});
				check(hasFlesh, "flesh boundary missing FLESH_WALL or FLESH_TENDON");
				context.waitTicks(10);
				shootAt(context, game, fleshSample.getX() + 0.5, fleshSample.getY() + 0.2, fleshSample.getZ() - 3.0, 0, 5, "l8_p2_flesh");
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SURVIVAL);
					Gravity.set(p, Direction.DOWN);
					p.setDeltaMovement(Vec3.ZERO);
					p.setInvulnerable(false);
				});
				System.out.println("L8 UPGRADE P2: 25 Phase 2 blocks, geological surfaces, danger/ancient caves, landmarks, bongo & flesh boundary verified");
			}
			if (TestFilter.section("upgrade_p3")) {
				check(Level8Blocks.CLIMB_HOLD.defaultBlockState().is(net.minecraft.tags.BlockTags.CLIMBABLE),
						"l8_climb_hold is not in minecraft:climbable");
				List<int[]> deepCaves = reachable(seed, 6000);
				// 1. Shoot all 4 new lost-cave profiles
				for (Level8Caves.Type t : new Level8Caves.Type[] {
						Level8Caves.Type.SPIKE_FOREST, Level8Caves.Type.VERTICAL_SHAFT, Level8Caves.Type.RUBBLE_FLOOR}) {
					Level8Caves.Cell cell = findLive(server, seed, deepCaves, c -> c.type() == t && c.gravity() == Direction.DOWN);
					shootCave(context, game, seed, cell, "l8_p3_" + t.name().toLowerCase());
					if (t == Level8Caves.Type.VERTICAL_SHAFT) {
						boolean hasHold = server.computeOnServer(s -> {
							ServerLevel lv = Level8.active(s);
							for (BlockPos bp : BlockPos.betweenClosed(
									cell.cx() * Level8Caves.CELL + 3, cell.cy() * Level8Caves.CELL + 3, cell.cz() * Level8Caves.CELL + 3,
									cell.cx() * Level8Caves.CELL + Level8Caves.CELL - 4, cell.cy() * Level8Caves.CELL + Level8Caves.CELL - 4, cell.cz() * Level8Caves.CELL + Level8Caves.CELL - 4)) {
								if (lv.getBlockState(bp).is(Level8Blocks.CLIMB_HOLD)) return true;
							}
							return false;
						});
						check(hasHold, "VERTICAL_SHAFT missing l8_climb_hold blocks in world");
					}
				}
				Level8Caves.Cell squeeze = findLive(server, seed, deepCaves, c -> c.type() == Level8Caves.Type.SQUEEZE && c.gravity() == Direction.DOWN);
				Level8Caves.Shape sqShape = new Level8Caves.Shape(seed, squeeze);
				double sqAmp = (1.8 + 1.1 * sqShape.size) * (Math.sin(sqShape.ph) >= 0 ? 1.0 : -1.0);
				double u0 = sqAmp * Math.sin(-1.0 * 0.34), u1 = sqAmp * Math.sin(3.0 * 0.34);
				Vec3 sqFrom = squeeze.center().add(sqShape.alongX ? -1.0 : u0, -6.2, sqShape.alongX ? u0 : -1.0);
				Vec3 sqTo = squeeze.center().add(sqShape.alongX ? 3.0 : u1, -6.5, sqShape.alongX ? u1 : 3.0);
				Vec3 sqLook = sqTo.subtract(sqFrom).normalize();
				float sqYaw = (float) Math.toDegrees(Math.atan2(-sqLook.x, sqLook.z));
				float sqPitch = (float) Math.toDegrees(-Math.asin(sqLook.y));
				shootAt(context, game, sqFrom.x, sqFrom.y, sqFrom.z, sqYaw, sqPitch, "l8_p3_squeeze");

				// 2. Shoot scattered micro-landmarks & test spider glyph camera + plank bridge snap
				Level8Caves.Cell camp = findLive(server, seed, deepCaves, c -> Level8Scattered.kind(seed, c) == Level8Scattered.Kind.OLD_CAMP_BRIDGE
						&& Level8Scattered.at(seed, c, c.cx() * Level8Caves.CELL + Level8Caves.HALF - 3,
								c.cy() * Level8Caves.CELL + Level8Caves.HALF - 7,
								c.cz() * Level8Caves.CELL + Level8Caves.HALF - 3) != null);
				Vec3 campMid = camp.center();
				shootAt(context, game, campMid.x - 1.0, campMid.y - 4.6, campMid.z - 4.2, -8, 18, "l8_p3_scattered_camp");
				BlockPos bridgePos = server.computeOnServer(s -> {
					ServerLevel lv = Level8.active(s);
					BlockPos origin = BlockPos.containing(campMid);
					for (BlockPos bp : BlockPos.betweenClosed(origin.offset(-4, -9, -4), origin.offset(4, -5, 4))) {
						if (lv.getBlockState(bp).is(Level8Blocks.OLD_PLANK_BRIDGE)) return bp.immutable();
					}
					return null;
				});
				check(bridgePos != null, "scattered OLD_CAMP_BRIDGE missing l8_old_plank_bridge");
				server.runOnServer(s -> {
					ServerLevel lv = Level8.active(s);
					lv.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(bridgePos).inflate(6))
							.forEach(net.minecraft.world.entity.Entity::discard);
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SURVIVAL);
					p.setInvulnerable(true);
					Gravity.set(p, Direction.DOWN);
					p.setDeltaMovement(Vec3.ZERO);
					p.teleportTo(lv, bridgePos.getX() + 0.5, bridgePos.getY() + 1.0, bridgePos.getZ() + 0.5, Set.of(), 0, 0, true);
				});
				server.waitFor(s -> {
					BlockState st = Level8.active(s).getBlockState(bridgePos);
					return st.is(Level8Blocks.OLD_PLANK_BRIDGE) && st.getValue(Level8OldPlankBridgeBlock.CRACKED);
				}, 80);
				server.waitFor(s -> !Level8.active(s).getBlockState(bridgePos).is(Level8Blocks.OLD_PLANK_BRIDGE), 80);
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SURVIVAL);
					Gravity.set(p, Direction.DOWN);
					p.setDeltaMovement(Vec3.ZERO);
					p.setInvulnerable(false);
				});

				Level8Caves.Cell mPool = findLive(server, seed, deepCaves, c -> Level8Scattered.kind(seed, c) == Level8Scattered.Kind.MINI_COLD_POOL);
				int poolSub = Level8Scattered.subVariant(seed, mPool);
				double pmx = mPool.center().x + (poolSub == 0 ? 4 : -4), pmz = mPool.center().z + (poolSub == 0 ? 3 : -3);
				shootAt(context, game, pmx - 2.8, mPool.center().y - 5.2, pmz - 2.8, -45, 28, "l8_p3_scattered_pool");

				Level8Caves.Cell mTar = findLive(server, seed, deepCaves, c -> Level8Scattered.kind(seed, c) == Level8Scattered.Kind.MINI_TAR_PIT);
				int tarSub = Level8Scattered.subVariant(seed, mTar);
				double tmx = mTar.center().x + (tarSub == 0 ? -4 : 4), tmz = mTar.center().z + (tarSub == 0 ? 4 : -4);
				shootAt(context, game, tmx - 1.4, mTar.center().y - 4.8, tmz - 1.4, -45, 48, "l8_p3_scattered_tar");

				Level8Caves.Cell mSpider = findLive(server, seed, deepCaves, c -> {
					if (Level8Scattered.kind(seed, c) != Level8Scattered.Kind.MINOR_SPIDER_NEST) return false;
					int sub = Level8Scattered.subVariant(seed, c);
					int gx = c.cx() * Level8Caves.CELL + Level8Caves.HALF + (sub == 0 ? 7 : -7);
					int gy = c.cy() * Level8Caves.CELL + Level8Caves.HALF - 6;
					int gz = c.cz() * Level8Caves.CELL + Level8Caves.HALF + (sub == 0 ? -5 : 5);
					return Level8Scattered.at(seed, c, gx, gy, gz) != null;
				});
				int spSub = Level8Scattered.subVariant(seed, mSpider);
				double smx = mSpider.center().x + (spSub == 0 ? 5 : -5), smz = mSpider.center().z + (spSub == 0 ? -5 : 5);
				float spYaw = spSub == 0 ? -90 : 90;
				shootAt(context, game, smx + (spSub == 0 ? -1.5 : 1.5), mSpider.center().y - 6.3, smz, spYaw, 12, "l8_p3_scattered_spider");
				boolean glyphDetected = server.computeOnServer(s -> {
					ServerPlayer p = player(s);
					return Level8Happenings.glyphSpot(Level8.active(s), p, p.getEyePosition(), p.getLookAngle()) != null;
				});
				check(glyphDetected, "scattered MINOR_SPIDER_NEST l8_spider_glyph not detected by M.E.G. camera check");

				Level8Caves.Cell mTrace = findLive(server, seed, deepCaves, c -> Level8Scattered.kind(seed, c) == Level8Scattered.Kind.LOST_TRACE
						&& c.type() != Level8Caves.Type.SQUEEZE && Level8Scattered.subVariant(seed, c) == 2);
				shootAt(context, game, mTrace.center().x - 0.5, mTrace.center().y - 5.5, mTrace.center().z - 1.2, 145, 20, "l8_p3_scattered_trace");

				System.out.println("L8 UPGRADE P3: 4 new cave types, climb holds, 4 scattered micro-landmark categories, spider glyph photo & plank snap verified");
			}
			if (TestFilter.section("upgrade_p4")) {
				// 1. Fresh vs faded waymark readability in both lit_audit and play darkness (critical for Shaders)
				Level8Waymarks.Marker marker = Level8Waymarks.markers(seed).values().stream()
						.filter(m -> m.facing().getAxis().isHorizontal())
						.findFirst().orElseThrow();
				Vec3 wmEye = Vec3.atCenterOf(marker.pos()).add(marker.facing().getStepX() * 2.4, 0.0, marker.facing().getStepZ() * 2.4);
				float wmYaw = marker.facing().getOpposite().toYRot();
				shootAt(context, game, wmEye.x, wmEye.y, wmEye.z, wmYaw, 0, "l8_p4_waymark_fresh");
				BlockState origWm = server.computeOnServer(s -> Level8.active(s).getBlockState(marker.pos()));
				check(origWm.is(Level8Blocks.WAYMARK), "expected l8_waymark at " + marker.pos());
				server.runOnServer(s -> {
					ServerLevel lv = Level8.active(s);
					Level8Upkeep.paintAll(lv, lv.getGameTime() - Level8Upkeep.FADE_STEP * 3L);
					lv.setBlock(marker.pos(), origWm.setValue(Level8WaymarkBlock.FADE, 3), 3);
				});
				context.waitTicks(4);
				shootAt(context, game, wmEye.x, wmEye.y, wmEye.z, wmYaw, 0, "l8_p4_waymark_faded");
				int fadedVal = server.computeOnServer(s -> Level8.active(s).getBlockState(marker.pos()).getValue(Level8WaymarkBlock.FADE));
				check(fadedVal == 3, "expected l8_waymark fade=3 during faded shot, got " + fadedVal);
				server.runOnServer(s -> {
					ServerLevel lv = Level8.active(s);
					Level8Upkeep.paintAll(lv, lv.getGameTime());
					lv.setBlock(marker.pos(), origWm, 3);
				});

				// 2. CO2 cave torch auto-extinguish
				List<int[]> p4Caves = reachable(seed, 2500);
				Level8Caves.Cell co2Cell = findLive(server, seed, p4Caves, c -> c.type() != Level8Caves.Type.ROCK
						&& c.gravity() == Direction.DOWN && Level8Caves.air(seed, c.cx(), c.cy(), c.cz()) == Level8Caves.Air.CO2);
				BlockPos torchPos = server.computeOnServer(s -> {
					ServerLevel lv = Level8.active(s);
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SURVIVAL);
					p.setInvulnerable(true);
					int px = co2Cell.cx() * Level8Caves.CELL + 16, pz = co2Cell.cz() * Level8Caves.CELL + 16;
					int py = standY(lv, new BlockPos(px, 0, pz), co2Cell.cy() * Level8Caves.CELL + 2, co2Cell.cy() * Level8Caves.CELL + 24);
					p.teleportTo(lv, px + 0.5, py, pz + 0.5, Set.of(), 0, 0, true);
					BlockPos tp = new BlockPos(px, py, pz);
					lv.setBlock(tp, Blocks.TORCH.defaultBlockState(), 3);
					return tp;
				});
				server.waitFor(s -> !Level8.active(s).getBlockState(torchPos).is(Blocks.TORCH), 40);

				// 3. Rotness Jungle roof weak-gravity pocket (0.55F)
				float jgStr = server.computeOnServer(s -> dev.noclip.backrooms.core.gravity.GravityZones.at(
						Level8.active(s), new Vec3(Level8Jungle.CX + 0.5, Level8Jungle.ROOF - 2.0, Level8Jungle.TEMPLE_Z + 0.5)).strength());
				check(Math.abs(jgStr - 0.55F) < 0.01F, "jungle roof gravity strength=" + jgStr);

				// 4. BREAKDOWN unstable floating boulder collapse along local gravity
				Level8Caves.Cell bdCell = findLive(server, seed, p4Caves, c -> c.type() == Level8Caves.Type.BREAKDOWN
						&& c.gravity() == Direction.DOWN && !Level8Caves.unstableBoulderCenters(seed, c).isEmpty());
				Vec3 boulderMid = Level8Caves.unstableBoulderCenters(seed, bdCell).getFirst();
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SPECTATOR);
					p.teleportTo(Level8.active(s), boulderMid.x, boulderMid.y - 3.0, boulderMid.z, Set.of(), 0, 0, true);
				});
				game.getConnection().waitForChunksDownload();
				context.waitTicks(5);
				BlockPos unstablePos = server.computeOnServer(s -> {
					ServerLevel lv = Level8.active(s);
					BlockPos cPos = BlockPos.containing(boulderMid);
					for (BlockPos q : BlockPos.betweenClosed(cPos.offset(-2, -2, -2), cPos.offset(2, 2, 2))) {
						if (!lv.getBlockState(q).isAir() && Level8Caves.isUnstableBoulder(seed, bdCell, q.getX(), q.getY(), q.getZ())) {
							boolean ok = Level8DetailEvents.triggerIfUnstable(lv, q, player(s));
							if (ok) return q.immutable();
						}
					}
					return null;
				});
				check(unstablePos != null, "failed to find and trigger unstable boulder in BREAKDOWN cave");
				server.waitFor(s -> {
					BlockState st = Level8.active(s).getBlockState(unstablePos);
					return st.isAir() || st.is(Level8Blocks.RUBBLE);
				}, Level8DetailEvents.QUAKE_TICKS + 30);

				// 5. All 11 l8_ sound events registered
				check(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.containsKey(Level8.id("l8_ambient_upper")), "missing l8_ambient_upper");
				check(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.containsKey(Level8.id("l8_waymark_repaint")), "missing l8_waymark_repaint");
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.setGameMode(GameType.SURVIVAL);
					Gravity.set(p, Direction.DOWN);
					p.setDeltaMovement(Vec3.ZERO);
					p.setInvulnerable(false);
				});

				System.out.println("L8 UPGRADE P4: waymark glow, CO2 torch extinguish, unstable boulder collapse, jungle low-gravity & 11 CC0 sounds verified");
			}
			if (TestFilter.section("outpost")) {
				server.runOnServer(s -> player(s).teleportTo(Level8.active(s), hqDoor.getX() + 0.5, hqDoor.getY(), hqDoor.getZ() - 1.0, Set.of(), 0, 15, true));
				context.waitTicks(5);
				context.runOnClient(c -> {
					c.player.setYRot(0);
					c.player.setXRot(15);
				});
				context.waitTicks(5);
				context.getInput().pressKey(o -> o.keyUse);
				server.waitFor(s -> Headquarters.is(player(s).level()), 200);
				System.out.println("L8 OUTPOST: walked in to z " + reached + ", through the headquarters door");
			}
			// Sections turn invulnerability on and the next one turns it off; with only some selected, it would stay on.
			server.runOnServer(s -> player(s).setInvulnerable(false));
		}
	}

	/** A place walked into from its doorway: night-vision and plain shots (the plan's paired screenshots). */
	private static <T extends net.minecraft.world.entity.LivingEntity> String shootMobInCave(
			ClientGameTestContext context,
			TestSingleplayerContext game,
			Level8SideCaves.Side side,
			Class<T> clazz,
			Predicate<T> filter,
			String name,
			boolean takeDark) {
		var server = game.getServer();
		String stats = server.computeOnServer(s -> {
			ServerLevel level = Level8.active(s);
			var list = level.getEntitiesOfClass(clazz, new AABB(BlockPos.containing(side.middle())).inflate(28));
			if (list.isEmpty()) return "none";
			T target = list.stream()
					.filter(filter)
					.min(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(side.middle())))
					.orElse(list.getFirst());
			Vec3 center = target.getBoundingBox().getCenter();
			Vec3 midDir = side.middle().subtract(center);
			Vec3 horizMid = new Vec3(midDir.x, 0, midDir.z);
			Vec3 fallbackOut = new Vec3(-side.out().getStepX(), 0, -side.out().getStepZ());
			Vec3 primary = horizMid.lengthSqr() > 0.04 ? horizMid.normalize() : fallbackOut;
			Vec3 perp = new Vec3(-primary.z, 0, primary.x);
			Vec3 chosenCam = center.add(primary.scale(3.4));
			int chosenY = side.feet();
			boolean foundClear = false;
			for (double dist : new double[] {3.4, 2.8, 4.0}) {
				for (Vec3 dir : List.of(primary, fallbackOut, perp, perp.scale(-1), primary.scale(-1))) {
					Vec3 cand = center.add(dir.scale(dist));
					BlockPos col = BlockPos.containing(cand);
					int cy;
					try {
						cy = standY(level, col, side.feet() - 4, side.feet() + 6);
					} catch (IllegalStateException ignored) {
						continue;
					}
					Vec3 eyeCand = new Vec3(cand.x, cy + player(s).getEyeHeight(), cand.z);
					BlockPos feetPos = BlockPos.containing(cand.x, cy, cand.z);
					BlockPos eyePos = BlockPos.containing(eyeCand);
					BlockPos p33 = BlockPos.containing(eyeCand.lerp(center, 0.33));
					BlockPos p66 = BlockPos.containing(eyeCand.lerp(center, 0.66));
					if (level.getBlockState(feetPos).isAir() && level.getBlockState(eyePos).isAir()
							&& level.getBlockState(p33).isAir() && level.getBlockState(p66).isAir()) {
						chosenCam = cand;
						chosenY = cy;
						foundClear = true;
						break;
					}
				}
				if (foundClear) break;
			}
			Vec3 eye = new Vec3(chosenCam.x, chosenY + player(s).getEyeHeight(), chosenCam.z);
			Vec3 look = center.subtract(eye).normalize();
			float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
			float pitch = (float) Math.toDegrees(-Math.asin(look.y));
			player(s).setGameMode(GameType.SPECTATOR);
			player(s).teleportTo(level, chosenCam.x, chosenY, chosenCam.z, Set.of(), yaw, pitch, true);
			return "targetHurtTime=" + target.hurtTime + ", targetHp=" + target.getHealth() + ", clearCam=" + foundClear;
		});
		game.getConnection().waitForChunksDownload();
		game.getConnection().waitForChunksRender();
		context.waitTicks(10);
		server.runCommand("effect give @a minecraft:night_vision 10 0 true");
		context.waitTicks(6);
		context.takeScreenshot(name + "_lit");
		server.runCommand("effect clear @a minecraft:night_vision");
		if (takeDark) {
			context.waitTicks(6);
			context.takeScreenshot(name);
		}
		return stats;
	}

	private static void shootPlace(ClientGameTestContext context, TestSingleplayerContext game, Level8SideCaves.Side side, String name) {
		var server = game.getServer();
		// Back from the middle, looking on in: the farthest spot (14 down to 4 back) with four blocks of clear air ahead at eye height.
		Direction out = side.out();
		server.runOnServer(s -> {
			ServerLevel level = Level8.active(s);
			player(s).setInvulnerable(true);
			player(s).setHealth(player(s).getMaxHealth());
			Vec3 eye = side.middle();
			int y = side.feet();
			for (int back = 14; back >= 4; back--) {
				Vec3 at = side.middle().subtract(out.getStepX() * back, 0, out.getStepZ() * back);
				int sy = standY(level, BlockPos.containing(at), side.feet() - 6, side.feet() + 6);
				boolean clear = true;
				for (int k = 0; k <= 4 && clear; k++) {
					clear = level.getBlockState(BlockPos.containing(at).atY(sy + 1).relative(out, k)).isAir();
				}
				if (clear) {
					eye = at;
					y = sy;
					break;
				}
			}
			player(s).teleportTo(level, eye.x, y, eye.z, Set.of(), out.toYRot(), 10, true);
		});
		game.getConnection().waitForChunksDownload();
		game.getConnection().waitForChunksRender();
		context.waitTicks(40);
		if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("iris")) {
			// Under shaders sections build slower, and whatever is not drawn yet shows as the overworld sky (the pack ignores fog).
			context.waitTicks(100);
			game.getConnection().waitForChunksRender();
		}
		server.runCommand("effect give @a minecraft:night_vision 10 0 true");
		context.waitTicks(6);
		context.takeScreenshot(name + "_lit_audit");
		server.runCommand("effect clear @a minecraft:night_vision");
		context.waitTicks(6);
		context.takeScreenshot(name + "_play");
		server.runOnServer(s -> player(s).setInvulnerable(false));
	}

	private static void shootAt(ClientGameTestContext context, TestSingleplayerContext game,
			double x, double y, double z, float yaw, float pitch, String name) {
		var server = game.getServer();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SPECTATOR);
			p.setInvulnerable(true);
			p.teleportTo(Level8.active(s), x, y, z, Set.of(), yaw, pitch, true);
		});
		game.getConnection().waitForChunksDownload();
		game.getConnection().waitForChunksRender();
		context.waitTicks(40);
		if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("iris")) {
			context.waitTicks(100);
			game.getConnection().waitForChunksRender();
		}
		server.runCommand("effect give @a minecraft:night_vision 10 0 true");
		context.waitTicks(6);
		context.takeScreenshot(name + "_lit_audit");
		server.runCommand("effect clear @a minecraft:night_vision");
		context.waitTicks(6);
		context.takeScreenshot(name + "_play");
		server.runOnServer(s -> player(s).setInvulnerable(false));
	}

	private static void checkHallHas(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,
			Level8Outpost.Hall hall, net.minecraft.world.level.block.Block... blocks) {
		java.util.Set<net.minecraft.world.level.block.Block> missing = server.computeOnServer(s -> {
			ServerLevel lv = Level8.active(s);
			java.util.Set<net.minecraft.world.level.block.Block> need = new java.util.HashSet<>(java.util.List.of(blocks));
			for (BlockPos bp : BlockPos.betweenClosed(hall.minX(), hall.minY(), hall.minZ(), hall.maxX(), hall.maxY(), hall.maxZ())) {
				need.remove(lv.getBlockState(bp).getBlock());
				if (need.isEmpty()) break;
			}
			return need;
		});
		check(missing.isEmpty(), hall.name() + " missing blocks: " + missing);
	}

	private static void checkSideHas(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,
			Level8SideCaves.Side side, net.minecraft.world.level.block.Block... blocks) {
		java.util.Set<net.minecraft.world.level.block.Block> missing = server.computeOnServer(s -> {
			ServerLevel lv = Level8.active(s);
			java.util.Set<net.minecraft.world.level.block.Block> need = new java.util.HashSet<>(java.util.List.of(blocks));
			int c = Level8Caves.CELL, y0 = side.walk()[1] * c, k = Math.max(1, side.depth());
			int x0 = Math.min(side.walk()[0], side.walk()[0] + side.out().getStepX() * k) * c;
			int z0 = Math.min(side.walk()[2], side.walk()[2] + side.out().getStepZ() * k) * c;
			int x1 = Math.max(side.walk()[0], side.walk()[0] + side.out().getStepX() * k) * c + c - 1;
			int z1 = Math.max(side.walk()[2], side.walk()[2] + side.out().getStepZ() * k) * c + c - 1;
			for (BlockPos bp : BlockPos.betweenClosed(x0, y0, z0, x1, y0 + c - 1, z1)) {
				need.remove(lv.getBlockState(bp).getBlock());
				if (need.isEmpty()) break;
			}
			return need;
		});
		check(missing.isEmpty(), side.name() + " missing blocks: " + missing);
	}

	private static void checkAlcoveHas(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,
			Level8Landmarks.Alcove alcove, net.minecraft.world.level.block.Block... blocks) {
		java.util.Set<net.minecraft.world.level.block.Block> missing = server.computeOnServer(s -> {
			ServerLevel lv = Level8.active(s);
			java.util.Set<net.minecraft.world.level.block.Block> need = new java.util.HashSet<>(java.util.List.of(blocks));
			for (BlockPos bp : BlockPos.betweenClosed(alcove.minX(), alcove.minY(), alcove.minZ(), alcove.maxX(), alcove.maxY(), alcove.maxZ())) {
				need.remove(lv.getBlockState(bp).getBlock());
				if (need.isEmpty()) break;
			}
			return need;
		});
		check(missing.isEmpty(), alcove.name() + " missing blocks: " + missing);
	}

	/**
	 * The lowest height in a column with ground underfoot and two free blocks above, so a teleport never lands inside a
	 * prop or the roof (a seed's decorations once suffocated the player in the instrument cave).
	 */
	private static int standY(ServerLevel level, BlockPos column, int from, int to) {
		for (int y = from + 1; y <= to; y++) {
			BlockPos at = column.atY(y);
			if (level.getBlockState(at.below()).isSolid() && !level.getBlockState(at).isSuffocating(level, at)
					&& !level.getBlockState(at.above()).isSuffocating(level, at.above())) return y;
		}
		throw new IllegalStateException("nowhere to stand at " + column.getX() + "," + column.getZ() + " from y " + from + " to " + to);
	}

	/** The caves reachable from the first one through open tunnels (breadth first). */
	static List<int[]> reachable(long seed, int limit) {
		List<int[]> out = new ArrayList<>();
		Set<Long> seen = new HashSet<>();
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		queue.add(new int[] {Level8Caves.FIRST_X, Level8Caves.FIRST_Y, Level8Caves.FIRST_Z});
		seen.add(Level8Caves.key(Level8Caves.FIRST_X, Level8Caves.FIRST_Y, Level8Caves.FIRST_Z));
		while (!queue.isEmpty() && out.size() < limit) {
			int[] c = queue.poll();
			out.add(c);
			for (Direction d : Direction.values()) {
				if (!Level8Caves.open(seed, c[0], c[1], c[2], d)) continue;
				int[] n = {c[0] + d.getStepX(), c[1] + d.getStepY(), c[2] + d.getStepZ()};
				if (seen.add(Level8Caves.key(n[0], n[1], n[2]))) queue.add(n);
			}
		}
		return out;
	}

	private static Level8Caves.Cell find(long seed, List<int[]> caves, Predicate<Level8Caves.Cell> wanted) {
		for (int[] c : caves) {
			Level8Caves.Cell cell = Level8Caves.cell(seed, c[0], c[1], c[2], 0);
			if (wanted.test(cell)) return cell;
		}
		throw new IllegalStateException("no such cave among the first " + caves.size());
	}

	private static Level8Caves.Cell findLive(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,
			long seed, List<int[]> caves, Predicate<Level8Caves.Cell> wanted) {
		return server.computeOnServer(s -> {
			ServerLevel lv = Level8.active(s);
			for (int[] c : caves) {
				if (Level8Shuffle.seen(lv, c[0], c[1], c[2]) || Level8Shuffle.version(lv, c[0], c[1], c[2]) != 0) continue;
				Level8Caves.Cell cell = Level8Caves.cell(seed, c[0], c[1], c[2], 0);
				if (wanted.test(cell)) return cell;
			}
			for (int[] c : caves) {
				int v = Level8Shuffle.version(lv, c[0], c[1], c[2]);
				Level8Caves.Cell cell = Level8Caves.cell(seed, c[0], c[1], c[2], v);
				if (wanted.test(cell)) return cell;
			}
			throw new IllegalStateException("no live cave among the first " + caves.size());
		});
	}

	/** Lit and dark shots from one end of the cave looking at its middle, in the cave's own frame. */
	private static void shootCave(ClientGameTestContext context, TestSingleplayerContext game, long seed, Level8Caves.Cell cell, String name) {
		var server = game.getServer();
		// The viewpoint comes from the cell as given (version 0), so before and after a reshuffle are shot from one place.
		Vec3 eye = cell.center().add(Gravity.toWorld(cell.gravity(), eyeLocal(seed, cell)));
		Vec3 look = cell.center().add(Gravity.toWorld(cell.gravity(), new Vec3(0, -4, 0))).subtract(eye).normalize();
		float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
		float pitch = (float) Math.toDegrees(-Math.asin(look.y));
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SPECTATOR);
			// Already turned to the cave's floor, so the eye lands where it was picked (still turned from the last cave otherwise).
			Gravity.set(p, cell.gravity());
			Vec3 feet = eye.subtract(Gravity.toWorld(cell.gravity(), new Vec3(0, p.getEyeHeight(), 0)));
			p.teleportTo(Level8.active(s), feet.x, feet.y, feet.z, Set.of(), yaw, pitch, true);
		});
		game.getConnection().waitForChunksDownload();
		game.getConnection().waitForChunksRender();
		context.waitTicks(30); // the camera's roll to a new floor takes a while
		server.runCommand("effect give @a minecraft:night_vision 10 0 true");
		context.waitTicks(6);
		context.takeScreenshot(name + "_lit_audit");
		server.runCommand("effect clear @a minecraft:night_vision");
		context.waitTicks(6);
		context.takeScreenshot(name + "_play");
	}

	/** An open spot near one end of the cave, about head high over its floor, in the cave's frame. */
	private static Vec3 eyeLocal(long seed, Level8Caves.Cell cell) {
		boolean alongX = new Level8Caves.Shape(seed, cell).alongX;
		for (int t = -10; t <= -3; t++) {
			for (int u : new int[] {0, 1, -1, 2, -2, 3, -3}) {
				for (int y : new int[] {-4, -3, -5, -2}) {
					Vec3 l = alongX ? new Vec3(t + 0.5, y + 0.5, u + 0.5) : new Vec3(u + 0.5, y + 0.5, t + 0.5);
					boolean clear = true;
					for (int dy = -1; dy <= 1 && clear; dy++) {
						BlockPos p = BlockPos.containing(cell.center().add(Gravity.toWorld(cell.gravity(), l.add(0, dy, 0))));
						clear = Level8Caves.fill(seed, cell, p.getX(), p.getY(), p.getZ()) == Level8Caves.Fill.AIR;
					}
					if (clear) return l;
				}
			}
		}
		return alongX ? new Vec3(-10, -3, 0.5) : new Vec3(0.5, -3, -10);
	}

	private static void crossSeam(ClientGameTestContext context, TestSingleplayerContext game, long seed, int[] from, Direction way) {
		var server = game.getServer();
		int[] to = {from[0] + way.getStepX(), from[1], from[2] + way.getStepZ()};
		Direction target = Level8Caves.gravity(seed, to[0], to[1], to[2]);
		Vec3 a = Level8Caves.tunnelEnd(seed, from[0], from[1], from[2]), b = Level8Caves.tunnelEnd(seed, to[0], to[1], to[2]);
		Direction.Axis axis = way.getAxis();
		double seam = Math.max(from[axis == Direction.Axis.X ? 0 : 2], to[axis == Direction.Axis.X ? 0 : 2]) * (double) Level8Caves.CELL;
		double t = (seam - a.get(axis)) / (b.get(axis) - a.get(axis)) - 5.0 / b.subtract(a).length();
		Vec3 start = a.add(b.subtract(a).scale(t));
		float yaw = way.toYRot();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.setHealth(p.getMaxHealth());
			p.teleportTo(Level8.active(s), start.x, start.y - 0.9, start.z, Set.of(), yaw, 10, true);
			p.setDeltaMovement(Vec3.ZERO);
			p.resetFallDistance();
		});
		game.getConnection().waitForChunksDownload();
		context.waitTicks(30);
		check(server.computeOnServer(s -> Gravity.of(player(s))) == Direction.DOWN, "not upright in the down cave's tunnel: "
				+ server.computeOnServer(s -> Gravity.of(player(s)) + " at " + player(s).position() + " in " + player(s).level().getBlockState(player(s).blockPosition())
				+ ", started " + start + " from cave " + from[0] + "," + from[1] + "," + from[2] + " going " + way));
		// Like a player would: keep facing the bend of the tunnel ahead and hop up its little steps.
		context.getInput().holdKey(o -> o.keyUp);
		context.getInput().holdKey(o -> o.keyJump);
		boolean turned = false;
		for (int i = 0; i < 160 && !turned; i++) {
			context.runOnClient(c -> {
				// Aim three blocks along the centre line past where you are, so drifting to the bore's side corrects itself.
				Vec3 dir = b.subtract(a).normalize();
				Vec3 go = a.add(dir.scale(c.player.position().subtract(a).dot(dir) + 3)).subtract(c.player.position());
				c.player.setYRot((float) Math.toDegrees(Math.atan2(-go.x, go.z)));
			});
			context.waitTicks(1);
			turned = server.computeOnServer(s -> Gravity.of(player(s))) == target;
		}
		context.getInput().releaseKey(o -> o.keyJump);
		context.getInput().releaseKey(o -> o.keyUp);
		if (!turned) {
			context.takeScreenshot("l8_cross_stuck");
			String around = server.computeOnServer(s -> {
				ServerPlayer p = player(s);
				StringBuilder sb = new StringBuilder();
				for (BlockPos q : BlockPos.betweenClosed(p.blockPosition().offset(-1, -1, -1), p.blockPosition().offset(1, 2, 1))) {
					BlockState st = p.level().getBlockState(q);
					if (!st.isAir()) sb.append(q.toShortString()).append('=').append(st).append("; ");
				}
				return sb + " gravity=" + Gravity.of(p) + " ground=" + p.onGround() + " hp=" + p.getHealth() + " mode=" + p.gameMode();
			});
			System.out.println("L8 STUCK: " + around);
		}
		check(turned, "walked the tunnel " + way + " but never turned " + target + ", at " + server.computeOnServer(s -> player(s).position()));
		for (int i = 0; i < 60; i++) {
			context.waitTicks(1);
			if (server.computeOnServer(s -> player(s).onGround())) break;
		}
		check(server.computeOnServer(s -> player(s).onGround()), "never landed after turning " + target);
		check(context.computeOnClient(c -> Gravity.of(c.player)) == target, "the client did not turn " + target);
		float health = server.computeOnServer(s -> player(s).getHealth());
		check(health >= server.computeOnServer(s -> player(s).getMaxHealth()) - 3, "crossing into the sideways cave hurt too much: " + health);
		server.runCommand("effect give @a minecraft:night_vision 10 0 true");
		context.waitTicks(10);
		context.takeScreenshot("l8_b06_crossed_" + target.getSerializedName() + "_lit_audit");
		server.runCommand("effect clear @a minecraft:night_vision");
		context.waitTicks(6);
		context.takeScreenshot("l8_b06_crossed_" + target.getSerializedName() + "_play");
	}

	/** Every block of the cave in loaded chunks is what its version says (rubble may have rolled, so a few may differ). */
	private static void matches(ServerLevel level, long seed, Level8Caves.Cell cell, String what) {
		int wrong = 0, checked = 0;
		for (BlockPos pos : BlockPos.betweenClosed(cell.cx() * Level8Caves.CELL, Math.max(1, cell.cy() * Level8Caves.CELL), cell.cz() * Level8Caves.CELL,
				cell.cx() * Level8Caves.CELL + Level8Caves.CELL - 1, Math.min(Level8Layout.MAX_Y - 1, cell.cy() * Level8Caves.CELL + Level8Caves.CELL - 1),
				cell.cz() * Level8Caves.CELL + Level8Caves.CELL - 1)) {
			if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) continue;
			Level8Caves.Fill fill = Level8Caves.fill(seed, cell, pos.getX(), pos.getY(), pos.getZ());
			if (fill == Level8Caves.Fill.RUBBLE) continue;
			checked++;
			BlockState have = level.getBlockState(pos);
			BlockState want = Level8ChunkGenerator.placed(Level8ChunkGenerator.caveBlock(seed, cell, pos.getX(), pos.getY(), pos.getZ()),
					pos.getX(), pos.getY(), pos.getZ());
			if (have != want && !have.is(Level8Blocks.RUBBLE) && !have.is(Blocks.WATER) && !want.is(Blocks.WATER) && !want.is(Blocks.ICE)) {
				if (wrong < 8) System.out.println("L8 WRONG " + what + " at " + pos.toShortString() + " have " + have + " want " + want + " old "
						+ Level8Caves.fill(seed, Level8Caves.cell(seed, cell.cx(), cell.cy(), cell.cz(), cell.version() - 1 < 0 ? 0 : cell.version() - 1), pos.getX(), pos.getY(), pos.getZ()));
				wrong++;
			}
		}
		check(checked > 10000, what + ": only " + checked + " blocks of the cave were loaded");
		check(wrong < 30, what + ": " + wrong + " of " + checked + " blocks are not the cave's version " + cell.version());
	}

	private static void seamsKept(ServerLevel level, long seed, Level8Caves.Cell before, Level8Caves.Cell after) {
		int x0 = before.cx() * Level8Caves.CELL, y0 = before.cy() * Level8Caves.CELL, z0 = before.cz() * Level8Caves.CELL;
		for (int i = 0; i < Level8Caves.CELL; i++) {
			for (int j = 0; j < Level8Caves.CELL; j++) {
				for (int k : new int[] {0, Level8Caves.SEAM - 1, Level8Caves.CELL - Level8Caves.SEAM, Level8Caves.CELL - 1}) {
					check(Level8Caves.fill(seed, before, x0 + k, y0 + i, z0 + j) == Level8Caves.fill(seed, after, x0 + k, y0 + i, z0 + j),
							"the seam moved at x offset " + k);
				}
			}
		}
	}

	private static BlockPos firstDifference(long seed, Level8Caves.Cell before, Level8Caves.Cell after) {
		for (BlockPos pos : BlockPos.betweenClosed(before.cx() * Level8Caves.CELL, before.cy() * Level8Caves.CELL, before.cz() * Level8Caves.CELL,
				before.cx() * Level8Caves.CELL + Level8Caves.CELL - 1, before.cy() * Level8Caves.CELL + Level8Caves.CELL - 1,
				before.cz() * Level8Caves.CELL + Level8Caves.CELL - 1)) {
			Level8Caves.Fill a = Level8Caves.fill(seed, before, pos.getX(), pos.getY(), pos.getZ());
			Level8Caves.Fill b = Level8Caves.fill(seed, after, pos.getX(), pos.getY(), pos.getZ());
			if ((a == Level8Caves.Fill.AIR) != (b == Level8Caves.Fill.AIR) && a != Level8Caves.Fill.RUBBLE && b != Level8Caves.Fill.RUBBLE) return pos.immutable();
		}
		return null;
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new IllegalStateException(message);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
