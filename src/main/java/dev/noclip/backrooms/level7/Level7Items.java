package dev.noclip.backrooms.level7;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;

/**
 * Level 7 survival gear & lore drops (docs/5-樓層/014-Level7-深海恐懼症（物件與材質）.md §三):
 * thermal pack (immediate cold relief + 90 s warmth buffer), ballast weight (counters ultra-pure water buoyancy),
 * diving helmet (reduces abyss/midnight/twilight pressure by one tier), and the damp Polaroid recovered from wreck debris.
 */
public final class Level7Items {
	private static final ArmorMaterial DIVING_HELMET_MATERIAL = new ArmorMaterial(
			22, helmetDefense(), 12, SoundEvents.ARMOR_EQUIP_IRON, 1.0F, 0.0F,
			ItemTags.REPAIRS_IRON_ARMOR, EquipmentAssets.IRON);

	private static final ResourceKey<CreativeModeTab> GEAR_TAB = ResourceKey.create(
			Registries.CREATIVE_MODE_TAB, Level7.id("tools_props_and_gear"));

	public static final Item THERMAL_PACK = register("l7_thermal_pack",
			new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), ThermalPackItem::new);
	public static final Item BALLAST_WEIGHT = register("l7_ballast_weight",
			new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON),
			p -> new LoreItem(p, "lore.noclip_backrooms.l7_ballast_weight"));
	public static final Item DIVING_HELMET = register("l7_diving_helmet",
			new Item.Properties().humanoidArmor(DIVING_HELMET_MATERIAL, ArmorType.HELMET).rarity(Rarity.RARE),
			p -> new LoreItem(p, "lore.noclip_backrooms.l7_diving_helmet"));
	public static final Item WET_PHOTO = register("l7_wet_photo",
			new Item.Properties().stacksTo(16).rarity(Rarity.COMMON),
			p -> new LoreItem(p, "lore.noclip_backrooms.l7_wet_photo"));

	private Level7Items() {
	}

	public static void register() {
		CreativeModeTabEvents.modifyOutputEvent(GEAR_TAB).register(output -> {
			output.accept(THERMAL_PACK);
			output.accept(BALLAST_WEIGHT);
			output.accept(DIVING_HELMET);
			output.accept(WET_PHOTO);
		});
	}

	public static boolean isHoldingBallast(Player player) {
		return player.getMainHandItem().is(BALLAST_WEIGHT) || player.getOffhandItem().is(BALLAST_WEIGHT);
	}

	public static boolean isWearingDivingHelmet(Player player) {
		return player.getItemBySlot(EquipmentSlot.HEAD).is(DIVING_HELMET);
	}

	private static Map<ArmorType, Integer> helmetDefense() {
		Map<ArmorType, Integer> map = new EnumMap<>(ArmorType.class);
		map.put(ArmorType.HELMET, 3);
		map.put(ArmorType.CHESTPLATE, 0);
		map.put(ArmorType.LEGGINGS, 0);
		map.put(ArmorType.BOOTS, 0);
		map.put(ArmorType.BODY, 0);
		return map;
	}

	private static Item register(String name, Item.Properties properties, Function<Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Level7.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	private static class LoreItem extends Item {
		private final String loreKey;

		LoreItem(Properties properties, String loreKey) {
			super(properties);
			this.loreKey = loreKey;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
				Consumer<Component> adder, TooltipFlag flag) {
			adder.accept(Component.translatable(loreKey).withStyle(ChatFormatting.GRAY));
		}
	}

	private static final class ThermalPackItem extends LoreItem {
		ThermalPackItem(Properties properties) {
			super(properties, "lore.noclip_backrooms.l7_thermal_pack");
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (player instanceof ServerPlayer serverPlayer) {
				Level7Events.applyThermalPack(serverPlayer);
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.7F, 0.9F);
				serverPlayer.sendOverlayMessage(Component.translatable("item.noclip_backrooms.l7_thermal_pack.used"));
				if (!player.isCreative()) stack.shrink(1);
				player.getCooldowns().addCooldown(stack, 20);
			}
			return InteractionResult.SUCCESS;
		}
	}
}
