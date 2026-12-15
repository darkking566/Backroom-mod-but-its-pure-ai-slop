package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.Cold;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;

/**
 * Level 8 cave survival gear and story items (Phase 1 custom 64px textures & caving suit equipment layer):
 * the orange caving suit Hammotz's tailor sews, hot soup from its kitchen, the bonfire community's kazoo,
 * and the portable pocket heater carried by cave explorers.
 */
public final class Level8Items {
	private static final ResourceKey<CreativeModeTab> GEAR_TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Level8.id("tools_props_and_gear"));
	private static final ResourceKey<EquipmentAsset> SUIT_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, Level8.id("l8_caving_suit"));
	/** Cold a bowl of soup takes away. */
	static final double SOUP_WARMTH = 40.0;
	private static final String HEATER_ACTIVE = "active";

	private static final ArmorMaterial SUIT_MATERIAL = new ArmorMaterial(12, defense(), 10, SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F,
			ItemTags.REPAIRS_LEATHER_ARMOR, SUIT_ASSET);

	public static final Item CAVING_SUIT = register("l8_caving_suit", new Item.Properties().humanoidArmor(SUIT_MATERIAL, ArmorType.CHESTPLATE), Item::new);
	public static final Item HOT_SOUP = register("l8_hot_soup", new Item.Properties().stacksTo(1)
			.food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.6F).build()).usingConvertsTo(Items.BOWL), SoupItem::new);
	/** The kazoo Kara wishes for (B14's story). */
	public static final Item KAZOO = register("l8_kazoo", new Item.Properties().stacksTo(1), Item::new);
	/** Portable pocket heater (Phase 1): found on neat corpses or bought at Hammotz; toggle with right-click. */
	public static final Item POCKET_HEATER = register("l8_pocket_heater", new Item.Properties().stacksTo(1).durability(300), PocketHeaterItem::new);

	private Level8Items() {
	}

	public static void register() {
		CreativeModeTabEvents.modifyOutputEvent(GEAR_TAB).register(output -> {
			output.accept(CAVING_SUIT);
			output.accept(HOT_SOUP);
			output.accept(KAZOO);
			output.accept(POCKET_HEATER);
		});
	}

	public static boolean wearingSuit(Player player) {
		return player.getItemBySlot(EquipmentSlot.CHEST).is(CAVING_SUIT);
	}

	public static boolean isHeaterActive(ItemStack stack) {
		if (!stack.is(POCKET_HEATER) || stack.getDamageValue() >= stack.getMaxDamage()) return false;
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data != null && data.copyTag().getBooleanOr(HEATER_ACTIVE, false);
	}

	private static void setHeaterActive(ItemStack stack, boolean active) {
		CustomData existing = stack.get(DataComponents.CUSTOM_DATA);
		CompoundTag tag = existing != null ? existing.copyTag() : new CompoundTag();
		tag.putBoolean(HEATER_ACTIVE, active);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
	}

	/** Ticks any active pocket heater in the player's inventory once per second; returns true while warming. */
	static boolean tickHeater(ServerPlayer player) {
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (!isHeaterActive(stack)) continue;
			if (!player.isCreative()) {
				int next = stack.getDamageValue() + 1;
				stack.setDamageValue(next);
				if (next >= stack.getMaxDamage()) {
					setHeaterActive(stack, false);
					player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_pocket_heater.empty"));
				}
			}
			return true;
		}
		return false;
	}

	private static Map<ArmorType, Integer> defense() {
		Map<ArmorType, Integer> map = new EnumMap<>(ArmorType.class);
		for (ArmorType type : ArmorType.values()) map.put(type, 0);
		map.put(ArmorType.CHESTPLATE, 2);
		return map;
	}

	private static Item register(String name, Item.Properties properties, Function<Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Level8.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	/** Hot soup: food, and the cold leaves you when the bowl is empty. */
	private static final class SoupItem extends Item {
		SoupItem(Properties properties) {
			super(properties);
		}

		@Override
		public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
			if (!level.isClientSide() && entity instanceof Player player) Cold.set(player, Math.max(0.0, Cold.get(player) - SOUP_WARMTH));
			return super.finishUsingItem(stack, level, entity);
		}
	}

	/** Pocket heater: toggle active warmth in inventory. */
	private static final class PocketHeaterItem extends Item {
		PocketHeaterItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (player instanceof ServerPlayer sp) {
				if (stack.getDamageValue() >= stack.getMaxDamage()) {
					setHeaterActive(stack, false);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_pocket_heater.empty"));
					return InteractionResult.SUCCESS;
				}
				boolean next = !isHeaterActive(stack);
				setHeaterActive(stack, next);
				level.playSound(null, player.blockPosition(), SoundEvents.FLINTANDSTEEL_USE, SoundSource.PLAYERS, 0.5F, next ? 1.3F : 0.8F);
				sp.sendOverlayMessage(Component.translatable(next ? "message.noclip_backrooms.l8_pocket_heater.on" : "message.noclip_backrooms.l8_pocket_heater.off"));
			}
			return InteractionResult.SUCCESS;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
			boolean exhausted = stack.getDamageValue() >= stack.getMaxDamage();
			String key = exhausted ? "tooltip.noclip_backrooms.l8_pocket_heater.empty"
					: isHeaterActive(stack) ? "tooltip.noclip_backrooms.l8_pocket_heater.on" : "tooltip.noclip_backrooms.l8_pocket_heater.off";
			tooltip.accept(Component.translatable(key).withStyle(exhausted ? ChatFormatting.DARK_GRAY : isHeaterActive(stack) ? ChatFormatting.GOLD : ChatFormatting.GRAY));
		}
	}
}
