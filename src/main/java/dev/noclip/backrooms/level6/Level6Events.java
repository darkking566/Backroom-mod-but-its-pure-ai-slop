package dev.noclip.backrooms.level6;

import dev.noclip.backrooms.core.FlashlightRules;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.economy.Economy;
import dev.noclip.backrooms.core.radio.Radio;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side interactions &amp; 2A darkness/electronics rules for Level 6 ("Lights Out"):
 * <ul>
 *   <li>B01: Bidirectional return exits from the Middle-tier entry buffer room back to Level 5 and Level 4.</li>
 *   <li>B02 (Decision 2A): Instant open-flame snuffing, flashlight compression to 2.0/2.8 blocks with contact-failure
 *       flicker, and M.E.G. radio static garbling.</li>
 * </ul>
 */
public final class Level6Events {
	/** Underground flashlight max range (blocks): standard vs. infinite headlamp/flashlight. */
	public static final double UNDERGROUND_FLASHLIGHT_RANGE = 2.0;
	public static final double UNDERGROUND_INFINITE_RANGE = 2.8;
	public static final double UPPER_TUNDRA_FLASHLIGHT_RANGE = 4.0;
	public static final double UPPER_TUNDRA_INFINITE_RANGE = 5.5;

	/** Contact-failure flicker window: 0.4s (8 ticks) every 15..35s (300..700 ticks). */
	private static final int FLICKER_DURATION_TICKS = 8;
	private static final int FLICKER_MIN_PERIOD = 300;
	private static final int FLICKER_MAX_PERIOD = 700;

	private static final Map<UUID, Long> NEXT_FLICKER_TICK = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> LAST_RADIO_STATIC = ServerState.track(new HashMap<>());
	private static final Map<UUID, BlockPos> LAST_TRIP_POS = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> LAST_TRIP_TICK = ServerState.track(new HashMap<>());
	private static final java.util.Set<BlockPos> CRACKING_CRUST = ServerState.track(new java.util.HashSet<>());
	private static final java.util.Set<BlockPos> FAILING_GRATES = ServerState.track(new java.util.HashSet<>());
	private static final Map<UUID, Long> LAST_GRATE_CREAK = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> LAST_RIFT_EXIT = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> HYPOTHERMIA_EXPOSURE = ServerState.track(new HashMap<>());

	private Level6Events() {
	}

	static void register() {
		FlashlightRules.register(Level6.KEY, Level6Events::evaluateFlashlight);
		Radio.registerInterference(Level6.KEY, Level6Events::scrambleRadioText);
		dev.noclip.backrooms.core.field.Evidence.registerFlashListener(Level6Entities::onCameraFlash);

		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (!Level6.is(world)) return InteractionResult.PASS;
			ItemStack stack = player.getItemInHand(hand);
			if (isOpenFlame(stack)) {
				if (world instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
					BlockPos target = hit.getBlockPos().relative(hit.getDirection());
					snuffFlame(sl, sp, Vec3.atCenterOf(target));
				}
				return InteractionResult.FAIL;
			}
			if (!(world instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
			BlockPos pos = hit.getBlockPos();
			if (Level6Layout.isReturnToLevel5Pos(pos.getX(), pos.getY(), pos.getZ())) {
				sl.playSound(null, pos, SoundEvents.LADDER_STEP, SoundSource.BLOCKS, 0.8F, 0.85F);
				LevelExits.use(sp, "5");
				return InteractionResult.SUCCESS;
			}
			if (Level6Layout.isReturnToLevel4Pos(pos.getX(), pos.getY(), pos.getZ())) {
				sl.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.75F, 0.7F);
				LevelExits.use(sp, "4");
				return InteractionResult.SUCCESS;
			}
			if (sl.getBlockState(pos).is(Level6Blocks.L6_REEL_TAPE_RACK)) {
				sl.playSound(null, pos, Level6Sounds.TAPE_WHIR, SoundSource.BLOCKS, 0.75F, 0.9F + sl.getRandom().nextFloat() * 0.2F);
				sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.reel_tape_playback")
						.withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
				return InteractionResult.SUCCESS;
			}
			if (sl.getBlockState(pos).is(Level6Blocks.L6_MAPPER_STOOL_NOTES)) {
				sl.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.7F, 0.9F);
				sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.mapper_note")
						.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
				return InteractionResult.SUCCESS;
			}
			if (sl.getBlockState(pos).is(Level6Blocks.L6_QUIET_SWITCH_WALL)) {
				triggerQuietestSwitchTrap(sl, sp, pos);
				return InteractionResult.SUCCESS;
			}
			if (sl.getBlockState(pos).is(Level6Blocks.L6_FROZEN_BLAST_DOOR)) {
				sl.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0F, 0.52F);
				sl.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.6F, 0.75F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.frozen_door_push")
						.withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
				LevelExits.use(sp, "129");
				return InteractionResult.SUCCESS;
			}
			if (sl.getBlockState(pos).is(Level6Blocks.L6_ALMOND_ICE_THIN)) {
				if (stack.isEmpty() || !stack.isDamageableItem()) {
					sp.hurtServer(sl, sl.damageSources().freeze(), 1.0F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.ice_chisel_need_tool")
							.withStyle(ChatFormatting.AQUA));
				} else {
					sl.setBlock(pos, Level6Blocks.L6_ALMOND_ICE_HOLE.defaultBlockState(), 3);
					sl.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.9F, 1.15F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.ice_chiseled")
							.withStyle(ChatFormatting.AQUA));
				}
				return InteractionResult.SUCCESS;
			}
			if (sl.getBlockState(pos).is(Level6Blocks.L6_ALMOND_ICE_HOLE) && stack.is(Items.GLASS_BOTTLE)) {
				if (!sp.isCreative()) stack.shrink(1);
				Item almondWater = net.minecraft.core.registries.BuiltInRegistries.ITEM
						.getValue(dev.noclip.backrooms.BackroomsMod.id("almond_water"));
				ItemStack filled = new ItemStack(almondWater != Items.AIR ? almondWater : Items.POTION);
				if (!sp.getInventory().add(filled)) sp.drop(filled, false);
				sl.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.85F, 1.0F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.ice_water_filled")
						.withStyle(ChatFormatting.AQUA));
				return InteractionResult.SUCCESS;
			}
			if (sl.getBlockState(pos).is(Level6Blocks.L6_SNOW_PICNIC_TABLE)) {
				sl.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.7F, 0.85F);
				sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.picnic_journal")
						.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
				return InteractionResult.SUCCESS;
			}
			if (sl.getBlockState(pos).is(Level6Blocks.L6_MONOLITH_CARVED)) {
				sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7F, 0.35F);
				sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.monolith_inscription")
						.withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
				return InteractionResult.SUCCESS;
			}
			if (sl.getBlockState(pos).is(Level6Blocks.L6_SURVEY_TRIPOD_DEAD)) {
				sl.playSound(null, pos, Level6Sounds.TAPE_WHIR, SoundSource.BLOCKS, 0.65F, 0.78F + sl.getRandom().nextFloat() * 0.2F);
				sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.survey_tripod_log")
						.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
				return InteractionResult.SUCCESS;
			}
			if (sl.getBlockState(pos).is(Level6Blocks.L6_CAVERN_ROPE_REEL)) {
				sl.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.7F, 0.85F);
				sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.cavern_warning_sign")
						.withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
				return InteractionResult.SUCCESS;
			}
			if (sl.getBlockState(pos).is(Level6Blocks.L6_GIANT_MOLD_CLUSTER)) {
				sl.sendParticles(ParticleTypes.MYCELIUM, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
						12, 0.6, 0.5, 0.6, 0.02);
				if (!stack.isEmpty() && stack.isDamageableItem()) {
					Item herb = net.minecraft.core.registries.BuiltInRegistries.ITEM
							.getValue(dev.noclip.backrooms.BackroomsMod.id("dry_soil_herbs"));
					if (herb != Items.AIR) {
						ItemStack drop = new ItemStack(herb, 1);
						if (!sp.getInventory().add(drop)) sp.drop(drop, false);
					}
					sl.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.75F, 0.72F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.mold_harvested")
							.withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
				}
				return InteractionResult.SUCCESS;
			}
			if (sl.getBlockState(pos).is(Level6Blocks.L6_PITON_HELMET_RELIC)) {
				sl.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.7F, 0.85F);
				sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.cave_rift_log")
						.withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
				return InteractionResult.SUCCESS;
			}
			if (sl.getBlockState(pos).is(Level6Blocks.L6_CAVE_RIFT_PORTAL)) {
				enterCaveRiftToLevel8(sp, pos);
				return InteractionResult.SUCCESS;
			}
			if (sl.getBlockState(pos).is(Level6Blocks.L6_SEAWATER_EXIT_DOOR)) {
				sl.playSound(null, pos, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 1.0F, 0.65F);
				sl.playSound(null, pos, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.BLOCKS, 1.0F, 0.8F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.enter_level7")
						.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
				LevelExits.use(sp, "7");
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});

		ServerTickEvents.END_SERVER_TICK.register(Level6Events::tickUpperTundraBlizzard);
		ServerTickEvents.END_SERVER_TICK.register(Level6Entities::tickRegionSpawner);

		UseItemCallback.EVENT.register((player, world, hand) -> {
			if (!Level6.is(world)) return InteractionResult.PASS;
			ItemStack stack = player.getItemInHand(hand);
			if (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE)) {
				if (world instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
					snuffFlame(sl, sp, player.getEyePosition().add(player.getLookAngle().scale(1.2)));
				}
				return InteractionResult.FAIL;
			}
			if (stack.is(Economy.MEG_RADIO) && world instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
				long now = sl.getGameTime();
				Long last = LAST_RADIO_STATIC.get(sp.getUUID());
				if (last == null || now - last >= 25) {
					LAST_RADIO_STATIC.put(sp.getUUID(), now);
					sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
							Level6Sounds.RADIO_GARBLE, SoundSource.PLAYERS, 0.65F, 0.85F + sl.getRandom().nextFloat() * 0.3F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.radio_static")
							.withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
	}

	/** Whether an item produces an open flame that Level 6 snuffs out instantly without consuming it. */
	public static boolean isOpenFlame(ItemStack stack) {
		if (stack == null || stack.isEmpty()) return false;
		return isOpenFlame(stack.getItem()) || stack.is(ItemTags.CANDLES);
	}

	/** Pure item-level check for open-flame items (torch, lantern, campfire, flint &amp; steel, fire charge). */
	public static boolean isOpenFlame(Item item) {
		if (item == null) return false;
		return item == Items.TORCH || item == Items.SOUL_TORCH || item == Items.REDSTONE_TORCH
				|| item == Items.LANTERN || item == Items.SOUL_LANTERN
				|| item == Items.CAMPFIRE || item == Items.SOUL_CAMPFIRE
				|| item == Items.FLINT_AND_STEEL || item == Items.FIRE_CHARGE;
	}

	private static void snuffFlame(ServerLevel level, ServerPlayer player, Vec3 at) {
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.65F, 0.72F);
		level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 6, 0.12, 0.12, 0.12, 0.02);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.flame_snuffed")
				.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
	}

	/**
	 * Decision 2A flashlight suppression rule for Level 6:
	 * underground tiers compress range to 2.0/2.8 blocks with periodic 0.4s contact-failure flicker;
	 * upper tundra keeps slightly wider cold-air spill (4.0/5.5 blocks).
	 */
	public static FlashlightRules.BeamModifier evaluateFlashlight(Level level, Player player, boolean infinite) {
		boolean upper = Level6Layout.tierAt(player.getBlockY()) == Level6Layout.Tier.UPPER;
		double maxRange = upper
				? (infinite ? UPPER_TUNDRA_INFINITE_RANGE : UPPER_TUNDRA_FLASHLIGHT_RANGE)
				: (infinite ? UNDERGROUND_INFINITE_RANGE : UNDERGROUND_FLASHLIGHT_RANGE);
		int maxLight = upper ? (infinite ? 10 : 8) : (infinite ? 8 : 6);
		float clientScale = upper ? (infinite ? 0.55F : 0.42F) : (infinite ? 0.34F : 0.26F);

		boolean flicker = isContactFlickering(level, player);
		if (flicker) {
			maxLight = Math.min(maxLight, 2);
			clientScale *= 0.18F;
		}
		return new FlashlightRules.BeamModifier(maxRange, maxLight, flicker, clientScale);
	}

	private static boolean isContactFlickering(Level level, Player player) {
		long now = level.getGameTime();
		if (level.isClientSide()) {
			// Deterministic lightweight client flicker phase so spotlight matches server drops without extra packets
			long phase = Math.floorMod(now + (player.getUUID().getLeastSignificantBits() & 0xFFL), 460L);
			return phase < FLICKER_DURATION_TICKS;
		}
		UUID id = player.getUUID();
		Long next = NEXT_FLICKER_TICK.get(id);
		if (next == null) {
			int period = FLICKER_MIN_PERIOD + level.getRandom().nextInt(FLICKER_MAX_PERIOD - FLICKER_MIN_PERIOD + 1);
			NEXT_FLICKER_TICK.put(id, now + period);
			return false;
		}
		if (now >= next && now < next + FLICKER_DURATION_TICKS) {
			return true;
		}
		if (now >= next + FLICKER_DURATION_TICKS) {
			int period = FLICKER_MIN_PERIOD + level.getRandom().nextInt(FLICKER_MAX_PERIOD - FLICKER_MIN_PERIOD + 1);
			NEXT_FLICKER_TICK.put(id, now + period);
		}
		return false;
	}

	/** Scrambles M.E.G. radio text with static bursts and dropouts inside Level 6. */
	public static String scrambleRadioText(String original) {
		if (original == null || original.isEmpty()) return "…[zzzzt]…";
		StringBuilder out = new StringBuilder(original.length() + 16);
		out.append("[zzz] ");
		for (int i = 0; i < original.length(); i++) {
			char c = original.charAt(i);
			if (Character.isWhitespace(c)) {
				out.append(c);
			} else if ((i * 7 + original.length()) % 5 == 0) {
				out.append('░');
			} else if ((i * 11 + original.length()) % 9 == 0) {
				out.append('—');
			} else {
				out.append(c);
			}
		}
		out.append(" …[kshhh]");
		return out.toString();
	}

	/**
	 * Accidental trip-to-Level-6.1 rule (faithful to wiki: intentionally hopping on the same wire fails;
	 * crouching carefully avoids tripping; normal walking/sprinting over fresh tangled wires has a chance to trip).
	 */
	public static boolean shouldAccidentalTrip(boolean sneaking, double horizontalSpeedSq,
			boolean repeatedSameSpot, int rollOutOf100) {
		if (sneaking) return false;
		if (horizontalSpeedSq < 0.015) return false;
		if (repeatedSameSpot) return false;
		return rollOutOf100 < 22;
	}

	static void onTouchTripwire(ServerPlayer player, BlockPos pos) {
		ServerLevel sl = player.level();
		long now = sl.getGameTime();
		UUID id = player.getUUID();
		BlockPos prevPos = LAST_TRIP_POS.get(id);
		Long prevTick = LAST_TRIP_TICK.get(id);
		boolean repeatedSameSpot = prevPos != null && prevTick != null
				&& prevPos.distManhattan(pos) <= 1 && (now - prevTick) < 120;
		LAST_TRIP_POS.put(id, pos.immutable());
		LAST_TRIP_TICK.put(id, now);

		double speedSq = player.getDeltaMovement().horizontalDistanceSqr();
		int roll = sl.getRandom().nextInt(100);
		if (shouldAccidentalTrip(player.isShiftKeyDown(), speedSq, repeatedSameSpot, roll)) {
			sl.playSound(null, pos, SoundEvents.PLAYER_SMALL_FALL, SoundSource.PLAYERS, 0.9F, 0.75F);
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.tripped_to_6p1")
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
			LevelExits.use(player, "6.1");
		}
	}

	/** Quietest Room forbidden switch trap: blinding flash, -45 sanity, brief disorientation, then bulb shatters. */
	private static void triggerQuietestSwitchTrap(ServerLevel sl, ServerPlayer sp, BlockPos switchPos) {
		BlockPos bulbPos = null;
		for (BlockPos p : BlockPos.betweenClosed(switchPos.offset(-6, 0, -6), switchPos.offset(6, 4, 6))) {
			if (sl.getBlockState(p).is(Level6Blocks.L6_QUIET_BARE_BULB)) {
				bulbPos = p.immutable();
				break;
			}
		}
		if (bulbPos != null) {
			sl.setBlock(bulbPos, Level6Blocks.L6_QUIET_BARE_BULB.defaultBlockState()
					.setValue(Level6Blocks.QuietBulbBlock.LIT, true), 3);
			BlockPos finalBulb = bulbPos;
			sl.getServer().schedule(new net.minecraft.server.TickTask(sl.getServer().getTickCount() + 30, () -> {
				if (sl.hasChunkAt(finalBulb) && sl.getBlockState(finalBulb).is(Level6Blocks.L6_QUIET_BARE_BULB)) {
					sl.setBlock(finalBulb, Level6Blocks.L6_QUIET_BARE_BULB.defaultBlockState()
							.setValue(Level6Blocks.QuietBulbBlock.LIT, false), 3);
					sl.playSound(null, finalBulb, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.2F, 0.65F);
				}
			}));
		}
		dev.noclip.backrooms.core.rpg.PlayerRpg.drainSanity(sp, 45.0F);
		sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.BLINDNESS, 50, 0));
		sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NAUSEA, 100, 0));
		sl.playSound(null, switchPos, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 1.0F, 1.4F);
		sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.quiet_switch_triggered")
				.withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
		Level6Entities.alertRegionImitators(sl, switchPos, sp);
	}

	/** Fragile tundra crust collapses 0.6s (12 ticks) after being stepped on, dropping players into the Middle tier! */
	static void onStepFragileCrust(ServerLevel sl, BlockPos pos) {
		BlockPos imm = pos.immutable();
		if (!CRACKING_CRUST.add(imm)) return;
		sl.playSound(null, imm, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1.0F, 0.65F);
		sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, imm.getX() + 0.5, imm.getY() + 0.9, imm.getZ() + 0.5,
				5, 0.3, 0.1, 0.3, 0.01);
		sl.getServer().schedule(new net.minecraft.server.TickTask(sl.getServer().getTickCount() + 12, () -> {
			CRACKING_CRUST.remove(imm);
			if (sl.hasChunkAt(imm) && sl.getBlockState(imm).is(Level6Blocks.L6_FRAGILE_CRUST)) {
				sl.destroyBlock(imm, false);
			}
		}));
	}

	/** Intermittent Upper Tundra blizzard cycle: 30s (600 ticks) storm every 150s (3000 ticks), calm on fresh entry. */
	public static boolean isBlizzardActive(long gameTime) {
		return Math.floorMod(gameTime + 1800L, 3000L) < 600L;
	}

	/** Whether a player on the Upper Tundra is sheltered from blizzard chill (solid roof overhead or near tarp tent). */
	public static boolean isShelteredFromBlizzard(boolean hasRoofAbove, boolean nearTarpTent) {
		return hasRoofAbove || nearTarpTent;
	}

	/** Computes next hypothermia exposure score (0..60) per 1-second server step. */
	public static int nextHypothermiaExposure(int current, boolean blizzardActive, boolean sheltered) {
		if (sheltered) return Math.max(0, current - 3);
		if (blizzardActive) return Math.min(60, current + 2);
		return Math.max(0, current - 1);
	}

	private static void tickUpperTundraBlizzard(net.minecraft.server.MinecraftServer server) {
		if ((server.getTickCount() % 20) != 0) return;
		ServerLevel l6 = Level6.active(server);
		if (l6 == null) return;
		boolean blizzard = isBlizzardActive(l6.getGameTime());

		for (ServerPlayer sp : l6.players()) {
			if (sp.isCreative() || sp.isSpectator()) continue;
			if (Level6Layout.tierAt(sp.getBlockY()) != Level6Layout.Tier.UPPER) {
				HYPOTHERMIA_EXPOSURE.remove(sp.getUUID());
				continue;
			}
			BlockPos pos = sp.blockPosition();
			boolean hasRoof = !l6.canSeeSky(pos.above());
			boolean nearTent = isNearTarpTent(l6, pos);
			boolean sheltered = isShelteredFromBlizzard(hasRoof, nearTent);

			int prev = HYPOTHERMIA_EXPOSURE.getOrDefault(sp.getUUID(), 0);
			int next = nextHypothermiaExposure(prev, blizzard, sheltered);
			if (next == 0) {
				HYPOTHERMIA_EXPOSURE.remove(sp.getUUID());
				continue;
			}
			HYPOTHERMIA_EXPOSURE.put(sp.getUUID(), next);

			if (next >= 12) {
				sp.setTicksFrozen(Math.min(180, sp.getTicksFrozen() + 28));
				sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
						net.minecraft.world.effect.MobEffects.SLOWNESS, 50, 0, true, false));
				if (next < 24 && (server.getTickCount() % 120) == 0) {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.blizzard_chill")
							.withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
				}
			}
			if (next >= 24) {
				sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
						net.minecraft.world.effect.MobEffects.WEAKNESS, 60, 0, true, false));
				if ((server.getTickCount() % 80) == 0) {
					sp.hurtServer(l6, l6.damageSources().freeze(), 1.0F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.hypothermia_warning")
							.withStyle(ChatFormatting.BLUE, ChatFormatting.BOLD));
				}
			}
		}
	}

	private static boolean isNearTarpTent(ServerLevel level, BlockPos origin) {
		for (BlockPos p : BlockPos.betweenClosed(origin.offset(-3, -1, -3), origin.offset(3, 2, 3))) {
			if (level.getBlockState(p).is(Level6Blocks.L6_COLLAPSED_TARP_TENT)) return true;
		}
		return false;
	}

	/** Loose catwalk grate collapses when sprinted/rushed across, but holds if crouching or walking slowly. */
	public static boolean shouldLooseGrateCollapse(boolean sneaking, double horizontalSpeedSq) {
		return !sneaking && horizontalSpeedSq >= 0.025;
	}

	static void onStepLooseGrate(ServerPlayer sp, BlockPos pos) {
		ServerLevel sl = sp.level();
		long now = sl.getGameTime();
		Long prev = LAST_GRATE_CREAK.get(sp.getUUID());
		if (prev == null || now - prev >= 20) {
			LAST_GRATE_CREAK.put(sp.getUUID(), now);
			sl.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.85F, 0.45F);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.loose_grate_creak")
					.withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
		}
		if (shouldLooseGrateCollapse(sp.isShiftKeyDown(), sp.getDeltaMovement().horizontalDistanceSqr())) {
			BlockPos imm = pos.immutable();
			if (!FAILING_GRATES.add(imm)) return;
			sl.getServer().schedule(new net.minecraft.server.TickTask(sl.getServer().getTickCount() + 9, () -> {
				FAILING_GRATES.remove(imm);
				if (sl.hasChunkAt(imm) && sl.getBlockState(imm).is(Level6Blocks.L6_CATWALK_LOOSE_GRATE)) {
					sl.playSound(null, imm, SoundEvents.ANVIL_BREAK, SoundSource.BLOCKS, 0.8F, 0.65F);
					sl.destroyBlock(imm, false);
				}
			}));
		}
	}

	static void enterCaveRiftToLevel8(ServerPlayer sp, BlockPos pos) {
		ServerLevel sl = sp.level();
		long now = sl.getGameTime();
		Long prev = LAST_RIFT_EXIT.get(sp.getUUID());
		if (prev != null && now - prev < 40) return;
		LAST_RIFT_EXIT.put(sp.getUUID(), now);
		sl.playSound(null, pos, SoundEvents.AMBIENT_CAVE.value(), SoundSource.BLOCKS, 0.9F, 0.7F);
		sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.enter_level8")
				.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		LevelExits.use(sp, "8");
	}
}
