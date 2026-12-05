package net.osrstools.data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** Category totals + recent overview items for the site collection-log tool. */
@Data
public class CollectionLogData
{
	private int unique;
	private int uniqueMax;
	private Integer highscoresCount;
	private Integer unsynced;
	private Map<String, Category> categories = new LinkedHashMap<>();
	private List<RecentItem> recent = new ArrayList<>();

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
		private Integer dateVarp;
	}
}
