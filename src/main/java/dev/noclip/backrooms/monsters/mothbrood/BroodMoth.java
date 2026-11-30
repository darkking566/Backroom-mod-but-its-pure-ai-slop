package dev.noclip.backrooms.monsters.mothbrood;

import dev.noclip.backrooms.monsters.smiler.Smiler;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the Entity 4 larva, praetor and queen share: a held pose (curled, asleep, warning) and timed actions that
 * telegraph before they land. Both reach the client by name, matching the clips in monsters/NAME.json.
 * Behaviour: docs/5-樓層/011-Level5-恐怖旅館（道具與實體）.md.
 */
public abstract class BroodMoth extends Monster {
	private static final EntityDataAccessor<Integer> DATA_POSE =
			SynchedEntityData.defineId(BroodMoth.class, EntityDataSerializers.INT);
	/** Above every vanilla entity event. */
	private static final byte EVENT_ACTION = 100;

	/** Client side: the action being played. */
	public final AnimationState actionAnimation = new AnimationState();
	private int shownAction = -1;

	private int actionTick = -1, actionHit, actionLength;
	private Runnable onHit;

	protected BroodMoth(EntityType<? extends BroodMoth> type, Level level) {
		super(type, level);
	}

	/** Clip names of the timed actions; {@link #startAction} takes an index into this. */
	protected abstract String[] actionClips();

	/** Clip names of the held poses; pose 0 is none, so pose n shows clip n - 1. */
	protected String[] poseClips() {
		return new String[0];
	}

	/** One tick of dealing with a target while no action is running. */
	protected abstract void fight(ServerLevel level, LivingEntity target);

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_POSE, 0);
	}

	protected void setPose(int pose) {
		entityData.set(DATA_POSE, pose);
	}

	public int pose() {
		return entityData.get(DATA_POSE);
	}

	public String poseClip() {
		return pose() == 0 ? null : poseClips()[pose() - 1];
	}

	public String actionClip() {
		return shownAction < 0 ? null : actionClips()[shownAction];
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new FightGoal(this));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
		// Moths.
	}

	/** Entity 4 steers by light: carrying none halves how far it notices you, and sneaking halves that again. */
	protected boolean notices(LivingEntity entity, double range) {
		boolean lit = Smiler.isLightItem(entity.getMainHandItem()) || Smiler.isLightItem(entity.getOffhandItem());
		double reach = lit ? range : range * (entity.isShiftKeyDown() ? 0.25 : 0.5);
		return distanceToSqr(entity) <= reach * reach;
	}

	protected boolean acting() {
		return actionTick >= 0;
	}

	protected void startAction(int index, int hit, int length, SoundEvent sound, Runnable effect) {
		actionTick = 0;
		actionHit = hit;
		actionLength = length;
		onHit = effect;
		getNavigation().stop();
		level().broadcastEntityEvent(this, (byte) (EVENT_ACTION + index));
		playSound(sound, 1.0F, getVoicePitch());
	}

	/** Cancels the running action before (or after) it lands. */
	protected void interrupt() {
		actionTick = -1;
		onHit = null;
		level().broadcastEntityEvent(this, (byte) (EVENT_ACTION - 1));
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (!acting()) return;
		getNavigation().stop();
		LivingEntity target = getTarget();
		if (target != null) getLookControl().setLookAt(target, 40, 40);
		actionTick++;
		if (actionTick == actionHit && onHit != null) onHit.run();
		if (actionTick >= actionLength) actionTick = -1;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_ACTION - 1) {
			shownAction = -1;
			actionAnimation.stop();
		} else if (id >= EVENT_ACTION && id < EVENT_ACTION + actionClips().length) {
			shownAction = id - EVENT_ACTION;
			actionAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	private static final class FightGoal extends Goal {
		private final BroodMoth mob;

		FightGoal(BroodMoth mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity target = mob.getTarget();
			return target != null && target.isAlive();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void stop() {
			mob.getNavigation().stop();
		}

		@Override
		public void tick() {
			LivingEntity target = mob.getTarget();
			if (target == null || mob.acting() || !(mob.level() instanceof ServerLevel level)) return;
			mob.getLookControl().setLookAt(target, 40, 40);
			mob.fight(level, target);
		}
	}
}
