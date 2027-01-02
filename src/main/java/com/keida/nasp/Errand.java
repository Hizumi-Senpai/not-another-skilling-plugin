package com.keida.nasp;

import com.keida.nasp.core.Supply;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.runelite.api.gameval.ItemID;

/**
 * Something to do at the tool leprechaun. All of it is worked out together, so one visit to him is enough at each patch:
 * have herbs noted, leave compost with him, and take as much as the next patches need.
 */
final class Errand
{
	/** What a farming run leaves behind that's no use to anyone. */
	static final List<Integer> JUNK = List.of(ItemID.PLANTPOT_EMPTY, ItemID.BUCKET_EMPTY, ItemID.VIAL_EMPTY, ItemID.PIEDISH, ItemID.WEEDS);
	/** What to use on him when it's neither herbs nor fruit. */
	static final String CROPS = "what you picked";
	static final String BERRIES = "the berries";
	/** What a herb patch gives on a good day, and a fruit tree. */
	static final int HARVEST = 9;
	static final int FRUIT = 6;
	/** Slots to keep free while picking, so it isn't a walk to the leprechaun for every herb. */
	private static final int PICKING_ROOM = 3;

	enum Kind
	{
		/** Use what's been picked on him. */
		NOTE,
		/** Leave compost with him. */
		STORE,
		/** Take compost out. */
		TAKE,
		/** Nothing he's needed for: junk to drop, or something the player can do without. */
		JUNK, DROP
	}

	/** What's in the inventory and with the leprechaun, as far as it matters here. */
	static final class Bag
	{
		int empty;
		/** Slots that come free by having every herb noted, or all the fruit at a fruit tree. */
		int notable;
		/** Buckets of compost to use, and the ones that are notes. */
		int compost;
		int notedCompost;
		/** How many empty pots, buckets, vials and pie dishes, and weeds, by item, without the ones that are notes. */
		Map<Integer, Integer> junk = Map.of();
		/** How many slots what's here can take. */
		int harvest = HARVEST;
		/** The most that a stop after this one gives, in slots. */
		int ahead;
		/** Whether the player is about to pick, and hasn't started. */
		boolean fresh;
		/** Whether the player is dropping junk now. One gone makes room, but the rest should go too. */
		boolean dropping;
		/** Whether herbs go in a sack and not in the inventory. */
		boolean sack;
		/** Whether the player is standing next to him. */
		boolean beside;
		/** Ultracompost he has, and whether he has a bottomless bucket with some in it. */
		int stored;
		boolean bottomless;
	}

	/** Where the player is with the patch. */
	enum Moment
	{
		PICKING, PLANTING, COMPOSTING, LEAVING
	}

	final Kind kind;
	/** In words, for the panel and over his head. */
	final String todo;
	final String sign;
	/** What it's about, such as "a herb" to use on him or "4 ultracompost" to take. */
	final String what;
	/** Whether it's a bottomless bucket to take, and whether he keeps some of what there is. */
	boolean bottomless;
	boolean some;
	/** Whether it's at the seed vault and not at the patch. */
	boolean vault;
	int amount;
	/** What to click for it, or null. */
	final Supply use;

	private Errand(Kind kind, String todo, String sign, String what, Supply use)
	{
		this.kind = kind;
		this.todo = todo;
		this.sign = sign;
		this.what = what;
		this.use = use;
	}

	/**
	 * @param picked what to click to have it noted, such as "a herb"
	 * @param herbs whether it's a herb patch
	 * @param next how many patches after this one take compost
	 * @param open whether his window is open, when anything else he's needed for soon can be done right away
	 * @return null if he isn't needed now
	 */
	static Errand next(Bag bag, Moment moment, String picked, boolean herbs, int next, boolean open)
	{
		boolean full = bag.empty == 0;
		String why = full ? "No room left. " : "";
		int needed = next > 0 ? HARVEST : bag.ahead;
		boolean tight = herbs && !bag.sack && bag.notable > 1 && bag.empty < needed;
		int wanted = wanted(bag, moment, next);
		boolean has = bag.stored > 0 || bag.bottomless;
		int junk = bag.junk.values().stream().mapToInt(n -> n).sum();
		// Dropping a few things is quicker than a walk to the leprechaun, if that's enough.
		boolean enough = junk > 0 && bag.empty + junk >= (tight ? needed : HARVEST);
		// Compost can wait until everything's picked, if it would take up the last of the room.
		boolean room = bag.empty > (moment == Moment.PICKING ? PICKING_ROOM : 0);
		// With his window open, what goes in and out there comes first, so it doesn't have to be opened again.
		if (open && bag.notedCompost > 0)
		{
			return store("");
		}
		if (open && tight && has && bag.compost < wanted && room)
		{
			return take(bag, Math.min(wanted - bag.compost, bag.empty));
		}
		if (moment == Moment.LEAVING)
		{
			return !tight ? null : enough ? drop(bag, "Before you go: ") : note(picked, "Before you go: ");
		}
		if (moment == Moment.PICKING && junk > 0 && (bag.dropping || (full ? junk >= bag.notable || enough : bag.fresh && bag.empty < bag.harvest)))
		{
			return drop(bag, why);
		}
		if (moment == Moment.PICKING && full)
		{
			return bag.notable > (herbs ? 1 : 0) ? note(picked, why) : bag.compost > 1 || bag.notedCompost > 0 ? store(why)
				: bag.notable > 0 ? note(picked, why) : new Errand(Kind.DROP, why + "Drop something you don't need", "Make some room first", "", null);
		}
		if (moment == Moment.COMPOSTING && bag.compost == 0 && (has || bag.notedCompost > 0))
		{
			return junk > 0 && (tight ? enough : full) ? drop(bag, why) : tight || (full && bag.notable > 0) ? note(picked, why) : bag.notedCompost > 0 ? store(why) : take(bag, wanted);
		}
		if (open && has && bag.compost < wanted && room)
		{
			return take(bag, wanted - bag.compost);
		}
		// They'd have to be noted before leaving anyway, and that would be another walk back to him.
		return moment == Moment.COMPOSTING && bag.beside && tight && !enough ? note(picked, "") : null;
	}

	/** Everything he's needed for now, in order, by working out what's next after each. The bag isn't the same afterwards. */
	static List<Errand> plan(Bag bag, Moment moment, String picked, boolean herbs, int next, boolean open)
	{
		List<Errand> plan = new ArrayList<>();
		for (Errand errand = next(bag, moment, picked, herbs, next, open); errand != null; errand = next(bag, moment, picked, herbs, next, open))
		{
			Kind kind = errand.kind;
			if (kind == Kind.JUNK || kind == Kind.DROP || plan.stream().anyMatch(e -> e.kind == kind))
			{
				return plan;
			}
			plan.add(errand);
			open = kind != Kind.NOTE;
			if (kind == Kind.NOTE)
			{
				bag.empty += bag.notable;
				bag.notable = 0;
			}
			else if (kind == Kind.STORE)
			{
				bag.empty += bag.compost + (bag.notedCompost > 0 ? 1 : 0);
				bag.stored += bag.compost + bag.notedCompost;
				bag.compost = 0;
				bag.notedCompost = 0;
			}
			else
			{
				bag.empty -= errand.amount;
				bag.stored -= errand.bottomless ? 0 : errand.amount;
				bag.bottomless &= !errand.bottomless;
				bag.compost += errand.amount;
			}
		}
		return plan;
	}

	/**
	 * How many buckets to have on the player: for every patch that's left if they fit next to a harvest, and always one for here.
	 * After picking, that one takes no room from the next harvest. All it leaves is an empty bucket to drop.
	 */
	static int wanted(Bag bag, Moment moment, int next)
	{
		int least = moment == Moment.LEAVING ? 0 : 1;
		int used = moment == Moment.LEAVING || moment == Moment.PICKING ? 0 : 1;
		int room = bag.empty + bag.notable + bag.junk.values().stream().mapToInt(n -> n).sum() + bag.compost + used - (bag.sack ? 1 : HARVEST);
		return Math.min(least + next, Math.max(least, room));
	}

	private static Errand drop(Bag bag, String why)
	{
		String what = junk(bag.junk.keySet());
		return new Errand(Kind.JUNK, why + (why.endsWith(": ") ? "drop" : "Drop") + " your " + what, "Drop these first", "",
			new Supply(JUNK.stream().filter(bag.junk::containsKey).findFirst().get(), what.substring(0, 1).toUpperCase(Locale.ENGLISH) + what.substring(1), 1));
	}

	/** "empty pots, buckets, vials, pie dishes and weeds". */
	static String junk(Set<Integer> items)
	{
		List<String> names = new ArrayList<>();
		if (items.contains(ItemID.PLANTPOT_EMPTY))
		{
			names.add("empty pots");
		}
		if (items.contains(ItemID.BUCKET_EMPTY))
		{
			names.add(names.isEmpty() ? "empty buckets" : "buckets");
		}
		if (items.contains(ItemID.VIAL_EMPTY))
		{
			names.add(names.isEmpty() ? "empty vials" : "vials");
		}
		if (items.contains(ItemID.PIEDISH))
		{
			names.add("pie dishes");
		}
		if (items.contains(ItemID.WEEDS))
		{
			names.add("weeds");
		}
		int last = names.size() - 1;
		return last < 1 ? String.join("", names) : String.join(", ", names.subList(0, last)) + " and " + names.get(last);
	}

	/** By the bird houses, where there's nobody to leave anything with. */
	static Errand clear(Bag bag)
	{
		return bag.junk.isEmpty() || !(bag.dropping || bag.empty < HARVEST) ? null : drop(bag, bag.empty == 0 ? "No room left. " : "");
	}

	/** With the guildmaster, who only gives her reward to who has a free slot. */
	static Errand forReward(Bag bag, String picked)
	{
		String why = "No room for your reward. ";
		return !bag.junk.isEmpty() ? drop(bag, why) : bag.notable > 0 ? note(picked, why) : new Errand(Kind.DROP, why + "Drop something you don't need", "Make some room first", "", null);
	}

	private static Errand note(String picked, String why)
	{
		String click = why.isEmpty() || why.endsWith(". ") ? "Click " : "click ";
		return new Errand(Kind.NOTE, why + click + picked + ", then the tool leprechaun, to note them", "Use " + picked + " on him", picked, null);
	}

	/** Not one for him: what goes in here is in the seed vault of the Farming Guild, where the player is. @param what how many of it, in words */
	static Errand inVault(String what)
	{
		Errand vault = new Errand(Kind.DROP, "Get " + what + " from your seed vault. It's next to the bank chest", "Get " + what + " here", "", null);
		vault.vault = true;
		return vault;
	}

	/** Not one for him either: there's nothing to plant, on the player or in the bank. */
	static Errand outOf(String name)
	{
		return new Errand(Kind.DROP, "You have no " + name + " left, so you'll go on to the next stop", "No " + name + " left", "", null);
	}

	/** Clearing the old tree costs more than the player has on them or in the bank. */
	static Errand unpaid(int fee)
	{
		return new Errand(Kind.DROP, "Clearing this tree takes " + fee + " coins or an axe. Press Next stop to go on", "Needs " + fee + " coins or an axe", "", null);
	}

	/** What's left to have noted after the first kind. */
	static Errand also(String picked)
	{
		return note(picked, "");
	}

	private static Errand store(String why)
	{
		return new Errand(Kind.STORE, why + "Give your ultracompost to the tool leprechaun. He has it at every patch", "Leave your ultracompost here", "", new Supply(ItemID.BUCKET_ULTRACOMPOST, "Ultracompost", 1));
	}

	private static Errand take(Bag bag, int amount)
	{
		String what = bag.stored == 0 ? "your bottomless bucket" : Math.min(amount, bag.stored) + " ultracompost";
		Errand take = new Errand(Kind.TAKE, "Get " + what + " from the tool leprechaun", "Get " + what + " here", what, null);
		take.bottomless = bag.stored == 0;
		take.amount = take.bottomless ? 1 : Math.min(amount, bag.stored);
		take.some = !take.bottomless && take.amount < bag.stored;
		return take;
	}
}
