package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.field.Evidence;
import dev.noclip.backrooms.core.field.FieldKit;
import dev.noclip.backrooms.core.org.Orgs;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.monsters.arachnid.CaveArachnidSwarm;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Rotations;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 8's small happenings (第六節, B21) not already in their places' classes, the church's whispers, the caves'
 * soundscape, and the spider glyph photo M.E.G. wants.
 * <ul>
 *   <li>#2 Something with many legs climbs your calf in a narrow passage: get moving or it bites.</li>
 *   <li>#6 The shepherd snake's rumble: a roar deep in the rock, a blast somewhere, and a torn-off arm left near you.</li>
 *   <li>#7 Something huge runs at the edge of sight in the giant-arm woodland: footsteps and dust, nothing there.</li>
 *   <li>#8 A human scream, far off and swollen by the caves.</li>
 *   <li>#10 A body stuck head-down in a narrow passage ahead.</li>
 *   <li>#12 By the Masked Church's ruin, whispers from the Book of Space (rewritten), grey and slanted.</li>
 *   <li>The soundscape: drips, the cave's moods, far rumbles now and then.</li>
 *   <li>The spider nests' glyphs make a scene for the camera ({@value #GLYPH_SCENE}); the Empty Nest's surveyor or
 *       commander takes such a photo for M.E.G. favor.</li>
 * </ul>
 * The others are elsewhere: #1 the corpses (Level8Relics), #3 the backward waymark (Level8Waymarks), #4 floods
 * (Level8Floods), #5 the chime (Level8Relics), #9 the old bridge (Level8Ancient).
 * <p>shortcut: #11 (a lagging teammate taken round a corner into another tunnel) is not done: it needs two players to
 * try. The soundscape is vanilla's sounds, no recorded ones (nothing downloaded). #6 and #7 have no creature.
 */
final class Level8Happenings {
	static final String GLYPH_SCENE = "l8_spider_glyph";
	static final int GLYPH_VALUE = 30, GLYPH_FAVOR = 3;
	/** Chances per second (a check a second): roughly every few minutes of the right place. */
	static final double LEGS = 1 / 240.0, RUMBLE = 1 / 600.0, STUCK_CHANCE = 1 / 400.0, GIANT = 1 / 90.0, SCREAM = 1 / 900.0;
	static final int WHISPER_MIN = 600, LEGS_TICKS = 60;
	private static final String STUCK_TAG = "noclip_backrooms_l8_stuck";

	private static final class State {
		long legsUntil, nextWhisper, nextSound;
		Vec3 legsFrom;
		@Nullable UUID legsSwarm;
	}

	private static final Map<UUID, State> STATES = ServerState.track(new HashMap<>());
	/** The stuck bodies laid out per level, taken away once nobody is near. */
	private static final Map<ServerLevel, List<UUID>> STUCK = ServerState.track(new WeakHashMap<>());

	private Level8Happenings() {
	}

	static void register() {
		PlayerTicks.register(Level8Happenings::tick);
		Evidence.registerSceneSpot(Level8Happenings::glyphSpot);
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !(entity instanceof Person p) || !(player instanceof ServerPlayer sp)
					|| !p.entityTags().contains(Level8Camp.NEST.tag()) || !(Level8Camp.is(p, "surveyor") || Level8Camp.is(p, "commander"))) {
				return InteractionResult.PASS;
			}
			return handIn(sp, p) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		});
	}

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level8.is(level)) {
			STATES.remove(player.getUUID());
			return;
		}
		if (player.isSpectator()) return;
		State s = STATES.computeIfAbsent(player.getUUID(), k -> new State());
		long now = level.getGameTime();
		RandomSource random = player.getRandom();
		if (s.legsUntil > 0 && now >= s.legsUntil) legsEnd(player, s);
		if (player.tickCount % 20 != 0) return;
		boolean narrow = narrow(level, player.blockPosition());
		Level8SideCaves.Side side = Level8SideCaves.at(player.blockPosition());
		if (narrow && s.legsUntil == 0 && random.nextDouble() < LEGS) legs(player, s, now);
		else if (narrow && random.nextDouble() < RUMBLE) rumble(level, player);
		else if (narrow && random.nextDouble() < STUCK_CHANCE) stuck(level, player);
		else if (side == Level8SideCaves.WOODLAND && random.nextDouble() < GIANT) giant(level, player);
		else if (random.nextDouble() < SCREAM) scream(level, player);
		if (now >= s.nextWhisper && player.position().distanceTo(Level8SideCaves.CHURCH.middle()) < 40) {
			s.nextWhisper = now + WHISPER_MIN + random.nextInt(WHISPER_MIN);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l8_book." + (1 + random.nextInt(4)))
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
		if (now >= s.nextSound) {
			s.nextSound = now + 600 + random.nextInt(800);
			ambient(level, player, random);
		}
		if (now % 100 == 0 && level.players().getFirst() == player) clearStuck(level);
	}

	/** A narrow passage: little open air in the 5x3x5 around you (a cave or the walkway has far more). */
	static boolean narrow(ServerLevel level, BlockPos at) {
		int open = 0;
		for (int dx = -2; dx <= 2; dx++) {
			for (int dy = 0; dy <= 2; dy++) {
				for (int dz = -2; dz <= 2; dz++) if (!level.getBlockState(at.offset(dx, dy, dz)).blocksMotion()) open++;
			}
		}
		return open < 30;
	}

	private static void legs(ServerPlayer player, State s, long now) {
		if (player.level().getDifficulty() != Difficulty.PEACEFUL) {
			CaveArachnidSwarm swarm = CaveArachnidSwarm.attachFromHappening(player);
			if (swarm != null) {
				s.legsUntil = now + LEGS_TICKS;
				s.legsFrom = player.position();
				s.legsSwarm = swarm.getUUID();
				return;
			}
		}
		s.legsUntil = now + LEGS_TICKS;
		s.legsFrom = player.position();
		s.legsSwarm = null;
		player.level().playSound(null, player.blockPosition(), SoundEvents.SPIDER_AMBIENT, SoundSource.HOSTILE, 0.6F, 1.6F);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_legs"));
	}

	private static void legsEnd(ServerPlayer player, State s) {
		s.legsUntil = 0;
		if (s.legsSwarm != null) {
			Entity entity = player.level().getEntity(s.legsSwarm);
			s.legsSwarm = null;
			if (entity instanceof CaveArachnidSwarm swarm) {
				swarm.resolveHappeningTimeout(player);
			}
			return;
		}
		if (s.legsFrom != null && player.position().distanceTo(s.legsFrom) > 4) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_legs.off"));
		} else {
			player.hurtServer(player.level(), player.damageSources().generic(), 1.0F);
			player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0));
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_legs.bite"));
		}
	}

	private static void rumble(ServerLevel level, ServerPlayer player) {
		RandomSource random = player.getRandom();
		Vec3 far = player.position().add(random.nextInt(41) - 20, -6, random.nextInt(41) - 20);
		level.playSound(null, far.x, far.y, far.z, Level8Sounds.SNAKE_RUMBLE, SoundSource.AMBIENT, 1.4F, 0.85F);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_rumble"));
		// What the snake left of whatever it ate: an arm, a little way off.
		Vec3 drop = floorAhead(level, player, 4);
		if (drop == null) return;
		ItemStack arm = new ItemStack(Items.ROTTEN_FLESH);
		arm.set(DataComponents.CUSTOM_NAME, Component.translatable("item.noclip_backrooms.l8_torn_arm"));
		level.addFreshEntity(new ItemEntity(level, drop.x, drop.y + 0.2, drop.z, arm));
	}

	/** A body jammed head-down in the passage a few blocks ahead (an upside-down stand: the name does it). */
	private static void stuck(ServerLevel level, ServerPlayer player) {
		Vec3 at = floorAhead(level, player, 5);
		if (at == null) return;
		ArmorStand body = new ArmorStand(level, at.x, at.y, at.z);
		body.setYRot(player.getYRot());
		body.setNoBasePlate(true);
		body.setShowArms(true);
		body.setInvulnerable(true);
		body.setCustomName(Component.literal("Dinnerbone"));
		body.setCustomNameVisible(false);
		body.setLeftArmPose(new Rotations(10, 0, -15));
		body.setRightArmPose(new Rotations(10, 0, 15));
		body.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.SKELETON_SKULL));
		body.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
		body.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS));
		level.addFreshEntity(body);
		body.addTag(STUCK_TAG);
		STUCK.computeIfAbsent(level, k -> new ArrayList<>()).add(body.getUUID());
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_stuck"));
	}

	private static void clearStuck(ServerLevel level) {
		List<UUID> ids = STUCK.get(level);
		if (ids == null) return;
		ids.removeIf(id -> {
			Entity e = level.getEntity(id);
			if (e == null) return true;
			if (level.players().stream().noneMatch(p -> p.distanceTo(e) < 48)) {
				e.discard();
				return true;
			}
			return false;
		});
	}

	/** Something huge running across the woodland, out at the edge of the light: heavy steps and dust, gone. */
	private static void giant(ServerLevel level, ServerPlayer player) {
		Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize();
		Vec3 side = new Vec3(-look.z, 0, look.x);
		Vec3 start = player.position().add(look.scale(18)).add(side.scale(-10));
		for (int i = 0; i <= 10; i++) {
			Vec3 p = start.add(side.scale(i * 2));
			player.connection.send(new net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket(ParticleTypes.CAMPFIRE_COSY_SMOKE,
					true, false, p.x, p.y + 0.5, p.z, 0.6F, 0.4F, 0.6F, 0.01F, 3));
			if (i % 3 == 0) level.playSound(null, p.x, p.y, p.z, Level8Sounds.GIANT_FOOTSTEP, SoundSource.AMBIENT, 1.2F, 0.85F + (i % 2) * 0.1F);
		}
	}

	private static void scream(ServerLevel level, ServerPlayer player) {
		RandomSource random = player.getRandom();
		double angle = random.nextDouble() * Math.PI * 2;
		Vec3 far = player.position().add(Math.cos(angle) * 40, 0, Math.sin(angle) * 40);
		level.playSound(null, far.x, far.y, far.z, Level8Sounds.CAVE_ECHO_SCREAM, SoundSource.AMBIENT, 1.8F, 0.9F);
	}

	private static void ambient(ServerLevel level, ServerPlayer player, RandomSource random) {
		int y = player.blockPosition().getY();
		SoundEvent sound = y < Level8Layout.ANCIENT_MIN_Y ? Level8Sounds.AMBIENT_COLD
				: y < Level8Layout.SETTLEMENT_MIN_Y ? Level8Sounds.AMBIENT_DEEP
				: Level8Sounds.AMBIENT_UPPER;
		Vec3 at = player.position().add(random.nextInt(17) - 8, random.nextInt(5) - 2, random.nextInt(17) - 8);
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
				net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.AMBIENT, at.x, at.y, at.z,
				0.55F, 0.92F + random.nextFloat() * 0.16F, random.nextLong()));
	}

	/** Open floor {@code ahead} blocks in front (where the passage goes on), or null if it doesn't. */
	private static @Nullable Vec3 floorAhead(ServerLevel level, ServerPlayer player, int ahead) {
		Vec3 look = player.getLookAngle().multiply(1, 0, 1);
		if (look.lengthSqr() < 1e-6) return null;
		Vec3 at = player.position().add(look.normalize().scale(ahead));
		BlockPos base = BlockPos.containing(at);
		for (int dy = 2; dy >= -2; dy--) {
			BlockPos feet = base.above(dy);
			if (level.getBlockState(feet.below()).blocksMotion() && !level.getBlockState(feet).blocksMotion() && !level.getBlockState(feet.above()).blocksMotion()) {
				return Vec3.atBottomCenterOf(feet);
			}
		}
		return null;
	}

	/** The glyphs by the spider nests' mouth or in scattered minor nests, in frame within a dozen blocks with nothing in between. */
	static Evidence.@Nullable Spot glyphSpot(ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 look) {
		if (!Level8.is(level) || look.lengthSqr() < 1e-6) return null;
		Vec3 dir = look.normalize();
		Vec3 glyph = Level8Exits.glyph();
		Vec3 to = glyph.subtract(eye);
		double d = to.length();
		if (d <= 12 && to.normalize().dot(dir) >= 0.94) {
			var hit = level.clip(new ClipContext(eye, glyph, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
			if (hit.getLocation().distanceTo(glyph) <= 1.2) return new Evidence.Spot(GLYPH_SCENE, GLYPH_VALUE, d);
		}
		BlockPos center = BlockPos.containing(eye);
		double bestDist = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-12, -12, -12), center.offset(12, 12, 12))) {
			if (!level.getBlockState(pos).is(Level8Blocks.SPIDER_GLYPH)) continue;
			Vec3 target = Vec3.atCenterOf(pos);
			Vec3 delta = target.subtract(eye);
			double dist = delta.length();
			if (dist > 12 || dist < 0.5 || delta.normalize().dot(dir) < 0.90) continue;
			var hit = level.clip(new ClipContext(eye, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
			if (hit.getLocation().distanceTo(target) <= 1.2 && dist < bestDist) bestDist = dist;
		}
		return bestDist < Double.MAX_VALUE ? new Evidence.Spot(GLYPH_SCENE, GLYPH_VALUE, bestDist) : null;
	}

	/** Hands every glyph photo the player carries to the Nest: M.E.G. favor for each (members only, as Orgs sees to). */
	static boolean handIn(ServerPlayer player, Person who) {
		var inventory = player.getInventory();
		int given = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.is(FieldKit.PHOTO) || !GLYPH_SCENE.equals(subject(stack))) continue;
			given += stack.getCount();
			inventory.setItem(i, ItemStack.EMPTY);
		}
		if (given == 0) return false;
		Orgs.reward(player, "meg", GLYPH_FAVOR * given);
		player.sendSystemMessage(who.getDisplayName().copy().append(": ").append(Component.translatable("message.noclip_backrooms.l8_glyph_taken")));
		return true;
	}

	/** Tests: makes one happening happen now (legs, rumble, stuck, giant, scream). */
	static void force(ServerPlayer player, String what) {
		ServerLevel level = player.level();
		State s = STATES.computeIfAbsent(player.getUUID(), k -> new State());
		switch (what) {
			case "legs" -> legs(player, s, level.getGameTime());
			case "rumble" -> rumble(level, player);
			case "stuck" -> stuck(level, player);
			case "giant" -> giant(level, player);
			default -> scream(level, player);
		}
	}

	static int stuckBodies(ServerLevel level) {
		return (int) STUCK.getOrDefault(level, List.of()).stream().map(level::getEntity).filter(e -> e != null && e.isAlive()).count();
	}

	private static String subject(ItemStack photo) {
		var data = photo.get(DataComponents.CUSTOM_DATA);
		return data == null ? "" : data.copyTag().getStringOr("subject", "");
	}
}
