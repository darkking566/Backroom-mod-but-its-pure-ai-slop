package dev.noclip.backrooms.level13;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.LevelExits;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Level 13, "The Boiling Frogs" (Wikidot CN, docs/5-樓層/019b-Level13-溫水煮青蛙.md):
 * an endless 290-story 20th-century apartment tower represented across three 16-story walkable bands.
 */
public final class Level13 {
	public static final String KEY = "13";

	private Level13() {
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
		Level13Blocks.register();
		Level13Items.register();
		Level13Apathy.register();
		Level13Elevator.register();
		Level13Exits.register();
		Level13Residents.register();
		Level13Events.register();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, BackroomsMod.id("level_13"), Level13ChunkGenerator.CODEC);
		BackroomsDimensions.registerSpec(KEY, Level13ChunkGenerator::new);
		LevelExits.open(KEY, Level13Travel::enter);
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("backrooms")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("l13scene")
								.then(Commands.argument("id", StringArgumentType.word())
										.executes(ctx -> {
											ServerPlayer player = ctx.getSource().getPlayerOrException();
											String id = StringArgumentType.getString(ctx, "id");
											Level13Scenes.Scene scene = Level13Scenes.byId(id);
											if (scene == null) {
												ctx.getSource().sendFailure(Component.literal("Unknown Level 13 scene: " + id));
												return 0;
											}
											ServerLevel target = open(ctx.getSource().getServer());
											if (target == null) return 0;
											player.stopRiding();
											player.teleportTo(target, scene.camX(), scene.camY(), scene.camZ(),
													Set.of(), scene.yaw(), scene.pitch(), true);
											return 1;
										})))
						.then(Commands.literal("l13bntg")
								.executes(ctx -> {
									ServerPlayer player = ctx.getSource().getPlayerOrException();
									ServerLevel target = open(ctx.getSource().getServer());
									if (target == null) return 0;
									player.stopRiding();
									player.teleportTo(target, 25.5, Level13Outpost.Y_283 + 1.0, 1.5, Set.of(), -90.0F, 0.0F, true);
									return 1;
								}))
						.then(Commands.literal("l13apathy")
								.then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 100.0))
										.executes(ctx -> {
											ServerPlayer player = ctx.getSource().getPlayerOrException();
											double v = DoubleArgumentType.getDouble(ctx, "value");
											Level13Apathy.set(player, v);
											ctx.getSource().sendSuccess(() -> Component.literal("Level 13 apathy set to " + v), false);
											return 1;
										})))));
	}
}
