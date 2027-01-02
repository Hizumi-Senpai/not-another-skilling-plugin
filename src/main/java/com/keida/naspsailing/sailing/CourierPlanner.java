package com.keida.naspsailing.sailing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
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
	/** Only this many of the best offers are tried together. Beyond that it's slow and changes nothing. */
	private static final int WORTH_COMBINING = 12;
	/** A board only offers some of its tasks at a time, so what it could offer has to be taken with a pinch of salt. */
	private static final double LUCK = 0.7;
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
		double xp = left.stream().mapToInt(d -> d.getTask().getXp()).sum();
		double seconds = BOARD_SECONDS;
		Port at = start;
		while (!left.isEmpty())
		{
			Port from = at;
			Port next = left.stream().map(Delivery::getNextPort).min(Comparator.comparingInt(from::distanceTo)).get();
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

	private static int toBoard(Port port)
	{
		return Arrays.stream(Port.values()).filter(Port::hasBoard).mapToInt(port::distanceTo).min().orElse(0);
	}

	/** What a board is likely to be worth in XP an hour. */
	private double rate(Port board, int level)
	{
		List<Courier> offered = tasks.stream().filter(t -> t.getBoard() == board && canDo(t, level)).collect(Collectors.toList());
		int free = Math.min(3, slots(level));
		return worth.computeIfAbsent(board + " " + offered.size() + " " + free, k ->
		{
			List<Courier> best = pick(offered, List.of(), free, board);
			return best.isEmpty() ? 0 : LUCK * rate(best.stream().map(c -> new Delivery(c, 0, 0)).collect(Collectors.toList()), board);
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
