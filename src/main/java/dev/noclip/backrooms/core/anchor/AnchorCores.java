package dev.noclip.backrooms.core.anchor;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.Home;
import dev.noclip.backrooms.core.ending.Endings;
import dev.noclip.backrooms.core.floors.Floors;
import dev.noclip.backrooms.core.trip.Pull;
import dev.noclip.backrooms.core.trip.PullState;
import dev.noclip.backrooms.level0p1.ZenithAnchor;
import dev.noclip.backrooms.level1.Level1Anchor;
import dev.noclip.backrooms.level2.Level2Anchor;
import dev.noclip.backrooms.monsters.Monsters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * The reality anchor cores (docs/1-遊戲玩法/組織與總部維度.md, "結局：現實錨定核心"; the user, 2026-11-30): three of
 * them for now, one deep in each of Level 0.1, 1 and 2, on a pedestal in a forbidden spot far from where people land
 * (Zenith Station's: on the ring walkway round the thing in its middle). Whispers say roughly which way and how far;
 * close by, the pedestal hums and glows. Taking a core sets the whole level off: an alarm, and for a minute the
 * level's creatures come for whoever carries it; hold out, or get out. Whoever walks through one of Level 0's green
 * EXIT doors with all three closes the rift: everyone who has been in the Backrooms goes home to the real Overworld,
 * for good.
 *
 * Where the core lies is worked out from each level's own generator (ZenithAnchor, Level1Anchor, Level2Anchor) the
 * first time someone is in that level, and kept with that level; a level that is emptied and made again has a new map
 * and a new core.
 */
public final class AnchorCores {
	public static final String ENDING = "anchor_cores";
	/** How far from the first arrival a core lies (Level 1, Level 2), and how far round that the floor is searched. */
	private static final int FAR_1 = 360, FAR_2 = 300, SEARCH = 96;
	private static final int ALARM_TICKS = 60 * 20, WAVE_EVERY = 10 * 20, CALL_EVERY = 40;
	private static final int HINT_EVERY = 4 * 60 * 20;
	private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(AnchorCores.class);

	/** The three sites: which level, which core, its colour on the pedestal (the block's SITE). */
	public enum Site {
		ZENITH("0.1"), GARAGE("1"), TUNNELS("2");

		public final String level;

		Site(String level) {
			this.level = level;
		}

		public Item item() {
			return CORES[ordinal()];
		}

		static Site of(String level) {
			for (Site site : values()) if (site.level.equals(level)) return site;
			return null;
		}
	}

	public static final Block PEDESTAL = registerPedestal();
	public static final Item ZENITH_CORE = core("anchor_core_zenith"), GARAGE_CORE = core("anchor_core_garage"),
			TUNNELS_CORE = core("anchor_core_tunnels");
	private static final Item[] CORES = {ZENITH_CORE, GARAGE_CORE, TUNNELS_CORE};

	private static final Map<UUID, Alarm> ALARMS = new HashMap<>();
	/** Levels whose core is being looked for right now (by dimension). */
	private static final Set<ResourceKey<Level>> SEARCHING = new HashSet<>();
	/** Levels whose pedestal's chunk has just loaded: set down on the next tick. */
	private static final Set<ResourceKey<Level>> TO_PLACE = new HashSet<>();
	/** When each player was last told of the core of the level they are in. */
	private static final Map<UUID, Long> HINTED = new HashMap<>();

	private AnchorCores() {
	}

	private static Block registerPedestal() {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, BackroomsMod.id("anchor_pedestal"));
		Block block = new AnchorPedestalBlock(BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).sound(SoundType.LODESTONE)
				.strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().pushReaction(PushReaction.BLOCK)
				.lightLevel(s -> s.getValue(AnchorPedestalBlock.CORE) ? 11 : 3).setId(key));
		return Registry.register(BuiltInRegistries.BLOCK, key, block);
	}

	private static Item core(String name) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BackroomsMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(1).rarity(Rarity.EPIC)));
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(AnchorCores::tick);
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
			Site site = site(level);
			if (site == null) return;
			Data data = Data.get(level);
			if (data.spot == null || data.placed || !inChunk(data.spot, chunk.getPos())) return;
			// Not now: setting a block while its chunk is still loading waits on itself for ever.
			TO_PLACE.add(level.dimension());
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel server)) {
				return InteractionResult.PASS;
			}
			BlockState state = level.getBlockState(hit.getBlockPos());
			if (!isExitDoor(state) || !dev.noclip.backrooms.level0.Level0.is(level)) return InteractionResult.PASS;
			int have = carried(serverPlayer);
			if (have == CORES.length) {
				// Not in the middle of the click: going through changes the player's dimension (as Level 0's door does).
				MinecraftServer minecraft = server.getServer();
				minecraft.schedule(new net.minecraft.server.TickTask(minecraft.getTickCount(), () -> deliver(serverPlayer)));
				return InteractionResult.SUCCESS;
			}
			if (have > 0) {
				serverPlayer.sendSystemMessage(Component.translatable("message.noclip_backrooms.anchor.not_enough", have, CORES.length)
						.withStyle(ChatFormatting.DARK_AQUA));
			}
			return InteractionResult.PASS;
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (Alarm alarm : ALARMS.values()) alarm.bar.removeAllPlayers();
			ALARMS.clear();
			SEARCHING.clear();
			TO_PLACE.clear();
			HINTED.clear();
		});
		registerCommands();
	}

	/** Which site a level is, if any. */
	static Site site(Level level) {
		if (!(level instanceof ServerLevel) || !Home.inBackrooms(level.dimension())) return null;
		return Site.of(Floors.key(level));
	}

	private static boolean inChunk(BlockPos pos, ChunkPos chunk) {
		return pos.getX() >> 4 == chunk.x() && pos.getZ() >> 4 == chunk.z();
	}

	private static boolean isExitDoor(BlockState state) {
		String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
		return path.equals("noclip_backrooms:exit_door") || path.equals("noclip_backrooms:exit_door_top");
	}

	// Finding the spot

	/** Works out where this level's core lies, off the server thread, from where its first visitor is. */
	private static void search(ServerLevel level, Site site, BlockPos from) {
		if (!SEARCHING.add(level.dimension())) return;
		MinecraftServer server = level.getServer();
		double angle = level.getRandom().nextDouble() * Math.PI * 2;
		CompletableFuture.supplyAsync(() -> switch (site) {
			case ZENITH -> ZenithAnchor.spot(level, angle);
			case GARAGE -> find(Level1Anchor.shape(level), from, angle, FAR_1, Level1Anchor.MIN_Y, Level1Anchor.MAX_Y, Level1Anchor.FLOOR_Y);
			case TUNNELS -> find(Level2Anchor.shape(level), from, angle, FAR_2, Level2Anchor.MIN_Y, Level2Anchor.MAX_Y, Level2Anchor.FLOOR_Y);
		}).whenComplete((spot, error) -> server.execute(() -> {
			SEARCHING.remove(level.dimension());
			if (error != null) {
				LOGGER.warn("Could not place the anchor core of Level {}", site.level, error);
				return;
			}
			if (spot == null || server.getLevel(level.dimension()) != level) return;
			Data data = Data.get(level);
			if (data.spot != null) return;
			data.spot = spot;
			data.setDirty();
			LOGGER.info("Level {}'s anchor core lies at {}", site.level, spot.toShortString());
			if (level.isLoaded(spot)) place(level, site);
		}));
	}

	private static BlockPos find(AnchorFinder.Shape shape, BlockPos from, double angle, int far, int minY, int maxY, int floorY) {
		int cx = from.getX() + (int) Math.round(Math.cos(angle) * far), cz = from.getZ() + (int) Math.round(Math.sin(angle) * far);
		int[] at = AnchorFinder.deepFloor(shape, cx, cz, SEARCH, minY, maxY, floorY);
		return at == null ? null : new BlockPos(at[0], at[1], at[2]);
	}

	/** Sets the pedestal down, core and all, once its chunk is there. */
	static void place(ServerLevel level, Site site) {
		Data data = Data.get(level);
		if (data.spot == null || data.placed || !level.isLoaded(data.spot)) return;
		level.setBlock(data.spot, PEDESTAL.defaultBlockState().setValue(AnchorPedestalBlock.SITE, site.ordinal())
				.setValue(AnchorPedestalBlock.CORE, true), Block.UPDATE_ALL);
		data.placed = true;
		data.setDirty();
	}

	// Taking it

	/** Someone lifts the core off its pedestal: the level knows. */
	static void take(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state) {
		if (!state.getValue(AnchorPedestalBlock.CORE)) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.anchor.empty").withStyle(ChatFormatting.GRAY));
			return;
		}
		Site site = Site.values()[state.getValue(AnchorPedestalBlock.SITE)];
		level.setBlock(pos, state.setValue(AnchorPedestalBlock.CORE, false), Block.UPDATE_ALL);
		Data data = Data.get(level);
		data.taken = true;
		data.setDirty();
		ItemStack core = new ItemStack(site.item());
		if (!player.getInventory().add(core)) player.drop(core, false);
		level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.2F, 0.6F);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 60, 0.6, 0.8, 0.6, 0.05);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.anchor.taken").withStyle(ChatFormatting.AQUA));
		alarm(player, level, site);
	}

	private static final class Alarm {
		final ResourceKey<Level> level;
		final Site site;
		final ServerBossEvent bar;
		int left = ALARM_TICKS;

		Alarm(ServerPlayer player, Site site) {
			this.level = player.level().dimension();
			this.site = site;
			this.bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("bossbar.noclip_backrooms.anchor", ALARM_TICKS / 20),
					BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
			bar.addPlayer(player);
		}
	}

	private static void alarm(ServerPlayer carrier, ServerLevel level, Site site) {
		Alarm old = ALARMS.put(carrier.getUUID(), new Alarm(carrier, site));
		if (old != null) old.bar.removeAllPlayers();
		for (ServerPlayer player : level.players()) {
			player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 50, 20));
			player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("title.noclip_backrooms.anchor_alarm.subtitle")
					.withStyle(ChatFormatting.GRAY)));
			player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("title.noclip_backrooms.anchor_alarm")
					.withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 0.8F, 0.5F);
		}
	}

	/** For GM and tests: whether this player is being hunted for a core. */
	public static boolean alarmed(ServerPlayer player) {
		return ALARMS.containsKey(player.getUUID());
	}

	private static void tick(MinecraftServer server) {
		if (!TO_PLACE.isEmpty()) {
			List<ResourceKey<Level>> due = new ArrayList<>(TO_PLACE);
			TO_PLACE.clear();
			for (ResourceKey<Level> key : due) {
				ServerLevel level = server.getLevel(key);
				Site site = level == null ? null : site(level);
				if (site != null) place(level, site);
			}
		}
		for (Iterator<Map.Entry<UUID, Alarm>> it = ALARMS.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Alarm> entry = it.next();
			Alarm alarm = entry.getValue();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			boolean gone = player == null || player.hasDisconnected() || !player.isAlive() || player.level().dimension() != alarm.level;
			if (gone || --alarm.left <= 0) {
				alarm.bar.removeAllPlayers();
				it.remove();
				if (player != null && !player.hasDisconnected()) {
					player.sendSystemMessage(Component.translatable(gone ? "message.noclip_backrooms.anchor.away" : "message.noclip_backrooms.anchor.calm")
							.withStyle(ChatFormatting.DARK_AQUA));
				}
				continue;
			}
			alarm.bar.setProgress((float) alarm.left / ALARM_TICKS);
			alarm.bar.setName(Component.translatable("bossbar.noclip_backrooms.anchor", (alarm.left + 19) / 20));
			ServerLevel level = (ServerLevel) player.level();
			if (alarm.left % CALL_EVERY == 0) {
				for (Monster monster : level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(48), Monster::isAlive)) {
					monster.setTarget(player);
				}
			}
			if ((ALARM_TICKS - alarm.left) % WAVE_EVERY == WAVE_EVERY / 2) {
				int count = level.players().size() > 1 ? 3 : 2;
				for (int i = 0; i < count; i++) spawnGuard(level, player, alarm.site);
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.0F, 0.6F);
			}
		}
		if (server.getTickCount() % 40 == 0) visit(server);
	}

	/** What comes for the carrier in each level. */
	private static List<EntityType<? extends Mob>> guards(Site site) {
		return switch (site) {
			case ZENITH -> List.of(Monsters.SMILER, Monsters.SKIN_STEALER);
			case GARAGE -> List.of(Monsters.HOUND, Monsters.SMILER, Monsters.CRAWLER);
			case TUNNELS -> List.of(Monsters.HOUND, Monsters.CRAWLER, Monsters.SMILER);
		};
	}

	private static void spawnGuard(ServerLevel level, ServerPlayer player, Site site) {
		List<EntityType<? extends Mob>> kinds = guards(site);
		EntityType<? extends Mob> kind = kinds.get(level.getRandom().nextInt(kinds.size()));
		for (int tries = 0; tries < 16; tries++) {
			double angle = level.getRandom().nextDouble() * Math.PI * 2, distance = 10 + level.getRandom().nextDouble() * 8;
			BlockPos base = BlockPos.containing(player.getX() + Math.cos(angle) * distance, player.getY(), player.getZ() + Math.sin(angle) * distance);
			for (int dy = -2; dy <= 2; dy++) {
				BlockPos at = base.above(dy);
				if (!level.isLoaded(at) || !level.getBlockState(at).isAir() || !level.getBlockState(at.above()).isAir()
						|| !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) continue;
				Mob mob = kind.create(level, EntitySpawnReason.EVENT);
				if (mob == null) return;
				mob.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
				mob.setTarget(player);
				level.addFreshEntity(mob);
				return;
			}
		}
	}

	// Hints

	/** Looks for the cores of the levels people are in, and now and then tells them roughly where theirs is. */
	private static void visit(MinecraftServer server) {
		long now = server.getTickCount();
		for (ServerLevel level : server.getAllLevels()) {
			Site site = site(level);
			if (site == null || level.players().isEmpty()) continue;
			Data data = Data.get(level);
			if (data.spot == null) {
				search(level, site, level.players().getFirst().blockPosition());
				continue;
			}
			if (data.taken) continue;
			for (ServerPlayer player : level.players()) {
				if (player.isSpectator()) continue;
				Long last = HINTED.get(player.getUUID());
				// A minute after arriving, then every few minutes.
				if (last == null) {
					HINTED.put(player.getUUID(), now - HINT_EVERY + 60 * 20);
					continue;
				}
				if (now - last < HINT_EVERY) continue;
				HINTED.put(player.getUUID(), now);
				player.sendSystemMessage(hint(site, data.spot, player).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
			}
		}
		HINTED.keySet().removeIf(id -> {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			return player == null || site(player.level()) == null;
		});
	}

	static net.minecraft.network.chat.MutableComponent hint(Site site, BlockPos spot, ServerPlayer player) {
		if (site == Site.ZENITH) return Component.translatable("message.noclip_backrooms.anchor.hint.0.1");
		double degrees = Math.toDegrees(Math.atan2(spot.getX() - player.getX(), -(spot.getZ() - player.getZ())));
		Component way = Component.translatable("wanderer.noclip_backrooms.dir." + Math.floorMod((int) Math.round(degrees / 45.0), 8));
		int steps = Math.max(10, (int) Math.round(Math.hypot(spot.getX() - player.getX(), spot.getZ() - player.getZ()) / 50.0) * 50);
		return Component.translatable("message.noclip_backrooms.anchor.hint." + site.level, way, steps);
	}

	// The ending

	/** How many of the three different cores this player carries. */
	public static int carried(ServerPlayer player) {
		int have = 0;
		for (Item core : CORES) {
			for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
				if (player.getInventory().getItem(i).is(core)) {
					have++;
					break;
				}
			}
		}
		return have;
	}

	/** All three cores through a green EXIT door: the rift closes, and everyone who has been in goes home for good. */
	public static void deliver(ServerPlayer carrier) {
		if (carrier.isRemoved() || !carrier.isAlive() || carried(carrier) < CORES.length) return;
		for (Item core : CORES) {
			for (int i = 0; i < carrier.getInventory().getContainerSize(); i++) {
				if (carrier.getInventory().getItem(i).is(core)) {
					carrier.getInventory().getItem(i).shrink(1);
					break;
				}
			}
		}
		MinecraftServer server = carrier.level().getServer();
		Component announce = Component.translatable("message.noclip_backrooms.anchor.ending", carrier.getDisplayName())
				.withStyle(ChatFormatting.GOLD);
		List<ServerPlayer> team = new ArrayList<>();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player == carrier || Home.entered(player)) team.add(player);
		}
		for (ServerPlayer player : team) {
			Alarm alarm = ALARMS.remove(player.getUUID());
			if (alarm != null) alarm.bar.removeAllPlayers();
			if (player.isSpectator()) player.setGameMode(GameType.SURVIVAL);
			Endings.free(player, ENDING);
			Pull.set(player, PullState.NONE);
			Endings.sendToRealOverworld(player);
			player.connection.send(new ClientboundSetTitlesAnimationPacket(20, 140, 40));
			player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("ending.noclip_backrooms.anchor.subtitle")
					.withStyle(ChatFormatting.WHITE)));
			player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("ending.noclip_backrooms.anchor.title")
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
			ServerLevel overworld = server.overworld();
			overworld.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
			overworld.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.2, player.getZ(), 60, 1.4, 1.2, 1.4, 0.12);
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) player.sendSystemMessage(announce);
	}

	// Commands (game masters and tests)

	private static void registerCommands() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(Commands.literal("backrooms")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("anchor")
						.then(Commands.literal("where").executes(AnchorCores::where))
						.then(Commands.literal("give").executes(ctx -> {
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							for (Item core : CORES) player.getInventory().add(new ItemStack(core));
							return 1;
						}))
						.then(Commands.literal("calm").executes(ctx -> {
							Alarm alarm = ALARMS.remove(ctx.getSource().getPlayerOrException().getUUID());
							if (alarm != null) alarm.bar.removeAllPlayers();
							return alarm != null ? 1 : 0;
						})))));
	}

	private static int where(CommandContext<CommandSourceStack> ctx) {
		ServerLevel level = ctx.getSource().getLevel();
		Site site = site(level);
		if (site == null) {
			ctx.getSource().sendFailure(Component.literal("No anchor core in this level."));
			return 0;
		}
		Data data = Data.get(level);
		BlockPos spot = data.spot;
		ctx.getSource().sendSuccess(() -> Component.literal(spot == null ? "Level " + site.level + ": not worked out yet."
				: "Level " + site.level + ": " + spot.toShortString() + (data.placed ? ", placed" : ", not placed yet")
						+ (data.taken ? ", taken" : "")), false);
		return spot == null ? 0 : 1;
	}

	/** For tests: where a level's core lies, or null before anyone has been there. */
	public static BlockPos spot(ServerLevel level) {
		return Data.get(level).spot;
	}

	/** What a level remembers of its core. */
	static final class Data extends SavedData {
		static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
				BlockPos.CODEC.optionalFieldOf("spot").forGetter(d -> Optional.ofNullable(d.spot)),
				Codec.BOOL.optionalFieldOf("placed", false).forGetter(d -> d.placed),
				Codec.BOOL.optionalFieldOf("taken", false).forGetter(d -> d.taken)).apply(i, Data::new));
		static final SavedDataType<Data> TYPE = new SavedDataType<>(BackroomsMod.id("anchor_core"), Data::new, CODEC,
				DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
		BlockPos spot;
		boolean placed, taken;

		Data() {
		}

		Data(Optional<BlockPos> spot, boolean placed, boolean taken) {
			this.spot = spot.orElse(null);
			this.placed = placed;
			this.taken = taken;
		}

		static Data get(ServerLevel level) {
			return level.getDataStorage().computeIfAbsent(TYPE);
		}
	}
}
