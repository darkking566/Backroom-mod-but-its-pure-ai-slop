package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.core.people.Person;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * B20: the Fortress of Submission's cultists (Wikidot: 4 to 9 people who worship the Thing, hostile). They keep to the
 * fortress among its stacked furniture with bone clubs. Come close and one tells you to go; stay inside the walls past
 * that and the nearest two drive you out (blows that knock you back towards the sea), and let you be once you are off
 * the island. Lay a hand on the altar and they all go for you. They can be fought and killed; while someone is near,
 * nobody new turns up, so the dead stay dead until the island is out of sight.
 */
public final class Level7Cultists {
	public static final String TAG = "l7_cultist";
	/** Seconds someone has spent inside the fortress since the warning (0 = not inside, or not yet warned). */
	public static final AttachmentType<Integer> INSIDE = AttachmentRegistry.create(Level7.id("l7_fort_inside"));
	/** Around the fortress: where words are said, the walls, where a chase ends. */
	static final double WARN = 22, WALLS = 9.5, LET_GO = 18;
	/** Seconds inside after the warning before they drive you out; how long the altar's mark lasts. */
	public static final int GRACE = 5, ALTAR_TICKS = 2400;
	/** No new ones while anyone is this close (you never see them arrive). */
	static final double UNSEEN = 40;

	private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, Level7.id("l7_cultist"));
	public static final EntityType<Cultist> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.<Cultist>of(Cultist::new, MobCategory.MISC).sized(0.6F, 2.0F).eyeHeight(1.75F).clientTrackingRange(10).build(KEY));

	private Level7Cultists() {
	}

	static void register() {
		FabricDefaultAttributeRegistry.register(TYPE, Cultist.createCultistAttributes());
	}

	/** How many live at the fortress in this world: 4 to 9. */
	public static int count(long seed) {
		return 4 + (int) Math.floorMod(Level7Layout.regionHash(seed ^ 0xC0175L, 0, 0), 6L);
	}

	public static Vec3 centre() {
		return new Vec3(Level7Layout.FORT_ISLAND_X + 0.5, Level7Layout.FORT_Y + 1, Level7Layout.FORT_ISLAND_Z + 0.5);
	}

	public static List<Cultist> at(ServerLevel level) {
		return level.getEntitiesOfClass(Cultist.class, new AABB(centre(), centre()).inflate(48, 24, 48));
	}

	/** Once a second for each player in Level 7. */
	public static void everySecond(ServerLevel level, ServerPlayer player) {
		Vec3 c = centre();
		double d = Math.sqrt(player.distanceToSqr(c.x, player.getY(), c.z));
		if (d > 96) return;
		List<Cultist> cultists = at(level);
		if (d > UNSEEN && level.getNearestPlayer(c.x, c.y, c.z, UNSEEN, false) == null) {
			fill(level, cultists.size());
			return;
		}
		if (player.isCreative() || player.isSpectator() || cultists.isEmpty()) return;
		long touched = player.getAttachedOrElse(Level7Events.ALTAR_TOUCHED, Long.MIN_VALUE / 2);
		if (level.getGameTime() - touched < ALTAR_TICKS) {
			for (Cultist cultist : cultists) cultist.setTarget(player);
			if (player.getAttachedOrElse(INSIDE, 0) >= 0) say(player, "altar");
			player.setAttached(INSIDE, -1); // marked: no more words
			return;
		}
		int inside = player.getAttachedOrElse(INSIDE, 0);
		if (d <= WALLS) {
			if (inside == 0) say(player, "warn");
			inside = Math.max(1, inside + 1);
			if (inside == GRACE + 1) {
				say(player, "drive");
				cultists.stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(player))).limit(2).forEach(e -> e.setTarget(player));
			}
			player.setAttached(INSIDE, inside);
		} else if (d <= WARN && inside == 0) {
			say(player, "warn");
			player.setAttached(INSIDE, 1);
		} else if (d > LET_GO) {
			if (inside != 0) player.removeAttached(INSIDE);
			for (Cultist cultist : cultists) if (cultist.getTarget() == player) cultist.setTarget(null);
		}
	}

	private static void say(ServerPlayer player, String what) {
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l7_cultist." + what).withStyle(ChatFormatting.DARK_GRAY));
	}

	static void leave(ServerPlayer player) {
		if (player.hasAttached(INSIDE)) player.removeAttached(INSIDE);
	}

	/** Tops the fortress back up to its number, on its floor among the furniture. */
	public static void fill(ServerLevel level, int have) {
		long seed = Level7ChunkGenerator.planSeed(level.getChunkSource().randomState());
		var random = level.getRandom();
		BlockPos centre = BlockPos.containing(centre());
		if (!level.isLoaded(centre)) return;
		for (int n = have, tries = 0; n < count(seed) && tries < 60; tries++) {
			int x = Level7Layout.FORT_MIN_X + 1 + random.nextInt(Level7Layout.FORT_MAX_X - Level7Layout.FORT_MIN_X - 1);
			int z = Level7Layout.FORT_MIN_Z + 1 + random.nextInt(Level7Layout.FORT_MAX_Z - Level7Layout.FORT_MIN_Z - 1);
			BlockPos at = new BlockPos(x, Level7Layout.FORT_Y + 1, z);
			Cultist cultist = TYPE.create(level, EntitySpawnReason.STRUCTURE);
			if (cultist == null) return;
			cultist.snapTo(x + 0.5, at.getY(), z + 0.5, random.nextFloat() * 360, 0);
			if (!level.noCollision(cultist) || level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty()) continue;
			level.addFreshEntity(cultist);
			cultist.addTag(TAG);
			n++;
		}
	}

	/** One of them: a person in tar-black rags with a bone club, kept to the fortress. */
	public static final class Cultist extends Person {
		public Cultist(EntityType<? extends Cultist> type, Level level) {
			super(type, level);
		}

		static AttributeSupplier.Builder createCultistAttributes() {
			return Person.createAttributes().add(Attributes.ATTACK_DAMAGE, 3.0).add(Attributes.ATTACK_KNOCKBACK, 1.4)
					.add(Attributes.FOLLOW_RANGE, 24.0).add(Attributes.MOVEMENT_SPEED, 0.27);
		}

		@Override
		protected void registerGoals() {
			goalSelector.addGoal(0, new FloatGoal(this));
			goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false));
			goalSelector.addGoal(5, new RandomStrollGoal(this, 0.55, 80));
			goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
		}

		@Override
		public void tick() {
			super.tick();
			// Person empties the hand on its first tick (props left from a save); the club goes in after
			if (!level().isClientSide() && tickCount == 2) hold("minecraft:bone");
			if (!level().isClientSide() && tickCount % 20 == 0) {
				Vec3 c = centre();
				if (getTarget() == null && distanceToSqr(c) > WALLS * WALLS) getNavigation().moveTo(c.x, c.y, c.z, 0.6);
				if (getTarget() != null && getTarget().distanceToSqr(c.x, getTarget().getY(), c.z) > LET_GO * LET_GO) setTarget(null);
			}
		}

		@Override
		public boolean removeWhenFarAway(double distance) {
			return false;
		}
	}
}
