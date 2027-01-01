package com.keida.nasp;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;

/** What's in the player's rune pouch. */
final class RunePouch
{
	static final List<Integer> ITEMS = List.of(ItemID.DIVINE_RUNE_POUCH, ItemID.DIVINE_RUNE_POUCH_TROUVER, ItemID.BH_RUNE_POUCH, ItemID.BH_RUNE_POUCH_TROUVER);
	/** What's in each slot, and how many. */
	private static final int[][] SLOTS = {{VarbitID.RUNE_POUCH_TYPE_1, VarbitID.RUNE_POUCH_QUANTITY_1}, {VarbitID.RUNE_POUCH_TYPE_2, VarbitID.RUNE_POUCH_QUANTITY_2},
		{VarbitID.RUNE_POUCH_TYPE_3, VarbitID.RUNE_POUCH_QUANTITY_3}, {VarbitID.RUNE_POUCH_TYPE_4, VarbitID.RUNE_POUCH_QUANTITY_4},
		{VarbitID.RUNE_POUCH_TYPE_5, VarbitID.RUNE_POUCH_QUANTITY_5}, {VarbitID.RUNE_POUCH_TYPE_6, VarbitID.RUNE_POUCH_QUANTITY_6}};

	private RunePouch()
	{
	}

	static Map<Integer, Integer> contents(Client client)
	{
		Map<Integer, Integer> runes = new HashMap<>();
		EnumComposition kinds = client.getEnum(EnumID.RUNEPOUCH_RUNE);
		for (int[] slot : kinds == null ? new int[0][] : SLOTS)
		{
			int kind = client.getVarbitValue(slot[0]);
			if (kind != 0)
			{
				runes.merge(kinds.getIntValue(kind), client.getVarbitValue(slot[1]), Integer::sum);
			}
		}
		return runes;
	}
}
