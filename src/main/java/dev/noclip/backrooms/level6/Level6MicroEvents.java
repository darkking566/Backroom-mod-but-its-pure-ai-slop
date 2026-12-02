package dev.noclip.backrooms.level6;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Batch B14: Level 6 positional 3-tier soundscape + the 12 documented micro-events
 * (docs/5-樓層/012-Level6-熄燈.md Section 7), complementing B06/B08/B09/B13 events:
 * <ul>
 *   <li>#1 Tar Valve Twist (right-click {@code L6_TAR_VALVE_STATION})</li>
 *   <li>#3 Wall-Feeling Hollow Stash &amp; Chalk Arrows (sneak + right-click concrete/anechoic walls)</li>
 *   <li>#4 Ceiling Dead Lamp Shatter behind player in Middle tier</li>
 *   <li>#5 Distant False Tundra Birdcall in Upper tier</li>
 *   <li>#6 Sudden Ear Static Burst in Middle tier</li>
 *   <li>#7 Overnight Corridor Shift audio/atmosphere cue</li>
 *   <li>#10 Microsleep Heavy Eyelids (low sanity &lt; 45 or long stay; 0.8s blackout + slight forward nudge)</li>
 *   <li>#12 The Only Invisible Person (sanity &lt; 35: rapid footsteps &amp; warm breath behind player)</li>
 * </ul>
 */
final class Level6MicroEvents {
	private static final Map<UUID, Integer> STAY_SECONDS = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> VALVE_COOLDOWN = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> WALL_FEEL_COOLDOWN = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> NEXT_MICRO_TICK = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> LAST_AMBIENT_KIND = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> LAST_MICRO_KIND = ServerState.track(new HashMap<>());

	private Level6MicroEvents() {
	}

	/** Pure testable microsleep trigger condition (Fandom: low sanity &lt; 45 or extended dark stay &gt;= 240s). */
	public static boolean shouldTriggerMicrosleep(float sanity, int staySeconds) {
		return sanity < 45.0F || staySeconds >= 240;
	}

	/** Pure testable invisible-person trigger condition (Wikidot: sanity &lt; 35 underground). */
	public static boolean shouldTriggerInvisiblePerson(float sanity, Level6Layout.Tier tier) {
		return sanity < 35.0F && tier != Level6Layout.Tier.UPPER;
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Level6MicroEvents::tick);

		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) {
				return InteractionResult.PASS;
			}
			if (!(world instanceof ServerLevel sl) || !Level6.is(sl)) return InteractionResult.PASS;

			BlockPos pos = hit.getBlockPos();
			var state = sl.getBlockState(pos);
			long now = sl.getGameTime();

			// #1 Tar Valve Twist
			if (state.is(Level6Blocks.L6_TAR_VALVE_STATION)) {
				Long cd = VALVE_COOLDOWN.get(sp.getUUID());
				if (cd != null && now < cd) return InteractionResult.SUCCESS;
				VALVE_COOLDOWN.put(sp.getUUID(), now + 240);

				sl.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.85F, 0.5F);
				if (sp.isShiftKeyDown()) {
					// Careful listening avoids pressure spray
					giveItem(sp, "crude_fuel_can");
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.micro.tar_valve_clean")
							.withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
				} else {
					sp.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 55, 0));
					giveItem(sp, "scrap_metal");
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.micro.tar_valve_spray")
							.withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
				}
				return InteractionResult.SUCCESS;
			}

			// #3 Wall-Feeling Hollow Stash & Chalk Arrows (sneaking against corridor walls)
			if (sp.isShiftKeyDown() && (state.is(Level6Blocks.L6_CONCRETE_WAINSCOT) || state.is(Level6Blocks.L6_ANECHOIC_WEDGE))) {
				Long cd = WALL_FEEL_COOLDOWN.get(sp.getUUID());
				if (cd != null && now < cd) return InteractionResult.PASS;
				WALL_FEEL_COOLDOWN.put(sp.getUUID(), now + 300);
				if (sl.getRandom().nextInt(3) == 0) {
					giveItem(sp, "rags");
					sl.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.7F, 0.65F);
					sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.micro.wall_hollow_stash")
							.withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
				} else {
					sl.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.55F, 0.9F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.micro.wall_chalk_arrow")
							.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
	}

	private static void tick(MinecraftServer server) {
		if ((server.getTickCount() % 20) != 0) return;
		ServerLevel l6 = Level6.active(server);
		if (l6 == null) return;
		long now = l6.getGameTime();

		for (ServerPlayer sp : l6.players()) {
			if (sp.isSpectator()) continue;
			Level6Layout.Tier tier = Level6Layout.tierAt(sp.getBlockY());

			// Track continuous stay time (resets if player leaves or drinks almond water / full sanity)
			int stay = STAY_SECONDS.getOrDefault(sp.getUUID(), 0) + 1;
			float sanity = PlayerRpg.get(sp).sanity();
			if (sanity >= 98.0F && stay > 30) stay = 0;
			STAY_SECONDS.put(sp.getUUID(), stay);

			// 1) Tier-specific positional ambient soundscape (every ~12s)
			if ((server.getTickCount() % 240) == 0) {
				playTierAmbience(l6, sp, tier);
			}

			// 2) Periodic micro-events (every 30..55s per player)
			Long nextTick = NEXT_MICRO_TICK.get(sp.getUUID());
			if (nextTick == null) {
				NEXT_MICRO_TICK.put(sp.getUUID(), now + 400 + l6.getRandom().nextInt(400));
				continue;
			}
			if (now < nextTick) continue;
			NEXT_MICRO_TICK.put(sp.getUUID(), now + 600 + l6.getRandom().nextInt(500));

			triggerPeriodicMicroEvent(l6, sp, tier, sanity, stay);
		}
	}

	private static void playTierAmbience(ServerLevel level, ServerPlayer sp, Level6Layout.Tier tier) {
		var rng = level.getRandom();
		double ox = sp.getX() + (rng.nextDouble() - 0.5) * 12.0;
		double oz = sp.getZ() + (rng.nextDouble() - 0.5) * 12.0;
		int prev = LAST_AMBIENT_KIND.getOrDefault(sp.getUUID(), -1);
		int pick = pickNonRepeating(rng.nextInt(3), prev, 3);
		LAST_AMBIENT_KIND.put(sp.getUUID(), pick);

		switch (tier) {
			case UPPER -> {
				var sound = (Level6Events.isBlizzardActive(level.getGameTime()) && pick == 0)
						? Level6Sounds.BLIZZARD_GUST : Level6Sounds.TUNDRA_WIND;
				level.playSound(null, ox, sp.getY() + 2.0, oz,
						sound, SoundSource.AMBIENT, 0.52F, 0.85F + rng.nextFloat() * 0.3F);
			}
			case MIDDLE -> {
				int lz = Level6Layout.localCoord(sp.getBlockZ());
				var sound = switch (pick) {
					case 0 -> Level6Sounds.TAR_DRIP;
					case 1 -> (lz >= 96 ? Level6Sounds.ANECHOIC_HUM : Level6Sounds.PIPE_GROAN);
					default -> Level6Sounds.PIPE_GROAN;
				};
				level.playSound(null, ox, sp.getY() + 1.0, oz,
						sound, SoundSource.AMBIENT, 0.45F, 0.82F + rng.nextFloat() * 0.35F);
			}
			case LOWER -> {
				int lz = Level6Layout.localCoord(sp.getBlockZ());
				var sound = (lz >= 112)
						? (pick == 0 ? Level6Sounds.CATWALK_GROAN : Level6Sounds.OCEAN_DISTANT)
						: (pick == 0 ? Level6Sounds.TAR_DRIP : Level6Sounds.CATWALK_GROAN);
				level.playSound(null, ox, sp.getY(), oz, sound, SoundSource.AMBIENT, 0.60F, 0.85F + rng.nextFloat() * 0.28F);
			}
		}
	}

	/** Pure anti-repetition selector: ensures consecutive cues never pick the exact same index. */
	static int pickNonRepeating(int rawRoll, int previous, int poolSize) {
		if (poolSize <= 1) return 0;
		int pick = Math.floorMod(rawRoll, poolSize);
		return (pick == previous) ? (pick + 1) % poolSize : pick;
	}

	private static void triggerPeriodicMicroEvent(ServerLevel level, ServerPlayer sp,
			Level6Layout.Tier tier, float sanity, int staySeconds) {
		var rng = level.getRandom();

		// #10 Microsleep heavy eyelids (Fandom)
		if (!sp.isCreative() && shouldTriggerMicrosleep(sanity, staySeconds) && rng.nextInt(3) == 0) {
			sp.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 18, 0, true, false));
			Vec3 forward = sp.getLookAngle().multiply(0.18, 0.0, 0.18);
			sp.push(forward.x, 0.0, forward.z);
			level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), Level6Sounds.BREATH_CLOSE, SoundSource.PLAYERS, 0.6F, 0.85F);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.micro.microsleep")
					.withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
			return;
		}

		// #12 The Only Invisible Person (Wikidot, sanity < 35 underground)
		if (shouldTriggerInvisiblePerson(sanity, tier) && rng.nextInt(3) == 0) {
			Vec3 behind = sp.position().subtract(sp.getLookAngle().scale(1.6));
			level.playSound(null, behind.x, sp.getY(), behind.z, Level6Sounds.BREATH_CLOSE, SoundSource.AMBIENT, 0.85F, 0.78F);
			level.playSound(null, behind.x, sp.getY(), behind.z, SoundEvents.STONE_STEP, SoundSource.AMBIENT, 0.7F, 0.9F);
			level.sendParticles(ParticleTypes.SMOKE, behind.x, sp.getY() + 0.1, behind.z, 6, 0.25, 0.05, 0.25, 0.01);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.micro.invisible_person")
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
			return;
		}

		// #5 Distant False Tundra Birdcall (Upper tier)
		if (tier == Level6Layout.Tier.UPPER) {
			double bx = sp.getX() + (rng.nextBoolean() ? 14 : -14);
			double bz = sp.getZ() + (rng.nextBoolean() ? 14 : -14);
			level.playSound(null, bx, sp.getY() + 4.0, bz, Level6Sounds.FALSE_BIRDCALL, SoundSource.AMBIENT, 0.75F, 0.95F);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.micro.false_birdcall")
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
			return;
		}

		// Middle / Lower tier events: #4 Dead Lamp Shatter, #6 Ear Static, #7 Overnight Wall Shift (anti-repeating!)
		int prevMicro = LAST_MICRO_KIND.getOrDefault(sp.getUUID(), -1);
		int roll = pickNonRepeating(rng.nextInt(3), prevMicro, 3);
		LAST_MICRO_KIND.put(sp.getUUID(), roll);
		if (roll == 0) {
			Vec3 behind = sp.position().subtract(sp.getLookAngle().scale(2.0));
			level.playSound(null, behind.x, sp.getY() + 1.5, behind.z, Level6Sounds.LAMP_SHATTER, SoundSource.BLOCKS, 0.85F, 0.9F + rng.nextFloat() * 0.25F);
			level.sendParticles(ParticleTypes.CRIT, behind.x, sp.getY() + 1.4, behind.z, 10, 0.35, 0.25, 0.35, 0.08);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.micro.lamp_fall")
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		} else if (roll == 1) {
			level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), Level6Sounds.EAR_STATIC, SoundSource.AMBIENT, 0.65F, 0.9F + rng.nextFloat() * 0.25F);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.micro.ear_static")
					.withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
		} else {
			level.playSound(null, sp.getX() + 6, sp.getY(), sp.getZ() - 6, Level6Sounds.WALL_SHIFT, SoundSource.BLOCKS, 0.55F, 0.85F + rng.nextFloat() * 0.25F);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.micro.overnight_shift")
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
	}

	private static void giveItem(ServerPlayer sp, String path) {
		Item item = BuiltInRegistries.ITEM.getValue(BackroomsMod.id(path));
		if (item != Items.AIR) {
			ItemStack stack = new ItemStack(item, 1);
			if (!sp.getInventory().add(stack)) sp.drop(stack, false);
		}
	}
}
