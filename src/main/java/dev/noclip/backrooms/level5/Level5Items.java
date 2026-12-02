package dev.noclip.backrooms.level5;

import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;

/**
 * Phase 2 items introduced with Level 5 ("Terror Hotel"):
 * room keys, brass elevator tokens, hand bell, ear plugs, smelling salts,
 * asbestos boiler heat gloves, mahjong tiles, and monogrammed silverware.
 */
public final class Level5Items {
	public static final Item HOTEL_ROOM_KEY = register("hotel_room_key",
			new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), Item::new);
	public static final Item HOTEL_MASTER_KEY = register("hotel_master_key",
			new Item.Properties().durability(3).rarity(Rarity.RARE), Item::new);
	public static final Item HOTEL_BRASS_TOKEN = register("hotel_brass_token",
			new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), Item::new);
	public static final Item HOTEL_HAND_BELL = register("hotel_hand_bell",
			new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), HandBellItem::new);
	public static final Item HOTEL_EAR_PLUGS = register("hotel_ear_plugs",
			new Item.Properties().stacksTo(8), EarPlugsItem::new);
	public static final Item HOTEL_SMELLING_SALTS = register("hotel_smelling_salts",
			new Item.Properties().stacksTo(8).rarity(Rarity.UNCOMMON), SmellingSaltsItem::new);
	public static final Item BOILER_HEAT_GLOVES = register("boiler_heat_gloves",
			new Item.Properties().durability(120).rarity(Rarity.UNCOMMON), Item::new);
	public static final Item BEVERLY_MAHJONG_TILE = register("beverly_mahjong_tile",
			new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), Item::new);
	public static final Item HOTEL_SILVERWARE = register("hotel_silverware",
			new Item.Properties().stacksTo(16).rarity(Rarity.COMMON), Item::new);

	private Level5Items() {
	}

	static void register() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
			output.accept(HOTEL_ROOM_KEY);
			output.accept(HOTEL_MASTER_KEY);
			output.accept(HOTEL_BRASS_TOKEN);
			output.accept(HOTEL_HAND_BELL);
			output.accept(HOTEL_EAR_PLUGS);
			output.accept(HOTEL_SMELLING_SALTS);
			output.accept(BOILER_HEAT_GLOVES);
			output.accept(BEVERLY_MAHJONG_TILE);
			output.accept(HOTEL_SILVERWARE);
		});
	}

	static boolean hasHeatGloves(Player player) {
		return player.getMainHandItem().is(BOILER_HEAT_GLOVES) || player.getOffhandItem().is(BOILER_HEAT_GLOVES);
	}

	private static Item register(String name, Item.Properties properties, Function<Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Level5.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	private static final class HandBellItem extends Item {
		HandBellItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				level.playSound(null, player.blockPosition(), Level5Sounds.SERVICE_BELL, SoundSource.PLAYERS, 0.95F, 0.95F);
				if (!Level5.is(level)) {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.bell_no_door"));
					return InteractionResult.SUCCESS;
				}
				sp.getCooldowns().addCooldown(stack, 20 * 60);
				int alerted = 0;
				if (!sp.isCreative() && !sp.isSpectator()) {
					for (var mob : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
							sp.getBoundingBox().inflate(24), m -> m.isAlive() && m instanceof net.minecraft.world.entity.monster.Enemy)) {
						mob.setTarget(sp);
						alerted++;
					}
				}
				if (Level5RoomDoorBlock.unlockNearest(sl, player.blockPosition(), 18)) {
					sp.sendOverlayMessage(Component.translatable(alerted > 0
							? "message.noclip_backrooms.level5.bell_unlocked_alert"
							: "message.noclip_backrooms.level5.bell_unlocked"));
				} else {
					sp.sendOverlayMessage(Component.translatable(alerted > 0
							? "message.noclip_backrooms.level5.bell_no_door_alert"
							: "message.noclip_backrooms.level5.bell_no_door"));
				}
			}
			return InteractionResult.SUCCESS;
		}
	}

	private static final class EarPlugsItem extends Item {
		EarPlugsItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (player instanceof ServerPlayer sp) {
				if (!sp.isCreative()) stack.shrink(1);
				level.playSound(null, player.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.7F, 1.1F);
				sp.removeEffect(MobEffects.DARKNESS);
				sp.removeEffect(MobEffects.NAUSEA);
				Level5Events.grantEarPlugsCalm(sp, 20 * 30);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.ear_plugs_used"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	private static final class SmellingSaltsItem extends Item {
		SmellingSaltsItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (player instanceof ServerPlayer sp) {
				if (!sp.isCreative()) stack.shrink(1);
				level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.55F, 1.55F);
				sp.removeEffect(MobEffects.DARKNESS);
				sp.removeEffect(MobEffects.BLINDNESS);
				sp.removeEffect(MobEffects.NAUSEA);
				sp.removeEffect(MobEffects.WEAKNESS);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.smelling_salts_used"));
			}
			return InteractionResult.SUCCESS;
		}
	}
}
