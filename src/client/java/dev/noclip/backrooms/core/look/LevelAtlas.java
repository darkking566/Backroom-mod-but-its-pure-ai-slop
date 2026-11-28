package dev.noclip.backrooms.core.look;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.SimpleReloadInstance;
import net.minecraft.util.Unit;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Experiment for "做到 200 層以上" (docs/5-樓層/README.md): on a level change, re-stitch only the block atlas with
 * that level's textures and re-bake the models, instead of a whole F3+T reload. Which textures a level keeps is
 * still decided by folder here (textures/block/levelN/); the real list has to come from the blocks each level
 * actually places, because levels borrow each other's blocks. The level part is driven by the atlas client test only;
 * leaving labPBR maps out of the atlas is always on.
 */
public final class LevelAtlas {
	private static final String MOD = "noclip_backrooms";
	private static final List<String> LEVEL_FOLDERS = List.of("level0", "level0p1", "level1", "level2", "level3", "level4");
	/** The level folder whose block textures stay in the atlas; null keeps every level's. */
	private static volatile @Nullable String only;
	private static final AtomicInteger KEPT = new AtomicInteger();
	private static final AtomicInteger DROPPED = new AtomicInteger();

	private LevelAtlas() {
	}

	/** Whether a block-atlas sprite stays in when the atlas is stitched (see mixin.client.SpriteSourceListLevelAtlas). */
	public static boolean keep(Identifier sprite) {
		boolean kept = decide(sprite);
		(kept ? KEPT : DROPPED).incrementAndGet();
		return kept;
	}

	/** Sprites kept and dropped by the last stitches since {@link #resetCounts()} (all of them, not only this mod's). */
	public static int kept() {
		return KEPT.get();
	}

	public static int dropped() {
		return DROPPED.get();
	}

	public static void resetCounts() {
		KEPT.set(0);
		DROPPED.set(0);
	}

	private static boolean decide(Identifier sprite) {
		if (!MOD.equals(sprite.getNamespace())) {
			return true;
		}
		String path = sprite.getPath();
		// labPBR normal/specular maps: Iris reads them on its own (and drops them itself); without Iris they only took up
		// atlas space, about 1,900 of them, which doubled the block atlas to 16384x8192.
		if (path.endsWith("_n") || path.endsWith("_s")) {
			return false;
		}
		String level = only;
		if (level == null) {
			return true;
		}
		for (String folder : LEVEL_FOLDERS) {
			if (path.startsWith("block/" + folder + "/")) {
				return folder.equals(level);
			}
		}
		return true;
	}

	/** Re-stitches for one level folder (null = all levels); completes on the main thread with the milliseconds it took. */
	public static CompletableFuture<Long> restitch(Minecraft client, @Nullable String level) {
		only = level;
		long start = System.nanoTime();
		return SimpleReloadInstance.create(client.getResourceManager(),
						List.of(client.getAtlasManager(), client.getModelManager(), client.getEntityRenderDispatcher(), client.getBlockEntityRenderDispatcher()),
						Util.backgroundExecutor().forName("levelAtlas"), client, CompletableFuture.completedFuture(Unit.INSTANCE), false)
				.done()
				.thenApplyAsync(done -> {
					client.levelExtractor.allChanged();
					return (System.nanoTime() - start) / 1_000_000L;
				}, client);
	}
}
