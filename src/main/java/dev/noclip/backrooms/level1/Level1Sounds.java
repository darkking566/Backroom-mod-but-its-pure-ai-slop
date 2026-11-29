package dev.noclip.backrooms.level1;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Level 1 sound events backed by CC0 real recordings under sounds/level1/. */
public final class Level1Sounds {
	static final SoundEvent LAMP_HUM = register("level1.lamp_hum");
	static final SoundEvent PIPE_CLANG = register("level1.pipe_clang");
	static final SoundEvent PIPE_DRIP = register("level1.pipe_drip");
	static final SoundEvent RUMBLE = register("level1.rumble");
	static final SoundEvent POWER_FAILING = register("level1.power_failing");
	static final SoundEvent POWER_OFF = register("level1.power_off");
	static final SoundEvent POWER_ON = register("level1.power_on");
	static final SoundEvent CRATE_OPEN = register("level1.crate_open");
	static final SoundEvent WALL_FLICKER = register("level1.wall_flicker");
	static final SoundEvent GENERATOR = register("level1.generator");
	static final SoundEvent DRAWER = register("level1.drawer");
	static final SoundEvent EYES = register("level1.eyes");
	static final SoundEvent CAT = register("level1.cat");
	static final SoundEvent SMILER = register("level1.smiler");
	public static final SoundEvent SMILER_BITE = register("level1.smiler_bite");
	static final SoundEvent CAR_ALARM = register("level1.car_alarm");
	static final SoundEvent VENDING = register("level1.vending");

	private Level1Sounds() {
	}

	static void register() {
		// Triggers static field initialization before registries freeze.
	}

	private static SoundEvent register(String path) {
		Identifier id = Level1.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
