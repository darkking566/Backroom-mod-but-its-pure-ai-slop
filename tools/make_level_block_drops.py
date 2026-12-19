"""Level blocks drop materials, not themselves (docs/5-樓層/README.md, "1-2"; docs/3-合成/README.md, 重做方向).

Writes
  data/noclip_backrooms/tags/item/level_blocks.json  every block registered in a level package (ModBlocks, ZenithBlocks,
      Level1Blocks ...) except the placeable furniture in KEEP: hidden from JEI and the creative tabs, swapped for
      materials in old inventories, and never sold or given (checked by LevelBlocksTest);
  data/noclip_backrooms/loot_table/blocks/<id>.json  for each of those that still dropped itself: the materials from
      RULES (first match on the id wins). Tables that already dropped something else (Gemini's) are left alone.

Run from the repository root:  py -I tools/make_level_block_drops.py [--dry-run]
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/dev/noclip/backrooms"
DATA = ROOT / "src/main/resources/data/noclip_backrooms"
ITEMS = ROOT / "src/main/resources/assets/noclip_backrooms/items"
BLOCKSTATES = ROOT / "src/main/resources/assets/noclip_backrooms/blockstates"
HOLDERS = ["level0/ModBlocks.java", "level0/Level0EventBlocks.java", "level0p1/ZenithBlocks.java", "level1/Level1Blocks.java",
           "level2/Level2Blocks.java", "level3/Level3Blocks.java", "level3/Level3HazardBlocks.java", "level4/Level4Blocks.java",
           "level5/Level5Blocks.java", "level6/Level6Blocks.java", "level7/Level7Blocks.java",
           "level8/Level8Blocks.java", "level9/Level9Blocks.java", "level10/Level10Blocks.java", "level13/Level13Blocks.java", "level13_fd/Level13FdBlocks.java", "skybreak/SkybreakBlocks.java"]

# Beds, chests, workbenches and furniture a player may carry home: they keep dropping themselves, and their textures
# stay in every level's block atlas (LevelAtlasClientTest counts them as shared).
KEEP = {
    "manila_cabinet", "manila_chair", "manila_table",
    "bunk_bed", "crew_bed", "crew_desk", "crew_locker", "crew_table", "open_wardrobe", "station_bench", "station_crate",
    "bedroll", "book_shelf", "booth_drawer", "clinic_bed", "cot", "hospital_bed", "metal_shelf", "office_desk",
    "toolbox", "wooden_crate",
    "meg_cot", "meg_table", "meg_supply_crate", "parts_crate",
    "camp_sleeping_bag", "industrial_toolbox", "omega_cot", "omega_locker", "office_steel_safe", "office_supply_crate",
    "tbd_curio_shelf", "tbd_hoard_crate",
    "office_conference_table", "office_workstation_desk", "office_whiteboard", "office_wall_clock", "office_wet_floor_sign",
    "office_breakroom_table", "office_coffee_maker", "office_fridge", "office_lobby_sofa", "office_coffee_table",
    "office_paper_shredder", "office_mail_cart",
    "office_executive_desk", "office_executive_chair", "office_desk_lamp", "office_ups_unit", "office_patch_console", "office_janitor_cart",
    # Level 5 carryable hotel furniture
    "hotel_chesterfield", "hotel_pedestal_table", "hotel_brass_bed",
    "hotel_writing_desk", "hotel_wardrobe", "hotel_phonograph",
    "hotel_dining_table", "hotel_dining_chair", "hotel_potted_palm",
    "hotel_suitcase", "hotel_rotary_phone", "hotel_banker_lamp", "boiler_locker",
    "hotel_grand_piano", "hotel_billiard_table", "hotel_clawfoot_tub",
    "hotel_housekeeping_cart", "hotel_linen_shelf", "hotel_kitchen_stove",
    "hotel_prep_island", "hotel_vintage_washer", "hotel_vanity_sink",
    "hotel_vintage_toilet", "hotel_switchboard",
    # Level 6 carryable equipment
    "l6_reel_tape_rack", "l6_dirty_sleeping_bag", "l6_survey_tripod_dead",
    # Level 7 carryable furniture
    "l7_coffee_table", "l7_house_chair", "l7_metal_bunk_bed", "l7_folding_chair", "l7_velvet_chair", "l7_ship_phonograph",
    # Level 8 carryable settlement & landmark furniture
    "l8_work_lamp", "l8_crate_stack", "l8_radio_desk", "l8_map_table", "l8_gear_rack", "l8_founder_frame", "l8_field_desk",
    "l8_searchlight", "l8_miner_lamp_post", "l8_stone_toilet", "l8_stone_bongo", "l8_cursed_pedestal",
    # Level 9 carryable furniture
    "l9_bed", "l9_tv", "l9_old_photo_frame", "l9_specimen_jar", "l9_stopped_clock", "l9_backyard_grill", "l9_lawn_statue",
    "l9_service_counter", "l9_radio_console", "l9_clinic_bed_side", "l9_iv_stand", "l9_lab_equipment",
    "l9_market_shelf", "l9_eye_jar", "l9_bar_counter", "l9_bottle_rack",
    # Level 10 carryable farm furniture
    "l10_cart", "l10_milk_can", "l10_table", "l10_stove", "l10_oil_lamp", "l10_work_lamp", "l10_bedroll", "l10_scarecrow",
    # Level 11 carryable items
    "l11_painting_1790",
    # Level 13 carryable furniture & apartment props
    "l13_resident_bed", "l13_bntg_bed", "l13_fridge", "l13_tv", "l13_swing_lamp", "l13_wicker_lamp",
    "l13_plastic_bin", "l13_laundry_basket", "l13_moving_box_open", "l13_moving_box_closed",
    "l13_black_satchel", "l13_floor_shoes", "l13_draped_sofa", "l13_motel_table", "l13_teal_chair",
    "l13_chess_board", "l13_realliance_poster", "l13_tab_curtain", "l13_exit_sign_red",
    "l13_smoke_detector", "l13_outlet", "l13_bookshelf", "l13_microwave", "l13_dinette_table", "l13_towel_rack",
    "l13_meal_clutter", "l13_tipped_cup", "l13_old_books_stack", "l13_wall_calendar",
    "l13_washer_dryer", "l13_ice_machine", "l13_vending_machine", "l13_mop_bucket", "l13_registry_ledger", "l13_mailbox_bank",
    # Level 13_fd carryable greenhouse furniture & florist props
    "l13f_event_chair", "l13f_banquet_table", "l13f_flower_pot_lush", "l13f_flower_shelf",
    "l13f_blank_sign", "l13f_pixel_price_tag", "l13f_blank_painting", "l13f_outpost_crate",
    "l13f_hanging_basket", "l13f_tall_fern", "l13f_shop_counter", "l13f_empty_vase", "l13f_watering_can",
    "l13f_table_centerpiece", "l13f_champagne_stand", "l13f_dried_bouquet", "l13f_empty_shelf",
    "l13f_dead_radio", "l13f_folded_chair", "l13f_blank_sheet_stack",
    # electrical appliances (user, 2026-11-28): carried home like furniture
    "fridge", "stove", "old_computer", "office_photocopier", "office_vending", "vending_machine",
    "office_water_cooler", "water_dispenser", "office_desk_phone", "executive_red_phone", "treadmill", "generator",
}


def d(item, lo=1, hi=1, chance=1.0):
    return (item, lo, hi, chance)


# Valuable parts (copper wire, circuit boards) come with a chance, so pulling down a corridor of lights is not a mint.
GLASS_LIGHT = [d("glass_tube_shard", 1, 2), d("copper_wire", 1, 1, 0.3)]
RULES = [
    # Level 11: the city (its props write their own material tables in tools/make_level11_props.py)
    (r"^l11_(grass|dead_grass|soil|gravel|sand|leaves|dead_leaves|shrub|dry_shrub|tall_grass|unrendered|floor_vinyl)$", []),
    (r"^l11_(tree_log|dead_log|wall_wood|floor_wood|floor_dark_wood|water_tank|door_office|door_apartment)$", [d("rotten_wood_strip", 1, 2)]),
    (r"^l11_(window|window_old|curtain_\w+|storefront|partition_glass|mirror|door_glass)$", [d("office_glass", 1, 1)]),
    (r"^l11_(carpet|awning)$", [d("rags", 1, 1)]),
    (r"^l11_(drywall|wallpaper|ceiling_tile)$", [d("plaster_dust", 1, 1), d("damp_paper_scrap", 1, 1, 0.3)]),
    (r"^l11_(light_panel|light_tube_dark|street_lamp_head|neon)$", [d("glass_tube_shard", 1, 1), d("thin_wire", 1, 1, 0.5)]),
    (r"^l11_(spandrel|mullion|metal_panel|shutter|railing|fence_metal|scaffold|bollard|street_lamp_pole|traffic_pole|traffic_light"
     r"|elevator_door|ac_unit|vent|ladder|rail_track|door_fire|billboard|billboard_alt|billboard_glitch|manhole)$", [d("scrap_metal", 1, 2)]),
    (r"^l11_car_\w+$", [d("scrap_metal", 2, 4), d("thin_wire", 1, 2)]),
    (r"^l11_", [d("concrete_rubble", 1, 1)]),
    # Level 13: The Boiling Frogs
    (r"^l13_(ceiling_popcorn|wall_drywall|wall_warm|wall_motel_sage|wall_olive_dim|wall_yellow_deep)$", [d("plaster_dust", 1, 1), d("damp_paper_scrap", 1, 1, 0.25)]),
    (r"^l13_(wall_cmu|wall_ruined|floor_terrazzo_center|floor_terrazzo_border|floor_tile_entry|floor_linoleum_white|stair_slab|stair_steps|rubble|bathtub|toilet|rebar_rubble)$", [d("concrete_rubble", 1, 2)]),
    (r"^l13_(floor_hardwood|door_white|crown_molding|wall_cabinet_white|bath_vanity|wardrobe_lower|wardrobe_upper)$", [d("rotten_wood_strip", 1, 2)]),
    (r"^l13_(carpet_brown|carpet_motel|rescue_mark|caution_tape)$", [d("rags", 1, 1)]),
    (r"^l13_(batten_light|dome_light|room_light|elevator_indicator)$", GLASS_LIGHT),
    (r"^l13_(elevator_frame|door_elevator|kitchenette|radiator|apt_plate|fire_hose_box|trash_chute|breaker_panel)$", [d("scrap_metal", 1, 2), d("thin_wire", 1, 1, 0.35)]),
    # Level 13_fd: The Illusion Greenhouse
    (r"^l13f_(greenhouse_glass|bridge_glass|roof_breach|floor_puddle)$", [d("office_glass", 1, 1)]),
    (r"^l13f_(steel_frame|machine_casing|machine_vent|machine_pipe|outpost_board|steel_grate|boiler_core|gauge_panel)$", [d("scrap_metal", 1, 2), d("thin_wire", 1, 1, 0.25)]),
    (r"^l13f_(underdeck_stone|stone_path|stone_path_anomaly|banquet_tile|planter_curb|outpost_wall|outpost_floor|white_threshold|grand_stair)$", [d("concrete_rubble", 1, 2)]),
    (r"^l13f_(planter_soil|planter_deep)$", [d("plaster_dust", 1, 1)]),
    (r"^l13f_(machine_board|shop_wood_wall|shop_pillar|ancient_bark)$", [d("rotten_wood_strip", 1, 2)]),
    (r"^l13f_(led_string|greenhouse_lamp|crystal_chandelier)$", GLASS_LIGHT),
    (r"^l13f_(sandbag|lore_page|leftover_plate|toxic_flora|hanging_vine|flower_arch|rose_cluster|hydrangea_bush|drape_canopy)$", [d("rags", 1, 1)]),
    # Skybreak scenic meadow & horizon pylons
    (r"sb_shadow_turf|sb_edge_turf|sb_sunlit_turf|sb_shadow_grass|sb_shadow_tall_grass|sb_edge_grass|sb_sunlit_grass", [d("plaster_dust", 1, 1)]),
    (r"sb_pylon_lattice|sb_pylon_crossarm", [d("scrap_metal", 1, 2)]),
    # Level 6 Middle-tier structural, 3D relief, and B04 multi-block props
    (r"l6_dangling_fluorescent|l6_shattered_lamp_debris", GLASS_LIGHT),
    (r"l6_tar_pipe_bundle|l6_tar_valve_station", [d("iron_pipe", 1, 2), d("pipe_valve", 1, 1, 0.45), d("rusty_screws", 1, 2, 0.5)]),
    (r"l6_tar_separator_tank|l6_tar_drums|l6_overturned_supply_cart", [d("scrap_metal", 2, 4), d("iron_pipe", 1, 2, 0.5)]),
    (r"l6_burnt_breaker_cabinet", [d("copper_wire", 1, 2, 0.6), d("old_circuit_board", 1, 1, 0.25), d("scrap_metal", 1, 2)]),
    (r"l6_rubble_beam_pile", [d("plaster_dust", 2, 3), d("scrap_metal", 1, 2)]),
    (r"l6_wood_wire_barricade", [d("rotten_wood_strip", 2, 4), d("rusty_nail", 1, 3), d("thin_wire", 1, 2)]),
    (r"l6_anechoic_recorder_desk", [d("old_circuit_board", 1, 2, 0.5), d("copper_wire", 1, 2), d("scrap_metal", 2, 3)]),
    (r"l6_foam_bale_stack", [d("mineral_wool", 2, 4)]),
    (r"l6_expedition_pack", [d("rags", 2, 3), d("scrap_metal", 1, 1, 0.5)]),
    (r"l6_tripwire_cables|l6_cable_tray_collapse|l6_cable_reel_box", [d("copper_wire", 1, 2, 0.6), d("thin_wire", 1, 2), d("scrap_metal", 1, 2)]),
    (r"l6_camp_stove_kit|l6_slide_rail_stop", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 2, 0.5)]),
    (r"l6_mapper_stool_notes", [d("rotten_wood_strip", 1, 2), d("damp_paper_scrap", 2, 3)]),
    (r"l6_quiet_bare_bulb|l6_fake_lamp_shrine", GLASS_LIGHT),
    (r"l6_occupant_nest", [d("rags", 2, 4), d("damp_paper_scrap", 1, 2)]),
    (r"l6_frozen_wheel_lock", [d("scrap_metal", 2, 3), d("iron_pipe", 1, 2)]),
    (r"l6_frozen_supply_crates", [d("rotten_wood_strip", 2, 4), d("rusty_nail", 1, 2)]),
    (r"l6_icicle_stalactite", [d("plaster_dust", 1, 1)]),
    (r"l6_permafrost_turf|l6_permafrost_rock|l6_fragile_crust|l6_jagged_boulder_", [d("plaster_dust", 1, 2)]),
    (r"l6_patchy_snow|l6_foul_dry_grass", [d("damp_paper_scrap", 1, 1)]),
    (r"l6_withered_shrub|l6_withered_stump", [d("rotten_wood_strip", 1, 2)]),
    (r"l6_marked_crystal_cluster", [d("prism_glass", 1, 2), d("plaster_dust", 1, 1)]),
    (r"l6_almond_ice_", [d("plaster_dust", 1, 1)]),
    (r"l6_ice_chisel_rig|l6_snow_picnic_table|l6_fallen_branch_pile", [d("rotten_wood_strip", 1, 2), d("scrap_metal", 1, 1, 0.4)]),
    (r"l6_collapsed_tarp_tent", [d("rags", 2, 4), d("rotten_wood_strip", 1, 2)]),
    (r"l6_camp_fire_ring", [d("plaster_dust", 1, 2), d("rotten_wood_strip", 1, 1)]),
    (r"l6_monolith_basalt|l6_monolith_carved|l6_monolith_apex|l6_monolith_rubble_slab", [d("concrete_rubble", 1, 2)]),
    (r"l6_crystal_pillar_broken", [d("prism_glass", 1, 2), d("concrete_rubble", 1, 2)]),
    (r"l6_cavern_wet_rock", [d("concrete_rubble", 1, 2)]),
    (r"l6_cavern_mold_wall|l6_giant_mold_cluster", [d("dry_soil_herbs", 1, 2), d("concrete_rubble", 1, 1, 0.5)]),
    (r"l6_catwalk_grate|l6_catwalk_loose_grate|l6_catwalk_railing|l6_catwalk_bracket|l6_hanging_chain_long", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 2, 0.5)]),
    (r"l6_cavern_rope_reel", [d("rags", 1, 2), d("scrap_metal", 1, 2)]),
    (r"l6_rift_gangplank|l6_piton_helmet_relic", [d("scrap_metal", 1, 2), d("rotten_wood_strip", 1, 2)]),
    (r"l6_mycelium_curtain", [d("dry_soil_herbs", 1, 1)]),
    (r"l6_barnacle_wet_stone", [d("concrete_rubble", 1, 2)]),
    (r"l6_bright_fluorescent_lit", GLASS_LIGHT),
    (r"l6_lifebuoy_rack", [d("foam_padding", 1, 2), d("rags", 1, 1)]),
    (r"l6_cable_gutter", [d("copper_wire", 1, 1, 0.45), d("scrap_metal", 1, 1)]),
    (r"l6_riveted_skirt|l6_anechoic_grate_floor|l6_drain_grate", [d("scrap_metal", 1, 2)]),
    (r"l6_anechoic_wedge", [d("mineral_wool", 1, 2)]),
    (r"l6_tar_sludge_layer", [d("plaster_dust", 1, 1)]),
    (r"l6_corridor_concrete|l6_moldy_plaster|l6_tar_seep_wall|l6_concrete_wainscot|l6_oil_stained_floor|l6_ceiling_slab_stained|l6_ceiling_beam|l6_frost_concrete|l6_bright_white_tile", [d("plaster_dust", 1, 2)]),
    (r"l7_hold_car", [d("tire", 1, 2), d("auto_safety_glass", 1, 1), d("scrap_metal", 2, 4)]),
    (r"l7_wet_carpet|l7_seafloor_carpet_scrap|l7_carpet_fiber", [d("damp_carpet_fiber", 1, 2), d("rags", 1, 1, 0.3)]),
    (r"l7_damp_concrete_wall|l7_damp_ceiling|l7_ceiling_beam|l7_concrete_ceiling_slab", [d("plaster_dust", 1, 2), d("concrete_rubble", 1, 1, 0.4)]),
    (r"l7_rusted_hull_plate|l7_riveted_iron_wall|l7_hull_grate_floor|l7_buoy_steel", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 2, 0.5)]),
    (r"l7_island_basalt|l7_wet_tide_rock|l7_abyss_tar_rock|l7_bubble_vent", [d("concrete_rubble", 1, 2)]),
    (r"l7_rope_ladder", [d("rags", 1, 2), d("rotten_wood_strip", 1, 1, 0.5)]),
    (r"l7_cabin_bookshelf", [d("rotten_wood_strip", 2, 3), d("damp_paper_scrap", 2, 4), d("scrap_metal", 1, 1, 0.5)]),
    (r"l7_rickety_stairs|l7_hull_hatch", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 2, 0.5)]),
    (r"l7_driftwood_pile|l7_tar_bedframe|l7_sideways_boat|l7_broken_skiff|l7_buried_table|l7_buried_chair", [d("rotten_wood_strip", 2, 3), d("rusty_nail", 1, 2, 0.5)]),
    (r"l7_scrap_pile", [d("scrap_metal", 2, 3), d("rusty_screws", 1, 2, 0.5)]),
    (r"l7_campfire_ash", [d("ash_residue", 1, 2), d("rags", 1, 1, 0.3)]),
    (r"l7_stacked_wardrobe", [d("rotten_wood_strip", 2, 4), d("ash_residue", 1, 2), d("rusty_nail", 1, 2, 0.5)]),
    (r"l7_house_bookcase", [d("rotten_wood_strip", 2, 3), d("damp_paper_scrap", 2, 4), d("rusty_nail", 1, 1, 0.4)]),
    (r"l7_fluorescent_lamp", GLASS_LIGHT),
    (r"l7_jawed_skull|l7_giant_ribcage|l7_finned_leg|l7_fish_skull|l7_fish_spine|l7_fish_tail", [d("bone_fragment", 1, 3), d("long_limb_bone", 1, 1, 0.3)]),
    (r"l7_bone_fragments", [d("bone_fragment", 1, 1)]),
    (r"l7_twisted_i_beam|l7_electrical_box|l7_warning_buoy", [d("scrap_metal", 1, 3), d("rusty_screws", 1, 2, 0.5)]),
    (r"l7_helm_wheel|l7_engine_telegraph", [d("scrap_metal", 1, 2), d("rotten_wood_strip", 1, 1, 0.5), d("rusty_screws", 1, 2, 0.5)]),
    (r"l7_lifeboat_davit|l7_ship_pipe|l7_shipping_container|l7_wrecked_bunk", [d("scrap_metal", 1, 3), d("rusty_screws", 1, 2, 0.5)]),
    (r"l7_crystal_chandelier|l7_emergency_light", GLASS_LIGHT),
    (r"l7_ship_glass|l7_modern_glass", [d("office_glass", 1, 1)]),
    (r"l7_modern_stucco|l7_pink_arch_stone|l7_pink_arch_stair|l7_hospital_tile", [d("plaster_dust", 1, 2), d("concrete_rubble", 1, 1, 0.4)]),
    (r"l7_verdigris_bronze|l7_engine_block|l7_engine_piston|l7_hull_porthole", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 2, 0.5)]),
    (r"l7_rusted_girder", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 2, 0.5)]),
    (r"l7_bronze_stair", [d("brass_ingot", 1, 1, 0.4), d("scrap_metal", 1, 2)]),
    (r"l7_ship_stair", [d("rotten_wood_strip", 1, 2), d("rusty_nail", 1, 2, 0.5)]),
    (r"l7_house_shingles|l7_house_shingle_stair", [d("plaster_dust", 1, 1), d("rusty_nail", 1, 1, 0.3)]),
    (r"l7_house_trim|l7_house_door", [d("rotten_wood_strip", 1, 2), d("rusty_nail", 1, 2, 0.5)]),
    (r"l7_house_window", [d("office_glass", 1, 1)]),
    (r"l7_biolum_barnacle", [d("bone_fragment", 1, 1), d("phosphor_powder", 1, 1, 0.4)]),
    (r"l8_limestone|l8_mudstone|l8_frost_rock|l8_spike", [d("concrete_rubble", 1, 2)]),
    (r"l8_rubble", [d("concrete_rubble", 1, 1)]),
    (r"l8_outpost_floor|l8_steel_strut", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 2, 0.5)]),
    (r"l8_tent_canvas|l8_tent_canvas_dirty|l8_tattered_sheet", [d("rags", 1, 2)]),
    (r"l8_tent_frame", [d("rotten_wood_strip", 1, 2), d("scrap_metal", 1, 1, 0.4)]),
    (r"l8_lab_bench", [d("scrap_metal", 1, 2), d("glass_tube_shard", 1, 2)]),
    (r"l8_soup_cauldron", [d("scrap_metal", 2, 3), d("iron_pipe", 1, 1, 0.4)]),
    (r"l8_hot_bath_tub", [d("rotten_wood_strip", 2, 3), d("scrap_metal", 1, 2)]),
    (r"l8_asphalt|l8_asphalt_line|l8_cave_basalt|l8_face_relief", [d("concrete_rubble", 1, 2)]),
    (r"l8_tar_surface|l8_dark_mud|l8_sulfur_mat|l8_blood_moss", [d("phosphor_powder", 1, 1, 0.35), d("concrete_rubble", 1, 1)]),
    (r"l8_moth_cocoon|l8_moth_egg_film", [d("rags", 1, 2), d("phosphor_powder", 1, 1, 0.35)]),
    (r"l8_flesh_wall|l8_flesh_tendon", [d("bone_fragment", 1, 2), d("murky_water_vial", 1, 1, 0.35)]),
    (r"l8_razor_wire", [d("scrap_metal", 1, 2), d("thin_wire", 1, 2)]),
    (r"l8_stone_violin|l8_stone_guitar|l8_stone_trombone|l8_stone_windchime|l8_arm_pillar|l8_arm_hand|l8_masked_stele", [d("concrete_rubble", 1, 2)]),
    (r"l8_climb_hold", [d("concrete_rubble", 1, 1)]),
    (r"l8_old_plank_bridge", [d("rotten_wood_strip", 1, 2)]),
    (r"l8_field_note", [d("damp_paper_scrap", 1, 1)]),
    (r"l8_abandoned_pack", [d("rags", 1, 2)]),
    (r"l8_spider_glyph", []),
    (r"l9_asphalt|l9_road_paint|l9_sidewalk|l9_curb|l9_foundation", [d("concrete_rubble", 1, 1)]),
    (r"l9_storm_drain", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 1, 0.5)]),
    (r"l9_lawn|l9_soil|l9_forest_floor|l9_silt|l9_nightwood_leaves", []),
    (r"l9_nightwood_log|l9_dead_log|l9_porch_planks", [d("rotten_wood_strip", 1, 2)]),
    (r"l9_siding", [d("rotten_wood_strip", 1, 2), d("rusty_nail", 1, 1, 0.4)]),
    (r"l9_shingle", [d("plaster_dust", 1, 1), d("rusty_nail", 1, 1, 0.3)]),
    (r"l9_front_door|l9_porch_planks", [d("rotten_wood_strip", 1, 2), d("rusty_nail", 1, 1, 0.5)]),
    (r"l9_window", [d("office_glass", 1, 1), d("rotten_wood_strip", 1, 1, 0.5)]),
    (r"l9_garage_door", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 1, 0.5)]),
    (r"l9_kitchen_tile", [d("plaster_dust", 1, 1)]),
    (r"l9_ceiling_light|l9_porch_light", GLASS_LIGHT),
    (r"l9_arrow_sign", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 1, 0.5)]),
    (r"l9_cracked_asphalt", [d("concrete_rubble", 1, 2)]),
    (r"l9_cellar_door", [d("rotten_wood_strip", 1, 2), d("rusty_nail", 1, 1, 0.5)]),
    (r"l9_cupboard", [d("rotten_wood_strip", 1, 2), d("rusty_screws", 1, 1, 0.4)]),
    (r"l9_toilet|l9_bath_sink|l9_bathtub", [d("ceramic_shard", 1, 3), d("iron_pipe", 1, 1, 0.5)]),
    (r"l9_kitchen_counter", [d("rotten_wood_strip", 1, 2), d("rusty_nail", 1, 1, 0.5)]),
    (r"l9_stove_range|l9_porch_bucket|l9_fire_hydrant|l9_wrong_road_sign", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 2, 0.5)]),
    (r"l9_mailbox", [d("rotten_wood_strip", 1, 1), d("scrap_metal", 1, 1, 0.5)]),
    (r"l9_outpost_concrete|l9_gothic_arch", [d("concrete_rubble", 1, 2)]),
    (r"l9_aeg_panel|l9_meat_freezer", [d("scrap_metal", 2, 3), d("rusty_screws", 1, 2, 0.5)]),
    (r"l9_sandbag", [d("rags", 1, 2), d("plaster_dust", 1, 1)]),
    (r"l9_moth_cocoon", [d("rags", 1, 2), d("phosphor_powder", 1, 1, 0.4)]),
    (r"l9_corroded_wood|l9_thatch_roof", [d("rotten_wood_strip", 1, 2)]),
    (r"l9_clump_flesh|l9_clump_limb", [d("bone_fragment", 1, 2), d("murky_water_vial", 1, 1, 0.35)]),
    (r"l9_play_tube$", [d("plastic_casing", 1, 2)]),
    (r"l9_play_tube_window|l9_terminal_glass", [d("office_glass", 1, 1), d("plastic_casing", 1, 1, 0.4)]),
    (r"l9_play_metal|l9_terminal_panel", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 1, 0.5)]),
    (r"l9_timber_daub", [d("plaster_dust", 1, 2), d("rotten_wood_strip", 1, 1)]),
    (r"l9_departure_board|l9_runway_light", [d("scrap_metal", 1, 2), d("glass_tube_shard", 1, 1), d("copper_wire", 1, 1, 0.35)]),
    (r"l10_soil|l10_worm_soil|l10_field_soil|l10_meadow$|l10_rut|l10_lake_mud|l10_hedge_leaves|l10_paw_prints", []),
    (r"l10_wheat$", [d("l10_wheat_bundle", 1, 1)]),
    (r"l10_lodged_wheat", [d("l10_wheat_bundle", 1, 1, 0.5)]),
    (r"l10_wheat_sheaf", [d("l10_wheat_bundle", 3, 5)]),
    (r"l10_stubble|l10_canola|l10_meadow_grass|l10_loose_hay|l10_hay_bale", []),
    (r"l10_asphalt_patch|l10_fieldstone", [d("concrete_rubble", 1, 1)]),
    (r"l10_hedge_log|l10_field_post|l10_rail_|l10_timber|l10_lumber_pile|l10_floorboard|l10_trough", [d("rotten_wood_strip", 1, 2)]),
    (r"l10_barn_planks|l10_sooty_planks|l10_old_plank|l10_siding|l10_stained_step|l10_tool_rack|l10_notice_board",
     [d("rotten_wood_strip", 1, 2), d("rusty_nail", 1, 1, 0.5)]),
    (r"l10_shed_door|l10_farmhouse_door", [d("rotten_wood_strip", 1, 2), d("rusty_nail", 1, 1, 0.5)]),
    (r"l10_wallpaper", [d("damp_paper_scrap", 1, 1), d("plaster_dust", 1, 1, 0.5)]),
    (r"l10_barn_shingle", [d("rotten_wood_strip", 1, 1), d("rusty_nail", 1, 1, 0.3)]),
    (r"l10_tin_roof", [d("scrap_metal", 1, 1), d("rusty_nail", 1, 1, 0.4)]),
    (r"l10_window", [d("office_glass", 1, 1), d("rotten_wood_strip", 1, 1, 0.5)]),
    (r"l10_nail_keg|l10_meg_crate|l10_cupboard", [d("rotten_wood_strip", 1, 2)]),
    (r"l10_feed_sack", [d("rags", 1, 2)]),
    (r"l10_burnt_pot|l10_dog_bowl", [d("scrap_metal", 1, 1)]),
    (r"abandoned_(car|van)", [d("scrap_metal", 2, 4), d("tire", 1, 1, 0.5), d("auto_safety_glass", 1, 1, 0.5)]),
    (r"tunnel_map|supply_notice|shipping_list", [d("damp_paper_scrap", 1, 2)]),
    (r"chalk_tally", [d("plaster_dust", 1, 1)]),
    (r"cot_frame", [d("scrap_metal", 1, 2)]),
    (r"nook_terminal", [d("old_circuit_board", 1, 1, 0.2), d("plastic_casing", 1, 1), d("scrap_metal", 1, 1)]),
    (r"void_rope", [d("rags", 1, 2)]),
    (r"rail_sleepers", [d("rotten_wood_strip", 1, 2), d("rusty_nail", 1, 2)]),
    (r"loco_|hopper_car|burnt_battery|barbed_coil|valve_cabinet|furnace_window", [d("scrap_metal", 1, 3)]),
    (r"burst_main|shutoff_wheel", [d("iron_pipe", 1, 1), d("rusty_screws", 1, 1, 0.3)]),
    (r"sleeping_mat|survivor_satchel", [d("rags", 1, 2)]),
    (r"lesson_blackboard|tipped_table|loose_boards|plank_barricade", [d("rotten_wood_strip", 1, 2), d("rusty_nail", 1, 1, 0.5)]),
    (r"claw_scratches|acid_stain", [d("plaster_dust", 1, 1)]),
    (r"dead_lantern", [d("glass_tube_shard", 1, 1), d("scrap_metal", 1, 1, 0.5)]),
    (r"melted_cables", [d("copper_wire", 1, 1, 0.5), d("thin_wire", 1, 1)]),
    (r"tram_|cable_cart|armor_rack", [d("scrap_metal", 1, 3)]),
    (r"station_timetable|work_notes_sheet", [d("damp_paper_scrap", 1, 2)]),
    (r"pallet_mark", [d("plaster_dust", 1, 1)]),
    (r"hollow_crate", [d("rotten_wood_strip", 1, 2), d("rusty_nail", 1, 1, 0.5)]),
    # before the light rule, which would take "flashlight"
    (r"flashlight_crate", [d("rotten_wood_strip", 1, 2), d("rusty_nail", 1, 1, 0.3)]),
    (r"wallpaper_baseboard", [d("damp_paper_scrap", 1, 2), d("rotten_wood_strip", 1, 1, 0.5)]),
    (r"wallpaper", [d("damp_paper_scrap", 1, 2)]),
    (r"carpet|gym_mat|mat_stack|tarp", [d("damp_carpet_fiber", 1, 2), d("rags", 1, 1, 0.3)]),
    (r"ceiling_tile|acoustic_ceiling", [d("mineral_wool", 1, 2)]),
    (r"neon_|glitch_", [d("neon_tube", 1, 1, 0.3), d("glass_tube_shard", 1, 1)]),
    (r"boiler_horizontal", [d("scrap_metal", 1, 3), d("thermal_core", 1, 1, 0.25)]),
    # Level 3 Phase 1 realistic power-station rooms
    (r"station_control_desk|station_grid_board|station_monitor_wall|station_emergency_phone",
     [d("scrap_metal", 1, 2), d("old_circuit_board", 1, 1, 0.35), d("copper_wire", 1, 2, 0.5)]),
    (r"station_transformer_core|station_copper_busbar",
     [d("scrap_metal", 2, 3), d("copper_wire", 1, 2, 0.65), d("high_voltage_coil", 1, 1, 0.3)]),
    (r"station_hv_bushing", [d("ceramic_shard", 1, 2), d("copper_wire", 1, 1, 0.4)]),
    (r"station_centrifugal_pump", [d("scrap_metal", 2, 3), d("iron_pipe", 1, 2), d("steel_gear", 1, 1, 0.35)]),
    (r"station_wire_glass", [d("office_glass", 1, 1), d("thin_wire", 1, 1, 0.4)]),
    (r"station_pressure_gauge", [d("iron_pipe", 1, 1), d("pipe_valve", 1, 1, 0.3)]),
    # Level 3 Phase 2 logistics rooms
    (r"station_acid_tile", [d("ceramic_shard", 1, 2), d("plaster_dust", 1, 1, 0.4)]),
    (r"station_rubber_mat", [d("plastic_casing", 1, 2), d("synthetic_fabric", 1, 1, 0.3)]),
    (r"station_workbench|station_parts_rack", [d("scrap_metal", 1, 3), d("rusty_screws", 1, 2), d("iron_pipe", 1, 1, 0.35)]),
    (r"station_pegboard_wall", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 2)]),
    (r"station_cable_spool", [d("rotten_wood_strip", 1, 2), d("copper_wire", 1, 3), d("thin_wire", 1, 2)]),
    (r"station_locker_bench", [d("rotten_wood_strip", 1, 2), d("scrap_metal", 1, 1), d("rusty_nail", 1, 1, 0.4)]),
    (r"station_locker|station_hardhat_rack", [d("scrap_metal", 1, 2), d("plastic_casing", 1, 1, 0.4)]),
    (r"station_utility_sink", [d("ceramic_shard", 1, 2), d("iron_pipe", 1, 1), d("pipe_valve", 1, 1, 0.3)]),
    (r"station_timeclock|station_dc_panel", [d("scrap_metal", 1, 2), d("old_circuit_board", 1, 1, 0.3), d("thin_wire", 1, 2)]),
    (r"station_safety_board", [d("scrap_metal", 1, 1), d("plastic_casing", 1, 1), d("damp_paper_scrap", 1, 1, 0.4)]),
    (r"station_battery_rack", [d("scrap_metal", 2, 3), d("copper_wire", 1, 2, 0.5), d("high_voltage_coil", 1, 1, 0.25)]),
    (r"station_exhaust_fan", [d("scrap_metal", 1, 2), d("steel_gear", 1, 1, 0.35), d("thin_wire", 1, 1, 0.4)]),
    # Level 3 Phase 3 corridor wall-mounted props
    (r"station_estop_button|station_breaker_cabinet|station_warning_beacon",
     [d("scrap_metal", 1, 2), d("old_circuit_board", 1, 1, 0.3), d("thin_wire", 1, 2)]),
    (r"station_extinguisher", [d("scrap_metal", 1, 2), d("iron_pipe", 1, 1, 0.5)]),
    (r"station_convex_mirror", [d("scrap_metal", 1, 1), d("office_glass", 1, 1), d("plastic_casing", 1, 1, 0.4)]),
    # Level 2 Phase 1 realistic utility rooms
    (r"utility_room_sign", [d("scrap_metal", 1, 1), d("plastic_casing", 1, 1)]),
    (r"concrete_plinth", [d("concrete_rubble", 1, 2)]),
    (r"floor_drain_grate", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 1, 0.4)]),
    (r"booster_pump_body|pump_motor_housing", [d("scrap_metal", 2, 3), d("iron_pipe", 1, 2), d("steel_gear", 1, 1, 0.35)]),
    (r"pump_starter_cabinet|pipe_schematic_board|valve_control_console",
     [d("scrap_metal", 1, 2), d("old_circuit_board", 1, 1, 0.3), d("copper_wire", 1, 2, 0.45)]),
    (r"handwheel_manifold|lockout_valve_tag", [d("iron_pipe", 1, 2), d("pipe_valve", 1, 1, 0.4)]),
    (r"filtration_tank_(lower|upper)", [d("scrap_metal", 2, 3), d("iron_pipe", 1, 2)]),
    (r"chemical_dosing_drum", [d("plastic_casing", 1, 2), d("scrap_metal", 1, 1, 0.4)]),
    (r"sampling_sink", [d("scrap_metal", 1, 2), d("iron_pipe", 1, 1), d("pipe_valve", 1, 1, 0.3)]),
    # Level 2 Phase 2 realistic utility rooms
    (r"heavy_workbench", [d("rotten_wood_strip", 1, 2), d("scrap_metal", 1, 2), d("rusty_screws", 1, 1, 0.4)]),
    (r"pegboard_tool_rack", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 2)]),
    (r"parts_drawer_cabinet", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 2), d("plastic_casing", 1, 1, 0.4)]),
    (r"gas_cylinder_rack", [d("scrap_metal", 2, 3), d("iron_pipe", 1, 1), d("pipe_valve", 1, 1, 0.35)]),
    (r"crew_locker_(lower|upper)", [d("scrap_metal", 1, 2), d("plastic_casing", 1, 1, 0.4)]),
    (r"punch_clock_wall", [d("scrap_metal", 1, 2), d("old_circuit_board", 1, 1, 0.3), d("thin_wire", 1, 1, 0.5)]),
    (r"inspection_log_desk", [d("rotten_wood_strip", 1, 2), d("scrap_metal", 1, 1), d("damp_paper_scrap", 1, 1, 0.5)]),
    (r"crew_coffee_table", [d("rotten_wood_strip", 1, 2), d("scrap_metal", 1, 1, 0.5)]),
    (r"steam_header_tank|condensate_tank", [d("scrap_metal", 2, 3), d("iron_pipe", 1, 2)]),
    (r"steam_trap_unit|insulated_pipe_elbow", [d("iron_pipe", 1, 2), d("pipe_valve", 1, 1, 0.35)]),
    (r"hot_surface_sign", [d("scrap_metal", 1, 1), d("plastic_casing", 1, 1)]),
    (r"boiler_furnace", [d("scrap_metal", 2, 3), d("cracked_brick", 1, 2)]),
    (r"boiler_handwheel", [d("iron_pipe", 1, 1), d("pipe_valve", 1, 1, 0.4)]),
    (r"hotel_front_desk|hotel_grandfather_clock|hotel_bar_counter|hotel_key_rack|hotel_dumbwaiter", [d("rotten_wood_strip", 1, 2), d("brass_ingot", 1, 1, 0.35)]),
    (r"hotel_luggage_cart|hotel_service_bell|beverly_silver_plaque|hotel_breakfast_cart|hotel_staff_sign", [d("brass_ingot", 1, 1, 0.4), d("scrap_metal", 1, 1)]),
    (r"hotel_hanging_sheet", [d("rags", 1, 2)]),
    (r"hotel_freezer_wall", [d("scrap_metal", 1, 2)]),
    (r"hotel_tile_|hotel_kitchen_floor|hotel_terrazzo_floor|hotel_service_wall", [d("plaster_dust", 1, 2)]),
    (r"hotel_bulkhead_lamp", GLASS_LIGHT),
    (r"hotel_portrait|hotel_bookcase|hotel_map_table", [d("rotten_wood_strip", 1, 1), d("damp_paper_scrap", 1, 2)]),
    (r"boiler_toolbench", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 2), d("iron_pipe", 1, 1, 0.4)]),
    (r"boiler_moth_nest", [d("moth_chitin", 1, 2)]),
    (r"beverly_skylight", [d("office_glass", 1, 1), d("prism_glass", 1, 1, 0.3)]),
    (r"hotel_coffer", [d("rotten_wood_strip", 1, 2), d("gilded_steel_scrap", 1, 1, 0.25)]),
    (r"hotel_parquet", [d("rotten_wood_strip", 1, 2), d("rusty_nail", 1, 1, 0.3)]),
    (r"chandelier", [d("brass_ingot", 1, 1, 0.5), d("prism_glass", 1, 1, 0.35), d("copper_wire", 1, 1, 0.4)]),
    (r"sconce", [d("brass_ingot", 1, 1, 0.35), d("glass_tube_shard", 1, 2)]),
    (r"damask", [d("damp_paper_scrap", 1, 2)]),
    (r"marble", [d("concrete_rubble", 1, 2)]),
    (r"walnut|beam|dancefloor", [d("rotten_wood_strip", 1, 2), d("rusty_nail", 1, 1, 0.3)]),
    (r"molding", [d("gilded_steel_scrap", 1, 1, 0.35), d("plaster_dust", 1, 2)]),
    (r"beverly_wall|beverly_ceiling_gold|ceiling_ochre", [d("plaster_dust", 1, 2)]),
    (r"walkway|riveted_plate|grate|railing|gate", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 1, 0.3)]),
    (r"fluorescent|troffer|bulb|lamp|light|glow_orb|daylight_panel|floodlight", GLASS_LIGHT),
    (r"sign|screen|blink", [d("plastic_casing", 1, 1), d("thin_wire", 1, 1, 0.3)]),
    (r"cable|wire|tether|conduit|tray|duct", [d("thin_wire", 1, 2), d("copper_wire", 1, 1, 0.3)]),
    (r"breaker|switchgear|electrical|outlet|generator|machine|computer|phone|photocopier|vending|speaker|camera|"
     r"apparatus|terminal|press|conveyor|uec|water_dispenser|water_cooler|fridge|stove|treadmill|heat_vent|"
     r"radiator|signup_booth|curio",
     [d("scrap_metal", 1, 2), d("plastic_casing", 1, 1, 0.5), d("old_circuit_board", 1, 1, 0.2), d("copper_wire", 1, 1, 0.2)]),
    (r"valve|gauge", [d("iron_pipe", 1, 1), d("pipe_valve", 1, 1, 0.3)]),
    (r"copper_pillar", [d("copper_pipe", 1, 1), d("scrap_metal", 1, 1)]),
    (r"pipe|vent|drain", [d("iron_pipe", 1, 1), d("rusty_screws", 1, 1, 0.3)]),
    (r"glass", [d("office_glass", 1, 1)]),
    (r"brick|gothic", [d("cracked_brick", 1, 2)]),
    (r"tile|wainscot|sink|counter", [d("ceramic_shard", 1, 2)]),
    (r"toilet|urinal", [d("ceramic_shard", 2, 3), d("iron_pipe", 1, 1, 0.4)]),
    (r"blinds", [d("scrap_metal", 1, 1), d("plastic_casing", 1, 1)]),
    (r"stall_divider", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 1, 0.4)]),
    (r"directory_board|company_logo", [d("scrap_metal", 1, 1), d("plastic_casing", 1, 1)]),
    (r"server_rack", [d("scrap_metal", 2, 3), d("old_circuit_board", 1, 1, 0.45), d("thin_wire", 1, 2)]),
    (r"diploma_frame", [d("rotten_wood_strip", 1, 1), d("office_glass", 1, 1, 0.5)]),
    (r"utility_shelf", [d("scrap_metal", 1, 2), d("rusty_screws", 1, 1, 0.4)]),
    (r"raised_floor", [d("scrap_metal", 1, 2)]),
    (r"utility_floor", [d("concrete_rubble", 1, 2)]),
    (r"gild", [d("gilded_steel_scrap", 1, 1, 0.5), d("plaster_dust", 1, 1)]),
    (r"drywall|plaster|padded|gallery_wall|painted|foj_white|office_pillar|wall_panel|quarters_wall|kitchen_wall|"
     r"gym_wall|damaged_wall|mural",
     [d("plaster_dust", 1, 2)]),
    (r"fern|flower|grass|moss|vine|plant|planter|hydroponic|hanging_pots|garden_floor",
     [d("dry_soil_herbs", 1, 1, 0.5)]),
    (r"lumber|pallet|crate|shelf|book|desk|wood|manila_door", [d("rotten_wood_strip", 1, 2), d("rusty_nail", 1, 1, 0.3)]),
    (r"drum|barrel|bucket|scrap_heap|slag|debris", [d("scrap_metal", 1, 2)]),
    (r"cone|barrier|barricade|caution|wastebasket|dish|personal_items",
     [d("plastic_casing", 1, 1), d("scrap_metal", 1, 1, 0.3)]),
    (r"lab_coat", [d("worn_suit_cloth", 1, 1), d("rags", 1, 1)]),
    (r"research_notes", [d("damp_paper_scrap", 2, 3)]),
    (r"trolley|folding_ladder|stripped_wiring", [d("scrap_metal", 1, 2), d("thin_wire", 1, 1, 0.3)]),
    (r"mirror", [d("broken_mirror_shard", 1, 2)]),
    (r"cubicle_panel", [d("synthetic_fabric", 1, 1), d("scrap_metal", 1, 1, 0.5)]),
    (r"booth_roof", [d("rotten_wood_strip", 1, 2)]),
    (r"punching_bag", [d("synthetic_fabric", 1, 1), d("foam_padding", 1, 1)]),
    (r"chair", [d("foam_padding", 1, 1), d("scrap_metal", 1, 1, 0.5)]),
    (r"steel|metal|deck|frost_|bulkhead|station_|girder|truss|catwalk|grating|rail|hoist|stair_core|safety|"
     r"door|scaffold|scorched|frame|bench_press|weight_rack|water_tank|razor|titanium|cage|pedestal|boiler|"
     r"meg_wall|sanctum|locker|cabinet|hazard_floor|worn_floor|coil",
     [d("scrap_metal", 1, 2), d("rusty_screws", 1, 1, 0.3)]),
    (r"concrete|garage|cinder|corridor_floor|stairs|pillar|floor|ceiling|wall|base|legend|column|jersey|"
     r"utility|sludge|puddle|dusty",
     [d("concrete_rubble", 1, 2)]),
    (r"ice_drift|icicles|justice|tom_sign|trader|first_light|clinic_sign|emergency|exit|meg_|first", []),
]


# What Gemini's salvage bench used to give for these blocks (backrooms_recipes, removed with the blocks): breaking one now
# gives the same, so nothing that only came from salvaging is lost and the totals stay as they were.
SALVAGE = {
    "wallpaper": [d("damp_paper_scrap", 2, 2), d("plaster_dust", 1, 1), d("rotten_wood_strip", 1, 1)],
    "pale_wallpaper": [d("damp_paper_scrap", 2, 2), d("plaster_dust", 1, 1)],
    "wallpaper_baseboard": [d("rotten_wood_strip", 2, 2), d("rusty_nail", 2, 2)],
    "rough_wallpaper": [d("concrete_rubble", 2, 2), d("plaster_dust", 1, 1), d("rusty_nail", 1, 1)],
    "red_wallpaper": [d("red_room_shard", 2, 2), d("cursed_fiber", 1, 1)],
    "carpet": [d("damp_carpet_fiber", 3, 3)],
    "thick_carpet": [d("damp_carpet_fiber", 3, 3), d("murky_water_vial", 1, 1)],
    "ceiling_tile": [d("plaster_dust", 2, 2), d("mineral_wool", 1, 1), d("thin_wire", 1, 1)],
    "fluorescent_light": [d("glass_tube_shard", 2, 2), d("copper_wire", 2, 2), d("phosphor_powder", 1, 1), d("ballast_coil", 1, 1)],
    "red_fluorescent_light": [d("red_room_shard", 1, 1), d("ballast_coil", 1, 1), d("glass_tube_shard", 2, 2)],
    "garage_floor": [d("concrete_rubble", 3, 3), d("rebar_fragment", 1, 1)],
    "garage_pillar": [d("rebar_fragment", 3, 3), d("concrete_rubble", 2, 2), d("alloy", 1, 1)],
    "old_brick": [d("cracked_brick", 3, 3), d("plaster_dust", 1, 1)],
    "padded_wall": [d("foam_padding", 3, 3), d("synthetic_fabric", 2, 2)],
    "garage_light": [d("glass_tube_shard", 2, 2), d("copper_wire", 2, 2), d("scrap_metal", 1, 1), d("phosphor_powder", 1, 1)],
    "ceiling_pipe": [d("iron_pipe", 2, 2), d("pipe_valve", 1, 1), d("rusty_screws", 2, 2)],
    "old_computer": [d("old_circuit_board", 1, 1), d("capacitor", 2, 2), d("plastic_casing", 2, 2), d("microchip", 1, 1)],
    "booth_wall": [d("sheet_metal", 2, 2), d("alloy", 1, 1), d("plastic_casing", 1, 1)],
    "generator": [d("electric_motor", 1, 1), d("high_voltage_coil", 2, 2), d("steel_gear", 2, 2), d("alloy", 2, 2)],
    "fuel_drum": [d("sheet_metal", 2, 2), d("crude_fuel_can", 2, 2)],
    "floodlight": [d("optical_lens", 1, 1), d("copper_wire", 2, 2), d("ballast_coil", 1, 1), d("alloy", 1, 1)],
    "abandoned_car": [d("tire", 2, 2), d("auto_safety_glass", 1, 1), d("battery_cell", 1, 1), d("sheet_metal", 3, 3)],
    "abandoned_van": [d("tire", 2, 2), d("auto_safety_glass", 2, 2), d("battery_cell", 1, 1), d("heavy_steel_plate", 2, 2)],
    "rusted_car": [d("tire", 2, 2), d("auto_safety_glass", 1, 1), d("scrap_metal", 4, 4)],
}

def registered(holder):
    text = (JAVA / holder).read_text(encoding="utf-8")
    return re.findall(r'register\w*\(\s*"([a-z0-9_]+)"', text)


def level11():
    """Level 11 registers its blocks from L11.Mat and the props catalogue: (all names, props kept whole)."""
    src = (JAVA / "level11/L11.java").read_text(encoding="utf-8")
    body = src[src.index("public enum Mat {"):src.index("public final Shape shape;")]
    names = ["l11_" + m.lower() for m, shape in re.findall(r"([A-Z_0-9]+)\(Shape\.([A-Z]+)\)", body)
             if shape not in ("AIR", "WATER", "OUTPOST") and m != "BEDROCK"]
    props = DATA / "level11/props.json"
    keep = {n for n in names if n.startswith("l11_bed_")}
    if props.exists():
        for p in json.loads(props.read_text(encoding="utf-8")):
            names.append("l11_" + p["name"])
            if p.get("keep"):
                keep.add("l11_" + p["name"])
    return names, keep


def drops_self(name):
    table = DATA / "loot_table/blocks" / f"{name}.json"
    return table.exists() and re.search(rf'"name"\s*:\s*"noclip_backrooms:{name}"', table.read_text(encoding="utf-8")) is not None


def rule_for(name):
    for pattern, drops in RULES:
        if re.search(pattern, name):
            return pattern, drops
    return None, None


def old_conditions(name):
    """The conditions of the table's first pool (survives_explosion; doors drop from their lower half only), kept."""
    table = json.loads((DATA / "loot_table/blocks" / f"{name}.json").read_text(encoding="utf-8"))
    return [c for c in table.get("pools", [{}])[0].get("conditions", []) if c.get("condition") != "minecraft:random_chance"]


def loot_table(name, drops):
    keep = old_conditions(name)
    pools = []
    for item, lo, hi, chance in drops:
        entry = {"type": "minecraft:item", "name": f"noclip_backrooms:{item}"}
        if hi > 1 or lo != 1:
            entry["functions"] = [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]
        pool = {"rolls": 1, "entries": [entry]}
        conditions = list(keep)
        if chance < 1.0:
            conditions.append({"condition": "minecraft:random_chance", "chance": chance})
        if conditions:
            pool["conditions"] = conditions
        pools.append(pool)
    return {"type": "minecraft:block", "pools": pools, "random_sequence": f"noclip_backrooms:blocks/{name}"}


def main():
    dry = "--dry-run" in sys.argv
    l11_names, l11_keep = level11()
    names = sorted({n for h in HOLDERS for n in registered(h)} | set(l11_names))
    # a block (it has a blockstate; the holders also register a few plain items such as Level 3's rubbings) with an item
    level = [n for n in names if n not in KEEP and n not in l11_keep and (ITEMS / f"{n}.json").exists() and (BLOCKSTATES / f"{n}.json").exists()]
    rewrite, missing = [], []
    for name in level:
        if name in SALVAGE and (DATA / "loot_table/blocks" / f"{name}.json").exists():  # rusted_car cannot be broken
            rewrite.append((name, "salvage", SALVAGE[name]))
            continue
        if not drops_self(name):
            continue
        pattern, drops = rule_for(name)
        if pattern is None:
            missing.append(name)
        else:
            rewrite.append((name, pattern, drops))
    if missing:
        print("no rule for:", " ".join(missing))
        sys.exit(1)
    unknown_keep = sorted(KEEP - set(names))
    if unknown_keep:
        print("KEEP names not registered in a level package:", unknown_keep)
        sys.exit(1)
    print(f"{len(names)} level blocks registered, {len(level)} with an item go in the tag, {len(rewrite)} loot tables rewritten")
    for name, pattern, drops in rewrite:
        print(f"  {name:36s} <- {pattern[:30]:30s} {[x[0] for x in drops]}")
    if dry:
        return
    tag = {"replace": False, "values": [f"noclip_backrooms:{n}" for n in level]}
    (DATA / "tags/item/level_blocks.json").write_text(json.dumps(tag, indent=2) + "\n", encoding="utf-8")
    for name, _, drops in rewrite:
        (DATA / "loot_table/blocks" / f"{name}.json").write_text(json.dumps(loot_table(name, drops), indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
