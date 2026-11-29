package dev.noclip.backrooms.frontrooms;

import dev.noclip.backrooms.core.Home;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.story.Missions;
import dev.noclip.backrooms.core.trade.ShopRole;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;

/**
 * The commander's words when the team brings an assignment home (the user, 2026-11-29): no cutscene; each line shows
 * over his head (a text display that follows him) and in everyone's chat, one after another, then the next assignment
 * is given (core.story.Missions).
 */
public final class Debrief {
	private static final String TAG = "noclip_backrooms_commander_says";
	/** Ticks a line stays up: a base, plus a little for every character so long lines can be read. */
	private static final int BASE_TICKS = 50, PER_CHAR = 2;

	private Debrief() {
	}

	static void register() {
		Missions.setDebrief(Debrief::say);
		// A text left over from a game closed mid-sentence.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity.entityTags().contains(TAG)) entity.discard();
		});
	}

	static void say(MinecraftServer server, List<String> keys, Runnable then) {
		ServerLevel level = server.getLevel(Home.FRONTROOMS);
		line(server, level, keys, 0, null, then);
	}

	private static void line(MinecraftServer server, ServerLevel level, List<String> keys, int i, Display.TextDisplay shown, Runnable then) {
		if (i >= keys.size()) {
			if (shown != null) shown.discard();
			then.run();
			return;
		}
		Component text = Component.translatable(keys.get(i));
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			player.sendSystemMessage(Component.translatable("briefing.noclip_backrooms.speaker").withStyle(ChatFormatting.YELLOW)
					.append(Component.literal("：").withStyle(ChatFormatting.YELLOW))
					.append(text.copy().withStyle(ChatFormatting.WHITE)));
		}
		Person commander = level == null ? null : commander(level);
		Display.TextDisplay display = shown;
		if (commander != null) {
			if (display == null || display.isRemoved()) {
				display = net.minecraft.world.entity.EntityTypes.TEXT_DISPLAY.create(level, EntitySpawnReason.TRIGGERED);
				if (display != null) {
					display.setBillboardConstraints(Display.BillboardConstraints.CENTER);
					display.setPos(commander.getX(), commander.getY() + commander.getBbHeight() + 0.55, commander.getZ());
					level.addFreshEntity(display);
					// Tagged once in the world, or the load-time cleanup above takes it straight away.
					display.addTag(TAG);
				}
			} else {
				display.setPos(commander.getX(), commander.getY() + commander.getBbHeight() + 0.55, commander.getZ());
			}
			if (display != null) display.setText(text);
			level.playSound(null, commander.blockPosition(), SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 0.5F, 0.75F);
		}
		Display.TextDisplay next = display;
		int ticks = BASE_TICKS + PER_CHAR * text.getString().length();
		Later.in(server, ticks, () -> line(server, level, keys, i + 1, next, then));
	}

	/** The commander at his desk in the lobby. */
	private static Person commander(ServerLevel level) {
		InstituteLayout.Spot k = InstituteLayout.spot('k');
		AABB around = new AABB(k.x() - 8, InstituteLayout.FLOOR - 2, k.z() - 8, k.x() + 8, InstituteLayout.FLOOR + 6, k.z() + 8);
		List<Person> found = level.getEntitiesOfClass(Person.class, around, p -> p.isAlive() && p.entityTags().contains(ShopRole.MASTER.tag()));
		return found.isEmpty() ? null : found.getFirst();
	}
}
