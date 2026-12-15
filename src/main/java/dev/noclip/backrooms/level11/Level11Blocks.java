package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.level11.L11.Mat;
import dev.noclip.backrooms.props.BigPropBlock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.object.builder.v1.block.type.BlockSetTypeBuilder;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TintedParticleLeavesBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * Level 11's own blocks, one per {@link Mat} (ids {@code l11_<mat>}) and one per prop ({@code l11_<prop>}), and the
 * one way from a plan code to a block state ({@link #state}).
 */
public final class Level11Blocks {
	private static final Map<Mat, Block> BLOCKS = new EnumMap<>(Mat.class);
	private static Block[] props = new Block[0];
	public static Item OUTPOST_RECEIPT;
	public static Item STAMPED_COIN;
	/** Code to state, filled as codes are met (codes are 17 bits). */
	private static final BlockState[] STATES = new BlockState[1 << 17];
	private static final BlockSetType OFFICE = BlockSetTypeBuilder.copyOf(BlockSetType.OAK).register(Level11.id("l11_office"));
	private static final BlockSetType METAL = BlockSetTypeBuilder.copyOf(BlockSetType.COPPER).register(Level11.id("l11_metal"));
	private static final Direction[] FACES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

	private Level11Blocks() {
	}

	/** Mats whose block nobody should break or carry: the city's frame and its fixed machinery. */
	static boolean fixed(Mat m) {
		return switch (m) {
			case BEDROCK, CLIFF, UNRENDERED, ELEVATOR_DOOR, ELEVATOR_PANEL, SHAFT, CORE_WALL -> true;
			default -> false;
		};
	}

	public static void register() {
		if (!BLOCKS.isEmpty()) return;
		for (Mat m : Mat.values()) {
			if (m.shape == L11.Shape.AIR || m.shape == L11.Shape.WATER || m.shape == L11.Shape.OUTPOST || m == Mat.BEDROCK) continue;
			BLOCKS.put(m, make(m));
		}
		List<Level11Props.Prop> all = Level11Props.all();
		props = new Block[all.size()];
		for (Level11Props.Prop p : all) {
			Properties props0 = Properties.of().mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD).noOcclusion();
			if (p.light() > 0) props0 = props0.lightLevel(s -> p.light());
			props[p.index()] = register(p.id(), props0, pr -> new Level11PropBlock(pr, Level11PropBlock.shape(p), p.solid()));
		}
		OUTPOST_RECEIPT = registerItem("l11_outpost_receipt");
		STAMPED_COIN = registerItem("l11_stamped_coin");
	}

	private static Item registerItem(String name) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Level11.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)));
	}

	public static Block block(Mat m) {
		return BLOCKS.get(m);
	}

	public static Block prop(String name) {
		return props[Level11Props.get(name).index()];
	}

	public static String name(Mat m) {
		return "l11_" + m.name().toLowerCase(java.util.Locale.ROOT);
	}

	private static Block make(Mat m) {
		String name = name(m);
		Properties stone = Properties.of().mapColor(MapColor.STONE).strength(1.5F, 6.0F).sound(SoundType.STONE);
		if (fixed(m)) stone = Properties.of().mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).noLootTable().sound(SoundType.STONE);
		return switch (m.shape) {
			case CUBE -> register(name, stone, Block::new);
			case TINTED -> register(name, Properties.of().mapColor(MapColor.WOOL).strength(0.8F).sound(m == Mat.AWNING ? SoundType.WOOL
					: SoundType.STONE), Level11TintedBlock::new);
			case PILLAR -> register(name, Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(m == Mat.COLUMN ? SoundType.STONE : SoundType.WOOD),
					RotatedPillarBlock::new);
			case GLASS -> register(name, Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.6F).sound(SoundType.GLASS).noOcclusion()
					.isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false), TransparentBlock::new);
			case LEAVES -> register(name, Blocks.leavesProperties(SoundType.GRASS).mapColor(m == Mat.LEAVES ? MapColor.PLANT : MapColor.COLOR_BROWN),
					p -> new TintedParticleLeavesBlock(0.01F, p));
			case PLANT -> register(name, Properties.of().mapColor(MapColor.PLANT).noCollision().instabreak().sound(SoundType.GRASS).replaceable()
					.pushReaction(PushReaction.DESTROY).offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ),
					Level11PlantBlock::new);
			case STAIRS -> register(name, stone, p -> new StairBlock(block(Mat.SLAB_CONCRETE).defaultBlockState(), p));
			case DOOR -> register(name, Properties.of().mapColor(MapColor.METAL).strength(3.0F).sound(m == Mat.DOOR_FIRE ? SoundType.METAL : SoundType.WOOD)
					.noOcclusion().pushReaction(PushReaction.DESTROY), p -> new DoorBlock(m == Mat.DOOR_FIRE ? METAL : OFFICE, p));
			case RAIL -> register(name, Properties.of().mapColor(MapColor.METAL).strength(2.0F).sound(SoundType.METAL).noOcclusion(),
					p -> new Level11FacingBlock(p, railShape(m), false));
			case FACING -> m == Mat.LANE_WHITE || m == Mat.LANE_YELLOW || m == Mat.CROSSWALK || m == Mat.ROAD_MARK
					? register(name, stone, p -> new Level11FacingBlock(p, net.minecraft.world.phys.shapes.Shapes.block(), false))
					: m == Mat.ELEVATOR_PANEL
					? registerNoItem(name, Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F).noLootTable().sound(SoundType.METAL)
							.noOcclusion().lightLevel(s -> 3), Level11ElevatorBlock::new)
					: register(name, (fixed(m) ? stone : Properties.of().mapColor(MapColor.METAL).strength(2.0F)).sound(SoundType.METAL).noOcclusion()
							.lightLevel(s -> m == Mat.TRAFFIC_LIGHT || m == Mat.BILLBOARD || m == Mat.BILLBOARD_ALT || m == Mat.BILLBOARD_GLITCH ? 7 : 0),
							p -> new Level11FacingBlock(p, facingShape(m), false));
			case LIGHT -> register(name, Properties.of().mapColor(MapColor.QUARTZ).strength(0.6F).sound(SoundType.GLASS).noOcclusion()
					.lightLevel(s -> m == Mat.NEON ? 11 : m == Mat.LIGHT_PANEL_GLOW ? 0 : 15).emissiveRendering(s -> true),
					m == Mat.LIGHT_PANEL || m == Mat.LIGHT_PANEL_GLOW ? p -> new Level11FacingBlock(p, Block.box(2, 15, 2, 14, 16, 14), true)
							: p -> new Level11FacingBlock(p, Block.box(3, 8, 3, 13, 16, 13), false));
			case EXIT -> registerNoItem(name, Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F).noLootTable().sound(SoundType.METAL)
					.noOcclusion(), p -> new Level11ExitBlock(p, m, exitShape(m)));
			case BED -> register(name, Properties.of().mapColor(MapColor.WOOL).strength(0.8F).sound(m == Mat.BED_HOSPITAL ? SoundType.METAL : SoundType.WOOD)
					.noOcclusion(), p -> new dev.noclip.backrooms.core.LongBedBlock(p, m == Mat.BED_HOSPITAL ? 10 : 9, false));
			case CAR -> register(name, Properties.of().mapColor(MapColor.METAL).strength(4.0F, 6.0F).sound(SoundType.METAL).noOcclusion(),
					p -> new Level11CarBlock(p, m == Mat.CAR_VAN));
			default -> throw new IllegalStateException(m.toString());
		};
	}

	private static net.minecraft.world.phys.shapes.VoxelShape railShape(Mat m) {
		return switch (m) {
			case RAILING, FENCE_METAL -> Block.box(0, 0, 0, 16, 16, 2);
			case SCAFFOLD -> Block.box(0, 0, 0, 16, 16, 16);
			case BOLLARD -> Block.column(5, 0, 12);
			default -> Block.column(4, 0, 16);
		};
	}

	private static net.minecraft.world.phys.shapes.VoxelShape exitShape(Mat m) {
		return switch (m) {
			case EXIT_BUTTON, EXIT_SIGN, EXIT_BUS -> Block.box(4, 0, 5, 12, 16, 11);
			case EXIT_ARCADE -> Block.box(2, 0, 3, 14, 16, 15);
			case EXIT_POSTER -> Block.box(1, 0, 12, 15, 16, 16);
			case EXIT_TIMETABLE -> Block.box(5, 0, 9, 11, 16, 14);
			default -> Block.box(3, 0, 5, 13, 14, 11);
		};
	}

	private static net.minecraft.world.phys.shapes.VoxelShape facingShape(Mat m) {
		return switch (m) {
			case TRAFFIC_LIGHT -> Block.box(4, 0, 4, 12, 16, 12);
			case RAIL_TRACK -> Block.box(0, 0, 0, 16, 2, 16);
			case LADDER -> Block.box(0, 0, 13, 16, 16, 16);
			case BILLBOARD, BILLBOARD_ALT, BILLBOARD_GLITCH, PAINTING_1790 -> Block.box(0, 0, 14, 16, 16, 16);
			default -> Block.box(0, 0, 0, 16, 16, 16);
		};
	}

	/** The block state a plan code stands for. */
	public static BlockState state(int code) {
		int key = code & (STATES.length - 1);
		BlockState s = STATES[key];
		if (s == null) {
			s = resolve(code);
			STATES[key] = s;
		}
		return s;
	}

	private static BlockState resolve(int code) {
		Direction face = FACES[L11.facing(code)];
		if (L11.isProp(code)) {
			return props[L11.kind(code) - L11.PROP_BASE].defaultBlockState().setValue(Level11PropBlock.FACING, face)
					.setValue(Level11TintedBlock.TINT, L11.tint(code));
		}
		Mat m = L11.mat(code);
		if (m == Mat.AIR) return Blocks.AIR.defaultBlockState();
		if (m == Mat.WATER) return Blocks.WATER.defaultBlockState();
		if (m == Mat.BEDROCK) return Blocks.BEDROCK.defaultBlockState();
		if (m == Mat.OUTPOST_DOOR) {
			return dev.noclip.backrooms.headquarters.OutpostDoorBlock.of(Level11Bases.DOOR_ORGS.get(L11.tint(code)), L11.isTop(code),
					face.getAxis() == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z);
		}
		BlockState s = BLOCKS.get(m).defaultBlockState();
		switch (m.shape) {
			case TINTED -> s = s.setValue(Level11TintedBlock.TINT, L11.tint(code));
			case STAIRS -> s = s.setValue(StairBlock.FACING, face).setValue(StairBlock.HALF, L11.isTop(code) ? Half.TOP : Half.BOTTOM);
			case DOOR -> s = s.setValue(DoorBlock.FACING, face).setValue(DoorBlock.HALF, L11.isTop(code) ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER);
			case RAIL, FACING, LIGHT, EXIT -> s = s.setValue(Level11FacingBlock.FACING, face);
			case LEAVES -> s = s.setValue(BlockStateProperties.PERSISTENT, true);
			case BED -> s = s.setValue(dev.noclip.backrooms.core.LongBedBlock.FACING, face)
					.setValue(dev.noclip.backrooms.core.LongBedBlock.PART, L11.isTop(code) ? BedPart.FOOT : BedPart.HEAD);
			case CAR -> s = s.setValue(BigPropBlock.FACING, face).setValue(BigPropBlock.PART, Math.min(11, L11.tint(code)));
			default -> {
			}
		}
		return s;
	}

	static Block registerNoItem(String name, Properties properties, Function<Properties, Block> factory) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Level11.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	static Block register(String name, Properties properties, Function<Properties, Block> factory) {
		Block block = registerNoItem(name, properties, factory);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Level11.id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		return block;
	}
}
