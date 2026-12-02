package dev.noclip.backrooms.org.meg;

import dev.noclip.backrooms.org.meg.InstituteLayout.Cell;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.headquarters.ZonePlan;
import dev.noclip.backrooms.level0p1.ZenithBlocks;
import dev.noclip.backrooms.props.BackroomsProps;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/**
 * M.E.G.'s headquarters (docs/1-遊戲玩法/組織與總部維度.md): the institute (InstituteLayout) with its forecourt and avenue
 * (MegForecourt) in the middle of a patch of ordinary country (MegGrounds) walled round, at the middle of M.E.G.'s zone
 * of the headquarters dimension. The building, the forecourt and the wall are M.E.G.'s; the rest of the grounds is free
 * to build on. Trees, flowers, ore and animals come from the biome, as in the Overworld; none grow by the building.
 */
final class MegZone implements ZonePlan {
	/** Around the building the biome's trees and flowers are left out. */
	private static final int CLEAR = 10;

	static BlockState blockAt(long seed, int x, int y, int z) {
		if (MegGrounds.beyond(x, z)) return AIR;
		MegForecourt.Part part = MegForecourt.part(x, y, z);
		if (part == MegForecourt.Part.LETTER) {
			return MegBlocks.FACADE_LETTER.defaultBlockState().setValue(InstituteBlocks.Letter.BITS, MegForecourt.letterBits(x, y));
		}
		if (part != MegForecourt.Part.NONE) return campus(part);
		if (MegGrounds.wall(x, z)) return wall(x, y, z);
		Cell cell = InstituteLayout.cell(x, y, z);
		if (cell.kind() != InstituteLayout.Kind.NONE) return building(cell, x, y, z);
		int h = MegGrounds.height(seed, x, z);
		if (y == 0) return Blocks.BEDROCK.defaultBlockState();
		boolean shore = h <= MegGrounds.WATER + 1;
		if (y < h - 3) return Blocks.STONE.defaultBlockState();
		if (y < h) return shore ? Blocks.SAND.defaultBlockState() : Blocks.DIRT.defaultBlockState();
		if (y == h) {
			if (h <= MegGrounds.WATER - 1) return h % 2 == 0 ? Blocks.CLAY.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
			return shore ? Blocks.SAND.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
		}
		if (y <= MegGrounds.WATER) return Blocks.WATER.defaultBlockState();
		if (y == h + 2) {
			BlockState sign = sign(x, z);
			if (sign != null) return sign;
		}
		return AIR;
	}

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	/** The quarantine wall: concrete with a hazard band at head height, a live fence on top, floodlights now and then. */
	private static BlockState wall(int x, int y, int z) {
		if (y == 0) return Blocks.BEDROCK.defaultBlockState();
		if (y <= MegGrounds.WALL_TOP) {
			return y == MegGrounds.GROUND + 4 || y == MegGrounds.GROUND + 24
					? MegBlocks.QUARANTINE_BAND.defaultBlockState() : MegBlocks.QUARANTINE_WALL.defaultBlockState();
		}
		if (y <= MegGrounds.WALL_TOP + 2) {
			if (y == MegGrounds.WALL_TOP + 1 && MegGrounds.hash(x, z, 19) == 0) return MegBlocks.QUARANTINE_FLOODLIGHT.defaultBlockState();
			return MegBlocks.ELECTRIC_FENCE.defaultBlockState();
		}
		return AIR;
	}

	/** Now and then a warning sign on the inside of the wall, looking into the grounds. */
	private static BlockState sign(int x, int z) {
		double r = MegGrounds.radius(x, z);
		if (r < MegGrounds.WALL_IN - 1 || MegGrounds.hash(x, z, 9) != 0) return null;
		Direction facing = Math.abs(x) > Math.abs(z) ? (x > 0 ? Direction.WEST : Direction.EAST) : (z > 0 ? Direction.NORTH : Direction.SOUTH);
		Direction back = facing.getOpposite();
		if (!MegGrounds.wall(x + back.getStepX(), z + back.getStepZ())) return null;
		return MegBlocks.WARNING_SIGN.defaultBlockState().setValue(InstituteBlocks.Facing.FACING, facing);
	}

	/** What the grounds' parts are made of. */
	private static BlockState campus(MegForecourt.Part part) {
		return switch (part) {
			case NONE, AIR -> AIR;
			case ASPHALT -> MegBlocks.CAMPUS_ASPHALT.defaultBlockState();
			case LINE -> MegBlocks.CAMPUS_LINE.defaultBlockState();
			case SIDEWALK -> MegBlocks.CAMPUS_SIDEWALK.defaultBlockState();
			case PRECAST -> MegBlocks.PRECAST_PANEL.defaultBlockState();
			case RIBBON -> MegBlocks.RIBBON_WINDOW.defaultBlockState();
			case STEEL -> MegBlocks.STEEL_FRAME.defaultBlockState();
			case SIGN -> MegBlocks.FACADE_SIGN.defaultBlockState();
			case BAND -> MegBlocks.QUARANTINE_BAND.defaultBlockState();
			case CONCRETE -> MegBlocks.QUARANTINE_WALL.defaultBlockState();
			case WATER -> Blocks.WATER.defaultBlockState();
			case LIGHT -> MegBlocks.INSTITUTE_LIGHT.defaultBlockState();
			case SODIUM -> MegBlocks.SODIUM_LAMP.defaultBlockState();
			case FLOODLIGHT -> MegBlocks.QUARANTINE_FLOODLIGHT.defaultBlockState();
			case RED_LIGHT -> MegBlocks.EMERGENCY_LIGHT.defaultBlockState();
			case BARS -> Blocks.IRON_BARS.defaultBlockState();
			case POLE -> MegBlocks.STEEL_POLE.defaultBlockState();
			case FLAG -> flag(false, false);
			case FLAG_HOIST -> flag(false, true);
			case FLAG_STRIPE -> flag(true, false);
			case FLAG_STRIPE_HOIST -> flag(true, true);
			// Its quarters depend on where it is: the caller sets them.
			case LETTER -> MegBlocks.FACADE_LETTER.defaultBlockState();
		};
	}

	private static BlockState flag(boolean stripe, boolean hoist) {
		return MegBlocks.MEG_FLAG.defaultBlockState().setValue(InstituteBlocks.Flag.STRIPE, stripe).setValue(InstituteBlocks.Flag.HOIST, hoist);
	}

	/** Level 0's own blocks, for the piece of it in the specimen chamber (looked up by name: they are Level 0's). */
	private static final class Level0 {
		static final BlockState CARPET = block("carpet"), WALLPAPER = block("wallpaper"), CEILING = block("ceiling_tile"),
				LIGHT = block("fluorescent_light");

		private static BlockState block(String name) {
			return BuiltInRegistries.BLOCK.getValue(BackroomsMod.id(name)).defaultBlockState();
		}
	}

	/** A railing joins the railings and walls beside it. */
	private static BlockState rail(int x, int y, int z) {
		BlockState state = Blocks.IRON_BARS.defaultBlockState();
		for (Direction side : Direction.Plane.HORIZONTAL) {
			InstituteLayout.Kind next = InstituteLayout.cell(x + side.getStepX(), y, z + side.getStepZ()).kind();
			boolean joins = switch (next) {
				case RAIL, WALL, PILLAR, WAINSCOT, ARMOURY_WAINSCOT, LAB_WAINSCOT, QUARTERS_WAINSCOT, MINT_WALL, MINT_WAINSCOT, GLASS, OBSERVATION -> true;
				default -> false;
			};
			state = state.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(side), joins);
		}
		return state;
	}

	private static BlockState building(Cell cell, int x, int y, int z) {
		Direction facing = Direction.from2DDataValue(cell.facing());
		return switch (cell.kind()) {
			case NONE, AIR -> AIR;
			case SOLID, ROOF -> MegBlocks.INSTITUTE_CONCRETE.defaultBlockState();
			case WALL, PILLAR -> MegBlocks.INSTITUTE_WALL.defaultBlockState();
			case WAINSCOT -> MegBlocks.INSTITUTE_WAINSCOT.defaultBlockState();
			case MINT_WALL -> MegBlocks.MINT_WALL.defaultBlockState();
			case MINT_WAINSCOT -> MegBlocks.MINT_WAINSCOT.defaultBlockState();
			case ARMOURY_FLOOR -> MegBlocks.ARMOURY_FLOOR.defaultBlockState();
			case ARMOURY_WAINSCOT -> MegBlocks.ARMOURY_WAINSCOT.defaultBlockState();
			case LAB_FLOOR -> MegBlocks.LAB_FLOOR.defaultBlockState();
			case LAB_WAINSCOT -> MegBlocks.LAB_WAINSCOT.defaultBlockState();
			case QUARTERS_FLOOR -> MegBlocks.QUARTERS_FLOOR.defaultBlockState();
			case QUARTERS_WAINSCOT -> MegBlocks.QUARTERS_WAINSCOT.defaultBlockState();
			case MEDICAL_FLOOR -> MegBlocks.MEDICAL_FLOOR.defaultBlockState();
			case PIPES -> MegBlocks.PIPES.defaultBlockState();
			case PLATE -> MegBlocks.WALL_PLATE.defaultBlockState().setValue(InstituteBlocks.Facing.FACING, facing)
					.setValue(InstituteBlocks.WallPlate.KIND, cell.code() - '0');
			case GLASS -> Blocks.GLASS.defaultBlockState();
			case OBSERVATION -> MegBlocks.OBSERVATION_WINDOW.defaultBlockState();
			case LOBBY_FLOOR -> MegBlocks.LOBBY_TERRAZZO.defaultBlockState();
			case RAIL -> rail(x, y, z);
			case PRECAST -> MegBlocks.PRECAST_PANEL.defaultBlockState();
			case RIBBON -> MegBlocks.RIBBON_WINDOW.defaultBlockState();
			case STEEL -> MegBlocks.STEEL_FRAME.defaultBlockState();
			case SIGN -> MegBlocks.FACADE_SIGN.defaultBlockState();
			case CONTAINMENT -> MegBlocks.CONTAINMENT_GLASS.defaultBlockState();
			case BAND -> MegBlocks.QUARANTINE_BAND.defaultBlockState();
			case LEVEL0_CARPET -> Level0.CARPET;
			case LEVEL0_WALL -> Level0.WALLPAPER;
			case LEVEL0_CEILING -> Level0.CEILING;
			case LEVEL0_LIGHT -> Level0.LIGHT;
			case BARS -> Blocks.IRON_BARS.defaultBlockState();
			case COIL -> ZenithBlocks.BRIDGE_COIL.defaultBlockState();
			case ASPHALT -> MegBlocks.CAMPUS_ASPHALT.defaultBlockState();
			case PAINT -> MegBlocks.INSTITUTE_WALL.defaultBlockState();
			case PROP -> {
				InstituteFurnishing.Place place = InstituteFurnishing.places().get(cell.requires());
				yield InstituteProps.block(place.type().id()).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing);
			}
			case PROP_PART -> BackroomsProps.PROP_PART.defaultBlockState();
			case FLOOR -> MegBlocks.INSTITUTE_FLOOR.defaultBlockState();
			case WORK_FLOOR -> MegBlocks.INSTITUTE_WORK_FLOOR.defaultBlockState();
			case CEILING -> MegBlocks.INSTITUTE_CEILING.defaultBlockState();
			case LIGHT -> MegBlocks.INSTITUTE_LIGHT.defaultBlockState();
			case EMERGENCY_LIGHT -> MegBlocks.EMERGENCY_LIGHT.defaultBlockState();
			case DOOR -> MegBlocks.BLAST_DOOR.defaultBlockState()
					.setValue(BlastDoorBlock.HALF, cell.upper() ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER)
					.setValue(BlastDoorBlock.AXIS, cell.facing() == 0 ? Direction.Axis.X : Direction.Axis.Z)
					.setValue(BlastDoorBlock.REQUIRES, cell.requires());
			case DOOR_LAMP -> MegBlocks.DOOR_LAMP.defaultBlockState().setValue(DoorLampBlock.REQUIRES, cell.requires());
			case STAIR -> Blocks.POLISHED_ANDESITE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing);
			case LADDER -> Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
			case COUNTER -> MegBlocks.INSTITUTE_COUNTER.defaultBlockState();
			case LOCKER -> MegBlocks.MEG_LOCKER.defaultBlockState().setValue(InstituteBlocks.Facing.FACING, facing);
			case WEAPON_LOCKER -> MegBlocks.WEAPON_LOCKER.defaultBlockState().setValue(InstituteBlocks.Facing.FACING, facing);
			case BED_HEAD, BED_FOOT -> Blocks.BED.white().defaultBlockState().setValue(BedBlock.FACING, facing)
					.setValue(BedBlock.PART, cell.kind() == InstituteLayout.Kind.BED_HEAD ? BedPart.HEAD : BedPart.FOOT);
			case STATION -> station(cell.code(), facing);
			case PAD -> MegBlocks.TRANSPORT_PAD.defaultBlockState();
			case SHELF -> Blocks.BOOKSHELF.defaultBlockState();
		};
	}

	private static BlockState station(char code, Direction facing) {
		Block block = switch (code) {
			case 'K' -> BackroomsProps.SALVAGE_BENCH;
			case 'V' -> BackroomsProps.WORKSHOP_BENCH;
			case 'A' -> BackroomsProps.ALMOND_DISTILLER;
			case 'R' -> BackroomsProps.ANOMALY_ALTAR;
			case 'X' -> BackroomsProps.SCRAP_RECYCLER;
			case 'N' -> BackroomsProps.SPIDERWEB_CRAFTING_TABLE;
			case 'Y' -> BackroomsProps.ANOMALY_DISTILLERY_BARREL;
			case 'U' -> BackroomsProps.ANOMALY_RESEARCH_TERMINAL;
			case 'Z' -> BackroomsProps.CRYSTAL_REPLICATOR;
			default -> Blocks.CRAFTING_TABLE;
		};
		BlockState state = block.defaultBlockState();
		return state.hasProperty(HorizontalDirectionalBlock.FACING) ? state.setValue(HorizontalDirectionalBlock.FACING, facing) : state;
	}

	/** The highest block that may be anything but air in a column. */
	private static int columnTop(int x, int z) {
		int top = Math.max(MegGrounds.WALL_TOP + 2, MegForecourt.top(x, z));
		return InstituteLayout.inside(x, z) ? Math.max(top, InstituteLayout.TOP) : top;
	}

	@Override
	public int radius() {
		return MegGrounds.WALL_OUT + 1;
	}

	@Override
	public BlockState block(long seed, int x, int y, int z) {
		return blockAt(seed, x, y, z);
	}

	@Override
	public int top(int x, int z) {
		return columnTop(x, z);
	}

	@Override
	public int baseHeight(long seed, int x, int z, boolean withWater) {
		if (MegGrounds.beyond(x, z)) return 0;
		if (MegGrounds.wall(x, z)) return MegGrounds.WALL_TOP + 3;
		if (InstituteLayout.inside(x, z)) return InstituteLayout.ROOF + 1;
		for (int y = MegForecourt.top(x, z); y > MegGrounds.GROUND; y--) {
			if (MegForecourt.structure(x, y, z)) return y + 1;
		}
		int h = MegGrounds.height(seed, x, z);
		return (withWater ? Math.max(h, MegGrounds.WATER) : h) + 1;
	}

	@Override
	public Vec3 arrival() {
		return Institute.arrival();
	}

	@Override
	public float arrivalYaw() {
		return 180;
	}

	@Override
	public boolean fixed(int x, int y, int z) {
		return Institute.protectedBlock(x, y, z) || MegGrounds.wall(x, z) || MegGrounds.beyond(x, z);
	}

	@Override
	public boolean answersClicks(Block block) {
		return !Institute.plain(block);
	}

	@Override
	public boolean decorate(int x0, int z0, int x1, int z1) {
		boolean nearBuilding = x1 >= InstituteLayout.MIN_X - CLEAR && x0 <= InstituteLayout.MAX_X + CLEAR
				&& z1 >= InstituteLayout.MIN_Z - CLEAR && z0 <= InstituteLayout.MAX_Z + CLEAR || MegForecourt.busy(x0, z0, x1, z1);
		return !nearBuilding && MegGrounds.grounds(x0, z0) && MegGrounds.grounds(x1, z1) && MegGrounds.grounds(x0, z1) && MegGrounds.grounds(x1, z0);
	}

	@Override
	public boolean animals(int x, int z) {
		return MegGrounds.grounds(x, z);
	}

	/**
	 * M.E.G.'s part of the codex (Levels 0 to 20): on the north wall of the receiving room, which everyone faces on
	 * arriving, west of its door: nine frames across and three rows up, from eye height to under the ceiling.
	 */
	@Override
	public CodexWall codexWall() {
		return new CodexWall(-39, InstituteLayout.FLOOR + 2, 14, Direction.SOUTH, Direction.EAST, 9, 3);
	}

	/** The memorial stands in the receiving room too, west of where people arrive. */
	@Override
	public net.minecraft.core.BlockPos memorial() {
		return new net.minecraft.core.BlockPos(-38, InstituteLayout.FLOOR + 1, 24);
	}
}
