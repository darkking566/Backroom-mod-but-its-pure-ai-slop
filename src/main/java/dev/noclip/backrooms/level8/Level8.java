package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.gravity.GravityZones;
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
 * Level 8, "Cave System" (Wikidot + Fandom, docs/5-樓層/015-Level8-洞穴系統.md): natural caves running down a
 * 384-high cylinder, entered by surfacing in the pool at the start of the M.E.G.'s Ninth Avenue. Height bands and the
 * B02 skeleton live in {@link Level8Layout}. Level 6's deep rift and Level 7's seamount crevice already lead to "8".
 */
public final class Level8 {
	public static final String KEY = "8";
	public static final ResourceKey<Level> LEVEL_8 = ResourceKey.create(Registries.DIMENSION, id("level_8"));

	private Level8() {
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
		Level8Sounds.register();
		Level8Blocks.register();
		Level8Items.register();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level_8"), Level8ChunkGenerator.CODEC);
		BackroomsDimensions.registerSpec(KEY, Level8ChunkGenerator::new);
		Level8Exits.register();
		Level8Shuffle.register();
		Level8Events.register();
		Level8Entropy.register();
		Level8Camp.register();
		Level8Upkeep.register();
		Level8Hammotz.register();
		Level8Bonfire.register();
		Level8Floods.register();
		Level8Relics.register();
		Level8Temple.register();
		Level8Danger.register();
		Level8Spiders.register();
		Level8Woodland.register();
		Level8Movile.register();
		Level8StreamLife.register();
		Level8Ancient.register();
		Level8Wanderers.register();
		Level8Ways.register();
		Level8Happenings.register();
		Level8ScatteredEvents.register();
		Level8DetailEvents.register();
		GravityZones.registerField(KEY, Level8Caves::zone, level -> Level8ChunkGenerator.planSeed(level.getChunkSource().randomState()));
		LevelExits.open(KEY, Level8Travel::enter);
	}
}
