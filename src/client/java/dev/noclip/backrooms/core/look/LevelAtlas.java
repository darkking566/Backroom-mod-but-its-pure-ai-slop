package dev.noclip.backrooms.core.look;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleReloadInstance;
import net.minecraft.util.Unit;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * "做到 200 層以上" (docs/5-樓層/README.md): the block atlas holds only the level you are on. A level keeps vanilla's
 * textures, every texture outside the level folders (textures/block/levelN/: the shared part), its own folder, and the
 * textures it borrows from other levels' folders, listed in assets/noclip_backrooms/level_atlas.json (per dimension, plus
 * "shared" for what code outside the level packages places anywhere). The list is worked out and checked by
 * atlas.LevelAtlasClientTest; a texture missing from it shows as a purple-black block in that level.
 * Leaving labPBR maps out of the atlas is always on.
 */
public final class LevelAtlas {
	private static final Logger LOGGER = LoggerFactory.getLogger("noclip_backrooms/LevelAtlas");
	private static final String MOD = "noclip_backrooms";
	public static final Identifier LISTS = Identifier.fromNamespaceAndPath(MOD, "level_atlas.json");
	/** Texture folder holding each level's own blocks, by dimension path (extensible by level packs). */
	public static final Map<String, String> FOLDERS = new java.util.concurrent.ConcurrentHashMap<>(Map.of(
			"level_0", "level0", "level_0.1", "level0p1", "level_1", "level1",
			"level_2", "level2", "level_3", "level3", "level_4", "level4",
			"level_5", "level5"));

	/** Registers a dimension path -> texture folder mapping for a level pack (e.g. {@code "level_54" -> "level54"}). */
	public static void registerFolder(String dimensionPath, String textureFolder) {
		if (dimensionPath != null && textureFolder != null) {
			FOLDERS.put(dimensionPath, textureFolder);
		}
	}

	/**
	 * What one stitch keeps: the level's own folder (null for none) and the borrowed sprite paths. A borrowed texture
	 * keeps its numbered variants too (garage_floor borrows garage_floor_1 … _5): blocks pick those at random per
	 * position, and a list built by sampling the models can miss one, which then shows as a purple-black block.
	 */
	private record Plan(String level, @Nullable String folder, Set<String> borrowed, Set<String> stems) {
		Plan(String level, @Nullable String folder, Set<String> borrowed) {
			this(level, folder, borrowed, stemsOf(borrowed));
		}
	}

	private static Set<String> stemsOf(Set<String> paths) {
		Set<String> stems = new HashSet<>();
		for (String path : paths) stems.add(stem(path));
		return Set.copyOf(stems);
	}

	/** A sprite path without a trailing variant number: block/level1/garage_floor_5 -> block/level1/garage_floor. */
	static String stem(String path) {
		int end = path.length();
		while (end > 0 && Character.isDigit(path.charAt(end - 1))) end--;
		return end < path.length() && end > 0 && path.charAt(end - 1) == '_' ? path.substring(0, end - 1) : path;
	}

	/** null keeps every level's textures (how the game starts). */
	private static volatile @Nullable Plan plan;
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

	/** Sprites kept and dropped by the stitches since {@link #resetCounts()} (all of them, not only this mod's). */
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

	/** The level folder a sprite of this mod lives in, or null when it is shared. */
	public static @Nullable String folderOf(String spritePath) {
		for (String folder : FOLDERS.values()) {
			if (spritePath.startsWith("block/" + folder + "/")) {
				return folder;
			}
		}
		return null;
	}

	/** The dimension path the atlas is stitched for, or null when it holds every level. */
	public static @Nullable String current() {
		Plan p = plan;
		return p == null ? null : p.level();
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
		Plan p = plan;
		String folder = folderOf(path);
		return p == null || folder == null || folder.equals(p.folder()) || p.borrowed().contains(path) || p.stems().contains(stem(path));
	}

	/**
	 * Re-stitches the block atlas for one level (null = every level) and re-bakes the models, without the rest of an
	 * F3+T reload; completes on the main thread with the milliseconds it took.
	 */
	public static CompletableFuture<Long> restitch(Minecraft client, @Nullable ResourceKey<Level> level) {
		return run(client, level == null ? null : planFor(client.getResourceManager(),
				dev.noclip.backrooms.core.BackroomsDimensions.basePath(level)));
	}

	/** Like {@link #restitch(Minecraft, ResourceKey)} with a borrowed list given here instead of level_atlas.json (for the test that builds that file). */
	public static CompletableFuture<Long> restitch(Minecraft client, String level, Set<String> borrowed) {
		return run(client, new Plan(level, FOLDERS.get(level), Set.copyOf(borrowed)));
	}

	private static CompletableFuture<Long> run(Minecraft client, @Nullable Plan next) {
		plan = next;
		long start = System.nanoTime();
		ReloadInstance reload;
		try {
			reload = SimpleReloadInstance.create(client.getResourceManager(),
					List.of(client.getAtlasManager(), client.getModelManager(), client.getEntityRenderDispatcher(), client.getBlockEntityRenderDispatcher()),
					Util.backgroundExecutor().forName("levelAtlas"), client, CompletableFuture.completedFuture(Unit.INSTANCE), false);
		} catch (RuntimeException e) {
			// Mods that hook atlas reloads (Continuity) expect their own reload listeners to be in this list.
			plan = null;
			return CompletableFuture.failedFuture(e);
		}
		return reload.done()
				.thenApplyAsync(done -> {
					client.levelExtractor.allChanged();
					return (System.nanoTime() - start) / 1_000_000L;
				}, client);
	}

	private static Plan planFor(ResourceManager resources, String level) {
		Map<String, Set<String>> lists = readLists(resources);
		Set<String> borrowed = new HashSet<>(lists.getOrDefault(level, Set.of()));
		borrowed.addAll(lists.getOrDefault("shared", Set.of()));
		return new Plan(level, FOLDERS.get(level), Set.copyOf(borrowed));
	}

	/** level_atlas.json + level_atlas/*.json (from level packs): dimension path (or "shared") to borrowed sprite paths. */
	public static Map<String, Set<String>> readLists(ResourceManager resources) {
		Map<String, Set<String>> lists = new java.util.HashMap<>();
		Resource main = resources.getResource(LISTS).orElse(null);
		if (main == null) {
			LOGGER.warn("{} is missing; checking pack fragments only", LISTS);
		} else {
			mergeJsonResource(main, LISTS, lists);
		}
		// Merge any per-pack fragments: assets/noclip_backrooms/level_atlas/<pack>.json
		for (var entry : resources.listResources("level_atlas",
				id -> MOD.equals(id.getNamespace()) && id.getPath().endsWith(".json")).entrySet()) {
			mergeJsonResource(entry.getValue(), entry.getKey(), lists);
		}
		Map<String, Set<String>> frozen = new java.util.HashMap<>();
		lists.forEach((k, v) -> frozen.put(k, Set.copyOf(v)));
		return Map.copyOf(frozen);
	}

	private static void mergeJsonResource(Resource file, Identifier id, Map<String, Set<String>> into) {
		try (Reader reader = file.openAsReader()) {
			JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
			for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
				Set<String> paths = into.computeIfAbsent(entry.getKey(), k -> new HashSet<>());
				entry.getValue().getAsJsonArray().forEach(e -> paths.add(e.getAsString()));
			}
		} catch (Exception e) {
			LOGGER.error("Could not read {}", id, e);
		}
	}
}
