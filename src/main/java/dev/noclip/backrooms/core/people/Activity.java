package dev.noclip.backrooms.core.people;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.BlockGetter;

/**
 * What a {@link Person} is doing with the furniture. Each has a clip of the same name in people.json
 * (tools/make_people.py); {@link Person} times what comes into and out of the hand, and the sounds.
 */
public enum Activity {
	NONE(0, null),
	/** Reaches into a locker, comes back with almond water and drinks it. */
	LOCKER(100, null),
	/** Goes through the stock at a counter, a piece of alloy in hand. */
	COUNT(0, "alloy"),
	/** Reads papers at a desk. */
	READ(0, "minecraft:paper"),
	/** Types at a computer. */
	TYPE(0, null),
	/** Puts a letter into the drop box. */
	POST(40, "minecraft:paper"),
	/** Takes a loaf from a locker and eats it. */
	EAT(100, null),
	/** Lies asleep (the pose does the lying down). */
	SLEEP(0, null),
	/** Rummages for supplies. */
	SEARCH(80, null),
	/** Puts what they found into a locker (the holder puts it in their hand). */
	STOW(40, null),
	/** Sits at a card table holding a hand of cards, drawing and playing in turn. */
	CARDS(0, null);

	/** Ticks it takes, for those that run once through; 0 for those that go on until told to stop. */
	public final int length;
	private final String held;

	Activity(int length, String held) {
		this.length = length;
		this.held = held;
	}

	/** The item in hand from the start, as an id, or null for empty hands. */
	String held() {
		return held == null ? null : held.contains(":") ? held : BackroomsMod.MOD_ID + ":" + held;
	}

	/** What one does at the thing standing at pos. */
	public static Activity at(BlockGetter level, BlockPos pos) {
		if (name(level, pos.above()).equals("old_computer")) return TYPE;
		return switch (name(level, pos)) {
			case "supply_locker" -> LOCKER;
			case "trade_counter" -> COUNT;
			case "old_computer" -> TYPE;
			case "relay_dropoff_box" -> POST;
			default -> READ;
		};
	}

	private static String name(BlockGetter level, BlockPos pos) {
		return BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getPath();
	}
}
