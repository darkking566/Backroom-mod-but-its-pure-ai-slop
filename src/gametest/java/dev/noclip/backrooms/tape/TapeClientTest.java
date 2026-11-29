package dev.noclip.backrooms.tape;

import dev.noclip.backrooms.core.field.Tape;
import dev.noclip.backrooms.core.field.TapeScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.lwjgl.glfw.GLFW;

/**
 * The video prototype: F8 records the world, F8 stops, F9 plays it back. Run alone with
 * gradlew runClientGameTest -Plevels=tape
 */
public final class TapeClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			server.runCommand("gamemode spectator @a");
			server.runCommand("execute as @a in noclip_backrooms:level_0 run tp @s 3.5 33 3.5 0 5");
			context.waitTicks(40);
			game.getConnection().waitForChunksRender();

			context.getInput().pressKey(GLFW.GLFW_KEY_F8);
			context.waitFor(client -> Tape.recording(), 40);
			context.waitTicks(10);
			server.runCommand("execute as @a at @s run playsound minecraft:block.iron_door.open block @s ^ ^ ^3 1 1");
			context.waitTicks(30);
			context.takeScreenshot("tape_recording");
			context.getInput().pressKey(GLFW.GLFW_KEY_F8);
			context.waitFor(client -> !Tape.recording() && Tape.last().size() > 3, 100);
			context.waitTicks(10);
			System.out.println("tape: " + context.computeOnClient(client -> Tape.last().size() + " frames, " + Tape.last().bytes() + " bytes, " + Tape.last().seconds() + " s, " + Tape.last().sounds() + " sounds"));

			context.getInput().pressKey(GLFW.GLFW_KEY_F9);
			context.waitFor(client -> client.gui.screen() instanceof TapeScreen, 40);
			context.waitTicks(10);
			context.takeScreenshot("tape_playback");
			context.waitFor(client -> ((TapeScreen) client.gui.screen()).audible(), 100);
			context.runOnClient(client -> client.gui.screen().onClose());
		}
	}
}
