package dev.noclip.backrooms.core.org;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Every organization loaded, by id. Hostility goes both ways: if either lists the other as an enemy, they are enemies
 * (the wiki pages do not always say it from both sides).
 */
public final class OrgBook {
	public static final OrgBook EMPTY = new OrgBook(List.of());
	private final Map<String, Organization> byId = new LinkedHashMap<>();

	public OrgBook(Collection<Organization> organizations) {
		for (Organization org : organizations) byId.put(org.id(), org);
	}

	public Organization get(String id) {
		return id == null ? null : byId.get(id);
	}

	public Collection<Organization> all() {
		return byId.values();
	}

	public boolean hostile(String a, String b) {
		if (a.equals(b)) return false;
		Organization x = byId.get(a), y = byId.get(b);
		return (x != null && x.enemies().contains(b)) || (y != null && y.enemies().contains(a));
	}

	/** Every organization hostile to {@code id}, sorted. */
	public Set<String> enemiesOf(String id) {
		Set<String> out = new TreeSet<>();
		for (String other : byId.keySet()) if (hostile(id, other)) out.add(other);
		return out;
	}

	/** The organizations with an outpost in that Backrooms level ("1", "2", ...). */
	public List<Organization> withOutpostIn(String level) {
		return byId.values().stream().filter(o -> o.outposts().contains(level)).toList();
	}
}
