package com.keida.naspsailing;

import com.keida.naspsailing.core.Supply;
import com.keida.naspsailing.sailing.Boat;
import com.keida.naspsailing.sailing.Chart;
import com.keida.naspsailing.sailing.Crewmate;
import com.keida.naspsailing.sailing.Dock;
import com.keida.naspsailing.sailing.Method;
import com.keida.naspsailing.sailing.Refit;
import com.keida.naspsailing.sailing.SeaQuest;
import com.keida.naspsailing.sailing.Voyage;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Everything the Sailing page and overlays show, put together once and handed over whole. */
final class SailingView
{
	int level;
	int goal;
	/** 0 to 1. */
	double progress;
	int xpLeft;

	/** What to do now, or null if everything's switched off or the goal is reached. */
	Method method;
	/** XP an hour to expect from it, and what the player really gets, or 0 if that isn't known yet. */
	double suggested;
	double actual;
	Voyage road;

	/** What the player is happy to do, a line about each, and what isn't open to them yet. */
	final Set<Method> on = EnumSet.noneOf(Method.class);
	final Map<Method, String> notes = new EnumMap<>(Method.class);
	final Set<Method> locked = EnumSet.noneOf(Method.class);

	/** Whether the player asked to be shown the way. */
	boolean guiding;
	boolean racing;
	/** Whether this is about finishing courier tasks the player has taken, with something faster to do after. */
	boolean finishing;
	/** Whether the player doesn't have a boat at all yet. */
	boolean boatless;
	/** Where to go and what to do there, or null while that's being worked out or if there's nowhere to go. */
	Stop stop;
	boolean arrived;
	/** What to do when there's nowhere to go, such as at a wreck. */
	List<String> todo = List.of();
	List<String> travel = List.of();
	/** The next jump to make, or null when the rest is on foot or at sea. */
	Hop next;
	boolean pathFound = true;

	/** The next thing for the boat, or null. */
	Refit refit;
	/** Everything that can be built on one boat right now, what each of them costs, and that boat. */
	List<Refit> ready = List.of();
	List<Long> prices = List.of();
	Boat readyBoat;
	/** What can go on it later, on the way to the goal, and what that costs. */
	List<Refit> later = List.of();
	List<Long> laterPrices = List.of();
	/** The boat's health while it's low, or null. */
	String health;
	/** Whether both kinds of left clicks are on. */
	boolean clicks;
	/** Quests to do for their XP. */
	List<SeaQuest> quests = List.of();
	/** Its materials with how many the player has, and what the rest costs. */
	Map<Supply, Integer> have = Map.of();
	long cost;
	/** The hours it saves on the way to the goal, as far as we can tell, whether its plans have to be found first, and the player's level for it. */
	double saves;
	boolean planless;
	int construction;
	/** Something the next part takes that can't be bought, or null. */
	String blocker;
	/** The boat it goes on, or null. */
	Boat boat;
	/** Who to hire next, or null. */
	Crewmate crew;
	/** What the player is getting for the boat now, or who they're hiring, or nothing. */
	String errand = "";
	/** The player's boats with where each one is. */
	Map<String, String> boats = Map.of();
	/** Tasks to finish until there are new ones on the notice boards. */
	int untilNew;

	/** One place to go on a voyage. */
	static final class Stop
	{
		final String title;
		final List<String> todo;
		/** What to buy here, and how many of each. */
		final Map<String, Integer> shopping = new LinkedHashMap<>();
		final int x;
		final int y;
		/** The object to use there, or -1. */
		final int object;
		/** Where to point, if that isn't where to stop. */
		int spotX;
		int spotY;
		/** Whether it takes a boat to get there. */
		boolean sail;
		/** What's charted here, or null if this isn't a charting spot. */
		Chart chart;
		/** Where to get off the boat for it, or on, or null if it's done at sea. */
		Dock dock;
		/** Whether this is about getting on the boat. */
		boolean boarding;
		/** What to do with the boat or the person here, in the menu's own words, or null for the usual click. */
		String action;
		/** The boat to pick in the shipwright's window, or null. */
		Boat boat;
		/** Whether to talk to the shipwright here. */
		boolean shipwright;
		boolean bank;
		/** Whether to buy something at the Grand Exchange here. */
		boolean exchange;
		/** Who to talk to here, or null. */
		String person;

		Stop(String title, List<String> todo, int x, int y, int object)
		{
			this.title = title;
			this.todo = todo;
			this.x = x;
			this.y = y;
			this.object = object;
			spotX = x;
			spotY = y;
		}
	}
}
