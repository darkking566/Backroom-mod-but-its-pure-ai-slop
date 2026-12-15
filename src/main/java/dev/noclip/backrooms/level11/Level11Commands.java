package dev.noclip.backrooms.level11;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.noclip.backrooms.level11.Level11Scenes.Scene;
import java.util.Set;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Playtesting commands under {@code /backrooms level11}: jump straight to any of the 27 reference scenes, switch
 * W07's era, or list scene IDs.
 */
final class Level11Commands {
	private Level11Commands() {
	}

	static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("backrooms")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("level11")
								.then(Commands.literal("scene")
										.then(Commands.literal("list").executes(ctx -> {
											String ids = Level11Scenes.all().stream().map(Scene::id).collect(java.util.stream.Collectors.joining(", "));
											ctx.getSource().sendSuccess(() -> Component.literal("Level 11 scenes (27): " + ids), false);
											return 1;
										}))
										.then(Commands.argument("id", StringArgumentType.word()).executes(ctx -> {
											ServerPlayer player = ctx.getSource().getPlayerOrException();
											String id = StringArgumentType.getString(ctx, "id");
											Scene s = Level11Scenes.standard(id);
											if (s == null) {
												ctx.getSource().sendFailure(Component.literal("Unknown Level 11 scene: " + id));
												return 0;
											}
											ServerLevel level = Level11.open(ctx.getSource().getServer());
											if (level == null) return 0;
											long seed = Level11ChunkGenerator.planSeed(level.getChunkSource().randomState());
											double[] cam = s.camera(seed);
											level.getChunk(BlockPos.containing(cam[0], cam[1], cam[2]));
											level.dimensionType().defaultClock().ifPresent(c -> ctx.getSource().getServer().clockManager().setTotalTicks(c, s.time()));
											player.stopRiding();
											player.teleportTo(level, cam[0], cam[1], cam[2], Set.of(), s.yaw(), s.pitch(), true);
											player.resetFallDistance();
											ctx.getSource().sendSuccess(() -> Component.literal("Moved to Level 11 scene " + s.id()), false);
											return 1;
										})))
								.then(Commands.literal("era")
										.then(Commands.argument("index", IntegerArgumentType.integer(0, 2)).executes(ctx -> {
											ServerLevel level = Level11.open(ctx.getSource().getServer());
											if (level == null) return 0;
											int era = IntegerArgumentType.getInteger(ctx, "index");
											Level11Scenes.applyEra(level, Level11ExitWatch.seed(level), era);
											ctx.getSource().sendSuccess(() -> Component.literal("Set W07 era to " + era), false);
											return 1;
										})))
								.then(Commands.literal("micro")
										.then(Commands.argument("kind", StringArgumentType.word()).executes(ctx -> {
											ServerPlayer player = ctx.getSource().getPlayerOrException();
											if (!(player.level() instanceof ServerLevel level) || !Level11.is(level)) {
												ctx.getSource().sendFailure(Component.literal("Must be inside Level 11"));
												return 0;
											}
											String raw = StringArgumentType.getString(ctx, "kind");
											Level11Micro.Kind kind = Level11Micro.parseKind(raw);
											if (kind == null) {
												ctx.getSource().sendFailure(Component.literal("Unknown Level 11 micro-event: " + raw));
												return 0;
											}
											boolean ok = Level11Micro.trigger(level, player, kind);
											ctx.getSource().sendSuccess(() -> Component.literal("Level 11 micro " + kind.name() + ": " + ok), false);
											return ok ? 1 : 0;
										}))))));
	}
}
