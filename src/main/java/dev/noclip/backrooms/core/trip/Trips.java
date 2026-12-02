package dev.noclip.backrooms.core.trip;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.Home;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.floors.FloorRun;
import dev.noclip.backrooms.core.floors.Floors;
import dev.noclip.backrooms.core.locker.Lockers;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A trip into the Backrooms and back (docs/1-遊戲玩法/README.md, "死亡" and "安頓與撤離"):
 * <ul>
 * <li>settling at a base (a cot in a settlement) marks that base for extraction ({@code /meg extract}, offered in chat
 * when they settle) and holds out until pickup arrives (core.trip.Extraction). Settling no longer sets a respawn point
 * inside temporary dynamic dimensions;</li>
 * <li>dying in the Backrooms follows Foxlin rules ({@link BackroomsDeath}): with living teammates, enter spectator mode
 * without dropping items and revive with fireworks when a teammate reaches the next level; solo death or team wipe
 * drops/loses items and returns to the M.E.G. institute (or fresh Level 0 on first trip);</li>
 * <li>dying outside the Backrooms, once they have been in, means falling back into Level 0 (the team's stretch of it,
 * core.trip.Expedition), and M.E.G. puts what they carried in their locker at the institute (core.locker.Lockers);
 * someone who has never been in dies as the Overworld has it;</li>
 * <li>getting out takes them to the M.E.G. institute in the Frontrooms (core.Home), with a mission report.</li>
 * </ul>
 */
public final class Trips {
	/**
	 * The organisation whose headquarters the player last settled in, in a bed there (the user, 2026-12-01): dying in
	 * the Backrooms, they wake there instead of in the level they died in. Kept through death and every trip.
	 */
	public static final AttachmentType<String> HOME_ORG = AttachmentRegistry.create(BackroomsMod.id("home_org"),
			builder -> builder.persistent(Codec.STRING).copyOnDeath());
	/** Sends a player to an organisation's headquarters (set by the headquarters); false if it cannot. */
	private static java.util.function.BiPredicate<ServerPlayer, String> orgHome = (player, org) -> false;

	public static void setOrgHome(java.util.function.BiPredicate<ServerPlayer, String> home) {
		orgHome = home;
	}

	/** Wakes the player in the headquarters they last settled in; false if none, or if that organisation has cut them off. */
	public static boolean wakeAtHome(ServerPlayer player) {
		String org = player.getAttached(HOME_ORG);
		if (org == null || dev.noclip.backrooms.core.org.Orgs.standing(player).banned(org)) return false;
		return orgHome.test(player, org);
	}

	/** Where the player settled in the Backrooms for this trip (used only for extraction &amp; base checks, never respawn). */
	public static final AttachmentType<Settled> SETTLED = AttachmentRegistry.create(BackroomsMod.id("trip_settled"),
			builder -> builder.persistent(Settled.CODEC).copyOnDeath());
	/** Where this trip came into the Backrooms. */
	public static final AttachmentType<Entry> ENTRY = AttachmentRegistry.create(BackroomsMod.id("trip_entry"),
			builder -> builder.persistent(Entry.CODEC).copyOnDeath());
	/** How near the cot M.E.G. still counts the player as at their base. */
	static final double AT_BASE = 8.0;
	static final int SETTLE_XP = 50;
	/** Walking out alive: this much, and this much more for every floor of the trip. */
	static final int ESCAPE_XP = 30, ESCAPE_XP_PER_FLOOR = 20;

	public record Settled(String dimension, BlockPos pos) {
		static final Codec<Settled> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("dimension").forGetter(Settled::dimension),
				BlockPos.CODEC.fieldOf("pos").forGetter(Settled::pos)).apply(i, Settled::new));

		ResourceKey<Level> dimensionKey() {
			return ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimension));
		}

		LevelData.RespawnData asRespawnData() {
			return LevelData.RespawnData.of(dimensionKey(), pos, 0.0F, 0.0F);
		}
	}

	public record Entry(String dimension, BlockPos pos, float yaw) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("dimension").forGetter(Entry::dimension),
				BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
				Codec.FLOAT.optionalFieldOf("yaw", 0.0F).forGetter(Entry::yaw)).apply(i, Entry::new));
	}

	private Trips() {
	}

	public static void register() {
		Relics.register();
		BackroomsDeath.register();
		// Dying outside the Backrooms once they have been in: M.E.G. collects what they carried.
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer player && Home.isHome(player.level().dimension()) && Home.entered(player)
					&& !(dev.noclip.backrooms.core.ending.Endings.isFree(player) && player.level().dimension() == Level.OVERWORLD)
					&& !((ServerLevel) player.level()).getGameRules().get(GameRules.KEEP_INVENTORY)) {
				int taken = Lockers.collect(player);
				if (taken > 0) player.sendSystemMessage(Component.translatable("message.noclip_backrooms.trip.relics", taken).withStyle(ChatFormatting.GRAY));
			}
			return true;
		});
		// Asked of the body left behind (whose records are complete before attachments finish copying).
		ServerPlayerEvents.AFTER_RESPAWN.register((old, player, alive) -> {
			if (alive) return;
			if (Home.inBackrooms(old.level().dimension())) {
				// Reached only on solo death or full team wipe (partial multiplayer deaths enter spectator mode).
				player.removeAttached(SETTLED);
				player.removeAttached(ENTRY);
				player.removeAttached(Relics.AT);
				Floors.endTrip(old);
				Floors.endTrip(player);
				// They wake in the level they died in (the user, 2026-11-30: no way to the institute for now).
				String level = Floors.key(old.level());
				String stretch = old.level().dimension().identifier().getPath();
				MinecraftServer server = player.level().getServer();
				server.schedule(new TickTask(server.getTickCount(), () -> {
					if (player.isRemoved() || player.hasDisconnected() || !player.isAlive()) return;
					Floors.endTrip(player);
					BackroomsDeath.wakeIn(player, level, stretch);
				}));
			} else if (Home.entered(old) && !(dev.noclip.backrooms.core.ending.Endings.isFree(old) && old.level().dimension() == Level.OVERWORLD)) {
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.trip.fell_back").withStyle(ChatFormatting.DARK_RED));
				LevelExits.fallInto(player, "0");
			}
		});
		Floors.onArrive((player, level, run, newLevel) -> {
			if (run.floor() == 1) {
				player.setAttached(ENTRY, new Entry(player.level().dimension().identifier().toString(), player.blockPosition(), player.getYRot()));
			}
		});
		Floors.onHome(Trips::cameHome);
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> {
			dispatcher.register(Commands.literal("meg").then(Commands.literal("extract")
					.executes(ctx -> extract(ctx.getSource().getPlayerOrException()) ? 1 : 0)));
			dispatcher.register(Commands.literal("meg").then(Commands.literal("relics")
					.executes(ctx -> Relics.tell(ctx.getSource().getPlayerOrException()) ? 1 : 0)));
			dispatcher.register(Commands.literal("backrooms").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
					.then(Commands.literal("extract").then(Commands.literal("now").executes(ctx -> {
						Extraction.finishNow(ctx.getSource().getPlayerOrException());
						return 1;
					}))));
		});
	}

	static boolean inBackrooms(ResourceKey<Level> dimension) {
		return Home.inBackrooms(dimension);
	}

	/** Whether the player has settled at a Backrooms base during this trip (for calling extraction). */
	public static boolean settled(ServerPlayer player) {
		Settled spot = player.getAttached(SETTLED);
		return spot != null && inBackrooms(spot.dimensionKey());
	}

	/** The player's currently settled Backrooms base spot, or {@code null}. */
	public static LevelData.@Nullable RespawnData settledSpot(ServerPlayer player) {
		Settled spot = player.getAttached(SETTLED);
		return spot == null ? null : spot.asRespawnData();
	}

	/** Settling at a base: unlocks M.E.G. extraction from this outpost without altering vanilla respawn points. */
	public static void settle(ServerPlayer player, LevelData.RespawnData spot) {
		Settled before = player.getAttached(SETTLED);
		String beforeKey = before == null ? null : BackroomsDimensions.key(before.dimensionKey());
		String nextKey = BackroomsDimensions.key(spot.dimension());
		boolean elsewhere = beforeKey == null || !beforeKey.equals(nextKey);
		player.setAttached(SETTLED, new Settled(spot.dimension().identifier().toString(), spot.pos()));
		if (elsewhere) PlayerRpg.grantXp(player, SETTLE_XP);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.trip.extract_offer").withStyle(ChatFormatting.GRAY)
				.append(" ")
				.append(Component.translatable("message.noclip_backrooms.trip.extract_button").withStyle(style -> style
						.withColor(ChatFormatting.GREEN)
						.withClickEvent(new ClickEvent.RunCommand("/meg extract"))
						.withHoverEvent(new HoverEvent.ShowText(Component.translatable("message.noclip_backrooms.trip.extract_hover"))))));
	}

	/** A settled player calls their base's people for a pickup, and holds out at the base until it comes. */
	public static boolean extract(ServerPlayer player) {
		Settled base = player.getAttached(SETTLED);
		if (!inBackrooms(player.level().dimension()) || base == null) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.trip.extract_not_settled"));
			return false;
		}
		if (!base.dimensionKey().equals(player.level().dimension()) || !player.blockPosition().closerThan(base.pos(), AT_BASE)) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.trip.extract_too_far"));
			return false;
		}
		return Extraction.start(player, Vec3.atBottomCenterOf(base.pos()), AT_BASE + 4);
	}

	/** Out of the Backrooms alive, however they got out. */
	private static void cameHome(ServerPlayer player, FloorRun run) {
		player.removeAttached(SETTLED);
		player.removeAttached(ENTRY);
		player.removeAttached(Relics.AT);
		// The first time anyone gets out, the team's M.E.G. cycle starts (the days count from then on).
		dev.noclip.backrooms.core.quota.Quota.onHome(player);
		PlayerRpg.grantXp(player, ESCAPE_XP + ESCAPE_XP_PER_FLOOR * run.floor());
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.trip.home", run.floor()).withStyle(ChatFormatting.GRAY));
		dev.noclip.backrooms.core.radio.Radio.issue(player);
		Report.send(player, run);
	}
}
