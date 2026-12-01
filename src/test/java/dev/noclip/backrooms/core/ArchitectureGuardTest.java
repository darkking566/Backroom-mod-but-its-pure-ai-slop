package dev.noclip.backrooms.core;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Architectural ratchet guards (see docs/README.md "工程規範" & CLAUDE.md).
 * <p>
 * Existing legacy debt is frozen in the baseline sets below so we never block ongoing work, while every new violation
 * fails {@code gradlew build} immediately. Paying down an entry in a baseline is always allowed; adding new entries is not.
 */
class ArchitectureGuardTest {
	private static final List<Path> CODE_ROOTS = List.of(
			Path.of("src/main/java"),
			Path.of("src/client/java"));
	private static final Path MAIN_ROOT = Path.of("src/main/java");

	private static final Pattern LEVEL_IMPORT = Pattern.compile(
			"^\\s*import\\s+(?:static\\s+)?dev\\.noclip\\.backrooms\\.(level[0-9a-zA-Z_]*)\\.[^;]+;",
			Pattern.MULTILINE);
	private static final Pattern LEVEL_PKG_PATH = Pattern.compile("/backrooms/(level[0-9a-zA-Z_]*)/");
	private static final Pattern STATIC_LEVEL_LOOKUP = Pattern.compile("getLevel\\s*\\(\\s*Level[0-9pA-Za-z_]*\\.LEVEL_");
	private static final Pattern LIFECYCLE_GUARD = Pattern.compile(
			"ServerState\\.track|ServerState\\.onReset|SERVER_STARTED|SERVER_STARTING|SERVER_STOPPED|SERVER_STOPPING");
	private static final Pattern RUNTIME_STATIC_COLLECTION = Pattern.compile(
			"static\\s+(?:final\\s+)?(?:Map|HashMap|ConcurrentHashMap|LinkedHashMap|Set|HashSet|Deque|ArrayDeque)"
					+ "<[^>]*(?:UUID|BlockPos|ServerPlayer)[^>]*>\\s+\\w+\\s*=\\s*"
					+ "(?:new\\s+|Collections\\.synchronized|ConcurrentHashMap\\.newKeySet)");

	/** Frozen legacy core -> level* imports. Pay down over time; never add new ones. */
	private static final Set<String> ALLOWED_CORE_TO_LEVEL = Set.of(
			"src/client/java/dev/noclip/backrooms/core/look/FlashlightHud.java -> level0",
			"src/client/java/dev/noclip/backrooms/core/look/ItemTooltips.java -> level0",
			"src/client/java/dev/noclip/backrooms/core/look/Look.java -> level0",
			"src/main/java/dev/noclip/backrooms/core/anchor/AnchorCores.java -> level0p1",
			"src/main/java/dev/noclip/backrooms/core/anchor/AnchorCores.java -> level1",
			"src/main/java/dev/noclip/backrooms/core/anchor/AnchorCores.java -> level2",
			"src/main/java/dev/noclip/backrooms/core/field/Evidence.java -> level0",
			"src/main/java/dev/noclip/backrooms/core/field/Evidence.java -> level0p1",
			"src/main/java/dev/noclip/backrooms/core/field/Evidence.java -> level1",
			"src/main/java/dev/noclip/backrooms/core/field/Evidence.java -> level2",
			"src/main/java/dev/noclip/backrooms/core/field/Evidence.java -> level4",
			"src/main/java/dev/noclip/backrooms/core/floors/FloorDifficulty.java -> level0",
			"src/main/java/dev/noclip/backrooms/core/story/FirstTrip.java -> level0",
			"src/main/java/dev/noclip/backrooms/core/story/Wanderer.java -> level0",
			"src/main/java/dev/noclip/backrooms/core/story/Whispers.java -> level0",
			"src/main/java/dev/noclip/backrooms/core/trip/Relics.java -> level0");

	/** Frozen legacy levelA -> levelB imports. Shared items/blocks belong in core/ or items/. */
	private static final Set<String> ALLOWED_CROSS_LEVEL = Set.of(
			"src/main/java/dev/noclip/backrooms/level0/AnomalyExitPlan.java -> level1",
			"src/main/java/dev/noclip/backrooms/level0/FuseBoxEvents.java -> level1",
			"src/main/java/dev/noclip/backrooms/level0/Level0ChunkGenerator.java -> level1",
			"src/main/java/dev/noclip/backrooms/level0/Level0MicroEvents.java -> level1",
			"src/main/java/dev/noclip/backrooms/level0/ManilaCabinetBlock.java -> level1",
			"src/main/java/dev/noclip/backrooms/level0/PitfallsPlan.java -> level1",
			"src/main/java/dev/noclip/backrooms/level0/StaircaseBreaker.java -> level1",
			"src/main/java/dev/noclip/backrooms/level0/StaircasePlan.java -> level1",
			"src/main/java/dev/noclip/backrooms/level0/ZonePoiPlan.java -> level1",
			"src/main/java/dev/noclip/backrooms/level0p1/ZenithChunkGenerator.java -> level1",
			"src/main/java/dev/noclip/backrooms/level0p1/ZenithEntrance.java -> level0",
			"src/main/java/dev/noclip/backrooms/level1/FlickeringWallBlock.java -> level0",
			"src/main/java/dev/noclip/backrooms/level1/FlickeringWalls.java -> level0",
			"src/main/java/dev/noclip/backrooms/level1/Level1DoorBlock.java -> level0",
			"src/main/java/dev/noclip/backrooms/level2/Level2BoilerEvents.java -> level1",
			"src/main/java/dev/noclip/backrooms/level2/Level2ChunkGenerator.java -> level0p1",
			"src/main/java/dev/noclip/backrooms/level2/Level2ChunkGenerator.java -> level1",
			"src/main/java/dev/noclip/backrooms/level2/Level2ChunkGenerator.java -> level3",
			"src/main/java/dev/noclip/backrooms/level2/Level2PoiEvents.java -> level0",
			"src/main/java/dev/noclip/backrooms/level2/Level2PoiEvents.java -> level1",
			"src/main/java/dev/noclip/backrooms/level4/Level4AtriumZero.java -> level1",
			"src/main/java/dev/noclip/backrooms/level4/Level4AtriumZeroEvents.java -> level1",
			"src/main/java/dev/noclip/backrooms/level4/Level4Bases.java -> level1",
			"src/main/java/dev/noclip/backrooms/level4/Level4ChunkGenerator.java -> level0p1",
			"src/main/java/dev/noclip/backrooms/level4/Level4ChunkGenerator.java -> level1",
			"src/main/java/dev/noclip/backrooms/level4/Level4ChunkGenerator.java -> level2",
			"src/main/java/dev/noclip/backrooms/level4/Level4PoiEvents.java -> level0p1",
			"src/main/java/dev/noclip/backrooms/level4/Level4PoiEvents.java -> level1",
			"src/main/java/dev/noclip/backrooms/level4/Level4Props.java -> level1",
			"src/main/java/dev/noclip/backrooms/level4/Level4Wanderers.java -> level1",
			"src/main/java/dev/noclip/backrooms/level4/Level4WaterSourceBlock.java -> level1",
			"src/main/java/dev/noclip/backrooms/level5/Level5Blocks.java -> level1",
			"src/main/java/dev/noclip/backrooms/level5/Level5ChunkGenerator.java -> level3",
			"src/main/java/dev/noclip/backrooms/level5/Level5ChunkGenerator.java -> level4",
			"src/main/java/dev/noclip/backrooms/level5/Level5Factions.java -> level1",
			"src/main/java/dev/noclip/backrooms/level5/Level5MicroEvents.java -> level1",
			"src/main/java/dev/noclip/backrooms/level5/Level5PoiEvents.java -> level1");

	/** Frozen files still pending ServerState.track(...) adoption. */
	private static final Set<String> ALLOWED_UNTRACKED_STATE = Set.of(
			"src/main/java/dev/noclip/backrooms/level0/Level0Ambience.java");

	@Test
	void noHardcodedStaticLevelLookups() throws IOException {
		List<String> bad = new ArrayList<>();
		for (Path file : javaFiles(CODE_ROOTS)) {
			String text = read(file);
			if (STATIC_LEVEL_LOOKUP.matcher(text).find()) {
				bad.add(rel(file));
			}
		}
		assertTrue(bad.isEmpty(),
				"禁止寫死 server.getLevel(LevelN.LEVEL_N)，請改用 LevelN.open/active 或 BackroomsDimensions: " + bad);
	}

	@Test
	void noNewCoreToLevelDependencies() throws IOException {
		Set<String> violations = new TreeSet<>();
		for (Path file : javaFiles(CODE_ROOTS)) {
			String path = rel(file);
			if (!path.contains("/backrooms/core/")) continue;
			Matcher m = LEVEL_IMPORT.matcher(read(file));
			while (m.find()) {
				String edge = path + " -> " + m.group(1);
				if (!ALLOWED_CORE_TO_LEVEL.contains(edge)) {
					violations.add(edge);
				}
			}
		}
		assertTrue(violations.isEmpty(),
				"core/ 禁止新增對具體樓層的依賴（請改用 BackroomsDimensions、介面或註冊表反轉依賴）: " + violations);
	}

	@Test
	void noNewCrossLevelDependencies() throws IOException {
		Set<String> violations = new TreeSet<>();
		for (Path file : javaFiles(CODE_ROOTS)) {
			String path = rel(file);
			Matcher pkg = LEVEL_PKG_PATH.matcher(path);
			if (!pkg.find()) continue;
			String srcLevel = pkg.group(1);
			Matcher m = LEVEL_IMPORT.matcher(read(file));
			while (m.find()) {
				String dstLevel = m.group(1);
				if (!srcLevel.equals(dstLevel)) {
					String edge = path + " -> " + dstLevel;
					if (!ALLOWED_CROSS_LEVEL.contains(edge)) {
						violations.add(edge);
					}
				}
			}
		}
		assertTrue(violations.isEmpty(),
				"樓層間禁止新增直接 import（跨層共用的物品、方塊或機制請抽進 core/ 或 items/）: " + violations);
	}

	@Test
	void noNewUntrackedRuntimeStaticState() throws IOException {
		Set<String> violations = new TreeSet<>();
		for (Path file : javaFiles(List.of(MAIN_ROOT))) {
			String path = rel(file);
			if (ALLOWED_UNTRACKED_STATE.contains(path)) continue;
			String text = read(file);
			if (LIFECYCLE_GUARD.matcher(text).find()) continue;
			if (RUNTIME_STATIC_COLLECTION.matcher(text).find()) {
				violations.add(path);
			}
		}
		assertTrue(violations.isEmpty(),
				"伺服器執行期靜態集合（含 UUID/BlockPos/ServerPlayer）請用 ServerState.track(...) 包裝，避免切存檔殘留或洩漏: "
						+ violations);
	}

	private static List<Path> javaFiles(List<Path> roots) throws IOException {
		List<Path> out = new ArrayList<>();
		for (Path root : roots) {
			if (!Files.isDirectory(root)) continue;
			try (Stream<Path> walk = Files.walk(root)) {
				walk.filter(p -> p.toString().endsWith(".java")).forEach(out::add);
			}
		}
		return out;
	}

	private static String rel(Path path) {
		return path.toString().replace('\\', '/');
	}

	private static String read(Path path) {
		try {
			return Files.readString(path, StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
