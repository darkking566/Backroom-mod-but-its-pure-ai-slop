package dev.noclip.backrooms.core.trip;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.Home;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.field.Evidence;
import dev.noclip.backrooms.core.field.FieldKit;
import dev.noclip.backrooms.core.floors.FloorRun;
import dev.noclip.backrooms.core.floors.Floors;
import dev.noclip.backrooms.core.locker.RelayService;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Foxlin-style Backrooms death &amp; revival (docs/1-遊戲玩法/README.md, "死亡"):
 * <ul>
 *   <li><b>Multiplayer with living teammates</b>: fatal blows do not drop items; the downed player enters
 *       {@link GameType#SPECTATOR} following a living teammate's camera. When a living teammate advances to the next
 *       Backrooms level, all downed spectators revive beside them with celebratory fireworks and their inventory
 *       intact. If a living teammate extracts back to the M.E.G. institute, downed spectators return home with them.</li>
 *   <li><b>Solo death or full team wipe</b> (no living teammates left in the Backrooms): counts as a wipe—carried
 *       items drop/are lost (except Safebox, mapping beacons, keepInventory, or single-trip Gear Insurance rescued to
 *       the institute locker), no spectator mode, and wiped players wake in the level they died in, somewhere else in
 *       it (the user, 2026-11-30: there is no way to the institute for now).</li>
 * </ul>
 */
public final class BackroomsDeath {
	public static final String CELEBRATION_FIREWORK_TAG = "noclip_revive_firework";

	public record DownedState(String previousMode) {
		static final Codec<DownedState> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.optionalFieldOf("previous_mode", GameType.SURVIVAL.getName()).forGetter(DownedState::previousMode))
				.apply(i, DownedState::new));

		GameType gameType() {
			GameType type = GameType.byName(previousMode, GameType.SURVIVAL);
			return type == GameType.SPECTATOR ? GameType.SURVIVAL : type;
		}
	}

	public static final AttachmentType<DownedState> DOWNED = AttachmentRegistry.create(
			BackroomsMod.id("backrooms_downed"),
			builder -> builder.persistent(DownedState.CODEC).copyOnDeath());

	private BackroomsDeath() {
	}

	public static void register() {
		// Celebratory revival fireworks never injure players or mobs.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (source.getDirectEntity() instanceof FireworkRocketEntity fw && fw.entityTags().contains(CELEBRATION_FIREWORK_TAG)) {
				return false;
			}
			return true;
		});

		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer player)) return true;
			if (!Home.inBackrooms(player.level().dimension())) return true;
			return onFatalDamageInBackrooms(player);
		});

		ServerTickEvents.END_SERVER_TICK.register(BackroomsDeath::tickSpectators);

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.getPlayer();
			if (!isDowned(player)) return;
			server.schedule(new TickTask(server.getTickCount() + 1, () -> {
				if (player.isRemoved() || player.hasDisconnected() || !isDowned(player)) return;
				List<ServerPlayer> alive = livingTeammates(server, player);
				if (alive.isEmpty()) {
					restoreFromSpectator(player);
					Floors.endTrip(player);
					String level = Floors.key(player.level());
					wakeIn(player, level, player.level().dimension().identifier().getPath());
				} else {
					attachSpectatorCamera(player, pickTarget(player, alive));
				}
			}));
		});

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			dispatcher.register(Commands.literal("meg")
					.then(Commands.literal("spectate").executes(ctx -> cycleSpectateTarget(ctx.getSource().getPlayerOrException()) ? 1 : 0)));
		});
	}

	public static boolean isDowned(ServerPlayer player) {
		return player.hasAttached(DOWNED);
	}

	/** All online players currently alive (non-downed, non-spectator) inside the Backrooms, excluding {@code exclude}. */
	public static List<ServerPlayer> livingTeammates(MinecraftServer server, @Nullable ServerPlayer exclude) {
		List<ServerPlayer> out = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p == exclude || p.isRemoved() || p.hasDisconnected() || !p.isAlive()) continue;
			if (isDowned(p) || p.isSpectator()) continue;
			if (Home.inBackrooms(p.level().dimension())) out.add(p);
		}
		return out;
	}

	/** All currently downed spectators on {@code server}, excluding {@code exclude}. */
	public static List<ServerPlayer> downedPlayers(MinecraftServer server, @Nullable ServerPlayer exclude) {
		List<ServerPlayer> out = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p == exclude || p.isRemoved() || p.hasDisconnected()) continue;
			if (isDowned(p)) out.add(p);
		}
		return out;
	}

	/**
	 * Handles a fatal blow inside the Backrooms.
	 * Returns {@code false} to cancel vanilla death (partial multiplayer death -> spectator, keep items),
	 * or {@code true} to allow vanilla death (solo death or full team wipe -> drop items &amp; respawn).
	 */
	private static boolean onFatalDamageInBackrooms(ServerPlayer player) {
		if (isDowned(player)) {
			player.setHealth(player.getMaxHealth());
			return false;
		}
		MinecraftServer server = player.level().getServer();
		List<ServerPlayer> alive = livingTeammates(server, player);
		if (!alive.isEmpty()) {
			enterSpectator(player, alive);
			return false;
		}
		handleWipe(server, player);
		return true;
	}

	/** Puts {@code player} into Foxlin-style spectator mode without dropping any items. */
	public static void enterSpectator(ServerPlayer player, List<ServerPlayer> alive) {
		Evidence.takeBackBeacons(player);
		Extraction.cancel(player);
		GameType previous = player.gameMode.getGameModeForPlayer();
		if (previous == GameType.SPECTATOR) previous = GameType.SURVIVAL;
		player.setAttached(DOWNED, new DownedState(previous.getName()));

		player.stopRiding();
		player.resetFallDistance();
		player.clearFire();
		player.removeAllEffects();
		player.setHealth(player.getMaxHealth());
		if (player.getFoodData().getFoodLevel() < 6) {
			player.getFoodData().setFoodLevel(6);
		}
		player.setGameMode(GameType.SPECTATOR);

		ServerPlayer target = pickTarget(player, alive);
		attachSpectatorCamera(player, target);

		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.PLAYER_DEATH, SoundSource.PLAYERS, 1.0F, 0.85F);
		sendTitle(player,
				Component.translatable("title.noclip_backrooms.death.downed").withStyle(ChatFormatting.RED),
				Component.translatable("subtitle.noclip_backrooms.death.spectating").withStyle(ChatFormatting.GRAY));
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.death.downed_chat").withStyle(ChatFormatting.YELLOW));
		for (ServerPlayer mate : alive) {
			mate.sendSystemMessage(Component.translatable("message.noclip_backrooms.death.teammate_downed", player.getDisplayName())
					.withStyle(ChatFormatting.RED));
		}
	}

	/** Solo death or final surviving teammate dying: team wipe. */
	private static void handleWipe(MinecraftServer server, ServerPlayer lastStanding) {
		List<ServerPlayer> downed = downedPlayers(server, lastStanding);
		boolean keepInventory = ((ServerLevel) lastStanding.level()).getGameRules().get(GameRules.KEEP_INVENTORY);
		boolean wasTeam = !downed.isEmpty();

		// Claim insurance for the dying player before vanilla dropAll runs.
		if (!keepInventory) {
			RelayService.claimInsurance(lastStanding);
		}
		// End the dying player's trip BEFORE copyOnDeath runs so respawning into the institute is not treated as an alive escape.
		Floors.endTrip(lastStanding);
		if (wasTeam) {
			lastStanding.sendSystemMessage(Component.translatable("message.noclip_backrooms.death.team_wipe").withStyle(ChatFormatting.DARK_RED));
		} else {
			lastStanding.sendSystemMessage(Component.translatable("message.noclip_backrooms.death.solo_wipe").withStyle(ChatFormatting.DARK_RED));
		}

		// Wipe every previously downed spectator as well: their kept gear is now lost (unless insured/keepInventory).
		for (ServerPlayer spec : downed) {
			restoreFromSpectator(spec);
			if (!keepInventory && !RelayService.claimInsurance(spec)) {
				clearInventoryExceptBeacon(spec);
			}
			spec.removeAttached(Trips.SETTLED);
			spec.removeAttached(Trips.ENTRY);
			spec.removeAttached(Relics.AT);
			spec.sendSystemMessage(Component.translatable("message.noclip_backrooms.death.team_wipe").withStyle(ChatFormatting.DARK_RED));
			Floors.endTrip(spec);
			String level = Floors.key(lastStanding.level());
			String stretch = lastStanding.level().dimension().identifier().getPath();
			server.schedule(new TickTask(server.getTickCount(), () -> {
				if (spec.isRemoved() || spec.hasDisconnected()) return;
				wakeIn(spec, level, stretch);
			}));
		}
	}

	/**
	 * After a solo death or a team wipe: the player wakes somewhere else in the level they died in, in the same stretch
	 * if it is still open (the user, 2026-11-30). Outside the Backrooms, or if that level cannot be opened, Level 0.
	 */
	public static void wakeIn(ServerPlayer player, @Nullable String level, @Nullable String stretch) {
		// Settled with an organisation: its headquarters (the user, 2026-12-01).
		if (Trips.wakeAtHome(player)) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.death.woke_at_home").withStyle(ChatFormatting.DARK_GRAY));
			return;
		}
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.death.woke_same_level").withStyle(ChatFormatting.DARK_GRAY));
		if (level != null && LevelExits.fallInto(player, level, stretch)) return;
		LevelExits.fallInto(player, "0");
	}

	/**
	 * Called when a living teammate transitions to another Backrooms level: every downed spectator revives beside them
	 * in the new level with celebratory fireworks and their inventory intact.
	 */
	public static void onTeammateReachedNextLevel(ServerPlayer pioneer, ServerLevel newLevel, String levelKey, FloorRun run) {
		if (isDowned(pioneer)) return;
		MinecraftServer server = pioneer.level().getServer();
		List<ServerPlayer> downed = downedPlayers(server, pioneer);
		if (downed.isEmpty()) return;
		reviveAll(pioneer, newLevel, levelKey, run, downed);
	}

	/** Revives the given downed spectators at {@code pioneer}'s position in {@code newLevel} and launches fireworks. */
	public static int reviveAll(ServerPlayer pioneer, ServerLevel newLevel, String levelKey, FloorRun run, List<ServerPlayer> downed) {
		int count = 0;
		for (ServerPlayer spec : downed) {
			if (spec.isRemoved() || spec.hasDisconnected()) continue;
			restoreFromSpectator(spec);
			spec.teleportTo(newLevel, pioneer.getX(), pioneer.getY(), pioneer.getZ(), Set.of(), pioneer.getYRot(), 0.0F, true);
			spec.setDeltaMovement(Vec3.ZERO);
			spec.resetFallDistance();
			spec.setAttached(Floors.RUN, run);
			spawnReviveFireworks(newLevel, pioneer.position());
			sendTitle(spec,
					Component.translatable("title.noclip_backrooms.death.revived").withStyle(ChatFormatting.GREEN),
					Component.translatable("subtitle.noclip_backrooms.death.revived_level", levelKey).withStyle(ChatFormatting.GOLD));
			spec.sendSystemMessage(Component.translatable("message.noclip_backrooms.death.revived_chat", levelKey)
					.withStyle(ChatFormatting.GREEN));
			count++;
		}
		if (count > 0) {
			pioneer.sendSystemMessage(Component.translatable("message.noclip_backrooms.death.teammates_revived", count)
					.withStyle(ChatFormatting.GREEN));
		}
		return count;
	}

	/** Called when a living teammate extracts/returns home to M.E.G.: downed spectators return home alive with their items. */
	public static void onTeammateReturnedHome(ServerPlayer survivor) {
		if (isDowned(survivor)) return;
		MinecraftServer server = survivor.level().getServer();
		List<ServerPlayer> downed = downedPlayers(server, survivor);
		for (ServerPlayer spec : downed) {
			restoreFromSpectator(spec);
			spec.sendSystemMessage(Component.translatable("message.noclip_backrooms.death.extracted_with_team")
					.withStyle(ChatFormatting.GREEN));
			server.schedule(new TickTask(server.getTickCount(), () -> {
				if (!spec.isRemoved() && !spec.hasDisconnected()) Home.send(spec);
			}));
		}
	}

	/** Launches colorful zero-damage celebratory fireworks when a downed teammate revives on the next level. */
	public static void spawnReviveFireworks(ServerLevel level, Vec3 at) {
		int[][] palettes = {
				{0xFFD700, 0xFF6B35},
				{0x00E5FF, 0x7CFF6B},
				{0xFF4FBF, 0xFFF3B0}
		};
		FireworkExplosion.Shape[] shapes = {
				FireworkExplosion.Shape.STAR,
				FireworkExplosion.Shape.LARGE_BALL,
				FireworkExplosion.Shape.BURST
		};
		for (int i = 0; i < palettes.length; i++) {
			double angle = i * (Math.PI * 2.0 / palettes.length);
			double x = at.x + Math.cos(angle) * 0.7;
			double y = at.y + 1.2;
			double z = at.z + Math.sin(angle) * 0.7;
			ItemStack rocketStack = new ItemStack(Items.FIREWORK_ROCKET);
			FireworkExplosion explosion = new FireworkExplosion(
					shapes[i],
					IntList.of(palettes[i]),
					IntList.of(0xFFFFFF),
					true,
					true);
			rocketStack.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(explosion)));
			FireworkRocketEntity rocket = new FireworkRocketEntity(level, x, y, z, rocketStack);
			level.addFreshEntity(rocket);
			// Rule: add tag AFTER adding entity to world.
			rocket.addTag(CELEBRATION_FIREWORK_TAG);
		}
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	private static void tickSpectators(MinecraftServer server) {
		if (server.getTickCount() % 10 != 0) return;
		List<ServerPlayer> downed = downedPlayers(server, null);
		if (downed.isEmpty()) return;
		List<ServerPlayer> alive = livingTeammates(server, null);
		if (alive.isEmpty()) {
			// If living teammates are already outside the Backrooms (e.g. left via command), the spectators wake up.
			boolean anyoneAtHome = server.getPlayerList().getPlayers().stream()
					.anyMatch(p -> !isDowned(p) && Home.isHome(p.level().dimension()));
			if (anyoneAtHome) {
				for (ServerPlayer spec : downed) {
					restoreFromSpectator(spec);
					wakeIn(spec, Floors.key(spec.level()), spec.level().dimension().identifier().getPath());
				}
			}
			return;
		}
		for (ServerPlayer spec : downed) {
			if (spec.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) {
				spec.setGameMode(GameType.SPECTATOR);
			}
			Entity cam = spec.getCamera();
			if (!(cam instanceof ServerPlayer target) || !alive.contains(target)) {
				attachSpectatorCamera(spec, pickTarget(spec, alive));
			} else if (spec.level() != target.level()) {
				attachSpectatorCamera(spec, target);
			}
		}
	}

	private static boolean cycleSpectateTarget(ServerPlayer player) {
		if (!isDowned(player)) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.death.not_spectating").withStyle(ChatFormatting.GRAY));
			return false;
		}
		List<ServerPlayer> alive = livingTeammates(player.level().getServer(), player);
		if (alive.isEmpty()) return false;
		Entity current = player.getCamera();
		int idx = current instanceof ServerPlayer sp ? alive.indexOf(sp) : -1;
		ServerPlayer next = alive.get((idx + 1) % alive.size());
		attachSpectatorCamera(player, next);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.death.watching", next.getDisplayName())
				.withStyle(ChatFormatting.AQUA));
		return true;
	}

	private static ServerPlayer pickTarget(ServerPlayer spectator, List<ServerPlayer> alive) {
		for (ServerPlayer mate : alive) {
			if (mate.level() == spectator.level()) return mate;
		}
		return alive.getFirst();
	}

	private static void attachSpectatorCamera(ServerPlayer spectator, ServerPlayer target) {
		if (spectator.level() != target.level()) {
			spectator.teleportTo((ServerLevel) target.level(), target.getX(), target.getY(), target.getZ(),
					Set.of(), target.getYRot(), target.getXRot(), true);
		}
		spectator.setCamera(target);
	}

	private static void restoreFromSpectator(ServerPlayer player) {
		DownedState state = player.getAttached(DOWNED);
		player.removeAttached(DOWNED);
		player.setCamera(player);
		GameType mode = state == null ? GameType.SURVIVAL : state.gameType();
		player.setGameMode(mode);
		player.clearFire();
		player.removeAllEffects();
		player.setHealth(player.getMaxHealth());
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(5.0F);
		player.resetFallDistance();
	}

	private static void clearInventoryExceptBeacon(ServerPlayer player) {
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.isEmpty() && !stack.is(FieldKit.BEACON)) {
				inv.setItem(i, ItemStack.EMPTY);
			}
		}
	}

	private static void sendTitle(ServerPlayer player, Component title, Component subtitle) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
		player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
		player.connection.send(new ClientboundSetTitleTextPacket(title));
	}
}
