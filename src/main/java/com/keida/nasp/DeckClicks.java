package com.keida.nasp;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.KeyCode;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.util.Text;

/**
 * Keeps things on a crowded boat out of each other's way by changing the order of the menu. The idea is from the Sailing plugin.
 * The player still has to click, and nothing is taken out of the menu.
 */
class DeckClicks
{
	private static final Set<String> LETTING_GO = Set.of("Stop-navigating", "Escape");
	/** Without Examine, which should never be a left click. */
	private static final Set<MenuAction> USING = EnumSet.of(MenuAction.GAME_OBJECT_FIRST_OPTION, MenuAction.GAME_OBJECT_SECOND_OPTION,
		MenuAction.GAME_OBJECT_THIRD_OPTION, MenuAction.GAME_OBJECT_FOURTH_OPTION, MenuAction.GAME_OBJECT_FIFTH_OPTION);

	private final Client client;
	private final SailingGuide guide;
	private final Deck deck;

	@Inject
	DeckClicks(Client client, SailingGuide guide, Deck deck)
	{
		this.client = client;
		this.guide = guide;
		this.deck = deck;
	}

	/** Call after the menu is sorted. Holding shift leaves the menu as it was. */
	void sort()
	{
		if (!guide.isAboard() || client.isMenuOpen() || client.isKeyPressed(KeyCode.KC_SHIFT))
		{
			return;
		}
		Menu menu = client.getMenu();
		MenuEntry[] entries = menu.getMenuEntries();
		MenuEntry[] sorted = entries;
		if (client.getVarbitValue(VarbitID.SAILING_BT_IN_TRIAL) != 0)
		{
			sorted = last(sorted, e -> LETTING_GO.contains(e.getOption()));
		}
		else if (!deck.isSteering() && deck.getStep() != Deck.Step.HELM)
		{
			sorted = first(sorted, e -> Deck.isHold(e.getIdentifier()) && USING.contains(e.getType()));
		}
		if (!deck.isSteering() && !deck.isTrimming())
		{
			sorted = last(sorted, e -> e.getTarget() != null && Text.removeTags(e.getTarget()).equals("Sails"));
		}
		if (!Arrays.equals(sorted, entries))
		{
			menu.setMenuEntries(sorted);
		}
	}

	/** The left click is the last one in the list. */
	static MenuEntry[] first(MenuEntry[] entries, Predicate<MenuEntry> which)
	{
		List<MenuEntry> sorted = new ArrayList<>();
		Arrays.stream(entries).filter(which.negate()).forEach(sorted::add);
		Arrays.stream(entries).filter(which).forEach(sorted::add);
		return sorted.toArray(new MenuEntry[0]);
	}

	/** Down to just above Cancel, which the list starts with. */
	static MenuEntry[] last(MenuEntry[] entries, Predicate<MenuEntry> which)
	{
		List<MenuEntry> sorted = new ArrayList<>();
		Arrays.stream(entries).limit(1).forEach(sorted::add);
		Arrays.stream(entries).skip(1).filter(which).forEach(sorted::add);
		Arrays.stream(entries).skip(1).filter(which.negate()).forEach(sorted::add);
		return sorted.toArray(new MenuEntry[0]);
	}
}
