package dev.noclip.backrooms.level0;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.LevelExits;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Level 0, "the Lobby". Everything for this level lives in this package; the rest of the mod only
 * calls {@link #register()} and refers to {@link #is} / {@link #open}.
 */
public final class Level0 {
	public static final String KEY = "0";
	/** Base dimension key (legacy static saves); dynamic instances use {@code level_0__<seq>}. */
	public static final ResourceKey<Level> LEVEL_0 = ResourceKey.create(Registries.DIMENSION, BackroomsMod.id("level_0"));

	private Level0() {
	}

	public static boolean is(@Nullable Level level) {
		return BackroomsDimensions.is(level, KEY);
	}

	public static boolean is(@Nullable ResourceKey<Level> dimension) {
		return BackroomsDimensions.is(dimension, KEY);
	}

	public static @Nullable ServerLevel open(MinecraftServer server) {
		return BackroomsDimensions.open(server, KEY);
	}

	public static @Nullable ServerLevel active(MinecraftServer server) {
		return BackroomsDimensions.active(server, KEY);
	}

	public static List<ServerLevel> activeLevels(MinecraftServer server) {
		return BackroomsDimensions.activeLevels(server, KEY);
	}

	public static void register() {
		ModBlocks.register();
		ModItems.register();
		ModSounds.register();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, BackroomsMod.id("level_0"), Level0ChunkGenerator.CODEC);
		BackroomsDimensions.registerSpec(KEY, Level0ChunkGenerator::new);
		Noclip.register();
		Level0Ambience.register();
		RedRoomEffects.register();
		RedRoomLoop.register();
		EdgeShift.register();
		ShadowHallucination.register();
		Level0Bacteria.register();
		PitEffects.register();
		FlashlightLight.register();
		StaircaseBreaker.register();
		FuseBoxEvents.register();
		// Temporarily withdrawn until Claude finishes prop modeling and per-floor redistribution.
		// Level0Props.register();
		StageLoop.register();
		Level0Mirror.register();
		Level0MicroEvents.register();
		Level0Broadcast.register();
		// How you arrive here through an exit from another level (see core.LevelExits).
		LevelExits.open("0", Level0Arrival::arrive);
	}
}
