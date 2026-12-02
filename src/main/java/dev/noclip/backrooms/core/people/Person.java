package dev.noclip.backrooms.core.people;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * One of the people of the Backrooms (a settlement's resident, a patrol, a shadow at work). They carry no AI of their
 * own: the level that places them walks them about (see level1.Walkers). Each look is its own entity type, so the
 * client knows which clothes to draw (client side: PersonRenderer).
 */
public class Person extends PathfinderMob {
	private static final EntityDataAccessor<Byte> ACTIVITY = SynchedEntityData.defineId(Person.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Float> SEAT_YAW = SynchedEntityData.defineId(Person.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> LOOK_YAW = SynchedEntityData.defineId(Person.class, EntityDataSerializers.FLOAT);
	/** Ticks into the activity (server), and the tickCount it began at (client). */
	private int activityTicks, activityStart;

	public Person(EntityType<? extends Person> type, Level level) {
		super(type, level);
		// What they hold is a prop, never loot.
		setDropChance(EquipmentSlot.MAINHAND, 0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACTIVITY, (byte) 0);
		builder.define(SEAT_YAW, Float.NaN);
		builder.define(LOOK_YAW, Float.NaN);
	}

	public float seatYaw() {
		return entityData.get(SEAT_YAW);
	}

	public float lookYaw() {
		float look = entityData.get(LOOK_YAW);
		return Float.isNaN(look) ? seatYaw() : look;
	}

	public void setSeatedOrientation(float bodyYaw, float headYaw) {
		entityData.set(SEAT_YAW, bodyYaw);
		entityData.set(LOOK_YAW, headYaw);
		setYRot(bodyYaw);
		setYBodyRot(bodyYaw);
		setYHeadRot(headYaw);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (ACTIVITY.equals(key)) activityStart = tickCount;
	}

	public Activity activity() {
		return Activity.values()[entityData.get(ACTIVITY)];
	}

	/** Seconds since the activity began, as the client saw it. */
	public float activitySeconds(float partialTick) {
		return (tickCount - activityStart + partialTick) / 20;
	}

	public void startActivity(Activity activity) {
		entityData.set(ACTIVITY, (byte) activity.ordinal());
		activityTicks = 0;
		hold(activity.held());
	}

	public void stopActivity() {
		if (activity() != Activity.NONE) startActivity(Activity.NONE);
	}

	@Override
	public void aiStep() {
		// Vanilla only advances arm swings for monsters and players; without this the work clip never plays.
		updateSwingTime();
		super.aiStep();
		if (level().isClientSide()) {
			if (activity() == Activity.CARDS || (isNoAi() && xo == getX() && zo == getZ())) {
				yBodyRot = getYRot();
				yBodyRotO = yRotO;
			}
			return;
		}
		// A prop saved in the hand when the world closed would otherwise stay there for good.
		if (tickCount == 1 && activity() == Activity.NONE) hold(null);
		if (activity() != Activity.NONE) tickActivity(activity(), ++activityTicks);
	}

	private void tickActivity(Activity activity, int t) {
		switch (activity) {
			case LOCKER -> {
				if (t == 6) sound(SoundEvents.IRON_TRAPDOOR_OPEN, 0.4F);
				if (t == 18) {
					hold(BackroomsMod.MOD_ID + ":almond_water");
					sound(SoundEvents.ITEM_PICKUP, 0.5F);
				}
				if (t == 30) sound(SoundEvents.IRON_TRAPDOOR_CLOSE, 0.4F);
				if (t == 58 || t == 66 || t == 74) sound(SoundEvents.GENERIC_DRINK.value(), 0.5F);
				if (t == 90) hold(null);
			}
			case COUNT -> {
				if (t % 40 == 20) sound(SoundEvents.CHAIN_PLACE, 0.25F);
			}
			case READ -> {
				if (t % 70 == 35) sound(SoundEvents.BOOK_PAGE_TURN, 0.6F);
			}
			case TYPE -> {
				if (t % 5 == 0 && random.nextInt(3) > 0) sound(SoundEvents.STONE_BUTTON_CLICK_ON, 0.15F);
			}
			case POST -> {
				if (t == 24) {
					hold(null);
					sound(SoundEvents.BARREL_CLOSE, 0.5F);
				}
			}
			case EAT -> {
				if (t == 6) sound(SoundEvents.IRON_TRAPDOOR_OPEN, 0.4F);
				if (t == 18) hold("minecraft:bread");
				if (t == 30) sound(SoundEvents.IRON_TRAPDOOR_CLOSE, 0.4F);
				if (t == 58 || t == 66 || t == 74) sound(SoundEvents.GENERIC_EAT.value(), 0.5F);
				if (t == 90) hold(null);
			}
			case SEARCH -> {
				if (t % 20 == 10) sound(SoundEvents.BARREL_OPEN, 0.25F);
			}
			case STOW -> {
				if (t == 24) {
					hold(null);
					sound(SoundEvents.IRON_TRAPDOOR_CLOSE, 0.4F);
				}
			}
			case CARDS -> {
				int beat = ((getId() & 15) * 10) % 160 + 1;
				if (t % 160 == beat) level().playSound(null, blockPosition(), SoundEvents.BOOK_PAGE_TURN, getSoundSource(), 0.18F, 1.35F);
			}
			case SLEEP, NONE -> {
			}
		}
		if (activity.length > 0 && t >= activity.length) stopActivity();
	}

	@Override
	public boolean isPushable() {
		return activity() != Activity.CARDS && super.isPushable();
	}

	@Override
	protected void doPush(net.minecraft.world.entity.Entity entity) {
		if (activity() != Activity.CARDS) super.doPush(entity);
	}

	/** Puts the item of this id in the hand as a prop, or empties it (null). */
	public void hold(String id) {
		setItemSlot(EquipmentSlot.MAINHAND, id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))));
	}

	private void sound(SoundEvent sound, float volume) {
		level().playSound(null, blockPosition(), sound, getSoundSource(), volume, 1.0F);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.25);
	}
}
