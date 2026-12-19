package dev.noclip.backrooms.atlas;

import com.google.gson.GsonBuilder;
import dev.noclip.backrooms.core.LevelBlocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import dev.noclip.backrooms.core.look.LevelAtlas;
import dev.noclip.backrooms.core.look.LevelAtlasClient;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Builds and checks assets/noclip_backrooms/level_atlas.json for core.look.LevelAtlas: what each level borrows from the
 * other levels' texture folders. A level's blocks are the ones seen in its loaded chunks at a few spots plus the blocks
 * its own package's code names (rare structures the spots may miss); code outside the level packages counts for every
 * level ("shared"). Then each level's atlas is stitched alone: every block seen there must keep real textures (no
 * purple-black), and the atlas must stay within half the common 16384 limit. A missing entry fails the test;
 * gradlew runClientGameTest -Plevels=atlas -PwriteAtlas writes the merged list into src/ instead (add -Pshaders for Iris).
 */
public final class LevelAtlasClientTest implements FabricClientGameTest {
	private static final int MAX_SIDE = 8192;
	private static final int TIMEOUT_TICKS = 20 * 120;
	private static final String JSON_PATH = "src/main/resources/assets/noclip_backrooms/level_atlas.json";
	/** Dimension, its code package, where to stand (y) and the spots (x, z) whose loaded chunks are sampled. */
	private record Level(String dimension, String pkg, int y, int[][] spots) {
	}

	private static final int[][] SPOTS = {{0, 0}, {1500, 700}, {-2600, 3100}, {4100, -1900}};
	private static final List<Level> LEVELS = List.of(
			new Level("level_0", "level0", 33, SPOTS),
			new Level("level_0.1", "level0p1", 40, SPOTS),
			new Level("level_1", "level1", 33, SPOTS),
			new Level("level_2", "level2", 33, SPOTS),
			new Level("level_3", "level3", 33, SPOTS),
			new Level("level_4", "level4", 33, SPOTS),
			new Level("level_5", "level5", 33, SPOTS),
			new Level("level_7", "level7", 140, SPOTS),
			// Level 8: six columns (entrance, Nest, barrens, cordon, woodland, pool) sampled at the upper band; the blocks its code names cover the rest.
			new Level("level_8", "level8", 300, new int[][] {{0, 0}, spot8(net.minecraft.world.phys.Vec3.atCenterOf(dev.noclip.backrooms.level8.Level8Outpost.NEST.middle())),
					spot8(dev.noclip.backrooms.level8.Level8SideCaves.BARRENS.middle()), spot8(dev.noclip.backrooms.level8.Level8SideCaves.CORDON.door()),
					spot8(dev.noclip.backrooms.level8.Level8SideCaves.WOODLAND.middle()), spot8(dev.noclip.backrooms.level8.Level8SideCaves.POOL.middle())}),
			// Level 10: open fields from above (ground ~60-70); the buildings' blocks are named by its code.
			new Level("level_10", "level10", 96, SPOTS),
			new Level("level_11", "level11", 100, SPOTS),
			new Level("level_12", "level12", 34, SPOTS),
			new Level("level_13", "level13", 27, new int[][]{{0, 0}, {15984, 0}, {-15984, 0}}),
			new Level("level_13_fd", "level13_fd", 130, new int[][]{{16, 16}, {80, 16}, {-80, 48}}),
			new Level("headquarters", "org", 80, new int[][]{{0, 0}, {0, 160}, {-70, 80}}));

	private static int[] spot8(net.minecraft.world.phys.Vec3 at) {
		return new int[] {(int) Math.floor(at.x), (int) Math.floor(at.z)};
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		Path root = projectRoot();
		Map<String, Set<Block>> named = blocksNamedInCode(root);
		boolean write = "1".equals(System.getenv("NOCLIP_ATLAS_WRITE"));

		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runCommand("gamemode spectator @a");
			check(context.computeOnClient(client -> LevelAtlas.current() == null), "the game should start with every level's textures");

			// While the atlas still holds everything, every block's sprites have their real names.
			Map<String, Set<BlockState>> seen = new HashMap<>();
			// Every block that can turn up on a level (seen there, named by its code, or carried in), each state:
			// a break or a hit shows the block's particle texture, which must be in that level's atlas too.
			Map<String, Set<BlockState>> possible = new HashMap<>();
			Set<String> brokenAnyway = new HashSet<>();
			Map<String, Set<String>> computed = new TreeMap<>();
			for (Level level : LEVELS) {
				Set<BlockState> states = new HashSet<>();
				for (int[] spot : level.spots()) {
					server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:%s run tp @s %d.5 %d %d.5 0 10",
							level.dimension(), spot[0], level.y(), spot[1]));
					// Level 0 wraps around, so go by where the server actually put the player.
					context.waitTicks(2);
					net.minecraft.world.phys.Vec3 at = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().position());
					context.waitFor(client -> client.level != null
							&& dev.noclip.backrooms.core.BackroomsDimensions.basePath(client.level.dimension()).equals(level.dimension())
							&& client.player != null && client.player.position().distanceTo(at) < 2, 400);
					game.getConnection().waitForChunksRender();
					context.waitTicks(5);
					states.addAll(context.computeOnClient(LevelAtlasClientTest::loadedStates));
				}
				seen.put(level.dimension(), states);
				brokenAnyway.addAll(context.computeOnClient(client -> purple(client, states)));
				Set<Block> blocks = new HashSet<>(named.getOrDefault(level.pkg(), Set.of()));
				states.forEach(state -> blocks.add(state.getBlock()));
				computed.put(level.dimension(), context.computeOnClient(client -> borrowed(client, blocks, LevelAtlas.FOLDERS.get(level.dimension()))));
				Set<BlockState> all = new HashSet<>();
				blocks.forEach(block -> all.addAll(block.getStateDefinition().getPossibleStates()));
				possible.put(level.dimension(), all);
				System.out.printf("[LevelAtlas] %s: %d block states seen, %d blocks, borrows %d textures%n", level.dimension(), states.size(),
						blocks.size(), computed.get(level.dimension()).size());
			}
			if (!brokenAnyway.isEmpty()) {
				System.out.printf("[LevelAtlas] already purple-black with every texture loaded (not this test's business): %s%n", brokenAnyway);
			}
			// Also every block a player can still carry (beds, crates, furniture: not in the level_blocks tag), on any level.
			Set<Block> shared = new HashSet<>(named.getOrDefault("shared", Set.of()));
			shared.addAll(carriable());
			computed.put("shared", context.computeOnClient(client -> borrowed(client, shared, null)));
			for (Set<BlockState> states : possible.values()) shared.forEach(block -> states.addAll(block.getStateDefinition().getPossibleStates()));
			Set<BlockState> everything = new HashSet<>();
			possible.values().forEach(everything::addAll);
			brokenAnyway.addAll(context.computeOnClient(client -> purple(client, everything)));

			Map<String, Set<String>> listed = context.computeOnClient(client -> LevelAtlas.readLists(client.getResourceManager()));
			Map<String, Set<String>> merged = merge(listed, computed);
			List<String> missing = new ArrayList<>();
			computed.forEach((key, paths) -> paths.stream().filter(p -> !listed.getOrDefault(key, Set.of()).contains(p))
					.forEach(p -> missing.add(key + ": " + p)));
			if (write) {
				writeJson(root.resolve(JSON_PATH), merged);
				System.out.printf("[LevelAtlas] wrote %s (%d new entries)%n", JSON_PATH, missing.size());
			} else {
				check(missing.isEmpty(), "level_atlas.json is missing " + missing.size() + " textures (run with -PwriteAtlas): " + missing);
			}

			for (Level level : LEVELS) {
				Set<String> borrowed = new HashSet<>(merged.getOrDefault(level.dimension(), Set.of()));
				borrowed.addAll(merged.getOrDefault("shared", Set.of()));
				int[] spot = level.spots()[0];
				server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:%s run tp @s %d.5 %d %d.5 0 10",
						level.dimension(), spot[0], level.y(), spot[1]));
				context.waitFor(client -> client.level != null
						&& dev.noclip.backrooms.core.BackroomsDimensions.basePath(client.level.dimension()).equals(level.dimension()), 400);
				context.runOnClient(client -> LevelAtlas.resetCounts());
				CompletableFuture<Long> done = context.computeOnClient(client -> LevelAtlas.restitch(client, level.dimension(), borrowed));
				context.waitFor(client -> done.isDone(), TIMEOUT_TICKS);
				game.getConnection().waitForChunksRender();
				context.waitTicks(10);
				int[] size = context.computeOnClient(LevelAtlasClientTest::atlasSize);
				System.out.printf("[LevelAtlas] %s alone: %d ms, block atlas %dx%d, sprites kept %d dropped %d%n", level.dimension(), done.join(),
						size[0], size[1], LevelAtlas.kept(), LevelAtlas.dropped());
				context.takeScreenshot("atlas_" + level.dimension().replace('.', 'p'));
				check(size[0] <= MAX_SIDE && size[1] <= MAX_SIDE, level.dimension() + "'s block atlas is " + size[0] + "x" + size[1]
						+ ", over half the common 16384 limit");
				List<String> purple = context.computeOnClient(client -> purple(client, possible.get(level.dimension())));
				purple.removeAll(brokenAnyway);
				check(purple.isEmpty(), level.dimension() + " has blocks drawn purple-black with its own atlas: " + purple);
			}

			CompletableFuture<Long> all = context.computeOnClient(client -> LevelAtlas.restitch(client, null));
			context.waitFor(client -> all.isDone(), TIMEOUT_TICKS);
			System.out.printf("[LevelAtlas] every level again: %d ms, block atlas %dx%d%n", all.join(),
					context.computeOnClient(LevelAtlasClientTest::atlasSize)[0], context.computeOnClient(LevelAtlasClientTest::atlasSize)[1]);

			// In the game (switched on with /levelatlas on): the atlas follows the player from level to level behind a black screen.
			context.runOnClient(client -> LevelAtlasClient.setEnabled(client, true));
			for (String dimension : List.of("level_2", "level_0")) {
				server.runCommand("execute as @a in noclip_backrooms:" + dimension + " run tp @s 0.5 33 0.5");
				context.waitFor(client -> dimension.equals(LevelAtlas.current()) && !LevelAtlasClient.busy() && client.gui.overlay() == null, TIMEOUT_TICKS);
				game.getConnection().waitForChunksRender();
				context.waitTicks(10);
				context.takeScreenshot("atlas_ingame_" + dimension);
			}
			context.runOnClient(client -> LevelAtlasClient.setEnabled(client, false));
			context.waitFor(client -> LevelAtlas.current() == null && !LevelAtlasClient.busy(), TIMEOUT_TICKS);
		}
	}

	/** This mod's blocks with an item outside the level_blocks tag: a player may hold them anywhere. */
	private static Set<Block> carriable() {
		Set<Block> out = new HashSet<>();
		for (Block block : BuiltInRegistries.BLOCK) {
			Item item = block.asItem();
			if ("noclip_backrooms".equals(BuiltInRegistries.BLOCK.getKey(block).getNamespace()) && item != Items.AIR
					&& !new ItemStack(item).is(LevelBlocks.TAG)) {
				out.add(block);
			}
		}
		return out;
	}

	/** Every block state in the palettes of the client's loaded chunks around the player. */
	private static Set<BlockState> loadedStates(Minecraft client) {
		Set<BlockState> states = new HashSet<>();
		int radius = client.options.getEffectiveRenderDistance();
		ChunkPos center = client.player.chunkPosition();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				LevelChunk chunk = client.level.getChunkSource().getChunk(center.x() + dx, center.z() + dz, ChunkStatus.FULL, false);
				if (chunk == null) {
					continue;
				}
				for (LevelChunkSection section : chunk.getSections()) {
					if (!section.hasOnlyAir()) {
						section.getStates().forEachInPalette(states::add);
					}
				}
			}
		}
		return states;
	}

	/** Sprite paths of this mod the blocks' models use that sit in another level's folder than {@code own}. */
	private static Set<String> borrowed(Minecraft client, Set<Block> blocks, String own) {
		Set<String> out = new TreeSet<>();
		for (Block block : blocks) {
			for (BlockState state : block.getStateDefinition().getPossibleStates()) {
				for (Identifier sprite : sprites(client, state)) {
					if (!"noclip_backrooms".equals(sprite.getNamespace())) {
						continue;
					}
					String folder = LevelAtlas.folderOf(sprite.getPath());
					if (folder != null && !folder.equals(own)) {
						out.add(sprite.getPath());
					}
				}
			}
		}
		return out;
	}

	private static Set<Identifier> sprites(Minecraft client, BlockState state) {
		Set<Identifier> out = new HashSet<>();
		BlockStateModel model = client.getModelManager().getBlockStateModelSet().get(state);
		out.add(model.particleMaterial().sprite().contents().name());
		List<BlockStateModelPart> parts = new ArrayList<>();
		// Blocks pick among weighted variants at random; 8 samples missed rare ones (garage_floor_2, _5 on Level 0).
		for (long seed = 0; seed < 256; seed++) {
			parts.clear();
			model.collectParts(RandomSource.create(seed), parts);
			for (BlockStateModelPart part : parts) {
				out.add(part.particleMaterial().sprite().contents().name());
				for (Direction side : Direction.values()) {
					part.getQuads(side).forEach(quad -> out.add(quad.materialInfo().sprite().contents().name()));
				}
				part.getQuads(null).forEach(quad -> out.add(quad.materialInfo().sprite().contents().name()));
			}
		}
		return out;
	}

	/** Block states whose model draws a missing texture although the full atlas had one for it. */
	private static List<String> purple(Minecraft client, Set<BlockState> states) {
		Identifier missing = MissingTextureAtlasSprite.getLocation();
		Set<String> out = new TreeSet<>();
		for (BlockState state : states) {
			if (sprites(client, state).contains(missing)) {
				out.add(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
			}
		}
		return new ArrayList<>(out);
	}

	private static int[] atlasSize(Minecraft client) {
		TextureAtlas atlas = client.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
		return new int[]{atlas.getTexture().getWidth(0), atlas.getTexture().getHeight(0)};
	}

	/**
	 * Blocks named in code as SomethingBlocks.FIELD, by the level package the code is in (level0, level0p1, ...), or
	 * "shared" for code outside the level packages.
	 */
	private static Map<String, Set<Block>> blocksNamedInCode(Path root) {
		Set<String> levelPackages = new HashSet<>(LevelAtlas.FOLDERS.values());
		levelPackages.add("org");
		Map<String, String> holders = new HashMap<>();
		List<Path> sources = new ArrayList<>();
		for (String set : List.of("src/main/java", "src/client/java")) {
			try (Stream<Path> files = Files.walk(root.resolve(set))) {
				files.filter(p -> p.toString().endsWith(".java")).forEach(p -> {
					sources.add(p);
					String name = p.getFileName().toString().replace(".java", "");
					if (name.endsWith("Blocks")) {
						holders.put(name, root.resolve(set).relativize(p).toString().replace('\\', '.').replace('/', '.').replace(".java", ""));
					}
				});
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
		Pattern use = Pattern.compile("\\b(\\w+Blocks)\\.([A-Z][A-Z0-9_]*)\\b");
		Map<String, Set<Block>> out = new HashMap<>();
		for (Path source : sources) {
			String path = source.toString().replace('\\', '/');
			String pkg = path.substring(path.indexOf("/backrooms/") + "/backrooms/".length()).split("/")[0];
			String key = levelPackages.contains(pkg) ? pkg : "shared";
			try {
				Matcher m = use.matcher(Files.readString(source, StandardCharsets.UTF_8));
				while (m.find()) {
					Block block = field(holders.get(m.group(1)), m.group(2));
					if (block != null) {
						out.computeIfAbsent(key, k -> new HashSet<>()).add(block);
					}
				}
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
		return out;
	}

	private static Block field(String holder, String name) {
		if (holder == null) {
			return null;
		}
		try {
			return Class.forName(holder).getField(name).get(null) instanceof Block block ? block : null;
		} catch (ReflectiveOperationException | LinkageError e) {
			return null;
		}
	}

	private static Map<String, Set<String>> merge(Map<String, Set<String>> a, Map<String, Set<String>> b) {
		Map<String, Set<String>> out = new TreeMap<>();
		a.forEach((k, v) -> out.computeIfAbsent(k, x -> new TreeSet<>()).addAll(v));
		b.forEach((k, v) -> out.computeIfAbsent(k, x -> new TreeSet<>()).addAll(v));
		return out;
	}

	private static void writeJson(Path file, Map<String, Set<String>> lists) {
		try {
			Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(lists) + "\n", StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static Path projectRoot() {
		Path dir = Path.of("").toAbsolutePath();
		while (dir != null && !Files.exists(dir.resolve("settings.gradle"))) {
			dir = dir.getParent();
		}
		if (dir == null) {
			throw new IllegalStateException("cannot find the project folder above " + Path.of("").toAbsolutePath());
		}
		return dir;
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}
}
