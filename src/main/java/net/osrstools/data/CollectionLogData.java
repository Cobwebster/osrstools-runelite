package net.osrstools.data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** Category totals, recent overview items, and browsed obtained entries. */
@Data
public class CollectionLogData
{
	private int unique;
	private int uniqueMax;
	private Integer highscoresCount;
	private Integer unsynced;
	private Map<String, Category> categories = new LinkedHashMap<>();
	private List<RecentItem> recent = new ArrayList<>();
	/** Obtained items scraped while browsing Collection Log pages. */
	private List<Item> items = new ArrayList<>();
	private int pagesBrowsed;
	private Map<String, Integer> pageCounts = new LinkedHashMap<>();

	@Data
	public static class Category
	{
		private int obtained;
		private int total;
	}

	@Data
	public static class RecentItem
	{
		private int itemId;
		private String name;
		private Integer dateVarp;
	}

	@Data
	public static class Item
	{
		private int itemId;
		private String name;
		private int quantity;
		private String page;
		private String category;
	}
}
