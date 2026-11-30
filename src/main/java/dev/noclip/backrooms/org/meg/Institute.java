package dev.noclip.backrooms.org.meg;

import dev.noclip.backrooms.core.Home;
import dev.noclip.backrooms.headquarters.Headquarters;
import dev.noclip.backrooms.core.guild.Guilds;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Activity;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.trade.ShopRole;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The M.E.G. institute as it runs, M.E.G.'s headquarters in the headquarters dimension (docs/1-遊戲玩法/組織與總部維度.md):
 * its blast doors all stand open (M.E.G. is on the players' side now; the quotas that opened them one by one are gone),
 * it keeps its people at their counters, and its transport pads are where people set out from (Departure). Receiving
 * people, keeping its building whole and keeping everyone inside the wall are the headquarters' (Headquarters, MegZone).
 */
public final class Institute {
	static final String TAG = "noclip_backrooms_institute";
	/** Who stands where, and which way they look (yaw: 0 south, 90 west, 180 north, -90 east). */
	private static final List<Post> POSTS = List.of(
			new Post('k', ShopRole.MASTER, 0), new Post('y', ShopRole.BUYER, -90), new Post('u', ShopRole.SUPPLIER, 90),
			new Post('n', ShopRole.MEDIC, 180), new Post('q', ShopRole.QUARTERMASTER, 0));
	private static final AABB BUILDING = new AABB(InstituteLayout.MIN_X, InstituteLayout.BOTTOM, InstituteLayout.MIN_Z,
			InstituteLayout.MAX_X + 1, InstituteLayout.TOP + 1, InstituteLayout.MAX_Z + 1);

	private record Post(char spot, ShopRole role, float yaw) {
	}

	private Institute() {
	}

	static void register() {
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
			if (!Headquarters.is(level)) return;
			ChunkPos pos = chunk.getPos();
			MinecraftServer server = level.getServer();
			if (pos.getMaxBlockX() < InstituteLayout.MIN_X || pos.getMinBlockX() > InstituteLayout.MAX_X
					|| pos.getMaxBlockZ() < InstituteLayout.MIN_Z || pos.getMinBlockZ() > InstituteLayout.MAX_Z) return;
			server.schedule(new TickTask(server.getTickCount(), () -> syncDoors(level)));
			server.schedule(new TickTask(server.getTickCount(), () -> linkParts(level, pos)));
		});
		// Someone touched by the Backrooms does not stay in the Overworld (older worlds, from before the institute).
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.player;
			if (player.level().dimension() != Level.OVERWORLD || !Home.entered(player)
					|| dev.noclip.backrooms.core.ending.Endings.isFree(player)
					|| player.isCreative() || player.isSpectator()) return;
			server.schedule(new TickTask(server.getTickCount(), () -> {
				if (player.hasDisconnected() || player.level().dimension() != Level.OVERWORLD) return;
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.institute.taken").withStyle(ChatFormatting.DARK_AQUA));
				receive(player);
			}));
		});
		ServerTickEvents.END_SERVER_TICK.register(Institute::tick);
	}

	/**
	 * The generator lays the objects' blocks; here each part block of a multi-block object learns which block draws it
	 * (and breaks with it), for the parts in a chunk that has just loaded.
	 */
	private static void linkParts(ServerLevel level, ChunkPos chunk) {
		for (InstituteFurnishing.Place place : InstituteFurnishing.places()) {
			if (!place.type().multi()) continue;
			int floorY = InstituteLayout.floorY(place.floor()) + 1;
			BlockPos master = new BlockPos(place.x(), floorY, place.z());
			for (int[] cell : InstituteFurnishing.cells(place)) {
				if (cell[0] >> 4 != chunk.x() || cell[2] >> 4 != chunk.z()) continue;
				BlockPos at = new BlockPos(cell[0], floorY + cell[1], cell[2]);
				if (at.equals(master) || !level.isLoaded(at)) continue;
				if (level.getBlockEntity(at) instanceof dev.noclip.backrooms.props.PropBlockEntity part && part.masterPos().equals(at)) {
					part.setMasterPos(master);
				}
			}
		}
	}

	/** The building and the grounds' works (towers, mast, roads, the gate): M.E.G.'s, not to be broken or built on. */
	static boolean protectedBlock(int x, int y, int z) {
		return InstituteLayout.building(x, y, z) || MegForecourt.structure(x, y, z);
	}

	/** The institute's walls, floors and fittings, which answer no click. */
	static boolean plain(Block block) {
		return MegBlocks.ALL.contains(block) && block != MegBlocks.MEG_LOCKER && block != MegBlocks.TRANSPORT_PAD
				&& block != MegBlocks.BLAST_DOOR
				|| block == net.minecraft.world.level.block.Blocks.GLASS || block == net.minecraft.world.level.block.Blocks.BOOKSHELF
				|| block == net.minecraft.world.level.block.Blocks.IRON_BARS;
	}

	static ServerLevel level(MinecraftServer server) {
		return Headquarters.level(server);
	}

	/** Where people arrive: on the lobby's floor, facing the commander's desk. */
	public static Vec3 arrival() {
		InstituteLayout.Spot a = InstituteLayout.spot('a');
		return new Vec3(a.x() + 0.5, InstituteLayout.FLOOR + 1, a.z() + 0.5);
	}

	/** Someone got out: M.E.G. takes them in, to the lobby. */
	public static void receive(ServerPlayer player) {
		Headquarters.send(player, "meg");
	}

	/** Opens the blast doors and turns their lamps green (they stood shut until the team met its quotas, before 2026-12-01). */
	public static void syncDoors(ServerLevel level) {
		for (InstituteLayout.Door door : InstituteLayout.doors()) {
			boolean open = true;
			Direction.Axis axis = door.alongX() ? Direction.Axis.X : Direction.Axis.Z;
			for (int part = 0; part < 2; part++) {
				BlockPos pos = new BlockPos(door.x(), door.y() + part, door.z());
				if (!level.isLoaded(pos)) continue;
				BlockState want = MegBlocks.BLAST_DOOR.defaultBlockState()
						.setValue(BlastDoorBlock.HALF, part == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
						.setValue(BlastDoorBlock.AXIS, axis).setValue(BlastDoorBlock.OPEN, open).setValue(BlastDoorBlock.REQUIRES, door.requires());
				if (level.getBlockState(pos) != want) level.setBlock(pos, want, Block.UPDATE_ALL);
			}
			BlockPos lamp = new BlockPos(door.x(), door.y() + 2, door.z());
			if (level.isLoaded(lamp)) {
				BlockState want = MegBlocks.DOOR_LAMP.defaultBlockState().setValue(DoorLampBlock.REQUIRES, door.requires())
						.setValue(DoorLampBlock.UNLOCKED, open);
				if (level.getBlockState(lamp) != want) level.setBlock(lamp, want, Block.UPDATE_ALL);
			}
		}
	}

	private static void tick(MinecraftServer server) {
		ServerLevel level = level(server);
		if (level == null) return;
		if (server.getTickCount() % 40 == 0) {
			staff(level);
			liaison(level);
			workers(level);
		}
	}

	/** Puts anyone missing back at their post, once their part of the building and its entities are loaded. */
	static void staff(ServerLevel level) {
		for (Post post : POSTS) {
			InstituteLayout.Spot spot = InstituteLayout.spot(post.spot());
			BlockPos at = new BlockPos(spot.x(), InstituteLayout.FLOOR + 1, spot.z());
			if (!level.isLoaded(at) || !level.areEntitiesLoaded(ChunkPos.pack(at))) continue;
			String tag = post.role().tag();
			if (!level.getEntitiesOfClass(Person.class, BUILDING, p -> p.entityTags().contains(tag) && p.entityTags().contains(TAG)).isEmpty()) continue;
			Person person = People.type(post.role().look()).create(level, EntitySpawnReason.STRUCTURE);
			if (person == null) continue;
			person.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, post.yaw(), 0);
			person.setYHeadRot(post.yaw());
			person.yBodyRot = post.yaw();
			person.setNoAi(true);
			person.setInvulnerable(true);
			person.setPersistenceRequired();
			person.addTag(tag);
			person.addTag(Guilds.MEMBER_TAG);
			person.addTag(TAG);
			person.setCustomName(post.role().title());
			person.setCustomNameVisible(true);
			level.addFreshEntity(person);
		}
	}

	/**
	 * M.E.G.'s own person in the lobby, a few steps from where people arrive: talking to them opens the organisation's
	 * screen (core.org: joining, the board of jobs, the shop, intel).
	 */
	static void liaison(ServerLevel level) {
		BlockPos at = liaisonSpot();
		if (at == null || !level.isLoaded(at) || !level.areEntitiesLoaded(ChunkPos.pack(at))) return;
		if (!level.getEntities((net.minecraft.world.entity.Entity) null, new AABB(at).inflate(6),
				e -> "meg".equals(dev.noclip.backrooms.core.org.Orgs.orgOf(e))).isEmpty()) return;
		dev.noclip.backrooms.core.org.Orgs.spawnPerson(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 90, "meg");
	}

	/** The first open floor three to five steps east or west of the arrival, with headroom; null if none. */
	static BlockPos liaisonSpot() {
		Vec3 a = arrival();
		int ax = (int) Math.floor(a.x), az = (int) Math.floor(a.z), y = InstituteLayout.FLOOR + 1;
		for (int d = 3; d <= 5; d++) {
			for (int side : new int[] {1, -1}) {
				int x = ax + side * d;
				if (InstituteLayout.cell(x, y, az).kind() == InstituteLayout.Kind.AIR
						&& InstituteLayout.cell(x, y + 1, az).kind() == InstituteLayout.Kind.AIR
						&& InstituteLayout.cell(x, y - 1, az).kind() != InstituteLayout.Kind.AIR) return new BlockPos(x, y, az);
			}
		}
		return null;
	}

	/** The same for the people at work in the wings; what they are doing is not saved, so it is started again. */
	private static void workers(ServerLevel level) {
		for (int i = 0; i < InstituteLayout.WORKERS.size(); i++) {
			InstituteLayout.Worker w = InstituteLayout.WORKERS.get(i);
			BlockPos at = new BlockPos(w.x(), InstituteLayout.floorY(w.floor()) + 1, w.z());
			if (!level.isLoaded(at) || !level.areEntitiesLoaded(ChunkPos.pack(at))) continue;
			String tag = TAG + "_worker_" + i;
			Activity activity = Activity.valueOf(w.activity());
			List<? extends Person> there = level.getEntitiesOfClass(Person.class, BUILDING, p -> p.entityTags().contains(tag));
			if (!there.isEmpty()) {
				if (there.getFirst().activity() != activity) there.getFirst().startActivity(activity);
				continue;
			}
			Person person = People.type(w.look()).create(level, EntitySpawnReason.STRUCTURE);
			if (person == null) continue;
			person.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, w.yaw(), 0);
			person.setYHeadRot(w.yaw());
			person.yBodyRot = w.yaw();
			person.setNoAi(true);
			person.setInvulnerable(true);
			person.setPersistenceRequired();
			person.addTag(tag);
			person.addTag(TAG);
			level.addFreshEntity(person);
			person.startActivity(activity);
		}
	}

	/** Whether the player stands on or right beside one of the institute's transport pads (B1 or 1F lobby). */
	public static boolean onPad(Player player) {
		if (!Headquarters.is(player.level())) return false;
		for (InstituteLayout.Spot pad : InstituteLayout.pads()) {
			if (Math.abs(player.getX() - (pad.x() + 0.5)) < 2.5 && Math.abs(player.getZ() - (pad.z() + 0.5)) < 2.5
					&& Math.abs(player.getY() - (InstituteLayout.B1_FLOOR + 1)) < 2) return true;
		}
		for (InstituteLayout.Spot pad : InstituteLayout.lobbyPads()) {
			if (Math.abs(player.getX() - (pad.x() + 0.5)) < 2.5 && Math.abs(player.getZ() - (pad.z() + 0.5)) < 2.5
					&& Math.abs(player.getY() - (InstituteLayout.FLOOR + 1)) < 2) return true;
		}
		return false;
	}

	/** Whether an entity of the institute (as opposed to the same role somewhere in the Backrooms). */
	public static boolean ofInstitute(net.minecraft.world.entity.Entity entity) {
		return Headquarters.is(entity.level()) && entity.entityTags().contains(TAG);
	}

	static boolean isFrontrooms(Level level) {
		return Headquarters.is(level);
	}
}
