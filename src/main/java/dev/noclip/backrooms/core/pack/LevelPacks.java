package dev.noclip.backrooms.core.pack;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.noclip.backrooms.core.LevelExits;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Discovers, loads, and reports downloadable Backrooms level packs (docs/5-樓層/README.md, "1-3. 分包下載").
 * Supports both all-in-one dev builds and split Core + Level Pack Fabric addon jars.
 */
public final class LevelPacks {
	private static final Logger LOGGER = LoggerFactory.getLogger("noclip_backrooms/LevelPacks");
	public static final String ENTRYPOINT = "noclip_backrooms:level_pack";
	public static final String CLIENT_ENTRYPOINT = "noclip_backrooms:level_pack_client";
	public static final String CUSTOM_KEY = "noclip_backrooms_pack";
	public static final String CATALOG_RESOURCE = "/assets/noclip_backrooms/level_packs.json";

	public record PackInfo(
			String id,
			String modId,
			String name,
			String range,
			List<String> levels,
			Map<String, String> textureFolders,
			boolean installed) {
	}

	private static final Map<String, PackInfo> PACKS = new LinkedHashMap<>();
	private static final Map<String, String> LEVEL_TO_PACK = new LinkedHashMap<>();

	private LevelPacks() {
	}

	public static void register() {
		PACKS.clear();
		LEVEL_TO_PACK.clear();
		loadCatalog();
		loadExternalEntrypoints();
		discoverAssetPackMods();
		registerCommands();
	}

	/** All known packs (both installed and cataloged downloadable tiers). */
	public static List<PackInfo> all() {
		return List.copyOf(PACKS.values());
	}

	/** All packs that are currently installed (either bundled or loaded as external Fabric addon jars). */
	public static List<PackInfo> installed() {
		return PACKS.values().stream().filter(PackInfo::installed).toList();
	}

	/** Returns the display name of the pack expected to provide {@code levelKey}, or {@code null} if unknown. */
	public static @Nullable String packNameForLevel(String levelKey) {
		String packId = LEVEL_TO_PACK.get(levelKey);
		if (packId != null) {
			PackInfo info = PACKS.get(packId);
			if (info != null) return info.name();
		}
		Integer numeric = parseMainLevelNumber(levelKey);
		if (numeric != null && numeric >= 0) {
			for (PackInfo info : PACKS.values()) {
				if (inRange(numeric, info.range())) return info.name();
			}
		}
		return null;
	}

	/** All texture folder mappings declared across installed packs and the catalog. */
	public static Map<String, String> allTextureFolders() {
		Map<String, String> out = new LinkedHashMap<>();
		for (PackInfo info : PACKS.values()) {
			out.putAll(info.textureFolders());
		}
		return out;
	}

	/** Parses the leading non-negative main level integer from keys like {@code "54"} or {@code "37.1"}. */
	public static @Nullable Integer parseMainLevelNumber(String levelKey) {
		if (levelKey == null || levelKey.isEmpty()) return null;
		String main = levelKey;
		int dot = main.indexOf('.');
		if (dot >= 0) main = main.substring(0, dot);
		try {
			return Integer.parseInt(main);
		} catch (NumberFormatException ignored) {
			return null;
		}
	}

	public static boolean inRange(int levelNumber, String range) {
		if (range == null || range.isEmpty()) return false;
		int dash = range.indexOf('-');
		if (dash <= 0 || dash >= range.length() - 1) return false;
		try {
			int min = Integer.parseInt(range.substring(0, dash));
			int max = Integer.parseInt(range.substring(dash + 1));
			return levelNumber >= min && levelNumber <= max;
		} catch (NumberFormatException ignored) {
			return false;
		}
	}

	/** Parses pack catalog JSON (public for unit tests). */
	public static List<PackInfo> parseCatalog(JsonObject root) {
		List<PackInfo> out = new ArrayList<>();
		JsonArray packs = root.getAsJsonArray("packs");
		if (packs == null) return out;
		for (JsonElement elem : packs) {
			JsonObject obj = elem.getAsJsonObject();
			String id = obj.get("id").getAsString();
			String modId = obj.has("modId") ? obj.get("modId").getAsString() : "noclip_backrooms_" + id;
			String name = obj.has("name") ? obj.get("name").getAsString() : id;
			String range = obj.has("range") ? obj.get("range").getAsString() : "";
			List<String> levels = new ArrayList<>();
			if (obj.has("levels")) {
				for (JsonElement l : obj.getAsJsonArray("levels")) levels.add(l.getAsString());
			}
			Map<String, String> folders = new LinkedHashMap<>();
			if (obj.has("textureFolders")) {
				for (var e : obj.getAsJsonObject("textureFolders").entrySet()) {
					folders.put(e.getKey(), e.getValue().getAsString());
				}
			}
			boolean modPresent = FabricLoader.getInstance().isModLoaded(modId);
			boolean anyBundledOpen = levels.stream().anyMatch(LevelExits::isOpen);
			out.add(new PackInfo(id, modId, name, range, List.copyOf(levels), Map.copyOf(folders), modPresent || anyBundledOpen));
		}
		return out;
	}

	private static void loadCatalog() {
		try (InputStream in = LevelPacks.class.getResourceAsStream(CATALOG_RESOURCE)) {
			if (in == null) {
				LOGGER.warn("Level pack catalog {} not found", CATALOG_RESOURCE);
				return;
			}
			JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			for (PackInfo info : parseCatalog(root)) {
				PACKS.put(info.id(), info);
				for (String lvl : info.levels()) LEVEL_TO_PACK.put(lvl, info.id());
			}
		} catch (Exception e) {
			LOGGER.error("Failed to read level pack catalog {}", CATALOG_RESOURCE, e);
		}
	}

	private static void loadExternalEntrypoints() {
		List<LevelPack> entrypoints = FabricLoader.getInstance().getEntrypoints(ENTRYPOINT, LevelPack.class);
		for (LevelPack pack : entrypoints) {
			try {
				pack.register();
				PackInfo info = new PackInfo(
						pack.id(),
						"noclip_backrooms_" + pack.id(),
						pack.displayName(),
						"",
						List.copyOf(pack.levels()),
						Map.copyOf(pack.textureFolders()),
						true);
				PACKS.put(info.id(), info);
				for (String lvl : info.levels()) LEVEL_TO_PACK.put(lvl, info.id());
				LOGGER.info("Loaded external Backrooms level pack '{}' ({} levels)", pack.id(), pack.levels().size());
			} catch (Exception e) {
				LOGGER.error("Failed to initialize Backrooms level pack '{}'", pack.id(), e);
			}
		}
	}

	private static void discoverAssetPackMods() {
		for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
			CustomValue custom = mod.getMetadata().getCustomValue(CUSTOM_KEY);
			if (custom == null || custom.getType() != CustomValue.CvType.OBJECT) continue;
			CustomValue.CvObject obj = custom.getAsObject();
			String id = obj.containsKey("id") ? obj.get("id").getAsString() : mod.getMetadata().getId();
			String name = obj.containsKey("name") ? obj.get("name").getAsString() : mod.getMetadata().getName();
			String range = obj.containsKey("range") ? obj.get("range").getAsString() : "";
			List<String> levels = new ArrayList<>();
			if (obj.containsKey("levels") && obj.get("levels").getType() == CustomValue.CvType.ARRAY) {
				for (CustomValue v : obj.get("levels").getAsArray()) levels.add(v.getAsString());
			}
			PackInfo existing = PACKS.get(id);
			Map<String, String> folders = existing == null ? Map.of() : existing.textureFolders();
			PackInfo info = new PackInfo(id, mod.getMetadata().getId(), name, range, List.copyOf(levels), folders, true);
			PACKS.put(id, info);
			for (String lvl : levels) LEVEL_TO_PACK.put(lvl, id);
			LOGGER.info("Detected Backrooms asset pack mod '{}' ({})", mod.getMetadata().getId(), name);
		}
	}

	private static void registerCommands() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("backrooms")
						.then(Commands.literal("packs").executes(ctx -> {
							ctx.getSource().sendSuccess(() -> Component.literal("Backrooms Level Packs:").withStyle(ChatFormatting.GOLD), false);
							for (PackInfo info : PACKS.values()) {
								String status = info.installed() ? "[INSTALLED]" : "[NOT INSTALLED]";
								ChatFormatting color = info.installed() ? ChatFormatting.GREEN : ChatFormatting.GRAY;
								ctx.getSource().sendSuccess(() -> Component.literal(
										"  " + status + " " + info.id() + " — " + info.name()
												+ " (levels: " + (info.levels().isEmpty() ? info.range() : String.join(", ", info.levels())) + ")")
										.withStyle(color), false);
							}
							return PACKS.size();
						}))));
	}
}
