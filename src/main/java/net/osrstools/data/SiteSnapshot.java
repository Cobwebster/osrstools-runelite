package net.osrstools.data;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Data;

/**
 * POST body for osrstools.net. Quest sends fill {@code quests}/{@code skills};
 * collection-log fills {@code collectionLog}; diaries fill {@code diaries}; GE fills {@code ge}.
 */
@Data
public class SiteSnapshot
{
	private int schema = AccountSnapshot.SCHEMA;
	private String source = AccountSnapshot.SOURCE;
	/** Optional discriminator: {@code quests}, {@code collection-log}, {@code diaries}, {@code ge}. */
	private String kind;
	private String capturedAt;
	private Player player;
	private Map<String, Skill> skills = new LinkedHashMap<>();
	private Map<String, String> quests = new LinkedHashMap<>();
	private CollectionLogData collectionLog;
	/** Region id → tier → completed. */
	private Map<String, Map<String, Boolean>> diaries;
	/** Live GE offers + session completion history. */
	private GeData ge;

	@Data
	public static class Player
	{
		private String name;
		private String accountType;
		private int questPoints;
	}

	@Data
	public static class Skill
	{
		private int level;
		private int xp;
	}
}
