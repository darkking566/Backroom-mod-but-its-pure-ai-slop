package dev.noclip.backrooms.core.look;

import java.util.Objects;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Hooks LevelAtlas into the game: on a level change the block atlas is re-stitched for the new level behind a black
 * screen. On by default now that level blocks cannot be carried (core.LevelBlocks), so no item icon needs another
 * level's textures; /levelatlas on|off switches it for this session. Off while the client game tests run (the black
 * screen swallows their key presses right after a teleport); atlas.LevelAtlasClientTest switches it on itself.
 */
public final class LevelAtlasClient {
	private static final Logger LOGGER = LoggerFactory.getLogger("noclip_backrooms/LevelAtlas");
	private static boolean enabled = !FabricLoader.getInstance().isModLoaded("noclip_backrooms_test");
	private static boolean busy;
	/** The atlas holds one level because of this hook (so switching off puts every level back, and nothing else is touched). */
	private static boolean managed;

	private LevelAtlasClient() {
	}

	public static void register() {
		ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> follow(client));
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(ClientCommands.literal("levelatlas")
				.then(ClientCommands.literal("on").executes(c -> {
					setEnabled(Minecraft.getInstance(), true);
					c.getSource().sendFeedback(Component.translatable("atlas.noclip_backrooms.on"));
					return 1;
				}))
				.then(ClientCommands.literal("off").executes(c -> {
					setEnabled(Minecraft.getInstance(), false);
					c.getSource().sendFeedback(Component.translatable("atlas.noclip_backrooms.off"));
					return 1;
				}))));
	}

	public static void setEnabled(Minecraft client, boolean on) {
		enabled = on;
		follow(client);
	}

	/** Whether a re-stitch is running (the black screen is up). */
	public static boolean busy() {
		return busy;
	}

	/** Re-stitches when the atlas is not the one wanted for where the player is; catches up again after each run. */
	private static void follow(Minecraft client) {
		if (!enabled && !managed) {
			return;
		}
		String want = enabled && client.level != null
				? dev.noclip.backrooms.core.BackroomsDimensions.basePath(client.level.dimension())
				: null;
		if (busy || Objects.equals(want, LevelAtlas.current())) {
			return;
		}
		busy = true;
		Blackout blackout = client.gui.overlay() == null ? new Blackout() : null;
		if (blackout != null) {
			client.gui.setOverlay(blackout);
		}
		LevelAtlas.restitch(client, want == null ? null : client.level.dimension()).whenComplete((ms, error) -> client.execute(() -> {
			busy = false;
			if (client.gui.overlay() == blackout && blackout != null) {
				client.gui.setOverlay(null);
			}
			if (error != null) {
				enabled = false;
				LOGGER.error("Re-stitching the block atlas for {} failed", want, error);
				return;
			}
			managed = want != null;
			LOGGER.info("Block atlas re-stitched for {} in {} ms", want == null ? "every level" : want, ms);
			follow(client);
		}));
	}

	/** Black screen while the atlas is re-stitched (the fall into the next level). */
	private static final class Blackout extends Overlay {
		@Override
		public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
			g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0xFF000000);
			g.centeredText(Minecraft.getInstance().font, Component.translatable("atlas.noclip_backrooms.loading"), g.guiWidth() / 2,
					g.guiHeight() / 2, 0xFF6E6E6E);
		}

		@Override
		public boolean isPausing() {
			return false;
		}
	}
}
