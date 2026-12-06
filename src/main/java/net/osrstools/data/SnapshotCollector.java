package net.osrstools.data;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.osrstools.OsrsToolsConfig;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.Experience;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.osrstools.data.CollectionLogData.Category;
import net.osrstools.data.CollectionLogData.RecentItem;

@Slf4j
@Singleton
public class SnapshotCollector
{
	private final Client client;
	private final OsrsToolsConfig config;
	private final CollectionLogCache collectionLogCache;
	private final GeOfferCache geOfferCache;

	@Inject
	public SnapshotCollector(
		Client client,
		OsrsToolsConfig config,
		CollectionLogCache collectionLogCache,
		GeOfferCache geOfferCache)
	{
		this.client = client;
		this.config = config;
		this.collectionLogCache = collectionLogCache;
		this.geOfferCache = geOfferCache;
	}

	public boolean canCollect()
	{
		return client.getGameState() == GameState.LOGGED_IN && client.getLocalPlayer() != null;
	}

	/** Light snapshot for the sidebar (no quest enum walk). */
	public AccountSnapshot collectForPanel()
	{
		if (!canCollect())
		{
			return null;
		}

		AccountSnapshot snapshot = baseSnapshot(true);
		snapshot.setLocation(location());
		return snapshot;
	}

	/** Clipboard fallback; respects include-quests / include-equipment toggles. */
	public AccountSnapshot collectForClipboard()
	{
		if (!canCollect())
		{
			return null;
		}

		AccountSnapshot snapshot = baseSnapshot(true);
		snapshot.setLocation(location());

		if (config.includeQuests())
		{
			snapshot.setQuests(quests());
		}

		if (config.includeEquipment())
		{
			snapshot.setEquipment(equipment());
		}

		return snapshot;
	}

	/** Slim body for the opt-in site POST. Always includes quests. */
	public SiteSnapshot collectForSite()
	{
		if (!canCollect())
		{
			return null;
		}

		SiteSnapshot snapshot = new SiteSnapshot();
		snapshot.setCapturedAt(Instant.now().toString());
		snapshot.setPlayer(sitePlayer());
		snapshot.setSkills(siteSkills());
		snapshot.setQuests(quests());
		return snapshot;
	}

	/**
	 * Query string for /tools/gear-dps-calculator ({@code e=} worn ids + {@code lv=} combat levels).
	 * Returns empty string when logged out / nothing useful to send.
	 */
	public String collectGearDpsQuery()
	{
		if (!canCollect())
		{
			return null;
		}
		return GearDpsLink.buildQuery(
			equipment(),
			client.getRealSkillLevel(Skill.ATTACK),
			client.getRealSkillLevel(Skill.STRENGTH),
			client.getRealSkillLevel(Skill.RANGED),
			client.getRealSkillLevel(Skill.MAGIC),
			client.getRealSkillLevel(Skill.HITPOINTS));
	}

	/**
	 * Collection-log handoff body (category totals + overview recent items from varps).
	 * Open the Collection Log once in-game if counts look stale / unsynced.
	 */
	public SiteSnapshot collectCollectionLogForSite()
	{
		if (!canCollect())
		{
			return null;
		}

		SiteSnapshot snapshot = new SiteSnapshot();
		snapshot.setKind("collection-log");
		snapshot.setCapturedAt(Instant.now().toString());
		snapshot.setPlayer(sitePlayer());
		snapshot.setQuests(null);
		snapshot.setSkills(null);
		snapshot.setCollectionLog(collectionLogData());
		return snapshot;
	}

	/**
	 * Achievement diary tier completion + live skill levels for the diary tracker.
	 * Most regions use {@code *_DIARY_*_COMPLETE} varbits; Karamja easy/med/hard use task counts.
	 */
	public SiteSnapshot collectDiariesForSite()
	{
		if (!canCollect())
		{
			return null;
		}

		SiteSnapshot snapshot = new SiteSnapshot();
		snapshot.setKind("diaries");
		snapshot.setCapturedAt(Instant.now().toString());
		snapshot.setPlayer(sitePlayer());
		snapshot.setQuests(null);
		snapshot.setSkills(siteSkills());
		snapshot.setDiaries(diaryCompletions());
		return snapshot;
	}

	/**
	 * Grand Exchange live slots + completions recorded while the plugin was running.
	 */
	public SiteSnapshot collectGeForSite()
	{
		if (!canCollect())
		{
			return null;
		}

		SiteSnapshot snapshot = new SiteSnapshot();
		snapshot.setKind("ge");
		snapshot.setCapturedAt(Instant.now().toString());
		snapshot.setPlayer(sitePlayer());
		snapshot.setQuests(null);
		snapshot.setSkills(null);
		snapshot.setGe(geOfferCache.snapshot());
		return snapshot;
	}

	private Map<String, Map<String, Boolean>> diaryCompletions()
	{
		Map<String, Map<String, Boolean>> out = new LinkedHashMap<>();
		out.put("ardougne", tiers(
			VarbitID.ARDOUGNE_DIARY_EASY_COMPLETE,
			VarbitID.ARDOUGNE_DIARY_MEDIUM_COMPLETE,
			VarbitID.ARDOUGNE_DIARY_HARD_COMPLETE,
			VarbitID.ARDOUGNE_DIARY_ELITE_COMPLETE));
		out.put("desert", tiers(
			VarbitID.DESERT_DIARY_EASY_COMPLETE,
			VarbitID.DESERT_DIARY_MEDIUM_COMPLETE,
			VarbitID.DESERT_DIARY_HARD_COMPLETE,
			VarbitID.DESERT_DIARY_ELITE_COMPLETE));
		out.put("falador", tiers(
			VarbitID.FALADOR_DIARY_EASY_COMPLETE,
			VarbitID.FALADOR_DIARY_MEDIUM_COMPLETE,
			VarbitID.FALADOR_DIARY_HARD_COMPLETE,
			VarbitID.FALADOR_DIARY_ELITE_COMPLETE));
		out.put("fremennik", tiers(
			VarbitID.FREMENNIK_DIARY_EASY_COMPLETE,
			VarbitID.FREMENNIK_DIARY_MEDIUM_COMPLETE,
			VarbitID.FREMENNIK_DIARY_HARD_COMPLETE,
			VarbitID.FREMENNIK_DIARY_ELITE_COMPLETE));
		out.put("kandarin", tiers(
			VarbitID.KANDARIN_DIARY_EASY_COMPLETE,
			VarbitID.KANDARIN_DIARY_MEDIUM_COMPLETE,
			VarbitID.KANDARIN_DIARY_HARD_COMPLETE,
			VarbitID.KANDARIN_DIARY_ELITE_COMPLETE));
		out.put("karamja", karamjaTiers());
		out.put("kourend", tiers(
			VarbitID.KOUREND_DIARY_EASY_COMPLETE,
			VarbitID.KOUREND_DIARY_MEDIUM_COMPLETE,
			VarbitID.KOUREND_DIARY_HARD_COMPLETE,
			VarbitID.KOUREND_DIARY_ELITE_COMPLETE));
		out.put("lumbridge", tiers(
			VarbitID.LUMBRIDGE_DIARY_EASY_COMPLETE,
			VarbitID.LUMBRIDGE_DIARY_MEDIUM_COMPLETE,
			VarbitID.LUMBRIDGE_DIARY_HARD_COMPLETE,
			VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE));
		out.put("morytania", tiers(
			VarbitID.MORYTANIA_DIARY_EASY_COMPLETE,
			VarbitID.MORYTANIA_DIARY_MEDIUM_COMPLETE,
			VarbitID.MORYTANIA_DIARY_HARD_COMPLETE,
			VarbitID.MORYTANIA_DIARY_ELITE_COMPLETE));
		out.put("varrock", tiers(
			VarbitID.VARROCK_DIARY_EASY_COMPLETE,
			VarbitID.VARROCK_DIARY_MEDIUM_COMPLETE,
			VarbitID.VARROCK_DIARY_HARD_COMPLETE,
			VarbitID.VARROCK_DIARY_ELITE_COMPLETE));
		out.put("western", tiers(
			VarbitID.WESTERN_DIARY_EASY_COMPLETE,
			VarbitID.WESTERN_DIARY_MEDIUM_COMPLETE,
			VarbitID.WESTERN_DIARY_HARD_COMPLETE,
			VarbitID.WESTERN_DIARY_ELITE_COMPLETE));
		out.put("wilderness", tiers(
			VarbitID.WILDERNESS_DIARY_EASY_COMPLETE,
			VarbitID.WILDERNESS_DIARY_MEDIUM_COMPLETE,
			VarbitID.WILDERNESS_DIARY_HARD_COMPLETE,
			VarbitID.WILDERNESS_DIARY_ELITE_COMPLETE));
		return out;
	}

	private Map<String, Boolean> tiers(int easy, int medium, int hard, int elite)
	{
		Map<String, Boolean> map = new LinkedHashMap<>();
		map.put("easy", client.getVarbitValue(easy) > 0);
		map.put("medium", client.getVarbitValue(medium) > 0);
		map.put("hard", client.getVarbitValue(hard) > 0);
		map.put("elite", client.getVarbitValue(elite) > 0);
		return map;
	}

	/** Karamja lacks easy/med/hard COMPLETE varbits — use task counts (wiki totals). */
	private Map<String, Boolean> karamjaTiers()
	{
		Map<String, Boolean> map = new LinkedHashMap<>();
		map.put("easy", client.getVarbitValue(VarbitID.KARAMJA_EASY_COUNT) >= 10);
		map.put("medium", client.getVarbitValue(VarbitID.KARAMJA_MED_COUNT) >= 19);
		map.put("hard", client.getVarbitValue(VarbitID.KARAMJA_HARD_COUNT) >= 10);
		map.put("elite", client.getVarbitValue(VarbitID.KARAMJA_DIARY_ELITE_COMPLETE) > 0
			|| client.getVarbitValue(VarbitID.KARAMJA_ELITE_COUNT) >= 5);
		return map;
	}

	private CollectionLogData collectionLogData()
	{
		// One last scrape in case the log is open right as they click Send.
		collectionLogCache.scrapeIfOpen();

		CollectionLogData log = new CollectionLogData();
		log.setUnique(client.getVarpValue(VarPlayerID.COLLECTION_COUNT));
		log.setUniqueMax(client.getVarpValue(VarPlayerID.COLLECTION_COUNT_MAX));
		log.setHighscoresCount(client.getVarpValue(VarPlayerID.COLLECTION_COUNT_HIGHSCORES));
		log.setUnsynced(client.getVarpValue(VarPlayerID.COLLECTION_COUNT_UNSYNCED));

		log.getCategories().put("bosses", category(
			VarPlayerID.COLLECTION_COUNT_BOSSES,
			VarPlayerID.COLLECTION_COUNT_BOSSES_MAX));
		log.getCategories().put("raids", category(
			VarPlayerID.COLLECTION_COUNT_RAIDS,
			VarPlayerID.COLLECTION_COUNT_RAIDS_MAX));
		log.getCategories().put("clues", category(
			VarPlayerID.COLLECTION_COUNT_CLUES,
			VarPlayerID.COLLECTION_COUNT_CLUES_MAX));
		log.getCategories().put("minigames", category(
			VarPlayerID.COLLECTION_COUNT_MINIGAMES,
			VarPlayerID.COLLECTION_COUNT_MINIGAMES_MAX));
		log.getCategories().put("other", category(
			VarPlayerID.COLLECTION_COUNT_OTHER,
			VarPlayerID.COLLECTION_COUNT_OTHER_MAX));

		final int[] itemVarps = {
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM0,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM1,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM2,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM3,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM4,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM5,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM6,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM7,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM8,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM9,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM10,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM11,
		};
		final int[] dateVarps = {
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM0_DATE,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM1_DATE,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM2_DATE,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM3_DATE,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM4_DATE,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM5_DATE,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM6_DATE,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM7_DATE,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM8_DATE,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM9_DATE,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM10_DATE,
			VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM11_DATE,
		};

		for (int i = 0; i < itemVarps.length; i++)
		{
			int itemId = client.getVarpValue(itemVarps[i]);
			if (itemId <= 0)
			{
				continue;
			}
			RecentItem recent = new RecentItem();
			recent.setItemId(itemId);
			recent.setName(itemName(itemId));
			int date = client.getVarpValue(dateVarps[i]);
			if (date > 0)
			{
				recent.setDateVarp(date);
			}
			log.getRecent().add(recent);
		}

		for (CollectionLogCache.ObtainedItem row : collectionLogCache.snapshotItems())
		{
			CollectionLogData.Item item = new CollectionLogData.Item();
			item.setItemId(row.getItemId());
			item.setName(row.getName());
			item.setQuantity(row.getQuantity());
			item.setPage(row.getPage());
			item.setCategory(row.getCategory());
			log.getItems().add(item);
		}
		log.setPagesBrowsed(collectionLogCache.pagesSeen());
		log.setPageCounts(collectionLogCache.pageCounts());

		return log;
	}

	private String itemName(int itemId)
	{
		return collectionLogCache.resolveName(itemId);
	}

	private Category category(int obtainedVarp, int totalVarp)
	{
		Category category = new Category();
		category.setObtained(client.getVarpValue(obtainedVarp));
		category.setTotal(client.getVarpValue(totalVarp));
		return category;
	}

	private AccountSnapshot baseSnapshot(boolean withBoostedSkills)
	{
		AccountSnapshot snapshot = new AccountSnapshot();
		snapshot.setCapturedAt(Instant.now().toString());
		snapshot.setPlayer(playerInfo());
		snapshot.setSkills(skills(withBoostedSkills));
		return snapshot;
	}

	private AccountSnapshot.PlayerInfo playerInfo()
	{
		Player local = client.getLocalPlayer();
		AccountSnapshot.PlayerInfo info = new AccountSnapshot.PlayerInfo();
		info.setName(local != null ? local.getName() : null);
		info.setAccountType(AccountType.fromVarbit(client.getVarbitValue(OsrsToolsVars.ACCOUNT_TYPE)));
		info.setQuestPoints(client.getVarpValue(VarPlayerID.QP));

		int attack = client.getRealSkillLevel(Skill.ATTACK);
		int strength = client.getRealSkillLevel(Skill.STRENGTH);
		int defence = client.getRealSkillLevel(Skill.DEFENCE);
		int hitpoints = client.getRealSkillLevel(Skill.HITPOINTS);
		int magic = client.getRealSkillLevel(Skill.MAGIC);
		int ranged = client.getRealSkillLevel(Skill.RANGED);
		int prayer = client.getRealSkillLevel(Skill.PRAYER);
		info.setCombatLevel(Experience.getCombatLevel(attack, strength, defence, hitpoints, magic, ranged, prayer));

		int total = 0;
		for (Skill skill : Skill.values())
		{
			total += client.getRealSkillLevel(skill);
		}
		info.setTotalLevel(total);
		return info;
	}

	private SiteSnapshot.Player sitePlayer()
	{
		Player local = client.getLocalPlayer();
		SiteSnapshot.Player info = new SiteSnapshot.Player();
		info.setName(local != null ? local.getName() : null);
		info.setAccountType(AccountType.fromVarbit(client.getVarbitValue(OsrsToolsVars.ACCOUNT_TYPE)));
		info.setQuestPoints(client.getVarpValue(VarPlayerID.QP));
		return info;
	}

	private Map<String, AccountSnapshot.SkillInfo> skills(boolean includeBoosted)
	{
		Map<String, AccountSnapshot.SkillInfo> skills = new LinkedHashMap<>();
		for (Skill skill : Skill.values())
		{
			AccountSnapshot.SkillInfo info = new AccountSnapshot.SkillInfo();
			info.setLevel(client.getRealSkillLevel(skill));
			info.setXp(client.getSkillExperience(skill));
			if (includeBoosted)
			{
				info.setBoosted(client.getBoostedSkillLevel(skill));
			}
			skills.put(skill.getName(), info);
		}
		return skills;
	}

	private Map<String, SiteSnapshot.Skill> siteSkills()
	{
		Map<String, SiteSnapshot.Skill> skills = new LinkedHashMap<>();
		for (Skill skill : Skill.values())
		{
			SiteSnapshot.Skill info = new SiteSnapshot.Skill();
			info.setLevel(client.getRealSkillLevel(skill));
			info.setXp(client.getSkillExperience(skill));
			skills.put(skill.getName(), info);
		}
		return skills;
	}

	private Map<String, String> quests()
	{
		Map<String, String> quests = new LinkedHashMap<>();
		for (Quest quest : Quest.values())
		{
			try
			{
				quests.put(quest.getName(), quest.getState(client).name());
			}
			catch (Exception ex)
			{
				log.debug("Could not read quest {}", quest, ex);
			}
		}
		return quests;
	}

	private Map<String, AccountSnapshot.EquipmentItem> equipment()
	{
		Map<String, AccountSnapshot.EquipmentItem> worn = new LinkedHashMap<>();
		ItemContainer container = client.getItemContainer(InventoryID.WORN);
		if (container == null)
		{
			return worn;
		}

		for (EquipmentInventorySlot slot : EquipmentInventorySlot.values())
		{
			if (slot == EquipmentInventorySlot.ARMS
				|| slot == EquipmentInventorySlot.HAIR
				|| slot == EquipmentInventorySlot.JAW)
			{
				continue;
			}

			Item item = container.getItem(slot.getSlotIdx());
			if (item == null || item.getId() <= 0)
			{
				continue;
			}
			AccountSnapshot.EquipmentItem info = new AccountSnapshot.EquipmentItem();
			info.setId(item.getId());
			info.setQuantity(item.getQuantity());
			worn.put(slot.name(), info);
		}
		return worn;
	}

	private AccountSnapshot.TileLocation location()
	{
		Player local = client.getLocalPlayer();
		if (local == null)
		{
			return null;
		}
		WorldPoint point = local.getWorldLocation();
		AccountSnapshot.TileLocation location = new AccountSnapshot.TileLocation();
		location.setX(point.getX());
		location.setY(point.getY());
		location.setPlane(point.getPlane());
		return location;
	}
}
