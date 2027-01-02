package com.keida.naspsailing;

import com.keida.naspsailing.core.Lines;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.config.ConfigManager;

/**
 * How full the cargo hold is. The game only tells while it's open, so in between this goes by what the crew says and what the player puts
 * in, which is an idea from the Sailing plugin.
 */
@Singleton
class Cargo
{
	private static final String SAVED = "sailingCargo.";
	private static final List<List<Integer>> HOLDS = Lines.of("holds.txt").stream()
		.map(l -> Arrays.stream(l.split(" ")).map(Integer::parseInt).collect(Collectors.toList())).collect(Collectors.toList());
	private static final int KINDS = 7;
	/** The game marks a container it's just sent with a bit of its own. */
	private static final int CONTAINER = 0x4FFF;
	private static final int BAG = 28;
	/** Ticks to walk over to the hold and put something in. */
	private static final int PATIENCE = 8;
	private static final String CAUGHT = "Managed to hook some salvage";
	private static final String FULL = "The cargo hold is full.";
	/** What a ghost has to say. */
	private static final String GHOST = "Wooo";

	private final Client client;
	private final ConfigManager configManager;
	private final Fittings fittings;
	private final Map<Integer, Integer> counts = new HashMap<>();
	private int ticks;
	private int bag;
	private int putAt = -PATIENCE;
	private int ghostAt = -1;

	@Inject
	Cargo(Client client, ConfigManager configManager, Fittings fittings)
	{
		this.client = client;
		this.configManager = configManager;
		this.fittings = fittings;
	}

	/** For another account to read its own. */
	void reset()
	{
		counts.clear();
	}

	/** Which hold this is, counting a raft's from wood to rosewood and then the bigger boats', or -1. */
	static int kind(int id)
	{
		return id >= ObjectID.SAILING_BOAT_CARGO_HOLD_REGULAR_RAFT && id <= ObjectID.SAILING_BOAT_CARGO_HOLD_ROSEWOOD_LARGE
			? (id - ObjectID.SAILING_BOAT_CARGO_HOLD_REGULAR_RAFT) / 2 : HOLDS.get(0).contains(id) ? HOLDS.get(0).indexOf(id) / 2 : -1;
	}

	/** From 1 for wood to 7 for rosewood, or 0 if it isn't one. */
	static int tier(int id)
	{
		return kind(id) < 0 ? 0 : kind(id) % KINDS + 1;
	}

	/** How much fits in this boat's hold, or 0 without one. */
	int getRoom()
	{
		GameObject hold = fittings.getHold();
		int kind = hold == null ? -1 : kind(hold.getId());
		return kind < 0 ? 0 : HOLDS.get(1).get(kind);
	}

	/** How much is in it, or -1 if it hasn't been opened yet. */
	int getCount()
	{
		return counts.computeIfAbsent(slot(), s ->
		{
			Integer before = configManager.getRSProfileConfiguration(SailingConfig.GROUP, SAVED + s, Integer.class);
			return before == null ? -1 : before;
		});
	}

	boolean isFull()
	{
		return getRoom() > 0 && getCount() >= getRoom();
	}

	private int slot()
	{
		return client.getVarbitValue(VarbitID.SAILING_LAST_PERSONAL_BOAT_BOARDED);
	}

	private void set(int count)
	{
		int now = Math.max(0, getRoom() > 0 ? Math.min(getRoom(), count) : count);
		if (now != getCount())
		{
			counts.put(slot(), now);
			configManager.setRSProfileConfiguration(SailingConfig.GROUP, SAVED + slot(), now);
		}
	}

	/** Call with everything that's in a container when it changes. @param crates courier tasks' own crates, which don't take up room */
	void read(int container, Item[] items, Map<Integer, ?> crates)
	{
		int boat = (container & CONTAINER) - InventoryID.SAILING_BOAT_1_CARGOHOLD;
		if (boat >= 0 && boat < InventoryID.SAILING_BOAT_5_CARGOHOLD - InventoryID.SAILING_BOAT_1_CARGOHOLD + 1 && boat + 1 == slot())
		{
			set(Arrays.stream(items).filter(i -> i.getId() > 0 && !crates.containsKey(i.getId())).mapToInt(Item::getQuantity).sum());
			putAt = -PATIENCE;
		}
	}

	/** What one of the crew says. @return whether it's that there's no more room */
	boolean hear(String text)
	{
		if (text.startsWith(CAUGHT) && getCount() >= 0)
		{
			set(getCount() + 1);
		}
		ghostAt = text.startsWith(GHOST) ? ticks : ghostAt;
		if (text.startsWith(FULL) && getRoom() > 0)
		{
			set(getRoom());
		}
		return text.startsWith(FULL);
	}

	/** XP right after the ghost says something is for salvage. */
	void onXp()
	{
		if (ghostAt == ticks && getCount() >= 0)
		{
			set(getCount() + 1);
			ghostAt = -1;
		}
	}

	/** Call when the player clicks the hold to put things in without opening it. */
	void onPut()
	{
		putAt = ticks;
	}

	/** Call once a tick. */
	void onTick()
	{
		ticks++;
		int now = countSalvage();
		if (now < bag && ticks - putAt < PATIENCE && getCount() >= 0)
		{
			set(getCount() + bag - now);
			putAt = -PATIENCE;
		}
		bag = now;
	}

	static boolean isSalvage(int item)
	{
		return item >= ItemID.SAILING_SMALL_SHIPWRECK_SALVAGE && item <= ItemID.SAILING_MERCHANT_SHIPWRECK_SALVAGE;
	}

	private Item[] bag()
	{
		ItemContainer held = client.getItemContainer(InventoryID.INV);
		return held == null ? new Item[0] : held.getItems();
	}

	/** How much salvage the player is carrying. */
	int countSalvage()
	{
		return (int) Arrays.stream(bag()).filter(i -> isSalvage(i.getId())).count();
	}

	/** Whether there's no room in the inventory for more salvage. */
	boolean isBagFull()
	{
		return countSalvage() > 0 && Arrays.stream(bag()).filter(i -> i.getId() > 0).count() >= BAG;
	}
}
