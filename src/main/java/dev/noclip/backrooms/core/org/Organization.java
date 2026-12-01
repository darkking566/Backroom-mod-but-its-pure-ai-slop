package dev.noclip.backrooms.core.org;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One organization of the Backrooms (docs/1-遊戲玩法/組織與總部維度.md), read from
 * {@code data/noclip_backrooms/organizations/<id>.json}. Pure data: item and entity ids stay strings so the rules can be
 * tested without the game. Its texts come from the language files:
 * <ul>
 * <li>{@code org.noclip_backrooms.<id>}: the name; {@code .about}: one line under it; {@code .specialty}: what it deals in;</li>
 * <li>{@code org.noclip_backrooms.<id>.intel.<intel id>}: each piece of intel;</li>
 * <li>{@code org.noclip_backrooms.<id>.job.<job id>}: a job's note on the board (optional).</li>
 * </ul>
 *
 * @param id          the file name, also the key of everything about it
 * @param joinable    false for groups the player cannot join (they still trade, or not: see {@code sells})
 * @param enemies     organizations it is hostile to; hostility goes both ways (Orgs makes it so)
 * @param look        the core.people look its people wear
 * @param outposts    the Backrooms levels ("1", "2", ...) where it has an outpost with a door to its headquarters
 * @param license     the specialist license it issues (Licenses.License id), or "" for none
 * @param licenseFavor favor needed before it issues the license
 */
public record Organization(String id, boolean joinable, List<String> enemies, String look, List<String> outposts,
		String license, int licenseFavor, List<Offer> sells, List<Offer> buys, List<Job> jobs, List<Intel> intel) {

	/** The most favor anyone has with an organization. */
	public static final int MAX_FAVOR = 100;

	/**
	 * One line of its shop, in Backrooms common currency. Selling: it sells {@code count} {@code item} for {@code price}
	 * coins (and {@code extraCount} {@code extraItem}, when set). Buying: it pays {@code price} coins for them. Only
	 * shown once the player's favor with it is at least {@code minFavor}.
	 */
	public record Offer(String item, int count, int price, int minFavor, String extraItem, int extraCount) {
	}

	/** What a board job asks for. */
	public enum JobType {
		/** Bring {@code count} of the item {@code target} and hand them in at the board. */
		DELIVER,
		/** Hand in a photo whose subject is {@code target} (an entity id path or a scene id, as core.field.Evidence). */
		PHOTO,
		/** Take the job, reach Backrooms level {@code target}, then come back and report. */
		EXPLORE;

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/**
	 * A job on its board: optional, never assigned (the user, 2026-11-30). Doing it is the only way to gain favor.
	 *
	 * @param favor    favor it gives
	 * @param pay      coins it pays too
	 * @param minFavor favor needed before the job shows on the board
	 * @param repeat   whether it can be done again; after {@code cooldownMinutes} of game time
	 */
	public record Job(String id, JobType type, String target, int count, int favor, int pay, int minFavor, boolean repeat,
			int cooldownMinutes) {
	}

	/**
	 * A piece of intel it tells its members once their favor reaches {@code minFavor}.
	 *
	 * @param kind "level" (what a level's exits look like, where it is dangerous) or "material" (where to find something)
	 */
	public record Intel(String id, String kind, int minFavor) {
	}

	/** Its name's language key. */
	public String nameKey() {
		return "org.noclip_backrooms." + id;
	}

	public boolean issuesLicense() {
		return !license.isEmpty();
	}

	public Job job(String jobId) {
		for (Job job : jobs) if (job.id().equals(jobId)) return job;
		return null;
	}

	/** Reads an organization from its JSON file; anything missing takes a plain default. */
	public static Organization parse(String id, JsonObject o) {
		List<Offer> sells = offers(o.getAsJsonArray("sells"));
		List<Offer> buys = offers(o.getAsJsonArray("buys"));
		List<Job> jobs = new ArrayList<>();
		if (o.has("jobs")) {
			for (JsonElement e : o.getAsJsonArray("jobs")) {
				JsonObject j = e.getAsJsonObject();
				JobType type = JobType.valueOf(j.get("type").getAsString().toUpperCase(Locale.ROOT));
				jobs.add(new Job(j.get("id").getAsString(), type, j.get("target").getAsString(), integer(j, "count", 1),
						integer(j, "favor", 5), integer(j, "pay", 0), integer(j, "min_favor", 0),
						!j.has("repeat") || j.get("repeat").getAsBoolean(), integer(j, "cooldown_minutes", 20)));
			}
		}
		List<Intel> intel = new ArrayList<>();
		if (o.has("intel")) {
			for (JsonElement e : o.getAsJsonArray("intel")) {
				JsonObject i = e.getAsJsonObject();
				intel.add(new Intel(i.get("id").getAsString(), string(i, "kind", "level"), integer(i, "min_favor", 0)));
			}
		}
		return new Organization(id, !o.has("joinable") || o.get("joinable").getAsBoolean(), strings(o.getAsJsonArray("enemies")),
				string(o, "look", "colonist"), strings(o.getAsJsonArray("outposts")), string(o, "license", ""),
				integer(o, "license_favor", 30), sells, buys, List.copyOf(jobs), List.copyOf(intel));
	}

	private static List<Offer> offers(JsonArray array) {
		if (array == null) return List.of();
		List<Offer> out = new ArrayList<>();
		for (JsonElement e : array) {
			JsonObject o = e.getAsJsonObject();
			String extra = "";
			int extraCount = 0;
			if (o.has("extra")) {
				JsonObject x = o.getAsJsonObject("extra");
				extra = x.get("item").getAsString();
				extraCount = integer(x, "count", 1);
			}
			out.add(new Offer(o.get("item").getAsString(), integer(o, "count", 1), o.get("price").getAsInt(),
					integer(o, "min_favor", 0), extra, extraCount));
		}
		return List.copyOf(out);
	}

	private static List<String> strings(JsonArray array) {
		if (array == null) return List.of();
		List<String> out = new ArrayList<>();
		for (JsonElement e : array) out.add(e.getAsString());
		return List.copyOf(out);
	}

	private static int integer(JsonObject o, String key, int fallback) {
		return o.has(key) ? o.get(key).getAsInt() : fallback;
	}

	private static String string(JsonObject o, String key, String fallback) {
		return o.has(key) ? o.get(key).getAsString() : fallback;
	}
}
