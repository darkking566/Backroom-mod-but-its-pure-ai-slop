package dev.noclip.backrooms.level0p1;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.level0.Level0;
import dev.noclip.backrooms.level0p1.ZenithLayout.Kind;
import dev.noclip.backrooms.level0p1.ZenithLayout.Room;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Plays Level 0.1 in a real client: in through the beacon, a look round the airlock, a room of every kind, the
 * stairs, an atrium, the promenade, the middle with its singularity; doors that open by themselves; the way back to
 * Level 0, a random cut-out, and the hatch in Level 0.
 */
public final class Level0p1ClientTest implements FabricClientGameTest {
	private long seed;

	private static boolean only(String section) {
		return dev.noclip.backrooms.TestFilter.section(section);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!dev.noclip.backrooms.TestFilter.level("level0p1")) return;
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			// Not a newcomer: the first trip's cable (core.story.FirstTrip) belongs to the story test.
			server.runOnServer(s -> s.getPlayerList().getPlayers().forEach(p -> { p.setAttached(dev.noclip.backrooms.core.story.FirstTrip.DONE, true); p.setAttached(dev.noclip.backrooms.core.story.Wanderer.LED, true); }));
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runCommand("gamemode survival @a");

			enterWithBeacon(context, game);
			ZenithBlackouts.holdOff(20 * 60 * 10);
			seed = server.computeOnServer(s -> ZenithChunkGenerator.planSeed(station(s).getChunkSource().randomState()));
			BlockPos arrival = server.computeOnServer(s -> player(s).blockPosition());
			server.runOnServer(s -> {
				check(ZenithLayout.room(seed, Math.floorDiv(arrival.getX(), 16), Math.floorDiv(arrival.getZ(), 16), Math.floorDiv(arrival.getY(), 8)) == Room.AIRLOCK,
						"arrived outside an airlock at " + arrival);
				check(!player(s).isInWall(), "arrived inside a wall");
				checkGenerated(station(s), arrival);
			});

			server.runCommand("gamemode spectator @a");
			int mx = Math.floorDiv(arrival.getX(), 16) * 16, mz = Math.floorDiv(arrival.getZ(), 16) * 16;
			shoot(context, game, mx + 7.5, arrival.getY(), mz + 7.5, -135, 5, "level0p1_airlock");
			shoot(context, game, mx + 10.5, arrival.getY(), mz + 6.5, 0, 5, "level0p1_airlock_doorway");
			if (only("rooms")) rooms(context, game, arrival);
			if (only("variants")) variants(context, game, arrival);
			if (only("poi")) pointsOfInterest(context, game, arrival);
			if (only("zones")) zones(context, game, arrival);
			if (only("details")) details(context, game, arrival);
			if (only("stairs")) stairs(context, game);
			if (only("atrium")) atrium(context, game);
			if (only("middle")) middle(context, game);
			if (only("robots")) robots(context, game, arrival);
			if (only("blackout")) blackout(context, game, arrival);
			if (only("doors")) doors(context, game, arrival);
			if (only("ways")) ways(context, game, arrival);
			if (only("hatch")) hatch(context, game);
			if (only("blocks")) blocks(game);
			if (only("props")) props(context, game);
		}
	}

	/** The B.N.T.G.'s way in: a beacon used in Level 0 takes you through. */
	private void enterWithBeacon(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runCommand("execute in noclip_backrooms:level_0 run tp @a 32.5 33 41.5");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		server.runOnServer(s -> check(LevelExits.isOpen("0.1"), "Level 0.1 did not open its way in"));
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a weapon.mainhand with noclip_backrooms:bntg_beacon 1");
		context.waitTicks(5);
		context.getInput().pressMouse(1);
		server.waitFor(s -> Level0p1.is(player(s).level()), 200);
		game.getConnection().waitForChunksDownload();
		context.waitTicks(40);
		game.getConnection().waitForChunksRender();
		server.runOnServer(s -> check(!player(s).getInventory().contains(st -> st.is(ZenithItems.BNTG_BEACON)), "the beacon was not used up"));
	}

	/** A room of each kind, from just inside its cross, looking at a corner. */
	private void rooms(ClientGameTestContext context, TestSingleplayerContext game, BlockPos from) {
		for (Room kind : Room.values()) {
			if (kind == Room.AIRLOCK) continue;
			int[] at = findRoom(from, kind);
			if (at == null) continue;
			shoot(context, game, at[0] * 16 + 10.5, at[2] * 8 + 1, at[1] * 16 + 10.5, 135, 18, "level0p1_room_" + kind.name().toLowerCase(Locale.ROOT));
		}
		int[] corridor = findRoom(from, Room.BEDROOM);
		if (corridor != null) shoot(context, game, corridor[0] * 16 + 2.5, corridor[2] * 8 + 1, corridor[1] * 16 + 20.5, 270, 0, "level0p1_corridor");
	}

	/** Merged halls, two-story rooms, sunken pits, raised platforms, cubicles, and narrow halls. */
	private void variants(ClientGameTestContext context, TestSingleplayerContext game, BlockPos from) {
		int[] merged = findVariant(from, null, true);
		if (merged != null) {
			int[] b = ZenithLayout.roomBounds(seed, merged[0], merged[1], merged[2]);
			shoot(context, game, b[0] * 16 + 9.5, merged[2] * 8 + 1, b[1] * 16 + 9.5, -45, 5, "level0p1_variant_merged");
		}
		int[] twoStory = findVariant(from, ZenithLayout.Shape.DOUBLE_LOWER, false);
		if (twoStory != null) {
			shoot(context, game, twoStory[0] * 16 + 10.5, twoStory[2] * 8 + 1.5, twoStory[1] * 16 + 10.5, 135, -20, "level0p1_variant_double_lower");
			shoot(context, game, twoStory[0] * 16 + 10.5, (twoStory[2] + 1) * 8 + 2.5, twoStory[1] * 16 + 10.5, 135, 25, "level0p1_variant_double_upper");
		}
		for (ZenithLayout.Shape s : new ZenithLayout.Shape[] {
				ZenithLayout.Shape.SUNKEN_PIT, ZenithLayout.Shape.RAISED_DAIS, ZenithLayout.Shape.CUBICLES, ZenithLayout.Shape.NARROW_HALL}) {
			int[] at = findVariant(from, s, false);
			if (at == null) continue;
			shoot(context, game, at[0] * 16 + 10.5, at[2] * 8 + 1.5, at[1] * 16 + 10.5, 135, 14,
					"level0p1_variant_" + s.name().toLowerCase(Locale.ROOT));
		}
		// The reshaped rooms: two opposite views from the middle of the cross, since what makes them is in the corners.
		for (ZenithLayout.Shape s : ZenithLayout.Shape.values()) {
			if (s.compareTo(ZenithLayout.Shape.OCTAGON) < 0 || s.compareTo(ZenithLayout.Shape.TIERED) > 0) continue;
			int[] at = findVariant(from, s, false);
			if (at == null) continue;
			for (int yaw : new int[] {135, -45}) {
				shoot(context, game, at[0] * 16 + 10.0, at[2] * 8 + 1.5, at[1] * 16 + 10.0, yaw, s == ZenithLayout.Shape.VAULT ? -25 : 8,
						"level0p1_variant_" + s.name().toLowerCase(Locale.ROOT) + (yaw > 0 ? "_nw" : "_se"));
			}
			// The ring's walkway is behind its inner wall: look along it from a corner.
			if (s == ZenithLayout.Shape.RING_ROOM) shoot(context, game, at[0] * 16 + 5.5, at[2] * 8 + 1, at[1] * 16 + 5.5, -90, 5, "level0p1_variant_ring_room_walkway");
		}
		// The shapes through two decks and more. Wreckage and shafts are often unlit, so these are shot with night vision.
		game.getServer().runCommand("effect give @a minecraft:night_vision infinite 0 true");
		int[] shaft = findFar(from, ZenithLayout.Shape.SHAFT);
		if (shaft != null) {
			// findFar meets the bottom deck first: stand on the third, with the drop below and the bridges above.
			double x = shaft[0] * 16 + 10.0, z = shaft[1] * 16 + 10.0;
			shoot(context, game, x, (shaft[2] + 2) * 8 + 1, z, 135, 40, "level0p1_variant_shaft_down");
			shoot(context, game, x, (shaft[2] + 2) * 8 + 1, z, 135, -55, "level0p1_variant_shaft_up");
			shoot(context, game, shaft[0] * 16 + 10.0, shaft[2] * 8 + 1, shaft[1] * 16 + 6.5, 125, 15, "level0p1_variant_shaft_bottom");
		}
		int[] grand = findFar(from, ZenithLayout.Shape.GRAND_STAIR);
		if (grand != null) {
			int[] bounds = ZenithLayout.roomBounds(seed, grand[0], grand[1], grand[2]);
			boolean alongX = bounds[2] > bounds[0];
			double x = bounds[0] * 16 + 4, z = bounds[1] * 16 + 4;
			shoot(context, game, x + (alongX ? 5.5 : 6.5), grand[2] * 8 + 1, z + (alongX ? 6.5 : 5.5), alongX ? -125 : 35, 0, "level0p1_variant_grand_stair");
			shoot(context, game, x + (alongX ? 5.0 : 5.5), grand[2] * 8 + 9, z + (alongX ? 5.5 : 5.0), alongX ? -125 : 35, 35, "level0p1_variant_grand_upper");
		}
		int[] breach = findFar(from, ZenithLayout.Shape.BREACH);
		if (breach != null) {
			int x0 = breach[0] * 16 + 4, z0 = breach[1] * 16 + 4;
			// The fallen corner is the one where the fourth step stands: against the west or east wall, four in.
			for (int corner = 0; corner < 4; corner++) {
				int dx = (corner & 1) == 0 ? -1 : 1, dz = (corner & 2) == 0 ? -1 : 1;
				ZenithLayout.Kind step = ZenithLayout.kind(ZenithLayout.cell(seed, x0 + (dx < 0 ? 1 : 10), breach[2] * 8 + 4, z0 + (dz < 0 ? 4 : 7)));
				if (step != ZenithLayout.Kind.FLOOR_WORN && step != ZenithLayout.Kind.WALL_DAMAGED) continue;
				float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
				shoot(context, game, x0 + 6.0 - dx * 3.0, breach[2] * 8 + 1, z0 + 6.0 - dz * 3.0, yaw, -10, "level0p1_variant_breach_below");
				// From the floor kept at the edge, looking along the corner into the hole.
				shoot(context, game, x0 + (dx < 0 ? 4.5 : 7.5), breach[2] * 8 + 9, z0 + (dz < 0 ? 2.5 : 9.5), dx < 0 ? 90 : -90, 50, "level0p1_variant_breach_above");
				break;
			}
		}
		game.getServer().runCommand("effect clear @a minecraft:night_vision");
		outerShapes(context, game);
		// Down each reshaped corridor from the crossing at its near end.
		for (ZenithLayout.Passage passage : ZenithLayout.Passage.values()) {
			int[] at = passage == ZenithLayout.Passage.PLAIN ? null : findPassage(from, passage);
			if (at == null) continue;
			boolean north = at[3] == 1;
			shoot(context, game, at[0] * 16 + (north ? 2.5 : 2.0), at[2] * 8 + 1, at[1] * 16 + (north ? 2.0 : 2.5), north ? 270 : 0, 8,
					"level0p1_passage_" + passage.name().toLowerCase(Locale.ROOT));
		}
	}

	/** The three shapes at the promenade and the inner skin, on a deck near the equator. */
	private void outerShapes(ClientGameTestContext context, TestSingleplayerContext game) {
		game.getServer().runCommand("effect give @a minecraft:night_vision infinite 0 true");
		tall:
		for (int pair : new int[] {1, -1, 2, -2, 3, -3}) {
			for (int s = 0; s < 24; s++) {
				if (!ZenithLayout.tallStretch(seed, s, pair)) continue;
				double angle = (s + 0.2) / 24 * Math.PI * 2;
				// Looking along the street and towards the windows, from below and from the walkway above.
				float yaw = (float) Math.toDegrees(angle) + 30;
				shootAt(context, game, ZenithLayout.RI + 9, angle, 2 * pair * 8 + 1, yaw, -20, "level0p1_variant_tall_below");
				shootAt(context, game, ZenithLayout.RI + 10, angle, (2 * pair + 1) * 8 + 1, yaw, 30, "level0p1_variant_tall_above");
				break tall;
			}
		}
		for (ZenithLayout.Rim rim : new ZenithLayout.Rim[] {ZenithLayout.Rim.POD, ZenithLayout.Rim.TEAR}) {
			found:
			for (int k : new int[] {1, -1, 2, -2, 3, -3, 4, -4, 5, -5}) {
				for (int slot = 0; slot < 48; slot++) {
					if (ZenithLayout.rim(seed, slot, k) != rim) continue;
					double angle = (slot + 0.5) / 48 * Math.PI * 2;
					float inwards = (float) Math.toDegrees(angle) + 90;
					String name = "level0p1_variant_" + rim.name().toLowerCase(Locale.ROOT);
					shootAt(context, game, ZenithLayout.RI + 6, angle, k * 8 + 1, inwards, 8, name + "_in");
					shootAt(context, game, ZenithLayout.RI - 2.5, angle, k * 8 + 1, inwards, 30, name + "_out");
					break found;
				}
			}
		}
		game.getServer().runCommand("effect clear @a minecraft:night_vision");
	}

	/** The nearest room of every point of interest: it is what the plan says, its props show, and a picture. */
	private void pointsOfInterest(ClientGameTestContext context, TestSingleplayerContext game, BlockPos from) {
		game.getServer().runCommand("effect give @a minecraft:night_vision 600 0 true");
		for (ZenithPoi poi : ZenithPoi.values()) {
			int[] room = findPoi(from, poi);
			check(room != null, "no room found for " + poi);
			int x0 = room[0] * 16 + 4, z0 = room[1] * 16 + 4, y = room[2] * 8 + 1;
			int corner = ZenithLayout.poiCorner(seed, room[0], room[1], room[2]);
			int dx = (corner & 1) == 0 ? -1 : 1, dz = (corner & 2) == 0 ? -1 : 1;
			float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
			shoot(context, game, x0 + 6 - dx * 2.8, y + 0.6, z0 + 6 - dz * 2.8, yaw, 22, "level0p1_poi_" + poi.name().toLowerCase(Locale.ROOT));
			System.out.println("[Level0.1 POI] " + poi + " at " + (x0 + 6) + " " + y + " " + (z0 + 6));
			game.getServer().runOnServer(s -> {
				ServerLevel level = station(s);
				for (BlockPos pos : BlockPos.betweenClosed(x0 + 1, y, z0 + 1, x0 + 10, y + 5, z0 + 10)) {
					BlockState state = level.getBlockState(pos);
					BlockState expected = ZenithChunkGenerator.blockAt(seed, pos.getX(), pos.getY(), pos.getZ());
					check(dev.noclip.backrooms.AfterBeds.differs(expected, state) || state.is(expected.getBlock()), poi + ": " + state + " instead of " + expected + " at " + pos);
					if (state.hasBlockEntity()) check(level.getBlockEntity(pos) != null, poi + ": invisible prop at " + pos);
				}
			});
		}
		game.getServer().runCommand("effect clear @a minecraft:night_vision");
	}

	/** The nearest room round the arrival module with this point of interest: {mx, mz, k}. */
	private int[] findPoi(BlockPos from, ZenithPoi poi) {
		int mx0 = Math.floorDiv(from.getX(), 16), mz0 = Math.floorDiv(from.getZ(), 16);
		for (int ring = 0; ring < 28; ring++) {
			for (int i = -ring; i <= ring; i++) {
				for (int j = -ring; j <= ring; j++) {
					if (Math.max(Math.abs(i), Math.abs(j)) != ring) continue;
					for (int k = -20; k <= 20; k++) {
						if (ZenithLayout.poi(seed, mx0 + i, mz0 + j, k) == poi) return new int[] {mx0 + i, mz0 + j, k};
					}
				}
			}
		}
		return null;
	}

	/** A shot from this far out from the station's centre, at the angle round its axis. */
	private static void shootAt(ClientGameTestContext context, TestSingleplayerContext game, double radius, double angle, int y, float yaw, float pitch, String name) {
		double flat = Math.sqrt(radius * radius - (double) y * y);
		shoot(context, game, Math.cos(angle) * flat, y, Math.sin(angle) * flat, yaw, pitch, name);
	}

	/** Like findVariant, but over every deck: the rarer shapes may be nowhere near the arrival deck. */
	private int[] findFar(BlockPos from, ZenithLayout.Shape shape) {
		int mx0 = Math.floorDiv(from.getX(), 16), mz0 = Math.floorDiv(from.getZ(), 16);
		for (int ring = 0; ring < 20; ring++) {
			for (int i = -ring; i <= ring; i++) {
				for (int j = -ring; j <= ring; j++) {
					if (Math.max(Math.abs(i), Math.abs(j)) != ring) continue;
					for (int k = -18; k <= 18; k++) {
						int mx = mx0 + i, mz = mz0 + j;
						double distance = Math.hypot(Math.hypot(mx * 16 + 10, k * 8 + 4), mz * 16 + 10);
						if (distance < ZenithLayout.RI + 40 || distance > ZenithLayout.RO - 36) continue;
						if (ZenithLayout.shape(seed, mx, mz, k) == shape) return new int[] {mx, mz, k};
					}
				}
			}
		}
		return null;
	}

	/** The nearest corridor stretch of this kind around the arrival deck: {mx, mz, k, 1 if along a north edge}. */
	private int[] findPassage(BlockPos from, ZenithLayout.Passage passage) {
		int mx0 = Math.floorDiv(from.getX(), 16), mz0 = Math.floorDiv(from.getZ(), 16);
		int deck = Math.floorDiv(from.getY(), 8);
		for (int ring = 0; ring < 20; ring++) {
			for (int dk : new int[] {0, -1, 1, -2, 2}) {
				for (int i = -ring; i <= ring; i++) {
					for (int j = -ring; j <= ring; j++) {
						if (Math.max(Math.abs(i), Math.abs(j)) != ring) continue;
						for (int north = 0; north <= 1; north++) {
							if (ZenithLayout.passage(seed, mx0 + i, mz0 + j, deck + dk, north == 1) == passage) {
								return new int[] {mx0 + i, mz0 + j, deck + dk, north};
							}
						}
					}
				}
			}
		}
		return null;
	}

	private int[] findVariant(BlockPos from, ZenithLayout.Shape shape, boolean requireMerged) {
		int mx0 = Math.floorDiv(from.getX(), 16), mz0 = Math.floorDiv(from.getZ(), 16);
		int deck = Math.floorDiv(from.getY(), 8);
		for (int ring = 0; ring < 20; ring++) {
			for (int dk : new int[] {0, -1, 1, -2, 2}) {
				int k = deck + dk;
				for (int i = -ring; i <= ring; i++) {
					for (int j = -ring; j <= ring; j++) {
						if (Math.max(Math.abs(i), Math.abs(j)) != ring) continue;
						int mx = mx0 + i, mz = mz0 + j;
						double cx = mx * 16 + 10, cy = k * 8 + 4, cz = mz * 16 + 10;
						double distance = Math.sqrt(cx * cx + cy * cy + cz * cz);
						if (distance < ZenithLayout.RI + 40 || distance > ZenithLayout.RO - 36) continue;
						if (ZenithLayout.atrium(seed, Math.floorDiv(mx, 3), Math.floorDiv(mz, 3), Math.floorDiv(k, 6))) continue;
						if (ZenithLayout.room(seed, mx, mz, k) == Room.AIRLOCK) continue;
						if (requireMerged && !ZenithLayout.isMerged(seed, mx, mz, k)) continue;
						if (shape != null && ZenithLayout.shape(seed, mx, mz, k) != shape) continue;
						return new int[] {mx, mz, k};
					}
				}
			}
		}
		return null;
	}

	/** The corridors of a cold, a hot and a dark stretch: damaged zones 1, 2 and 3. */
	private void zones(ClientGameTestContext context, TestSingleplayerContext game, BlockPos from) {
		String[] names = {"", "cold", "hot", "dark"};
		for (int zone = 1; zone <= 3; zone++) {
			int[] at = findZone(from, zone);
			if (at == null) continue;
			shoot(context, game, at[0] * 16 + 2.5, at[2] * 8 + 1, at[1] * 16 + 20.5, 270, 0, "level0p1_zone_" + names[zone] + "_corridor");
			shoot(context, game, at[0] * 16 + 10.5, at[2] * 8 + 1, at[1] * 16 + 10.5, 135, 18, "level0p1_zone_" + names[zone] + "_room");
			shoot(context, game, at[0] * 16 + 10.5, at[2] * 8 + 1, at[1] * 16 + 10.5, 135, -50, "level0p1_zone_" + names[zone] + "_ceiling");
		}
	}

	/** Close-ups of the speakers and the cold and hot stretches' props, each from a few blocks away. */
	private void details(ClientGameTestContext context, TestSingleplayerContext game, BlockPos from) {
		int[] room = findRoom(from, Room.BEDROOM), cold = findZone(from, 1), hot = findZone(from, 2);
		if (room != null) closeUp(context, game, room, ZenithLayout.Kind.SPEAKER, "speaker");
		java.util.List<double[]> done = new java.util.ArrayList<>();
		for (int n = 0; n < 3; n++) outside(context, game, from, done, n);
		int[] lab = findRoom(from, Room.LAB), airlock = findRoom(from, Room.AIRLOCK);
		if (lab != null) {
			closeUp(context, game, lab, ZenithLayout.Kind.COIL, "coil");
			closeUp(context, game, lab, ZenithLayout.Kind.SCREEN, "countdown");
		}
		if (airlock != null) {
			closeUp(context, game, airlock, ZenithLayout.Kind.NOTES, "notes");
			closeUp(context, game, airlock, ZenithLayout.Kind.COAT, "coat");
		}
		if (cold != null) {
			closeUp(context, game, cold, ZenithLayout.Kind.ICICLES, "icicles");
			closeUp(context, game, cold, ZenithLayout.Kind.DRIFT, "ice_drift");
		}
		if (hot != null) {
			closeUp(context, game, hot, ZenithLayout.Kind.SLAG, "slag");
			closeUp(context, game, hot, ZenithLayout.Kind.VENT, "vent");
		}
	}

	private static boolean isWindow(ZenithLayout.Kind kind) {
		return kind == ZenithLayout.Kind.WINDOW || kind == ZenithLayout.Kind.WINDOW_CLEAR;
	}

	private static double pick0(int cell, double direction, double distance) {
		return cell + 0.5 + direction * distance;
	}

	/** Looking out through an outer window at the sea of rooms: the nearest window with floor behind it. */
	private void outside(ClientGameTestContext context, TestSingleplayerContext game, BlockPos from, java.util.List<double[]> done, int n) {
		double best = Double.MAX_VALUE;
		double[] pick = null;
		for (int i = 0; i < 60000; i++) {
			double yaw = i * 2.399963, pitch = Math.asin(((i * 0.618034) % 1.0) * 2 - 1);
			double dx = Math.cos(pitch) * Math.cos(yaw), dy = Math.sin(pitch), dz = Math.cos(pitch) * Math.sin(yaw);
			int x = (int) (478.5 * dx), y = (int) (478.5 * dy), z = (int) (478.5 * dz);
			double distance = Math.hypot(Math.hypot(x - from.getX(), y - from.getY()), z - from.getZ());
			final double px = x, py = y, pz = z;
			if (distance >= best || done.stream().anyMatch(d -> Math.hypot(Math.hypot(d[0] - px, d[1] - py), d[2] - pz) < 40) || !isWindow(ZenithLayout.kind(ZenithLayout.cell(seed, x, y, z)))) continue;
			int cx = (int) Math.round(473.5 * dx), cz = (int) Math.round(473.5 * dz), cy = (int) Math.round(473.5 * dy);
			int fy = cy;
			while (fy > cy - 6 && ZenithLayout.passable(ZenithLayout.cell(seed, cx, fy - 1, cz))) fy--;
			if (ZenithLayout.passable(ZenithLayout.cell(seed, cx, fy - 1, cz)) || !ZenithLayout.passable(ZenithLayout.cell(seed, cx, fy, cz))
					|| !ZenithLayout.passable(ZenithLayout.cell(seed, cx, fy + 1, cz))) continue;
			// Looking straight out from here, the first thing in the way (at eye height) has to be the window.
			double hx = dx / Math.hypot(dx, dz), hz = dz / Math.hypot(dx, dz);
			boolean clear = false;
			for (double r = 0; r < 14; r += 0.25) {
				int rx = (int) Math.floor(pick0(cx, hx, r)), rz = (int) Math.floor(pick0(cz, hz, r));
				ZenithLayout.Kind kind = ZenithLayout.kind(ZenithLayout.cell(seed, rx, fy + 1, rz));
				if (ZenithLayout.passable(ZenithLayout.cell(seed, rx, fy + 1, rz)) && ZenithLayout.passable(ZenithLayout.cell(seed, rx, fy, rz))) continue;
				clear = isWindow(kind) && r > 2;
				break;
			}
			if (!clear) continue;
			best = distance;
			pick = new double[] {cx + 0.5, fy, cz + 0.5, hx, hz, dy, x, y, z};
		}
		if (pick == null) {
			System.out.println("details: no outer window found");
			return;
		}
		done.add(new double[] {pick[6], pick[7], pick[8]});
		float yaw = (float) Math.toDegrees(Math.atan2(-pick[3], pick[4]));
		shoot(context, game, pick[0], pick[1], pick[2], yaw, 0, "level0p1_detail_outside" + n);
	}

	private void closeUp(ClientGameTestContext context, TestSingleplayerContext game, int[] module, ZenithLayout.Kind kind, String name) {
		int y0 = module[2] * 8;
		for (int dx = -48; dx < 64; dx++) {
			for (int dz = -48; dz < 64; dz++) {
				int x = module[0] * 16 + dx, z = module[1] * 16 + dz;
				for (int t = 1; t < 8; t++) {
					if (ZenithLayout.kind(ZenithLayout.cell(seed, x, y0 + t, z)) != kind) continue;
					for (int[] step : new int[][] {{-3, 0}, {3, 0}, {0, -3}, {0, 3}, {-2, 0}, {2, 0}, {0, -2}, {0, 2}}) {
						int cx = x + step[0], cz = z + step[1];
						boolean clear = true;
						for (int i = 0; i < 3 && clear; i++) {
							int mx = cx + Integer.signum(x - cx) * i, mz = cz + Integer.signum(z - cz) * i;
							clear = ZenithLayout.passable(ZenithLayout.cell(seed, mx, y0 + 1, mz)) && ZenithLayout.passable(ZenithLayout.cell(seed, mx, y0 + 2, mz));
						}
						if (!clear) continue;
						double ox = x + 0.5 - (cx + 0.5), oy = y0 + t + 0.5 - (y0 + 2.6), oz = z + 0.5 - (cz + 0.5);
						float yaw = (float) Math.toDegrees(Math.atan2(-ox, oz)), pitch = (float) -Math.toDegrees(Math.atan2(oy, Math.hypot(ox, oz)));
						shoot(context, game, cx + 0.5, y0 + 1, cz + 0.5, yaw, pitch, "level0p1_detail_" + name);
						return;
					}
				}
			}
		}
		System.out.println("details: no " + kind + " found near " + module[0] + "," + module[1]);
	}

	/** A module (mx, mz, deck) near here in a damaged stretch of this kind, not part of an atrium. */
	private int[] findZone(BlockPos from, int zone) {
		int mx0 = Math.floorDiv(from.getX(), 16), mz0 = Math.floorDiv(from.getZ(), 16);
		int deck = Math.floorDiv(from.getY(), 8);
		for (int ring = 0; ring < 40; ring++) {
			for (int i = -ring; i <= ring; i++) {
				for (int j = -ring; j <= ring; j++) {
					if (Math.max(Math.abs(i), Math.abs(j)) != ring) continue;
					int mx = mx0 + i, mz = mz0 + j;
					if (ZenithLayout.zone(seed, mx, mz, deck) != zone) continue;
					double cx = mx * 16 + 10, cy = deck * 8 + 4, cz = mz * 16 + 10;
					double distance = Math.sqrt(cx * cx + cy * cy + cz * cz);
					if (distance < ZenithLayout.RI + 40 || distance > ZenithLayout.RO - 26) continue;
					if (ZenithLayout.atrium(seed, Math.floorDiv(mx, 3), Math.floorDiv(mz, 3), Math.floorDiv(deck, 6))) continue;
					return new int[] {mx, mz, deck};
				}
			}
		}
		return null;
	}

	/** A module (mx, mz, deck) near here whose room is of this kind and not part of an atrium. */
	private int[] findRoom(BlockPos from, Room kind) {
		int mx0 = Math.floorDiv(from.getX(), 16), mz0 = Math.floorDiv(from.getZ(), 16);
		int deck = Math.floorDiv(from.getY(), 8);
		for (int ring = 0; ring < 12; ring++) {
			for (int i = -ring; i <= ring; i++) {
				for (int j = -ring; j <= ring; j++) {
					if (Math.max(Math.abs(i), Math.abs(j)) != ring) continue;
					int mx = mx0 + i, mz = mz0 + j;
					if (ZenithLayout.room(seed, mx, mz, deck) != kind) continue;
					double cx = mx * 16 + 10, cy = deck * 8 + 4, cz = mz * 16 + 10;
					double distance = Math.sqrt(cx * cx + cy * cy + cz * cz);
					if (distance < ZenithLayout.RI + 40 || distance > ZenithLayout.RO - 26) continue;
					if (ZenithLayout.atrium(seed, Math.floorDiv(mx, 3), Math.floorDiv(mz, 3), Math.floorDiv(deck, 6))) continue;
					return new int[] {mx, mz, deck};
				}
			}
		}
		return null;
	}

	/** One full turn of a spiral stair, from below and from the top. */
	private void stairs(ClientGameTestContext context, TestSingleplayerContext game) {
		shoot(context, game, 1.5, 361, 10.5, 180, 8, "level0p1_stairwell_below");
		shoot(context, game, -4.5, 361, 1.5, 270, -25, "level0p1_stairwell_up");
	}

	/** A hydroponic hall: the first atrium group near the middle of the shell. */
	private void atrium(ClientGameTestContext context, TestSingleplayerContext game) {
		for (int ax = -4; ax <= 4; ax++) {
			for (int az = -4; az <= 4; az++) {
				for (int kg = 3; kg < 9; kg++) {
					if (!ZenithLayout.atrium(seed, ax, az, kg)) continue;
					int x0 = ax * 48, z0 = az * 48, y0 = kg * 6 * 8;
					if (Math.sqrt((double) x0 * x0 + (double) z0 * z0 + (double) y0 * y0) > 330) continue;
					shoot(context, game, x0 + 2.5, y0 + 17, z0 + 24.5, 270, 0, "level0p1_atrium_from_ring");
					shoot(context, game, x0 + 24.5, y0 + 1, z0 + 3.5, 0, -10, "level0p1_atrium_floor");
					shoot(context, game, x0 + 24.5, y0 + 25, z0 + 24.5, 45, 20, "level0p1_atrium_bridge");
					return;
				}
			}
		}
	}

	/** Promenade windows, the doorway to the middle, the catwalk, the singularity, and the hull. */
	private void middle(ClientGameTestContext context, TestSingleplayerContext game) {
		shoot(context, game, 40.5, 1, 181.5, 180, 0, "level0p1_promenade_windows");
		shoot(context, game, 1.5, 1, 182.5, 180, 0, "level0p1_spoke_doorway");
		shoot(context, game, 1.5, 3, 120.5, 180, 4, "level0p1_spoke");
		shoot(context, game, 1.5, 3, 64.5, 180, 6, "level0p1_singularity");
		shoot(context, game, 1.5, 4, 42.5, 180, 12, "level0p1_ring_walk");
		shoot(context, game, 1.5, 14, 100.5, 0, -35, "level0p1_cavity_up");
		shoot(context, game, 200, 20, -2, 90, 0, "level0p1_equator_corridor");
		shoot(context, game, 1.5, 2, 466.5, 180, 0, "level0p1_hull_corridor");
	}


	/** One robot of each kind in a corridor: they stand, wander without attacking, and are drawn. */
	private void robots(ClientGameTestContext context, TestSingleplayerContext game, BlockPos arrival) {
		var server = game.getServer();
		int mx = Math.floorDiv(arrival.getX(), 16) * 16, mz = Math.floorDiv(arrival.getZ(), 16) * 16, y = arrival.getY();
		double[][] spots = {{mx + 7, mz + 0.9}, {mx + 9.5, mz + 3.1}, {mx + 12, mz + 0.9}};
		var kinds = dev.noclip.backrooms.level0p1.robots.Robot.Kind.values();
		java.util.List<java.util.UUID> ids = new java.util.ArrayList<>();
		server.runOnServer(s -> {
			for (int i = 0; i < kinds.length; i++) {
				var robot = dev.noclip.backrooms.level0p1.robots.Robots.type(kinds[i]).create(station(s), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				robot.snapTo(spots[i][0], y, spots[i][1], 90, 0);
				station(s).addFreshEntity(robot);
				ids.add(robot.getUUID());
			}
		});
		shoot(context, game, mx + 15.5, y + 0.4, mz + 2.0, 90, 8, "level0p1_robots");
		context.waitTicks(100);
		shoot(context, game, mx + 15.5, y + 0.4, mz + 2.0, 90, 8, "level0p1_robots_later");
		server.runOnServer(s -> {
			int alive = 0;
			for (java.util.UUID id : ids) {
				var entity = station(s).getEntity(id);
				if (entity instanceof dev.noclip.backrooms.level0p1.robots.Robot robot) {
					alive++;
					check(robot.getTarget() == null, "a robot picked a target");
				}
			}
			check(alive == kinds.length, "robots went missing: " + alive);
			// The spawner puts the right kind where it belongs.
			int[] kitchen = findRoom(arrival, Room.KITCHEN);
			if (kitchen != null) {
				check(ZenithRobots.kindAt(seed, kitchen[0] * 16 + 10, kitchen[2] * 8 + 1, kitchen[1] * 16 + 10) == dev.noclip.backrooms.level0p1.robots.Robot.Kind.CHEF, "no chef in the galley");
			}
		});
	}

	/** A power failure: the ceiling lights go out where you stand and come back, and none that were dead come to life. */
	private void blackout(ClientGameTestContext context, TestSingleplayerContext game, BlockPos arrival) {
		var server = game.getServer();
		int mx = Math.floorDiv(arrival.getX(), 16) * 16, mz = Math.floorDiv(arrival.getZ(), 16) * 16;
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0.1 run tp @s %.2f %d %.2f 0 10", mx + 8.5, arrival.getY(), mz + 8.5));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
		int lit = server.computeOnServer(s -> countLights(s, ZenithBlocks.CEILING_LIGHT));
		int dead = server.computeOnServer(s -> countLights(s, ZenithBlocks.DEAD_CEILING_LIGHT));
		check(lit > 0, "no ceiling lights near the airlock to black out");
		server.runOnServer(s -> ZenithBlackouts.startNow());
		server.waitFor(s -> ZenithBlackouts.phase() == ZenithBlackouts.Phase.DARK, 400);
		context.waitTicks(30);
		server.runOnServer(s -> {
			check(countLights(s, ZenithBlocks.CEILING_LIGHT) == 0, "lights stayed on in the blackout");
			check(countLights(s, ZenithBlocks.DEAD_CEILING_LIGHT) == lit + dead, "lights went missing in the blackout");
		});
		context.takeScreenshot("level0p1_blackout");
		server.runOnServer(s -> ZenithBlackouts.endNow());
		server.waitFor(s -> ZenithBlackouts.phase() == ZenithBlackouts.Phase.NORMAL, 200);
		context.waitTicks(10);
		server.runOnServer(s -> {
			check(countLights(s, ZenithBlocks.CEILING_LIGHT) == lit, "lights did not come back");
			check(countLights(s, ZenithBlocks.DEAD_CEILING_LIGHT) == dead, "dead lights came back to life");
			ZenithBlackouts.holdOff(20 * 60 * 10);
		});
	}

	private static int countLights(MinecraftServer server, Block kind) {
		ServerLevel level = station(server);
		BlockPos centre = player(server).blockPosition();
		int count = 0;
		for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-16, -4, -16), centre.offset(16, 8, 16))) {
			if (level.getBlockState(pos).is(kind)) count++;
		}
		return count;
	}

	/** Doors open on their own when you come near and shut when you leave. */
	/** A pressure gate across a corridor opens for whoever walks up to it. */
	private void gate(ClientGameTestContext context, TestSingleplayerContext game, BlockPos from) {
		var server = game.getServer();
		int[] at = findPassage(from, ZenithLayout.Passage.PRESSURE_GATES);
		check(at != null, "no pressure gates near arrival");
		boolean north = at[3] == 1;
		int x = at[0] * 16 + (north ? 6 : 1), y = at[2] * 8 + 1, z = at[1] * 16 + (north ? 1 : 6);
		BlockPos door = new BlockPos(x, y, z);
		server.runCommand("gamemode survival @a");
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0.1 run tp @s %.1f %d %.1f", x - (north ? 1.5 : -0.5), y, z - (north ? -0.5 : 1.5)));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		server.runOnServer(s -> check(station(s).getBlockState(door).getValue(DoorBlock.OPEN), "the pressure gate did not open"));
		server.runCommand("gamemode spectator @a");
	}

	private void doors(ClientGameTestContext context, TestSingleplayerContext game, BlockPos from) {
		gate(context, game, from);
		var server = game.getServer();
		int mx0 = Math.floorDiv(from.getX(), 16), mz0 = Math.floorDiv(from.getZ(), 16);
		int deck = Math.floorDiv(from.getY(), 8);
		int[] room = null;
		int side = 0, x = 0, y = 0, z = 0;
		search:
		for (int ring = 0; ring < 16; ring++) {
			for (int i = -ring; i <= ring; i++) {
				for (int j = -ring; j <= ring; j++) {
					if (Math.max(Math.abs(i), Math.abs(j)) != ring) continue;
					int mx = mx0 + i, mz = mz0 + j;
					if (ZenithLayout.isMerged(seed, mx, mz, deck)) continue;
					if (ZenithLayout.atrium(seed, Math.floorDiv(mx, 3), Math.floorDiv(mz, 3), Math.floorDiv(deck, 6))) continue;
					int doorsMask = ZenithLayout.doors(seed, mx, mz, deck);
					int s = Integer.numberOfTrailingZeros(doorsMask);
					int dx = mx * 16 + (s == 0 ? 4 : s == 2 ? 15 : 9), dz = mz * 16 + (s == 1 ? 4 : s == 3 ? 15 : 9);
					int dy = deck * 8 + 1;
					if (ZenithLayout.kind(ZenithLayout.cell(seed, dx, dy, dz)) == Kind.DOOR) {
						room = new int[] {mx, mz, deck};
						side = s; x = dx; y = dy; z = dz;
						break search;
					}
				}
			}
		}
		check(room != null, "no flush door found near arrival");
		BlockPos door = new BlockPos(x, y, z);
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0.1 run tp @s %d %d %d", x + (side == 0 ? -4 : side == 2 ? 4 : 0), y, z + (side == 1 ? -4 : side == 3 ? 4 : 0)));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
		server.runOnServer(s -> check(!station(s).getBlockState(door).getValue(DoorBlock.OPEN), "the door was open before anyone came"));
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0.1 run tp @s %d %d %d", x + (side == 0 ? -1 : side == 2 ? 1 : 0), y, z + (side == 1 ? -1 : side == 3 ? 1 : 0)));
		context.waitTicks(20);
		server.runOnServer(s -> check(station(s).getBlockState(door).getValue(DoorBlock.OPEN), "the door did not open by itself"));
		context.takeScreenshot("level0p1_door_open");
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0.1 run tp @s %d %d %d", x, y + 40, z + 30));
		context.waitTicks(100);
		server.runOnServer(s -> check(!station(s).getBlockState(door).getValue(DoorBlock.OPEN), "the door did not close behind"));
		server.runCommand("gamemode spectator @a");
	}

	/** Out through an airlock's doorway to Level 0, in again, and a static tear's random cut-out. */
	private void ways(ClientGameTestContext context, TestSingleplayerContext game, BlockPos arrival) {
		var server = game.getServer();
		int mx = Math.floorDiv(arrival.getX(), 16) * 16, mz = Math.floorDiv(arrival.getZ(), 16) * 16;
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0.1 run tp @s %.2f %d %.2f 0 10", mx + 9.5, arrival.getY(), mz + 7.4));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(15);
		context.getInput().lookAt(0, 12);
		context.waitTicks(3);
		context.getInput().pressMouse(1);
		server.waitFor(s -> Level0.is(player(s).level()), 200);
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		context.takeScreenshot("level0p1_back_in_level0");
		server.runOnServer(s -> LevelExits.use(player(s), "0.1"));
		server.waitFor(s -> Level0p1.is(player(s).level()), 200);
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		// A cut-out takes you out somewhere else.
		server.runOnServer(s -> dev.noclip.backrooms.core.Sublevels.cutOut(player(s), "0.1"));
		server.waitFor(s -> !Level0p1.is(player(s).level()), 200);
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		context.takeScreenshot("level0p1_cut_out");
		server.runOnServer(s -> check(Level0.is(player(s).level()) || dev.noclip.backrooms.level1.Level1.is(player(s).level()),
				"a cut-out went somewhere unexpected"));
		server.runCommand("gamemode spectator @a");
	}

	/** In Level 0, the hatch is put in its wall when its chunk loads, and it takes you in. */
	private void hatch(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runCommand("execute in noclip_backrooms:level_0 run tp @a 32.5 33 41.5");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
		// The first Stage with a hatch (Level 0 repeats the centre Stage of each region: Level0Space): load only its
		// chunk (a Level 0 chunk is expensive) and give it a moment.
		int[] where = server.computeOnServer(s -> {
			ServerLevel level0 = Level0.open(s);
			for (int stx = 0; stx >= -20; stx -= 5) {
				for (int stz = 0; stz >= -20; stz -= 5) {
					ZenithEntrance.Hatch hatch = ZenithEntrance.hatchInStage(level0, stx, stz);
					if (hatch != null) return new int[] {hatch.pos().getX() >> 4, hatch.pos().getZ() >> 4};
				}
			}
			return null;
		});
		check(where != null, "no Stage near the origin has a hatch");
		server.runCommand(String.format(Locale.ROOT, "execute in noclip_backrooms:level_0 run forceload add %d %d", where[0] * 16, where[1] * 16));
		context.waitTicks(60);
		BlockPos found = server.computeOnServer(s -> {
			ServerLevel level0 = Level0.open(s);
			var chunk = level0.getChunk(where[0], where[1]);
			for (int x = 0; x < 16; x++) {
				for (int z = 0; z < 16; z++) {
					BlockPos pos = new BlockPos(chunk.getPos().getMinBlockX() + x, 33, chunk.getPos().getMinBlockZ() + z);
					if (level0.getBlockState(pos).is(ZenithBlocks.STATION_HATCH)) return pos;
				}
			}
			return null;
		});
		check(found != null, "the hatch was not put in chunk " + where[0] + ", " + where[1]);
	}

	/** Close-ups of furniture set out in a row in the empty dark outside the station, all facing the camera (north), on lit floor. */
	private void props(ClientGameTestContext context, TestSingleplayerContext game) {
		int x0 = -6, y = 0, z0 = 900;
		game.getServer().runOnServer(s -> {
			ServerLevel level = station(s);
			for (int x = x0 - 1; x <= x0 + 13; x++) {
				for (int z = z0 - 5; z <= z0 + 1; z++) level.setBlock(new BlockPos(x, y - 1, z), ZenithBlocks.CEILING_LIGHT.defaultBlockState(), 2);
				for (int dy = 0; dy < 4; dy++) level.setBlock(new BlockPos(x, y + dy, z0 + 1), ZenithBlocks.WALL_PANEL.defaultBlockState(), 2);
				level.setBlock(new BlockPos(x, y + 3, z0), ZenithBlocks.DECK_CEILING.defaultBlockState(), 2);
			}
			Block[] row = {ZenithBlocks.CREW_DESK, ZenithBlocks.CONSOLE, ZenithBlocks.BROKEN_CONSOLE, ZenithBlocks.LAB_COAT, ZenithBlocks.CREW_BED,
					ZenithBlocks.FRIDGE, ZenithBlocks.CREW_LOCKER};
			for (int i = 0; i < row.length; i++) {
				level.setBlock(new BlockPos(x0 + i, y, z0), row[i].defaultBlockState().setValue(ZenithFacingBlock.FACING, net.minecraft.core.Direction.NORTH), 2);
			}
			level.setBlock(new BlockPos(x0 + 8, y + 2, z0), ZenithBlocks.HANGING_CABLES.defaultBlockState(), 2);
			level.setBlock(new BlockPos(x0 + 8, y + 1, z0), ZenithBlocks.HANGING_CABLES.defaultBlockState(), 2);
			for (int i = 0; i < 2; i++) {
				for (int half = 0; half < 2; half++) {
					level.setBlock(new BlockPos(x0 + 10 + i, y + half, z0), ZenithChunkGenerator.state(ZenithLayout.of(ZenithLayout.Kind.DOOR, 0, (half << 1) | i)), 2);
				}
			}
		});
		shoot(context, game, x0 + 2.5, y + 0.6, z0 - 3.2, 0, 15, "level0p1_props_left");
		shoot(context, game, x0 + 8.5, y + 0.6, z0 - 3.2, 0, 15, "level0p1_props_right");
		shoot(context, game, x0 + 3.5, y + 0.6, z0 - 2.0, 25, 20, "level0p1_props_coat");
		// Second row: gym pieces, a bench, clutter on a table and on the floor, and an open door that has slid away.
		game.getServer().runOnServer(s -> {
			ServerLevel level = station(s);
			Block[] row = {ZenithBlocks.TREADMILL_BLOCK, ZenithBlocks.BENCH_PRESS, ZenithBlocks.STATION_BENCH};
			for (int i = 0; i < 13; i++) {
				level.setBlock(new BlockPos(x0 + i, y, z0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(new BlockPos(x0 + i, y + 1, z0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(new BlockPos(x0 + i, y + 2, z0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
			}
			for (int i = 0; i < row.length; i++) {
				level.setBlock(new BlockPos(x0 + i, y, z0), row[i].defaultBlockState().setValue(ZenithFacingBlock.FACING, net.minecraft.core.Direction.NORTH), 2);
			}
			level.setBlock(new BlockPos(x0 + 4, y, z0), ZenithBlocks.CREW_TABLE.defaultBlockState(), 2);
			level.setBlock(new BlockPos(x0 + 4, y + 1, z0), ZenithChunkGenerator.state(ZenithLayout.of(ZenithLayout.Kind.ITEMS)), 2);
			level.setBlock(new BlockPos(x0 + 5, y, z0), ZenithBlocks.PERSONAL_ITEMS.defaultBlockState(), 2);
			level.setBlock(new BlockPos(x0 + 6, y, z0), ZenithBlocks.DISH_STACK.defaultBlockState(), 2);
			for (int i = 0; i < 2; i++) {
				for (int half = 0; half < 2; half++) {
					level.setBlock(new BlockPos(x0 + 10 + i, y + half, z0), ZenithChunkGenerator.state(ZenithLayout.of(ZenithLayout.Kind.DOOR, 0, (half << 1) | i)), 2);
				}
			}
			level.setBlock(new BlockPos(x0 + 8, y, z0), ZenithChunkGenerator.state(ZenithLayout.of(ZenithLayout.Kind.DOOR, 0, 0)), 2);
			level.setBlock(new BlockPos(x0 + 8, y + 1, z0), ZenithChunkGenerator.state(ZenithLayout.of(ZenithLayout.Kind.DOOR, 0, 2)), 2);
			((ZenithDoorBlock) ZenithBlocks.STATION_DOOR_BLOCK).setOpen(null, level, level.getBlockState(new BlockPos(x0 + 10, y, z0)), new BlockPos(x0 + 10, y, z0), true);
		});
		shoot(context, game, x0 + 2.5, y + 0.6, z0 - 3.2, 0, 15, "level0p1_props_gym");
		game.getServer().runCommand("gamemode survival @a"); // a spectator does not hold an automatic door open
		shoot(context, game, x0 + 10.0, y + 0.6, z0 - 2.2, 0, 10, "level0p1_props_open_door");
		game.getServer().runOnServer(s -> check(station(s).getBlockState(new BlockPos(x0 + 11, y, z0)).getValue(DoorBlock.OPEN), "the paired leaf did not open"));
		game.getServer().runCommand("gamemode spectator @a");
		outlines(context, game, x0, y, z0);
		servantEyes(context, game, x0 + 40, y, z0 - 20);
	}

	/** The selection outline of wall-hung and table-top pieces, aimed at with the crosshair (creative mode shows it). */
	private void outlines(ClientGameTestContext context, TestSingleplayerContext game, int x0, int y, int z0) {
		Block[] wall = {ZenithBlocks.WALL_FRAME, ZenithBlocks.WALL_MIRROR, ZenithBlocks.HANGING_POTS, ZenithBlocks.COUNTDOWN_SCREEN, ZenithBlocks.LAB_COAT};
		game.getServer().runOnServer(s -> {
			ServerLevel level = station(s);
			for (int i = 0; i < 13; i++) {
				for (int dy = 0; dy < 3; dy++) level.setBlock(new BlockPos(x0 + i, y + dy, z0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
			}
			for (int i = 0; i < wall.length; i++) {
				level.setBlock(new BlockPos(x0 + i * 2, y + 1, z0), wall[i].defaultBlockState().setValue(ZenithFacingBlock.FACING, net.minecraft.core.Direction.NORTH), 2);
			}
			level.setBlock(new BlockPos(x0 + 10, y, z0), ZenithBlocks.CREW_TABLE.defaultBlockState(), 2);
			level.setBlock(new BlockPos(x0 + 10, y + 1, z0), ZenithChunkGenerator.state(ZenithLayout.of(ZenithLayout.Kind.DISHES)), 2);
			level.setBlock(new BlockPos(x0 + 12, y, z0), ZenithBlocks.PERSONAL_ITEMS.defaultBlockState(), 2);
		});
		game.getServer().runCommand("gamemode creative @a");
		String[] names = {"frame", "mirror", "pots", "screen", "coat"};
		for (int i = 0; i < wall.length; i++) {
			shoot(context, game, x0 + i * 2 + 0.5, y, z0 - 1.5, 0, 2, "level0p1_outline_" + names[i]);
		}
		shoot(context, game, x0 + 10.5, y, z0 - 1.5, 0, 20, "level0p1_outline_on_table");
		shoot(context, game, x0 + 12.5, y, z0 - 1.5, 0, 36, "level0p1_outline_on_floor");
		game.getServer().runCommand("gamemode spectator @a");
	}

	/** A broken servant robot standing still in the dark, close up, so its red eyes are seen glowing (RobotRenderer's eye layer). */
	private void servantEyes(ClientGameTestContext context, TestSingleplayerContext game, int x, int y, int z) {
		java.util.List<java.util.UUID> ids = new java.util.ArrayList<>();
		game.getServer().runOnServer(s -> {
			ServerLevel level = station(s);
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 4; dz++) level.setBlock(new BlockPos(x + dx, y - 1, z + dz), ZenithBlocks.DECK_CEILING.defaultBlockState(), 2);
			}
			var robot = dev.noclip.backrooms.level0p1.robots.Robots.type(dev.noclip.backrooms.level0p1.robots.Robot.Kind.SERVANT).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			robot.snapTo(x + 0.5, y, z + 2.5, 180, 0);
			robot.setYHeadRot(180);
			robot.setNoAi(true);
			level.addFreshEntity(robot);
			ids.add(robot.getUUID());
		});
		shoot(context, game, x + 0.5, y, z + 0.2, 0, 0, "level0p1_servant_eyes");
		game.getServer().runOnServer(s -> {
			for (java.util.UUID id : ids) {
				var robot = station(s).getEntity(id);
				if (robot != null) robot.discard();
			}
		});
	}

	private static final java.util.Set<Block> SALVAGED = java.util.Set.of(ZenithBlocks.HANGING_CABLES, ZenithBlocks.CONSOLE,
			ZenithBlocks.BROKEN_CONSOLE, ZenithBlocks.SERVER_RACK);

	/** Every block has a name and drops itself (the unbreakable ones have no drops). */
	private void blocks(TestSingleplayerContext game) {
		game.getServer().runOnServer(s -> {
			ServerLevel level = station(s);
			for (Block block : ZenithBlocks.ALL) {
				check(Language.getInstance().has(block.getDescriptionId()), "no name for " + block);
				if (block.getLootTable().isEmpty() || block instanceof DoorBlock) continue;
				var drops = Block.getDrops(block.defaultBlockState(), level, new BlockPos(3, 3, 3), null);
				// Wiring and electronics break down into materials instead (make_level0p1_props.SALVAGE).
				if (SALVAGED.contains(block)) {
					check(drops.stream().noneMatch(d -> d.is(block.asItem())), block + " drops itself instead of materials"); // a cable may yield nothing
					continue;
				}
				check(dev.noclip.backrooms.core.LevelBlocks.dropsRight(block, drops), block + " drops itself although a level block, or not although furniture (core.LevelBlocks)");
			}
		});
	}

	/** Columns near here match the generator. */
	private void checkGenerated(ServerLevel level, BlockPos around) {
		for (int x = around.getX() - 20; x < around.getX() + 20; x++) {
			for (int z = around.getZ() - 20; z < around.getZ() + 20; z++) {
				for (int dy = -1; dy <= 8; dy++) {
					int y = around.getY() + dy;
					BlockState expected = ZenithChunkGenerator.blockAt(seed, x, y, z);
					BlockState actual = level.getBlockState(new BlockPos(x, y, z));
										check(dev.noclip.backrooms.AfterBeds.differs(expected, actual) || actual.is(expected.getBlock()), "world differs from generator at " + x + ", " + y + ", " + z);
				}
			}
		}
	}

	private static void shoot(ClientGameTestContext context, TestSingleplayerContext game, double x, double y, double z, float yaw, float pitch, String name) {
		game.getServer().runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0.1 run tp @s %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(30);
		game.getConnection().waitForChunksRender();
		context.runOnClient(client -> client.gui.toastManager().clear());
		context.waitTick();
		context.takeScreenshot(name);
	}

	private static ServerLevel station(MinecraftServer server) {
		return Level0p1.open(server);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
