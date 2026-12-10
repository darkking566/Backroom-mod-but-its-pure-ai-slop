package dev.noclip.backrooms.tape;

import dev.noclip.backrooms.core.field.Evidence;
import dev.noclip.backrooms.core.field.FieldKit;
import dev.noclip.backrooms.core.field.Tape;
import dev.noclip.backrooms.core.field.TapeScreen;
import dev.noclip.backrooms.core.field.TapeViewfinder;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * The camcorder: use to record, use again to stop, get the tape; it plays on the spot, and is worth what it saw. Run alone with gradlew runClientGameTest -Plevels=tape
 */
public final class TapeClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			server.runCommand("execute as @a in noclip_backrooms:level_0 run tp @s 3.5 33 3.5 0 5");
			context.waitTicks(40);
			game.getConnection().waitForChunksRender();
			server.runCommand("kill @e[type=!player]");
			server.runCommand("clear @a");
			server.runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(FieldKit.CAMCORDER)));
			server.runOnServer(s -> player(s).setItemInHand(InteractionHand.OFF_HAND, new ItemStack(FieldKit.CAMERA)));
			// The two cameras' models: in the hands and slots, and held, seen from in front.
			// A light overhead, so they can be made out wherever the room is dark.
			server.runCommand("execute as @a at @s run fill ~-2 ~2 ~-2 ~2 ~2 ~2 minecraft:light replace air");
			context.waitTicks(100);
			context.takeScreenshot("cameras_in_hand");
			context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
			context.waitTicks(20);
			context.takeScreenshot("cameras_third_person");
			context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
			server.runOnServer(s -> player(s).setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY));
			server.runCommand("execute as @a at @s run fill ~-2 ~2 ~-2 ~2 ~2 ~2 air replace minecraft:light");
			context.waitTicks(10);

			// Use raises it without recording; attack records.
			context.getInput().pressMouse(1);
			context.waitFor(client -> TapeViewfinder.raised(), 40);
			context.waitTicks(10);
			check(!context.computeOnClient(client -> Tape.recording()), "raising the camcorder started a recording");
			context.takeScreenshot("tape_standby");
			check(!context.computeOnClient(client -> TapeViewfinder.depthOfField()), "depth of field was on before being asked for");
			context.getInput().pressMouse(0);
			context.waitFor(client -> Tape.recording(), 40);
			// Something to be seen, held still in front.
			server.runCommand("execute as @a at @s run summon noclip_backrooms:hound ^ ^ ^5 {NoAI:1b}");
			context.waitTicks(10);
			server.runCommand("execute as @a at @s run playsound minecraft:block.iron_door.open block @s ^ ^ ^3 1 1");
			context.waitTicks(70);
			context.takeScreenshot("tape_recording");
			// Focus follows the middle of the view: on the hound close by, the room behind goes soft.
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 14");
			context.waitTicks(20);
			context.takeScreenshot("tape_focus_off");
			context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_G);
			context.waitFor(client -> TapeViewfinder.depthOfField(), 20);
			context.waitTicks(5);
			context.takeScreenshot("tape_focus_near");
			// The wheel zooms.
			for (int i = 0; i < 4; i++) context.getInput().scroll(1);
			context.waitFor(client -> TapeViewfinder.fovZoom(client) > 2, 60);
			context.waitTicks(20);
			context.takeScreenshot("tape_zoom");
			context.getInput().pressMouse(0);
			context.waitFor(client -> !Tape.recording(), 40);
			check(context.computeOnClient(client -> TapeViewfinder.raised()), "stopping lowered the camcorder");
			// Night vision (N): green and lifted, and it runs the battery down; lowering the camcorder turns it off.
			server.runCommand("kill @e[type=!player]");
			int worn = server.computeOnServer(s -> player(s).getMainHandItem().getDamageValue());
			context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_N);
			context.waitFor(client -> TapeViewfinder.nightVision(client), 20);
			context.waitTicks(10);
			context.takeScreenshot("tape_night");
			context.waitTicks(dev.noclip.backrooms.core.field.Tapes.NIGHT_TICKS_PER_POINT + 10);
			int after = server.computeOnServer(s -> player(s).getMainHandItem().getDamageValue());
			check(after == worn + 1, "night vision wore the camcorder from " + worn + " to " + after);
			context.getInput().pressMouse(1);
			context.waitFor(client -> !TapeViewfinder.raised(), 40);
			check(!context.computeOnClient(client -> TapeViewfinder.nightVision(client)), "night vision stayed on with the camcorder lowered");
			server.waitFor(s -> !tape(player(s)).isEmpty(), 200);
			long value = server.computeOnServer(s -> Evidence.value(s, tape(player(s))));
			check(value >= 40, "a tape of a hound is worth " + value);

			server.runCommand("kill @e[type=!player]");
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.setItemInHand(InteractionHand.MAIN_HAND, tape(p).copy());
			});
			// The client has to have the tape in hand, as a player would: the cassette's label is read off it.
			context.waitTicks(5);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.gameMode.useItem(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
			});
			context.waitFor(client -> client.gui.screen() instanceof TapeScreen, 100);
			context.waitFor(client -> ((TapeScreen) client.gui.screen()).audible(), 100);
			context.takeScreenshot("tape_threading");
			context.waitFor(client -> ((TapeScreen) client.gui.screen()).position() > 1, 200);
			context.takeScreenshot("tape_playback");
			// Space pauses; the picture stays where it is.
			context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE);
			context.waitTicks(5);
			float held = context.computeOnClient(client -> ((TapeScreen) client.gui.screen()).position());
			context.waitTicks(20);
			check(context.computeOnClient(client -> ((TapeScreen) client.gui.screen()).position()) == held, "a paused tape ran on");
			context.takeScreenshot("tape_paused");
			context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT);
			context.waitTicks(2);
			check(context.computeOnClient(client -> ((TapeScreen) client.gui.screen()).position()) == 0, "rewinding did not go back");
			context.runOnClient(client -> client.gui.screen().onClose());
		}
	}

	private static ItemStack tape(ServerPlayer player) {
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			if (inventory.getItem(i).is(FieldKit.RECORDING)) return inventory.getItem(i);
		}
		return ItemStack.EMPTY;
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
