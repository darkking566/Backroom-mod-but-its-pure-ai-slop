package dev.noclip.backrooms.level8;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * Level 8 custom CC0 subterranean cave soundscape events (Phase 4).
 * All event IDs start with {@code l8_} per Level 8 registration rules.
 */
public final class Level8Sounds {
	public static final SoundEvent AMBIENT_UPPER = register("l8_ambient_upper");
	public static final SoundEvent AMBIENT_COLD = register("l8_ambient_cold");
	public static final SoundEvent AMBIENT_DEEP = register("l8_ambient_deep");
	public static final SoundEvent CAVE_ECHO_SCREAM = register("l8_cave_echo_scream");
	public static final SoundEvent SNAKE_RUMBLE = register("l8_snake_rumble");
	public static final SoundEvent GIANT_FOOTSTEP = register("l8_giant_footstep");
	public static final SoundEvent FLOOD_WARNING = register("l8_flood_warning");
	public static final SoundEvent SULFUR_HISS = register("l8_sulfur_hiss");
	public static final SoundEvent CHIME_RESONANCE = register("l8_chime_resonance");
	public static final SoundEvent PLANK_SNAP = register("l8_plank_snap");
	public static final SoundEvent WAYMARK_REPAINT = register("l8_waymark_repaint");

	private Level8Sounds() {
	}

	public static void register() {
		// loads the fields above
	}

	private static SoundEvent register(String name) {
		Identifier id = Level8.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
