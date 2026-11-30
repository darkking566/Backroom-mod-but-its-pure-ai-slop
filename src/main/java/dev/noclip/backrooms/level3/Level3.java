package dev.noclip.backrooms.level3;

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
 * Level 3, "Electrical Station" (Wikidot): brick hallways of wildly inconsistent size, thick with antiquated
 * electrical equipment that runs by itself, pipes of scalding black sludge, bars nothing can break, and halls:
 * generator rooms, boiler rooms, assembly lines, sanctums. Everything for this level lives in this package; the
 * rest of the mod only calls {@link #register()} and refers to {@link #is} / {@link #open}.
 */
public final class Level3 {
	public static final String MOD_ID = BackroomsMod.MOD_ID;
	public static final String KEY = "3";
	public static final ResourceKey<Level> LEVEL_3 = ResourceKey.create(Registries.DIMENSION, id("level_3"));

	private Level3() {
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
		Level3Blocks.register();
		Level3Sounds.register();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level_3"), Level3ChunkGenerator.CODEC);
		BackroomsDimensions.registerSpec(KEY, Level3ChunkGenerator::new);
		// How you arrive here through an exit from another level (see core.LevelExits): Level 2's doors marked "3".
		LevelExits.open("3", Level3Travel::enter);
		Level3Events.register();
		Level3Monsters.register();
		Level3Bases.register();
		Level3ExitSigns.register();
	}

	/**
	 * Whether (x, z) is inside Base Gamma, read off the blocks alone (the client has no seed): only there is the top of
	 * the level, under the bedrock, Gamma's roof instead of bedrock.
	 */
	public static boolean insideGamma(BlockGetter level, int x, int z) {
		return level.getBlockState(new BlockPos(x, GammaLayout.ROOF, z)).is(Level3Blocks.MEG_WALL);
	}
}
