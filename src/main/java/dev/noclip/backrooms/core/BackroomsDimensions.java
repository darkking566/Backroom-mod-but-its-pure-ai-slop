package dev.noclip.backrooms.core;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.noclip.backrooms.BackroomsMod;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import xyz.nucleoid.fantasy.Fantasy;
import xyz.nucleoid.fantasy.RuntimeLevelConfig;
import xyz.nucleoid.fantasy.RuntimeLevelHandle;

/**
 * Dynamic Backrooms level dimensions powered by Nucleoid Fantasy (docs/5-樓層/README.md, "做到 200 層以上"):
 * <ul>
 *   <li>Dimensions are created on demand when a player enters a Backrooms level, with a fresh random seed.</li>
 *   <li>Teammates entering the same level while an instance is active share that instance.</li>
 *   <li>Once every player leaves a dynamic level instance (after a short grace window), the dimension is unloaded
 *       and deleted from disk so saves never bloat and returning to a level yields a brand-new layout.</li>
 *   <li>Active instances are persisted in Overworld {@link SavedData} and restored on server start so saving and
 *       reloading while inside a Backrooms level resumes seamlessly.</li>
 * </ul>
 */
public final class BackroomsDimensions {
	private static final Logger LOGGER = LoggerFactory.getLogger("noclip_backrooms/Dimensions");
	public static final String INSTANCE_SEP = "__";
	/** Grace ticks (5 seconds) after the last player leaves before deleting the dynamic level from disk. */
	public static final int EMPTY_CLOSE_TICKS = 100;

	public record Spec(
			String key,
			ResourceKey<DimensionType> dimensionType,
			ResourceKey<Biome> biome,
			Function<BiomeSource, ChunkGenerator> generatorFactory) {

		ChunkGenerator createGenerator(MinecraftServer server) {
			Holder<Biome> holder = server.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biome);
			return generatorFactory.apply(new FixedBiomeSource(holder));
		}
	}

	private static final class ActiveInstance {
		final String key;
		final String path;
		final long seed;
		final RuntimeLevelHandle handle;
		int emptyTicks;

		ActiveInstance(String key, String path, long seed, RuntimeLevelHandle handle) {
			this.key = key;
			this.path = path;
			this.seed = seed;
			this.handle = handle;
		}
	}

	private static final Map<String, Spec> SPECS = new ConcurrentHashMap<>();
	private static final Map<ResourceKey<Level>, ActiveInstance> ACTIVE = new LinkedHashMap<>();
	private static MinecraftServer currentServer;

	private BackroomsDimensions() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTING.register(BackroomsDimensions::restoreActive);
		ServerLifecycleEvents.SERVER_STARTED.register(BackroomsDimensions::restoreActive);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			ACTIVE.clear();
			currentServer = null;
		});
		ServerTickEvents.END_SERVER_TICK.register(BackroomsDimensions::tick);
		registerCommands();
	}

	/** Registers how a Backrooms level builds its dynamic dimension (using matching {@code level_<key>} type &amp; biome). */
	public static void registerSpec(String key, Function<BiomeSource, ChunkGenerator> generatorFactory) {
		Identifier id = BackroomsMod.id("level_" + key);
		registerSpec(key, ResourceKey.create(Registries.DIMENSION_TYPE, id), ResourceKey.create(Registries.BIOME, id), generatorFactory);
	}

	public static void registerSpec(String key, ResourceKey<DimensionType> dimensionType, ResourceKey<Biome> biome,
			Function<BiomeSource, ChunkGenerator> generatorFactory) {
		SPECS.put(key, new Spec(key, dimensionType, biome, generatorFactory));
	}

	public static Set<String> registeredKeys() {
		return Set.copyOf(SPECS.keySet());
	}

	/** Strips any dynamic instance suffix ({@code "level_0__3"} -> {@code "level_0"}). */
	public static String basePath(Identifier id) {
		String path = id.getPath();
		int sep = path.indexOf(INSTANCE_SEP);
		return sep >= 0 ? path.substring(0, sep) : path;
	}

	/** Strips any dynamic instance suffix from a dimension key. */
	public static String basePath(ResourceKey<Level> dimension) {
		return basePath(dimension.identifier());
	}

	/** The level key ({@code "0"}, {@code "0.1"}, {@code "1"}, ...) for a Backrooms dimension, or {@code null} outside. */
	public static @Nullable String key(@Nullable ResourceKey<Level> dimension) {
		if (dimension == null) return null;
		Identifier id = dimension.identifier();
		if (!BackroomsMod.MOD_ID.equals(id.getNamespace())) return null;
		String base = basePath(id);
		if (!base.startsWith("level_")) return null;
		return base.substring("level_".length());
	}

	public static @Nullable String key(@Nullable Level level) {
		return level == null ? null : key(level.dimension());
	}

	/** Whether {@code dimension} is any instance (dynamic or legacy static) of Backrooms level {@code key}. */
	public static boolean is(@Nullable ResourceKey<Level> dimension, String key) {
		return key.equals(key(dimension));
	}

	/** Whether {@code level} is any instance (dynamic or legacy static) of Backrooms level {@code key}. */
	public static boolean is(@Nullable Level level, String key) {
		return level != null && is(level.dimension(), key);
	}

	/** Whether {@code dimension} is a runtime-managed dynamic instance. */
	public static boolean isDynamic(@Nullable ResourceKey<Level> dimension) {
		return dimension != null
				&& BackroomsMod.MOD_ID.equals(dimension.identifier().getNamespace())
				&& dimension.identifier().getPath().contains(INSTANCE_SEP);
	}

	/**
	 * Returns the active instance of Backrooms level {@code key}, or opens a new dynamic instance with a fresh random
	 * seed if none is currently open.
	 */
	public static @Nullable ServerLevel open(MinecraftServer server, String key) {
		ensureServer(server);
		// A player choosing on M.E.G.'s board (the user, 2026-11-29): a new stretch of their own, or one already open.
		String pin = PINNED;
		if (pin != null) {
			PINNED = null;
			if (FRESH.equals(pin)) return openFresh(server, key);
			for (ActiveInstance inst : ACTIVE.values()) {
				if (inst.key.equals(key) && inst.path.equals(pin)) {
					ServerLevel level = server.getLevel(inst.handle.getRegistryKey());
					if (level != null) {
						inst.emptyTicks = 0;
						return level;
					}
				}
			}
		}
		for (ActiveInstance inst : ACTIVE.values()) {
			if (inst.key.equals(key)) {
				ServerLevel level = server.getLevel(inst.handle.getRegistryKey());
				if (level != null) {
					inst.emptyTicks = 0;
					return level;
				}
			}
		}
		return openFresh(server, key);
	}

	/** Pinned for the very next {@link #open} (set around one arrival): {@link #FRESH}, or the path of an open instance. */
	private static @Nullable String PINNED;
	public static final String FRESH = "fresh";

	/** Makes the next {@link #open} (the arrival that is about to run) open a new instance, or go to the one at {@code path}. */
	public static void pinNext(@Nullable String path) {
		PINNED = path;
	}

	/** An open instance of a level: its path, its number, and who is in it. */
	public record Instance(String path, long number, List<String> players) {
	}

	/** The open instances of level {@code key} that someone is in, in the order they were opened. */
	public static List<Instance> instances(MinecraftServer server, String key) {
		List<Instance> out = new ArrayList<>();
		for (ActiveInstance inst : ACTIVE.values()) {
			if (!inst.key.equals(key)) continue;
			ServerLevel level = server.getLevel(inst.handle.getRegistryKey());
			if (level == null || level.players().isEmpty()) continue;
			List<String> names = new ArrayList<>();
			for (var p : level.players()) names.add(p.getGameProfile().name());
			long number;
			try {
				number = Long.parseLong(inst.path.substring(inst.path.lastIndexOf(INSTANCE_SEP) + INSTANCE_SEP.length()));
			} catch (RuntimeException e) {
				number = 0;
			}
			out.add(new Instance(inst.path, number, names));
		}
		return out;
	}

	/** Always opens a brand-new dynamic instance of Backrooms level {@code key} with a fresh random seed. */
	public static @Nullable ServerLevel openFresh(MinecraftServer server, String key) {
		ensureServer(server);
		Spec spec = SPECS.get(key);
		if (spec == null) {
			LOGGER.warn("No dynamic dimension spec registered for Backrooms level '{}'", key);
			return null;
		}
		Data data = Data.get(server.overworld());
		long seq = ++data.nextSeq;
		String path = "level_" + key + INSTANCE_SEP + seq;
		long seed = server.overworld().getRandom().nextLong();
		ActiveInstance inst = createInstance(server, spec, path, seed);
		data.instances.add(new SavedInstance(key, path, seed));
		data.setDirty();
		LOGGER.info("Opened dynamic Backrooms dimension {} (seed={})", path, seed);
		return inst.handle.asLevel();
	}

	/** Returns all currently loaded {@link ServerLevel}s belonging to Backrooms level {@code key}. */
	public static List<ServerLevel> activeLevels(MinecraftServer server, String key) {
		List<ServerLevel> out = new ArrayList<>(1);
		for (ServerLevel level : server.getAllLevels()) {
			if (is(level, key)) out.add(level);
		}
		return out;
	}

	/** Returns an active {@link ServerLevel} for Backrooms level {@code key} (preferring an occupied one), or {@code null}. */
	public static @Nullable ServerLevel active(MinecraftServer server, String key) {
		ServerLevel fallback = null;
		for (ServerLevel level : server.getAllLevels()) {
			if (!is(level, key)) continue;
			if (!level.players().isEmpty()) return level;
			if (fallback == null) fallback = level;
		}
		return fallback;
	}

	/** Number of currently tracked dynamic Backrooms dimensions. */
	public static int activeDynamicCount() {
		return ACTIVE.size();
	}

	/** Immediately deletes every currently empty dynamic Backrooms dimension (for tests and GM commands). */
	public static int closeEmptyNow(MinecraftServer server) {
		ensureServer(server);
		List<ResourceKey<Level>> toClose = new ArrayList<>();
		for (var entry : ACTIVE.entrySet()) {
			ServerLevel level = server.getLevel(entry.getKey());
			if (level == null || level.players().isEmpty()) {
				toClose.add(entry.getKey());
			}
		}
		for (ResourceKey<Level> dim : toClose) {
			deleteInstance(server, dim);
		}
		return toClose.size();
	}

	private static void ensureServer(MinecraftServer server) {
		if (currentServer != server) {
			ACTIVE.clear();
			currentServer = server;
		}
	}

	private static void restoreActive(MinecraftServer server) {
		if (currentServer == server) return;
		ACTIVE.clear();
		currentServer = server;
		ServerLevel overworld = server.overworld();
		if (overworld == null) return;
		Data data = Data.get(overworld);
		List<SavedInstance> kept = new ArrayList<>();
		for (SavedInstance saved : data.instances) {
			Spec spec = SPECS.get(saved.key());
			if (spec == null) {
				LOGGER.warn("Skipping saved dynamic dimension {} (level '{}' not installed)", saved.path(), saved.key());
				continue;
			}
			createInstance(server, spec, saved.path(), saved.seed());
			kept.add(saved);
			LOGGER.info("Restored dynamic Backrooms dimension {} (seed={})", saved.path(), saved.seed());
		}
		if (kept.size() != data.instances.size()) {
			data.instances.clear();
			data.instances.addAll(kept);
			data.setDirty();
		}
	}

	private static ActiveInstance createInstance(MinecraftServer server, Spec spec, String path, long seed) {
		RuntimeLevelConfig config = new RuntimeLevelConfig()
				.setDimensionType(spec.dimensionType())
				.setGenerator(spec.createGenerator(server))
				.setSeed(seed)
				.setMirrorOverworldGameRules(true)
				.setMirrorOverworldDifficulty(true)
				.setShouldTickTime(false);
		// a level with a sky clock (Level 11's day and night) follows the overworld's; Fantasy's own clock would stay at dawn
		boolean clocked = server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.DIMENSION_TYPE).get(spec.dimensionType())
				.map(type -> type.value().defaultClock().isPresent()).orElse(false);
		if (clocked) config.setMirrorOverworldClocks(true);
		RuntimeLevelHandle handle = Fantasy.get(server).getOrOpenPersistentLevel(BackroomsMod.id(path), config);
		ActiveInstance inst = new ActiveInstance(spec.key(), path, seed, handle);
		ACTIVE.put(handle.getRegistryKey(), inst);
		return inst;
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 0 || ACTIVE.isEmpty()) return;
		// Never delete while nobody is online (e.g. idle server or mid-disconnect): players may reconnect inside.
		if (server.getPlayerList().getPlayers().isEmpty()) return;
		List<ResourceKey<Level>> expired = null;
		for (var entry : ACTIVE.entrySet()) {
			ActiveInstance inst = entry.getValue();
			ServerLevel level = server.getLevel(entry.getKey());
			if (level == null) {
				if (expired == null) expired = new ArrayList<>();
				expired.add(entry.getKey());
				continue;
			}
			if (!level.players().isEmpty()) {
				inst.emptyTicks = 0;
			} else {
				inst.emptyTicks += 20;
				if (inst.emptyTicks >= EMPTY_CLOSE_TICKS) {
					if (expired == null) expired = new ArrayList<>();
					expired.add(entry.getKey());
				}
			}
		}
		if (expired != null) {
			for (ResourceKey<Level> dim : expired) {
				deleteInstance(server, dim);
			}
		}
	}

	private static void deleteInstance(MinecraftServer server, ResourceKey<Level> dim) {
		ActiveInstance inst = ACTIVE.remove(dim);
		if (inst == null) return;
		inst.handle.delete();
		Data data = Data.get(server.overworld());
		if (data.instances.removeIf(s -> s.path().equals(inst.path))) {
			data.setDirty();
		}
		LOGGER.info("Deleted empty dynamic Backrooms dimension {}", inst.path);
	}

	private static void registerCommands() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("backrooms")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("tp")
								.then(Commands.argument("level", StringArgumentType.word())
										.executes(ctx -> {
											ServerPlayer player = ctx.getSource().getPlayerOrException();
											String level = StringArgumentType.getString(ctx, "level");
											if (!LevelExits.fallInto(player, level)) {
												ctx.getSource().sendFailure(Component.literal("Unknown or closed Backrooms level: " + level));
												return 0;
											}
											ctx.getSource().sendSuccess(() -> Component.literal("Teleporting to Backrooms Level " + level), false);
											return 1;
										})
										.then(Commands.argument("x", DoubleArgumentType.doubleArg())
												.then(Commands.argument("y", DoubleArgumentType.doubleArg())
														.then(Commands.argument("z", DoubleArgumentType.doubleArg())
																.executes(ctx -> {
																	ServerPlayer player = ctx.getSource().getPlayerOrException();
																	String key = StringArgumentType.getString(ctx, "level");
																	ServerLevel target = open(ctx.getSource().getServer(), key);
																	if (target == null) {
																		ctx.getSource().sendFailure(Component.literal("Unknown Backrooms level: " + key));
																		return 0;
																	}
																	double x = DoubleArgumentType.getDouble(ctx, "x");
																	double y = DoubleArgumentType.getDouble(ctx, "y");
																	double z = DoubleArgumentType.getDouble(ctx, "z");
																	player.stopRiding();
																	player.teleportTo(target, x, y, z, Set.of(), player.getYRot(), player.getXRot(), true);
																	player.resetFallDistance();
																	return 1;
																}))))))
						.then(Commands.literal("dim")
								.then(Commands.literal("list").executes(ctx -> {
									if (ACTIVE.isEmpty()) {
										ctx.getSource().sendSuccess(() -> Component.literal("No active dynamic Backrooms dimensions.").withStyle(ChatFormatting.GRAY), false);
										return 1;
									}
									for (ActiveInstance inst : ACTIVE.values()) {
										ServerLevel level = ctx.getSource().getServer().getLevel(inst.handle.getRegistryKey());
										int players = level == null ? 0 : level.players().size();
										ctx.getSource().sendSuccess(() -> Component.literal(
												inst.path + " (level=" + inst.key + ", players=" + players + ", emptyTicks=" + inst.emptyTicks + ")"), false);
									}
									return ACTIVE.size();
								}))
								.then(Commands.literal("cleanup").executes(ctx -> {
									int closed = closeEmptyNow(ctx.getSource().getServer());
									ctx.getSource().sendSuccess(() -> Component.literal("Deleted " + closed + " empty dynamic Backrooms dimension(s)."), false);
									return closed;
								})))));
	}

	record SavedInstance(String key, String path, long seed) {
		static final Codec<SavedInstance> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("key").forGetter(SavedInstance::key),
				Codec.STRING.fieldOf("path").forGetter(SavedInstance::path),
				Codec.LONG.fieldOf("seed").forGetter(SavedInstance::seed)).apply(i, SavedInstance::new));
	}

	static final class Data extends SavedData {
		static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.LONG.optionalFieldOf("next_seq", 0L).forGetter(d -> d.nextSeq),
				SavedInstance.CODEC.listOf().optionalFieldOf("instances", List.of()).forGetter(d -> d.instances))
				.apply(i, Data::new));
		static final SavedDataType<Data> TYPE = new SavedDataType<>(BackroomsMod.id("dynamic_dimensions"), Data::new, CODEC,
				DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
		long nextSeq;
		final List<SavedInstance> instances;

		Data() {
			this(0L, List.of());
		}

		Data(long nextSeq, List<SavedInstance> instances) {
			this.nextSeq = nextSeq;
			this.instances = new ArrayList<>(instances);
		}

		static Data get(ServerLevel overworld) {
			return overworld.getDataStorage().computeIfAbsent(TYPE);
		}
	}
}
