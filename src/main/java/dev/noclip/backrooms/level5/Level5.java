package dev.noclip.backrooms.level5;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.LevelExits;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Level 5, "Terror Hotel" (Backrooms Chinese Wiki): an unnaturally spotless 1920s-1930s luxury hotel
 * (Main Hall corridors, Column Lobbies, Lift Lobbies, Guest Rooms, and the Beverly Room ballroom)
 * paired with a cramped, scalding, grimy industrial Boiler Room wing underneath/behind it.
 */
public final class Level5 {
	public static final String MOD_ID = BackroomsMod.MOD_ID;
	public static final String KEY = "5";
	public static final ResourceKey<Level> LEVEL_5 = ResourceKey.create(Registries.DIMENSION, id("level_5"));

	private Level5() {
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

	/**
	 * Whether (x, z) lies inside the Boiler Room wing, read from the hidden marker layer directly under
	 * the top bedrock so both server logic and client Look mood switching work without syncing seeds.
	 */
	public static boolean inBoilerRoom(BlockGetter level, int x, int z) {
		return level.getBlockState(new BlockPos(x, Level5ChunkGenerator.ZONE_MARKER_Y, z))
				.is(Level5Blocks.BOILER_CEILING_SLAB);
	}

	public static void register() {
		Level5Blocks.register();
		Level5Items.register();
		Level5Sounds.register();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level_5"), Level5ChunkGenerator.CODEC);
		BackroomsDimensions.registerSpec(KEY, Level5ChunkGenerator::new);
		LevelExits.open(KEY, Level5Travel::enter);
		Level5Elevator.register();
		Level5Events.register();
		Level5PoiEvents.register();
		Level5Factions.register();
		Level5Monsters.register();
		Level5MicroEvents.register();
		Level5ExitSigns.register();
		Level5Atrium382Events.register();
	}
}
