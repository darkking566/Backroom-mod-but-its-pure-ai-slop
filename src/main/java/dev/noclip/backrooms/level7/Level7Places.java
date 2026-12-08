package dev.noclip.backrooms.level7;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * {@code /backrooms l7 <place>}: drops you beside the nearest of each big Level 7 structure (nearest to the start), facing it.
 * Placement is hashed from the seed, so there are no fixed coordinates to remember.
 */
public final class Level7Places {
	/** How many regions out from the start to look (each 160 blocks). */
	static final int SEARCH = 24;

	/** A view point: region-local x, y, z and yaw; y = Integer.MIN_VALUE means "on the sea floor there". */
	record View(double x, double y, double z, float yaw) {
	}

	private static final Map<String, BiFunction<Long, int[], @Nullable View>> PLACES = new LinkedHashMap<>();

	static {
		for (var kind : Level7Layout.IslandKind.values()) {
			PLACES.put(kind.name().toLowerCase(Locale.ROOT), (seed, r) -> {
				var is = Level7Layout.island(seed, r[0], r[1]);
				if (is == null || is.kind() != kind) return null;
				return new View(is.cx() + 0.5, Level7Layout.SURFACE_Y + 10, is.cz() + is.radius() + 18.5, 180);
			});
		}
		PLACES.put("gravity", (seed, r) -> {
			var g = Level7Layout.gravityZone(seed, r[0], r[1]);
			if (g == null) return null;
			// the wall's south (or east) face, from far enough off to see the whole wall and the streams going up
			return g.alongX() ? new View(g.wallX() + 0.5, Level7Layout.SURFACE_Y + 8, g.wallZ() + 45.5, 180)
					: new View(g.wallX() + 45.5, Level7Layout.SURFACE_Y + 8, g.wallZ() + 0.5, 90);
		});
		PLACES.put("ring", (seed, r) -> Level7Layout.isRingRegion(r[0], r[1])
				? new View(Level7Layout.RING_X + 0.5, Level7Layout.RING_FLOOR + 6, Level7Layout.RING_Z + 22.5, 180) : null);
		for (var kind : Level7Layout.ExitKind.values()) {
			PLACES.put("exit_" + kind.name().toLowerCase(Locale.ROOT), (seed, r) -> {
				var site = Level7Layout.exitSite(seed, r[0], r[1]);
				if (site == null || site.kind() != kind) return null;
				double y = kind == Level7Layout.ExitKind.FALSE_FLOOR ? Integer.MIN_VALUE
						: site.y() >= Level7Layout.SEA_TOP ? Level7Layout.SURFACE_Y + 4 : site.y() + 6;
				return new View(site.x() + 0.5, y, site.z() + 24.5, 180);
			});
		}
	}

	private Level7Places() {
	}

	static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(Commands.literal("backrooms")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("l7").then(Commands.argument("place", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(PLACES.keySet(), b))
						.executes(Level7Places::go)))
				.then(Commands.literal("l7mirror").executes(Level7Places::triggerMirror))));
	}

	private static int triggerMirror(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ServerLevel level = player.level();
		if (!Level7.is(level)) {
			ctx.getSource().sendFailure(Component.literal("Must be in Level 7 (try /backrooms l7 gravity first)."));
			return 0;
		}
		Level7Micro.fire(level, player, Level7Micro.Event.MIRROR);
		ctx.getSource().sendSuccess(() -> Component.literal("Spawned Mirror Sea reflection above you."), false);
		return 1;
	}

	/** The nearest region (by ring out from the start) holding the place, with its view; null if none within SEARCH. */
	static int @Nullable [] find(long seed, String place) {
		var view = PLACES.get(place);
		if (view == null) return null;
		for (int d = 0; d <= SEARCH; d++) {
			for (int rx = -d; rx <= d; rx++) {
				for (int rz = -d; rz <= d; rz++) {
					if (Math.max(Math.abs(rx), Math.abs(rz)) != d) continue;
					if (view.apply(seed, new int[] {rx, rz}) != null) return new int[] {rx, rz};
				}
			}
		}
		return null;
	}

	static @Nullable View view(long seed, String place, int rx, int rz) {
		var view = PLACES.get(place);
		return view == null ? null : view.apply(seed, new int[] {rx, rz});
	}

	static Set<String> places() {
		return PLACES.keySet();
	}

	private static int go(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		String place = StringArgumentType.getString(ctx, "place").toLowerCase(Locale.ROOT);
		if (!PLACES.containsKey(place)) {
			ctx.getSource().sendFailure(Component.literal("Unknown place. One of: " + String.join(", ", PLACES.keySet())));
			return 0;
		}
		ServerLevel level = Level7.open(ctx.getSource().getServer());
		if (level == null) return 0;
		long seed = Level7Ship.seed(level);
		int[] r = find(seed, place);
		if (r == null) {
			ctx.getSource().sendFailure(Component.literal("No " + place + " within " + SEARCH + " regions of the start"));
			return 0;
		}
		View v = view(seed, place, r[0], r[1]);
		double x = r[0] * Level7Layout.REGION_SIZE + v.x(), z = r[1] * Level7Layout.REGION_SIZE + v.z(), y = v.y();
		if (y == Integer.MIN_VALUE) {
			level.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
			y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, (int) Math.floor(x), (int) Math.floor(z)) + 4;
		}
		player.teleportTo(level, x, y, z, Set.of(), v.yaw(), 15, true);
		ctx.getSource().sendSuccess(() -> Component.literal("Level 7 " + place + ", region " + r[0] + ", " + r[1]), false);
		return 1;
	}
}
