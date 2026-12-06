package net.osrstools.data;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;

/**
 * Accumulates obtained collection-log items while the player browses tabs/pages
 * in the Collection Log interface. Send uses this cache so the site can list
 * what you have (not just category totals).
 */
@Slf4j
@Singleton
public class CollectionLogCache
{
	private final Client client;
	private final ItemManager itemManager;

	private final Map<Integer, ObtainedItem> obtained = new ConcurrentHashMap<>();
	private final Map<String, Boolean> pagesSeen = new ConcurrentHashMap<>();

	@Inject
	CollectionLogCache(Client client, ItemManager itemManager)
	{
		this.client = client;
		this.itemManager = itemManager;
	}

	public void clear()
	{
		obtained.clear();
		pagesSeen.clear();
	}

	public int size()
	{
		return obtained.size();
	}

	public int pagesSeen()
	{
		return pagesSeen.size();
	}

	/** Call on the client thread while logged in. */
	public void scrapeIfOpen()
	{
		Widget itemsRoot = client.getWidget(InterfaceID.Collection.ITEMS_CONTENTS);
		if (itemsRoot == null)
		{
			itemsRoot = client.getWidget(InterfaceID.Collection.ITEMS);
		}
		if (itemsRoot == null || itemsRoot.isHidden())
		{
			return;
		}

		String page = readPageTitle();
		String category = readActiveCategory();
		if (page != null && !page.isEmpty())
		{
			pagesSeen.put(page, Boolean.TRUE);
		}

		Widget[] children = itemsRoot.getDynamicChildren();
		if (children == null || children.length == 0)
		{
			children = itemsRoot.getChildren();
		}
		if (children == null)
		{
			return;
		}

		for (Widget child : children)
		{
			if (child == null)
			{
				continue;
			}
			int itemId = child.getItemId();
			if (itemId <= 0)
			{
				continue;
			}
			// Missing clog entries are greyed (non-zero opacity).
			if (child.getOpacity() != 0)
			{
				continue;
			}

			int qty = child.getItemQuantity();
			if (qty <= 0)
			{
				qty = 1;
			}

			String name = resolveName(itemId);
			ObtainedItem prev = obtained.get(itemId);
			if (prev == null || qty > prev.getQuantity())
			{
				ObtainedItem row = new ObtainedItem();
				row.setItemId(itemId);
				row.setName(name);
				row.setQuantity(qty);
				row.setPage(page);
				row.setCategory(category);
				obtained.put(itemId, row);
			}
			else if (prev.getPage() == null && page != null)
			{
				prev.setPage(page);
				prev.setCategory(category);
			}
		}
	}

	public List<ObtainedItem> snapshotItems()
	{
		List<ObtainedItem> list = new ArrayList<>(obtained.values());
		list.sort(Comparator
			.comparing((ObtainedItem o) -> o.getCategory() == null ? "" : o.getCategory())
			.thenComparing(o -> o.getPage() == null ? "" : o.getPage())
			.thenComparing(o -> o.getName() == null ? "" : o.getName()));
		return list;
	}

	public Map<String, Integer> pageCounts()
	{
		Map<String, Integer> counts = new LinkedHashMap<>();
		for (ObtainedItem item : obtained.values())
		{
			String page = item.getPage() == null || item.getPage().isEmpty() ? "Unknown" : item.getPage();
			counts.merge(page, 1, Integer::sum);
		}
		return counts;
	}

	private String readPageTitle()
	{
		Widget header = client.getWidget(InterfaceID.Collection.HEADER_TEXT);
		if (header == null || header.getText() == null)
		{
			return null;
		}
		String text = header.getText().replace('<', ' ').replace('>', ' ').trim();
		// Strip colour tags leftovers / progress suffixes like "Abyssal Sire - 3/8"
		int dash = text.lastIndexOf(" - ");
		if (dash > 0 && text.substring(dash + 3).matches("\\d+/\\d+.*"))
		{
			return text.substring(0, dash).trim();
		}
		return text;
	}

	private String readActiveCategory()
	{
		if (tabSelected(InterfaceID.Collection.BOSS_TAB))
		{
			return "bosses";
		}
		if (tabSelected(InterfaceID.Collection.RAID_TAB))
		{
			return "raids";
		}
		if (tabSelected(InterfaceID.Collection.CLUE_TAB))
		{
			return "clues";
		}
		if (tabSelected(InterfaceID.Collection.MINIGAME_TAB))
		{
			return "minigames";
		}
		if (tabSelected(InterfaceID.Collection.OTHER_TAB))
		{
			return "other";
		}
		return null;
	}

	private boolean tabSelected(int packedId)
	{
		Widget tab = client.getWidget(packedId);
		return tab != null && !tab.isHidden() && tab.getOpacity() == 0;
	}

	public String resolveName(int itemId)
	{
		try
		{
			String members = itemManager.getItemComposition(itemId).getMembersName();
			if (members != null && !members.isEmpty())
			{
				return members;
			}
		}
		catch (Exception ignored)
		{
		}
		try
		{
			return itemManager.getItemComposition(itemId).getName();
		}
		catch (Exception ignored)
		{
			return "Item " + itemId;
		}
	}

	@Data
	public static class ObtainedItem
	{
		private int itemId;
		private String name;
		private int quantity;
		private String page;
		private String category;
	}
}
