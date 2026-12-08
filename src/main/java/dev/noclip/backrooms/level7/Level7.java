package dev.noclip.backrooms.level7;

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
 * Level 7, "Thalassophobia" (Wikidot + Fandom, docs/5-樓層/014-Level7-深海恐懼症.md): an endless still sea under a
 * fog of bone dust, entered from an entrance house fixed sideways on a concrete ceiling 5 blocks above the water.
 * Height bands and the B02 skeleton terrain live in {@link Level7Layout}.
 */
public final class Level7 {
	public static final String MOD_ID = BackroomsMod.MOD_ID;
	public static final String KEY = "7";
	public static final ResourceKey<Level> LEVEL_7 = ResourceKey.create(Registries.DIMENSION, id("level_7"));

	private Level7() {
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
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level_7"), Level7ChunkGenerator.CODEC);
		BackroomsDimensions.registerSpec(KEY, Level7ChunkGenerator::new);
		Level7Blocks.register();
		Level7Items.register();
		Level7Sounds.register();
		Level7Rafts.register();
		Level7MirrorReflection.register();
		Level7Events.register();
		Level7Exits.register();
		Level7Thing.register();
		Level7Tiny.register();
		Level7Ship.register();
		Level7Places.register();
		LevelExits.open(KEY, Level7Travel::enter);
	}
}
