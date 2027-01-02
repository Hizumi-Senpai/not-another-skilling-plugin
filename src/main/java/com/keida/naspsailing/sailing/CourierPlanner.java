package com.keida.naspsailing.sailing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/** Works out which courier tasks pay best together, and which notice board to go to for them. */
public final class CourierPlanner
{
	/** Seconds in a game tick. */
	private static final double TICK = 0.6;
	/** Seconds to dock, step ashore, deal with crates and get back under way. */
	private static final double STOP_SECONDS = 25;
	private static final double CRATE_SECONDS = 6;
	private static final double BOARD_SECONDS = 15;
	/** Slowing down for something to chart, clicking it and getting going again. */
	private static final double CHART_SECONDS = 8;
	/** Only this many of the best offers are tried together. Beyond that it's slow and changes nothing. */
	private static final int WORTH_COMBINING = 12;
	/** A board shows eight of its tasks at a time, and about one in four is a bounty. */
	private static final int ON_BOARD = 6;
	/** How many times to draw that many, to see what a board gives on average. */
	private static final int DRAWS = 12;
	/** How long the player is expected to keep going, in seconds. Spreads out the trip to a board that's further off. */
	private static final double SESSION = 20 * 60;

	private final double tilesPerSecond;
	private final Collection<Courier> tasks;
	/** What each board is worth, by board, how many of its tasks are open and how many fit. Working it out takes a while. */
	private final Map<String, Double> worth = new ConcurrentHashMap<>();

	/**
	 * @param tilesPerTick the boat's speed: 1.5 for the first hulls, 2 from teak
	 * @param tasks every courier task there is
	 */
	public CourierPlanner(double tilesPerTick, Collection<Courier> tasks)
	{
		this.tasks = tasks;
		tilesPerSecond = tilesPerTick / TICK;
	}

	/** How many tasks can be held at once. */
	public static int slots(int level)
	{
		return level >= 84 ? 5 : level >= 56 ? 4 : level >= 28 ? 3 : level >= 7 ? 2 : 1;
	}

	/** The offers to take, best together with what's already been taken. Fewer than the free slots if more would only slow things down. */
	public List<Courier> pick(Collection<Courier> offers, Collection<Delivery> held, int free, Port here)
	{
		List<Courier> worthwhile = offers.stream()
			.sorted(Comparator.comparingDouble((Courier c) -> -rate(List.of(new Delivery(c, 0, 0)), here)))
			.limit(WORTH_COMBINING).collect(Collectors.toList());
		Search search = new Search(worthwhile, held, free, here);
		search.from(0, new ArrayList<>());
		return search.best;
	}

	/** Tries every combination that fits. */
	private final class Search
	{
		private final List<Courier> offers;
		private final Collection<Delivery> held;
		private final int free;
		private final Port here;
		private List<Courier> best = List.of();
		private double bestRate;

		private Search(List<Courier> offers, Collection<Delivery> held, int free, Port here)
		{
			this.offers = offers;
			this.held = held;
			this.free = free;
			this.here = here;
		}

		private void from(int next, List<Courier> chosen)
		{
			if (!chosen.isEmpty())
			{
				List<Delivery> all = new ArrayList<>(held);
				chosen.forEach(c -> all.add(new Delivery(c, 0, 0)));
				double rate = rate(all, here);
				if (rate > bestRate)
				{
					bestRate = rate;
					best = new ArrayList<>(chosen);
				}
			}
			for (int i = next; i < offers.size() && chosen.size() < free; i++)
			{
				chosen.add(offers.get(i));
				from(i + 1, chosen);
				chosen.remove(chosen.size() - 1);
			}
		}
	}

	/** XP an hour from doing all of these, starting at this port and always going to the closest stop next. */
	public double rate(Collection<Delivery> deliveries, Port start)
	{
		List<Delivery> left = new ArrayList<>(deliveries);
		double xp = 0;
		for (Delivery delivery : left)
		{
			xp += delivery.getTask().getXp();
		}
		double seconds = BOARD_SECONDS;
		Port at = start;
		while (!left.isEmpty())
		{
			Port next = null;
			for (Delivery delivery : left)
			{
				next = next == null || at.distanceTo(delivery.getNextPort()) < at.distanceTo(next) ? delivery.getNextPort() : next;
			}
			seconds += at.distanceTo(next) / tilesPerSecond + STOP_SECONDS;
			List<Delivery> after = new ArrayList<>();
			for (Delivery delivery : left)
			{
				if (delivery.getNextPort() != next)
				{
					after.add(delivery);
					continue;
				}
				seconds += delivery.getLeft() * CRATE_SECONDS;
				if (!delivery.isFetched())
				{
					after.add(new Delivery(delivery.getTask(), delivery.getTask().getCrates(), 0));
				}
			}
			left = after;
			at = next;
		}
		// Ending up somewhere without a notice board means sailing on for the next tasks.
		return xp * 3600 / (seconds + toBoard(at) / tilesPerSecond);
	}

	/** Whether charting something in passing beats sailing straight on. @param detour how many more tiles it takes */
	public boolean isWorthIt(double detour, double xpPerHour)
	{
		return (detour / tilesPerSecond + CHART_SECONDS) * xpPerHour / 3600 < Voyage.CHART_XP;
	}

	private static int toBoard(Port port)
	{
		return port.hasBoard() ? 0 : Arrays.stream(Port.values()).filter(Port::hasBoard).mapToInt(port::distanceTo).min().orElse(0);
	}

	/** What a board gives in XP an hour on average, with the best of what it shows. */
	private double rate(Port board, int level)
	{
		List<Courier> offered = tasks.stream().filter(t -> t.getBoard() == board && canDo(t, level)).collect(Collectors.toList());
		int free = slots(level);
		return worth.computeIfAbsent(board + " " + offered.size() + " " + free, k ->
		{
			// One great task doesn't make a great board, since it's hardly ever up. The same draws every time, so the plan doesn't change by itself.
			Random random = new Random(board.ordinal());
			double total = 0;
			for (int i = 0; i < DRAWS; i++)
			{
				Collections.shuffle(offered, random);
				Search search = new Search(offered.subList(0, Math.min(ON_BOARD, offered.size())), List.of(), free, board);
				search.from(0, new ArrayList<>());
				total += search.bestRate;
			}
			return total / DRAWS;
		});
	}

	/** The best XP an hour couriers offer at this level, or 0 if there are none. */
	public double bestRate(int level)
	{
		return boards(level).stream().mapToDouble(b -> rate(b, level)).max().orElse(0);
	}

	/**
	 * The notice board to go to.
	 *
	 * @param x and y where the player is
	 * @return null if there's nothing to take anywhere
	 */
	public Port bestBoard(int level, int x, int y)
	{
		return boards(level).stream().max(Comparator.comparingDouble(b ->
			rate(b, level) * SESSION / (SESSION + Math.hypot(b.getX() - x, b.getY() - y) / tilesPerSecond))).orElse(null);
	}

	private List<Port> boards(int level)
	{
		return tasks.stream().filter(t -> canDo(t, level)).map(Courier::getBoard).filter(b -> b.hasBoard() && b.getLevel() <= level)
			.distinct().collect(Collectors.toList());
	}

	private static boolean canDo(Courier task, int level)
	{
		return task.getLevel() <= level && task.getFrom().getLevel() <= level && task.getTo().getLevel() <= level;
	}
}
