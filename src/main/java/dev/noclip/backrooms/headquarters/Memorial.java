package dev.noclip.backrooms.headquarters;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.floors.Floors;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/**
 * The memorial in M.E.G.'s headquarters (the user, 2026-12-01): everyone who has been in the Backrooms in this world,
 * how many floors down they have been at the deepest, and what killed them last. Kept in the world's save, so the
 * names stay when the players are gone.
 */
public final class Memorial {
	/** One name on the memorial. */
	public record Entry(UUID player, String name, int deepest, Optional<Component> death, int deaths) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("player").forGetter(Entry::player),
				Codec.STRING.fieldOf("name").forGetter(Entry::name),
				Codec.INT.optionalFieldOf("deepest", 0).forGetter(Entry::deepest),
				ComponentSerialization.CODEC.optionalFieldOf("death").forGetter(Entry::death),
				Codec.INT.optionalFieldOf("deaths", 0).forGetter(Entry::deaths)).apply(i, Entry::new));
	}

	private Memorial() {
	}

	static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer player) died(player, player.getCombatTracker().getDeathMessage());
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> remember(handler.player));
	}

	/** Brings a player's line up to date (their name, their deepest floor); someone never in the Backrooms is left off. */
	public static void remember(ServerPlayer player) {
		int deepest = Floors.of(player).best();
		Data data = Data.get(player.level().getServer());
		Entry old = data.entries.get(player.getUUID());
		if (old == null && deepest <= 0) return;
		Entry now = old == null ? new Entry(player.getUUID(), player.getGameProfile().name(), deepest, Optional.empty(), 0)
				: new Entry(old.player(), player.getGameProfile().name(), Math.max(old.deepest(), deepest), old.death(), old.deaths());
		data.entries.put(player.getUUID(), now);
		data.setDirty();
	}

	/** A player died: their line remembers how. */
	public static void died(ServerPlayer player, Component how) {
		remember(player);
		Data data = Data.get(player.level().getServer());
		Entry old = data.entries.get(player.getUUID());
		if (old == null) return;
		data.entries.put(player.getUUID(), new Entry(old.player(), old.name(), old.deepest(), Optional.of(how), old.deaths() + 1));
		data.setDirty();
	}

	/** Everyone on the memorial, the deepest first. */
	public static List<Entry> entries(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) remember(player);
		List<Entry> out = new ArrayList<>(Data.get(server).entries.values());
		out.sort(Comparator.comparingInt(Entry::deepest).reversed().thenComparing(Entry::name));
		return out;
	}

	public static @Nullable Entry of(MinecraftServer server, UUID player) {
		return Data.get(server).entries.get(player);
	}

	/** Reads the memorial to someone standing at it. */
	static void read(ServerPlayer reader) {
		List<Entry> all = entries(reader.level().getServer());
		reader.sendSystemMessage(Component.translatable("message.noclip_backrooms.memorial.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		if (all.isEmpty()) {
			reader.sendSystemMessage(Component.translatable("message.noclip_backrooms.memorial.empty").withStyle(ChatFormatting.GRAY));
			return;
		}
		for (Entry e : all) {
			Component line = Component.translatable("message.noclip_backrooms.memorial.line", e.name(), e.deepest()).withStyle(ChatFormatting.WHITE);
			if (e.death().isPresent()) {
				line = line.copy().append(Component.translatable("message.noclip_backrooms.memorial.death", e.death().get()).withStyle(ChatFormatting.GRAY));
			}
			reader.sendSystemMessage(line);
		}
	}

	static final class Data extends SavedData {
		static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
				Entry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(d -> List.copyOf(d.entries.values()))).apply(i, Data::new));
		static final SavedDataType<Data> TYPE = new SavedDataType<>(BackroomsMod.id("memorial"), Data::new, CODEC,
				DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
		final Map<UUID, Entry> entries = new HashMap<>();

		Data() {
		}

		Data(List<Entry> list) {
			for (Entry e : list) entries.put(e.player(), e);
		}

		static Data get(MinecraftServer server) {
			return server.overworld().getDataStorage().computeIfAbsent(TYPE);
		}
	}
}
