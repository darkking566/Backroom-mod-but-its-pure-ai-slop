package dev.noclip.backrooms.level10;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Level 10's own sounds (tools/make_level10_audio.py, synthesized): the wind in the wheat, a far tractor, a far dog. */
public final class Level10Sounds {
	public static final SoundEvent WIND = register("l10_wind");
	public static final SoundEvent TRACTOR = register("l10_tractor");
	public static final SoundEvent BARK = register("l10_bark");

	private Level10Sounds() {
	}

	static void register() {
		// loads the fields before the registries freeze
	}

	private static SoundEvent register(String path) {
		Identifier id = Level10.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
