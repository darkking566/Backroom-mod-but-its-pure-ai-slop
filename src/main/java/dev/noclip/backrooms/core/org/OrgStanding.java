package dev.noclip.backrooms.core.org;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Where one player stands with every organization (docs/1-遊戲玩法/組織與總部維度.md, section 3), and the rules for
 * changing it. Immutable; every change returns a new standing. Kept with the player through death.
 *
 * @param relations     by organization id
 * @param taken         board jobs taken and not yet reported (only exploring jobs are taken; the rest are handed in)
 * @param done          when each job ("org/job") was last finished, in game ticks
 * @param licenses      licenses the player holds now (Licenses.License ids)
 * @param activeLicense the one in use, or ""
 */
public record OrgStanding(Map<String, Relation> relations, List<Taken> taken, Map<String, Long> done, List<String> licenses,
		String activeLicense) {

	/** Favor every enemy of an organization gives a player who leaves it. */
	public static final int DEFECT_BONUS = 5;
	/** How many exploring jobs one player can have taken at once. */
	public static final int MAX_TAKEN = 5;

	public static final OrgStanding NONE = new OrgStanding(Map.of(), List.of(), Map.of(), List.of(), "");

	/** A player's tie to one organization. {@code banned}: left it; it no longer deals with them, and they cannot rejoin. */
	public record Relation(boolean member, int favor, boolean banned) {
		public static final Relation NONE = new Relation(false, 0, false);
		static final Codec<Relation> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.BOOL.optionalFieldOf("member", false).forGetter(Relation::member),
				Codec.INT.optionalFieldOf("favor", 0).forGetter(Relation::favor),
				Codec.BOOL.optionalFieldOf("banned", false).forGetter(Relation::banned)
		).apply(i, Relation::new));
	}

	/** An exploring job taken; {@code reached}: the player has been to its level since. */
	public record Taken(String org, String job, boolean reached) {
		static final Codec<Taken> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("org").forGetter(Taken::org),
				Codec.STRING.fieldOf("job").forGetter(Taken::job),
				Codec.BOOL.optionalFieldOf("reached", false).forGetter(Taken::reached)
		).apply(i, Taken::new));
	}

	public static final Codec<OrgStanding> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(Codec.STRING, Relation.CODEC).optionalFieldOf("relations", Map.of()).forGetter(OrgStanding::relations),
			Taken.CODEC.listOf().optionalFieldOf("taken", List.of()).forGetter(OrgStanding::taken),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("done", Map.of()).forGetter(OrgStanding::done),
			Codec.STRING.listOf().optionalFieldOf("licenses", List.of()).forGetter(OrgStanding::licenses),
			Codec.STRING.optionalFieldOf("active_license", "").forGetter(OrgStanding::activeLicense)
	).apply(i, OrgStanding::new));

	public OrgStanding {
		relations = Map.copyOf(relations);
		taken = List.copyOf(taken);
		done = Map.copyOf(done);
		licenses = List.copyOf(licenses);
		activeLicense = activeLicense == null ? "" : activeLicense;
	}

	public Relation relation(String org) {
		return relations.getOrDefault(org, Relation.NONE);
	}

	public boolean member(String org) {
		return relation(org).member();
	}

	public int favor(String org) {
		return relation(org).favor();
	}

	public boolean banned(String org) {
		return relation(org).banned();
	}

	/** Whether the organization's people still deal with this player. */
	public boolean trades(String org) {
		return !banned(org);
	}

	// ---- Joining and leaving ----

	public enum Join {
		OK, UNKNOWN, NOT_JOINABLE, ALREADY, BANNED, ENEMY
	}

	public Join canJoin(OrgBook book, String org) {
		Organization o = book.get(org);
		if (o == null) return Join.UNKNOWN;
		if (!o.joinable()) return Join.NOT_JOINABLE;
		if (member(org)) return Join.ALREADY;
		if (banned(org)) return Join.BANNED;
		return enemyMembership(book, org) != null ? Join.ENEMY : Join.OK;
	}

	/** An organization the player belongs to that is hostile to {@code org}, or null. */
	public String enemyMembership(OrgBook book, String org) {
		for (var e : relations.entrySet()) if (e.getValue().member() && book.hostile(org, e.getKey())) return e.getKey();
		return null;
	}

	public OrgStanding join(OrgBook book, String org) {
		if (canJoin(book, org) != Join.OK) return this;
		Relation r = relation(org);
		return with(org, new Relation(true, r.favor(), false)).withLicenses(book);
	}

	/**
	 * Leaving (or defecting): favor with it goes to nothing and it will not deal with the player again; every enemy of it
	 * thinks a little better of them. Nothing else is taken (the user, 2026-11-30: one player must not drag the team down).
	 */
	public OrgStanding leave(OrgBook book, String org) {
		if (!member(org)) return this;
		Map<String, Relation> next = new HashMap<>(relations);
		next.put(org, new Relation(false, 0, true));
		for (String enemy : book.enemiesOf(org)) {
			Relation r = next.getOrDefault(enemy, Relation.NONE);
			if (!r.banned()) next.put(enemy, new Relation(r.member(), clampFavor(r.favor() + DEFECT_BONUS), false));
		}
		List<Taken> keep = taken.stream().filter(t -> !t.org().equals(org)).toList();
		return new OrgStanding(next, keep, done, licenses, activeLicense).withLicenses(book);
	}

	/** Favor from doing something for the organization; the only way it grows. Members only. */
	public OrgStanding addFavor(OrgBook book, String org, int amount) {
		Relation r = relation(org);
		if (!r.member() || amount == 0) return this;
		return with(org, new Relation(true, clampFavor(r.favor() + amount), false)).withLicenses(book);
	}

	/** Sets favor outright (commands and tests). */
	public OrgStanding setFavor(OrgBook book, String org, int favor) {
		Relation r = relation(org);
		return with(org, new Relation(r.member(), clampFavor(favor), r.banned())).withLicenses(book);
	}

	/** Forgets everything about one organization (an operator's command). */
	public OrgStanding reset(OrgBook book, String org) {
		Map<String, Relation> next = new HashMap<>(relations);
		next.remove(org);
		List<Taken> keep = taken.stream().filter(t -> !t.org().equals(org)).toList();
		return new OrgStanding(next, keep, done, licenses, activeLicense).withLicenses(book);
	}

	private static int clampFavor(int favor) {
		return Math.clamp(favor, 0, Organization.MAX_FAVOR);
	}

	private OrgStanding with(String org, Relation relation) {
		Map<String, Relation> next = new HashMap<>(relations);
		next.put(org, relation);
		return new OrgStanding(next, taken, done, licenses, activeLicense);
	}

	// ---- Licenses ----

	/** The licenses held: one from each organization the player belongs to with enough favor. The active one is dropped if no longer held. */
	public OrgStanding withLicenses(OrgBook book) {
		Set<String> held = new LinkedHashSet<>();
		for (Organization o : book.all()) {
			Relation r = relation(o.id());
			if (o.issuesLicense() && r.member() && !r.banned() && r.favor() >= o.licenseFavor()) held.add(o.license());
		}
		List<String> list = List.copyOf(held);
		return new OrgStanding(relations, taken, done, list, list.contains(activeLicense) ? activeLicense : "");
	}

	public OrgStanding withActive(String license) {
		if (!license.isEmpty() && !licenses.contains(license)) return this;
		return new OrgStanding(relations, taken, done, licenses, license);
	}

	// ---- Board jobs ----

	public enum JobState {
		/** Not enough favor yet; the board does not show it. */
		LOCKED,
		/** Can be done now: hand in (deliver, photo) or take (explore). */
		OPEN,
		/** An exploring job taken, its level not reached yet. */
		TAKEN,
		/** An exploring job whose level has been reached: report at the board. */
		READY,
		/** Done; can be done again later. */
		COOLDOWN,
		/** Done for good. */
		DONE
	}

	public static String key(String org, String job) {
		return org + "/" + job;
	}

	public Taken takenJob(String org, String job) {
		for (Taken t : taken) if (t.org().equals(org) && t.job().equals(job)) return t;
		return null;
	}

	public JobState jobState(Organization org, Organization.Job job, long now) {
		if ((org.joinable() && !member(org.id())) || favor(org.id()) < job.minFavor()) return JobState.LOCKED;
		Taken t = takenJob(org.id(), job.id());
		if (t != null) return t.reached() ? JobState.READY : JobState.TAKEN;
		Long last = done.get(key(org.id(), job.id()));
		if (last != null) {
			if (!job.repeat()) return JobState.DONE;
			if (now - last < job.cooldownMinutes() * 1200L) return JobState.COOLDOWN;
		}
		return JobState.OPEN;
	}

	/** Game ticks left before a job on cooldown opens again (0 when it is not on cooldown). */
	public long cooldownLeft(Organization org, Organization.Job job, long now) {
		Long last = done.get(key(org.id(), job.id()));
		return last == null ? 0 : Math.max(0, job.cooldownMinutes() * 1200L - (now - last));
	}

	public OrgStanding take(Organization org, Organization.Job job, long now) {
		if (job.type() != Organization.JobType.EXPLORE || jobState(org, job, now) != JobState.OPEN || taken.size() >= MAX_TAKEN) return this;
		List<Taken> next = new ArrayList<>(taken);
		next.add(new Taken(org.id(), job.id(), false));
		return new OrgStanding(relations, next, done, licenses, activeLicense);
	}

	/** Gives up a taken job (no penalty). */
	public OrgStanding drop(String org, String job) {
		List<Taken> next = taken.stream().filter(t -> !(t.org().equals(org) && t.job().equals(job))).toList();
		return new OrgStanding(relations, next, done, licenses, activeLicense);
	}

	/** The player has arrived in a Backrooms level: every taken exploring job aimed there is ready to report. */
	public OrgStanding reached(OrgBook book, String level) {
		boolean changed = false;
		List<Taken> next = new ArrayList<>();
		for (Taken t : taken) {
			Organization o = book.get(t.org());
			Organization.Job job = o == null ? null : o.job(t.job());
			if (!t.reached() && job != null && job.target().equals(level)) {
				next.add(new Taken(t.org(), t.job(), true));
				changed = true;
			} else {
				next.add(t);
			}
		}
		return changed ? new OrgStanding(relations, next, done, licenses, activeLicense) : this;
	}

	/** Records a job as done (after its goods or report were taken) and gives its favor. */
	public OrgStanding complete(OrgBook book, Organization org, Organization.Job job, long now) {
		List<Taken> nextTaken = taken.stream().filter(t -> !(t.org().equals(org.id()) && t.job().equals(job.id()))).toList();
		Map<String, Long> nextDone = new HashMap<>(done);
		nextDone.put(key(org.id(), job.id()), now);
		return org.joinable() && job.favor() > 0
				? new OrgStanding(relations, nextTaken, nextDone, licenses, activeLicense).addFavor(book, org.id(), job.favor())
				: new OrgStanding(relations, nextTaken, nextDone, licenses, activeLicense);
	}
}
