package net.osrstools.data;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GearDpsLinkTest
{
	@Test
	public void encodesWornIdsInShareSlotOrder()
	{
		Map<String, AccountSnapshot.EquipmentItem> worn = new LinkedHashMap<>();
		worn.put("HEAD", item(11802));
		worn.put("WEAPON", item(12006));
		worn.put("RING", item(19550));

		String q = GearDpsLink.buildQuery(worn, 99, 99, 99, 99, 99);
		assertEquals("e=11802,,,,12006,,,,,,19550", q);
	}

	@Test
	public void includesLevelsWhenNotAll99()
	{
		Map<String, AccountSnapshot.EquipmentItem> worn = new LinkedHashMap<>();
		worn.put("WEAPON", item(12006));
		String q = GearDpsLink.buildQuery(worn, 90, 99, 80, 70, 95);
		assertTrue(q.contains("e=,,,,12006,,,,,,"));
		assertTrue(q.contains("lv=90.99.80.70.95"));
	}

	@Test
	public void emptyGearWithAll99IsEmptyQuery()
	{
		assertEquals("", GearDpsLink.buildQuery(new LinkedHashMap<>(), 99, 99, 99, 99, 99));
	}

	@Test
	public void buildUrlJoinsQuery()
	{
		assertEquals(
			"https://www.osrstools.net/tools/gear-dps-calculator?e=1",
			GearDpsLink.buildUrl("https://www.osrstools.net/tools/gear-dps-calculator", "e=1"));
		assertEquals(
			"https://www.osrstools.net/tools/gear-dps-calculator",
			GearDpsLink.buildUrl("https://www.osrstools.net/tools/gear-dps-calculator", ""));
		assertFalse(GearDpsLink.buildUrl("https://www.osrstools.net/tools/gear-dps-calculator", null).contains("?"));
	}

	private static AccountSnapshot.EquipmentItem item(int id)
	{
		AccountSnapshot.EquipmentItem info = new AccountSnapshot.EquipmentItem();
		info.setId(id);
		info.setQuantity(1);
		return info;
	}
}
