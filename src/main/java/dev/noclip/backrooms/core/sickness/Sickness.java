package dev.noclip.backrooms.core.sickness;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.PlayerTicks;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Illnesses that run a course (docs/5-樓層/016-Level9-黑暗郊區.md 四.9, decision 11; Level 1 and 2's Mandela later):
 * each disease is a list of stages with lengths; a case moves to the next stage when its time is up, and past the last
 * the disease ends the way it says (death for some). Every second each stage's symptoms are applied; symptoms are on
 * the sick player only (invisible effects, sounds only they hear), since the sick look like anyone else (Fandom).
 * Cases are kept with the player; a death clears them with the old body.
 */
public final class Sickness {
	/** Ticks in a game day: the plan's stage lengths are in days. */
	public static final long DAY = 24_000;

	/** What a stage does to the sick player, once a second; {@code inStage} is ticks into it. */
	public interface Symptoms {
		void apply(ServerPlayer player, int stage, long inStage);
	}

	/** A disease: its id, how long each stage lasts (Long.MAX_VALUE = until treated), its symptoms, what its end does. */
	public record Disease(String id, long[] stages, Symptoms symptoms, @Nullable Symptoms end) {
	}

	/** One case: the stage it is in and how long it has been there. */
	public record Case(int stage, long ticks) {
		static final Codec<Case> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("stage").forGetter(Case::stage), Codec.LONG.fieldOf("ticks").forGetter(Case::ticks)).apply(i, Case::new));
	}

	private static final Map<String, Disease> DISEASES = new LinkedHashMap<>();
	private static boolean registered;

	private Sickness() {
	}

	/** The player's cases, apart so the pure rules load in unit tests without Fabric's registries. */
	static final class Data {
		static final AttachmentType<Map<String, Case>> CASES = AttachmentRegistry.create(BackroomsMod.id("sickness"),
				builder -> builder.initializer(HashMap::new).persistent(Codec.unboundedMap(Codec.STRING, Case.CODEC)));

		private Data() {
		}
	}

	/** Starts the course ticking; any level that has diseases calls it (it runs once). */
	public static synchronized void register() {
		if (registered) return;
		registered = true;
		java.util.Objects.requireNonNull(Data.CASES);
		Diseases.register();
		Clinic.register();
		PlayerTicks.register(Sickness::tick);
	}

	public static void define(Disease disease) {
		DISEASES.put(disease.id(), disease);
	}

	public static @Nullable Disease disease(String id) {
		return DISEASES.get(id);
	}

	/**
	 * A case after {@code dt} more ticks: the same stage further on, the next stage, or null once past the last stage
	 * (the disease's end). Pure, for the tests.
	 */
	static @Nullable Case advance(Case c, long[] stages, long dt) {
		long t = c.ticks() + dt;
		int s = c.stage();
		while (s < stages.length && t >= stages[s]) {
			t -= stages[s];
			s++;
		}
		return s >= stages.length ? null : new Case(s, t);
	}

	/** Every disease the player has, by id. */
	public static Map<String, Case> cases(ServerPlayer player) {
		return player.getAttachedOrElse(Data.CASES, Map.of());
	}

	/** The stage of a disease the player has, or -1. */
	public static int stage(ServerPlayer player, String id) {
		Case c = cases(player).get(id);
		return c == null ? -1 : c.stage();
	}

	/** Catches a disease at its first stage, unless they already have it. */
	public static void infect(ServerPlayer player, String id) {
		if (stage(player, id) >= 0 || !DISEASES.containsKey(id)) return;
		set(player, id, new Case(0, 0));
	}

	/** Puts a case at a stage (the medical centre's tests, and the tests). */
	public static void set(ServerPlayer player, String id, @Nullable Case c) {
		Map<String, Case> next = new HashMap<>(cases(player));
		if (c == null) next.remove(id);
		else next.put(id, c);
		player.setAttached(Data.CASES, next);
	}

	public static void cure(ServerPlayer player, String id) {
		if (stage(player, id) >= 0) set(player, id, null);
	}

	/** Holds a case back {@code ticks} in its stage (almond water slows the hound virus, 四.9). */
	public static void delay(ServerPlayer player, String id, long ticks) {
		Case c = cases(player).get(id);
		if (c != null) set(player, id, new Case(c.stage(), Math.max(0, c.ticks() - ticks)));
	}

	private static void tick(ServerPlayer player) {
		if (player.tickCount % 20 != 0 || !player.isAlive()) return;
		if (cases(player).isEmpty()) return;
		Diseases.second(player);
		Map<String, Case> cases = cases(player); // after the drink check, which may have cured one
		for (Map.Entry<String, Case> e : Map.copyOf(cases).entrySet()) {
			Disease d = DISEASES.get(e.getKey());
			if (d == null) continue;
			Case next = player.isCreative() || player.isSpectator() ? e.getValue() : advance(e.getValue(), d.stages(), 20);
			if (next == null) {
				set(player, d.id(), null);
				if (d.end() != null) d.end().apply(player, d.stages().length, 0);
				continue;
			}
			if (!next.equals(e.getValue())) set(player, d.id(), next);
			d.symptoms().apply(player, next.stage(), next.ticks());
		}
	}
}
