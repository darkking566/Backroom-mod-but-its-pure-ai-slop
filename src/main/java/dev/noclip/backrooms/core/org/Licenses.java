package dev.noclip.backrooms.core.org;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.Home;
import dev.noclip.backrooms.core.floors.Floors;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.trade.ShopRole;
import dev.noclip.backrooms.core.trip.BackroomsDeath;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;

/**
 * Specialist licenses (docs/1-遊戲玩法/組織與總部維度.md, section 4). They replace the old specialization badges (the user,
 * 2026-11-30: one system, no attack bonuses): each organization issues one license to members with enough favor and takes
 * it back when they leave. A player may hold several and uses one at a time, switched only in a safe place. A license
 * never adds damage; it only helps in the field, so a team can talk over who takes what.
 */
public final class Licenses {
	private static final double SAFE_COT_RADIUS = 16.0;
	/** Blocks a surveyor recognizes as a trap or a hazard (ids in this mod's namespace). */
	static final Set<String> TRAP_BLOCKS = Set.of("office_trap_window", "sparking_outlet", "black_sludge", "singularity",
			"angel_statue");

	public enum License {
		/** Bandages and medicine work twice as fast; a bandage used while sneaking pulls a downed teammate back up. */
		FIELD_MEDIC,
		/** The mapping beacon scans in half the time; traps and hazards nearby are pointed out. */
		SURVEYOR,
		/** Flashlights use half the battery. */
		ANOMALY_ENGINEER,
		/** Darkness wears sanity down more slowly; a ringing in the ears warns of something unseen coming close. */
		PSYCHIC,
		/** Organizations sell for a tenth less and pay a tenth more. */
		NEGOTIATOR;

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static License byId(String id) {
			if (id == null || id.isEmpty()) return null;
			for (License l : values()) if (l.id().equals(id)) return l;
			return null;
		}

		public Component title() {
			return Component.translatable("license.noclip_backrooms." + id());
		}

		public Component perkText() {
			return Component.translatable("license.noclip_backrooms." + id() + ".perk");
		}
	}

	private Licenses() {
	}

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(LicenseActionPayload.TYPE, LicenseActionPayload.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(LicenseActionPayload.TYPE, (payload, context) -> {
			if (!"equip".equals(payload.action())) return;
			License target = License.byId(payload.license());
			if (!payload.license().isEmpty() && target == null) return;
			equip(context.player(), target, true);
		});
		ServerTickEvents.END_SERVER_TICK.register(Licenses::tick);
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(
				Commands.literal("meg").then(Commands.literal("license")
						.then(Commands.literal("status").executes(ctx -> {
							status(ctx.getSource().getPlayerOrException());
							return 1;
						}))
						.then(Commands.literal("equip").then(Commands.argument("id", StringArgumentType.word()).executes(ctx -> {
							String raw = StringArgumentType.getString(ctx, "id");
							License l = "none".equalsIgnoreCase(raw) ? null : License.byId(raw);
							if (l == null && !"none".equalsIgnoreCase(raw)) return 0;
							return equip(ctx.getSource().getPlayerOrException(), l, true) ? 1 : 0;
						}))))));
	}

	/** The license in use, or null. Works on both sides (the standing is sent to its player). */
	public static License active(Player player) {
		return player == null ? null : License.byId(Orgs.standing(player).activeLicense());
	}

	public static boolean using(Player player, License license) {
		return active(player) == license;
	}

	/** The licenses held, in the order the organizations are listed. */
	public static List<License> held(Player player) {
		return Orgs.standing(player).licenses().stream().map(License::byId).filter(java.util.Objects::nonNull).toList();
	}

	/** Safe places: home (the Overworld, the headquarters), or within 16 blocks of the cot a trip settled at. */
	public static boolean inSafeZone(Player player) {
		if (player == null) return false;
		if (Home.isHome(player.level().dimension())) return true;
		if (player instanceof ServerPlayer sp) {
			var spot = dev.noclip.backrooms.core.trip.Trips.settledSpot(sp);
			return spot != null && spot.dimension().equals(sp.level().dimension()) && sp.blockPosition().closerThan(spot.pos(), SAFE_COT_RADIUS);
		}
		return false;
	}

	/** Puts a held license in use, or none ({@code license == null}); only in a safe place when {@code checkSafeZone}. */
	public static boolean equip(ServerPlayer player, License license, boolean checkSafeZone) {
		OrgStanding standing = Orgs.standing(player);
		if (license != null && !standing.licenses().contains(license.id())) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.license.not_held", license.title()).withStyle(ChatFormatting.RED));
			return false;
		}
		if (checkSafeZone && !inSafeZone(player)) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.license.safe_zone_only").withStyle(ChatFormatting.RED));
			return false;
		}
		Orgs.set(player, standing.withActive(license == null ? "" : license.id()));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.7F, 1.2F);
		player.sendSystemMessage(license == null
				? Component.translatable("message.noclip_backrooms.license.unequipped").withStyle(ChatFormatting.GRAY)
				: Component.translatable("message.noclip_backrooms.license.equipped", license.title()).withStyle(ChatFormatting.GOLD));
		return true;
	}

	private static void status(ServerPlayer player) {
		License active = active(player);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.license.status",
				active == null ? Component.translatable("ui.noclip_backrooms.badge.none") : active.title(),
				held(player).size(), License.values().length).withStyle(ChatFormatting.AQUA));
		for (License l : held(player)) {
			player.sendSystemMessage(Component.literal(" - ").append(l.title().copy().withStyle(ChatFormatting.GOLD))
					.append(Component.literal("：")).append(l.perkText().copy().withStyle(ChatFormatting.GREEN)));
		}
	}

	// ---- The Manila Room's old master: once he sold badges; now he only talks (the user, 2026-11-30) ----

	public static Person spawnMartialMaster(ServerLevel level, double x, double y, double z) {
		Person person = People.type(ShopRole.MARTIAL_MASTER.look()).create(level, EntitySpawnReason.EVENT);
		if (person == null) return null;
		person.snapTo(x, y, z, 0.0F, 0.0F);
		person.setNoAi(true);
		person.setInvulnerable(true);
		person.setPersistenceRequired();
		level.addFreshEntity(person);
		person.addTag(ShopRole.MARTIAL_MASTER.tag());
		person.setCustomName(ShopRole.MARTIAL_MASTER.title());
		person.setCustomNameVisible(true);
		return person;
	}

	/** What the old master says: a line about the licenses the organizations hand out. */
	public static void martialMasterTalk(ServerPlayer player) {
		int line = player.getRandom().nextInt(4);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.martial_master.talk." + line).withStyle(ChatFormatting.AQUA));
	}

	// ---- What each license does ----

	/** A medicine's cooldown, halved for a field medic. */
	public static int medicineCooldown(Player player, int ticks) {
		return using(player, License.FIELD_MEDIC) ? Math.max(1, ticks / 2) : ticks;
	}

	/**
	 * A field medic using a bandage while sneaking pulls a downed teammate (one in the same level) back up beside them.
	 * Returns whether someone was revived; the bandage is then spent on them.
	 */
	public static boolean medicRevive(ServerPlayer medic) {
		if (!medic.isShiftKeyDown() || !using(medic, License.FIELD_MEDIC) || BackroomsDeath.isDowned(medic)) return false;
		String level = Floors.key(medic.level());
		if (level == null) return false;
		for (ServerPlayer downed : BackroomsDeath.downedPlayers(medic.level().getServer(), medic)) {
			if (downed.level() != medic.level()) continue;
			return BackroomsDeath.reviveAll(medic, medic.level(), level, Floors.of(medic), List.of(downed)) > 0;
		}
		return false;
	}

	/** How long a mapping beacon scans for this player (a surveyor: half). */
	public static int beaconScanTicks(Player owner, int ticks) {
		return using(owner, License.SURVEYOR) ? ticks / 2 : ticks;
	}

	/** Whether a lit flashlight skips its battery drain this second (an anomaly engineer's every other second). */
	public static boolean saveBattery(Player player, long gameTime) {
		return using(player, License.ANOMALY_ENGINEER) && (gameTime / 20) % 2 == 0;
	}

	/** How much of the darkness' sanity drain a player takes (a psychic: 60%). */
	public static float darknessDrain(Player player) {
		return using(player, License.PSYCHIC) ? 0.6F : 1.0F;
	}

	/** An organization's selling price for this player (a negotiator pays a tenth less). */
	public static int buyPrice(Player player, int price) {
		return using(player, License.NEGOTIATOR) ? Math.max(1, (int) Math.floor(price * 0.9)) : price;
	}

	/** What an organization pays this player (a negotiator gets a tenth more). */
	public static int sellPrice(Player player, int price) {
		return using(player, License.NEGOTIATOR) ? (int) Math.ceil(price * 1.1) : price;
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		if (now % 40 != 0) return;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isSpectator() || Floors.key(player.level()) == null) continue;
			License license = active(player);
			if (license == License.PSYCHIC) sense(player, now);
			else if (license == License.SURVEYOR && now % 80 == 0) spotTraps(player);
		}
	}

	private static final java.util.Map<java.util.UUID, Integer> LAST_RING = new java.util.HashMap<>();

	/** A psychic hears a ringing when something hostile is within 14 blocks and out of sight. */
	private static void sense(ServerPlayer player, int now) {
		Integer last = LAST_RING.get(player.getUUID());
		if (last != null && now - last < 200 && now >= last) return;
		ServerLevel level = player.level();
		for (Monster m : level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(14), Monster::isAlive)) {
			if (seen(player, m)) continue;
			LAST_RING.put(player.getUUID(), now);
			player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.AMETHYST_BLOCK_RESONATE),
					SoundSource.PLAYERS, player.getX(), player.getEyeY(), player.getZ(), 0.6F, 1.9F, level.getRandom().nextLong()));
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.license.psychic_ring").withStyle(ChatFormatting.DARK_PURPLE));
			return;
		}
	}

	private static boolean seen(ServerPlayer player, Monster monster) {
		var look = player.getViewVector(1.0F);
		var to = monster.getEyePosition().subtract(player.getEyePosition()).normalize();
		if (look.dot(to) < 0.5) return false;
		return player.level().clip(new ClipContext(player.getEyePosition(), monster.getEyePosition(), ClipContext.Block.VISUAL,
				ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
	}

	/** A surveyor is told when a known trap or hazard is within six blocks. */
	private static void spotTraps(ServerPlayer player) {
		BlockPos at = player.blockPosition();
		ServerLevel level = player.level();
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-6, -3, -6), at.offset(6, 3, 6))) {
			var id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
			if (!id.getNamespace().equals(BackroomsMod.MOD_ID) || !TRAP_BLOCKS.contains(id.getPath())) continue;
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.license.surveyor_trap",
					level.getBlockState(pos).getBlock().getName(), (int) Math.sqrt(pos.distSqr(at))).withStyle(ChatFormatting.YELLOW));
			return;
		}
	}
}
