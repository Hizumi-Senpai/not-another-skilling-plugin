package com.keida.nasp;

/**
 * Something to do at the tool leprechaun. All of it is worked out together, so one visit to him is enough at each patch:
 * have herbs noted, leave compost with him, and take as much as the next patches need.
 */
final class Errand
{
	/** What a herb patch gives on a good day. */
	static final int HARVEST = 9;

	enum Kind
	{
		/** Use what's been picked on him. */
		NOTE,
		/** Leave compost with him. */
		STORE,
		/** Take compost out. */
		TAKE,
		/** Leave empty buckets with him. */
		BUCKETS,
		/** Nothing he can help with: empty plant pots to drop, or whatever the player can do without. */
		POTS, DROP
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
		int emptyBuckets;
		/** Empty plant pots, which are what's left of saplings. */
		int pots;
		/** Whether the player is dropping those now. One gone makes room, but the rest should go too. */
		boolean dropping;
		/** Whether herbs go in a sack and not in the inventory. */
		boolean sack;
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
	/** In words, for the panel, over his head and over his window. */
	final String todo;
	final String sign;
	final String inside;

	private Errand(Kind kind, String todo, String sign, String inside)
	{
		this.kind = kind;
		this.todo = todo;
		this.sign = sign;
		this.inside = inside;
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
		boolean tight = herbs && next > 0 && !bag.sack && bag.notable > 1 && bag.empty < HARVEST;
		int wanted = wanted(bag, moment != Moment.LEAVING, next);
		boolean has = bag.stored > 0 || bag.bottomless;
		if (moment == Moment.LEAVING)
		{
			return tight ? note(picked, "Before you go: ") : null;
		}
		if (moment == Moment.PICKING && (full && bag.pots > Math.max(1, bag.notable) || bag.dropping && bag.pots > 0))
		{
			return new Errand(Kind.POTS, why + "Drop your empty plant pots", "Drop these first", "");
		}
		if (moment == Moment.PICKING && full)
		{
			return !herbs || bag.notable > 1 ? note(picked, why) : bag.compost > 1 || bag.notedCompost > 0 ? store(why)
				: bag.emptyBuckets > 0 ? new Errand(Kind.BUCKETS, why + "Give your empty buckets to the tool leprechaun", "Leave your buckets here", "Store your empty buckets")
				: bag.notable > 0 ? note(picked, why) : new Errand(Kind.DROP, why + "Drop something you don't need", "Make some room first", "");
		}
		if (moment == Moment.COMPOSTING && bag.compost == 0 && (has || bag.notedCompost > 0))
		{
			return tight || (full && bag.notable > 0) ? note(picked, why) : bag.notedCompost > 0 ? store(why) : take(bag, wanted);
		}
		if (open && bag.notedCompost > 0)
		{
			return store("");
		}
		return open && has && bag.compost < wanted && !full ? take(bag, wanted - bag.compost) : null;
	}

	/** How many buckets to have on the player: for every patch that's left if they fit next to a harvest, and always one for here. */
	static int wanted(Bag bag, boolean here, int next)
	{
		int least = here ? 1 : 0;
		int room = bag.empty + bag.notable + bag.emptyBuckets + bag.compost - (bag.sack ? 1 : HARVEST);
		return Math.min(least + next, Math.max(least, room));
	}

	private static Errand note(String picked, String why)
	{
		String click = why.isEmpty() || why.endsWith(". ") ? "Click " : "click ";
		return new Errand(Kind.NOTE, why + click + picked + ", then the tool leprechaun, to note them", "Use " + picked + " on him", "Close this, then use " + picked + " on him");
	}

	/** Not one for him either: there's nothing to plant, on the player or in the bank. */
	static Errand outOf(String name)
	{
		return new Errand(Kind.DROP, "You have no " + name + " left. Press Next stop to go on", "No " + name + " left", "");
	}

	private static Errand store(String why)
	{
		return new Errand(Kind.STORE, why + "Give your ultracompost to the tool leprechaun. He has it at every patch", "Leave your ultracompost here", "Click All, then your ultracompost");
	}

	private static Errand take(Bag bag, int amount)
	{
		String what = bag.stored == 0 ? "your bottomless bucket" : Math.min(amount, bag.stored) + " ultracompost";
		return new Errand(Kind.TAKE, "Get " + what + " from the tool leprechaun", "Get " + what + " here", "Take " + what);
	}
}
