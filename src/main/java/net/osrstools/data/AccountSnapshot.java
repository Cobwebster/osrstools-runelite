package net.osrstools.data;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Data;

@Data
public class AccountSnapshot
{
	public static final int SCHEMA = 1;
	public static final String SOURCE = "osrstools-runelite";

	private int schema = SCHEMA;
	private String source = SOURCE;
	private String capturedAt;
	private PlayerInfo player;
	private Map<String, SkillInfo> skills = new LinkedHashMap<>();
	private Map<String, String> quests = new LinkedHashMap<>();
	private Map<String, EquipmentItem> equipment = new LinkedHashMap<>();
	private TileLocation location;
	/** Reserved for a later pass; leave null / unpopulated in v1. */
	private CollectionLogInfo collectionLog;

	@Data
	public static class PlayerInfo
	{
		private String name;
		private String accountType;
		private Integer combatLevel;
		private int questPoints;
		private Integer totalLevel;
	}

	@Data
	public static class SkillInfo
	{
		private int level;
		private Integer boosted;
		private int xp;
	}

	@Data
	public static class CollectionLogInfo
	{
		private int logged;
		private int total;
	}

	@Data
	public static class EquipmentItem
	{
		private int id;
		private int quantity;
	}

	@Data
	public static class TileLocation
	{
		private int x;
		private int y;
		private int plane;
	}
}
