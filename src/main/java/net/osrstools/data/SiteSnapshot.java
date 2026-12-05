package net.osrstools.data;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Data;

/**
 * POST body for osrstools.net. Quest sends fill {@code quests}/{@code skills};
 * collection-log sends fill {@code collectionLog} (quests may be omitted/empty).
 */
@Data
public class SiteSnapshot
{
	private int schema = AccountSnapshot.SCHEMA;
	private String source = AccountSnapshot.SOURCE;
	/** Optional discriminator: {@code quests} (default) or {@code collection-log}. */
	private String kind;
	private String capturedAt;
	private Player player;
	private Map<String, Skill> skills = new LinkedHashMap<>();
	private Map<String, String> quests = new LinkedHashMap<>();
	private CollectionLogData collectionLog;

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
