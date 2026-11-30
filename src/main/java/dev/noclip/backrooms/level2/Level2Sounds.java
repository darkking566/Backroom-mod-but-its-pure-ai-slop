package dev.noclip.backrooms.level2;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Level 2's sounds, backed by CC0 real recordings under sounds/level2/. */
final class Level2Sounds {
	static final SoundEvent MACHINE = register("level2.machine");
	static final SoundEvent STEAM = register("level2.steam");
	static final SoundEvent STEAM_BLAST = register("level2.steam_blast");
	static final SoundEvent GAS_LEAK = register("level2.gas_leak");
	static final SoundEvent DRIP = register("level2.drip");
	static final SoundEvent PIPE_KNOCK = register("level2.pipe_knock");
	static final SoundEvent CIRCUIT_DOWN = register("level2.circuit_down");
	static final SoundEvent LOCKED = register("level2.locked");
	static final SoundEvent WINDOW = register("level2.window");
	static final SoundEvent WINDOW_GRAB = register("level2.window_grab");
	static final SoundEvent HUM = register("level2.hum");
	static final SoundEvent VALVE_TURN = register("level2.valve_turn");
	static final SoundEvent BOILER_IGNITE = register("level2.boiler_ignite");
	static final SoundEvent BOILER_STEP = register("level2.boiler_step");
	static final SoundEvent BOILER_ROAR = register("level2.boiler_roar");
	static final SoundEvent BOILER_DOOR = register("level2.boiler_door");
	static final SoundEvent TERMINAL = register("level2.terminal");
	static final SoundEvent PAPER = register("level2.paper");
	static final SoundEvent CRATE_OPEN = register("level2.crate_open");
	static final SoundEvent METAL_LATCH = register("level2.metal_latch");
	static final SoundEvent SCRAP_RUMMAGE = register("level2.scrap_rummage");
	static final SoundEvent ELECTRIC_SHOCK = register("level2.electric_shock");
	static final SoundEvent DRUM_FILL = register("level2.drum_fill");
	static final SoundEvent ROPE_PULL = register("level2.rope_pull");
	static final SoundEvent SPATIAL_LOOP = register("level2.spatial_loop");
	static final SoundEvent KONAMI_CHIME = register("level2.konami_chime");
	static final SoundEvent RESTROOM_EXIT = register("level2.restroom_exit");

	private Level2Sounds() {
	}

	static void register() {
		// Triggers static field initialization before registries freeze.
	}

	private static SoundEvent register(String path) {
		Identifier id = Level2.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
