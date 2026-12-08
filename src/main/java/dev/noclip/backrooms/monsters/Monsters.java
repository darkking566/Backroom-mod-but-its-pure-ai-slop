package dev.noclip.backrooms.monsters;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.arms.Arms;
import dev.noclip.backrooms.monsters.bacteria.Bacteria;
import dev.noclip.backrooms.monsters.beastlevel5.BeastOfLevel5;
import dev.noclip.backrooms.monsters.bonethief.BoneThief;
import dev.noclip.backrooms.monsters.cannibalcuisine.CannibalAddiction;
import dev.noclip.backrooms.monsters.cannibalcuisine.CannibalCuisine;
import dev.noclip.backrooms.monsters.cannibalcuisine.CannibalFoodItem;
import dev.noclip.backrooms.monsters.clump.Clump;
import dev.noclip.backrooms.monsters.crawler.Crawler;
import dev.noclip.backrooms.monsters.deathmoth.Deathmoth;
import dev.noclip.backrooms.monsters.deathrat.DeathRat;
import dev.noclip.backrooms.monsters.duller.Duller;
import dev.noclip.backrooms.monsters.faceling.Faceling;
import dev.noclip.backrooms.monsters.hound.Hound;
import dev.noclip.backrooms.monsters.jerry.Jerry;
import dev.noclip.backrooms.monsters.antcolony.AntColony;
import dev.noclip.backrooms.monsters.mothbrood.MothLarva;
import dev.noclip.backrooms.monsters.mothbrood.MothQueen;
import dev.noclip.backrooms.monsters.mothbrood.PraetorMoth;
import dev.noclip.backrooms.monsters.nguithrxurh.Nguithrxurh;
import dev.noclip.backrooms.monsters.partygoer.Partygoer;
import dev.noclip.backrooms.monsters.partypooper.Partypooper;
import dev.noclip.backrooms.monsters.photoshop.Photoshop;
import dev.noclip.backrooms.monsters.samantha.Samantha;
import dev.noclip.backrooms.monsters.shadowsecretary.ShadowSecretary;
import dev.noclip.backrooms.monsters.shadowsecretary.ShadowSecretarySpawns;
import dev.noclip.backrooms.monsters.shepherdsnake.ShepherdSnake;
import dev.noclip.backrooms.monsters.thingoflevel7.ThingOfLevel7;
import dev.noclip.backrooms.monsters.tiny.Tiny;
import dev.noclip.backrooms.monsters.shriek.Shriek;
import dev.noclip.backrooms.monsters.skinstealer.SkinStealer;
import dev.noclip.backrooms.monsters.smiler.Smiler;
import dev.noclip.backrooms.monsters.windowentity.WindowEntity;
import dev.noclip.backrooms.monsters.wretch.Wretch;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.Consumables;

/**
 * Monsters can turn up on more than one level, so they live here, one package each (monsters/hound, ...).
 * Which level spawns a monster, and when, is up to that level: Level 1's blackouts bring hounds (level1.Hounds).
 * The look of each monster comes from a box rig exported from Blender (assets/noclip_backrooms/monsters/*.json).
 */
public final class Monsters {
	public static final EntityType<Hound> HOUND = register("hound",
			EntityType.Builder.of(Hound::new, MobCategory.MONSTER).sized(0.95F, 1.05F).eyeHeight(0.8F).clientTrackingRange(10));
	public static final Item HOUND_SPAWN_EGG = registerEgg("hound_spawn_egg", HOUND);
	public static final EntityType<Smiler> SMILER = register("smiler",
			EntityType.Builder.of(Smiler::new, MobCategory.MONSTER).sized(0.75F, 2.05F).eyeHeight(1.72F).clientTrackingRange(10));
	public static final Item SMILER_SPAWN_EGG = registerEgg("smiler_spawn_egg", SMILER);
	public static final EntityType<SkinStealer> SKIN_STEALER = register("skin_stealer",
			EntityType.Builder.of(SkinStealer::new, MobCategory.MONSTER).sized(0.68F, 2.75F).eyeHeight(2.5F).clientTrackingRange(10));
	public static final Item SKIN_STEALER_SPAWN_EGG = registerEgg("skin_stealer_spawn_egg", SKIN_STEALER);
	public static final EntityType<Clump> CLUMP = register("clump",
			EntityType.Builder.of(Clump::new, MobCategory.MONSTER).sized(1.05F, 0.95F).eyeHeight(0.55F).clientTrackingRange(10));
	public static final Item CLUMP_SPAWN_EGG = registerEgg("clump_spawn_egg", CLUMP);
	public static final EntityType<Duller> DULLER = register("duller",
			EntityType.Builder.of(Duller::new, MobCategory.MONSTER).sized(0.7F, 3.65F).eyeHeight(3.3F).clientTrackingRange(10));
	public static final Item DULLER_SPAWN_EGG = registerEgg("duller_spawn_egg", DULLER);
	public static final EntityType<Arms> ARMS = register("arms",
			EntityType.Builder.of(Arms::new, MobCategory.MONSTER).sized(1.15F, 1.85F).eyeHeight(1.2F).clientTrackingRange(10));
	public static final Item ARMS_SPAWN_EGG = registerEgg("arms_spawn_egg", ARMS);
	public static final EntityType<Wretch> WRETCH = register("wretch",
			EntityType.Builder.of(Wretch::new, MobCategory.MONSTER).sized(0.65F, 1.95F).eyeHeight(1.68F).clientTrackingRange(10));
	public static final Item WRETCH_SPAWN_EGG = registerEgg("wretch_spawn_egg", WRETCH);
	public static final EntityType<Shriek> SHRIEK = register("shriek",
			EntityType.Builder.of(Shriek::new, MobCategory.MONSTER).sized(1.45F, 1.85F).eyeHeight(1.3F).clientTrackingRange(10));
	public static final Item SHRIEK_SPAWN_EGG = registerEgg("shriek_spawn_egg", SHRIEK);
	public static final EntityType<Crawler> CRAWLER = register("crawler",
			EntityType.Builder.of(Crawler::new, MobCategory.MONSTER).sized(1.25F, 0.9F).eyeHeight(0.55F).clientTrackingRange(10));
	public static final Item CRAWLER_SPAWN_EGG = registerEgg("crawler_spawn_egg", CRAWLER);
	public static final EntityType<ShepherdSnake> SHEPHERD_SNAKE = register("shepherd_snake",
			EntityType.Builder.of(ShepherdSnake::new, MobCategory.MONSTER).sized(2.4F, 3.8F).eyeHeight(3.4F).clientTrackingRange(16));
	public static final Item SHEPHERD_SNAKE_SPAWN_EGG = registerEgg("shepherd_snake_spawn_egg", SHEPHERD_SNAKE);
	public static final EntityType<ThingOfLevel7> THING_OF_LEVEL7 = register("thing_of_level7",
			EntityType.Builder.of(ThingOfLevel7::new, MobCategory.MONSTER).sized(3.0F, 3.0F).eyeHeight(2.0F).clientTrackingRange(24));
	public static final Item THING_OF_LEVEL7_SPAWN_EGG = registerEgg("thing_of_level7_spawn_egg", THING_OF_LEVEL7);
	public static final EntityType<Tiny> TINY = register("tiny_level7",
			EntityType.Builder.of(Tiny::new, MobCategory.MONSTER).sized(0.9F, 2.4F).eyeHeight(2.1F).clientTrackingRange(16));
	public static final Item TINY_SPAWN_EGG = registerEgg("tiny_level7_spawn_egg", TINY);
	public static final EntityType<Nguithrxurh> NGUITHRXURH = register("nguithrxurh",
			EntityType.Builder.of(Nguithrxurh::new, MobCategory.MONSTER).sized(1.65F, 1.05F).eyeHeight(0.62F).clientTrackingRange(12));
	public static final Item NGUITHRXURH_SPAWN_EGG = registerEgg("nguithrxurh_spawn_egg", NGUITHRXURH);
	public static final EntityType<Deathmoth> DEATHMOTH = register("deathmoth",
			EntityType.Builder.of(Deathmoth::new, MobCategory.MONSTER).sized(1.25F, 1.45F).eyeHeight(0.95F).clientTrackingRange(12));
	public static final Item DEATHMOTH_SPAWN_EGG = registerEgg("deathmoth_spawn_egg", DEATHMOTH);
	public static final EntityType<Faceling> FACELING = register("faceling",
			EntityType.Builder.of(Faceling::new, MobCategory.CREATURE).sized(0.65F, 2.1F).eyeHeight(1.85F).clientTrackingRange(10));
	public static final Item FACELING_SPAWN_EGG = registerEgg("faceling_spawn_egg", FACELING);
	public static final EntityType<Partygoer> PARTYGOER = register("partygoer",
			EntityType.Builder.of(Partygoer::new, MobCategory.MONSTER).sized(0.75F, 2.35F).eyeHeight(2.05F).clientTrackingRange(12));
	public static final Item PARTYGOER_SPAWN_EGG = registerEgg("partygoer_spawn_egg", PARTYGOER);
	public static final EntityType<Bacteria> BACTERIA = register("bacteria",
			EntityType.Builder.of(Bacteria::new, MobCategory.MONSTER).sized(0.8F, 2.68F).eyeHeight(2.38F).clientTrackingRange(14));
	public static final Item BACTERIA_SPAWN_EGG = registerEgg("bacteria_spawn_egg", BACTERIA);
	public static final EntityType<BoneThief> BONE_THIEF = register("bone_thief",
			EntityType.Builder.of(BoneThief::new, MobCategory.MONSTER).sized(1.6F, 1.4F).eyeHeight(0.85F).clientTrackingRange(12));
	public static final Item BONE_THIEF_SPAWN_EGG = registerEgg("bone_thief_spawn_egg", BONE_THIEF);
	public static final EntityType<Partypooper> PARTYPOOPER = register("partypooper",
			EntityType.Builder.of(Partypooper::new, MobCategory.CREATURE).sized(0.68F, 2.04F).eyeHeight(1.78F).clientTrackingRange(10));
	public static final Item PARTYPOOPER_SPAWN_EGG = registerEgg("partypooper_spawn_egg", PARTYPOOPER);
	public static final EntityType<BeastOfLevel5> BEAST_LEVEL5 = register("beast_level5",
			EntityType.Builder.of(BeastOfLevel5::new, MobCategory.MONSTER).sized(0.95F, 2.65F).eyeHeight(2.38F).clientTrackingRange(16));
	public static final Item BEAST_LEVEL5_SPAWN_EGG = registerEgg("beast_level5_spawn_egg", BEAST_LEVEL5);
	public static final EntityType<WindowEntity> WINDOW_ENTITY = register("window_entity",
			EntityType.Builder.of(WindowEntity::new, MobCategory.MONSTER).sized(0.75F, 2.15F).eyeHeight(1.88F).clientTrackingRange(12));
	public static final Item WINDOW_ENTITY_SPAWN_EGG = registerEgg("window_entity_spawn_egg", WINDOW_ENTITY);
	public static final EntityType<Jerry> JERRY = register("jerry",
			EntityType.Builder.of(Jerry::new, MobCategory.CREATURE).sized(0.65F, 0.92F).eyeHeight(0.72F).clientTrackingRange(12));
	public static final Item JERRY_SPAWN_EGG = registerEgg("jerry_spawn_egg", JERRY);
	public static final EntityType<DeathRat> DEATH_RAT = register("death_rat",
			EntityType.Builder.of(DeathRat::new, MobCategory.MONSTER).sized(0.65F, 0.45F).eyeHeight(0.30F).clientTrackingRange(10));
	public static final Item DEATH_RAT_SPAWN_EGG = registerEgg("death_rat_spawn_egg", DEATH_RAT);
	public static final EntityType<CannibalCuisine> CANNIBAL_CUISINE = register("cannibal_cuisine",
			EntityType.Builder.of(CannibalCuisine::new, MobCategory.MONSTER).sized(1.22F, 1.95F).eyeHeight(1.45F).clientTrackingRange(14));
	public static final Item CANNIBAL_CUISINE_SPAWN_EGG = registerEgg("cannibal_cuisine_spawn_egg", CANNIBAL_CUISINE);
	public static final EntityType<Photoshop> PHOTOSHOP = register("photoshop",
			EntityType.Builder.of(Photoshop::new, MobCategory.MONSTER).sized(1.28F, 2.30F).eyeHeight(1.65F).clientTrackingRange(14));
	public static final Item PHOTOSHOP_SPAWN_EGG = registerEgg("photoshop_spawn_egg", PHOTOSHOP);
	public static final EntityType<Samantha> SAMANTHA = register("samantha",
			EntityType.Builder.of(Samantha::new, MobCategory.CREATURE).sized(0.48F, 0.56F).eyeHeight(0.42F).clientTrackingRange(10));
	public static final Item SAMANTHA_SPAWN_EGG = registerEgg("samantha_spawn_egg", SAMANTHA);
	public static final EntityType<ShadowSecretary> SHADOW_SECRETARY = register("shadow_secretary",
			EntityType.Builder.of(ShadowSecretary::new, MobCategory.CREATURE)
					.sized(ShadowSecretary.STANDING_WIDTH, ShadowSecretary.STANDING_HEIGHT)
					.eyeHeight(2.74F)
					.clientTrackingRange(14));
	public static final Item SHADOW_SECRETARY_SPAWN_EGG = registerEgg("shadow_secretary_spawn_egg", SHADOW_SECRETARY);
	public static final EntityType<MothLarva> MOTH_LARVA = register("moth_larva",
			EntityType.Builder.of(MothLarva::new, MobCategory.MONSTER).sized(0.6F, 0.4F).eyeHeight(0.25F).clientTrackingRange(8));
	public static final Item MOTH_LARVA_SPAWN_EGG = registerEgg("moth_larva_spawn_egg", MOTH_LARVA);
	public static final EntityType<AntColony> ANT_COLONY = register("ant_colony",
			EntityType.Builder.of(AntColony::new, MobCategory.MONSTER).sized(0.8F, 0.3F).eyeHeight(0.2F)
					.clientTrackingRange(8).updateInterval(1));
	public static final Item ANT_COLONY_SPAWN_EGG = registerEgg("ant_colony_spawn_egg", ANT_COLONY);
	public static final EntityType<PraetorMoth> PRAETOR_MOTH = register("praetor_moth",
			EntityType.Builder.of(PraetorMoth::new, MobCategory.MONSTER).sized(0.85F, 1.15F).eyeHeight(0.95F).clientTrackingRange(10));
	public static final Item PRAETOR_MOTH_SPAWN_EGG = registerEgg("praetor_moth_spawn_egg", PRAETOR_MOTH);
	public static final EntityType<MothQueen> MOTH_QUEEN = register("moth_queen",
			EntityType.Builder.of(MothQueen::new, MobCategory.MONSTER).sized(1.5F, 1.2F).eyeHeight(0.8F).fireImmune().clientTrackingRange(14));
	public static final Item MOTH_QUEEN_SPAWN_EGG = registerEgg("moth_queen_spawn_egg", MOTH_QUEEN);
	public static final Item CANNIBAL_CUISINE_SNACK = registerItem("cannibal_cuisine_snack",
			new Item.Properties().stacksTo(16).food(
					new FoodProperties.Builder().nutrition(6).saturationModifier(0.4F).alwaysEdible().build(),
					Consumables.defaultFood().build()),
			props -> new CannibalFoodItem(props, "item.noclip_backrooms.cannibal_cuisine_snack.desc"));
	public static final Item CANNIBAL_CUISINE_DRINK = registerItem("cannibal_cuisine_drink",
			new Item.Properties().stacksTo(16).food(
					new FoodProperties.Builder().nutrition(4).saturationModifier(0.5F).alwaysEdible().build(),
					Consumables.defaultDrink().build())
					.usingConvertsTo(Items.GLASS_BOTTLE),
			props -> new CannibalFoodItem(props, "item.noclip_backrooms.cannibal_cuisine_drink.desc"));

	public static final SoundEvent ANT_COLONY_AMBIENT = sound("ant_colony.ambient");
	public static final SoundEvent ANT_COLONY_SWARM = sound("ant_colony.swarm");
	public static final SoundEvent ANT_COLONY_BITE = sound("ant_colony.bite");
	public static final SoundEvent ANT_COLONY_HURT = sound("ant_colony.hurt");
	public static final SoundEvent ANT_COLONY_DEATH = sound("ant_colony.death");
	public static final SoundEvent MOTH_LARVA_AMBIENT = sound("moth_larva.ambient");
	public static final SoundEvent MOTH_LARVA_CURL = sound("moth_larva.curl");
	public static final SoundEvent MOTH_LARVA_BITE = sound("moth_larva.bite");
	public static final SoundEvent MOTH_LARVA_HURT = sound("moth_larva.hurt");
	public static final SoundEvent MOTH_LARVA_DEATH = sound("moth_larva.death");

	public static final SoundEvent PRAETOR_MOTH_AMBIENT = sound("praetor_moth.ambient");
	public static final SoundEvent PRAETOR_MOTH_WARN = sound("praetor_moth.warn");
	public static final SoundEvent PRAETOR_MOTH_STRIKE = sound("praetor_moth.strike");
	public static final SoundEvent PRAETOR_MOTH_SPRAY = sound("praetor_moth.spray");
	public static final SoundEvent PRAETOR_MOTH_PHEROMONE = sound("praetor_moth.pheromone");
	public static final SoundEvent PRAETOR_MOTH_HURT = sound("praetor_moth.hurt");
	public static final SoundEvent PRAETOR_MOTH_DEATH = sound("praetor_moth.death");

	public static final SoundEvent MOTH_QUEEN_AMBIENT = sound("moth_queen.ambient");
	public static final SoundEvent MOTH_QUEEN_WINGS = sound("moth_queen.wings");
	public static final SoundEvent MOTH_QUEEN_SPRAY = sound("moth_queen.spray");
	public static final SoundEvent MOTH_QUEEN_CHARGE = sound("moth_queen.charge");
	public static final SoundEvent MOTH_QUEEN_SUMMON = sound("moth_queen.summon");
	public static final SoundEvent MOTH_QUEEN_HEATWAVE = sound("moth_queen.heatwave");
	public static final SoundEvent MOTH_QUEEN_HURT = sound("moth_queen.hurt");
	public static final SoundEvent MOTH_QUEEN_DEATH = sound("moth_queen.death");

	public static final SoundEvent HOUND_GROWL = sound("hound.growl");
	public static final SoundEvent HOUND_ROAR = sound("hound.roar");
	public static final SoundEvent HOUND_HURT = sound("hound.hurt");
	public static final SoundEvent HOUND_DEATH = sound("hound.death");

	public static final SoundEvent JERRY_AMBIENT = sound("jerry.ambient");
	public static final SoundEvent JERRY_FLAP = sound("jerry.flap");
	public static final SoundEvent JERRY_SCREECH = sound("jerry.screech");
	public static final SoundEvent JERRY_INDOCTRINATE = sound("jerry.indoctrinate");
	public static final SoundEvent JERRY_TAME = sound("jerry.tame");
	public static final SoundEvent JERRY_HURT = sound("jerry.hurt");
	public static final SoundEvent JERRY_DEATH = sound("jerry.death");

	public static final SoundEvent DEATH_RAT_AMBIENT = sound("death_rat.ambient");
	public static final SoundEvent DEATH_RAT_SCURRY = sound("death_rat.scurry");
	public static final SoundEvent DEATH_RAT_HISS = sound("death_rat.hiss");
	public static final SoundEvent DEATH_RAT_SCREECH = sound("death_rat.screech");
	public static final SoundEvent DEATH_RAT_TRAP_SET = sound("death_rat.trap_set");
	public static final SoundEvent DEATH_RAT_TRAP_SNAP = sound("death_rat.trap_snap");
	public static final SoundEvent DEATH_RAT_HURT = sound("death_rat.hurt");
	public static final SoundEvent DEATH_RAT_DEATH = sound("death_rat.death");

	public static final SoundEvent CANNIBAL_CUISINE_HUM = sound("cannibal_cuisine.hum");
	public static final SoundEvent CANNIBAL_CUISINE_BUTTON = sound("cannibal_cuisine.button");
	public static final SoundEvent CANNIBAL_CUISINE_DISPENSE = sound("cannibal_cuisine.dispense");
	public static final SoundEvent CANNIBAL_CUISINE_WHISPER = sound("cannibal_cuisine.whisper");
	public static final SoundEvent CANNIBAL_CUISINE_SCREAM = sound("cannibal_cuisine.scream");
	public static final SoundEvent CANNIBAL_CUISINE_HATCH_OPEN = sound("cannibal_cuisine.hatch_open");
	public static final SoundEvent CANNIBAL_CUISINE_STEP = sound("cannibal_cuisine.step");
	public static final SoundEvent CANNIBAL_CUISINE_SLASH = sound("cannibal_cuisine.slash");
	public static final SoundEvent CANNIBAL_CUISINE_SHOCK = sound("cannibal_cuisine.shock");
	public static final SoundEvent CANNIBAL_CUISINE_HURT = sound("cannibal_cuisine.hurt");
	public static final SoundEvent CANNIBAL_CUISINE_DEATH = sound("cannibal_cuisine.death");

	public static final SoundEvent PHOTOSHOP_HUM = sound("photoshop.hum");
	public static final SoundEvent PHOTOSHOP_EM_GLITCH = sound("photoshop.em_glitch");
	public static final SoundEvent PHOTOSHOP_CROP_DEPLOY = sound("photoshop.crop_deploy");
	public static final SoundEvent PHOTOSHOP_CROP_SHRINK = sound("photoshop.crop_shrink");
	public static final SoundEvent PHOTOSHOP_CROP_SEVER = sound("photoshop.crop_sever");
	public static final SoundEvent PHOTOSHOP_CAMERA_FLATTER = sound("photoshop.camera_flatter");
	public static final SoundEvent PHOTOSHOP_ARM_GRAB = sound("photoshop.arm_grab");
	public static final SoundEvent PHOTOSHOP_LEGS_EXTRUDE = sound("photoshop.legs_extrude");
	public static final SoundEvent PHOTOSHOP_STEP = sound("photoshop.step");
	public static final SoundEvent PHOTOSHOP_HURT = sound("photoshop.hurt");
	public static final SoundEvent PHOTOSHOP_DEATH = sound("photoshop.death");

	public static final SoundEvent SAMANTHA_PURR = sound("samantha.purr");
	public static final SoundEvent SAMANTHA_GROOM = sound("samantha.groom");
	public static final SoundEvent SAMANTHA_MEOW = sound("samantha.meow");
	public static final SoundEvent SAMANTHA_TAIL_WARN = sound("samantha.tail_warn");
	public static final SoundEvent SAMANTHA_HISS = sound("samantha.hiss");
	public static final SoundEvent SAMANTHA_SCRATCH = sound("samantha.scratch");
	public static final SoundEvent SAMANTHA_READ_SPIRIT = sound("samantha.read_spirit");
	public static final SoundEvent SAMANTHA_TELEPORT = sound("samantha.teleport");

	private Monsters() {
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(HOUND, Hound.createAttributes());
		FabricDefaultAttributeRegistry.register(SMILER, Smiler.createAttributes());
		FabricDefaultAttributeRegistry.register(SKIN_STEALER, SkinStealer.createAttributes());
		FabricDefaultAttributeRegistry.register(CLUMP, Clump.createAttributes());
		FabricDefaultAttributeRegistry.register(DULLER, Duller.createAttributes());
		FabricDefaultAttributeRegistry.register(ARMS, Arms.createAttributes());
		FabricDefaultAttributeRegistry.register(WRETCH, Wretch.createAttributes());
		FabricDefaultAttributeRegistry.register(SHRIEK, Shriek.createAttributes());
		FabricDefaultAttributeRegistry.register(CRAWLER, Crawler.createAttributes());
		FabricDefaultAttributeRegistry.register(SHEPHERD_SNAKE, ShepherdSnake.createAttributes());
		FabricDefaultAttributeRegistry.register(THING_OF_LEVEL7, ThingOfLevel7.createAttributes());
		FabricDefaultAttributeRegistry.register(TINY, Tiny.createAttributes());
		FabricDefaultAttributeRegistry.register(NGUITHRXURH, Nguithrxurh.createAttributes());
		FabricDefaultAttributeRegistry.register(DEATHMOTH, Deathmoth.createAttributes());
		FabricDefaultAttributeRegistry.register(FACELING, Faceling.createAttributes());
		FabricDefaultAttributeRegistry.register(PARTYGOER, Partygoer.createAttributes());
		FabricDefaultAttributeRegistry.register(BACTERIA, Bacteria.createAttributes());
		FabricDefaultAttributeRegistry.register(BONE_THIEF, BoneThief.createAttributes());
		FabricDefaultAttributeRegistry.register(PARTYPOOPER, Partypooper.createAttributes());
		FabricDefaultAttributeRegistry.register(BEAST_LEVEL5, BeastOfLevel5.createAttributes());
		FabricDefaultAttributeRegistry.register(WINDOW_ENTITY, WindowEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(JERRY, Jerry.createAttributes());
		FabricDefaultAttributeRegistry.register(DEATH_RAT, DeathRat.createAttributes());
		FabricDefaultAttributeRegistry.register(CANNIBAL_CUISINE, CannibalCuisine.createAttributes());
		FabricDefaultAttributeRegistry.register(PHOTOSHOP, Photoshop.createAttributes());
		FabricDefaultAttributeRegistry.register(MOTH_LARVA, MothLarva.createAttributes());
		FabricDefaultAttributeRegistry.register(ANT_COLONY, AntColony.createAttributes());
		FabricDefaultAttributeRegistry.register(PRAETOR_MOTH, PraetorMoth.createAttributes());
		FabricDefaultAttributeRegistry.register(MOTH_QUEEN, MothQueen.createAttributes());
		FabricDefaultAttributeRegistry.register(SAMANTHA, Samantha.createAttributes());
		FabricDefaultAttributeRegistry.register(SHADOW_SECRETARY, ShadowSecretary.createAttributes());
		CannibalCuisine.registerEvents();
		CannibalAddiction.register();
		Samantha.registerEvents();
		ShadowSecretarySpawns.register();
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> {
			output.accept(HOUND_SPAWN_EGG);
			output.accept(SMILER_SPAWN_EGG);
			output.accept(SKIN_STEALER_SPAWN_EGG);
			output.accept(CLUMP_SPAWN_EGG);
			output.accept(DULLER_SPAWN_EGG);
			output.accept(ARMS_SPAWN_EGG);
			output.accept(WRETCH_SPAWN_EGG);
			output.accept(SHRIEK_SPAWN_EGG);
			output.accept(CRAWLER_SPAWN_EGG);
			output.accept(SHEPHERD_SNAKE_SPAWN_EGG);
			output.accept(THING_OF_LEVEL7_SPAWN_EGG);
			output.accept(TINY_SPAWN_EGG);
			output.accept(NGUITHRXURH_SPAWN_EGG);
			output.accept(DEATHMOTH_SPAWN_EGG);
			output.accept(FACELING_SPAWN_EGG);
			output.accept(PARTYGOER_SPAWN_EGG);
			output.accept(BACTERIA_SPAWN_EGG);
			output.accept(BONE_THIEF_SPAWN_EGG);
			output.accept(PARTYPOOPER_SPAWN_EGG);
			output.accept(BEAST_LEVEL5_SPAWN_EGG);
			output.accept(WINDOW_ENTITY_SPAWN_EGG);
			output.accept(JERRY_SPAWN_EGG);
			output.accept(DEATH_RAT_SPAWN_EGG);
			output.accept(CANNIBAL_CUISINE_SPAWN_EGG);
			output.accept(PHOTOSHOP_SPAWN_EGG);
			output.accept(MOTH_LARVA_SPAWN_EGG);
			output.accept(ANT_COLONY_SPAWN_EGG);
			output.accept(PRAETOR_MOTH_SPAWN_EGG);
			output.accept(MOTH_QUEEN_SPAWN_EGG);
			output.accept(SAMANTHA_SPAWN_EGG);
			output.accept(SHADOW_SECRETARY_SPAWN_EGG);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(output -> {
			output.accept(CANNIBAL_CUISINE_SNACK);
			output.accept(CANNIBAL_CUISINE_DRINK);
		});
	}

	private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, BackroomsMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	private static Item registerEgg(String name, EntityType<?> type) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BackroomsMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new SpawnEggItem(new Item.Properties().spawnEgg(type).setId(key)));
	}

	private static Item registerItem(String name, Item.Properties props, java.util.function.Function<Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BackroomsMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props.setId(key)));
	}

	private static SoundEvent sound(String path) {
		Identifier id = BackroomsMod.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
