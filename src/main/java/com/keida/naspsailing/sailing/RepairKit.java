package com.keida.naspsailing.sailing;

import com.keida.naspsailing.core.Supply;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.gameval.ItemID;

/** What mends a boat, weakest first. How much each one mends is from the OSRS Wiki. */
public enum RepairKit
{
	WOODEN(ItemID.BOAT_REPAIR_KIT, "repair kit", 5),
	OAK(ItemID.BOAT_REPAIR_KIT_OAK, "oak repair kit", 10),
	TEAK(ItemID.BOAT_REPAIR_KIT_TEAK, "teak repair kit", 20),
	MAHOGANY(ItemID.BOAT_REPAIR_KIT_MAHOGANY, "mahogany repair kit", 30),
	CAMPHOR(ItemID.BOAT_REPAIR_KIT_CAMPHOR, "camphor repair kit", 40),
	IRONWOOD(ItemID.BOAT_REPAIR_KIT_IRONWOOD, "ironwood repair kit", 45),
	ROSEWOOD(ItemID.BOAT_REPAIR_KIT_ROSEWOOD, "rosewood repair kit", 50);

	private final int itemId;
	private final String name;
	private final int mends;

	RepairKit(int itemId, String name, int mends)
	{
		this.itemId = itemId;
		this.name = name;
		this.mends = mends;
	}

	/** The strongest one the player has that doesn't go to waste, or else the weakest, or null without any. */
	public static RepairKit best(Map<Integer, Integer> have, int damage)
	{
		RepairKit best = null;
		for (RepairKit kit : values())
		{
			if (have.getOrDefault(kit.itemId, 0) > 0 && (best == null || kit.mends <= damage))
			{
				best = kit;
			}
		}
		return best;
	}

	/** Kits to take out of the bank to mend the rest of the damage, counting any already carried, or null if there's nothing to fetch. */
	public static Supply fetch(Map<Integer, Integer> bag, Map<Integer, Integer> bank, int damage)
	{
		int left = damage - Arrays.stream(values()).mapToInt(k -> k.mends * bag.getOrDefault(k.itemId, 0)).sum();
		RepairKit kit = left <= 0 ? null : best(bank, left);
		if (kit == null)
		{
			return null;
		}
		int more = Math.min((left + kit.mends - 1) / kit.mends, bank.get(kit.itemId));
		return new Supply(kit.itemId, kit.name, bag.getOrDefault(kit.itemId, 0) + more);
	}

	public static Set<Integer> items()
	{
		return Arrays.stream(values()).map(k -> k.itemId).collect(Collectors.toSet());
	}

	public int getItemId()
	{
		return itemId;
	}

	public String getName()
	{
		return name;
	}

	public int getMends()
	{
		return mends;
	}
}
