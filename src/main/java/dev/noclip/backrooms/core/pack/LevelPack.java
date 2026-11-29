package dev.noclip.backrooms.core.pack;

import java.util.List;
import java.util.Map;

/**
 * Entrypoint interface ({@code "noclip_backrooms:level_pack"} in {@code fabric.mod.json}) for separately downloadable
 * Backrooms level pack addon mods (docs/5-樓層/README.md, "1-3. 分包下載").
 */
public interface LevelPack {
	/** Short pack identifier, e.g. {@code "pack_002"}. */
	String id();

	/** Human-readable pack name shown in {@code /backrooms packs} and missing-pack prompts. */
	String displayName();

	/** Level keys provided by this pack, e.g. {@code ["50", "51", "54"]}. */
	List<String> levels();

	/**
	 * Mapping from base dimension path ({@code "level_54"}) to block texture subfolder ({@code "level54"}) so
	 * {@code core.look.LevelAtlas} automatically stitches per-level textures for levels in this pack.
	 */
	default Map<String, String> textureFolders() {
		return Map.of();
	}

	/** Registers blocks, items, sounds, chunk generators, dynamic dimension specs, and {@code LevelExits}. */
	void register();
}
