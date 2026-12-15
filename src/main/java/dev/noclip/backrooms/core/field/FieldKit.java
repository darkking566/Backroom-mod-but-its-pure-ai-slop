package dev.noclip.backrooms.core.field;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.Home;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.trip.Anomalies;
import dev.noclip.backrooms.monsters.lumen.LumenOfDarkness;
import dev.noclip.backrooms.monsters.predatorydoor.PredatoryDoor;
import dev.noclip.backrooms.monsters.skinstealer.SkinStealer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;

/**
 * The investigator's field kit (docs/1-遊戲玩法/README.md, "後室進階玩法與創新機制"):
 * <ul>
 * <li>for marking the way: chalk (arrows, crosses, "EXIT" on floors and walls; click a mark again to change it), glow
 * sticks, and the red guide line, laid behind you while the spool is in hand and switched on;</li>
 * <li>for holding out: barricade planks that whatever wants through has to batter for a few seconds, tripwire alarms
 * that tell everyone near which way something came through, battery lamps that steady the mind for three minutes;</li>
 * <li>for M.E.G.'s quota: the camera, the camcorder (core.field.Tapes) and the mapping beacon (core.field.Evidence).</li>
 * </ul>
 * All of it is for getting through the moment, not for settling in.
 */
public final class FieldKit {
	public static final Block CHALK_MARK = block("chalk_mark", Properties.of().mapColor(MapColor.SNOW).instabreak().noCollision().noOcclusion()
			.sound(SoundType.CALCITE).noLootTable().replaceable().pushReaction(PushReaction.DESTROY), FieldBlocks.ChalkMark::new);
	public static final Block GLOW_STICK_BLOCK = block("glow_stick", Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).instabreak().noCollision()
			.noOcclusion().lightLevel(s -> 9).sound(SoundType.CANDLE).noLootTable().pushReaction(PushReaction.DESTROY), FieldBlocks.GlowStick::new);
	public static final Block RED_LINE = block("red_line", Properties.of().mapColor(MapColor.COLOR_RED).instabreak().noCollision().noOcclusion()
			.lightLevel(s -> 7).sound(SoundType.WOOL).noLootTable().replaceable().pushReaction(PushReaction.DESTROY), FieldBlocks.RedLine::new);
	public static final Block BARRICADE = block("barricade", Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 3.0F).noOcclusion()
			.sound(SoundType.WOOD), FieldBlocks.Barricade::new);
	public static final Block TRIPWIRE_BLOCK = block("tripwire_alarm", Properties.of().mapColor(MapColor.METAL).instabreak().noCollision()
			.noOcclusion().sound(SoundType.CHAIN), FieldBlocks.Tripwire::new);
	public static final Block LAMP_BLOCK = block("emergency_lamp", Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.5F).noOcclusion()
			.sound(SoundType.LANTERN).lightLevel(s -> s.getValue(FieldBlocks.Lamp.LIT) ? 14 : 0), FieldBlocks.Lamp::new);
	public static final Block BEACON_BLOCK = block("mapping_beacon", Properties.of().mapColor(MapColor.COLOR_CYAN).strength(1.0F).noOcclusion()
			.sound(SoundType.METAL).lightLevel(s -> 7), FieldBlocks.Beacon::new);

	public static final Item CAMERA = item("meg_camera", p -> new Evidence.Camera(p.stacksTo(1).durability(24)));
	public static final Item PHOTO = item("evidence_photo", p -> new Photos.Photo(p.stacksTo(1)));
	public static final Item ALBUM = item("photo_album", p -> new Photos.Album(p.stacksTo(1)));
	public static final Item CAMCORDER = item("meg_camcorder", p -> new Tapes.Camcorder(p.stacksTo(1).durability(8)));
	public static final Item RECORDING = item("recorded_tape", p -> new Tapes.Recorded(p.stacksTo(1)));
	public static final Item TAPE = item("topology_tape", p -> new Evidence.Tape(p.stacksTo(1)));
	public static final Item BEACON = item("mapping_beacon", p -> new Evidence.BeaconItem(BEACON_BLOCK, p.stacksTo(1).useBlockDescriptionPrefix()));
	public static final Item CHALK = item("chalk", p -> new Chalk(p.durability(64)));
	public static final Item GLOW_STICK = item("glow_stick", p -> new BlockItem(GLOW_STICK_BLOCK, p.stacksTo(16)));
	public static final Item GUIDE_LINE = item("guide_line", p -> new GuideLine(p.durability(256)));
	public static final Item BARRICADE_PLANKS = item("barricade_planks", p -> new BlockItem(BARRICADE, p.stacksTo(16)));
	public static final Item TRIPWIRE_ALARM = item("tripwire_alarm", p -> new BlockItem(TRIPWIRE_BLOCK, p.stacksTo(8).useBlockDescriptionPrefix()));
	public static final Item EMERGENCY_LAMP = item("emergency_lamp", p -> new BlockItem(LAMP_BLOCK, p.stacksTo(8).useBlockDescriptionPrefix()));
	public static final Item BIO_SCANNER = item("bio_scanner", p -> new BioScanner(p.stacksTo(1).durability(32)));

	/** How long a barricade holds against something battering it, in seconds. */
	static final int BARRICADE_HITS = 5;
	private static final Map<GlobalPos, Integer> BATTERED = new HashMap<>();
	private static final Map<GlobalPos, Integer> TRIPPED = new HashMap<>();
	private static final Map<GlobalPos, Integer> LAMPS = new HashMap<>();
	private static final Set<UUID> LAYING = new HashSet<>();

	private FieldKit() {
	}

	public static void register() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
			for (Item item : new Item[] {CAMERA, CAMCORDER, ALBUM, BEACON, BIO_SCANNER, CHALK, GLOW_STICK, GUIDE_LINE, BARRICADE_PLANKS, TRIPWIRE_ALARM, EMERGENCY_LAMP}) {
				output.accept(item);
			}
		});
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			BATTERED.clear();
			TRIPPED.clear();
			LAMPS.clear();
			LAYING.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(FieldKit::tick);
		Evidence.register();
		Photos.register();
		Tapes.register();
		Drift.register();
	}

	private static Block block(String name, Properties properties, Function<Properties, Block> factory) {
		return Blocks.register(ResourceKey.create(Registries.BLOCK, BackroomsMod.id(name)), factory, properties);
	}

	private static Item item(String name, Function<Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BackroomsMod.id(name));
		Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
		if (item instanceof BlockItem blockItem) blockItem.registerBlocks(Item.BY_BLOCK, item);
		return item;
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 == 0) bash(server);
		if (server.getTickCount() % 4 == 0) lay(server);
	}

	/** Something hostile up against a barricade, after someone: a blow a second, and it gives after a few. */
	private static void bash(MinecraftServer server) {
		Set<GlobalPos> hit = new HashSet<>();
		for (ServerLevel level : server.getAllLevels()) {
			for (ServerPlayer player : level.players()) {
				for (Monster monster : level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(32), m -> m.getTarget() != null)) {
					BlockPos.betweenClosedStream(monster.getBoundingBox().inflate(1.0)).forEach(pos -> {
						if (level.getBlockState(pos).is(BARRICADE)) hit.add(GlobalPos.of(level.dimension(), pos.immutable()));
					});
				}
			}
		}
		for (Iterator<GlobalPos> it = BATTERED.keySet().iterator(); it.hasNext(); ) if (!hit.contains(it.next())) it.remove();
		for (GlobalPos at : hit) {
			ServerLevel level = server.getLevel(at.dimension());
			if (level == null) continue;
			int blows = BATTERED.merge(at, 1, Integer::sum);
			level.playSound(null, at.pos(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 1.0F, 0.8F + blows * 0.05F);
			level.destroyBlockProgress(at.pos().hashCode(), at.pos(), Math.min(9, blows * 10 / BARRICADE_HITS));
			if (blows >= BARRICADE_HITS) {
				BATTERED.remove(at);
				level.destroyBlock(at.pos(), false);
				level.playSound(null, at.pos(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 1.0F, 1.0F);
			}
		}
	}

	/** The tripwire rattles; once every few seconds at most. */
	static void trip(ServerLevel level, BlockPos pos, Entity entity) {
		GlobalPos at = GlobalPos.of(level.dimension(), pos.immutable());
		int now = level.getServer().getTickCount();
		Integer last = TRIPPED.get(at);
		if (last != null && now - last < 60 && now >= last) return;
		TRIPPED.put(at, now);
		FieldBlocks.warn(level, pos, entity);
		if (entity instanceof Mob mob && mob.getTarget() == null) {
			// It heard the cans too: for a moment it does not know where to go.
			mob.getNavigation().stop();
		}
	}

	/** How long a battery lamp has been burning (counted in the lamp's own ticks, a step at a time). */
	static int lampAge(ServerLevel level, BlockPos pos, int step) {
		return LAMPS.merge(GlobalPos.of(level.dimension(), pos.immutable()), step, Integer::sum);
	}

	/** Lays the guide line under whoever holds a spool that is switched on. */
	private static void lay(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!LAYING.contains(player.getUUID())) continue;
			InteractionHand hand = player.getMainHandItem().is(GUIDE_LINE) ? InteractionHand.MAIN_HAND
					: player.getOffhandItem().is(GUIDE_LINE) ? InteractionHand.OFF_HAND : null;
			if (hand == null || !player.onGround()) continue;
			ServerLevel level = (ServerLevel) player.level();
			BlockPos feet = player.blockPosition();
			if (!level.getBlockState(feet).isAir() || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) continue;
			level.setBlockAndUpdate(feet, FieldBlocks.RedLine.connectedState(level, feet));
			ItemStack spool = player.getItemInHand(hand);
			if (!player.isCreative()) spool.hurtAndBreak(1, player, hand);
		}
	}

	static boolean laying(Player player) {
		return LAYING.contains(player.getUUID());
	}

	/** Chalk: a mark where you click (floor or wall), its arrow the way you look; on a mark, the next symbol. */
	static final class Chalk extends Item {
		Chalk(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult useOn(UseOnContext context) {
			Level level = context.getLevel();
			BlockPos clicked = context.getClickedPos();
			BlockState there = level.getBlockState(clicked);
			if (there.is(CHALK_MARK)) {
				if (!level.isClientSide()) {
					var next = FieldBlocks.ChalkMark.Symbol.values()[(there.getValue(FieldBlocks.ChalkMark.SYMBOL).ordinal() + 1) % 3];
					level.setBlockAndUpdate(clicked, there.setValue(FieldBlocks.ChalkMark.SYMBOL, next));
				}
				return InteractionResult.SUCCESS;
			}
			Direction side = context.getClickedFace();
			if (side == Direction.DOWN) return InteractionResult.PASS;
			BlockPos at = clicked.relative(side);
			if (!level.getBlockState(at).canBeReplaced()) return InteractionResult.FAIL;
			BlockState mark = side == Direction.UP
					? CHALK_MARK.defaultBlockState().setValue(FieldBlocks.ChalkMark.FACE, FieldBlocks.ChalkMark.Face.FLOOR)
							.setValue(FieldBlocks.ChalkMark.FACING, context.getHorizontalDirection())
					: CHALK_MARK.defaultBlockState().setValue(FieldBlocks.ChalkMark.FACE, FieldBlocks.ChalkMark.Face.WALL)
							.setValue(FieldBlocks.ChalkMark.FACING, side);
			if (!level.isClientSide()) {
				level.setBlockAndUpdate(at, mark);
				level.playSound(null, at, SoundEvents.CALCITE_HIT, SoundSource.PLAYERS, 0.6F, 1.6F);
				Player player = context.getPlayer();
				if (player != null && !player.isCreative()) context.getItemInHand().hurtAndBreak(1, player, context.getHand());
				Drift.marked((ServerLevel) level, at);
			}
			return InteractionResult.SUCCESS;
		}
	}

	/** The guide-line spool: use it to start or stop laying the line behind you. */
	static final class GuideLine extends Item {
		GuideLine(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!level.isClientSide()) {
				boolean on = LAYING.add(player.getUUID()) || !LAYING.remove(player.getUUID());
				if (player instanceof ServerPlayer serverPlayer) {
					serverPlayer.sendOverlayMessage(Component.translatable(on ? "message.noclip_backrooms.field.line_on" : "message.noclip_backrooms.field.line_off")
							.withStyle(ChatFormatting.RED));
				}
			}
			return InteractionResult.SUCCESS;
		}
	}

	/** Bio-Anomaly Scanner: detects and forcibly exposes disguised mimic crates, human-figure mimics, and hidden Skin-Stealers. */
	static final class BioScanner extends Item {
		private static final int RANGE = 18;

		BioScanner(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;
			if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;

			int found = 0;
			AABB box = player.getBoundingBox().inflate(RANGE);

			// 1. Expose disguised human-figure Skin-Stealers
			List<Person> figures = server.getEntitiesOfClass(Person.class, box,
					p -> p.isAlive() && p.entityTags().contains(Anomalies.MIMIC_FIGURE_TAG));
			for (Person figure : figures) {
				Anomalies.revealMimicFigure(server, figure, sp, true);
				found++;
			}

			// 2. Expose disguised Skin-Stealers already in the world
			List<SkinStealer> stealers = server.getEntitiesOfClass(SkinStealer.class, box,
					s -> s.isAlive() && s.mode() == SkinStealer.STATE_DISGUISED);
			for (SkinStealer stealer : stealers) {
				stealer.beginReveal();
				stealer.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0));
				stealer.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2));
				stealer.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1));
				server.sendParticles(ParticleTypes.ELECTRIC_SPARK, stealer.getX(), stealer.getY() + 1.0, stealer.getZ(), 18, 0.4, 0.7, 0.4, 0.08);
				found++;
			}

			// 2b. Reveal light-absorbing Lumen of Darkness lurking nearby
			List<LumenOfDarkness> lumens = server.getEntitiesOfClass(LumenOfDarkness.class, box,
					LumenOfDarkness::isAlive);
			for (LumenOfDarkness lumen : lumens) {
				lumen.revealByScanner(200);
				server.sendParticles(ParticleTypes.ELECTRIC_SPARK, lumen.getX(), lumen.getY() + 1.1, lumen.getZ(), 18, 0.4, 0.7, 0.4, 0.08);
				found++;
			}

			// 2c. Expose disguised Predatory Doors before approaching thresholds
			List<PredatoryDoor> doors = server.getEntitiesOfClass(PredatoryDoor.class, box,
					PredatoryDoor::isAlive);
			for (PredatoryDoor door : doors) {
				door.revealByScanner();
				server.sendParticles(ParticleTypes.ELECTRIC_SPARK, door.getX(), door.getY() + 1.0, door.getZ(), 16, 0.4, 0.7, 0.4, 0.08);
				found++;
			}

			// 3. Expose mimic crates before opening them
			if (Anomalies.current(server.getServer()) == Anomalies.Affix.MIMICS) {
				BlockPos origin = player.blockPosition();
				for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-RANGE, -4, -RANGE), origin.offset(RANGE, 4, RANGE))) {
					if (!server.isLoaded(pos)) continue;
					if (Anomalies.isMimicCrate(server, pos)) {
						Anomalies.revealMimicCrate(server, sp, pos.immutable(), true);
						found++;
					}
				}
			}

			// Visual & audio pulse feedback
			server.sendParticles(found > 0 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.HAPPY_VILLAGER,
					player.getX(), player.getY() + 1.1, player.getZ(), 22, 1.5, 0.5, 1.5, 0.05);
			server.playSound(null, player.getX(), player.getY(), player.getZ(),
					found > 0 ? SoundEvents.NOTE_BLOCK_BELL.value() : SoundEvents.AMETHYST_BLOCK_CHIME,
					SoundSource.PLAYERS, 0.9F, found > 0 ? 0.65F : 1.5F);
			if (found > 0) {
				sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.field.scanner_found", found).withStyle(ChatFormatting.AQUA));
			} else {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.field.scanner_clear").withStyle(ChatFormatting.GREEN));
			}
			if (!player.isCreative()) stack.hurtAndBreak(1, player, hand);
			player.getCooldowns().addCooldown(stack, 40);
			return InteractionResult.SUCCESS;
		}
	}

	/** Whether this player is in the Backrooms (where the kit is meant for), for messages. */
	static boolean inBackrooms(Player player) {
		return Home.inBackrooms(player.level().dimension());
	}

	/** For tests: whether the tripwire at this spot has gone off. */
	public static boolean tripped(ServerLevel level, BlockPos pos) {
		return TRIPPED.containsKey(GlobalPos.of(level.dimension(), pos));
	}

	/** For tests: whether a barricade at this spot is being battered. */
	public static int blows(ServerLevel level, BlockPos pos) {
		return BATTERED.getOrDefault(GlobalPos.of(level.dimension(), pos), 0);
	}
}
