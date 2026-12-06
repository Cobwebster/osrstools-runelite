package net.osrstools.data;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/** Live GE slots + completed offers accumulated while the plugin is running. */
@Data
public class GeData
{
	private List<Offer> offers = new ArrayList<>();
	private List<HistoryEntry> history = new ArrayList<>();
	private int historyCap;

	@Data
	public static class Offer
	{
		private int slot;
		private int itemId;
		private String name;
		/** {@code buy} or {@code sell}. */
		private String side;
		private String state;
		private int quantity;
		private int totalQuantity;
		/** Offer price per item. */
		private long price;
		private long spent;
	}

	@Data
	public static class HistoryEntry
	{
		private String id;
		private int itemId;
		private String name;
		/** {@code buy} or {@code sell}. */
		private String side;
		private int quantity;
		/** Average unit price (spent / quantity when available). */
		private long price;
		private long spent;
		private long ts;
		private String state;
		private int slot;
	}
}
