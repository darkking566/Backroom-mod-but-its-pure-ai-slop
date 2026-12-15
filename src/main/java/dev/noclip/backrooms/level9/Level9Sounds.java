package dev.noclip.backrooms.level9;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** Level 9 CC0 soundscape & ambient micro-event sound events (Phase 4.1). */
public final class Level9Sounds {
	public static final SoundEvent FOREST_CALL = create("level9.forest_call");
	public static final SoundEvent TV_STATIC = create("level9.tv_static");
	public static final SoundEvent SODIUM_HUM = create("level9.sodium_hum");
	public static final SoundEvent LAMP_SNAP_OFF = create("level9.lamp_snap_off");
	public static final SoundEvent SUBURB_WIND = create("level9.suburb_wind");
	public static final SoundEvent HOUSE_CREAK = create("level9.house_creak");
	public static final SoundEvent DAWN_PARTY_MUFFLED = create("level9.dawn_party_muffled");

	private Level9Sounds() {
	}

	private static SoundEvent create(String path) {
		return SoundEvent.createVariableRangeEvent(Level9.id(path));
	}

	static void register() {
		registerOne("level9.forest_call", FOREST_CALL);
		registerOne("level9.tv_static", TV_STATIC);
		registerOne("level9.sodium_hum", SODIUM_HUM);
		registerOne("level9.lamp_snap_off", LAMP_SNAP_OFF);
		registerOne("level9.suburb_wind", SUBURB_WIND);
		registerOne("level9.house_creak", HOUSE_CREAK);
		registerOne("level9.dawn_party_muffled", DAWN_PARTY_MUFFLED);
	}

	private static void registerOne(String path, SoundEvent sound) {
		Registry.register(BuiltInRegistries.SOUND_EVENT, Level9.id(path), sound);
	}
}
