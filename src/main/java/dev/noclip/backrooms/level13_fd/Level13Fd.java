package dev.noclip.backrooms.level13_fd;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.LandmarkKind;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.SpaceKind;
import dev.noclip.backrooms.monsters.phyllodoce.Phyllodoce;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Level 13_fd, "The Illusion Greenhouse" (Fandom CN, docs/5-樓層/019c-Level13_fd-幻境溫室.md):
 * a floating, pillarless network of linear glasshouse corridors suspended in thick fog.
 */
public final class Level13Fd {
	public static final String KEY = "13_fd";

	private Level13Fd() {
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
		Level13FdBlocks.register();
		Level13FdItems.register();
		Level13FdState.register();
		Level13FdToxin.register();
		Level13FdExits.register();
		Level13FdIllusion.register();
		Level13FdEvents.register();
		Phyllodoce.register();
		Phyllodoce.bottledItemSupplier = () -> new ItemStack(Level13FdItems.BOTTLED_PHYLLODOCE);
		Phyllodoce.hissSoundSupplier = Level13FdEvents::phyllodoceHissSound;
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, BackroomsMod.id("level_13_fd"), Level13FdChunkGenerator.CODEC);
		BackroomsDimensions.registerSpec(KEY, Level13FdChunkGenerator::new);
		LevelExits.open(KEY, Level13FdTravel::enter);
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("backrooms")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("l13fd")
								.then(Commands.argument("space", StringArgumentType.word())
										.executes(ctx -> {
											ServerPlayer player = ctx.getSource().getPlayerOrException();
											String id = StringArgumentType.getString(ctx, "space");
											LandmarkKind lmKind = LandmarkKind.byId(id);
											if (lmKind != null) {
												ServerLevel target = open(ctx.getSource().getServer());
												if (target == null) return 0;
												if (!Level13FdTravel.teleportToLandmark(player, target, lmKind)) {
													ctx.getSource().sendFailure(Component.literal("No nearby landmark found: " + lmKind.id));
													return 0;
												}
												return 1;
											}
											SpaceKind kind = SpaceKind.byId(id);
											if (kind == null) {
												ctx.getSource().sendFailure(Component.literal(
														"Unknown Level 13_fd space: " + id + " (corridor|banquet|machine|bridge|shop|outpost|rotunda|sky_ring|galleria)"));
												return 0;
											}
											ServerLevel target = open(ctx.getSource().getServer());
											if (target == null) return 0;
											if (!Level13FdTravel.teleportToSpace(player, target, kind)) {
												ctx.getSource().sendFailure(Component.literal("No nearby space found: " + kind.id));
												return 0;
											}
											return 1;
										})
										.then(Commands.argument("variant", IntegerArgumentType.integer(0, 2))
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													String id = StringArgumentType.getString(ctx, "space");
													int variant = IntegerArgumentType.getInteger(ctx, "variant");
													SpaceKind kind = SpaceKind.byId(id);
													if (kind == null) {
														ctx.getSource().sendFailure(Component.literal(
																"Unknown Level 13_fd space: " + id + " (corridor|banquet|machine|bridge|shop|outpost)"));
														return 0;
													}
													ServerLevel target = open(ctx.getSource().getServer());
													if (target == null) return 0;
													if (!Level13FdTravel.teleportToSpaceVariant(player, target, kind, variant)) {
														ctx.getSource().sendFailure(Component.literal(
																"No nearby space found: " + kind.id + " v" + variant));
														return 0;
													}
													return 1;
												}))))
						.then(Commands.literal("l13fd_landmark")
								.then(Commands.argument("landmark", StringArgumentType.word())
										.executes(ctx -> {
											ServerPlayer player = ctx.getSource().getPlayerOrException();
											String id = StringArgumentType.getString(ctx, "landmark");
											LandmarkKind kind = LandmarkKind.byId(id);
											if (kind == null) {
												ctx.getSource().sendFailure(Component.literal(
														"Unknown Level 13_fd landmark: " + id + " (rotunda|sky_ring|galleria)"));
												return 0;
											}
											ServerLevel target = open(ctx.getSource().getServer());
											if (target == null) return 0;
											if (!Level13FdTravel.teleportToLandmark(player, target, kind)) {
												ctx.getSource().sendFailure(Component.literal("No nearby landmark found: " + kind.id));
												return 0;
											}
											return 1;
										})))
						.then(Commands.literal("l13fd_state")
								.then(Commands.argument("mode", StringArgumentType.word())
										.executes(ctx -> {
											ServerPlayer player = ctx.getSource().getPlayerOrException();
											if (!(player.level() instanceof ServerLevel sl)) return 0;
											String mode = StringArgumentType.getString(ctx, "mode");
											switch (mode) {
												case "day" -> Level13FdWeather.setOverride(sl, 1);
												case "orange" -> Level13FdWeather.setOverride(sl, 2);
												case "rain" -> Level13FdWeather.setOverride(sl, 3);
												case "storm" -> Level13FdWeather.setOverride(sl, 4);
												case "mirage0" -> Level13FdIllusion.forceTrigger(player, sl, Level13FdState.VISTA_BLOOMS);
												case "mirage1" -> Level13FdIllusion.forceTrigger(player, sl, Level13FdState.VISTA_DOME);
												case "mirage2" -> Level13FdIllusion.forceTrigger(player, sl, Level13FdState.VISTA_ABYSS);
												case "clear" -> {
													Level13FdWeather.setOverride(sl, 0);
													Level13FdIllusion.clear(player, sl);
													Level13FdToxin.cure(player);
												}
												case "spawnworm" -> Level13FdSpawns.spawnAt(sl, player.blockPosition().offset(3, 0, 3));
												default -> {
													ctx.getSource().sendFailure(Component.literal(
															"Modes: day|orange|rain|storm|mirage0|mirage1|mirage2|clear|spawnworm"));
													return 0;
												}
											}
											return 1;
										})))));
	}
}
