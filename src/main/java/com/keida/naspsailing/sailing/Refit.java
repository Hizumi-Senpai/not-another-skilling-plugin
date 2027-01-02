package com.keida.naspsailing.sailing;

import com.keida.naspsailing.core.Lines;
import com.keida.naspsailing.core.Supply;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Something to build on the boat that a trial asks for or that makes training faster, and what it's worth. The list is in refits.txt. */
public final class Refit
{
	/** Before the first trial opens a raft does fine, as long as it can take the gentle rapids and a few knocks. */
	private static final int FIRST_TRIAL = 30;
	/** Shipwrights build parts up to mahogany and mithril for a fee, for people without the Construction level. */
	private static final int FOR_A_FEE = 55;
	/** Saving less time than this, in hours, isn't worth the trouble. */
	private static final double WORTH_IT = 0.25;
	/** With less than this to go, neither is anything that only helps a little. */
	private static final double NEARLY_THERE = 1;

	/** Tiles a tick by what the hull is made of, plain wood first. */
	private static final double[] SPEEDS = {1.5, 1.5, 2, 2, 2.5, 2.5, 3};
	/** The wiki has a boat that's a fifth faster give about 15% more, since stopping and turning take as long as ever. */
	private static final double SPEED_COUNTS = 0.75;
	/** What a crystal extractor gives an hour. */
	private static final int EXTRACTOR = 13_700;
	/** Each better hook gets salvage about this much more often, and these are the levels for them. */
	private static final double PER_HOOK = 1.05;
	private static final int[] HOOKS = {15, 21, 27, 44, 59, 74, 86};
	/** From the large wrecks up the rates are for two hooks, which only fit on a sloop. One gives this much of that. */
	private static final int TWO_HOOKS = 53;
	private static final double ONE_HOOK = 0.75;

	/**
	 * What kind of part it is, which is also the order the plugin reads them off a boat in. The first is what kind of boat it is. From
	 * the hook on, 0 is not having one and -1 not knowing.
	 */
	public enum Part
	{
		BOAT, HULL, SAILS, HELM, KEEL, FOCUS, HOOK, STATION, CATCHER, INOCULATION, EXTRACTOR, BRAZIER, HOLD, KEG, CANNON, NET
	}

	/** What it's good for. Raft and skiff are for before the first trial, and the last one is for the parts any boat has. */
	private enum Use
	{
		SAIL, TRIALS, SEA, COURIERS, SALVAGE, TRAWL, BOUNTY, RAFT, SKIFF, ANY;

		private boolean isFor(Method method)
		{
			return this == TRAWL ? method == Method.TRAWLING : this == BOUNTY ? method == Method.BOUNTIES : this == SAIL ? method != Method.SALVAGING : this == TRIALS ? method.isTrial() : this == SEA ? method.isTrial() || method == Method.SALVAGING
				: this == COURIERS ? method == Method.COURIERS : this == SALVAGE && method == Method.SALVAGING;
		}
	}

	private static final Set<Part> ON_BOARD = EnumSet.of(Part.HULL, Part.SAILS, Part.HELM, Part.KEEL, Part.BRAZIER);
	private static final Set<Part> ON_RAFTS = EnumSet.of(Part.HOOK, Part.HOLD, Part.CANNON);
	private static final List<Refit> ALL = Lines.of("refits.txt").stream().map(Refit::new).collect(Collectors.toList());
	/** What each kind of boat is made of, by how the game numbers those. */
	private static final Map<Integer, List<Refit>> PARTS = Lines.of("parts.txt").stream().map(l -> l.split(" \\| ", 2))
		.collect(Collectors.groupingBy(l -> Integer.parseInt(l[0]), Collectors.mapping(l -> new Refit(l[1]), Collectors.toList())));

	private final Part part;
	/** Which version of the part it is, as the game counts them. */
	private final int tier;
	private final int sailing;
	private final int construction;
	private final Use use;
	/** What can't be done without it, or null. */
	private final Method opens;
	/** Where its plans have to be found first and the variable that says whether they have been, or null and 0. */
	private final String plans;
	private final int found;
	private final String name;
	private final String why;
	private final List<Supply> materials = new ArrayList<>();

	private Refit(String line)
	{
		String[] parts = line.split(" \\| ");
		part = Part.valueOf(parts[0]);
		tier = Integer.parseInt(parts[1]);
		sailing = Integer.parseInt(parts[2]);
		construction = Integer.parseInt(parts[3]);
		use = Use.valueOf(parts[4]);
		opens = parts[5].equals("-") ? null : Method.valueOf(parts[5]);
		int space = parts[6].lastIndexOf(' ');
		plans = space < 0 ? null : parts[6].substring(0, space);
		found = space < 0 ? 0 : Integer.parseInt(parts[6].substring(space + 1));
		name = parts[7];
		why = parts[8];
		for (String material : parts[9].split(", "))
		{
			String[] words = material.split(" ", 3);
			materials.add(new Supply(Integer.parseInt(words[0]), words[2], Integer.parseInt(words[1])));
		}
	}

	/**
	 * The next thing to get for the boat, or null if there's nothing worth it before the goal. What it takes to
	 * start something comes first, then what saves the most time, then other help, and after that what to get ready for a later level.
	 *
	 * @param boats what the best raft, skiff and sloop have in {@link Part} order, each null without one
	 * @param on what the player is happy to do
	 * @param hours how long it takes to the goal with these boats, and how much of that something saves
	 */
	public static Refit next(int[][] boats, int level, int construction, int goal, Collection<Method> on, double hours, ToDoubleFunction<Refit> saved)
	{
		if (level >= goal)
		{
			return null;
		}
		if (goal <= FIRST_TRIAL && !on.contains(Method.SALVAGING))
		{
			int[] boat = boats[Boat.SKIFF] != null ? boats[Boat.SKIFF] : boats[Boat.RAFT];
			Use early = boats[Boat.SKIFF] != null ? Use.SKIFF : Use.RAFT;
			return boat == null ? null : ALL.stream().filter(r -> r.use == early && boat[r.part.ordinal()] < r.tier && r.sailing <= goal).findFirst().orElse(null);
		}
		Refit best = null;
		double most = -1;
		for (Refit refit : ALL)
		{
			if (!refit.isMissing(boats, on, goal) || refit.isBeaten(boats, level, construction, on, goal))
			{
				continue;
			}
			double saves = refit.isMeasured() ? saved.applyAsDouble(refit) : 0;
			Method opens = refit.opens(boats, on, goal);
			if (opens == null && (refit.isMeasured() ? saves < WORTH_IT : hours < NEARLY_THERE))
			{
				continue;
			}
			// Each group stays below the one before it: a later level counts for less, and nobody saves ten thousand hours.
			double worth = !refit.isReady(level, construction) ? 1 - refit.sailing / 100.0 : opens != null && opens.getLevel() <= level ? 10_000 : saves > 0 ? 2 + saves : 1.5;
			if (worth > most)
			{
				best = refit;
				most = worth;
			}
		}
		return best;
	}

	/**
	 * Everything that can go on one boat right now and is better than what's there, with the best version of each. The parts it's made of
	 * count whatever the player does, and the rest only if it's for something they do.
	 *
	 * @param type what kind of boat, as the game numbers them
	 */
	public static List<Refit> ready(int[][] boats, int type, int level, int construction, int goal, Collection<Method> on)
	{
		List<Refit> ready = new ArrayList<>();
		for (Part part : List.of(Part.HULL, Part.KEEL, Part.SAILS, Part.HELM))
		{
			PARTS.get(type).stream().filter(r -> r.part == part && r.tier > boats[type][part.ordinal()] && r.isReady(level, construction)).max(Comparator.comparingInt(r -> r.tier)).ifPresent(ready::add);
		}
		ALL.stream().filter(r -> r.part != Part.BOAT && ready.stream().noneMatch(o -> o.part == r.part) && r.part.ordinal() > Part.KEEL.ordinal() && r.kind(boats, on) == type
			&& r.isMissing(boats, on, goal) && r.isReady(level, construction) && !r.isBeaten(boats, level, construction, on, goal)).forEach(ready::add);
		return ready;
	}

	/**
	 * The next version of each part that opens by the goal, so the materials can be bought ahead. The ones that open first come first.
	 *
	 * @param ready what goes on before that
	 */
	public static List<Refit> later(int[][] boats, int type, int level, int construction, int goal, Collection<Method> on, List<Refit> ready)
	{
		Map<Part, Refit> next = new EnumMap<>(Part.class);
		Stream<Refit> more = ALL.stream().filter(r -> r.part.ordinal() > Part.KEEL.ordinal() && r.kind(boats, on) == type && r.isMissing(boats, on, goal));
		Stream.concat(PARTS.get(type).stream(), more)
			.filter(r -> r.sailing > level && r.sailing <= goal && !r.isTooHard(construction) && r.tier > boats[type][r.part.ordinal()] && ready.stream().noneMatch(o -> o.part == r.part && o.tier >= r.tier))
			.forEach(r -> next.merge(r.part, r, (a, b) -> a.sailing <= b.sailing ? a : b));
		return next.values().stream().sorted(Comparator.comparingInt(r -> r.sailing)).collect(Collectors.toList());
	}

	/** What the player could do but for this, or null. A better version will do. */
	private Method opens(int[][] boats, Collection<Method> on, int goal)
	{
		return ALL.stream().filter(r -> r.part == part && r.use == use && r.tier <= tier && r.opens != null && r.isMissing(boats, on, goal)).map(r -> r.opens).findFirst().orElse(null);
	}

	private boolean isMissing(int[][] boats, Collection<Method> on, int goal)
	{
		if (sailing > goal || on.stream().noneMatch(use::isFor) || (opens != null && (!on.contains(opens) || opens.getLevel() >= goal)))
		{
			return false;
		}
		int[] boat = boats[kind(boats, on)];
		if (part == Part.BOAT)
		{
			return boats[tier] == null && (tier != Boat.SKIFF || boats[Boat.SLOOP] == null || on.stream().anyMatch(Method::isTrial));
		}
		// Without the boat it goes on, that comes first. A raft doesn't have room for much. And what isn't known isn't called missing.
		return boat != null && (boat[0] > Boat.RAFT || ON_RAFTS.contains(part)) && boat[part.ordinal()] >= 0 && boat[part.ordinal()] < tier;
	}

	/** Whether there's a better version that can go on right now, or this one has to wait and an earlier one doesn't. */
	private boolean isBeaten(int[][] boats, int level, int construction, Collection<Method> on, int goal)
	{
		return part != Part.BOAT && ALL.stream().anyMatch(r -> r.part == part && r.use == use && r != this && r.isMissing(boats, on, goal)
			&& (r.tier > tier ? r.isReady(level, construction) : !isReady(level, construction)));
	}

	/** Whether the levels are there, or a shipwright can help out. */
	private boolean isReady(int level, int construction)
	{
		return sailing <= level && !isTooHard(construction);
	}

	/** Which boat it goes on. Trials are always done in a skiff, and salvaging is best on the biggest boat there is. */
	private int kind(int[][] boats, Collection<Method> on)
	{
		boolean salvage = use == Use.SALVAGE || use == Use.TRAWL || use == Use.BOUNTY || (use == Use.SEA && on.stream().noneMatch(Method::isTrial));
		return salvage ? biggest(boats) : Boat.SKIFF;
	}

	/** What kind of boat this goes on. */
	public int getBoat(int[][] boats, Collection<Method> on)
	{
		return use == Use.RAFT ? Boat.RAFT : kind(boats, on);
	}

	/** Whether it's picked on the schematics board at the Shipyard. Everything else is built on the boat, with a hammer and a saw. */
	public boolean isOnBoard()
	{
		return ON_BOARD.contains(part);
	}

	/** Words that say what kind of part it is, one of which is on its button. */
	public List<String> getWords()
	{
		return part == Part.HULL ? List.of("hull", "base") : part == Part.SAILS ? List.of("sail", "mast") : List.of(part.name().toLowerCase(Locale.ENGLISH));
	}

	private static int biggest(int[][] boats)
	{
		return boats[Boat.SLOOP] != null ? Boat.SLOOP : boats[Boat.SKIFF] != null ? Boat.SKIFF : Boat.RAFT;
	}

	/** Tiles a tick with this hull. */
	public static double speed(int[] boat)
	{
		return SPEEDS[Math.min(boat[Part.HULL.ordinal()], SPEEDS.length - 1)];
	}

	/** Whether we know what it does for XP. */
	private boolean isMeasured()
	{
		return part == Part.HULL || part == Part.HOOK || part == Part.EXTRACTOR || (part == Part.BOAT && use == Use.SALVAGE);
	}

	/** The level from which a better version takes over that the player could build, which is as long as this one counts. */
	public int getUntil(int construction)
	{
		return ALL.stream().filter(r -> r.part == part && r.use == use && r.tier > tier && !r.isTooHard(construction)).mapToInt(r -> r.sailing).min().orElse(Integer.MAX_VALUE);
	}

	/** The boats with this on the one it's for. */
	public int[][] fit(int[][] boats)
	{
		int[][] after = Arrays.stream(boats).map(b -> b == null ? null : b.clone()).toArray(int[][]::new);
		if (part == Part.BOAT)
		{
			after[tier] = after[biggest(boats)] == null ? new int[Part.values().length] : after[biggest(boats)].clone();
			after[tier][0] = tier;
			return after;
		}
		for (int i = 0; i < after.length; i++)
		{
			if (after[i] != null && (use == Use.SALVAGE ? i == biggest(boats) : use != Use.SEA ? i == Boat.SKIFF : true))
			{
				after[i][part.ordinal()] = Math.max(after[i][part.ordinal()], tier);
			}
		}
		return after;
	}

	/**
	 * What the boat makes of the usual XP an hour. That goes by the hull and hook most people have by then.
	 *
	 * @param speed how fast a boat the rate for couriers is for, in tiles a tick
	 */
	public static double rate(Method method, int level, double usual, int[][] boats, double speed)
	{
		boolean salvaging = method == Method.SALVAGING;
		int[] boat = boats[salvaging ? biggest(boats) : Boat.SKIFF];
		if (boat == null || usual <= 0 || method == Method.CHARTING)
		{
			return usual;
		}
		double hull = speed(boat);
		if (method == Method.COURIERS)
		{
			return usual * (1 + SPEED_COUNTS * (Math.max(hull, speed) / speed - 1));
		}
		double extra = boat[Part.EXTRACTOR.ordinal()] > 0 ? EXTRACTOR : 0;
		if (!salvaging)
		{
			return usual * (1 + SPEED_COUNTS * (hull / (method == Method.GWENITH ? SPEEDS[4] : SPEEDS[2]) - 1)) + extra;
		}
		int hook = boat[Part.HOOK.ordinal()];
		long most = Arrays.stream(HOOKS).filter(l -> l <= level).count();
		return usual * (hook < 0 ? 1 : Math.pow(PER_HOOK, Math.min(hook, most) - most)) * (level >= TWO_HOOKS && boats[Boat.SLOOP] == null ? ONE_HOOK : 1) + extra;
	}

	public static Set<Integer> items()
	{
		return Stream.concat(ALL.stream(), PARTS.values().stream().flatMap(List::stream)).flatMap(r -> r.materials.stream()).map(Supply::getItemId).collect(Collectors.toSet());
	}

	public String getName()
	{
		return name;
	}

	/** Whether this is a boat and not something to build on one. */
	public boolean isBoat()
	{
		return part == Part.BOAT;
	}

	public int getSailing()
	{
		return sailing;
	}

	public int getConstruction()
	{
		return construction;
	}

	public String getWhy()
	{
		return why;
	}

	/** Where to find its plans, or null if it doesn't take any. */
	public String getPlans()
	{
		return plans;
	}

	/** The variable that's 1 once the plans have been found. */
	public int getFound()
	{
		return found;
	}

	/** Whether the Construction level is too low for it, and a shipwright can't help out either. */
	public boolean isTooHard(int level)
	{
		return level < construction && sailing > FOR_A_FEE;
	}

	public List<Supply> getMaterials()
	{
		return materials;
	}
}
