package dev.noclip.backrooms.gravity;

import static dev.noclip.backrooms.gravity.GravityClientTest.*;

import dev.noclip.backrooms.core.gravity.Gravity;
import dev.noclip.backrooms.core.gravity.GravityZones;
import dev.noclip.backrooms.core.gravity.GravityZones.Zone;
import dev.noclip.backrooms.core.gravity.StillWaterBlock;
import dev.noclip.backrooms.level8.Level8;
import dev.noclip.backrooms.level8.Level8Blocks;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * B05 gravity zones (docs/5-樓層/015-Level8-洞穴系統.md 四.3), in the same 9x9x9 room as the B04 trial: walking and
 * sprinting across a zone edge turns you, strength changes how high you jump, a flip warns then drops you onto the new
 * floor, items and sand fall the zone's way on both sides, throws and drops leave a turned body the way it looks, and
 * still water swims along your own up. Ends with a stand-in body (a mannequin, not a second player) on the wall.
 * Run with -Plevels=gravity.
 */
public final class GravityZonesClientTest implements FabricClientGameTest {
	private static final AABB ROOM = new AABB(MIN, MIN, MIN, MAX + 1, MAX + 1, MAX + 1);

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			enterRoom(context, game);

			// 1. Walk and sprint east across the edge of an east-pulling zone: you turn and land on the east wall.
			zones(game, new Zone(1, ROOM, Direction.DOWN, 1.0F, false),
					new Zone(2, new AABB(MID + 1, MIN, MIN, MAX + 1, MAX + 1, MAX + 1), Direction.EAST, 1.0F, false));
			server.runOnServer(s -> player(s).teleportTo(Level8.active(s), MIN + 1.5, MIN, MID + 0.5, Set.of(), -90, 0, true));
			context.waitTicks(10);
			context.getInput().holdKey(o -> o.keySprint);
			context.getInput().holdKey(o -> o.keyUp);
			waitTurned(context, game, Direction.EAST, "sprinting across the edge");
			context.getInput().releaseKey(o -> o.keyUp);
			context.getInput().releaseKey(o -> o.keySprint);
			waitGrounded(context, game, Direction.EAST, "after crossing");
			checkOnFace(context, game, Direction.EAST, "crossed into the east zone");

			// 2. Strength: 0.6 jumps far higher than vanilla, 1.4 lower. Back to down first (the room is all down now).
			zones(game, new Zone(1, ROOM, Direction.DOWN, 0.6F, false));
			waitTurned(context, game, Direction.DOWN, "zone back to down");
			waitGrounded(context, game, Direction.DOWN, "back on the floor");
			double light = jump(context);
			check(light > 1.6, "strength 0.6 jumped only " + light);
			zones(game, new Zone(1, ROOM, Direction.DOWN, 1.4F, false));
			context.waitTicks(5);
			double heavy = jump(context);
			check(heavy < 1.1 && heavy > 0.5, "strength 1.4 jumped " + heavy);

			// 3. A flip: three seconds of warning with gravity unchanged, then everyone falls onto the ceiling.
			zones(game, new Zone(1, ROOM, Direction.DOWN, 1.0F, false));
			context.waitTicks(5);
			server.runOnServer(s -> {
				player(s).setHealth(player(s).getMaxHealth());
				GravityZones.flip(Level8.active(s), 1, Direction.UP);
			});
			context.waitTicks(30);
			check(server.computeOnServer(s -> GravityZones.flipping(Level8.active(s), 1)), "the flip warning ended early");
			check(server.computeOnServer(s -> Gravity.of(player(s))) == Direction.DOWN, "turned before the warning ran out");
			waitTurned(context, game, Direction.UP, "the flip");
			waitGrounded(context, game, Direction.UP, "after the flip");
			checkOnFace(context, game, Direction.UP, "fell onto the ceiling");
			check(server.computeOnServer(s -> player(s).getHealth() < player(s).getMaxHealth()), "falling onto the ceiling did not hurt");

			// 4. Items and sand fall the zone's way, on the server and on the client.
			zones(game, new Zone(1, ROOM, Direction.EAST, 1.0F, false));
			waitTurned(context, game, Direction.EAST, "room to east");
			waitGrounded(context, game, Direction.EAST, "on the east wall");
			int item = server.computeOnServer(s -> {
				ItemEntity e = new ItemEntity(Level8.active(s), MID + 0.5, MID, MIN + 1.5, new ItemStack(Items.FLINT));
				e.setDeltaMovement(Vec3.ZERO);
				Level8.active(s).addFreshEntity(e);
				Level8.active(s).setBlock(new BlockPos(MIN, MID, MIN + 2), Blocks.SAND.defaultBlockState(), 3);
				return e.getId();
			});
			context.waitTicks(60);
			double serverX = server.computeOnServer(s -> Level8.active(s).getEntity(item).getX());
			double clientX = context.computeOnClient(c -> c.level.getEntity(item).getX());
			check(serverX > MAX + 0.6, "server: the item did not fall east, x=" + serverX);
			check(clientX > MAX + 0.4, "client: the item did not fall east, x=" + clientX);
			check(server.computeOnServer(s -> Level8.active(s).getBlockState(new BlockPos(MAX, MID, MIN + 2)).is(Blocks.SAND)),
					"the sand did not fall onto the east wall");

			// 5. Throw a snowball and drop an item while standing on the east wall: they leave the way you look.
			// Looking up and south from the wall: out into the room (world west and south), a long way from any rock.
			context.runOnClient(c -> {
				c.player.setYRot(0);
				c.player.yRotO = 0;
				c.player.setXRot(-45);
				c.player.xRotO = -45;
			});
			server.runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SNOWBALL, 4)));
			context.waitTicks(4);
			Vec3 look = context.computeOnClient(c -> c.player.getViewVector(1.0F));
			context.getInput().pressKey(o -> o.keyUse);
			context.waitTicks(1);
			Vec3 thrown = server.computeOnServer(s -> {
				var balls = Level8.active(s).getEntitiesOfClass(Snowball.class, ROOM.inflate(2));
				return balls.isEmpty() ? Vec3.ZERO : balls.getFirst().getDeltaMovement().normalize();
			});
			check(thrown.dot(look) > 0.8, "the snowball flew " + thrown + ", looking " + look);
			server.runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 4)));
			context.waitTicks(2);
			context.getInput().pressKey(o -> o.keyDrop);
			context.waitTicks(2);
			String dropped = server.computeOnServer(s -> {
				var items = Level8.active(s).getEntitiesOfClass(ItemEntity.class, ROOM.inflate(2), e -> e.getItem().is(Items.STONE));
				if (items.isEmpty()) return "nothing dropped";
				ItemEntity e = items.getFirst();
				if (!Level8.active(s).noCollision(e, e.getBoundingBox())) return "dropped into the rock at " + e.position();
				return e.getDeltaMovement().normalize().dot(look) > 0.5 ? null : "dropped toward " + e.getDeltaMovement();
			});
			check(dropped == null, String.valueOf(dropped));

			// 6. Still water on the east wall: jump swims west (your up), letting go sinks you back east.
			server.runOnServer(s -> fill(Level8.active(s), MAX - 3, Level8Blocks.STILL_WATER.defaultBlockState().setValue(StillWaterBlock.PULL, Direction.EAST)));
			context.waitTicks(5);
			double resting = clientPos(context).x;
			context.getInput().holdKeyFor(o -> o.keyJump, 20);
			double swum = clientPos(context).x;
			check(resting - swum > 1.0, "jumping in still water moved " + (resting - swum) + " toward up");
			context.waitTicks(80);
			check(clientPos(context).x > swum + 0.5, "did not sink back toward the east wall");
			server.runOnServer(s -> fill(Level8.active(s), MAX - 3, Blocks.AIR.defaultBlockState()));

			// 7. Stand-in for another player: a mannequin with east gravity drawn on the east wall, seen from the floor.
			zones(game);
			server.runOnServer(s -> {
				ServerLevel level = Level8.active(s);
				GravityZones.clear(level);
				Gravity.set(player(s), Direction.DOWN);
			});
			server.runCommand("execute at @p run summon minecraft:mannequin " + (MAX + 0.99) + " " + (MID - 1) + " " + (MID + 0.5) + " {NoGravity:1b}");
			context.waitTicks(2);
			server.runOnServer(s -> {
				// Entity first, then its data (the project rule: things added before tags and data).
				var standIns = Level8.active(s).getEntitiesOfClass(Mannequin.class, ROOM.inflate(2));
				check(!standIns.isEmpty(), "no mannequin was summoned");
				standIns.getFirst().setAttached(Gravity.Synced.DIRECTION, Direction.EAST);
			});
			waitGrounded(context, game, Direction.DOWN, "back down for the stand-in shot");
			// From the north side, so the body is seen in profile sticking out of the wall.
			server.runOnServer(s -> player(s).teleportTo(Level8.active(s), MAX - 2.5, MIN, MIN + 1.5, Set.of(), -27, -20, true));
			context.waitTicks(10);
			server.runCommand("effect give @a minecraft:night_vision 10 0 true");
			context.waitTicks(8);
			context.takeScreenshot("gravity_standin_on_wall_lit_audit");
			server.runCommand("effect clear @a minecraft:night_vision");
			context.waitTicks(4);
			context.takeScreenshot("gravity_standin_on_wall_play");
		}
	}

	private static void zones(TestSingleplayerContext game, Zone... zones) {
		game.getServer().runOnServer(s -> {
			ServerLevel level = Level8.active(s);
			GravityZones.clear(level);
			for (Zone z : zones) GravityZones.put(level, z);
		});
	}

	private static void waitTurned(ClientGameTestContext context, TestSingleplayerContext game, Direction g, String what) {
		for (int i = 0; i < 120; i++) {
			context.waitTicks(1);
			if (context.computeOnClient(c -> Gravity.of(c.player)) == g && game.getServer().computeOnServer(s -> Gravity.of(player(s))) == g) return;
		}
		throw new IllegalStateException(what + ": never turned " + g + ", client at " + clientPos(context));
	}

	/** Highest rise of one jump on the floor (gravity down). */
	private static double jump(ClientGameTestContext context) {
		double start = clientPos(context).y;
		context.getInput().holdKeyFor(o -> o.keyJump, 3);
		double peak = start;
		for (int i = 0; i < 25; i++) {
			context.waitTicks(1);
			peak = Math.max(peak, clientPos(context).y);
		}
		context.waitTicks(20);
		return peak - start;
	}

	/** The slab of the room from x = fromX to the east wall. */
	private static void fill(ServerLevel level, int fromX, net.minecraft.world.level.block.state.BlockState state) {
		for (BlockPos pos : BlockPos.betweenClosed(fromX, MIN, MIN, MAX, MAX, MAX)) level.setBlock(pos, state, 2);
	}
}
