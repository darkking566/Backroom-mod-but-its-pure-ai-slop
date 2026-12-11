package dev.noclip.backrooms.level10;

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
 * Level 10, "Field of Plenty" (Wikidot CN, docs/5-樓層/017-Level10-豐裕麥田.md): endless wheat under a grey sky that
 * always threatens rain, cut into plots by hedgerows and cart tracks, with lakes in the hollows and old barns, some of
 * them M.E.G.'s. Under a metre of soil, the worms. The field plan lives in {@link Level10Layout}.
 */
public final class Level10 {
	public static final String KEY = "10";

	private Level10() {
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
		Level10Blocks.register();
		Level10Items.register();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level_10"), Level10ChunkGenerator.CODEC);
		BackroomsDimensions.registerSpec(KEY, Level10ChunkGenerator::new);
		LevelExits.open(KEY, Level10Travel::enter);
		Level10Events.register();
	}
}
