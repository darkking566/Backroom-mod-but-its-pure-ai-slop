package dev.noclip.backrooms.level7;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * Dedicated CC0 1.0 open-source sound effects for Level 7 ("Thalassophobia"), downloaded from
 * Freesound.org and normalized by {@code tools/make_level7_audio.py} into {@code sounds/level7/*.ogg}.
 */
public final class Level7Sounds {
	public static final SoundEvent AIR_HORN = register("l7_sfx_air_horn");
	public static final SoundEvent HATCH_SHRIEK = register("l7_sfx_hatch_shriek");
	public static final SoundEvent HULL_KNOCK = register("l7_sfx_hull_knock");
	public static final SoundEvent ABYSS_CALL = register("l7_sfx_abyss_call");
	public static final SoundEvent DEEP_AMBIENT = register("l7_sfx_deep_ambient");
	public static final SoundEvent PRESSURE_RING = register("l7_sfx_pressure_ring");
	public static final SoundEvent VALVE_TURN = register("l7_sfx_valve_turn");
	public static final SoundEvent SAFE_OPEN = register("l7_sfx_safe_open");
	public static final SoundEvent THING_ROAR = register("l7_sfx_thing_roar");
	public static final SoundEvent THING_SNAP = register("l7_sfx_thing_snap");
	public static final SoundEvent PHONOGRAPH = register("l7_sfx_phonograph");
	public static final SoundEvent OCEAN_SWELL = register("l7_sfx_ocean_swell");
	public static final SoundEvent THING_WAKE = register("l7_sfx_thing_wake");
	public static final SoundEvent MIRROR_EERIE = register("l7_sfx_mirror_eerie");
	public static final SoundEvent MIRROR_SHATTER = register("l7_sfx_mirror_shatter");

	private Level7Sounds() {
	}

	public static void register() {
		// Triggers static field initialization before registries freeze.
	}

	private static SoundEvent register(String path) {
		Identifier id = Level7.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
