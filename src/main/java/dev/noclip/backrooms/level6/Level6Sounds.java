package dev.noclip.backrooms.level6;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * Rich multi-variant CC0 1.0 positional soundscape &amp; interactive/micro-event audio for Level 6 ("Lights Out").
 * Each event maps to 3–5 distinct Freesound CC0 recordings in {@code sounds.json} with pitch/volume variation
 * so ambient and psychological cues never feel repetitive.
 */
final class Level6Sounds {
	static final SoundEvent TUNDRA_WIND = register("level6.tundra_wind");
	static final SoundEvent BLIZZARD_GUST = register("level6.blizzard_gust");
	static final SoundEvent TAR_DRIP = register("level6.tar_drip");
	static final SoundEvent PIPE_GROAN = register("level6.pipe_groan");
	static final SoundEvent ANECHOIC_HUM = register("level6.anechoic_hum");
	static final SoundEvent CATWALK_GROAN = register("level6.catwalk_groan");
	static final SoundEvent OCEAN_DISTANT = register("level6.ocean_distant");
	static final SoundEvent LAMP_SHATTER = register("level6.lamp_shatter");
	static final SoundEvent FALSE_BIRDCALL = register("level6.false_birdcall");
	static final SoundEvent EAR_STATIC = register("level6.ear_static");
	static final SoundEvent RADIO_GARBLE = register("level6.radio_garble");
	static final SoundEvent TAPE_WHIR = register("level6.tape_whir");
	static final SoundEvent BREATH_CLOSE = register("level6.breath_close");
	static final SoundEvent WALL_SHIFT = register("level6.wall_shift");
	static final SoundEvent ABYSS_THUMPER = register("level6.abyss_thumper");
	static final SoundEvent ABYSS_SONAR_PULSE = register("level6.abyss_sonar_pulse");
	static final SoundEvent ABYSS_MONOLITH_DRONE = register("level6.abyss_monolith_drone");
	static final SoundEvent ABYSS_GATE_OPEN = register("level6.abyss_gate_open");

	private Level6Sounds() {
	}

	static void register() {
		// Triggers static field initialization before registries freeze.
	}

	private static SoundEvent register(String path) {
		Identifier id = Level6.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
