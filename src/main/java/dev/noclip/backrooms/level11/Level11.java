package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.LevelExits;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Level 11, "The Endless City" (Wikidot CN, docs/5-樓層/018-Level11-無盡城市.md): a city with no end under an ordinary
 * sky, day and night; towers you can climb floor by floor, streets, canals and parks; the capital and three outposts
 * in the hub; far out, Fandom's dead city. The plan lives in {@link Level11Layout}, {@link Level11Streets} and
 * {@link Level11Floors}.
 */
public final class Level11 {
	public static final String KEY = "11";

	private Level11() {
	}

	public static Identifier id(String path) {
		return BackroomsMod.id(path);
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
		Level11Blocks.register();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level_11"), Level11ChunkGenerator.CODEC);
		BackroomsDimensions.registerSpec(KEY, Level11ChunkGenerator::new);
		LevelExits.open(KEY, Level11Travel::enter);
		Level11Camp.register();
		Level11ExitWatch.register();
		Level11Monsters.register();
		Level11StreetShift.register();
		Level11DeadCity.register();
		Level11Micro.register();
		Level11Commands.register();
	}
}
