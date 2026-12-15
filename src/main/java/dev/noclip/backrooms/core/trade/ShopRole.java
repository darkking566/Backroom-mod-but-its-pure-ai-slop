package dev.noclip.backrooms.core.trade;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/**
 * Who stands behind a counter: each role is a person of one look (core.people) with a tag, and its goods come from
 * {@code data/noclip_backrooms/shops/<id>.json}. The master has no goods; he explains the guild.
 */
public enum ShopRole {
	BUYER("buyer", "trader"),
	SUPPLIER("supplier", "medic"),
	QUARTERMASTER("quartermaster", "meg_patrol"),
	MASTER("master", "colonist"),
	/** Mason, in the tunnels under Base Gamma: gas masks. */
	MASON("mason", "mason"),
	/** The institute's medic, in the medical wing (open once the team has met a quota): treatment and medicine. */
	MEDIC("medic", "medic"),
	/** Martial Master inside Level 0's Manila Room: exchanges specialization badges for Lost Old Coins. */
	MARTIAL_MASTER("martial_master", "elder"),
	/** Underground Backrooms black market & relay dealer: sells floor-tiered hardware, firearms, and field services. */
	BLACK_MARKET("black_market", "speednoclipper"),
	/** Level 0's wanderer (core.story.Wanderer): once he has shown the way to Level 1, flashlights and walkie-talkies. */
	WANDERER("wanderer", "trader"),
	/** Level 8's Hammotz tailor, at the loom: the orange caving suit and hot soup. */
	L8_TAILOR("l8_tailor", "colonist"),
	/** Level 8's B.N.T.G. caravan trader, met on the avenue: dried fruit and vegetables. */
	L8_CARAVAN("l8_caravan", "trader"),
	/** Level 9's Ninth Medical Center clinician, at the desk: diagnosis and treatment (core.sickness.Clinic), the hazmat suit. */
	L9_CLINIC("l9_clinic", "medic"),
	/** Level 9's village shop (the colonists' trading base): gear, tools and supplies, one stall each. */
	L9_GEAR("l9_gear", "trader"),
	L9_TOOLS("l9_tools", "mechanic"),
	L9_SUPPLIES("l9_supplies", "granny"),
	/** Level 9's A.E.G. outpost quartermaster: registers wanderers and hands out lights once a day (no shop). */
	L9_AEG("l9_aeg", "mechanic"),
	/** Level 9's cannibals' host, pretending to keep a shelter: free food and a bed (no shop). */
	L9_HOST("l9_host", "colonist"),
	/** Level 11's capital market: a food stall and a stall of everyday goods (B.N.T.G.'s square keeps one too). */
	L11_FOOD("l11_food", "colonist"),
	L11_GOODS("l11_goods", "trader"),
	/** Level 11's capital: free basic food and clothes once a day (no shop). */
	L11_RATION("l11_ration", "granny");

	private final String id, look;

	ShopRole(String id, String look) {
		this.id = id;
		this.look = look;
	}

	public String id() {
		return id;
	}

	/** The look of core.people this role wears. */
	public String look() {
		return look;
	}

	/**
	 * How many quotas the team must have met before this role serves them at the institute: the medic's wing opens at
	 * one, the armoury at three. (The same roles elsewhere, in the Backrooms' bases, serve anyone.)
	 */
	public int clearance() {
		return this == MEDIC ? 1 : this == QUARTERMASTER ? 3 : 0;
	}

	/** The entity tag marking someone as this role. */
	public String tag() {
		return "noclip_backrooms_guild_" + id;
	}

	public Component title() {
		return Component.translatable("guild.noclip_backrooms.role." + id);
	}

	public static ShopRole byId(String id) {
		for (ShopRole role : values()) if (role.id.equals(id)) return role;
		return null;
	}

	/** The role an entity has, or null. */
	public static ShopRole of(Entity entity) {
		for (ShopRole role : values()) if (entity.entityTags().contains(role.tag())) return role;
		return null;
	}
}
