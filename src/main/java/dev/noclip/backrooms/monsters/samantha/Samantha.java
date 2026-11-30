package dev.noclip.backrooms.monsters.samantha;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.level5.Level5;
import dev.noclip.backrooms.level5.Level5Factions;
import dev.noclip.backrooms.monsters.Monsters;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Entity 26 - Samantha (薩曼莎):
 * A petite black-and-white tuxedo cat with luminous green eyes and serrated teeth
 * who speaks to wanderers, reads their minds, trades "Psychic Readings" for meat,
 * warns with slow tail-thumps, and scratches + teleports away if attacked or kept waiting.
 */
public class Samantha extends PathfinderMob {
	public static final int STATE_GROOM = 0;
	public static final int STATE_STARE = 1;
	public static final int STATE_TAIL_WARN = 2;
	public static final int STATE_BRISTLE = 3;

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(Samantha.class, EntityDataSerializers.INT);

	private static final byte EVENT_TALK = 4;
	private static final byte EVENT_SCRATCH = 5;

	private static final int WARN_TICKS = 20 * 12;
	private static final int WARN_REPEAT_TICKS = 20 * 16;
	private static final int ANGER_TIMEOUT_TICKS = 20 * 20;

	private static final Map<ResourceKey<Level>, Set<UUID>> CLEAR_READ_PLAYERS = new HashMap<>();
	private static final Map<ResourceKey<Level>, Set<Long>> VANISHED_NOOKS = new HashMap<>();

	public final AnimationState talkAnimation = new AnimationState();
	public final AnimationState scratchAnimation = new AnimationState();

	private final Set<UUID> greetedPlayers = new HashSet<>();
	private final Set<UUID> fedPlayers = new HashSet<>();

	private long nookKey = Long.MIN_VALUE;
	private UUID patiencePlayerUuid;
	private int patienceTicks;
	private int bristleTicks;
	private int idleSoundCooldown = 80;

	public Samantha(EntityType<? extends Samantha> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.ATTACK_DAMAGE, 2.0)
				.add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.FOLLOW_RANGE, 12.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	public static void registerEvents() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			CLEAR_READ_PLAYERS.clear();
			VANISHED_NOOKS.clear();
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			CLEAR_READ_PLAYERS.clear();
			VANISHED_NOOKS.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 100 != 0) return;
			Set<ResourceKey<Level>> active = server.levelKeys();
			CLEAR_READ_PLAYERS.keySet().retainAll(active);
			VANISHED_NOOKS.keySet().retainAll(active);
		});
	}

	public static boolean hasVanishedAt(ServerLevel level, long nookKey) {
		Set<Long> set = VANISHED_NOOKS.get(level.dimension());
		return set != null && set.contains(nookKey);
	}

	public void setNookKey(long nookKey) {
		this.nookKey = nookKey;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_GROOM);
	}

	public int aiState() {
		return entityData.get(DATA_STATE);
	}

	private void setAiState(int state) {
		entityData.set(DATA_STATE, state);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0F));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		Vec3 vel = getDeltaMovement();
		if (vel.x != 0.0 || vel.z != 0.0) {
			setDeltaMovement(0.0, vel.y, 0.0);
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);

		if (bristleTicks > 0) {
			bristleTicks--;
		}

		ServerPlayer nearest = nearestPlayer(level, 6.5);
		if (nearest == null || distanceTo(nearest) > 6.0) {
			patienceTicks = 0;
			patiencePlayerUuid = null;
			setAiState(bristleTicks > 0 ? STATE_BRISTLE : STATE_GROOM);
			if (idleSoundCooldown > 0) {
				idleSoundCooldown--;
			} else {
				idleSoundCooldown = 140 + random.nextInt(100);
				playSound(random.nextBoolean() ? Monsters.SAMANTHA_GROOM : Monsters.SAMANTHA_PURR, 0.55F, 0.96F + random.nextFloat() * 0.08F);
			}
			return;
		}

		getLookControl().setLookAt(nearest, 40.0F, 40.0F);
		double dist = distanceTo(nearest);

		if (dist <= 4.0 && greetedPlayers.add(nearest.getUUID())) {
			speakMindReading(level, nearest);
		}

		if (nearest.isCreative() || nearest.isSpectator() || fedPlayers.contains(nearest.getUUID())) {
			patienceTicks = 0;
			patiencePlayerUuid = null;
			setAiState(bristleTicks > 0 ? STATE_BRISTLE : STATE_STARE);
			return;
		}

		if (dist <= 4.5) {
			if (patiencePlayerUuid == null || !patiencePlayerUuid.equals(nearest.getUUID())) {
				patiencePlayerUuid = nearest.getUUID();
				patienceTicks = 0;
			}
			patienceTicks++;
			if (patienceTicks == WARN_TICKS) {
				playSound(Monsters.SAMANTHA_TAIL_WARN, 0.85F, 1.0F);
				nearest.sendOverlayMessage(Component.translatable("message.noclip_backrooms.samantha.tail_warn")
						.withStyle(ChatFormatting.YELLOW));
			} else if (patienceTicks == WARN_REPEAT_TICKS) {
				playSound(Monsters.SAMANTHA_TAIL_WARN, 0.90F, 0.96F);
			} else if (patienceTicks >= ANGER_TIMEOUT_TICKS) {
				scratchAndVanish(level, nearest, "message.noclip_backrooms.samantha.anger_timeout");
				return;
			}
			if (bristleTicks > 0) {
				setAiState(STATE_BRISTLE);
			} else if (patienceTicks >= WARN_TICKS) {
				setAiState(STATE_TAIL_WARN);
			} else {
				setAiState(STATE_STARE);
			}
		} else {
			if (dist > 5.5) {
				patienceTicks = 0;
				patiencePlayerUuid = null;
			}
			setAiState(bristleTicks > 0 ? STATE_BRISTLE : STATE_STARE);
		}
	}

	private ServerPlayer nearestPlayer(ServerLevel level, double maxDist) {
		ServerPlayer best = null;
		double bestSqr = maxDist * maxDist;
		for (ServerPlayer sp : level.players()) {
			if (!sp.isAlive() || sp.isSpectator()) continue;
			double d2 = distanceToSqr(sp);
			if (d2 < bestSqr) {
				bestSqr = d2;
				best = sp;
			}
		}
		return best;
	}

	private void speakMindReading(ServerLevel level, ServerPlayer player) {
		level.broadcastEntityEvent(this, EVENT_TALK);
		playSound(Monsters.SAMANTHA_MEOW, 0.85F, 1.05F + random.nextFloat() * 0.08F);

		String name = player.getName().getString();
		String key;
		if (PlayerRpg.get(player).sanity() < 45.0F) {
			key = "message.noclip_backrooms.samantha.mind_low_sanity";
		} else if (!hasAnyFood(player)) {
			key = "message.noclip_backrooms.samantha.mind_no_food";
		} else if (isSeparatedFromTeam(level, player)) {
			key = "message.noclip_backrooms.samantha.mind_separated";
		} else {
			key = "message.noclip_backrooms.samantha.greet";
		}
		player.sendSystemMessage(Component.translatable(key, name).withStyle(ChatFormatting.GREEN));
	}

	private static boolean hasAnyFood(ServerPlayer player) {
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.isEmpty() && stack.has(DataComponents.FOOD)) {
				return true;
			}
		}
		return false;
	}

	private static boolean isSeparatedFromTeam(ServerLevel level, ServerPlayer player) {
		for (ServerPlayer other : level.players()) {
			if (other == player || !other.isAlive() || other.isSpectator()) continue;
			if (other.distanceToSqr(player) > 24.0 * 24.0) {
				return true;
			}
		}
		return false;
	}

	private static boolean isPrimeCookedMeat(ItemStack stack) {
		return stack.is(Items.COOKED_BEEF)
				|| stack.is(Items.COOKED_COD)
				|| stack.is(Items.COOKED_SALMON)
				|| stack.is(Items.COOKED_CHICKEN);
	}

	private static boolean isRegularMeat(ItemStack stack) {
		return stack.is(Items.COOKED_PORKCHOP)
				|| stack.is(Items.COOKED_MUTTON)
				|| stack.is(Items.COOKED_RABBIT)
				|| stack.is(Items.BEEF)
				|| stack.is(Items.PORKCHOP)
				|| stack.is(Items.CHICKEN)
				|| stack.is(Items.MUTTON)
				|| stack.is(Items.RABBIT)
				|| stack.is(Items.COD)
				|| stack.is(Items.SALMON);
	}

	private static boolean isPoorMeat(ItemStack stack) {
		return stack.is(Items.ROTTEN_FLESH)
				|| stack.is(Items.SPIDER_EYE)
				|| stack.is(Items.PUFFERFISH);
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (!(level() instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}

		ItemStack held = sp.getItemInHand(hand);
		if (isPrimeCookedMeat(held)) {
			Set<UUID> used = CLEAR_READ_PLAYERS.computeIfAbsent(sl.dimension(), k -> new HashSet<>());
			patienceTicks = 0;
			patiencePlayerUuid = null;
			fedPlayers.add(sp.getUUID());
			sl.broadcastEntityEvent(this, EVENT_TALK);

			if (used.add(sp.getUUID())) {
				if (!sp.isCreative()) held.shrink(1);
				playSound(Monsters.SAMANTHA_READ_SPIRIT, 0.95F, 1.0F);
				playSound(Monsters.SAMANTHA_PURR, 0.75F, 1.05F);
				sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getEyeY() + 0.15, getZ(), 6, 0.25, 0.2, 0.25, 0.02);
				sl.sendParticles(ParticleTypes.ENCHANT, getX(), getEyeY() + 0.25, getZ(), 14, 0.3, 0.3, 0.3, 0.12);
				if (Level5.is(sl)) {
					String[] hint = Level5Factions.samanthaClearHint(sl, blockPosition());
					sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.samantha.clear_exit", hint[0], hint[1])
							.withStyle(ChatFormatting.AQUA));
				} else {
					sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.samantha.clear_generic")
							.withStyle(ChatFormatting.AQUA));
				}
			} else {
				playSound(Monsters.SAMANTHA_PURR, 0.8F, 1.0F);
				sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.samantha.clear_limit")
						.withStyle(ChatFormatting.GREEN));
			}
			return InteractionResult.SUCCESS;
		}

		if (isRegularMeat(held)) {
			if (!sp.isCreative()) held.shrink(1);
			patienceTicks = 0;
			patiencePlayerUuid = null;
			fedPlayers.add(sp.getUUID());
			sl.broadcastEntityEvent(this, EVENT_TALK);
			playSound(Monsters.SAMANTHA_PURR, 0.85F, 1.02F);
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getEyeY() + 0.15, getZ(), 4, 0.2, 0.15, 0.2, 0.02);
			String key = switch (random.nextInt(3)) {
				case 0 -> "message.noclip_backrooms.samantha.vague_1";
				case 1 -> "message.noclip_backrooms.samantha.vague_2";
				default -> "message.noclip_backrooms.samantha.vague_3";
			};
			sp.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GREEN));
			return InteractionResult.SUCCESS;
		}

		if (isPoorMeat(held)) {
			if (!sp.isCreative()) held.shrink(1);
			bristleTicks = 50;
			setAiState(STATE_BRISTLE);
			playSound(Monsters.SAMANTHA_HISS, 0.95F, 1.05F);
			String key = random.nextBoolean()
					? "message.noclip_backrooms.samantha.rotten_1"
					: "message.noclip_backrooms.samantha.rotten_2";
			sp.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.RED));
			return InteractionResult.SUCCESS;
		}

		sl.broadcastEntityEvent(this, EVENT_TALK);
		playSound(Monsters.SAMANTHA_MEOW, 0.85F, 1.0F);
		sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.samantha.want_meat")
				.withStyle(ChatFormatting.GREEN));
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		if (source.getEntity() instanceof ServerPlayer attacker) {
			scratchAndVanish(level, attacker, "message.noclip_backrooms.samantha.anger_hit");
		} else {
			teleportVanish(level);
		}
		return false;
	}

	private void scratchAndVanish(ServerLevel level, ServerPlayer target, String msgKey) {
		setAiState(STATE_BRISTLE);
		level.broadcastEntityEvent(this, EVENT_SCRATCH);
		playSound(Monsters.SAMANTHA_HISS, 1.0F, 1.05F);
		playSound(Monsters.SAMANTHA_SCRATCH, 1.0F, 1.0F);

		float dmg = Math.min(2.0F, Math.max(0.0F, target.getHealth() - 1.0F));
		if (dmg > 0.0F) {
			target.hurtServer(level, level.damageSources().mobAttack(this), dmg);
		}
		target.sendSystemMessage(Component.translatable(msgKey).withStyle(ChatFormatting.RED));
		teleportVanish(level);
	}

	private void teleportVanish(ServerLevel level) {
		playSound(Monsters.SAMANTHA_TELEPORT, 0.95F, 1.0F);
		level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.28, getZ(), 14, 0.25, 0.22, 0.25, 0.03);
		level.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 0.30, getZ(), 18, 0.3, 0.3, 0.3, 0.15);
		if (nookKey != Long.MIN_VALUE) {
			VANISHED_NOOKS.computeIfAbsent(level.dimension(), k -> new HashSet<>()).add(nookKey);
		}
		discard();
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_TALK) {
			talkAnimation.start(tickCount);
		} else if (id == EVENT_SCRATCH) {
			scratchAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putLong("NookKey", nookKey);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		nookKey = input.getLongOr("NookKey", Long.MIN_VALUE);
	}
}
