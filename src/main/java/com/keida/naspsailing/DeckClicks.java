package com.keida.naspsailing;

import com.keida.naspsailing.Deck.Step;
import com.keida.naspsailing.SailingView.Stop;
import com.keida.naspsailing.sailing.Refit;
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
import net.runelite.api.NPC;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.util.Text;

/**
 * Changes the order of the menu on a boat, so that things on a crowded deck stay out of each other's way, which is an idea from
 * the Sailing and Barracuda Trial Helm Lock plugins, and a left click does what's up next.
 * The player still has to click, and nothing is taken out of the menu.
 */
class DeckClicks
{
	/** A helm that the Gwenith Glide has grown crystals on. */
	private static final Set<Integer> CRYSTALS = Set.of(ObjectID.SAILING_BOAT_STEERING_KANDARIN_1X3_CRYSTALLISED,
		ObjectID.SAILING_BOAT_STEERING_KANDARIN_2X5_CRYSTALLISED, ObjectID.SAILING_BOAT_STEERING_KANDARIN_3X8_CRYSTALLISED);
	/** Without Examine, which should never be a left click. */
	static final Set<MenuAction> USING = EnumSet.of(MenuAction.GAME_OBJECT_FIRST_OPTION, MenuAction.GAME_OBJECT_SECOND_OPTION,
		MenuAction.GAME_OBJECT_THIRD_OPTION, MenuAction.GAME_OBJECT_FOURTH_OPTION, MenuAction.GAME_OBJECT_FIFTH_OPTION);

	private final Client client;
	private final SailingGuide guide;
	private final Deck deck;
	private final Fittings fittings;

	@Inject
	DeckClicks(Client client, SailingGuide guide, Deck deck, Fittings fittings)
	{
		this.fittings = fittings;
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
			// Away from the helm, everything else on deck is fair game.
			int boat = client.getLocalPlayer().getWorldView().getId();
			sorted = last(sorted, e -> e.getWorldViewId() == boat && e.getWidget() == null && e.getType() != MenuAction.SET_HEADING && !isForRacing(e) && deck.isSteering());
		}
		else if (!deck.isSteering() && deck.getStep() != Deck.Step.HELM)
		{
			sorted = first(sorted, e -> Deck.isHold(e.getIdentifier()) && USING.contains(e.getType()));
		}
		if (!deck.isSteering() && !deck.isTrimming())
		{
			sorted = last(sorted, e -> e.getTarget() != null && Text.removeTags(e.getTarget()).equals("Sails"));
		}
		if (fittings.getMote() != null)
		{
			sorted = first(sorted, e -> Fittings.tier(Refit.Part.EXTRACTOR, e.getIdentifier()) > 0 && "Harvest".equals(e.getOption()));
		}
		if (!Arrays.equals(sorted, entries))
		{
			menu.setMenuEntries(sorted);
		}
	}

	/** Whether something on deck is worth a click in a trial: the sails, saved up wind, a mote to harvest, or crystals on the helm. */
	private boolean isForRacing(MenuEntry entry)
	{
		int id = entry.getIdentifier();
		NPC npc = entry.getNpc();
		return npc != null ? npc.getId() == NpcID.SAILING_BT_GWENITH_GLIDE_CRYSTAL_STEERING_HEADBAR_NPC
			: USING.contains(entry.getType()) && (Deck.isMast(id) || Deck.isSail(id) || Fittings.tier(Refit.Part.CATCHER, id) > 0
			|| (Fittings.tier(Refit.Part.EXTRACTOR, id) > 0 && "Harvest".equals(entry.getOption())) || CRYSTALS.contains(id));
	}

	/** Makes a left click do what's up next: aboard, at the dock, with the crates, and with whoever starts a trial. */
	void next(TeleportClick click)
	{
		SailingView view = guide.getView();
		Stop stop = view == null ? null : view.stop;
		Step step = deck.getStep();
		if (deck.isTrimming() || step == Step.SAILS)
		{
			click.object("sails", (deck.isTrimming() ? "Trim" : "Set")::equals);
		}
		else if (step == Step.HELM)
		{
			click.object("helm", "Navigate"::equals);
		}
		else if (step == Step.HOLD)
		{
			click.object("cargo hold", o -> o.equals("Open") || o.equals("Deposit-held"));
		}
		else if (step == Step.DOCK)
		{
			click.object("gangplank", "Disembark"::equals);
			click.object("mooring point", "Disembark"::equals);
		}
		else if (stop != null && stop.boarding && stop.action != null)
		{
			click.object("gangplank", stop.action::equals);
			click.object("mooring point", stop.action::equals);
		}
		else if (stop != null && stop.exchange)
		{
			click.swap(n -> true, "Exchange");
		}
		else if (stop != null && stop.person != null)
		{
			click.swap(n -> stop.person.equalsIgnoreCase(n.getName()), "Talk-to");
		}
		else if (stop != null && stop.shipwright)
		{
			click.swap(Scenery::isShipwright, stop.action);
		}
		if (!guide.isCarrying())
		{
			// Every crate that's waiting here is for a task in hand.
			click.object("ledger table", "Take-any-cargo"::equals);
		}
		if (view != null && view.method != null && view.method.isTrial())
		{
			click.swap(n -> SailingGuide.master(view.method).equals(n.getName()), "Start-trial");
		}
		// Crates for somewhere else would only have to go back in.
		Set<Integer> here = guide.getUnload();
		click.nothing(InterfaceID.SailingBoatCargohold.ITEMS, i -> !here.isEmpty() && guide.getCargo().containsKey(i) && !here.contains(i));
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
