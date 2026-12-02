package dev.noclip.backrooms.headquarters;

import com.mojang.serialization.Codec;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.Home;
import dev.noclip.backrooms.core.trip.Extraction;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The headquarters dimension (docs/1-遊戲玩法/組織與總部維度.md): every organisation's headquarters in one dimension,
 * each in its own zone {@link #SPACING} blocks from the next along X (M.E.G. at the origin), with nothing between and
 * a ring of barrier blocks round each, so nobody walks, flies or pearls from one to another. The only ways in are the
 * doors in the outposts in the Backrooms (OutpostDoorBlock); the way out is a transport pad (Departure).
 *
 * For the organisations batch (core.org) and each organisation's own batch (org.<id>): {@link #registerZone} builds a
 * headquarters, {@link #send} takes someone there, {@link #orgAt} says whose ground a block is on.
 */
public final class Headquarters {
	public static final ResourceKey<Level> LEVEL = Home.HEADQUARTERS;
	/** Blocks from one zone's middle to the next. */
	public static final int SPACING = 5000;
	/**
	 * The organisations, in zone order (the zone of the n-th is at x = n * SPACING). The ids are the organisations
	 * batch's (data/noclip_backrooms/organizations/<id>.json); new ones go at the end so no zone moves.
	 */
	public static final List<String> ORGS = List.of("meg", "bntg", "uec", "bbar", "remodeling_co", "robotics", "black_knights",
			"eternal_repository", "eyes_of_argos", "followers_of_jerry", "imbh", "iron_fist", "kalag_institute", "the_lost",
			"masked_maidens");
	/** The level a player last came in from (the outpost's level), where setting out without a teammate goes. */
	public static final AttachmentType<String> CAME_FROM = AttachmentRegistry.create(BackroomsMod.id("headquarters_came_from"),
			builder -> builder.persistent(Codec.STRING).copyOnDeath());
	/** How near a call for a pickup must be to an outpost's door to be answered. */
	static final int PICKUP_RANGE = 48;
	private static final Map<String, ZonePlan> PLANS = new ConcurrentHashMap<>();

	/** A position in a zone: whose it is, its plan, and the position in the zone's own coordinates. */
	public record Zone(String org, ZonePlan plan, int x, int z) {
	}

	private Headquarters() {
	}

	public static boolean is(@Nullable Level level) {
		return level != null && level.dimension() == LEVEL;
	}

	public static boolean is(@Nullable ResourceKey<Level> dimension) {
		return dimension == LEVEL;
	}

	/** Builds an organisation's headquarters in its zone. */
	public static void registerZone(String org, ZonePlan plan) {
		if (!ORGS.contains(org)) throw new IllegalArgumentException("not an organisation of the headquarters: " + org);
		PLANS.put(org, plan);
	}

	public static @Nullable ZonePlan plan(String org) {
		return PLANS.get(org);
	}

	/** The middle of an organisation's zone, in the dimension's coordinates. */
	public static BlockPos zoneOf(String org) {
		int index = ORGS.indexOf(org);
		if (index < 0) throw new IllegalArgumentException("not an organisation of the headquarters: " + org);
		return new BlockPos(index * SPACING, 0, 0);
	}

	/** Whose zone (x, z) lies in, or null between zones. */
	public static @Nullable String orgAt(int x, int z) {
		int index = Math.floorDiv(x + SPACING / 2, SPACING);
		if (index < 0 || index >= ORGS.size() || Math.abs(z) >= SPACING / 2) return null;
		return ORGS.get(index);
	}

	/** The built zone (x, z) lies in, with the position in its own coordinates; null where nothing is built. */
	public static @Nullable Zone zone(int x, int z) {
		String org = orgAt(x, z);
		if (org == null) return null;
		ZonePlan plan = PLANS.get(org);
		if (plan == null) return null;
		return new Zone(org, plan, x - ORGS.indexOf(org) * SPACING, z);
	}

	public static @Nullable ServerLevel level(MinecraftServer server) {
		return server.getLevel(LEVEL);
	}

	/** Takes someone to an organisation's headquarters; false (and they stay) if it is not built yet. */
	public static boolean send(ServerPlayer player, String org) {
		ServerLevel level = level(player.level().getServer());
		ZonePlan plan = PLANS.get(org);
		if (level == null || plan == null) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.headquarters.not_built").withStyle(ChatFormatting.GRAY));
			return false;
		}
		BlockPos middle = zoneOf(org);
		Vec3 at = plan.arrival().add(middle.getX(), 0, middle.getZ());
		level.getChunk(BlockPos.containing(at));
		player.stopRiding();
		player.resetFallDistance();
		player.teleport(new TeleportTransition(level, at, Vec3.ZERO, plan.arrivalYaw(), 0, TeleportTransition.PLAY_PORTAL_SOUND));
		return true;
	}

	public static void register() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, BackroomsMod.id("headquarters"), HeadquartersChunkGenerator.CODEC);
		OutpostDoors.register();
		Departure.register();
		CodexBlocks.register();
		Codex.register();
		Memorial.register();
		// Whoever gets out of the Backrooms some other way is taken in by M.E.G.
		Home.setReceiver(player -> send(player, "meg"));
		// A call for a pickup is answered at an outpost, by the organisation whose door it is (the user, 2026-11-30).
		Extraction.setPickup((player, at) -> {
			String org = OutpostDoors.orgNear(player.level(), BlockPos.containing(at), PICKUP_RANGE);
			return org == null || PLANS.get(org) == null ? null : picked -> send(picked, org);
		});
		ServerTickEvents.END_SERVER_TICK.register(Headquarters::tick);
		// Dying in a headquarters wakes you in the Backrooms, in Level 0, as falling in does (the plan, "二、怎麼進出").
		net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (!alive && is(oldPlayer.level()) && !newPlayer.isCreative() && !newPlayer.isSpectator()) {
				dev.noclip.backrooms.core.LevelExits.fallInto(newPlayer, "0");
			}
		});
		dev.noclip.backrooms.core.trip.Trips.setOrgHome(Headquarters::send);
		// A bed in a headquarters: settling with that organisation, not sleeping (2026-12-01).
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (!is(level) || !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof net.minecraft.world.level.block.BedBlock)) {
				return InteractionResult.PASS;
			}
			if (player instanceof ServerPlayer serverPlayer) {
				String org = orgAt(hit.getBlockPos().getX(), hit.getBlockPos().getZ());
				if (org != null) settleHome(serverPlayer, org);
			}
			return InteractionResult.SUCCESS;
		});
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) ->
				!is(level) || player.isCreative() || !fixed(pos));
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (!is(level) || player.isCreative() || !(player.getItemInHand(hand).getItem() instanceof BlockItem)) return InteractionResult.PASS;
			BlockPos clicked = hit.getBlockPos();
			BlockPos target = level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.relative(hit.getDirection());
			if (!fixed(target)) return InteractionResult.PASS;
			// Lockers, pads, doors and workstations still answer a click; only building onto the organisation's is refused.
			Zone zone = zone(clicked.getX(), clicked.getZ());
			if (zone != null && zone.plan().answersClicks(level.getBlockState(clicked).getBlock())) return InteractionResult.PASS;
			if (player instanceof ServerPlayer serverPlayer) {
				serverPlayer.sendOverlayMessage(Component.translatable("message.noclip_backrooms.headquarters.no_building").withStyle(ChatFormatting.GRAY));
			}
			return InteractionResult.FAIL;
		});
	}

	/** Whether a block belongs to an organisation's buildings (or lies where nothing is built: nobody builds in the void). */
	public static boolean fixed(BlockPos pos) {
		Zone zone = zone(pos.getX(), pos.getZ());
		if (zone == null) return true;
		if (Math.hypot(zone.x() + 0.5, zone.z() + 0.5) >= zone.plan().radius()) return true;
		return zone.plan().fixed(zone.x(), pos.getY(), zone.z());
	}

	/** Past a zone's edge there is nothing: whoever gets out there (or falls) is brought back to its arrival. */
	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 10 != 0) return;
		ServerLevel level = level(server);
		if (level == null) return;
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator() || player.isCreative()) continue;
			Zone zone = zone(player.getBlockX(), player.getBlockZ());
			boolean out = zone == null || Math.hypot(zone.x(), zone.z()) > zone.plan().radius() + 2 || player.getY() < level.getMinY() + 1;
			if (!out) continue;
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.headquarters.boundary").withStyle(ChatFormatting.RED));
			String org = zone != null ? zone.org() : orgAt(player.getBlockX(), player.getBlockZ());
			send(player, org != null && PLANS.containsKey(org) ? org : "meg");
		}
	}

	/** Settles the player with this organisation: dying in the Backrooms they wake here (core.trip.Trips.HOME_ORG). */
	public static void settleHome(ServerPlayer player, String org) {
		boolean already = org.equals(player.getAttached(dev.noclip.backrooms.core.trip.Trips.HOME_ORG));
		player.setAttached(dev.noclip.backrooms.core.trip.Trips.HOME_ORG, org);
		player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.WOOL_PLACE,
				net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 0.8F);
		if (already) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.headquarters.settled_already",
					Component.translatable("org.noclip_backrooms." + org)));
			return;
		}
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.headquarters.settled",
				Component.translatable("org.noclip_backrooms." + org)).withStyle(ChatFormatting.GREEN));
	}
}
