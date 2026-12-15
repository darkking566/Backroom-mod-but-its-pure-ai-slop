package dev.noclip.backrooms.skybreak;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.LevelExits;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Skybreak ("裂雲原野"): a compact, tranquil liminal meadow beneath a brooding storm-blue cloud canopy torn open by
 * a tall backlit rift, pouring iridescent rainbow god rays onto a blinding golden patch of grass while steel power
 * pylons recede into the misty cerulean horizon.
 */
public final class Skybreak {
	public static final String MOD_ID = BackroomsMod.MOD_ID;
	public static final String KEY = "skybreak";
	public static final ResourceKey<Level> LEVEL_SKYBREAK = ResourceKey.create(Registries.DIMENSION, id("level_skybreak"));

	private Skybreak() {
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
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level_skybreak"), SkybreakChunkGenerator.CODEC);
		BackroomsDimensions.registerSpec(KEY, SkybreakChunkGenerator::new);
		SkybreakBlocks.register();
		SkybreakPhenomenonEntity.register();
		LevelExits.open(KEY, SkybreakTravel::enter);
	}
}
