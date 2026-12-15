package dev.noclip.backrooms.core.org;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The organizations' rules (joining, enemies, leaving, favor, licenses, board jobs) and their data files. */
class OrgStandingTest {
	private static final Path DATA = Path.of("src/main/resources/data/noclip_backrooms/organizations");
	private static final Path LANG = Path.of("src/main/resources/assets/noclip_backrooms/lang");

	private static Organization org(String id, List<String> enemies, String license, List<Organization.Job> jobs) {
		return new Organization(id, true, enemies, "colonist", List.of(), license, 30, List.of(), List.of(), jobs, List.of());
	}

	private static final Organization.Job DELIVER = new Organization.Job("water", Organization.JobType.DELIVER, "minecraft:paper", 4, 5, 2, 0, true, 20);
	private static final Organization.Job EXPLORE = new Organization.Job("go2", Organization.JobType.EXPLORE, "2", 1, 10, 4, 0, false, 20);
	private static final Organization.Job DEEP = new Organization.Job("go4", Organization.JobType.EXPLORE, "4", 1, 15, 8, 30, false, 20);
	private static final OrgBook BOOK = new OrgBook(List.of(
			org("meg", List.of(), "surveyor", List.of(DELIVER, EXPLORE, DEEP)),
			org("bntg", List.of(), "negotiator", List.of()),
			org("uec", List.of("meg"), "anomaly_engineer", List.of())));

	@Test
	void enemiesGoBothWays() {
		assertTrue(BOOK.hostile("meg", "uec"));
		assertTrue(BOOK.hostile("uec", "meg"));
		assertFalse(BOOK.hostile("meg", "bntg"));
		assertEquals(Set.of("uec"), BOOK.enemiesOf("meg"));
	}

	@Test
	void joinSeveralButNotEnemies() {
		OrgStanding s = OrgStanding.NONE.join(BOOK, "meg").join(BOOK, "bntg");
		assertTrue(s.member("meg") && s.member("bntg"));
		assertEquals(OrgStanding.Join.ENEMY, s.canJoin(BOOK, "uec"));
		assertEquals("meg", s.enemyMembership(BOOK, "uec"));
		assertFalse(s.join(BOOK, "uec").member("uec"));
		assertEquals(OrgStanding.Join.ALREADY, s.canJoin(BOOK, "meg"));
		assertEquals(OrgStanding.Join.UNKNOWN, s.canJoin(BOOK, "nobody"));
	}

	@Test
	void leavingZeroesFavorBansAndPleasesEnemies() {
		OrgStanding s = OrgStanding.NONE.join(BOOK, "meg").addFavor(BOOK, "meg", 40);
		assertEquals(List.of("surveyor"), s.licenses());
		s = s.withActive("surveyor");
		OrgStanding left = s.leave(BOOK, "meg");
		assertFalse(left.member("meg"));
		assertEquals(0, left.favor("meg"));
		assertTrue(left.banned("meg") && !left.trades("meg"));
		assertEquals(OrgStanding.DEFECT_BONUS, left.favor("uec"));
		assertEquals(0, left.favor("bntg"));
		assertTrue(left.licenses().isEmpty(), "the license goes back");
		assertEquals("", left.activeLicense());
		assertEquals(OrgStanding.Join.BANNED, left.canJoin(BOOK, "meg"));
		// Defecting: now the enemy can be joined, and its favor carries.
		OrgStanding defected = left.join(BOOK, "uec");
		assertTrue(defected.member("uec"));
		assertEquals(OrgStanding.DEFECT_BONUS, defected.favor("uec"));
	}

	@Test
	void favorOnlyForMembersAndCapped() {
		assertEquals(0, OrgStanding.NONE.addFavor(BOOK, "meg", 10).favor("meg"));
		OrgStanding s = OrgStanding.NONE.join(BOOK, "meg").addFavor(BOOK, "meg", 500);
		assertEquals(Organization.MAX_FAVOR, s.favor("meg"));
	}

	@Test
	void licenseAtItsFavorAndOnlyHeldOnesUsed() {
		OrgStanding s = OrgStanding.NONE.join(BOOK, "meg").addFavor(BOOK, "meg", 29);
		assertTrue(s.licenses().isEmpty());
		assertEquals("", s.withActive("surveyor").activeLicense());
		s = s.addFavor(BOOK, "meg", 1);
		assertEquals(List.of("surveyor"), s.licenses());
		assertEquals("surveyor", s.withActive("surveyor").activeLicense());
		assertEquals("surveyor", s.withActive("surveyor").withActive("negotiator").activeLicense(), "a license not held cannot be used");
	}

	@Test
	void boardJobs() {
		Organization meg = BOOK.get("meg");
		OrgStanding outsider = OrgStanding.NONE;
		assertEquals(OrgStanding.JobState.LOCKED, outsider.jobState(meg, DELIVER, 0), "members only");
		OrgStanding s = OrgStanding.NONE.join(BOOK, "meg");
		assertEquals(OrgStanding.JobState.OPEN, s.jobState(meg, DELIVER, 0));
		assertEquals(OrgStanding.JobState.LOCKED, s.jobState(meg, DEEP, 0), "needs favor");
		// Deliver: handed in straight away, then waits out its cooldown.
		s = s.complete(BOOK, meg, DELIVER, 1000);
		assertEquals(5, s.favor("meg"));
		assertEquals(OrgStanding.JobState.COOLDOWN, s.jobState(meg, DELIVER, 1000 + 20 * 1200 - 1));
		assertEquals(OrgStanding.JobState.OPEN, s.jobState(meg, DELIVER, 1000 + 20 * 1200));
		assertEquals(OrgStanding.NONE, OrgStanding.NONE.take(meg, DELIVER, 0), "only exploring jobs are taken");
		// Explore: take, reach the level, report; done for good.
		s = s.take(meg, EXPLORE, 2000);
		assertEquals(OrgStanding.JobState.TAKEN, s.jobState(meg, EXPLORE, 2000));
		assertEquals(OrgStanding.JobState.TAKEN, s.reached(BOOK, "3").jobState(meg, EXPLORE, 2000));
		s = s.reached(BOOK, "2");
		assertEquals(OrgStanding.JobState.READY, s.jobState(meg, EXPLORE, 2000));
		s = s.complete(BOOK, meg, EXPLORE, 3000);
		assertEquals(15, s.favor("meg"));
		assertEquals(OrgStanding.JobState.DONE, s.jobState(meg, EXPLORE, 999_999));
		assertTrue(s.taken().isEmpty());
		// Leaving drops the jobs taken for it.
		OrgStanding taken = s.addFavor(BOOK, "meg", 15).take(meg, DEEP, 4000);
		assertEquals(1, taken.taken().size());
		assertTrue(taken.leave(BOOK, "meg").taken().isEmpty());
		// Non-joinable public boards expose favor-0 jobs directly to outsiders and do not grant favor.
		Organization board = new Organization("board", false, List.of(), "colonist", List.of(), "", 30, List.of(), List.of(),
				List.of(new Organization.Job("odd", Organization.JobType.DELIVER, "minecraft:paper", 1, 0, 5, 0, true, 20)), List.of());
		OrgBook boardBook = new OrgBook(List.of(board));
		assertEquals(OrgStanding.JobState.OPEN, outsider.jobState(board, board.jobs().getFirst(), 0));
		assertEquals(0, outsider.complete(boardBook, board, board.jobs().getFirst(), 100).favor("board"));
	}

	// ---- The data files ----

	private static List<Organization> files() throws IOException {
		List<Organization> out = new ArrayList<>();
		try (Stream<Path> files = Files.list(DATA)) {
			for (Path p : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
				String id = p.getFileName().toString().replace(".json", "");
				out.add(Organization.parse(id, JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject()));
			}
		}
		return out;
	}

	@Test
	void dataFilesHold() throws IOException {
		List<Organization> orgs = files();
		assertTrue(orgs.size() >= 3, "meg, bntg and uec at least");
		OrgBook book = new OrgBook(orgs);
		JsonObject zh = JsonParser.parseString(Files.readString(LANG.resolve("zh_tw.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		JsonObject en = JsonParser.parseString(Files.readString(LANG.resolve("en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		for (Organization o : orgs) {
			assertTrue(o.id().matches("[a-z0-9_]+"), o.id());
			for (String key : List.of(o.nameKey(), o.nameKey() + ".about", o.nameKey() + ".specialty")) {
				assertTrue(zh.has(key) && en.has(key), "language files lack " + key);
			}
			for (String e : o.enemies()) assertNotNull(book.get(e), o.id() + ": unknown enemy " + e);
			if (o.issuesLicense()) {
				assertNotNull(Licenses.License.byId(o.license()), o.id() + ": unknown license " + o.license());
				assertTrue(o.licenseFavor() > 0 && o.licenseFavor() <= Organization.MAX_FAVOR, o.id() + ": license favor");
			}
			Set<String> jobIds = new HashSet<>();
			for (Organization.Job j : o.jobs()) {
				assertTrue(jobIds.add(j.id()), o.id() + ": job id twice: " + j.id());
				assertTrue(j.favor() > 0 || !o.joinable(), o.id() + "/" + j.id() + ": a joinable org's job gives favor");
				if (j.type() == Organization.JobType.DELIVER) assertTrue(j.target().contains(":"), o.id() + "/" + j.id() + ": item id");
			}
			for (Organization.Intel i : o.intel()) {
				String key = o.nameKey() + ".intel." + i.id();
				assertTrue(zh.has(key) && en.has(key), "language files lack " + key);
				assertTrue(Set.of("level", "material").contains(i.kind()), key + ": kind");
			}
			for (Organization.Offer offer : o.sells()) assertTrue(offer.price() > 0 && offer.item().contains(":"), o.id() + ": " + offer);
			for (Organization.Offer offer : o.buys()) assertTrue(offer.price() > 0 && offer.item().contains(":"), o.id() + ": " + offer);
		}
		for (Licenses.License l : Licenses.License.values()) {
			for (String key : List.of("license.noclip_backrooms." + l.id(), "license.noclip_backrooms." + l.id() + ".perk")) {
				assertTrue(zh.has(key) && en.has(key), "language files lack " + key);
			}
		}
	}
}
