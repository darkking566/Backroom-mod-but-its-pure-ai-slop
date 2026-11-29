package dev.noclip.backrooms.tape;

import dev.noclip.backrooms.core.field.Evidence;
import dev.noclip.backrooms.core.field.FieldKit;
import dev.noclip.backrooms.core.field.Tape;
import dev.noclip.backrooms.core.field.TapeScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * The camcorder: use to record, use again to stop, get the tape; it will not play in the Backrooms, does outside, and
 * is worth what it saw. Run alone with gradlew runClientGameTest -Plevels=tape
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
			context.waitTicks(10);

			context.getInput().pressMouse(1);
			context.waitFor(client -> Tape.recording(), 40);
			// Something to be seen, held still in front.
			server.runCommand("execute as @a at @s run summon noclip_backrooms:hound ^ ^ ^5 {NoAI:1b}");
			context.waitTicks(10);
			server.runCommand("execute as @a at @s run playsound minecraft:block.iron_door.open block @s ^ ^ ^3 1 1");
			context.waitTicks(70);
			context.takeScreenshot("tape_recording");
			context.getInput().pressMouse(1);
			context.waitFor(client -> !Tape.recording(), 40);
			server.waitFor(s -> !tape(player(s)).isEmpty(), 200);
			long value = server.computeOnServer(s -> Evidence.value(s, tape(player(s))));
			check(value >= 40, "a tape of a hound is worth " + value);

			server.runCommand("kill @e[type=!player]");
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.setItemInHand(InteractionHand.MAIN_HAND, tape(p).copy());
				p.gameMode.useItem(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
			});
			context.waitTicks(10);
			check(context.computeOnClient(client -> client.gui.screen() == null), "the tape played in the Backrooms");

			// Creative, so the drop from up there does no harm.
			server.runCommand("gamemode creative @a");
			server.runCommand("execute as @a in minecraft:overworld run tp @s 0 120 0");
			// Coming back brings up the mission report a little after.
			context.waitTicks(80);
			context.runOnClient(client -> client.gui.setScreen(null));
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.gameMode.useItem(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
			});
			context.waitFor(client -> client.gui.screen() instanceof TapeScreen, 100);
			context.waitTicks(10);
			context.takeScreenshot("tape_playback");
			context.waitFor(client -> ((TapeScreen) client.gui.screen()).audible(), 100);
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
