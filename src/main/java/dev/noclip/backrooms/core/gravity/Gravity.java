package dev.noclip.backrooms.core.gravity;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.noclip.backrooms.BackroomsMod;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.minecraft.commands.Commands;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Gravity in any of six directions (docs/5-樓層/015-Level8-洞穴系統.md 四.3, route B: the player really turns).
 *
 * <p>An entity whose gravity is not {@link Direction#DOWN} lives in a <em>local frame</em> where its feet point down
 * local -Y: its velocity, yaw and pitch are local, so vanilla's walking, jumping and gravity code runs unchanged; the
 * frame is turned into the world only where it meets the world (collision box, movement, eyes, view, camera, model).
 * Every such place uses {@link #toWorld}/{@link #toLocal} or {@link #rotation}, which are the same exact rotation:
 * <ul>
 *   <li>UP: 180 degrees about Z; EAST: +90 about Z; WEST: -90 about Z; SOUTH: -90 about X; NORTH: +90 about X.</li>
 * </ul>
 * Players turn (this frame); items, arrows and falling blocks only fall the zone's way in world axes (EntityGravity).
 * Where gravity points is {@link GravityZones}; players follow it in {@link #tick}.
 */
public final class Gravity {
	private Gravity() {
	}

	/** Kept apart so the frame math loads without Fabric (unit tests); created in {@link #register()}. */
	public static final class Synced {
		/** Synced to everyone (other players must draw you standing on the wall); not saved, so a relog stands you upright. */
		public static final AttachmentType<Direction> DIRECTION = AttachmentRegistry.create(BackroomsMod.id("gravity"),
				builder -> builder.syncWith(Direction.STREAM_CODEC, AttachmentSyncPredicate.all()));

		private Synced() {
		}
	}

	public static Direction of(Entity entity) {
		return ((GravityHolder) entity).noclip$gravity();
	}

	/** Local up (the way out of the floor) in world coordinates. */
	public static Vec3 up(Direction gravity) {
		return new Vec3(-gravity.getStepX(), -gravity.getStepY(), -gravity.getStepZ());
	}

	public static Vec3 toWorld(Direction gravity, Vec3 v) {
		return switch (gravity) {
			case DOWN -> v;
			case UP -> new Vec3(-v.x, -v.y, v.z);
			case EAST -> new Vec3(-v.y, v.x, v.z);
			case WEST -> new Vec3(v.y, -v.x, v.z);
			case SOUTH -> new Vec3(v.x, v.z, -v.y);
			case NORTH -> new Vec3(v.x, -v.z, v.y);
		};
	}

	public static Vec3 toLocal(Direction gravity, Vec3 v) {
		return switch (gravity) {
			case DOWN -> v;
			case UP -> new Vec3(-v.x, -v.y, v.z);
			case EAST -> new Vec3(v.y, -v.x, v.z);
			case WEST -> new Vec3(-v.y, v.x, v.z);
			case SOUTH -> new Vec3(v.x, -v.z, v.y);
			case NORTH -> new Vec3(v.x, v.z, -v.y);
		};
	}

	/** The same rotation as {@link #toWorld}, for the camera and the model. */
	public static Quaternionf rotation(Direction gravity) {
		float quarter = (float) (Math.PI / 2);
		return switch (gravity) {
			case DOWN -> new Quaternionf();
			case UP -> new Quaternionf().rotationZ(2 * quarter);
			case EAST -> new Quaternionf().rotationZ(quarter);
			case WEST -> new Quaternionf().rotationZ(-quarter);
			case SOUTH -> new Quaternionf().rotationX(-quarter);
			case NORTH -> new Quaternionf().rotationX(quarter);
		};
	}

	/** The upright box (width across, height up from the feet at {@code feet}) turned into the world. */
	public static AABB box(Direction gravity, Vec3 feet, double width, double height) {
		double h = width / 2;
		Vec3 a = toWorld(gravity, new Vec3(-h, 0, -h));
		Vec3 b = toWorld(gravity, new Vec3(h, height, h));
		return new AABB(feet.add(a), feet.add(b));
	}

	/** Turns a player's gravity: the body keeps its middle (so it does not sink into the rock) and starts to fall the new way. */
	public static void set(ServerPlayer player, Direction gravity) {
		Direction old = of(player);
		if (old == gravity) return;
		Vec3 middle = player.getBoundingBox().getCenter();
		Vec3 feet = middle.subtract(toWorld(gravity, new Vec3(0, player.getBbHeight() / 2.0, 0)));
		Vec3 world = toWorld(old, player.getDeltaMovement());
		((GravityHolder) player).noclip$setGravity(gravity);
		if (gravity == Direction.DOWN) player.removeAttached(Synced.DIRECTION);
		else player.setAttached(Synced.DIRECTION, gravity);
		player.setDeltaMovement(toLocal(gravity, world));
		// Keep the client's own aim: it turns yaw and pitch to the new frame itself (GravityClient).
		player.teleportTo(player.level(), feet.x, feet.y, feet.z, Set.of(Relative.X_ROT, Relative.Y_ROT), 0, 0, false);
		player.resetFallDistance();
	}

	private static final Identifier STRENGTH = BackroomsMod.id("gravity_strength");
	/** How far past a zone's edge the body's middle must be before it turns (no flicking back and forth on the seam). */
	static final double DEEP = 0.3;

	/** Once per player tick (core.PlayerTicks): follow the zone the body is in. */
	public static void tick(ServerPlayer player) {
		GravityZones.tick(player);
		ServerLevel level = player.level();
		if (!GravityZones.zoned(level) || player.isPassenger()) {
			strength(player, 1.0F);
			return;
		}
		Vec3 middle = player.getBoundingBox().getCenter();
		GravityZones.Pull pull = GravityZones.at(level, middle);
		strength(player, pull.strength());
		if (pull.direction() == of(player)) return;
		for (Direction d : Direction.values()) {
			Vec3 probe = middle.add(d.getStepX() * DEEP, d.getStepY() * DEEP, d.getStepZ() * DEEP);
			if (GravityZones.at(level, probe).direction() != pull.direction()) return;
		}
		if (!fits(player, pull.direction())) return;
		set(player, pull.direction());
	}

	/** Whether the body, turned about its middle, has room (a turn must never push you into the rock). */
	static boolean fits(ServerPlayer player, Direction gravity) {
		Vec3 middle = player.getBoundingBox().getCenter();
		Vec3 feet = middle.subtract(toWorld(gravity, new Vec3(0, player.getBbHeight() / 2.0, 0)));
		AABB turned = box(gravity, feet, player.getBbWidth(), player.getBbHeight()).deflate(1.0E-7);
		return player.level().noCollision(player, turned);
	}

	/** Strength 0.6..1.4 scales how fast you fall (so how high you jump) and how much a fall hurts; never saved. */
	static void strength(ServerPlayer player, float strength) {
		scale(player.getAttribute(Attributes.GRAVITY), strength);
		scale(player.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER), strength);
	}

	private static void scale(AttributeInstance attribute, float strength) {
		if (attribute == null) return;
		double amount = strength - 1.0;
		AttributeModifier current = attribute.getModifier(STRENGTH);
		if (Math.abs(amount) < 1.0E-6) {
			if (current != null) attribute.removeModifier(STRENGTH);
		} else if (current == null || current.amount() != amount) {
			attribute.addOrUpdateTransientModifier(new AttributeModifier(STRENGTH, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		}
	}

	public static void register() {
		var unused = Synced.DIRECTION;
		GravityZones.register();
		dev.noclip.backrooms.core.PlayerTicks.register(Gravity::tick);
		// Leaving a level always stands you upright again.
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
			if (of(player) != Direction.DOWN) set(player, Direction.DOWN);
			strength(player, 1.0F);
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("backrooms")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("gravity").then(Commands.argument("direction", StringArgumentType.word())
								.suggests((ctx, b) -> {
									for (Direction d : Direction.values()) b.suggest(d.getSerializedName());
									return b.buildFuture();
								})
								.executes(ctx -> {
									ServerPlayer player = ctx.getSource().getPlayerOrException();
									Direction d = Direction.byName(StringArgumentType.getString(ctx, "direction"));
									if (d == null) return 0;
									set(player, d);
									ctx.getSource().sendSuccess(() -> Component.literal("gravity " + d.getSerializedName()), false);
									return 1;
								})))));
	}
}
