package dev.noclip.backrooms.level6;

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
 * Level 6, "Lights Out" (Wikidot + Fandom dual-wiki integration, docs/5-樓層/012-Level6-熄燈.md):
 * a 3-tier vertical psychological horror level comprising:
 * <ul>
 *   <li>Upper tier (y=68..116): frigid dim barren tundra with jagged boulders, frozen almond-water lakes, and monolith.</li>
 *   <li>Middle tier (y=36..64): beneath-the-tundra tar pipe corridors &amp; anechoic silent narrow halls (entry tier).</li>
 *   <li>Lower tier (y=6..34): abyssal mold caverns, rickety metal catwalks, and the bright ocean-sound Level 7 exit.</li>
 * </ul>
 */
public final class Level6 {
	public static final String MOD_ID = BackroomsMod.MOD_ID;
	public static final String KEY = "6";
	public static final ResourceKey<Level> LEVEL_6 = ResourceKey.create(Registries.DIMENSION, id("level_6"));

	private Level6() {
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
		Level6Blocks.register();
		Level6Entities.register();
		Level6Sounds.register();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level_6"), Level6ChunkGenerator.CODEC);
		BackroomsDimensions.registerSpec(KEY, Level6ChunkGenerator::new);
		LevelExits.open(KEY, Level6Travel::enter);
		Level6Events.register();
		Level6MicroEvents.register();
		Level6AbyssEvents.register();
	}
}
