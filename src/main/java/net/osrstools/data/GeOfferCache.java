package net.osrstools.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GrandExchangeOffer;
import net.runelite.api.GrandExchangeOfferState;
import net.runelite.client.game.ItemManager;

/**
 * Tracks live GE offers and appends completions (bought/sold/partial cancel)
 * while the plugin is running. History is session-scoped (cleared on logout).
 */
@Slf4j
@Singleton
public class GeOfferCache
{
	public static final int HISTORY_CAP = 200;

	private final Client client;
	private final ItemManager itemManager;

	private final GrandExchangeOffer[] lastOffers = new GrandExchangeOffer[8];
	private final List<GeData.HistoryEntry> history = Collections.synchronizedList(new ArrayList<>());

	@Inject
	GeOfferCache(Client client, ItemManager itemManager)
	{
		this.client = client;
		this.itemManager = itemManager;
	}

	public void clear()
	{
		synchronized (lastOffers)
		{
			for (int i = 0; i < lastOffers.length; i++)
			{
				lastOffers[i] = null;
			}
		}
		history.clear();
	}

	public int historySize()
	{
		return history.size();
	}

	/** Refresh slot snapshots from the client (login / send). */
	public void syncFromClient()
	{
		GrandExchangeOffer[] offers = client.getGrandExchangeOffers();
		if (offers == null)
		{
			return;
		}
		for (int slot = 0; slot < Math.min(offers.length, lastOffers.length); slot++)
		{
			onOfferChanged(slot, offers[slot]);
		}
	}

	public void onOfferChanged(int slot, GrandExchangeOffer offer)
	{
		if (slot < 0 || slot >= lastOffers.length)
		{
			return;
		}

		GrandExchangeOffer prev;
		synchronized (lastOffers)
		{
			prev = lastOffers[slot];
			lastOffers[slot] = offer;
		}

		if (offer == null || offer.getState() == GrandExchangeOfferState.EMPTY)
		{
			return;
		}

		if (isFinished(offer) && !isFinished(prev) && offer.getQuantitySold() > 0)
		{
			appendHistory(slot, offer);
		}
	}

	public GeData snapshot()
	{
		syncFromClient();

		GeData data = new GeData();
		data.setHistoryCap(HISTORY_CAP);

		GrandExchangeOffer[] offers = client.getGrandExchangeOffers();
		if (offers != null)
		{
			for (int slot = 0; slot < offers.length; slot++)
			{
				GrandExchangeOffer offer = offers[slot];
				if (offer == null || offer.getState() == GrandExchangeOfferState.EMPTY || offer.getItemId() <= 0)
				{
					continue;
				}
				data.getOffers().add(toOffer(slot, offer));
			}
		}

		synchronized (history)
		{
			data.getHistory().addAll(history);
		}
		return data;
	}

	private void appendHistory(int slot, GrandExchangeOffer offer)
	{
		GeData.HistoryEntry entry = new GeData.HistoryEntry();
		int qty = offer.getQuantitySold();
		long spent = offer.getSpent();
		long unit = qty > 0 ? spent / qty : offer.getPrice();

		entry.setId(slot + "-" + offer.getItemId() + "-" + offer.getState().name() + "-" + qty + "-" + spent + "-" + System.currentTimeMillis());
		entry.setItemId(offer.getItemId());
		entry.setName(resolveName(offer.getItemId()));
		entry.setSide(isBuy(offer.getState()) ? "buy" : "sell");
		entry.setQuantity(qty);
		entry.setPrice(unit);
		entry.setSpent(spent);
		entry.setTs(System.currentTimeMillis());
		entry.setState(offer.getState().name());
		entry.setSlot(slot);

		synchronized (history)
		{
			history.add(0, entry);
			while (history.size() > HISTORY_CAP)
			{
				history.remove(history.size() - 1);
			}
		}
		log.debug("GE history +{} {} x{} @ {}", entry.getSide(), entry.getName(), qty, unit);
	}

	private GeData.Offer toOffer(int slot, GrandExchangeOffer offer)
	{
		GeData.Offer row = new GeData.Offer();
		row.setSlot(slot);
		row.setItemId(offer.getItemId());
		row.setName(resolveName(offer.getItemId()));
		row.setSide(isBuy(offer.getState()) ? "buy" : "sell");
		row.setState(offer.getState().name());
		row.setQuantity(offer.getQuantitySold());
		row.setTotalQuantity(offer.getTotalQuantity());
		row.setPrice(offer.getPrice());
		row.setSpent(offer.getSpent());
		return row;
	}

	private static boolean isFinished(GrandExchangeOffer offer)
	{
		if (offer == null)
		{
			return false;
		}
		GrandExchangeOfferState state = offer.getState();
		return state == GrandExchangeOfferState.BOUGHT
			|| state == GrandExchangeOfferState.SOLD
			|| state == GrandExchangeOfferState.CANCELLED_BUY
			|| state == GrandExchangeOfferState.CANCELLED_SELL;
	}

	private static boolean isBuy(GrandExchangeOfferState state)
	{
		return state == GrandExchangeOfferState.BUYING
			|| state == GrandExchangeOfferState.BOUGHT
			|| state == GrandExchangeOfferState.CANCELLED_BUY;
	}

	private String resolveName(int itemId)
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
}
