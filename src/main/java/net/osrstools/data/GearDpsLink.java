package net.osrstools.data;

import java.util.Map;
import net.runelite.api.EquipmentInventorySlot;

/**
 * Builds an osrstools.net gear DPS calculator share URL from worn item ids + combat levels.
 * Uses the same {@code e=} / {@code lv=} query shape the website already understands —
 * no server handoff required (ids fit in the query string).
 */
public final class GearDpsLink
{
	/** Same order as the site's SHARE_SLOTS / {@code e=} param. */
	public static final EquipmentInventorySlot[] SHARE_SLOTS = {
		EquipmentInventorySlot.HEAD,
		EquipmentInventorySlot.CAPE,
		EquipmentInventorySlot.AMULET,
		EquipmentInventorySlot.AMMO,
		EquipmentInventorySlot.WEAPON,
		EquipmentInventorySlot.BODY,
		EquipmentInventorySlot.SHIELD,
		EquipmentInventorySlot.LEGS,
		EquipmentInventorySlot.GLOVES,
		EquipmentInventorySlot.BOOTS,
		EquipmentInventorySlot.RING,
	};

	private GearDpsLink()
	{
	}

	/**
	 * @param equipmentBySlot keys are {@link EquipmentInventorySlot#name()} (e.g. HEAD, AMULET)
	 * @param attack real Attack level
	 * @param strength real Strength level
	 * @param ranged real Ranged level
	 * @param magic real Magic level
	 * @param hitpoints real Hitpoints level
	 */
	public static String buildQuery(
		Map<String, AccountSnapshot.EquipmentItem> equipmentBySlot,
		int attack,
		int strength,
		int ranged,
		int magic,
		int hitpoints)
	{
		StringBuilder e = new StringBuilder();
		for (int i = 0; i < SHARE_SLOTS.length; i++)
		{
			if (i > 0)
			{
				e.append(',');
			}
			if (equipmentBySlot == null)
			{
				continue;
			}
			AccountSnapshot.EquipmentItem item = equipmentBySlot.get(SHARE_SLOTS[i].name());
			if (item != null && item.getId() > 0)
			{
				e.append(item.getId());
			}
		}

		StringBuilder q = new StringBuilder();
		if (e.toString().replace(",", "").length() > 0)
		{
			q.append("e=").append(e);
		}

		int a = clampStat(attack);
		int s = clampStat(strength);
		int r = clampStat(ranged);
		int m = clampStat(magic);
		int h = clampStat(hitpoints);
		if (a != 99 || s != 99 || r != 99 || m != 99 || h != 99)
		{
			if (q.length() > 0)
			{
				q.append('&');
			}
			q.append("lv=").append(a).append('.').append(s).append('.')
				.append(r).append('.').append(m).append('.').append(h);
		}

		return q.toString();
	}

	public static String buildUrl(String gearDpsBaseUrl, String query)
	{
		if (query == null || query.isEmpty())
		{
			return gearDpsBaseUrl;
		}
		return gearDpsBaseUrl + (gearDpsBaseUrl.contains("?") ? "&" : "?") + query;
	}

	static int clampStat(int level)
	{
		if (level < 1)
		{
			return 1;
		}
		if (level > 125)
		{
			return 125;
		}
		return level;
	}
}
