package dev.noclip.backrooms.level5;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * Ambient, interactive, and paranormal sounds for Level 5 ("Terror Hotel"),
 * backed by original procedurally synthesized CC0 1.0 audio under sounds/level5/.
 */
final class Level5Sounds {
	static final SoundEvent JAZZ = register("level5.jazz");
	static final SoundEvent JAZZ_SKIP = register("level5.jazz_skip");
	static final SoundEvent PARTY = register("level5.party");
	static final SoundEvent WHISPER = register("level5.whisper");
	static final SoundEvent SCONCE_HUM = register("level5.sconce_hum");
	static final SoundEvent BOILER_RUMBLE = register("level5.boiler_rumble");
	static final SoundEvent STEAM_HISS = register("level5.steam_hiss");
	static final SoundEvent PIPE_DRIP = register("level5.pipe_drip");
	static final SoundEvent FURNACE_WHISPER = register("level5.furnace_whisper");
	static final SoundEvent MOTH_WINGS = register("level5.moth_wings");
	static final SoundEvent ELEVATOR_BELL = register("level5.elevator_bell");
	static final SoundEvent SERVICE_BELL = register("level5.service_bell");
	static final SoundEvent DOOR_SLAM = register("level5.door_slam");

	private Level5Sounds() {
	}

	static void register() {
		// Triggers static field initialization before registries freeze.
	}

	private static SoundEvent register(String path) {
		Identifier id = Level5.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
