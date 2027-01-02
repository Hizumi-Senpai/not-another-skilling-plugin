package com.keida.naspconstruction;

import com.keida.naspconstruction.core.Supply;
import com.keida.naspconstruction.making.Boost;
import com.keida.naspconstruction.making.Craft;
import com.keida.naspconstruction.making.MakePlan;
import com.keida.naspconstruction.making.Room;
import com.keida.naspconstruction.making.Upgrade;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Everything a page for one of these skills shows. */
final class MakeView
{
	/** Where the player is with the next inventory. */
	enum Step
	{
		BUY("Buy what's missing"), TAKE("Take these out"), GO("On your way"), MAKE("Make them");

		final String label;

		Step(String label)
		{
			this.label = label;
		}
	}

	/** Something for the house, and how far along it is. */
	static final class Wish
	{
		final String part;
		final String name;
		final int icon;
		final boolean on;
		/** What to say under it. */
		final String about;
		/** Whether there's nothing left to do for it, or the next piece can be built right away. */
		final boolean good;
		/** What to wish for to stop a step earlier, or to go a step further. Null if it can't. */
		String less;
		String more;

		Wish(String part, String name, int icon, boolean on, String about, boolean good)
		{
			this.part = part;
			this.name = name;
			this.icon = icon;
			this.on = on;
			this.about = about;
			this.good = good;
		}
	}

	Craft craft;
	int level;
	int goal;
	double progress;
	MakePlan plan;
	/** What can be made with what's in the bank already. */
	long ready;
	Map<Supply, Integer> have = new LinkedHashMap<>();
	Map<Integer, Long> prices = Map.of();
	double actual;
	/** Why something can't be made whatever the level, by its name. */
	Map<String, String> closed = Map.of();
	boolean ironman;
	/** Set while the player is being shown the way. */
	Step step;
	boolean here;
	/** Whether a servant has to be asked for more. */
	boolean fetching;
	/** Whether they're out getting it, and there's nothing left to build with until they're back. */
	boolean waiting;
	String todo;
	/** What to put in the bank before taking anything out, or null. */
	String first;
	/** What to buy or take right now, and how many. */
	final Map<String, Integer> items = new LinkedHashMap<>();
	List<Hop> travel = List.of();
	long left;
	/** Everything to the goal, and how much of it the player has. */
	Map<Supply, Integer> all = new LinkedHashMap<>();
	/** What the player can have in their house, for Construction. */
	List<Wish> house = List.of();
	Set<Boost> boosts = Set.of();
	/** What the nexus can go to with the player's Magic level and quests, how many more there are, and whether all that farm runs use are picked. */
	List<Wish> teleports = List.of();
	long closedTeleports;
	boolean farming;
	/** How many teleports are in the nexus already, and how many fit in it now. */
	long inNexus;
	int nexusFits;
	/** What's still to be built of that, and the rooms that have to be added for it or for training. */
	List<Upgrade> wanted = List.of();
	/** What some of it takes that isn't sold and isn't there yet. */
	final Map<Upgrade, Supply> unsold = new HashMap<>();
	/** Quests that open more nexus teleports, and which ones. */
	Map<String, String> quests = Map.of();
	Set<Room> rooms = Set.of();
	long coins;
	/** What's still to be bought for all of it, rooms too. */
	long cost;
	/** What a servant costs until the goal. */
	long pay;
	/** Whether someone is worth hiring, and whether the player wants that. */
	boolean unserved;
	boolean hiring;
	/** Whether a demon butler is worth it over the one they have, whether the player wants that, and what he costs more until the goal. */
	boolean better;
	boolean promoting;
	/** What a bag that pays the servant costs, or 0 if there's nobody to pay or it's there already, and whether the player wants it. */
	long purse;
	boolean saving;
	/** Whether it's time to put coins in it. */
	boolean filling;
	long morePay;
	/** What a cheaper route saves, or null if there's none, and whether it's on. */
	String cheaper;
	boolean cheap;
	/** Whether something for this comes in from farming runs. */
	String tip;

	String getHead()
	{
		return step == Step.BUY && ironman ? "Get what's missing" : filling ? "Fill your moneybag" : step == Step.MAKE && now().recipe.isHiring() ? "Hire him" : step == Step.MAKE && now().recipe.isTeleport() ? "Fill your nexus" : step == Step.MAKE && now().recipe.isForHouse() ? "Build it" : step.label;
	}

	/** From when something for the house is worth building. A kitchen for tea can wait until there's something to build early with it. */
	int levelFor(Upgrade upgrade)
	{
		if (upgrade.isTeleport())
		{
			// They go in as they were picked, and the rest waits for a bigger nexus.
			long place = inNexus + wanted.stream().filter(Upgrade::isTeleport).takeWhile(t -> t != upgrade).count();
			return place < nexusFits ? 1 : Upgrade.steps("NEXUS").stream().filter(n -> Upgrade.fits(List.of(n.getName())) > place).mapToInt(n -> n.getLevel(boosts)).findFirst().orElse(goal);
		}
		int level = upgrade.getLevel(boosts);
		Set<Boost> dry = boosts.stream().filter(b -> b != Boost.TEA).collect(Collectors.toSet());
		return Upgrade.isForServant(upgrade.getPart()) ? Math.max(level, Servant.BUTLER.getLevel())
			: upgrade.getRoom() != Room.KITCHEN ? level
			: Math.max(level, wanted.stream().filter(u -> u.getRoom() != Room.KITCHEN && u.getLevel(boosts) < u.getLevel(dry)).mapToInt(u -> u.getLevel(boosts)).filter(l -> l >= level).min().orElse(level));
	}

	/** Whether the player has the level for it. A teleport takes a nexus with room for it instead. */
	boolean canDo(Upgrade upgrade)
	{
		return levelFor(upgrade) <= (upgrade.isTeleport() ? 1 : level);
	}

	MakePlan.Leg now()
	{
		return plan == null || plan.getLegs().isEmpty() ? null : plan.getLegs().get(0);
	}
}
