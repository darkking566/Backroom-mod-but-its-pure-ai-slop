package dev.noclip.backrooms.core.pack;

/**
 * Optional client-side entrypoint ({@code "noclip_backrooms:level_pack_client"} in {@code fabric.mod.json})
 * for separately downloadable Backrooms level pack addon mods.
 */
public interface LevelPackClient {
	void registerClient();
}
