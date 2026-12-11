package dev.noclip.backrooms.core.sickness;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.noclip.backrooms.core.economy.Economy;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.trade.ShopRole;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * A doctor who knows the Backrooms' sicknesses (docs/5-樓層/016-Level9-黑暗郊區.md 四.9, B12; Level 9's Ninth Medical
 * Center first): spoken to, they say what you have (the symptoms only the sick feel, so only a doctor can tell) and offer
 * what can be done, paid in Backrooms common currency.
 * <ul>
 *   <li>Hydrolysis bacteria: cured at any stage, dearer once it is in the lungs.</li>
 *   <li>The Mandela virus: cured before the end; at the end (the false recovery) nothing can be done (原文, 2026-12-10).</li>
 *   <li>Canine syndrome: no cure (原文); painkillers put it off half a day.</li>
 * </ul>
 * <p>shortcut: the third stage of hydrolysis costs more instead of a stay in hospital; telling the doctor about the water
 * gets no discount.
 */
public final class Clinic {
	static final double REACH = 8.0;
	static final int HYDROLYSIS_PRICE = 3, HYDROLYSIS_LATE_PRICE = 8, MANDELA_PRICE = 5, PAINKILLER_PRICE = 2;

	private Clinic() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(
				Commands.literal("clinic").then(Commands.literal("treat").then(Commands.argument("disease", StringArgumentType.word())
						.executes(ctx -> treat(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "disease")) ? 1 : 0)))));
	}

	/** The price of treating a disease at a stage, or -1 when nothing can be done. */
	static int price(String disease, int stage) {
		return switch (disease) {
			case Diseases.HYDROLYSIS -> stage >= 3 ? HYDROLYSIS_LATE_PRICE : HYDROLYSIS_PRICE;
			case Diseases.MANDELA -> stage >= 2 ? -1 : MANDELA_PRICE;
			case Diseases.CANINE -> PAINKILLER_PRICE;
			default -> -1;
		};
	}

	/** What the doctor says when spoken to: the diagnosis, each sickness with what can be done as a button. */
	public static void offer(ServerPlayer player) {
		var cases = Sickness.cases(player);
		if (cases.isEmpty()) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.clinic.healthy").withStyle(ChatFormatting.GRAY));
			return;
		}
		for (var e : cases.entrySet()) {
			String id = e.getKey();
			int stage = e.getValue().stage(), price = price(id, stage);
			Component line = Component.translatable("message.noclip_backrooms.clinic.found", Component.translatable("sickness.noclip_backrooms." + id),
					Component.translatable("sickness.noclip_backrooms." + id + ".stage_" + stage)).withStyle(ChatFormatting.GRAY);
			if (price < 0) {
				player.sendSystemMessage(line.copy().append(" ").append(Component.translatable("message.noclip_backrooms.clinic.too_late")
						.withStyle(ChatFormatting.DARK_RED)));
				continue;
			}
			String command = "/clinic treat " + id;
			String button = id.equals(Diseases.CANINE) ? "message.noclip_backrooms.clinic.painkiller" : "message.noclip_backrooms.clinic.treat";
			player.sendSystemMessage(line.copy().append(" ").append(Component.translatable(button, price).withStyle(style -> style
					.withColor(ChatFormatting.GREEN).withClickEvent(new ClickEvent.RunCommand(command))
					.withHoverEvent(new HoverEvent.ShowText(Component.literal(command))))));
		}
	}

	public static boolean treat(ServerPlayer player, String disease) {
		boolean near = !player.level().getEntitiesOfClass(Person.class, player.getBoundingBox().inflate(REACH),
				p -> p.entityTags().contains(ShopRole.L9_CLINIC.tag())).isEmpty();
		int stage = Sickness.stage(player, disease), price = stage < 0 ? -1 : price(disease, stage);
		String refusal = !near ? "message.noclip_backrooms.clinic.no_doctor" : stage < 0 ? "message.noclip_backrooms.clinic.not_sick"
				: price < 0 ? "message.noclip_backrooms.clinic.too_late"
				: Economy.coins(player.getInventory()) < price ? "message.noclip_backrooms.clinic.no_coins" : null;
		if (refusal != null) {
			player.sendSystemMessage(Component.translatable(refusal).withStyle(ChatFormatting.RED));
			return false;
		}
		Economy.takeCoins(player.getInventory(), price);
		if (disease.equals(Diseases.CANINE)) Sickness.delay(player, disease, Sickness.DAY / 2);
		else Sickness.cure(player, disease);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.7F, 1.2F);
		player.sendSystemMessage(Component.translatable(disease.equals(Diseases.CANINE) ? "message.noclip_backrooms.clinic.eased"
				: "message.noclip_backrooms.clinic.cured", Component.translatable("sickness.noclip_backrooms." + disease)).withStyle(ChatFormatting.GREEN));
		return true;
	}
}
