package dev.noclip.backrooms.level7;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.entity.vehicle.boat.Raft;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;

/**
 * 3A surface travel (original addition): the orange emergency inflatable under the rope ladder and the rough raft
 * lashed from wreck wood. Both are vanilla boats with Level 7 looks (Level7Client): the inflatable rides on the boat
 * model, the raft on the bamboo raft's. Riding either builds no cold (Level7Survival.nextCold); picked up, each is an
 * item again.
 */
public final class Level7Rafts {
	private static final ResourceKey<EntityType<?>> INFLATABLE_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Level7.id("l7_inflatable_raft"));
	private static final ResourceKey<EntityType<?>> WOODEN_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Level7.id("l7_wooden_raft"));

	public static final EntityType<Boat> INFLATABLE = Registry.register(BuiltInRegistries.ENTITY_TYPE, INFLATABLE_KEY,
			EntityType.Builder.<Boat>of((type, level) -> new Boat(type, level, () -> Level7Rafts.INFLATABLE_ITEM), MobCategory.MISC)
					.noLootTable().sized(1.375F, 0.5625F).eyeHeight(0.5625F).clientTrackingRange(10).build(INFLATABLE_KEY));
	public static final EntityType<Raft> WOODEN = Registry.register(BuiltInRegistries.ENTITY_TYPE, WOODEN_KEY,
			EntityType.Builder.<Raft>of((type, level) -> new Raft(type, level, () -> Level7Rafts.WOODEN_ITEM), MobCategory.MISC)
					.noLootTable().sized(1.375F, 0.5625F).eyeHeight(0.5625F).clientTrackingRange(10).build(WOODEN_KEY));

	public static final Item INFLATABLE_ITEM = item("l7_inflatable_raft", INFLATABLE);
	public static final Item WOODEN_ITEM = item("l7_wooden_raft", WOODEN);

	private Level7Rafts() {
	}

	public static void register() {
	}

	private static Item item(String name, EntityType<? extends AbstractBoat> type) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Level7.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new BoatItem(type, new Item.Properties().setId(key).stacksTo(1)));
	}

	/** The emergency inflatable bobbing at the foot of the rope ladder; another one is there whenever someone arrives and it is gone. */
	static void ensureLifeboat(ServerLevel level) {
		double x = Level7Layout.LADDER_X + 0.5;
		double z = Level7Layout.LADDER_Z + 2.5;
		AABB around = new AABB(x - 10, Level7Layout.SEA_TOP - 4, z - 10, x + 10, Level7Layout.SURFACE_Y + 4, z + 10);
		level.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
		if (!level.getEntities(INFLATABLE, around, e -> true).isEmpty()) return;
		Boat boat = INFLATABLE.create(level, EntitySpawnReason.STRUCTURE);
		if (boat == null) return;
		boat.setPos(x, Level7Layout.SURFACE_Y - 0.45, z);
		boat.setYRot(90.0F);
		level.addFreshEntity(boat);
	}
}
