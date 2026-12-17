package dev.noclip.backrooms.level12;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.LevelExits;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Level 12, "Matrix" (Wikidot CN, docs/5-樓層/019-Level12-矩陣.md): a small, bright, white-painted room with a table, a
 * chair and a locked door; one of its corners opens onto an endless white with old furniture, worse the further out.
 * The room and the white are planned in {@link Level12ChunkGenerator}.
 */
public final class Level12 {
	public static final String KEY = "12";

	private Level12() {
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
		Level12Blocks.register();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, BackroomsMod.id("level_12"), Level12ChunkGenerator.CODEC);
		BackroomsDimensions.registerSpec(KEY, Level12ChunkGenerator::new);
		LevelExits.open(KEY, Level12Travel::enter);
		Level12Escape.register();
		Level12Events.register();
		Level12Haze.register();
		Level12Clues.register();
	}
}
