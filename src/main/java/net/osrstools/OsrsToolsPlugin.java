package net.osrstools;

import com.google.gson.Gson;
import com.google.inject.Provides;
import java.awt.Component;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.image.BufferedImage;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import javax.inject.Inject;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.osrstools.data.AccountSnapshot;
import net.osrstools.data.CollectionLogCache;
import net.osrstools.data.GeOfferCache;
import net.osrstools.data.GearDpsLink;
import net.osrstools.data.SiteSnapshot;
import net.osrstools.data.SnapshotCollector;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GrandExchangeOfferChanged;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.HotkeyListener;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.LinkBrowser;
import net.runelite.client.util.Text;
import okhttp3.OkHttpClient;

@Slf4j
@PluginDescriptor(
	name = "OSRSTools",
	description = "Opt-in send of quests, collection log, diaries, GE offers, and gear to osrstools.net",
	tags = {"osrstools", "export", "quest", "collection log", "clog", "gear", "diary", "ge", "grand exchange", "hiscores"}
)
public class OsrsToolsPlugin extends Plugin
{
	public static final String PLUGIN_VERSION = "1.0.0";

	public static final String SITE_ORIGIN = "https://www.osrstools.net";
	/** Same host as the browser (www). Apex {@code osrstools.net} 307s and breaks OkHttp POSTs. */
	public static final String API_ORIGIN = SITE_ORIGIN;

	public static final String SITE_HOME = SITE_ORIGIN + "/";
	public static final String QUESTS_URL = SITE_ORIGIN + "/tools/quest-requirements";
	public static final String DIARIES_URL = SITE_ORIGIN + "/tools/achievement-diary-tracker";
	public static final String PLAYER_LOOKUP_URL = SITE_ORIGIN + "/tools/player-lookup";
	public static final String MAP_URL = SITE_ORIGIN + "/tools/osrs-map";
	public static final String GEAR_DPS_URL = SITE_ORIGIN + "/tools/gear-dps-calculator";
	public static final String COLLECTION_LOG_URL = SITE_ORIGIN + "/tools/collection-log";
	public static final String GE_TRACKER_URL = SITE_ORIGIN + "/tools/ge-tracker";
	public static final String SUGGEST_URL = SITE_ORIGIN + "/suggest";

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private OsrsToolsConfig config;

	@Inject
	private ConfigManager configManager;

	@Inject
	private SnapshotCollector collector;

	@Inject
	private CollectionLogCache collectionLogCache;

	@Inject
	private GeOfferCache geOfferCache;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private KeyManager keyManager;

	@Inject
	private Gson gson;

	@Inject
	private OkHttpClient okHttpClient;

	private Gson prettyGson;
	private SnapshotSender sender;
	private OsrsToolsPanel panel;
	private NavigationButton navigationButton;
	private int ticksUntilRefresh;
	private String lastStatus = "";
	private boolean loggedIn;

	private final HotkeyListener copyHotkey = new HotkeyListener(() -> config.copyHotkey())
	{
		@Override
		public void hotkeyPressed()
		{
			copySnapshot();
		}
	};

	@Override
	protected void startUp()
	{
		prettyGson = gson.newBuilder().disableHtmlEscaping().setPrettyPrinting().create();
		sender = new SnapshotSender(okHttpClient, config::sendToSite);
		panel = new OsrsToolsPanel(this);
		BufferedImage icon = ImageUtil.loadImageResource(getClass(), "icon.png");
		navigationButton = NavigationButton.builder()
			.tooltip("OSRSTools")
			.icon(icon)
			.priority(5)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navigationButton);
		keyManager.registerKeyListener(copyHotkey);
		loggedIn = client.getGameState() == GameState.LOGGED_IN && client.getLocalPlayer() != null;
		refreshPanel(config.sendToSite()
			? "Log in, then use Send."
			: "Enable sending below, log in, then use Send.");
	}

	@Override
	protected void shutDown()
	{
		keyManager.unregisterKeyListener(copyHotkey);
		if (navigationButton != null)
		{
			clientToolbar.removeNavigation(navigationButton);
		}
		if (sender != null)
		{
			sender.cancelInFlightFlag();
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGGED_IN)
		{
			ticksUntilRefresh = 2;
			clientThread.invoke(geOfferCache::syncFromClient);
		}
		else if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			loggedIn = false;
			collectionLogCache.clear();
			geOfferCache.clear();
			refreshPanel("Waiting for login.");
		}
		else if (event.getGameState() == GameState.HOPPING)
		{
			loggedIn = false;
			collectionLogCache.clear();
			refreshPanel("Waiting for login.");
		}
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		// Accumulate obtained items while the Collection Log UI is open.
		collectionLogCache.scrapeIfOpen();

		if (ticksUntilRefresh <= 0)
		{
			ticksUntilRefresh = 10;
			refreshPanel(lastStatus);
			return;
		}
		ticksUntilRefresh--;
	}

	@Subscribe
	public void onGrandExchangeOfferChanged(GrandExchangeOfferChanged event)
	{
		geOfferCache.onOfferChanged(event.getSlot(), event.getOffer());
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!OsrsToolsConfig.GROUP.equals(event.getGroup()))
		{
			return;
		}
		if (OsrsToolsConfig.SEND_TO_SITE_KEY.equals(event.getKey()))
		{
			boolean enabled = config.sendToSite();
			refreshPanel(enabled
				? "Sending enabled. Use a Send button."
				: "Sending disabled. Enable it below to POST to osrstools.net.");
		}
	}

	/**
	 * Same confirmation as the plugin settings checkbox, then flips {@code sendToSite} on.
	 */
	public void promptEnableSendToSite(Component parent)
	{
		if (config.sendToSite())
		{
			refreshPanel("Sending is already enabled.");
			return;
		}

		SwingUtilities.invokeLater(() ->
		{
			int result = JOptionPane.showOptionDialog(
				parent,
				OsrsToolsConfig.SEND_TO_SITE_WARNING,
				"Are you sure?",
				JOptionPane.YES_NO_OPTION,
				JOptionPane.WARNING_MESSAGE,
				null,
				new String[]{"Yes", "No"},
				"No");
			if (result != JOptionPane.YES_OPTION)
			{
				return;
			}
			configManager.setConfiguration(
				OsrsToolsConfig.GROUP,
				OsrsToolsConfig.SEND_TO_SITE_KEY,
				true);
		});
	}

	public void sendCompletedQuests()
	{
		sendSnapshotToSite(
			() -> collector.collectForSite(),
			QUESTS_URL,
			"Sent. Opened quest checker with code ",
			"Sending quests…");
	}

	public void sendCollectionLog()
	{
		clientThread.invoke(() ->
		{
			loggedIn = collector.canCollect();
			String blocked = sender.blockReason(loggedIn);
			if (blocked != null)
			{
				refreshPanel(blocked);
				return;
			}

			if (!sender.tryBeginSend(loggedIn))
			{
				refreshPanel(sender.blockReason(loggedIn));
				return;
			}

			SiteSnapshot snapshot = collector.collectCollectionLogForSite();
			if (snapshot == null)
			{
				sender.cancelInFlightFlag();
				refreshPanel("Log in first.");
				return;
			}

			int itemCount = snapshot.getCollectionLog() != null
				&& snapshot.getCollectionLog().getItems() != null
				? snapshot.getCollectionLog().getItems().size()
				: 0;
			int pages = snapshot.getCollectionLog() != null
				? snapshot.getCollectionLog().getPagesBrowsed()
				: 0;
			String sending = itemCount > 0
				? "Sending collection log (" + itemCount + " items / " + pages + " pages)…"
				: "Sending collection log (browse pages in-game for item names)…";

			String json = gson.toJson(snapshot);
			refreshPanel(collector.collectForPanel(), sending, true);
			sender.post(json, new SnapshotSender.ResultHandler()
			{
				@Override
				public void onSuccess(String code)
				{
					String url = COLLECTION_LOG_URL + "?code=" + urlEncode(code);
					LinkBrowser.browse(url);
					String ok = itemCount > 0
						? "Sent " + itemCount + " items. Opened collection log with code " + code + "."
						: "Sent totals only — browse clog pages, then Send again. Code " + code + ".";
					clientThread.invoke(() -> refreshPanel(
						collector.collectForPanel(),
						ok,
						false));
				}

				@Override
				public void onFailure(String message)
				{
					clientThread.invoke(() -> refreshPanel(
						collector.collectForPanel(),
						message,
						false));
				}
			});
		});
	}

	public void sendDiaries()
	{
		sendSnapshotToSite(
			() -> collector.collectDiariesForSite(),
			DIARIES_URL,
			"Sent. Opened diary tracker with code ",
			"Sending diaries…");
	}

	public void sendGe()
	{
		clientThread.invoke(() ->
		{
			loggedIn = collector.canCollect();
			String blocked = sender.blockReason(loggedIn);
			if (blocked != null)
			{
				refreshPanel(blocked);
				return;
			}

			if (!sender.tryBeginSend(loggedIn))
			{
				refreshPanel(sender.blockReason(loggedIn));
				return;
			}

			SiteSnapshot snapshot = collector.collectGeForSite();
			if (snapshot == null)
			{
				sender.cancelInFlightFlag();
				refreshPanel("Log in first.");
				return;
			}

			int offers = snapshot.getGe() != null && snapshot.getGe().getOffers() != null
				? snapshot.getGe().getOffers().size()
				: 0;
			int history = snapshot.getGe() != null && snapshot.getGe().getHistory() != null
				? snapshot.getGe().getHistory().size()
				: 0;
			String sending = "Sending GE (" + offers + " open / " + history + " completed)…";

			String json = gson.toJson(snapshot);
			refreshPanel(collector.collectForPanel(), sending, true);
			sender.post(json, new SnapshotSender.ResultHandler()
			{
				@Override
				public void onSuccess(String code)
				{
					String url = GE_TRACKER_URL + "?tab=offers&code=" + urlEncode(code);
					LinkBrowser.browse(url);
					clientThread.invoke(() -> refreshPanel(
						collector.collectForPanel(),
						"Sent GE (" + offers + " open, " + history + " history). Code " + code + ".",
						false));
				}

				@Override
				public void onFailure(String message)
				{
					clientThread.invoke(() -> refreshPanel(
						collector.collectForPanel(),
						message,
						false));
				}
			});
		});
	}

	private void sendSnapshotToSite(
		java.util.function.Supplier<SiteSnapshot> collect,
		String openBaseUrl,
		String successPrefix,
		String sendingStatus)
	{
		clientThread.invoke(() ->
		{
			loggedIn = collector.canCollect();
			String blocked = sender.blockReason(loggedIn);
			if (blocked != null)
			{
				refreshPanel(blocked);
				return;
			}

			if (!sender.tryBeginSend(loggedIn))
			{
				refreshPanel(sender.blockReason(loggedIn));
				return;
			}

			SiteSnapshot snapshot = collect.get();
			if (snapshot == null)
			{
				sender.cancelInFlightFlag();
				refreshPanel("Log in first.");
				return;
			}

			String json = gson.toJson(snapshot);
			refreshPanel(collector.collectForPanel(), sendingStatus, true);
			sender.post(json, new SnapshotSender.ResultHandler()
			{
				@Override
				public void onSuccess(String code)
				{
					String url = openBaseUrl + "?code=" + urlEncode(code);
					LinkBrowser.browse(url);
					clientThread.invoke(() -> refreshPanel(
						collector.collectForPanel(),
						successPrefix + code + ".",
						false));
				}

				@Override
				public void onFailure(String message)
				{
					clientThread.invoke(() -> refreshPanel(
						collector.collectForPanel(),
						message,
						false));
				}
			});
		});
	}

	public void copySnapshot()
	{
		clientThread.invoke(() ->
		{
			AccountSnapshot snapshot = collector.collectForClipboard();
			if (snapshot == null)
			{
				refreshPanel("Log in first.");
				return;
			}

			String json = prettyGson.toJson(snapshot);
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(json), null);

			if (config.chatOnCopy())
			{
				client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", "OSRSTools snapshot copied to clipboard.", null);
			}
			refreshPanel(snapshot, "Snapshot copied to clipboard.", false);
		});
	}

	public void openPlayerLookup()
	{
		clientThread.invoke(() ->
		{
			AccountSnapshot snapshot = collector.collectForPanel();
			String url = PLAYER_LOOKUP_URL;
			if (snapshot != null && snapshot.getPlayer() != null && snapshot.getPlayer().getName() != null)
			{
				url += "?player=" + Text.toJagexName(snapshot.getPlayer().getName()).replace(' ', '+');
			}
			LinkBrowser.browse(url);
			refreshPanel(snapshot, "Opened player lookup.", false);
		});
	}

	/** Opens diary tracker with hiscores deep-link (no POST). Prefer Send diaries for completion. */
	public void openDiaryTracker()
	{
		clientThread.invoke(() ->
		{
			AccountSnapshot snapshot = collector.collectForPanel();
			String url = DIARIES_URL;
			if (snapshot != null && snapshot.getPlayer() != null && snapshot.getPlayer().getName() != null)
			{
				url += "?player=" + Text.toJagexName(snapshot.getPlayer().getName()).replace(' ', '+');
			}
			LinkBrowser.browse(url);
			refreshPanel(snapshot, "Opened diary tracker.", false);
		});
	}

	public void openMapAtTile()
	{
		clientThread.invoke(() ->
		{
			AccountSnapshot snapshot = collector.collectForPanel();
			String url = MAP_URL;
			if (snapshot != null && snapshot.getLocation() != null)
			{
				AccountSnapshot.TileLocation tile = snapshot.getLocation();
				url += "?x=" + tile.getX() + "&y=" + tile.getY() + "&plane=" + tile.getPlane();
			}
			LinkBrowser.browse(url);
			refreshPanel(snapshot, "Opened the world map at your tile.", false);
		});
	}

	/** Opens the gear DPS calculator with worn equipment ids + combat levels in the share URL. */
	public void openGearDpsWithWorn()
	{
		clientThread.invoke(() ->
		{
			String query = collector.collectGearDpsQuery();
			if (query == null)
			{
				refreshPanel("Log in first.");
				return;
			}
			String url = GearDpsLink.buildUrl(GEAR_DPS_URL, query);
			LinkBrowser.browse(url);
			AccountSnapshot snapshot = collector.collectForPanel();
			if (query.isEmpty())
			{
				refreshPanel(snapshot, "Opened gear DPS (no worn gear / all 99s — nothing to encode).", false);
			}
			else
			{
				refreshPanel(snapshot, "Opened gear DPS with your worn gear.", false);
			}
		});
	}

	public void openTool(String url)
	{
		LinkBrowser.browse(url);
		refreshPanel("Opened osrstools.net.");
	}

	boolean isSendEnabled()
	{
		return config.sendToSite();
	}

	boolean isLoggedIn()
	{
		return loggedIn;
	}

	boolean isSending()
	{
		return sender != null && sender.isInFlight();
	}

	private void refreshPanel(String status)
	{
		clientThread.invoke(() ->
		{
			loggedIn = collector.canCollect();
			refreshPanel(collector.collectForPanel(), status, isSending());
		});
	}

	private void refreshPanel(AccountSnapshot snapshot, String status, boolean sending)
	{
		loggedIn = snapshot != null;
		lastStatus = status == null ? "" : status;
		panel.showSnapshot(snapshot, lastStatus, config.sendToSite(), loggedIn, sending);
	}

	private static String urlEncode(String value)
	{
		try
		{
			return URLEncoder.encode(value, StandardCharsets.UTF_8.name());
		}
		catch (Exception ex)
		{
			return value;
		}
	}

	@Provides
	OsrsToolsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(OsrsToolsConfig.class);
	}
}
