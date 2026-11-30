package dev.noclip.backrooms.level0;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds {
	static final SoundEvent FLUORESCENT_HUM = register("ambient.fluorescent_hum");
	static final SoundEvent WALL_SCRATCH = register("ambient.wall_scratch");
	static final SoundEvent DISTANT_WHISPER = register("ambient.distant_whisper");
	public static final SoundEvent MANILA_PIANO = register("ambient.manila_piano");
	static final SoundEvent INTERCOM_CHIME = register("ambient.intercom_chime");
	static final SoundEvent INTERCOM_STATIC = register("ambient.intercom_static");
	static final SoundEvent INTERCOM_EERIE = register("ambient.intercom_eerie");
	public static final SoundEvent NOCLIP_FALL_THUD = register("ambient.noclip_fall_thud");

	private ModSounds() {
	}

	static void register() {
		// Triggers static field initialization before registries freeze.
	}

	private static SoundEvent register(String path) {
		Identifier id = BackroomsMod.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
