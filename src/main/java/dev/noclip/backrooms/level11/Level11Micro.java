package dev.noclip.backrooms.level11;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.field.Evidence;
import dev.noclip.backrooms.core.story.Whispers;
import dev.noclip.backrooms.level11.L11.Mat;
import dev.noclip.backrooms.level11.Level11Layout.Building;
import dev.noclip.backrooms.level11.Level11Layout.Ring;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.faceling.Faceling;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 11 ambience & micro-events (B26, 主檔第四節 & 第六節): tuned vanilla city/edge/dead soundscapes, 8 level
 * micro-events, persisted Capital missing-persons board, 8 level whispers, and exit scene-photo spots.
 */
public final class Level11Micro {
	public enum Kind {
		CAR_MOVED,
		BILLBOARD_SWAP,
		SUDDEN_ROADWORK,
		MALTOSE_AIRDROP,
		DISAPPEARANCE,
		SUBWAY_RUMBLE,
		STREET_BLACKOUT,
		FOLLOWED_FACELING
	}

	static final int MAX_MISSING = 24;
	static final int BLACKOUT_TICKS = 120;
	static final int WHISPER_COUNT = 8;
	static final String FOLLOW_TAG = "noclip_backrooms_l11_micro_faceling";

	private static final List<String> INITIAL_MISSING = List.of(
			"Lin Shu-Wei (Last seen: Fourth St.)",
			"Marcus Vance (North Canal Bridge)",
			"Hana Sato (Elevator Lobby, Block 3B)");

	private static final List<String> NAME_POOL = List.of(
			"Chen Po-Hao", "Clara Hoffman", "Daisuke Mori", "Nadia Kowalski",
			"Tariq Hassan", "Evan Mercer", "Yuna Park", "Mateo Ruiz",
			"Rina Takahashi", "Jonas Lind", "Hector Ayala", "Mei-Ling Wu");

	private static final List<String> PLACE_POOL = List.of(
			"Exit Street North Barricade", "Empty Tram Overpass", "South Park Bus Shelter",
			"Old Church Alley", "Dry Goods Loading Bay", "Canal Footbridge",
			"Closed Mall Entrance", "Unfinished Tower Floor 4");

	private record BlackoutKey(ResourceKey<Level> dim, BlockPos pos) {
	}

	private record BlackoutValue(BlockState previous, long restoreTick) {
	}

	private static final Map<BlackoutKey, BlackoutValue> BLACKOUTS = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> SOUND_CD = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> EVENT_CD = ServerState.track(new HashMap<>());

	private Level11Micro() {
	}

	static void register() {
		Whispers.ownLines(Level11.KEY, WHISPER_COUNT);
		Evidence.registerSceneSpot(Level11Micro::sceneSpot);
		PlayerTicks.register(Level11Micro::tick);
	}

	// --- pure helpers (unit-testable without Minecraft registries) --------------------------------------------------

	/** Adds {@code entry} to the head of {@code current}, capping at {@link #MAX_MISSING} entries. */
	public static List<String> appendMissing(List<String> current, String entry) {
		if (entry == null || entry.isBlank()) return List.copyOf(current);
		List<String> next = new ArrayList<>();
		next.add(entry);
		for (String s : current) {
			if (!s.equals(entry) && next.size() < MAX_MISSING) next.add(s);
		}
		return List.copyOf(next);
	}

	/** Formats the generated missing-persons entry deterministically for an index >= 0. */
	public static String generatedMissingEntry(int index) {
		int i = Math.floorMod(index, NAME_POOL.size() * PLACE_POOL.size());
		String person = NAME_POOL.get(i % NAME_POOL.size());
		String place = PLACE_POOL.get((i / NAME_POOL.size()) % PLACE_POOL.size());
		return person + " (" + place + ")";
	}

	/** Matches the exit-street corridor across {@code streetBox}. */
	public static boolean isInExitStreetAim(int x, int z, int[] sb) {
		return x >= sb[0] && x <= sb[2] && z >= sb[1] && z <= sb[3];
	}

	// --- saved missing-persons board --------------------------------------------------------------------------------

	public static final class MissingData extends SavedData {
		private List<String> names = new ArrayList<>(INITIAL_MISSING);
		private int nextIndex;

		private record Saved(List<String> names, int nextIndex) {
		}

		private static final Codec<Saved> SAVED = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.listOf().optionalFieldOf("names", INITIAL_MISSING).forGetter(Saved::names),
				Codec.INT.optionalFieldOf("next_index", 0).forGetter(Saved::nextIndex)
		).apply(i, Saved::new));

		private static final Codec<MissingData> CODEC = SAVED.xmap(MissingData::fromSaved, MissingData::toSaved);

		public static final SavedDataType<MissingData> TYPE = new SavedDataType<>(
				Level11.id("missing_board"), MissingData::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

		public MissingData() {
		}

		static MissingData get(ServerLevel level) {
			return level.getDataStorage().computeIfAbsent(TYPE);
		}

		private static MissingData fromSaved(Saved s) {
			MissingData d = new MissingData();
			d.names = new ArrayList<>(s.names.isEmpty() ? INITIAL_MISSING : s.names);
			d.nextIndex = Math.max(0, s.nextIndex);
			return d;
		}

		private Saved toSaved() {
			return new Saved(List.copyOf(names), nextIndex);
		}
	}

	public static List<String> missingList(ServerLevel level) {
		return List.copyOf(MissingData.get(level).names);
	}

	static String recordDisappearance(ServerLevel level, @Nullable String customName) {
		MissingData data = MissingData.get(level);
		String entry = (customName == null || customName.isBlank())
				? generatedMissingEntry(data.nextIndex++)
				: customName;
		data.names = new ArrayList<>(appendMissing(data.names, entry));
		data.setDirty();
		return entry;
	}

	// --- Polaroid exit scene spot -----------------------------------------------------------------------------------

	public static Evidence.@Nullable Spot sceneSpot(ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 look) {
		if (!Level11.is(level) || look.lengthSqr() < 1.0E-6) return null;
		long seed = Level11ExitWatch.seed(level);
		Vec3 dir = look.normalize();
		Vec3 end = eye.add(dir.scale(24.0));
		double reach = level.clip(new ClipContext(eye, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player))
				.getLocation().distanceTo(eye) + 0.5;
		int[] sb = Level11Exits.streetBox();
		for (double d = 1.0; d <= reach; d += 0.75) {
			BlockPos pos = BlockPos.containing(eye.add(dir.scale(d)));
			BlockState st = level.getBlockState(pos);
			if (st.getBlock() instanceof Level11ExitBlock) return new Evidence.Spot("l11_exit", 55, d);
			if (Level11Exits.manhole(seed, pos.getX(), pos.getZ()) != null) return new Evidence.Spot("l11_exit", 55, d);
			Building b = Level11Layout.buildingAt(seed, pos.getX(), pos.getZ());
			if (b != null && Level11Exits.doorKey(seed, b) != null && st.getBlock() instanceof DoorBlock) {
				return new Evidence.Spot("l11_exit", 55, d);
			}
			if (isInExitStreetAim(pos.getX(), pos.getZ(), sb)
					&& (st.is(Level11Blocks.block(Mat.ROAD_MARK))
							|| st.is(Level11Blocks.block(Mat.DOOR_GLASS))
							|| st.is(Level11Blocks.block(Mat.DOOR_OFFICE)))) {
				return new Evidence.Spot("l11_exit", 55, d);
			}
		}
		return null;
	}

	// --- periodic tick: soundscape + blackouts + ambient micro-events -----------------------------------------------

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level11.is(level)) return;
		long now = level.getGameTime();
		if (level.players().getFirst() == player && !BLACKOUTS.isEmpty()) restoreExpiredBlackouts(level, now);
		if (player.isSpectator() || now % 20 != 0) return;

		// Subtle vanilla-tuned ambient soundscape by ring
		long soundNext = SOUND_CD.getOrDefault(player.getUUID(), 0L);
		if (now >= soundNext) {
			SOUND_CD.put(player.getUUID(), now + 260 + level.getRandom().nextInt(260));
			playSoundscape(level, player);
		}

		// Infrequent background micro-event roll outside bases (~every 3-6 minutes)
		long eventNext = EVENT_CD.getOrDefault(player.getUUID(), 0L);
		if (eventNext == 0L) {
			EVENT_CD.put(player.getUUID(), now + 2400 + level.getRandom().nextInt(2400));
		} else if (now >= eventNext) {
			EVENT_CD.put(player.getUUID(), now + 3600 + level.getRandom().nextInt(3600));
			if (Level11Bases.around(player.getBlockX(), player.getBlockZ()) == null) {
				Kind[] pool = Kind.values();
				trigger(level, player, pool[level.getRandom().nextInt(pool.length)]);
			}
		}
	}

	private static void playSoundscape(ServerLevel level, ServerPlayer player) {
		Ring ring = Level11Layout.ring(player.getBlockX(), player.getBlockZ());
		RandomSource rng = level.getRandom();
		double angle = rng.nextDouble() * Math.PI * 2;
		double dist = 10 + rng.nextInt(14);
		BlockPos at = BlockPos.containing(player.getX() + Math.cos(angle) * dist, player.getY(), player.getZ() + Math.sin(angle) * dist);
		if (ring == Ring.HUB) {
			int pick = rng.nextInt(3);
			if (pick == 0) level.playSound(null, at, SoundEvents.BEACON_AMBIENT, SoundSource.AMBIENT, 0.14F, 0.65F);
			else if (pick == 1) level.playSound(null, at, SoundEvents.MINECART_RIDING, SoundSource.AMBIENT, 0.10F, 0.55F);
			else level.playSound(null, at, SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 0.08F, 0.50F);
		} else {
			int pick = rng.nextInt(2);
			if (pick == 0) level.playSound(null, at, SoundEvents.ELYTRA_FLYING, SoundSource.AMBIENT, 0.16F, 0.55F);
			else level.playSound(null, at, SoundEvents.IRON_DOOR_CLOSE, SoundSource.AMBIENT, 0.12F, 0.50F);
		}
	}

	static void restoreExpiredBlackouts(ServerLevel level, long now) {
		ResourceKey<Level> dim = level.dimension();
		Iterator<Map.Entry<BlackoutKey, BlackoutValue>> it = BLACKOUTS.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<BlackoutKey, BlackoutValue> e = it.next();
			if (!e.getKey().dim().equals(dim) || now < e.getValue().restoreTick()) continue;
			BlockPos pos = e.getKey().pos();
			if (level.isLoaded(pos)) {
				level.setBlock(pos, e.getValue().previous(), Block.UPDATE_CLIENTS);
			}
			it.remove();
		}
	}

	static int activeBlackoutCount() {
		return BLACKOUTS.size();
	}

	// --- the 8 micro-events -----------------------------------------------------------------------------------------

	public static boolean trigger(ServerLevel level, ServerPlayer player, Kind kind) {
		if (!Level11.is(level)) return false;
		return switch (kind) {
			case CAR_MOVED -> triggerCarMoved(level, player);
			case BILLBOARD_SWAP -> triggerBillboardSwap(level, player);
			case SUDDEN_ROADWORK -> triggerRoadwork(level, player);
			case MALTOSE_AIRDROP -> triggerMaltoseAirdrop(level, player);
			case DISAPPEARANCE -> triggerDisappearance(level, player);
			case SUBWAY_RUMBLE -> triggerSubwayRumble(level, player);
			case STREET_BLACKOUT -> triggerBlackout(level, player);
			case FOLLOWED_FACELING -> triggerFollowedFaceling(level, player);
		};
	}

	private static boolean triggerCarMoved(ServerLevel level, ServerPlayer player) {
		if (Level11StreetShift.tryShift(level, player, Level11StreetShift.ShiftKind.CAR)) return true;
		BlockPos spot = findOpenSurface(level, player.blockPosition(), 12, Mat.ASPHALT);
		if (spot == null) return false;
		// Place a temporary single sedan front/chassis or move via existing shift helper when on wide asphalt
		level.playSound(null, spot, SoundEvents.MINECART_INSIDE, SoundSource.AMBIENT, 0.25F, 0.7F);
		return true;
	}

	private static boolean triggerBillboardSwap(ServerLevel level, ServerPlayer player) {
		if (Level11StreetShift.tryShift(level, player, Level11StreetShift.ShiftKind.BILLBOARD)) return true;
		Block b0 = Level11Blocks.block(Mat.BILLBOARD);
		Block b1 = Level11Blocks.block(Mat.BILLBOARD_ALT);
		Block b2 = Level11Blocks.block(Mat.BILLBOARD_GLITCH);
		BlockPos c = player.blockPosition();
		for (int dx = -24; dx <= 24; dx++) {
			for (int dz = -24; dz <= 24; dz++) {
				for (int dy = 1; dy <= 10; dy++) {
					BlockPos p = c.offset(dx, dy - c.getY() + Level11Layout.GROUND, dz);
					if (!level.isLoaded(p)) continue;
					BlockState st = level.getBlockState(p);
					if (st.is(b0) || st.is(b1)) {
						Block next = st.is(b0) ? b2 : b0;
						level.setBlock(p, next.defaultBlockState().setValue(Level11FacingBlock.FACING,
								st.getValue(Level11FacingBlock.FACING)), Block.UPDATE_CLIENTS);
						return true;
					}
				}
			}
		}
		return false;
	}

	private static boolean triggerRoadwork(ServerLevel level, ServerPlayer player) {
		if (Level11StreetShift.tryShift(level, player, Level11StreetShift.ShiftKind.ROADWORK)) return true;
		BlockPos spot = findOpenSurface(level, player.blockPosition(), 10, Mat.ASPHALT);
		if (spot == null) return false;
		Block barrier = Level11Blocks.prop("construction_barrier");
		Block cone = Level11Blocks.prop("traffic_cone");
		level.setBlock(spot, barrier.defaultBlockState(), Block.UPDATE_CLIENTS);
		if (level.getBlockState(spot.east()).isAir()) level.setBlock(spot.east(), cone.defaultBlockState(), Block.UPDATE_CLIENTS);
		return true;
	}

	private static boolean triggerMaltoseAirdrop(ServerLevel level, ServerPlayer player) {
		BlockPos spot = findOpenSurface(level, player.blockPosition(), 8, Mat.SIDEWALK);
		if (spot == null) spot = findOpenSurface(level, player.blockPosition(), 10, null);
		if (spot == null) return false;
		BlockPos cratePos = spot;
		if (level.getBlockState(cratePos).isAir()) {
			level.setBlock(cratePos, Level11Blocks.prop("crate_small").defaultBlockState(), Block.UPDATE_CLIENTS);
		}
		spawnDrop(level, cratePos.above(), new ItemStack(Items.BREAD, 2));
		spawnDrop(level, cratePos.above(), maltoseNote());
		level.playSound(null, cratePos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7F, 0.9F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l11.micro.airdrop").withStyle(ChatFormatting.YELLOW));
		return true;
	}

	private static boolean triggerDisappearance(ServerLevel level, ServerPlayer player) {
		recordDisappearance(level, null);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l11.micro.disappear").withStyle(ChatFormatting.GRAY));
		return true;
	}

	private static boolean triggerSubwayRumble(ServerLevel level, ServerPlayer player) {
		BlockPos below = player.blockPosition().below(4);
		level.playSound(null, below, SoundEvents.MINECART_RIDING, SoundSource.AMBIENT, 0.75F, 0.45F);
		level.playSound(null, below, SoundEvents.WARDEN_STEP, SoundSource.AMBIENT, 0.45F, 0.5F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l11.micro.subway").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		return true;
	}

	private static boolean triggerBlackout(ServerLevel level, ServerPlayer player) {
		Block lamp = Level11Blocks.block(Mat.STREET_LAMP_HEAD);
		Block panel = Level11Blocks.block(Mat.LIGHT_PANEL);
		Block glow = Level11Blocks.block(Mat.LIGHT_PANEL_GLOW);
		Block dark = Level11Blocks.block(Mat.LIGHT_TUBE_DARK);
		BlockPos c = player.blockPosition();
		long restoreAt = level.getGameTime() + BLACKOUT_TICKS;
		int count = 0;
		for (int dx = -20; dx <= 20; dx++) {
			for (int dz = -20; dz <= 20; dz++) {
				for (int dy = -2; dy <= 10; dy++) {
					BlockPos p = c.offset(dx, dy, dz);
					if (!level.isLoaded(p)) continue;
					BlockState st = level.getBlockState(p);
					if (st.is(lamp) || st.is(panel) || st.is(glow)) {
						BLACKOUTS.putIfAbsent(new BlackoutKey(level.dimension(), p.immutable()), new BlackoutValue(st, restoreAt));
						level.setBlock(p, dark.defaultBlockState(), Block.UPDATE_CLIENTS);
						count++;
					}
				}
			}
		}
		if (count > 0) level.playSound(null, c, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.8F, 0.55F);
		return count > 0;
	}

	private static boolean triggerFollowedFaceling(ServerLevel level, ServerPlayer player) {
		Vec3 back = player.getLookAngle().multiply(1, 0, 1);
		if (back.lengthSqr() < 1.0E-4) back = new Vec3(0, 0, -1);
		back = back.normalize().scale(-10.0);
		BlockPos base = BlockPos.containing(player.getX() + back.x, Level11Layout.GROUND + 1, player.getZ() + back.z);
		BlockPos spawn = findOpenSurface(level, base, 6, null);
		if (spawn == null) return false;
		Faceling f = Monsters.FACELING.create(level, EntitySpawnReason.EVENT);
		if (f == null) return false;
		float yaw = player.getYRot();
		f.snapTo(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, yaw, 0.0F);
		f.setVariant(Faceling.VARIANT_CALM);
		// not persistent: it despawns like any monster once you walk away
		// Add to world BEFORE tagging so ENTITY_LOAD cleanup does not drop it
		level.addFreshEntity(f);
		f.addTag(Level11Monsters.TAG);
		f.addTag(FOLLOW_TAG);
		level.playSound(null, spawn, SoundEvents.STONE_STEP, SoundSource.HOSTILE, 0.4F, 0.9F);
		return true;
	}

	private static @Nullable BlockPos findOpenSurface(ServerLevel level, BlockPos near, int r, @Nullable Mat preferredFloor) {
		Block pref = preferredFloor == null ? null : Level11Blocks.block(preferredFloor);
		for (int radius = 2; radius <= r; radius += 2) {
			for (int dx = -radius; dx <= radius; dx += 2) {
				for (int dz = -radius; dz <= radius; dz += 2) {
					BlockPos p = new BlockPos(near.getX() + dx, Level11Layout.GROUND + 1, near.getZ() + dz);
					if (!level.isLoaded(p)) continue;
					if (pref != null && !level.getBlockState(p.below()).is(pref)) continue;
					if (level.getBlockState(p.below()).blocksMotion() && level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()) {
						return p;
					}
				}
			}
		}
		return null;
	}

	private static void spawnDrop(ServerLevel level, BlockPos pos, ItemStack stack) {
		ItemEntity ie = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() + 0.5, stack);
		ie.setDefaultPickUpDelay();
		level.addFreshEntity(ie);
	}

	static ItemStack maltoseNote() {
		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		Component title = Component.translatable("book.noclip_backrooms.l11_maltose_note.title");
		book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
				Filterable.passThrough(title.getString()), "M.M.", 0,
				List.of(Filterable.passThrough(Component.translatable("book.noclip_backrooms.l11_maltose_note.page1"))), true));
		book.set(DataComponents.ITEM_NAME, title);
		return book;
	}

	public static @Nullable Kind parseKind(String s) {
		if (s == null) return null;
		try {
			return Kind.valueOf(s.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return null;
		}
	}
}
