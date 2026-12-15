package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.LevelExits;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.resources.ResourceKey;
import org.jspecify.annotations.Nullable;

/**
 * Level 9, "Darkened Suburbs" (Wikidot + Fandom, docs/5-樓層/016-Level9-黑暗郊區.md): an endless suburb stuck at
 * midnight, main streets under sodium lamps, rows of boarded-up houses, strange houses further back and the nightwood
 * forest beyond. The street network and its bands live in {@link Level9Layout}. Level 7's ring door and Level 8's road
 * end and cold-pool crack already lead to "9".
 */
public final class Level9 {
	public static final String KEY = "9";

	private Level9() {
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
		Level9Sounds.register();
		Level9Blocks.register();
		Level9Items.register();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level_9"), Level9ChunkGenerator.CODEC);
		BackroomsDimensions.registerSpec(KEY, Level9ChunkGenerator::new);
		Level9Events.register();
		// The houses' multi-block furniture: each part learns its master from the house plan (Level9Houses).
		dev.noclip.backrooms.props.PropParts.linkOnLoad(Level9::is, (level, pos) -> {
			long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
			int[] m = Level9Houses.master(seed, Level9ChunkGenerator.column(seed, pos.getX(), pos.getZ()), pos.getY());
			return m == null ? null : new net.minecraft.core.BlockPos(m[0], m[1], m[2]);
		});
		LevelExits.open(KEY, Level9Travel::enter);
	}
}
