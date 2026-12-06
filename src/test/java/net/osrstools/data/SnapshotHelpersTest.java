package net.osrstools.data;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SnapshotHelpersTest
{
	private final Gson gson = new Gson();

	@Test
	public void accountTypesMatchVarbit()
	{
		assertEquals("NORMAL", AccountType.fromVarbit(0));
		assertEquals("IRONMAN", AccountType.fromVarbit(1));
		assertEquals("ULTIMATE_IRONMAN", AccountType.fromVarbit(2));
		assertEquals("HARDCORE_IRONMAN", AccountType.fromVarbit(3));
		assertEquals("GROUP_IRONMAN", AccountType.fromVarbit(4));
		assertEquals("HARDCORE_GROUP_IRONMAN", AccountType.fromVarbit(5));
		assertEquals("UNRANKED_GROUP_IRONMAN", AccountType.fromVarbit(6));
	}

	@Test
	public void siteSnapshotJsonKeepsSchemaAndSource()
	{
		SiteSnapshot snapshot = new SiteSnapshot();
		snapshot.setCapturedAt("2026-12-05T22:00:00Z");
		SiteSnapshot.Player player = new SiteSnapshot.Player();
		player.setName("Test Player");
		player.setAccountType("IRONMAN");
		player.setQuestPoints(120);
		snapshot.setPlayer(player);
		snapshot.getQuests().put("Cook's Assistant", "FINISHED");
		snapshot.getQuests().put("Desert Treasure II", "IN_PROGRESS");

		SiteSnapshot.Skill attack = new SiteSnapshot.Skill();
		attack.setLevel(75);
		attack.setXp(1210421);
		snapshot.getSkills().put("Attack", attack);

		JsonObject json = gson.toJsonTree(snapshot).getAsJsonObject();
		assertEquals(AccountSnapshot.SCHEMA, json.get("schema").getAsInt());
		assertEquals(AccountSnapshot.SOURCE, json.get("source").getAsString());
		assertEquals("FINISHED", json.getAsJsonObject("quests").get("Cook's Assistant").getAsString());
		assertEquals("IN_PROGRESS", json.getAsJsonObject("quests").get("Desert Treasure II").getAsString());
		assertFalse(json.has("equipment"));
		assertFalse(json.has("location"));
		assertFalse(json.has("diaries"));
		assertFalse(json.has("birdhouses"));
		assertFalse(json.has("collectionLog"));
	}

	@Test
	public void collectionLogSnapshotJsonKeepsSchemaAndCategories()
	{
		SiteSnapshot snapshot = new SiteSnapshot();
		snapshot.setKind("collection-log");
		snapshot.setCapturedAt("2026-12-05T22:00:00Z");
		SiteSnapshot.Player player = new SiteSnapshot.Player();
		player.setName("Test Player");
		player.setAccountType("NORMAL");
		player.setQuestPoints(10);
		snapshot.setPlayer(player);

		CollectionLogData log = new CollectionLogData();
		log.setUnique(100);
		log.setUniqueMax(200);
		CollectionLogData.Category bosses = new CollectionLogData.Category();
		bosses.setObtained(40);
		bosses.setTotal(80);
		log.getCategories().put("bosses", bosses);
		CollectionLogData.RecentItem recent = new CollectionLogData.RecentItem();
		recent.setItemId(11802);
		recent.setDateVarp(1);
		log.getRecent().add(recent);
		snapshot.setCollectionLog(log);

		JsonObject json = gson.toJsonTree(snapshot).getAsJsonObject();
		assertEquals(AccountSnapshot.SCHEMA, json.get("schema").getAsInt());
		assertEquals(AccountSnapshot.SOURCE, json.get("source").getAsString());
		assertEquals("collection-log", json.get("kind").getAsString());
		assertEquals(100, json.getAsJsonObject("collectionLog").get("unique").getAsInt());
		assertEquals(40, json.getAsJsonObject("collectionLog")
			.getAsJsonObject("categories").getAsJsonObject("bosses").get("obtained").getAsInt());
		assertTrue(json.getAsJsonObject("collectionLog").getAsJsonArray("recent").size() >= 1);
		assertFalse(json.has("quests") && json.getAsJsonObject("quests").size() > 0);
	}

	@Test
	public void diarySnapshotJsonKeepsRegions()
	{
		SiteSnapshot snapshot = new SiteSnapshot();
		snapshot.setKind("diaries");
		SiteSnapshot.Player player = new SiteSnapshot.Player();
		player.setName("Test Player");
		player.setAccountType("NORMAL");
		snapshot.setPlayer(player);
		java.util.Map<String, Boolean> ardougne = new java.util.LinkedHashMap<>();
		ardougne.put("easy", true);
		ardougne.put("medium", true);
		ardougne.put("hard", false);
		ardougne.put("elite", false);
		java.util.Map<String, java.util.Map<String, Boolean>> diaries = new java.util.LinkedHashMap<>();
		diaries.put("ardougne", ardougne);
		snapshot.setDiaries(diaries);
		snapshot.setQuests(null);

		JsonObject json = gson.toJsonTree(snapshot).getAsJsonObject();
		assertEquals("diaries", json.get("kind").getAsString());
		assertTrue(json.getAsJsonObject("diaries").getAsJsonObject("ardougne").get("easy").getAsBoolean());
		assertFalse(json.getAsJsonObject("diaries").getAsJsonObject("ardougne").get("hard").getAsBoolean());
	}

	@Test
	public void clipboardSnapshotRoundTripKeepsSchema()
	{
		AccountSnapshot snapshot = new AccountSnapshot();
		snapshot.setCapturedAt("2026-12-05T22:00:00Z");
		AccountSnapshot.PlayerInfo player = new AccountSnapshot.PlayerInfo();
		player.setName("Test Player");
		player.setAccountType("IRONMAN");
		player.setCombatLevel(80);
		player.setQuestPoints(120);
		snapshot.setPlayer(player);
		snapshot.getQuests().put("Dragon Slayer II", "FINISHED");

		AccountSnapshot parsed = gson.fromJson(gson.toJson(snapshot), AccountSnapshot.class);
		assertEquals(AccountSnapshot.SCHEMA, parsed.getSchema());
		assertEquals(AccountSnapshot.SOURCE, parsed.getSource());
		assertEquals("FINISHED", parsed.getQuests().get("Dragon Slayer II"));
		assertTrue(parsed.getQuests().containsKey("Dragon Slayer II"));
	}
}
