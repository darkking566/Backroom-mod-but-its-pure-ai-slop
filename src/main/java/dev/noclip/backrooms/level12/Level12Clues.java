package dev.noclip.backrooms.level12;

import com.mojang.math.Transformation;
import dev.noclip.backrooms.core.ExitSigns;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What Level 12 tells the player, all of it in the map (docs/5-樓層/019-Level12-矩陣.md 四.5): the typescript on the
 * desk, pencil by the door, a chalk arrow at the open corner, a backpack half in the floor 60-100 blocks out with a
 * note, a carving over the door in the white and chalk beside it. The writing goes through core.ExitSigns (saved with
 * the chunk, written once); the papers and the backpack are item displays put back whenever someone comes near and
 * they are gone. Everything rewritten, nothing copied.
 */
final class Level12Clues {
	static final String TAG = "noclip_l12_clue";
	static final int PENCIL = 0x5E5E5C, CHALK = 0x2F5A88, INK = 0x343A56, CARVED = 0x6B665E;
	static final int BACKPACK_MIN = 60, BACKPACK_SPAN = 40;
	/** The desk's top, above its block. */
	static final double DESK_TOP = 1.02;

	private Level12Clues() {
	}

	static void register() {
		ExitSigns.level(Level12::is, PENCIL).extra(Level12Clues::planned).register();
	}

	/** Where the backpack lies, 60-100 blocks out in a direction of the seed's. */
	static BlockPos backpack(long seed) {
		double angle = dev.noclip.backrooms.core.PlanNoise.unit(seed, 0, 0, 1220) * Math.PI * 2;
		double d = BACKPACK_MIN + dev.noclip.backrooms.core.PlanNoise.unit(seed, 0, 0, 1221) * BACKPACK_SPAN;
		return new BlockPos((int) Math.round(Math.cos(angle) * d), Level12ChunkGenerator.FLOOR + 1, (int) Math.round(Math.sin(angle) * d));
	}

	/** Every piece of writing in this opening of the level. */
	static List<ExitSigns.Hint> hints(long seed) {
		int y = Level12ChunkGenerator.FLOOR + 1;
		List<ExitSigns.Hint> out = new ArrayList<>();
		// on the room's door wall, inside, beside the door
		out.add(ExitSigns.onWall("l12.pencil", new BlockPos(Level12ChunkGenerator.DOOR_X + 1, y + 1, Level12ChunkGenerator.DOOR_Z), Direction.NORTH, 50)
				.inColor(PENCIL));
		// on the floor at the open corner, pointing out (read from inside the room)
		out.add(ExitSigns.onFloor("l12.chalk_arrow", new BlockPos(2, y, -2), Direction.SOUTH).inColor(CHALK));
		BlockPos pack = backpack(seed);
		Direction home = Level12Plan.toward(pack.getX(), pack.getZ(), 0, 0);
		out.add(ExitSigns.onFloor("l12.backpack_note", pack.relative(home).relative(home.getClockWise()), home).inColor(INK));
		Level12Plan.Door door = Level12Plan.door(seed);
		Direction front = door.facing();
		Vec3 top = new Vec3(door.x() + 0.5 + front.getStepX() * 0.1, y + 2.05, door.z() + 0.5 + front.getStepZ() * 0.1);
		out.add(new ExitSigns.Hint("l12.door_carving", top, front, false, 80, CARVED));
		out.add(ExitSigns.onFloor("l12.door_chalk", new BlockPos(door.x(), y, door.z()).relative(front).relative(front.getClockWise()), front)
				.inColor(CHALK));
		return out;
	}

	private static List<ExitSigns.Hint> planned(ServerLevel level, ChunkPos chunk) {
		long seed = Level12ChunkGenerator.planSeed(level.getChunkSource().randomState());
		return hints(seed).stream().filter(h -> ChunkPos.containing(BlockPos.containing(h.at())).equals(chunk)).toList();
	}

	/** Once a second for each player in the level: the papers on the desk and the backpack, if near and missing. */
	static void keep(ServerPlayer player, ServerLevel level) {
		Vec3 desk = new Vec3(Level12ChunkGenerator.DESK_X + 0.5, Level12ChunkGenerator.FLOOR + 1 + DESK_TOP, Level12ChunkGenerator.DESK_Z + 0.5);
		if (player.position().distanceTo(desk) < 32) {
			put(level, desk, new ItemStack(Items.PAPER), new Quaternionf().rotationX((float) Math.PI / 2).rotateZ(0.3F), 0.55F);
		}
		BlockPos pack = backpack(Level12ChunkGenerator.planSeed(level.getChunkSource().randomState()));
		Vec3 at = new Vec3(pack.getX() + 0.5, pack.getY() + 0.1, pack.getZ() + 0.5);
		if (player.position().distanceTo(at) < 48) {
			// half in the floor, on its side
			put(level, at, new ItemStack(Items.BUNDLE), new Quaternionf().rotationZ(1.2F).rotateY(0.7F), 1.8F);
		}
	}

	private static void put(ServerLevel level, Vec3 at, ItemStack item, Quaternionf turn, float scale) {
		if (!level.isLoaded(BlockPos.containing(at))) return;
		AABB around = new AABB(at, at).inflate(0.6);
		if (!level.getEntitiesOfClass(Display.ItemDisplay.class, around, e -> e.entityTags().contains(TAG)).isEmpty()) return;
		Display.ItemDisplay display = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		CompoundTag tag = new CompoundTag();
		ItemStack.CODEC.encodeStart(level.registryAccess().createSerializationContext(NbtOps.INSTANCE), item).result().ifPresent(e -> tag.put("item", e));
		Transformation.EXTENDED_CODEC.encodeStart(NbtOps.INSTANCE, new Transformation(new Vector3f(), turn, new Vector3f(scale, scale, scale), new Quaternionf()))
				.result().ifPresent(e -> tag.put(Display.TAG_TRANSFORMATION, e));
		display.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
		display.setPos(at.x, at.y, at.z);
		level.addFreshEntity(display);
		display.addTag(TAG);
	}

	static final Component TITLE = Component.translatable("book.noclip_backrooms.l12_typescript.title");

	/** Right-click on the desk: the typescript, unless one is already carried. */
	static void takeTypescript(ServerPlayer player) {
		if (player.getInventory().contains(s -> s.is(Items.WRITTEN_BOOK) && TITLE.equals(s.get(DataComponents.ITEM_NAME)))) return;
		ItemStack book = typescript();
		if (!player.getInventory().add(book)) player.drop(book, false);
		player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.0F);
	}

	static ItemStack typescript() {
		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(TITLE.getString()), "M.E.G.", 0, List.of(
				page(t("page1"), crossed("sit_old", "sit_new"), t("page1b")),
				page(t("page2"), crossed("wait_old", "wait_new"), t("page2b")),
				page(t("page3"))), true));
		book.set(DataComponents.ITEM_NAME, TITLE);
		return book;
	}

	private static MutableComponent t(String key) {
		return Component.translatable("book.noclip_backrooms.l12_typescript." + key);
	}

	/** Typed, struck through, and the ballpoint's word after it. */
	private static MutableComponent crossed(String old, String fresh) {
		return Component.empty().append(t(old).withStyle(ChatFormatting.STRIKETHROUGH)).append(" ")
				.append(t(fresh).withStyle(ChatFormatting.DARK_BLUE, ChatFormatting.ITALIC));
	}

	private static Filterable<Component> page(MutableComponent... parts) {
		MutableComponent page = Component.empty();
		for (MutableComponent part : parts) page.append(part);
		return Filterable.passThrough(page);
	}
}
