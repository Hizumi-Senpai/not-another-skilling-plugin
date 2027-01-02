package com.keida.nasp;

import com.keida.nasp.farming.Teleport;
import com.keida.nasp.making.Room;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.KeyCode;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetUtil;
import net.runelite.client.game.ItemManager;
import net.runelite.client.util.Text;

/**
 * Puts the next step first in the menu, so a left click does it: the next stop on a teleport, travelling with whoever has the boat,
 * paying the gardener, and using what was picked on the tool leprechaun. The player still has to click, and nothing is taken out
 * of the menu. Works like RuneLite's own Menu Entry Swapper.
 */
class TeleportClick
{
	private static final Set<String> FILLER = Set.of("teleport", "tele", "to", "the");

	private static final Set<String> PUT_ON = Set.of("Wear", "Wield", "Equip");
	/** Where the bank puts what an item does by itself, after all the ways to deposit it. */
	private static final int PUT_ON_PLACE = 9;
	private final Client client;
	private final ItemManager itemManager;
	/** The jump this was worked out for, since the menu is sorted many times a second. */
	private Hop hop;
	private Set<Integer> items = Set.of();
	private List<Set<String>> places = List.of();

	@Inject
	TeleportClick(Client client, ItemManager itemManager)
	{
		this.client = client;
		this.itemManager = itemManager;
	}

	/** Call after the menu is sorted. Holding shift leaves the menu as it was. @param next the jump to make, or null */
	void swap(Hop next)
	{
		if (next == null || client.isMenuOpen() || client.isKeyPressed(KeyCode.KC_SHIFT))
		{
			return;
		}
		if (next != hop)
		{
			hop = next;
			items = Teleport.itemsFor(next.getWays());
			places = places(next);
		}
		if (next.id > 0)
		{
			swap(n -> Scenery.isWith(n, next), next.label);
			// Such as a tree, a portal, or an amulet on the wall of a house.
			raise(e -> DeckClicks.USING.contains(e.getType()) && e.getTarget() != null && next.isObject(Text.removeTags(e.getTarget()))
				&& (next.getWays().stream().anyMatch(w -> isAction(e.getOption(), w)) || next.getChoices().contains(Text.removeTags(e.getOption()).toLowerCase(Locale.ENGLISH))));
		}
		Menu menu = client.getMenu();
		MenuEntry[] entries = menu.getMenuEntries();
		for (int i = entries.length - 1; i >= 0; i--)
		{
			if (!isFor(itemOf(entries[i].getWidget()), next))
			{
				continue;
			}
			if (leadsTo(entries[i].getOption(), next, places))
			{
				first(menu, entries, i);
				return;
			}
			Menu inside = entries[i].getSubMenu();
			for (MenuEntry entry : inside == null ? new MenuEntry[0] : inside.getMenuEntries())
			{
				if (leadsTo(entry.getOption(), next, places))
				{
					copy(entry);
					return;
				}
			}
		}
	}

	/** @param person who to click @param action what to do with them, or text that starts with it, such as "Travel Cabin Boy Colin" */
	void swap(Predicate<NPC> person, String action)
	{
		raise(e -> e.getNpc() != null && person.test(e.getNpc()) && isAction(e.getOption(), action));
	}

	/** Makes a left click do something else with an item. @param window where the item is @param item which ones */
	void item(int window, String option, IntPredicate item)
	{
		raise(e -> e.getWidget() != null && WidgetUtil.componentToInterface(e.getWidget().getId()) == window && option.equals(e.getOption()) && item.test(e.getWidget().getItemId()));
	}

	/** Makes a left click put something on, in the inventory next to the bank. The game has a few words for it, but it's always in the same place in the menu. */
	void wear(IntPredicate item)
	{
		raise(e -> e.getWidget() != null && WidgetUtil.componentToInterface(e.getWidget().getId()) == InterfaceID.BANKSIDE && item.test(e.getWidget().getItemId()) && isPutOn(e.getOption(), e.getIdentifier()));
	}

	static boolean isPutOn(String option, int place)
	{
		return option != null && (PUT_ON.contains(option) || place == PUT_ON_PLACE && !option.startsWith("Deposit"));
	}

	/** What a left click would do now, or null. */
	MenuEntry top()
	{
		MenuEntry[] entries = client.getMenu().getMenuEntries();
		return entries.length == 0 ? null : entries[entries.length - 1];
	}

	/** Makes a left click take out the right amount. @param verb "Withdraw" or "Remove" @param missing how many still have to come out @param stock how many there are */
	void take(String verb, int missing, int stock)
	{
		String best = missing <= 0 ? null : BankClicks.best(verb, Arrays.stream(client.getMenu().getMenuEntries()).map(MenuEntry::getOption).filter(Objects::nonNull).collect(Collectors.toSet()), missing, stock);
		if (best != null)
		{
			raise(e -> best.equals(e.getOption()));
		}
	}

	/** Makes a left click do something else in a window. @param component what's clicked there */
	void window(int component, String option)
	{
		raise(e -> e.getWidget() != null && e.getWidget().getId() == component && option.equals(e.getOption()));
	}

	/** Makes a left click buy one of these. Goes by the words in the menu, since those are the same in every shop. */
	void buy(int item)
	{
		String name = itemManager.getItemComposition(item).getName();
		raise(e -> shown(e.getOption()).equals("Buy 1") && shown(e.getTarget()).equals(name));
	}

	private static String shown(String text)
	{
		return text == null ? "" : Text.removeTags(text).replace('\u00A0', ' ').trim();
	}

	/** Makes a left click do something else with an object. @param name what its name ends with @param option which one of its options */
	void object(String name, Predicate<String> option)
	{
		raise(e -> DeckClicks.USING.contains(e.getType()) && e.getOption() != null && e.getTarget() != null
			&& Text.removeTags(e.getTarget()).toLowerCase(Locale.ENGLISH).endsWith(name) && option.test(e.getOption()));
	}

	/** Makes a left click build on any empty spot. Not where there's a rug to come, since that's the floor. */
	void build()
	{
		raise(e -> DeckClicks.USING.contains(e.getType()) && "Build".equals(e.getOption()) && shown(e.getTarget()).matches("(?!Rug ).* space"));
	}

	/** Makes a left click do nothing where it would search furniture, which fills the inventory with tea leaves and cups. */
	void noSearching()
	{
		nothing(e -> DeckClicks.USING.contains(e.getType()) && "Search".equals(e.getOption()));
	}

	/** Makes a left click build on one white door. The halves are next to each other, and any other door can have a room behind it. */
	void door(LocalPoint spot)
	{
		raise(e -> DeckClicks.USING.contains(e.getType()) && Room.DOORS.contains(e.getIdentifier()) && "Build".equals(e.getOption())
			&& Math.abs(e.getParam0() - spot.getSceneX()) + Math.abs(e.getParam1() - spot.getSceneY()) <= 1);
	}

	/** The same for objects by their ID. Jagex has allowed this for Build and Remove since 17 April 2024. */
	void object(IntPredicate id, Predicate<String> option)
	{
		raise(e -> DeckClicks.USING.contains(e.getType()) && id.test(e.getIdentifier()) && e.getOption() != null && option.test(e.getOption()));
	}

	/** Makes a left click do nothing with an item. Everything is still there on a right click, and holding shift gives the usual click. */
	void nothing(int component, IntPredicate item)
	{
		nothing(e -> e.getWidget() != null && e.getWidget().getId() == component && item.test(e.getWidget().getItemId()));
	}

	/** The same for anything else. @param usual what the click would do now */
	void nothing(Predicate<MenuEntry> usual)
	{
		if (client.isMenuOpen() || client.isKeyPressed(KeyCode.KC_SHIFT))
		{
			return;
		}
		Menu menu = client.getMenu();
		MenuEntry[] entries = menu.getMenuEntries();
		if (entries.length > 1 && entries[0].getType() == MenuAction.CANCEL && usual.test(entries[entries.length - 1]))
		{
			menu.setMenuEntries(cancelFirst(entries));
		}
	}

	/** Moves Cancel, at the bottom of every menu, to the top, and leaves the rest in order. The last entry is the one on top. */
	static MenuEntry[] cancelFirst(MenuEntry[] entries)
	{
		MenuEntry[] moved = Arrays.copyOfRange(entries, 1, entries.length + 1);
		moved[entries.length - 1] = entries[0];
		return moved;
	}

	/** Puts the first entry that fits on top. */
	private void raise(Predicate<MenuEntry> fits)
	{
		if (client.isMenuOpen() || client.isKeyPressed(KeyCode.KC_SHIFT))
		{
			return;
		}
		Menu menu = client.getMenu();
		MenuEntry[] entries = menu.getMenuEntries();
		for (int i = entries.length - 1; i >= 0; i--)
		{
			if (fits.test(entries[i]))
			{
				first(menu, entries, i);
				return;
			}
		}
	}

	/** For a fairy ring: straight there if it was the last place the player went, or else the dials. */
	void fairyRing(String code)
	{
		Menu menu = client.getMenu();
		boolean last = Arrays.stream(menu.getMenuEntries()).anyMatch(e -> isLast(e.getOption(), code));
		Predicate<String> option = o -> last ? isLast(o, code) : o.toLowerCase(Locale.ENGLISH).endsWith("configure");
		object("fairy ring", option);
		object("fairy tree", option);
	}

	/** Whether an option goes back to this code, such as "Last-destination (AJR)". */
	static boolean isLast(String option, String code)
	{
		String shown = option == null ? "" : Text.removeTags(option).toLowerCase(Locale.ENGLISH);
		return shown.contains("last-destination") && shown.replaceAll("[^a-z]", "").endsWith("destination" + code.toLowerCase(Locale.ENGLISH));
	}

	/** Some gardeners say which patch it's for: "Pay (tree patch)". */
	static boolean isAction(String option, String action)
	{
		String shown = option == null ? "" : Text.removeTags(option);
		return !shown.isEmpty() && (shown.equals(action) || action.startsWith(shown + " ") || shown.startsWith(action + " ("));
	}

	private boolean isFor(int item, Hop next)
	{
		return item > 0 && (items.contains(item) || next.id <= 0 && Teleport.isFor(itemManager.getItemComposition(item).getName(), next.getWays()));
	}

	/** What's worn or carried there, or -1 for anything else. */
	private int itemOf(Widget spot)
	{
		int group = spot == null ? -1 : WidgetUtil.componentToInterface(spot.getId());
		if (group == InterfaceID.INVENTORY)
		{
			return itemManager.canonicalize(spot.getItemId());
		}
		Widget worn = group == InterfaceID.WORNITEMS ? spot.getChild(1) : null;
		return worn == null ? -1 : itemManager.canonicalize(worn.getItemId());
	}

	private static void first(Menu menu, MenuEntry[] entries, int index)
	{
		MenuEntry entry = entries[index];
		entries[index] = entries[entries.length - 1];
		entries[entries.length - 1] = entry;
		// Those only show on a right click.
		entry.setType(entry.getType() == MenuAction.CC_OP_LOW_PRIORITY ? MenuAction.CC_OP : entry.getType());
		menu.setMenuEntries(entries);
	}

	/** An option can't be moved out of a menu inside the menu, so RuneLite's swapper repeats it on top, and so does this. */
	private void copy(MenuEntry entry)
	{
		client.getMenu().createMenuEntry(-1)
			.setOption(entry.getOption())
			.setTarget(entry.getTarget())
			.setIdentifier(entry.getIdentifier())
			.setType(entry.getType() == MenuAction.CC_OP_LOW_PRIORITY ? MenuAction.CC_OP : entry.getType())
			.setItemId(entry.getItemId())
			.setParam0(entry.getParam0())
			.setParam1(entry.getParam1());
	}

	/** Whether a menu option goes where the jump does. The game and Shortest Path don't always use the same words: "Farm Teleport" is Ardougne Farm. */
	static boolean leadsTo(String option, Hop hop, List<Set<String>> places)
	{
		Set<String> words = words(option);
		if (words.isEmpty())
		{
			// Some have a single place to go to and say no more than "Teleport".
			return option != null && option.contains("Teleport") && (hop.label.startsWith("Farming cape") || hop.getChoices().contains("teleport"));
		}
		return places.stream().anyMatch(place -> place.containsAll(words) || words.containsAll(place));
	}

	/** Where the jump goes, in words. */
	static List<Set<String>> places(Hop hop)
	{
		return hop.getChoices().stream().map(TeleportClick::words).filter(place -> !place.isEmpty()).collect(Collectors.toList());
	}

	private static Set<String> words(String text)
	{
		Set<String> words = new HashSet<>(Arrays.asList(text == null ? new String[0]
			: Text.removeTags(text).toLowerCase(Locale.ENGLISH).replace("'", "").split("[^a-z0-9]+")));
		words.removeAll(FILLER);
		words.remove("");
		return words;
	}
}
