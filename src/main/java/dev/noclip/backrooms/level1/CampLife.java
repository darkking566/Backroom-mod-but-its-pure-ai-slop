package dev.noclip.backrooms.level1;

import dev.noclip.backrooms.core.org.Orgs;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.core.people.Camps.Camp;
import dev.noclip.backrooms.core.people.Needs;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.people.Stock;
import dev.noclip.backrooms.core.people.Stock.Good;
import dev.noclip.backrooms.core.people.WorkSpots;
import dev.noclip.backrooms.items.BackroomsItems;
import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Level 1's camps with days of their own (the Trader's Keep, Blink, Hippocrates-1, Tom's Restaurant) for
 * {@link Camps}: a camp is a district's base, inside its barriers; a hand goes out past them for supplies. The other
 * settlements' people (organisations' men, shop counters) have no days: they stay as they are.
 */
final class CampLife {
	private static final Predicate<BlockState> LOCKERS = block -> block.is(Level1Blocks.SUPPLY_LOCKER);
	private static final Camp KEEP = new Camp(p -> Camps.looks(p, "mechanic", "clerk"), LOCKERS, true);
	private static final Camp BLINK = new Camp(p -> Camps.looks(p, "colonist", "wanderer"), LOCKERS, true);
	private static final Camp CLINIC = new Camp(p -> Camps.looks(p, "medic"), LOCKERS, true);
	private static final Camp DINER = new Camp(p -> Camps.looks(p, "aiko"), block -> block.is(Level1Blocks.TOM_COUNTER), false);

	private static final Camps.Site SITE = new Camps.Site() {
		@Override
		public @Nullable Camp camp(ServerLevel level, BlockPos at) {
			if (!Level1.is(level)) return null;
			return switch (Residents.base(level, at)) {
				case TRADERS_KEEP -> KEEP;
				case BLINK -> BLINK;
				case HIPPOCRATES -> CLINIC;
				case TOMS -> DINER;
				default -> null;
			};
		}

		@Override
		public long key(BlockPos at) {
			return ((long) Math.floorDiv(at.getX(), Level1Layout.DISTRICT) << 32)
					^ (Math.floorDiv(at.getZ(), Level1Layout.DISTRICT) & 0xffffffffL);
		}

		@Override
		public boolean resident(Person person) {
			return person.entityTags().contains(Residents.TAG);
		}

		@Override
		public BlockPos middle(Person person) {
			return new BlockPos(Math.floorDiv(person.getBlockX(), Level1Layout.DISTRICT) * Level1Layout.DISTRICT + 32,
					person.getBlockY(), Math.floorDiv(person.getBlockZ(), Level1Layout.DISTRICT) * Level1Layout.DISTRICT + 34);
		}

		@Override
		public boolean inside(BlockPos at) {
			return BasePlan.inside(Math.floorMod(at.getX(), Level1Layout.DISTRICT), Math.floorMod(at.getZ(), Level1Layout.DISTRICT));
		}

		@Override
		public boolean roam(BlockPos at) {
			int lx = Math.floorMod(at.getX(), Level1Layout.DISTRICT), lz = Math.floorMod(at.getZ(), Level1Layout.DISTRICT);
			return lx >= 6 && lx <= 57 && lz >= 8 && lz <= 55;
		}

		@Override
		public @Nullable BlockPos search(Person person, RandomSource random) {
			int lx = 6 + random.nextInt(52), lz = 8 + random.nextInt(48);
			if (lx >= BasePlan.MIN_X - 1 && lx <= BasePlan.MAX_X + 1 && lz >= BasePlan.MIN_Z - 1 && lz <= BasePlan.MAX_Z + 1) return null;
			return new BlockPos(Math.floorDiv(person.getBlockX(), Level1Layout.DISTRICT) * Level1Layout.DISTRICT + lx, person.getBlockY(),
					Math.floorDiv(person.getBlockZ(), Level1Layout.DISTRICT) * Level1Layout.DISTRICT + lz);
		}

		@Override
		public boolean work(BlockState block) {
			return block.is(WorkSpots.BLOCKS) && !block.is(Level1Blocks.SUPPLY_LOCKER);
		}

		@Override
		public @Nullable Good gift(ItemStack held) {
			if (held.is(Level1Items.ALMOND_WATER)) return Good.WATER;
			return held.is(Level1Items.BANDAGE) || held.is(BackroomsItems.FIELD_BANDAGE) || held.is(BackroomsItems.ROUGH_BANDAGE)
					|| held.is(BackroomsItems.STERILE_BANDAGE) ? Good.MEDICINE : null;
		}

		@Override
		public void thanked(ServerLevel level, ServerPlayer player, Person person) {
			intel(level, player, person);
		}

		@Override
		public void reward(ServerLevel level, ServerPlayer player, Person person) {
			// Only members earn favor (Orgs.reward sees to that).
			if (Residents.inKeep(level, person.blockPosition())) Orgs.reward(player, "bntg", 1);
		}

		@Override
		public String leaves(Person person) {
			return person.getType() == People.type("medic") ? "noclip_backrooms:bandage"
					: person.getType() == People.type("mechanic") ? "noclip_backrooms:alloy"
					: person.getType() == People.type("clerk") ? "minecraft:paper" : "noclip_backrooms:almond_water";
		}
	};

	private CampLife() {
	}

	static void register() {
		Camps.site(Level1.KEY, SITE);
	}

	static void clear() {
		Camps.clear();
	}

	static boolean lives(ServerLevel level, Person person) {
		return Camps.lives(level, person);
	}

	static boolean inCamp(ServerLevel level, BlockPos at) {
		return Camps.inCamp(level, at);
	}

	static boolean reserved(ServerLevel level, BlockPos at, BlockState bed) {
		return Camps.reserved(level, at, bed);
	}

	static ItemStack died(Person person) {
		return Camps.died(person);
	}

	static void tick(ServerLevel level, Person person, int now) {
		Camps.tick(level, person, now);
	}

	/** For tests: how this person feels now. */
	static void setNeeds(Person person, float thirst, float hunger, float tired) {
		Camps.setNeeds(person, thirst, hunger, tired);
	}

	static Needs needs(Person person) {
		return Camps.needs(person);
	}

	/** The stock of the camp whose district holds this position. */
	static Stock stock(BlockPos at) {
		return Camps.stock(Level1.KEY, at);
	}

	/** Where the nearest other kind of settlement lies. */
	private static void intel(ServerLevel level, ServerPlayer player, Person person) {
		long seed = Level1ChunkGenerator.planSeed(level.getChunkSource().randomState());
		int x0 = Math.floorDiv(person.getBlockX(), Level1Layout.DISTRICT), z0 = Math.floorDiv(person.getBlockZ(), Level1Layout.DISTRICT);
		var own = Level1Layout.base(seed, x0, z0);
		for (int ring = 1; ring < 24; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					var base = Level1Layout.base(seed, x0 + dx, z0 + dz);
					if (base == Level1Layout.Base.NONE || base == own) continue;
					String side = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? "east" : "west") : (dz > 0 ? "south" : "north");
					int metres = (int) Math.round(Math.hypot(dx, dz) * Level1Layout.DISTRICT);
					player.sendSystemMessage(Component.translatable("message.noclip_backrooms.camp.intel", person.getDisplayName(),
							Component.translatable("direction.noclip_backrooms." + side), metres,
							Component.translatable("base.noclip_backrooms." + base.name().toLowerCase(Locale.ROOT))));
					return;
				}
			}
		}
	}
}
