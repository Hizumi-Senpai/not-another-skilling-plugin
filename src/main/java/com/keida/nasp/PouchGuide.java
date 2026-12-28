package com.keida.nasp;

import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.Revival;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.gameval.InterfaceID.Bankside;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;

/** Gets the runes for Resurrect Crops into the rune pouch at the bank: with one of the player's own loadouts if one has them, or else by hand. */
class PouchGuide
{
	enum Step
	{
		OPEN("Configure your rune pouch"),
		LOAD("Load the marked one"),
		EMPTY("Bank these runes first"),
		FILL("Take out the marked runes");

		final String text;

		Step(String text)
		{
			this.text = text;
		}
	}

	/** What's in each slot of the pouch, and how many. */
	private static final int[][] SLOTS = {{VarbitID.RUNE_POUCH_TYPE_1, VarbitID.RUNE_POUCH_QUANTITY_1}, {VarbitID.RUNE_POUCH_TYPE_2, VarbitID.RUNE_POUCH_QUANTITY_2},
		{VarbitID.RUNE_POUCH_TYPE_3, VarbitID.RUNE_POUCH_QUANTITY_3}, {VarbitID.RUNE_POUCH_TYPE_4, VarbitID.RUNE_POUCH_QUANTITY_4},
		{VarbitID.RUNE_POUCH_TYPE_5, VarbitID.RUNE_POUCH_QUANTITY_5}, {VarbitID.RUNE_POUCH_TYPE_6, VarbitID.RUNE_POUCH_QUANTITY_6}};
	/** The saved loadouts, from top to bottom, and the button that loads each. */
	private static final int[] LOADOUTS = {Bankside.RUNEPOUCH_LOADOUT_A, Bankside.RUNEPOUCH_LOADOUT_B, Bankside.RUNEPOUCH_LOADOUT_C, Bankside.RUNEPOUCH_LOADOUT_D,
		Bankside.RUNEPOUCH_LOADOUT_E, Bankside.RUNEPOUCH_LOADOUT_F, Bankside.RUNEPOUCH_LOADOUT_G, Bankside.RUNEPOUCH_LOADOUT_H, Bankside.RUNEPOUCH_LOADOUT_I,
		Bankside.RUNEPOUCH_LOADOUT_J};
	private static final int[] BUTTONS = {Bankside.RUNEPOUCH_LOAD_A, Bankside.RUNEPOUCH_LOAD_B, Bankside.RUNEPOUCH_LOAD_C, Bankside.RUNEPOUCH_LOAD_D,
		Bankside.RUNEPOUCH_LOAD_E, Bankside.RUNEPOUCH_LOAD_F, Bankside.RUNEPOUCH_LOAD_G, Bankside.RUNEPOUCH_LOAD_H, Bankside.RUNEPOUCH_LOAD_I, Bankside.RUNEPOUCH_LOAD_J};
	/** Stands for an amount the game keeps in pieces, so it can't be read. */
	private static final int UNKNOWN = -1;
	/** How many of each rune a loadout asks for. */
	private static final int[][] AMOUNTS = {
		{VarbitID.RUNE_POUCH_LOADOUT_A_CAP1, VarbitID.RUNE_POUCH_LOADOUT_A_CAP2, VarbitID.RUNE_POUCH_LOADOUT_A_CAP3, VarbitID.RUNE_POUCH_LOADOUT_A_CAP4},
		{VarbitID.RUNE_POUCH_LOADOUT_B_CAP1, VarbitID.RUNE_POUCH_LOADOUT_B_CAP2, VarbitID.RUNE_POUCH_LOADOUT_B_CAP3, VarbitID.RUNE_POUCH_LOADOUT_B_CAP4},
		{VarbitID.RUNE_POUCH_LOADOUT_C_CAP1, VarbitID.RUNE_POUCH_LOADOUT_C_CAP2, VarbitID.RUNE_POUCH_LOADOUT_C_CAP3, VarbitID.RUNE_POUCH_LOADOUT_C_CAP4},
		{VarbitID.RUNE_POUCH_LOADOUT_D_CAP1, VarbitID.RUNE_POUCH_LOADOUT_D_CAP2, UNKNOWN, VarbitID.RUNE_POUCH_LOADOUT_D_CAP4},
		{VarbitID.RUNE_POUCH_LOADOUT_E_CAP1, VarbitID.RUNE_POUCH_LOADOUT_E_CAP2, VarbitID.RUNE_POUCH_LOADOUT_E_CAP3, VarbitID.RUNE_POUCH_LOADOUT_E_CAP4},
		{VarbitID.RUNE_POUCH_LOADOUT_F_CAP1, VarbitID.RUNE_POUCH_LOADOUT_F_CAP2, VarbitID.RUNE_POUCH_LOADOUT_F_CAP3, VarbitID.RUNE_POUCH_LOADOUT_F_CAP4},
		{VarbitID.RUNE_POUCH_LOADOUT_G_CAP1, VarbitID.RUNE_POUCH_LOADOUT_G_CAP2, VarbitID.RUNE_POUCH_LOADOUT_G_CAP3, VarbitID.RUNE_POUCH_LOADOUT_G_CAP4},
		{VarbitID.RUNE_POUCH_LOADOUT_H_CAP1, VarbitID.RUNE_POUCH_LOADOUT_H_CAP2, UNKNOWN, VarbitID.RUNE_POUCH_LOADOUT_H_CAP4},
		{VarbitID.RUNE_POUCH_LOADOUT_I_CAP1, VarbitID.RUNE_POUCH_LOADOUT_I_CAP2, VarbitID.RUNE_POUCH_LOADOUT_I_CAP3, VarbitID.RUNE_POUCH_LOADOUT_I_CAP4},
		{VarbitID.RUNE_POUCH_LOADOUT_J_CAP1, VarbitID.RUNE_POUCH_LOADOUT_J_CAP2, VarbitID.RUNE_POUCH_LOADOUT_J_CAP3, VarbitID.RUNE_POUCH_LOADOUT_J_CAP4}};

	private final Client client;
	/** What to do now, or null if there's nothing. */
	private Step step;
	/** Which loadout to load, counted from 0. */
	private int loadout;
	private Packing fill;

	PouchGuide(Client client)
	{
		this.client = client;
	}

	Step getStep()
	{
		return step;
	}

	int getLoadout()
	{
		return loadout;
	}

	int getButton()
	{
		return BUTTONS[loadout];
	}

	/** The runes to take out while it's time for that, or null. */
	Packing getFill()
	{
		return step == Step.FILL ? fill : null;
	}

	void stop()
	{
		step = null;
		fill = null;
	}

	/** What's in the pouch now. */
	Map<Integer, Integer> contents()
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

	/** The runes the spell can use, from two places together. A bank is too big to copy every tick. */
	static Map<Integer, Integer> plus(Map<Integer, Integer> some, Map<Integer, Integer> more)
	{
		Map<Integer, Integer> all = new HashMap<>();
		Revival.RUNES.forEach(id -> all.put(id, some.getOrDefault(id, 0) + more.getOrDefault(id, 0)));
		return all;
	}

	/**
	 * What to pack so that there's a spell's worth of runes along: the pouch, and what doesn't fit in it. Empty if there's no pouch or not enough runes.
	 *
	 * @param owned inventory and bank together
	 */
	List<Supply> pack(Map<Integer, Integer> bag, Map<Integer, Integer> owned, Set<Integer> worn)
	{
		Integer pouch = Revival.POUCHES.stream().filter(id -> owned.getOrDefault(id, 0) > 0).findFirst().orElse(null);
		if (pouch == null)
		{
			return List.of();
		}
		Map<Integer, Integer> inside = contents();
		if (!Revival.hasRunes(plus(owned, inside), worn))
		{
			return List.of();
		}
		List<Supply> supplies = new ArrayList<>(List.of(new Supply(pouch, "Rune pouch", 1)));
		Supply loose = Revival.isDivine(pouch) || Revival.hasRunes(inside, worn) ? null : Revival.loose(bag, inside, owned, worn);
		if (loose != null)
		{
			supplies.add(loose);
		}
		return supplies;
	}

	/** Works out what's next. Call while the bank is open and everything else is packed. */
	void refresh(Map<Integer, Integer> bag, Map<Integer, Integer> owned, Set<Integer> worn)
	{
		Integer pouch = Revival.POUCHES.stream().filter(bag::containsKey).findFirst().orElse(null);
		Map<Integer, Integer> inside = contents();
		Map<Integer, Integer> along = plus(bag, inside);
		Map<Integer, Integer> all = plus(owned, inside);
		stop();
		if (pouch == null || Revival.hasRunes(along, worn) || !Revival.hasRunes(all, worn))
		{
			return;
		}
		Widget window = client.getWidget(Bankside.RUNEPOUCH_CONTAINER);
		if (window == null || window.isHidden())
		{
			step = Step.OPEN;
			return;
		}
		int room = Revival.isDivine(pouch) ? 4 : 3;
		for (int i = 0; i < LOADOUTS.length; i++)
		{
			Map<Integer, Integer> runes = saved(i, room, all);
			// One that's loaded already and still isn't enough won't get any better.
			if (Revival.hasRunes(plus(bag, runes), worn) && !inside.keySet().containsAll(runes.keySet()))
			{
				step = Step.LOAD;
				loadout = i;
				return;
			}
		}
		List<Supply> missing = Revival.missing(along, all, worn);
		long kinds = missing.stream().filter(s -> !inside.containsKey(s.getItemId())).count();
		step = kinds > room - inside.size() && inside.keySet().stream().anyMatch(id -> !Revival.RUNES.contains(id)) ? Step.EMPTY : Step.FILL;
		fill = Packing.gear(missing, along, all, true);
	}

	/** What the pouch would hold with a loadout, going by the runes the player has. */
	private Map<Integer, Integer> saved(int which, int room, Map<Integer, Integer> all)
	{
		Map<Integer, Integer> runes = new LinkedHashMap<>();
		Widget row = client.getWidget(LOADOUTS[which]);
		for (Widget icon : row == null ? List.<Widget>of() : DestinationOverlay.children(row))
		{
			int id = icon.getItemId();
			if (id < 0 || runes.containsKey(id) || runes.size() == room)
			{
				continue;
			}
			int amount = AMOUNTS[which][runes.size()] == UNKNOWN ? 0 : client.getVarbitValue(AMOUNTS[which][runes.size()]);
			int has = all.getOrDefault(id, 0);
			runes.put(id, amount > 0 ? Math.min(amount, has) : has);
		}
		return runes;
	}
}
