package dev.noclip.backrooms.atlas;

import dev.noclip.backrooms.core.LevelBlocks;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Level blocks (core.LevelBlocks) in the real game: none in any creative tab while beds and furniture still are, and the
 * ones an older save still carries turn into the materials breaking them gives. Run with gradlew runClientGameTest -Plevels=atlas
 */
public final class LevelBlocksClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			server.runCommand("gamerule send_command_feedback false");

			String tabs = context.computeOnClient(client -> {
				CreativeModeTabs.tryRebuildTabContents(client.player.connection.enabledFeatures(), true, client.level.registryAccess());
				int levelBlocks = 0;
				boolean desk = false;
				for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
					for (ItemStack stack : tab.getDisplayItems()) {
						levelBlocks += stack.is(LevelBlocks.TAG) ? 1 : 0;
						desk |= stack.is(item("office_desk"));
					}
				}
				for (ItemStack stack : CreativeModeTabs.searchTab().getSearchTabDisplayItems()) {
					levelBlocks += stack.is(LevelBlocks.TAG) ? 1 : 0;
				}
				return levelBlocks + " " + desk;
			});
			check(tabs.equals("0 true"), "creative tabs: level blocks shown / office desk shown = " + tabs);

			server.runCommand("give @a noclip_backrooms:wallpaper 5");
			server.runCommand("give @a noclip_backrooms:fluorescent_light 2");
			server.runCommand("give @a noclip_backrooms:office_desk 1");
			int swapped = server.computeOnServer(s -> LevelBlocks.swap(player(s)));
			check(swapped == 7, "expected 7 level blocks swapped, got " + swapped);
			check(server.computeOnServer(s -> count(player(s), "wallpaper") + count(player(s), "fluorescent_light")) == 0,
					"level blocks stayed in the inventory");
			check(server.computeOnServer(s -> count(player(s), "office_desk")) == 1, "the office desk (furniture) was swapped too");
			// wallpaper salvages into 2 damp paper scraps; a fluorescent light into 2 glass tube shards (core.LevelBlocks, loot tables)
			check(server.computeOnServer(s -> count(player(s), "damp_paper_scrap")) == 10, "5 wallpaper should give 10 damp paper scraps");
			check(server.computeOnServer(s -> count(player(s), "glass_tube_shard")) == 4, "2 fluorescent lights should give 4 glass tube shards");
		}
	}

	private static Item item(String name) {
		return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("noclip_backrooms", name));
	}

	private static int count(ServerPlayer player, String name) {
		int n = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			n += stack.is(item(name)) ? stack.getCount() : 0;
		}
		return n;
	}

	private static ServerPlayer player(net.minecraft.server.MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}
}
