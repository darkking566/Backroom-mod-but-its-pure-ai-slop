package dev.noclip.backrooms.level6;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Blocks for Level 6 ("Lights Out"), prefixed strictly with {@code l6_} to prevent cross-level ID collisions.
 * Batch B03 registers the 15 Middle-tier structural blocks + 4 3D wall/floor/ceiling relief components.
 */
public final class Level6Blocks {
	public static final List<Block> ALL = new ArrayList<>();

	private static final VoxelShape SLUDGE_SHAPE = Block.box(0, 0, 0, 16, 2, 16);
	private static final VoxelShape DEBRIS_SHAPE = Block.box(0, 0, 0, 16, 2.4, 16);
	private static final Map<Direction, VoxelShape> BEAM_SHAPE = Level6FacingBlock.northBox(0, 10, 4, 16, 16, 12);
	private static final Map<Direction, VoxelShape> PIPE_BUNDLE_SHAPE = Level6FacingBlock.northBox(0, 0, 10.4, 16, 16, 16);
	private static final Map<Direction, VoxelShape> DANGLING_LAMP_SHAPE = Level6FacingBlock.northBox(1, 0, 4, 15, 16, 12);
	private static final Map<Direction, VoxelShape> CABLE_GUTTER_SHAPE = Level6FacingBlock.northBox(0, 0, 12.5, 16, 4, 16);
	private static final Map<Direction, VoxelShape> ANECHOIC_WEDGE_SHAPE = Level6FacingBlock.northBox(0, 0, 1, 16, 16, 16);

	// --- Middle tier: Tar Pipe Corridor & Anechoic Silent Hall walls/floors/ceilings (15 structural blocks) ---
	public static final Block L6_CORRIDOR_CONCRETE = register("l6_corridor_concrete", concrete(MapColor.COLOR_GRAY));
	public static final Block L6_MOLDY_PLASTER = register("l6_moldy_plaster", concrete(MapColor.TERRACOTTA_CYAN));
	public static final Block L6_TAR_SEEP_WALL = register("l6_tar_seep_wall", concrete(MapColor.COLOR_BLACK));
	public static final Block L6_CONCRETE_WAINSCOT = register("l6_concrete_wainscot", concrete(MapColor.STONE));
	public static final Block L6_RIVETED_SKIRT = register("l6_riveted_skirt", metal(MapColor.TERRACOTTA_RED));
	public static final Block L6_ANECHOIC_WEDGE = register("l6_anechoic_wedge",
			Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.2F, 3.0F).sound(SoundType.WOOL).noOcclusion(),
			p -> new Level6FacingBlock(p, ANECHOIC_WEDGE_SHAPE, true));
	public static final Block L6_QUIET_SWITCH_WALL = register("l6_quiet_switch_wall", unbreakable(MapColor.COLOR_GRAY, SoundType.STONE));
	public static final Block L6_OIL_STAINED_FLOOR = register("l6_oil_stained_floor", concrete(MapColor.DEEPSLATE));
	public static final Block L6_TAR_SLUDGE_LAYER = register("l6_tar_sludge_layer",
			Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.6F, 1.0F).sound(SoundType.MUD).noOcclusion().noCollision(),
			TarSludgeBlock::new);
	public static final Block L6_ANECHOIC_GRATE_FLOOR = register("l6_anechoic_grate_floor", metal(MapColor.COLOR_GRAY).noOcclusion());
	public static final Block L6_DRAIN_GRATE = register("l6_drain_grate", metal(MapColor.DEEPSLATE).noOcclusion());
	public static final Block L6_CEILING_SLAB_STAINED = register("l6_ceiling_slab_stained", concrete(MapColor.STONE));
	public static final Block L6_CEILING_BEAM = register("l6_ceiling_beam",
			concrete(MapColor.COLOR_GRAY).noOcclusion(),
			p -> new Level6FacingBlock(p, BEAM_SHAPE, true));
	public static final Block L6_FROST_CONCRETE = register("l6_frost_concrete", concrete(MapColor.ICE));
	public static final Block L6_BRIGHT_WHITE_TILE = register("l6_bright_white_tile",
			Properties.of().mapColor(MapColor.SNOW).strength(1.8F, 5.0F).sound(SoundType.STONE).lightLevel(s -> 15));

	// --- Middle tier: 3D wall/floor/ceiling relief components (4 non-full-cube blocks) ---
	public static final Block L6_TAR_PIPE_BUNDLE = register("l6_tar_pipe_bundle",
			metal(MapColor.TERRACOTTA_BROWN).noOcclusion(),
			p -> new Level6FacingBlock(p, PIPE_BUNDLE_SHAPE, true));
	public static final Block L6_DANGLING_FLUORESCENT = register("l6_dangling_fluorescent",
			Properties.of().mapColor(MapColor.METAL).strength(0.6F, 1.5F).sound(SoundType.GLASS).noOcclusion().noCollision(),
			p -> new Level6FacingBlock(p, DANGLING_LAMP_SHAPE, false));
	public static final Block L6_SHATTERED_LAMP_DEBRIS = register("l6_shattered_lamp_debris",
			Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.4F, 0.5F).sound(SoundType.GLASS).noOcclusion().noCollision(),
			ShatteredLampBlock::new);
	public static final Block L6_CABLE_GUTTER = register("l6_cable_gutter",
			metal(MapColor.COLOR_GRAY).noOcclusion(),
			p -> new Level6FacingBlock(p, CABLE_GUTTER_SHAPE, false));

	// --- B04 Multi-block 3D industrial props (Tar Pipe Corridor rooms #01..#03) ---
	public static final Block L6_OVERTURNED_SUPPLY_CART = register("l6_overturned_supply_cart",
			metal(MapColor.COLOR_LIGHT_GRAY).noOcclusion(),
			p -> new Level6BigBlock(p, 1, 2, 16));
	public static final Block L6_TAR_VALVE_STATION = register("l6_tar_valve_station",
			metal(MapColor.TERRACOTTA_RED).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 1, 28));
	public static final Block L6_TAR_SEPARATOR_TANK = register("l6_tar_separator_tank",
			metal(MapColor.DEEPSLATE).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 2, 46));
	public static final Block L6_BURNT_BREAKER_CABINET = register("l6_burnt_breaker_cabinet",
			metal(MapColor.COLOR_BLACK).noOcclusion(),
			p -> new Level6BigBlock(p, 1, 2, 32));
	public static final Block L6_TAR_DRUMS = register("l6_tar_drums",
			metal(MapColor.COLOR_BLACK).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 1, 16));
	public static final Block L6_RUBBLE_BEAM_PILE = register("l6_rubble_beam_pile",
			concrete(MapColor.STONE).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 2, 24));

	// --- B05 Multi-block 3D props (Stairwell Up & Anechoic rooms #04..#06) ---
	public static final Block L6_WOOD_WIRE_BARRICADE = register("l6_wood_wire_barricade",
			Properties.of().mapColor(MapColor.WOOD).strength(2.4F, 4.0F).sound(SoundType.WOOD).noOcclusion(),
			p -> new Level6BigBlock(p, 3, 1, 32));
	public static final Block L6_ANECHOIC_RECORDER_DESK = register("l6_anechoic_recorder_desk",
			metal(MapColor.COLOR_GRAY).noOcclusion(),
			p -> new Level6BigBlock(p, 3, 1, 24));
	public static final Block L6_REEL_TAPE_RACK = register("l6_reel_tape_rack",
			metal(MapColor.DEEPSLATE).noOcclusion(),
			p -> new Level6BigBlock(p, 1, 1, 32));
	public static final Block L6_FOAM_BALE_STACK = register("l6_foam_bale_stack",
			Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.9F, 2.0F).sound(SoundType.WOOL).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 1, 16));
	public static final Block L6_EXPEDITION_PACK = register("l6_expedition_pack",
			Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).strength(0.8F, 1.5F).sound(SoundType.WOOL).noOcclusion(),
			p -> new Level6BigBlock(p, 1, 2, 14));

	// --- B06 Narrative rooms (#07..#09) & 6.1 tripwire cable exit ---
	public static final Block L6_TRIPWIRE_CABLES = register("l6_tripwire_cables",
			Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.5F, 1.0F).sound(SoundType.METAL).noOcclusion().noCollision(),
			TripwireCableBlock::new);
	public static final Block L6_DIRTY_SLEEPING_BAG = register("l6_dirty_sleeping_bag",
			Properties.of().mapColor(MapColor.COLOR_BROWN).strength(0.7F, 1.0F).sound(SoundType.WOOL).noOcclusion(),
			p -> new Level6BigBlock(p, 1, 2, 5));
	public static final Block L6_CAMP_STOVE_KIT = register("l6_camp_stove_kit",
			metal(MapColor.COLOR_GRAY).noOcclusion(),
			p -> new Level6BigBlock(p, 1, 2, 12));
	public static final Block L6_SLIDE_RAIL_STOP = register("l6_slide_rail_stop",
			metal(MapColor.DEEPSLATE).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 2, 6));
	public static final Block L6_MAPPER_STOOL_NOTES = register("l6_mapper_stool_notes",
			Properties.of().mapColor(MapColor.WOOD).strength(0.9F, 1.5F).sound(SoundType.WOOD).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 1, 14));
	public static final Block L6_CABLE_TRAY_COLLAPSE = register("l6_cable_tray_collapse",
			metal(MapColor.COLOR_BLACK).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 1, 46));
	public static final Block L6_CABLE_REEL_BOX = register("l6_cable_reel_box",
			metal(MapColor.COLOR_GRAY).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 2, 16));

	// --- B07 Centerpiece rooms (#10 Quietest Room & #11 Frozen Blast Door Hall -> Level 129) ---
	public static final Block L6_QUIET_BARE_BULB = register("l6_quiet_bare_bulb",
			Properties.of().mapColor(MapColor.SNOW).strength(0.5F, 1.0F).sound(SoundType.GLASS)
					.noOcclusion().noCollision().lightLevel(s -> s.getValue(QuietBulbBlock.LIT) ? 15 : 0),
			QuietBulbBlock::new);
	public static final Block L6_OCCUPANT_NEST = register("l6_occupant_nest",
			Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.8F, 1.5F).sound(SoundType.WOOL).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 2, 12));
	public static final Block L6_FAKE_LAMP_SHRINE = register("l6_fake_lamp_shrine",
			Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.7F, 1.0F).sound(SoundType.GLASS).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 2, 10));
	public static final Block L6_FROZEN_BLAST_DOOR = register("l6_frozen_blast_door",
			unbreakable(MapColor.ICE, SoundType.METAL).noOcclusion(),
			p -> new Level6BigBlock(p, 3, 1, 64));
	public static final Block L6_FROZEN_WHEEL_LOCK = register("l6_frozen_wheel_lock",
			metal(MapColor.ICE).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 1, 30));
	public static final Block L6_FROZEN_SUPPLY_CRATES = register("l6_frozen_supply_crates",
			Properties.of().mapColor(MapColor.ICE).strength(1.8F, 4.0F).sound(SoundType.WOOD).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 2, 28));
	public static final Block L6_ICICLE_STALACTITE = register("l6_icicle_stalactite",
			Properties.of().mapColor(MapColor.ICE).strength(0.8F, 1.5F).sound(SoundType.GLASS).noOcclusion().noCollision(),
			p -> new Level6FacingBlock(p, Level6FacingBlock.northBox(2, 0, 2, 14, 16, 14), false));

	// --- B08 Upper tier: Frigid Dim Tundra terrain, sinkholes & natural 3D props ---
	public static final Block L6_PERMAFROST_TURF = register("l6_permafrost_turf",
			Properties.of().mapColor(MapColor.DIRT).strength(1.4F, 3.0F).sound(SoundType.GRAVEL));
	public static final Block L6_PERMAFROST_ROCK = register("l6_permafrost_rock", concrete(MapColor.DEEPSLATE));
	public static final Block L6_FRAGILE_CRUST = register("l6_fragile_crust",
			Properties.of().mapColor(MapColor.STONE).strength(0.5F, 1.0F).sound(SoundType.GRAVEL),
			FragileCrustBlock::new);
	public static final Block L6_PATCHY_SNOW = register("l6_patchy_snow",
			Properties.of().mapColor(MapColor.SNOW).strength(0.2F, 0.5F).sound(SoundType.SNOW).noOcclusion().noCollision(),
			p -> new FlatLayerBlock(p, Block.box(0, 0, 0, 16, 2.5, 16)));
	public static final Block L6_FOUL_DRY_GRASS = register("l6_foul_dry_grass",
			Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.2F, 0.2F).sound(SoundType.GRASS).noOcclusion().noCollision(),
			p -> new FlatLayerBlock(p, Block.box(1, 0, 1, 15, 12, 15)));
	public static final Block L6_WITHERED_SHRUB = register("l6_withered_shrub",
			Properties.of().mapColor(MapColor.WOOD).strength(0.4F, 0.5F).sound(SoundType.WOOD).noOcclusion().noCollision(),
			p -> new FlatLayerBlock(p, Block.box(2, 0, 2, 14, 14, 14)));
	public static final Block L6_JAGGED_BOULDER_A = register("l6_jagged_boulder_a",
			concrete(MapColor.DEEPSLATE).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 2, 46));
	public static final Block L6_JAGGED_BOULDER_B = register("l6_jagged_boulder_b",
			concrete(MapColor.STONE).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 2, 30));
	public static final Block L6_MARKED_CRYSTAL_CLUSTER = register("l6_marked_crystal_cluster",
			Properties.of().mapColor(MapColor.COLOR_CYAN).strength(3.0F, 8.0F).sound(SoundType.AMETHYST)
					.noOcclusion().lightLevel(s -> 2),
			p -> new Level6BigBlock(p, 2, 2, 28));
	public static final Block L6_WITHERED_STUMP = register("l6_withered_stump",
			Properties.of().mapColor(MapColor.WOOD).strength(1.6F, 3.0F).sound(SoundType.WOOD).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 2, 26));

	// --- B09 Upper Tundra Landmarks (#13 Frozen Almond Lake & #14 Snow Picnic Outpost) ---
	public static final Block L6_ALMOND_ICE_THICK = register("l6_almond_ice_thick",
			Properties.of().mapColor(MapColor.ICE).strength(2.4F, 4.0F).friction(0.98F).sound(SoundType.GLASS));
	public static final Block L6_ALMOND_ICE_THIN = register("l6_almond_ice_thin",
			Properties.of().mapColor(MapColor.ICE).strength(0.9F, 1.5F).friction(0.96F).sound(SoundType.GLASS));
	public static final Block L6_ALMOND_ICE_HOLE = register("l6_almond_ice_hole",
			Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.GLASS).noLootTable());
	public static final Block L6_ICE_CHISEL_RIG = register("l6_ice_chisel_rig",
			metal(MapColor.WOOD).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 2, 16));
	public static final Block L6_SNOW_PICNIC_TABLE = register("l6_snow_picnic_table",
			Properties.of().mapColor(MapColor.WOOD).strength(1.6F, 3.0F).sound(SoundType.WOOD).noOcclusion(),
			p -> new Level6BigBlock(p, 3, 2, 16));
	public static final Block L6_COLLAPSED_TARP_TENT = register("l6_collapsed_tarp_tent",
			Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.0F, 2.0F).sound(SoundType.WOOL).noOcclusion(),
			p -> new Level6BigBlock(p, 3, 2, 28));
	public static final Block L6_CAMP_FIRE_RING = register("l6_camp_fire_ring",
			concrete(MapColor.STONE).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 2, 8));
	public static final Block L6_FALLEN_BRANCH_PILE = register("l6_fallen_branch_pile",
			Properties.of().mapColor(MapColor.WOOD).strength(0.4F, 0.5F).sound(SoundType.WOOD).noOcclusion().noCollision(),
			TripwireCableBlock::new);

	// --- B10 Upper Tundra Finale (#15 Monolith Clearing) ---
	public static final Block L6_MONOLITH_BASALT = register("l6_monolith_basalt",
			concrete(MapColor.COLOR_BLACK).strength(4.0F, 12.0F));
	public static final Block L6_MONOLITH_CARVED = register("l6_monolith_carved",
			concrete(MapColor.COLOR_BLACK).strength(4.0F, 12.0F));
	public static final Block L6_MONOLITH_APEX = register("l6_monolith_apex",
			concrete(MapColor.COLOR_BLACK).strength(4.5F, 14.0F).noOcclusion(),
			p -> new Level6BigBlock(p, 3, 3, 16));
	public static final Block L6_CRYSTAL_PILLAR_BROKEN = register("l6_crystal_pillar_broken",
			Properties.of().mapColor(MapColor.COLOR_CYAN).strength(3.2F, 9.0F).sound(SoundType.AMETHYST)
					.noOcclusion().lightLevel(s -> 2),
			p -> new Level6BigBlock(p, 2, 2, 46));
	public static final Block L6_SURVEY_TRIPOD_DEAD = register("l6_survey_tripod_dead",
			metal(MapColor.COLOR_GRAY).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 2, 28));
	public static final Block L6_MONOLITH_RUBBLE_SLAB = register("l6_monolith_rubble_slab",
			concrete(MapColor.COLOR_BLACK).noOcclusion(),
			p -> new FlatLayerBlock(p, Block.box(1, 0, 1, 15, 4, 15)));

	// --- B11 Lower Tier: Abyssal Mold Caverns & Rickety Metal Catwalk (#16) ---
	public static final Block L6_CAVERN_WET_ROCK = register("l6_cavern_wet_rock",
			concrete(MapColor.DEEPSLATE));
	public static final Block L6_CAVERN_MOLD_WALL = register("l6_cavern_mold_wall",
			Properties.of().mapColor(MapColor.COLOR_GREEN).strength(1.6F, 4.0F).sound(SoundType.MOSS));
	public static final Block L6_CATWALK_GRATE = register("l6_catwalk_grate",
			metal(MapColor.COLOR_GRAY).noOcclusion(),
			p -> new SolidShapeBlock(p, Block.box(0, 12, 0, 16, 16, 16)));
	public static final Block L6_CATWALK_LOOSE_GRATE = register("l6_catwalk_loose_grate",
			metal(MapColor.COLOR_ORANGE).strength(1.2F, 3.0F).noOcclusion(),
			LooseGrateBlock::new);
	public static final Block L6_CATWALK_RAILING = register("l6_catwalk_railing",
			metal(MapColor.COLOR_GRAY).noOcclusion(),
			p -> new Level6FacingBlock(p, Level6FacingBlock.northBox(0, 0, 0, 16, 16, 3), true));
	public static final Block L6_HANGING_CHAIN_LONG = register("l6_hanging_chain_long",
			metal(MapColor.COLOR_GRAY).noOcclusion().noCollision(),
			p -> new FlatLayerBlock(p, Block.box(6, 0, 6, 10, 16, 10)));
	public static final Block L6_GIANT_MOLD_CLUSTER = register("l6_giant_mold_cluster",
			Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.2F, 2.5F).sound(SoundType.FUNGUS).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 2, 32));
	public static final Block L6_CATWALK_BRACKET = register("l6_catwalk_bracket",
			metal(MapColor.COLOR_GRAY).noOcclusion(),
			p -> new Level6BigBlock(p, 1, 2, 32));
	public static final Block L6_CAVERN_ROPE_REEL = register("l6_cavern_rope_reel",
			metal(MapColor.COLOR_YELLOW).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 2, 16));

	// --- B12 Lower Tier Dual Exits (#17 Abyssal Cave Rift -> L8 & #18 Bright Ocean Exit -> L7) ---
	public static final Block L6_RIFT_GANGPLANK = register("l6_rift_gangplank",
			metal(MapColor.COLOR_GRAY).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 3, 16));
	public static final Block L6_MYCELIUM_CURTAIN = register("l6_mycelium_curtain",
			Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(0.5F, 1.0F).sound(SoundType.FUNGUS).noOcclusion().noCollision(),
			p -> new FlatLayerBlock(p, Block.box(2, 1, 5, 14, 16, 11)));
	public static final Block L6_PITON_HELMET_RELIC = register("l6_piton_helmet_relic",
			metal(MapColor.COLOR_YELLOW).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 1, 14));
	public static final Block L6_CAVE_RIFT_PORTAL = register("l6_cave_rift_portal",
			unbreakable(MapColor.COLOR_BLACK, SoundType.STONE),
			CaveRiftPortalBlock::new);
	public static final Block L6_BARNACLE_WET_STONE = register("l6_barnacle_wet_stone",
			concrete(MapColor.COLOR_CYAN));
	public static final Block L6_BRIGHT_FLUORESCENT_LIT = register("l6_bright_fluorescent_lit",
			Properties.of().mapColor(MapColor.SNOW).strength(1.2F, 3.0F).sound(SoundType.GLASS)
					.noOcclusion().lightLevel(s -> 15),
			p -> new Level6FacingBlock(p, Level6FacingBlock.northBox(1, 12, 3, 15, 16, 13), false));
	public static final Block L6_LIFEBUOY_RACK = register("l6_lifebuoy_rack",
			Properties.of().mapColor(MapColor.COLOR_RED).strength(0.9F, 2.0F).sound(SoundType.WOOD).noOcclusion(),
			p -> new Level6FacingBlock(p, Level6FacingBlock.northBox(2, 2, 0, 14, 15, 4), false));
	public static final Block L6_SEAWATER_EXIT_DOOR = register("l6_seawater_exit_door",
			unbreakable(MapColor.WOOD, SoundType.WOOD).noOcclusion().lightLevel(s -> 6),
			p -> new Level6BigBlock(p, 2, 1, 32));

	// --- M02 Super Megastructure (The Anechoic Monolith Chasm) structural blocks & 5 multi-block 3D props ---
	public static final Block L6_ABYSS_WEDGE_WALL = register("l6_abyss_wedge_wall",
			Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.4F, 6.0F).sound(SoundType.WOOL));
	public static final Block L6_ABYSS_GLYPH_STONE = register("l6_abyss_glyph_stone",
			Properties.of().mapColor(MapColor.DEEPSLATE).strength(3.8F, 12.0F).sound(SoundType.DEEPSLATE)
					.lightLevel(s -> s.getValue(AbyssGlyphStoneBlock.RESONATING) ? 4 : 0),
			AbyssGlyphStoneBlock::new);
	public static final Block L6_DEEP_TAR_POOL = register("l6_deep_tar_pool",
			Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3600000.0F).sound(SoundType.MUD)
					.noOcclusion().noCollision().noLootTable(),
			DeepTarPoolBlock::new);
	public static final Block L6_ABYSS_CABLE_STRUT = register("l6_abyss_cable_strut",
			metal(MapColor.COLOR_GRAY).noOcclusion(),
			p -> new SolidShapeBlock(p, Block.box(4, 4, 0, 12, 12, 16)));
	public static final Block L6_THUMPER_WIND_BELL = register("l6_thumper_wind_bell",
			unbreakable(MapColor.GOLD, SoundType.METAL).noOcclusion(),
			p -> new Level6AbyssOrganBlock(p, Level6AbyssEvents.ORGAN_A_BIT));
	public static final Block L6_THUMPER_TUNING_FORK = register("l6_thumper_tuning_fork",
			unbreakable(MapColor.GOLD, SoundType.METAL).noOcclusion(),
			p -> new Level6AbyssOrganBlock(p, Level6AbyssEvents.ORGAN_B_BIT));
	public static final Block L6_THUMPER_SUB_HAMMER = register("l6_thumper_sub_hammer",
			unbreakable(MapColor.COLOR_GRAY, SoundType.METAL).noOcclusion(),
			p -> new Level6AbyssOrganBlock(p, Level6AbyssEvents.ORGAN_C_BIT));
	public static final Block L6_CABLE_ANCHOR_WINCH = register("l6_cable_anchor_winch",
			metal(MapColor.COLOR_GRAY).noOcclusion(),
			p -> new Level6BigBlock(p, 2, 3, 32));
	public static final Block L6_SANCTUM_RESONANCE_CORE = register("l6_sanctum_resonance_core",
			unbreakable(MapColor.COLOR_CYAN, SoundType.AMETHYST).noOcclusion().lightLevel(s -> 5),
			p -> new Level6AbyssOrganBlock(p, Level6AbyssOrganBlock.SANCTUM_CORE));

	private Level6Blocks() {
	}

	private static Properties concrete(MapColor color) {
		return Properties.of().mapColor(color).strength(2.0F, 6.0F).sound(SoundType.STONE);
	}

	private static Properties metal(MapColor color) {
		return Properties.of().mapColor(color).strength(2.6F, 7.0F).sound(SoundType.METAL);
	}

	private static Properties unbreakable(MapColor color, SoundType sound) {
		return Properties.of().mapColor(color).strength(-1.0F, 3600000.0F).sound(sound).noLootTable();
	}

	private static Block register(String name, Properties properties) {
		return register(name, properties, Block::new);
	}

	private static Block register(String name, Properties properties, Function<Properties, Block> factory) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, Level6.id(name));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Level6.id(name));
		Block block = factory.apply(properties.setId(blockKey));
		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
		Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		ALL.add(block);
		return block;
	}

	public static void register() {
		// Triggers static field initialization for all Level 6 blocks.
	}

	/** Sticky reflective black tar sludge layer: slows entities walking across it. */
	private static final class TarSludgeBlock extends Block {
		TarSludgeBlock(Properties properties) {
			super(properties);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return SLUDGE_SHAPE;
		}

		@Override
		protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return Shapes.empty();
		}

		@Override
		protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
				InsideBlockEffectApplier applier, boolean intersects) {
			if (entity instanceof LivingEntity) {
				entity.makeStuckInBlock(state, new Vec3(0.68, 0.95, 0.68));
			}
		}
	}

	/** Shattered fluorescent tube glass band: crunches loudly when walked over without sneaking. */
	private static final class ShatteredLampBlock extends Block {
		ShatteredLampBlock(Properties properties) {
			super(properties);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return DEBRIS_SHAPE;
		}

		@Override
		protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return Shapes.empty();
		}

		@Override
		protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
				InsideBlockEffectApplier applier, boolean intersects) {
			if (!level.isClientSide() && entity instanceof LivingEntity living && !living.isShiftKeyDown()) {
				if (entity.getDeltaMovement().horizontalDistanceSqr() > 0.002 && (entity.tickCount % 12) == 0) {
					level.playSound(null, pos, SoundEvents.GLASS_STEP, SoundSource.BLOCKS, 0.75F, 1.25F);
				}
			}
		}
	}

	/** Tangled floor tripwire cables: accidental walking/sprinting can trip the player into Level 6.1 (intentional attempts fail). */
	private static final class TripwireCableBlock extends Block {
		private static final VoxelShape CABLE_SHAPE = Block.box(0, 0, 0, 16, 4, 16);

		TripwireCableBlock(Properties properties) {
			super(properties);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return CABLE_SHAPE;
		}

		@Override
		protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return Shapes.empty();
		}

		@Override
		protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
				InsideBlockEffectApplier applier, boolean intersects) {
			if (!level.isClientSide() && entity instanceof net.minecraft.server.level.ServerPlayer sp) {
				Level6Events.onTouchTripwire(sp, pos);
			}
		}
	}

	/** Exposed central bulb in The Quietest Room: normally dead, flashes blindingly white when the switch is pressed. */
	public static final class QuietBulbBlock extends Block {
		public static final net.minecraft.world.level.block.state.properties.BooleanProperty LIT =
				net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;
		private static final VoxelShape BULB_SHAPE = Block.box(5, 4, 5, 11, 16, 11);

		QuietBulbBlock(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(LIT, false));
		}

		@Override
		protected void createBlockStateDefinition(
				net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(LIT);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return BULB_SHAPE;
		}
	}

	/** Non-colliding ground cover (patchy snow, foul dry grass, withered shrub). */
	private static final class FlatLayerBlock extends Block {
		private final VoxelShape shape;

		FlatLayerBlock(Properties properties, VoxelShape shape) {
			super(properties);
			this.shape = shape;
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return shape;
		}

		@Override
		protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return Shapes.empty();
		}
	}

	/** Fragile cracked tundra crust: cracks audibly when stepped on and collapses 0.6s later into the Middle tier! */
	private static final class FragileCrustBlock extends Block {
		FragileCrustBlock(Properties properties) {
			super(properties);
		}

		@Override
		public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
			super.stepOn(level, pos, state, entity);
			if (!level.isClientSide() && entity instanceof net.minecraft.server.level.ServerPlayer sp) {
				Level6Events.onStepFragileCrust(sp.level(), pos);
			}
		}
	}

	/** Solid custom-shape structural block (catwalk grating slab). */
	private static final class SolidShapeBlock extends Block {
		private final VoxelShape shape;

		SolidShapeBlock(Properties properties, VoxelShape shape) {
			super(properties);
			this.shape = shape;
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return shape;
		}
	}

	/** Loose sagging catwalk grate: groans under weight and breaks away if sprinted across! */
	private static final class LooseGrateBlock extends Block {
		private static final VoxelShape SHAPE = Block.box(0, 11, 0, 16, 15, 16);

		LooseGrateBlock(Properties properties) {
			super(properties);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return SHAPE;
		}

		@Override
		public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
			super.stepOn(level, pos, state, entity);
			if (!level.isClientSide() && entity instanceof net.minecraft.server.level.ServerPlayer sp) {
				Level6Events.onStepLooseGrate(sp, pos);
			}
		}
	}

	/** Abyssal cave rift threshold leading directly into Level 8 (Cave System). */
	private static final class CaveRiftPortalBlock extends Block {
		CaveRiftPortalBlock(Properties properties) {
			super(properties);
		}

		@Override
		public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
			super.stepOn(level, pos, state, entity);
			if (!level.isClientSide() && entity instanceof net.minecraft.server.level.ServerPlayer sp) {
				Level6Events.enterCaveRiftToLevel8(sp, pos);
			}
		}
	}

	/** Carved basalt monolith glyph block that pulses with faint cyan-white light during acoustic resonance. */
	public static final class AbyssGlyphStoneBlock extends Block {
		public static final net.minecraft.world.level.block.state.properties.BooleanProperty RESONATING =
				net.minecraft.world.level.block.state.properties.BooleanProperty.create("resonating");

		AbyssGlyphStoneBlock(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(RESONATING, false));
		}

		@Override
		protected void createBlockStateDefinition(
				net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(RESONATING);
		}
	}

	/** Deep viscous black tar buffer pool at the bottom of the 114-block chasm: cushions 100-block falls with zero damage. */
	private static final class DeepTarPoolBlock extends Block {
		DeepTarPoolBlock(Properties properties) {
			super(properties);
		}

		@Override
		protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return Shapes.empty();
		}

		@Override
		public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
			entity.resetFallDistance();
		}

		@Override
		protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
				InsideBlockEffectApplier applier, boolean intersects) {
			entity.resetFallDistance();
			if (entity instanceof LivingEntity) {
				entity.makeStuckInBlock(state, new Vec3(0.45, 0.32, 0.45));
			}
		}
	}
}
