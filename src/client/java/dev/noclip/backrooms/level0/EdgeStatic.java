package dev.noclip.backrooms.level0;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.BackroomsDimensions;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Level 0's Stage loop (StageLoop) carries a player 300 blocks back over an edge. The blocks there are the same, but the
 * client has none of them loaded: for most of a second it shows the void while the chunks come in and are built. This
 * covers that with a camcorder's tape static, from the tick of the jump until the chunks around the player are in and
 * drawn, then lets it fade. StageLoop tells the client just before the move (StageLoopPayload); any other jump that far
 * inside Level 0 (a command) is caught a tick late by watching the player's position.
 */
public final class EdgeStatic {
	/** A move this far (blocks) in one tick is a jump, not walking or falling. */
	private static final double JUMP = 100.0;
	/** Chunks around the player that must be in before the static can lift (the fog closes in 30 blocks, open halls show more). */
	private static final int NEAR_CHUNKS = 3;
	private static final int MIN_TICKS = 6, SETTLE_TICKS = 4, MAX_TICKS = 40, FADE_TICKS = 6;
	private static final int CELL = 3;
	private static final RandomSource RANDOM = RandomSource.create();

	private static ResourceKey<Level> lastLevel;
	private static double lastX, lastZ;
	/** Ticks since the jump, or -1 when nothing is showing. */
	private static int age = -1;
	/** The tick the chunks were all in (then a few more for them to be drawn), or -1. */
	private static int readyAt = -1;
	/** The tick the static started fading, or -1. */
	private static int fadeAt = -1;

	private EdgeStatic() {
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(EdgeStatic::tick);
		// Sent just before the move, so the static is up on the very frame the jump is drawn.
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(StageLoopPayload.TYPE,
				(payload, context) -> start());
		HudElementRegistry.addLast(BackroomsMod.id("edge_static"), EdgeStatic::extract);
	}

	/** Whether the static is on screen (for tests). */
	public static boolean showing() {
		return age >= 0;
	}

	private static void start() {
		age = 0;
		readyAt = -1;
		fadeAt = -1;
	}

	private static void tick(Minecraft client) {
		if (client.player == null || client.level == null) {
			lastLevel = null;
			age = -1;
			return;
		}
		ResourceKey<Level> level = client.level.dimension();
		double x = client.player.getX(), z = client.player.getZ();
		boolean jumped = level == lastLevel && "level_0".equals(BackroomsDimensions.basePath(level))
				&& Math.max(Math.abs(x - lastX), Math.abs(z - lastZ)) > JUMP;
		lastLevel = level;
		lastX = x;
		lastZ = z;
		if (jumped) {
			if (age != 0) start();
			return;
		}
		if (age < 0) return;
		age++;
		if (readyAt < 0 && age >= MIN_TICKS && nearbyIn(client)) readyAt = age;
		if (fadeAt < 0 && ((readyAt >= 0 && age >= readyAt + SETTLE_TICKS) || age >= MAX_TICKS)) fadeAt = age;
		if (fadeAt >= 0 && age >= fadeAt + FADE_TICKS) age = -1;
	}

	/** The chunks around the player are loaded and the one they stand in is built. */
	private static boolean nearbyIn(Minecraft client) {
		int cx = Mth.floor(client.player.getX()) >> 4, cz = Mth.floor(client.player.getZ()) >> 4;
		for (int dx = -NEAR_CHUNKS; dx <= NEAR_CHUNKS; dx++) {
			for (int dz = -NEAR_CHUNKS; dz <= NEAR_CHUNKS; dz++) {
				if (client.level.getChunkSource().getChunk(cx + dx, cz + dz, ChunkStatus.FULL, false) == null) return false;
			}
		}
		return client.levelRenderer.isSectionCompiledAndVisible(BlockPos.containing(client.player.getEyePosition()));
	}

	private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		if (age < 0) return;
		float alpha = 1.0F;
		if (fadeAt >= 0) {
			float t = (age - fadeAt + delta.getGameTimeDeltaPartialTick(false)) / FADE_TICKS;
			alpha = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
		}
		if (alpha <= 0.0F) return;
		int width = graphics.guiWidth(), height = graphics.guiHeight();
		int a = (int) (alpha * 255.0F) << 24;
		graphics.fill(0, 0, width, height, a | 0x101010);
		// Snow: grey speckles, denser and brighter in a couple of rolling tracking bands.
		int band = RANDOM.nextInt(Math.max(1, height));
		int band2 = RANDOM.nextInt(Math.max(1, height));
		for (int y = 0; y < height; y += CELL) {
			boolean inBand = Math.abs(y - band) < 10 || Math.abs(y - band2) < 4;
			int shift = inBand ? RANDOM.nextInt(CELL * 4) - CELL * 2 : 0;
			for (int x = 0; x < width; x += CELL) {
				int grey = RANDOM.nextInt(inBand ? 230 : 150);
				if (grey < 40) continue;
				int sa = (int) (alpha * (inBand ? 235 : 200)) << 24;
				graphics.fill(x + shift, y, x + shift + CELL, y + CELL, sa | grey << 16 | grey << 8 | grey);
			}
		}
	}
}
