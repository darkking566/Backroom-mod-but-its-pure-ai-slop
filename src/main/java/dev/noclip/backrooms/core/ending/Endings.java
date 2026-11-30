package dev.noclip.backrooms.core.ending;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.core.trip.Pull;
import dev.noclip.backrooms.core.trip.PullState;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * What is left of the endgame after the evil-M.E.G. story was taken out (2026-11-30, docs/1-遊戲玩法/組織與總部維度.md):
 * the Wretch cure, and whether someone is out for good. The old dual ending (contract release, true escape, B2's
 * archive files, the deep override, 398's homecoming) is gone; the new ending is gathering the reality anchor cores
 * (core.anchor.AnchorCores), which sets {@link State#ending()}. Saves keep the attachment's old id, so the cured stay cured.
 */
public final class Endings {
	public record State(boolean cured, String ending) {
		public static final State NONE = new State(false, "");
		public static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.BOOL.optionalFieldOf("cured", false).forGetter(State::cured),
				Codec.STRING.optionalFieldOf("ending", "").forGetter(State::ending)
		).apply(i, State::new));

		public boolean freed() {
			return !ending.isEmpty();
		}
	}

	public static final AttachmentType<State> STATE = AttachmentRegistry.create(BackroomsMod.id("ending_state"),
			builder -> builder.initializer(() -> State.NONE).persistent(State.CODEC).copyOnDeath());

	private Endings() {
	}

	public static void register() {
		registerCommands();
		dev.noclip.backrooms.core.anchor.AnchorCores.register();
	}

	public static State of(ServerPlayer player) {
		return player.getAttachedOrElse(STATE, State.NONE);
	}

	public static boolean isCured(ServerPlayer player) {
		return of(player).cured();
	}

	/** Whether this player is out of the Backrooms for good (an ending reached): the Overworld no longer pulls them back. */
	public static boolean isFree(ServerPlayer player) {
		return of(player).freed();
	}

	/** Marks this player out of the Backrooms for good, by the named ending (core.anchor.AnchorCores). */
	public static void free(ServerPlayer player, String ending) {
		player.setAttached(STATE, new State(of(player).cured(), ending));
		PlayerRpg.applyAttributes(player, PlayerRpg.get(player));
	}

	/** Permanently cures the player's Wretch cycle, clearing rejection and healing to full (max health stays halved). */
	public static void cure(ServerPlayer player) {
		State cur = of(player);
		if (!cur.cured()) {
			player.setAttached(STATE, new State(true, cur.ending()));
		}
		Pull.set(player, PullState.NONE);
		PlayerRpg.applyAttributes(player, PlayerRpg.get(player));
		player.removeEffect(MobEffects.HUNGER);
		player.removeEffect(MobEffects.WEAKNESS);
		player.removeEffect(MobEffects.DARKNESS);
		player.removeEffect(MobEffects.NAUSEA);
		player.heal(player.getMaxHealth());
		PlayerRpg.restoreSanity(player, 100.0F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.ending.cured").withStyle(ChatFormatting.GREEN));
	}

	/** Teleports a freed player safely back to the real Overworld (spawn point). */
	public static void sendToRealOverworld(ServerPlayer player) {
		ServerLevel overworld = player.level().getServer().overworld();
		BlockPos spawnPos = player.adjustSpawnLocation(overworld, overworld.getRespawnData().pos());
		overworld.getChunk(spawnPos);
		player.stopRiding();
		player.resetFallDistance();
		player.teleport(new TeleportTransition(overworld, Vec3.atBottomCenterOf(spawnPos), Vec3.ZERO, 0, 0, TeleportTransition.PLAY_PORTAL_SOUND));
	}

	private static void registerCommands() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> {
			// Someone who reached an ending in an older world can still go home.
			dispatcher.register(Commands.literal("meg")
					.then(Commands.literal("ending")
							.then(Commands.literal("home").executes(ctx -> {
								ServerPlayer p = ctx.getSource().getPlayerOrException();
								if (!isFree(p)) {
									p.sendSystemMessage(Component.translatable("message.noclip_backrooms.ending.not_free").withStyle(ChatFormatting.RED));
									return 0;
								}
								sendToRealOverworld(p);
								return 1;
							}))));

			dispatcher.register(Commands.literal("backrooms")
					.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
					.then(Commands.literal("ending")
							.then(Commands.literal("status").executes(ctx -> {
								ServerPlayer p = ctx.getSource().getPlayerOrException();
								State s = of(p);
								ctx.getSource().sendSuccess(() -> Component.literal(String.format(
										"Ending state: cured=%s, ending='%s'", s.cured(), s.ending())), false);
								return 1;
							}))
							.then(Commands.literal("cure").executes(ctx -> {
								cure(ctx.getSource().getPlayerOrException());
								return 1;
							}))
							.then(Commands.literal("reset").executes(ctx -> {
								ServerPlayer p = ctx.getSource().getPlayerOrException();
								p.setAttached(STATE, State.NONE);
								PlayerRpg.applyAttributes(p, PlayerRpg.get(p));
								ctx.getSource().sendSuccess(() -> Component.literal("Reset ending state."), false);
								return 1;
							}))));
		});
	}
}
