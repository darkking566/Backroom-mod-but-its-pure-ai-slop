package dev.noclip.backrooms.level12;

import com.mojang.serialization.Codec;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.field.Evidence;
import dev.noclip.backrooms.core.field.PhotoImage;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.core.story.Whispers;
import dev.noclip.backrooms.level12.Level12FurnitureBlock.Pose;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Level 12's per-player work (docs/5-樓層/019-Level12-矩陣.md 二.1-2, 四.4, 四.6, 四.7), from each player's own tick:
 * the mind going the further out you are, the sounds, the room nobody can photograph, and the small events.
 */
final class Level12Events {
	static final SoundEvent HUM = sound("l12_hum"), RING = sound("l12_ring"), CREAK = sound("l12_creak"), BREATH = sound("l12_breath"),
			KNOCK = sound("l12_knock");
	static final int WHISPERS = 4;
	/** The landmark photo pays once a player (四.6); kept across deaths and log-ins. */
	static final AttachmentType<Boolean> PHOTOGRAPHED = AttachmentRegistry.create(dev.noclip.backrooms.BackroomsMod.id("room_photographed"),
			builder -> builder.initializer(() -> false).persistent(Codec.BOOL).copyOnDeath());
	static final String LANDMARK = "level12_room";
	static final int LANDMARK_VALUE = 150;
	/** How long after one small event (1 or 2) before the next can come, in ticks. */
	static final int EVENT_GAP = 45 * 20;

	private static final Map<UUID, Integer> NEXT_EVENT = ServerState.track(new HashMap<>());

	private Level12Events() {
	}

	static void register() {
		PhotoImage.blank(Level12.KEY);
		Whispers.ownLines(Level12.KEY, WHISPERS);
		// only a photo pays it: a tape weighs its frames too, and would pay it again every tape
		Evidence.registerSceneSpot((level, player, eye, look) -> Level12.is(level)
				? new Evidence.Spot(LANDMARK, player.getAttachedOrElse(PHOTOGRAPHED, false) || !camera(player) ? 0 : LANDMARK_VALUE, CLOSE_ENOUGH) : null);
		// marked on the shutter, not when the frame is weighed: a tape weighs frames too
		Evidence.registerFlashListener((level, player) -> {
			if (Level12.is(level)) player.setAttached(PHOTOGRAPHED, true);
		});
		PlayerTicks.register(Level12Events::tick);
	}

	private static boolean camera(ServerPlayer player) {
		return player.getMainHandItem().is(dev.noclip.backrooms.core.field.FieldKit.CAMERA) || player.getOffhandItem().is(dev.noclip.backrooms.core.field.FieldKit.CAMERA);
	}

	/** How many times the hum has been sent (for tests). */
	static int hums;

	/** Far enough that the close-up bonus does not apply: there is nothing to be close to. */
	private static final double CLOSE_ENOUGH = 16;

	private static SoundEvent sound(String path) {
		Identifier id = dev.noclip.backrooms.BackroomsMod.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	private static boolean unwatched(ServerLevel level, Vec3 at) {
		for (ServerPlayer p : level.players()) {
			if (!p.isSpectator() && Level12Plan.seen(p.getEyePosition(), p.getLookAngle(), at)) return false;
		}
		return true;
	}

	static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level12.is(level) || player.tickCount % 20 != 0) return;
		double r = Math.hypot(player.getX(), player.getZ());
		int now = level.getServer().getTickCount();
		boolean playing = !player.isSpectator() && !player.isCreative();
		if (playing) PlayerRpg.drainSanity(player, Level12Plan.drain(r));
		sounds(player, level, r);
		Level12Clues.keep(player, level);
		if (!playing) return;
		Integer next = NEXT_EVENT.get(player.getUUID());
		if (next != null && now < next) return;
		// #1 one more chair, #2 a piece going down: out in the white, never with anyone looking
		boolean done = r > Level12Plan.CLEAR_ROOM + 8
				&& (player.getRandom().nextInt(60) == 0 && oneMore(player, level) || player.getRandom().nextInt(40) == 0 && sink(player, level));
		if (done) NEXT_EVENT.put(player.getUUID(), now + EVENT_GAP);
	}

	private static void sounds(ServerPlayer player, ServerLevel level, double r) {
		Level12Escape.Progress p = Level12Escape.peek(player);
		// 四.2: the hum stops a beat when the sitting is done
		boolean beat = p != null && p.sat >= Level12Escape.SIT && p.sat < Level12Escape.SIT + 60;
		float hum = Level12Plan.hum(r);
		// timed off the player's own count, the same clock as the once-a-second gate above
		if (hum > 0.02F && !beat && player.tickCount % 80 == 0) {
			hear(player, HUM, 0.35F * hum, 1.0F);
			hums++;
		}
		float ring = Level12Plan.ring(r);
		if (ring > 0.01F && player.tickCount % 120 == 0) hear(player, RING, ring, 1.0F);
		// 四.7 #3: under the desk, now and then, something breathes
		if (Level12ChunkGenerator.inRoom(player.getBlockX(), player.getBlockZ()) && player.getRandom().nextInt(45) == 0) {
			level.playSound(null, new BlockPos(Level12ChunkGenerator.DESK_X, Level12ChunkGenerator.FLOOR, Level12ChunkGenerator.DESK_Z), BREATH,
					SoundSource.AMBIENT, 0.25F, 0.9F + player.getRandom().nextFloat() * 0.2F);
		}
		// out where it is thickest, the furniture creaks on its way down
		if (r > Level12Plan.FAR && player.getRandom().nextInt(15) == 0) {
			Vec3 at = player.position().add((player.getRandom().nextDouble() - 0.5) * 30, 0, (player.getRandom().nextDouble() - 0.5) * 30);
			level.playSound(null, BlockPos.containing(at), CREAK, SoundSource.AMBIENT, 0.6F, 0.8F + player.getRandom().nextFloat() * 0.3F);
		}
	}

	/** A sound only this player hears, where they stand. */
	static void hear(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
		player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.AMBIENT, player.getX(),
				player.getEyeY(), player.getZ(), volume, pitch, player.getRandom().nextLong()));
	}

	/** 四.7 #1: a chair where the player has just walked past, behind them. */
	static boolean oneMore(ServerPlayer player, ServerLevel level) {
		Vec3 back = player.getLookAngle().multiply(1, 0, 1).normalize().scale(-(8 + player.getRandom().nextInt(6)));
		BlockPos at = BlockPos.containing(player.getX() + back.x, Level12ChunkGenerator.FLOOR + 1, player.getZ() + back.z);
		if (Level12ChunkGenerator.inRoom(at.getX(), at.getZ()) || Math.hypot(at.getX(), at.getZ()) < Level12Plan.CLEAR_ROOM) return false;
		if (!level.getBlockState(at).isAir() || !unwatched(level, Vec3.atCenterOf(at))) return false;
		Level12Kind kind = player.getRandom().nextBoolean() ? Level12Kind.WOOD_CHAIR : Level12Kind.DINING_CHAIR;
		Direction facing = Direction.from2DDataValue(player.getRandom().nextInt(4));
		level.setBlockAndUpdate(at, Level12ChunkGenerator.furniture(new Level12Plan.Piece(kind, facing, Pose.UPRIGHT, false)));
		return true;
	}

	/** 四.7 #2: something standing near the player goes half into the floor, creaking; a chair that does turns to the door. */
	static boolean sink(ServerPlayer player, ServerLevel level) {
		BlockPos centre = player.blockPosition().atY(Level12ChunkGenerator.FLOOR + 1);
		Level12Plan.Door door = Level12Plan.door(Level12ChunkGenerator.planSeed(level.getChunkSource().randomState()));
		for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-8, 0, -8), centre.offset(8, 0, 8))) {
			BlockState state = level.getBlockState(pos);
			if (!(state.getBlock() instanceof Level12FurnitureBlock) || state.getValue(Level12FurnitureBlock.POSE) != Pose.UPRIGHT) continue;
			if (Level12ChunkGenerator.inRoom(pos.getX(), pos.getZ()) || !unwatched(level, Vec3.atCenterOf(pos))) continue;
			BlockState sunk = state.setValue(Level12FurnitureBlock.POSE, Pose.SUNK);
			if (Level12Blocks.FURNITURE.get(Level12Kind.WOOD_CHAIR) == state.getBlock() || Level12Blocks.FURNITURE.get(Level12Kind.DINING_CHAIR) == state.getBlock()) {
				sunk = sunk.setValue(Level12FurnitureBlock.FACING, Level12Plan.toward(pos.getX(), pos.getZ(), door.x(), door.z()));
			}
			level.setBlockAndUpdate(pos.immutable(), sunk);
			level.playSound(null, pos, CREAK, SoundSource.BLOCKS, 0.8F, 0.8F);
			return true;
		}
		return false;
	}
}
