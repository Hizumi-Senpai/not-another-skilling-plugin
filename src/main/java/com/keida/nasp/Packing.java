package com.keida.nasp;

import com.keida.nasp.core.Option;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.Revival;
import com.keida.nasp.farming.Stamina;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.runelite.api.gameval.ItemID;

/** Getting ready for a run: look in the bank, buy what's missing, take it all out, and make it fit. */
final class Packing
{
	static final int INVENTORY = 28;
	/** Slots left alone for whatever else the player likes to carry. */
	static final int SPARE = 2;
	/** From this many buckets of compost on, they go along as notes. */
	private static final int MANY_BUCKETS = 3;

	enum Step
	{
		CHECK("First, check your bank"),
		BUY("Buy what's missing"),
		TAKE("Take these out"),
		/** Everything's there, but so is too much else. */
		ROOM("Make room for bird nests"),
		READY("Ready");

		private final String label;

		Step(String label)
		{
			this.label = label;
		}

		String getLabel()
		{
			return label;
		}
	}

	static final class Line
	{
		final Supply need;
		/** Still to come out of the bank, or to be swapped from notes. */
		final int toTake;
		final int toBuy;
		final long price;
		/** Payments are taken as notes, which gardeners accept, so a pile of them fits in one slot. A lot of compost too. */
		final boolean noted;
		private final boolean stacks;
		private final boolean carrying;
		private final int away;
		/** Whether some of it is on the player as notes that have to go in the bank first. */
		private boolean swap;

		Line(Supply need, int carried, int owned, long price, boolean payment, boolean extra)
		{
			this.need = need;
			// The tool leprechaun takes notes too, and hands out buckets at every patch.
			boolean bulk = need.getItemId() == ItemID.BUCKET_ULTRACOMPOST && need.getQuantity() >= MANY_BUCKETS;
			noted = (payment || bulk) && need.getQuantity() > 1 && !need.isStacking();
			// Tools come one at a time, and coins and tabs stack. Potions and buckets don't.
			stacks = noted || need.isStacking() || (extra && !Stamina.allItems().contains(need.getItemId()) && !CropPack.COMPOST.contains(need.getItemId()));
			carrying = carried > 0;
			away = owned - carried;
			toTake = Math.max(0, need.getQuantity() - carried);
			toBuy = Math.max(0, need.getQuantity() - owned);
			this.price = price;
		}

		/** How many of these can come out of the bank right now. */
		int getTakeNow()
		{
			return Math.max(0, toTake - toBuy);
		}

		/** Whether the player has all of it. */
		boolean isTaken()
		{
			return toTake == 0;
		}

		/** Whether the bank's Note switch has to be flipped before taking this. @param notes whether it's on @param stackable never comes as a note */
		boolean isWrongWay(boolean notes, boolean stackable)
		{
			return getTakeNow() > 0 && !stackable && noted != notes;
		}

		/** Whether there's more in the bank. */
		boolean hasSpare()
		{
			return away > 0;
		}

		/** Whether what the bank has isn't enough without the notes the player is carrying. */
		boolean isSwap()
		{
			return swap;
		}

		/** Inventory slots all of it takes up. */
		int getSlots()
		{
			return stacks ? 1 : need.getQuantity();
		}

		/** Slots that are still empty. */
		int slotsStillNeeded()
		{
			return toTake == 0 || (stacks && carrying) ? 0 : stacks ? 1 : toTake;
		}
	}

	private final List<Line> lines = new ArrayList<>();
	/** What the trips after this one need as well, while the player is buying things anyway. */
	private final List<Line> ahead = new ArrayList<>();
	private Step step;
	/** Slots the run has to end with for bird nests, and how many of the ones on the list are still taken by then. */
	private int nests;
	private int kept;
	private int toClear;
	/** Something to add under the list, or null. */
	private String note;
	/** What the player has on them that this trip doesn't need, in words, or null. */
	private String spare;
	private String tip;
	private Set<Integer> worn = Set.of();

	/**
	 * @param planting what goes in each patch on this run
	 * @param extras tools, coins and teleports to bring
	 * @param carried what's in the inventory or worn, leaving out saplings that are noted because those can't be planted
	 * @param owned inventory and bank together
	 * @param checked whether the bank has been opened recently enough to trust
	 * @param canBuy false for ironmen
	 */
	Packing(Collection<Option> planting, Collection<Supply> extras, Map<Integer, Integer> carried, Map<Integer, Integer> owned, boolean checked, boolean canBuy,
		Map<Integer, Long> prices)
	{
		Map<Integer, Supply> needs = new LinkedHashMap<>();
		Set<Integer> payments = new HashSet<>();
		Set<Integer> extraItems = new HashSet<>();
		for (Option option : planting)
		{
			option.getPlant().addTo(needs);
			if (option.getPayment() != null)
			{
				option.getPayment().addTo(needs);
				payments.add(option.getPayment().getItemId());
			}
		}
		extras.forEach(e -> e.addTo(needs));
		extras.forEach(e -> extraItems.add(e.getItemId()));
		for (Supply need : needs.values())
		{
			int id = need.getItemId();
			lines.add(new Line(need, carried.getOrDefault(id, 0), owned.getOrDefault(id, 0), prices.getOrDefault(id, 0L),
				payments.contains(id), extraItems.contains(id)));
		}

		if (lines.stream().allMatch(l -> l.toTake == 0))
		{
			step = Step.READY;
		}
		else if (!checked)
		{
			step = Step.CHECK;
		}
		else if (canBuy && isShort())
		{
			step = Step.BUY;
		}
		else
		{
			// An ironman who's short takes what there is and goes.
			step = lines.stream().anyMatch(l -> l.getTakeNow() > 0) ? Step.TAKE : Step.READY;
		}
	}

	/** Only what the player has. For when there's nothing to plant: that's worth a stop at the bank for a teleport, but not a trip to the Exchange. */
	static List<Supply> owned(Collection<Supply> extras, Map<Integer, Integer> owned)
	{
		return extras.stream().filter(e -> owned.getOrDefault(e.getItemId(), 0) >= e.getQuantity()).collect(Collectors.toList());
	}

	/** Gear for something other than farming. Whatever isn't in the bank has to come from elsewhere. */
	static Packing gear(Collection<Supply> gear, Map<Integer, Integer> carried, Map<Integer, Integer> owned, boolean checked)
	{
		return new Packing(gear, carried, owned, checked);
	}

	private Packing(Collection<Supply> gear, Map<Integer, Integer> carried, Map<Integer, Integer> owned, boolean checked)
	{
		Map<Integer, Supply> needs = new LinkedHashMap<>();
		gear.forEach(g -> g.addTo(needs));
		needs.forEach((id, need) -> lines.add(new Line(need, carried.getOrDefault(id, 0), owned.getOrDefault(id, 0), 0, false, false)));
		step = lines.stream().allMatch(l -> l.toTake == 0) ? Step.READY : !checked ? Step.CHECK
			: lines.stream().anyMatch(l -> l.getTakeNow() > 0) ? Step.TAKE : Step.READY;
	}

	Packing withNote(String text)
	{
		note = text;
		return this;
	}

	/** @param spare what's in the inventory for no reason, in words, or null @param tip a way to bring less, or null @param worn items that don't take up a slot */
	Packing with(String spare, String tip, Set<Integer> worn)
	{
		this.tip = tip;
		this.spare = spare;
		this.worn = worn;
		return this;
	}

	/** @param notes saplings the player has as notes, which can't be planted */
	Packing withNotes(Map<Integer, Integer> notes)
	{
		lines.forEach(l -> l.swap = l.getTakeNow() > 0 && l.away - notes.getOrDefault(l.need.getItemId(), 0) < l.getTakeNow());
		return this;
	}

	/** @param room how many slots to have free for them, or 0 @param stays which items on the list are still there at the end @param empty how many slots are free now */
	Packing withNests(int room, IntPredicate stays, int empty)
	{
		nests = room;
		kept = getInBag().stream().filter(l -> stays.test(l.need.getItemId())).mapToInt(Line::getSlots).sum();
		toClear = getSlotsToClear(empty);
		step = step == Step.READY && toClear > 0 ? Step.ROOM : step;
		return this;
	}

	/** What to do now, in a few words. */
	String getTodoText()
	{
		return step == Step.ROOM ? "Put away " + Format.count(toClear, "thing") + " you don't need, to have room for bird nests"
			: step == Step.TAKE && getToTake().stream().allMatch(Line::isSwap) ? "Use the noted saplings on a banker" : step.getLabel();
	}

	String getTip()
	{
		return tip;
	}

	String getSpare()
	{
		return spare;
	}

	/** @param all everything to plant on this trip and the ones after it */
	void buyAlso(Packing all)
	{
		all.lines.stream().filter(l -> l.toBuy > lines.stream().filter(o -> o.need.getItemId() == l.need.getItemId()).mapToInt(o -> o.toBuy).sum()).forEach(ahead::add);
		step = ahead.isEmpty() ? step : Step.BUY;
	}

	/** What to buy for this trip, and for the ones after it. */
	private Stream<Line> toBuy()
	{
		return Stream.concat(lines.stream().filter(l -> l.toBuy > 0 && ahead.stream().noneMatch(a -> a.need.getItemId() == l.need.getItemId())), ahead.stream());
	}

	/** Puts something on the list for the way to the Exchange. */
	void bring(Supply item, Map<Integer, Integer> carried, Map<Integer, Integer> owned)
	{
		int id = item.getItemId();
		if (lines.stream().noneMatch(l -> l.need.getItemId() == id))
		{
			lines.add(new Line(item, carried.getOrDefault(id, 0), owned.getOrDefault(id, 0), 0, false, true));
		}
	}

	/** Whether there's something to take out of the bank now. That can be before the rest is bought. */
	boolean isTakingOut()
	{
		return step == Step.TAKE || (step == Step.BUY && !getToTake().isEmpty());
	}

	/** Whether all of it goes in one inventory with a little room left, and what's left of it next to the nests. */
	boolean isFitting()
	{
		return isFitting(SPARE);
	}

	/** @param spare how many slots have to be left */
	boolean isFitting(int spare)
	{
		return getSlots() <= INVENTORY - spare && (nests == 0 || kept + nests <= INVENTORY);
	}

	String getNote()
	{
		return note;
	}

	Step getStep()
	{
		return step;
	}

	/** Whether something needed isn't in the inventory or the bank as far as we know. */
	boolean isShort()
	{
		return lines.stream().anyMatch(l -> l.toBuy > 0);
	}

	/** Everything for this run, whether or not it still has to be taken out. */
	List<Line> getLines()
	{
		return lines;
	}

	List<Integer> getItems()
	{
		return lines.stream().map(l -> l.need.getItemId()).collect(Collectors.toList());
	}

	/** With what a click takes out now in front, so one spot in the bank can be clicked until it's all out. What you have to type an amount for comes after the rest. @param wrong whether the Note switch has to be flipped first */
	List<Line> inOrder(Predicate<Line> wrong)
	{
		return lines.stream().sorted(Comparator.<Line>comparingInt(l -> rank(l, wrong.test(l))).thenComparing(l -> l.noted)).collect(Collectors.toList());
	}

	private static int rank(Line line, boolean wrong)
	{
		return line.getTakeNow() > 0 ? line.isSwap() ? 3 : wrong ? 2 : BankClicks.isTyped(line.getTakeNow()) ? 1 : 0 : line.isTaken() ? 5 : 4;
	}

	/** What to buy or take right now, depending on the step. */
	List<Line> getTodo()
	{
		if (step == Step.BUY)
		{
			return toBuy().collect(Collectors.toList());
		}
		return step == Step.TAKE ? getToTake() : List.of();
	}

	/** What's missing with a word that starts like this, for the Exchange's search box. Spaces don't matter: "ultra c" is ultracompost too. */
	List<Integer> search(String typed)
	{
		return toBuy().filter(l -> isFound(l.need.getName(), typed)).map(l -> l.need.getItemId()).collect(Collectors.toList());
	}

	/** Whether a word in a name starts with what's typed. Nothing typed finds nothing. */
	static boolean isFound(String name, String typed)
	{
		String start = squeezed(typed);
		String[] words = name.split(" ");
		return !start.isEmpty() && IntStream.range(0, words.length).anyMatch(i -> squeezed(String.join("", Arrays.copyOfRange(words, i, words.length))).startsWith(start));
	}

	private static String squeezed(String text)
	{
		return text == null ? "" : text.toLowerCase(Locale.ENGLISH).replace(" ", "");
	}

	/** What can come out of the bank right now, even if other things still need buying. */
	List<Line> getToTake()
	{
		return lines.stream().filter(l -> l.getTakeNow() > 0).collect(Collectors.toList());
	}

	/** What takes up a slot, and not what's worn. */
	List<Line> getInBag()
	{
		return lines.stream().filter(l -> !worn.contains(l.need.getItemId())).collect(Collectors.toList());
	}

	/** Whether something was on the player in an earlier look, and is in the bank now. Potions get drunk and runes go in the pouch, so those don't count. */
	boolean isPutBack(Packing before)
	{
		return getToTake().stream().filter(l -> !Stamina.allItems().contains(l.need.getItemId()) && !Revival.RUNES.contains(l.need.getItemId()))
			.anyMatch(l -> before.lines.stream().anyMatch(b -> b.need.getItemId() == l.need.getItemId() && b.isTaken() && b.need.getQuantity() >= l.need.getQuantity()));
	}

	/** Inventory slots for the whole list. */
	int getSlots()
	{
		return getInBag().stream().mapToInt(Line::getSlots).sum();
	}

	/** How many slots the player has to clear before the rest of it fits. */
	int getSlotsToClear(int empty)
	{
		int needed = lines.stream().mapToInt(Line::slotsStillNeeded).sum();
		int others = INVENTORY - empty - getInBag().stream().mapToInt(l -> l.getSlots() - l.slotsStillNeeded()).sum();
		return Math.max(0, Math.max(needed - empty, nests == 0 ? 0 : Math.max(0, others) + kept + nests - INVENTORY));
	}

	/**
	 * Splits the patches into trips, keeping each place to one trip if it can.
	 *
	 * @param patches in the order to do them
	 * @param place the name of where a patch is
	 * @param fits whether everything for these patches goes in one inventory
	 */
	static List<List<Slot>> trips(List<Slot> patches, Function<Slot, String> place, Predicate<List<Slot>> fits)
	{
		List<List<Slot>> trips = new ArrayList<>();
		List<Slot> trip = new ArrayList<>();
		for (Slot patch : patches)
		{
			trip.add(patch);
			if (trip.size() > 1 && !fits.test(trip))
			{
				int start = trip.size() - 1;
				while (start > 0 && place.apply(trip.get(start - 1)).equals(place.apply(patch)))
				{
					start--;
				}
				// A place too big for one trip has to be split after all.
				start = start == 0 || !fits.test(new ArrayList<>(trip.subList(start, trip.size()))) ? trip.size() - 1 : start;
				trips.add(new ArrayList<>(trip.subList(0, start)));
				trip = new ArrayList<>(trip.subList(start, trip.size()));
			}
		}
		if (!trip.isEmpty())
		{
			trips.add(trip);
		}
		return trips;
	}

	/**
	 * Spreads the load over the same number of trips, so the first one isn't full to the brim with next to nothing on the last.
	 *
	 * @param fits whether everything for these patches goes in one inventory with this many slots to spare
	 */
	static List<List<Slot>> even(List<List<Slot>> trips, Function<Slot, String> place, BiPredicate<List<Slot>, Integer> fits)
	{
		List<Slot> patches = trips.stream().flatMap(List::stream).collect(Collectors.toList());
		List<List<Slot>> best = trips;
		for (int spare = SPARE + 1; trips.size() > 1 && spare < INVENTORY; spare++)
		{
			int room = spare;
			List<List<Slot>> even = trips(patches, place, t -> fits.test(t, room));
			if (even.size() > trips.size())
			{
				return best;
			}
			best = even;
		}
		return best;
	}

	int amount(Line line)
	{
		return step == Step.BUY ? line.toBuy : line.getTakeNow();
	}

	long getCost()
	{
		return toBuy().mapToLong(l -> l.toBuy * l.price).sum();
	}
}
