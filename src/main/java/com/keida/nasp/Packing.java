package com.keida.nasp;

import com.keida.nasp.core.Option;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.Stamina;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Getting ready for a run: look in the bank, buy what's missing, take it all out, and make it fit. */
final class Packing
{
	static final int INVENTORY = 28;
	/** Slots left alone for teleports, food and whatever else the player likes to carry. */
	private static final int SPARE = 5;

	enum Step
	{
		CHECK("First, check your bank"),
		BUY("Buy what's missing"),
		TAKE("Take these out"),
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
		/** Payments are taken as notes, which gardeners accept, so a pile of them fits in one slot. */
		final boolean noted;
		private final boolean stacks;
		private final boolean carrying;

		Line(Supply need, int carried, int owned, long price, boolean payment, boolean extra)
		{
			this.need = need;
			noted = payment && need.getQuantity() > 1 && !need.isStacking();
			// Tools come one at a time, and coins and tabs stack. Potions and buckets don't.
			stacks = noted || need.isStacking() || (extra && !Stamina.allItems().contains(need.getItemId()) && !CropPack.COMPOST.contains(need.getItemId()));
			carrying = carried > 0;
			toTake = Math.max(0, need.getQuantity() - carried);
			toBuy = Math.max(0, need.getQuantity() - owned);
			this.price = price;
		}

		/** How many of these can come out of the bank right now. */
		int getTakeNow()
		{
			return Math.max(0, toTake - toBuy);
		}

		/** Inventory slots all of it takes up. */
		int getSlots()
		{
			return stacks ? 1 : need.getQuantity();
		}

		private int slotsStillNeeded()
		{
			return toTake == 0 || (stacks && carrying) ? 0 : stacks ? 1 : toTake;
		}
	}

	private final List<Line> lines = new ArrayList<>();
	private final Step step;
	/** Something to add under the list, or null. */
	private String note;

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
			add(needs, option.getPlant());
			if (option.getPayment() != null)
			{
				add(needs, option.getPayment());
				payments.add(option.getPayment().getItemId());
			}
		}
		// Nothing to plant means nothing worth a trip to the bank.
		if (!needs.isEmpty())
		{
			extras.forEach(e -> add(needs, e));
			extras.forEach(e -> extraItems.add(e.getItemId()));
		}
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

	/** Gear for something other than farming. Whatever isn't in the bank has to come from elsewhere. */
	static Packing gear(Collection<Supply> gear, Map<Integer, Integer> carried, Map<Integer, Integer> owned, boolean checked)
	{
		return new Packing(gear, carried, owned, checked);
	}

	private Packing(Collection<Supply> gear, Map<Integer, Integer> carried, Map<Integer, Integer> owned, boolean checked)
	{
		Map<Integer, Supply> needs = new LinkedHashMap<>();
		gear.forEach(g -> add(needs, g));
		needs.forEach((id, need) -> lines.add(new Line(need, carried.getOrDefault(id, 0), owned.getOrDefault(id, 0), 0, false, false)));
		step = lines.stream().allMatch(l -> l.toTake == 0) ? Step.READY : !checked ? Step.CHECK
			: lines.stream().anyMatch(l -> l.getTakeNow() > 0) ? Step.TAKE : Step.READY;
	}

	private static void add(Map<Integer, Supply> needs, Supply extra)
	{
		needs.merge(extra.getItemId(), extra,
			(a, b) -> a.plus(b.getQuantity()));
	}

	Packing withNote(String text)
	{
		note = text;
		return this;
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

	/** What to buy or take right now, depending on the step. */
	List<Line> getTodo()
	{
		if (step == Step.BUY)
		{
			return lines.stream().filter(l -> l.toBuy > 0).collect(Collectors.toList());
		}
		return step == Step.TAKE ? getToTake() : List.of();
	}

	/** What can come out of the bank right now, even if other things still need buying. */
	List<Line> getToTake()
	{
		return lines.stream().filter(l -> l.getTakeNow() > 0).collect(Collectors.toList());
	}

	/** Inventory slots for the whole list. */
	int getSlots()
	{
		return lines.stream().mapToInt(Line::getSlots).sum();
	}

	/** How many slots the player has to clear before the rest of it fits. */
	int getSlotsToClear(int empty)
	{
		return Math.max(0, lines.stream().mapToInt(Line::slotsStillNeeded).sum() - empty);
	}

	/**
	 * Splits the patches into trips that each fit in one inventory.
	 *
	 * @param planting what goes in a patch, or null if nothing does
	 * @param tools slots for the tools and coins every trip needs
	 * @param buckets whether every composted patch needs a bucket of its own
	 */
	static List<List<Slot>> trips(List<Slot> patches, Function<Slot, Option> planting, int tools, boolean buckets)
	{
		List<List<Slot>> trips = new ArrayList<>();
		List<Slot> trip = new ArrayList<>();
		// Saplings take a slot each. Payments and seeds take one per kind.
		Set<Integer> piles = new HashSet<>();
		int singles = 0;
		for (Slot patch : patches)
		{
			Option option = planting.apply(patch);
			Set<Integer> newPiles = new HashSet<>();
			int newSingles = 0;
			if (option != null)
			{
				newSingles = (option.getPlant().isStacking() ? 0 : 1) + (buckets && CropPack.isComposted(patch.getKind()) ? 1 : 0);
				if (option.getPlant().isStacking())
				{
					newPiles.add(option.getPlant().getItemId());
				}
				if (option.getPayment() != null)
				{
					newPiles.add(option.getPayment().getItemId());
				}
			}
			long added = newSingles + newPiles.stream().filter(p -> !piles.contains(p)).count();
			if (!trip.isEmpty() && singles + piles.size() + tools + added > INVENTORY - SPARE)
			{
				trips.add(trip);
				trip = new ArrayList<>();
				piles.clear();
				singles = 0;
			}
			trip.add(patch);
			singles += newSingles;
			piles.addAll(newPiles);
		}
		if (!trip.isEmpty())
		{
			trips.add(trip);
		}
		return trips;
	}

	int amount(Line line)
	{
		return step == Step.BUY ? line.toBuy : line.getTakeNow();
	}

	long getCost()
	{
		return lines.stream().mapToLong(l -> l.toBuy * l.price).sum();
	}
}
